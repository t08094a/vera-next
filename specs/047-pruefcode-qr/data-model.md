# Data Model: Prüfcode als QR-Code

VERA speichert für dieses Feature nichts Neues. Keine neue Sammlung, keine neuen Rechte der Datenbankrollen.

## Prüfcode

| Teil | Regel |
|------|-------|
| Mandatsnummer | 1 bis 999.999.999, ohne führende Null |
| Version | 1 bis 99.999, ohne führende Null |
| Signatur | 32 Zeichen `0`–`9`, `A`–`F`; Kleinbuchstaben gelten gleich |

Text: `<Mandatsnummer>.<Version>.<Signatur>`, im QR-Code hinter `<Adresse der Instanz>/pruefung#`.

Signierte Zeichenkette, UTF-8:
`VERA-CERTIFICATE-1|<Mandatsnummer>|<Version>|<Gesamtsumme 0.00>|<Anzahl der Positionen>|<gültig ab JJJJ-MM-TT>|<Abschluss, ms seit 1970>`

## `CheckedCertificate` (Schnittstelle `CertificateChecks` von `mandate`)

| Feld | Quelle |
|------|--------|
| `mandateId` | Mandat; nur für das Protokoll, nie ausgegeben |
| `mandateNumber`, `versionNumber`, `validFrom`, `closedAt`, `totalSum` | Mandat und Version |
| `policyholderName`, `positionCount` | Schnappschuss der Version |
| `currentVersion` | Nummer der neuesten geltenden Version; gleich `versionNumber`, wenn keine neuere gilt; leer, wenn keine gilt |
| `liftedAt` | Aufhebung dieser Version (045), sonst leer |
| `contractEndsOn` | Vertragsende einer geltenden Kündigung, sonst leer |

Gefunden werden nur Mandate, die weder gelöscht noch eingeschränkt sind (004).

## Alter Prüfcode

| Eingabe | Regel |
|---------|-------|
| Gesamtsumme | ganze Euro, 0 bis 999.999.999 |
| Anzahl der Positionen | 1 bis 10.000 |
| Prüfcode | 20 Zeichen `0`–`9`, `A`–`F`, Groß- und Kleinschreibung gleich |

## Konfiguration

| Einstellung | Umgebung | Regel |
|-------------|----------|-------|
| `vera.check-code.key` | `VERA_CHECK_CODE_KEY` | Base64, mindestens 256 Bit; ohne sie kein Start |
| `vera.check-code.previous-keys` | `VERA_CHECK_CODE_PREVIOUS_KEYS` | wie oben, durch Komma getrennt; darf fehlen |
| `vera.check-code.origin` | – | übernimmt `vera.identity.public-origin` |
| `vera.legacy-check.secret` | `VERA_LEGACY_CHECK_SECRET` | darf fehlen, dann keine Prüfung alter Codes |

## Sicherheitsereignis `OFFICE_CERTIFICATE_CHECKED`

Konto; `subjectIds`: Mandat, nur bei echtem QR-Code; Details `kind` = `QR_CODE` oder `LEGACY`, `result` = `GENUINE` oder
`NOT_GENUINE`. Nie Mandatsnummer, Summe oder Code.

## Grenzen

| `UsageKind` | Grenze |
|-------------|--------|
| `CERTIFICATE_CHECK` | 300 je 10 Minuten und Konto |
| `CERTIFICATE_CHECK_FAILED` | 20 je 10 Minuten und Konto; danach keine Prüfung bis zum Ende des Fensters |
