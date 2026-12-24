# UI: Entwürfe und Sitzungsende (025)

Texte auf Deutsch, Sie-Form wie in den übrigen Seiten. Alle Hinweise sind per Tastatur bedienbar
und für Bildschirmleser angekündigt (FR-013).

## Zustand der Sicherung in Mandatsformularen (FR-002)

Unter der Überschrift des Formulars steht eine dezente Statuszeile als Live-Region
(`aria-live="polite"`, ohne `role="status"`, damit sie nicht mit den Statusmeldungen der Formulare
konkurriert).

| Zustand | Text |
|---|---|
| keine Änderung | (leer) |
| wartet / sendet | „Entwurf wird gesichert …“ |
| gesichert | „Entwurf gesichert um hh:mm“ |
| Fehler | „Entwurf nicht gesichert. Neuer Versuch bei der nächsten Eingabe.“ |
| Grenze erreicht | „Entwurf nicht gesichert: zu viele Sicherungen in kurzer Zeit.“ |
| zu groß / zu viele | „Entwurf nicht gesichert: Bitte speichern oder alte Entwürfe löschen.“ |

## Angebot „Entwurf fortsetzen“ (FR-004, FR-008)

Öffnet ein Konto ein Formular, zu dessen Ziel ein fortsetzbarer Entwurf besteht (`OPEN`, `SAVED`),
erscheint über dem Formular ein Kasten und bekommt den Fokus:

> **Es gibt einen Entwurf vom 23.12.2026, 14:05 Uhr.**
> [Entwurf fortsetzen] [Entwurf verwerfen]

Das Angebot ersetzt das Formular; solange nach einem Entwurf gesucht wird, steht das Formular schon
da, gesichert wird aber noch nichts. Ist `mandateChanged` gesetzt, steht zusätzlich darin: „Das Mandat wurde nach diesem Entwurf
gespeichert. Abweichende Felder sind markiert.“

Nach „Fortsetzen“ füllt VERA das Formular mit den Werten des Entwurfs. Bei `mandateChanged`
steht unter jedem Feld, dessen Wert vom gespeicherten Stand abweicht, hervorgehoben (`<mark>`)
„Gespeichert: <Wert>“ (leer: „Gespeichert: leer“), mit dem Feld über `aria-describedby` verbunden.
Die Oberfläche hat kein eigenes Stylesheet; die Hervorhebung kommt vom Browser. Die Markierung verschwindet, wenn das Feld geändert wird.

„Verwerfen“ löscht den Entwurf ohne weitere Rückfrage. Er war nicht gespeichert, und der Kasten
sagt das. Danach zeigt das Formular den gespeicherten Stand.

Bei `MANDATE_ARCHIVED` oder `OBJECT_DELETED` lässt sich das Formular nicht öffnen; der Entwurf
steht nur in „Meine Entwürfe“ mit „Löschen“.

## Seite „Meine Entwürfe“ (FR-006, `/entwuerfe`)

Menüpunkt „Meine Entwürfe“ bei der Vertrauensperson, mit Anzahl in Klammern, wenn größer 0.

Tabelle, neueste zuerst:

| Spalte | Inhalt |
|---|---|
| Formular | „Neues Mandat“, „Mandat bearbeiten“, „Neues Gebäude“, „Gebäude bearbeiten“, „Neue Position“, „Position bearbeiten“, „Neue Gruppe“, „Gruppe bearbeiten“ |
| Mandat | Nummer und Name; bei neuem Mandat der eingegebene Name oder „Neues Mandat“ |
| Gegenstand | Titel der Position, Name des Gebäudes oder der Gruppe, wenn vorhanden |
| Gesichert | Datum und Uhrzeit; bei nie gespeichertem neuem Mandat zusätzlich „seit N Tagen nicht geändert“ |
| Zustand | „offen“, „gespeichert“, „Mandat archiviert – nur löschen“, „Objekt gelöscht – nur löschen“ |
| Aktionen | „Fortsetzen“ (nur offen, gespeichert), „Löschen“ |

„Löschen“ fragt nach: „Entwurf löschen? Die nicht gespeicherten Eingaben gehen verloren.“
Ohne Entwürfe: „Sie haben keine Entwürfe.“

Fortsetzen führt auf (research R8):

- `/mandate/neu?entwurf=<id>` für ein neues Mandat
- `/mandate/:id/bearbeiten?entwurf=<id>` für Mandat bearbeiten
- `/mandate/:id?entwurf=<id>` für Gebäude, Position und Gruppe; der passende Dialog öffnet sich

## Nach der Anmeldung (FR-005)

- `previousSessionExpired` und ein offener Entwurf, der nach der vorigen Anmeldung gesichert
  wurde: VERA öffnet dessen Formular mit dem Angebot „Entwurf fortsetzen“.
- Sonst, bei mindestens einem Entwurf: ein Hinweis oben auf der Startseite: „Sie haben 3
  Entwürfe, davon 1 für ein noch nicht angelegtes Mandat. [Meine Entwürfe]“ (der Zusatz nur, wenn
  es solche gibt). Er lässt sich schließen und erscheint bei der nächsten Anmeldung
  wieder.

## Warnung vor dem Sitzungsende (FR-013)

`alertdialog` mit dem Fokus auf der Hauptschaltfläche:

- Inaktivität: „Ihre Sitzung endet in 1:59 Minuten. Eingaben in Mandatsformularen sind als
  Entwurf gesichert.“ [Sitzung verlängern]
- Harte Grenze: „Ihre Sitzung endet in 1:59 Minuten und kann nicht verlängert werden. Ihre
  Eingaben werden jetzt als Entwurf gesichert. Melden Sie sich danach erneut an.“ [Verstanden]

Die Restzeit zählt sichtbar jede Sekunde. Bildschirmleser hören sie nur zu Beginn, bei 60 und bei
10 Sekunden, damit die Ansage nicht jede Sekunde stört.

Anmeldeseite mit `?grund=abgelaufen`: „Ihre Sitzung ist abgelaufen. Eingaben in Mandatsformularen
sind als Entwurf gesichert und nach der Anmeldung wieder verfügbar.“

## Verlassen und Abmelden (FR-014)

„Abbrechen“ in einem Mandatsformular oder Dialog verwirft die Eingaben nicht: Sie bleiben als
Entwurf erhalten (FR-009). Verwerfen geht über „Entwurf verwerfen“ beim nächsten Öffnen oder über
„Meine Entwürfe“.

- **Mandatsformular verlassen:** VERA sichert sofort. Ein kurzer Hinweis („Eingaben als Entwurf
  gesichert“) erscheint 5 Sekunden lang, ohne Rückfrage.
- **Einstellungen mit Änderungen verlassen:** Dialog „Änderungen verwerfen?“ mit [Verwerfen] und
  [Zurück zum Formular].
- **Abmelden mit Entwürfen:** „Abmelden? 3 Entwürfe bleiben auf dem Server erhalten und sind nach
  der nächsten Anmeldung verfügbar.“ [Abmelden] [Abbrechen]. Ohne Entwürfe und ohne Änderungen
  meldet VERA sofort ab, wie bisher.
- **Tab schließen oder neu laden:** Die Rückfrage des Browsers erscheint nur, solange eine
  Sicherung aussteht.
