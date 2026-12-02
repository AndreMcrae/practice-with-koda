$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$SourceRoot = Join-Path $ProjectRoot "src\main\java"
$ResourceRoot = Join-Path $ProjectRoot "src\main\resources"
$BuildRoot = Join-Path $ProjectRoot "build"
$ClassesRoot = Join-Path $BuildRoot "installer-classes"
$InputRoot = Join-Path $BuildRoot "installer-input"
$TempRoot = Join-Path $BuildRoot "tmp"
$OutputRoot = Join-Path $ProjectRoot "dist"

$JdkRoot = Get-ChildItem "C:\Program Files\Java" -Directory -Filter "jdk-*" -ErrorAction SilentlyContinue |
  Sort-Object Name |
  Select-Object -First 1 -ExpandProperty FullName
if (-not $JdkRoot) {
  throw "A full JDK 17 or newer is required. Set up a JDK in IntelliJ or install one from Oracle/Adoptium."
}
$Javac = Join-Path $JdkRoot "bin\javac.exe"
$Jar = Join-Path $JdkRoot "bin\jar.exe"
$Jpackage = Join-Path $JdkRoot "bin\jpackage.exe"

New-Item -ItemType Directory -Force -Path $ClassesRoot, $InputRoot, $TempRoot, $OutputRoot | Out-Null
$env:TEMP = $TempRoot
$env:TMP = $TempRoot

$Sources = Get-ChildItem -Path $SourceRoot -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
& $Javac --release 17 -encoding UTF-8 -d $ClassesRoot $Sources
if ($LASTEXITCODE -ne 0) { throw "Java compilation failed." }
& $Jar --create --file (Join-Path $InputRoot "PracticeWithKoda.jar") --main-class com.practicewithkoda.Main -C $ClassesRoot . -C $ResourceRoot .
if ($LASTEXITCODE -ne 0) { throw "Jar packaging failed." }

& $Jpackage `
  --type exe `
  --name "Practice with Koda" `
  --app-version 1.0.0 `
  --input $InputRoot `
  --main-jar "PracticeWithKoda.jar" `
  --main-class com.practicewithkoda.Main `
  --dest $OutputRoot `
  --win-menu `
  --win-shortcut

Write-Host "Installer created in $OutputRoot"
