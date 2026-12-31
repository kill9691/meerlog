# Install guide

[English](install.md) | [한국어](install.ko.md)

- [Requirements](#requirements)
- [1. Install the server](#1-install-the-server)
  - [Offline install (no internet)](#offline-install-no-internet)
- [2. Create the admin account](#2-create-the-admin-account)
- [3. Install collectors](#3-install-collectors)
- [4. Notifications](#4-notifications)
- [5. AI analysis](#5-ai-analysis)
- [Configuration](#configuration)
- [HTTPS](#https)
- [Upgrade](#upgrade)
- [Backup and restore](#backup-and-restore)
- [Reset the admin password](#reset-the-admin-password)
- [Uninstall](#uninstall)
- [Troubleshooting](#troubleshooting)

## Requirements

| | |
|---|---|
| Server | x64, Docker / Podman / Kubernetes |
| Machines running your apps | x64 Linux or Windows, with or without Docker, or Kubernetes nodes |
| Apps | Write log files in a supported format → [What gets collected](#what-gets-collected) |
| Network | Collectors must reach the server over HTTP. Docker / Kubernetes collectors pull their image from `ghcr.io`. No internet → [offline install](#offline-install-no-internet) |

## 1. Install the server

Pick one. The image contains the web UI, the server and PostgreSQL. Data is stored in a volume, outside the image.

Image tags: `latest`, or a version such as `0.1.0` ([releases](https://github.com/kill9691/meerlog/releases)). Use a version tag in production so the server only changes when you decide.

### Docker

```bash
docker run -d --name meerlog \
  -p 8081:80 \
  -v meerlog-data:/var/lib/postgresql \
  --stop-timeout 60 \
  --restart unless-stopped \
  ghcr.io/kill9691/meerlog:latest
```

- `--stop-timeout 60`: gives PostgreSQL time to shut down cleanly
- Never attach the same volume to two containers → data corruption

### Docker Compose

Save as `docker-compose.yml`, then run `docker compose up -d`.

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

[`deploy/kubernetes/meerlog.yaml`](../deploy/kubernetes/meerlog.yaml) creates a PersistentVolumeClaim (20Gi), a Deployment and a Service.

```bash
curl -fLO https://raw.githubusercontent.com/kill9691/meerlog/main/deploy/kubernetes/meerlog.yaml
# edit if needed: storage size, image tag, LOG_RETENTION_DAYS
kubectl apply -f meerlog.yaml
kubectl rollout status deployment/meerlog
```

- Keep `replicas: 1` and `strategy: Recreate` → two pods on one volume corrupt the data
- Quick check from your PC: `kubectl port-forward service/meerlog 8081:80` → http://localhost:8081
- Collectors on other machines need an address outside the cluster: Ingress, `LoadBalancer` or `NodePort`. Example Ingress:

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

- Allow request bodies of at least **20 MB** in your Ingress controller → collectors send logs in batches. How to set this depends on the controller

### Offline install (no internet)

Bring in two files: the image and `docker-compose.yml`. There is no script to run. The image holds the web UI, the server, PostgreSQL and the collectors for Linux, Windows and Docker. Docker with Compose must already be installed on the server.

Replace `<version>` with a [release](https://github.com/kill9691/meerlog/releases) newer than 0.5.0.

1. On a PC with internet, download `meerlog-<version>-linux-x64.tar.gz` and `docker-compose.yml` from the release page, and copy both to one folder on the server (USB drive, internal file share)
2. In that folder on the server:

```bash
docker load -i meerlog-<version>-linux-x64.tar.gz
docker compose up -d
```

3. [Create the admin account](#2-create-the-admin-account), then [add collectors](#3-install-collectors) in the UI:

| Method | What it needs |
|---|---|
| Linux, Windows | Nothing else. The install code downloads the collector and Java from your Meerlog server |
| Docker, Docker Compose, Kubernetes | The same image. `COLLECTOR_IMAGE` in `docker-compose.yml` puts it in the install code. On other machines, run the same `docker load` first (Kubernetes: load it on every node or push it to your registry) |

- Docker or Docker Compose collector on the same machine as the server: use `http://172.17.0.1:8081` (Docker's default bridge address) as the server URL
- [Notifications](#4-notifications) need internet access, so they don't work offline
- [AI analysis](#5-ai-analysis) works offline with an AI server on your own network
- Upgrade: bring in both new files, [back up](#backup-and-restore) with your version tag instead of `latest`, then `docker load` and `docker compose up -d`. Keep any changes you made to `docker-compose.yml`

Docker inside WSL2 on Windows:

- Collect logs of apps running on Windows with the **Windows** method on that PC, and `http://localhost:8081` as the server URL
- Other machines can't reach WSL2 directly. Forward the port in PowerShell as administrator, and allow TCP 8081 in Windows Firewall. The WSL2 address can change after a restart, so run it again then:

```powershell
$ip = (wsl hostname -I).Trim().Split(' ')[0]
netsh interface portproxy add v4tov4 listenport=8081 listenaddress=0.0.0.0 connectport=8081 connectaddress=$ip
```

- **Keep WSL2 running**: WSL2 doesn't start with Windows, and [stops when nothing on Windows is using it, even with systemd services running](https://learn.microsoft.com/en-us/windows/wsl/systemd). Meerlog stops with it. In WSL2, run `systemctl enable docker`. Then, in PowerShell as administrator, signed in as the Windows user who installed the distribution, register a task that keeps it open. Get the `<distro>` name from `wsl -l -v`:

```powershell
$cred = Get-Credential "$env:USERDOMAIN\$env:USERNAME"
$action = New-ScheduledTaskAction -Execute 'wsl.exe' -Argument '-d <distro> -- sleep infinity'
$settings = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 10 -RestartInterval (New-TimeSpan -Minutes 1)
Register-ScheduledTask -TaskName 'meerlog-wsl' -Action $action -Trigger (New-ScheduledTaskTrigger -AtStartup) -Settings $settings -User $cred.UserName -Password $cred.GetNetworkCredential().Password
Start-ScheduledTask -TaskName 'meerlog-wsl'
```

- Reboot once and check that Meerlog comes back without anyone signing in

## 2. Create the admin account

1. Open the server address, e.g. http://localhost:8081
2. **Create the admin account right away** → until an account exists, the first visitor becomes the admin
3. Choose the UI language (English / Korean) in the top menu

## 3. Install collectors

One collector per machine. It watches the log folders of the apps on that machine and sends new lines to the server.

### Add a collector in the UI

1. **Collectors** → **Add collector**
2. Fill in:

| Field | Description |
|---|---|
| Machine name | Name shown in Meerlog. Must be unique |
| Meerlog server URL | Address the machine uses to reach the server, e.g. `http://192.168.0.10:8081`. Not `localhost` → other machines and containers can't reach it |
| Log encoding | Encoding of the log files, e.g. `UTF-8`, `MS949` |
| Time zone | Time zone the apps write log times in |
| Apps | One row per app: app name + log folder on that machine + health check URL (optional) + log format (optional, see [Custom log format](#custom-log-format)) |

3. **Save** → the install code appears
4. Pick an install method, copy the code, run it on the machine

The install code contains the collector's token. Keep it private.

### Install methods

| Method | Where to run | Notes |
|---|---|---|
| Docker Compose | Machine with Docker | Windows: run in PowerShell |
| Docker | Machine with Docker | Windows: run in PowerShell |
| Kubernetes | Every node + `kubectl` | DaemonSet: one collector per node |
| Linux | As root, x64 Linux with systemd | No Docker needed. Installs to `/opt/meerlog-collector` |
| Windows | Windows PowerShell as administrator, x64 | No Docker needed. Installs to `C:\meerlog-collector`, runs as a scheduled task |

- Use only one method per machine
- Changed the settings → save, then run the install code again. Only a changed log format reaches running collectors without reinstalling

Kubernetes:

- Log folders are paths **on the node**, not in the pod
- The node name is used as the machine name
- Nodes pull the collector image from `ghcr.io`
- Missing log folders are created owned by root → create them first if your app doesn't run as root

### What gets collected

- `*.log`, `*.json`, `*.jsonl` files directly inside each app's log folder. Rotated files with a date or number are skipped
  - Keep only log files in the folder: other JSON files (settings, state) would be read as logs
- Only lines written **after the collector is first started**. After a stop or reboot it continues where it left off
  - If a log file was rotated while the collector was stopped, the new file is read from the start, but unread lines in the old file are skipped
  - If the collector is killed while sending, the last few logs may be sent twice
  - Collectors installed with an older version start doing this after you run the new install code once
- Log formats, detected per file:

| Format | Example |
|---|---|
| Spring Boot default | `2026-12-09T10:00:00.123+09:00  INFO 1 --- [main] c.e.App : Started` |
| Logback / Log4j2 | `2026-12-09 10:00:00.123 [main] INFO  c.e.App - Started`, `10:00:00.123 [main] INFO ...` |
| Python `logging` | `2026-12-09 10:00:00,123 - app.orders - ERROR - Failed`, `ERROR:root:Failed`, gunicorn, uvicorn |
| PHP Monolog / Laravel | `[2026-12-09 14:00:00] local.ERROR: Payment failed` |
| PHP `error_log` | `[09-Dec-2026 14:00:00 UTC] PHP Fatal error:  Uncaught RuntimeException: ...` |
| One-line JSON | Spring Boot structured logging (ECS, Logstash), Node.js pino / winston / bunyan, PHP Monolog `JsonFormatter`, zap, zerolog, slog, structlog, Serilog |
| Anything else | Enter a [custom log format](#custom-log-format) for the app |

- JSON fields are found automatically: time (`@timestamp`, `timestamp`, `time`, `ts`, `datetime` …), level (`level_name`, `level` …), message (`message`, `msg`, `event` …), logger (`logger`, `name`, `channel` …), stack trace (`stack_trace`, `exception`, `err.stack`, Monolog `context.exception` …)
- Levels are mapped to `TRACE` / `DEBUG` / `INFO` / `WARN` / `ERROR` (`WARNING` → `WARN`, `NOTICE` → `INFO`, `CRITICAL`/`ALERT`/`EMERGENCY`/`FATAL` → `ERROR`, pino and Monolog numbers)
- PHP `error_log` levels: `Fatal error` / `Parse error` → `ERROR`, `Warning` / `Deprecated` → `WARN`, `Notice` → `INFO`
- Node.js: plain-text output such as pino-pretty or pm2 logs isn't detected → use a [custom log format](#custom-log-format)
- Laravel: the `daily` channel writes dated files (`laravel-2026-12-09.log`), which aren't collected → use the `single` channel
- Lines without a date use today in the collector's time zone; JSON lines without a usable time use the time they were read
- Error grouping: Java, Python, Node.js and PHP stack traces by exception type and your code's location (library frames such as `node_modules`, Node.js internals and PHP `vendor`, and line numbers are ignored); other errors by message
- If the server is down, the collector waits and continues where it left off

### Custom log format

If an app's logs aren't detected, enter its format in the app row: **Log format (optional): auto-detect** → **Log format**. Empty means auto-detect.

- Saved changes reach running collectors within about a minute, without running the install code again
- **Test**: paste up to 20 lines from the log file to see how each line is read before you save
- Up to 1,000 characters

Placeholders:

| Placeholder | Matches |
|---|---|
| `{time}` | Time, detected automatically: ISO 8601, `2026/12/09 14:00:00`, `09/Dec/2026:14:00:00 +0900`, `09-Dec-2026 14:00:00`, syslog (`Dec  9 14:00:00`), epoch seconds or milliseconds, `14:00:00` (today) |
| `{time:<pattern>}` | Time in a Java `DateTimeFormatter` pattern, e.g. `{time:yyyy/MM/dd HH:mm:ss.SSS}` |
| `{level}` | Level name like `ERROR` or `WARN`, or one letter like `E` |
| `{logger}` | Logger name, without spaces |
| `{message}` | Message. Required, exactly once. The rest of the line goes here |
| `{*}` | Any text to skip |
| `{{` / `}}` | A literal `{` / `}` |

- Spaces match one or more spaces. Other characters match as written
- Each line is matched from its start, it doesn't need to match to the end

Regular expression: start with `regex:`, then a Java regular expression. The named group `message` is required; `time`, `level` and `logger` are optional.

Examples:

```text
{time:yyyy/MM/dd HH:mm:ss.SSS} | {level} | {logger} | {message}
```

```text
regex:^(?<time>\d{4}/\d{2}/\d{2} \d{2}:\d{2}:\d{2}) \[(?<level>\w+)\] \d+#\d+: (?:\*\d+ )?(?<message>.*)
```

The second one reads an nginx error log.

**Python's built-in HTTP server** (`python3 -m http.server`): use this format
for its request and error lines.

```text
{*} - - [{time:dd/MMM/uuuu HH:mm:ss}] {message}
```

Example log lines:

```text
127.0.0.1 - - [10/Dec/2026 14:34:24] "GET / HTTP/1.1" 200 -
127.0.0.1 - - [10/Dec/2026 14:34:24] code 404, message File not found
127.0.0.1 - - [10/Dec/2026 14:34:24] "GET /missing HTTP/1.1" 404 -
```

The format skips the client address and keeps the remainder as the message,
including the HTTP status. Because the lines have no level or time zone, they
use `INFO` and the collector's time zone. Set the collector to the same time
zone as the Python server.

How lines are read:

- A matching line starts a new log. Other lines (like stack traces) are added to the log before. Lines that come before any matching line are dropped → the app shows **Log format doesn’t match**
- Times without a time zone use the collector's time zone. No time → time read, no level → `INFO`, no logger → app name
- An app with a log format is never auto-detected, and the format applies to every log file in the app's folder
- A line may take at most 50 ms to match. If that happens 3 times within 5 seconds, the collector stops using the format and auto-detects that app instead → **Log format not usable**

### Connection map

**Overview** shows every app → collector → Meerlog link, right below the summary cards. When everything is fine, it folds into one line; open it with **Show**. When a problem appears, it opens on its own.

| Link | Connected | Broken |
|---|---|---|
| Collector → Meerlog | A signal arrived in the last 90 seconds (collectors send one every 30 seconds) | No signal for 90 seconds, or never |
| App → collector | Log folder and log file read fine, and the health check passed | Health check failed, log folder or file missing, or read error |

- If the collector is disconnected, its apps show as unknown
- Health check URL (optional): the collector calls it every 30 seconds
  - Any response from 200 to 499 → alive. 500 or above, timeout (3 seconds) or no connection → down
  - Just the app address works, e.g. `http://localhost:8080`. `/actuator/health` is more accurate (DB problems → 503)
  - Must be reachable from the collector: Docker / Docker Compose collector → `localhost` is the collector container, not your app. Kubernetes → use the app's service address
  - Empty → only the log folder and file are checked
- Collectors older than 0.3.0 send no signal → shown as never connected. Run the install code again
- Apps with a [custom log format](#custom-log-format) also show its state:

| State | Meaning | Fix |
|---|---|---|
| Log format doesn’t match | Since the last signal, no line matched and some lines were dropped → logs are being lost | Fix the format with **Test** on sample lines, or clear it to auto-detect |
| Log format not usable | The collector couldn't use the format, or it was too slow → auto-detecting instead | Simplify the regular expression and check it with **Test** |
| Collector update needed | The collector is too old to support log formats | Run the install code again |

### Check the collector

Make your app write a log line, then look for it in **Logs**. If it doesn't show up, see the collector's own log:

| Method | Command |
|---|---|
| Docker / Docker Compose | `docker logs meerlog-collector` |
| Kubernetes | `kubectl logs daemonset/meerlog-collector` |
| Linux | `journalctl -u meerlog-collector` |
| Windows | `C:\meerlog-collector\collector.log` |

## 4. Notifications

Send alerts to Slack, Discord, Google Chat or Telegram. **Settings** → **Messenger alerts** → **Add channel**.

| Messenger | What to enter | Where to get it |
|---|---|---|
| Slack | Webhook URL (`https://hooks.slack.com/...`) | Slack app → Incoming Webhooks → add to a channel |
| Discord | Webhook URL (`https://discord.com/api/webhooks/...`) | Channel settings → Integrations → Webhooks |
| Google Chat | Webhook URL (`https://chat.googleapis.com/...`) | Space → Apps & integrations → Webhooks |
| Telegram | Bot token + chat ID | Create a bot with @BotFather → add the bot to the chat → chat ID |

Events, chosen per channel:

| Event | Default | Sent when |
|---|---|---|
| New issue | on | An error is seen for the first time |
| Issue reopened | on | A hidden issue happens again |
| Collector | off | A collector disconnects (no signal for 90 seconds) or comes back |
| App | off | An app goes down (health check failed, log folder or file missing) or recovers |

- **Send test** sends a test message right away
- **Meerlog address** (optional): adds a link to the issue or collector in each message, e.g. `https://meerlog.example.com`
- The Meerlog server must reach the messenger over the internet. Proxies aren't supported yet
- At most 10 messages per minute per channel. Extra ones are dropped and counted in the next message
- Collector and app alerts start from the state after a server restart: changes while the server was down aren't sent
- Webhook URLs and bot tokens are stored in the database as is and are never shown again in the UI or API

## 5. AI analysis

Optional. An AI agent inside Meerlog looks through the stored issues and logs, and writes up what went wrong, the evidence and what to do. Off until you connect an AI.

1. **Settings → AI analysis**: enter the API address, model and API key (if the server needs one) → save → **Test connection**
2. **AI analysis** menu: type a question, or leave it empty to check the whole period. On an issue page, use **Find the cause with AI**

Any server with an OpenAI-compatible chat completions API works, as long as the model supports tool calling:

| AI | API address | API key |
|---|---|---|
| Ollama | `http://<server IP>:11434/v1` | Not needed |
| vLLM | `http://<server IP>:8000/v1` | Only if you set one |
| OpenAI | `https://api.openai.com/v1` | Required |
| Google Gemini | `https://generativelanguage.googleapis.com/v1beta/openai` | Required |
| Anthropic Claude | `https://api.anthropic.com/v1` | Required |

- No internet: run Ollama or vLLM on your own network and bring in the model file. The Meerlog image doesn't contain an AI model
- Ollama: start it with `OLLAMA_CONTEXT_LENGTH=64000`. The default can be as low as 4K, which is too short for logs. To accept connections from the Meerlog container, also set `OLLAMA_HOST=0.0.0.0` and limit who can reach that port with a firewall
- vLLM: turn on tool calling with `--enable-auto-tool-choice` and the `--tool-call-parser` for your model

**What is sent**: the log lines and issues the agent looks up go to the address you entered, and nowhere else. Values after names such as `password`, `token` or `api_key` are replaced with `***` first, but other personal data or secrets are not detected. Check your logs before using an external service.

- The agent can only read logs and issues. Each analysis shows what it looked up
- Analyses run one at a time, and are deleted after the log retention period
- The API key is stored in the database as is and is never shown again in the UI or API. Changing the API address removes it

## Configuration

Set as environment variables on the server container.

| Variable | Default | Description |
|---|---|---|
| `LOG_RETENTION_DAYS` | `30` | Days to keep logs. The value set in the UI takes precedence |
| `PASSWORD_MAX_AGE_DAYS` | `90` | After this many days the admin must set a new password on the next login |
| `MEERLOG_TLS` | (off) | `on` turns on built-in HTTPS on port 443 → [HTTPS](#https) |
| `COOKIE_SECURE` | `false` | Send the session cookie only over HTTPS. Set `true` with `MEERLOG_TLS` |
| `DB_URL` | (built-in PostgreSQL) | Use an external PostgreSQL, e.g. `jdbc:postgresql://db:5432/meerlog` |
| `DB_USER` / `DB_PASSWORD` | `monitor` / `monitor` | External PostgreSQL credentials |
| `COLLECTOR_IMAGE` | `ghcr.io/kill9691/meerlog-collector:<server version>` | Collector image used in Docker / Kubernetes install codes. Change it if you copy the image to a private registry. The server image works here too |

External PostgreSQL:

- PostgreSQL 18, an empty database. Tables are created on first start
- With `DB_URL` set, the built-in PostgreSQL doesn't start and the data volume isn't needed
- Kubernetes: put `DB_PASSWORD` in a Secret and reference it with `valueFrom.secretKeyRef`

## HTTPS

TLS is off by default, so passwords and tokens travel in plain text. On anything but a trusted internal network, use one of these.

### Built-in TLS

Set `MEERLOG_TLS=on` and publish port 443. With TLS on, Meerlog serves the full app over HTTPS and limits HTTP on port 80 to what a same-host collector needs: it accepts only log ingest (`/api/logs`, `/api/collectors/heartbeat`) and install downloads over HTTP, returns 403 for every other API, and redirects the UI to HTTPS. Passwords and admin sessions never travel over HTTP, while a collector on the same host keeps using `http://localhost`.

- **Keep HTTP off other machines**: publish port 80 on localhost only (`127.0.0.1:8081:80`) and publish HTTPS (443) to everyone. Inside Docker/WSL2 the container can't tell a same-host request from a remote one by IP, so binding HTTP to localhost is what actually blocks other machines from HTTP; the same-host collector still reaches `http://localhost:8081`.
- **Certificate**: mount your own `cert.pem` and `key.pem` into `/var/lib/postgresql/meerlog-tls/`. If none is there, a self-signed certificate is generated on first start and kept in the data volume (browsers warn on self-signed). Set `MEERLOG_TLS_CN` to the server's hostname so the certificate matches.
- Set `COOKIE_SECURE=true` so the session cookie is only sent over HTTPS.
- **Collectors on other machines** must use the `https://` address and must trust the certificate. A self-signed certificate is **not** trusted by default, so either use a CA-signed certificate or import the certificate into the collector host's Java truststore (`cacerts`). A collector on the same host keeps using `http://localhost` and needs no certificate.
- The UI's HTTP→HTTPS redirect targets the standard HTTPS port (443). If you publish HTTPS on another port, open the `https://` address directly.

```yaml
services:
  meerlog:
    image: ghcr.io/kill9691/meerlog:<version>
    ports:
      - "127.0.0.1:8081:80"   # HTTP on this machine only (same-host collector + installs)
      - "443:443"
    environment:
      MEERLOG_TLS: "on"
      COOKIE_SECURE: "true"
      # MEERLOG_TLS_CN: meerlog.example.com
    volumes:
      - meerlog-data:/var/lib/postgresql
```

### Reverse proxy

Or put an HTTPS reverse proxy (or a TLS Ingress) in front.

- Forward every path to port 80 of the container
- Allow request bodies of at least 20 MB
- Use the `https://` address as the server URL in collector settings

## Upgrade

Data stays in the volume. Back up first.

| Install | Steps |
|---|---|
| Docker | `docker pull ghcr.io/kill9691/meerlog:<tag>` → `docker rm -f meerlog` → run the same `docker run` command with the new tag |
| Docker Compose | Change the tag → `docker compose pull` → `docker compose up -d` |
| Kubernetes | `kubectl set image deployment/meerlog meerlog=ghcr.io/kill9691/meerlog:<tag>`. With `latest`: `kubectl rollout restart deployment/meerlog` |

The first start after upgrading to v0.5.0 counts the logs of the last 7 days once. Depending on how many logs you have, the server may take from tens of seconds to a few minutes longer to start (about 5 seconds for about 37,000 logs). Meanwhile collectors keep retrying, so no logs are lost. If you go back to an older version afterwards, the new tables stay and the logs collected during that time are missing from the 7-day chart when you upgrade again.

## Backup and restore

Docker, built-in PostgreSQL. Stop the server so the files are consistent.

Backup:

```bash
docker stop meerlog
docker run --rm --entrypoint tar \
  -v meerlog-data:/var/lib/postgresql -v "$(pwd)":/backup \
  ghcr.io/kill9691/meerlog:latest czf /backup/meerlog-backup.tar.gz -C /var/lib/postgresql .
docker start meerlog
```

Restore into a new, empty volume:

```bash
docker volume create meerlog-data-restored
docker run --rm --entrypoint tar \
  -v meerlog-data-restored:/var/lib/postgresql -v "$(pwd)":/backup \
  ghcr.io/kill9691/meerlog:latest xzf /backup/meerlog-backup.tar.gz -C /var/lib/postgresql
```

Then start the server with `-v meerlog-data-restored:/var/lib/postgresql`.

- Windows PowerShell: use `${PWD}` instead of `"$(pwd)"`
- Kubernetes: scale down with `kubectl scale deployment/meerlog --replicas=0`, back up the volume with your storage's snapshot tool, then scale back to 1
- External PostgreSQL: use your usual database backup

## Reset the admin password

Delete the account, then create a new one right away in the UI.

```bash
docker exec meerlog psql -U monitor -c "DELETE FROM account"
# Kubernetes
kubectl exec deployment/meerlog -- psql -U monitor -c "DELETE FROM account"
```

- Until the new account is created, the first visitor becomes the admin → do it immediately
- Built-in PostgreSQL only. External PostgreSQL: run the same SQL there

## Uninstall

Server:

| Install | Remove the server | Also delete all data |
|---|---|---|
| Docker | `docker rm -f meerlog` | `docker volume rm meerlog-data` |
| Docker Compose | `docker compose down` | `docker compose down -v` |
| Kubernetes | `kubectl delete deployment/meerlog service/meerlog` | `kubectl delete pvc/meerlog-data` |

Collector:

| Method | Command |
|---|---|
| Docker | `docker rm -f meerlog-collector && docker volume rm meerlog-collector-state` |
| Docker Compose | `docker compose down -v` in the folder with the collector's `docker-compose.yml` |
| Kubernetes | `kubectl delete daemonset/meerlog-collector secret/meerlog-collector`, then delete `/var/lib/meerlog-collector` on each node |
| Linux | `systemctl disable --now meerlog-collector && rm -rf /opt/meerlog-collector /etc/systemd/system/meerlog-collector.service && systemctl daemon-reload` |
| Windows | See below |

Windows, in Windows PowerShell as administrator:

```powershell
Unregister-ScheduledTask -TaskName meerlog-collector -Confirm:$false
Get-Process java -ErrorAction SilentlyContinue | Where-Object Path -like 'C:\meerlog-collector\*' | Stop-Process -Force
cmd /c rmdir /s /q C:\meerlog-collector
```

- Use `rmdir`, not `Remove-Item -Recurse` → `C:\meerlog-collector\logs` holds links to your apps' log folders, and `rmdir` removes only the links
- Then delete the collector in the UI → its token stops working

## Troubleshooting

| Symptom | Cause / fix |
|---|---|
| `502` right after start | The server is still starting. Wait about a minute |
| Collector can't connect | Check the server URL in collector settings: not `localhost`, reachable from that machine, firewall open |
| Other machines can't reach the server on Windows Podman | Podman on Windows publishes ports on `127.0.0.1` only → extra network setup needed |
| No logs appear | Only lines written after the collector started are sent. Check the log format ([supported formats](#what-gets-collected), [custom log format](#custom-log-format)), the file name (`*.log`, `*.json`, `*.jsonl`) and the log encoding |
| An app shows **Log format doesn’t match**, **Log format not usable** or **Collector update needed** | See the log format states under [Connection map](#connection-map) |
| Collector stopped sending | The collector was deleted in the UI, so its token no longer works → add it again and rerun the install code |
| Collector and server on the same Windows Podman machine: `I/O error on POST request for "http://localhost:8081/api/logs"` | Inside the collector container, `localhost` is the container itself → add `--network host` to `podman run` (Docker Compose: `network_mode: host` under `collector`) and use `http://localhost:8081` as the server URL |
