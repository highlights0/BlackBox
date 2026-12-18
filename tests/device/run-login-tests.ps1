param(
    [Parameter(Mandatory = $true)][string]$Sdk,
    [Parameter(Mandatory = $true)][string]$Jdk,
    [Parameter(Mandatory = $true)][string]$Apk
)

$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path "$PSScriptRoot/../..").Path
$testDir = "$repo/build/tests/login-device"
$classes = "$repo/Bcore/build/intermediates/javac/debug/classes"
$androidJar = "$Sdk/platforms/android-28/android.jar"
$d8Jar = "$Sdk/build-tools/30.0.3/lib/d8.jar"
$apkPath = (Resolve-Path $Apk).Path
New-Item -ItemType Directory -Force "$testDir/classes", "$testDir/dex" | Out-Null

& "$Jdk/bin/javac.exe" -encoding UTF-8 -source 8 -target 8 `
    -cp "$androidJar;$classes" -d "$testDir/classes" `
    "$PSScriptRoot/AttributionSourceCompatTest.java" "$PSScriptRoot/QueryBroadcastReceiversTest.java" `
    "$PSScriptRoot/AccountSettingsStoreTest.java" "$PSScriptRoot/AccountSettingsObserversTest.java" `
    "$PSScriptRoot/PackageManagerListTest.java"
if ($LASTEXITCODE -ne 0) { throw 'Compile the debug APK first; login test compilation failed.' }

$testClasses = Get-ChildItem "$testDir/classes" -Filter '*.class' | Select-Object -ExpandProperty FullName
& "$Jdk/bin/java.exe" -cp $d8Jar com.android.tools.r8.D8 --lib $androidJar `
    --classpath $classes --min-api 21 --output "$testDir/dex" $testClasses
if ($LASTEXITCODE -ne 0) { throw 'D8 failed.' }

& adb push "$testDir/dex/classes.dex" /data/local/tmp/blackbox-login-tests.dex
if ($LASTEXITCODE -ne 0) { throw 'Could not push the device tests.' }
& adb push $apkPath /data/local/tmp/blackbox-login-tests.apk
if ($LASTEXITCODE -ne 0) { throw 'Could not push the APK.' }
foreach ($entry in @('AttributionSourceCompatTest', 'QueryBroadcastReceiversTest', 'AccountSettingsStoreTest', 'AccountSettingsObserversTest', 'PackageManagerListTest')) {
    & adb shell "CLASSPATH=/data/local/tmp/blackbox-login-tests.dex:/data/local/tmp/blackbox-login-tests.apk app_process /system/bin $entry"
    if ($LASTEXITCODE -ne 0) { throw "$entry failed." }
}
