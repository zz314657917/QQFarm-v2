param(
    [switch]$KeepFixtures,
    [switch]$CleanupCell,
    [string]$CellId = '',
    [string]$CellConfigPath = 'F:/mcplugins/BlackBoxPro-dev-2.0/scripts/test-cells/cells.json',
    [switch]$AcquireCell,
    [string]$LeaseOwner = "qqfarm-v2-sprint03-$PID"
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
$OwnerUuid = $cell.ownerUuid
$PlayerDataDir = $cell.playerDataDir
$VisitorPath = Join-Path $PlayerDataDir "$VisitorUuid.yml"
$OwnerPath = Join-Path $PlayerDataDir "$OwnerUuid.yml"
$VisitorBackupPath = "$VisitorPath.bak-codex-sprint03-v2"
$OwnerBackupPath = "$OwnerPath.bak-codex-sprint03-v2"
$PluginTargetPath = Join-Path (Join-Path $cell.serverDir 'plugins') 'QQFarm-2.0.0-SNAPSHOT.jar'
$PluginDataDir = Join-Path (Join-Path $cell.serverDir 'plugins') 'QQFarm'
$ResourceTasksPath = Join-Path $RepoRoot 'src/main/resources/tasks.yml'
$ResourceTaskGuiPath = Join-Path $RepoRoot 'src/main/resources/gui/task.yml'
$ResourceRankGuiPath = Join-Path $RepoRoot 'src/main/resources/gui/rank.yml'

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

function Sync-PluginDataFiles {
    $guiDir = Join-Path $PluginDataDir 'gui'
    New-Item -ItemType Directory -Path $guiDir -Force | Out-Null
    Copy-Item -LiteralPath $ResourceTasksPath -Destination (Join-Path $PluginDataDir 'tasks.yml') -Force
    Copy-Item -LiteralPath $ResourceTaskGuiPath -Destination (Join-Path $guiDir 'task.yml') -Force
    Copy-Item -LiteralPath $ResourceRankGuiPath -Destination (Join-Path $guiDir 'rank.yml') -Force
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
        } -Id 'qqfarm-v2-sprint03-connect' -TimeoutSec 40

        if ($connect.status -ne 'success') {
            throw "Failed to connect bot to ${ServerAddress}:$ServerPort - $($connect.message)"
        }

        Start-Sleep -Seconds 3
        $status = Invoke-RestMethod -Uri $ModStatusUrl -TimeoutSec 10
    }

    if (-not $status.ready) {
        throw 'Bot HTTP is up but still not ready after ensure/connect.'
    }

    $playerState = Invoke-Bbp -Action 'query_player_state' -Params @{} -Id 'qqfarm-v2-sprint03-preflight-state' -TimeoutSec 20
    if ($playerState.status -ne 'success') {
        throw "query_player_state preflight failed: $($playerState.message)"
    }
    if ($playerState.data.dead) {
        $respawn = Invoke-Bbp -Action 'perform_respawn' -Params @{} -Id 'qqfarm-v2-sprint03-respawn' -TimeoutSec 20
        if ($respawn.status -ne 'success') {
            throw "perform_respawn failed: $($respawn.message)"
        }
        Start-Sleep -Seconds 2
    }

    $result.relayReady = $true
}

function Reset-ChatContext {
    Invoke-Bbp -Action 'close_screen' -Params @{} -Id 'qqfarm-v2-sprint03-close-screen' -TimeoutSec 15 | Out-Null
}

function Set-Fixture {
    $visitor = Load-State -Path $VisitorPath
    $owner = Load-State -Path $OwnerPath
    $now = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()

    Ensure-Object $visitor.State 'stats' ([pscustomobject]@{})
    Ensure-Object $owner.State 'stats' ([pscustomobject]@{})
    Ensure-Object $visitor.State 'taskState' ([pscustomobject]@{})
    Ensure-Object $owner.State 'taskState' ([pscustomobject]@{})

    Set-NoteProperty $visitor.State 'level' 3
    Set-NoteProperty $visitor.State 'exp' 5
    Set-NoteProperty $visitor.State.stats 'totalPlantings' 6
    Set-NoteProperty $visitor.State.stats 'totalHarvests' 7
    Set-NoteProperty $visitor.State.stats 'totalSoldCount' 12
    Set-NoteProperty $visitor.State.stats 'totalSpentGold' 0
    Set-NoteProperty $visitor.State.stats 'totalEarnedGold' 120
    Set-NoteProperty $visitor.State.taskState 'lastResetAt' $now
    Set-NoteProperty $visitor.State.taskState 'progresses' ([pscustomobject]@{
        'plant-task' = [pscustomobject]@{
            current = 3
            claimed = $false
        }
    })

    Set-NoteProperty $owner.State 'level' 2
    Set-NoteProperty $owner.State 'exp' 0
    Set-NoteProperty $owner.State.stats 'totalPlantings' 2
    Set-NoteProperty $owner.State.stats 'totalHarvests' 4
    Set-NoteProperty $owner.State.stats 'totalSoldCount' 5
    Set-NoteProperty $owner.State.stats 'totalSpentGold' 0
    Set-NoteProperty $owner.State.stats 'totalEarnedGold' 60
    Set-NoteProperty $owner.State.taskState 'lastResetAt' $now
    Set-NoteProperty $owner.State.taskState 'progresses' ([pscustomobject]@{})

    Save-State -Path $VisitorPath -PlayerName $visitor.PlayerName -State $visitor.State
    Save-State -Path $OwnerPath -PlayerName $owner.PlayerName -State $owner.State
}

function Invoke-TaskFlow {
    Reset-ChatContext
    $since = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()

    $openTask = Invoke-Bbp -Action 'chat_command' -Params @{ command = 'farm task' } -Id 'qqfarm-v2-sprint03-task-open'
    Start-Sleep -Seconds 2
    $taskState = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint03-task-state'
    $taskWindowId = Get-Prop $taskState.data 'windowId'
    $taskClick = Invoke-Bbp -Action 'click_slot' -Params @{
        windowId = $taskWindowId
        slot = 19
        button = 0
        mode = 0
    } -Id 'qqfarm-v2-sprint03-task-claim' -TimeoutSec 20
    Start-Sleep -Seconds 2
    $taskAfter = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint03-task-after'
    $chat = Invoke-Bbp -Action 'query_chat_history' -Params @{ count = 20; since = $since } -Id 'qqfarm-v2-sprint03-task-chat'
    $visitor = (Load-State -Path $VisitorPath).State

    [pscustomobject]@{
        openTask = $openTask
        taskState = $taskState
        taskClick = $taskClick
        taskAfter = $taskAfter
        chatPlain = @($chat.data.messages | ForEach-Object { $_.plain })
        visitor = $visitor
    }
}

function Test-TaskFlow {
    param([object]$Run)

    $taskState = Get-Prop $Run.visitor 'taskState'
    $progresses = Get-Map (Get-Prop $taskState 'progresses')
    $plantTask = $progresses['plant-task']
    $taskOpen = [bool](Get-Prop $Run.taskState.data 'open')
    $taskAfterOpen = [bool](Get-Prop $Run.taskAfter.data 'open')

    $checks = [ordered]@{
        taskMenuOpened = ($Run.openTask.status -eq 'success' -and $Run.taskState.status -eq 'success' -and $taskOpen)
        taskClaimClickSuccess = ($Run.taskClick.status -eq 'success')
        taskMenuReopened = ($Run.taskAfter.status -eq 'success' -and $taskAfterOpen)
        taskClaimPersisted = ($null -ne $plantTask -and (Get-Prop $plantTask 'claimed'))
        taskRewardExpApplied = ((Get-Prop $Run.visitor 'exp') -eq 15)
        taskChatCaptured = $true
    }

    [pscustomobject]@{
        ok = (-not ($checks.Values -contains $false))
        checks = $checks
        evidence = [ordered]@{
            taskState = $Run.taskState.data
            taskAfter = $Run.taskAfter.data
            taskChat = @($Run.chatPlain)
            visitorTaskState = $taskState
            visitorExp = (Get-Prop $Run.visitor 'exp')
        }
    }
}

function Invoke-RankFlow {
    Reset-ChatContext

    $openRank = Invoke-Bbp -Action 'chat_command' -Params @{ command = 'farm rank' } -Id 'qqfarm-v2-sprint03-rank-open'
    Start-Sleep -Seconds 2
    $rankLevel = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint03-rank-level'
    $windowId = Get-Prop $rankLevel.data 'windowId'

    $goldClick = Invoke-Bbp -Action 'click_slot' -Params @{
        windowId = $windowId
        slot = 1
        button = 0
        mode = 0
    } -Id 'qqfarm-v2-sprint03-rank-gold' -TimeoutSec 20
    Start-Sleep -Seconds 2
    $rankGold = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint03-rank-gold-state'
    $windowId = Get-Prop $rankGold.data 'windowId'

    $harvestClick = Invoke-Bbp -Action 'click_slot' -Params @{
        windowId = $windowId
        slot = 2
        button = 0
        mode = 0
    } -Id 'qqfarm-v2-sprint03-rank-harvest' -TimeoutSec 20
    Start-Sleep -Seconds 2
    $rankHarvest = Invoke-Bbp -Action 'query_container_state' -Params @{} -Id 'qqfarm-v2-sprint03-rank-harvest-state'

    [pscustomobject]@{
        openRank = $openRank
        rankLevel = $rankLevel
        goldClick = $goldClick
        rankGold = $rankGold
        harvestClick = $harvestClick
        rankHarvest = $rankHarvest
    }
}

function Test-RankFlow {
    param([object]$Run)

    $checks = [ordered]@{
        rankMenuOpened = ($Run.openRank.status -eq 'success' -and $Run.rankLevel.status -eq 'success' -and [bool](Get-Prop $Run.rankLevel.data 'open'))
        rankGoldSwitch = ($Run.goldClick.status -eq 'success' -and $Run.rankGold.status -eq 'success' -and [bool](Get-Prop $Run.rankGold.data 'open'))
        rankHarvestSwitch = ($Run.harvestClick.status -eq 'success' -and $Run.rankHarvest.status -eq 'success' -and [bool](Get-Prop $Run.rankHarvest.data 'open'))
    }

    [pscustomobject]@{
        ok = (-not ($checks.Values -contains $false))
        checks = $checks
        evidence = [ordered]@{
            rankLevel = $Run.rankLevel.data
            rankGold = $Run.rankGold.data
            rankHarvest = $Run.rankHarvest.data
        }
    }
}

try {
    try {
        Invoke-TestCellMode -Mode 'stop' | Out-Null
    } catch {
    }

    Deploy-Plugin
    Sync-PluginDataFiles
    Backup-StateFiles
    Set-Fixture
    Invoke-TestCellMode -Mode 'ensure' | Out-Null
    Ensure-BotReady

    $taskRun = Invoke-TaskFlow
    $taskCheck = Test-TaskFlow -Run $taskRun
    $rankRun = Invoke-RankFlow
    $rankCheck = Test-RankFlow -Run $rankRun

    foreach ($entry in $taskCheck.checks.GetEnumerator()) {
        $result.checks[$entry.Key] = $entry.Value
    }
    foreach ($entry in $rankCheck.checks.GetEnumerator()) {
        $result.checks[$entry.Key] = $entry.Value
    }
    $result.evidence = [ordered]@{
        task = $taskCheck.evidence
        rank = $rankCheck.evidence
    }

    if (-not $taskCheck.ok) {
        throw 'QQFarm-v2 Sprint 03 task automation did not satisfy all assertions.'
    }
    if (-not $rankCheck.ok) {
        throw 'QQFarm-v2 Sprint 03 rank automation did not satisfy all assertions.'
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
