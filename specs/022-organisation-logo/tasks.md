# Tasks: Logo der Organisation für Programmoberfläche und Versicherungsschein

**Input**: Design documents from `/specs/022-organisation-logo/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#105](https://github.com/t08094a/vera-next/issues/105)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Logo auf dem Versicherungsschein, US2 Logo in der Programmoberfläche, US3
  Ungültige und gefährliche Dateien abweisen, US4 Höchstgröße pflegen (spec.md)

## Phase 1: Setup

- [X] T001 JSVG 2.2.0 (`com.github.weisj:jsvg`, keine Zusatzmodule) in backend/gradle/libs.versions.toml und backend/build.gradle.kts; Prüfsummen mit leerem Gradle-Verzeichnis in backend/gradle/verification-metadata.xml neu erzeugen; OSV-Ausnahmen in backend/gradle/osv-scanner.toml prüfen (research R1)
- [X] T002 [P] E2E-Seeds `e2eadmin.%02g` bis 20 in .github/workflows/ci.yml
- [X] T003 OpenAPI 1.25.0 nach contracts/api.md (Logo-Endpunkte, `AdminLogos`, `LogoCheck`, Feldfehler `logo`, `PublicOrganisation.programLogo`, `certificateLogo` im Probedokument, Verlaufsfelder `PROGRAM_LOGO`, `CERTIFICATE_LOGO`, `LOGO_MAX_BYTES`) in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api`

## Phase 2: Foundational

**Purpose**: Veröffentlichte Typen, Ablage und Grenzen, die alle Stories brauchen.

- [X] T004 Veröffentlichte Typen `LogoImage` (Record, Kopie des Inhalts, `toString` ohne Inhalt) und Port `OrganisationLogo` (`certificate()`), `CertificateLayout.sample(name, letterhead, @Nullable LogoImage)` in backend/src/main/java/de/vera/next/organisation/ (data-model.md: Logo.type, Logo.content, Logo.width, Logo.height, Logo.sha256); Aufrufer in backend/src/main/java/de/vera/next/mandate/internal/CertificateLayoutService.java nachziehen
- [X] T005 Test und Umsetzung Lesen und Schreiben der Dokumente `logo_program`, `logo_certificate`, `logo_settings` mit Version 0 und Vorgabe 1.000.000 ohne Dokument in backend/src/main/java/de/vera/next/organisation/internal/OrganisationStore.java; Datenbankrechte prüfen in backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java (data-model.md: Logo._id, Logo.version, Logo.bytes, Logo.changedAt, Logo.changedBy, LogoSettings.maxBytes, LogoSettings.version)
- [X] T006 [P] Test und Umsetzung der Anfragegrenzen 2 MB für `POST …/logos/{usage}/check` und `PUT …/logos/{usage}` mit `{usage}` genau `program` oder `certificate`, 3 MB für `POST …/letterhead/sample` in backend/src/main/java/de/vera/next/web/internal/RequestSizeLimitFilter.java und backend/src/test/java/de/vera/next/web/RequestSizeLimitFilterTest.java (spec FR-002, research R8)
- [X] T007 [P] Test und Umsetzung Nutzungsgrenze `LOGO_UPLOAD` (60 je Stunde und Konto, fest) in backend/src/main/java/de/vera/next/shared/UsageKind.java und backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java (spec FR-012)

**Checkpoint**: Typen, Ablage und Grenzen vorhanden, `DatabaseRoleIT` grün.

## Phase 3: User Story 3 – Ungültige und gefährliche Dateien abweisen (Priority: P1)

**Goal**: Der Server nimmt nur echte PNG und SVG nach den Regeln an; jede Ablehnung mit Grund,
ohne Inhalte in Logs. Voraussetzung für US1 und US2.

**Independent Test**: Über `POST …/logos/{usage}/check` nacheinander zu große Datei, PDF als
`.png`, SVG mit Skript, mit externem Bild, mit Text, beschädigtes PNG: alle abgelehnt, nichts
gespeichert.

- [X] T008 [P] [US3] Testdateien in backend/src/test/resources/logos/: gültig (`logo.png` mit Transparenz, `logo.svg`, `inkscape.svg` mit Editor-Daten, `embedded-png.svg`); abgelehnt (`script.svg`, `onload.svg`, `foreignobject.svg`, `external-image.svg`, `css-url.svg`, `css-import.svg`, `doctype.svg`, `billion-laughs.svg`, `text.svg`, `animate.svg`, `logo.svgz`, `no-size.svg`, `embedded-huge.svg`, `pdf-as.png`, `wide-6000.png`, `tiny-8.png`, `corrupt.png`, `text-chunks.png`)
- [X] T009 [P] [US3] Test `SvgLogoCheckTest` (jede Ablehnungsart mit Code `FORBIDDEN_CONTENT`/`TEXT_NOT_ALLOWED`/`UNSUPPORTED_TYPE`/`UNREADABLE`, Inkscape-Datei und eingebettetes PNG angenommen, Abmessungen aus Breite/Höhe oder `viewBox`, Prüfung vor JSVG, kein Netzzugriff) in backend/src/test/java/de/vera/next/organisation/internal/logo/SvgLogoCheckTest.java (spec FR-003, FR-006)
- [X] T010 [P] [US3] Test `PngLogoCheckTest` (Signatur, PDF mit Endung `.png`, Abmessungen vor dem Einlesen, Grenzen 16 und 5.000, Zusatzblöcke nach dem Neuschreiben entfernt, Transparenz erhalten) in backend/src/test/java/de/vera/next/organisation/internal/logo/PngLogoCheckTest.java (spec FR-002, FR-006)
- [X] T011 [US3] `SvgLogoCheck` (StAX ohne DTD und externe Entitäten, Positivliste nach research R2, danach JSVG mit `DENY_EXTERNAL` laden und testweise zeichnen) in backend/src/main/java/de/vera/next/organisation/internal/logo/SvgLogoCheck.java (spec FR-003)
- [X] T012 [US3] `PngLogoCheck` (Kopf lesen, Grenzen, einlesen, ohne Zusatzblöcke neu schreiben) in backend/src/main/java/de/vera/next/organisation/internal/logo/PngLogoCheck.java (spec FR-002, FR-006)
- [X] T013 [US3] `LogoChecks` (Erkennung am Inhalt, Höchstgröße aus `logo_settings`, Ergebnis `LogoCheckResult` mit Typ, Abmessungen, Größe, SHA-256, Feldfehler `logo`) in backend/src/main/java/de/vera/next/organisation/internal/logo/ (data-model.md: Logo.type, Logo.width, Logo.height, Logo.bytes, Logo.sha256)
- [X] T014 [US3] Test `LogoIT` Ablehnungen über `check` (jede Ablehnungsart, 413 über 2 MB, 415 anderer `Content-Type`, 429 nach 60 Versuchen je Stunde, gezählt über Prüfen, Probedokument mit Datei und Speichern zusammen; Prüfung einer 2-MB-Datei höchstens 2 Sekunden; nur Administratoren, nichts gespeichert, keine Inhalte oder Dateinamen im Log) in backend/src/test/java/de/vera/next/organisation/LogoIT.java (spec US3, FR-002, FR-011, FR-012)
- [X] T015 [US3] `LogoService.check` und `POST /api/admin/organisation/logos/{usage}/check` (roher Body `image/png`/`image/svg+xml`) in backend/src/main/java/de/vera/next/organisation/internal/LogoService.java und internal/web/LogoController.java; Endpunkt in backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java (spec FR-001, FR-002)

**Checkpoint**: Alle Angriffsdateien werden abgelehnt; gültige Dateien liefern Typ und Abmessungen.

## Phase 4: User Story 1 – Logo auf dem Versicherungsschein (Priority: P1) 🎯 MVP

**Goal**: Logo auswählen, im Probedokument prüfen, speichern; danach abgeschlossene Versionen
tragen es im Kopf jeder Seite.

**Independent Test**: PNG auswählen, Probedokument laden, speichern, Version abschließen: Logo links
neben dem Vereinsnamen auf jeder Seite; älteres Dokument byte-gleich.

- [X] T016 [P] [US1] Test `InsuranceDocumentTest` mit Logo (Logo im Kopf jeder Seite links neben dem Vereinsnamen, höchstens 25 × 40 mm, proportional, Textspalte verschoben, Fläche für Prüfcode frei; SVG als Zeichnung ohne eingebettete Datei; ohne Logo Kopf wie bisher; Kopf mit Logo zu lang → `LetterheadTooLongException(HEADER)`; Logo nicht zeichenbar → Dokument ohne Logo) in backend/src/test/java/de/vera/next/mandate/internal/document/InsuranceDocumentTest.java (spec FR-004, FR-010)
- [X] T017 [US1] `LogoDrawing` (PNG als Bild, SVG über JSVG in `PdfTemplate`/`PdfGraphics2D`, `DENY_EXTERNAL`) und Kopf in backend/src/main/java/de/vera/next/mandate/internal/document/LogoDrawing.java und InsuranceDocument.java; `sample` mit Logo in CertificateLayoutService.java (spec FR-004, FR-010, research R1, R9)
- [X] T018 [US1] Test `LogoIT` Versicherungsschein (Prüfen ohne Speichern; Speichern mit erneuter Anmeldung, `STALE_VERSION`, Verlauf `CERTIFICATE_LOGO` mit Typ/Größe/Prüfsumme, Ereignis ohne Werte; Ersetzen; Entfernen löscht das Bild; `TOO_LONG_FOR_DOCUMENT` bei Prüfen und Speichern; Briefkopf und Vereinsname mit gespeichertem Logo zu lang abgelehnt; Probedokument mit `certificateLogo` geprüft und nicht gespeichert, ohne Feld mit gespeichertem Logo; Bild nur für Administratoren; Version nach dem Speichern mit Logo, ältere Dokumente byte-gleich; nicht zeichenbares Logo beim Abschluss → Dokument ohne Logo und Log-Eintrag `certificate_logo_skipped`; ohne Organisation kein Speichern; ohne Logos gilt der Briefkopf als vollständig, Mandatsanlage und Abschluss gelingen (FR-009)) in backend/src/test/java/de/vera/next/organisation/LogoIT.java (spec US1, FR-001, FR-004, FR-005, FR-009, FR-010; data-model.md: Logo.version, Logo.changedAt, Logo.changedBy)
- [X] T019 [US1] `LogoService.save`/`remove` (erneute Prüfung, erneute Anmeldung, Version, Verlauf, Sicherheitsereignis `ORGANISATION_CHANGED`) und `OrganisationService.requireFits` mit Logo (beim Prüfen und Speichern des Logos, beim Briefkopf, beim Vereinsnamen) in backend/src/main/java/de/vera/next/organisation/internal/LogoService.java, OrganisationService.java, OrganisationHistory.java; `OrganisationLogo` umsetzen (spec FR-001, FR-005)
- [X] T020 [US1] Endpunkte `GET /api/admin/organisation/logos`, `GET/PUT/DELETE /api/admin/organisation/logos/{usage}` in internal/web/LogoController.java; `certificateLogo` im Probedokument in internal/web/AdminOrganisationController.java; Endpunkte in AuthorizationMatrixIT.java und backend/src/test/java/de/vera/next/security/HttpSurfaceIT.java (contracts/api.md)
- [X] T021 [US1] Logo beim Abschluss: `VersionDocuments` liest `OrganisationLogo.certificate()`, zeichnet ohne Logo, wenn das Zeichnen scheitert, und protokolliert `certificate_logo_skipped` ohne Inhalte in backend/src/main/java/de/vera/next/mandate/internal/VersionDocuments.java; Mock in backend/src/test/java/de/vera/next/mandate/MandateModuleTest.java (spec FR-010)
- [X] T022 [US1] `LogoSection` (Verwendung als Eigenschaft) für den Versicherungsschein: aktuelles Logo oder „Kein Logo“, Datei auswählen, Prüfung, Vorschau als `data:`-Bild erst nach Erfolg, Meldungen aus spec US3, „Probedokument herunterladen (PDF)“ mit ausgewählter Datei, „Speichern“ und „Logo entfernen“ mit erneuter Anmeldung in frontend/src/features/admin/LogoSection.tsx, organisationApi.ts, OrganisationPage.tsx, Verlaufslabels (+ LogoSection.test.tsx) (contracts/ui.md)

**Checkpoint**: Logo erscheint im Versicherungsschein; Probedokument ohne Speichern.

## Phase 5: User Story 2 – Logo in der Programmoberfläche (Priority: P2)

**Goal**: Programm-Logo in der Kopfzeile und ohne Anmeldung neben dem Namen der Organisation.

**Independent Test**: Programm-Logo speichern, Anmeldeseite und eine Seite nach der Anmeldung
öffnen: Logo sichtbar; entfernen: wie vorher.

- [X] T023 [P] [US2] Test `LogoIT` Programm-Logo (Speichern und Entfernen ohne Passungsprüfung; `GET /api/organisation/logo` ohne Anmeldung mit `Content-Type` des Typs, `nosniff`, `inline`, CSP `sandbox`, `no-cache`, `ETag`/304, 404 ohne Logo; `programLogo` in `GET /api/organisation` ohne Zeitpunkt und Urheber) in backend/src/test/java/de/vera/next/organisation/LogoIT.java (spec US2, FR-007, FR-011)
- [X] T024 [US2] `GET /api/organisation/logo` und `PublicOrganisation.programLogo` in backend/src/main/java/de/vera/next/organisation/internal/web/OrganisationController.java und backend/src/main/java/de/vera/next/organisation/PublicOrganisation.java; ohne Anmeldung erlauben in backend/src/main/java/de/vera/next/identity/internal/SecurityConfiguration.java; HttpSurfaceIT.java (spec FR-007, research R7)
- [X] T025 [P] [US2] Logo nur als `<img>` mit Adresse, nie inline als Markup, vom Test gesichert (Höhe 32 px, `alt` Name der Organisation) in frontend/src/app/Layout.tsx und `programLogo` in frontend/src/app/OrganisationContext.tsx; neben dem Namen (Höhe 48 px) in frontend/src/shared/ui/OrganisationText.tsx (+ Tests) (contracts/ui.md)
- [X] T026 [US2] `LogoSection` für das Programm-Logo (ohne Probedokument) in frontend/src/features/admin/OrganisationPage.tsx (+ Test)

**Checkpoint**: Programm-Logo sichtbar mit und ohne Anmeldung.

## Phase 6: User Story 4 – Höchstgröße der Logos pflegen (Priority: P3)

**Goal**: Administratoren ändern die Höchstgröße; sie gilt für neue Uploads.

**Independent Test**: Höchstgröße 0,5 MB, Datei mit 0,8 MB abgelehnt; 1 MB: angenommen.

- [X] T027 [P] [US4] Test `LogoIT` Höchstgröße (erneute Anmeldung, `STALE_VERSION`, Verlauf `LOGO_MAX_BYTES`, Sicherheitsereignis, Feldfehler außerhalb 100.000–2.000.000 oder nicht in Schritten von 100.000, gilt für neue Uploads, gespeicherte Logos bleiben) in backend/src/test/java/de/vera/next/organisation/LogoIT.java (data-model.md: LogoSettings.maxBytes, LogoSettings.version; spec FR-008)
- [X] T028 [US4] `LogoSettingsValidation` und `PUT /api/admin/organisation/logo-settings` in backend/src/main/java/de/vera/next/organisation/internal/LogoSettingsValidation.java, LogoService.java, internal/web/LogoController.java (spec FR-008)
- [X] T029 [US4] Feld „Höchstgröße für Logos (MB)“ mit eigenem „Speichern“ in frontend/src/features/admin/LogoSection.tsx bzw. OrganisationPage.tsx (+ Test) (contracts/ui.md)

**Checkpoint**: Höchstgröße einstellbar.

## Phase 7: Polish & Cross-Cutting

- [X] T030 E2E `us41-organisation-logo.spec.ts` (Administrator `e2eadmin.20`: Logo für Versicherungsschein auswählen, Probedokument, speichern; Programm-Logo in Kopfzeile und Anmeldeseite; SVG mit Skript abgelehnt; Logos am Ende entfernen) in frontend/e2e/us41-organisation-logo.spec.ts
- [X] T031 [P] Logo-Inhalte nicht in Logs, Sicherheitsereignissen und Verlauf: Markertest `noContentInLogs` in backend/src/test/java/de/vera/next/organisation/LogoIT.java (MarkerValueLeakIT prüft Mandatsfelder; die Logo-Endpunkte brauchen einen Administrator) (spec FR-011)
- [X] T032 [P] Doku: docs/adr/0022-logo-upload-und-svg.md, Modul-READMEs backend/src/main/java/de/vera/next/organisation/README.md und mandate/README.md, docs/release-notes.md, feste Schutzgrenzen (Abmessungen, Nutzungsgrenze) in docs/operations/security-inventory.md, specs/022-organisation-logo/security-review.md (spec FR-006, FR-012)
- [X] T033 Abschluss: `./gradlew check`, `npm run check`, vollständiger E2E-Lauf auf frischem Stack, quickstart.md durchgehen

## Dependencies & Execution Order

- Phase 1 → Phase 2 → Phase 3 (US3) → Phase 4 (US1) und Phase 5 (US2) → Phase 6 (US4) → Phase 7.
- US3 ist Voraussetzung für US1 und US2 (Prüfung vor jedem Speichern). US1 und US2 sind danach
  unabhängig; T022 und T026 teilen `LogoSection.tsx` und laufen nacheinander. US4 braucht nur
  T005 und T013.
- Innerhalb jeder Story: Test → Umsetzung → Endpunkt → Oberfläche.

## Parallel Example

```text
Phase 3: T008, T009, T010 gleichzeitig; danach T011 und T012 gleichzeitig.
Phase 4: T016 parallel zu T018 (verschiedene Dateien).
Phase 5: T023 und T025 gleichzeitig.
Phase 7: T031 und T032 gleichzeitig.
```

## Implementation Strategy

1. MVP: Phasen 1–4 (Prüfung und Logo auf dem Versicherungsschein).
2. Danach US2 (Programm-Logo) und US4 (Höchstgröße).
3. Abschluss mit E2E, Doku und vollständigen Prüfungen.
