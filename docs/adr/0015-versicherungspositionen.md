# ADR 0015: Versicherungspositionen und Fotos

**Status**: Angenommen (2026-12-13, mit der Umsetzung von Feature 010-versicherungspositionen;
Grundlage research R1–R10 und Jochens Entscheidungen vom 2026-12-13).

## Kontext

Bisher hatte ein Mandat nur die neun Versicherungssummen als Beträge. Vertrauenspersonen wollen
einzelne Stücke erfassen (Titel, Betrag, Anzahl, Beschreibung, Bemerkungen, Foto), bei
Fahrzeugen auch Kennzeichen, Hersteller, Erstzulassung und Fahrzeug-Identnummer. Weitere
Sonderarten kommen später hinzu.

## Entscheidung

- **Positionen bilden die Summe** (Jochen): Jede Position gehört zu genau einer der neun Summen.
  Hat eine Summe Positionen, rechnet der Server sie als Σ Betrag × Anzahl; eine abweichende
  Eingabe der Summe wird mit `COMPUTED_FROM_POSITIONS` abgewiesen. Ohne Positionen bleibt die
  Summe eine Eingabe wie bisher.
- **Positionen im verschlüsselten Mandatsinhalt** (`MandateContent.positions`, R1): Position und
  Summe ändern sich in einer Schreibung mit derselben Version; Verschlüsselung, Protokoll,
  Löschung und Export laufen über die vorhandenen Wege. Höchstens 200 Positionen.
- **Eigene Endpunkte je Position** unter `/api/mandates/{id}/positions` (R3), damit jede Anfrage
  unter 64 KB bleibt; Antwort ist das ganze Mandat mit neuer Version. Eigenes Nutzungslimit
  `POSITION_CHANGE` (500 je Tag) neben den Mandatsänderungen.
- **Fotos in der Sammlung `mandate_photos`** (R2), Bild (≤ 2.000 px) und Vorschaubild (≤ 320 px)
  mit dem `dataKey` des Mandats verschlüsselt. Nur JPEG und PNG; der Server prüft die Signatur,
  weist über 10 MB und 40 Megapixel ab, bevor er dekodiert, und schreibt das Bild neu als JPEG
  ohne Metadaten (R4). Die Grenze von 10 MB gilt nur für den einen Upload-Pfad (R5); Limit
  `PHOTO_UPLOAD` 200 je Tag, höchstens zwei Verarbeitungen gleichzeitig.
- **Arten erweiterbar** (R8): Aufzählung `PositionKind` (`GENERAL`, `VEHICLE`) und je Art ein
  eigenes optionales Feld (`vehicle`). Ein Wechsel weg von Kfz entfernt die Fahrzeugangaben nur
  nach ausdrücklicher Bestätigung.
- **Bemerkung extern** ist für den Versicherungsnehmer bestimmt wie `publicNote`; die Bemerkung
  intern verlässt VERA nie, auch nicht im Export (FR-032).
- **Aufbewahrung** (004, Jochen „passt“): Art, Summe, Titel, Betrag, Anzahl und Kfz-Angaben bis
  X+10; Beschreibung, Bemerkungen, Sortierung und Foto werden ab X+4 gelöscht.

## Folgen

- Die Rolle `veraApp` braucht `find`, `insert`, `update`, `remove` auf `mandate_photos`, die
  Löschrolle `find`, `remove` (docs/operations/atlas-rolle-veraapp.md). Ohne die Rechte startet
  die neue Version nicht, weil sie den Index anlegt.
- Schlüsselwechsel (001 R20) verschlüsselt die Fotos eines Mandats mit um.
- Die Umrechnung „auf optierend wechseln“ (008) rechnet nach Zustimmung der Vertrauensperson
  auch die Positionsbeträge je Stück um, aufgerundet auf volle 50 € (außer Häuslichem Inventar),
  in derselben Speicherung über
  `positionsVatRate` (FR-030, R7, Jochen 2026-12-16).
- Der Export (005) enthält die Positionen im Feld `positionen`, ohne Fotos und ohne Bemerkung
  intern; Positionsänderungen erscheinen nicht im `verlauf` des Exports.
