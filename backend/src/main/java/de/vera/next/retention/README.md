# Modul `retention`

Aufbewahrung und Löschung von Mandaten und Protokollen (Feature 004; ADR 0010;
specs/004-aufbewahrung-loeschung).

**Einstieg**: `RetentionApplication` mit `run`, `status` oder `restored`, ohne Web-Server;
Datenbankrolle `veraRetention` über `VERA_RETENTION_MONGODB_URI`. Die Webanwendung bietet unter
`/api/admin/retention/**` Löschsperren, Freigabe und Bestätigung nach einer Wiederherstellung.

**Nutzt**: `mandate.MandateRetention`, `audit.SecurityEventLog`,
`identity.RecentReauthentication`.

**Eigene Daten**: `deletion_holds`, `retention_state`, `retention_observations`,
`retention_approvals`, `retention_runs`, `deletion_records`.

**Regeln**: Die Bausteine des Löschlaufs (`internal.run`) existieren nur im Löschprozess. Der
Webteil liest keine Mandate.
