# Privacy and data flow

This document describes the categories of data Muzik may handle so users can make informed choices. Exact behavior can vary by build variant, platform, enabled integration, account state, and upstream service availability.

## Core playback and browsing

Muzik sends search, browse, playback, lyrics, and account requests to YouTube/InnerTube-derived endpoints and media delivery hosts. Requests may include the selected locale, device/application capabilities, and authentication state when the user chooses to sign in. Media URLs can be signed and short-lived; they must not be written to logs, crash reports, issue attachments, or shared diagnostics.

Muzik stores local application state such as settings, queue/history data, downloaded media and metadata, artwork, lyrics, and cached provider responses as needed for the enabled features. Users should be able to clear local data using the platform's application controls. Backups may include application state when the user or operating system enables backup; users should review their platform backup settings.

## Account and authentication data

Signing in can expose account/library/playlist data to the upstream service. Authentication material is sensitive and must be stored using platform-appropriate protections, excluded from logs and exported diagnostics, and cleared when the user signs out or requests removal. Muzik must not send authentication material to optional providers.

## Optional features

The following integrations are optional and should be clearly disclosed and independently disableable:

- **Last.fm or similar scrobbling:** may receive track and playback metadata when scrobbling is enabled.
- **Shazam or microphone recognition:** may use microphone input only while the user actively starts recognition; raw microphone data should not be retained by Muzik after the operation.
- **Lyrics and translation providers:** may receive track, artist, or lyrics-search terms.
- **Casting and device handoff:** may send playback metadata, device identifiers, queue state, or media references to the selected local or remote target.
- **Listen Together:** may transmit room/session identifiers, display names, playback state, queue metadata, and device capability information to the selected server and room participants.
- **Discord, community, or support services:** may receive only the content the user explicitly submits or shares.
- **Diagnostics and crash reporting:** must be opt-in where practical, redact credentials and signed URLs, use aggregate identifiers, and publish retention and deletion behavior.

Optional integration failures should degrade the integration without blocking ordinary playback, downloads, or local library access.

## Permissions

Android permissions are requested for specific functionality: network access for browsing/playback, notifications and foreground media services for playback controls, boot/background behavior where enabled, exact alarms where scheduled features require them, and microphone access for explicit recognition flows. Permission prompts should explain purpose and users can revoke permissions in system settings.

## Sharing, retention, and deletion

Do not share cookies, PO tokens, signed URLs, account identifiers, raw authenticated captures, private room payloads, or personal diagnostics in public issues, support chats, AI prompts, or repository fixtures. Retention should be limited to the period needed for the selected feature. Users should have clear controls to sign out, disable integrations, delete downloads/cache/history where supported, leave Listen Together rooms, and remove exported diagnostics.

For questions or suspected privacy/security issues, follow [the security policy](../SECURITY.md) and use the private reporting route rather than publishing sensitive data.
