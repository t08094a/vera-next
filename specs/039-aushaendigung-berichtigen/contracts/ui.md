# Oberfläche 039

## Mandatsseite

- Schaltfläche „Aushändigung berichtigen“, wenn ein Datum gespeichert und Version 1 abgeschlossen ist, auch bei
  gekündigten und archivierten Mandaten. Ohne Datum fehlt sie ohne Hinweis.
- Hinweis bei archivierten Mandaten: „Dieses Mandat ist archiviert und kann nicht mehr geändert werden.“ Danach, je nach
  Möglichkeit: „Nur die Einzugsermächtigung lässt sich noch widerrufen.“, „Nur das Datum der Aushändigung lässt sich noch
  berichtigen.“ oder „Nur die Einzugsermächtigung lässt sich noch widerrufen und das Datum der Aushändigung berichtigen.“

## Dialog „Aushändigung berichtigen“, Schritt 1

- Mandatsnummer, Versicherungsnehmer und „Bisher: 09.11.2026“.
- Pflichtfeld „Unterlagen ausgehändigt am“ (Datum, leer). Hinweis: „Erlaubt sind 09.11.2026 bis 29.11.2026, der Tag, an dem
  Version 1 abgeschlossen wurde.“
- Pflichtfeld „Begründung“ (mehrzeilig, höchstens 500 Zeichen). Hinweis: „Steht mit altem und neuem Datum im
  Änderungsprotokoll. Bitte nur angeben, was für die Berichtigung nötig ist.“
- „Abbrechen“ und „Weiter“. Fehlt etwas, steht die Meldung am Feld und das erste betroffene Feld bekommt den Fokus.
- Zeitraum nicht geladen: Meldung statt der Felder, nur „Schließen“.

## Schritt 2: Nachfrage

- „Das Datum der Aushändigung ändert sich von 09.11.2026 auf 12.11.2026.“
- Die Folge für den Widerspruch, eine von:
  - „Ein Widerspruch lässt sich bis 02.12.2026 erfassen, bisher bis 29.11.2026.“
  - „Ein Widerspruch lässt sich wieder erfassen, und zwar bis 02.12.2026. Bisher war das seit Ablauf des 25.11.2026 nicht
    mehr möglich.“
  - „Ein Widerspruch lässt sich danach nicht mehr erfassen. Die Frist endet dann am 25.11.2026, bisher am 02.12.2026.“
  - „Ein Widerspruch lässt sich weiterhin nicht erfassen, die Frist ist auch mit dem neuen Datum abgelaufen.“
  - „Ein Widerspruch lässt sich weiterhin nicht erfassen, weil das Mandat gekündigt ist.“ (oder „archiviert“)
- „Altes und neues Datum und die Begründung stehen danach im Änderungsprotokoll.“
- „Abbrechen“ und „Datum berichtigen“.

## Meldungen des Servers

| Code | Text |
|------|------|
| `documentsHandedOverOn:REQUIRED` | Bitte das Datum der Aushändigung eintragen. |
| `documentsHandedOverOn:FORMAT` | Bitte ein gültiges Datum eintragen. |
| `documentsHandedOverOn:DATE_RANGE` | Das Datum muss zwischen 09.11.2026 und 29.11.2026 liegen. |
| `documentsHandedOverOn:NOT_CHANGED` | Dieses Datum ist schon gespeichert. |
| `reason:REQUIRED` | Bitte eine Begründung eintragen. |
| `reason:LENGTH` | Die Begründung darf höchstens 500 Zeichen lang sein. |
| `reason:INVALID_CHARACTERS` | Die Begründung enthält unzulässige Zeichen. |
| `HANDOVER_NOT_CORRECTABLE` | Für dieses Mandat ist kein Datum der Aushändigung gespeichert, das sich berichtigen lässt. |

`STALE_VERSION` und die Tagesgrenze wie bei den übrigen Funktionen.

## Dialog „Version abschließen“

- Hinweis neu: „Nicht in der Zukunft und höchstens 20 Tage zurück. Nach dem Speichern lässt sich das Datum nur noch mit
  Begründung berichtigen.“
