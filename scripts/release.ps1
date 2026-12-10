# 배포 zip 을 만들고 GitHub 릴리스로 올린다.
#   사용: $env:GH_TOKEN = '<토큰>'; powershell -File scripts\release.ps1 [-Notes 'text' | -NotesFile path] [-SkipBuild] [-DryRun]
#   - 토큰은 환경 변수로만 받는다(파일/저장소에 남기지 않음). 필요 권한: 이 저장소의 Contents: Read and write
#   - 버전은 build.gradle 의 version = 'x.y.z'. 태그 vX.Y.Z, 첨부 table_extract.zip + table_extract.zip.sha256 (이름에 버전을 넣지 않음)
#   - 올리기 전에 코드를 push 해 둘 것(태그는 원격 main 의 최신 커밋에 만들어진다).
param(
    [string]$Notes = '',
    [string]$NotesFile = '',
    [switch]$SkipBuild,
    [switch]$DryRun
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$repo = 'z0104241/hwp-table-extract'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

$m = Select-String -Path "$root\build.gradle" -Pattern "^\s*version\s*=\s*'([\d\.]+)'" | Select-Object -First 1
if (-not $m) { throw 'build.gradle 에서 version 을 찾을 수 없습니다' }
$ver = $m.Matches[0].Groups[1].Value
$tag = "v$ver"
$name = "table_extract_$tag.zip"          # 로컬 파일 이름
$assetName = "table_extract.zip"            # 릴리스 첨부 이름(버전 없이 고정 → .../releases/latest/download/table_extract.zip 으로 항상 최신을 받을 수 있음)

if (-not $SkipBuild) {
    & powershell -NoProfile -ExecutionPolicy Bypass -File "$root\scripts\build-exe.ps1"
    if ($LASTEXITCODE -ne 0) { throw 'build-exe 실패' }
}
if (-not (Test-Path "$root\dist\table_extract\table_extract.exe")) { throw 'dist\table_extract\table_extract.exe 가 없습니다' }

# zip: 실행 중 파일 잠금을 피하려고 임시 폴더로 복사한 뒤 압축 (압축 파일 안의 최상위 폴더 = table_extract)
New-Item -ItemType Directory -Force "$root\release" | Out-Null
$zip = "$root\release\$name"
$stage = Join-Path $env:TEMP ('te_rel_' + [guid]::NewGuid().ToString('N'))
robocopy "$root\dist\table_extract" "$stage\table_extract" /E /NFL /NDL /NJH /NJS /NP | Out-Null
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path "$stage\table_extract" -DestinationPath $zip
Remove-Item $stage -Recurse -Force
$sha = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLower()
$shaFile = "$zip.sha256"
[IO.File]::WriteAllText($shaFile, "$sha  $assetName`n", (New-Object Text.UTF8Encoding($false)))
Write-Host ("zip: {0} ({1:N1} MB)  sha256={2}" -f $zip, ((Get-Item $zip).Length / 1MB), $sha)

if ($NotesFile) { $Notes = Get-Content -Raw -Encoding UTF8 $NotesFile }
if (-not $Notes) { $Notes = "table_extract $tag" }
if ($DryRun) { Write-Host 'DryRun: 업로드하지 않음'; return }

if (-not $env:GH_TOKEN) { throw '환경 변수 GH_TOKEN 이 필요합니다' }
$h = @{ Authorization = "Bearer $($env:GH_TOKEN)"; Accept = 'application/vnd.github+json'; 'User-Agent' = 'hwp-table-extract-release' }

# 같은 태그의 릴리스가 있으면 중단(덮어쓰기 방지)
try {
    $ex = Invoke-RestMethod -Headers $h -Uri "https://api.github.com/repos/$repo/releases/tags/$tag"
    throw "릴리스 $tag 가 이미 있습니다: $($ex.html_url)"
} catch {
    if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -ne 404) { throw }
    if (-not $_.Exception.Response) { throw }
}

$body = @{ tag_name = $tag; target_commitish = 'main'; name = "table_extract $tag"; body = $Notes; draft = $false; prerelease = $false } | ConvertTo-Json
$rel = Invoke-RestMethod -Method Post -Headers $h -Uri "https://api.github.com/repos/$repo/releases" -Body ([Text.Encoding]::UTF8.GetBytes($body)) -ContentType 'application/json; charset=utf-8'
Write-Host "릴리스 생성: $($rel.html_url)"

foreach ($f in @($zip, $shaFile)) {
    $fn = if ($f.EndsWith(".zip")) { $assetName } else { "$assetName.sha256" }
    $ct = if ($f.EndsWith('.zip')) { 'application/zip' } else { 'text/plain' }
    $u = "https://uploads.github.com/repos/$repo/releases/$($rel.id)/assets?name=$([uri]::EscapeDataString($fn))"
    Invoke-RestMethod -Method Post -Headers $h -Uri $u -InFile $f -ContentType $ct | Out-Null
    Write-Host "업로드: $fn"
}
Write-Host "완료: $($rel.html_url)"
