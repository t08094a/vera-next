# Contract: Oberfläche

## Mandatsseite, Bereich „Unterschriebene Dokumente“

Nach „Versionen“. Lädt eigenständig: „Dokumente werden geladen …“, bei Fehler „Die unterschriebenen Dokumente konnten nicht geladen
werden.“ mit „Erneut laden“.

- Leer: „Noch kein unterschriebenes Dokument abgelegt.“
- Liste, neueste zuerst: „Versicherungsschein, Version 2 (PDF, 0,4 MB)“ öffnet die Vorschau; bei „Sonstiges“ steht die Bezeichnung
  statt der Art. Dahinter „abgelegt am 29.12.2026“, „Herunterladen“ und, solange möglich, „Entfernen“; am archivierten Mandat mit
  „möglich bis 30.12.2026, 14:05 Uhr“.
- „Dokument ablegen“, solange möglich.

Die Schaltflächen nennen für Vorleseprogramme das Dokument, zum Beispiel „Versicherungsschein, Version 2 herunterladen“. Beim Drucken der
Seite entfallen sie. Ablegen und Entfernen melden ihr Ergebnis im Bereich („Das Dokument ist abgelegt.“, „Das Dokument ist entfernt.“);
der Fokus liegt danach auf dieser Meldung.

Solange das Mandat bearbeitet wird, ist der Bereich gesperrt wie die übrigen.

## Dialog „Unterschriebenes Dokument ablegen“

Kopf mit Mandatsnummer und Versicherungsnehmer.

- **Art** (Auswahl): Versicherungsschein, SEPA-Lastschriftmandat, Empfangsbestätigung, Beratungsprotokoll, Sonstiges. Ohne abgeschlossene
  Version fehlt „Versicherungsschein“, mit dem Hinweis „Ein Versicherungsschein lässt sich erst ablegen, wenn eine Version
  abgeschlossen ist.“ Vorgewählt ist die erste Art der Liste.
- **Bezeichnung** (nur Sonstiges, Pflicht, höchstens 100 Zeichen).
- **Version** (Auswahl): „Version 2, gültig ab 01.01.2027“; vorgewählt ist die letzte geltende, eine
  aufgehobene trägt den Zusatz „(aufgehoben)“. Bei den anderen Arten zusätzlich „keine
  Zuordnung“, dort vorgewählt.
- **Datei**: PDF, JPEG, PNG, auf dem Handy auch Kamera. Hinweis: „Ein PDF bis 20 Seiten oder ein Bild, höchstens 10 MB. Mehrere
  Seiten bitte als ein PDF scannen. Bitte nur das unterschriebene Dokument dieses Mandats hochladen, keine Ausweise und keine
  Gesundheitsangaben.“
- Am archivierten Mandat: „Das Dokument lässt sich danach nur 24 Stunden lang entfernen.“
- „Dokument speichern“, „Abbrechen“. Während des Hochladens „Wird gespeichert …“, kein Abbrechen. Bei einem Fehler bleiben alle
  Eingaben und die gewählte Datei stehen, außer die Datei selbst wurde abgewiesen.

## Dialog „Dokument entfernen“

Mandatsnummer, Versicherungsnehmer, „Versicherungsschein, Version 2“, „Die Datei wird gelöscht.“; „Dokument entfernen“, „Abbrechen“.

## Vorschau

Titel ist die Art, bei „Sonstiges“ die Bezeichnung; Angaben: Mandatsnummer, Version, „abgelegt am …“. Herkunft fremd (032 FR-021).

## Meldungen

| Code | Text |
|---|---|
| `file:SIZE`, 413 | Die Datei ist größer als 10 MB. |
| `file:FORMAT` | Bitte ein PDF, JPEG oder PNG wählen. |
| `file:UNREADABLE` | Die Datei ist beschädigt oder lässt sich nicht lesen. |
| `file:DIMENSIONS` | Das Bild hat mehr als 40 Megapixel. |
| `file:PAGES` | Das PDF hat mehr als 20 Seiten. |
| `file:PASSWORD` | Das PDF ist mit einem Passwort geschützt. Bitte ohne Schutz speichern oder neu scannen. |
| `file:ACTIVE_CONTENT` | Das PDF enthält Skripte, Anhänge oder automatische Aktionen. Bitte das Dokument neu scannen. |
| `label:REQUIRED` | Bitte eine Bezeichnung angeben. |
| `label:LENGTH` | Die Bezeichnung darf höchstens 100 Zeichen haben. |
| `label:INVALID_CHARACTERS` | Die Bezeichnung enthält unzulässige Zeichen. |
| `versionNumber:*` | Bitte eine abgeschlossene Version wählen. |
| `ARCHIVED` | An diesem archivierten Mandat ist das nicht mehr möglich. |
| `DOCUMENT_LIMIT` | An diesem Mandat sind bereits 200 Dokumente oder zusammen 200 MB abgelegt. |
| `confirmed:REQUIRED` | Das Mandat wurde inzwischen archiviert. Bitte den Hinweis zum Entfernen lesen und erneut speichern. (Der Dialog zeigt dann den Hinweis wie am archivierten Mandat.) |
| `NOT_FOUND` | Dieses Dokument ist nicht mehr vorhanden. (Beim Herunterladen und Entfernen im Bereich, die Liste wird neu geladen; in der Vorschau dort) |
| `USAGE_LIMIT_EXCEEDED` beim Ablegen und Entfernen | Heute wurden bereits 100 Dokumente abgelegt oder entfernt. Weitere sind ab morgen möglich. |
| `USAGE_LIMIT_EXCEEDED` beim Abruf | Zu viele Abrufe in kurzer Zeit. Bitte in einigen Minuten erneut versuchen. |
| sonst | wie bei den übrigen Aktionen am Mandat |
