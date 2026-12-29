# Data Model: Wechsel des Versicherungsnehmers

Keine neue Sammlung, keine Migration, keine neuen Rechte der Datenbankrolle.

## Wechsel (`MandateContent.policyholderChanges`, verschlüsselt)

| Feld | Regel | Klasse (004) |
|------|-------|--------------|
| `versionNumber` | Nummer der Version, ab 2, eindeutig, aufsteigend | technisch |
| `reason` | `FARM_TRANSFER` (Hofübergabe) oder `INHERITANCE` (Erbfall) | aufbewahrungspflichtig |
| `effectiveOn` | Tag des Übergangs: nicht nach heute, nicht vor „gültig ab“ und nicht vor dem vorigen Wechsel | aufbewahrungspflichtig |
| `knownOn` | nur Hofübergabe, optional: von `effectiveOn` bis heute | aufbewahrungspflichtig |
| `documentsHandedOverOn` | leer bis zum Abschluss, danach nur durch Berichtigung änderbar | nicht aufbewahrungspflichtig |
| `previous` | Name, Kontakt, Anschrift, Einzugsermächtigung, Konto des bisherigen | wie die Felder des Mandats; Kontakt entfällt bei der Kürzung |

Fehlt die Liste (Inhalt vor 042), gibt es keinen Wechsel.

Im Änderungsprotokoll und in der Zusammenfassung der Version heißen die Felder `policyholderChange.reason`, `.effectiveOn`, `.knownOn`
und `.documentsHandedOverOn`; sie nennen den jüngsten Wechsel. `previous` steht nicht im Protokoll, weil die Einträge zu Name,
Anschrift und Konto alten und neuen Wert schon enthalten. `policyholderChange.previousDirectDebit` hält fest, dass die
Einzugsermächtigung eines bisherigen widerrufen wurde (FR-014).

### Zustände

| Zustand | Erkennbar an | Erlaubt |
|---------|--------------|---------|
| offen | `versionNumber` = Nummer der offenen Version | ersetzen, zurücknehmen, abschließen, verwerfen |
| offen, Erwerber hat gekündigt | dazu Kündigung `ACQUIRER_*` | nur abschließen; sonst `TERMINATED` |
| abgeschlossen | sonst | Aushändigung berichtigen |

## Kündigung (`mandates.termination`)

| `kind` | `endsOn` | `receivedOn` |
|--------|----------|--------------|
| `ACQUIRER_IMMEDIATE` | gleich `receivedOn` | vom Übergang bis zum Ende der Frist, nicht nach heute |
| `ACQUIRER_YEAR_END` | 31.12. des Jahres von `receivedOn` | wie oben |

`changeVersion` (nur bei `ACQUIRER_*`): Nummer der Version mit dem Wechsel, auf dem die Kündigung beruht. Nur für ihn lebt sie nach
einer irrtümlich erfassten Rücknahme wieder auf (FR-016).

`DEATH` entfällt; gespeicherte Werte werden als `ORDINARY` gelesen.

**Frist**: S = `knownOn`, sonst `effectiveOn`; M = Monate der Einstellung am Tag S; Ende = S plus M Monate (gleicher Kalendertag, sonst
Monatsletzter). Fehler am Feld `receivedOn`: `BEFORE_TRANSFER`, `PERIOD_EXPIRED`, `DATE_RANGE` (Zukunft). Ohne Hofübergabe als letztem
Wechsel: Feld `kind`, `NO_FARM_TRANSFER`. Die Grenze „nicht vor dem 1.1. des Vorjahres“ (001 FR-027) gilt ebenso.

## Einstellung (`organisation`, `_id: "acquirer_termination_rules"`)

Aufbau wie `handover_rules`: `version`, `periods[]` mit `validFrom` und `months` (1 bis 12), erster Eintrag ab 01.01.1900. Ohne
Dokument gilt 1 Monat. Verlaufsfeld `ACQUIRER_TERMINATION_RULES`.

## Laufendes Mandat (`mandate.RunningMandate`)

Neu `signedOn` (research R4); Name, Anschrift und Konto sind die des Zahlers.
