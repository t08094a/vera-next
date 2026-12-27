# Modul `banking`

IBAN-Prüfung je SEPA-Land und Bankleitzahlenverzeichnis der Deutschen Bundesbank (Feature 007;
ADR 0013; specs/007-iban-pruefung).

**Nutzt**: `audit.SecurityEventLog` (Ereignisse des Abrufs), `shared` (u. a. `DownloadMonitor`: Ergebnis jedes Abrufs, 035). Kein anderes Modul.

**Veröffentlicht**: `IbanRules` (`sepa()`, `check(iban)` → `IbanViolation`, `countries()`,
`lengthOf(country)`), `IbanViolation`, `BankDirectory` (`findForIban`, `findByBankCode`), `Bank`.
`mandate` prüft damit die IBAN und nennt die Bank in der Antwort.

**Eigene Daten**: Sammlung `bank_directory_versions` (heruntergeladene Fassungen, je Fassung ein
Dokument mit dem SHA-256 der Datei als `_id`, höchstens zwei; Rolle `veraApp`: `find`, `insert`,
`remove`, kein `update`); `bank_directory_notices` (Hinweise an die Administratoren bei
auffälligen Änderungen, R-20, TTL 100 Tage) und `bank_directory_reviews` (je Administrator der
neueste bestätigte Hinweis); Rolle `veraApp` dort `find`, `insert`, `update`. Ressourcen: `iban/sepa-countries.json`, `banking/blz.txt`,
`banking/blz.properties`.

## Länderregeln

`iban/sepa-countries.json`: 42 Ländercodes des SEPA-Raums (EPC409-09 „EPC List of SEPA Scheme
Countries“, Version 8.0) mit Länge und BBAN-Aufbau aus dem IBAN-Register von SWIFT (Stand
2026-12-09; Quelle je Eintrag im Feld `source`). Das Formular nutzt dieselbe Tabelle:
`frontend/scripts/generate-iban-rules.mjs` erzeugt `ibanRules.generated.ts`, `npm run check:iban`
vergleicht in CI. Gemeinsame Testfälle: `backend/src/test/resources/iban/cases.json`.

## Bankleitzahlenverzeichnis

Quelle: Deutsche Bundesbank, Bankleitzahlendatei im Textformat
(https://www.bundesbank.de/de/aufgaben/unbarer-zahlungsverkehr/serviceangebot/bankleitzahlen/download-bankleitzahlen-602592).
Nutzungsbedingungen (Benutzerhinweise, Abschnitt 4.1): Weitergabe erlaubt, nicht verändern,
Angabe „Quelle: Deutsche Bundesbank“. Darum liegt die Datei unverändert in `banking/blz.txt`,
und jede Bankanzeige nennt die Quelle.

- **Ausgeliefert**: `blz.txt` mit Gültigkeit in `blz.properties`. Fehlt sie oder verletzt sie eine
  Regel, startet die Anwendung nicht. Mit jedem Release ersetzen (`docs/operations/maintenance.md`).
- **Heruntergeladen**: `download.BankDirectoryUpdate` ruft täglich um 05:30 Uhr (Europe/Berlin)
  und nach dem Start bei abgelaufener Fassung die Download-Seite ab, nimmt den Link der Textdatei
  und die Gültigkeit aus dem Linktext, lädt nur neuere Fassungen von `https://www.bundesbank.de`
  unter `/resource/blob/` (keine Weiterleitungen, Seite ≤ 2 MB in 10 s, Datei ≤ 10 MB in 60 s,
  `User-Agent: VERA`, keine Cookies), prüft Satzregeln und Plausibilität (≥ 3.000 Banken,
  ≤ 5 % Wegfall, Beginn an einem Montag im März, Juni, September oder Dezember, 80 bis 100 Tage,
  nicht älter als die jüngste bekannte Fassung) und speichert sie. Ereignisse
  `BANK_DIRECTORY_UPDATED` und `BANK_DIRECTORY_REJECTED` (mit Grund), nie Inhalte.
- **In Gebrauch**: `ActiveBankDirectory` wählt beim Start, stündlich und nach jedem Abruf die
  jüngste bereits gültige Fassung, bei gleichem Beginn die heruntergeladene. Eine im Voraus
  veröffentlichte Fassung gilt so ab ihrem ersten Tag ohne Neustart.
- **Ablauf**: `BankDirectoryExpiryCheck` schreibt beim Start und täglich um 06:45 Uhr die Warnung
  `BANK_DIRECTORY_EXPIRED`, wenn die Fassung in Gebrauch abgelaufen ist; VERA arbeitet weiter.

Einstellungen: `VERA_BANK_DIRECTORY_DOWNLOAD` (Vorgabe `true`), `VERA_BANK_DIRECTORY_PAGE_URL`
(muss auf `https://www.bundesbank.de/` liegen, sonst kein Start).

## Pakete

- (Wurzel): `IbanRules`, `IbanViolation`, `BankDirectory`, `Bank`.
- `internal`: `CountryRule`, `CountryRuleTable`, `BankDirectoryParser` (Satzlänge, Merkmal,
  Positivliste der Zeichen; Meldungen nur mit Zeilennummer), `BundledBankDirectory`,
  `DirectoryVersion`, `BankDirectoryVersions`, `ActiveBankDirectory`, `BankDirectoryExpiryCheck`,
  `BankingProperties`, `BankingConfiguration`.
- `internal.download`: `BankDirectoryUpdate`, `BundesbankPage`, `BoundedDownload`, `Origins`,
  `Plausibility`, `RejectionReason`. Einziger Ort des Moduls mit HTTP-Client
  (`ModuleStructureTest`).
- `internal.notice`: `DirectoryChanges` (geänderte Angaben bekannter Bankleitzahlen),
  `BankDirectoryNotices` (Hinweise an die Administratoren, R-20; legt die Indizes an).
- `internal.web`: `BankDirectoryController` (`GET /api/bank-directory`, nur Vertrauensperson; ETag
  = SHA-256 der Fassung, `Cache-Control: private, no-cache`, gzip),
  `AdminBankDirectoryNoticeController` (`/api/admin/bank-directory/notices`, `/review`, nur
  Administratoren).

## Tests

`IbanRulesTest`, `CountryRuleTableTest`, `DirectoryChangesTest`, `BankDirectoryNoticeIT`, `BankDirectoryParserTest`, `ShippedBankDirectoryTest`,
`BankDirectoryActivationTest`, `BankDirectoryExpiryTest`, `BundesbankPageTest`,
`BoundedDownloadTest`, `PlausibilityTest`, `BankDirectoryUpdateTest` (lokaler Testserver, nie
Internet), `BankDirectoryEndpointIT`; dazu `MandateIbanIT`, `IbanValueLeakIT`,
`AuthorizationMatrixIT`, `DatabaseRoleIT`. Die Tests nutzen `banking/test-blz` aus den
Testressourcen und schalten den Abruf ab.
