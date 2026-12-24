# Usage: .\scripts\start.ps1 [dev|test|prod]
param([ValidateSet('dev','test','prod')][string]$Env = 'dev')
. "$PSScriptRoot\lib.ps1"

if (-not (Test-Path $EnvFile)) {
  if ($Env -ne 'dev') { throw "Create $EnvFile from $EnvFile.example first." }
  Copy-Item "$EnvFile.example" $EnvFile
}
$cfg = Read-EnvFile

if ($Env -ne 'dev') {
  if ("$($cfg.JWT_SECRET)".Length -lt 32) { throw 'JWT_SECRET must be at least 32 characters.' }
  if ("$($cfg.DB_PASSWORD)".Length -lt 16) { throw 'DB_PASSWORD must be at least 16 characters.' }
  Invoke-Compose up -d --build --wait
  Write-Host "Running at $($cfg.PUBLIC_URL)"
  return
}

if (-not $cfg.JWT_SECRET) {
  $bytes = New-Object byte[] 32
  [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
  $secret = -join ($bytes | ForEach-Object { $_.ToString('x2') })
  (Get-Content $EnvFile) -replace '^JWT_SECRET=.*', "JWT_SECRET=$secret" | Set-Content $EnvFile
  $cfg = Read-EnvFile
}
foreach ($pair in $cfg.GetEnumerator()) { Set-Item "env:$($pair.Key)" $pair.Value }
New-Item -ItemType Directory -Force $Run | Out-Null
if ($cfg.SKIP_DB -ne '1') { Invoke-Compose up -d --wait }

Write-Host 'Building the API...'
Push-Location "$Root\backend"; mvn -q -B -DskipTests package; $code = $LASTEXITCODE; Pop-Location
if ($code -ne 0) { throw 'The API build failed.' }
$port = if ($cfg.DB_PORT) { $cfg.DB_PORT } else { '5432' }
$env:DB_URL = "jdbc:postgresql://localhost:$port/my365days"
$env:DB_USER = 'my365days'
$api = Start-Process java -ArgumentList '-jar', "`"$Root\backend\target\backend-0.1.0.jar`"" -PassThru -WindowStyle Hidden -RedirectStandardOutput "$Run\backend.log" -RedirectStandardError "$Run\backend.err.log"
$api.Id | Set-Content "$Run\backend.pid"
if (-not (Test-Path "$Root\web\node_modules")) { Push-Location "$Root\web"; npm ci; Pop-Location }
$web = Start-Process node -ArgumentList 'node_modules/vite/bin/vite.js', '--strictPort' -WorkingDirectory "$Root\web" -PassThru -WindowStyle Hidden -RedirectStandardOutput "$Run\web.log" -RedirectStandardError "$Run\web.err.log"
$web.Id | Set-Content "$Run\web.pid"

foreach ($i in 1..60) {
  try { Invoke-RestMethod http://localhost:8080/api/health | Out-Null; Write-Host 'Running at http://localhost:5173 (logs in .run\)'; return }
  catch { Start-Sleep 1 }
}
throw "The API did not start. See $Run\backend.log"
