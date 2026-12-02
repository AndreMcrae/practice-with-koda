$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$SourceRoot = Join-Path $ProjectRoot "src\main\java"
$ResourceRoot = Join-Path $ProjectRoot "src\main\resources"
$ClassesRoot = Join-Path $ProjectRoot "build\classes"
$TempRoot = Join-Path $ProjectRoot "build\tmp"
$JdkRoot = Get-ChildItem "C:\Program Files\Java" -Directory -Filter "jdk-*" -ErrorAction SilentlyContinue |
  Sort-Object Name |
  Select-Object -First 1 -ExpandProperty FullName
if (-not $JdkRoot) { throw "A full JDK 17 or newer is required." }
$Javac = Join-Path $JdkRoot "bin\javac.exe"
$Java = Join-Path $JdkRoot "bin\java.exe"
New-Item -ItemType Directory -Force -Path $ClassesRoot, $TempRoot | Out-Null
$env:TEMP = $TempRoot
$env:TMP = $TempRoot
$Sources = Get-ChildItem -Path $SourceRoot -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
& $Javac --release 17 -encoding UTF-8 -d $ClassesRoot $Sources
if ($LASTEXITCODE -ne 0) { throw "Java compilation failed." }
& $Java -cp "$ClassesRoot;$ResourceRoot" com.practicewithkoda.Main
