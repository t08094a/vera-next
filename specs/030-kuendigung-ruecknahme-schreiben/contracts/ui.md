# Contract: Oberfläche

## Mandatsseite, Bereich „Kündigung“

Eigener Abschnitt, sichtbar sobald es eine geltende oder frühere Kündigung gibt; ersetzt „Vertragsende“ und „Kündigung
eingegangen am“ in der bisherigen Gruppe. Neueste zuerst.

- **Geltende:** „Kündigung“ bzw. „Kündigung durch den Erwerber“, „eingegangen am 10.03.2026“, „Vertragsende 31.12.2026“,
  Schreiben.
- **Zurückgenommen:** dieselben Angaben mit „damaliges Vertragsende“, „zurückgenommen, eingegangen am 02.05.2026“, beide
  Schreiben.
- **Durch Ausschluss ersetzt:** „durch Ausschluss ersetzt“.
- **Ausschluss:** nur Art und Vertragsende, kein Schreiben.

### Schreiben

| Zustand | Anzeige |
|---|---|
| hinterlegt | „Kündigungsschreiben (PDF, 0,4 MB)“ als Download; bis zur Archivierung „Ersetzen“ und „Entfernen“ |
| nachgereicht am archivierten Mandat | Download; 24 Stunden lang „Entfernen“ mit „möglich bis 27.12.2026, 14:05 Uhr“ |
| fehlt, ergänzbar | „Schreiben nicht hinterlegt“, „Hinzufügen“ (vorgelesen „Kündigungsschreiben hinzufügen“) |
| fehlt, nicht mehr ergänzbar | „Schreiben nicht hinterlegt“ |

Dateiauswahl: PDF, JPEG, PNG; auf dem Handy auch Kamera. Hinweis: „Ein PDF bis 20 Seiten oder ein Bild, höchstens 10 MB.
Mehrere Seiten bitte als ein PDF scannen. Bitte nur das Schreiben selbst hochladen, keine Sterbeurkunde und keine anderen
Unterlagen.“

## Dialoge

- **Kündigung erfassen:** wie bisher, zusätzlich „Kündigungsschreiben (freiwillig)“. Archiviert die Kündigung sofort, nennt die
  Nachfrage auch die gewählte Datei und den Satz zum Nachreichen.
- **Kündigung zurücknehmen:** Pflichtfeld „Eingang der Rücknahme“ mit dem Hinweis „frühester Eingang bei der
  Vertrauensperson oder bei der Geschäftsstelle“, „Rücknahmeschreiben (freiwillig)“ und den Sätzen „Eine Rücknahme gilt nur
  schriftlich.“ und „Das Vertragsende entfällt; das Mandat bleibt aktiv.“
- **Kündigung irrtümlich erfasst:** Nachfrage (`ConfirmDialog`): „Die Kündigung und ihr Schreiben werden aus dem Mandat
  entfernt.“ „Hat das Mitglied die Kündigung schriftlich zurückgenommen, bitte ‚Kündigung zurücknehmen‘ verwenden.“
- **Rücknahme irrtümlich erfasst:** Nachfrage: „Die Kündigung gilt wieder, mit Vertragsende 31.12.2026.“ „Das
  Rücknahmeschreiben wird gelöscht.“ Gegebenenfalls: „Das Vertragsende liegt in einem früheren Jahr. Das Mandat wird sofort und
  endgültig archiviert.“
- **Ersetzen, Entfernen:** Nachfrage: „Die bisherige Datei wird gelöscht.“
- **Nachreichen am archivierten Mandat:** Nachfrage mit gewählter Datei: „Das Schreiben lässt sich danach nicht ersetzen und
  nur 24 Stunden lang entfernen.“

Alle Nachfragen nennen Mandatsnummer und Versicherungsnehmer; „Abbrechen“ hat den Fokus, die Eingabetaste bricht ab.
Während VERA speichert oder hochlädt, steht „Wird gespeichert …“ im Dialog, und er lässt sich nicht abbrechen: Der Vorgang
würde sonst trotzdem erfasst.

## Meldungen

| Code | Text |
|---|---|
| `receivedOn:REQUIRED` | „Bitte das Eingangsdatum angeben.“ |
| `receivedOn:DATE_RANGE` (Rücknahme) | „Das Eingangsdatum darf nicht in der Zukunft liegen.“ |
| `receivedOn:BEFORE_TERMINATION` | „Das Eingangsdatum darf nicht vor dem Eingang der Kündigung liegen.“ |
| `letter:SIZE`, 413 | „Die Datei ist größer als 10 MB.“ |
| `letter:FORMAT`, 415 | „Bitte ein PDF, JPEG oder PNG wählen.“ |
| `letter:UNREADABLE` | „Die Datei ist beschädigt oder lässt sich nicht lesen.“ |
| `letter:DIMENSIONS` | „Das Bild hat mehr als 40 Megapixel.“ |
| `letter:PAGES` | „Das PDF hat mehr als 20 Seiten.“ |
| `letter:PASSWORD` | „Das PDF ist mit einem Passwort geschützt. Bitte ohne Schutz speichern oder neu scannen.“ |
| `letter:ACTIVE_CONTENT` | „Das PDF enthält Skripte, Anhänge oder automatische Aktionen. Bitte das Schreiben neu scannen.“ |
| `WOULD_ARCHIVE` | „Das Vertragsende liegt inzwischen in einem früheren Jahr. Das Mandat würde sofort und endgültig archiviert. Es wurde nichts geändert. Bitte die Seite neu laden und erneut bestätigen.“ |
| `USAGE_LIMIT_EXCEEDED` beim Öffnen | „Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen.“ |
| Vorgang erfasst, Datei gescheitert | „Die Kündigung ist erfasst. Nur das Schreiben fehlt noch: <Grund> Es lässt sich nachreichen.“ |

Meldungen am Feld sind mit ihm verknüpft (`aria-describedby`), Ergebnisse stehen in einem Statusbereich. Der Dateiname steht
nur bis zum Ablegen auf der Seite und wird nicht übertragen. Die Schaltflächen erscheinen nicht im Ausdruck.
