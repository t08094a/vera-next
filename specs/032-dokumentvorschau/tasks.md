# Tasks: Vorschau für Dokumente und Bilder

**Input**: Design documents from `/specs/032-dokumentvorschau/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/ui.md, quickstart.md, checklists/security.md

**Issue**: [#61](https://github.com/t08094a/vera-next/issues/61)

**Voraussetzung**: je Pull Request ein Stand von 031 auf `main` (031 plan „Umsetzungsreihenfolge“):

- Pull Request 1: Teil 1 von 031 mit `Modal` (erfüllt, #149).
- Pull Requests 2 und 3: die Sitzungswarnung über offenen Dialogen (T021). Sie ist aus Teil 2 von 031 (031 T022) unverändert
  vorgezogen, weil der Rest dieses Teils länger braucht.
- Pull Request 4 (Schreiben): keine. 031 ändert FM/LetterActions.tsx nur in einer Zeile, deshalb am 2026-12-27 vorgezogen.
- Pull Request 5 (Fotos): der Teil von 031, der FM/PositionsSection.tsx umbaut (#159).
- Pull Request 6 (Probedokument, Abschluss): der Teil von 031, der FA/LetterheadSection.tsx und FA/LogoSection.tsx umbaut.

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen.

**Kurzform der Pfade**: `F` = `frontend/src`, `P` = `F/shared/preview`, `FM` = `F/features/mandates`, `FA` = `F/features/admin`,
`UI` = `F/shared/ui`, `E` = `frontend/e2e`.

**Werte**: Regeln zu Feldern stehen in data-model.md, Texte und Bezeichnungen in contracts/ui.md. Aufgaben verweisen darauf und
wiederholen sie nicht.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Versicherungsschein ansehen (P1)
  - US2: Aus der Vorschau drucken und herunterladen (P1)
  - US3: Kündigungs- und Rücknahmeschreiben ansehen (P2)
  - US4: Foto einer Position groß ansehen (P2)
  - US5: Probedokument zum Briefkopf ansehen (P3)

## Phase 1: Setup

- [x] T001 `pdfjs-dist` 6.5.438 als feste Version in frontend/package.json und frontend/package-lock.json, ohne Mindestalter oder die Sperre der Installationsskripte zu umgehen (research R1; plan T-V10; spec FR-028). Vorher neueste Version und offene Sicherheitsmeldungen prüfen; eine andere Version in research.md und plan.md nachtragen.
- [x] T002 [P] E2E-Konten in .github/workflows/ci.yml von `e2e.115` auf `e2e.120` und von `e2eadmin.22` auf `e2eadmin.24` erhöhen; vorher prüfen, dass kein anderer Zweig sie belegt.
- [x] T003 [P] ADR in docs/adr/0031-dokumentvorschau-mit-pdfjs.md (spec FR-040): Wahl der Darstellung, verworfene Wege, unveränderte Content-Security-Policy, eigener Worker-Einstieg, Druck als Bild mit 300 dpi, älteste Browser, neue Abhängigkeit mit Lizenz (research R1 bis R4, R7, R9).

## Phase 2: Foundational (blockiert alle Stories)

### Prüfdateien und Auslieferung

- [x] T004 [P] `E/support/previewFiles.ts` erzeugt im Test PDFs und Bilder nur aus erfundenen Angaben (plan T-V11, research R4, R5): 6 heile Dateien, 5 defekte Dateien aus der Tabelle in R4, PDF mit Links, Formularfeldern und Skript, Seite mit 70 m Kantenlänge, Seite mit 400.000 Kurven, Quer- und gemischte Formate, Scan mit 20 Seiten und 10 MB, Dokument mit 40 Seiten.
- [x] T005 Test frontend/scripts/pdfjs-assets.test.mjs mit `node --test`, als `check:pdfjs` Teil von `check` in frontend/package.json (research R3): kopiert Schriften, beide Dekoder und Lizenztexte in einen Ordner mit der Version, liefert sie im Entwicklungsserver aus, bricht bei fehlender Datei ab.
- [x] T006 Vite-Plugin frontend/scripts/pdfjs-assets.mjs und Einbindung in frontend/vite.config.ts samt Worker als ES-Modul, bis T005 grün ist. Vorher Context7 zu Vite 8. Nachweis am Build: Schriften und Dekoder liegen unter `/assets/pdfjs-<Version>/` (spec FR-022).
- [x] T007 [P] Test in backend/src/test/java/de/vera/next/web/WebHardeningIT.java mit Beispieldateien unter backend/src/test/resources/web-hardening/assets/ (plan „Testing“): `.mjs`, `.js` und Schrift unter `/assets/pdfjs-…` mit passendem Typ, `nosniff` und `immutable`; Content-Security-Policy der Seiten wörtlich wie bisher (spec FR-022).

### Dokument öffnen und zeichnen

- [x] T008 Test P/previewDocument.test.ts mit Attrappe für pdf.js (research R1, R4, R5): Optionen ohne WebAssembly, Systemschriften und Skripte; Format der Antwort, Seitenzahl und Seitenmaße nach data-model.md `PreviewDocument.kind`, `PreviewDocument.pageCount`, `PreviewDocument.pages[n].size`; immer nur eine Seite gleichzeitig; Warnung setzt `PreviewDocument.pages[n].incomplete` nur an dieser Seite (spec FR-030); Text nur nach data-model.md `PreviewDocument.pages[n].text` (spec FR-021, FR-033); Zeitgrenze beendet den Worker, Canvas bleibt in der Grenze (spec FR-023; data-model.md „Feste Schutzgrenzen“); Bibliothek lädt nicht (spec FR-034); keine Texte von pdf.js nach außen oder in die Konsole (spec FR-027); Schließen gibt alles frei (spec FR-026).
- [x] T009 P/pdf.worker.ts: statischer Import des Workers von pdf.js, danach Meldung jeder Warnung ohne Text (research R4, plan T-V9). Test zuerst in P/pdf.worker.test.ts.
- [x] T010 P/previewDocument.ts für PDFs mit dynamischem Import, bis T008 grün ist; Felder nach data-model.md `PreviewDocument.kind`, data-model.md `PreviewDocument.pageCount`, data-model.md `PreviewDocument.pages[n].size`, data-model.md `PreviewDocument.pages[n].incomplete` und data-model.md `PreviewDocument.pages[n].text`. Einzige Stelle neben T009, die pdf.js importiert (plan „Structure Decision“); eine Lint-Regel in frontend/eslint.config.js sichert das.
- [x] T011 [P] Test P/viewState.test.ts, danach P/viewState.ts (spec FR-006, FR-007, FR-009, FR-014): reine Funktionen für data-model.md `ViewState.page`, `ViewState.zoom`, `ViewState.rotation` und `ViewState.layout` mit den Übergängen; Stufen nach research R6.

### Dialog

- [x] T012 [P] Test in UI/Modal.test.tsx, danach große Ausführung in UI/Modal.tsx und F/styles/components.css (contracts/ui.md „Dialog“, spec FR-003): fast ganze Fläche, schmal ganze Fläche; Sperre, Fokus und Klick daneben wie in 031.
- [x] T013 Test P/PreviewPages.test.tsx mit Attrappe des Dokuments (spec FR-006 bis FR-009, FR-030, FR-032, FR-033): breit alle Seiten untereinander und mitlaufende Seitenzahl, schmal genau eine Seite; gezeichnet werden nur sichtbare Seiten und ihre Nachbarn; Zeichnen nach dem Zoomen; Zwei-Finger-Geste; Seitenfläche mit Tastatur scrollbar; Hinweis an der unvollständigen Seite mit „Herunterladen“; Gruppe und Text je Seite; Wechsel der Breite behält die Seite.
- [x] T014 P/PreviewPages.tsx und P/PreviewPage.tsx samt F/styles/components.css, bis T013 grün ist; Hinweis und Text nach data-model.md `PreviewDocument.pages[n].incomplete` und data-model.md `PreviewDocument.pages[n].text`. Größen über das DOM, nicht als `style`-Attribut (plan „Constraints“).
- [x] T015 Test P/DocumentPreview.test.tsx (contracts/ui.md „Dialog“, „Screenreader“, „Meldungen“; data-model.md „PreviewState“): Überschrift nach data-model.md `PreviewRequest.title` und Angaben nach data-model.md `PreviewRequest.details`; Leiste, Seitenfeld mit gültiger und ungültiger Zahl, Sperre an den Enden, Drehen; alle Zustände und Meldungen; Ansagen; Escape und „Schließen“ in jedem Zustand (spec FR-004, FR-006, FR-008, FR-014, FR-023, FR-031, FR-032, FR-034).
- [x] T016 P/DocumentPreview.tsx mit Leiste und „Herunterladen“ aus der geladenen Datei, noch ohne „Drucken“, bis T015 grün ist; Überschrift und Angaben nach data-model.md `PreviewRequest.title` und data-model.md `PreviewRequest.details` (spec FR-010, FR-013).
- [x] T017 Test P/useDocumentPreview.test.tsx (research R11, plan T-V6; spec FR-005, FR-013, FR-025, FR-026, FR-031): Abruf nach data-model.md `PreviewRequest.load` nur im Klick, auch im StrictMode und bei Doppelklick genau einmal; kein Abruf bei Darüberfahren und Fokus; Meldung nach data-model.md `PreviewRequest.describeProblem`; „Erneut versuchen“ ruft einmal ab; Weitergabe von data-model.md `PreviewRequest.origin`; Antwort nach dem Schließen wird verworfen; `pagehide` schließt; Fokus kehrt zurück; Dateien nicht in Adresse, Verlauf oder Browser-Speicher.
- [x] T018 P/useDocumentPreview.tsx, bis T017 grün ist; Abruf und Meldungen nach data-model.md `PreviewRequest.load`, data-model.md `PreviewRequest.describeProblem` und data-model.md `PreviewRequest.origin`.

### Unterlagen

- [x] T019 [P] docs/operations/security-inventory.md: neuer Abschnitt mit Bewertung fremder PDFs, Schutzgrenzen und Überwachung von pdf.js, in Abschnitt 7 die strengeren Fristen für pdf.js; docs/operations/dependency-updates.md: Fristen, Release ohne Vorschau für Schreiben und erneute Prüfdateien (spec FR-028, FR-040).

**Checkpoint**: Der Baustein ist vollständig getestet, aber noch nirgends eingebaut.

**Pull Request 1**: Phasen 1 und 2, dazu Abhängigkeit und E2E-Konten in docs/release-notes.md. Für Nutzer ändert sich nichts.

## Phase 3: User Story 1 - Versicherungsschein ansehen (Priority: P1) 🎯 MVP

**Goal**: Der Versicherungsschein öffnet sich in VERA, ohne dass eine Datei auf dem Gerät entsteht.

**Independent Test**: An allen drei Stellen öffnen, blättern, zoomen und schließen, am Rechner und auf dem Handy; danach ist nichts heruntergeladen.

- [x] T020 [US1] Test `E/us52-vorschau-versicherungsschein.spec.ts` (Konten `e2e.116`, `e2e.117` und `e2eadmin.25`), Teil Ansehen: Szenarien 1 bis 5 aus US1; `E/support/appearance.ts` bei 320, 768 und 1280 Bildpunkten, nur mit Tastatur, 0 Verstöße gegen die CSP und 0 fremde Anfragen (spec FR-022, FR-032, SC-001, SC-007); kein Download-Ereignis.
- [x] T021 [US1] `E/us52-vorschau-versicherungsschein.spec.ts`, Teil Schutz: genau ein Lesezugriff je Öffnen, auch bei doppeltem Antippen (spec FR-025, SC-005); Speicher und Cache des Browsers leer, nach dem Abmelden zeigt „Zurück“ nichts (spec FR-026, SC-006); Sitzungswarnung über der Vorschau bedienbar, nach dem Sitzungsende ist das Dokument weg; fremder Schein und geratene Kennung gleich abgewiesen (spec FR-024, SC-008); eingeschränktes Mandat ohne Vorschau (im Backend, `RestrictedMandateIT`: im Browser lässt es sich nicht herstellen); bei offener Vorschau Konto gesperrt, Mandat eingeschränkt oder Grenze der Lesezugriffe erreicht: geladener Stand bleibt bedienbar, der nächste Abruf wird mit Grund abgewiesen (spec „Edge Cases“, FR-031).
- [x] T022 [US1] `E/us52-vorschau-versicherungsschein.spec.ts`, Teil Darstellung und Zeit: Schein mit 200 Positionen, erste Seite in 2 s, Seitenwechsel und Sprung ans Ende in 1 s (spec SC-002); Schein ohne Warnung (research R4); Schrift bei 400 % in voller Auflösung (spec FR-007); Bibliothek blockiert: Hinweis mit Download (spec FR-034).
- [x] T023 [P] [US1] Tests in FM/DocumentDownload.test.tsx, FM/VersionBar.test.tsx, FM/VersionHistory.test.tsx und FM/MandateVersionPage.test.tsx (contracts/ui.md „Wo die Vorschau angeboten wird“): „Versicherungsschein ansehen“ vorrangig, Download daneben ohne Vorschau, Version im Namen für Screenreader, Gründe wie beim Download, ungespeicherte Eingaben bleiben (spec FR-002, FR-003, FR-031).
- [x] T024 [US1] FM/DocumentDownload.tsx um das Ansehen mit `useDocumentPreview` ergänzen und in FM/VersionBar.tsx, FM/VersionHistory.tsx und FM/MandateVersionPage.tsx einbauen, bis T020 bis T023 grün sind. Nachweis am Build: Bibliothek und Worker sind eigene Dateien unter `/assets/` und nicht Teil des ersten Ladens (spec FR-022).
- [x] T025 [US1] `E/us40-versicherungsschein-dokument.spec.ts` an die geänderte Bezeichnung in der Versionsliste anpassen; der Download bleibt geprüft (spec FR-002).

**Checkpoint**: MVP. Versicherungsscheine lassen sich ansehen und wie bisher herunterladen.

**Pull Request 2**: Phase 3, dazu der Eintrag in docs/release-notes.md.

## Phase 4: User Story 2 - Aus der Vorschau drucken und herunterladen (Priority: P1)

**Goal**: Aus der Vorschau entsteht derselbe Ausdruck und dieselbe Datei wie bisher.

**Independent Test**: Herunterladen und mit der bisherigen Datei vergleichen; drucken und die Seiten mit dem PDF vergleichen.

- [x] T026 [US2] Test `E/us52-vorschau-versicherungsschein.spec.ts`, Teil Drucken und Herunterladen: Szenarien 1 bis 4 aus US2; Dateien Byte für Byte gleich, Name gleich (spec FR-010, SC-003); `page.pdf()` bei vergrößerter und gedrehter Seite 3 gegen das heruntergeladene PDF: Seitenzahl, Inhalt, Lage höchstens 0,5 mm daneben, mindestens 300 dpi (spec FR-011); Titel unverändert (spec FR-027); kein weiterer Lesezugriff (spec FR-013, SC-005).
- [x] T027 [P] [US2] Test P/printDocument.test.ts (research R7, contracts/ui.md „Drucken“; spec FR-011, FR-012, FR-030): alle Seiten ungedreht, PNG oder JPEG nach data-model.md `PreviewRequest.origin`, Hoch- und Querformat nach data-model.md `PreviewDocument.pages[n].size`, Seiten über DIN A4 verkleinert und kleinere nicht vergrößert, Fortschritt, Abbrechen, Aufräumen nach `afterprint`, kein Druck bei unvollständiger Seite, Hinweis ohne `window.print`.
- [x] T028 [US2] P/printDocument.ts und Druckbereich in F/print.css, bis T027 grün ist; Bildformat und Seitenlage nach data-model.md `PreviewRequest.origin` und data-model.md `PreviewDocument.pages[n].size`; der Druckbogen der Netto-Umrechnung (008) und der Dialog sind dabei ausgeblendet.
- [x] T029 [US2] „Drucken“ mit Fortschritt und Abbrechen in P/DocumentPreview.tsx, bis T026 grün ist. Test zuerst in P/DocumentPreview.test.tsx.
- [x] T030 [US2] Bestehende Ausdrucke mit `E/ausdrucke.spec.ts` vor und nach T028 vergleichen, dazu Strg+P bei offener Vorschau (spec FR-012, contracts/ui.md „Drucken“).
- [x] T031 [US2] Probedruck durch Jochen nach quickstart.md „Von Hand“, Punkte 4 und 5, mit erfundenen Daten; Ergebnis im Pull Request.

**Checkpoint**: Der Versicherungsschein lässt sich ohne Umweg prüfen, drucken und speichern.

**Pull Request 3**: Phase 4.

## Phase 5: User Story 3 - Kündigungs- und Rücknahmeschreiben ansehen (Priority: P2)

**Goal**: Fremde Schreiben sind in VERA lesbar, ohne dass ihr Inhalt etwas auslösen kann.

**Independent Test**: PDF, Bild und präparierte PDFs ansehen; nichts wird ausgeführt oder nachgeladen, das Öffnen ist protokolliert.

- [x] T032 [US3] Test `E/us53-vorschau-schreiben-foto.spec.ts` (Konten `e2e.118` und `e2e.119`), Teil Schreiben: Szenarien 1 und 3 bis 7 aus US3; `E/support/appearance.ts`; Schreiben mit 10 MB und 20 Seiten, erste Seite in 3 s (spec SC-002); entferntes und ersetztes Schreiben (spec „Edge Cases“); fremdes Schreiben und geratene Kennung (spec SC-008).
- [x] T033 [US3] `E/us53-vorschau-schreiben-foto.spec.ts`, Teil präparierte Dateien aus T004 über `page.route`: Szenario 2 aus US3, Links, Formular und Skript wirkungslos, 0 fremde Anfragen, riesige und aufwendige Seite, VERA bleibt bedienbar (spec FR-020, FR-023, SC-004).
- [x] T034 [US3] Test `E/us53-vorschau-pruefdateien.spec.ts` in Chromium und Firefox (research R4): Schnittstelle über `page.route` beantwortet, ohne Anmeldung; alle 5 defekten Dateien mit Hinweis und ohne Druck, alle 6 heilen ohne Hinweis (spec FR-030, SC-009), 0 Verstöße gegen die CSP. Dazu Projekt `firefox` nur für diese Datei in frontend/playwright.config.ts und Firefox in .github/scripts/e2e-prepare.sh.
- [x] T035 [P] [US3] Test in P/previewDocument.test.ts, danach Bilder in P/previewDocument.ts (research R8): `createImageBitmap`, eine Seite (data-model.md `PreviewDocument.kind`, data-model.md `PreviewDocument.pageCount`), defektes Bild als nicht darstellbar, Druck auf eine Seite (spec FR-011).
- [x] T036 [P] [US3] Tests in FM/TerminationSection.test.tsx (contracts/ui.md „Wo die Vorschau angeboten wird“, „Screenreader“): Klick öffnet die Vorschau, „Herunterladen“ daneben ohne Vorschau; Titel, Eingangsdatum und Beschreibung nur aus VERA (spec FR-002, FR-004, FR-021, FR-033); Störung bei nicht protokolliertem Lesezugriff (spec FR-025).
- [x] T037 [US3] FM/LetterActions.tsx mit `useDocumentPreview` und getrenntem Download, `PreviewRequest.origin` nach data-model.md als fremd, bis T032, T033, T034 und T036 grün sind.
- [x] T038 [US3] `E/us48-kuendigungsschreiben.spec.ts` an den getrennten Download anpassen (spec FR-002).
- [x] T039 [P] [US3] docs/risk-acceptance.md: R-26 anpassen, R-28 neu (plan „Threat Model“, spec FR-040). Jochen hat am 2026-12-26 zugestimmt, auch dazu, dass das Limit von 15 s beim Zeichnen in einem verdeckten Tab pausiert (research R5); beides in R-28 nennen, Datum und Name eintragen. Weicht das Risiko bei der Umsetzung vom Plan ab, erneut fragen.
- [x] T040 [P] [US3] Ergänzungen in docs/adr/0029-schreiben-zu-kuendigung-und-ruecknahme.md, specs/030-kuendigung-ruecknahme-schreiben/spec.md (FR-021) und backend/src/main/java/de/vera/next/mandate/README.md: Anzeige in VERA neben dem Download (spec FR-040).

**Checkpoint**: Schreiben lassen sich ansehen; jede unvollständige Seite ist als solche erkennbar.

**Pull Request 4**: Phase 5. T039 gehört in denselben Pull Request.

## Phase 6: User Story 4 - Foto einer Position groß ansehen (Priority: P2)

**Goal**: Fotos öffnen sich mit Zoom im Mandat statt in einem eigenen Tab.

**Independent Test**: Auf Handy und Rechner ein Foto öffnen, vergrößern, verschieben, herunterladen, drucken und schließen.

- [X] T041 [US4] Test `E/us53-vorschau-schreiben-foto.spec.ts` (Konto `e2e.120`), Teil Foto: Szenarien 1 bis 3 aus US4; Leseposition und Fokus wie vorher; ein Abruf für Ansehen, Drucken und Herunterladen (spec FR-013); kein neuer Eintrag im Zugriffsprotokoll (spec FR-025, geprüft in `MandatePositionsIT`, weil die Oberfläche das Protokoll nicht zeigt); fremdes Foto abgewiesen (spec SC-008).
- [X] T042 [P] [US4] Tests in FM/PositionsSection.test.tsx (contracts/ui.md „Wo die Vorschau angeboten wird“): Schaltfläche statt Link, Name, Titel der Position in der Vorschau, Dateiname ohne Titel der Position (spec FR-010), kein Abruf des großen Fotos vor dem Klick (spec FR-005).
- [X] T043 [US4] FM/PositionsSection.tsx und FM/positionsApi.ts, bis T041 und T042 grün sind; specs/010-*/spec.md um die Vorschau statt des neuen Tabs ergänzen (spec FR-040).

**Checkpoint**: Schreiben und Fotos nutzen dieselbe Vorschau.

**Pull Request 5**: Phase 6.

## Phase 7: User Story 5 - Probedokument zum Briefkopf ansehen (Priority: P3)

**Goal**: Der Administrator sieht das Probedokument ohne Datei auf dem Gerät.

**Independent Test**: Briefkopf ändern, ohne zu speichern, ansehen, schließen, erneut ändern und ansehen.

- [x] T044 [US5] Test `E/us54-vorschau-probedokument.spec.ts` (Konto `e2eadmin.24`): Szenarien 1 und 2 aus US5 für Briefkopf und Logo; nichts gespeichert; ohne Administratorrolle abgewiesen (spec FR-024, SC-008); `E/support/appearance.ts`. Bestehende Tests in `E/us41-organisation-logo.spec.ts` und `E/us42-vertrauensperson-angaben.spec.ts` bleiben grün; us41 nennt den Download jetzt mit vollem Namen, weil „Probedokument mit diesem Logo“ nach contracts/ui.md auf zwei Schaltflächen passt.
- [x] T045 [P] [US5] Tests in P/useDocumentPreview.test.tsx, FA/LetterheadSection.test.tsx und FA/LogoSection.test.tsx: Dialog erst nach erfolgreichem Abruf nach data-model.md `PreviewRequest.load`, Fehler am Feld wie beim Download, Probe in der Überschrift erkennbar (spec FR-004), Download daneben bleibt.
- [x] T046 [US5] P/useDocumentPreview.tsx, FA/LetterheadSection.tsx und FA/LogoSection.tsx, bis T044 und T045 grün sind; backend/src/main/java/de/vera/next/organisation/README.md ergänzen.

**Checkpoint**: Alle vier Dateiarten aus spec FR-001 haben eine Vorschau.

## Phase 8: Polish & Cross-Cutting Concerns

- [x] T047 [P] docs/data-retention.md: Zweck, Empfänger, Rechtsgrundlage und Speicherdauer unverändert (spec FR-041).
- [x] T048 [P] specs/021-*/spec.md (Ansehen neben Herunterladen), frontend/design.md (große Ausführung des Dialogs, Vorschau als Baustein) und docs/release-notes.md: sichtbare Änderungen, älteste Browser der Vorschau, Druckränder in älterem Safari, neue Abhängigkeit, E2E-Konten (spec FR-034, FR-040; research R2, R7).
- [x] T049 Alle Prüfungen: `./gradlew -p backend check`, `npm run check` in frontend, alle Dateien in frontend/e2e, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py, OSV-Scan. Alle Dateiarten aus spec FR-001 haben eine Vorschau.
- [x] T050 Abnahme durch Jochen nach quickstart.md „Von Hand“, alle Punkte: iPhone, Android, Safari am Mac, Firefox, ein älterer Browser, Screenreader, mehrere Scanner und Handy-Apps mit erfundenen Schreiben (spec FR-034, SC-002; plan „Risiken“). Ergebnisse und Abweichungen in docs/release-notes.md.

**Pull Request 6**: Phasen 7 und 8.

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001 zuerst; T002 und T003 parallel.
- **Foundational (Phase 2)**: nach T001. T005 → T006; T008 → T009 → T010; T013 → T014 → T015 → T016; T017 → T018. T019 ist unabhängig. T013 braucht T011, T015 braucht T012.
- **US1 (Phase 3)**: nach Phase 2.
- **US2 (Phase 4)**: nach US1, weil am Versicherungsschein geprüft wird.
- **US3 (Phase 5)**: nach Phase 2; der Teil „ohne Druck“ in T034 braucht US2.
- **US4 (Phase 6)**: nach T035 (Bilder); der Teil Drucken in T041 braucht US2.
- **US5 (Phase 7)**: nach Phase 2, unabhängig von US3 und US4.
- **Polish (Phase 8)**: T047 und T048 parallel, dann T049, dann T050.

## Parallel Example: Setup und Grundlage

```text
T002 E2E-Konten  ∥  T003 ADR
T004 Prüfdateien  ∥  T007 WebHardeningIT  ∥  T011 viewState  ∥  T012 Modal
```

## Parallel Example: User Story 1

```text
T023 Unit-Tests der drei Stellen  ∥  T020 bis T022 (nacheinander, eine Datei)
```

## Parallel Example: User Story 2

```text
T027 Test printDocument  ∥  T026 E2E Drucken
```

## Parallel Example: User Story 3

```text
T035 Bilder  ∥  T036 Tests Schreiben  ∥  T039 Risikoakzeptanz  ∥  T040 ADR 0029 und 030
```

## Parallel Example: User Story 4 und 5

```text
T042 Tests Position  ∥  T041 E2E Foto
T045 Tests Verwaltung  ∥  T044 E2E Probedokument
```

## Implementation Strategy

1. **MVP**: Phasen 1 bis 3 (Pull Requests 1 und 2). Der Versicherungsschein lässt sich ansehen; gedruckt wird bis Pull Request 3 über den
   Download wie heute.
2. **Drucken**: Phase 4 (Pull Request 3) mit Probedruck.
3. **Schreiben**: Phase 5 (Pull Request 4), zusammen mit R-26 und R-28 in der Risikoakzeptanz.
4. **Fotos**: Phase 6 (Pull Request 5), sobald #159 auf `main` ist.
5. **Abschluss**: Phasen 7 und 8 (Pull Request 6) mit Abnahme auf den Geräten.
6. Jeder Pull Request lässt `main` auslieferbar.
