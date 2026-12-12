$ErrorActionPreference = 'Stop'
$workDir = Join-Path $PSScriptRoot '.download'
New-Item -ItemType Directory -Force $workDir | Out-Null
$archive = Join-Path $workDir 'libxray-android.zip'
Invoke-WebRequest 'https://github.com/XTLS/libXray/releases/download/v26.11.9/libxray-android.zip' -OutFile $archive
$expected = '1B1AA12124A7112AF983A6CEA74C77F27AADC6B650ACF3C5A57019619BA9FA48'
if ((Get-FileHash $archive -Algorithm SHA256).Hash -ne $expected) { throw 'libXray archive hash mismatch' }
Expand-Archive -LiteralPath $archive -DestinationPath $workDir -Force
$aar = Join-Path $workDir 'libxray-android/libXray.aar'
$libDir = Join-Path $PSScriptRoot 'extensions/extension/libs'
New-Item -ItemType Directory -Force $libDir | Out-Null
Copy-Item $aar (Join-Path $libDir 'libXray.aar') -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($aar)
try {
 foreach ($abi in @('arm64-v8a','armeabi-v7a','x86','x86_64')) {
  $entry = $zip.GetEntry("jni/$abi/libgojni.so")
  if (!$entry) { throw "Missing ABI $abi" }
  $dir = Join-Path $PSScriptRoot "patches/src/main/resources/xray/$abi"
  New-Item -ItemType Directory -Force $dir | Out-Null
  [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, (Join-Path $dir 'libgojni.so'), $true)
 }
} finally { $zip.Dispose() }
Write-Output 'libXray ready. Run .\gradlew.bat :patches:buildAndroid.'
