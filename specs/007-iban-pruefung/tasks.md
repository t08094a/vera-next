---

description: "Aufgabenliste für Feature 007 IBAN prüfen und vervollständigen"
---

# Tasks: IBAN prüfen und vervollständigen

**Input**: Entwurfsdokumente in `specs/007-iban-pruefung/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md),
[asvs-level2.md](asvs-level2.md)

**Tests**: Pflicht. Constitution VI verlangt für jede Verhaltensänderung zuerst einen
fehlschlagenden Test. Testaufgaben stehen vor der zugehörigen Umsetzung und MÜSSEN vor ihr rot
sein. Tests mit Zeitbezug laufen mit fester Uhr (`TestClock`, Europe/Berlin).

**Organization**: Aufgaben nach User Stories. Reihenfolge nach plan.md: US1 → US2. US1 ist das
MVP und hängt nicht von der Bundesbank-Datei ab.

## Format: `[ID] [P?] [Story] Beschreibung`

- **[P]**: parallel ausführbar (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: zugehörige User Story (US1, US2 aus spec.md)
- Regeln stehen in [data-model.md](data-model.md); Aufgaben verweisen darauf und wiederholen sie
  nicht.

## Path Conventions

- Abkürzungen: `…/banking/` = `backend/src/main/java/de/vera/next/banking/`,
  `…/mandate/` = `backend/src/main/java/de/vera/next/mandate/`,
  `…/test/banking/` = `backend/src/test/java/de/vera/next/banking/` (entsprechend für andere
  Module)
- Frontend: `frontend/src/`, Unit-Tests neben dem Code, E2E unter `frontend/e2e/`
- Vertrag: Die Ergänzung `contracts/openapi.yaml` wird in
  `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammengeführt (Quelle für
  `npm run generate:api`)

---

## Phase 1: Setup (gemeinsame Infrastruktur)

**Purpose**: Nutzungsrecht der Datei, Vertrag, Entscheidungsdokument

- [ ] T001 Hinweise im Impressum der Deutschen Bundesbank zur Nutzung der Bankleitzahlendatei lesen und Ergebnis mit Quelle in research R10 eintragen. Erlauben sie die Auslieferung des Auszugs nicht: US2 anhalten und Jochen fragen (US1 läuft weiter)
- [ ] T002 [P] `specs/007-iban-pruefung/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammenführen (Version 1.8.0; `FORMAT` für `bankAccount.iban` ersetzen; `bankAccount.bank` in `Mandate`) und `npm --prefix frontend run generate:api` ausführen
- [ ] T003 [P] ADR `docs/adr/0013-iban-pruefung-und-bankverzeichnis.md` prüfen und mit der Umsetzung auf „Angenommen“ setzen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Modul `banking`, Ländertabelle, gemeinsame Testfälle

- [ ] T004 Architekturtest `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java` um die Regeln aus contracts/modules.md erweitern (`banking` → nur `shared`; kein HTTP-Client in `banking`; `mandate` nutzt nur veröffentlichte Typen von `banking`); muss rot sein
- [ ] T005 Modulgerüst `…/banking/package-info.java` (`@ApplicationModule`, `allowedDependencies = {"shared"}`), `…/banking/README.md`; `…/mandate/package-info.java` um `banking` ergänzen; T004 wird grün
- [ ] T006 [P] Ländertabelle `backend/src/main/resources/iban/sepa-countries.json` nach data-model.md aus dem IBAN-Register von SWIFT und der EPC-Liste der SEPA-Länder (EPC409-09) erstellen; Quellen und Stand im Kopf von `…/banking/README.md`
- [ ] T007 [P] Gemeinsame Testfälle `backend/src/test/resources/iban/cases.json`: je Land das Beispiel aus dem IBAN-Register (gültig) und abgeleitete Negativfälle (eine Stelle zu kurz/lang, Buchstabe an Ziffernstelle, Prüfziffer ±1), dazu Nicht-SEPA-Länder mit gültiger Prüfziffer, Sonderzeichen, Leerzeichen, Kleinbuchstaben, 35 Zeichen, leere Zeichenkette, Steuerzeichen, `<script>`; je Fall erwarteter Code nach data-model.md

**Checkpoint**: Modul und Testgrundlage stehen; Stories können beginnen.

---

## Phase 3: User Story 1 – Fehlerhafte IBAN schon bei der Eingabe erkennen (Priority: P1) 🎯 MVP

**Goal**: Formular und Server prüfen nach Land; Fehler sind vor dem Speichern sichtbar.

**Independent Test**: spec.md US1, Independent Test

### Tests für US1

- [ ] T008 [P] [US1] `…/test/banking/IbanRulesTest.java`: liest `cases.json`, prüft jeden Fall gegen `IbanRules.check`; dazu Ladeprüfung der Tabelle (Summe der Abschnitte + 4 = Länge, doppelte Länder, unbekannte `kind` → Start schlägt fehl); muss rot sein
- [ ] T009 [P] [US1] `…/test/mandate/MandateIbanIT.java`: Anlage und Änderung mit jedem Fehlercode → 422 mit `bankAccount.iban` und Code, ohne Eingabewert, nichts gespeichert; gültige ausländische IBAN wird gespeichert; Fehlercode `FORMAT` kommt nicht mehr vor (FR-001 bis FR-003, FR-011)
- [ ] T010 [P] [US1] `frontend/src/shared/format/ibanRules.test.ts`: liest dieselbe `cases.json` und erwartet dasselbe Urteil von `checkIban` (FR-002, SC-001); muss rot sein
- [ ] T011 [P] [US1] `frontend/src/features/mandates/MandateForm.test.tsx` erweitern: Vierergruppen beim Tippen und Einfügen ohne Cursorsprung, „gültig“ bei gültiger IBAN, keine Fehlermeldung während des Tippens, Fehler mit Art beim Verlassen, Texte aus contracts/ui.md mit Land und Zeichenzahlen, kein Korrekturvorschlag (FR-004, FR-005)
- [ ] T012 [P] [US1] `frontend/src/features/mandates/MandateDetailPage.test.tsx` erweitern: Hinweis bei gespeicherter IBAN, die die Regeln verletzt (research R8)

### Umsetzung für US1

- [ ] T013 [US1] `…/banking/IbanRules.java`, `IbanViolation.java`, `…/banking/internal/CountryRule.java`, `CountryRuleTable.java` (lädt die Tabelle beim Start, Prüfreihenfolge nach data-model.md); T008 wird grün
- [ ] T014 [US1] `…/mandate/internal/validation/MandateInputValidator.java` auf `IbanRules` umstellen, `IbanValidator.java` und seinen Test entfernen, Fehlercodes nach R7; bestehende Tests, die den Code `FORMAT` für die IBAN erwarten, anpassen; T009 wird grün
- [ ] T015 [US1] `frontend/scripts/generate-iban-rules.mjs` mit `--check`; erzeugt `frontend/src/shared/format/ibanRules.generated.ts`; Skripte `generate:iban`, `check:iban` in `frontend/package.json`, `check:iban` in `check` aufnehmen (CI)
- [ ] T016 [US1] `frontend/src/shared/format/iban.ts` um `checkIban` (Ergebnis: gültig oder Code mit Land, erwarteter und tatsächlicher Länge) erweitern; T010 wird grün
- [ ] T017 [US1] IBAN-Feld im Mandatsformular (`MandateForm.tsx`, ggf. eigene Komponente `IbanField.tsx`) und `fieldMessages.ts` nach contracts/ui.md; T011 wird grün
- [ ] T018 [US1] Hinweis in `MandateDetailPage.tsx`; T012 wird grün
- [ ] T019 [US1] E2E `frontend/e2e/us27-iban-pruefen.spec.ts`: Testwerte aus quickstart.md im Formular; Speichern mit ungültiger IBAN nicht möglich; manipulierte Anfrage mit `BR18…` → 422

**Checkpoint**: US1 vollständig und unabhängig prüfbar. Commit `007: …`.

---

## Phase 4: User Story 2 – Bank und BIC zur deutschen IBAN sehen (Priority: P2)

**Goal**: Formular und Detailansicht zeigen Bankname, Ort und BIC aus dem Verzeichnis der Bundesbank.

**Independent Test**: spec.md US2, Independent Test

**Voraussetzung**: T001 ohne Einwand.

### Tests für US2

- [ ] T020 [P] [US2] `tools/bank-directory/BankDirectoryExtractTest.java` (oder `--self-test` im Werkzeug mit eingebetteten Testsätzen): Satzlänge, ISO-8859-1, nur Merkmal 1, Feldregeln aus data-model.md, Abbruch bei Regelverstoß, SHA-256, sortierte und deterministische Ausgabe; muss rot sein
- [ ] T021 [P] [US2] `…/test/banking/BankDirectoryLoaderTest.java`: gültiger Auszug wird geladen; fehlende Datei, doppelte Bankleitzahl, BIC falsch, `<`/`>`/Steuerzeichen in Name oder Ort, fehlende Eigenschaften → Start schlägt fehl; `findForIban` nur für DE
- [ ] T022 [P] [US2] `…/test/banking/BankDirectoryExpiryTest.java` (feste Uhr): vor `validUntil` keine Warnung; danach Warnung `BANK_DIRECTORY_EXPIRED` beim Start und täglich, ohne Daten aus dem Verzeichnis; Anwendung arbeitet weiter (FR-009)
- [ ] T023 [P] [US2] `…/test/banking/BankDirectoryEndpointIT.java`: Antwort nach contracts/openapi.yaml, gzip, `ETag` = `sourceSha256`, 304 bei `If-None-Match`, Antwortgröße komprimiert unter 100 KB
- [ ] T024 [P] [US2] `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` erweitern: `GET /api/bank-directory` nur Vertrauensperson mit beiden Faktoren; Administrator, Rolle Export, Unangemeldete → 401/403 (FR-012, T-B7)
- [ ] T025 [P] [US2] `MandateIbanIT` erweitern: Antwort enthält `bankAccount.bank` für deutsche IBAN, `null` für ausländische und unbekannte; `bank` im Eingang → 400; Mandat, Änderungsprotokoll, Liste und Export ohne Bankangaben (FR-008)
- [ ] T026 [P] [US2] `frontend/src/shared/banking/BankInfo.test.tsx` und `useBankDirectory.test.ts`: Anzeige als Text (Name mit `<b>` wörtlich), Hinweis bei unbekannter Bankleitzahl, keine Anfrage je IBAN, ein Laden je Sitzung, Ladefehler ohne Blockade; Prüfung und Ermittlung über alle Testfälle unter 20 ms je Eingabe gemessen (FR-006, FR-007, FR-012, SC-002)

### Umsetzung für US2

- [ ] T027 [US2] Werkzeug `tools/bank-directory/BankDirectoryExtract.java` (Java-Einzeldatei, keine Abhängigkeiten); T020 wird grün
- [ ] T028 [US2] Aktuelle Fassung (gültig 07.12.2026–07.03.2027) von der Bundesbank herunterladen, mit dem Werkzeug `banking/bank-directory.csv` und `.properties` erzeugen, Herkunft im PR nennen
- [ ] T029 [US2] `…/banking/BankDirectory.java`, `Bank.java`, `…/banking/internal/BankDirectoryLoader.java`, `LoadedBankDirectory.java`; T021 wird grün
- [ ] T030 [US2] `…/banking/internal/BankDirectoryExpiryCheck.java` (Start und täglich, `Clock`); T022 wird grün
- [ ] T031 [US2] `…/banking/internal/web/BankDirectoryController.java`; T023 und T024 werden grün
- [ ] T032 [US2] `…/mandate/internal/web/MandateResponse.java` um `bankAccount.bank` über `BankDirectory`; T025 wird grün
- [ ] T033 [US2] `frontend/src/shared/banking/` (`bankDirectoryApi.ts`, `useBankDirectory.ts`, `BankInfo.tsx`), Einbau in Formular und `MandateDetailPage.tsx`; T026 wird grün
- [ ] T034 [US2] E2E `frontend/e2e/us28-bank-anzeigen.spec.ts`: Bankzeile im Formular und in der Detailansicht, Hinweis bei unbekannter Bankleitzahl, Netzwerkaufzeichnung: nur `GET /api/bank-directory`, keine Anfrage mit IBAN oder Bankleitzahl, kein fremder Host (SC-004)

**Checkpoint**: US1 und US2 vollständig. Commit `007: …`.

---

## Phase 5: Polish & übergreifende Aufgaben

- [ ] T035 [P] `backend/src/test/java/de/vera/next/security/IbanValueLeakIT.java` (oder bestehenden Leck-Test erweitern): abgewiesene IBANs aller Codes erscheinen weder in Antwort noch in Logs (FR-011, T-B9)
- [ ] T036 [P] Dokumentation: `…/banking/README.md` vervollständigen; `…/mandate/README.md` (Prüfung über `banking`); `specs/001-mandatsverwaltung/data-model.md` Zeile `bankAccount.iban` auf 007 verweisen; `specs/001-mandatsverwaltung/contracts/modules.md` um contracts/modules.md
- [ ] T037 [P] Betrieb: `docs/operations/maintenance.md` Abschnitt „Bankleitzahlenverzeichnis erneuern“ (Termine, Download, Werkzeug, PR, Prüfung des IBAN-Registers); `docs/release-notes.md` (genauere IBAN-Prüfung, Hinweis zu bestehenden ausländischen IBANs, Bankanzeige); `docs/operations/security-inventory.md` (Endpunkt, Fremddaten)
- [ ] T038 [P] ASVS-Nachweise in `specs/007-iban-pruefung/asvs-level2.md` Abschnitt B mit den tatsächlichen Tests ergänzen
- [ ] T039 Ausdrückliche Sicherheitsprüfung (Constitution: Eingabeprüfung, neuer Endpunkt, Fremddaten) gegen plan.md §Threat Model; Ergebnis in `specs/007-iban-pruefung/security-review.md`
- [ ] T040 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Prüfung aus quickstart.md; SC-001 bis SC-004 prüfen

---

## Dependencies & Execution Order

- Phase 1 und 2 vor den Stories; T004 vor T005; T006 und T007 vor T008 und T010.
- US1 (Phase 3) braucht T001 nicht. US2 (Phase 4) braucht T001 ohne Einwand und T013 (gültige IBAN als Voraussetzung der Bankermittlung).
- T027 vor T028 vor T029.
- Phase 5 nach allen Stories; T039 vor T040.

## Parallel Example: User Story 1

```text
T008, T009, T010, T011, T012 gleichzeitig schreiben (verschiedene Testklassen),
danach T013 → T014 (Backend) und parallel T015 → T016 → T017 → T018 (Frontend), zuletzt T019.
```

## Implementation Strategy

1. MVP: Phase 1, 2 und US1. Damit sind fehlerhafte IBANs vor dem Speichern sichtbar und der
   Server prüft je Land.
2. US2 mit Werkzeug, Verzeichnis und Anzeige.
3. Nach jeder Story: Tests grün, Commit mit Präfix `007:`.

## Analyse (2026-12-09)

Abdeckung geprüft: jede Anforderung FR-001 bis FR-012 und SC-001 bis SC-004 hat mindestens eine
Test- und eine Umsetzungsaufgabe. Behoben: Meldungstext in spec.md US1 an contracts/ui.md
angeglichen; Leistungsziel SC-002 hatte keine automatische Prüfung (Constitution, Quality
Standards) und ist jetzt in T026 gemessen. Keine Widersprüche zur Constitution offen.

## Notes

- Jede Umsetzungsaufgabe beginnt mit dem roten Test ihrer Story (Constitution VI).
- IBAN und Bankleitzahl nie in Logs, URLs oder Fehlerantworten (FR-011, FR-012).
- Keine neue Abhängigkeit; kein Zugriff nach außen zur Laufzeit (FR-010).
- Commits auf Branch `007-iban-pruefung`, ein PR für das Feature.
