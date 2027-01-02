Set-StrictMode -Version 2.0

function Resolve-HarnessPath {
    param(
        [Parameter(Mandatory)]
        [string] $BasePath,

        [Parameter(Mandatory)]
        [string] $RelativePath
    )

    if ([System.IO.Path]::IsPathRooted($RelativePath)) {
        return [System.IO.Path]::GetFullPath($RelativePath)
    }

    $path = $BasePath
    $segments = @($RelativePath -split '[\\/]+' | Where-Object { $_ -ne '' })

    foreach ($segment in $segments) {
        $path = Join-Path $path $segment
    }

    return [System.IO.Path]::GetFullPath($path)
}

function New-HarnessCheckResult {
    param(
        [Parameter(Mandatory)]
        [string] $Id,

        [Parameter(Mandatory)]
        [string] $Category,

        [Parameter(Mandatory)]
        [ValidateSet('pass', 'warn', 'skip', 'fail')]
        [string] $Status,

        [Parameter(Mandatory)]
        [bool] $Required,

        [Parameter(Mandatory)]
        [string] $Message,

        [Parameter(Mandatory)]
        [datetime] $StartedAt,

        [string] $Output = ''
    )

    $finishedAt = Get-Date
    $durationMilliseconds = [long][Math]::Max(
        0,
        [Math]::Round(($finishedAt - $StartedAt).TotalMilliseconds)
    )

    return [PSCustomObject][ordered]@{
        id = $Id
        category = $Category
        status = $Status
        required = $Required
        message = $Message
        startedAt = $StartedAt.ToUniversalTime().ToString('o')
        finishedAt = $finishedAt.ToUniversalTime().ToString('o')
        durationMs = $durationMilliseconds
        output = $Output
    }
}

function Get-HarnessPropertyValue {
    param(
        [Parameter(Mandatory)]
        [object] $InputObject,

        [Parameter(Mandatory)]
        [string] $PropertyName
    )

    $property = $InputObject.PSObject.Properties[$PropertyName]
    if ($null -eq $property) {
        return $null
    }

    Write-Output -NoEnumerate $property.Value
}
