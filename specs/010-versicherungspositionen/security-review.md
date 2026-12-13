# Sicherheitsprüfung 010 – Versicherungspositionen und Fotos

**Stand**: 2026-12-13 · **Anlass**: Constitution I; neue Eingabe von Dateien (Fotos) und neue
Grundlage der Versicherungssummen · **Grundlage**: [plan.md §Threat Model](plan.md),
[asvs-level2.md](asvs-level2.md) · **Durchgeführt**: vom Assistenten bei der Umsetzung;
Bestätigung durch einen menschlichen Prüfer steht aus.

Die im Plan genannten Testklassen `MandatePhotosIT`, `DeleteMandateIT` und `MandateExportIT`
sind in `MandatePositionsIT` bzw. `ExportFormatContractTest` zusammengefasst; die Tabelle nennt
die tatsächlichen Nachweise.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|---|---|---|---|
| T-P1 | Zugriff auf fremde Positionen oder Fotos | `MandateService.findOwn` vor jeder Operation; Foto über Mandat und Position, Kennung des Fotos nie in der URL | `MandatePositionsIT` „Fremde Vertrauensperson …“, `AuthorizationMatrixIT` | erfüllt |
| T-P2 | Schadhafte Bilddatei | `PhotoProcessing`: Signatur, nur JPEG/PNG, Neuschreiben als JPEG; Controller nimmt nur `image/jpeg`/`image/png`; Antwort `nosniff`, `inline` | `PhotoProcessingTest`, `MandatePositionsIT` (SVG abgewiesen, GIF 415) | erfüllt |
| T-P3 | Dekompressionsbombe | ≤ 10 MB (Filter), Maße per `ImageReader` vor dem Dekodieren ≤ 40 MP, Semaphore mit zwei Plätzen, Limit `PHOTO_UPLOAD` | `PhotoProcessingTest` | erfüllt; gleichzeitige Verarbeitung global statt je Konto begrenzt |
| T-P4 | Standort/Gerät im Foto | nur Pixel übernommen; Browser verkleinert vorher | `PhotoProcessingTest` „EXIF wird entfernt …“ | erfüllt |
| T-P5 | Summe manipuliert | `MandateService.requireSumsOfPositions`, `PositionSums` | `MandatePositionsIT`, `PositionSumsTest` | erfüllt |
| T-P6 | Zu große Anfrage, zu viele Positionen | 64 KB außer Foto-Pfad (`RequestSizeLimitFilter.limitOf`), höchstens 200 Positionen, Limit `POSITION_CHANGE` 500/Tag | `MandatePositionsIT` | erfüllt |
| T-P7 | Foto bleibt nach Löschung lesbar | verschlüsselt mit `dataKey`; `MandatePhotoStore.removeAllOf` bei Fehlanlage, Widerspruch, X+4, Tombstone; Ersetzen löscht das alte Foto; täglicher Lauf für Waisen | `MandatePositionsIT` „Löschung als Fehlanlage …“ | erfüllt |
| T-P8 | Bemerkung intern nach außen | Export kennt `internalNote` und `photo` der Positionen nicht (Positivliste `ExportPositions.FIELDS`) | `ExportFormatContractTest` „Positionen ohne Foto und interne Bemerkung“ | erfüllt |
| T-P9 | XSS über Titel/Kennzeichen | Positivliste der Zeichen, React-Ausgabe als Text | `PositionValidationTest`, `PositionsSection.test.tsx` | erfüllt |
| T-P10 | Zwischenspeicher halten Fotos | `Cache-Control: no-store` | `MandatePositionsIT` | erfüllt |

## Restrisiken

- Das Vorschaubild wird im Browser über die API-Adresse geladen; Fotos sind damit für die Dauer
  der Sitzung im Speicher des Browsers. Auf geteilten Geräten gilt wie bisher: abmelden.
- Fotos auf dem Gerät der Vertrauensperson (Kamera-Rolle) liegen in deren Verantwortung.
- Stürzt VERA zwischen dem Speichern eines Fotos und dem Verweis darauf ab, bleibt ein
  verschlüsseltes Foto ohne Position; der tägliche Lauf entfernt es nach spätestens einem Tag.
