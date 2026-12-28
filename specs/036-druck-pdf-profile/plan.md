# Implementation Plan: Druck- und PDF-Profile

**Branch**: `b-/project-thread-29k5lq` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md) |
**Issue**: [#71](https://github.com/t08094a/vera-next/issues/71)

**Input**: Feature specification from `/specs/036-druck-pdf-profile/spec.md`

## Summary

Jede Vertrauensperson bekommt zwei Listen von Profilen, gespeichert im Modul `trustedperson`. Der Server stellt aus dem beim
Abschluss gespeicherten PDF je Abruf eine Ausgabe nach Profil zusammen, mit Leerseiten für beidseitigen Druck (research R1, R2).
In der Oberfläche fragt ein Dialog vor jedem Drucken und Herunterladen nach dem Profil (R9). Das gespeicherte Dokument bleibt
unverändert.

## Technical Context

**Language/Version**: unverändert: Java 25 mit Spring Boot, TypeScript mit React

**Primary Dependencies**: keine neuen; OpenPDF 4.0.1 kopiert Seiten (R2), pdf.js zeichnet den Druck (032)

**Storage**: neue Sammlung `trusted_person_output_profiles` ([data-model.md](data-model.md)); die Datenbankrolle `veraApp` braucht
dafür Lesen, Einfügen und Ändern

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind V2 (Eingabeprüfung, Grenzen), V4 (API), V8 (Zugriff nur auf eigene
Daten), V14 (keine Mandatsdaten in Adressen und Speicher) und V16 (Lesezugriffe)

**Testing**:

- **JUnit**: Seitenfolge und Leerseiten als reine Funktion, Zusammenstellen mit erzeugten PDFs, Prüfregeln; Integration für
  Profile (eigene Daten, Stand, Grenze) und Ausgabe (Rechte, Lesezugriff, Prüfsumme, unveränderte Datei); Rechtematrix und
  Datenbankrolle
- **Vitest**: Abschnitt der Einstellungen, Dialog, Vorschau mit eigenen Aktionen
- **Playwright**: `us56-druck-pdf-profile` mit `e2e.127` und `e2e.128`: Seitenfolge in Druck und PDF, Barrieren mit axe, 320
  Bildpunkte

**Target Platform**: wie 032

**Project Type**: Webanwendung: Module `trustedperson` und `mandate`, `features/settings`, `features/mandates`, `shared/preview`

**Performance Goals**: SC-004: 20 Exemplare mit 200 Positionen in 2 s. Im Versuch 0,14 s für 820 Seiten (R2)

**Constraints**: `VersionController`, `Router`, `AdminNav`, `PositionForm`, `AccountContacts` und `DetailsKeyMaintenance` bleiben
unberührt, weil #173 und #175 sie ändern. OpenAPI 1.37.0, ADR 0033

**Scale/Scope**: höchstens 20 eigene Profile je Liste und Konto; 3 Endpunkte, 1 Sammlung, 1 Dialog, 1 Abschnitt

Keine offenen NEEDS CLARIFICATION.

## Threat Model

Geschützte Werte sind der Versicherungsschein mit Mandatsdaten und die Verfügbarkeit des Servers. Die Vertrauensgrenze zwischen
Browser und Server ändert sich nicht; neu sind Profile als Eingabe und die Kennung eines Profils in der Adresse.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-P1 | Ausgabe eines fremden Mandats über die neue Adresse | Abruf nur über `MandateVersions.document` mit Prüfung der Zuständigkeit; fremd und unbekannt gleich | `VersionOutputIT`, `ForeignMandateAccessIT` |
| T-P2 | Lesen oder Ändern fremder Profile | Konto nur aus der Sitzung, keine Konto-ID in der Schnittstelle; unbekannte Kennungen abgewiesen | `OutputProfilesIT`, `AuthorizationMatrixIT` |
| T-P3 | Ausgabe ohne Lesezugriff im Protokoll | derselbe Weg wie beim gespeicherten Dokument | `VersionOutputIT` |
| T-P4 | Riesige Ausgabe überlastet Server oder Browser | höchstens 20 Exemplare, geteilte Inhalte, Grenze der Lesezugriffe; Druck abbrechbar. Restrisiko im Browser hingenommen (Jochen 2026-12-28, checklists/security.md CHK007) | `OutputProfilesValidationTest`, `OutputComposerTest` |
| T-P5 | Massenhaftes Speichern | 60 je Stunde, feste Höchstzahlen, Anfrage höchstens 64 KB | `OutputProfilesIT` |
| T-P6 | Falsche oder fehlende Seiten im unterschriebenen Dokument | Seiten werden kopiert, nicht neu erzeugt; Prüfsumme vorher; Tests vergleichen jede Seite | `OutputComposerTest`, `us56` |
| T-P7 | Schadtext im Namen eines Profils | Prüfung erlaubter Zeichen, React kodiert die Ausgabe, Name nie in Datei, Log oder Kopfzeile | `OutputProfilesValidationTest`, `OutputProfilesIT` |
| T-P8 | Personennamen im Namen eines Profils | Hinweis am Feld, kein Zugriff für andere, nicht in Logs | `OutputProfilesSection.test.tsx`; Restrisiko R5 |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-P1 bis T-P8, Rolle und beide Faktoren im Dienst geprüft | ✅ | ✅ |
| II Eingabeprüfung | alle Felder mit Positivlisten, Längen und Höchstzahlen; Feldfehler statt Korrektur | ✅ | ✅ |
| III Modulith | Port `OutputProfiles` in `trustedperson`, erlaubte Richtung `mandate` → `trustedperson`, eigene Sammlung | ✅ | ✅ |
| IV Lesbarkeit | Seitenfolge, Zusammenstellen und Abruf getrennt | ✅ | ✅ |
| V Dokumentation | ADR 0033, README beider Module, 021, 032, Betrieb, Release-Hinweise | ✅ | ✅ |
| VI Test-First | je Schritt zuerst Tests | ✅ | ✅ |
| VII Testschichten | Unit, Modul, Integration, Sicherheit, Komponente, E2E je User Story | ✅ | ✅ |
| VIII Einfachheit | keine Abhängigkeit, eine Regel für Leerseiten, keine Vorkehrung für #72 außer der Aufzählung der Dokumente | ✅ | ✅ |

**Ergebnis**: bestanden, vor Phase 0 und nach Phase 1.

## Project Structure

```text
specs/036-druck-pdf-profile/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md, checklists/security.md

backend/src/main/java/de/vera/next/
├── shared/UsageKind.java, web/internal/MongoUsageLimiter.java
├── trustedperson/OutputProfiles.java, OutputProfile.java, OutputPart.java, OutputDocument.java, OutputKind.java
├── trustedperson/internal/          # OutputProfilesService, …Store, …Validation, …Input, OutputProfileSettings, PredefinedProfiles
├── trustedperson/internal/web/OutputProfilesController.java
├── mandate/internal/document/       # OutputSequence, OutputComposer
└── mandate/internal/web/VersionOutputController.java
deploy/mongodb/app-role.js
frontend/src/
├── features/settings/               # OutputProfilesSection, OutputProfileForm, outputProfilesApi
├── features/mandates/               # DocumentDownload, OutputDialog
└── shared/preview/                  # previewRequest, DocumentPreview
frontend/e2e/us56-druck-pdf-profile.spec.ts
docs/adr/0033-druck-und-pdf-profile.md, docs/release-notes.md, docs/data-retention.md,
docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md
```

**Structure Decision**: Was ein Profil ist, weiß `trustedperson`; wie daraus Seiten werden, weiß `mandate`.

## Complexity Tracking

Keine Abweichungen.
