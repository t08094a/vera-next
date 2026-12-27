# ADR 0029: Schreiben zu Kündigung und Rücknahme

**Status**: Angenommen (2026-12-26, mit der Umsetzung von Feature 030-kuendigung-ruecknahme-schreiben;
Grundlage research R1 bis R9, Issue #95). Ergänzt ADR 0007.

## Kontext

Eine Rücknahme löschte die Kündigung aus dem Mandat: Wann sie eingegangen war und ob ein Schreiben
vorlag, stand nirgends. Der Verein braucht den Termin und möchte das unterschriebene Schreiben
eingescannt ablegen. VERA nimmt damit zum ersten Mal PDF-Dateien von außen an. Ein Versuch zeigte, dass
PDFBox bei einer präparierten Datei von 2 MB den ganzen Arbeitsspeicher füllt (research R4).

## Entscheidung

- **Verlauf am Mandat**: Jede Kündigung hat eine Nummer. Eine Rücknahme verschiebt sie mit Termin und
  Schreiben zu den früheren Kündigungen, statt sie zu löschen. „Irrtümlich erfasst“ ist ein eigener
  Vorgang für Kündigung und Rücknahme.
- **Eigene Sammlung `mandate_letters`**, verschlüsselt mit dem Datenschlüssel des Mandats. Am Mandat steht
  nur ein Verweis mit Format, Größe und Zeitpunkt, nie der ursprüngliche Dateiname.
- **Datei und Verweis in einer Transaktion**: Ablegen, Ersetzen und Entfernen ändern Datei, Verweis und
  Protokoll gemeinsam. Dateien ohne Verweis können nicht entstehen, ein Aufräumlauf entfällt.
- **PDF unverändert, aber geprüft**: `BoundedPdfParser` begrenzt jeden Objekt- und Verweisstrom, bevor
  PDFBox ihn entpackt, auf zusammen 20 MB. `PdfLetterCheck` weist Passwortschutz, mehr als 20 Seiten,
  Skripte, Anhänge und automatische Aktionen ab. Was sich nicht vollständig lesen lässt, wird abgewiesen.
- **Bilder** werden wie Fotos ohne Metadaten neu geschrieben, mit längster Seite bis 3.500 Bildpunkte.
- **Ausgabe nur als Download** mit dem beim Prüfen erkannten Format, `nosniff` und ohne Zwischenspeicher.
  Jedes Öffnen steht vorher als Lesezugriff im Ereignisprotokoll.
  **Ergänzung (2026-12-27, Feature 032)**: Die Oberfläche zeigt ein Schreiben neben dem Download auch selbst an, als
  Bild der Seiten ohne Links, Formulare und Skripte (ADR 0031, R-28). Die Auslieferung bleibt unverändert; wer
  die Adresse direkt öffnet, erhält weiter nur einen Download.
- **Archivierte Mandate**: Ein fehlendes Schreiben lässt sich nach Bestätigung bis zum 31.12. X+3
  nachreichen und 24 Stunden lang wieder entfernen. Dabei wird nur der Verweis gesetzt, nicht das Mandat
  ersetzt.
- **Zwei Schritte in der Oberfläche**: Erst wird der Vorgang erfasst, dann das Schreiben abgelegt.
  Scheitert der zweite Schritt, gilt der Vorgang, und das Schreiben lässt sich nachreichen.

## Folgen

- Neue Sammlung: Die Rollen `veraApp` und `veraRetention` brauchen Rechte, bevor VERA startet.
- Kündigungen ohne Nummer aus der Zeit vor diesem Feature gelten als Nummer 1. Eine Datenumstellung ist
  nicht nötig.
- Eine Datei wird nicht auf Viren geprüft (Risikoakzeptanz R-26). Ein falsches Schreiben an einem
  archivierten Mandat ist nach 24 Stunden nicht mehr entfernbar (R-27).
- Prüfdauer und Öffnen einer Datei mit 10 MB misst `LetterPerformanceTest`.

## Verworfen

- **Schreiben im Mandat selbst**: Das Dokument würde die Grenze von 16 MB erreichen und jede Liste
  verlangsamen.
- **Virenscanner**: eigener Dienst mit Betrieb und Aktualisierung; nur die Person, die eine Datei
  hochgeladen hat, kann sie öffnen.
- **PDF neu schreiben oder in Bilder umwandeln**: verändert den Nachweis, und das Zeichnen fremder PDFs ist
  angreifbarer als das Lesen ihrer Struktur.
- **Aufräumlauf für verwaiste Dateien**: nur nötig, wenn Datei und Verweis getrennt gespeichert würden.
