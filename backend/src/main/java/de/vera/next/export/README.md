# Modul `export`

Export der Mandatsdaten an die Finanzbehörde und Vollexport für einen Systemwechsel (Feature 005;
ADR 0011; specs/005-export-finanzbehoerde).

**Nutzt**: `mandate.MandateExport` (Mandate und Verlauf, bereits entschlüsselt und nach Art
gefiltert), `identity.AccountDirectory` (Vertrauenspersonen, Benutzerkennungen),
`identity.RecentReauthentication`, `audit.SecurityEventLog`, `shared.UsageLimiter`. Kennt weder
Schlüssel noch Feldklassen; hängt nicht von `protection` ab.

**Eigene Daten**: Sammlung `exports` (Aufträge ohne Inhalte und Passwort, TTL auf `removeAt`,
eindeutiger Teilindex auf `status = RUNNING`) und das Exportverzeichnis `vera.export.directory`
(nicht gesichert).

**Pakete**:

- `internal`: `ExportController` (`/api/exports/**`), `ExportService` (Prüfungen, Auftrag,
  Passwort, Download), `ExportJob` (Hintergrundthread, Prüfwert, Ereignisse), `ExportWriter`
  (`export.json` als Datenstrom, `schema.json`, `LIESMICH.txt`), `ExportFormat` (Feldtabelle und
  Schema), `EncryptedArchive` (zip4j, AES-256), `ExportStore` (Pfade nur aus der UUID),
  `ExportCleanup` (alle 15 Minuten, beim Start), `ExportPasswords`, `ExportEvents`,
  `ExportIndexes`. Alle Beans nur in der Webanwendung.

**Regeln**: erneute Anmeldung, ein laufender Export je Instanz, 10 je Person und Tag; Status und
Download nur für die auslösende Person, sonst gleich 404; Datei 24 Stunden abrufbar, beim
Neustart gelöscht; Passwort nie gespeichert oder protokolliert; Vollexport nur mit
`vera.export.full-enabled` und Zweckbestätigung.

**Tests**: `ExportModuleTest`, `ExportIndexesIT`, `EncryptedArchiveTest`, `ExportPasswordsTest`,
`ExportFormatContractTest`, `ExportRequestIT`, `ExportContentIT`, `ExportAccessIT`,
`ExportCleanupIT`, `ExportFailureIT`, `ExportEventsIT`, `ExportMarkerLeakIT`, `ExportCsrfIT`,
`FullExportIT`, `RestrictedExportIT`, `ExportRoleRevocationIT`; Leistung:
`ExportPerformanceTest`.

## Ergänzung Feature 039

Der Verlauf kennt den Vorgang `AUSHAENDIGUNG_BERICHTIGT`. `ExportFormat.historyField` und `historyNames` beachten
`fullOnly` jetzt auch bei Feldern, die nur im Verlauf vorkommen: Die Begründung
(`unterlagenAusgehaendigtBegruendung`) steht nur im Vollexport, nie im Export für die Finanzbehörde.

**Tests zusätzlich**: `ExportFormatContractTest.correctionInFullHistoryOnly`, `FullExportIT`.

## Ergänzung Feature 040

Der Vollexport nennt am Mandat `summenUeberprueftAm` und kennt den Vorgang `SUMMEN_UEBERPRUEFT` mit
`summenUeberprueftVermerk` (nur im Verlauf). Im Export für die Finanzbehörde steht nichts davon.

**Tests zusätzlich**: `ExportFormatContractTest.reviewInFullExportOnly`, `FullExportIT`.

## Ergänzung Feature 042

Neue Vorgänge `VERSICHERUNGSNEHMER_GEWECHSELT` und `WECHSEL_ZURUECKGENOMMEN` und Felder `versicherungsnehmerwechsel.*`, nur im Verlauf
und in den Zusammenfassungen der Versionen; die Aushändigung nur im Vollexport. `beendigung.art` kennt die beiden Kündigungen des
Erwerbers statt `KUENDIGUNG_TOD`.

**Tests zusätzlich**: `ExportFormatContractTest.policyholderChangeInHistoryOnly`, `.terminationKinds`.

## Ergänzung Feature 045

Neuer Vorgang `AUF_NULL_GESETZT` und das Feld `version.aufgehoben` im Verlauf. Eine aufgehobene Version steht wie jede in `versionen`, mit
`aufgehobenAm` und `aufhebungsgrund`.

**Tests zusätzlich**: `ExportFormatContractTest`, `ZeroVersionRevocationIT`.

## Ergänzung Feature 049

Neuer Vorgang `UEBERGEBEN` mit dem Feld `uebergabe.grund`, nur im Verlauf des Vollexports. Die beteiligten Vertrauenspersonen nennt der Export
nicht.

**Tests zusätzlich**: `ExportFormatContractTest.transferInFullHistoryOnly`.
