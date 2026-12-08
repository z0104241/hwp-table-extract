# 결과 xlsx 를 Excel(COM)로 열어 PDF 로 내보낸다 (개발용). 사용: xlsx2pdf.ps1 -OutDir <dir> -Files a.xlsx,b.xlsx
param([string]$OutDir, [string]$InDir)
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $OutDir | Out-Null
$xl = New-Object -ComObject Excel.Application
$xl.Visible = $false; $xl.DisplayAlerts = $false; $xl.ScreenUpdating = $false; $xl.EnableEvents = $false; $xl.Interactive = $false; $xl.AskToUpdateLinks = $false
try {
  foreach ($f in (Get-ChildItem -LiteralPath $InDir -Filter *.xlsx | ForEach-Object { $_.FullName })) {
    $full = (Resolve-Path -LiteralPath $f).Path
    $pdf = Join-Path (Resolve-Path $OutDir).Path ([IO.Path]::GetFileNameWithoutExtension($full) + '.pdf')
    try {
      $wb = $xl.Workbooks.Open($full, 0, $true)
      $wb.ExportAsFixedFormat(0, $pdf, 0, $false, $false, [Type]::Missing, [Type]::Missing, $false)
      $wb.Close($false)
      "ok   $pdf"
    } catch { "FAIL $f : $($_.Exception.Message)" }
  }
} finally { $xl.Quit(); [void][Runtime.InteropServices.Marshal]::ReleaseComObject($xl) }
