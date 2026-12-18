param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$out = Join-Path $root 'build\ui-tests'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$javac = if ($JavaHome) { Join-Path $JavaHome 'bin\javac.exe' } else { 'javac' }
$java = if ($JavaHome) { Join-Path $JavaHome 'bin\java.exe' } else { 'java' }
& $javac --release 8 -encoding UTF-8 -Xlint:all,-options -classpath $out -d $out `
    (Join-Path $root 'app\src\main\java\top\niunaijun\blackboxa\view\main\UserSpaceIds.java') `
    (Join-Path $root 'Bcore\src\main\java\top\niunaijun\blackbox\core\config\ModuleScopeRules.java') `
    (Join-Path $PSScriptRoot 'UserSpaceIdsTest.java') (Join-Path $PSScriptRoot 'ModuleScopeRulesTest.java')
if ($LASTEXITCODE -ne 0) { throw "javac failed: $LASTEXITCODE" }
& $java -cp $out UserSpaceIdsTest
if ($LASTEXITCODE -ne 0) { throw "UI model tests failed: $LASTEXITCODE" }
& $java -cp $out ModuleScopeRulesTest
if ($LASTEXITCODE -ne 0) { throw "Module scope rule tests failed: $LASTEXITCODE" }
