# Implementation Plan: Versicherungspositionen

**Branch**: `010-versicherungspositionen` (Cloud: `claude/project-thread-wuk31o`) | **Date**: 2026-12-13 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/010-versicherungspositionen/spec.md`

## Summary

Ein Mandat bekommt eine Liste von Positionen (Titel, Betrag, Anzahl, Sortierreihenfolge,
Beschreibung, Bemerkungen, Foto), je einer der neun Versicherungssummen zugeordnet. Hat eine Summe
Positionen, berechnet der Server sie aus Betrag × Anzahl (Jochen, 2026-12-13). Arten sind
„Allgemein“ und „Kfz“ mit Fahrzeugangaben; weitere Arten kommen später ohne Umbau hinzu.
Positionen liegen im verschlüsselten Inhalt des Mandats (R1) und werden einzeln über eigene
Endpunkte geändert (R3); Fotos liegen verschlüsselt in der neuen Sammlung `mandate_photos` (R2),
werden am Server geprüft, verkleinert und ohne Metadaten neu geschrieben (R4).
Details: [research.md](research.md), [data-model.md](data-model.md).

## Technical Context

**Language/Version**: Java 25 (Spring Boot 4.2, Modulith 2.2); TypeScript 5.9.3 (`strict`), React 19.3

**Primary Dependencies**: keine neue; Bilder mit `javax.imageio` (JDK), im Browser
`createImageBitmap` und Canvas

**Storage**: `MandateContent.positions` (bestehendes Dokument `mandates`, verschlüsselt); neue
Sammlung `mandate_photos` → Rolle `veraApp` und Löschrolle brauchen Rechte (R2)

**Security Standard**: OWASP ASVS 5.0 Stufe 2; berührt V1 (Kodierung), V2 (Eingabeprüfung),
V5 (Datei-Uploads), V8 (Autorisierung), V11 (Kryptografie, unverändert), V14 (Datenschutz,
Metadaten) – asvs-level2.md mit der Umsetzung

**Testing**: JUnit (`PositionValidationTest`, `PositionSumsTest`, `VehicleDetailsTest`,
`PhotoProcessingTest` mit Bomben-, Polyglot- und EXIF-Dateien), IT (`MandatePositionsIT`,
`MandatePhotosIT`, `AuthorizationMatrixIT`, `RetentionFieldsTest`, `MandateExportIT`),
Vitest/Testing Library (Liste, Formular, Kfz-Teil, Foto), Playwright (us32, us33)

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Modul `mandate` im Backend, `features/mandates` im Frontend

**Performance Goals**: Position speichern < 300 ms; Foto-Upload samt Verarbeitung < 3 s für
10 MB; Liste mit 200 Positionen ohne merkliche Verzögerung

**Constraints**: Anfragegrenze 64 KB bleibt außer für den Foto-Upload (10 MB, R5); CSP
`img-src 'self' data:` reicht (Fotos von derselben Herkunft, als Blob-URL → `blob:` ergänzen
oder `fetch` + `data:`; Entscheidung in T020); keine Gleitkommarechnung

**Scale/Scope**: ~8 neue Java-Klassen, 9 neue Endpunkte (OpenAPI 1.12.0), 4 neue Komponenten,
1 neue Sammlung, 2 E2E-Tests

## Threat Model

**Schützenswert**: Kfz-Angaben (Kennzeichen, FIN sind personenbezogen), Fotos (zeigen Hof,
Personen, Standort), Bemerkungen; Richtigkeit der Summen (Beitrag 009).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-P1 | Zugriff auf fremde Positionen oder Fotos über geratene Kennungen | Jede Anfrage prüft Zuständigkeit am Mandat (001 FR-013), Foto nur über Mandat + Position; 404 wie nicht vorhanden; Sicherheitsereignis | `AuthorizationMatrixIT`, `MandatePhotosIT` |
| T-P2 | Schadhafte Bilddatei (Parser-Lücke, Polyglot, SVG/HTML) | Signaturprüfung, nur JPEG/PNG, Maße vor Dekodierung, Neuschreiben als JPEG, Ausgabe mit `Content-Type: image/jpeg`, `nosniff`, `Content-Disposition: inline`, CSP | `PhotoProcessingTest` |
| T-P3 | Dekompressionsbombe, Speicher erschöpfen | ≤ 10 MB, ≤ 40 MP vor Dekodierung, eine Verarbeitung je Konto gleichzeitig, Nutzungslimit | `PhotoProcessingTest`, `UsageLimiterIT` |
| T-P4 | Standort/Gerät im Foto (Datenschutz) | Neuschreiben ohne Metadaten; schon im Browser verkleinert | SC-004 Test |
| T-P5 | Summe manipuliert (zu niedriger Beitrag) | Server rechnet Summe aus Positionen, abweichende Eingabe 422 + Ereignis `INPUT_REJECTED` | `MandatePositionsIT` |
| T-P6 | Zu große Anfrage oder zu viele Positionen | 64 KB je Position, max. 200 Positionen, Foto-Grenze nur auf dem einen Pfad | `RequestSizeLimitFilterTest`, `MandatePositionsIT` |
| T-P7 | Foto bleibt nach Löschung lesbar | Verschlüsselt mit `dataKey`; Löschung entfernt Schlüssel und Dokumente; Lauf für Waisen | `MandateRetentionIT`, `DeleteMandateIT` |
| T-P8 | Bemerkung intern gelangt nach außen | Export ohne `internalNote` der Positionen (FR-032) | `MandateExportIT` |
| T-P9 | XSS über Titel/Kennzeichen | Positivliste, React-Ausgabe als Text | `PositionValidationTest`, Komponententest |
| T-P10 | Zwischenspeicher halten Fotos | `Cache-Control: no-store` | `MandatePhotosIT` |

## Constitution Check

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Upload-Härtung; Zuständigkeitsprüfung je Endpunkt | ✅ | ✅ |
| II Eingabeprüfung | Positivlisten je Feld, Bildprüfung am Server, nichts still korrigiert außer Großschreibung Kennzeichen (in Spec genannt) | ✅ | ✅ |
| III Modulith | alles im Modul `mandate`; Export/Retention über bestehende Schnittstellen | ✅ | ✅ |
| IV Lesbarkeit | Arten als versiegelte Typen (R8) | ✅ | ✅ |
| V Dokumentation | OpenAPI 1.12.0, ADR 0015 (Fotos und Upload-Grenze), release-notes, Atlas-Anleitung | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit, IT, Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine neue Bibliothek, Positionen im bestehenden Dokument | ✅ | ✅ |

**Ergebnis**: bestanden.

## Project Structure

```text
backend/src/main/java/de/vera/next/mandate/internal/
├── Position, PositionKind, PositionDetails, VehicleDetails, VehicleType   # neu (R8)
├── PositionSums.java                     # neu: Summen aus Positionen (R6)
├── MandateContent.java                   # + positions, values() mit Positionsfeldern
├── MandateService.java                   # Positionen anlegen/ändern/entfernen, Umrechnung (R7)
├── RetentionFields.java                  # Klassen der Positionsfelder
├── photo/PhotoProcessing, PhotoStore     # neu: prüfen, verkleinern, verschlüsseln (R4)
├── validation/PositionValidator.java     # neu
└── web/PositionController, PositionInput, PhotoController   # neu
backend/src/main/java/de/vera/next/web/internal/RequestSizeLimitFilter.java  # Ausnahme Foto-Pfad (R5)
deploy/mongodb/app-role.js, retention-role.js  # mandate_photos
docs/operations/atlas-rolle-veraapp.md        # mandate_photos
specs/001-mandatsverwaltung/contracts/openapi.yaml  # 1.12.0
frontend/src/features/mandates/
├── PositionList.tsx (+ test)            # neu: Liste je Summe, Reihenfolge, Summe
├── PositionForm.tsx (+ test)            # neu: Felder, Art, Kfz-Teil, Wechsel mit Nachfrage
├── PositionPhoto.tsx (+ test)           # neu: aufnehmen, verkleinern, hochladen, anzeigen
├── positionsApi.ts                      # neu
├── MandateForm.tsx                      # Summen mit Positionen nur lesbar
├── MandateDetailPage.tsx                # Positionen anzeigen
└── VatConversionPreview.tsx             # Positionen umrechnen (R7)
frontend/e2e/us32-positionen.spec.ts, us33-kfz-foto.spec.ts
docs/adr/0015-positionen-und-fotos.md, docs/release-notes.md
```

## Umsetzungsreihenfolge und Risiken

1. Modell, Prüfung, Summen (ohne Datenbank).
2. Endpunkte Positionen, Protokoll, Aufbewahrung, Export (US1, US2 Server).
3. Oberfläche Positionen und Kfz (US1, US2).
4. Foto: Verarbeitung, Sammlung, Endpunkte, Oberfläche (US3).
5. 008-Umrechnung mit Positionen.
6. E2E, Doku, Rollen, Sicherheitsprüfung.

**Risiko**: Altmandate haben keine Positionen; nichts ändert sich für sie (Summen bleiben frei).
**Betrieb**: Vor dem Ausrollen Rolle `veraApp` in Atlas um `mandate_photos` ergänzen.

## Complexity Tracking

Keine Abweichungen.
