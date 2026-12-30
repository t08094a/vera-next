# Tasks: Prüfcode als QR-Code auf dem Versicherungsschein

**Input**: Design documents from `/specs/047-pruefcode-qr/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#73](https://github.com/t08094a/vera-next/issues/73)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `BM` = `backend/src/main/java/de/vera/next`, `BT` = `backend/src/test/java/de/vera/next`, `FS` =
`frontend/src`, `API` = `specs/001-mandatsverwaltung/contracts/openapi.yaml`.

**Unberührt**: `NoticeRecorder`, Positionen (#90), Zuständigkeit (#75).

## Phase 1: Setup

- [X] T001 Zugänge in .github/workflows/ci.yml: `VERA_SEED_EXTRA_ACCOUNTS` bis 155, `VERA_SEED_EXTRA_ADMINS` bis 37 (gemeinsame Endwerte mit #90 und #75); erfundenes `VERA_LEGACY_CHECK_SECRET` für die E2E-Tests.
- [X] T002 Schnittstelle nach contracts/api.md in API (1.49.0) und `npm run generate:api` für FS/shared/api/schema.d.ts.
- [X] T003 [P] `com.google.zxing:core` 3.5.4 in backend/gradle/libs.versions.toml, backend/build.gradle.kts und backend/gradle/verification-metadata.xml; `qr` 0.7.2 in frontend/package.json und package-lock.json (research R5, R6).

## Phase 2: Foundational

**Zweck**: Schlüssel, Code, Grenzen und Rechte, auf denen alle Stories stehen.

- [X] T004 Test BT/StartupSafetyTest.java (FR-020, T-P2), danach BM/StartupSafetyChecks.java, backend/src/main/resources/application.yaml, backend/src/test/resources/config/application.yaml, compose.yaml, backend/src/localDev/java/de/vera/next/localdev/LocalSecretsGenerator.java.
- [X] T005 Test BT/mandate/internal/CheckCodesTest.java (FR-002 bis FR-004, FR-018, FR-020, SC-004, T-P1, T-P2, T-P14): Regeln der Schlüssel, fester Sollwert, jede Veränderung, Groß- und Kleinschreibung, frühere Schlüssel, falsch geformte Codes; danach BM/mandate/internal/CheckCodes.java.
- [X] T006 [P] Test BT/audit/SecurityEventLogIT.java und BT/web/UsageLimiterIT.java (FR-016, FR-017), danach `OFFICE_CERTIFICATE_CHECKED` und Detail `result` in BM/audit/{SecurityEventType,SecurityEvent}.java, `CERTIFICATE_CHECK` und `CERTIFICATE_CHECK_FAILED` in BM/shared/UsageKind.java und BM/web/internal/MongoUsageLimiter.java.
- [X] T007 Test BT/security/{AuthorizationMatrixIT,HttpSurfaceIT}.java und Test der Kopfzeilen (FR-006, FR-011, T-P4, T-P9), danach Regel für `POST` in BM/identity/internal/SecurityConfiguration.java, `/pruefung` dort und in BM/web/internal/FrontendRoutes.java, `camera=(self)` in BM/web/internal/SecurityHeadersConfiguration.java.

**Checkpoint**: Codes lassen sich bilden, Zugriffe sind geregelt.

## Phase 3: User Story 1 - Versicherungsschein mit QR-Code (Priority: P1) 🎯 MVP

**Goal**: Jede Seite trägt den QR-Code.

**Independent Test**: Version abschließen, QR-Code jeder Seite aus dem PDF lesen.

- [X] T008 [US1] Test BT/mandate/internal/document/InsuranceDocumentTest.java (FR-001, FR-004, FR-005, SC-001, SC-002): jede Seite, kein Text darunter, Lage und Ruhezone, Schwarzweiß mit 150 dpi, unscharf, gedreht, auf 71 % verkleinert, längste Adresse, Probedokument.
- [X] T009 [US1] BM/mandate/internal/document/CheckCodeDrawing.java, Feld `checkLink` in DocumentInput.java und SampleInput.java, Zeichnen in InsuranceDocument.java, bis T008 grün ist.
- [X] T010 [US1] Test BT/mandate/VersionDocumentIT.java und BT/mandate/VersionOutputIT.java: Inhalt des QR-Codes nach dem Abschluss, Ausgabe mit Profil; danach BM/mandate/internal/VersionDocuments.java.

**Checkpoint**: Neue Versicherungsscheine sind prüfbar.

## Phase 4: User Story 2 - Vorgelegten Ausdruck prüfen (Priority: P1)

**Goal**: Link und Handscanner führen zum Ergebnis.

**Independent Test**: Link ohne Anmeldung öffnen, als Geschäftsstelle anmelden, Ergebnis lesen; danach mit veränderter Signatur.

- [X] T011 [US2] Test BT/office/CertificateCheckIT.java (FR-006, FR-009, FR-010, FR-016 bis FR-018, SC-004, SC-005, T-P1, T-P4 bis T-P6, T-P10): echt, verändert, gleiche Antwort, Rollen, neuere, aufgehobene und gekündigte, gekürzte, eingeschränkte, gelöschte, unlesbare; Bremse, Protokoll; BT/office/OfficeModuleTest.java.
- [X] T012 [US2] BM/mandate/{CertificateChecks,CheckedCertificate}.java, BM/mandate/internal/CertificateCheckService.java, BM/office/internal/OfficeChecks.java, BM/office/internal/web/OfficeCheckController.java, bis T011 grün ist.
- [X] T013 [P] [US2] Test FS/features/check/{checkCode,checkLink}.test.ts (FR-004, FR-007, FR-012, FR-019, T-P7, T-P8): Muster, englische Belegung, Übernahme und Entfernen aus der Adresse, einmaliger Verbrauch; danach checkCode.ts, checkLink.ts und FS/main.tsx.
- [X] T014 [US2] Test FS/features/check/{CheckPage,PendingCheckNotice}.test.tsx, FS/app/{Router,Layout}.test.tsx (FR-007 bis FR-010, SC-007, contracts/ui.md); danach CheckPage.tsx, CheckResult.tsx, PendingCheckNotice.tsx, checkApi.ts, je eine Zeile in FS/features/auth/LoginPage.tsx und FS/app/Layout.tsx, Route und Ziel nach der Anmeldung in FS/app/Router.tsx.

**Checkpoint**: Smartphone und Handscanner genügen zum Prüfen.

## Phase 5: User Story 3 - Mit der Kamera in VERA scannen (Priority: P2)

**Goal**: Scannen ohne weiteres Gerät.

**Independent Test**: Kamera starten, QR-Code zeigen, Ergebnis erscheint, Kamera ist aus.

- [X] T015 [US3] Test FS/features/check/CameraScanner.test.tsx (FR-011, FR-012, T-P8, T-P9): Treffer, fremder Code, Abbruch, Verlassen, verweigert, keine Kamera; danach CameraScanner.tsx.

**Checkpoint**: Alle drei Wege führen zur Prüfung.

## Phase 6: User Story 4 - Prüfcode aus dem Altsystem prüfen (Priority: P2)

**Goal**: Alte Ausdrucke bleiben prüfbar.

**Independent Test**: Code mit erfundenem Geheimnis prüfen, danach mit anderer Summe.

- [X] T016 [US4] Test BT/office/internal/LegacyCheckCodesTest.java und BT/office/LegacyCheckIT.java (FR-013 bis FR-018, SC-006, T-P11, T-P12): Sollwerte aus Python, Bereiche, ohne Geheimnis 409, gemeinsame Bremse, Protokoll; danach BM/office/internal/LegacyCheckCodes.java, Ergänzung in OfficeChecks und OfficeCheckController.
- [X] T017 [US4] Test FS/features/check/LegacyCheckForm.test.tsx (contracts/ui.md), danach LegacyCheckForm.tsx.

**Checkpoint**: Alle Stories sind nutzbar.

## Phase 7: Abschluss

- [X] T018 E2E frontend/e2e/us67-pruefcode.spec.ts (SC-001, SC-003, SC-005, SC-007, T-P4, T-P7): QR-Code aus der Vorschau gelesen, Link ohne Anmeldung, Handscanner, Kamera, alter Prüfcode, Vertrauensperson, axe und 320 Bildpunkte; berührte Zählungen in us49.
- [X] T019 [P] docs/adr/0042-pruefcode-als-qr-code.md, Nachtrag in docs/adr/0007-read-access-log.md; README in BM/mandate, BM/office, BM/web; Verweise in specs/021-versicherungsschein-pdf und docs/adr/0021.
- [X] T020 [P] docs/release-notes.md, docs/risk-acceptance.md (R-37), docs/operations/{security-inventory,maintenance,backup-restore}.md; Häufige Fragen, falls eine Antwort berührt ist.
- [X] T021 BT/security/MarkerValueLeakIT.java um Prüfungen ergänzen (FR-019, T-P7); specs/047-pruefcode-qr/security-review.md: Threat Model gegen Umsetzung prüfen.
- [X] T022 `./gradlew -p backend check`, `npm run check` in frontend, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, us67 und berührte E2E-Tests lokal nach quickstart.md.

## Dependencies

- T001 bis T007 vor allem anderen. US1 vor US2 (der Code muss auf dem Schein stehen), US2 vor US3 und US4 (Seite und Dienst).
- US3 und US4 sind voneinander unabhängig. T022 zuletzt.

## Parallel Example

- Phase 2: T006 neben T005. US2: T013 neben T012. Abschluss: T019 und T020.

## Implementation Strategy

US1 und US2 sind der nutzbare Kern. US3 und US4 folgen. Ausgeliefert wird alles in einem PR.

## Phase 8: Convergence

- [X] T023 Die Kamera nach einem fremden QR-Code weiterlaufen lassen und den Hinweis zeigen, statt sie zu beenden (frontend/src/features/check/{CameraScanner,CheckPage}.tsx mit Tests) per US3/AC3 (contradicts)
- [X] T024 In frontend/e2e/us67-pruefcode.spec.ts fünf Ausdrucke nacheinander mit dem Handscanner prüfen und die Zeit bis zum Ergebnis messen (höchstens 2 Sekunden) per SC-003, SC-007 (partial)
