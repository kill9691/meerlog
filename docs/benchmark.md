# Benchmark

[English](benchmark.md) | [한국어](benchmark.ko.md)

How fast Meerlog stores and searches logs with 1,000,000 logs in the database.
These numbers come from one machine and one data set. Your results will differ with hardware and data.

## Setup

| Item | Value |
|---|---|
| Meerlog | v0.4.0, single container (`meerlog` image with the built-in PostgreSQL), default settings |
| CPU | Intel Core Ultra 5 225H |
| RAM | 16 GB |
| OS | Windows 11 + Podman machine (VM: 14 CPUs, 7.7 GB memory) |

## Data

- 1,000,000 logs spread over 7 days
- 10 apps
- Levels: ERROR 2% (each with a Java stack trace of about 17 lines), WARN 8%, INFO 90%
- Database size after loading: 249 MB

## Ingestion

| Method | Batch size | Client | Throughput |
|---|---|---|---|
| HTTP `POST /api/logs` | 1,000 logs | One Python client, 4 threads | About 1,550–1,750 logs/s |

The client is most likely the bottleneck here, not the server. This is not the server's upper limit.

## Queries

Each query calls the same HTTP API the web UI uses, and is repeated several times. Times are in milliseconds.

| Query | Median (ms) | Max (ms) |
|---|---:|---:|
| Latest 100 logs, last 1 h | 98 | 277 |
| Latest 100 logs, last 24 h | 99 | 187 |
| Latest 100 logs, last 7 days | 73 | 255 |
| ERROR only, last 24 h | 54 | 80 |
| ERROR only, last 7 days | 41 | 57 |
| One app, last 7 days | 26 | 30 |
| Keyword (common word), last 24 h | 197 | 332 |
| Keyword (rare id), last 24 h | 326 | 416 |
| Keyword (rare id), last 7 days | 1171 | 2046 |
| Issue list | 28 | 57 |
| Overview chart, last 1 h | 64 | 134 |

- Queries filtered by time range, level or app return in about 0.1 s
- Keyword search gets slower as the time range grows: a rare id over 7 days takes about 1.2 s

## Method

The measurement scripts are not published. This is how the test was run, so you can repeat it with your own tools.

1. Start a fresh Meerlog container with default settings, create the admin account and add a collector to get its token
2. Generate 1,000,000 logs spread over the last 7 days across 10 apps, with the level ratio above. ERROR logs carry a Java stack trace
3. Send them with `POST /api/logs` in batches of 1,000, using the collector token
4. Call the query APIs over HTTP, logged in or with a read token, and repeat each query to get the median and maximum
   - Log search: `GET /api/logs` with `limit=100` and the `hours`, `level`, `app` or `keyword` parameters
   - Issue list: `GET /api/issues`
   - Overview chart: `GET /api/logs/counts`
