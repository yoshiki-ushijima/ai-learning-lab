param()

$ErrorActionPreference = 'Stop'
$MavenArguments = @($args)
if ($MavenArguments.Count -eq 0) {
    $MavenArguments = @('-B', '-ntp', 'clean', 'test')
}
elseif ($MavenArguments -notcontains 'test' -and $MavenArguments -notcontains 'verify' -and $MavenArguments -notcontains 'package' -and -not ($MavenArguments | Where-Object { $_ -match '^[\w.-]+:[\w.-]+(:[\w.-]+)?$' })) {
    $MavenArguments += 'test'
}

$repoRoot = Split-Path -Parent $PSScriptRoot
$backendPath = Join-Path $repoRoot 'backend'
$usedDrives = @(Get-PSDrive -PSProvider FileSystem | ForEach-Object { $_.Name })
$driveLetter = @('Z', 'Y', 'X', 'W', 'V', 'U', 'T', 'S', 'R', 'Q', 'P', 'O', 'N', 'M') |
    Where-Object { $_ -notin $usedDrives } |
    Select-Object -First 1

if (-not $driveLetter) {
    throw 'No free drive letter is available for the Maven path alias.'
}

$drive = "${driveLetter}:"
& subst.exe $drive $repoRoot
if ($LASTEXITCODE -ne 0) {
    throw "Could not create temporary drive alias $drive."
}

try {
    Push-Location (Join-Path $drive '\backend')
    try {
        & mvn @MavenArguments
        if ($LASTEXITCODE -ne 0) {
            throw "Maven exited with code $LASTEXITCODE."
        }

        $hasPitGoal = $MavenArguments | Where-Object { $_ -match 'pitest-maven:mutationCoverage' }
        $runsCoverage = $MavenArguments | Where-Object { $_ -in @('test', 'verify', 'package') }
        # DB専用実行など、意図的にJaCoCoを無効化した場合はレポート生成を要求しない。
        $jacocoSkipped = @($MavenArguments | Where-Object { $_ -match '^-Djacoco\.skip=(true|1)$' }).Count -gt 0
        if (-not $hasPitGoal -and $runsCoverage -and -not $jacocoSkipped) {
            foreach ($report in @(
                    (Join-Path $backendPath 'target/jacoco.exec'),
                    (Join-Path $backendPath 'target/site/jacoco/index.html'),
                    (Join-Path $backendPath 'target/site/jacoco/jacoco.xml')
                )) {
                if (-not (Test-Path -LiteralPath $report -PathType Leaf)) {
                    throw "Expected JaCoCo output was not generated: $report"
                }
            }
        }
    }
    finally {
        Pop-Location
    }
}
finally {
    & subst.exe $drive /d
    if ($LASTEXITCODE -ne 0) {
        Write-Warning "Could not remove temporary drive alias $drive."
    }
}
