# Start Apache Kafka locally in KRaft mode (no Docker / no virtualization required).
$ErrorActionPreference = "Stop"

$RootDir = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$KafkaVersion = if ($env:KAFKA_VERSION) { $env:KAFKA_VERSION } else { "3.7.2" }
$ScalaVersion = if ($env:SCALA_VERSION) { $env:SCALA_VERSION } else { "2.13" }
$DistName = "kafka_${ScalaVersion}-${KafkaVersion}"
$InstallDir = Join-Path $RootDir ".kafka\$DistName"
$DownloadUrl = "https://archive.apache.org/dist/kafka/${KafkaVersion}/${DistName}.tgz"
$DataDir = Join-Path $RootDir ".kafka\data"
$PidFile = Join-Path $RootDir ".kafka\kafka.pid"
$LogFile = Join-Path $RootDir ".kafka\kafka.log"
$PropFile = Join-Path $RootDir ".kafka\server.properties"
$KafkaHome = Join-Path $RootDir ".kafka"

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
  Write-Error "Java is required. Install JDK 17+ and ensure 'java' is on PATH."
}

New-Item -ItemType Directory -Force -Path $KafkaHome | Out-Null

if (-not (Test-Path $InstallDir)) {
  Write-Host "==> Downloading Apache Kafka $KafkaVersion (one-time)..."
  $Tgz = Join-Path $KafkaHome "$DistName.tgz"
  Invoke-WebRequest -Uri $DownloadUrl -OutFile $Tgz
  tar -xzf $Tgz -C $KafkaHome
  Remove-Item $Tgz
}

if (Test-Path $PidFile) {
  $ExistingPid = Get-Content $PidFile
  try {
    Get-Process -Id $ExistingPid -ErrorAction Stop | Out-Null
    Write-Host "Kafka already running (pid $ExistingPid). Bootstrap: localhost:9092"
    exit 0
  } catch {
    Remove-Item $PidFile -Force
  }
}

Copy-Item (Join-Path $InstallDir "config\kraft\server.properties") $PropFile -Force
$props = Get-Content $PropFile
$props = $props | ForEach-Object {
  if ($_ -match '^advertised\.listeners=') { 'advertised.listeners=PLAINTEXT://localhost:9092' }
  elseif ($_ -match '^log\.dirs=') { "log.dirs=$($DataDir -replace '\\','/')" }
  else { $_ }
}
if (-not ($props | Where-Object { $_ -match '^advertised\.listeners=' })) {
  $props += 'advertised.listeners=PLAINTEXT://localhost:9092'
}
$props | Set-Content $PropFile

if (-not (Test-Path $DataDir)) {
  Write-Host "==> Formatting KRaft storage..."
  $clusterId = & (Join-Path $InstallDir "bin\windows\kafka-storage.bat") random-uuid
  & (Join-Path $InstallDir "bin\windows\kafka-storage.bat") format -t $clusterId -c $PropFile
}

Write-Host "==> Starting Kafka on localhost:9092 ..."
$startScript = Join-Path $InstallDir "bin\windows\kafka-server-start.bat"
$proc = Start-Process -FilePath $startScript -ArgumentList "`"$PropFile`"" -RedirectStandardOutput $LogFile -RedirectStandardError $LogFile -PassThru -WindowStyle Hidden
Set-Content -Path $PidFile -Value $proc.Id

$topicsBat = Join-Path $InstallDir "bin\windows\kafka-topics.bat"
for ($i = 1; $i -le 60; $i++) {
  & $topicsBat --bootstrap-server localhost:9092 --list 2>$null | Out-Null
  if ($LASTEXITCODE -eq 0) {
    Write-Host "Kafka is ready at localhost:9092"
    Write-Host "Logs: $LogFile"
    Write-Host "Stop with: powershell -File .\scripts\stop-kafka-native.ps1"
    Write-Host ""
    Write-Host "Watch messages (instead of Kafka UI):"
    Write-Host "  $($InstallDir)\bin\windows\kafka-console-consumer.bat --bootstrap-server localhost:9092 --topic order-events --from-beginning"
    exit 0
  }
  Start-Sleep -Seconds 1
}

Write-Error "Kafka did not become ready. See $LogFile"
