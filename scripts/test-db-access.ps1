$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$postgresBin = if ($env:POSTGRES_BIN) {
    $env:POSTGRES_BIN
}
else {
    'C:\Program Files\PostgreSQL\19\bin'
}
$initdb = Join-Path $postgresBin 'initdb.exe'
$pgCtl = Join-Path $postgresBin 'pg_ctl.exe'
$createUser = Join-Path $postgresBin 'createuser.exe'
$createDatabase = Join-Path $postgresBin 'createdb.exe'

foreach ($executable in @($initdb, $pgCtl, $createUser, $createDatabase)) {
    if (-not (Test-Path $executable)) {
        throw "Required PostgreSQL executable was not found: $executable. Set POSTGRES_BIN to the PostgreSQL bin directory."
    }
}

$portListener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
$portListener.Start()
$port = ([System.Net.IPEndPoint]$portListener.LocalEndpoint).Port
$portListener.Stop()

$testRoot = Join-Path ([System.IO.Path]::GetTempPath()) ("ai-learning-lab-postgres-" + [guid]::NewGuid().ToString('N'))
$dataDirectory = Join-Path $testRoot 'data'
$logFile = Join-Path $testRoot 'postgres.log'
$databaseStarted = $false
$requiredVariables = @(
    'SPRING_DATASOURCE_URL',
    'SPRING_DATASOURCE_USERNAME',
    'SPRING_DATASOURCE_PASSWORD'
)
$previousValues = @{}

foreach ($name in $requiredVariables) {
    $previousValues[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}

try {
    New-Item -ItemType Directory -Path $testRoot | Out-Null

    & $initdb -D $dataDirectory -U postgres --auth-local=trust --auth-host=trust --encoding=UTF8 --locale=C --no-instructions
    if ($LASTEXITCODE -ne 0) {
        throw "PostgreSQL initdb failed with exit code $LASTEXITCODE."
    }

    $serverOptions = "-h 127.0.0.1 -p $port -c listen_addresses=127.0.0.1"
    & $pgCtl -D $dataDirectory -l $logFile -o $serverOptions -w start
    if ($LASTEXITCODE -ne 0) {
        throw "Temporary PostgreSQL server failed to start. See temporary server log at $logFile."
    }
    $databaseStarted = $true

    & $createUser -h 127.0.0.1 -p $port -U postgres ai_learning_lab_test
    if ($LASTEXITCODE -ne 0) {
        throw "Temporary PostgreSQL test role creation failed with exit code $LASTEXITCODE."
    }

    & $createDatabase -h 127.0.0.1 -p $port -U postgres -O ai_learning_lab_test ai_learning_lab_test
    if ($LASTEXITCODE -ne 0) {
        throw "Temporary PostgreSQL test database creation failed with exit code $LASTEXITCODE."
    }

    & (Join-Path $PSScriptRoot 'init-db.ps1') -Server '127.0.0.1' -Port $port -Database 'ai_learning_lab_test' -Username 'ai_learning_lab_test' -Profile 'test'
    if ($LASTEXITCODE -ne 0) {
        throw "Database schema and seed initialization failed with exit code $LASTEXITCODE."
    }

    $env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$port/ai_learning_lab_test"
    $env:SPRING_DATASOURCE_USERNAME = 'ai_learning_lab_test'
    $env:SPRING_DATASOURCE_PASSWORD = ''

    Push-Location $repoRoot
    try {
        # DB専用の実行では認証クラスの試験を走らせないため、接続試験と混同しないようカバレッジゲートを止める。
        & (Join-Path $PSScriptRoot 'test-backend.ps1') '-Dtest=DataAccessTest,UserCredentialRepositoryTest,AuthHttpIntegrationTest' '-Drun.db.tests=true' '-Djacoco.skip=true'
        if ($LASTEXITCODE -ne 0) {
            throw "Maven PostgreSQL-backed DataAccess tests failed with exit code $LASTEXITCODE."
        }
    }
    finally {
        Pop-Location
    }
}
finally {
    if ($databaseStarted) {
        & $pgCtl -D $dataDirectory -m immediate -w stop
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "Could not cleanly stop the temporary PostgreSQL server. Remove $testRoot after confirming the process has exited."
        }
    }

    foreach ($name in $requiredVariables) {
        $previousValue = $previousValues[$name]
        if ($null -eq $previousValue) {
            Remove-Item "Env:$name" -ErrorAction SilentlyContinue
        }
        else {
            [Environment]::SetEnvironmentVariable($name, $previousValue, 'Process')
        }
    }

    if (-not (Test-Path (Join-Path $testRoot 'data\postmaster.pid'))) {
        Remove-Item $testRoot -Recurse -Force -ErrorAction SilentlyContinue
    }
}