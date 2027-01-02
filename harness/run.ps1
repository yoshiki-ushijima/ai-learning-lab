[CmdletBinding()]
param(
    [ValidateSet('preflight', 'verify', 'all')]
    [string] $Mode = 'all',

    [string] $TaskPath = '',

    [string] $ExpectedPath = '',

    [string] $ReportPath = 'harness/reports/latest.json'
)

Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'

$repositoryRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$configurationPath = Join-Path $PSScriptRoot 'harness.json'
$commonPath = Join-Path (Join-Path $PSScriptRoot 'lib') 'Harness.Common.ps1'
$preflightPath = Join-Path (Join-Path $PSScriptRoot 'checks') 'Preflight.ps1'
$verifyPath = Join-Path (Join-Path $PSScriptRoot 'checks') 'Verify.ps1'

. $commonPath

function Get-HarnessOverallStatus {
    param(
        [Parameter(Mandatory)]
        [object[]] $Checks
    )

    if (@($Checks | Where-Object { $_.status -eq 'fail' }).Count -gt 0) {
        return 'fail'
    }

    if (@($Checks | Where-Object { $_.status -eq 'warn' }).Count -gt 0) {
        return 'warn'
    }

    return 'pass'
}

$runStartedAt = Get-Date
$checks = @()
$taskSummary = $null

try {
    $configuration = Get-Content -LiteralPath $configurationPath -Encoding UTF8 -Raw |
        ConvertFrom-Json
}
catch {
    Write-Error "Could not load harness configuration: $($_.Exception.Message)"
    exit 1
}

if ($TaskPath -ne '') {
    $taskStartedAt = Get-Date
    $resolvedTaskPath = Resolve-HarnessPath `
        -BasePath $repositoryRoot `
        -RelativePath $TaskPath
    $taskErrors = @()

    try {
        $task = Get-Content -LiteralPath $resolvedTaskPath -Encoding UTF8 -Raw |
            ConvertFrom-Json

        $schemaVersion = Get-HarnessPropertyValue -InputObject $task -PropertyName 'schemaVersion'
        $taskId = Get-HarnessPropertyValue -InputObject $task -PropertyName 'id'
        $taskMode = Get-HarnessPropertyValue -InputObject $task -PropertyName 'mode'
        $objective = Get-HarnessPropertyValue -InputObject $task -PropertyName 'objective'
        $scope = Get-HarnessPropertyValue -InputObject $task -PropertyName 'scope'
        $acceptanceCriteria = Get-HarnessPropertyValue `
            -InputObject $task `
            -PropertyName 'acceptanceCriteria'
        $constraints = Get-HarnessPropertyValue -InputObject $task -PropertyName 'constraints'
        $references = Get-HarnessPropertyValue -InputObject $task -PropertyName 'references'
        $allowedTaskProperties = @(
            'schemaVersion',
            'id',
            'mode',
            'objective',
            'scope',
            'acceptanceCriteria',
            'constraints',
            'references'
        )
        $taskPropertyNames = @($task.PSObject.Properties.Name)
        $unknownTaskProperties = @(
            $taskPropertyNames | Where-Object { $allowedTaskProperties -notcontains $_ }
        )

        if ($unknownTaskProperties.Count -gt 0) {
            $taskErrors += "Unknown task properties: $($unknownTaskProperties -join ', ')."
        }
        if (-not ($schemaVersion -is [int] -or $schemaVersion -is [long]) -or
            [int]$schemaVersion -ne 1) {
            $taskErrors += 'schemaVersion must be 1.'
        }
        if ($taskId -isnot [string] -or [string]::IsNullOrWhiteSpace($taskId)) {
            $taskErrors += 'id is required.'
        }
        if ($taskId -is [string] -and
            $taskId -notmatch '^[A-Za-z0-9][A-Za-z0-9._-]*$') {
            $taskErrors += 'id contains unsupported characters.'
        }
        if ($taskMode -isnot [string] -or
            @('implement', 'review', 'investigate') -notcontains $taskMode) {
            $taskErrors += 'mode must be implement, review, or investigate.'
        }
        if ($objective -isnot [string] -or [string]::IsNullOrWhiteSpace($objective)) {
            $taskErrors += 'objective is required.'
        }
        if ($scope -isnot [array] -or $scope.Count -eq 0) {
            $taskErrors += 'scope must be an array containing at least one item.'
        }
        if ($scope -is [array]) {
            foreach ($item in $scope) {
                if ($item -isnot [string] -or [string]::IsNullOrWhiteSpace($item)) {
                    $taskErrors += 'scope items must be non-empty strings.'
                    break
                }
            }
        }
        if ($acceptanceCriteria -isnot [array] -or $acceptanceCriteria.Count -eq 0) {
            $taskErrors += 'acceptanceCriteria must be an array containing at least one item.'
        }
        if ($acceptanceCriteria -is [array]) {
            foreach ($item in $acceptanceCriteria) {
                if ($item -isnot [string] -or [string]::IsNullOrWhiteSpace($item)) {
                    $taskErrors += 'acceptanceCriteria items must be non-empty strings.'
                    break
                }
            }
        }
        if ($constraints -isnot [array]) {
            $taskErrors += 'constraints must be an array.'
        }
        elseif (@($constraints | Where-Object { $_ -isnot [string] }).Count -gt 0) {
            $taskErrors += 'constraints items must be strings.'
        }
        if ($references -isnot [array]) {
            $taskErrors += 'references must be an array.'
        }
        elseif (@($references | Where-Object { $_ -isnot [string] }).Count -gt 0) {
            $taskErrors += 'references items must be strings.'
        }
    }
    catch {
        $taskErrors += "Task file could not be read: $($_.Exception.Message)"
    }

    if ($taskErrors.Count -eq 0) {
        $checks += New-HarnessCheckResult `
            -Id 'task-definition' `
            -Category 'input' `
            -Status 'pass' `
            -Required $true `
            -Message "Task definition is valid: $($task.id)" `
            -StartedAt $taskStartedAt
        $taskSummary = [PSCustomObject][ordered]@{
            id = [string]$taskId
            mode = [string]$taskMode
        }
    }
    else {
        $checks += New-HarnessCheckResult `
            -Id 'task-definition' `
            -Category 'input' `
            -Status 'fail' `
            -Required $true `
            -Message 'Task definition is invalid.' `
            -StartedAt $taskStartedAt `
            -Output ($taskErrors -join [Environment]::NewLine)
    }
}

if ($Mode -eq 'preflight' -or $Mode -eq 'all') {
    $checks += @(& $preflightPath `
        -RepositoryRoot $repositoryRoot `
        -Configuration $configuration)
}

if ($Mode -eq 'verify' -or $Mode -eq 'all') {
    $checks += @(& $verifyPath `
        -RepositoryRoot $repositoryRoot `
        -Configuration $configuration)
}

if ($ExpectedPath -ne '') {
    $expectedStartedAt = Get-Date
    $resolvedExpectedPath = Resolve-HarnessPath `
        -BasePath $repositoryRoot `
        -RelativePath $ExpectedPath
    $expectedErrors = @()

    try {
        $expected = Get-Content -LiteralPath $resolvedExpectedPath -Encoding UTF8 -Raw |
            ConvertFrom-Json

        $expectedSchemaVersion = Get-HarnessPropertyValue `
            -InputObject $expected `
            -PropertyName 'schemaVersion'
        $expectedStatuses = Get-HarnessPropertyValue `
            -InputObject $expected `
            -PropertyName 'allowedStatuses'
        $expectedCheckIds = Get-HarnessPropertyValue `
            -InputObject $expected `
            -PropertyName 'requiredCheckIds'
        $allowedExpectedProperties = @(
            'schemaVersion',
            'allowedStatuses',
            'requiredCheckIds'
        )
        $expectedPropertyNames = @($expected.PSObject.Properties.Name)
        $unknownExpectedProperties = @(
            $expectedPropertyNames |
                Where-Object { $allowedExpectedProperties -notcontains $_ }
        )

        if ($unknownExpectedProperties.Count -gt 0) {
            $expectedErrors += "Unknown expected-result properties: " +
                "$($unknownExpectedProperties -join ', ')."
        }
        if (-not ($expectedSchemaVersion -is [int] -or $expectedSchemaVersion -is [long]) -or
            [int]$expectedSchemaVersion -ne 1) {
            $expectedErrors += 'schemaVersion must be 1.'
        }
        if ($expectedStatuses -isnot [array] -or $expectedStatuses.Count -eq 0) {
            $expectedErrors += 'allowedStatuses must be a non-empty array.'
        }
        if ($expectedStatuses -is [array]) {
            $invalidStatuses = @(
                $expectedStatuses |
                    Where-Object {
                        @('pass', 'warn', 'fail') -notcontains $_
                    }
            )
            if ($invalidStatuses.Count -gt 0) {
                $expectedErrors += 'allowedStatuses contains an unsupported status.'
            }
        }
        if ($expectedCheckIds -isnot [array]) {
            $expectedErrors += 'requiredCheckIds must be an array.'
        }
        elseif (@(
            $expectedCheckIds |
                Where-Object {
                    $_ -isnot [string] -or [string]::IsNullOrWhiteSpace($_)
                }
        ).Count -gt 0) {
            $expectedErrors += 'requiredCheckIds items must be non-empty strings.'
        }

        $availableStatuses = @($expectedStatuses | ForEach-Object { [string]$_ })
        $preliminaryStatus = Get-HarnessOverallStatus -Checks $checks
        if ($availableStatuses -notcontains $preliminaryStatus) {
            $expectedErrors += "Overall status '$preliminaryStatus' is not allowed."
        }

        $checkIds = @($checks | ForEach-Object { [string]$_.id })
        $missingCheckIds = @(
            $expectedCheckIds |
                ForEach-Object { [string]$_ } |
                Where-Object { $checkIds -notcontains $_ }
        )
        if ($missingCheckIds.Count -gt 0) {
            $expectedErrors += "Required checks are missing: $($missingCheckIds -join ', ')"
        }
    }
    catch {
        $expectedErrors += "Expected-result file could not be read: $($_.Exception.Message)"
    }

    if ($expectedErrors.Count -eq 0) {
        $checks += New-HarnessCheckResult `
            -Id 'scenario-expectation' `
            -Category 'scenario' `
            -Status 'pass' `
            -Required $true `
            -Message 'Harness output matches the scenario expectation.' `
            -StartedAt $expectedStartedAt
    }
    else {
        $checks += New-HarnessCheckResult `
            -Id 'scenario-expectation' `
            -Category 'scenario' `
            -Status 'fail' `
            -Required $true `
            -Message 'Harness output does not match the scenario expectation.' `
            -StartedAt $expectedStartedAt `
            -Output ($expectedErrors -join [Environment]::NewLine)
    }
}

$runFinishedAt = Get-Date
$overallStatus = Get-HarnessOverallStatus -Checks $checks
$summary = [PSCustomObject][ordered]@{
    pass = @($checks | Where-Object { $_.status -eq 'pass' }).Count
    warn = @($checks | Where-Object { $_.status -eq 'warn' }).Count
    skip = @($checks | Where-Object { $_.status -eq 'skip' }).Count
    fail = @($checks | Where-Object { $_.status -eq 'fail' }).Count
}

$report = [PSCustomObject][ordered]@{
    schemaVersion = 1
    runId = [guid]::NewGuid().ToString()
    startedAt = $runStartedAt.ToUniversalTime().ToString('o')
    finishedAt = $runFinishedAt.ToUniversalTime().ToString('o')
    mode = $Mode
    status = $overallStatus
    durationMs = [long][Math]::Max(
        0,
        [Math]::Round(($runFinishedAt - $runStartedAt).TotalMilliseconds)
    )
    task = $taskSummary
    checks = @($checks)
    summary = $summary
}

$resolvedReportPath = Resolve-HarnessPath `
    -BasePath $repositoryRoot `
    -RelativePath $ReportPath
$reportDirectory = Split-Path $resolvedReportPath -Parent

if (-not (Test-Path -LiteralPath $reportDirectory -PathType Container)) {
    [System.IO.Directory]::CreateDirectory($reportDirectory) | Out-Null
}

$utf8WithoutBom = New-Object System.Text.UTF8Encoding($false)
$reportJson = $report | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText($resolvedReportPath, $reportJson, $utf8WithoutBom)

$displayStatus = $overallStatus.ToUpperInvariant()
Write-Host "[Harness] Status: $displayStatus (pass=$($summary.pass), warn=$($summary.warn), skip=$($summary.skip), fail=$($summary.fail))"
Write-Host "[Harness] Report: $resolvedReportPath"

foreach ($check in @($checks | Where-Object { $_.status -eq 'warn' })) {
    Write-Warning "[$($check.id)] $($check.message)"
}

foreach ($check in @($checks | Where-Object { $_.status -eq 'fail' })) {
    [Console]::Error.WriteLine("[$($check.id)] $($check.message)")
    if (-not [string]::IsNullOrWhiteSpace([string]$check.output)) {
        [Console]::Error.WriteLine([string]$check.output)
    }
}

if ($overallStatus -eq 'fail') {
    exit 1
}

exit 0
