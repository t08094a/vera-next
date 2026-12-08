# Datenmodell: Export an die Finanzbehörde

Ergänzt [001 data-model.md](../001-mandatsverwaltung/data-model.md) bis
[004](../004-aufbewahrung-loeschung/data-model.md). Zeitpunkte in UTC, Kalendergrenzen in
Europe/Berlin. Aufbau der Exportdatei: [contracts/export-format.md](contracts/export-format.md).

## Begriffe (Oberfläche → Code)

| Oberfläche | Code |
|------------|------|
| Export für die Finanzbehörde | `ExportKind.TAX_AUDIT` |
| Vollexport (Systemwechsel) | `ExportKind.FULL` |
| Umfang: alle Mandate / Mandate einer Vertrauensperson / Zeitraum | `ExportScope.Type.ALL` / `TRUSTED_PERSON` / `PERIOD` |
| Rolle „Export“ | `AccountRole.EXPORT`, Authority `ROLE_EXPORT` |

## Sammlung `accounts` (Änderung, Modul `identity`)

| Feld | Änderung |
|------|----------|
| `roles` | neuer Wert `EXPORT`; höchstens 3 Rollen je Konto (`TRUSTED_PERSON`, `ADMINISTRATOR`, `EXPORT`) |

Regel der Rollenverwaltung (002 FR-023, 005 FR-018): Am eigenen Konto darf ein Administrator nur
`EXPORT` hinzufügen oder entfernen; jede andere Änderung am eigenen Konto bleibt `403
OWN_ACCOUNT`. Ein Konto hat weiter mindestens eine Rolle; ein Konto nur mit `EXPORT` ist
zulässig.

## Sammlung `exports` (neu, Modul `export`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | Export-ID; auch Dateiname im Exportverzeichnis |
| `kind` | `TAX_AUDIT \| FULL` | |
| `scope` | {`type`, `accountId`?, `username`?, `from`?, `to`?} | `type` aus `ALL \| TRUSTED_PERSON \| PERIOD`; `accountId`/`username` nur bei `TRUSTED_PERSON`; `from`/`to` (LocalDate) nur bei `PERIOD`; bei `FULL` nur `ALL` |
| `requestedBy`, `requestedByName` | UUID, Text | auslösende Person |
| `requestedAt` | Instant | |
| `status` | `RUNNING \| READY \| FAILED \| EXPIRED` | eindeutiger Teilindex auf `status = RUNNING` (höchstens ein laufender Export, FR-015) |
| `finishedAt` | Instant? | |
| `expiresAt` | Instant? | `finishedAt + 24 h`; danach kein Download (FR-013) |
| `removeAt` | Instant? | `expiresAt + 24 h`; TTL-Index, entfernt das Dokument |
| `counts` | {`mandates`, `history`, `insuredSumTotal`} | Kontrollsummen (FR-008); `insuredSumTotal` als Text mit zwei Nachkommastellen |
| `sha256` | Text? | Prüfwert der ZIP-Datei (FR-011) |
| `failure` | Text? | Grund ohne Inhalt (Ausnahmeklasse) |

Nie gespeichert: Passwort, Inhalte, Dateiname mit Inhalten. Rechte: `veraApp` `find`, `insert`,
`update` (kein `remove`, research R13).

```text
(neu) ──Auftrag angenommen──▶ RUNNING ──Datei fertig──▶ READY ──24 h──▶ EXPIRED ──24 h (TTL)──▶ (entfernt)
RUNNING ──Fehler oder Neustart──▶ FAILED ──24 h──▶ (entfernt)
READY ──Neustart der Anwendung──▶ EXPIRED
```

## Exportverzeichnis (Dateisystem, nicht gesichert)

| Inhalt | Regel |
|--------|-------|
| `<exportId>.zip` | verschlüsseltes Archiv (AES-256, WinZip-AES); entsteht als `<exportId>.part` und wird erst nach Abschluss umbenannt (kein Abruf einer Teildatei) |

Gelöscht beim Übergang nach `EXPIRED` oder `FAILED` und beim Start der Anwendung vollständig;
dabei werden `RUNNING` zu `FAILED` und `READY` zu `EXPIRED` (FR-015, research R9).

## Sammlung `security_events` (Änderung, Modul `audit`)

Neue Typen; Details nur Konstanten, Zahlen, IDs, Benutzerkennungen und Datumsangaben, nie
Inhalte, nie das Passwort.

| Typ | Benutzer | Details |
|-----|----------|---------|
| `EXPORT_CREATED` | auslösende Person | `subjectIds`: Export-ID und bei Umfang Vertrauensperson deren Konto-ID; Details `kind`, `scope`, `from`?/`to`? (`JJJJMMTT`), `count`, `historyCount`, `sha256` |
| `EXPORT_DOWNLOADED` | auslösende Person | `subjectIds`: Export-ID |
| `EXPORT_FAILED` | `SYSTEM` | `subjectIds`: Export-ID; Detail `reason` |
| `EXPORT_REJECTED` | anfragende Person | `action` (`CREATE`, `DOWNLOAD`), `reason` (`REAUTHENTICATION_REQUIRED`, `EXPORT_RUNNING`, `PURPOSE_NOT_CONFIRMED`, `FULL_EXPORT_DISABLED`, `INVALID_INPUT`, `NOT_FOUND`, `USAGE_LIMIT_EXCEEDED`) |

Fehlende Rolle: `ACCESS_DENIED` der Filterkette (wie 002/003). Rollenänderungen:
bestehende Typen `ROLE_GRANTED`/`ROLE_REVOKED` mit `role = EXPORT`; abgewiesene Rollenänderungen
neu als `ROLE_CHANGE_REJECTED` (Administrator, Konto in `subjectIds`, `reason` =
`REAUTHENTICATION_REQUIRED` oder `OWN_ACCOUNT`; FR-018). Aufbewahrung 731 Tage
(004 FR-013).

## Zähler `usage_limits` (Änderung, Modul `shared`)

| Art | Grenze |
|-----|--------|
| `UsageKind.EXPORT` | 10 je Person und Kalendertag (research R9) |

## Werte zwischen Modulen

| Typ | Modul | Inhalt |
|-----|-------|--------|
| `ExportScope` | `mandate` (veröffentlicht) | Typ, `ownerId`?, `from`?, `to`? |
| `ExportKind` | `mandate` (veröffentlicht) | `TAX_AUDIT`, `FULL` |
| `ExportedMandate` | `mandate` (veröffentlicht) | Mandatsnummer, Status (wirksam), Angaben nach Art (pflichtige bzw. alle vorhandenen), Beendigung, `ownerId` nur bei `FULL`, `reduced`, `restricted`, Verlauf |
| `ExportedChange` | `mandate` (veröffentlicht) | Zeitpunkt, Vorgang, Feld, alter und neuer Wert (bei `TAX_AUDIT` nur pflichtige Felder) |
| `ChangeLogEntryValues` | `audit` (veröffentlicht, nur für `mandate`) | Eintrags-ID, Zeitpunkt, Vorgang, Werte je Feld |
| `DirectoryAccount` | `identity` (veröffentlicht) | Konto-ID, Benutzerkennung |

## Validierungsregeln (Modulgrenze)

| Eingabe | Regel |
|---------|-------|
| `kind` | `TAX_AUDIT` oder `FULL` |
| `scope.type` | `ALL`, `TRUSTED_PERSON`, `PERIOD`; bei `FULL` nur `ALL` |
| `scope.accountId` | Pflicht bei `TRUSTED_PERSON`, UUID eines Kontos mit Rolle Vertrauensperson, sonst verboten |
| `scope.from`, `scope.to` | Pflicht bei `PERIOD`, `JJJJ-MM-TT`, `from ≤ to`, Spanne höchstens 30 Jahre, `to` nicht nach heute + 1 Jahr; sonst verboten |
| `purposeConfirmed` | bei `FULL` Pflicht und `true`; bei `TAX_AUDIT` verboten |
| `kind = FULL` | nur mit `vera.export.full-enabled = true` (FR-025), sonst 403 `FULL_EXPORT_DISABLED` |
| `exportId` (Pfad) | UUID; fremde, unbekannte und abgelaufene Exporte antworten gleich mit 404 |
| unbekannte Felder | 400 (001) |
