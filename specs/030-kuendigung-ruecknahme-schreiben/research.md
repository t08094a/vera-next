# Research: Kündigung und Rücknahme mit Termin und Schreiben

Grundlage ist der Code auf `main` (`bfa32cb`) am 2026-12-26. Neue Abhängigkeiten sind nicht nötig.

## R1: Wo stehen frühere Kündigungen?

- **Decision**: im Dokument des Mandats als Liste `pastTerminations`, die älteste zuerst. Die geltende Kündigung bleibt in
  `termination`.
- **Rationale**: Status, Archivierung, Fristen, Beitrag, Suche und Export lesen `termination` und bleiben unverändert
  (FR-004, FR-032). Kündigung und Verlauf ändern sich in einem Schritt mit der Versionsprüfung des Mandats.
- **Alternatives considered**: Liste für alle, auch die geltende (jede Abfrage und ein Index müssten sich ändern); eigene
  Sammlung (zwei Dokumente müssten zusammenpassen); Anzeige aus dem Änderungsprotokoll (dient dem Nachweis, nicht der
  Oberfläche, und seine Werte werden gekürzt).

## R2: Wie wird eine Kündigung angesprochen?

- **Decision**: mit ihrer laufenden Nummer ab 1 im Mandat: Platz in `pastTerminations`, die geltende hat die nächste.
- **Rationale**: Bestehende Kündigungen brauchen keine Umstellung. Jede Änderung prüft die Version des Mandats, eine
  veraltete Nummer trifft deshalb nie die falsche Kündigung.
- **Alternatives considered**: zufällige Kennung (Umstellung bestehender Daten).

## R3: Wo stehen die Dateien?

- **Decision**: eigene Sammlung `mandate_letters`, ein Dokument je Datei, verschlüsselt mit dem Schlüssel des Mandats und
  an die Kennung der Datei gebunden, wie `mandate_photos` (010 R2). Im Mandat steht nur ein Verweis mit Kennung, Format,
  Größe und Zeitpunkt.
- **Rationale**: 10 MB passen in ein Dokument (Grenze 16 MB). Löschung und Schlüsselwechsel folgen dem
  erprobten Muster. Die Mandatsseite lädt keine Dateien.
- **Alternatives considered**: im Mandatsdokument (zu groß); GridFS (mehrere Dokumente je Datei, eigene Rechte, kein Nutzen
  bei 10 MB); Fotosammlung mitbenutzen (die Kürzung X+4 löscht Fotos, Schreiben nicht).

## R4: Prüfung eines PDFs

Versuch am 2026-12-26 mit PDFBox 3.0.8, Speichergrenze der Bibliothek 32 MB, 400 MB Heap:

| Datei | Ergebnis |
|---|---|
| Objektstrom 200 MB entpackt, Datei 199 KB | wird gelesen, 0,5 s |
| Objektstrom 2 GB entpackt, Datei 2 MB | **`OutOfMemoryError`**: Die Speichergrenze der Bibliothek greift nicht |
| PDF mit JavaScript, von PDFBox gespeichert | `JavaScript` steht nicht im Text der Datei, aber in den gelesenen Objekten |

- **Decision**: zwei Stufen.
  1. **Beim Lesen**: Anfang `%PDF-`, höchstens 10 MB. `BoundedPdfParser` prüft jeden Objekt- und Verweisstrom in dem
     Augenblick, in dem PDFBox ihn entpacken will: probeweise, mit einer Obergrenze von zusammen 20 MB und ohne das Ergebnis
     zu behalten. Erlaubt ist nur `FlateDecode` oder kein Filter. Mehr oder anderes wird abgewiesen. (Bei der Umsetzung
     geändert; geplant war eine Suche nach `ObjStm` und `XRef` im Text der Datei. So entscheidet PDFBox selbst, was ein
     solcher Strom ist, und keine Schreibweise lässt sich übersehen.) Beschädigte Dateien liest PDFBox nur dann im
     Reparaturmodus, wenn sie keine Objektströme enthalten; danach gelten alle Prüfungen erneut.
  2. **Mit PDFBox**: Passwortschutz abweisen, 1 bis 20 Seiten, höchstens 50.000 Objekte. Alle Objekte werden durchlaufen, auch
     nicht verknüpfte. Abgewiesen wird bei den Schlüsseln `JS`, `JavaScript`, `AA`, `EmbeddedFiles`, `EF`, `XFA`, `RichMedia`
     und bei jeder Aktion außer `GoTo`, `Named` und `URI`. Eine Startansicht (`OpenAction` als Ziel oder
     `GoTo`) bleibt erlaubt, weil Scanner sie oft setzen. Beim Öffnen von selbst läuft nur sie: `URI` und `Named` (etwa
     Drucken) sind nur nach einem Klick erlaubt.
- Jeder Fehler beim Lesen führt zur Ablehnung. Das gilt auch für ein einzelnes Objekt: PDFBox protokolliert es nur und
  liefert nichts, ein nachsichtiges Anzeigeprogramm könnte es aber reparieren und ein Skript darin ausführen. Die Datei wird unverändert gespeichert (FR-012).
- **Rationale**: Der Versuch zeigt, dass eine Textsuche Skripte übersieht und die Bibliothek allein nicht vor Überlast
  schützt.
- **Alternatives considered**: Virenscanner (eigener Dienst; die Datei sieht nur, wer sie hochgeladen hat); PDF neu schreiben
  oder in Bilder umwandeln (verändert den Nachweis, Zeichnen fremder PDFs ist angreifbarer); getrennter Prozess (Betrieb).

## R5: Prüfung eines Bildes

- **Decision**: `PhotoProcessing` bekommt die längste Seite als Angabe; Schreiben werden mit höchstens 3.500 Bildpunkten als
  JPEG ohne Metadaten neu geschrieben, ohne Vorschaubild. Fotos bleiben bei 2.000. Das Frontend verkleinert ebenso.
- **Rationale**: 3.500 Bildpunkte entsprechen A4 mit 300 dpi, also gut lesbarem Text.
- Fotos und Schreiben teilen sich höchstens zwei gleichzeitige Prüfungen. Sonst ließen sich beide Grenzen addieren (010
  T-P3).

## R6: Ablegen, Ersetzen, Entfernen

- **Decision**: Datei prüfen und verschlüsseln, dann Datei, Verweis, Zähler und Protokoll in einer Transaktion mit
  Versionsprüfung speichern; ersetzte oder entfernte Dateien löscht dieselbe Transaktion. Scheitert sie, bleibt nichts
  zurück. Ein nächtlicher Lauf für Reste ist deshalb nicht nötig (FR-031). (Bei der Umsetzung geändert; geplant war das
  Muster der Fotos mit Speichern vor der Transaktion und Aufräumen danach.)
- Der Verweis wird gezielt gesetzt, nicht das ganze Mandat ersetzt. So bleiben an archivierten Mandaten die Vermerke des
  Löschlaufs erhalten.
- **Rationale**: Eine Datei bis 10 MB passt in eine Transaktion, und Reste mit Unterschriften entstehen gar nicht erst.

## R7: Kündigung und Datei in einem Schritt?

- **Decision**: zwei Anfragen. Zuerst die Kündigung oder Rücknahme, dann die Datei mit der neuen Version.
- **Rationale**: FR-011 verlangt, dass die Kündigung bleibt, wenn nur die Datei scheitert. Multipart bleibt auf die
  Übernahme aus dem Altsystem beschränkt (024).

## R8: Nachreichen nach der Archivierung

- **Decision**: erlaubt, wenn an dieser Stelle noch kein Schreiben steht, das Mandat nicht gekürzt oder eingeschränkt
  ist, das laufende Jahr höchstens X+3 ist und die Anfrage `confirmed=true` enthält. Der Verweis bekommt dabei
  `addedToArchived`. Entfernen ist nur mit diesem Merkmal und bis 24 Stunden nach `storedAt` erlaubt. Alles andere:
  `409 ARCHIVED` mit `ARCHIVED_CHANGE_REJECTED` wie bisher.
- Eine Kündigung mit sofortiger Archivierung erlaubt das Schreiben in der zweiten Anfrage nur auf diesem Weg; das Frontend
  sendet `confirmed=true`, weil die erste Nachfrage die Datei schon nennt.
- Löschsperren prüft das Entfernen nicht: Sie gelten für die automatischen Löschungen (004 FR-016).
- **Rationale**: Ohne das Merkmal ließen sich auch kurz vor dem Jahreswechsel abgelegte Schreiben entfernen; das war nicht
  gewollt. Die Grenze hängt am Kalender und nicht daran, wann der Löschlauf freigegeben wird (004 FR-005a).

## R9: Lesen und Protokoll

- **Decision**: Das Öffnen läuft über `readOwn` wie das PDF einer Version (021): `MANDATE_READ` vor der Ausgabe, Zählung mit
  den Lesezugriffen (300 je 10 Minuten). Kein neuer Ereignistyp.
- Auslieferung immer als Anhang mit `no-store`; `nosniff` und die strenge CSP der Schnittstelle gelten schon.

## R10: Nutzungsgrenze

- **Decision**: neue Art `LETTER_CHANGE`, 100 je Kalendertag, für Ablegen (auch abgewiesene Dateien), Ersetzen und Entfernen.
  Rücknahme und beide Berichtigungen zählen als `MANDATE_CHANGE` (20 je Tag).
- **Rationale**: 20 Änderungen je Tag wären zu wenig, um Schreiben gesammelt nachzureichen. Feste technische Grenze (FR-025).

## R11: Export

- **Decision**: neues Feld `beendigung.ruecknahmeEingegangenAm` im Verlauf und zwei Vorgänge
  `KUENDIGUNG_IRRTUEMLICH_ERFASST` und `RUECKNAHME_IRRTUEMLICH_ERFASST`. Die Version des
  Formats bleibt 1, wie bei den Ergänzungen aus 020 und 024. Die Felder der
  Schreiben haben keinen Eintrag in `ExportFormat` und erscheinen deshalb nicht (`ExportWriter` überspringt sie).

## R12: Nebeneinander mit 027 und 028

- 027 (#136) belegt ADR 0027, OpenAPI 1.30.0 und R-24 und ergänzt in `MandateDocument` eine Stelle, die alle Felder kopiert. Dieses
  Feature nimmt ADR 0029, die nächste freie Version der OpenAPI (1.33.0; 1.30.0 belegt 027, 1.31.0 und 1.32.0 belegt 028), E2E `us48` und die Konten `e2e.107` bis `e2e.109`. Wird 027 zuerst gemergt, meldet
  der Compiler die Stelle; ein Test prüft, dass der Verlauf dort erhalten bleibt.
