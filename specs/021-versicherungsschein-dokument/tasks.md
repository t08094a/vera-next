# Tasks: Versicherungsschein als DIN-A4-Dokument

**Input**: Design documents from `/specs/021-versicherungsschein-dokument/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#70](https://github.com/t08094a/vera-next/issues/70)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Dokument zur Unterschrift, US2 Positionsverzeichnis, US3 Dokument früherer
  Versionen, US4 Briefkopf pflegen (spec.md)

## Phase 1: Setup

- [X] T001 OpenPDF (nur `com.github.librepdf:openpdf`, aktuelle 3.0.x) in backend/gradle/libs.versions.toml und backend/build.gradle.kts; Prüfsummen mit leerem Gradle-Verzeichnis in backend/gradle/verification-metadata.xml neu erzeugen; OSV-Ausnahmen in backend/gradle/osv-scanner.toml prüfen (research R1)
- [X] T002 [P] E2E-Seeds `e2e.%02g` bis 94 in .github/workflows/ci.yml
- [X] T003 OpenAPI 1.23.0 nach contracts/api.md (Dokument-Endpunkt, `AdminLetterhead`/`LetterheadChange`, `tractorValueLimit`, `MachineType.COMBINE_HARVESTER`, Verlaufsfelder `LETTERHEAD`, `DOCUMENT_TEXTS`, `TRACTOR_VALUE_LIMIT`, Konflikt `DOCUMENT_FAILED`) in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api`
- [X] T004 Test und Umsetzung der Datenbankrechte auf `mandate_version_documents` (Anwendung `find`/`insert`/`remove`, Löschprozess `find`/`remove`, Wartung `find`/`update`) in deploy/mongodb/app-role.js, retention-role.js, maintenance-role.js; Test in backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java (data-model.md: MandateVersionDocument.content)

## Phase 2: Foundational

**Purpose**: Einstellungen und Daten, die das Dokument braucht.

- [X] T005 [P] Maschinenart `COMBINE_HARVESTER` („Mähdrescher“) in backend/src/main/java/de/vera/next/mandate/internal/MachineType.java, Export-Abbildung `MAEHDRESCHER` in backend/src/main/java/de/vera/next/export/internal/ExportPositions.java, Auswahl in frontend/src/features/mandates/positionsApi.ts (+ Tests: PositionValidator, ExportFormatContractTest) (spec FR-017)
- [X] T006 [P] Test und Umsetzung `tractorValueLimit` (data-model.md: SumLimits.tractorValueLimit) mit Prüfung, Verlauf `TRACTOR_VALUE_LIMIT` und veröffentlichter Schnittstelle in backend/src/main/java/de/vera/next/organisation/ (VersionRules erweitert oder `DocumentRules`), Feld auf frontend/src/features/admin/SumLimitsPage.tsx; Tests in backend/src/test/java/de/vera/next/organisation/SumLimitsIT.java und SumLimitsPage.test.tsx (spec FR-017)
- [X] T007 Test `LetterheadIT` (Lesen mit Voreinstellungen FR-018, Ändern mit erneuter Anmeldung, Version, Feldfehler je Feld, IBAN wie 007, Verlauf `LETTERHEAD`/`DOCUMENT_TEXTS`, Sicherheitsereignis ohne Werte, nur Administratoren) in backend/src/test/java/de/vera/next/organisation/LetterheadIT.java (data-model.md: Letterhead.website, Letterhead.managerName, Letterhead.officeAddress, Letterhead.officePhone, Letterhead.chairman, Letterhead.board, Letterhead.bankAccountHolder, Letterhead.bankIban, Letterhead.bankName, Letterhead.mutualityText, Letterhead.taxNoticeText, Letterhead.receiptText)
- [X] T008 Briefkopf: `organisation.Letterhead`/`LetterheadValues` (veröffentlicht), Speicherung als Dokument `letterhead` in `organisation`, Prüfung, Änderung, `GET/PUT /api/admin/organisation/letterhead` in backend/src/main/java/de/vera/next/organisation/ (spec FR-011, FR-018)
- [X] T009 Abschnitt „Briefkopf und Texte des Versicherungsscheins“ mit erneuter Anmeldung in frontend/src/features/admin/OrganisationPage.tsx und organisationApi.ts (+ Test), Verlaufslabels (contracts/ui.md)

**Checkpoint**: Einstellungen und Maschinenart fertig, `DatabaseRoleIT` grün.

## Phase 3: User Story 1 – Dokument zur Unterschrift (Priority: P1) 🎯 MVP

**Goal**: Beim Abschluss entsteht das PDF, wird gespeichert und lässt sich herunterladen; Seite 1
Versicherungsschein.

**Independent Test**: V1 mit Positionen abschließen, Dokument laden: A4 hoch, Seite 1 mit allen
Blöcken in der Reihenfolge, später unverändert.

- [X] T010 [P] [US1] Test `DocumentFiguresTest` (Vorräte aus alter Ernte, Aufräumarbeiten, „davon Mähdrescher“ 2a und 2c, „davon Schlepper über Grenze“ 2a und 2c, Prozentsätze Vorsorge und Aufräumungskosten, Rundung auf ganze Euro) in backend/src/test/java/de/vera/next/mandate/internal/document/DocumentFiguresTest.java
- [X] T011 [P] [US1] `DocumentFigures` und `PdfText` (Rundung, Tausenderpunkt, Zeichen außerhalb WinAnsi → „?“) in backend/src/main/java/de/vera/next/mandate/internal/document/ (spec FR-004, FR-008)
- [X] T012 [US1] Test `InsuranceDocumentTest` Seite 1 (Textauszug mit PDFBox: Reihenfolge der Blöcke, Feldblock ohne Fax, Benutzerkennung der Vertrauensperson, Bankname mit BIC, feste Texte, Unterschriftsfelder, Fuß; A4 595×842 pt; genau eine Seite auch mit 2.000 Zeichen Bemerkung und 200-Zeichen-Namen; keine interne Bemerkung; kein JavaScript, keine Formulare, keine Links; Metadaten Producer „VERA“, Erstelldatum = Abschluss) in backend/src/test/java/de/vera/next/mandate/internal/document/InsuranceDocumentTest.java
- [X] T013 [US1] `InsuranceDocument` Seite 1 mit OpenPDF in backend/src/main/java/de/vera/next/mandate/internal/document/InsuranceDocument.java (spec FR-001, FR-003, FR-008, FR-009, FR-010 Fläche für Prüfcode, FR-012, FR-019)
- [X] T014 [P] [US1] Test `VersionDocumentIT` (Erzeugung beim Abschluss, Abruf als Anhang mit Dateiname, `no-store`, gleiche Datei nach Änderung von Anschrift und Briefkopf, offene Version ohne Dokument, fremdes Mandat 404, Lesezugriff, Prüfsumme falsch → Fehler und `DOCUMENT_INTEGRITY_FAILED`, Erzeugung scheitert → Abschluss abgelehnt, Version offen; eingeschränktes Mandat (004) ohne Dokument; nach Senken der Prüfgrenzen (013) bleibt das Dokument abrufbar, FR-016; Abschluss mit 200 Positionen unter 5 s, Abruf unter 1 s, SC-001) in backend/src/test/java/de/vera/next/mandate/VersionDocumentIT.java (data-model.md: MandateVersionDocument.sha256, MandateVersionDocument.size)
- [X] T015 [US1] `MandateVersionDocumentStore` (insert, find, removeAllOf, reencrypt), eindeutiger Index (`mandateId`, `number`), Verschlüsselung gebunden an `mandateId/number` über `ContentProtection` in backend/src/main/java/de/vera/next/mandate/internal/ (data-model.md: MandateVersionDocument.mandateId, MandateVersionDocument.number, MandateVersionDocument.content, MandateVersionDocument.createdAt; spec FR-015)
- [X] T016 [US1] Erzeugung beim Abschluss in `MandateVersions.close` (Briefkopf aus `organisation.Letterhead`, Benutzerkennung aus `identity.AccountDirectory`, Bank aus `banking.BankDirectory`, Grenze aus T006; vor der Transaktion erzeugen, in der Transaktion speichern; > 5 MB oder Fehler → `409 DOCUMENT_FAILED`) in backend/src/main/java/de/vera/next/mandate/internal/MandateVersions.java und MandateService.java (spec FR-002)
- [X] T017 [US1] `GET /api/mandates/{id}/versions/{number}/document` mit Prüfsummenvergleich, Sicherheitsereignis `DOCUMENT_INTEGRITY_FAILED` in backend/src/main/java/de/vera/next/mandate/internal/web/VersionController.java und backend/src/main/java/de/vera/next/audit/SecurityEventType.java; Endpunkt in backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java (spec FR-013, FR-014, FR-019)
- [X] T018 [US1] „Dokument herunterladen (PDF)“ in der Versionsleiste mit Hinweis „Bitte ausdrucken und unterschreiben lassen“, Meldung `DOCUMENT_FAILED` im Abschluss-Dialog in frontend/src/features/mandates/VersionBar.tsx, CloseVersionDialog.tsx, versionsApi.ts (+ Tests) (contracts/ui.md)

**Checkpoint**: Dokument mit Seite 1 entsteht beim Abschluss und ist abrufbar.

## Phase 4: User Story 2 – Positionsverzeichnis „Inhalt“ (Priority: P1)

**Goal**: Ab Seite 2 alle Positionen nach Summe und Gruppe mit Detailzeilen, Umbruchregeln und
Fußzeile.

**Independent Test**: Mandat mit Erntewert, Gruppen, Fahrzeug, Raum und leerer Gruppe: Inhalt in
der Reihenfolge der Mandatsseite, leere Gruppe fehlt, „Seite n von m“.

- [X] T019 [US2] Test Inhalt in backend/src/test/java/de/vera/next/mandate/internal/document/InsuranceDocumentTest.java (Überschriften je Summe, Gruppen mit Buchstaben, Räume je Gebäude, Detailzeilen Bemerkung öffentlich, Kennzeichen, Fabrikat/Typ, Anzahl, Erntewert „21 ha à 50 dt zu 40 EUR pro dt“; leere Gruppe fehlt; interne Bemerkung, Fotos, Abschreibungsplan fehlen; Summe je Gruppe; Abschluss mit Vorsorge und Gesamtsummen; 200 Positionen: Kopf „Inhalt“ und Fußzeile auf jeder Seite, keine Überschrift allein am Seitenende, Position nicht von Detailzeilen getrennt)
- [X] T020 [US2] Inhalt ab Seite 2 mit Seitenereignis für Kopf und Fußzeile („Seite n von m“) in backend/src/main/java/de/vera/next/mandate/internal/document/InsuranceDocument.java (spec FR-005, FR-006, FR-007)

**Checkpoint**: US1 und US2 vollständig (MVP).

## Phase 5: User Story 3 – Dokument früherer Versionen (Priority: P2)

**Goal**: Dokument jeder abgeschlossenen Version aus Versionsliste und Versionsseite.

**Independent Test**: Zwei Versionen: Dokument V1 zeigt Werte und Art von V1, Dokument V2 die von
V2.

- [X] T021 [P] [US3] Test in backend/src/test/java/de/vera/next/mandate/VersionDocumentIT.java: Dokument V1 nach Abschluss von V2 unverändert, V2 mit „Erhöhung“; unbekannte Version 404
- [X] T022 [US3] „Dokument (PDF)“ je Version in frontend/src/features/mandates/VersionHistory.tsx und MandateVersionPage.tsx (+ Tests) (contracts/ui.md)

## Phase 6: User Story 4 – Briefkopf pflegen (Priority: P2)

**Goal**: Briefkopf wirkt auf danach abgeschlossene Versionen.

**Independent Test**: Briefkopf ändern, neue Version abschließen: neues Dokument mit neuem Kopf,
altes Dokument unverändert.

- [X] T023 [US4] Test in backend/src/test/java/de/vera/next/mandate/VersionDocumentIT.java: Briefkopf-Änderung erscheint im Dokument der danach abgeschlossenen Version, nicht im früheren; leerer Briefkopf erzeugt trotzdem ein Dokument
- [X] T024 [US4] `Mandate.letterheadIncomplete` (nur bei offener Version) in backend/src/main/java/de/vera/next/mandate/internal/web/MandateResponse.java und Hinweis „Briefkopf noch nicht gepflegt“ an der Versionsleiste in frontend/src/features/mandates/VersionBar.tsx (+ Tests) (spec Edge Cases, contracts/api.md)

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T025 Aufbewahrung und Löschung: PDFs bleiben bei der Kürzung, werden mit dem Mandat (X+11, Fehlanlage, Widerspruch) und nach Wiederherstellung gelöscht; Schlüsselpflege verschlüsselt mit in backend/src/main/java/de/vera/next/mandate/internal/MandateRetentionService.java, MandateService.java, KeyMaintenance.java; Tests in backend/src/test/java/de/vera/next/retention/internal/run/ReduceIT.java, EraseIT.java und backend/src/test/java/de/vera/next/mandate/MandateVersionsIT.java (spec FR-015)
- [X] T026 Altbestand: `VersionBootstrap` erzeugt fehlende Dokumente abgeschlossener Versionen einmalig in backend/src/main/java/de/vera/next/mandate/internal/VersionBootstrap.java (+ Test VersionBootstrapIT) (spec FR-015)
- [X] T027 [P] `MarkerValueLeakIT` um Dokument-Abruf und Briefkopf erweitern in backend/src/test/java/de/vera/next/security/MarkerValueLeakIT.java (spec FR-019)
- [X] T028 E2E `us40-versicherungsschein-dokument.spec.ts` (Konto `e2e.94`): Abschluss, Download, Dateiname, PDF-Kopf, Dokument der Versionsliste in frontend/e2e/us40-versicherungsschein-dokument.spec.ts
- [X] T029 [P] Doku: ADR docs/adr/0021-versicherungsschein-als-pdf.md; Modul-README backend/src/main/java/de/vera/next/mandate/README.md und organisation/README.md; docs/data-retention.md (PDF bis X+11, Auskunft); Abschnitt „Feature 021“ in docs/release-notes.md (Datenbankrollen, Altbestand, neue Abhängigkeit); Hinweis in specs/005-export-finanzbehoerde/contracts/export-format.md (`MAEHDRESCHER`)
- [X] T030 Muster-PDF mit erfundenen Daten zur Abnahme durch den Product Owner (SC-004) in specs/021-versicherungsschein-dokument/muster-versicherungsschein.pdf
- [X] T031 Sicherheitsprüfung gegen T-D1 bis T-D10 in specs/021-versicherungsschein-dokument/security-review.md
- [X] T032 Volle Prüfung: `cd backend && ../gradlew check`, `cd frontend && npm run check`, ganze E2E-Suite auf frischem Stack (Konten bis `e2e.94`), Abläufe aus specs/021-versicherungsschein-dokument/quickstart.md

## Phase 8: Nach dem Code-Review (Jochen 2026-12-22)

- [X] T033 Pflichtangaben des Briefkopfs nach FR-011 (A) in `backend/src/main/java/de/vera/next/organisation/LetterheadValues.java` (`incomplete()`); Sperre `SETTINGS_INCOMPLETE` beim Anlegen (`MandateService.create`) und beim Abschluss (`VersionDocuments.create`) nach FR-021; Testdatenbank (`MongoTestSupport.testLetterhead`) und lokaler Testdaten-Start (`LocalOrganisationSeeder`) mit vollständigem Briefkopf; Test `VersionDocumentIT.letterheadIncomplete`
- [X] T034 Layoutprüfung FR-020: `InsuranceDocument` prüft `ColumnText.go()` für Kopf und Fuß (`LetterheadTooLongException`), Fußzeile des Inhalts bricht um; `CertificateLayout` (organisation) mit `CertificateLayoutService`/`SampleInput` (mandate); `OrganisationService` prüft beim Speichern des Briefkopfs und beim Ändern des Namens (`TOO_LONG_FOR_DOCUMENT` an `documentHeader`/`documentFooter`); Endpunkt `POST /api/admin/organisation/letterhead/sample`; Tests `InsuranceDocumentTest.headerTooLong`, `.sample`, `LetterheadIT.tooLongForDocument`, `.sampleDocument`, `AuthorizationMatrixIT`
- [X] T035 Startschritt FR-015a in `VersionBootstrap`: wartet auf vollständigen Briefkopf, Ereignis `LetterheadCompleted` startet ihn ohne Neustart, liest nur Schlüssel per Projektion und Stream, keine Dokumente für gekürzte Versionen, Speichern in Transaktion mit Bedingung auf den Datenschlüssel des Mandats (Schlüsselpflege); Tests `VersionBootstrapIT`
- [X] T036 Frontend: `DocumentDownload` lädt das PDF per `apiDownload` und meldet `DOCUMENT_DAMAGED` (FR-015) und fehlende Dokumente; Meldungen `SETTINGS_INCOMPLETE` beim Anlegen und Abschließen; `LetterheadSection` mit Pflichtmarkierung, Hinweis auf unvollständigen Briefkopf, Meldungen zu Kopf/Fuß und „Probedokument herunterladen (PDF)“; Tests
- [X] T037 OpenAPI 1.24.0, spec.md (FR-011, FR-015a, FR-020, FR-021), Release-Hinweise, ADR 0021
- [X] T038 Volle Prüfung erneut: `gradlew check`, `npm run check`, ganze E2E-Suite auf frischem Stack

## Dependencies & Execution Order

- T001 vor allen Dokument-Aufgaben; T003 vor Frontend-Aufgaben; T004 vor T015.
- Phase 2: T007 → T008 → T009; T005, T006 parallel.
- US1: T010 → T011; T012 → T013; T014 → T015 → T016 → T017 → T018; T013 nach T011.
- US2 nach T013 (gleiche Datei). US3 nach US1. US4 nach T008 und T016.
- Polish nach den Stories; T028 nach US1–US3; T030 nach US2.

## Parallel Examples

```text
Phase 2: T005 Mähdrescher | T006 Schlepper-Grenze | T007 LetterheadIT
US1:     T010 DocumentFiguresTest | T014 VersionDocumentIT
Polish:  T027 Leak-Test | T029 Doku
```

## Implementation Strategy

MVP = Phase 1–2 + US1 + US2: Beim Abschluss entsteht das vollständige Dokument und lässt sich
herunterladen. Danach US3 (frühere Versionen), US4 (Briefkopf-Wirkung), Aufbewahrung, Altbestand,
E2E, Doku und Muster-PDF zur Abnahme.
