# Implementation Plan: Versicherungsschein als DIN-A4-Dokument

**Branch**: `021-versicherungsschein-dokument` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md) |
**Issue**: [#70](https://github.com/t08094a/vera-next/issues/70)

**Input**: Feature specification from `/specs/021-versicherungsschein-dokument/spec.md`

## Summary

Beim Abschluss einer Version erzeugt das Backend ein PDF (DIN A4 hoch): Seite 1
Versicherungsschein, ab Seite 2 Inhalt. Es entsteht mit OpenPDF (research R1, R2) und wird
verschlüsselt, unveränderlich und an Mandat und Nummer gebunden in `mandate_version_documents`
gespeichert (R3). Jeder Abruf liefert diese Datei; spätere Layoutänderungen betreffen nur neue
Versionen. Das PDF bleibt bei der Kürzung (X+4) erhalten und wird mit dem Mandat gelöscht (R4).

Administratoren pflegen Briefkopf und feste Texte unter „Organisation“ (R5) und die Grenze
„Schlepper über …“ unter „Prüfgrenzen“; Positionen erhalten die Maschinenart „Mähdrescher“ (R6).
Die Vertrauensperson lädt das Dokument in der Versionsleiste, der Versionsliste und auf der Seite
einer Version (R8). Details: [research.md](research.md).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: neu OpenPDF 3.0.x (`com.github.librepdf:openpdf`, LGPL 2.1/MPL 2.0) mit
Prüfsummen in der Dependency-Verification; PDFBox bleibt für 014

**Storage**: neue Sammlung `mandate_version_documents` (PDF verschlüsselt, gebunden an Mandat und
Nummer; Rollen wie `mandate_versions`); `organisation/letterhead`; `sum_limits.tractorValueLimit`

**Security Standard**: OWASP ASVS 5.0 Stufe 2; berührt V8 (nur zuständige Vertrauensperson), V12
(Dateiausgabe: fester Dateiname, `Content-Type`, `no-store`), V16 (Lesezugriff), Eingabeprüfung
des Briefkopfs (V2)

**Testing**: JUnit `DocumentFiguresTest` („darunter“), `InsuranceDocumentTest` (Inhalt per
Textauszug mit PDFBox, A4, Seite 1 genau eine Seite auch mit 2.000 Zeichen Bemerkung, interne
Bemerkung nie, Rundung, Umbruch mit 200 Positionen); `VersionDocumentIT` (Erzeugung beim
Abschluss, Abruf, Rechte, Lesezugriff, gleiche Datei nach Änderungen an Briefkopf und Stammdaten,
Löschung mit dem Mandat, Kürzung lässt das PDF);
`LetterheadIT`, `SumLimitsIT`, `AuthorizationMatrixIT`, `DatabaseRoleIT` unverändert gültig;
Vitest (Versionsleiste, Versionsliste, Organisation, Prüfgrenzen, Positionsformular); Playwright
`us40-versicherungsschein-dokument.spec.ts` (Konto `e2e.94`)

**Target Platform**: wie 001; Ausgabe für Druck auf DIN A4

**Project Type**: Webanwendung; Module `mandate` (Dokument), `organisation` (Briefkopf, Grenze),
Frontend `features/mandates`, `features/admin`

**Performance Goals**: Abschluss mit Erzeugung bei 200 Positionen höchstens 5 Sekunden, Abruf
höchstens 1 Sekunde (SC-001)

**Constraints**: gespeichertes PDF unveränderlich; Seite 1 genau eine Seite auch mit 2.000 Zeichen
Bemerkung; keine interne Bemerkung; keine Werte fest im Code (Texte, Grenze in den Einstellungen)

**Scale/Scope**: 3 neue Endpunkte, OpenAPI 1.23.0, 1 neue Maschinenart, 1 neues
Organisationsdokument, 1 neue Sammlung, 1 neue Abhängigkeit

Keine offenen NEEDS CLARIFICATION: Spec am 2026-12-22 geklärt (acht Antworten von Jochen; beim
Planen korrigiert: Konten haben keinen Anzeigenamen, bis #74 steht die Benutzerkennung).

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-D1 | Dokument eines fremden Mandats abrufen | Abruf über `MandateVersions.get` mit Besitzprüfung, 404 | `VersionDocumentIT`, `AuthorizationMatrixIT` |
| T-D2 | Interne Bemerkung oder Daten außerhalb der Version im Dokument | Dokument nur aus Schnappschuss und `print`; interne Bemerkung wird nie gelesen | `InsuranceDocumentTest` |
| T-D3 | PDF im Browser- oder Proxy-Cache | `Cache-Control: no-store`, Anhang mit festem Dateinamen ohne Namen des Mitglieds | `VersionDocumentIT` |
| T-D4 | Manipulierter Briefkopf (Skript, Steuerzeichen) | Längen- und Zeichenprüfung, PDF-Text ohne aktive Inhalte (keine Links, kein JavaScript) | `LetterheadIT`, `PdfTextTest` |
| T-D5 | Viele Abrufe belasten den Server | Lesegrenze `MANDATE_READ`; Erzeugung begrenzt durch höchstens 200 Positionen | `VersionDocumentIT` |
| T-D6 | Gespeichertes PDF nachträglich geändert oder vertauscht | verschlüsselt und gebunden an Mandat und Nummer, Prüfsumme vor Auslieferung; Rolle ohne `update` | `VersionDocumentIT`, `DatabaseRoleIT` |
| T-D7 | Neue Abhängigkeit mit Schwachstellen | nur Modul `openpdf`; Dependency-Verification, OSV-Scan, Dependabot (#66) | CI |
| T-D8 | PDF mit Angaben ohne Aufbewahrungspflicht nach X+4 | Vertragsdokument bis X+11 (Jochen, FR-015); Löschung mit dem Mandat und nach Wiederherstellung | `ReduceIT`, `EraseIT` |
| T-D9 | Beschädigtes oder vertauschtes PDF ausgeliefert | Prüfsumme vor Auslieferung, sonst Fehler und `DOCUMENT_INTEGRITY_FAILED` | `VersionDocumentIT` |
| T-D10 | Abschluss ohne Dokument | Erzeugung im Abschluss; scheitert sie oder > 5 MB, wird der Abschluss abgelehnt | `VersionDocumentIT` |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | T-D1–T-D10; Ablage verschlüsselt und unveränderlich wie 020 | ✅ | ✅ |
| II Eingabeprüfung | Briefkopf und Grenze geprüft, Feldfehler; Zeichen außerhalb der Schrift ersetzt | ✅ | ✅ |
| III Modulith | Dokument im Modul `mandate`; `organisation` veröffentlicht `Letterhead`; `banking` liefert Bankname | ✅ | ✅ |
| IV Lesbarkeit | Inhalt (`InsuranceDocument`, `DocumentFigures`) getrennt von der Ausgabe (`PdfWriter`-Hilfen) | ✅ | ✅ |
| V Dokumentation | ADR 0021, OpenAPI 1.23.0, Release-Hinweise, Modul-README | ✅ | ✅ |
| VI Test-First | Satz-Baustein und Kennzahlen zuerst, dann Dokument, dann Endpunkt, dann UI | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E | ✅ | ✅ |
| VIII Einfachheit | eine Bibliothek statt eigenem Satz-Code; Ablage statt Nachbau alter Layouts; eine Zusammenstellung (Profile mit #71) | ✅ | ✅ |

**Ergebnis**: bestanden.

## Project Structure

```text
specs/021-versicherungsschein-dokument/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md

backend/src/main/java/de/vera/next/mandate/internal/
├── document/InsuranceDocument.java, DocumentFigures.java, PdfText.java  # Erzeugung (neu)
├── MandateVersionDocumentStore.java                       # Ablage (neu)
├── MandateVersions.java, ContentProtection.java, VersionBootstrap.java, KeyMaintenance.java
├── MandateRetentionService.java                            # Löschung mit dem Mandat
├── MachineType.java                                       # COMBINE_HARVESTER
└── web/VersionController.java                             # GET …/document
backend/src/main/java/de/vera/next/organisation/
├── Letterhead.java, LetterheadValues.java                 # veröffentlicht (neu)
└── internal/ (LetterheadService, Validation, Store, web)  # Pflege (neu), sum_limits erweitert
frontend/src/features/mandates/  VersionBar, VersionHistory, MandateVersionPage, PositionForm
frontend/src/features/admin/     OrganisationPage (Briefkopf), SumLimitsPage (Grenze)
frontend/e2e/us40-versicherungsschein-dokument.spec.ts
docs/adr/0021-versicherungsschein-als-pdf.md
```

## Umsetzungsreihenfolge und Risiken

1. OpenPDF mit Prüfsummen einbinden; Erzeugung mit Tests (Umbruch, Blöcke, Seiten, Metadaten).
2. Briefkopf und Grenze in `organisation`; Maschinenart „Mähdrescher“.
3. Dokument Seite 1 und Inhalt; Ablage beim Abschluss; Endpunkt; Löschung und Schlüsselpflege.
4. Frontend, E2E, Doku.

Risiken:

- **Layout gegen das Altsystem**: Abgleich nur durch den Product Owner mit dem Beispiel (SC-004);
  nach der Umsetzung ein Muster-PDF mit erfundenen Daten zur Abnahme.
- **Seite 1 bei Maximallängen**: feste Bereichshöhen und kleinere Schrift im Bemerkungsfeld; Test
  mit den längsten zulässigen Eingaben.
- **Erzeugung im Abschluss**: verlängert den Abschluss; Ziel höchstens 5 Sekunden bei 200
  Positionen (SC-001), sonst Erzeugung vor der Transaktion.

## Complexity Tracking

Keine Abweichungen.
