# Data Model: Datum der Aushändigung berichtigen

Keine neue Sammlung, keine Migration, keine neuen Rechte der Datenbankrolle.

## Mandat (`mandates`)

| Feld | Änderung |
|------|----------|
| `documentsHandedOverOn` | Format unverändert. Gesetzt beim Abschluss von Version 1 (033), danach nur durch die Berichtigung änderbar, nie entfernbar; entfällt wie bisher bei der Reduzierung (004). |
| `version`, `updatedAt` | wie bei jeder Änderung: Version plus 1, Zeitpunkt der Berichtigung |

Alle anderen Felder bleiben bei der Berichtigung unberührt, auch Status, Kündigung, Inhalt und offene Version.

### Regel für das neue Datum

T = Tag, an dem Version 1 abgeschlossen wurde (`mandate_versions.closedAt`, Europe/Berlin); N = Höchstzahl der Tage an T
(033).

| Eingabe | Ergebnis |
|---------|----------|
| fehlt oder leer | `REQUIRED` |
| kein Kalendertag | `FORMAT` |
| vor T − N oder nach T | `DATE_RANGE` |
| gleich dem gespeicherten Datum | `NOT_CHANGED` |
| sonst | gespeichert |

### Wann berichtigt werden kann

| Zustand | Ergebnis |
|---------|----------|
| aktiv, gekündigt oder archiviert, Datum gespeichert, Version 1 abgeschlossen | möglich |
| kein Datum, auch übernommen (033 FR-013) oder reduziert (004 FR-003); Version 1 offen | `HANDOVER_NOT_CORRECTABLE` |
| fremd, gelöscht, unbekannt oder in der Verarbeitung eingeschränkt | wie nicht vorhanden (001 FR-013) |
| seit dem Laden geändert | `STALE_VERSION` |

## Berichtigung (`change_log`)

| Feld | Regel |
|------|-------|
| `action` | `HANDOVER_CORRECTED` |
| `changes[0]` | `documentsHandedOverOn`: altes und neues Datum, verschlüsselt |
| `changes[1]` | `documentsHandoverReason`: vorher leer, nachher die Begründung, verschlüsselt |

`documentsHandoverReason`: 1 bis 500 Zeichen nach Entfernen des Leerraums am Rand, zulässige Zeichen wie bei mehrzeiligen
Bemerkungen; sonst `REQUIRED`, `LENGTH` oder `INVALID_CHARACTERS` am Feld `reason`. Klasse „nicht
aufbewahrungspflichtig“: Der Wert wird am 1.1. X+4 zusammen mit dem Datum aus dem Protokoll gelöscht, der Eintrag bleibt.
