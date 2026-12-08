# リポジトリ正本の画面品質確認Skillをグローバル環境へ同期する。
[CmdletBinding()]
param(
    [switch]$Apply,
    [switch]$Check,
    [string]$GlobalPath = (Join-Path $HOME '.agents\skills\screen-quality-facts')
)

$ErrorActionPreference = 'Stop'
if ($Apply -and $Check) { throw '-Apply と -Check は同時に指定できません。' }
$repoRoot = Split-Path -Parent $PSScriptRoot
$source = Join-Path $repoRoot '.agents\skills\screen-quality-facts'

if (-not (Test-Path -LiteralPath $source -PathType Container)) {
    throw "Skill source not found: $source"
}
if ([IO.Path]::GetFileName($source) -ne 'screen-quality-facts') {
    throw "Unexpected source path: $source"
}
$source = (Resolve-Path -LiteralPath $source).Path

function Get-SkillFiles([string]$Root) {
    Get-ChildItem -LiteralPath $Root -Recurse -File | ForEach-Object {
        $relative = [IO.Path]::GetRelativePath($Root, $_.FullName).Replace('\', '/')
        if ($relative -like '*__pycache__*' -or $relative.EndsWith('.pyc')) { return }
 [PSCustomObject]@{
            Relative = $relative
            Hash = (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash
        }
    }
}

if (-not (Test-Path -LiteralPath $GlobalPath -PathType Container)) {
    if (-not $Apply) {
        Write-Host "同期先がありません: $GlobalPath"
        Write-Host '作成するには -Apply を指定してください。'
        exit 1
    }
    New-Item -ItemType Directory -Force -Path $GlobalPath | Out-Null
}
if ([IO.Path]::GetFileName($GlobalPath) -ne 'screen-quality-facts') {
    throw "Unexpected target path: $GlobalPath"
}
$GlobalPath = (Resolve-Path -LiteralPath $GlobalPath).Path

$sourceFiles = @(Get-SkillFiles $source)
$targetFiles = @(Get-SkillFiles $GlobalPath)
$sourceMap = @{}
foreach ($file in $sourceFiles) { $sourceMap[$file.Relative] = $file.Hash }
$targetMap = @{}
foreach ($file in $targetFiles) { $targetMap[$file.Relative] = $file.Hash }

$missing = @($sourceMap.Keys | Where-Object { -not $targetMap.ContainsKey($_) } | Sort-Object)
$different = @($sourceMap.Keys | Where-Object { $targetMap.ContainsKey($_) -and $targetMap[$_] -ne $sourceMap[$_] } | Sort-Object)
$extra = @($targetMap.Keys | Where-Object { -not $sourceMap.ContainsKey($_) } | Sort-Object)

if (-not $missing -and -not $different -and -not $extra) {
    Write-Host "同期済み: $GlobalPath"
    exit 0
}

Write-Host "正本: $source"
Write-Host "同期先: $GlobalPath"
if ($missing) { Write-Host ('未同期: ' + ($missing -join ', ')) }
if ($different) { Write-Host ('内容差分: ' + ($different -join ', ')) }
if ($extra) { Write-Host ('同期先のみ: ' + ($extra -join ', ')) }

if (-not $Apply) {
    Write-Host '同期するには -Apply を指定してください。'
    exit 1
}

foreach ($relative in @($sourceMap.Keys | Sort-Object)) {
    $destination = Join-Path $GlobalPath $relative
    $parent = Split-Path -Parent $destination
    New-Item -ItemType Directory -Force -Path $parent | Out-Null
    Copy-Item -LiteralPath (Join-Path $source $relative) -Destination $destination -Force
}

$after = @(Get-SkillFiles $GlobalPath)
$afterMap = @{}
foreach ($file in $after) { $afterMap[$file.Relative] = $file.Hash }
$remaining = @($sourceMap.Keys | Where-Object { -not $afterMap.ContainsKey($_) -or $afterMap[$_] -ne $sourceMap[$_] })
if ($remaining) {
    throw ('同期後も差分が残っています: ' + ($remaining -join ', '))
}
Write-Host "同期完了: $GlobalPath"
if ($extra) { Write-Host ('同期先のみのファイルは残しました: ' + ($extra -join ', ')) }
exit 0
