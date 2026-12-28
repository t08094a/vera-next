# ADR 0006: Konsistenz in MongoDB und Datenbankrollen

**Status**: Angenommen (umgesetzt mit 001-mandatsverwaltung; Grundlage research R8, R9)

## Kontext

Jede fachliche Änderung muss untrennbar mit ihrem Protokolleintrag gespeichert werden (FR-034).
Mandatsnummern sind über alle Vertrauenspersonen eindeutig und werden nie neu vergeben (FR-020).
Gleichzeitige Speicherungen dürfen sich nicht überschreiben (FR-026). Mandate dürfen nie entfernt,
das Änderungsprotokoll und die Sicherheitsereignisse nie geändert werden, auch nicht durch einen
Programmfehler (FR-035).

## Entscheidung

- **Transaktionen**: MongoDB als Replica Set; Änderung, Protokolleintrag und gezählte Nutzung in
  einer Transaktion mit Write Concern und Read Concern `majority` (`ApplicationConfiguration`).
  Schlägt der Protokolleintrag fehl, wird die Änderung verworfen.
- **Optimistische Sperre**: Jede Änderung filtert auf ID, Zuständige, Status `ACTIVE` und Version
  (`MandateRepository.replaceIfCurrent`); sonst `STALE_VERSION`. Schreibkonflikte gleichzeitiger
  Transaktionen werden bis zu 5 Sekunden lang wiederholt (`shared/TransactionRetries`): MongoDB weist
  die unterlegene Transaktion sofort ab, gelingen kann sie erst nach dem Ende der anderen. Eine feste
  Zahl von Versuchen war nach höchstens 150 ms aufgebraucht und endete dann mit 500.
- **Nummern**: Zählerdokument `sequences` mit `findOneAndUpdate` außerhalb der Transaktion;
  eindeutiger Index als zweite Sicherung; Lücken sind zulässig. Die Tagesgrenze wird vor der
  Vergabe geprüft, damit abgewiesene Anlagen keine Nummern verbrauchen.
- **Doppeltes Absenden**: eindeutiger Index auf (`ownerId`, `creationRequestId`).
- **Rolle der Anwendung** `veraApp` (`deploy/mongodb/app-role.js`): kein `remove` auf
  `mandates` und `accounts`; nur `find` und `insert` auf `change_log` und `security_events`.
  Gelöscht wird durch Status `DELETED` und Entfernen von Inhalt und Schlüssel.
- **Rolle des Wartungswerkzeugs** `veraMaintenance` (`deploy/mongodb/maintenance-role.js`):
  erbt `veraApp` und darf zusätzlich `change_log` ändern, nur für die Neuverschlüsselung
  (FR-046). Eigener Benutzer, eigenes Zertifikat, nur im dokumentierten Wartungsverfahren.
- Im Produktivbetrieb melden sich beide Benutzer mit X.509 an, nicht mit Passwort (FR-058);
  die Anwendung startet ohne TLS und mit Passwort nicht (`StartupSafetyChecks`).

## Folgen

- Lokale Umgebung und Tests brauchen ein Replica Set (compose, Testcontainers).
- Ein Datenbankadministrator kann Einträge entfernen, aber nicht lesen (Risikoakzeptanz R-03).
- Das künftige Feature zur Aufbewahrung und Löschung braucht eine eigene Regelung der Rechte.
  Umgesetzt mit Feature 004: eigener Prozess `RetentionApplication` mit der Rolle
  `veraRetention` (`deploy/mongodb/retention-role.js`); die Anwendungsrolle bleibt ohne
  Rechte zum Entfernen (ADR 0010).

## Nachweise

`DatabaseRoleIT` (Rechte der Anwendungsrolle), `CreateMandateIT` (eindeutige Nummern unter
Last, doppeltes Absenden, Tagesgrenze ohne Nummernverbrauch), `UpdateMandateIT` (veraltete
Version), `MandateModuleTest` (ohne Protokolleintrag keine Änderung), `ArchivingJobIT`
(parallele Läufe), `MaintenanceIT` (Wartungsrolle).
