# Meerlog

[English](README.md) | [한국어](README.ko.md)

[![Release](https://img.shields.io/github/v/release/kill9691/meerlog)](https://github.com/kill9691/meerlog/releases)
[![License: AGPL v3](https://img.shields.io/badge/license-AGPL--3.0-blue)](LICENSE)
[![Sponsor](https://img.shields.io/badge/sponsor-GitHub%20Sponsors-ea4aaa?logo=githubsponsors)](https://github.com/sponsors/kill9691)

**Self-hosted log monitoring in a single container. No Elasticsearch. No SDK. No SaaS bills.**

Like a meerkat on lookout, Meerlog keeps watch over your apps.
It reads the log files your Spring Boot, Java, Python, Node.js, PHP and JSON-logging apps already write, groups the same error from many machines into one issue, and lets you search everything in one place.

![Meerlog demo](docs/images/demo.gif)

> [!IMPORTANT]
> **Known limitations — read before exposing Meerlog to other machines**
>
> - **TLS is off by default**: passwords and tokens travel in plain text. On an untrusted network, turn on built-in TLS (`MEERLOG_TLS=on`) or put an HTTPS reverse proxy in front → [HTTPS](docs/install.md#https)
> - **The first visitor becomes the admin**: until an account exists, anyone who opens Meerlog can create the admin account. Create it right after installing, before other people can reach the server
>
> More: [all known limitations](#known-limitations)

**Performance**: with 1,000,000 logs stored, filtered queries in about 0.1 s, keyword search over the last 24 hours in about 0.3 s → [benchmark](docs/benchmark.md)

## Why Meerlog

- **One container**: web UI, server and PostgreSQL in a single image. `docker run` and you're done
- **No app changes**: a small collector tails the log files your apps already write. No SDK, no agent in your app
- **Many log formats, detected automatically**: Spring Boot, Logback / Log4j2, Python `logging`, PHP Monolog / Laravel and `error_log`, and one-line JSON logs (Spring Boot structured logging, pino, winston, bunyan, Monolog, zap, zerolog, structlog, Serilog …). For anything else, enter the app's log format in the UI, with placeholders or a regular expression
- **Spot problems on one screen**: **Overview** shows errors in the last hour compared with the hour before, new issues today, connected collectors and apps with problems, plus new, reopened and surging issues. The log volume chart covers the last hour, 24 hours or 7 days, shows ERROR and WARN by default, and a click on a point opens the logs of that time
- **See every machine at a glance**: the connection map shows each app → collector → Meerlog link and marks the broken ones: a collector that stopped, a missing log file, a failed health check
- **Errors become issues**: the same exception from the same code location is counted once, across all machines. Java, Python, Node.js and PHP stack traces are understood; other errors are grouped by message
- **Install collectors from the UI**: fill in a form, copy the generated install code for Docker, Docker Compose, Kubernetes, Linux or Windows
- **Built-in AI analysis**: ask why something broke, and an AI agent looks through the stored logs and issues and writes up the cause with evidence. Works with a local Ollama or vLLM (no internet needed) or any OpenAI-compatible API. Off until you connect one → [guide](docs/install.md#5-ai-analysis)
- **AI ready**: connect AI tools through MCP (`/api/mcp`, read only), or query logs and issues with read tokens
- **Light, dark, English, Korean**; the UI loads no external fonts or CDNs

| Overview | Dark mode |
|---|---|
| ![Overview](docs/images/dashboard.png) | ![Dark mode](docs/images/dashboard-dark.png) |
| **Issues** | **Issue detail** |
| ![Issues](docs/images/issues.png) | ![Issue detail](docs/images/issue.png) |
| **Log search** | **Collector install code** |
| ![Log search](docs/images/logs.png) | ![Install code](docs/images/install.png) |

<details>
<summary>Phone</summary>

<img src="docs/images/mobile.png" alt="Phone" width="320">

</details>

### How it works

```
[PC1, PC3, ...]                          [PC2]
app → log files → collector ── HTTP ──▶ Meerlog (UI + server + PostgreSQL)
 ▲                    │                    ▲
 └── health check ────┘                   you
```

- The collector sends new log lines, plus a status signal every 30 seconds: log file found or not, health check result
- Health check URL is optional, per app (e.g. `/actuator/health`) → [connection map](docs/install.md#connection-map)

## Quick start

Requirements: x64, Docker / Podman / Kubernetes. Full guide: [docs/install.md](docs/install.md). No internet? → [offline install](docs/install.md#offline-install-no-internet)

### Docker

```bash
docker run -d --name meerlog \
  -p 8081:80 \
  -v meerlog-data:/var/lib/postgresql \
  --stop-timeout 60 \
  --restart unless-stopped \
  ghcr.io/kill9691/meerlog:latest
```

Open http://localhost:8081

### Kubernetes

```bash
kubectl apply -f https://raw.githubusercontent.com/kill9691/meerlog/main/deploy/kubernetes/meerlog.yaml
kubectl port-forward service/meerlog 8081:80
```

Open http://localhost:8081. For collectors on other machines, expose the service with an Ingress, `LoadBalancer` or `NodePort` → [guide](docs/install.md#kubernetes)

### Next

1. **Create the admin account right away** — the first visitor becomes the admin
2. Go to **Collectors** → add a collector, with an optional health check URL per app → copy the install code (Docker, Kubernetes, Linux, Windows)
3. Run the install code on each machine where your apps write logs

Configuration, HTTPS, upgrade, backup: [install guide](docs/install.md)

## Known limitations

- TLS is off by default, and the first visitor becomes the admin → see [the note at the top](#meerlog)
- Collector install code: x64 only
- Log files that already have a date in their name from the start (`app.2026-12-04.log`, Laravel `daily` channel) are not collected
- A custom log format applies to every log file in the app's folder
- If a log file rotates two or more times before the collector reads it, the logs in between are lost
- On Windows Podman, published ports listen on `127.0.0.1` only → other machines need extra network setup

## Build from source

Requirements: JDK 25, Node.js 26, Docker or Podman.

```bash
# collector image (the Meerlog image takes collector.jar from it)
docker build -t meerlog-collector collector

# Meerlog image
docker compose -f monitor/docker-compose.yml up -d --build

# demo apps that write logs to demo-app/logs/<app>/
# spring http://localhost:8080 (/ok /npe /boom); node :8083, php :8084, custom :8085 (each /ok /error /boom)
docker compose -f demo-app/docker-compose.yml up -d --build
```

| Folder | Role |
|---|---|
| `collector/` | Collector (Spring Boot) |
| `monitor/server/` | Server: log storage, query API (Spring Boot) |
| `monitor/ui/` | Web UI (React + TypeScript) |
| `demo-app/spring/` | Demo app: Spring Boot default log |
| `demo-app/node/` | Demo app: Node.js pino and winston JSON |
| `demo-app/php/` | Demo app: PHP Monolog text, Monolog JSON, `error_log` |
| `demo-app/custom/` | Demo app for custom log formats. Formats to enter in the UI: comments in `demo-app/docker-compose.yml` |
| `deploy/kubernetes/` | Kubernetes manifest |

## Sponsor

Meerlog is free and open source. Sponsorships help fund maintenance, security fixes, support for more log formats, and better installation guides.

[Sponsor Meerlog on GitHub Sponsors](https://github.com/sponsors/kill9691)

## License

[GNU Affero General Public License v3.0](LICENSE)
