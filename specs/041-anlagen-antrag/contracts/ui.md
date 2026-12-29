# Contract: Oberfläche

## Verwaltung → „Anlagen zum Antrag“ (`/verwaltung/anlagen`)

Nur Administratoren. Einleitung: „Diese Texte erhalten alle Mitglieder. Bitte keine Angaben zu einzelnen Personen eintragen. Name,
Anschrift und Mandatsnummer setzt VERA selbst ein, beim SEPA-Lastschriftmandat auch Zahlungsempfänger, Gläubiger-ID und
Bankverbindung.“

Je Anlage ein Abschnitt mit Überschrift:

- Stand: „Fassung 2, gültig seit 28.12.2026, 11:00 Uhr“ oder „Noch kein Text. Diese Anlage lässt sich nicht ausgeben.“
- „Bearbeiten“ bzw. „Text eingeben“; öffnet das Formular im Abschnitt, höchstens eines zugleich
- „Fassungen“ (aufklappbar): Nummer, Zeitpunkt, „Ansehen“ zeigt den Text der Fassung

Formular:

- „Text“, mehrzeilig, Hinweis: „Leerzeile: neuer Absatz. „# “ am Zeilenanfang: Überschrift. „- “: Aufzählung. Zeile aus ___:
  Schreiblinie.“
- Zeichenzahl „1.234 von 20.000 Zeichen“
- je Art ein Hinweis, was VERA darunter ergänzt (Empfangsbestätigung: Liste der Unterlagen und Unterschriften; SEPA: Angaben zum
  Einzug und Unterschrift)
- „Probedokument ansehen“ (Vorschau), „Veröffentlichen“ (Hauptaktion), „Abbrechen“
- ungespeicherte Eingaben: Rückfrage beim Verlassen wie auf den übrigen Verwaltungsseiten
- erneute Anmeldung wie dort; danach wird veröffentlicht

| Fall | Text |
|------|------|
| Erfolg | „Fassung 3 ist veröffentlicht und gilt ab sofort.“ |
| ohne Unterschied | „Der Text ist unverändert. Es gibt keine neue Fassung.“ |
| `STALE_VERSION` | „Der Text wurde inzwischen von jemand anderem geändert. Ihre Eingabe steht noch im Feld. Die neue Fassung steht unter „Fassungen“.“ |
| `REQUIRED` | „Bitte einen Text eingeben.“ |
| `TOO_LONG` | „Der Text ist zu lang. Die Grenze steht unter dem Feld.“ (seit 043) |
| `TOO_MANY_LINES` | „Der Text hat zu viele Zeilen.“ (seit 043) |
| `INVALID_CHARACTERS` | „Der Text enthält Zeichen, die sich nicht drucken lassen, zum Beispiel Emojis oder Tabulatoren.“ |
| 429 | „Sie haben heute bereits 50-mal veröffentlicht. Bitte versuchen Sie es morgen erneut.“ |

Nach `STALE_VERSION` lädt die Seite den Stand neu; ein weiteres „Veröffentlichen“ gilt dann bewusst gegenüber der neuen Fassung.

## Dialog „Drucken“ und „Herunterladen“ (036)

- Das Auswahlfeld hat zwei Gruppen: „Profile“ und „Einzelnes Dokument“ mit allen sieben Dokumenten. Beschriftung „Druckprofil oder
  Dokument“ bzw. „PDF-Profil oder Dokument“. Vorgewählt bleibt der Favorit.
- Enthält die Wahl das SEPA-Lastschriftmandat: „Das SEPA-Lastschriftmandat erscheint nur bei Einzugsermächtigung.“

| Fall | Text |
|------|------|
| `ANNEX_TEXT_MISSING` | „Für eine gewählte Anlage ist noch kein Text hinterlegt. Bitte wenden Sie sich an die Administration.“ |
| `CREDITOR_MISSING` | „Für das SEPA-Lastschriftmandat fehlen die Angaben zum Zahlungsempfänger. Bitte wenden Sie sich an die Administration.“ |
| `NO_DIRECT_DEBIT` | „Für dieses Mandat liegt keine Einzugsermächtigung vor.“ |

## Einstellungen, „Druck- und PDF-Profile“ (036)

Das Auswahlfeld „Dokument“ bietet alle sieben Dokumente. Enthält ein Profil das SEPA-Lastschriftmandat, steht derselbe Hinweis wie
im Dialog darunter.
