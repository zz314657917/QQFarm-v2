param(
    [switch]$KeepFixtures,
    [switch]$CleanupCell,
    [string]$CellId = '',
    [string]$CellConfigPath = 'F:/mcplugins/BlackBoxPro-dev-2.0/scripts/test-cells/cells.json',
    [switch]$AcquireCell,
    [string]$LeaseOwner = "qqfarm-v2-sprint02-$PID"
)

$ErrorActionPreference = 'Stop'
$OutputEncoding = [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)

$RepoRoot = Split-Path -Parent $PSScriptRoot
$PluginJarPath = Join-Path $RepoRoot 'build/libs/QQFarm-2.0.0-SNAPSHOT.jar'
$TestCellScriptRoot = 'F:/mcplugins/BlackBoxPro-dev-2.0/scripts/test-cells'
$TestCellCommonPath = Join-Path $TestCellScriptRoot 'TestCellCommon.ps1'
$TestCellInvokePath = Join-Path $TestCellScriptRoot 'Invoke-TestCell.ps1'

if (-not (Test-Path -LiteralPath $PluginJarPath)) {
    throw "Plugin jar not found: $PluginJarPath"
}
if (-not (Test-Path -LiteralPath $TestCellCommonPath)) {
    throw "Test cell common script not found: $TestCellCommonPath"
}

. $TestCellCommonPath

$testCellConfig = Load-TestCellConfig -ConfigPath $CellConfigPath
$acquiredCellLease = $null
if ($AcquireCell) {
    $acquiredCellLease = Acquire-TestCellLease -Config $testCellConfig -Owner $LeaseOwner -CellId $CellId -LeaseMinutes 120 -WaitSeconds 60 -ReadyOnly
    $cell = $acquiredCellLease.cell
} else {
    $cell = Get-TestCell -Config $testCellConfig -CellId $CellId
}

$CellId = $cell.id
$ModStatusUrl = "http://127.0.0.1:$($cell.modHttpPort)/status"
$ModExecuteUrl = "http://127.0.0.1:$($cell.modHttpPort)/execute"
$ServerAddress = '127.0.0.1'
$ServerPort = $cell.serverPort
$VisitorUuid = $cell.visitorUuid
$VisitorName = $cell.visitorName
$OwnerUuid = $cell.ownerUuid
$OwnerName = $cell.ownerName
$PlayerDataDir = $cell.playerDataDir
$VisitorPath = Join-Path $PlayerDataDir "$VisitorUuid.yml"
$OwnerPath = Join-Path $PlayerDataDir "$OwnerUuid.yml"
$VisitorBackupPath = "$VisitorPath.bak-codex-sprint02-v2"
$OwnerBackupPath = "$OwnerPath.bak-codex-sprint02-v2"
$PluginTargetPath = Join-Path (Join-Path $cell.serverDir 'plugins') 'QQFarm-2.0.0-SNAPSHOT.jar'

$result = [ordered]@{
    cellId = $CellId
    acquiredCell = $AcquireCell
    cleanupCell = $CleanupCell
    relayReady = $false
    pluginDeployed = $false
    ok = $false
    startedAt = (Get-Date).ToString('s')
    checks = [ordered]@{}
    evidence = [ordered]@{}
    errors = New-Object System.Collections.Generic.List[string]
}

function Add-Error {
    param([string]$Message)
    $result.errors.Add($Message) | Out-Null
}

function Invoke-TestCellMode {
    param([string]$Mode)
    powershell -ExecutionPolicy Bypass -File $TestCellInvokePath -Mode $Mode -CellId $CellId -ConfigPath $CellConfigPath
}

function Invoke-Bbp {
    param(
        [string]$Action,
        [hashtable]$Params = @{},
        [string]$Id = '',
        [int]$TimeoutSec = 30
    )

    if ([string]::IsNullOrWhiteSpace($Id)) {
        $Id = "$Action-$([DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds())"
    }

    $body = @{
        id = $Id
        action = $Action
        params = $Params
    } | ConvertTo-Json -Compress -Depth 20

    Invoke-RestMethod `
        -Uri $ModExecuteUrl `
        -Method Post `
        -ContentType 'application/json; charset=utf-8' `
        -Body $body `
        -TimeoutSec $TimeoutSec
}

function Get-Prop {
    param(
        [object]$Object,
        [string]$Name
    )

    if ($null -eq $Object) {
        return $null
    }
    $property = $Object.PSObject.Properties[$Name]
    if ($null -eq $property) {
        return $null
    }
    return $property.Value
}

function Get-Map {
    param([object]$Object)

    $map = @{}
    if ($null -eq $Object) {
        return $map
    }
    foreach ($property in $Object.PSObject.Properties) {
        $map[$property.Name] = $property.Value
    }
    return $map
}

function Load-State {
    param([string]$Path)

    if (-not (Test-Path -LiteralPath $Path)) {
        throw "State file not found: $Path"
    }

    $lines = Get-Content -LiteralPath $Path
    if ($lines.Count -lt 3) {
        throw "Unexpected state file format: $Path"
    }

    $playerName = ($lines[1] -replace '^playerName:\s*', '').Trim()
    $json = ($lines[2] -replace "^data: '", '') -replace "'$", ''
    if ([string]::IsNullOrWhiteSpace($json)) {
        throw "State JSON missing in $Path"
    }

    [pscustomobject]@{
        PlayerName = $playerName
        State = ($json | ConvertFrom-Json)
    }
}

function Save-State {
    param(
        [string]$Path,
        [string]$PlayerName,
        [object]$State
    )

    $json = $State | ConvertTo-Json -Compress -Depth 100
    $content = "version: 2`r`nplayerName: $PlayerName`r`ndata: '$json'`r`n"
    [System.IO.File]::WriteAllText($Path, $content, [System.Text.UTF8Encoding]::new($false))
}

function Backup-StateFiles {
    Copy-Item -LiteralPath $VisitorPath -Destination $VisitorBackupPath -Force
    Copy-Item -LiteralPath $OwnerPath -Destination $OwnerBackupPath -Force
}

function Restore-StateFiles {
    if (Test-Path -LiteralPath $VisitorBackupPath) {
        Copy-Item -LiteralPath $VisitorBackupPath -Destination $VisitorPath -Force
    }
    if (Test-Path -LiteralPath $OwnerBackupPath) {
        Copy-Item -LiteralPath $OwnerBackupPath -Destination $OwnerPath -Force
    }
}

function Ensure-Object {
    param(
        [object]$Object,
        [string]$PropertyName,
        [object]$DefaultValue
    )

    if ($null -eq (Get-Prop $Object $PropertyName)) {
        Add-Member -InputObject $Object -NotePropertyName $PropertyName -NotePropertyValue $DefaultValue -Force
    }
}

function Set-NoteProperty {
    param(
        [object]$Object,
        [string]$PropertyName,
        [object]$Value
    )

    if ($null -eq (Get-Prop $Object $PropertyName)) {
        Add-Member -InputObject $Object -NotePropertyName $PropertyName -NotePropertyValue $Value -Force
    } else {
        $Object.$PropertyName = $Value
    }
}

function Deploy-Plugin {
    $pluginDir = Split-Path -Parent $PluginTargetPath
    if (-not (Test-Path -LiteralPath $pluginDir)) {
        throw "Plugin target directory not found: $pluginDir"
    }
    Copy-Item -LiteralPath $PluginJarPath -Destination $PluginTargetPath -Force
    $result.pluginDeployed = $true
}

function Ensure-BotReady {
    try {
        $status = Invoke-RestMethod -Uri $ModStatusUrl -TimeoutSec 10
    } catch {
        Invoke-TestCellMode -Mode 'ensure' | Out-Null
        $status = Invoke-RestMethod -Uri $ModStatusUrl -TimeoutSec 10
    }

    if (-not $status.ready) {
        $connect = Invoke-Bbp -Action 'connect_to_server' -Params @{
            ip = $ServerAddress
            port = $ServerPort
        } -Id 'qqfarm-v2-sprint02-connect' -TimeoutSec 40

        if ($connect.status -ne 'success') {
            throw "Failed to connect bot to ${ServerAddress}:$ServerPort - $($connect.message)"
        }

        Start-Sleep -Seconds 3
        $status = Invoke-RestMethod -Uri $ModStatusUrl -TimeoutSec 10
    }

    if (-not $status.ready) {
        throw 'Bot HTTP is up but still not ready after ensure/connect.'
    }

    $playerState = Invoke-Bbp -Action 'query_player_state' -Params @{} -Id 'qqfarm-v2-sprint02-preflight-state' -TimeoutSec 20
    if ($playerState.status -ne 'success') {
        throw "query_player_state preflight failed: $($playerState.message)"
    }
    if ($playerState.data.dead) {
        $respawn = Invoke-Bbp -Action 'perform_respawn' -Params @{} -Id 'qqfarm-v2-sprint02-respawn' -TimeoutSec 20
        if ($respawn.status -ne 'success') {
            throw "perform_respawn failed: $($respawn.message)"
        }
        Start-Sleep -Seconds 2
    }

    $result.relayReady = $true
}

function Reset-ChatContext {
    Invoke-Bbp -Action 'close_screen' -Params @{} -Id 'qqfarm-v2-sprint02-close-screen' -TimeoutSec 15 | Out-Null
}

function Set-Fixture {
    $visitor = Load-State -Path $VisitorPath
    $owner = Load-State -Path $OwnerPath
    $now = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()

    Ensure-Object $visitor.State 'friendState' ([pscustomobject]@{})
    Ensure-Object $visitor.State 'stealState' ([pscustomobject]@{})
    Ensure-Object $owner.State 'friendState' ([pscustomobject]@{})
    Ensure-Object $owner.State 'stealState' ([pscustomobject]@{})

    Set-NoteProperty $visitor.State.friendState 'friends' @($OwnerUuid)
    Set-NoteProperty $visitor.State.friendState 'incomingRequests' @()
    Set-NoteProperty $visitor.State.friendState 'outgoingRequests' @()
    Set-NoteProperty $visitor.State.stealState 'dailyStealCount' 0
    Set-NoteProperty $visitor.State.stealState 'dailyCount' 0
    Set-NoteProperty $visitor.State.stealState 'lastResetAt' 0
    Set-NoteProperty $visitor.State.stealState 'ownerCooldowns' ([pscustomobject]@{})
    Set-NoteProperty $visitor.State.stealState 'stolenLandKeys' @()
    Set-NoteProperty $visitor.State.stealState 'stolenLands' @()
    Set-NoteProperty $visitor.State 'warehouse' ([pscustomobject]@{})
    Set-NoteProperty $visitor.State 'farmEvents' @()

    Set-NoteProperty $owner.State.friendState 'friends' @($VisitorUuid)
    Set-NoteProperty $owner.State.friendState 'incomingRequests' @()
    Set-NoteProperty $owner.State.friendState 'outgoingRequests' @()
    Set-NoteProperty $owner.State.stealState 'dailyStealCount' 0
    Set-NoteProperty $owner.State.stealState 'dailyCount' 0
    Set-NoteProperty $owner.State.stealState 'lastResetAt' 0
    Set-NoteProperty $owner.State.stealState 'ownerCooldowns' ([pscustomobject]@{})
    Set-NoteProperty $owner.State.stealState 'stolenLandKeys' @()
    Set-NoteProperty $owner.State.stealState 'stolenLands' @()
    Set-NoteProperty $owner.State 'farmEvents' @()

    $owner.State.lands[0] = [pscustomobject]@{
        unlocked = $true
        crop = [pscustomobject]@{
            cropId = 'wheat'
            plantedAt = $now - 600000
            readyAt = $now - 300000
            witherAt = $now + 600000
        }
    }

    Save-State -Path $VisitorPath -PlayerName $visitor.PlayerName -State $visitor.State
    Save-State -Path $OwnerPath -PlayerName $owner.PlayerName -State $owner.State
}

function Invoke-VisitStealFlow {
    Reset-ChatContext
    $since = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()

    $friendMenu = Invoke-Bbp -Action 'chat_command' -Params @{ command = 'farm friend' } -Id 'qqfarm-v2-sprint02-friend-menu'
    Start-Sleep -Seconds 1
    $friendMenuState = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint02-friend-state'

    $visit = Invoke-Bbp -Action 'chat_command' -Params @{ command = "farm friend visit $OwnerName" } -Id 'qqfarm-v2-sprint02-visit'
    Start-Sleep -Seconds 2
    $containerBefore = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint02-container-before'
    $windowId = Get-Prop $containerBefore.data 'windowId'
    $click = Invoke-Bbp -Action 'click_slot' -Params @{
        windowId = $windowId
        slot = 10
        button = 0
        mode = 0
    } -Id 'qqfarm-v2-sprint02-click' -TimeoutSec 20

    Start-Sleep -Seconds 2
    $chat = Invoke-Bbp -Action 'query_chat_history' -Params @{ count = 20; since = $since } -Id 'qqfarm-v2-sprint02-chat'
    $visitor = (Load-State -Path $VisitorPath).State
    $owner = (Load-State -Path $OwnerPath).State
    $chatPlain = @($chat.data.messages | ForEach-Object { $_.plain })

    [pscustomobject]@{
        friendMenu = $friendMenu
        friendMenuState = $friendMenuState
        visit = $visit
        containerBefore = $containerBefore
        click = $click
        chatPlain = $chatPlain
        visitor = $visitor
        owner = $owner
    }
}

function Test-VisitStealRun {
    param([object]$Run)

    $visitorWarehouse = Get-Map $Run.visitor.warehouse
    $visitorCooldowns = Get-Map $Run.visitor.stealState.ownerCooldowns
    $visitorStolenLandKeys = @((Get-Prop $Run.visitor.stealState 'stolenLandKeys'))
    if ($visitorStolenLandKeys.Count -eq 0) {
        $visitorStolenLandKeys = @((Get-Prop $Run.visitor.stealState 'stolenLands'))
    }
    $ownerEvents = @($Run.owner.farmEvents)
    $ownerNewestEvent = if ($ownerEvents.Count -gt 0) { $ownerEvents[0] } else { $null }
    $friendMenuOpen = [bool](Get-Prop $Run.friendMenuState.data 'open')
    $visitOpen = [bool](Get-Prop $Run.containerBefore.data 'open')

    $checks = [ordered]@{
        friendMenuOpened = ($Run.friendMenu.status -eq 'success' -and $Run.friendMenuState.status -eq 'success' -and $friendMenuOpen)
        visitOpened = ($Run.visit.status -eq 'success' -and $Run.containerBefore.status -eq 'success' -and $visitOpen)
        clickSuccess = ($Run.click.status -eq 'success')
        warehouseWheat = ($visitorWarehouse['wheat'] -eq 1)
        dailyCount = (((Get-Prop $Run.visitor.stealState 'dailyStealCount') -eq 1) -or ((Get-Prop $Run.visitor.stealState 'dailyCount') -eq 1))
        cooldownRecorded = ($visitorCooldowns.ContainsKey($OwnerUuid))
        stolenLandRecorded = ($visitorStolenLandKeys -contains "$OwnerUuid`:0")
        ownerLandCleared = ($null -eq $Run.owner.lands[0].crop)
        ownerEventRecorded = ($null -ne $ownerNewestEvent -and $ownerNewestEvent.type -eq 'STEAL_SUCCESS')
        chatCaptured = ($Run.chatPlain.Count -gt 0)
    }

    [pscustomobject]@{
        ok = (-not ($checks.Values -contains $false))
        checks = $checks
        evidence = [ordered]@{
            friendMenuState = $Run.friendMenuState.data
            visitState = $Run.containerBefore.data
            chat = @($Run.chatPlain)
            visitorWarehouse = $visitorWarehouse
            visitorDailyStealCount = (Get-Prop $Run.visitor.stealState 'dailyStealCount')
            visitorDailyCountLegacy = (Get-Prop $Run.visitor.stealState 'dailyCount')
            visitorCooldowns = $visitorCooldowns
            visitorStolenLandKeys = $visitorStolenLandKeys
            ownerEventType = if ($null -ne $ownerNewestEvent) { $ownerNewestEvent.type } else { $null }
            ownerLand0 = $Run.owner.lands[0]
        }
    }
}

try {
    try {
        Invoke-TestCellMode -Mode 'stop' | Out-Null
    } catch {
    }

    Deploy-Plugin
    Backup-StateFiles
    Set-Fixture
    Invoke-TestCellMode -Mode 'ensure' | Out-Null
    Ensure-BotReady

    $run = Invoke-VisitStealFlow
    $check = Test-VisitStealRun -Run $run
    $result.checks = $check.checks
    $result.evidence = $check.evidence

    if (-not $check.ok) {
        throw 'QQFarm-v2 BlackBox Sprint 02 automation did not satisfy all assertions.'
    }

    $result.ok = $true
}
catch {
    Add-Error $_.Exception.Message
    $result.ok = $false
}
finally {
    if (-not $KeepFixtures) {
        try {
            Restore-StateFiles
            $result.fixturesRestored = $true
        } catch {
            Add-Error "Failed to restore fixture backups: $($_.Exception.Message)"
            $result.fixturesRestored = $false
            $result.ok = $false
        }
    } else {
        $result.fixturesRestored = $false
    }

    if ($CleanupCell) {
        try {
            $stopRaw = Invoke-TestCellMode -Mode 'stop'
            $stopResult = $stopRaw | ConvertFrom-Json
            $result.cellStopped = [bool]$stopResult.ok
            if (-not $stopResult.ok) {
                Add-Error "Failed to stop test cell $CellId after QA run."
                $result.ok = $false
            }
        } catch {
            Add-Error "Failed to stop test cell $CellId after QA run: $($_.Exception.Message)"
            $result.cellStopped = $false
            $result.ok = $false
        }
    } else {
        $result.cellStopped = $false
    }

    if ($null -ne $acquiredCellLease) {
        try {
            $release = Release-TestCellLease -Config $testCellConfig -CellId $CellId -Owner $LeaseOwner
            $result.cellReleased = $release.released
        } catch {
            Add-Error "Failed to release test cell lease: $($_.Exception.Message)"
            $result.cellReleased = $false
            $result.ok = $false
        }
    }

    $result.finishedAt = (Get-Date).ToString('s')
    $json = $result | ConvertTo-Json -Depth 20
    Write-Output $json
    if (-not $result.ok) {
        exit 1
    }
}
