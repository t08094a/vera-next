# UI: Positionsliste im Mandat filtern (029)

Texte auf Deutsch, Sie-Form. Keine Änderung an der API.

## Filterfeld (FR-001, FR-003, FR-006, FR-009)

Unter der Überschrift „Positionen“, unmittelbar über der Liste bzw. Tabelle; auf der Mandatsseite nach den
Schaltflächen zum Hinzufügen. Ohne Positionen erscheint es nicht.

- Beschriftung: „Positionsliste filtern“. Feld `type="text"`, `autoComplete="off"`, `spellCheck={false}`. Kein
  Formular, die Eingabetaste löst nichts aus.
- Beispieltext: „Zeigt beim Tippen nur passende Positionen dieser Liste, zum Beispiel nach Kennzeichen,
  Hersteller oder Bezeichnung.“
- „Filter zurücksetzen“ erscheint, sobald das Feld nicht leer ist; danach steht der Fokus im leeren Feld.
- Statuszeile (`role="status"`), auch ohne Filter vorhanden, dann leer.

| Lage | Text |
|---|---|
| leer | – |
| zu kurz, zu lang, ohne Buchstabe und Ziffer | Texte der Suche („Bitte mindestens 2 Zeichen eingeben.“ …), am Feld per `aria-describedby`; Liste vollständig |
| Treffer | „2 von 5 Positionen“; auf der Mandatsseite zusätzlich „Die Summen gelten für alle Positionen.“ |
| kein Treffer | „Keine Position passt zum Filter (0 von 5 Positionen).“ |

## Mandatsseite (FR-005, FR-007, FR-011 bis FR-014)

- Nicht passende Positionen und Überschriften ohne passende Position sind ausgeblendet
  ([Datenmodell](../data-model.md#sichtbarkeit-auf-der-mandatsseite)). Reihenfolge und Summen bleiben.
- Gespeichertes ist nicht sichtbar (`role="status"`): „Gespeichert. Die Position ist wegen des Filters
  ausgeblendet.“ bzw. „Der Raum oder die Gruppe ist …“, „Das Gebäude ist …“.
- Gibt es Räume oder Gebäude zum Verschieben: „Räume und Gebäude lassen sich nur ohne Filter verschieben.“ „Nach
  oben“ und „Nach unten“ sind gesperrt und verweisen darauf; das Ziehsymbol fehlt.
- Öffnet ein Treffer der Suche eine ausgeblendete Position, ist das Feld danach leer.

## Ansicht einer früheren Version (FR-008)

- Nicht passende Zeilen sind ausgeblendet. Unter dem Titel stehen die Fundstellen, je Zeile eine:
  „Kennzeichen: NEA-AB 123“, „gefunden in: Bemerkung intern“, „Raum oder Gruppe: Küche“, „Gebäude: Wohnhaus“.

## Drucken (FR-010)

Alle Positionen und Überschriften wie ohne Filter. Filterfeld, Statuszeile, Hinweise und Fundstellen fehlen.
