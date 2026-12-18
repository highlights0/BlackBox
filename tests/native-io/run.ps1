param(
    [string]$SourceFile,
    [string]$OutputDirectory,
    [string]$VcTools,
    [string]$WindowsSdk,
    [string]$SdkVersion
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (!$VcTools) {
    $vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio\Installer\vswhere.exe'
    if (!(Test-Path -LiteralPath $vswhere)) { throw 'Install MSVC C++ build tools or pass -VcTools' }
    $vs = & $vswhere -latest -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
    if (!$vs) { throw 'MSVC C++ build tools not found; pass -VcTools' }
    $VcTools = (Get-ChildItem -LiteralPath (Join-Path $vs 'VC\Tools\MSVC') -Directory |
        Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1).FullName
}
if (!$WindowsSdk) { $WindowsSdk = Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10' }
if (!$SdkVersion) {
    $SdkVersion = (Get-ChildItem -LiteralPath (Join-Path $WindowsSdk 'Include') -Directory |
        Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'ucrt') } |
        Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1).Name
}
if (!$SourceFile) { $SourceFile = Join-Path $root 'Bcore\src\main\cpp\IO.cpp' }
if (!$OutputDirectory) { $OutputDirectory = Join-Path $root 'build\native-io-tests' }
$out = [IO.Path]::GetFullPath($OutputDirectory)
New-Item -ItemType Directory -Force -Path $out | Out-Null
$source = [IO.File]::ReadAllText((Resolve-Path -LiteralPath $SourceFile).Path)
$function = [regex]::Match($source, '(?s)char \*replace\(.*?(?=\r?\nconst char \*IO::redirectPath)')
if (!$function.Success) { throw 'Could not extract the production replacement function' }
[IO.File]::WriteAllText((Join-Path $out 'path-replacement-under-test.h'), $function.Value)
$oldInclude = $env:INCLUDE
$oldLib = $env:LIB
$oldPath = $env:PATH
try {
    $env:INCLUDE = "$VcTools\include;$WindowsSdk\Include\$SdkVersion\ucrt;$WindowsSdk\Include\$SdkVersion\shared;$WindowsSdk\Include\$SdkVersion\um"
    $env:LIB = "$VcTools\lib\x64;$WindowsSdk\Lib\$SdkVersion\ucrt\x64;$WindowsSdk\Lib\$SdkVersion\um\x64"
    $env:PATH = "$VcTools\bin\Hostx64\x64;$oldPath"
    $exe = Join-Path $out 'PathReplacementTest.exe'
    & "$VcTools\bin\Hostx64\x64\cl.exe" /nologo /EHsc /std:c++14 /W4 /WX /D_CRT_SECURE_NO_WARNINGS `
        "/I$out" "/Fe:$exe" "/Fo:$out\PathReplacementTest.obj" `
        (Join-Path $PSScriptRoot 'PathReplacementTest.cpp')
    if ($LASTEXITCODE -ne 0) { throw "Native test compilation failed: $LASTEXITCODE" }
    & $exe
    if ($LASTEXITCODE -ne 0) { throw "Native path test failed: $LASTEXITCODE" }
} finally {
    $env:INCLUDE = $oldInclude
    $env:LIB = $oldLib
    $env:PATH = $oldPath
}
