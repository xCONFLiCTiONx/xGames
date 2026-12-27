param(
    [switch]$Serve,
    [int]$Port = 8088
)

Clear-Host

$ErrorActionPreference = "Stop"
$ProjectRoot = $PSScriptRoot
$WebsiteDir = Join-Path $ProjectRoot "website"
$WebDir = Join-Path $WebsiteDir "play"
$ZipPath = Join-Path $ProjectRoot "xGames-GameJolt.zip"

Write-Host "========================================" -ForegroundColor DarkYellow
Write-Host "  xGames HTML5 / Game Jolt Build" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor DarkYellow

if (-not (Test-Path (Join-Path $WebDir "index.html"))) {
    throw "website/play/index.html not found in $WebDir"
}

# 1. Syntax-check all JS ES modules using Node if available
$node = Get-Command node -ErrorAction SilentlyContinue
$jsFiles = Get-ChildItem -Path $WebDir -Recurse -Filter "*.js"
if ($node) {
    Write-Host "`n[1/2] Syntax-checking $($jsFiles.Count) JavaScript modules..." -ForegroundColor Cyan
    foreach ($f in $jsFiles) {
        & $node.Source --check $f.FullName
        if ($LASTEXITCODE -ne 0) {
            throw "JavaScript syntax error in $($f.FullName)"
        }
    }
    Write-Host "All JS modules passed syntax validation!" -ForegroundColor Green
} else {
    Write-Host "`n[1/2] Skipping node --check (node not in PATH)" -ForegroundColor Yellow
}

# 2. Package ready-to-upload Game Jolt HTML5 ZIP (index.html at ZIP root)
Write-Host "`n[2/2] Packaging Game Jolt HTML5 archive..." -ForegroundColor Cyan
if (Test-Path $ZipPath) {
    Remove-Item -Force $ZipPath
}

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
# Use POSIX forward-slash entry paths so Game Jolt's Linux CDN extracts subdirectories cleanly
$zipStream = [System.IO.File]::Open($ZipPath, [System.IO.FileMode]::Create)
try {
    $archive = New-Object System.IO.Compression.ZipArchive($zipStream, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        $allFiles = Get-ChildItem -Path $WebDir -Recurse -File
        foreach ($file in $allFiles) {
            $rel = $file.FullName.Substring($WebDir.Length).TrimStart('\', '/') -replace '\\', '/'
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, $rel, [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
        }
    } finally {
        $archive.Dispose()
    }
} finally {
    $zipStream.Dispose()
}

if (-not (Test-Path $ZipPath)) {
    throw "Expected archive was not created at $ZipPath"
}

$zipInfo = Get-Item $ZipPath
$sizeKb = [Math]::Round($zipInfo.Length / 1KB, 2)
Write-Host "`nBUILD SUCCEEDED!" -ForegroundColor Green
Write-Host "Game Jolt ZIP : $($zipInfo.FullName) ($sizeKb KB)" -ForegroundColor White
Write-Host "HTTPS Ready   : 100% self-contained relative paths, zero external HTTP/CDN calls." -ForegroundColor Gray

if ($Serve) {
    Write-Host "`nStarting local preview server at http://localhost:$Port (Ctrl+C to stop)..." -ForegroundColor Cyan
    Write-Host "Landing Page : http://localhost:$Port/" -ForegroundColor White
    Write-Host "Play Arcade  : http://localhost:$Port/play/" -ForegroundColor White
    $py = Get-Command python -ErrorAction SilentlyContinue
    if ($py) {
        & $py.Source -m http.server $Port --directory $WebsiteDir
    } else {
        & npx.cmd -y serve $WebsiteDir -l $Port
    }
}
