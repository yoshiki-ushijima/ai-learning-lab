param(
    [string]$Python = "python"
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$VenvRoot = Join-Path $RepoRoot ".venv-formal"
$VenvPython = Join-Path $VenvRoot "Scripts\python.exe"
$Requirements = Join-Path $RepoRoot "requirements-formal.txt"

if (-not (Test-Path $VenvPython)) {
    Write-Output "Creating $VenvRoot"
    & $Python -m venv $VenvRoot
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to create the formal verification virtual environment."
    }
}

Write-Output "Installing $Requirements"
& $VenvPython -m pip install --disable-pip-version-check -r $Requirements
if ($LASTEXITCODE -ne 0) {
    throw "Failed to install formal verification dependencies."
}

$Version = (& $VenvPython -c "import z3; print(z3.get_version_string())").Trim()
if ($LASTEXITCODE -ne 0) {
    throw "Failed to import z3 from $VenvPython."
}
if ($Version -ne "5.0.0") {
    throw "Expected z3-solver 5.0.0.0 (Z3 $Version)."
}

Write-Output "formal verification environment: $VenvPython"
Write-Output "Z3: $Version"
Write-Output "run: pwsh -File ./scripts/verify-formal.ps1"
