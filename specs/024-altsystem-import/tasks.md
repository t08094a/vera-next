# Tasks: Mandate aus dem Altsystem übernehmen

**Input**: Design documents from `/specs/024-altsystem-import/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#76](https://github.com/t08094a/vera-next/issues/76)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen
Umsetzung geschrieben und muss zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und
Angriffsfälle (Konstitution II). Nur künstliche Dateien (FR-015).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Mandate aus einem ZIP-Paket übernehmen (P1)
  - US3: Doppelte Mandatsnummern (P1)
  - US2: Einzelne Datei übernehmen (P2)
  - US4: Import ein- und ausschalten (P2)

## Phase 1: Setup

- [X] T001 Generator `backend/src/test/resources/legacy/generate.py` (Python, nur Standardbibliothek): künstliche Datenbanken nach dem Schema des Altsystems (`client`, `data`, `sums`, `print`, Auszug `article_template`) mit erfundenen Daten erzeugen und mit dem Testschlüssel nach research R1 verschlüsseln; erzeugte Dateien unter backend/src/test/resources/legacy/: `gueltig-1.vera` bis `gueltig-3.vera` (mit Erntewerten, Maschinen, Fahrzeug, Ställen `#1`/`#2`, Räumen, Einzelstück, „Sonstiges“, unbekanntem Artikel), `ohne-ausdruck.vera`, `ohne-nummer.vera` („unbekannt“), `abweichung.vera` (Summe ≠ letzter Ausdruck), `ungueltige-felder.vera`, `beschaedigt.vera`, `falscher-schluessel.vera`, `pdf-als.vera`, `paket.zip`; Angriffsdateien `zip-bombe.zip`, `pfad.zip` (`../`, absolut), `viele-eintraege.zip`, `verhaeltnis.zip`, `sqlite-zyklus.vera`, `sqlite-laenge.vera`, `sqlite-tiefe.vera`; README mit Hinweis „nur erfundene Daten, Testschlüssel nur für Tests“ (research R10)
- [X] T002 [P] OpenAPI 1.27.0 nach contracts/api.md (fünf Endpunkte, `LegacyPreviewEntry`, `LegacyDecision`, `importReview` an Positionen, Verlaufsfeld `LEGACY_IMPORT`, Codes `IMPORT_DISABLED`, `PACKAGE_REJECTED`, `KEY_MISSING`) in specs/001-mandatsverwaltung/contracts/openapi.yaml; Typen mit `cd frontend && npm run generate:api`
- [X] T003 [P] Konfiguration `vera.legacy-import.key` (Umgebung `VERA_LEGACY_IMPORT_KEY`, leer als Vorgabe) in backend/src/main/resources/application.yaml und Testschlüssel im Testprofil (data-model.md: Konfiguration `vera.legacy-import.key`); `.env.example` und compose.yaml um die leere Variable ergänzen, nie mit echtem Wert

## Phase 2: Foundational

**Purpose**: Entschlüsselung, Datenbankleser, Paketleser, Einstellung und gemeinsame Typen, die
alle Stories brauchen.

- [X] T004 [P] Test `LegacyFileDecryptorTest` und Umsetzung `LegacyFileDecryptor` in backend/src/main/java/de/vera/next/mandate/internal/legacy/ (research R1; data-model.md: Konfiguration `vera.legacy-import.key`): Seiten zu 4096 Byte, OFB je Seite, Bytes 16–23 der ersten Seite, Prüfung des Datenbankkopfs; falscher Schlüssel, Länge kein Vielfaches von 4096, Schlüssel nicht 16 Zeichen → Fehler ohne Inhalte; `toString` ohne Schlüssel (spec FR-004)
- [X] T005 [P] Test `SqliteReaderTest` und Umsetzung `SqliteReader` in backend/src/main/java/de/vera/next/mandate/internal/legacy/ (research R2): Kopf, `sqlite_master`, Tabellen-B-Bäume, Datensätze, Überlaufseiten; Angriffsdateien `sqlite-zyklus.vera`, `sqlite-laenge.vera`, `sqlite-tiefe.vera` → `FILE_UNREADABLE` ohne Endlosschleife; Grenzen für Seiten, Tiefe, Zeilen (data-model.md: `LegacyFile.rows`, `LegacyFile.prints`); Textkodierung im Kopf muss UTF-8 sein, sonst `FILE_UNREADABLE` (spec FR-004, SC-004)
- [X] T006 [P] Test `LegacyPackageReaderTest` und Umsetzung `LegacyPackageReader` in backend/src/main/java/de/vera/next/mandate/internal/legacy/ (research R3, spec FR-012): Erkennung am Inhalt (ZIP-Signatur, sonst einzelne Datei), nur `.vera`-Einträge, andere übersprungen und genannt, Pfadangriff, ZIP-Bombe, zu viele Einträge, Verhältnis, je Datei 2 MB, entpackt 200 MB; nichts auf die Festplatte; Einträge nacheinander (data-model.md: `LegacyFile.entryId`, `LegacyFile.entryName`)
- [X] T007 Neue Typen: `ChangeAction.IMPORTED`, `SecurityEventType.LEGACY_IMPORT_PERFORMED`, `LEGACY_IMPORT_REJECTED` (Details nur Zahlen und Grund) in backend/src/main/java/de/vera/next/audit/; `UsageKind.LEGACY_IMPORT` (30 je Stunde, fest) in backend/src/main/java/de/vera/next/shared/UsageKind.java und backend/src/main/java/de/vera/next/web/internal/MongoUsageLimiter.java; Liste in backend/src/test/java/de/vera/next/audit/SecurityEventLogIT.java (data-model.md: Änderungen an bestehenden Typen)
- [X] T008 [P] Test und Umsetzung der Größengrenze 25 MB nur für `POST /api/legacy-import/preview` und `POST /api/legacy-import` in backend/src/main/java/de/vera/next/web/internal/RequestSizeLimitFilter.java und backend/src/test/java/de/vera/next/web/RequestSizeLimitFilterTest.java; Multipart-Grenzen in application.yaml (spec FR-012)
- [X] T009 Port `LegacyImportSetting` (`enabled()`) in backend/src/main/java/de/vera/next/organisation/LegacyImportSetting.java; Lesen und Schreiben des Dokuments `organisation/legacy_import` mit Vorgabe aus ohne Dokument (data-model.md: `legacy_import._id`, `legacy_import.enabled`, `legacy_import.version`, `legacy_import.lastChangedAt`, `legacy_import.lastChangedBy`); `enabled()` ist nur wahr mit gesetztem Schlüssel; „Schlüssel vorhanden“ aus derselben Eigenschaft, nie der Schlüssel selbst (spec FR-001; research R6) in backend/src/main/java/de/vera/next/organisation/internal/

**Checkpoint**: Leser und Grenzen grün mit allen Angriffsdateien.

## Phase 3: User Story 1 – Mandate aus einem ZIP-Paket übernehmen (Priority: P1) 🎯 MVP

**Goal**: Paket hochladen, Vorschau je Datei, gewählte Mandate mit offener Version 1 übernehmen.

**Independent Test**: `paket.zip` mit drei gültigen Dateien und einer beschädigten: Vorschau mit drei
übernehmbaren und einem Fehler, nach Bestätigung drei Mandate mit offener Version 1.

- [X] T010 [P] [US1] Test `LegacyArticleMappingTest` und Abbildungstabelle `backend/src/main/resources/mandate/legacy-articles.csv` mit `LegacyArticleMapping` in backend/src/main/java/de/vera/next/mandate/internal/legacy/ (research R4; data-model.md: Abbildungstabelle `legacy-articles.csv`): jede Gruppe des Katalogs, längste Vorsilbe, `#n` als eigene Gruppe, Attribute nach Code, „Sonstiges“ mit eingegebener Bezeichnung, unbekannter Artikel → allgemeine Position der Summe aus der ersten Ziffer, unbekannte Summe → Ablehnung, Zeilen ohne Artikel-ID ignoriert (spec FR-008)
- [X] T011 [P] [US1] Test `LegacyMandateMapperTest` und Umsetzung `LegacyMandateMapper` in backend/src/main/java/de/vera/next/mandate/internal/legacy/ (spec FR-006 bis FR-009; research R4):
  - Name aus Firma oder Vorname und Nachname; Hausnummer am Ende abtrennen, sonst ungültig; Lastschrift bei IBAN; „netto“ → optierend; Notizen → öffentliche Bemerkung (über 2.000 Zeichen → `NOTES_TOO_LONG`)
  - Fax, Telefon und Name der Vertrauensperson nicht übernommen
  - Erntewerte berechnet (Getreide, Futter, Hackfrüchte: Fläche, Ertrag, Preis; Silomais, Futter 2: Menge, Preis); Vorräte und Aufräumarbeiten nur Betrag; leere Zeilen weg
  - Einzelstücke mit Abschreibungsbeginn 1.1. des Folgejahres von „gültig ab“, gekennzeichnet
  - Summen 5 bis 7 aus `sums`; Gesamtsumme alt und „gültig ab“ aus dem letzten Ausdruck nach `Datum`; ohne Ausdruck `needsValidFrom`
  - ungültige Pflichtangaben → `INVALID_FIELDS` mit Feldnamen, ungültige freiwillige weggelassen und genannt
  - Eingaben nach data-model.md: `LegacyFile.client` (genau eine Zeile, sonst `NOT_ONE_MANDATE`), `LegacyFile.sums` (genau eine Zeile)
  - Felder nach data-model.md: `LegacyPreviewEntry.policyholderName`, `.totalSumNew`, `.lastPrintTotal`, `.validFrom`, `.positionCount`, `.notes`, `.errors`, `.needsValidFrom`
  - Version 1 offen, „gültig ab“ und Gesamtsumme alt nach spec FR-007
- [X] T012 [US1] Kennzeichnung `importReview` an Positionen (data-model.md: Änderungen an bestehenden Typen, Mandat `importReview`): speichern, in Antworten der Positionen und der Vorschau der offenen Version ausgeben, beim Speichern der Position über den vorhandenen Endpunkt entfernen (auch ohne inhaltliche Änderung); hindert den Abschluss nicht; Test in backend/src/test/java/de/vera/next/mandate/MandatePositionsIT.java; Umsetzung in backend/src/main/java/de/vera/next/mandate/internal/
- [X] T013 [P] [US1] Test `LegacyImportIT` in backend/src/test/java/de/vera/next/mandate/:
  - Vorschau ohne Speichern; Übernahme mit offener Version 1, Positionen, Gebäude „Wohnhaus“, Gesamtsumme alt, „gültig ab“
  - Fehler einer Datei hindert die übrigen nicht; jede Datei ganz oder gar nicht (spec FR-005)
  - Abweichung der Summe genannt, trotzdem übernommen
  - Datei ohne Ausdruck nur mit eingegebenem Datum
  - Protokoll `IMPORTED` je Mandat; Ereignis `LEGACY_IMPORT_PERFORMED` mit Zahlen
  - Sperre ohne Briefkopf (`SETTINGS_INCOMPLETE`) und ohne Angaben (`TRUSTED_PERSON_INCOMPLETE`)
  - Import aus → `IMPORT_DISABLED`
  - 31. Import der Stunde → `429`; Grenze der Einzelanlage (10 je Tag) gilt nicht
  - Markerwerte und Dateinamen nicht in Log, Ereignissen, Fehlern und außerhalb der Mandate in der Datenbank
  - geänderte Datei passt nicht zur Entscheidung (`entryId`)
- [X] T014 [US1] Umsetzung `LegacyImportService` in backend/src/main/java/de/vera/next/mandate/internal/legacy/LegacyImportService.java (research R5, R7, R8):
  - Vorschau: Einstellung, Sperren 021/023, Nutzungsgrenze, Paket lesen, je Datei entschlüsseln, lesen, abbilden, prüfen
  - Übernahme: alles erneut, je Datei eigene Transaktion, Validierung wie beim Anlegen, Mandat mit offener Version 1 und Zusammenfassung (020), Protokoll `IMPORTED`, Zähler der Mandatsnummern auf mindestens größte übernommene + 1, Ereignisse
  - keine Ablage von Klartext; Logs nur Zähler und Gründe
  - Bezug: spec FR-002 bis FR-009, FR-013, FR-014; data-model.md: `LegacyPreviewEntry.entryId`, `LegacyPreviewEntry.entryName` (nur Anzeige, nie im Log), `LegacyDecision.entryId`, `LegacyDecision.action`, `LegacyDecision.validFrom`
- [X] T015 [US1] Umsetzung `LegacyImportController` in backend/src/main/java/de/vera/next/mandate/internal/legacy/web/LegacyImportController.java nach contracts/api.md: `GET /api/legacy-import/status`, `POST /api/legacy-import/preview` (multipart `file`, optional `assignments`), `POST /api/legacy-import` (multipart `file`, `decisions`); Fehlercodes ohne Inhalte
- [X] T016 [P] [US1] Test `LegacyImportPage.test.tsx` in frontend/src/features/mandates/: Seite nicht verfügbar bei Import aus; Datei wählen, Vorschau als Tabelle mit Hinweisen und Fehlern; Datumsfeld bei fehlendem Ausdruck Pflicht; Auswahl je Datei; Ergebnis mit Links
- [X] T017 [US1] Umsetzung `legacyImportApi.ts` und `LegacyImportPage.tsx` in frontend/src/features/mandates/ (contracts/ui.md); Route `/mandate/uebernahme` in frontend/src/app/Router.tsx; Link „Aus dem Altsystem übernehmen“ auf der Mandatsliste nur bei eingeschaltetem Import; Hinweis „Aus dem Altsystem übernommen – bitte prüfen“ an Positionen mit `importReview`

**Checkpoint**: Paket übernehmen funktioniert ohne Doppelprüfung und ohne Admin-Oberfläche (Schalter per Testdaten).

## Phase 4: User Story 3 – Doppelte Mandatsnummern (Priority: P1)

**Goal**: Keine Doppelanlage; Ersetzen nur eigener, nie abgeschlossener Mandate; fehlende Nummer abfragen.

**Independent Test**: Paket mit schon übernommener offener, schon abgeschlossener und fremder
Nummer sowie `ohne-nummer.vera`: Vorschau bietet nur zulässige Entscheidungen; eingegebene Nummer
wird geprüft.

- [X] T018 [P] [US3] Tests in backend/src/test/java/de/vera/next/mandate/LegacyImportIT.java:
  - eigene offene Nummer → `DUPLICATE_OWN_OPEN`, Ersetzen überschreibt Stammdaten und Positionen der offenen Version 1 (Protokoll `UPDATED`)
  - eigene abgeschlossene → `DUPLICATE_OWN_CLOSED`, nur Überspringen; `REPLACE` → `422`
  - Nummer einer anderen Vertrauensperson → `NUMBER_TAKEN` ohne Angaben, deren Mandat unverändert (SC-005)
  - ohne gültige Nummer → `needsMandateNumber`; eingegebene Nummer über `assignments` wie aus der Datei geprüft; `newNumber` vergibt eine neue
  - gleichzeitige Übernahme derselben Nummer → nur eine gelingt
- [X] T019 [US3] Umsetzung in backend/src/main/java/de/vera/next/mandate/internal/legacy/LegacyImportService.java (spec FR-003, FR-010; research R7): Status je Datei, Ersetzen, Abfrage der Nummer, Prüfung von `assignments`, Vergabe neuer Nummern (data-model.md: `LegacyPreviewEntry.status`, `LegacyPreviewEntry.needsMandateNumber`, `LegacyPreviewEntry.mandateNumber`, `LegacyDecision.mandateNumber`, `LegacyDecision.newNumber`)
- [X] T020 [US3] Frontend: Auswahl „ersetzen“ nur bei `DUPLICATE_OWN_OPEN`, Frage nach zugewiesener Nummer mit Eingabefeld oder „Nein, neue Nummer vergeben“, „Vorschau aktualisieren“ mit `assignments` in frontend/src/features/mandates/LegacyImportPage.tsx; Tests in frontend/src/features/mandates/LegacyImportPage.test.tsx

**Checkpoint**: US1 und US3 bilden den vollständigen Import.

## Phase 5: User Story 2 – Einzelne Datei übernehmen (Priority: P2)

**Goal**: Eine einzelne `*.vera` wie ein Paket mit genau einer Datei.

**Independent Test**: `gueltig-1.vera` hochladen und übernehmen; `pdf-als.vera` wird abgelehnt.

- [X] T021 [P] [US2] Tests in backend/src/test/java/de/vera/next/mandate/LegacyImportIT.java: einzelne Datei übernommen; Datei anderer Art (`pdf-als.vera`) → „keine gültige VERA-Datei“ ohne Inhalte (spec US2, FR-004)
- [X] T022 [US2] Umsetzung, soweit nicht durch T006 gedeckt, in backend/src/main/java/de/vera/next/mandate/internal/legacy/LegacyPackageReader.java; Frontend nimmt `.vera` und `.zip` an in frontend/src/features/mandates/LegacyImportPage.tsx

## Phase 6: User Story 4 – Import ein- und ausschalten (Priority: P2)

**Goal**: Administratoren schalten den Import mit erneuter Anmeldung ein und aus; ohne Schlüssel nicht.

**Independent Test**: Einschalten mit Schlüssel → Vertrauensperson sieht die Seite; ohne Schlüssel `KEY_MISSING`; Ausschalten → Seite meldet „derzeit nicht verfügbar“.

- [X] T023 [P] [US4] Test `LegacyImportSettingIT` in backend/src/test/java/de/vera/next/organisation/: Lesen mit Vorgabe aus, Einschalten mit erneuter Anmeldung, `STALE_VERSION`, `KEY_MISSING` ohne Schlüssel, Verlauf `LEGACY_IMPORT`, Ereignis `ORGANISATION_CHANGED` mit `kind` `LEGACY_IMPORT`, Antwort nennt nur `keyConfigured`; Matrix in backend/src/test/java/de/vera/next/security/AuthorizationMatrixIT.java um alle fünf Operationen
- [X] T024 [US4] Umsetzung `GET`/`PUT /api/admin/organisation/legacy-import` in backend/src/main/java/de/vera/next/organisation/internal/ und web/ (data-model.md: `legacy_import.enabled`, `legacy_import.version`; spec FR-001)
- [X] T025 [P] [US4] Test und Umsetzung des Abschnitts „Import aus dem Altsystem“ in frontend/src/features/admin/LegacyImportSection.tsx, LegacyImportSection.test.tsx und Einbindung in frontend/src/features/admin/OrganisationPage.tsx; Verlaufsbeschriftung `LEGACY_IMPORT` (contracts/ui.md)

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T026 [P] Lokales Prüfwerkzeug (nur Profil `local`) in backend/src/localDev/java/de/vera/next/mandate/localdev/LegacyBackupCheck.java: übernimmt eine echte Sicherung probeweise im Speicher und gibt nur Zahlen aus (Dateien, übernehmbar, abgelehnt je Grund, Abweichungen je Summe); keine Ausgabe von Inhalten, keine Dateien schreiben (research R4, spec FR-015); einmal gegen die Sicherung laufen lassen und die Zahlen im Abschluss melden
- [X] T027 [P] Sicherheits- und Lasttests in backend/src/test/java/de/vera/next/security/ und backend/src/test/java/de/vera/next/mandate/: `HttpSurfaceIT` (neue Endpunkte, Seite `/mandate/uebernahme` in `SecurityConfiguration` und `FrontendRoutes`), `MarkerValueLeakIT` (Markerwerte aus einer Importdatei), `LegacyImportLoadIT` mit künstlichem Paket aus 100 Dateien: Vorschau und Übernahme je unter 60 Sekunden (plan, spec SC-001), zusätzlicher Arbeitsspeicher höchstens 100 MB (spec SC-004); Generator T001 erzeugt dafür `paket-100.zip`
- [X] T028 [P] E2E `us43-altsystem-uebernahme.spec.ts` in frontend/e2e/ (quickstart.md): Administrator schaltet ein, Vertrauensperson übernimmt `paket.zip`, gibt „gültig ab“ ein, prüft ein Mandat; Stack mit Testschlüssel und neuen Konten in .github/workflows/ci.yml und Notiz zum lokalen Stack
- [X] T029 [P] Dokumentation (spec FR-011, FR-016):
  - docs/adr/0024-uebernahme-aus-dem-altsystem.md
  - README von `mandate`, `organisation`, `audit`
  - docs/release-notes.md: Schlüssel `VERA_LEGACY_IMPORT_KEY`, Schalter, nach der Umstellung entfernen
  - docs/operations/: Schlüssel setzen und entfernen
  - docs/operations/security-inventory.md, docs/data-retention.md
  - docs/risk-acceptance.md: kein Abgleich der Vertrauensperson (T-A7)
- [X] T030 Gesamtprüfung: `./gradlew -p backend check`, `cd frontend && npm run check`, E2E auf frischem Stack

## Phase 8: Nachträge nach der Umsetzung (Jochen 2026-12-23)

- [X] T031 Prüfgrenzen um `maxPositions` (Voreinstellung 5000, 100 bis 10000) und `firstMandateNumber` (Voreinstellung 30000, 10000 bis 99999) erweitern: `ClearanceLimitValidation`, `SumLimitsInput`, `OrganisationStore.StoredSumLimits`, `OrganisationService.changeSumLimits` (Verlauf `MAX_POSITIONS`, `FIRST_MANDATE_NUMBER`), Antwort; Port `MandateLimits` in backend/src/main/java/de/vera/next/organisation/ (data-model.md: `sum_limits.maxPositions`, `sum_limits.firstMandateNumber`; spec FR-017, FR-018); Test `ClearanceLimitValidationTest`
- [X] T032 `MandatePositions.add`, `LegacyMandateMapper` und `MandateNumberAllocator.next` lesen die Prüfgrenzen statt fester Werte (200 bzw. 10000) in backend/src/main/java/de/vera/next/mandate/internal/; Tests `MandatePositionsIT.maxPositionsFromSettings`, `CreateMandateIT.firstNumberFromSettings`, `LegacyMandateMapperTest.tooManyPositions`
- [X] T033 OpenAPI (`SumLimits`, `AdminSumLimits`, `SumLimitsChange`, Verlaufsfelder) und Seite „Prüfgrenzen“ mit beiden Feldern in frontend/src/features/admin/SumLimitsPage.tsx; Test `SumLimitsPage.test.tsx`
- [X] T035 Feste Schutzgrenze 7 MB je Mandatsinhalt vor dem Verschlüsseln (`CONTENT_TOO_LARGE` an `positions`) in backend/src/main/java/de/vera/next/mandate/internal/ContentProtection.java, auch in der Vorschau der Übernahme (`MandateImports.check`); Test `ContentSizeLimitTest`; Texte in frontend/src/features/mandates/positionsApi.ts und LegacyImportPage.tsx (Jochen 2026-12-23)
- [X] T036 SonarCloud (PR #109): Entschlüsselung mit `AES/OFB/NoPadding` je Seite statt eines OFB-Stroms von Hand mit `AES/ECB` (java:S5542); `LegacyPackageReader.Entry` mit `equals`, `hashCode` und `toString` über den Inhalt (java:S6218); Testdateien `varianten.vera`, `abgelehnt-zeilen.vera`, `viele-zeilen.vera` für ungetestete Zweige; strenges Datumsformat (`31.02.` ist kein Datum)
- [X] T034 FR-015 bestätigt; Spec, Datenmodell, ADR 0024, Release-Hinweise, Aufbewahrung und Modul-README nachziehen

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001 vor allen Tests mit Dateien; T002 und T003 parallel.
- **Foundational (Phase 2)**: nach Phase 1; T004, T005, T006, T008 parallel; T007 und T009 vor Phase 3.
- **US1 (Phase 3)**: nach Phase 2. T010 und T011 vor T014; T012 vor T014; T015 nach T014; Frontend nach T015.
- **US3 (Phase 4)**: nach T014 (gleiche Dienstklasse).
- **US2 (Phase 5)**: nach Phase 2 und T014.
- **US4 (Phase 6)**: Backend nach T009, unabhängig von US1; Frontend unabhängig.
- **Polish (Phase 7)**: nach allen Stories; T026 nach T014.

## Parallel Example: Foundational

```text
T004 LegacyFileDecryptor  ∥  T005 SqliteReader  ∥  T006 LegacyPackageReader  ∥  T008 Größengrenze
```

## Parallel Example: User Story 1

```text
T010 Abbildungstabelle  ∥  T011 Mapper  ∥  T013 LegacyImportIT  ∥  T016 LegacyImportPage.test
```

## Implementation Strategy

1. **MVP**: Phase 1, 2 und US1 mit Schalter über Testdaten. Ein Paket lässt sich übernehmen.
2. **Dann US3**: Doppelte Nummern und fehlende Nummern; erst danach ausliefern.
3. **Dann US2 und US4**, dann Polish mit lokaler Prüfung gegen eine echte Sicherung.
