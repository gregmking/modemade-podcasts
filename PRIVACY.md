# Privacy scope

Modemade Podcasts is currently a nonfunctional app scaffold with a placeholder screen. This build requests no permissions, does not make network requests or implement telemetry, account creation, feed retrieval, playback, or collection of listening history. Android backup is disabled in this phase. Android may maintain ordinary application/system metadata independently.

Before real podcast features ship, document actual data storage, publisher requests, private feed credential handling, optional search directory/model downloads if implemented, background playback, and user-directed exports. The planned app is local-first; no analytics, accounts, ads or developer data collection are planned. Do not imply features or privacy protections exist until implemented and verified.

See the [architecture](docs/architecture.md) for prospective guardrails. Do not post sensitive data (such as feed URLs containing access tokens or credentials) in public issues.
