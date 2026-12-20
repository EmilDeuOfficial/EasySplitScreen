# Builds every Minecraft version of one family and merges the jars into one:
#   versions/v<modVersion>/EasySplitScreen_<modVersion>_<family>.jar
# Usage: tools/merge-universal.ps1 -Family 26.x        (or 1.21.x)
param(
    [Parameter(Mandatory = $true)][ValidateSet('26.x', '1.21.x')][string]$Family,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

$families = @{
    '26.x'   = @('26.1', '26.1.1', '26.1.2', '26.2', '26.3', '26.4', '26.4.1')
    '1.21.x' = @('1.21', '1.21.1', '1.21.2', '1.21.3', '1.21.4', '1.21.5', '1.21.6', '1.21.7', '1.21.8', '1.21.9', '1.21.10', '1.21.11')
}
$versions = $families[$Family]

$modVersion = (Select-String -Path "$root/stonecutter.properties.toml" -Pattern '^\s*(?:mod\.)?version\s*=\s*"([^"]+)"' | Select-Object -First 1).Matches[0].Groups[1].Value

# Gradle needs Java 25 itself; it picks the Java 21 toolchain for 1.21.x on its own.
$jdk25 = "$env:USERPROFILE\.jdks\openjdk-25.0.1"
if (Test-Path "$jdk25\bin\java.exe") { $env:JAVA_HOME = $jdk25 }
$java = "$env:JAVA_HOME\bin\java.exe"

if (-not $SkipBuild) {
    $tasks = $versions | ForEach-Object { ":${_}:build" }
    & "$root\gradlew.bat" @tasks --console=plain -q
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed" }
}

$cache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
function Find-Jar([string]$group, [string]$name) {
    (Get-ChildItem -Path "$cache\$group" -Recurse -Filter $name | Select-Object -First 1).FullName
}
$classpath = @(
    (Find-Jar 'org.ow2.asm' 'asm-9.10.1.jar'),
    (Find-Jar 'org.ow2.asm' 'asm-commons-9.10.1.jar'),
    (Find-Jar 'org.ow2.asm' 'asm-tree-9.10.1.jar'),
    (Find-Jar 'com.google.code.gson' 'gson-2.13.2.jar')
) -join ';'

$out = "$root\versions\v$modVersion\EasySplitScreen_${modVersion}_$Family.jar"
$inputs = $versions | ForEach-Object { "$_=$root\versions\$_\build\libs\EasySplitScreen-$modVersion+$_.jar" }
& $java -cp $classpath "$root\tools\Merge.java" --out $out --version $modVersion @inputs
if ($LASTEXITCODE -ne 0) { throw "Merge failed" }
