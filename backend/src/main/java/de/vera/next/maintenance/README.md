# Modul `maintenance`

Wartungswerkzeug des Betreibers ohne Web-Server (FR-046, FR-055;
docs/operations/maintenance.md).

**Einstieg**: `MaintenanceApplication` mit `sessions --user NAME`, `sessions --all` oder
`reencrypt`; Datenbankrolle `veraMaintenance` über `VERA_MAINTENANCE_MONGODB_URI`.

**Nutzt**: `identity.SessionTermination`, `mandate.MandateKeyMaintenance`,
`trustedperson.TrustedPersonKeyMaintenance` (seit 023: Angaben der Vertrauenspersonen),
`question.QuestionKeyMaintenance` (seit 050: Fragen an die Geschäftsstelle),
`audit.SecurityEventLog`. Keine eigenen Daten.

**Regeln**: Der Befehlsläufer existiert nur mit gesetztem Befehl, also nie in der Webanwendung.
Jede Durchführung wird protokolliert (`SESSIONS_TERMINATED`, `KEY_MAINTENANCE_PERFORMED`).

**Tests**: `MaintenanceIT`, `MaintenanceCommandTest`.
