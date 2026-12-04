import type { CollectorApp, CollectorValues } from './api';

export type InstallValues = CollectorValues & { serverToken: string };

export type InstallStep = { title: string; code: string };

export type InstallMethod = {
  name: string;
  note: string;
  findProblem: (apps: CollectorApp[]) => string;
  createSteps: (collector: InstallValues) => InstallStep[];
};

export const INSTALL_METHODS: InstallMethod[] = [
  {
    name: 'Docker Compose',
    note: '앱이 있는 PC에서 실행해 주세요. Windows에서는 PowerShell을 써 주세요.',
    findProblem: findMixedPaths,
    createSteps: createComposeSteps,
  },
  {
    name: 'Docker',
    note: '앱이 있는 PC에서 실행해 주세요. Windows에서는 PowerShell을 써 주세요.',
    findProblem: findMixedPaths,
    createSteps: createDockerSteps,
  },
  {
    name: 'Kubernetes',
    note:
      '로그 폴더는 파드가 아니라 노드의 경로예요. PC 이름은 노드 이름으로 정해져요. ' +
      '없는 폴더는 root 소유로 만들어지니, 앱이 root로 실행되지 않으면 미리 만들어 두세요. ' +
      '사내 레지스트리를 쓰면 이미지를 올리고 image만 바꿔 주세요.',
    findProblem: findWindowsPath,
    createSteps: createKubernetesSteps,
  },
  {
    name: 'Linux',
    note:
      'Docker 없이 설치해요. systemd를 쓰는 64비트(x64) Linux에서 root로 붙여 넣어 주세요. ' +
      '수집기 로그는 journalctl -u monitor-collector로 볼 수 있어요.',
    findProblem: findWindowsPath,
    createSteps: createLinuxSteps,
  },
  {
    name: 'Windows',
    note:
      'Docker 없이 설치해요. 64비트 Windows에서 관리자 Windows PowerShell에 붙여 넣어 주세요. ' +
      '수집기 로그는 C:\\monitor-collector\\collector.log에 남아요.',
    findProblem: findLinuxPath,
    createSteps: createWindowsSteps,
  },
];

function isWindowsPath({ logDir }: CollectorApp) {
  return /^[A-Za-z]:/.test(logDir);
}

function findWindowsPath(apps: CollectorApp[]) {
  const app = apps.find(isWindowsPath);
  if (app) {
    return `${app.name}의 로그 폴더(${app.logDir})가 Windows 경로라서 이 방법으로 설치할 수 없어요.`;
  }
  return '';
}

function findLinuxPath(apps: CollectorApp[]) {
  const app = apps.find((candidate) => !isWindowsPath(candidate));
  if (app) {
    return `${app.name}의 로그 폴더(${app.logDir})가 Linux 경로라서 이 방법으로 설치할 수 없어요.`;
  }
  return '';
}

function findMixedPaths(apps: CollectorApp[]) {
  if (findWindowsPath(apps) && findLinuxPath(apps)) {
    return '로그 폴더에 Windows 경로와 Linux 경로가 섞여 있어요. 한 PC의 경로만 적어 주세요.';
  }
  return '';
}

function createImageStep({ serverUrl, apps }: CollectorValues): InstallStep {
  let curl = 'curl';
  if (apps.some(isWindowsPath)) {
    curl = 'curl.exe';
  }
  return {
    title: '이미지 받기',
    code: `${curl} -fO "${serverUrl}/downloads/collector.tar.gz"
docker load -i collector.tar.gz`,
  };
}

function createComposeSteps(collector: InstallValues): InstallStep[] {
  const volumes = collector.apps.map(
    ({ name, logDir }) => `      - type: bind
        source: '${logDir}'
        target: '/logs/${name}'
        read_only: true`,
  );
  const file = `name: monitor-collector

services:
  collector:
    image: monitor-collector:latest
    restart: unless-stopped
    environment:
      SERVER_URL: '${collector.serverUrl}'
      SERVER_TOKEN: '${collector.serverToken}'
      HOST_NAME: '${collector.name}'
      LOG_CHARSET: '${collector.logCharset}'
      TZ: '${collector.timeZone}'
    volumes:
${volumes.join('\n')}`;
  return [
    createImageStep(collector),
    { title: 'docker-compose.yml 파일로 저장', code: file },
    { title: '실행', code: 'docker compose up -d' },
  ];
}

function createDockerSteps(collector: InstallValues): InstallStep[] {
  const run = [
    'docker run -d --name monitor-collector --restart unless-stopped',
    `-e "SERVER_URL=${collector.serverUrl}"`,
    `-e "SERVER_TOKEN=${collector.serverToken}"`,
    `-e "HOST_NAME=${collector.name}"`,
    `-e "LOG_CHARSET=${collector.logCharset}"`,
    `-e "TZ=${collector.timeZone}"`,
    ...collector.apps.map(
      ({ name, logDir }) => `--mount "type=bind,source=${logDir},target=/logs/${name},readonly"`,
    ),
    'monitor-collector',
  ];
  return [
    createImageStep(collector),
    { title: '다시 설치할 때만: 기존 수집기 지우기', code: 'docker rm -f monitor-collector' },
    { title: '실행', code: run.join(' ') },
  ];
}

function createKubernetesSteps(collector: InstallValues): InstallStep[] {
  const mounts = collector.apps.map(
    ({ name }, index) => `            - name: logs-${index}
              mountPath: '/logs/${name}'
              readOnly: true`,
  );
  const volumes = collector.apps.map(
    ({ logDir }, index) => `        - name: logs-${index}
          hostPath:
            path: '${logDir}'
            type: DirectoryOrCreate`,
  );
  const file = `apiVersion: v1
kind: Secret
metadata:
  name: monitor-collector
stringData:
  server-token: '${collector.serverToken}'
---
apiVersion: apps/v1
kind: DaemonSet
metadata:
  name: monitor-collector
spec:
  selector:
    matchLabels:
      app: monitor-collector
  template:
    metadata:
      labels:
        app: monitor-collector
    spec:
      containers:
        - name: collector
          image: monitor-collector:latest
          imagePullPolicy: IfNotPresent
          env:
            - name: SERVER_URL
              value: '${collector.serverUrl}'
            - name: SERVER_TOKEN
              valueFrom:
                secretKeyRef:
                  name: monitor-collector
                  key: server-token
            - name: HOST_NAME
              valueFrom:
                fieldRef:
                  fieldPath: spec.nodeName
            - name: LOG_CHARSET
              value: '${collector.logCharset}'
            - name: TZ
              value: '${collector.timeZone}'
          volumeMounts:
${mounts.join('\n')}
      volumes:
${volumes.join('\n')}`;
  return [
    {
      title: '모든 노드에 이미지 넣기',
      code: `curl -fO "${collector.serverUrl}/downloads/collector.tar.gz"
gunzip -c collector.tar.gz | sudo ctr -n k8s.io images import -`,
    },
    { title: 'monitor-collector.yaml 파일로 저장', code: file },
    {
      title: '실행',
      code: `kubectl apply -f monitor-collector.yaml
kubectl rollout restart daemonset/monitor-collector`,
    },
  ];
}

function createLinuxSteps(collector: InstallValues): InstallStep[] {
  const links = collector.apps.map(({ name, logDir }) => `ln -sfn '${logDir}' 'logs/${name}'`);
  const code = `(
set -e
umask 022
mkdir -p /opt/monitor-collector/logs
cd /opt/monitor-collector
rm -rf new
mkdir -p new/jre
curl -f -o new/collector.jar "${collector.serverUrl}/downloads/collector.jar"
curl -f -o new/jre.tar.gz "${collector.serverUrl}/downloads/jre-linux-x64.tar.gz"
tar -xzf new/jre.tar.gz -C new/jre --strip-components=1 --no-same-owner
systemctl stop monitor-collector 2>/dev/null || true
rm -rf jre
mv -f new/jre new/collector.jar .
rm -rf new
find logs -mindepth 1 -maxdepth 1 -type l -delete
${links.join('\n')}
rm -f collector.env
(umask 077; echo 'SERVER_TOKEN=${collector.serverToken}' > collector.env)
cat > /etc/systemd/system/monitor-collector.service <<'EOF'
[Unit]
Description=Monitor log collector
Wants=network-online.target
After=network-online.target

[Service]
Environment="SERVER_URL=${collector.serverUrl}"
Environment="HOST_NAME=${collector.name}"
Environment="LOG_CHARSET=${collector.logCharset}"
Environment="TZ=${collector.timeZone}"
Environment="LOG_DIR=/opt/monitor-collector/logs"
Environment="LC_ALL=C.UTF-8"
EnvironmentFile=/opt/monitor-collector/collector.env
ExecStart=/opt/monitor-collector/jre/bin/java -jar /opt/monitor-collector/collector.jar
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF
systemctl daemon-reload
systemctl enable --now monitor-collector
systemctl --no-pager status monitor-collector
)`;
  return [{ title: 'root로 실행', code }];
}

function createWindowsSteps(collector: InstallValues): InstallStep[] {
  const apps = collector.apps.map(({ name, logDir }) => ({
    name,
    logDir: logDir.replaceAll('/', '\\'),
  }));
  const logDirs = apps.map(({ logDir }) => `'${logDir}'`);
  const links = apps.map(
    ({ name, logDir }) =>
      `    New-Item -ItemType Junction -Path "$new\\logs\\${name}" -Value ([WildcardPattern]::Escape('${logDir}')) | Out-Null`,
  );
  const javaArguments = [
    `-Duser.timezone=${collector.timeZone}`,
    '-jar C:\\monitor-collector\\collector.jar',
    `--collector.server-url=${collector.serverUrl}`,
    `--collector.host=${collector.name}`,
    '--collector.log-dir=C:\\monitor-collector\\logs',
    `--collector.log-charset=${collector.logCharset}`,
    '--logging.file.name=C:\\monitor-collector\\collector.log',
    '--spring.config.additional-location=file:C:/monitor-collector/collector.properties',
  ];
  const code = String.raw`& {
  $ErrorActionPreference = 'Stop'
  $ProgressPreference = 'SilentlyContinue'
  $user = [Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
  if (-not $user.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { throw '관리자 Windows PowerShell에서 실행해 주세요.' }
  foreach ($logDir in @(${logDirs.join(', ')})) {
    if (-not (Test-Path -LiteralPath $logDir -PathType Container)) { throw "로그 폴더가 없어요: $logDir" }
  }
  function Move-Folder($from, $to) {
    for ($try = 1; $true; $try++) {
      try { return [IO.Directory]::Move($from, $to) } catch { if ($try -ge 10) { throw } }
      Start-Sleep -Seconds 1
    }
  }
  function Remove-Folder($folder) {
    if (Test-Path "$folder\logs") {
      Get-ChildItem "$folder\logs" -Force -Attributes ReparsePoint | ForEach-Object { [IO.Directory]::Delete($_.FullName, $false) }
      [IO.Directory]::Delete("$folder\logs", $false)
    }
    [IO.Directory]::Delete($folder, $true)
  }
  $root = 'C:\monitor-collector'
  if (Test-Path $root) {
    $owner = (Get-Acl $root).GetOwner([Security.Principal.SecurityIdentifier]).Value
    $isLink = (Get-Item $root -Force).Attributes -band [IO.FileAttributes]::ReparsePoint
    if ($isLink -or $owner -notin 'S-1-5-32-544', 'S-1-5-18') { throw "$root 폴더를 관리자가 만들지 않았어요. 폴더 이름을 바꾼 뒤 다시 실행해 주세요." }
    $unknown = @(Get-ChildItem $root -Force | Where-Object { $_.Name -notmatch '^(jre|logs|collector\.jar|collector\.properties|collector\.log.*)$' -or $_.Attributes -band [IO.FileAttributes]::ReparsePoint })
    $unknown += @(Get-ChildItem "$root\logs" -Force -Attributes !ReparsePoint -ErrorAction SilentlyContinue)
    if ($unknown) { throw "수집기가 만들지 않은 파일이 있어요. 다른 곳으로 옮긴 뒤 다시 실행해 주세요: $($unknown.FullName -join ', ')" }
  }
  $new = "$root-$([Guid]::NewGuid())"
  $old = "$new-old"
  $adminsOnly = New-Object Security.AccessControl.DirectorySecurity
  $adminsOnly.SetSecurityDescriptorSddlForm('O:BAD:P(A;OICI;FA;;;SY)(A;OICI;FA;;;BA)')
  try {
    [IO.Directory]::CreateDirectory($new, $adminsOnly) | Out-Null
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -UseBasicParsing -Uri "${collector.serverUrl}/downloads/collector.jar" -OutFile "$new\collector.jar"
    Invoke-WebRequest -UseBasicParsing -Uri "${collector.serverUrl}/downloads/jre-windows-x64.zip" -OutFile "$new\jre.zip"
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory("$new\jre.zip", "$new\jre")
    [IO.File]::Delete("$new\jre.zip")
    [IO.File]::WriteAllText("$new\collector.properties", 'collector.server-token=${collector.serverToken}')
    New-Item -ItemType Directory -Path "$new\logs" | Out-Null
${links.join('\n')}
    Get-ScheduledTask -TaskName 'monitor-collector' -ErrorAction SilentlyContinue | Disable-ScheduledTask | Out-Null
    while ($running = Get-Process java -ErrorAction SilentlyContinue | Where-Object Path -like "$root\*") {
      $running | Stop-Process -Force -ErrorAction SilentlyContinue
      Start-Sleep -Seconds 1
    }
    if (Test-Path $root) { Move-Folder $root $old }
    Move-Folder $new $root
    $java = (Get-Item "$root\jre\*\bin\java.exe").FullName
    $action = New-ScheduledTaskAction -Execute $java -Argument '${javaArguments.join(' ')}'
    $atStartup = New-ScheduledTaskTrigger -AtStartup
    $everyMinute = New-ScheduledTaskTrigger -Once -At (Get-Date) -RepetitionInterval (New-TimeSpan -Minutes 1)
    $settings = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -MultipleInstances IgnoreNew -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
    Register-ScheduledTask -TaskName 'monitor-collector' -Action $action -Trigger $atStartup, $everyMinute -Settings $settings -User 'SYSTEM' -RunLevel Highest -Force -ErrorAction Stop | Out-Null
    Start-ScheduledTask -TaskName 'monitor-collector' -ErrorAction Stop
    Write-Host '수집기를 설치하고 시작했어요.'
  } finally {
    if ((Test-Path $old) -and -not (Test-Path $root)) { Move-Folder $old $root }
    Get-ScheduledTask -TaskName 'monitor-collector' -ErrorAction SilentlyContinue | Enable-ScheduledTask | Out-Null
    foreach ($folder in $new, $old) { if (Test-Path $folder) { Remove-Folder $folder } }
  }
}`;
  return [{ title: '관리자 Windows PowerShell에서 실행', code }];
}
