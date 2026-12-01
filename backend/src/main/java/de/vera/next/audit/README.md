# Modul `audit`

Änderungsprotokoll und Sicherheitsereignisse (FR-033 bis FR-037, FR-045; ADR 0001, ADR 0007).

**Veröffentlicht**: `ChangeLog` (`record`, nur in laufender Transaktion), `ChangeRecord`,
`ChangeActor`, `ChangeAction`, `FieldChange`; `SecurityEventLog` (`record`, eigene
Schreiboperation), `SecurityEvent`, `SecurityEventType`, `SecurityFactor`,
`SecurityEventNotRecordedException`; `ChangeLogMaintenance` (nur Wartungswerkzeug).

**Daten**: `change_log` (Werte mit dem Datenschlüssel des Mandats verschlüsselt), `security_events`.
Die Datenbankrolle der Anwendung erlaubt nur Einfügen und Lesen (R9).

**Regeln**: Ohne Protokolleintrag keine Änderung; Sicherheitsereignisse ohne Passwörter, Codes
und Feldinhalte; Lesezugriffe werden vor der Ausgabe protokolliert.

**Tests**: `ChangeLogIT`, `SecurityEventLogIT`, `DatabaseRoleIT`, `AuditModuleTest`.
