# Research: Versicherungsschein als DIN-A4-Dokument

## R1 PDF-Erzeugung mit OpenPDF

- **Decision**: Das Dokument entsteht im Backend mit OpenPDF 3.0.x (LGPL 2.1 / MPL 2.0, aktiv
  gepflegter Abzweig von iText 4; Jochen 2026-12-22). Absätze, Tabellen (Feldblock, Summen),
  zusammenhaltende Blöcke (Überschrift mit erster Position, Position mit Detailzeilen) und ein
  Seitenereignis für Kopf, Fußzeile und „Seite n von m“ kommen aus der Bibliothek. Apache PDFBox
  bleibt nur für das Lesen der Referenzwert-PDFs (014).
- **Rationale**: Deutlich weniger eigener Satz-Code als mit PDFBox; keine HTML-Verarbeitung;
  Lizenz für die unveränderte Nutzung unproblematisch.
- **Alternatives considered**: Apache PDFBox allein (keine neue Abhängigkeit, aber Umbruch,
  Seitenverteilung und Kopf/Fuß selbst programmiert); openhtmltopdf (HTML/CSS-Vorlage, letzte
  Version Sep. 2025, HTML-Verarbeitung als Angriffsfläche); iText 7/8 (AGPL, ausgeschlossen).
- **Folgen**: neue Abhängigkeit mit Prüfsummen in `backend/gradle/verification-metadata.xml`
  (mit leerem Gradle-Verzeichnis erzeugen) und OSV-Prüfung; nur das Modul `openpdf`, nicht die
  HTML- oder Renderer-Module.

## R2 Schrift und Zeichen

- **Decision**: Standardschrift Helvetica mit WinAnsiEncoding (Deutsch einschließlich „ä ö ü ß €“
  und typografischer Anführungszeichen). Zeichen außerhalb werden vor dem Satz durch „?“ ersetzt
  (`PdfText.printable`).
- **Rationale**: keine Schriftdatei mit Lizenzfragen; jeder Betrachter und Drucker kennt sie.
- **Alternatives considered**: eingebettete Liberation Sans (mehr Zeichen; mit PDF/A später).

## R3 Ablage beim Abschluss (FR-002, FR-015)

- **Decision**: `MandateVersions.close` erzeugt das PDF im selben Schritt und speichert es in der
  neuen Sammlung `mandate_version_documents` (`_id` = Versions-ID, `mandateId`, `number`,
  `content` verschlüsselt mit dem Datenschlüssel des Mandats, gebunden an `mandateId/number`,
  `sha256` der Klartextdatei, `size`). Einfügen in derselben Transaktion wie die Version; die
  Rolle der Anwendung darf nur einfügen, lesen und mit dem Mandat löschen. Abruf liefert die
  gespeicherte Datei. PDF-Metadaten: Erstelldatum = Abschluss, Producer „VERA“.
- **Rationale**: Jochen 2026-12-22: das Dokument bleibt, wie es beim Abschluss erzeugt wurde, auch
  wenn sich das Layout ändert. Dadurch entfällt das Festhalten einzelner Druckangaben je Version.
- **Alternatives considered**: bei jedem Abruf neu erzeugen mit festgehaltenen Druckangaben
  (ändert sich bei Layoutänderung); Ablage im Versionsdokument selbst (Versionslisten würden das
  PDF mitlesen).

## R4 Aufbewahrung, Löschung, Schlüsselpflege

- **Decision**: Kürzung (X+4) lässt das PDF unverändert (Vertragsdokument, Jochen 2026-12-22;
  eine gesonderte Bestätigung ist nicht nötig). Löschung mit dem Mandat (X+11,
  Fehlanlage, Widerspruch). Die Schlüsselpflege verschlüsselt die PDFs neu (Wartungsrolle mit
  `update`). Versionen ohne PDF (vor 021) erhalten es beim Start einmalig (`VersionBootstrap`).
- **Rationale**: FR-015; gleiche Wege wie Versionen und Fotos.

## R5 Briefkopf in den Einstellungen

- **Decision**: Neues Dokument `letterhead` in der Sammlung `organisation` (wie `sum_limits`):
  Webadresse, Geschäftsführer, Anschrift und Telefon der Geschäftsstelle, Vorstand (1. Vorsitzender
  und weitere Zeilen), Bankverbindung des Vereins (Kontoinhaber, IBAN, Bank), drei feste Texte mit
  Voreinstellung (FR-018). Änderung mit Version, erneuter Anmeldung, Verlauf
  `LETTERHEAD`/`DOCUMENT_TEXTS` und Sicherheitsereignis `ORGANISATION_CHANGED`. Veröffentlicht als
  `organisation.Letterhead`.
- **Rationale**: FR-011; Muster von 006/013; Memory-Regel „in den Einstellungen“.

## R6 Zeilen „darunter“ und Grenze für Schlepper

- **Decision**: Neue Maschinenart `COMBINE_HARVESTER` („Mähdrescher“) in `MachineType`.
  `DocumentFigures` rechnet aus den Positionen: Vorräte aus alter Ernte und Aufräumarbeiten
  (Erntewert-Arten 014), „davon Mähdrescher“ (2a und 2c, Maschinenart), „davon Schlepper über
  Grenze“ (2a und 2c, Fahrzeugart `TRACTOR`, Betrag je Stück > Grenze). Grenze als
  `tractorValueLimit` im Dokument `sum_limits` (Seite „Prüfgrenzen“, Voreinstellung 50.000 €).
- **Rationale**: FR-004, FR-017.

## R7 Gliederung des Inhalts

- **Decision**: Reihenfolge wie die Mandatsseite (010, 015, 016): Summen 1 bis 4 nach ihrer
  Nummer, darin Gruppen in Anzeigereihenfolge mit Buchstaben a, b, … je Summe, Häusliches
  Inventar je Gebäude mit Räumen, Positionen ohne Gruppe zuletzt. Detailzeilen: Bemerkung
  (öffentlich), Kennzeichen, Fabrikat/Typ (Hersteller und Modell), Anzahl über 1 („4 Stück à
  29.750 EUR“), Erntewert „21 ha à 50 dt zu 40 EUR pro dt“. Leere Gruppen fehlen.
- **Rationale**: FR-005; gleiche Begriffe wie auf dem Bildschirm.

## R8 Abruf, Rechte, Protokoll

- **Decision**: `GET /api/mandates/{id}/versions/{number}/document` liefert das gespeicherte PDF
  als `application/pdf` (`Content-Disposition: attachment;
  filename="Versicherungsschein-<Nummer>-V<n>.pdf"`, `Cache-Control: no-store`). Über
  `MandateService.readOwn` mit Besitzprüfung, Lesezugriff (ADR 0007) und Lesegrenze
  `MANDATE_READ`; die Prüfsumme wird vor der Auslieferung verglichen.
- **Rationale**: FR-013, FR-014; dieselben Regeln wie das Lesen einer Version.

## R9 Tests

- **Decision**: Inhalt des PDFs mit `PDFTextStripper` prüfen (Reihenfolge der Blöcke, Beträge,
  keine interne Bemerkung), Seitengröße A4, Seitenzahl, gleiche Datei vor und nach Änderungen an
  Briefkopf und Stammdaten,
  Umbruch mit 200 Positionen, Seite 1 mit 2.000 Zeichen Bemerkung genau eine Seite. E2E
  `us40-versicherungsschein-dokument` (Konto `e2e.94`): Abschluss, Download, Dateiname, PDF-Kopf.
