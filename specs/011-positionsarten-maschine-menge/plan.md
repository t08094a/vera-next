# Implementation Plan: Positionsarten Maschine und Menge mit Einheit

**Branch**: `011-positionsarten-maschine-menge` | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

## Summary

Die Position aus 010 bekommt die Art `MACHINE` mit eigenen Angaben (`machine`) und einen
optionalen Zusatz `measure` (Menge mit Einheit) für `GENERAL` und `MACHINE`. Beides liegt wie
die Kfz-Angaben im verschlüsselten Inhalt des Mandats. Es gibt keine neuen Endpunkte, keine neue
Sammlung und keine neuen Datenbankrechte.

## Technical Context

Wie 010: Spring Boot 4.2 (Java 25), React 19, MongoDB. Betroffen sind nur das Modul `mandate`
(Datensätze, Prüfung, Antwort, Aufbewahrung), das Modul `export` (Felder der Exportdatei) und im
Frontend Positionsdialog und Positionsliste. OpenAPI 1.14.0.

## Constitution Check

| Grundsatz | Erfüllt durch |
|-----------|---------------|
| Datenschutz, Verschlüsselung | Angaben liegen im verschlüsselten `MandateContent`; `toString()` nennt keine Werte |
| Prüfung auf dem Server | `PositionValidator` prüft alle Felder, Fehlerpfade `machine.*`, `measure.*` |
| Nachvollziehbarkeit | Änderungsprotokoll mit Feldpfaden `positions.<id>.machine.*` und `.measure.*` |
| Aufbewahrung (004) | Maschinenangaben und Menge aufbewahrungspflichtig wie Kfz-Angaben |
| Abwärtskompatibilität | Neue Felder sind optional; gespeicherte Positionen lesen sich unverändert |

## Entscheidungen

- **Menge als Zusatz, nicht als Art** (Jochen 2026-12-16): deckt Fässer, Silos und
  Elektromotoren ab, die im Altsystem Maschinendaten und eine Menge haben.
- **Menge ohne Rechnung**: Betrag bleibt Wert je Stück; Menge × Preis je Einheit gibt es nicht
  (Erntewert-Berechnung ist Out of Scope).
- **Menge ohne nachgestellte Nullen** gespeichert (`18.500` → `18.5`), damit das
  Änderungsprotokoll keine Scheinänderungen zeigt.
- **Wechsel der Art**: Nachfrage nach 010 FR-012, wenn Maschinenangaben wegfallen oder eine Menge
  beim Wechsel zu Kfz wegfällt; das bestehende Feld `confirmDetailsRemoval` genügt.
- **Doppelte Seriennummer**: Hinweis nur in der Oberfläche, kein Abweisen (FR-004).

## Project Structure

```text
backend/src/main/java/de/vera/next/mandate/internal/
  PositionKind.java            + MACHINE
  MachineDetails.java, MachineType.java, Measure.java, MeasureUnit.java   (neu)
  Position.java, PositionDraft.java, MandatePositions.java, RetentionFields.java,
  MandateRetentionService.java, validation/PositionValidator.java,
  web/PositionInput.java, web/PositionResponse.java
backend/src/main/java/de/vera/next/export/internal/ExportPositions.java
frontend/src/features/mandates/PositionForm.tsx, PositionsSection.tsx, positionsApi.ts
specs/001-mandatsverwaltung/contracts/openapi.yaml   1.14.0
specs/005-export-finanzbehoerde/contracts/export-format.md
```
