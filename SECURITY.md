# Security policy

## Supported versions

Security fixes are developed against the latest release and the `main` branch. Older releases may be unsupported when an issue depends on upstream YouTube, Android, desktop, or packaging behavior.

## Reporting a vulnerability

Please do not open a public issue for a suspected vulnerability. Report it privately through the security contact published in the repository's GitHub security settings, including:

- the affected repository, version, platform, and build variant;
- a concise description and reproduction steps;
- the security impact and any known workaround; and
- sanitized logs or a minimal proof of concept where safe.

Allow time for the maintainers to acknowledge the report, reproduce it, prepare a fix, and coordinate disclosure. Do not include account cookies, PO tokens, signed media URLs, personal identifiers, private messages, or authenticated request captures in reports.

## Security boundaries

Muzik interacts with YouTube/InnerTube-derived services, player JavaScript, signed media URLs, optional third-party integrations, and user-provided or downloaded media. These dependencies can change without notice and may have regional, account, bot-detection, or terms-of-service constraints. Muzik is not affiliated with YouTube or Google.

The project should fail closed when it cannot validate a cipher, media URL, certificate, archive, protocol payload, or authentication state. Network requests and parsers must use explicit timeouts, response-size limits, cancellation, and redaction. Never persist or publish cookies, PO tokens, signed URLs, account identifiers, or raw authenticated protocol payloads in registries, logs, fixtures, telemetry, releases, or support prompts.

Optional services such as Last.fm, Shazam, Discord, casting providers, lyrics providers, and Listen Together servers must be independently disableable. A failure in an optional integration must not weaken core playback or expose credentials to another integration.

## Release and supply-chain expectations

Write-capable automation is limited to dedicated release/version workflows. New workflows should default to read-only permissions, use short-lived or narrowly scoped credentials, validate exact versions and checksums, and retain a last-known-good release. Changes to signing keys, release permissions, or artifact publication require maintainer review.

Third-party dependencies, generated code, FFmpeg, SQLite, Bento4, NewPipe-derived code, fonts, and platform SDKs must retain their notices and be reviewed under their applicable licenses.
