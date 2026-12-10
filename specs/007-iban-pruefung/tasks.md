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

- [x] T001 Hinweise im Impressum der Deutschen Bundesbank zur Nutzung der Bankleitzahlendatei lesen und Ergebnis mit Quelle in research R10 eintragen, ausdrücklich auch zum automatischen Abruf. Erlauben sie Auslieferung oder Abruf nicht: US2 anhalten und Jochen fragen (US1 läuft weiter). Dazu Aufbau der Download-Seite (Link, Linktext mit Gültigkeit) als gekürzte Testseite unter `backend/src/test/resources/banking/` festhalten
- [x] T002 [P] `specs/007-iban-pruefung/contracts/openapi.yaml` in `specs/001-mandatsverwaltung/contracts/openapi.yaml` zusammenführen (Version 1.8.0; `FORMAT` für `bankAccount.iban` ersetzen; `bankAccount.bank` in `Mandate`) und `npm --prefix frontend run generate:api` ausführen
- [x] T003 [P] ADR `docs/adr/0013-iban-pruefung-und-bankverzeichnis.md` prüfen und mit der Umsetzung auf „Angenommen“ setzen

---

## Phase 2: Foundational (blockierende Voraussetzungen)

**Purpose**: Modul `banking`, Ländertabelle, gemeinsame Testfälle

- [x] T004 Architekturtest `backend/src/test/java/de/vera/next/architecture/ModuleStructureTest.java` um die Regeln aus contracts/modules.md erweitern (`banking` → `shared`, `audit`; HTTP-Clients nur in `banking.internal.download`; `mandate` nutzt nur veröffentlichte Typen von `banking`); muss rot sein
- [x] T005 Modulgerüst `…/banking/package-info.java` (`@ApplicationModule`, `allowedDependencies = {"shared", "audit"}`), `…/banking/README.md`; `…/mandate/package-info.java` um `banking` ergänzen; T004 wird grün
- [x] T006 [P] Ländertabelle `backend/src/main/resources/iban/sepa-countries.json` nach data-model.md aus dem IBAN-Register von SWIFT und der EPC-Liste der SEPA-Länder (EPC409-09) erstellen; Quellen und Stand im Kopf von `…/banking/README.md`
- [x] T007 [P] Gemeinsame Testfälle `backend/src/test/resources/iban/cases.json`: je Land das Beispiel aus dem IBAN-Register (gültig) und abgeleitete Negativfälle (eine Stelle zu kurz/lang, Buchstabe an Ziffernstelle, Prüfziffer ±1), dazu Nicht-SEPA-Länder mit gültiger Prüfziffer, Sonderzeichen, Leerzeichen, Kleinbuchstaben, 35 Zeichen, leere Zeichenkette, Steuerzeichen, `<script>`; je Fall erwarteter Code nach data-model.md

**Checkpoint**: Modul und Testgrundlage stehen; Stories können beginnen.

---

## Phase 3: User Story 1 – Fehlerhafte IBAN schon bei der Eingabe erkennen (Priority: P1) 🎯 MVP

**Goal**: Formular und Server prüfen nach Land; Fehler sind vor dem Speichern sichtbar.

**Independent Test**: spec.md US1, Independent Test

### Tests für US1

- [x] T008 [P] [US1] `…/test/banking/IbanRulesTest.java`: liest `cases.json`, prüft jeden Fall gegen `IbanRules.check`; dazu Ladeprüfung der Tabelle (Summe der Abschnitte + 4 = Länge, doppelte Länder, unbekannte `kind` → Start schlägt fehl); muss rot sein
- [x] T009 [P] [US1] `…/test/mandate/MandateIbanIT.java`: Anlage und Änderung mit jedem Fehlercode → 422 mit `bankAccount.iban` und Code, ohne Eingabewert, nichts gespeichert; gültige ausländische IBAN wird gespeichert; Fehlercode `FORMAT` kommt nicht mehr vor (FR-001 bis FR-003, FR-011)
- [x] T010 [P] [US1] `frontend/src/shared/format/ibanRules.test.ts`: liest dieselbe `cases.json` und erwartet dasselbe Urteil von `checkIban` (FR-002, SC-001); muss rot sein
- [x] T011 [P] [US1] `frontend/src/features/mandates/MandateForm.test.tsx` erweitern: Vierergruppen beim Tippen und Einfügen ohne Cursorsprung, „gültig“ bei gültiger IBAN, keine Fehlermeldung während des Tippens, Fehler mit Art beim Verlassen, Texte aus contracts/ui.md mit Land und Zeichenzahlen, kein Korrekturvorschlag (FR-004, FR-005)
- [x] T012 [P] [US1] `frontend/src/features/mandates/MandateDetailPage.test.tsx` erweitern: Hinweis bei gespeicherter IBAN, die die Regeln verletzt (research R8)

### Umsetzung für US1

- [x] T013 [US1] `…/banking/IbanRules.java`, `IbanViolation.java`, `…/banking/internal/CountryRule.java`, `CountryRuleTable.java` (lädt die Tabelle beim Start, Prüfreihenfolge nach data-model.md); T008 wird grün
- [x] T014 [US1] `…/mandate/internal/validation/MandateInputValidator.java` auf `IbanRules` umstellen, `IbanValidator.java` und seinen Test entfernen, Fehlercodes nach R7; bestehende Tests, die den Code `FORMAT` für die IBAN erwarten, anpassen; T009 wird grün
- [x] T015 [US1] `frontend/scripts/generate-iban-rules.mjs` mit `--check`; erzeugt `frontend/src/shared/format/ibanRules.generated.ts`; Skripte `generate:iban`, `check:iban` in `frontend/package.json`, `check:iban` in `check` aufnehmen (CI)
- [x] T016 [US1] `frontend/src/shared/format/iban.ts` um `checkIban` (Ergebnis: gültig oder Code mit Land, erwarteter und tatsächlicher Länge) erweitern; T010 wird grün
- [x] T017 [US1] IBAN-Feld im Mandatsformular (`MandateForm.tsx`, ggf. eigene Komponente `IbanField.tsx`) und `fieldMessages.ts` nach contracts/ui.md; T011 wird grün
- [x] T018 [US1] Hinweis in `MandateDetailPage.tsx`; T012 wird grün
- [x] T019 [US1] E2E `frontend/e2e/us27-iban-pruefen.spec.ts`: Testwerte aus quickstart.md im Formular; Speichern mit ungültiger IBAN nicht möglich; manipulierte Anfrage mit `BR18…` → 422

**Checkpoint**: US1 vollständig und unabhängig prüfbar. Commit `007: …`.

---

## Phase 4: User Story 2 – Bank und BIC zur deutschen IBAN sehen (Priority: P2)

**Goal**: Formular und Detailansicht zeigen Bankname, Ort und BIC aus dem Verzeichnis der
Bundesbank; VERA hält das Verzeichnis selbst aktuell.

**Independent Test**: spec.md US2, Independent Test

**Voraussetzung**: T001 ohne Einwand.

### Tests für US2: Verzeichnis und Anzeige

- [x] T020 [P] [US2] `…/test/banking/BankDirectoryParserTest.java`: Satzlänge, ISO-8859-1, nur Merkmal 1, Feldregeln aus data-model.md (bösartige Sätze: `<script>`, Steuerzeichen, BIC falsch, doppelte Bankleitzahl, abgeschnittene Zeile), SHA-256, sortierte und deterministische Ausgabe; muss rot sein
- [x] T021 [P] [US2] `…/test/banking/BankDirectoryActivationTest.java` (feste Uhr): ausgelieferte Fassung gilt ohne Sammlung; heruntergeladene Fassung erst ab `validFrom`; bei Gleichstand die heruntergeladene; Wechsel ohne Neustart nach der stündlichen Prüfung; fehlerhafte ausgelieferte Fassung → Start schlägt fehl; `findForIban` nur für DE
- [x] T022 [P] [US2] `…/test/banking/BankDirectoryExpiryTest.java` (feste Uhr): vor `validUntil` keine Warnung; danach Warnung `BANK_DIRECTORY_EXPIRED` beim Start und täglich, ohne Inhalte; Anwendung arbeitet weiter (FR-009)
- [x] T023 [P] [US2] `…/test/banking/BankDirectoryEndpointIT.java`: Antwort nach contracts/openapi.yaml, gzip, `ETag` = Prüfsumme der Fassung in Gebrauch, 304 bei `If-None-Match`, komprimiert unter 100 KB
- [x] T024 [P] [US2] `backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java` erweitern: `GET /api/bank-directory` nur Vertrauensperson mit beiden Faktoren; Administrator, Rolle Export, Unangemeldete → 401/403 (FR-012, T-B7)
- [x] T025 [P] [US2] `MandateIbanIT` erweitern: Antwort enthält `bankAccount.bank` für deutsche IBAN, `null` für ausländische und unbekannte; `bank` im Eingang → 400; Mandat, Änderungsprotokoll, Liste und Export ohne Bankangaben (FR-008)
- [x] T026 [P] [US2] `frontend/src/shared/banking/BankInfo.test.tsx` und `useBankDirectory.test.ts`: Anzeige als Text (Name mit `<b>` wörtlich), Hinweis bei unbekannter Bankleitzahl, keine Anfrage je IBAN, ein Laden je Sitzung, Ladefehler ohne Blockade; Prüfung und Ermittlung über alle Testfälle unter 20 ms je Eingabe gemessen (FR-006, FR-007, FR-012, SC-002)

### Umsetzung für US2: Verzeichnis und Anzeige

- [x] T027 [US2] `…/banking/internal/BankDirectoryParser.java`; T020 wird grün
- [x] T028 [US2] ~~Werkzeug `tools/bank-directory/BankDirectoryExtract.java`~~ entfallen: die Bundesbank-Datei liegt unverändert als `banking/blz.txt` bei (Nutzungsbedingungen, research R4/R10), geprüft durch `ShippedBankDirectoryTest`. Ursprünglich: Werkzeug (Java-Einzeldatei, nutzt die Regeln des Parsers, `--self-test`); damit die aktuelle Fassung (gültig 07.12.2026–07.03.2027) als `banking/bank-directory.csv` und `.properties` erzeugen; Herkunft im Commit nennen
- [x] T029 [US2] `…/banking/BankDirectory.java`, `Bank.java`, `…/banking/internal/BundledBankDirectory.java`, `ActiveBankDirectory.java`; T021 wird grün
- [x] T030 [US2] `…/banking/internal/BankDirectoryExpiryCheck.java` (Start und täglich, `Clock`); T022 wird grün
- [x] T031 [US2] `…/banking/internal/web/BankDirectoryController.java`; T023 und T024 werden grün
- [x] T032 [US2] `…/mandate/internal/web/MandateResponse.java` um `bankAccount.bank` über `BankDirectory`; T025 wird grün
- [x] T033 [US2] `frontend/src/shared/banking/` (`bankDirectoryApi.ts`, `useBankDirectory.ts`, `BankInfo.tsx`), Einbau in Formular und `MandateDetailPage.tsx`; T026 wird grün
- [x] T034 [US2] E2E `frontend/e2e/us28-bank-anzeigen.spec.ts`: Bankzeile im Formular und in der Detailansicht, Hinweis bei unbekannter Bankleitzahl, Netzwerkaufzeichnung: nur `GET /api/bank-directory`, keine Anfrage mit IBAN oder Bankleitzahl, kein fremder Host (SC-004)

### Tests für US2: automatischer Abruf (FR-013 bis FR-016)

- [x] T035 [P] [US2] `backend/src/test/java/de/vera/next/audit/DatabaseRoleIT.java` erweitern: `veraApp` darf auf `bank_directory_versions` `find`, `insert`, `remove`, aber kein `update`; `…/test/audit/` für die Ereignistypen `BANK_DIRECTORY_UPDATED`, `BANK_DIRECTORY_REJECTED` mit erlaubten `reason`-Werten; muss rot sein
- [x] T036 [P] [US2] `…/test/banking/BankDirectoryDownloadTest.java` gegen einen lokalen Testserver (nie Internet): Link und Gültigkeit aus der Testseite (T001); abgelehnt werden fremder Host, `http:`, Weiterleitung, `user@host`-Adressen, IP-Adressen, Links außerhalb `/resource/blob/`, Linktext ohne Gültigkeit, Seite über 2 MB, Datei über 10 MB, Zeitüberschreitung; Anfrage ohne Cookies, ohne Kennung der Instanz, `User-Agent: VERA`; Konfiguration mit fremdem Präfix → Start schlägt fehl (FR-013, T-B11, T-B12)
- [x] T037 [P] [US2] `…/test/banking/BankDirectoryPlausibilityTest.java`: unter 3.000 Einträge, über 5 % Wegfall, Gültigkeit nicht an einem Montag in März/Juni/September/Dezember, vor der Fassung in Gebrauch, Dauer außerhalb 80–100 Tage → jeweils eigener Grund (FR-014)
- [x] T038 [P] [US2] `…/test/banking/BankDirectoryDownloadIT.java` (Testcontainers, Testserver, feste Uhr): neue Fassung wird gespeichert, Ereignis `BANK_DIRECTORY_UPDATED` ohne Inhalte; im Voraus veröffentlichte Fassung erst ab `validFrom` in Gebrauch (SC-005); zweiter Lauf und zwei gleichzeitige Läufe übernehmen nur einmal (T-B13); ältere als die vorige Fassung werden entfernt; jede Ablehnung → `BANK_DIRECTORY_REJECTED` mit Grund, bisherige Fassung bleibt; Schalter aus → kein Abruf (FR-015, FR-016)

### Umsetzung für US2: automatischer Abruf

- [x] T039 [US2] `…/audit/SecurityEventType.java` um die zwei Typen; `deploy/mongodb/app-role.js` um `bank_directory_versions`; T035 wird grün
- [x] T040 [US2] `…/banking/internal/download/` (`BundesbankPage`, `BoundedDownload` mit `java.net.http.HttpClient`, `Redirect.NEVER`, Grenzen nach research R12); Konfiguration `VERA_BANK_DIRECTORY_DOWNLOAD`, `VERA_BANK_DIRECTORY_PAGE_URL` mit Präfixprüfung beim Start; T036 wird grün
- [x] T041 [US2] `…/banking/internal/download/Plausibility.java`; T037 wird grün
- [x] T042 [US2] `…/banking/internal/BankDirectoryVersions.java` und `download/BankDirectoryUpdate.java` (täglich 05:30 Uhr Europe/Berlin und nach dem Start bei abgelaufener Fassung); `ActiveBankDirectory` prüft stündlich; T038 wird grün

**Checkpoint**: US1 und US2 vollständig. Commit `007: …`.

---

## Phase 5: Polish & übergreifende Aufgaben

- [x] T043 [P] `backend/src/test/java/de/vera/next/security/IbanValueLeakIT.java` (oder bestehenden Leck-Test erweitern): abgewiesene IBANs aller Codes erscheinen weder in Antwort noch in Logs (FR-011, T-B9)
- [x] T044 [P] Dokumentation: `…/banking/README.md` vervollständigen (Abruf, Schalter, Sammlung, Ereignisse); `…/mandate/README.md` (Prüfung über `banking`); `specs/001-mandatsverwaltung/data-model.md` Zeile `bankAccount.iban` auf 007 verweisen; `specs/001-mandatsverwaltung/contracts/modules.md` um contracts/modules.md
- [x] T045 [P] Betrieb: `docs/operations/maintenance.md` Abschnitt „Bankleitzahlenverzeichnis“ (automatischer Abruf, Ereignisse, was bei `PAGE_CHANGED` und `UNREACHABLE` zu tun ist, Schalter, Aktualisierung der ausgelieferten Fassung je Release); `docs/operations/security-inventory.md` (ausgehende Verbindung `www.bundesbank.de:443`, Endpunkt, Sammlung); `docs/release-notes.md` (Netzwerkfreigabe, genauere IBAN-Prüfung, Hinweis zu bestehenden ausländischen IBANs, Bankanzeige)
- [x] T046 [P] Restrisiko R-20 (nicht signierte Datei, plan.md §Restrisiken) in `docs/risk-acceptance.md` mit Status „vorgelegt“
- [x] T047 [P] ASVS-Nachweise in `specs/007-iban-pruefung/asvs-level2.md` Abschnitt B mit den tatsächlichen Tests ergänzen; ADR 0013 auf „Angenommen“
- [x] T048 Ausdrückliche Sicherheitsprüfung (Constitution: Eingabeprüfung, neuer Endpunkt, ausgehende Verbindung, Fremddaten) gegen plan.md §Threat Model; Ergebnis in `specs/007-iban-pruefung/security-review.md`
- [ ] T049 `./gradlew -p backend check`, `npm --prefix frontend run check`, `npm --prefix frontend run e2e` und die manuelle Prüfung aus quickstart.md; SC-001 bis SC-005 prüfen

---

## Phase 6: Hinweis bei auffälligen Änderungen (R-20 abmildern, FR-017, Entscheidung Jochen 2026-12-10)

**Ziel**: Jeder Administrator sieht in der Verwaltung, wenn eine übernommene Fassung Angaben
bekannter Banken ändert oder VERA eine Fassung ablehnt (außer bei fehlender Erreichbarkeit),
bis er den Hinweis bestätigt. Vorbild: Hinweis zu R-19 (006).

### Tests

- [x] T050 [P] `…/banking/internal/notice/DirectoryChangesTest.java`: Änderungen von Name, Ort, BIC bekannter Bankleitzahlen; neue und weggefallene Bankleitzahlen zählen nicht; höchstens 20, sortiert, Gesamtzahl
- [x] T051 [P] `…/banking/internal/download/BankDirectoryUpdateTest.java` erweitern: übernommene Fassung mit geänderten Einträgen erzeugt einen Hinweis `CHANGED`, ohne Änderungen keinen; Ablehnung erzeugt `REJECTED`, `UNREACHABLE` keinen; dieselbe Ablehnung erneut zählt hoch statt eines neuen Hinweises; ein Fehler beim Speichern des Hinweises verhindert die Übernahme nicht
- [x] T052 [P] `…/banking/BankDirectoryNoticeIT.java`: `GET /api/admin/bank-directory/notices` zeigt offene Hinweise je Administrator, neueste zuerst, höchstens 10; `POST …/review` bestätigt bis einschließlich, kleinere Bestätigung senkt nicht; 404 für unbekannte ID, 422 für falsches Format; TTL- und Zeitindex vorhanden
- [x] T053 [P] `AuthorizationMatrixIT` (nur ADMINISTRATOR mit beiden Faktoren) und `DatabaseRoleIT` (Hinweise: einfügen und ändern ja, entfernen nein; Bestätigungen wie `organisation_reviews`)
- [x] T054 [P] `frontend/src/features/admin/BankDirectoryNotice.test.tsx` und `AdminNav.test.tsx`: Texte nach contracts/ui.md, Bestätigung, kein Hinweis bei Fehler

### Umsetzung

- [x] T055 `…/banking/internal/notice/` (`DirectoryChanges`, `BankDirectoryNotices` mit Indizes); Aufruf in `BankDirectoryUpdate`; T050, T051 werden grün
- [x] T056 `…/banking/internal/web/AdminBankDirectoryNoticeController.java`; `deploy/mongodb/app-role.js`; T052, T053 werden grün
- [x] T057 Frontend: `bankDirectoryNoticeApi.ts`, `BankDirectoryNotice.tsx`, in `AdminNav`; `schema.d.ts` neu erzeugen; T054 wird grün
- [x] T058 Dokumentation: R-20 „abgemildert“ in `docs/risk-acceptance.md`; plan.md (T-B5), security-review.md, asvs-level2.md, data-model, quickstart, ADR 0013, `…/banking/README.md`, `docs/data-retention.md`, `docs/operations/security-inventory.md`, `docs/operations/maintenance.md`, `docs/release-notes.md`
- [x] T059 `./gradlew -p backend check`, `npm --prefix frontend run check`

## Dependencies & Execution Order

- Phase 1 und 2 vor den Stories; T004 vor T005; T006 und T007 vor T008 und T010.
- US1 (Phase 3) braucht T001 nicht. US2 (Phase 4) braucht T001 ohne Einwand und T013 (gültige IBAN als Voraussetzung der Bankermittlung).
- T027 vor T028 vor T029; der automatische Abruf (T035 bis T042) baut auf T027 und T029 auf und kann parallel zu T031 bis T034 laufen.
- Phase 5 nach allen Stories; T048 vor T049.

## Parallel Example: User Story 1

```text
T008, T009, T010, T011, T012 gleichzeitig schreiben (verschiedene Testklassen),
danach T013 → T014 (Backend) und parallel T015 → T016 → T017 → T018 (Frontend), zuletzt T019.
```

## Implementation Strategy

1. MVP: Phase 1, 2 und US1. Damit sind fehlerhafte IBANs vor dem Speichern sichtbar und der
   Server prüft je Land.
2. US2: zuerst Verzeichnis und Anzeige mit der ausgelieferten Fassung, dann der automatische Abruf.
3. Nach jeder Story: Tests grün, Commit mit Präfix `007:`.

## Analyse (2026-12-09)

Abdeckung geprüft: jede Anforderung FR-001 bis FR-012 und SC-001 bis SC-004 hat mindestens eine
Test- und eine Umsetzungsaufgabe. Behoben: Meldungstext in spec.md US1 an contracts/ui.md
angeglichen; Leistungsziel SC-002 hatte keine automatische Prüfung (Constitution, Quality
Standards) und ist jetzt in T026 gemessen. Keine Widersprüche zur Constitution offen.

Nachtrag 2026-12-09 (automatischer Abruf, Entscheidung Jochen): FR-013 bis FR-016 und SC-005
sind durch T035 bis T042 abgedeckt; FR-009/FR-010 angepasst; Threat Model um T-B11 bis T-B14,
Restrisiko R-20 (T046). Tests gehen nie ins Internet (Constitution VI, deterministisch).

## Notes

- Jede Umsetzungsaufgabe beginnt mit dem roten Test ihrer Story (Constitution VI).
- IBAN und Bankleitzahl nie in Logs, URLs oder Fehlerantworten (FR-011, FR-012).
- Keine neue Abhängigkeit; einziger Zugriff nach außen ist der Abruf von `https://www.bundesbank.de/` (FR-010, FR-013).
- Commits auf Branch `007-iban-pruefung`, ein PR für das Feature.
