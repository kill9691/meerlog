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

- No built-in TLS: run Meerlog on an internal network or behind an HTTPS reverse proxy
- No login attempt limit
- Until an account exists, the first visitor becomes the admin: create the admin account right after install
