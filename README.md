# Meerlog

[English](README.md) | [한국어](README.ko.md)

Self-hosted log monitoring you can install with a single container.
Like a meerkat on lookout, it keeps watch over your apps.
Collect logs from your apps, group errors into issues, and search everything in one place.

```
[PC1, PC3, ...]                          [PC2]
app → log files → collector ── HTTP ──▶ Meerlog (UI + server + PostgreSQL)
                                          ▲
                                        you
```

## Features

- **Log collection**: a lightweight collector tails Spring Boot log files on each machine and ships them to the server
- **Error grouping**: the same error from many machines becomes one issue, grouped by exception type and code location
- **Dashboard**: live overview, issue list, log search, settings
- **One image**: web UI, server and PostgreSQL in a single image. Data lives in a separate volume
- **Collector install from the UI**: save collector settings, copy the generated install code (Docker, Kubernetes, Linux systemd, Windows)
- **Read tokens & MCP**: query logs and issues from scripts, or connect AI tools through MCP (`/api/mcp`, read only)
- **Offline friendly**: no external fonts or CDNs
- **English / Korean UI**

## Quick start

Requirements: Docker or Podman, x64.

```bash
docker run -d --name meerlog \
  -p 8081:80 \
  -v meerlog-data:/var/lib/postgresql \
  --stop-timeout 60 \
  --restart unless-stopped \
  ghcr.io/kill9691/meerlog:latest
```

1. Open http://localhost:8081
2. **Create the admin account right away** — the first visitor becomes the admin
3. Go to **Collectors** → add a collector → copy the install code
4. Run the install code on each machine where your apps write logs

### Configuration

| Variable | Default | Description |
|---|---|---|
| `LOG_RETENTION_DAYS` | `30` | Days to keep logs. The value set in the UI takes precedence |
| `DB_URL` | (built-in PostgreSQL) | Use an external PostgreSQL, e.g. `jdbc:postgresql://db:5432/monitor` |
| `DB_USER` / `DB_PASSWORD` | `monitor` / `monitor` | External PostgreSQL credentials |

- Never attach the same data volume to two containers → data corruption

### Collector

- One collector per machine; it can watch many apps
- One app = one log folder, mounted at `/logs/<app name>`. The folder name becomes the app name
- Only `*.log` files in each app folder. Rotated files with dates or numbers are skipped
- Collects only lines written **while the collector is running**
- Log format: Spring Boot default format
- If the server is down, the collector waits and resumes where it left off

## Known limitations

- **No TLS**: passwords and tokens travel in plain text. Use only on an internal network, or put an HTTPS reverse proxy in front
- No login attempt limit
- Collector install code: x64 only
- Log files that already have a date in their name from the start (`app.2026-12-04.log`) are not collected
- If a log file rotates two or more times before the collector reads it, the logs in between are lost
- On Windows Podman, published ports listen on `127.0.0.1` only → other machines need extra network setup

## Build from source

Requirements: JDK 25, Node.js 26, Docker or Podman.

```bash
# collector image (bundled into the Meerlog image)
docker build -t meerlog-collector collector
docker tag meerlog-collector docker.io/library/meerlog-collector
docker save -o monitor/collector.tar docker.io/library/meerlog-collector

# Meerlog image
docker compose -f monitor/docker-compose.yml up -d --build

# demo app that writes logs (http://localhost:8080 — /ok /npe /boom)
docker compose -f demo-app/docker-compose.yml up -d --build
```

| Folder | Role |
|---|---|
| `collector/` | Collector (Spring Boot) |
| `monitor/server/` | Server: log storage, query API (Spring Boot) |
| `monitor/ui/` | Web UI (React + TypeScript) |
| `demo-app/` | Demo app for testing |

## License

[GNU Affero General Public License v3.0](LICENSE)
