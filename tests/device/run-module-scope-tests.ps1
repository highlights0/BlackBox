param(
    [Parameter(Mandatory=$true)][string]$Sdk,
    [Parameter(Mandatory=$true)][string]$Jdk,
    [Parameter(Mandatory=$true)][string]$Apk,
    [Parameter(Mandatory=$true)][string]$Serial
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$out = Join-Path $root 'build\tests\module-scope-device'
$classes = Join-Path $root 'Bcore\build\intermediates\javac\debug\classes'
$androidJar = Join-Path $Sdk 'platforms\android-28\android.jar'
New-Item -ItemType Directory -Force -Path "$out/classes", "$out/dex" | Out-Null
& "$Jdk/bin/javac.exe" -source 8 -target 8 -encoding UTF-8 -cp "$androidJar;$classes" -d "$out/classes" "$PSScriptRoot/ModuleScopeStoreTest.java"
if ($LASTEXITCODE -ne 0) { throw 'Scope test compilation failed' }
& "$Jdk/bin/java.exe" -cp "$Sdk/build-tools/30.0.3/lib/d8.jar" com.android.tools.r8.D8 --lib $androidJar --classpath $classes --min-api 21 --output "$out/dex" "$out/classes/ModuleScopeStoreTest.class"
if ($LASTEXITCODE -ne 0) { throw 'D8 scope test compilation failed' }
& "$Sdk/platform-tools/adb.exe" -s $Serial push "$out/dex/classes.dex" /data/local/tmp/blackbox-scope-tests.dex
if ($LASTEXITCODE -ne 0) { throw 'Could not push scope tests' }
& "$Sdk/platform-tools/adb.exe" -s $Serial push (Resolve-Path -LiteralPath $Apk).Path /data/local/tmp/blackbox-scope-tests.apk
if ($LASTEXITCODE -ne 0) { throw 'Could not push test APK' }
& "$Sdk/platform-tools/adb.exe" -s $Serial shell 'CLASSPATH=/data/local/tmp/blackbox-scope-tests.dex:/data/local/tmp/blackbox-scope-tests.apk app_process /system/bin ModuleScopeStoreTest'
if ($LASTEXITCODE -ne 0) { throw 'Scope persistence test failed' }
