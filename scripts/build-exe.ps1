# fat jar -> jpackage app-image (JRE 포함). 결과: dist\table_extract\table_extract.exe
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-17*" | Select-Object -First 1
    if (-not $jdk) { throw "JDK 17 not found. Set JAVA_HOME." }
    $env:JAVA_HOME = $jdk.FullName
}

& .\gradlew.bat shadowJar --no-daemon -q
if ($LASTEXITCODE -ne 0) { throw "gradle build failed" }

$jar = Get-ChildItem build\libs -Filter "table_extract-*.jar" | Select-Object -First 1
if (Test-Path dist) { Remove-Item dist -Recurse -Force }
& "$env:JAVA_HOME\bin\jpackage.exe" `
    --type app-image `
    --name table_extract `
    --input build\libs `
    --main-jar $jar.Name `
    --main-class kr.tableextract.Main `
    --dest dist `
    --java-options "-Dfile.encoding=UTF-8" `
    --java-options "-Xmx512m" `
    --vendor "table_extract" `
    --app-version 0.1.0
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }
Write-Host "OK: dist\table_extract\table_extract.exe"
