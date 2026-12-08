# Windowsからプロジェクトの既存clocとWSL Pythonで機能別の事実を収集する。
param(
    [Parameter(Mandatory = $true)][string]$Spec,
    [Parameter(Mandatory = $true)][string]$Output,
    [string]$Cloc = '.tools/work-146/cloc-2.02.pl',
    [string]$Distribution = 'Ubuntu'
)
$ErrorActionPreference = 'Stop'
$root = (Get-Location).Path
$script = Join-Path $PSScriptRoot 'collect-project-metrics.py'
$linuxRoot = (& wsl.exe -d $Distribution --exec wslpath -a -u $root).Trim()
$linuxScript = (& wsl.exe -d $Distribution --exec wslpath -a -u $script).Trim()
if (-not $linuxRoot.StartsWith('/') -or -not $linuxScript.StartsWith('/')) { throw 'Cannot resolve WSL paths' }
& wsl.exe -d $Distribution --exec python3 $linuxScript --project-root $linuxRoot --spec $Spec --cloc $Cloc --output $Output
exit $LASTEXITCODE
