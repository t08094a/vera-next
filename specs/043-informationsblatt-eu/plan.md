# Implementation Plan: Informationsblatt im EU-Layout

**Branch**: `b-/project-thread-rske2y` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/043-informationsblatt-eu/spec.md`

## Summary

Das Modul `annex` erhält eine zweite Art von Inhalt: Eine Fassung des Produktinformationsblatts besteht aus 14 geprüften Feldern statt
aus einem Text (research R2). `SheetDocument` setzt sie im Layout der VO (EU) 2017/1469 (R3 bis R6). `organisation` verwaltet die
Zulassungsnummer und gibt sie über einen Port heraus (R8). Ausgabe, Profile und Nachweis der Fassung bleiben wie in 041.

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen; OpenPDF und JSVG sind vorhanden. Umrisse der Zeichen als Dateien aus `@mdi/svg` (Apache-2.0)

**Storage**: Feld `sheet` in `annex_texts`, Dokument `licence` in `organisation` ([data-model.md](data-model.md)); keine neuen Rechte der
Datenbankrolle

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V6 (erneute Anmeldung), V8 (Rechte)
und V16 (Ereignisse)

**Testing**:

- **JUnit**: Prüfregeln, Auszeichnung, Blatt (Reihenfolge, Spalten, Farben, Zeichen, Schriftgröße, Seiten, keine aktiven Inhalte);
  Integration für Veröffentlichen, Ausgabe und Zulassungsnummer; Rechtematrix
- **Vitest**: Formular, Fassungen, Abschnitt der Organisation
- **Playwright**: `us63-informationsblatt` mit `e2e.140` und `e2eadmin.32`; axe, 320 Bildpunkte

**Target Platform**: wie 041

**Project Type**: Webanwendung: Module `annex`, `organisation`; `features/admin`

**Performance Goals**: SC-004: größtes Blatt in 2 s

**Constraints**: `mandate` bleibt unberührt. OpenAPI 1.44.0, ADR 0038

**Scale/Scope**: 2 Endpunkte neu, 3 Schemata geändert, 1 Formular, 1 Abschnitt, 11 Zeichen

Keine offenen NEEDS CLARIFICATION. Drei Antworten sind vorläufig (spec.md, Clarifications).

## Threat Model

Geschützte Werte sind der unveränderte Wortlaut der Fassungen, die Richtigkeit der Zulassungsnummer und die Verfügbarkeit des Servers.
Vertrauensgrenzen sind Browser zu Server und Anwendung zu Datenbank. Das Blatt enthält keine Mandatsdaten.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-S1 | Unbefugte ändern Blatt oder Zulassungsnummer | `/api/admin/**` nur Administratoren mit beiden Faktoren, Rolle im Dienst erneut geprüft | `AuthorizationMatrixIT`, `ProductSheetIT`, `LicenceNumberIT` |
| T-S2 | Übernommenes Administratorkonto verbreitet falsche Angaben | erneute Anmeldung, Ereignis mit Person, alte Fassungen bleiben, Verlauf der Nummer | `ProductSheetIT`, `LicenceNumberIT`; Restrisiko wie 041 |
| T-S3 | Eingabe bringt aktive Inhalte, Links oder unlesbare Zeichen ins PDF | abschließende Auszeichnung, druckbare Zeichen, Positivliste der Nummer | `ProductSheetValidationTest`, `SheetDocumentTest`, `LicenceNumberIT` |
| T-S4 | Riesige oder verschachtelte Eingaben überlasten den Satz | Grenzen je Feld und zusammen, 64 KB je Anfrage, höchstens drei Seiten, Satz erst nach Rolle und Anmeldung | `ProductSheetValidationTest`, `ProductSheetIT` |
| T-S5 | SVG der Zeichen oder des Logos lädt fremde Inhalte | Zeichen sind Dateien des Programms, Logo ist geprüft (022), JSVG mit `DENY_EXTERNAL` | `SheetDocumentTest` |
| T-S6 | Textfassung und Blatt werden vermischt oder alte Fassungen verändert | genau eines von beiden, Prüfung nach Art, nur Einfügen | `ProductSheetIT`, `DatabaseRoleIT` |
| T-S7 | Texte oder Nummer in Logs und Ereignissen | Ereignis nennt nur Art und Nummer der Fassung bzw. Art der Änderung, `toString` ohne Inhalt | `ProductSheetIT`, `LicenceNumberIT` |

**Restrisiko**: wie 041, ein Administrator kann einen falschen Text veröffentlichen. Kein eigener Eintrag im Risikoregister.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-S1 bis T-S7 | ✅ | ✅ |
| II Eingabeprüfung | 14 Felder mit Positivliste und Grenzen; Ablehnen statt Ändern | ✅ | ✅ |
| III Modulith | Port `InsurerLicence` in der erlaubten Richtung `annex` → `organisation` | ✅ | ✅ |
| IV Lesbarkeit | Felder, Prüfung, Auszeichnung, Satz und Zeichen getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0038, README von zwei Modulen, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, keine Sammlung, kein Umschalter zwischen Text und Blatt | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/043-informationsblatt-eu/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── annex/internal/                  # AnnexBody (Text oder Blatt), ProductSheetValidation; AnnexText, AnnexTextStore, AnnexTexts, AnnexService, AnnexSamples
├── annex/internal/document/         # SheetField, ProductSheet, SheetSign, SheetContent, SheetDocument, SvgForms; AnnexMarkup
├── annex/internal/web/AdminAnnexController.java
├── organisation/InsurerLicence.java
└── organisation/internal/           # LicenceNumberService, web/LicenceNumberController
backend/src/main/resources/annex/icons/
frontend/src/features/admin/         # ProductSheetForm, productSheet, AnnexFormFrame, LicenceSection; AnnexesPage, AnnexTextForm, OrganisationPage
frontend/e2e/us63-informationsblatt.spec.ts
docs/adr/0038-informationsblatt-im-eu-layout.md, docs/release-notes.md, docs/operations/security-inventory.md, docs/data-retention.md
```

**Structure Decision**: Layout und Prüfung des Blattes gehören zu `annex`, die Zulassungsnummer als Angabe der Organisation zu
`organisation`.

## Complexity Tracking

Keine Abweichungen.
