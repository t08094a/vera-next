# Tasks: Kündigung und Rücknahme mit Termin und Schreiben

**Input**: Design documents from `/specs/030-kuendigung-ruecknahme-schreiben/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#95](https://github.com/t08094a/vera-next/issues/95)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen. Jede Prüfregel braucht Negativ- und Angriffsfälle (Konstitution II).

**Kurzform der Pfade**: `BJ` = `backend/src/main/java/de/vera/next`, `BM` = `BJ/mandate/internal`,
`BT` = `backend/src/test/java/de/vera/next`, `FM` = `frontend/src/features/mandates`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Rücknahme mit Termin erfassen (P1)
  - US2: Schreiben ablegen (P1)
  - US3: Falsch erfasste Kündigung oder Rücknahme berichtigen (P1)
  - US4: Schreiben an einem archivierten Mandat nachreichen (P2)

## Phase 1: Setup

- [X] T001 OpenAPI in der nächsten freien Version (1.33.0; 1.30.0 belegt 027, 1.31.0 und 1.32.0 belegt 028) nach contracts/api.md in specs/001-mandatsverwaltung/contracts/openapi.yaml: Body der Rücknahme, `Mandate` mit `pastTerminations`, `revocationUndo`, `lettersAddable`, Schemas `Letter` und `PastTermination`, fünf neue Endpunkte mit allen Statuscodes; danach `npm run generate:api` für frontend/src/shared/api/schema.d.ts.
- [X] T002 [P] Vorgangsarten `TERMINATION_RECORDED_IN_ERROR`, `REVOCATION_RECORDED_IN_ERROR`, `LETTER_STORED`, `LETTER_REPLACED`, `LETTER_REMOVED` in BJ/audit/ChangeAction.java; Eintrag in specs/001-mandatsverwaltung/contracts/modules.md.
- [X] T003 [P] Nutzungsart `LETTER_CHANGE` in BJ/shared/UsageKind.java und BJ/web/internal/MongoUsageLimiter.java: 100 je Kalendertag, eigener Zähler (spec FR-025). Test zuerst in BT/web/UsageLimiterIT.java: 100 erlaubt, 101. abgewiesen mit Ereignis, `MANDATE_CHANGE` unberührt.
- [X] T004 [P] 10 MB nur für `PUT` auf den Pfad der Schreiben in BJ/web/internal/RequestSizeLimitFilter.java. Test zuerst in BT/web/RequestSizeLimitFilterTest.java: Grenze, ein Byte darüber, andere Methode, abweichender Pfad.

## Phase 2: Foundational (blockiert alle Stories)

- [X] T005 Test `TerminationHistoryTest` in BT/mandate/internal/: Speichern und Lesen im Dokument mit und ohne Verlauf, bestehendes Dokument ohne neue Felder, jede Regel der Entitäten in data-model.md verletzt, laufende Nummern.
- [X] T006 `LetterReference` in BM/LetterReference.java mit data-model.md `LetterReference.id`, data-model.md `LetterReference.mediaType`, data-model.md `LetterReference.bytes`, data-model.md `LetterReference.storedAt` und data-model.md `LetterReference.addedToArchived`; data-model.md `Termination.letter` in BM/Termination.java, dort unverändert data-model.md `Termination.kind`, data-model.md `Termination.endsOn` und data-model.md `Termination.receivedOn`; BM/PastTermination.java mit data-model.md `PastTermination.termination`, data-model.md `PastTermination.end`, data-model.md `PastTermination.revokedOn` und data-model.md `PastTermination.revocationLetter`; BM/TerminationHistory.java (Nummern, Übergänge ohne Datenbank), bis T005 grün ist.
- [X] T007 Verlauf nach data-model.md `MandateDocument.pastTerminations` neben data-model.md `MandateDocument.termination` als Pflichtangabe in BM/MandateDocument.java; alle Stellen nachziehen, die ein Mandat erzeugen: BM/ArchivingJob.java, BM/MandateImports.java, BM/MandateRetentionService.java, BM/MandateService.java. Den Verlauf bei jeder Löschung entfernen: `markDeleted` in BM/MandateRepository.java und `TOMBSTONE_REMOVES` in BM/MandateRetentionService.java (spec FR-030). Test zuerst in BT/mandate/TerminationIT.java: Verlauf bleibt bei Änderung, Position, Version, Archivierung und Kürzung erhalten; bei Fehlanlage und Widerspruch ist er entfernt; in BT/retention/internal/run/EraseIT.java: nach Fristablauf ist er entfernt.
- [X] T008 Kündigung und Rücknahme aus BM/MandateService.java nach BM/MandateTerminations.java verschieben, ohne Verhalten zu ändern; BM/web/MandateController.java anpassen. Nachweis: BT/mandate/TerminationIT.java und BT/mandate/MandateModuleTest.java bleiben bis auf den Aufruf unverändert grün.
- [X] T009 [P] Aufbewahrungsklassen `pastTerminations`, `termination.revokedOn`, `termination.letter`, `termination.revocationLetter` als pflichtig in BM/RetentionFields.java (spec FR-030); Test zuerst in BT/mandate/RetentionFieldsTest.java.

**Checkpoint**: Der Verlauf lässt sich speichern, sichtbar ist noch nichts.

## Phase 3: User Story 1 - Rücknahme mit Termin erfassen (Priority: P1) 🎯 MVP

**Goal**: Eine Rücknahme verlangt ihren Termin, und das Mandat zeigt den Verlauf.

**Independent Test**: Ein Mandat kündigen, die Rücknahme ohne, mit falschem und mit richtigem Termin erfassen, danach Mandat und Änderungsprotokoll prüfen.

- [X] T010 [P] [US1] Test in BT/mandate/TerminationRulesTest.java (spec FR-001, FR-002, SC-002): Termin fehlt, vor der Kündigung, am selben Tag, heute, morgen, Tageswechsel Europe/Berlin gegenüber UTC.
- [X] T011 [US1] Prüfung des Termins in BM/TerminationRules.java mit den Codes aus contracts/api.md, bis T010 grün ist.
- [X] T012 [US1] Test in BT/mandate/TerminationIT.java (spec FR-001 bis FR-005, FR-023): Rücknahme mit Termin, alle Ablehnungen, mehrfach gekündigt und zurückgenommen, Ausschluss nach Kündigung (`EXCLUDED`, nicht rücknehmbar), archiviert, veraltet, Protokoll mit `termination.revokedOn`, kein Vorgang ohne Protokoll, Zähler `MANDATE_CHANGE`; Status, Liste, Suche, Beitrag und Vorschau zählen nur die geltende Kündigung.
- [X] T013 [US1] Rücknahme mit Termin und Ausschluss mit Verlauf in BM/MandateTerminations.java, BM/web/TerminationRequests.java und BM/web/MandateController.java; Ausgabe von `number` und `pastTerminations` in BM/web/TerminationResponse.java und BM/web/MandateResponse.java, bis T012 grün ist.
- [X] T014 [P] [US1] Feld `beendigung.ruecknahmeEingegangenAm` nur im Verlauf in BJ/export/internal/ExportFormat.java (spec FR-032, research R11); Test zuerst in BT/mandate/MandateExportIT.java, BT/export/ExportContentIT.java und BT/export/internal/ExportFormatContractTest.java; specs/005-export-finanzbehoerde/contracts/export-format.md.
- [X] T015 [P] [US1] `revokeTermination` mit Termin und Meldungen nach contracts/ui.md in FM/terminationApi.ts, Test zuerst in FM/terminationApi.test.ts.
- [X] T016 [US1] `RevocationDialog` in FM/RevocationDialog.tsx mit FM/RevocationDialog.test.tsx (spec FR-003): Pflichtfeld, Hinweise, Fehler am Feld, Abbrechen ändert nichts, Tastatur und Fokus.
- [X] T017 [US1] `TerminationSection` in FM/TerminationSection.tsx mit FM/TerminationSection.test.tsx (spec FR-004, contracts/ui.md): geltend, zurückgenommen, durch Ausschluss ersetzt, Ausschluss, neueste zuerst. Einbau in FM/MandateDetailPage.tsx statt „Vertragsende“ und „Kündigung eingegangen am“, Testdaten in frontend/src/test/mandates.ts.

**Checkpoint**: Rücknahmen haben einen Termin und bleiben sichtbar.

## Phase 4: User Story 2 - Schreiben ablegen (Priority: P1)

**Goal**: Zu Kündigung und Rücknahme lässt sich je ein Schreiben ablegen, öffnen, ersetzen und entfernen.

**Independent Test**: Eine Kündigung mit PDF erfassen, zur Rücknahme später ein Handyfoto ergänzen, beide öffnen, eines ersetzen, eines entfernen; unzulässige Dateien werden abgewiesen.

### Prüfung der Dateien

- [X] T018 [P] [US2] Test `PdfLetterCheckTest` in BT/mandate/internal/ (spec FR-010, FR-012, SC-004; plan T-K2, T-K3), Dateien im Test erzeugt:
  - angenommen: 1 und 20 Seiten, Startansicht, Verweis auf eine Webseite, unveränderte Bytes
  - abgewiesen: 0 und 21 Seiten, Passwort (auch nur Besitzerkennwort), JavaScript, `OpenAction` und `AA` mit Aktion, `Launch`, eingebettete Datei, XFA, RichMedia, auch in nicht verknüpften Objekten und mit `#xx` geschrieben, abgeschnittene Datei, umbenannter Text
  - Objektstrom mit 2 GB entpackt (Datei aus research R4) wird abgewiesen, ohne den Speicher zu füllen; anderer Filter an `ObjStm` und `XRef`; über 50.000 Objekte; tief verschachtelt
- [X] T019 [US2] `PdfLetterCheck` in BM/PdfLetterCheck.java in zwei Stufen nach research R4, bis T018 grün ist. Vorher Context7 zu PDFBox 3 (Laden aus Bytes, Zugriff auf alle Objekte, Verschlüsselung).
- [X] T020 [P] [US2] Längste Seite als Angabe in BM/PhotoProcessing.java, 3.500 für Schreiben ohne Vorschaubild; gemeinsame Begrenzung auf zwei Prüfungen in BM/UploadSlots.java, benutzt von BM/MandatePhotos.java (research R5). Test zuerst in BT/mandate/internal/PhotoProcessingTest.java: 3.500, keine Metadaten, Fotos unverändert 2.000.

### Speicher und Löschung

- [X] T021 [US2] `MandateLetterStore` in BM/MandateLetterStore.java mit data-model.md `MandateLetter._id`, data-model.md `MandateLetter.mandateId`, data-model.md `MandateLetter.content` und data-model.md `MandateLetter.createdAt`; Sammlung und Index in BM/MandateIndexes.java; Rechte in deploy/mongodb/app-role.js und deploy/mongodb/retention-role.js. Test zuerst in BT/mandate/internal/MandateLetterStoreIT.java (verschlüsselt, an die Kennung gebunden, vertauschter Inhalt nicht lesbar) und BT/audit/DatabaseRoleIT.java.
- [X] T022 [US2] Test `LetterRetentionIT` in BT/retention/internal/run/ (spec FR-030, FR-031, SC-006): Kürzung und Einschränkung behalten die Schreiben, vollständige Löschung, Fehlanlage und Widerspruch entfernen alle, auch die früherer Kündigungen; eine Löschsperre hält die automatische Löschung auf.
- [X] T023 [US2] Löschung in BM/MandateRetentionService.java (nur beim Löschen, nicht beim Kürzen) und BM/MandateService.java, bis T022 grün ist.
- [X] T024 [US2] Schlüsselwechsel in BM/KeyMaintenance.java, Test zuerst in BT/mandate/internal/KeyChangeRaceIT.java und BT/mandate/MandateModuleTest.java: Schreiben danach lesbar, Abbruch lässt alles unverändert.
- [X] T025 [P] [US2] Entfallen: Datei und Verweis stehen in derselben Transaktion (research R6), ein `OrphanLetterCleanup` hätte nichts zu tun. Test in BT/mandate/MandateLettersIT.java: Nach einem Fehler beim Protokoll oder an der Version bleibt keine Datei zurück (spec FR-031).

### Endpunkte

- [X] T026 [US2] Test `MandateLettersIT` in BT/mandate/ (spec FR-010 bis FR-013, FR-015, FR-020 bis FR-025; contracts/api.md):
  - Ablegen, Ersetzen, Entfernen, Öffnen für Kündigung und Rücknahme, auch früherer Kündigungen; alte Datei danach gelöscht
  - Ausschluss und Kündigung ohne Rücknahme: `LETTER_NOT_POSSIBLE`; unbekannte Nummer `404`
  - erkanntes statt angegebenes Format, Dateiname, `attachment`, `no-store`, `nosniff`
  - veraltete Version und gescheiterte Transaktion hinterlassen keine Datei; Rücknahme und Ablegen gleichzeitig
  - Protokoll je Vorgang ohne Inhalt; `MANDATE_READ` vor der Ausgabe, ohne Ereignis `503`; abgewiesene Dateien mit `INPUT_REJECTED` und gezählt
  - archiviertes Mandat mit hinterlegtem Schreiben: Ersetzen und Entfernen `409` mit `ARCHIVED_CHANGE_REJECTED` (leere Stelle siehe T037)
- [X] T027 [US2] `MandateLetters` in BM/MandateLetters.java (Ablauf nach research R6), gezieltes Setzen des Verweises in BM/MandateRepository.java, `LetterController` in BM/web/LetterController.java, `letter`, `revocationLetter` und `lettersAddable` in BM/web/MandateResponse.java, bis T026 grün ist.
- [X] T028 [P] [US2] Zugriff (spec FR-020, SC-003): Endpunkte in BT/security/AuthorizationMatrixIT.java, fremde Schreiben für alle Tätigkeiten mit gleicher Antwort und `MANDATE_NOT_ACCESSIBLE` in BT/security/ForeignMandateAccessIT.java, Inhalt und Dateiname in keiner Sammlung und keinem Protokoll in BT/security/MarkerValueLeakIT.java; Schreiben und ihre Vorgänge fehlen im Export in BT/export/ExportContentIT.java.

### Oberfläche

- [X] T029 [P] [US2] FM/lettersApi.ts mit FM/lettersApi.test.ts (Pfade, Meldungen nach contracts/ui.md, kein Dateiname in der Anfrage); Verkleinern auf 3.500 in FM/photoResize.ts, Fotos weiter 2.000.
- [X] T030 [US2] `LetterField` in FM/LetterField.tsx mit FM/LetterField.test.tsx (spec FR-011): Dateiauswahl mit Kamera, Hinweise samt „keine Sterbeurkunde“, Größe und Format vor dem Senden geprüft, Meldung mit dem Feld verknüpft.
- [X] T031 [US2] Schreiben beim Erfassen in FM/TerminationDialog.tsx und FM/RevocationDialog.tsx, Tests zuerst: zwei Anfragen nacheinander mit der neuen Version, Teilerfolg nach contracts/ui.md, Dialog zeigt danach den erfassten Stand.
- [X] T032 [US2] `LetterActions` in FM/LetterActions.tsx mit FM/LetterActions.test.tsx und Einbau in FM/TerminationSection.tsx: Download, Hinzufügen, Ersetzen und Entfernen mit Nachfrage, „Schreiben nicht hinterlegt“, nichts davon im Ausdruck.

**Checkpoint**: Schreiben lassen sich bis zur Archivierung vollständig verwalten.

## Phase 5: User Story 3 - Falsch erfasste Vorgänge berichtigen (Priority: P1)

**Goal**: Kündigung und Rücknahme lassen sich als irrtümlich erfasst aufheben.

**Independent Test**: Eine Kündigung mit Schreiben als irrtümlich entfernen: Mandat und Schreiben sind bereinigt, das Protokoll nennt den eigenen Vorgang. Dasselbe mit einer Rücknahme.

- [X] T033 [US3] Test in BT/mandate/TerminationIT.java (spec FR-006 bis FR-008): beide Berichtigungen mit und ohne Schreiben, Datei gelöscht, eigene Vorgangsart mit alten Werten, `NOT_TERMINATED`, `NOT_REVOKED` ohne Rücknahme, nach erneuter Kündigung und nach Ausschluss, erst Rücknahme dann Kündigung, sofortige Archivierung bei Vertragsende im Vorjahr, archiviert, veraltet, fehlende Bestätigung, fremdes Mandat; Zähler `MANDATE_CHANGE`.
- [X] T034 [US3] Beide Vorgänge in BM/TerminationHistory.java, BM/MandateTerminations.java, BM/web/TerminationRequests.java und BM/web/MandateController.java, `revocationUndo` in BM/web/MandateResponse.java, bis T033 grün ist; Rollen in BT/security/AuthorizationMatrixIT.java.
- [X] T035 [P] [US3] Vorgänge `KUENDIGUNG_IRRTUEMLICH_ERFASST` und `RUECKNAHME_IRRTUEMLICH_ERFASST` in BJ/export/internal/ExportFormat.java, Test zuerst in BT/export/ExportContentIT.java; specs/005-export-finanzbehoerde/contracts/export-format.md.
- [X] T036 [US3] Beide Nachfragen in FM/TerminationSection.tsx, FM/MandateDetailPage.tsx und FM/terminationApi.ts, Tests zuerst: Texte nach contracts/ui.md, Warnung vor sofortiger Archivierung, nur sichtbar wenn möglich, Abbrechen ändert nichts.

**Checkpoint**: US1 bis US3 zusammen sind auslieferbar.

## Phase 6: User Story 4 - Am archivierten Mandat nachreichen (Priority: P2)

**Goal**: Ein fehlendes Schreiben lässt sich nach der Archivierung ergänzen und 24 Stunden lang wieder entfernen.

**Independent Test**: Ein archiviertes Mandat öffnen, ein fehlendes Schreiben ergänzen und prüfen, dass es sich nicht ersetzen und nur in den ersten 24 Stunden entfernen lässt.

- [X] T037 [US4] Test in BT/mandate/MandateLettersIT.java (spec FR-014) mit verstellbarer Uhr: nachreichen mit und ohne `confirmed`, belegte Stelle, 31.12. X+3 und 1.1. X+4, gekürzt, Entfernen nach 23:59 und 24:01 Stunden, vor der Archivierung abgelegtes Schreiben nie entfernbar, danach erneut ergänzen, Vermerke des Löschlaufs und alle anderen Angaben unverändert, Protokoll und Ereignisse, Kündigung mit sofortiger Archivierung und anschließendem Schreiben.
- [X] T038 [US4] Ausnahme in BM/MandateLetters.java nach research R8 mit data-model.md `LetterReference.addedToArchived`, `removableUntil` in BM/web/MandateResponse.java, bis T037 grün ist.
- [X] T039 [US4] Oberfläche in FM/LetterActions.tsx und FM/TerminationDialog.tsx, Tests zuerst: Nachfrage mit Datei, Mandatsnummer und Versicherungsnehmer, „möglich bis …“, eine einzige Nachfrage bei sofortiger Archivierung.

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T040 [P] Leistungstest `LetterPerformanceTest` in backend/src/performanceTest/java/de/vera/next/mandate/internal/: Öffnen von 10 MB höchstens 3 s (spec SC-005), Prüfung eines PDFs mit 20 Seiten unter 2 s.
- [X] T041 [P] E2E: frontend/e2e/us5-kuendigen.spec.ts und frontend/e2e/us7-loeschen.spec.ts an den neuen Dialog anpassen; neu frontend/e2e/us48-kuendigungsschreiben.spec.ts nach quickstart.md mit schmalem Fenster, nur Tastatur und zweitem Konto; Konten e2e.107 bis e2e.109 in .github/workflows/ci.yml.
- [X] T042 [P] Dokumentation (spec FR-033):
  - docs/adr/0029-schreiben-zu-kuendigung-und-ruecknahme.md; Ergänzung docs/adr/0007-read-access-log.md.
  - specs/001-mandatsverwaltung/spec.md (FR-028, FR-064) und specs/004-aufbewahrung-loeschung/spec.md (FR-002) mit Verweis auf 030.
  - docs/data-retention.md: Schreiben und Verlauf, Zweck, Grundlage (zu bestätigen), Hinweis zum Verzeichnis der Verarbeitungstätigkeiten.
  - docs/operations/security-inventory.md, docs/operations/atlas-rolle-veraapp.md (Rechte auf `mandate_letters`), docs/release-notes.md mit dem Hinweis, die Rollen vor VERA auszurollen.
  - backend/src/main/java/de/vera/next/mandate/README.md; docs/risk-acceptance.md enthält R-26 und R-27 schon.
- [X] T043 Gesamtprüfung: `./gradlew -p backend check`, `performanceTest`, `cd frontend && npm run check`, E2E auf frischem Stack.
- [X] T044 Schritte aus specs/030-kuendigung-ruecknahme-schreiben/quickstart.md von Hand, dabei eine Rücknahme mit Scan in unter einer Minute (spec SC-001).

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001 bis T004 unabhängig voneinander.
- **Foundational (Phase 2)**: T005 vor T006, T006 vor T007, T007 vor T008; T009 unabhängig.
- **US1 (Phase 3)**: T010 vor T011; T012 nach T008; T013 nach T011 und T012; T014 nach T013; T015 nach T001; T016 nach T015; T017 nach T016.
- **US2 (Phase 4)**: nach US1. T018 vor T019; T020 unabhängig; T021 vor T022 bis T025; T022 vor T023; T026 vor T027, T027 nach T019 bis T021; T025 nach T026 (gleiche Testdatei); T028 nach T027; T029 vor T030, dann T031 und T032.
- **US3 (Phase 5)**: nach US2, weil Schreiben mit gelöscht werden. T033 vor T034; T035 nach T034; T036 nach T034.
- **US4 (Phase 6)**: nach US2. T037, T038, T039 nacheinander.
- **Polish (Phase 7)**: nach US4; T040 bis T042 parallel, T043 danach, T044 durch Jochen.

## Parallel Example: Setup

```text
T001 OpenAPI  ∥  T002 Vorgangsarten  ∥  T003 Nutzungsgrenze  ∥  T004 Größengrenze
```

## Parallel Example: User Story 1

```text
T010 Regeln für den Termin  ∥  T015 terminationApi
```

## Parallel Example: User Story 2

```text
T018 PDF-Prüfung  ∥  T020 Bilder  ∥  T021 Speicher  ∥  T029 lettersApi
```

## Parallel Example: User Story 3

```text
T035 Export  ∥  T036 Oberfläche (beide nach T034)
```

## Implementation Strategy

1. **MVP**: Phasen 1 bis 3. Die Rücknahme mit Termin ist für sich nutzbar. **Nicht ausliefern ohne US3**: Ohne Berichtigung gäbe es für einen Irrtum keinen ehrlichen Weg mehr.
2. **Dann US2 und US3**, danach US4.
3. **Dann Polish**. Wird 027 (#136) vorher gemergt, zuerst `main` übernehmen (research R12).
