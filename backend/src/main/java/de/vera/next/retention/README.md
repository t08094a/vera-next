# Modul `retention`

Aufbewahrung und Löschung von Mandaten und Protokollen (Feature 004; ADR 0010;
specs/004-aufbewahrung-loeschung).

**Einstieg**: `RetentionApplication` mit `run`, `status` oder `restored`, ohne Web-Server;
Datenbankrolle `veraRetention` über `VERA_RETENTION_MONGODB_URI` (docs/operations/maintenance.md).
Die Webanwendung bietet unter `/api/admin/retention/**` die Übersicht, Löschsperren, Freigabe
und die Bestätigung nach einer Wiederherstellung.

**Nutzt**: `mandate.MandateRetention` (nur der Löschlauf), `audit.SecurityEventLog`,
`identity.RecentReauthentication` (nur der Webteil).

**Eigene Daten**: `deletion_holds`, `retention_state` (Wächter, Wiederherstellung, Überwachung),
`retention_observations` (nur der Löschlauf), `retention_approvals`, `retention_runs`,
`deletion_records`.

**Pakete**:

- `internal`: `RetentionCommand`, `HoldGuard` (Wächter, research R5a), `RestoreState`,
  `RetentionEvents`, `RetentionIndexes`, `RetentionCollections`.
- `internal.run` (nur im Löschprozess): `RetentionRun`, `RetentionRunner`,
  `RetentionOperations` (Befehle und Übersicht), `RetentionApprovals`, `HoldLifts`,
  `Observations`, `DeletionRecords`, `RunRecorder`.
- `internal.web` (nur in der Webanwendung): `RetentionController`, `RetentionAdministration`
  (Übersicht, Freigabe, Bestätigung), `DeletionHolds`, `RestoreFilter` (503 für
  `/api/mandates/**` während einer Wiederherstellung).
- `internal.monitor`: `RunMonitor`, stündliche Prüfung auf ausgebliebene Läufe.

**Regeln**: Die Bausteine des Löschlaufs existieren nur im Löschprozess
(`vera.retention.process`). Der Webteil liest keine Mandate und nutzt `MandateRetention`
nicht; jede gültige Mandatsnummer wird gleich beantwortet (FR-011a). Jede ändernde Transaktion
von Lauf, Sperren, Freigabe und Bestätigung erhöht den Wächter. Löschsperren halten alle
Löschungen zurück, nicht die Einschränkung. Nach einer Wiederherstellung führt der Lauf bis zur
Bestätigung nur Einschränkungen aus. Vermerke, Mandatsnummern und Inhalte erscheinen nie in
Ereignissen, Logs oder der Übersicht des Betreibers.

**Tests**: `RetentionModuleTest`, `RetentionApplicationTest`, `RetentionProcessIT`,
`RetentionTransactionSpikeIT`, `DeletionHoldIT`, `HoldGuardIT`, `HoldLiftIT`,
`RetentionAdministrationIT`, `RetentionCsrfIT`, `RestoreIT`, `HoldNoteLeakIT`;
`internal.run`: `RetentionRunIT`, `ReduceIT`, `RestrictIT`, `EraseIT`, `HoldLiftRunIT`,
`HoldRaceIT`, `RestoreRunIT`, `RetentionMarkerLeakIT`; Leistung:
`RetentionPerformanceTest` (`./gradlew -p backend performanceTest`).

## Ergänzung Feature 005

Der `RestoreFilter` sperrt während einer Wiederherstellung zusätzlich `/api/exports/**` mit
`503 RESTORE_IN_PROGRESS` (`RestoreIT.exportsBlocked`).

## Ergänzung Feature 046

Der `RestoreFilter` sperrt während einer Wiederherstellung zusätzlich `/api/office/**` (`RestoreIT`). `veraRetention` darf
`mandate_queries` lesen und löschen; Kürzung und Löschung entfernen die Rückfragen über `MandateRetention` (`ReduceIT`).

## Ergänzung Feature 049

Der `RestoreFilter` sperrt während einer Wiederherstellung zusätzlich `/api/absence-transfers/**` (`RestoreIT`). `mandate_transfers` braucht
keinen Löschlauf: Beendete Übergaben enden über ihren TTL-Index.

## Ergänzung Feature 050

Der `RestoreFilter` sperrt während einer Wiederherstellung zusätzlich `/api/questions/**` (`RestoreIT.questionsBlocked`). `office_questions` braucht keinen
Löschlauf: Beantwortete und abgeschlossene Fragen enden über ihren TTL-Index.
