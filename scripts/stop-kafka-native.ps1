# Stop the native Kafka process started by start-kafka-native.ps1
$ErrorActionPreference = "Continue"

$RootDir = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$PidFile = Join-Path $RootDir ".kafka\kafka.pid"

if (Test-Path $PidFile) {
  $ExistingPid = Get-Content $PidFile
  Write-Host "==> Stopping Kafka (pid $ExistingPid)..."
  try {
    Stop-Process -Id $ExistingPid -Force -ErrorAction Stop
  } catch {
    Write-Host "Process already stopped."
  }
  # Also stop child java kafka processes started from this project when possible
  Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -match 'kafka\.Kafka' -and $_.CommandLine -match [regex]::Escape($RootDir) } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
  Remove-Item $PidFile -Force -ErrorAction SilentlyContinue
  Write-Host "Kafka stopped."
} else {
  Write-Host "No Kafka pid file found ($PidFile). Nothing to stop."
}
