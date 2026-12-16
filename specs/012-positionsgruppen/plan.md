# Implementation Plan: Gliederung der Versicherungspositionen in Gruppen

**Branch**: `012-positionsgruppen` | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

## Summary

Die neun Summen behalten ihre Feldnamen. Die Gliederung (Nummer, Name, Gruppe 2, Einzelwert) ist
eine feste Tabelle in der Oberfläche (`sumGroups.ts`); die Reihenfolge der Schnittstelle ist
bereits 1 bis 7. Der Server kennt nur die Menge der Einzelwerte und weist Positionen darunter ab.
Keine neuen Daten, keine neuen Endpunkte, keine neue Sammlung. OpenAPI 1.15.0 (nur Beschreibung).

## Technical Context

Wie 010/011: Spring Boot 4.2 (Java 25), React 19, MongoDB. Betroffen sind im Modul `mandate`
`MandateContent.InsuredSums`, `MandatePositions` und `MandatePhotos`, im Frontend Detailseite,
Formular, Positionsliste, Positionsdialog und Umrechnungsvorschau.

## Constitution Check

| Grundsatz | Erfüllt durch |
|-----------|---------------|
| Prüfung auf dem Server | Einzelwerte werden in `MandatePositions` abgewiesen (Anlegen, Ändern, Foto), nicht nur im Dialog ausgeblendet |
| Datenschutz, Verschlüsselung | Unverändert; keine neuen Felder |
| Nachvollziehbarkeit | Unverändert; Umhängen einer Position steht wie bisher im Änderungsprotokoll (`positions.<id>.insuredSum`) |
| Abwärtskompatibilität | Gespeicherte Positionen unter Einzelwerten bleiben lesbar und berechnen die Summe weiter (FR-006) |

## Entscheidungen

- **Einzelwert = Betrag ohne Positionen** (Jochen 2026-12-16), auch für 7.
- **Ändern einer älteren Position unter einem Einzelwert** ist nur als Umhängen auf eine andere
  Summe möglich: jede Änderung mit `insuredSum` eines Einzelwerts wird abgewiesen. Löschen geht
  immer. Ein neues Foto wird abgewiesen, Entfernen eines Fotos geht.
- **Fehlercode** `SINGLE_VALUE` am Feld `insuredSum` (422), wie die übrigen Feldfehler.
- **Zwischensumme von Gruppe 2** nur in der Oberfläche, in Cent mit `BigInt` (wie 008); leere
  Felder zählen als 0, unlesbare Eingaben ergeben im Formular „noch nicht berechenbar“.
- **Positionsliste**: Gruppe 2 bekommt keine eigene Überschrift-Ebene, sondern eine Zeile mit der
  Zwischensumme vor der ersten Untergruppe mit Positionen; so bleiben die Überschriften h3/h4.

## Project Structure

```text
backend/src/main/java/de/vera/next/mandate/internal/
  MandateContent.java      InsuredSums.SINGLE_VALUES
  MandatePositions.java    requireNoSingleValue (add, update, setPhoto)
  MandatePhotos.java       Prüfung vor dem Upload
frontend/src/features/mandates/
  sumGroups.ts (neu), mandateFormValues.ts („Erntewerte“), MandateDetailPage.tsx,
  MandateForm.tsx, PositionsSection.tsx, PositionForm.tsx, VatConversionPreview.tsx,
  positionsApi.ts (Meldung SINGLE_VALUE)
specs/001-mandatsverwaltung/contracts/openapi.yaml   1.15.0
```
