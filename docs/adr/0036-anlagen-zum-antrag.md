# ADR 0036: Anlagen zum Antrag

**Status**: Vorgeschlagen (Grundlage research R1 bis R12 in `specs/041-anlagen-antrag`, Issue #72).

## Kontext

Zum Antrag gehören fünf Anlagen: Produktinformationsblatt, Beratungsprotokoll, Empfangsbestätigung, Datenschutzinformation und
SEPA-Lastschriftmandat. Fest stehen dabei:

- Die Texte unterscheiden sich je Verein und ändern sich. Es muss nachvollziehbar bleiben, welche Fassung ein Mitglied erhalten hat.
- VERA setzt Name, Anschrift, Mandatsnummer und beim SEPA-Lastschriftmandat Konto und Zahlungsempfänger ein.
- Der Versicherungsschein wird beim Abschluss gespeichert und danach nie geändert (021 FR-002, ADR 0033).
- `contribution` kennt den Zahlungsempfänger und hängt von `mandate` ab.

## Entscheidung

- **Eigenes Modul `annex`** mit der Sammlung `annex_texts`. Es besitzt Texte, Auszeichnung und Gestaltung. `mandate` prüft das Recht
  am Mandat und übergibt nur die Angaben, die eingesetzt werden.
- **Text statt fertiger PDF** (Entscheidung von Jochen, 2026-12-28): Absätze, Überschriften, Aufzählungen und Schreiblinien. Kein HTML, kein Markdown.
- **Unveränderliche Fassungen**: Veröffentlichen fügt ein Dokument `<Art>:<Nummer>` ein. Die Datenbankrolle darf weder ändern noch
  löschen; der eindeutige Schlüssel entscheidet bei gleichzeitigem Veröffentlichen.
- **Die Fassung folgt aus dem Zeitpunkt des Abschlusses** der Version. An der Version wird nichts gespeichert. Das
  SEPA-Lastschriftmandat nimmt stattdessen den heutigen Stand, weil es für künftige Einzüge gilt.
- **Anlagen entstehen je Abruf** und werden nicht gespeichert. `OutputDocument` nennt sie neben Versicherungsschein und Inhalt, so
  passen sie in jedes Profil (ADR 0033); ein eigener Pfad liefert ein einzelnes Dokument.
- **Port `AnnexCreditor`** in `annex`, umgesetzt von `contribution`: So entsteht kein Kreis zwischen den Modulen. Er gibt nur Name und
  Gläubiger-ID heraus.

## Verworfen

- Texte in `organisation`: Das Dokument ist änderbar und sein Verlauf endet nach 731 Tagen.
- Hochgeladene PDFs: Prüfung auf aktive Inhalte, Größe und Format nötig, und Angaben ließen sich nicht einsetzen. Als weitere Art
  einer Fassung später möglich.
- Nummern der Fassungen in der Version speichern: ändert den Abschluss, ohne mehr zu beweisen.
- Anlagen beim Abschluss speichern: weitere Dokumente mit Mandatsdaten, obwohl sich jede jederzeit gleich erzeugen lässt.

## Folgen

- Ein Fehler in einem Text lässt sich nur mit einer neuen Fassung berichtigen. Zu früher abgeschlossenen Versionen erscheint weiter
  die alte.
- Zu Versionen, die vor der ersten Fassung abgeschlossen wurden, erscheint Fassung 1, nicht der damals übergebene Papiertext.
- Ändert sich die Gestaltung im Code, sehen auch Anlagen zu alten Versionen neu aus; ihr Wortlaut bleibt gleich.
- Das Standardformat der Durchführungsverordnung (EU) 2017/1469 für Produktinformationsblätter lässt sich mit Text nicht ganz
  abbilden (Bildzeichen, Farben). Seit 043 druckt VERA dieses Blatt aus eigenen Feldern, siehe
  [ADR 0038](0038-informationsblatt-im-eu-layout.md).
- Die Datenbankrolle `veraApp` braucht Rechte auf `annex_texts`, bevor die Version eingespielt wird.
