# Implementation Plan: Anlagen zum Antrag

**Branch**: `b-/project-thread-xw0otg` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#72](https://github.com/t08094a/vera-next/issues/72)

**Input**: Feature specification from `/specs/041-anlagen-antrag/spec.md`

## Summary

Ein neues Modul `annex` verwaltet die Texte der fünf Anlagen als unveränderliche Fassungen und erzeugt daraus je Abruf ein PDF mit
den Angaben des Mandats (research R1 bis R5). `mandate` stellt gespeichertes Dokument und Anlagen nach Profil oder einzeln
zusammen (R9 bis R11). Welche Fassung zu einer Version gehört, ergibt sich aus dem Zeitpunkt des Abschlusses (R3).

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen; OpenPDF 4.0.1 erzeugt und kopiert Seiten

**Storage**: neue Sammlung `annex_texts` ([data-model.md](data-model.md)); die Datenbankrolle `veraApp` braucht dafür Lesen und
Einfügen

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V6 (erneute Anmeldung), V8
(Rechte), V14 (keine Mandatsdaten in Adressen und Speicher) und V16 (Ereignisse, Lesezugriffe)

**Testing**:

- **JUnit**: Prüfregeln, Auszeichnung, Gestaltung der PDFs (Text je Seite, keine aktiven Inhalte), Seitenfolge; Integration für
  Veröffentlichen (Rechte, erneute Anmeldung, Stand, Grenze, Ereignis) und Ausgabe (Fassung, Rechte, Lesezugriff, Fehlerfälle);
  Rechtematrix und Datenbankrolle
- **Vitest**: Verwaltungsseite, Dialog, Einstellungen
- **Playwright**: `us61-anlagen-zum-antrag` mit `e2e.135`, `e2e.136` und `e2eadmin.30`: Texte pflegen, Anlagen ausgeben, SEPA;
  axe, 320 Bildpunkte

**Target Platform**: wie 036

**Project Type**: Webanwendung: Module `annex` (neu), `mandate`, `trustedperson`, `contribution`; `features/admin`,
`features/settings`, `features/mandates`

**Performance Goals**: SC-004: alle sieben Dokumente mit größten Texten in 2 s

**Constraints**: `InsuranceDocument`, `MandateVersions` und `CollectionCalculator` bleiben unberührt, weil #82 und #83 sie ändern.
OpenAPI 1.42.0, ADR 0036. Router, AdminNav und FrontendRoutes: je ein Eintrag

**Scale/Scope**: 5 Arten, wenige Fassungen; 5 Endpunkte, 1 Sammlung, 1 Seite, 1 Dialog erweitert

Keine offenen NEEDS CLARIFICATION. Drei Antworten sind vorläufig (spec.md, Clarifications) und werden im Review bestätigt.

## Threat Model

Geschützte Werte sind Name, Anschrift und IBAN der Mitglieder, der unveränderte Wortlaut der Fassungen und die Verfügbarkeit des
Servers. Vertrauensgrenzen sind Browser zu Server und Anwendung zu Datenbank; neu ist freier Text als Eingabe.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-A1 | Anlage zu einem fremden Mandat abrufen, oder aus der Fehlermeldung darauf schließen | Recht am Mandat vor Text und Gläubigerdaten geprüft; fremd und unbekannt gleich | `VersionAnnexesIT`, `ForeignMandateAccessIT` |
| T-A2 | Unbefugte lesen, ändern oder veröffentlichen Texte | `/api/admin/**` nur Administratoren mit beiden Faktoren, Rolle im Dienst erneut geprüft | `AuthorizationMatrixIT`, `AnnexTextsIT` |
| T-A3 | Übernommenes Administratorkonto verbreitet falsche Texte, etwa eine fremde Bankverbindung | erneute Anmeldung, Ereignis mit Person, alte Fassungen bleiben, Grenze je Tag; Gläubigerdaten nicht aus dem Text, sondern aus dem Beitragseinzug (009) | `AnnexTextsIT`; Restrisiko unten |
| T-A4 | Eine Fassung wird nachträglich geändert oder gelöscht | keine Funktion dafür, Datenbankrolle nur lesen und einfügen | `DatabaseRoleIT` |
| T-A5 | Text bringt aktive Inhalte, Links oder unlesbare Seiten ins PDF | eigene, abschließende Auszeichnung; nur druckbare Zeichen; Schriftbild ohne Aktionen | `AnnexTextValidationTest`, `AnnexDocumentTest` |
| T-A6 | Angaben des Mandats wirken als Auszeichnung | Angaben gehen nicht durch die Auszeichnung und werden nicht in den Text eingesetzt | `AnnexDocumentTest` |
| T-A7 | Falsche Fassung im Nachweis | Fassung aus dem Zeitpunkt des Abschlusses, unveränderlich | `AnnexTextsIT`, `VersionAnnexesIT` |
| T-A8 | SEPA-Formular ohne Einzugsermächtigung oder mit alter IBAN | heutiger Stand des Mandats, sonst entfällt es | `SepaMandateIT` |
| T-A9 | Ausgabe ohne oder mit mehrfachem Lesezugriff | ein Weg über `readOwn` für alle Dokumente | `VersionAnnexesIT` |
| T-A10 | Riesige Texte oder Ausgaben überlasten den Server | 20.000 Zeichen, 1.000 Zeilen, 64 KB je Anfrage, 20 Exemplare, Grenze der Lesezugriffe | `AnnexTextValidationTest`, `SepaMandateIT` |
| T-A11 | Texte, Namen oder IBAN in Logs, Adressen, Ereignissen oder Browser-Speicher | Ereignis nennt nur Art und Nummer, `no-store`, `toString` ohne Inhalt | `AnnexTextsIT`, `VersionAnnexesIT`, `us49` |
| T-A12 | Zwei Administratoren überschreiben sich | gelesene Fassung, eindeutiger Schlüssel | `AnnexTextsIT` |

**Restrisiko**: Ein Administrator kann einen falschen oder irreführenden Text veröffentlichen. Er gilt sofort, ohne zweite Person;
Ereignis und Fassungen machen es nachvollziehbar. Das entspricht 021 und 038 und braucht keinen eigenen Eintrag im Risikoregister.

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-A1 bis T-A12, Rollen im Dienst geprüft, Datenbankrolle ohne Ändern und Löschen | ✅ | ✅ |
| II Eingabeprüfung | Text mit Positivliste, Länge, Zeilen; Ablehnen statt Ändern | ✅ | ✅ |
| III Modulith | neues Modul mit einer Aufgabe, eigene Sammlung, umgekehrter Port für die Gläubigerdaten, kein Kreis | ✅ | ✅ |
| IV Lesbarkeit | Prüfen, Auszeichnung, Gestaltung, Zusammenstellen getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0036, README von vier Modulen, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, keine HTML-Verarbeitung, nichts an der Version gespeichert | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/041-anlagen-antrag/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md, security-review.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── annex/                           # AnnexKind, Annexes, AnnexSubject, DebitAccount, AnnexCreditor, README.md
├── annex/internal/                  # AnnexText, AnnexTextValidation, AnnexTextStore, AnnexTexts (Veröffentlichen), AnnexService, AnnexSamples
├── annex/internal/document/         # AnnexMarkup, AnnexDocument (PDF), AnnexContent, WinAnsi
├── annex/internal/web/              # AdminAnnexController
├── contribution/internal/CreditorDirectory.java
├── trustedperson/OutputDocument.java
├── mandate/internal/                # VersionOutputs, OutputAnnexes
├── mandate/internal/document/       # OutputSequence, OutputComposer
├── mandate/internal/web/VersionOutputController.java
├── audit/SecurityEventType.java, shared/UsageKind.java, web/internal/{MongoUsageLimiter,FrontendRoutes}.java
deploy/mongodb/app-role.js
frontend/src/
├── features/admin/                  # AnnexesPage, AnnexTextForm, annexesApi
├── features/settings/               # outputProfilesApi (Namen), OutputProfileRows, OutputProfileForm
└── features/mandates/               # OutputDialog, produceOutput
frontend/e2e/us61-anlagen-zum-antrag.spec.ts
docs/adr/0036-anlagen-zum-antrag.md, docs/release-notes.md, docs/data-retention.md,
docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md
```

**Structure Decision**: Wie eine Anlage aussieht und welche Fassung gilt, weiß `annex`; wer sie zu welchem Mandat bekommt, weiß
`mandate`.

## Complexity Tracking

Keine Abweichungen.
