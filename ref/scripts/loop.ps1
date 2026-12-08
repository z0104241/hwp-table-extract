# Dev loop: hwp -> xlsx (cli) -> preview PNG per sheet (Java2D, NO Excel, no popups) -> side-by-side comparison PNG (original preview | result sheets)
# usage: loop.ps1 [-Filter 'T-0822-03-0*'] [-Out ref\run1]   (ASCII only: PowerShell 5.1 reads BOM-less files as ANSI)
param([string]$Filter = '*', [string]$Out = 'ref\run')
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
Set-Location d:\project\table_extract
& .\gradlew.bat -q shadowJar 2>&1 | Out-Null
if (Test-Path $Out) { Remove-Item $Out -Recurse -Force }
New-Item -ItemType Directory -Force "$Out\xlsx","$Out\png","$Out\cmp" | Out-Null
$hwps = Get-ChildItem data -Filter "$Filter.hwp" | ForEach-Object { $_.FullName }
$jar = (Get-ChildItem build\libs -Filter 'table_extract-*.jar' | Sort-Object Name -Descending | Select-Object -First 1).FullName
$log = & "$env:JAVA_HOME\bin\java.exe" -jar $jar --cli "$Out\xlsx" @hwps
"converted: " + @($log).Count + "  non-done lines: " + @($log | Where-Object { $_ -notmatch '\| tables=' }).Count
& "$env:JAVA_HOME\bin\java.exe" -cp $jar kr.tableextract.tools.XlsxPreview "$Out\xlsx" "$Out\png" | Where-Object { $_ -match 'FAIL' }
$R = (Resolve-Path ref).Path; $O = (Resolve-Path $Out).Path
& .\gradlew.bat -p ref\dev -q run --args="$R\prv $O\png $O\cmp 2 80" | Out-Null
"compare images: " + (Get-ChildItem "$Out\cmp" -Filter *.png).Count + " -> $Out\cmp"
