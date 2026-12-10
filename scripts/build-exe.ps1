# fat jar -> jpackage app-image (JRE 포함). 결과: dist\table_extract\table_extract.exe
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-17*" | Select-Object -First 1
    if (-not $jdk) { throw "JDK 17 not found. Set JAVA_HOME." }
    $env:JAVA_HOME = $jdk.FullName
}

# build.gradle 의 version = 'x.y.z' 를 exe 버전으로 사용
$ver = '0.0.0'
$m = Select-String -Path "$root\build.gradle" -Pattern "^\s*version\s*=\s*'([\d\.]+)'" | Select-Object -First 1
if ($m) { $ver = $m.Matches[0].Groups[1].Value }

& .\gradlew.bat shadowJar --no-daemon -q
if ($LASTEXITCODE -ne 0) { throw "gradle build failed" }

# 현재 버전의 jar 만 입력으로 쓴다. build\libs 에 옛 버전 jar 가 남아 있어도 섞이지 않게 별도 폴더로 복사한다.
$jar = Get-Item "build\libs\table_extract-$ver.jar" -ErrorAction Stop
$inputDir = Join-Path $root "build\jpackage-input"
if (Test-Path $inputDir) { Remove-Item $inputDir -Recurse -Force }
New-Item -ItemType Directory $inputDir | Out-Null
Copy-Item $jar.FullName $inputDir
if (Test-Path dist) { Remove-Item dist -Recurse -Force }

# 아이콘이 없으면 앱이 직접 그려서 만든다 (packaging\app.ico)
if (-not (Test-Path "$root\packaging\app.ico")) {
    & "$env:JAVA_HOME\bin\java.exe" -jar $jar.FullName --gen-icons "$root\packaging"
}

& "$env:JAVA_HOME\bin\jpackage.exe" `
    --type app-image `
    --name table_extract `
    --input $inputDir `
    --main-jar $jar.Name `
    --main-class kr.tableextract.Main `
    --dest dist `
    --icon "$root\packaging\app.ico" `
    --java-options "-Dfile.encoding=UTF-8" `
    --java-options "-Xmx768m" `
    --vendor "table_extract" `
    --description "HWP 표 → Excel 변환기" `
    --copyright "table_extract" `
    --app-version $ver
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }
Write-Host "OK ($ver): dist\table_extract\table_extract.exe"
