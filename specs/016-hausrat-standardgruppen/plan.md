# Implementation Plan: Standardgruppen im Häuslichen Inventar, eigene Räume und Gebäude

**Branch**: `016-hausrat-standardgruppen` (noch nicht angelegt; Arbeit bisher auf `main`) |
**Date**: 2026-12-18 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/016-hausrat-standardgruppen/spec.md`

## Summary

Unter „4. Häusliches Inventar“ bekommt jedes Mandat **Gebäude** als Ebene über den Räumen aus
015. Jedes Gebäude hat zwei **Standardgruppen** aus dem Altsystem, „Sonstiges häusliches
Inventar“ und „Nicht Hauseigent. o. häusliches Inventar“, gespeichert als Gruppen mit zwei
neuen, nur vom Server angelegten Arten. Alles liegt wie Positionen und Gruppen im
verschlüsselten `MandateContent`. Bestehende Mandate werden nicht migriert: Der Konstruktor von
`MandateContent` ergänzt beim Lesen das erste Gebäude „Wohnhaus“ mit fester ID und
Standardgruppen mit aus Gebäude-ID und Art abgeleiteten IDs, hängt Räume aus
015 daran und setzt Positionen ohne Raum in „Sonstiges häusliches Inventar“. Vier neue
Endpunkte legen Gebäude an (immer am Ende), ändern und löschen sie und setzen die Reihenfolge
von Gebäuden und Räumen; Räume bekommen `buildingId`. Die Reihenfolge ist die Reihenfolge der
Listen, „Wohnhaus“ zuerst, neue Gebäude und Räume ans Ende; die Vertrauensperson ändert sie per
Drag & Drop (Räume auch in ein anderes Gebäude) oder mit „Nach oben“/„Nach unten“. Die
Oberfläche zeigt bei einem Gebäude keine Gebäudeebene, bei mehreren je Gebäude einen Abschnitt
mit Zwischensumme; die Standardgruppen stehen immer nach den Räumen. Im Druck fehlen leere Räume, Standardgruppen und Gebäude. Details:
[research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript
5.9 (`strict`), Node 26

**Primary Dependencies**: Backend unverändert; Frontend neu `@atlaskit/pragmatic-drag-and-drop`
und `@atlaskit/pragmatic-drag-and-drop-hitbox` für Drag & Drop (Begründung research R13)

**Storage**: `MandateContent` (verschlüsselt) um `buildings` erweitert, `PositionGroup` um
`buildingId`; fehlende Teile ergänzt der Konstruktor (research R3), keine Migration

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V2 (Eingabeprüfung), V8 (Autorisierung,
Objektzugriff), V14 (Datenschutz: Gebäudebezeichnungen sind Mandatsinhalt), V15
(Nebenläufigkeit), V16 (Protokoll) – [asvs-level2.md](asvs-level2.md)

**Testing**: JUnit `MandateContentNormalizationTest`, `BuildingTest`, `BuildingValidatorTest`,
`PositionGroupTest`, `PositionGroupValidatorTest` (ergänzt), `MandateBuildingsIT`,
`MandateHouseholdOrderIT`,
`MandatePositionGroupsIT` (ergänzt), `MandatePositionsIT` (ergänzt), `MandateExportIT`
(ergänzt), `RetentionFieldsTest` (ergänzt), `AuthorizationMatrixIT`, `MandateModuleTest`,
`ModuleStructureTest`; Vitest
`positionGroups.test.ts`, `buildings.test.ts`, `householdOrder.test.ts`,
`useHouseholdDrag.test.tsx`, `PositionGroups.test.tsx`,
`PositionsSection.test.tsx`, `PositionForm.test.tsx` (neu), `BuildingForm.test.tsx`; Playwright
`us35-gebaeude-standardgruppen.spec.ts` (neu), `us34-raeume-staelle.spec.ts` (angepasst)

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `mandate`, `export`

**Performance Goals**: unverändert (Gliederung im Browser, ≤ 200 Positionen, ≤ 50 Gruppen
+ 40 Standardgruppen, ≤ 20 Gebäude)

**Constraints**: Gebäude und Standardgruppen nur unter `householdContents`; Summen unverändert
(SC-002); keine Scheineinträge im Änderungsprotokoll durch die Normalisierung; Druckregel nur
unter Summe 4; CSP unverändert (`print.css` als Datei)

**Scale/Scope**: 1 neues Teilobjekt (`Building`), 2 neue Gruppenarten, 4 neue Endpunkte,
4 geänderte Schemas, OpenAPI 1.19.0, Exportformat ergänzt (Version 1 bleibt)

Keine offenen NEEDS CLARIFICATION: alle Fragen der Spec sind am 2026-12-18 geklärt, die
technischen Entscheidungen stehen in research.md (R1–R13).

## Threat Model

**Schützenswert**: Vertraulichkeit der Mandatsdaten (Gebäudebezeichnungen können Namen von
Personen enthalten, z. B. „Altenteil Oma“); Vollständigkeit der Positionen und von Summe 4,
gerade bei der Einführung für bestehende Mandate.

**Vertrauensgrenzen**: Browser ↔ Server (wie bisher). Gespeicherter Inhalt vor 016 ist
vertrauenswürdig, aber unvollständig (fehlende Felder).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-B1 | Zugriff auf Gebäude fremder Mandate | gleiche Prüfung wie Gruppen (`changeContent`: Eigentümer, Status, Version); Gebäude-IDs nur im eigenen Inhalt aufgelöst | `MandateBuildingsIT`, `AuthorizationMatrixIT` |
| T-B2 | Ungewolltes Löschen vieler Positionen mit einem Gebäude | Bestätigung mit Anzahl Räume und Positionen; eine Änderung mit Version; Fotos erst nach erfolgreicher Änderung gelöscht (wie 015) | `MandateBuildingsIT`, `BuildingForm.test.tsx` |
| T-B3 | Mandat ohne Gebäude oder ohne Standardgruppen (Ausfall der Zuordnung) | letztes Gebäude nicht löschbar (`LAST_BUILDING`); Standardgruppen nicht änderbar/löschbar (`STANDARD_GROUP`); Konstruktor stellt Invarianten her | `MandateBuildingsIT`, `MandateContentNormalizationTest` |
| T-B4 | Positionen oder Summe 4 gehen bei der Einführung verloren | Normalisierung entfernt nichts, ordnet nur zu; Test über gespeicherte Inhalte aus 010 und 015 | `MandateContentNormalizationTest`, `MandatePositionsIT` |
| T-B5 | Raum in fremdes oder unbekanntes Gebäude, Standardart über die API, Umordnen mit fremden oder fehlenden IDs | `buildingId` gegen eigene Gebäude geprüft; Standardarten in der Eingabe abgelehnt; neue Reihenfolge nur als vollständige Liste der eigenen Gebäude (`NOT_A_PERMUTATION`) | `PositionGroupValidatorTest`, `MandatePositionGroupsIT` |
| T-B6 | Missbrauch durch viele/lange Gebäude | höchstens 20 Gebäude, Bezeichnung 1–100 Zeichen, Textregeln wie Titel | `BuildingValidatorTest` |
| T-B7 | XSS über Gebäudebezeichnung | Textprüfung wie Titel, React-Escaping, auch in `optgroup`-Beschriftung | `BuildingValidatorTest`, `PositionForm.test.tsx` |
| T-B8 | Klartext außerhalb der Verschlüsselung, Werte in Logs | Gebäude nur im verschlüsselten Inhalt; `toString()` ohne Werte; Änderungsprotokoll wie Gruppen | `BuildingTest`, `MandateBuildingsIT` |
| T-B9 | Verfälschtes Änderungsprotokoll durch die Normalisierung | alter und neuer Inhalt gleich normalisiert, feste IDs; Test: Änderung an altem Inhalt erzeugt nur die eigentliche Änderung | `MandateContentNormalizationTest` |

| T-B10 | Schwachstelle oder Manipulation in der neuen Drag-&-Drop-Bibliothek | Version fest in `package-lock.json`, Abhängigkeitsprüfung in CI (hoch/kritisch blockiert), Lizenz und Unterabhängigkeiten bei der Installation geprüft; keine Stilinjektion, CSP unverändert | CI-Abhängigkeitsprüfung, T028 |

Restrisiko: keines über 015 hinaus.

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; Gebäude im verschlüsselten Inhalt; gleiche Berechtigung wie Gruppen; Löschen nur mit Bestätigung; CSP unverändert (Drag-&-Drop-Bibliothek ohne Stilinjektion) | ✅ | ✅ |
| II Eingabeprüfung | Schema mit `additionalProperties: false`, Positivliste der Arten, Textregeln, Grenzen, `buildingId` und `groupId` am Server gegen den eigenen Inhalt geprüft; Negativ- und Grenztests | ✅ | ✅ |
| III Modulith | nur Modul `mandate`; `export` über die bestehende Schnittstelle (`ExportGroups`), keine neuen Modulabhängigkeiten | ✅ | ✅ |
| IV Lesbarkeit | Standardarten als Werte von `GroupKind` mit `isStandard()`; Invarianten an einer Stelle (Konstruktor), benannte Konstanten für feste IDs und Grenzen | ✅ | ✅ |
| V Dokumentation | Javadoc/TSDoc, `contracts/`, `export-format.md`, Modul-README `mandate`, ADR 0017 (Gebäude, Standardgruppen, Normalisierung beim Lesen), `release-notes.md` | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test, zuerst die Normalisierung alter Inhalte | ✅ | ✅ |
| VII Testschichten | Unit (Normalisierung, Validator), Integration (Endpunkte, Export, Aufbewahrung), Sicherheit (Autorisierungsmatrix), Komponenten, E2E je Story | ✅ | ✅ |
| VIII Einfachheit | keine Migration, keine neue Sammlung, keine allgemeine Baumstruktur (nur Summe 4, zwei Ebenen), Reihenfolge als Liste statt Zahlenfeld, Drag & Drop mit kleiner Bibliothek ohne Stilinjektion statt eigenem Code (Abhängigkeit begründet in research R13), Druck nur per CSS | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/016-hausrat-standardgruppen/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/api.md        # Delta zu openapi.yaml 1.19.0 und zum Exportformat
├── contracts/ui.md         # Gebäude, Standardgruppen, Formulare, Druck
├── asvs-level2.md
├── security-review.md      # bei der Umsetzung
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/mandate/internal/
├── Building.java, BuildingDraft.java                  # neu
├── GroupKind.java                                     # + HOUSEHOLD_MISC, HOUSEHOLD_NON_OWNER, isStandard()
├── PositionGroup.java, GroupDraft.java                # + buildingId
├── MandateContent.java                                # + buildings, withBuildings, withHouseholdOrder, Normalisierung (R3, R13)
├── MandateBuildings.java                              # neu: anlegen (am Ende), ändern, löschen (R4)
├── MandateHouseholdOrder.java                         # neu: Reihenfolge von Gebäuden und Räumen (R13)
├── MandatePositionGroups.java                         # Standardgruppen gesperrt, Eindeutigkeit je Gebäude, Grenze ohne Standardgruppen
├── MandatePositions.java                              # groupId unter 4 setzen (R6)
├── validation/PositionValidator.java                  # validateBuilding, buildingId-Regeln
├── MandateRetentionService.java, RetentionFields.java # buildings, buildingId (R10)
└── web/BuildingController.java, BuildingInput.java, BuildingResponse.java,
    HouseholdOrderController.java, HouseholdOrderInput.java,
    PositionGroupInput.java, PositionGroupResponse.java, MandateResponse.java
backend/src/main/java/de/vera/next/export/internal/ExportGroups.java  # gebaeude (R9)
backend/src/main/java/de/vera/next/mandate/README.md
frontend/src/features/mandates/
├── positionGroups.ts (+ .test.ts)                     # Gliederung nach Gebäuden, Standardgruppen, kein „ohne Raum“ unter 4
├── buildings.ts (+ .test.ts)                          # neu: API und Texte der Gebäude
├── BuildingForm.tsx (+ .test.tsx)                     # neu: Dialog anlegen/ändern
├── householdOrder.ts (+ .test.ts)                     # neu: aus einem Ablegen die neue Gliederung (reine Funktion, R13)
├── useHouseholdDrag.ts (+ .test.tsx)                  # neu: Anbindung von Pragmatic Drag and Drop an React (R13)
└── PositionsSection.tsx, PositionGroupForm.tsx, PositionForm.tsx (+ tests)
frontend/src/print.css                                 # leere Teile unter 4 im Druck ausblenden (R8)
frontend/package.json, package-lock.json              # @atlaskit/pragmatic-drag-and-drop(-hitbox) (R13)
specs/001-mandatsverwaltung/contracts/openapi.yaml     # 1.19.0
specs/005-export-finanzbehoerde/contracts/export-format.md  # gebaeude, neue Arten
frontend/e2e/us35-gebaeude-standardgruppen.spec.ts     # neu (Konto e2e.89)
frontend/e2e/us34-raeume-staelle.spec.ts               # „Sonstiges häusliches Inventar“ statt „ohne Raum“
.github/workflows/ci.yml                               # E2E-Konten bis 89
docs/adr/0017-gebaeude-und-standardgruppen.md          # neu
docs/release-notes.md
```

**Structure Decision**: bestehende Webanwendung; Gebäude im Modul `mandate` nach dem Muster der
Gruppen (015), eigener Dienst `MandateBuildings` über `MandateService.changeContent`.

## Umsetzungsreihenfolge und Risiken

1. `Building`, neue `GroupKind`-Werte, `PositionGroup.buildingId`, `MandateContent.buildings`
   mit Normalisierung; Tests mit gespeicherten Inhalten aus 010 und 015 zuerst (US1, SC-002).
2. Positionen unter 4: `groupId` setzen, „ohne Raum“ entfällt (US1, FR-004).
3. Gruppen-Dienst: Standardgruppen sperren, Eindeutigkeit je Gebäude, `buildingId` prüfen,
   Grenze ohne Standardgruppen (US2).
4. Oberfläche US1/US2: Standardgruppen in Liste und Positionsformular, Druckregel.
5. Reihenfolge im Hausrat (Endpunkt, Ziehen, „Nach oben“/„Nach unten“) für Räume (US2).
6. Gebäude-Dienst und Endpunkte (US3).
7. Oberfläche US3: Gebäudedialog, Gliederung nach Gebäuden, Gebäude und Räume über Gebäude
   hinweg ziehen, Raum verschieben, Löschen.
8. Export, Aufbewahrung, Änderungsprotokoll, Modul-README, ADR.
9. E2E (neu und us34 angepasst), Release Notes, Sicherheitsprüfung, Abgleich mit dem
   Altsystem auf „buero“ (SC-004).

Risiken:

- Die Normalisierung im Konstruktor greift bei jedem Lesen. Wird sie fehlerhaft, betrifft das
  alle Mandate. Deshalb zuerst Tests mit gespeicherten Inhalten jeder Stufe (vor 010, 010, 015)
  und ein Test, dass Normalisieren eines normalisierten Inhalts nichts ändert.
- `us34-raeume-staelle.spec.ts` und Komponententests von 015 prüfen „ohne Raum“ und müssen
  angepasst werden; das ist eine gewollte Verhaltensänderung (FR-004).
- Der Export enthält jetzt bei jedem Mandat `gruppen` und `gebaeude`. Empfänger, die
  `gruppen` als „Mandat hat Gruppen“ gelesen haben, sehen mehr Einträge; Hinweis in den
  Release Notes und in `export-format.md`.

## Complexity Tracking

Keine Abweichungen.
