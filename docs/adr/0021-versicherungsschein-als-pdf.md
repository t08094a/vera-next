# ADR 0021: Versicherungsschein als PDF, beim Abschluss erzeugt und gespeichert

**Status**: Angenommen (2026-12-22, mit der Umsetzung von Feature 021-versicherungsschein-dokument;
Grundlage research R1 bis R9, Issue #70).

## Kontext

Zu jeder abgeschlossenen Version (020) gehört ein Dokument zur Unterschrift: Seite 1
Versicherungsschein, ab Seite 2 das Positionsverzeichnis „Inhalt“, DIN A4 hoch. Es muss so bleiben,
wie es beim Abschluss erzeugt wurde, auch wenn sich später Layout, Briefkopf oder Einstellungen
ändern (Jochen 2026-12-22). Briefkopf, feste Texte und Grenzwerte gehören in die Einstellungen.

## Entscheidung

- **OpenPDF** (LGPL 2.1/MPL 2.0, nur Kernmodul, Version 4.0.1) erzeugt das Dokument im Backend mit
  Tabellen, zusammenhaltenden Blöcken und Seitenereignissen für Kopf, Fuß und „Seite n von m“;
  Standardschrift Helvetica (WinAnsi), Zeichen außerhalb werden „?“. PDFBox bleibt nur zum Lesen
  der Referenzwert-PDFs (014) und in Tests zum Textauszug.
- **Erzeugt beim Abschluss, gespeichert mit der Version**: in `mandate_version_documents`,
  verschlüsselt mit dem Datenschlüssel des Mandats, gebunden an Mandat und Nummer, mit SHA-256.
  Die Anwendung kann die Dokumente nicht ändern. Scheitert die Erzeugung oder wäre das PDF größer
  als 5 MB, wird der Abschluss abgelehnt (`DOCUMENT_FAILED`).
- **Abruf** liefert die gespeicherte Datei nach Prüfsummenvergleich, als Anhang
  `Versicherungsschein-<Mandatsnummer>-V<n>.pdf`, `no-store`, mit Lesezugriff. Stimmt die Prüfsumme
  nicht, wird nichts ausgeliefert (`DOCUMENT_DAMAGED`, Sicherheitsereignis
  `DOCUMENT_INTEGRITY_FAILED`).
- **Briefkopf und feste Texte** pflegt der Administrator unter „Organisation“ (Dokument
  `letterhead`), die Grenze „Schlepper über …“ unter „Prüfgrenzen“; Maschinenart „Mähdrescher“.
- **Erst die Einstellungen, dann Mandate** (Jochen): Ohne die Pflichtangaben des Briefkopfs werden
  keine Mandate angelegt und keine Versionen abgeschlossen (`SETTINGS_INCOMPLETE`). Kopf und Fuß
  hängen nur von Vereinsname und Briefkopf ab; beim Speichern prüft ein Probedokument, dass sie auf
  die Seite passen (`CertificateLayout`, von `mandate` für `organisation` bereitgestellt), und der
  Administrator kann es vorher herunterladen. Nichts wird gekürzt.

## Folgen

- Das PDF bleibt als Vertragsdokument bei der Kürzung (X+4) erhalten und wird mit dem Mandat
  gelöscht (X+11, Fehlanlage, Widerspruch); die Schlüsselpflege verschlüsselt es mit.
- Layoutänderungen wirken nur auf neue Versionen. Versionen vor 021 erhalten ihr Dokument einmalig
  im dann aktuellen Layout, sobald der Briefkopf vollständig ist (beim Start oder nach dem
  Speichern des Briefkopfs); das Speichern ist an den unveränderten Datenschlüssel des Mandats
  gebunden, damit eine gleichzeitige Schlüsselpflege kein unlesbares Dokument hinterlässt.
- QR-Prüfcode (#73, umgesetzt in 047, ADR 0042), digitale Unterschrift (#59), Vorschau (#61) und Profile (#71) setzen auf dem
  gespeicherten Dokument bzw. der Erzeugung auf.
