# Security

Security fixes go into the latest [release](https://github.com/gregmking/modemade-podcasts/releases/latest). Update to it before reporting a problem.

Please report suspected vulnerabilities privately to the maintainer via [GitHub private vulnerability reporting](https://github.com/gregmking/modemade-podcasts/security/advisories/new) if enabled, or contact development@gregmking.com. Do not post secrets, private RSS URLs or credentials in public issues. Include affected commit/variant, reproduction steps, expected behavior and impact, with sensitive details redacted.

Future ports must preserve HTTPS-only private feed authentication, safe redirects and payload bounds, reliable download completion checks, local encrypted credentials and backup exclusions. Report and fix issues against the actual code. CI and builds must not require private credentials or signing material.
