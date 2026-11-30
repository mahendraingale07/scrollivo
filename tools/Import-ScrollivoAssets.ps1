# Copies the supplied Scrollivo design assets into the Android project (originals are never modified).
# Run from the project root:  powershell -ExecutionPolicy Bypass -File .\tools\Import-ScrollivoAssets.ps1
param([string]$Source = "E:\Projects\Documents\Scrollivo\Scrollivo_Assets_V1")

$dest = Join-Path $PSScriptRoot "..\app\src\main\res\drawable-nodpi"
New-Item -ItemType Directory -Force $dest | Out-Null

$expected = @(
  "illustrations\brain_sleeping.png","illustrations\brain_awake.png","illustrations\brain_meditating.png","illustrations\brain_crowned.png",
  "illustrations\analytics_growth.png","illustrations\pause_hand.png","illustrations\goal_target.png","illustrations\privacy_shield.png",
  "icons\scrollivo_mark.png"
)
foreach ($rel in $expected) {
  $src = Join-Path $Source $rel
  if (Test-Path $src) {
    $name = ([IO.Path]::GetFileName($rel)).ToLower()
    Copy-Item $src (Join-Path $dest $name) -Force
    Write-Host "copied  $rel"
  } else { Write-Warning "missing $rel (the app falls back to a placeholder for it)" }
}
Write-Host "`nOther assets in the folder (not used yet):"
Get-ChildItem $Source -Recurse -Include *.png | Where-Object { $_.FullName -notmatch "android\\" } | ForEach-Object { $_.FullName.Substring($Source.Length+1) } |
  Where-Object { $expected -notcontains $_ } | ForEach-Object { Write-Host "  $_" }
