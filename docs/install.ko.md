# 설치 가이드

[English](install.md) | [한국어](install.ko.md)

- [준비물](#준비물)
- [1. 서버 설치](#1-서버-설치)
  - [오프라인 설치 (인터넷 없음)](#오프라인-설치-인터넷-없음)
- [2. 관리자 계정 만들기](#2-관리자-계정-만들기)
- [3. 수집기 설치](#3-수집기-설치)
- [4. 알림](#4-알림)
- [5. AI 분석](#5-ai-분석)
- [설정](#설정)
- [HTTPS](#https)
- [업데이트](#업데이트)
- [백업과 복원](#백업과-복원)
- [관리자 비밀번호 초기화](#관리자-비밀번호-초기화)
- [삭제](#삭제)
- [문제 해결](#문제-해결)

## 준비물

| | |
|---|---|
| 서버 | x64, Docker / Podman / Kubernetes |
| 앱이 도는 PC | x64 Linux 또는 Windows (Docker 있어도 없어도 됨), 또는 Kubernetes 노드 |
| 앱 | 지원 형식으로 로그 파일을 쓰는 앱 → [수집 대상](#수집-대상) |
| 네트워크 | 수집기에서 서버로 HTTP 접속 가능. Docker / Kubernetes 수집기는 `ghcr.io`에서 이미지를 받음. 인터넷이 없으면 → [오프라인 설치](#오프라인-설치-인터넷-없음) |

## 1. 서버 설치

아래 중 하나를 고릅니다. 이미지 하나에 화면, 서버, PostgreSQL이 모두 들어 있고, 데이터는 이미지 밖 볼륨에 저장됩니다.

이미지 태그: `latest` 또는 `0.1.0` 같은 버전 ([릴리스](https://github.com/kill9691/meerlog/releases)). 운영 환경에서는 버전 태그를 써서 원할 때만 바뀌게 하세요.

### Docker

```bash
docker run -d --name meerlog \
  -p 8081:80 \
  -v meerlog-data:/var/lib/postgresql \
  --stop-timeout 60 \
  --restart unless-stopped \
  ghcr.io/kill9691/meerlog:latest
```

- `--stop-timeout 60`: PostgreSQL이 안전하게 종료할 시간
- 같은 볼륨을 두 컨테이너에 연결 금지 → 데이터 손상

### Docker Compose

`docker-compose.yml`로 저장한 뒤 `docker compose up -d`를 실행합니다.

```yaml
services:
  meerlog:
    image: ghcr.io/kill9691/meerlog:latest
    container_name: meerlog
    ports:
      - "8081:80"
    environment:
      LOG_RETENTION_DAYS: 30
    volumes:
      - meerlog-data:/var/lib/postgresql
    stop_grace_period: 60s
    restart: unless-stopped

volumes:
  meerlog-data:
```

### Kubernetes

[`deploy/kubernetes/meerlog.yaml`](../deploy/kubernetes/meerlog.yaml)이 PersistentVolumeClaim(20Gi), Deployment, Service를 만듭니다.

```bash
curl -fLO https://raw.githubusercontent.com/kill9691/meerlog/main/deploy/kubernetes/meerlog.yaml
# 필요하면 수정: 저장 용량, 이미지 태그, LOG_RETENTION_DAYS
kubectl apply -f meerlog.yaml
kubectl rollout status deployment/meerlog
```

- `replicas: 1`, `strategy: Recreate` 유지 → 볼륨 하나에 파드 두 개가 붙으면 데이터 손상
- 내 PC에서 바로 확인: `kubectl port-forward service/meerlog 8081:80` → http://localhost:8081
- 다른 PC의 수집기는 클러스터 밖 주소가 필요합니다: Ingress, `LoadBalancer`, `NodePort` 중 하나. Ingress 예:

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: meerlog
spec:
  rules:
    - host: meerlog.example.com
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: meerlog
                port:
                  number: 80
```

- Ingress 컨트롤러에서 요청 본문을 **20MB 이상** 허용 → 수집기가 로그를 묶어서 보냄. 설정 방법은 컨트롤러마다 다름

### 오프라인 설치 (인터넷 없음)

이미지와 `docker-compose.yml` 두 파일만 반입하면 됩니다. 따로 실행할 스크립트는 없습니다. 이미지에 화면, 서버, PostgreSQL, Linux·Windows·Docker용 수집기가 모두 들어 있습니다. Docker와 Docker Compose는 서버에 미리 설치되어 있어야 합니다.

`<버전>`은 0.5.0보다 새로운 [릴리스](https://github.com/kill9691/meerlog/releases) 버전으로 바꾸세요.

1. 인터넷 되는 PC에서 릴리스 페이지의 `meerlog-<버전>-linux-x64.tar.gz`와 `docker-compose.yml`을 받아 서버의 한 폴더로 옮김 (USB, 사내 파일 공유)
2. 서버의 그 폴더에서 실행:

```bash
docker load -i meerlog-<버전>-linux-x64.tar.gz
docker compose up -d
```

3. [관리자 계정을 만든 뒤](#2-관리자-계정-만들기) 화면에서 [수집기 추가](#3-수집기-설치):

| 방법 | 필요한 것 |
|---|---|
| Linux, Windows | 없음. 설치 코드가 수집기와 Java를 Meerlog 서버에서 받음 |
| Docker, Docker Compose, Kubernetes | 같은 이미지. `docker-compose.yml`의 `COLLECTOR_IMAGE` 덕분에 설치 코드에 자동으로 들어감. 다른 PC에서는 먼저 같은 `docker load` 실행 (Kubernetes: 노드마다 불러오거나 사내 레지스트리에 올림) |

- 서버와 같은 PC의 Docker, Docker Compose 수집기: 서버 주소에 `http://172.17.0.1:8081` (Docker 기본 브리지 주소) 입력
- [알림](#4-알림)은 인터넷이 필요해서 오프라인에서는 동작하지 않음
- [AI 분석](#5-ai-분석)은 사내망에 AI 서버가 있으면 인터넷 없이도 동작
- 업데이트: 새 파일 두 개 반입 → [백업](#백업과-복원) (명령의 `latest`는 쓰던 버전으로 변경) → `docker load` → `docker compose up -d`. `docker-compose.yml`을 고쳐 썼다면 새 파일에도 반영

Windows의 WSL2 안에서 Docker를 쓸 때:

- Windows에서 도는 앱의 로그는 그 PC에서 **Windows** 방식으로 수집하고, 서버 주소에 `http://localhost:8081` 입력
- 다른 PC에서는 WSL2에 바로 접속할 수 없음. 관리자 PowerShell에서 포트를 연결하고 Windows 방화벽에서 TCP 8081 허용. 재시작하면 WSL2 주소가 바뀔 수 있어 그때 다시 실행:

```powershell
$ip = (wsl hostname -I).Trim().Split(' ')[0]
netsh interface portproxy add v4tov4 listenport=8081 listenaddress=0.0.0.0 connectport=8081 connectaddress=$ip
```

- **WSL2를 계속 켜 두기**: WSL2는 Windows와 함께 켜지지 않고, [Windows에서 쓰는 프로그램이 없으면 systemd 서비스가 돌고 있어도 꺼짐](https://learn.microsoft.com/en-us/windows/wsl/systemd). 그러면 Meerlog도 함께 멈춤. WSL2 안에서 `systemctl enable docker`를 실행한 뒤, 배포판을 설치한 Windows 사용자로 로그인해 관리자 PowerShell에서 계속 켜 두는 작업을 등록. `<배포판>` 이름은 `wsl -l -v`로 확인:

```powershell
$cred = Get-Credential "$env:USERDOMAIN\$env:USERNAME"
$action = New-ScheduledTaskAction -Execute 'wsl.exe' -Argument '-d <배포판> -- sleep infinity'
$settings = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 10 -RestartInterval (New-TimeSpan -Minutes 1)
Register-ScheduledTask -TaskName 'meerlog-wsl' -Action $action -Trigger (New-ScheduledTaskTrigger -AtStartup) -Settings $settings -User $cred.UserName -Password $cred.GetNetworkCredential().Password
Start-ScheduledTask -TaskName 'meerlog-wsl'
```

- 한 번 재부팅해서 아무도 로그인하지 않아도 Meerlog가 다시 뜨는지 확인

## 2. 관리자 계정 만들기

1. 서버 주소 접속. 예: http://localhost:8081
2. **바로 관리자 계정 생성** → 계정이 없으면 처음 접속한 사람이 관리자
3. 상단 메뉴에서 화면 언어(영어/한국어) 선택

## 3. 수집기 설치

PC 하나에 수집기 하나. 그 PC에 있는 앱들의 로그 폴더를 지켜보다가 새로 쓰인 줄을 서버로 보냅니다.

### 화면에서 수집기 추가

1. **수집기** → **수집기 추가**
2. 입력:

| 항목 | 설명 |
|---|---|
| PC 이름 | Meerlog에 표시될 이름. 겹치면 안 됨 |
| Meerlog 서버 주소 | 그 PC에서 서버에 접속할 주소. 예: `http://192.168.0.10:8081`. `localhost` 금지 → 다른 PC·컨테이너에서 접속 불가 |
| 로그 인코딩 | 로그 파일 인코딩. 예: `UTF-8`, `MS949` |
| 시간대 | 앱이 로그 시각을 쓰는 시간대 |
| 앱 | 앱마다 한 줄: 앱 이름 + 그 PC의 로그 폴더 + 헬스 체크 주소(선택) + 로그 형식(선택, [사용자 로그 형식](#사용자-로그-형식) 참고) |

3. **저장** → 설치 코드 표시
4. 설치 방법 선택 → 코드 복사 → 그 PC에서 실행

설치 코드에는 수집기 토큰이 들어 있습니다. 다른 사람에게 보이지 않게 하세요.

### 설치 방법

| 방법 | 실행 위치 | 참고 |
|---|---|---|
| Docker Compose | Docker 있는 PC | Windows는 PowerShell에서 |
| Docker | Docker 있는 PC | Windows는 PowerShell에서 |
| Kubernetes | 모든 노드 + `kubectl` | DaemonSet: 노드마다 수집기 하나 |
| Linux | root, systemd 있는 x64 Linux | Docker 불필요. `/opt/meerlog-collector`에 설치 |
| Windows | 관리자 권한 Windows PowerShell, x64 | Docker 불필요. `C:\meerlog-collector`에 설치, 예약 작업으로 실행 |

- PC 하나에 한 가지 방법만
- 설정 변경 → 저장 후 설치 코드 다시 실행. 로그 형식만 다시 설치 없이 실행 중인 수집기에 반영

Kubernetes:

- 로그 폴더는 파드 안이 아니라 **노드의** 경로
- 노드 이름이 PC 이름으로 쓰임
- 노드가 `ghcr.io`에서 수집기 이미지를 받음
- 없는 로그 폴더는 root 소유로 생성 → 앱이 root로 돌지 않으면 폴더를 먼저 만들 것

### 수집 대상

- 앱 로그 폴더 바로 아래의 `*.log`, `*.json`, `*.jsonl` 파일. 날짜·번호 붙은 옛 파일 제외
  - 폴더에는 로그 파일만: 설정·상태용 JSON 파일도 로그로 읽음
- **수집기를 처음 켠 뒤에 쓰인 줄만**. 멈췄거나 재부팅한 뒤에는 읽던 위치부터 이어서 수집
  - 멈춘 사이 로그 파일이 교체되면 새 파일은 처음부터 읽고, 옛 파일의 남은 줄은 건너뜀
  - 전송 중에 강제 종료되면 마지막 로그 몇 건이 두 번 들어올 수 있음
  - 이전 버전으로 설치한 수집기는 새 설치 코드를 한 번 실행한 뒤부터 적용
- 로그 형식: 파일마다 자동 인식

| 형식 | 예 |
|---|---|
| Spring Boot 기본 | `2026-12-09T10:00:00.123+09:00  INFO 1 --- [main] c.e.App : Started` |
| Logback·Log4j2 | `2026-12-09 10:00:00.123 [main] INFO  c.e.App - Started`, `10:00:00.123 [main] INFO ...` |
| Python `logging` | `2026-12-09 10:00:00,123 - app.orders - ERROR - Failed`, `ERROR:root:Failed`, gunicorn, uvicorn |
| PHP Monolog·Laravel | `[2026-12-09 14:00:00] local.ERROR: Payment failed` |
| PHP `error_log` | `[09-Dec-2026 14:00:00 UTC] PHP Fatal error:  Uncaught RuntimeException: ...` |
| 한 줄 JSON | Spring Boot 구조화 로그(ECS, Logstash), Node.js pino·winston·bunyan, PHP Monolog `JsonFormatter`, zap, zerolog, slog, structlog, Serilog |
| 그 밖의 형식 | 앱에 [사용자 로그 형식](#사용자-로그-형식) 입력 |

- JSON 필드 자동 탐색: 시각(`@timestamp`, `timestamp`, `time`, `ts`, `datetime` …), 등급(`level_name`, `level` …), 메시지(`message`, `msg`, `event` …), 로거(`logger`, `name`, `channel` …), 스택트레이스(`stack_trace`, `exception`, `err.stack`, Monolog `context.exception` …)
- 등급: `TRACE`·`DEBUG`·`INFO`·`WARN`·`ERROR`로 변환(`WARNING` → `WARN`, `NOTICE` → `INFO`, `CRITICAL`·`ALERT`·`EMERGENCY`·`FATAL` → `ERROR`, pino·Monolog 숫자)
- PHP `error_log` 등급: `Fatal error`·`Parse error` → `ERROR`, `Warning`·`Deprecated` → `WARN`, `Notice` → `INFO`
- Node.js: pino-pretty, pm2 로그 같은 글자 출력은 자동 인식 안 됨 → [사용자 로그 형식](#사용자-로그-형식) 사용
- Laravel: `daily` 채널은 날짜 붙은 파일(`laravel-2026-12-09.log`)에 써서 미수집 → `single` 채널 사용
- 날짜 없는 줄: 수집기 시간대의 오늘. 시각을 못 읽는 JSON 줄: 읽은 시각
- 에러 묶기: 자바·Python·Node.js·PHP 스택트레이스는 예외 종류 + 내 코드 위치(`node_modules`·Node.js 내부·PHP `vendor` 같은 라이브러리 프레임, 줄 번호 제외), 그 밖의 에러는 메시지 기준
- 서버가 꺼지면 기다렸다가 이어서 전송

### 사용자 로그 형식

앱 로그가 자동 인식되지 않으면 앱 줄에서 형식을 입력합니다: **로그 형식 (선택): 자동 감지** → **로그 형식**. 비우면 자동 감지.

- 저장한 형식은 설치 코드를 다시 실행하지 않아도 1분 안에 실행 중인 수집기에 반영
- **시험**: 로그 파일에서 최대 20줄을 붙여 넣어 저장 전에 줄마다 어떻게 읽히는지 확인
- 최대 1,000자

자리표시자:

| 자리표시자 | 맞는 글자 |
|---|---|
| `{time}` | 시각, 자동 인식: ISO 8601, `2026/12/09 14:00:00`, `09/Dec/2026:14:00:00 +0900`, `09-Dec-2026 14:00:00`, syslog(`Dec  9 14:00:00`), epoch 초·밀리초, `14:00:00`(오늘) |
| `{time:<패턴>}` | Java `DateTimeFormatter` 패턴으로 지정한 시각. 예: `{time:yyyy/MM/dd HH:mm:ss.SSS}` |
| `{level}` | `ERROR`, `WARN` 같은 등급 이름 또는 `E` 같은 한 글자 |
| `{logger}` | 로거 이름, 공백 없음 |
| `{message}` | 메시지. 꼭 한 번만. 줄의 나머지가 들어감 |
| `{*}` | 건너뛸 아무 글자 |
| `{{` / `}}` | 중괄호 글자 `{` / `}` |

- 공백은 공백 한 개 이상과 맞음. 다른 글자는 적은 그대로 맞춤
- 줄 앞부분부터 맞춤. 줄 끝까지 맞을 필요 없음

정규식: `regex:` 뒤에 Java 정규식. 이름 붙은 그룹 `message` 필수, `time`·`level`·`logger` 선택.

예:

```text
{time:yyyy/MM/dd HH:mm:ss.SSS} | {level} | {logger} | {message}
```

```text
regex:^(?<time>\d{4}/\d{2}/\d{2} \d{2}:\d{2}:\d{2}) \[(?<level>\w+)\] \d+#\d+: (?:\*\d+ )?(?<message>.*)
```

두 번째는 nginx 에러 로그용입니다.

**Python 내장 HTTP 서버**(`python3 -m http.server`): 요청 줄과 에러 줄에 이 형식을 씁니다.

```text
{*} - - [{time:dd/MMM/uuuu HH:mm:ss}] {message}
```

예시 로그 줄:

```text
127.0.0.1 - - [10/Dec/2026 14:34:24] "GET / HTTP/1.1" 200 -
127.0.0.1 - - [10/Dec/2026 14:34:24] code 404, message File not found
127.0.0.1 - - [10/Dec/2026 14:34:24] "GET /missing HTTP/1.1" 404 -
```

이 형식은 클라이언트 주소를 건너뛰고 HTTP 상태 코드를 포함한 나머지를 메시지로 남깁니다. 줄에 등급과 시간대가 없으므로 `INFO`와 수집기 시간대로 읽힙니다. 수집기 시간대를 Python 서버와 같게 맞추세요.

줄을 읽는 방식:

- 맞는 줄은 새 로그의 시작. 안 맞는 줄(스택트레이스 등)은 앞 로그에 이어 붙음. 처음 맞는 줄보다 앞의 줄은 버림 → 앱에 **로그 형식이 안 맞음** 표시
- 시간대 없는 시각: 수집기 시간대. 시각 없음 → 읽은 시각, 등급 없음 → `INFO`, 로거 없음 → 앱 이름
- 형식을 입력한 앱은 자동 감지 안 함. 앱 폴더의 모든 로그 파일에 같은 형식 적용
- 한 줄 맞춰 보는 시간 최대 50ms. 5초 안에 3번 넘으면 수집기가 그 형식을 멈추고 자동 감지로 읽음 → **로그 형식을 쓸 수 없음**

### 연결도

**현황**의 요약 카드 바로 아래에 앱 → 수집기 → Meerlog 연결이 모두 보입니다. 모두 정상이면 한 줄로 접히고 **펼치기**로 열 수 있습니다. 문제가 생기면 저절로 펼쳐집니다.

| 연결 | 정상 | 끊김 |
|---|---|---|
| 수집기 → Meerlog | 최근 90초 안에 신호 받음 (수집기가 30초마다 보냄) | 90초 넘게 신호 없음, 또는 한 번도 없음 |
| 앱 → 수집기 | 로그 폴더·파일 정상, 헬스 체크 통과 | 헬스 체크 실패, 로그 폴더·파일 없음, 읽기 오류 |

- 수집기가 끊기면 그 앱들은 "알 수 없음"
- 헬스 체크 주소(선택): 수집기가 30초마다 호출
  - 응답 200~499 → 살아 있음. 500 이상, 시간 초과(3초), 접속 실패 → 죽음
  - 앱 주소만 넣어도 됨. 예: `http://localhost:8080`. `/actuator/health`면 더 정확(DB 문제 → 503)
  - 수집기에서 접속 가능해야 함: Docker / Docker Compose 수집기 → `localhost`는 앱이 아니라 수집기 컨테이너. Kubernetes → 앱의 서비스 주소
  - 비우면 로그 폴더·파일만 확인
- 0.3.0보다 오래된 수집기는 신호를 보내지 않음 → "연결된 적 없음"으로 표시. 설치 코드 다시 실행
- [사용자 로그 형식](#사용자-로그-형식)을 입력한 앱은 형식 상태도 표시:

| 상태 | 뜻 | 해결 |
|---|---|---|
| 로그 형식이 안 맞음 | 지난 신호 이후 맞는 줄 없이 버린 줄만 있음 → 로그 유실 중 | **시험**으로 표본 줄을 맞춰 보며 형식 수정, 또는 비워서 자동 감지 |
| 로그 형식을 쓸 수 없음 | 수집기가 형식을 못 쓰거나 너무 느림 → 자동 감지로 읽는 중 | 정규식을 단순하게 바꾸고 **시험**으로 확인 |
| 수집기 업데이트 필요 | 로그 형식을 지원하지 않는 옛 수집기 | 설치 코드 다시 실행 |

### 수집기 확인

앱에서 로그를 한 줄 남긴 뒤 **로그** 메뉴에서 찾아봅니다. 안 보이면 수집기 자체 로그를 확인하세요.

| 방법 | 명령 |
|---|---|
| Docker / Docker Compose | `docker logs meerlog-collector` |
| Kubernetes | `kubectl logs daemonset/meerlog-collector` |
| Linux | `journalctl -u meerlog-collector` |
| Windows | `C:\meerlog-collector\collector.log` |

## 4. 알림

Slack, Discord, Google Chat, Telegram으로 알림을 보냅니다. **설정** → **메신저 알림** → **채널 추가**.

| 메신저 | 입력값 | 만드는 곳 |
|---|---|---|
| Slack | 웹훅 URL (`https://hooks.slack.com/...`) | Slack 앱 → Incoming Webhooks → 채널에 추가 |
| Discord | 웹훅 URL (`https://discord.com/api/webhooks/...`) | 채널 설정 → 연동 → 웹후크 |
| Google Chat | 웹훅 URL (`https://chat.googleapis.com/...`) | 스페이스 → 앱 및 통합 → 웹훅 |
| Telegram | 봇 토큰 + chat ID | @BotFather로 봇 생성 → 봇을 채팅방에 초대 → chat ID |

채널마다 고르는 알림 상황:

| 상황 | 기본 | 보내는 때 |
|---|---|---|
| 새 이슈 | 켬 | 처음 보는 에러 발생 |
| 이슈 재발 | 켬 | 숨긴 이슈가 다시 발생 |
| 수집기 | 끔 | 수집기 끊김(90초 동안 신호 없음)·복구 |
| 앱 | 끔 | 앱 이상(헬스 체크 실패, 로그 폴더·파일 없음)·복구 |

- **테스트**: 테스트 메시지 즉시 전송
- **Meerlog 주소**(선택): 메시지에 이슈·수집기 링크 추가. 예: `https://meerlog.example.com`
- Meerlog 서버가 인터넷으로 메신저에 접속 가능해야 함. 프록시는 아직 미지원
- 채널마다 1분에 최대 10건. 넘치면 버리고 다음 메시지에 건수 표시
- 수집기·앱 알림: 서버 재시작 후 상태부터 비교 → 서버가 꺼져 있던 동안의 변화는 안 보냄
- 웹훅 URL·봇 토큰: DB에 원문 저장, 화면·API에 다시 표시하지 않음

## 5. AI 분석

선택 사항. Meerlog 안의 AI 에이전트가 쌓인 이슈와 로그를 조회해 무엇이 잘못됐는지, 근거와 조치 방법을 정리. AI를 연결하기 전에는 꺼져 있음

1. **설정 → AI 분석**: API 주소, 모델, API 키(필요한 서버만) 입력 → 저장 → **연결 테스트**
2. **AI 분석** 메뉴: 궁금한 점 입력, 비워 두면 기간 전체 점검. 이슈 화면에서는 **AI로 원인 분석**

OpenAI 호환 chat completions API가 있고 모델이 도구 호출(tool calling)을 지원하면 연결 가능:

| AI | API 주소 | API 키 |
|---|---|---|
| Ollama | `http://<서버 IP>:11434/v1` | 필요 없음 |
| vLLM | `http://<서버 IP>:8000/v1` | 설정한 경우만 |
| OpenAI | `https://api.openai.com/v1` | 필요 |
| Google Gemini | `https://generativelanguage.googleapis.com/v1beta/openai` | 필요 |
| Anthropic Claude | `https://api.anthropic.com/v1` | 필요 |

- 인터넷이 없는 곳: 사내망에 Ollama나 vLLM을 띄우고 모델 파일을 반입. Meerlog 이미지에는 AI 모델이 들어 있지 않음
- Ollama: `OLLAMA_CONTEXT_LENGTH=64000`으로 실행. 기본값은 4K까지 작아질 수 있어 로그를 읽기에 부족. Meerlog 컨테이너에서 접속하려면 `OLLAMA_HOST=0.0.0.0`도 설정하고, 방화벽으로 그 포트에 접속할 수 있는 곳을 제한
- vLLM: `--enable-auto-tool-choice`와 모델에 맞는 `--tool-call-parser`로 도구 호출 켜기

**전송되는 내용**: 에이전트가 조회한 로그와 이슈가 입력한 주소로만 전송됨. `password`, `token`, `api_key` 같은 이름 뒤의 값은 `***`로 가린 뒤 보내지만, 그 밖의 개인정보나 비밀 값은 찾지 못함. 외부 서비스를 쓰기 전에 로그 내용 확인

- 에이전트는 로그와 이슈를 읽기만 함. 무엇을 조회했는지 분석마다 표시
- 분석은 한 번에 하나씩 실행, 로그 보관 기간이 지나면 삭제
- API 키는 DB에 그대로 저장되고 화면과 API에는 다시 나오지 않음. API 주소를 바꾸면 지워짐

## 설정

서버 컨테이너의 환경 변수로 지정합니다.

| 환경 변수 | 기본값 | 설명 |
|---|---|---|
| `LOG_RETENTION_DAYS` | `30` | 로그 보관 기간(일). 화면에서 정한 값 우선 |
| `PASSWORD_MAX_AGE_DAYS` | `90` | 이 일수가 지나면 다음 로그인 때 새 비밀번호로 바꿔야 함 |
| `MEERLOG_TLS` | (꺼짐) | `on`이면 443 포트에 내장 HTTPS를 켬 → [HTTPS](#https) |
| `COOKIE_SECURE` | `false` | 세션 쿠키를 HTTPS에서만 전송. `MEERLOG_TLS`와 함께 `true` |
| `DB_URL` | (내부 PostgreSQL) | 외부 PostgreSQL 사용. 예: `jdbc:postgresql://db:5432/meerlog` |
| `DB_USER` / `DB_PASSWORD` | `monitor` / `monitor` | 외부 PostgreSQL 계정 |
| `COLLECTOR_IMAGE` | `ghcr.io/kill9691/meerlog-collector:<서버 버전>` | Docker / Kubernetes 설치 코드에 쓰는 수집기 이미지. 사설 레지스트리로 옮겨 쓰면 변경. 서버 이미지를 넣어도 됨 |

외부 PostgreSQL:

- PostgreSQL 18, 빈 데이터베이스. 첫 실행 때 테이블 자동 생성
- `DB_URL`을 지정하면 내부 PostgreSQL이 켜지지 않고 데이터 볼륨도 필요 없음
- Kubernetes: `DB_PASSWORD`는 Secret에 넣고 `valueFrom.secretKeyRef`로 연결

## HTTPS

TLS는 기본으로 꺼져 있어 비밀번호와 토큰이 평문으로 오갑니다. 믿을 수 있는 내부망이 아니면 아래 중 하나를 쓰세요.

### 내장 TLS

`MEERLOG_TLS=on`으로 켜고 443 포트를 공개하세요. TLS를 켜면 Meerlog는 443에서 전체 앱을 HTTPS로 서비스하고, 80의 HTTP는 같은 PC의 수집기에 필요한 것만 받습니다. 즉 로그 전송(`/api/logs`, `/api/collectors/heartbeat`)과 설치 파일 다운로드만 HTTP로 허용하고, 그 외 API는 403, 화면은 HTTPS로 리다이렉트합니다. 그래서 비밀번호와 관리자 세션은 HTTP로 흐르지 않고, 같은 PC의 수집기는 `http://localhost`를 그대로 씁니다.

- **다른 PC의 HTTP 접속 막기**: 80 포트를 localhost에만 공개(`127.0.0.1:8081:80`)하고, HTTPS(443)만 모두에게 공개하세요. Docker/WSL2 안에서는 컨테이너가 출발지 IP로 같은 PC와 다른 PC를 구분할 수 없으므로, HTTP를 localhost에만 묶는 것이 다른 PC의 HTTP 접속을 실제로 막는 방법입니다. 같은 PC의 수집기는 여전히 `http://localhost:8081`로 접속합니다.
- **인증서**: `cert.pem`과 `key.pem`을 `/var/lib/postgresql/meerlog-tls/`에 마운트하면 그대로 씁니다. 없으면 처음 시작할 때 자체 서명 인증서를 만들어 데이터 볼륨에 보관합니다(자체 서명은 브라우저가 경고). 서버 호스트명과 맞추려면 `MEERLOG_TLS_CN`을 지정하세요.
- `COOKIE_SECURE=true`로 두면 세션 쿠키가 HTTPS에서만 전송됩니다.
- **다른 PC의 수집기**는 `https://` 주소를 쓰고 인증서를 신뢰해야 합니다. 자체 서명 인증서는 기본적으로 신뢰되지 않으므로, CA 인증서를 쓰거나 인증서를 수집기 쪽 Java 신뢰 저장소(`cacerts`)에 등록해야 합니다. 같은 PC의 수집기는 `http://localhost`를 그대로 쓰면 되고 인증서가 필요 없습니다.
- 화면의 HTTP→HTTPS 리다이렉트는 표준 HTTPS 포트(443)로 보냅니다. HTTPS를 다른 포트로 공개하면 `https://` 주소로 직접 접속하세요.

```yaml
services:
  meerlog:
    image: ghcr.io/kill9691/meerlog:<version>
    ports:
      - "127.0.0.1:8081:80"   # HTTP는 이 PC에서만 (같은 PC 수집기·설치 전용)
      - "443:443"
    environment:
      MEERLOG_TLS: "on"
      COOKIE_SECURE: "true"
      # MEERLOG_TLS_CN: meerlog.example.com
    volumes:
      - meerlog-data:/var/lib/postgresql
```

### 리버스 프록시

또는 앞에 HTTPS 리버스 프록시(또는 TLS Ingress)를 두세요.

- 모든 경로를 컨테이너 80번 포트로 전달
- 요청 본문 20MB 이상 허용
- 수집기 설정의 서버 주소도 `https://` 주소로

## 업데이트

데이터는 볼륨에 남습니다. 먼저 백업하세요.

| 설치 방식 | 순서 |
|---|---|
| Docker | `docker pull ghcr.io/kill9691/meerlog:<태그>` → `docker rm -f meerlog` → 새 태그로 같은 `docker run` 실행 |
| Docker Compose | 태그 변경 → `docker compose pull` → `docker compose up -d` |
| Kubernetes | `kubectl set image deployment/meerlog meerlog=ghcr.io/kill9691/meerlog:<태그>`. `latest`면 `kubectl rollout restart deployment/meerlog` |

v0.5.0으로 업데이트한 뒤 처음 시작할 때 최근 7일 로그를 한 번 집계합니다. 로그 양에 따라 서버 시작이 수십 초에서 몇 분까지 늦어질 수 있습니다(로그 약 3만 7천 건에서 약 5초). 그동안 수집기는 계속 다시 시도하므로 로그는 사라지지 않습니다. 업데이트 후 이전 버전으로 되돌리면 새 테이블은 그대로 남고, 다시 업데이트했을 때 그 사이에 모인 로그는 7일 그래프에서 빠집니다.

## 백업과 복원

Docker + 내부 PostgreSQL 기준. 파일이 어긋나지 않게 서버를 멈춘 상태에서 합니다.

백업:

```bash
docker stop meerlog
docker run --rm --entrypoint tar \
  -v meerlog-data:/var/lib/postgresql -v "$(pwd)":/backup \
  ghcr.io/kill9691/meerlog:latest czf /backup/meerlog-backup.tar.gz -C /var/lib/postgresql .
docker start meerlog
```

새 빈 볼륨에 복원:

```bash
docker volume create meerlog-data-restored
docker run --rm --entrypoint tar \
  -v meerlog-data-restored:/var/lib/postgresql -v "$(pwd)":/backup \
  ghcr.io/kill9691/meerlog:latest xzf /backup/meerlog-backup.tar.gz -C /var/lib/postgresql
```

그다음 `-v meerlog-data-restored:/var/lib/postgresql`로 서버를 실행합니다.

- Windows PowerShell: `"$(pwd)"` 대신 `${PWD}`
- Kubernetes: `kubectl scale deployment/meerlog --replicas=0`으로 멈춤 → 스토리지의 스냅샷 기능으로 볼륨 백업 → 다시 1로
- 외부 PostgreSQL: 평소 쓰는 DB 백업 방법으로

## 관리자 비밀번호 초기화

계정을 지운 뒤 화면에서 바로 새로 만듭니다.

```bash
docker exec meerlog psql -U monitor -c "DELETE FROM account"
# Kubernetes
kubectl exec deployment/meerlog -- psql -U monitor -c "DELETE FROM account"
```

- 새 계정을 만들기 전까지는 처음 접속한 사람이 관리자 → 곧바로 만들 것
- 내부 PostgreSQL 기준. 외부 PostgreSQL은 그쪽에서 같은 SQL 실행

## 삭제

서버:

| 설치 방식 | 서버 삭제 | 데이터까지 삭제 |
|---|---|---|
| Docker | `docker rm -f meerlog` | `docker volume rm meerlog-data` |
| Docker Compose | `docker compose down` | `docker compose down -v` |
| Kubernetes | `kubectl delete deployment/meerlog service/meerlog` | `kubectl delete pvc/meerlog-data` |

수집기:

| 방법 | 명령 |
|---|---|
| Docker | `docker rm -f meerlog-collector && docker volume rm meerlog-collector-state` |
| Docker Compose | 수집기 `docker-compose.yml`이 있는 폴더에서 `docker compose down -v` |
| Kubernetes | `kubectl delete daemonset/meerlog-collector secret/meerlog-collector` 후 노드마다 `/var/lib/meerlog-collector` 삭제 |
| Linux | `systemctl disable --now meerlog-collector && rm -rf /opt/meerlog-collector /etc/systemd/system/meerlog-collector.service && systemctl daemon-reload` |
| Windows | 아래 참고 |

Windows, 관리자 권한 Windows PowerShell에서:

```powershell
Unregister-ScheduledTask -TaskName meerlog-collector -Confirm:$false
Get-Process java -ErrorAction SilentlyContinue | Where-Object Path -like 'C:\meerlog-collector\*' | Stop-Process -Force
cmd /c rmdir /s /q C:\meerlog-collector
```

- `Remove-Item -Recurse` 대신 `rmdir` 사용 → `C:\meerlog-collector\logs`에는 앱 로그 폴더로 가는 링크가 있고, `rmdir`은 링크만 지움
- 그다음 화면에서 수집기 삭제 → 토큰 사용 불가

## 문제 해결

| 증상 | 원인 / 해결 |
|---|---|
| 시작 직후 `502` | 서버가 아직 켜지는 중. 1분 정도 기다림 |
| 수집기가 서버에 접속 못 함 | 수집기 설정의 서버 주소 확인: `localhost` 아님, 그 PC에서 접속 가능, 방화벽 열림 |
| Windows Podman에서 다른 PC가 서버에 접속 못 함 | Windows Podman은 포트를 `127.0.0.1`에서만 엶 → 네트워크 설정 필요 |
| 로그가 안 보임 | 수집기를 켠 뒤 새로 쓰인 줄만 보냄. 로그 형식([지원 형식](#수집-대상), [사용자 로그 형식](#사용자-로그-형식)), 파일 이름(`*.log`, `*.json`, `*.jsonl`), 로그 인코딩 확인 |
| 앱에 **로그 형식이 안 맞음**, **로그 형식을 쓸 수 없음**, **수집기 업데이트 필요** 표시 | [연결도](#연결도)의 로그 형식 상태 참고 |
| 수집기가 전송을 멈춤 | 화면에서 수집기를 지워 토큰이 막힘 → 다시 추가하고 설치 코드 재실행 |
| Windows Podman에서 수집기와 서버를 같은 PC에 설치: `I/O error on POST request for "http://localhost:8081/api/logs"` | 수집기 컨테이너 안의 `localhost`는 컨테이너 자신 → `podman run`에 `--network host` 추가 (Docker Compose: `collector` 아래 `network_mode: host`), 서버 주소는 `http://localhost:8081` |
