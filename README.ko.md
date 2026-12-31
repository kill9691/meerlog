# Meerlog

[English](README.md) | [한국어](README.ko.md)

[![Release](https://img.shields.io/github/v/release/kill9691/meerlog)](https://github.com/kill9691/meerlog/releases)
[![License: AGPL v3](https://img.shields.io/badge/license-AGPL--3.0-blue)](LICENSE)
[![Sponsor](https://img.shields.io/badge/sponsor-GitHub%20Sponsors-ea4aaa?logo=githubsponsors)](https://github.com/sponsors/kill9691)

**컨테이너 하나로 끝나는 셀프호스팅 로그 모니터링. Elasticsearch도, SDK도, SaaS 요금도 필요 없습니다.**

망보는 미어캣처럼 앱을 지켜봅니다.
Spring Boot, 자바, Python, Node.js, PHP, JSON 로그를 쓰는 앱이 이미 남기고 있는 로그 파일을 읽어, 여러 PC에서 난 같은 에러를 이슈 하나로 묶고, 한곳에서 검색합니다.

![Meerlog 데모](docs/images/demo.gif)

> [!IMPORTANT]
> **알려진 한계 — 다른 PC에서 접속하게 하기 전에 확인하세요**
>
> - **TLS 기본 꺼짐**: 비밀번호와 토큰이 평문으로 오갑니다. 믿을 수 있는 내부망이 아니면 내장 TLS(`MEERLOG_TLS=on`)를 켜거나 앞에 HTTPS 리버스 프록시를 두세요 → [HTTPS](docs/install.ko.md#https)
> - **처음 접속한 사람이 관리자**: 계정이 없는 동안에는 누구든 Meerlog를 열면 관리자 계정을 만들 수 있습니다. 설치 직후, 다른 사람이 접속할 수 있게 되기 전에 바로 만드세요
>
> 더 보기: [알려진 한계 전체](#알려진-한계)

**성능**: 로그 100만 건이 쌓인 상태에서 필터 조회 약 0.1초, 최근 24시간 키워드 검색 약 0.3초 → [벤치마크](docs/benchmark.ko.md)

## 특징

- **컨테이너 하나**: 화면, 서버, PostgreSQL이 이미지 하나에. `docker run` 한 번이면 끝
- **앱 수정 없음**: PC마다 작은 수집기가 앱이 이미 쓰는 로그 파일을 읽음. 앱에 SDK·에이전트 추가 없음
- **여러 로그 형식 자동 인식**: Spring Boot, Logback·Log4j2, Python `logging`, PHP Monolog·Laravel·`error_log`, 한 줄 JSON 로그(Spring Boot 구조화 로그, pino, winston, bunyan, Monolog, zap, zerolog, structlog, Serilog …). 그 밖의 형식은 화면에서 앱마다 자리표시자나 정규식으로 로그 형식 입력
- **문제를 한 화면에서**: **현황**에 최근 1시간 에러(직전 1시간 대비), 오늘 새 이슈, 연결된 수집기, 문제 있는 앱과 새·재발·급증 이슈 표시. 로그 추이 그래프는 최근 1시간·24시간·7일, 기본으로 ERROR·WARN만 표시, 점을 누르면 그 시간 로그로 이동
- **모든 PC를 한눈에**: 연결도에 앱 → 수집기 → Meerlog 연결을 모두 표시, 수집기 멈춤·로그 파일 없음·헬스 체크 실패는 끊김으로 표시
- **에러는 이슈로**: 같은 코드 위치에서 난 같은 예외는 모든 PC를 통틀어 하나로 집계. 자바·Python·Node.js·PHP 스택트레이스 인식, 그 밖의 에러는 메시지 기준
- **화면에서 수집기 설치**: 양식 입력 → Docker, Docker Compose, Kubernetes, Linux, Windows 설치 코드 복사
- **AI 분석 내장**: 무엇이 왜 잘못됐는지 물으면 AI 에이전트가 쌓인 로그와 이슈를 조회해 원인과 근거를 정리. 사내 Ollama·vLLM(인터넷 불필요)이나 OpenAI 호환 API 연결. 연결하기 전에는 꺼져 있음 → [가이드](docs/install.ko.md#5-ai-분석)
- **AI 도구 연결**: MCP(`/api/mcp`, 읽기 전용)로 AI 도구 연결, 조회용 토큰으로 스크립트 조회
- **밝은·어두운 화면, 영어·한국어**. 화면은 외부 글꼴·CDN을 쓰지 않음

| 현황 | 어두운 화면 |
|---|---|
| ![현황](docs/images/dashboard.ko.png) | ![어두운 화면](docs/images/dashboard-dark.ko.png) |
| **이슈** | **이슈 상세** |
| ![이슈](docs/images/issues.ko.png) | ![이슈 상세](docs/images/issue.ko.png) |
| **로그 검색** | **수집기 설치 코드** |
| ![로그 검색](docs/images/logs.ko.png) | ![설치 코드](docs/images/install.ko.png) |

<details>
<summary>휴대폰</summary>

<img src="docs/images/mobile.ko.png" alt="휴대폰" width="320">

</details>

### 구조

```
[PC1, PC3, ...]                       [PC2]
앱 → 로그 파일 → 수집기 ── HTTP ──▶ Meerlog (화면 + 서버 + PostgreSQL)
 ▲                 │                   ▲
 └── 헬스 체크 ────┘                 사용자
```

- 수집기: 새 로그 줄 전송 + 30초마다 상태 신호(로그 파일 유무, 헬스 체크 결과)
- 헬스 체크 주소: 앱별 선택(예: `/actuator/health`) → [연결도](docs/install.ko.md#연결도)

## 빠른 시작

필요: x64, Docker / Podman / Kubernetes. 자세한 설치: [docs/install.ko.md](docs/install.ko.md). 인터넷이 없으면 → [오프라인 설치](docs/install.ko.md#오프라인-설치-인터넷-없음)

### Docker

```bash
docker run -d --name meerlog \
  -p 8081:80 \
  -v meerlog-data:/var/lib/postgresql \
  --stop-timeout 60 \
  --restart unless-stopped \
  ghcr.io/kill9691/meerlog:latest
```

http://localhost:8081 접속

### Kubernetes

```bash
kubectl apply -f https://raw.githubusercontent.com/kill9691/meerlog/main/deploy/kubernetes/meerlog.yaml
kubectl port-forward service/meerlog 8081:80
```

http://localhost:8081 접속. 다른 PC의 수집기가 접속하려면 Ingress, `LoadBalancer`, `NodePort`로 서비스 공개 → [가이드](docs/install.ko.md#kubernetes)

### 다음 단계

1. **바로 관리자 계정 생성** → 계정이 없으면 처음 접속한 사람이 관리자
2. **수집기** 메뉴 → 수집기 추가(앱별 헬스 체크 주소는 선택) → 설치 코드 복사 (Docker, Kubernetes, Linux, Windows)
3. 앱이 로그를 쓰는 PC마다 설치 코드 실행

설정, HTTPS, 업데이트, 백업: [설치 가이드](docs/install.ko.md)

## 알려진 한계

- TLS 기본 꺼짐, 처음 접속한 사람이 관리자 → [맨 위 안내](#meerlog) 참고
- 수집기 설치 코드: x64만
- 처음부터 날짜 붙은 이름의 로그 파일(`app.2026-12-04.log`, Laravel `daily` 채널) 미수집
- 사용자 로그 형식은 앱 폴더의 모든 로그 파일에 같이 적용
- 수집기가 읽기 전에 로그 파일이 두 번 이상 교체되면 중간 파일 로그 유실
- Windows Podman: 포트가 `127.0.0.1`에서만 열림 → 다른 PC에서 접속하려면 네트워크 설정 필요

## 소스에서 빌드

필요: JDK 25, Node.js 26, Docker 또는 Podman

```bash
# 수집기 이미지 (Meerlog 이미지가 여기서 collector.jar를 가져감)
docker build -t meerlog-collector collector

# Meerlog 이미지
docker compose -f monitor/docker-compose.yml up -d --build

# demo-app/logs/<앱>/에 로그를 남기는 테스트 앱
# spring http://localhost:8080 (/ok /npe /boom); node :8083, php :8084, custom :8085 (각각 /ok /error /boom)
docker compose -f demo-app/docker-compose.yml up -d --build
```

| 폴더 | 역할 |
|---|---|
| `collector/` | 수집기 (Spring Boot) |
| `monitor/server/` | 서버: 로그 저장, 조회 API (Spring Boot) |
| `monitor/ui/` | 화면 (React + TypeScript) |
| `demo-app/spring/` | 테스트 앱: Spring Boot 기본 로그 |
| `demo-app/node/` | 테스트 앱: Node.js pino·winston JSON |
| `demo-app/php/` | 테스트 앱: PHP Monolog 글자, Monolog JSON, `error_log` |
| `demo-app/custom/` | 사용자 로그 형식 테스트 앱. 화면에 입력할 형식: `demo-app/docker-compose.yml` 주석 |
| `deploy/kubernetes/` | Kubernetes 배포 파일 |

## 후원

Meerlog는 무료 오픈소스입니다. 후원금은 유지보수, 보안 수정, 더 많은 로그 형식 지원, 설치 가이드 개선에 쓰입니다.

[GitHub Sponsors에서 Meerlog 후원하기](https://github.com/sponsors/kill9691)

## 라이선스

[GNU Affero General Public License v3.0](LICENSE)
