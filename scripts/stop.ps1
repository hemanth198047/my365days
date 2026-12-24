# Usage: .\scripts\stop.ps1 [dev|test|prod]. Data volumes are kept.
param([ValidateSet('dev','test','prod')][string]$Env = 'dev')
. "$PSScriptRoot\lib.ps1"
if (-not (Test-Path $EnvFile)) { Write-Host "Nothing to stop: $EnvFile does not exist."; return }
$cfg = Read-EnvFile
if ($Env -eq 'dev') {
  foreach ($service in 'web', 'backend') {
    $pidFile = "$Run\$service.pid"
    if (Test-Path -LiteralPath $pidFile) {
      Stop-Process -Id (Get-Content $pidFile) -ErrorAction SilentlyContinue
      Remove-Item -LiteralPath $pidFile
      Write-Host "Stopped $service"
    }
  }
  if ($cfg.SKIP_DB -ne '1') { Invoke-Compose stop }
} else {
  Invoke-Compose down
}
