param(
    [string]$Server = '127.0.0.1',
    [int]$Port = 5432,
    [string]$Database = 'ai_learning_lab',
    [string]$Username = 'postgres',
    [ValidateSet('local', 'test', 'none')]
    [string]$Profile = 'local',
    [switch]$SchemaOnly
)

$ErrorActionPreference = 'Stop'

# 概要: users のスキーマを事前適用し、プロファイル別の開発・試験データを投入する。
# How: psql の ON_ERROR_STOP で途中失敗を止め、投入SQLは ON CONFLICT で冪等にする。
$repoRoot = Split-Path -Parent $PSScriptRoot
$postgresBin = if ($env:POSTGRES_BIN) { $env:POSTGRES_BIN } else { 'C:\Program Files\PostgreSQL\19\bin' }
$psql = Join-Path $postgresBin 'psql.exe'
if (-not (Test-Path $psql)) {
    throw "psql was not found: $psql. Set POSTGRES_BIN to the PostgreSQL bin directory."
}

$schemaFile = Join-Path $repoRoot 'db/schema/users.sql'
$dataFile = switch ($Profile) {
    'local' { Join-Path $repoRoot 'db/data/users_local.sql' }
    'test' { Join-Path $repoRoot 'db/data/users_test.sql' }
    default { $null }
}

if (-not (Test-Path $schemaFile)) { throw "Schema file was not found: $schemaFile" }
if (-not $SchemaOnly -and $dataFile -and -not (Test-Path $dataFile)) {
    throw "Seed file was not found: $dataFile"
}

$psqlArguments = @(
    '-h', $Server,
    '-p', $Port,
    '-U', $Username,
    '-d', $Database,
    '-w',
    '-v', 'ON_ERROR_STOP=1',
    '-f', $schemaFile
)

$previousClientEncoding = $env:PGCLIENTENCODING
$env:PGCLIENTENCODING = 'UTF8'
try {
    & $psql @psqlArguments
    if ($LASTEXITCODE -ne 0) { throw "Schema application failed with exit code $LASTEXITCODE." }

    if (-not $SchemaOnly -and $dataFile) {
        $seedArguments = @($psqlArguments[0..5]) + @('-v', 'ON_ERROR_STOP=1', '-f', $dataFile)
        & $psql @seedArguments
        if ($LASTEXITCODE -ne 0) { throw "Seed application failed with exit code $LASTEXITCODE." }
    }
}
finally {
    if ($null -eq $previousClientEncoding) {
        Remove-Item Env:PGCLIENTENCODING -ErrorAction SilentlyContinue
    }
    else {
        $env:PGCLIENTENCODING = $previousClientEncoding
    }
}