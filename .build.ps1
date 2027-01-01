param(
    [switch]$Debug,
    [switch]$SkipTests,
    [switch]$Install,
    [switch]$Launch,
    [switch]$Run,
    [switch]$NoBuild,
    [string]$Device = ""
)

Clear-Host

$ErrorActionPreference = "Stop"
$Configuration = if ($Debug) { "Debug" } else { "Release" }
$ProjectRoot = $PSScriptRoot
$Gradlew = Join-Path $ProjectRoot "gradlew.bat"
$AppId = "com.xgames"
$MainActivity = "$AppId/.MainActivity"

if ($Run) {
    $Install = $true
    $Launch = $true
}

Write-Host "========================================" -ForegroundColor DarkYellow
Write-Host "  xGames Android Build ($Configuration)" -ForegroundColor Yellow
Write-Host "========================================" -ForegroundColor DarkYellow

function Resolve-AdbPath {
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $sdkAdb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
    if (Test-Path $sdkAdb) { return $sdkAdb }
    throw "adb.exe not found in PATH or $sdkAdb"
}

function Resolve-TargetDevice {
    param([string]$AdbPath, [string]$RequestedSerial)

    $lines = & $AdbPath devices | Where-Object { $_ -match "\tdevice$" }
    $serials = @($lines | ForEach-Object { ($_ -split "\s+")[0] })

    if ($serials.Count -eq 0) {
        throw "No online Android device or emulator detected via 'adb devices'."
    }

    if ($RequestedSerial) {
        if ($serials -notcontains $RequestedSerial) {
            throw "Requested device '$RequestedSerial' not found. Online devices: $($serials -join ', ')"
        }
        return $RequestedSerial
    }

    if ($serials.Count -gt 1) {
        Write-Host "Multiple Android devices detected; using first device '$($serials[0])'. Pass -Device <serial> to pick another: $($serials -join ', ')" -ForegroundColor Yellow
    }
    return $serials[0]
}

Push-Location $ProjectRoot
try {
    if (-not $NoBuild) {
        if (-not (Test-Path $Gradlew)) {
            throw "gradlew.bat not found at $Gradlew"
        }

        if (-not $SkipTests) {
            Write-Host "`n[1/2] Running unit tests (:app:testDebugUnitTest)..." -ForegroundColor Cyan
            & $Gradlew :app:testDebugUnitTest --no-watch-fs
            if ($LASTEXITCODE -ne 0) {
                throw "Unit tests failed with exit code $LASTEXITCODE"
            }
        }

        $assembleTask = if ($Configuration -eq "Release") { ":app:assembleRelease" } else { ":app:assembleDebug" }
        $gradleArgs = @($assembleTask, "--no-watch-fs")
        if ($Configuration -eq "Release") {
            $gradleArgs += "-PdebugSignRelease"
        }
        Write-Host "`n[2/2] Building APK ($assembleTask)..." -ForegroundColor Cyan
        & $Gradlew @gradleArgs
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed with exit code $LASTEXITCODE"
        }
    }

    $apkDir = Join-Path $ProjectRoot "app\build\outputs\apk\$($Configuration.ToLower())"
    $apkFile = Get-ChildItem -Path $apkDir -Filter "*.apk" -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $apkFile) {
        throw "Expected APK artifact not found in $apkDir"
    }

    $sizeMb = [Math]::Round($apkFile.Length / 1MB, 2)
    Write-Host "`nBUILD VERIFIED!" -ForegroundColor Green
    Write-Host "APK: $($apkFile.FullName) ($sizeMb MB)" -ForegroundColor White

    $explicit = $Install -or $Launch -or $Run -or [bool]$Device
    $adb = $null
    $targetSerial = $null
    try {
        $adb = Resolve-AdbPath
        $targetSerial = Resolve-TargetDevice -AdbPath $adb -RequestedSerial $Device
    } catch {
        if ($explicit) { throw }
        Write-Host "`nNo Android device attached — skipping install/launch." -ForegroundColor Yellow
    }

    if ($targetSerial) {
        $doInstall = $Install -or $Run -or (-not $explicit)
        $doLaunch  = $Launch -or $Run -or (-not $explicit)
        $model = (& $adb -s $targetSerial shell getprop ro.product.model 2>$null).Trim()
        Write-Host "`nTarget device: $targetSerial $(if ($model) { "($model)" })" -ForegroundColor Cyan

        if ($doInstall) {
            Write-Host "Installing APK..." -ForegroundColor Cyan
            & $adb -s $targetSerial install -r $apkFile.FullName
            if ($LASTEXITCODE -ne 0) {
                throw "adb install failed with exit code $LASTEXITCODE"
            }
            Write-Host "Installed successfully!" -ForegroundColor Green
        }

        if ($doLaunch) {
            Write-Host "Launching $MainActivity..." -ForegroundColor Cyan
            & $adb -s $targetSerial shell am start -n $MainActivity -a android.intent.action.MAIN -c android.intent.category.LAUNCHER
            if ($LASTEXITCODE -ne 0) {
                throw "adb am start failed with exit code $LASTEXITCODE"
            }
            Write-Host "Launched xGames on $targetSerial!" -ForegroundColor Green
        }
    }
}
catch {
    Write-Host "`nBUILD FAILED: $_" -ForegroundColor Red
    exit 1
}
finally {
    Pop-Location
}
