---

description: "Aufgabenliste für Feature 006 Organisation"
---

# Tasks: Organisation

**Input**: Entwurfsdokumente in `specs/006-organisation/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md),
[asvs-level2.md](asvs-level2.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen vor der zugehörigen Umsetzung und MÜSSEN vor ihr rot
sein. Integrationstests laufen mit fester Uhr (`TestClock`, Europe/Berlin) und mit den echten
Rollen aus `deploy/mongodb/`.

**Organization**: Aufgaben nach User Stories. Reihenfolge nach plan.md: US1 → US2 → US3 → US4.
US1 ist das MVP: Ohne Anlage und Sperre der Einladungscodes ist P-13 nicht erfüllt.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1 bis US4 aus spec.md)
- Feldregeln stehen in [data-model.md](data-model.md) und research R5; Aufgaben verweisen
  darauf und wiederholen sie nicht.

## Path Conventions

- Abkürzungen: `…/organisation/` = `backend/src/main/java/de/vera/next/organisation/`,
  `…/identity/` = `backend/src/main/java/de/vera/next/identity/`,
  `…/audit/` = `backend/src/main/java/de/vera/next/audit/`,
  `…/test/organisation/` = `backend/src/test/java/de/vera/next/organisation/` (entsprechend für
  andere Module)
- Frontend: `frontend/src/`, Unit-Tests neben dem Code, E2E unter `frontend/e2e/`
- Vertrag: Die Ergänzung `contracts/openapi.yaml` wird in
  `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammengeführt (Quelle für
  `npm run generate:api`)

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Vertrag, Entscheidungsdokumente, Restrisiko

- [ ] T001 `specs/006-organisation/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammenführen und `npm --prefix frontend run generate:api` ausführen
- [ ] T002 [P] ADR `docs/adr/0012-organisation.md`: eigenes Modul, Ports in `identity`, Werte im Verlauf statt im Ereignis (research R1, R2, R4)
- [ ] T003 [P] Restrisiko R-19 (Kontakt durch übernommenes Administratorkonto, plan.md §Restrisiken) in `docs/risk-acceptance.md` mit Status „vorgelegt“ eintragen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Modul, Ports, Rechte, Ereignistypen

- [ ] T004 Architekturtest in `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java` um die Regeln aus contracts/modules.md erweitern (organisation → shared, audit, identity; identity kennt organisation nicht); muss rot sein
- [ ] T005 Modulgerüst `…/organisation/package-info.java` (`@ApplicationModule`, `allowedDependencies = {"shared", "audit", "identity"}`) und `…/organisation/README.md`; T004 wird grün
- [ ] T006 [P] Ports `…/identity/InvitationPrerequisite.java` und `…/identity/ContextWordSource.java` mit Javadoc; Testvorgabe für den Modultest von `identity` (Organisation vorhanden, leere Wortmenge) in `…/test/identity/`
- [ ] T007 [P] `backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java` erweitern: `veraApp` darf auf `organisation` `find`, `insert`, `update`, auf `organisation_history` `find`, `insert`, aber kein `remove` und kein `update` (research R11); danach `deploy/mongodb/app-role.js` anpassen
- [ ] T008 [P] `…/audit/SecurityEventType.java` um `ORGANISATION_CREATED`, `ORGANISATION_CHANGED` mit Test in `…/test/audit/`
- [ ] T009 [P] Unit-Test `…/test/organisation/OrganisationInputTest.java` für alle Regeln aus research R5: Grenzwerte, NFC, Kategorien `Cc`/`Cf`/`Co`/`Cs`, Richtungssteuerzeichen, Markup (`<script>`, `<b>`), Zeilenumbrüche, unbekannte Felder, Kontakt ohne E-Mail und Telefon, ungültige E-Mail und Telefonnummer; muss rot sein
- [ ] T010 `…/organisation/internal/OrganisationInput.java` und `OrganisationValidation.java` (Fehler je Feld als Code ohne Eingabewert); T009 wird grün
- [ ] T011 `OrganisationDocument`, `HistoryEntry`, `OrganisationRepository`, `OrganisationIndexes` (TTL auf `organisation_history.expiresAt`) nach data-model.md

**Checkpoint**: Modul, Ports, Rechte und Prüfung stehen; Stories können beginnen.

---

## Phase 3: User Story 1 – Organisation bei der Einrichtung anlegen (Priority: P1) 🎯 MVP

**Goal**: Der erste Administrator legt die Organisation an; ohne sie keine Einladungscodes.

**Independent Test**: spec.md US1, Independent Test

### Tests für US1

- [ ] T012 [P] [US1] `…/test/organisation/OrganisationServiceIT.java`: Anlage schreibt Dokument, Verlauf `CREATED` und Ereignis `ORGANISATION_CREATED` mit `subjectIds` = Verlaufs-ID in einer Transaktion; zweite Anlage → `ORGANISATION_EXISTS`; Fehler beim Schreiben des Ereignisses (Fehlerinjektion) → nichts gespeichert (FR-001, FR-013)
- [ ] T013 [P] [US1] `…/test/identity/InvitationPrerequisiteIT.java`: ohne Organisation antwortet `POST /api/admin/invitations` 409 `ORGANISATION_MISSING`, erzeugt keinen Code, erhöht keinen Zähler, schreibt `ACCESS_DENIED` mit `reason`; Einrichtungscode und Ersteinrichtung bleiben möglich (FR-004, SC-002)
- [ ] T014 [P] [US1] `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` erweitern: `/api/admin/organisation/**` nur `ADMINISTRATOR` mit beiden Faktoren; Vertrauensperson, Rolle Export und Unangemeldete → 401/403 mit Ereignis; CSRF fehlt → 403 (FR-002, T-O4, T-O5)
- [ ] T015 [P] [US1] `…/test/organisation/OrganisationModuleTest.java`: Beans `InvitationPrerequisite` und `ContextWordSource` kommen in der Anwendung aus `organisation` (T-O11)

### Umsetzung für US1

- [ ] T016 [US1] `…/organisation/internal/OrganisationService.java`: Anlage mit erneuter Anmeldung (`RecentReauthentication`), Transaktion aus Dokument, Verlauf und Ereignis (research R3, R4); T012 wird grün
- [ ] T017 [US1] `…/organisation/internal/OrganisationPresence.java` setzt `InvitationPrerequisite` um; `…/identity/internal/invitation/InvitationService.java` prüft vor allen anderen Schritten (research R8); T013 und T015 werden grün
- [ ] T018 [US1] `…/organisation/internal/web/AdminOrganisationController.java` mit `GET` und `POST /api/admin/organisation`; Pfade in `…/identity/internal/SecurityConfiguration.java`; T014 wird grün
- [ ] T019 [P] [US1] Testorganisation im Quellsatz `backend/src/localDev/` beim Start mit Profil `local` anlegen, falls keine vorhanden (research R9, FR-017)
- [ ] T020 [P] [US1] Frontend: Test und Umsetzung `frontend/src/features/admin/OrganisationPage.tsx` (Anlage, Fehler je Feld, erneute Anmeldung wie 003) und `organisationApi.ts`
- [ ] T021 [P] [US1] Frontend: `AdminNav` zeigt „Organisation“ zuerst, mit Hinweispunkt solange sie fehlt; `InvitationsPage` zeigt bei `ORGANISATION_MISSING` den Hinweis mit Link (contracts/ui.md), jeweils Test zuerst
- [ ] T022 [US1] E2E `frontend/e2e/us24-organisation-anlegen.spec.ts`: leere Instanz, Ersteinrichtung, Einladung gesperrt, Anlage, Einladung möglich

**Checkpoint**: US1 betriebsfähig; neue Instanzen lassen sich vollständig einrichten.

---

## Phase 4: User Story 2 – Organisation erkennen (Priority: P1)

**Goal**: Name und Kontakt vor der Anmeldung, Kurzname in Kopfzeile und Fenstertitel.

**Independent Test**: spec.md US2, Independent Test

### Tests für US2

- [ ] T023 [P] [US2] `…/test/organisation/PublicOrganisationIT.java`: `GET /api/organisation` ohne Anmeldung liefert nur `name`, `shortName`, `accessContact`, `Cache-Control: no-cache`; ohne Organisation 204; keine Version, keine Benutzerkennung (FR-009, T-O6)
- [ ] T024 [P] [US2] Frontend-Test `frontend/src/shared/OrganisationText.test.tsx`: Ausgabe als Text bei `<`, `&`, Anführungszeichen; `mailto:`/`tel:` nur bei gültigem Format (FR-010, research R10)
- [ ] T025 [P] [US2] Frontend-Test `frontend/src/app/Layout.test.tsx`: Kopfzeile und `document.title` „VERA next – Kurzname“, ohne Organisation „VERA next“

### Umsetzung für US2

- [ ] T026 [US2] `…/organisation/OrganisationDirectory.java`, `PublicOrganisation.java`, `AccessContact.java` (veröffentlicht) und `…/organisation/internal/web/OrganisationController.java`; Ergebnis im Speicher, neu geladen bei Anlage und Änderung; Pfad als `permitAll` für `GET` in `SecurityConfiguration`; T023 wird grün
- [ ] T027 [US2] `frontend/src/shared/OrganisationText.tsx`, `Layout.tsx`; Anzeige von Name und Kontakt auf Anmeldeseite, `/konto-anlegen` und `/zugang-zuruecksetzen` (contracts/ui.md); T024 und T025 werden grün
- [ ] T028 [US2] E2E `frontend/e2e/us25-organisation-anzeigen.spec.ts`: Seiten ohne Anmeldung, Kopfzeile, Name mit Sonderzeichen wörtlich

**Checkpoint**: Benutzer erkennen ihre Instanz.

---

## Phase 5: User Story 3 – Angaben der Organisation ändern (Priority: P2)

**Goal**: Änderung mit erneuter Anmeldung, Schutz vor gleichzeitiger Änderung und Verlauf.

**Independent Test**: spec.md US3, Independent Test

### Tests für US3

- [ ] T029 [P] [US3] `…/test/organisation/OrganisationChangeIT.java`: Änderung schreibt Verlauf `CHANGED` mit alten und neuen Werten und `ORGANISATION_CHANGED` mit `kind` der Feldgruppen; Änderung ohne Unterschied schreibt nichts; neue Angabe beim nächsten `GET /api/organisation` (FR-011, FR-013, FR-014)
- [ ] T030 [P] [US3] `…/test/organisation/ReauthenticationRequiredIT.java`: Anlage und Änderung ohne erneute Anmeldung innerhalb 5 Minuten → 403 `REAUTHENTICATION_REQUIRED`, nichts geändert
- [ ] T031 [P] [US3] `…/test/organisation/OrganisationConcurrencyIT.java`: zwei Änderungen auf derselben Version → eine gelingt, die andere `STALE_VERSION`; zwei gleichzeitige Anlagen → genau eine Organisation (FR-001, FR-012)
- [ ] T032 [P] [US3] `…/test/organisation/OrganisationValueLeakIT.java`: Werte erscheinen nie in `security_events` oder Log-Ausgaben (T-O8)
- [ ] T033 [P] [US3] `…/test/organisation/OrganisationHistoryIT.java`: `GET /api/admin/organisation/history` neueste zuerst, höchstens 100; TTL-Index mit 731 Tagen vorhanden (FR-016)

### Umsetzung für US3

- [ ] T034 [US3] Änderung in `OrganisationService` (Versionsbedingung, Feldvergleich, Verlauf, Ereignis) und `PUT /api/admin/organisation`; T029 bis T032 werden grün
- [ ] T035 [US3] `GET /api/admin/organisation/history` mit Benutzerkennung aus `AccountDirectory`; T033 wird grün
- [ ] T036 [P] [US3] Frontend: `OrganisationPage` um Änderung, Anzeige „zuletzt geändert am … von …“, Hinweis bei `STALE_VERSION` und Verlauf erweitern, Test zuerst
- [ ] T037 [US3] E2E `frontend/e2e/us26-organisation-aendern.spec.ts`: Änderung mit erneuter Anmeldung, Verlauf, veralteter Stand

**Checkpoint**: Angaben sind korrigierbar und nachvollziehbar.

---

## Phase 6: User Story 4 – Name der Organisation im Passwort abweisen (Priority: P3)

**Goal**: Name und Kurzname werden automatisch Kontextwörter.

**Independent Test**: spec.md US4, Independent Test

- [ ] T038 [P] [US4] `…/test/organisation/ContextWordsTest.java`: Kurzname ganz, Wörter ab 4 Zeichen, Füllwörter ausgenommen, Umschreibung `ä→ae` usw., Neuberechnung nach Änderung (research R7)
- [ ] T039 [P] [US4] `…/test/identity/PasswordPolicyTest.java` erweitern: Wörter aus `ContextWordSource` werden wie die Datei geprüft, ohne Groß/Klein; bestehende Passwörter bleiben gültig (FR-015, SC-005)
- [ ] T040 [US4] `…/organisation/internal/ContextWords.java` mit `backend/src/main/resources/organisation/filler-words.txt`; `…/identity/internal/PasswordPolicy.java` liest zusätzlich `ContextWordSource`; T038 und T039 werden grün
- [ ] T041 [US4] Organisationsbezogene Einträge aus `backend/src/main/resources/identity/context-words.txt` entfernen, sobald T040 grün ist; Kommentar der Datei anpassen

**Checkpoint**: Alle User Stories umgesetzt.

---

## Phase 7: Polish & Cross-Cutting Concerns

- [ ] T042 [P] Dokumentation: `…/organisation/README.md` vervollständigen; `…/identity/README.md` (Ports); `specs/001-mandatsverwaltung/contracts/modules.md` um contracts/modules.md; in `specs/001-mandatsverwaltung/spec.md` bei Entität Organisation und Annahmen Verweis auf 006
- [ ] T043 [P] Betrieb: `docs/operations/production-readiness.md` P-13 als erfüllt markieren; `docs/release-notes.md` mit dem Schritt „Organisation anlegen“ für bestehende Instanzen; `docs/operations/security-inventory.md` um Sammlungen und Endpunkte
- [ ] T044 [P] `docs/data-retention.md`: Kontakt und Änderungsverlauf (731 Tage) ergänzen
- [ ] T045 [P] ASVS-Nachweise in `specs/006-organisation/asvs-level2.md` Abschnitt B mit den tatsächlichen Tests ergänzen
- [ ] T046 Ausdrückliche Sicherheitsprüfung (Constitution: Zugriffsregeln, Eingabeprüfung, Passwortregel) gegen plan.md §Threat Model; Ergebnis in `specs/006-organisation/security-review.md`
- [ ] T047 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Abnahme aus `specs/006-organisation/quickstart.md`; SC-001 bis SC-006 prüfen

---

## Dependencies & Execution Order

- Phase 1 und 2 vor allen Stories; T004 vor T005, T009 vor T010.
- US1 (Phase 3) vor US3, weil die Änderung auf der Anlage aufbaut.
- US2 braucht nur eine angelegte Organisation (T016 oder T019) und kann parallel zu US3 laufen.
- US4 braucht T016; unabhängig von US2 und US3.
- Phase 7 nach allen Stories; T046 vor T047.

## Parallel Example: User Story 1

```text
T012, T013, T014, T015 gleichzeitig schreiben (verschiedene Testklassen), danach T016 → T017 → T018;
T019, T020, T021 parallel zu T016 bis T018.
```

## Implementation Strategy

1. MVP: Phase 1, 2 und US1. Damit sind neue Instanzen einrichtbar und P-13 fachlich erfüllt.
2. US2 für die Anzeige, dann US3 für Änderungen, zuletzt US4.
3. Nach jeder Story: Tests grün, Commit mit Präfix `006:`.

## Notes

- Jede Umsetzungsaufgabe beginnt mit dem roten Test ihrer Story (Constitution VI).
- Werte der Organisation nie in Logs oder Sicherheitsereignissen (research R4).
- Commits auf Branch `006-organisation`, ein PR für das Feature.
