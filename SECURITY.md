# Security Policy

## Supported versions

Only the latest release receives security fixes.

## Reporting a vulnerability

Please **do not** open a public issue for security problems.

Report privately through GitHub:
[Security → Report a vulnerability](https://github.com/kill9691/meerlog/security/advisories/new)

Include:

- Affected version (image tag or commit)
- Steps to reproduce
- Impact (what an attacker can do)

You will get a reply within 7 days. Once a fix is released, the advisory will be published with credit to you, unless you prefer to stay anonymous.

## Known limitations

These are by design for now and are listed in the [README](README.md#known-limitations). Reports about them are welcome only if you find a way to make them worse than described.

- TLS is off by default: on an untrusted network, turn on built-in TLS (`MEERLOG_TLS=on`) or run behind an HTTPS reverse proxy. With built-in TLS on, HTTP (port 80) accepts only same-host collector ingest and install downloads — login, the UI and admin APIs are served over HTTPS only — and HTTP should be published on localhost so other machines reach the server over HTTPS alone ([HTTPS](docs/install.md#https))
- Until an account exists, the first visitor becomes the admin: create the admin account right after install

Login attempts are rate-limited per client IP, and responses carry `Content-Security-Policy`, `X-Frame-Options`, `X-Content-Type-Options` and `Referrer-Policy`. The admin password is bcrypt-hashed, must contain letters, numbers and a special character (10+ characters), and must be renewed every `PASSWORD_MAX_AGE_DAYS` days (default 90).
