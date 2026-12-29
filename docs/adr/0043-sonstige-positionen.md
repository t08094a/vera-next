# ADR 0043: „Sonstige“ Positionen vorschlagen, auswerten und zuordnen

**Status**: Vorgeschlagen (Grundlage research R1 bis R10 in `specs/048-sonstige-positionen`). Ergänzt ADR 0007 und ADR 0034.

## Kontext

Vertrauenspersonen tragen Positionen frei ein, wenn der Katalog (ADR 0034) nichts Passendes hat. Dieselbe Sache heißt dann je Mandat
anders, und niemand sieht, welche Vorlage fehlt. Jochen hat am 2026-12-29 entschieden: Geschäftsführer und Administratoren entscheiden
über Vorschläge und werten aus, die Auswertung nennt kein Mandat, und eine Zuordnung verknüpft nur.

## Entscheidung

- **Zuordnungen stehen neben dem Mandat**, in `position_assignments` des Moduls `catalog`: Kennung der Position, der Vorlage und des
  Mandats. Mandat, Version, Titel, Beträge und Versicherungsschein ändern sich nie; `catalog` hat keinen Schreibweg in `mandate`.
- **Position und Vorschlag entstehen in derselben Transaktion**: `mandate` prüft die Angaben und veröffentlicht `PositionProposed`, `catalog`
  hört synchron zu. `mandate` kennt `catalog` weiterhin nicht.
- **Die Auswertung liest über `FreePositions`** alle laufenden Mandate, eines nach dem anderen, und bekommt nur feste Felder. Kennungen von
  Mandaten und Positionen verlassen den Server nie, und nichts wird zwischengespeichert.
- **Gleich** ist, was ohne Groß- und Kleinschreibung, Umlautschreibweise, Akzente, Satz- und Leerzeichen übereinstimmt. **Ähnlich** ist nur
  ein Hinweis (andere Wortfolge, ein oder zwei abweichende Zeichen); zusammengefasst wird erst, was eine Person auswählt.
- **Beim Zuordnen wertet der Server neu aus.** Der Browser schickt Zeilen, keine Kennungen. Vorlage, Verlauf, Ereignis und Zuordnungen
  entstehen in einer Transaktion.
- **Eigene Pfade** `/api/office/position-proposals` und `/api/office/other-positions` verlangen auch lesend „Geschäftsführer“ oder
  „Administrator“. Die Pflege des Katalogs bleibt bei Administratoren.

## Verworfen

- Vorlage in das Mandat schreiben: Die Geschäftsstelle dürfte dann Mandate ändern (046 FR-014), offene Formulare würden abgewiesen, und das
  Verwerfen einer Version löschte die Zuordnung.
- Zuordnung je Bezeichnung: Titel aus Mandaten lägen unverschlüsselt in einer zweiten Sammlung, und später Eingetragenes änderte sich still.
- Zwischenspeicher oder Suchindex für die Auswertung: zweiter Ort für Titel und Beträge aus Mandaten.
- Phonetik oder Sprachmodell für „ähnlich“: Warum zwei Titel zusammengehören, ließe sich niemandem erklären.

## Folgen

- Administratoren lesen erstmals freie Titel und Beträge aus Mandaten, ohne Bezug zum Mandat (R-38). Ein Name im Titel bleibt lesbar; das
  Formular warnt davor.
- Jede Auswertung entschlüsselt alle laufenden Mandate. Bei 1.000 Mandaten bleibt sie unter fünf Sekunden (`OtherPositionsLoadIT`); möglich
  sind 60 je 10 Minuten.
- Scheitert das Speichern des Vorschlags, scheitert auch das Speichern der Position. Das ist gewollt.
- Ein nächtlicher Lauf entfernt die Zuordnungen gekürzter und gelöschter Mandate; der getrennte Löschlauf braucht keine neuen Rechte.
- Neue Rechte der Datenbankrolle `veraApp`: `position_template_proposals` und `position_assignments`
  (docs/operations/atlas-rolle-veraapp.md).
