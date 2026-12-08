<#
.SYNOPSIS
    Automated Windows build script for NEXUS Controller:
    1. Builds NexusVirtualHidBridge.dll (CMake + MSVC, optional libvirtualhid SDK)
    2. Publishes self-contained .NET 8 NexusReceiver.exe (win-x64)
    3. Builds Inno Setup installer (if ISCC.exe is installed)
    4. Builds Android Debug and Release APKs (if Android SDK & Gradle are installed)
#>
param(
    [string]$LibVirtualHidPrefix = "",
    [switch]$SkipAndroid
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path "$PSScriptRoot\.."
$DistDir = Join-Path $RepoRoot "dist"
New-Item -ItemType Directory -Force -Path "$DistDir\windows", "$DistDir\android" | Out-Null

Write-Host "=== [1/4] Building C++ Virtual HID Bridge ===" -ForegroundColor Cyan
$NativeSrc = Join-Path $RepoRoot "windows\NexusReceiver\VirtualGamepad\native"
$NativeBuild = Join-Path $NativeSrc "build"
$CmakeArgs = @("-S", $NativeSrc, "-B", $NativeBuild, "-A", "x64")
if ($LibVirtualHidPrefix -ne "") {
    $CmakeArgs += "-DCMAKE_PREFIX_PATH=$LibVirtualHidPrefix"
}
cmake @CmakeArgs
cmake --build $NativeBuild --config Release

Write-Host "=== [2/4] Publishing Windows NEXUS Receiver (.NET 8 win-x64) ===" -ForegroundColor Cyan
$Csproj = Join-Path $RepoRoot "windows\NexusReceiver\NexusReceiver.csproj"
dotnet publish $Csproj -c Release -r win-x64 --self-contained true /p:PublishSingleFile=false -o "$DistDir\windows\NexusReceiver"

$BridgeDll = Join-Path $NativeBuild "Release\NexusVirtualHidBridge.dll"
if (Test-Path $BridgeDll) {
    Copy-Item $BridgeDll "$DistDir\windows\NexusReceiver\" -Force
}

Write-Host "=== [3/4] Building Windows Installer (Inno Setup) ===" -ForegroundColor Cyan
$Iscc = Get-Command iscc -ErrorAction SilentlyContinue
if ($Iscc) {
    iscc (Join-Path $RepoRoot "windows\NexusReceiver\Installer\NexusReceiver.iss")
} else {
    Write-Warning "Inno Setup (iscc) not found in PATH. Portable EXE bundle is ready in dist\windows\NexusReceiver."
}

if (-not $SkipAndroid) {
    Write-Host "=== [4/4] Building Android Debug & Release APKs ===" -ForegroundColor Cyan
    Push-Location (Join-Path $RepoRoot "android")
    gradle assembleDebug assembleRelease
    Copy-Item "app\build\outputs\apk\debug\*.apk" "$DistDir\android\" -Force
    Copy-Item "app\build\outputs\apk\release\*.apk" "$DistDir\android\" -Force
    Pop-Location
}

Write-Host "=== NEXUS Controller Build Complete! Outputs in $DistDir ===" -ForegroundColor Green
