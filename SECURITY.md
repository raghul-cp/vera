# Security Policy

## Supported Versions

| Version | Supported |
|---------|-----------|
| 1.0.x   | Yes       |

## Reporting a Vulnerability

Please **do not** disclose security vulnerabilities in public GitHub issues.
Report suspected issues privately via GitHub Security Advisories on `raghul-cp/vera`, including:

- Affected component or file path
- Steps to reproduce
- Impact assessment

## Security Design Principles

- Local-first storage (`allowBackup="false"` in `AndroidManifest.xml`).
- Zero telemetry, analytics SDKs, or ad networks.
- Smart lock unlock operations require PIN confirmation by default.
- Review replies and customer messages require manual approval before publishing.
- Note on `usesCleartextTraffic="true"`: enabled only so users can connect to local LAN controllers such as Vera Luup (`http://192.168.x.x:3480`) or Home Assistant (`http://homeassistant.local:8123`). Use HTTPS whenever exposing controllers outside a trusted LAN.
