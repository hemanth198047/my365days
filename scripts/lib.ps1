# Shared by start.ps1 and stop.ps1.
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
$EnvFile = "$Root\deploy\env\$Env.env"
$Run = "$Root\.run"

function Read-EnvFile {
  $values = @{}
  foreach ($line in Get-Content $EnvFile) {
    if ($line -match '^([A-Z_]+)=(.*)$') { $values[$Matches[1]] = $Matches[2] }
  }
  return $values
}

function Invoke-Compose {
  $files = if ($Env -eq 'dev') { @('-f', "$Root\deploy\compose.dev.yml") }
           else { @('-f', "$Root\deploy\compose.yml", '-f', "$Root\deploy\compose.$Env.yml") }
  docker compose -p "my365days-$Env" --env-file $EnvFile @files @args
  if ($LASTEXITCODE -ne 0) { throw 'docker compose failed' }
}
