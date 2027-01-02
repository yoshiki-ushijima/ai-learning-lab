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

function Get-NestedJsonValue {
    param(
        [Parameter(Mandatory)]
        [object] $InputObject,

        [Parameter(Mandatory)]
        [string] $PropertyPath
    )

    $current = $InputObject

    foreach ($segment in @($PropertyPath -split '\.')) {
        if ($null -eq $current) {
            return $null
        }

        $property = $current.PSObject.Properties[$segment]
        if ($null -eq $property) {
            return $null
        }

        $current = $property.Value
    }

    return $current
}

function ConvertTo-HarnessOutput {
    param(
        [object[]] $Lines
    )

    if ($Lines.Count -eq 0) {
        return ''
    }

    $selectedLines = @($Lines | ForEach-Object { $_.ToString() })
    $maximumLines = 400

    if ($selectedLines.Count -gt $maximumLines) {
        $omittedCount = $selectedLines.Count - $maximumLines
        $selectedLines = @(
            "... $omittedCount earlier line(s) omitted ..."
        ) + @($selectedLines | Select-Object -Last $maximumLines)
    }

    $text = $selectedLines -join [Environment]::NewLine
    $maximumLength = 100000

    if ($text.Length -gt $maximumLength) {
        return '... earlier output omitted ...' + [Environment]::NewLine +
            $text.Substring($text.Length - $maximumLength)
    }

    return $text
}

function Resolve-HarnessExecutable {
    param(
        [Parameter(Mandatory)]
        [string] $CommandName
    )

    $commandCandidates = @(
        Get-Command -Name $CommandName -All -ErrorAction SilentlyContinue
    )

    if ($commandCandidates.Count -eq 0) {
        return $CommandName
    }

    if ([System.IO.Path]::DirectorySeparatorChar -eq '\') {
        $nativeCommand = $commandCandidates |
            Where-Object {
                $_.CommandType -eq 'Application' -and
                [System.IO.Path]::GetExtension($_.Source) -ieq '.cmd'
            } |
            Select-Object -First 1

        if ($null -ne $nativeCommand) {
            return [string]$nativeCommand.Source
        }
    }

    $nativeCommand = $commandCandidates |
        Where-Object { $_.CommandType -eq 'Application' } |
        Select-Object -First 1

    if ($null -ne $nativeCommand) {
        return [string]$nativeCommand.Source
    }

    return $CommandName
}

foreach ($check in @($Configuration.commands)) {
    $startedAt = Get-Date
    $id = [string]$check.id
    $required = [bool]$check.required
    $whenCommand = Get-HarnessPropertyValue -InputObject $check -PropertyName 'whenCommand'
    $whenPath = Get-HarnessPropertyValue -InputObject $check -PropertyName 'whenPath'
    $whenJsonProperty = Get-HarnessPropertyValue `
        -InputObject $check `
        -PropertyName 'whenJsonProperty'

    if (-not [bool]$check.enabled) {
        New-HarnessCheckResult `
            -Id $id `
            -Category 'verification' `
            -Status 'skip' `
            -Required $required `
            -Message "Check is disabled in the harness configuration." `
            -StartedAt $startedAt
        continue
    }

    if ($null -ne $whenCommand) {
        $availableCommand = Get-Command -Name ([string]$whenCommand) -ErrorAction SilentlyContinue
        if ($null -eq $availableCommand) {
            New-HarnessCheckResult `
                -Id $id `
                -Category 'verification' `
                -Status 'skip' `
                -Required $required `
                -Message "Optional command is not installed: $whenCommand" `
                -StartedAt $startedAt
            continue
        }
    }

    if ($null -ne $whenPath) {
        $conditionPath = Resolve-HarnessPath `
            -BasePath $RepositoryRoot `
            -RelativePath ([string]$whenPath)

        if (-not (Test-Path -LiteralPath $conditionPath)) {
            New-HarnessCheckResult `
                -Id $id `
                -Category 'verification' `
                -Status 'skip' `
                -Required $required `
                -Message "Project file is not present yet: $whenPath" `
                -StartedAt $startedAt
            continue
        }
    }

    if ($null -ne $whenJsonProperty) {
        $jsonPath = Resolve-HarnessPath `
            -BasePath $RepositoryRoot `
            -RelativePath ([string]$whenJsonProperty.path)

        if (-not (Test-Path -LiteralPath $jsonPath -PathType Leaf)) {
            New-HarnessCheckResult `
                -Id $id `
                -Category 'verification' `
                -Status 'skip' `
                -Required $required `
                -Message "Project manifest is not present yet: $($whenJsonProperty.path)" `
                -StartedAt $startedAt
            continue
        }

        try {
            $json = Get-Content -LiteralPath $jsonPath -Encoding UTF8 -Raw | ConvertFrom-Json
            $propertyValue = Get-NestedJsonValue `
                -InputObject $json `
                -PropertyPath ([string]$whenJsonProperty.property)
        }
        catch {
            New-HarnessCheckResult `
                -Id $id `
                -Category 'verification' `
                -Status 'fail' `
                -Required $required `
                -Message "Could not read project manifest: $($whenJsonProperty.path)" `
                -StartedAt $startedAt `
                -Output $_.Exception.Message
            continue
        }

        if ($null -eq $propertyValue) {
            New-HarnessCheckResult `
                -Id $id `
                -Category 'verification' `
                -Status 'skip' `
                -Required $required `
                -Message "Required property is not configured: $($whenJsonProperty.property)" `
                -StartedAt $startedAt
            continue
        }
    }

    $workingDirectory = Resolve-HarnessPath `
        -BasePath $RepositoryRoot `
        -RelativePath ([string]$check.workingDirectory)

    if (-not (Test-Path -LiteralPath $workingDirectory -PathType Container)) {
        New-HarnessCheckResult `
            -Id $id `
            -Category 'verification' `
            -Status 'fail' `
            -Required $required `
            -Message "Working directory is missing: $($check.workingDirectory)" `
            -StartedAt $startedAt
        continue
    }

    $commandOutput = @()
    $exitCode = 0
    $locationChanged = $false

    try {
        Push-Location -LiteralPath $workingDirectory
        $locationChanged = $true
        $global:LASTEXITCODE = 0
        $argumentList = @($check.arguments | ForEach-Object { [string]$_ })
        $resolvedExecutable = Resolve-HarnessExecutable `
            -CommandName ([string]$check.executable)
        $commandOutput = @(& $resolvedExecutable @argumentList 2>&1)
        $exitCode = $LASTEXITCODE
    }
    catch {
        $exitCode = 1
        $commandOutput = @($_.Exception.Message)
    }
    finally {
        if ($locationChanged) {
            Pop-Location
        }
    }

    $output = ConvertTo-HarnessOutput -Lines $commandOutput

    if ($exitCode -eq 0) {
        New-HarnessCheckResult `
            -Id $id `
            -Category 'verification' `
            -Status 'pass' `
            -Required $required `
            -Message "$($check.title) completed successfully." `
            -StartedAt $startedAt `
            -Output $output
    }
    else {
        New-HarnessCheckResult `
            -Id $id `
            -Category 'verification' `
            -Status 'fail' `
            -Required $required `
            -Message "$($check.title) failed with exit code $exitCode." `
            -StartedAt $startedAt `
            -Output $output
    }
}
