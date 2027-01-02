[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [string] $RepositoryRoot,

    [Parameter(Mandatory)]
    [object] $Configuration
)

Set-StrictMode -Version 2.0
$ErrorActionPreference = 'Stop'

. (Join-Path (Join-Path (Split-Path $PSScriptRoot -Parent) 'lib') 'Harness.Common.ps1')

foreach ($item in @($Configuration.requiredPaths)) {
    $startedAt = Get-Date
    $fullPath = Resolve-HarnessPath -BasePath $RepositoryRoot -RelativePath ([string]$item.path)
    $kind = [string]$item.kind
    $exists = $false

    if ($kind -eq 'file') {
        $exists = Test-Path -LiteralPath $fullPath -PathType Leaf
    }
    elseif ($kind -eq 'directory') {
        $exists = Test-Path -LiteralPath $fullPath -PathType Container
    }

    if ($exists) {
        New-HarnessCheckResult `
            -Id ([string]$item.id) `
            -Category 'preflight' `
            -Status 'pass' `
            -Required $true `
            -Message ([string]$item.description) `
            -StartedAt $startedAt
    }
    else {
        New-HarnessCheckResult `
            -Id ([string]$item.id) `
            -Category 'preflight' `
            -Status 'fail' `
            -Required $true `
            -Message "Required $kind is missing: $($item.path)" `
            -StartedAt $startedAt
    }
}

foreach ($reference in @($Configuration.referencePaths)) {
    $startedAt = Get-Date
    $fullPath = Resolve-HarnessPath -BasePath $RepositoryRoot -RelativePath ([string]$reference.path)

    if (Test-Path -LiteralPath $fullPath) {
        New-HarnessCheckResult `
            -Id ([string]$reference.id) `
            -Category 'reference' `
            -Status 'pass' `
            -Required $false `
            -Message "Referenced document exists: $($reference.path)" `
            -StartedAt $startedAt
    }
    else {
        New-HarnessCheckResult `
            -Id ([string]$reference.id) `
            -Category 'reference' `
            -Status 'warn' `
            -Required $false `
            -Message "Referenced document is missing: $($reference.path) ($($reference.referencedBy))" `
            -StartedAt $startedAt
    }
}

foreach ($csvDefinition in @($Configuration.csvFiles)) {
    $startedAt = Get-Date
    $fullPath = Resolve-HarnessPath -BasePath $RepositoryRoot -RelativePath ([string]$csvDefinition.path)

    if (-not (Test-Path -LiteralPath $fullPath -PathType Leaf)) {
        New-HarnessCheckResult `
            -Id ([string]$csvDefinition.id) `
            -Category 'data-format' `
            -Status 'fail' `
            -Required $true `
            -Message "CSV file is missing: $($csvDefinition.path)" `
            -StartedAt $startedAt
        continue
    }

    $firstLine = Get-Content -LiteralPath $fullPath -Encoding UTF8 -TotalCount 1
    $actualColumns = @(
        ([string]$firstLine).TrimStart([char]0xFEFF).Split(',')
    )
    $expectedColumns = @($csvDefinition.expectedColumns | ForEach-Object { [string]$_ })
    $headersMatch = ($actualColumns -join "`n") -eq ($expectedColumns -join "`n")

    if ($headersMatch) {
        New-HarnessCheckResult `
            -Id ([string]$csvDefinition.id) `
            -Category 'data-format' `
            -Status 'pass' `
            -Required $true `
            -Message "CSV columns match the repository contract: $($csvDefinition.path)" `
            -StartedAt $startedAt
    }
    else {
        New-HarnessCheckResult `
            -Id ([string]$csvDefinition.id) `
            -Category 'data-format' `
            -Status 'fail' `
            -Required $true `
            -Message "CSV columns do not match the repository contract: $($csvDefinition.path)" `
            -StartedAt $startedAt `
            -Output "Expected: $($expectedColumns -join ',')`nActual: $($actualColumns -join ',')"
    }
}

foreach ($stackExpectation in @($Configuration.stackExpectations)) {
    $startedAt = Get-Date
    $fullPath = Resolve-HarnessPath -BasePath $RepositoryRoot -RelativePath ([string]$stackExpectation.path)

    if (-not (Test-Path -LiteralPath $fullPath -PathType Leaf)) {
        New-HarnessCheckResult `
            -Id ([string]$stackExpectation.id) `
            -Category 'design-contract' `
            -Status 'fail' `
            -Required $true `
            -Message "Stack source is missing: $($stackExpectation.path)" `
            -StartedAt $startedAt
        continue
    }

    $content = Get-Content -LiteralPath $fullPath -Encoding UTF8 -Raw
    $missingTerms = @(
        $stackExpectation.expectedTerms |
            Where-Object { $content -notlike "*$_*" }
    )

    if ($missingTerms.Count -eq 0) {
        New-HarnessCheckResult `
            -Id ([string]$stackExpectation.id) `
            -Category 'design-contract' `
            -Status 'pass' `
            -Required $true `
            -Message "Development stack matches the design source: $($stackExpectation.path)" `
            -StartedAt $startedAt
    }
    else {
        New-HarnessCheckResult `
            -Id ([string]$stackExpectation.id) `
            -Category 'design-contract' `
            -Status 'fail' `
            -Required $true `
            -Message "Development stack terms are missing from: $($stackExpectation.path)" `
            -StartedAt $startedAt `
            -Output "Missing: $($missingTerms -join ', ')"
    }
}
