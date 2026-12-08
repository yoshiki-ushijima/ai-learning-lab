param()

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$VenvPython = Join-Path $RepoRoot ".venv-formal\Scripts\python.exe"
$Verifier = Join-Path $RepoRoot "scripts\verify-login-formal.py"
$Evidence = "docs/設計書/テスト設計/ログイン/形式モデル検査/formal-verification.json"

if (-not (Test-Path $VenvPython)) {
    throw "Formal verification environment is missing. Run ./scripts/setup-formal-verification.ps1 first."
}

$Version = (& $VenvPython -c "import z3; print(z3.get_version_string())").Trim()
if ($LASTEXITCODE -ne 0) {
    throw "Failed to import z3 from $VenvPython."
}
if ($Version -ne "5.0.0") {
    throw "Expected Z3 5.0.0 via z3-solver 5.0.0.0, found $Version."
}

Push-Location $RepoRoot
try {
    & $VenvPython $Verifier --json $Evidence
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
