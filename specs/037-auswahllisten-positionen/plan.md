# Implementation Plan: Auswahllisten für Versicherungspositionen

**Branch**: `b-/project-thread-0wwahs` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#89](https://github.com/t08094a/vera-next/issues/89)

**Input**: Feature specification from `/specs/037-auswahllisten-positionen/spec.md`

## Summary

Ein neues Modul `catalog` führt den Katalog der Vorlagen mit Pflege, Verlauf und Übernahme der Liste des Altsystems.
`mandate` kennt es nicht: Es veröffentlicht die Regeln für Vorlagen (`TemplateRules`) und einen Port (`PositionTemplates`),
den `catalog` erfüllt (research R1). Positionen speichern die ID ihrer Vorlage im verschlüsselten Inhalt (R4). Das Formular
lädt den Katalog einmal beim Öffnen und sucht im Browser (R5). Neue Verwaltungsseite `/verwaltung/positionsvorlagen`.

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot, Spring Modulith), TypeScript (`strict`), Node 26

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: MongoDB; neue Sammlungen `position_templates` und `position_template_history`, dafür neue Rechte der Rolle
`veraApp`; neues Feld `templateId` je Position im verschlüsselten Inhalt, ohne Migration ([data-model.md](data-model.md))

**Security Standard**: OWASP ASVS 5.0 Stufe 2, berührt V1 (Kodierung der Titel), V2 (Eingabeprüfung, Mengengrenze),
V8 (Autorisierung der neuen Endpunkte), V14 (Titel sind keine Mandatsdaten), V15 (Nebenläufigkeit: Version), V16 (Protokoll)

**Testing**: JUnit (Unit, Modul, Integration mit Testcontainers), Vitest, Playwright

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; Module `catalog` (neu) und `mandate`, Frontend `features/mandates` und `features/admin`

**Performance Goals**: SC-004: Treffer innerhalb einer Sekunde bei 2.000 Vorlagen; die Suche läuft ohne Abruf im Browser

**Constraints**: Dokumente, Einstellungen und Vorschau bleiben unberührt (parallel #71, #67). `draftFields.ts`,
`draft-fields.json` und `LegacyMandateMapper` ändert dieses Feature erst nach dem Merge von PR 175 (#163).

**Scale/Scope**: höchstens 2.000 Vorlagen; 8 neue Endpunkte, 1 neue Verwaltungsseite, OpenAPI 1.38.0, ADR 0034

Keine offenen NEEDS CLARIFICATION; zwei vorläufige Annahmen stehen in der Spec unter Clarifications.

## Threat Model

**Schützenswert**: Einheitlichkeit und Richtigkeit des Katalogs (wirkt auf neue Positionen aller Vertrauenspersonen),
Mandatsinhalte einschließlich der Herkunft einer Position, Namen der Administratoren im Verlauf.

**Vertrauensgrenzen**: Browser ↔ Server; Vertrauensperson ↔ Administrator; Katalog (alle lesen) ↔ Mandat (nur die eigene
Vertrauensperson).

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-V1 | Vertrauensperson oder Fremder ändert den Katalog | Pflege nur unter `/api/admin/**` (Administrator, beide Faktoren), Rolle im Dienst erneut geprüft | `AuthorizationMatrixIT`, `TemplateAdministrationIT` |
| T-V2 | Skript oder Steuerzeichen im Titel wirken bei allen Vertrauenspersonen | Zeichenliste und Länge wie bei Positionen, React kodiert die Ausgabe, kein HTML | `PositionTemplateRulesTest`, `PositionTemplatePicker.test.tsx` |
| T-V3 | Vorlage hebt Regeln für Positionen aus | Vorlage füllt nur das Formular; der Server prüft jede Position wie bisher | `PositionTemplateIT` |
| T-V4 | Erfundene Vorlagen-ID oder nachträglich geänderte Herkunft | beim Anlegen nur vorhandene ID, beim Ändern bleibt die gespeicherte | `PositionTemplateIT` |
| T-V5 | Übernommene Administratorsitzung verfälscht den Katalog, weil keine erneute Anmeldung verlangt wird | Verlauf mit altem und neuem Wert, Sicherheitsereignis, 500 Änderungen je Tag, Zurückziehen statt Löschen; bestehende Positionen ändern sich nie | `TemplateAdministrationIT` |
| T-V6 | Name eines Mitglieds landet im Katalog und ist für alle sichtbar | Hinweis auf der Seite; Titel änderbar; Verlauf endet nach 731 Tagen | `PositionTemplatesPage.test.tsx` |
| T-V7 | Titel oder Vorlagen-ID eines Mandats in Logs, Adressen oder Browser-Speicher | Fehler nennen Feld und Code; Ereignis nur mit Aktion und Anzahl; Suche läuft im Browser; Katalog nur im Arbeitsspeicher der Seite | `MarkerValueLeakIT`, `TemplateAdministrationIT` |
| T-V8 | Zwei Administratoren überschreiben sich oder legen Doppel an | Version je Vorlage, eindeutiger Index über Summe, Gruppe und Titel | `TemplateAdministrationIT` |

**Restrisiko**: Wer eine angemeldete Administratorsitzung übernimmt, kann Vorlagen ohne erneute Anmeldung ändern. Der Schaden
bleibt auf Vorschläge für neue Positionen begrenzt und ist über den Verlauf umkehrbar (R6).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1.*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Bedrohungsmodell T-V1 bis T-V8, geringste Rechte der Datenbankrolle (kein Löschen) | ✅ | ✅ |
| II Eingabeprüfung | eine Prüfung für Vorlagen mit den Regeln der Positionen, abgewiesen statt korrigiert | ✅ | ✅ |
| III Modulith | neues Modul mit eigenen Daten; Richtung `catalog` → `mandate`, Rückweg nur über den Port (ADR 0034) | ✅ | ✅ |
| IV Lesbarkeit | kleine Klassen je Aufgabe: Ablage, Pflege, Verlauf, Verzeichnis | ✅ | ✅ |
| V Dokumentation | README `catalog`, `mandate`, `audit`, `shared`; ADR 0034; OpenAPI 1.38.0; Betrieb und Aufbewahrung; Release-Hinweis | ✅ | ✅ |
| VI Test-First | je Schritt zuerst der fehlschlagende Test | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Integration, Komponente, E2E us57 | ✅ | ✅ |
| VIII Einfachheit | keine Kategorien, keine Beträge, keine Suche am Server, kein eigener Dateiupload | ✅ | ✅ |

Die Schutzgrenzen 2.000 Vorlagen, 200 Zeichen und 500 Änderungen je Tag sind technisch und bleiben fest.

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

### Documentation (this feature)

```text
specs/037-auswahllisten-positionen/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md
```

### Source Code (repository root)

```text
backend/src/main/java/de/vera/next/catalog/          # neu
├── package-info.java, README.md
└── internal/
    ├── StoredTemplate.java, TemplateStore.java, TemplateIndexes.java     # Ablage
    ├── TemplateAdministration.java, TemplateHistory.java                 # Pflege und Verlauf
    ├── TemplateDirectory.java                                            # erfüllt PositionTemplates
    └── web/TemplateController.java, web/AdminTemplateController.java, web/TemplateRequests.java, web/TemplateViews.java
backend/src/main/java/de/vera/next/mandate/
├── TemplateProperties.java, TemplateRules.java, LegacyTemplate.java, PositionTemplates.java   # veröffentlicht
└── internal/PositionTemplateRules.java, Position.java, PositionDraft.java, MandatePositions.java,
    RetentionFields.java, VersionChanges.java, MandateExportService.java, legacy/LegacyArticleMapping.java,
    legacy/LegacyMandateMapper.java, validation/PositionValidator.java, web/PositionInput.java, web/PositionResponse.java
backend/src/main/java/de/vera/next/audit/SecurityEventType.java, shared/UsageKind.java, web/internal/
frontend/src/features/mandates/PositionTemplatePicker.tsx, positionTemplates.ts, PositionForm.tsx, PositionsSection.tsx
frontend/src/features/admin/PositionTemplatesPage.tsx, positionTemplatesApi.ts, AdminNav.tsx
frontend/src/app/Router.tsx, frontend/e2e/us57-auswahllisten.spec.ts
deploy/mongodb/app-role.js, docs/adr/0034-katalog-der-positionsvorlagen.md, docs/operations/
specs/001-mandatsverwaltung/contracts/openapi.yaml, contracts/modules.md
```

**Structure Decision**: bestehende Webanwendung, ein neues Modul (R1).

## Umsetzungsreihenfolge und Risiken

1. Regeln und Liste des Altsystems in `mandate`, Modul `catalog` mit Pflege und Verlauf (US2, US3).
2. Herkunft an der Position mit Aufbewahrung und Export, danach Auswahl im Formular (US1).
3. Verwaltungsseite, OpenAPI, E2E, Doku.
4. Nach PR 175: Entwurf und Übernahme alter Mandate (US4).

Risiken: Viele Tests bauen `Position` und `PositionInput`; neue Felder kommen ans Ende, alte Konstruktoren bleiben.
`openapi.yaml`, `app-role.js` und die Verwaltungsnavigation ändern auch #71 und #67; wer später merged, gleicht ab.

## Complexity Tracking

| Abweichung | Warum nötig | Verworfene einfachere Lösung |
|------------|-------------|------------------------------|
| Eigenes Modul für einen Katalog | Der Katalog hat eigene Daten, eigene Rollen und einen eigenen Verlauf und wächst mit #90 | Ablage in `mandate`: mischt ungeschützte Vereinsdaten mit verschlüsselten Mandaten und vergrößert das größte Modul (R1) |
