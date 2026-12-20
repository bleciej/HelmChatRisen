# Security Policy

## Supported versions

Security fixes are provided for the latest released version line of HelmChat Risen.
Older releases may not receive patches.

| Version        | Supported |
|----------------|-----------|
| Latest release | Yes       |
| Older releases | No        |

## Reporting a vulnerability

Please **do not** report security vulnerabilities through public GitHub issues,
pull requests, or discussions.

Instead, report them privately using GitHub's private vulnerability reporting:

- [Report a vulnerability](https://github.com/bleciej/HelmChatRisen/security/advisories/new)

If you cannot use GitHub Security Advisories, contact the maintainer via
[@bleciej](https://github.com/bleciej) and include enough detail to reproduce the
issue without posting exploit details publicly.

## What to include

Please include as much of the following as possible:

- A clear description of the issue and its impact
- Affected app version, Android version, and device model
- The Jitsi server or configuration involved, if relevant
- Steps to reproduce or a proof of concept
- Logs, screenshots, or crash traces when safe to share
- Any suggested mitigation or fix

## Scope

Examples of in-scope reports include:

- Leaks of sensitive data (tokens, room metadata, audio routing state, etc.)
- Unsafe handling of permissions, intents, exported components, or deep links
- Insecure network or Jitsi configuration that weakens call privacy
- Dependency/build issues that introduce malicious or vulnerable code into the
  shipped app
- Supply-chain issues in build scripts or release workflows

Out of scope (but still welcome as regular bug reports):

- Crashes or usability issues without a security impact
- Feature requests
- Issues caused by a third-party Jitsi server's own configuration, unless the app
  handles it unsafely

## Disclosure process

After receiving a report, the maintainer will aim to:

1. Confirm receipt of the report.
2. Reproduce and assess the impact.
3. Prepare and test a fix.
4. Publish a release and disclose the issue responsibly.

Please allow reasonable time for investigation and remediation before public
disclosure.
