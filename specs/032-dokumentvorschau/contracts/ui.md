# Contract: Oberfläche

An der HTTP-Schnittstelle kommt nur `mandateNumber` im Stand einer Version dazu (research R11). Farben, Bausteine und Dialogregeln stehen in `frontend/design.md` und 031.

## Wo die Vorschau angeboten wird (FR-002)

| Stelle | Vorrangig | Daneben |
|---|---|---|
| Mandatsseite, Versionsleiste | „Versicherungsschein ansehen“ | „Dokument herunterladen (PDF)“ (wie bisher) |
| Mandatsseite, Versionsliste | „Versicherungsschein ansehen“ | „Herunterladen (PDF)“ (bisher „Dokument (PDF)“) |
| Seite der Version | „Versicherungsschein ansehen“ | „Dokument herunterladen (PDF)“ (wie bisher) |
| Bereich „Kündigung“ | „Kündigungsschreiben (PDF, 0,4 MB)“ öffnet die Vorschau | „Herunterladen“, für Screenreader „Kündigungsschreiben herunterladen“ |
| Position | kleines Foto, Name „Foto ansehen: <Titel>“ | – |
| Verwaltung, Briefkopf | „Probedokument ansehen“ | „Probedokument herunterladen (PDF)“ (wie bisher) |
| Verwaltung, Logo | „Probedokument mit diesem Logo ansehen“ | bisheriger Download |

In der Versionsliste nennt der Name für Screenreader die Version. Das Foto ist eine Schaltfläche, kein Link; ein neuer Tab
entsteht nicht. Beim Probedokument öffnet sich der Dialog erst, wenn die Angaben gültig sind.

## Dialog „Vorschau“

`Modal` aus 031 in einer neuen großen Ausführung: am Rechner fast die ganze Fläche, schmal die ganze Fläche.

- **Überschrift** je nach Quelle: „Versicherungsschein“, „Kündigungsschreiben“, „Rücknahmeschreiben“, „Foto“ oder „Probedokument
  (erfundene Daten)“. Darunter die Angaben, z. B. „Mandat 12345, Version 3“, „Mandat 12345, eingegangen am 10.03.2026“ oder
  „Mandat 12345, Schlepper“.
- **Leiste**, bleibt beim Scrollen stehen, bricht bei 320 Bildpunkten um:

  | Element | Name | Bemerkung |
  |---|---|---|
  | Zurück, Vor | „Vorherige Seite“, „Nächste Seite“ | nur PDF mit mehreren Seiten; an den Enden gesperrt |
  | Seitenfeld | „Seite“ „von 12“ | Eingabetaste springt; bei ungültiger Zahl „Bitte eine Zahl von 1 bis 12 eingeben.“ |
  | Verkleinern, Vergrößern | „Verkleinern“, „Vergrößern“, dazu „150 %“ | an den Enden gesperrt |
  | Ausgangsgröße | „Seitenbreite“ | |
  | Drehen | „Drehen“ | 90 Grad im Uhrzeigersinn |
  | Drucken | „Drucken“ | siehe unten |
  | Herunterladen | „Herunterladen“ | aus der geladenen Datei |
  | Schließen | „Schließen“ | auch Escape |

- **Seitenfläche**: eigener Scrollbereich, mit Tabulator erreichbar, Pfeil- und Bildtasten scrollen. Breit alle Seiten untereinander,
  schmal eine Seite. Zwei Finger zoomen.
- **Gesperrte Schaltflächen** behalten den Fokus (`aria-disabled`), sonst ginge Escape verloren.
- **Hinweis an einer unvollständigen Seite** steht über ihrem Bild, damit er beim Öffnen zu sehen ist (FR-030).
- **Fokus**: beim Öffnen auf der Überschrift, danach wieder auf dem auslösenden Element (031 FR-011).

### Screenreader

- Jede Seite ist eine Gruppe „Seite 3 von 12“ mit dem Text des Dokuments.
- Schreiben: „Kündigungsschreiben, Mandat 12345, eingegangen am 10.03.2026, Seite 1 von 2. Der Text eingescannter Schreiben kann nicht vorgelesen
  werden.“ Foto: „Foto: Schlepper“.
- Angesagt werden Laden, neue Seite, Zoom, Fortschritt des Druckens und Störungen (`role="status"` bzw. `role="alert"`).

## Drucken

„Seite 3 von 12 wird für den Druck vorbereitet …“ mit „Abbrechen“, danach der Druckdialog des Browsers. Gedruckt werden immer alle
Seiten ungedreht und ohne Zoom. Lässt sich eine Seite nur unvollständig darstellen, druckt VERA nicht, sondern zeigt den Hinweis
unten (FR-030). Seiten, die größer als DIN A4 sind, werden
auf ein Blatt verkleinert, kleinere nicht vergrößert (FR-011). Der Seitentitel, den der Browser als Namen des Druckauftrags
nimmt, bleibt unverändert (FR-027). Strg+P bei offener Vorschau druckt wie bisher die Seite dahinter, ohne den Dialog.

## Meldungen

| Fall | Text |
|---|---|
| lädt | „Wird geladen …“ |
| Abruf gescheitert | Text wie beim Download, mit „Erneut versuchen“ |
| Browser zu alt oder Bibliothek nicht geladen | „Die Vorschau ist in diesem Browser nicht möglich. Bitte die Datei herunterladen.“ |
| Datei nicht darstellbar oder Zeit überschritten | „Die Datei lässt sich nicht anzeigen. Bitte herunterladen.“ |
| Seite unvollständig | „Diese Seite ist möglicherweise nicht vollständig dargestellt. Bitte die Datei herunterladen.“ |
| Druck, Seite unvollständig | „Mindestens eine Seite lässt sich nicht vollständig darstellen. Bitte die Datei herunterladen und dort drucken.“ |
| Browser kann nicht drucken | „Dieser Browser kann hier nicht drucken. Bitte die Datei herunterladen und dort drucken.“ |

Keine Meldung enthält Angaben aus der Datei oder Texte von pdf.js (FR-027).

## Bausteine im Code

| Baustein | Aufgabe |
|---|---|
| `useDocumentPreview()` | öffnet im Klick (`open`) oder erst mit der geladenen Datei (`openLoaded`, Probedokument), sorgt für einen Abruf je Öffnen, liefert den Dialog |
| `DocumentPreview` | Dialog, Leiste, Zustände |
| `PreviewPages`, `PreviewPage` | Seitenfläche, sichtbare Seiten, Zoom, Geste |
| `openPreviewDocument(blob, origin)` | einzige Stelle, die pdf.js kennt; liefert `PreviewDocument` |
| `PrintControl` | „Drucken“ mit Fortschritt, Abbrechen und Gründen |
| `printDocument(document, { origin, onProgress, signal })` | Druckbereich und Druck |
