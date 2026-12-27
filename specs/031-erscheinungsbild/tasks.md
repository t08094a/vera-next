# Tasks: Ansprechendes, einheitliches Erscheinungsbild

**Input**: Design documents from `/specs/031-erscheinungsbild/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/ui.md, quickstart.md, checklists/security.md

**Issue**: [#146](https://github.com/t08094a/vera-next/issues/146)

**Tests**: Pflicht nach Konstitution VI/VII. Jede Aufgabe mit „Test“ wird vor der zugehörigen Umsetzung geschrieben und muss
zuerst fehlschlagen. Vorhandene Tests werden nur nach spec SC-004 angepasst; der Pull Request nennt die Regel.

**Kurzform der Pfade**: `F` = `frontend/src`, `FM` = `F/features/mandates`, `FA` = `F/features/admin`, `UI` = `F/shared/ui`,
`E` = `frontend/e2e`.

**Werte**: data-model.md enthält keine Entitäten mit Feldern, sondern Tokens. Aufgaben verweisen auf dessen Abschnitte und
wiederholen die Werte nicht.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: Kürzel der User Story aus spec.md:
  - US1: Anmelden und Mandate überblicken (P1)
  - US2: Mandat bearbeiten und sicher bestätigen (P2)
  - US3: Verwaltung und übrige Aufgaben (P3)
  - US4: Mit jedem Gerät und mit Hilfsmitteln arbeiten (P1)
  - US5: Nichts geht verloren (P1)

US4 und US5 gelten in jedem Schritt. Ihre Phasen 4 und 5 decken Schritt 1 ab; für die Schritte 2 und 3 stehen ihre Prüfungen
in den Phasen 6 und 7.

## Phase 1: Setup

**T002 ist vorbereitet, aber erst ab dem 2026-12-28 mergefähig** (research R1, Bedingung bei Pull Request 1).

- [x] T001 Ausdrucke sichern, bevor sich etwas ändert (spec FR-017, SC-005): `E/ausdrucke.spec.ts` erzeugt nur mit `E2E_PRINTS` PDFs mit festen, erfundenen Daten: Umstellungsvorschau (008), Beitragseinzug (009), Mandat, Mandat mit offener Rückfrage, Mandat mit offenem Formular, Mandat mit Sitzungswarnung, frühere Version. Gegen den Stand von `main` ausführen, Commit und Ordner im Pull Request nennen; die PDFs bleiben außerhalb des Repositorys (quickstart.md, „Ausdrucke vergleichen“).
- [x] T002 `tailwindcss` 4.3.5, `@tailwindcss/vite` 4.3.5 und `@axe-core/playwright` 4.14.1 als `devDependencies` in frontend/package.json und frontend/package-lock.json, ohne das Mindestalter zu umgehen (research R1, R9; plan T-G3); Plugin in frontend/vite.config.ts.
- [x] T003 [P] Gruppe `tailwind` (`tailwindcss`, `@tailwindcss/*`) in .github/dependabot.yml (research R1).
- [x] T004 [P] E2E-Konten in .github/workflows/ci.yml von `e2e.109` auf `e2e.115`, von `e2eadmin.21` auf `e2eadmin.22` und von `e2eexport.05` auf `e2eexport.06` erhöhen; vorher prüfen, dass kein anderer Zweig sie belegt.
- [x] T005 [P] ADR in docs/adr/0030-erscheinungsbild-mit-tailwind.md: Tailwind statt eigenem CSS oder shadcn/ui, Regeln nur am Bildschirm, zwei Arten der Sperre, älteste Browser, neue Abhängigkeiten mit Lizenz (research R1, R2, R5, R6, R9).

## Phase 2: Foundational (blockiert alle Stories)

- [x] T006 Test frontend/scripts/check-styles.test.mjs mit `node --test` (research R9, spec FR-001, FR-013, FR-018): je ein gutes und ein schlechtes Beispiel für Regel außerhalb von `@media screen`, fremde Adresse und `data:`, Farbwert außerhalb der Token-Datei, `style`-Attribut, zu schwacher Kontrast.
- [x] T007 frontend/scripts/check-styles.mjs, bis T006 grün ist; `check:styles` in frontend/package.json als Teil von `check`, einschließlich T006. Die Farbpaare stehen in data-model.md „Geprüfte Farbpaare“.
- [x] T008 Tokens und Einbindung nur für den Bildschirm in F/styles/app.css nach data-model.md „Farben“, „Schrift, Abstände, Breiten“ und „Ebenen“ (research R2, R3; spec FR-002): Palette abgeschaltet, Gelb nur als Fläche, Systemschrift, `color-scheme: light`.
- [x] T009 Vorgaben für HTML-Elemente in F/styles/base.css (research R4, spec FR-003, FR-008, FR-023): Überschriften, Text, Listen, Felder, Schaltflächen, Links, `fieldset`, Tabellen, gesperrte Elemente, Fokus.
- [x] T010 Bausteine in F/styles/components.css nach contracts/ui.md (spec FR-001, FR-009, FR-010, FR-012, FR-014, FR-016): `primary`, `danger`, `field-error`, `hint`, `notice`, `warning`, `success`, `badge`, `table-scroll`, `actions`, `dialog`, `visually-hidden`; Zeichen über `::before` (research R11), Kontrastmodus, Bewegung nur ohne „Bewegung reduzieren“. `dialog` ist nur ein Kasten im Seitentext; Fenster und Abdunkeln gibt es erst mit den eigenen Klassen von `Modal` und `SidePanel` (research R5, spec FR-019).
- [x] T011 F/styles/app.css vor F/print.css in F/main.tsx einbinden; feste Farben in F/features/search/search.css und FM/mandateList.css durch Tokens ersetzen, ihre Druckregeln bleiben. Nachweis: `check:styles` und Vergleich mit T001.
- [x] T012 [P] `E/support/appearance.ts` (research R9, spec SC-002, SC-003, SC-006): Barrieren mit axe (WCAG 2.0 bis 2.2, A und AA), Breiten 320, 768 und 1280 ohne waagrechtes Scrollen, Verstöße gegen die CSP und fremde Anfragen über die ganze Dauer zählen, auch in der Druckansicht; Bildschirmfoto je Seite und Breite im Bericht, nur erfundene Daten (spec FR-005).
- [x] T013 Tests UI/useReturnFocus.test.tsx und UI/Modal.test.tsx (research R5, R7; spec FR-011, FR-024): Nachbarn bis `body` sind `inert`, außer `data-above-dialogs`; zwei offene Dialoge; Fokus bleibt im Dialog; ohne eigenen ersten Fokus auf der Überschrift; Bildlauf am Anfang; Klick daneben ohne Wirkung; Fokus kehrt zum Auslöser oder zur Überschrift des Abschnitts zurück, nie auf eine endgültige Aktion; Sperre endet auch, wenn der Dialog ohne Schaltfläche verschwindet; ohne `inert` im Browser kein Fehler (spec FR-026).
- [x] T014 UI/useReturnFocus.ts und UI/Modal.tsx, bis T013 grün ist. Vorher Context7 zu `inert` in React 19.
- [x] T015 [P] Test UI/ActionMark.test.tsx, danach UI/ActionMark.tsx (research R10, spec FR-007, FR-014, FR-019) und Einbau in FA/AdminNav.tsx anstelle des Punkts: „!“ mit Rand, Text bei Zeiger und Tastaturfokus, für Screenreader immer. Gehört zur Grundlage, weil `visually-hidden` den bisher sichtbaren Text ausblendet.
- [x] T016 [P] frontend/design.md (spec FR-005): Tokens und Bausteine mit Zweck und erlaubter Verwendung, Regeln für neue Seiten, Liste der endgültigen Aktionen aus spec FR-012, nur erfundene Beispiele; Verweis unter „Nachschlagen“ in CLAUDE.md.
- [x] T017 [P] Release-Hinweise in docs/release-notes.md, Abschnitt 031: sichtbare Änderungen, älteste Browser Chrome 111, Safari 16.4 und Firefox 128 mit Folgen für ältere (spec FR-026), neue Entwicklungspakete, E2E-Konten.

**Checkpoint**: Jede Seite ist schlicht gestaltet und lesbar, Ausdrucke sind unverändert.

**Pull Request 1**: Phasen 1 und 2, dazu Vergleich der Ausdrucke und alle E2E-Dateien wie in T036. Am 2026-12-26 gemergt
(#149, Entscheidung Jochen), weil Vite 8.4.5 schon vorher auf `main` war.

> **Gegenprobe der Sperrdatei am 28.12.2026 nachholen.** Ab 09:26 Uhr in `frontend` ausführen:
> `npm install --package-lock-only`. Der Befehl muss ohne Fehler enden und darf `package-lock.json` nicht ändern.

## Phase 3: User Story 1 - Anmelden und Mandate überblicken (Priority: P1) 🎯 MVP

**Goal**: Anmeldung, Kopfzeile und Mandatsliste sind einheitlich gestaltet.

**Independent Test**: Anmelden, Konto mit Einladungscode anlegen, Zugang zurücksetzen, Mandatsliste filtern und sortieren.

### Kopfzeile und Anmeldung

- [x] T018 [US1] Test `E/us49-erscheinungsbild-grundlage.spec.ts` (Konten ab `e2e.110`): Szenarien 1 bis 4 aus US1, alle Seiten rund um die Anmeldung mit `E/support/appearance.ts`, Rückfrage beim Abmelden, Sitzungswarnung über einem offenen Dialog.
- [x] T019 [P] [US1] Tests in F/app/Layout.test.tsx (spec FR-006): `aria-current="page"` je Menüpunkt, auch auf Unterseiten; Kopfzeile ohne Logo ohne Lücke; Texte unverändert.
- [x] T020 [US1] Kopfzeile in F/app/Layout.tsx und F/features/drafts/DraftsMenuLink.tsx nach contracts/ui.md „Kopfzeile“, bis T019 grün ist: F/app/MenuLink.tsx mit `aria-current` für den ganzen Bereich (`NavLink` kennt nur das Ziel des Links), Logo begrenzt, Umbruch statt eingeklapptem Menü.
- [x] T021 [US1] F/app/LogoutConfirmation.tsx mit `Modal`; „Abmelden“ ist `danger`, wenn Eingaben verloren gehen, sonst Hauptaktion (spec FR-012). Test zuerst in F/app/Layout.test.tsx.
- [x] T022 [US1] F/app/SessionExpiryWarning.tsx mit `data-above-dialogs`, oberster Ebene und Rückkehr des Fokus, ohne Abdunkeln und ohne Sperre (spec FR-011, research R5). Test zuerst in F/app/SessionExpiryWarning.test.tsx: bei offenem `Modal` bedienbar, Eingaben im Dialog bleiben.
- [x] T023 [P] [US1] Klassen für Anordnung und Hauptaktion in F/features/auth/LoginPage.tsx, F/features/auth/SecondFactorPage.tsx, F/features/auth/InitialPasswordPage.tsx und F/features/auth/PasskeyEnrollmentPage.tsx (spec FR-008, FR-009): Beschriftung über dem Feld, eine Hauptaktion, Fehler am Feld.
- [x] T024 [P] [US1] Ebenso in F/features/registration/RegistrationCodePage.tsx, F/features/registration/RegistrationPasswordPage.tsx, F/features/registration/AwaitingApprovalPage.tsx, F/features/registration/PrivacyNotice.tsx, F/features/reset/ResetCodePage.tsx, F/features/reset/ResetPasswordPage.tsx und F/features/reset/ResetDeadline.tsx.

**Pull Request 2**: „Kopfzeile und Anmeldung“, dazu Vergleich der Ausdrucke und alle E2E-Dateien wie in T036.

### Mandatsliste

- [x] T025 [P] [US1] Tests in FM/MandateListPage.test.tsx (spec FR-010, FR-022): Name oder Firma und Mandatsnummer sind Links auf dasselbe Mandat; Klick in die übrige Zeile öffnet nichts; Darüberfahren und Fokus lösen keine Anfrage aus; Status als Marke mit dem Text aus 028.
- [x] T026 [P] [US1] Test UI/StatusBadge.test.tsx, danach UI/StatusBadge.tsx (contracts/ui.md „Mandatsliste“): Text, je Status eigener Rand.
- [x] T027 [US1] FM/MandateListTable.tsx und FM/mandateList.css nach contracts/ui.md „Mandatsliste“ und research R8, bis T025 grün ist: haftende Kopfzeile, Spalte Versicherungsnehmer haftet unter 64 rem, höchstens halbe Breite, 44 Bildpunkte bei Touch; im Druck erscheint der Link am Namen wie Text (F/print.css).
- [x] T028 [P] [US1] Anordnung in FM/MandateListPage.tsx, FM/MandateListSection.tsx, FM/MandateListFilter.tsx und F/features/search/PositionSearchForm.tsx, auch leere Liste, Laden und Fehler.
- [x] T029 [US1] `E/us49-erscheinungsbild-grundlage.spec.ts` um die Mandatsliste ergänzen: Szenario 5 aus US1, Filter und Sortieren, `E/support/appearance.ts`.

**Checkpoint**: Schritt 1 ist gestaltet.

## Phase 4: User Story 4 - Mit jedem Gerät und mit Hilfsmitteln arbeiten (Priority: P1)

**Goal**: Alle Seiten aus Schritt 1 sind auf jedem Gerät und mit Hilfsmitteln bedienbar.

**Independent Test**: Seiten aus Schritt 1 bei drei Breiten, 200 % Schrift, nur mit Tastatur und mit Screenreader bedienen.

- [x] T030 [US4] `E/us49-erscheinungsbild-grundlage.spec.ts` ergänzen (spec FR-013 bis FR-016): nur mit Tastatur, Fokus sichtbar und nicht verdeckt, auch unter der haftenden Kopfzeile; 200 % Schrift bei 320 Bildpunkten; `forcedColors` und `reducedMotion`; dunkles Betriebssystem; Texte für Screenreader unsichtbar.
- [x] T031 [US4] `E/us49-erscheinungsbild-grundlage.spec.ts` um die Mandatsliste mit Touch ergänzen (spec FR-021, FR-022): seitlich und senkrecht wischen, Beginn auf einem Link; kein Mandat öffnet sich, und es gibt keine Anfrage an `/api/mandates/{id}`; Spalte Versicherungsnehmer bleibt stehen; Links 44 Bildpunkte hoch, ohne Überschneidung.
- [x] T032 [US4] Funde aus T030 und T031 in F/styles/base.css, F/styles/components.css und FM/mandateList.css beheben, nicht in einzelnen Seiten, soweit ein Baustein betroffen ist.
- [x] T033 [US4] Grenzfälle aus spec „Edge Cases“ in F/app/Layout.test.tsx und `E/us49-erscheinungsbild-grundlage.spec.ts`: sehr lange Namen, breites und hohes Logo, Konto mit allen Rollen, nicht geladene Gestaltung (CSS-Datei blockiert: Anmelden, Mandatsliste und Abmelden gelingen).

**Checkpoint**: Schritt 1 erfüllt WCAG 2.2 AA in der automatischen Prüfung.

## Phase 5: User Story 5 - Nichts geht verloren (Priority: P1)

**Goal**: Abläufe, Ausdrucke und Schutz sind unverändert.

**Independent Test**: Alle vorhandenen Abnahmetests, Vergleich der Ausdrucke, Prüfung von Anfragen und Sicherheitsvorgaben.

- [x] T034 [US5] Test in `E/us49-erscheinungsbild-grundlage.spec.ts` (spec FR-018, FR-019, SC-006): Alle Seiten der Schritte 2 und 3 sind nach Schritt 1 lesbar und ohne waagrechtes Scrollen, Rückfragen wirken wie bisher, 0 fremde Anfragen, 0 Verstöße gegen die CSP, nichts im Speicher des Browsers. Dazu die Druckansicht einer früheren Version, für die es noch keinen Test gibt: Inhalt und Reihenfolge wie bisher, keine Regel aus F/styles wirkt (spec FR-017). Eigene Konten `e2e.121`, `e2eadmin.23` und `e2eexport.07`. Breite Tabellen aller Seiten stehen dafür schon jetzt in UI/TableScroll.tsx.
- [x] T035 [P] [US5] Nachweis, dass die Sicherheits-Header unverändert sind: `WebHardeningIT` läuft ohne Änderung, backend/src/main/java/de/vera/next/web/internal/SecurityHeadersConfiguration.java bleibt unberührt.
- [x] T036 [US5] Alle E2E-Dateien in frontend/e2e laufen; Ausdrucke mit `E/ausdrucke.spec.ts` neu erzeugen und mit T001 vergleichen (spec FR-004, FR-017, SC-004, SC-005). Abweichungen beheben oder mit der Regel begründen.
- [x] T037 [US5] Freigabe von Schritt 1 durch Jochen an der laufenden Anwendung mit erfundenen Daten in drei Breiten (spec SC-007), nach quickstart.md „Von Hand“, Punkte 1, 2, 5, 7 und 8. Freigegeben am 2026-12-26.

**Pull Request 3**: „Mandatsliste“ und Phasen 4 und 5. Ohne Freigabe beginnt Phase 6 nicht.

## Phase 6: User Story 2 - Mandat bearbeiten und sicher bestätigen (Priority: P2)

**Goal**: Mandatsseiten sind klar gegliedert, Rückfragen stehen als Fenster über der Seite, Formulare neben dem Mandat.

**Independent Test**: Mandat anlegen, Positionen in Gruppen und Räumen erfassen, Fehler auslösen, Version abschließen, Mandat als Fehlanlage löschen.

### Rückfragen

- [x] T038 [US2] Test `E/us50-erscheinungsbild-mandat.spec.ts` (Konten ab `e2e.112`), Teil Rückfragen: Szenarien 3 bis 5 aus US2 bei 320 und 1280 Bildpunkten; Titel, Mandatsnummer und Versicherungsnehmer beim Öffnen sichtbar, auch bei 200 % Schrift; Seite dahinter mit Maus und Tastatur nicht bedienbar; Sitzungswarnung über der Rückfrage; nach dem Sitzungsende keine Mandatsdaten sichtbar, auch über „Zurück“ (spec FR-011, FR-025).
- [x] T039 [P] [US2] Tests in UI/ConfirmDialog.test.tsx (spec FR-011, FR-012; contracts/ui.md „Schaltflächen und Links“): in `Modal`, ohne Angabe `danger`, umkehrbare Bestätigung `primary`; Tasten und erster Fokus wie bisher (001 FR-072).
- [x] T040 [US2] UI/ConfirmDialog.tsx mit `Modal` und der Angabe für umkehrbare Aktionen, bis T039 grün ist; Angabe setzen in FM/LetterActions.tsx (nur „hinzufügen“).
- [x] T041 [US2] Umkehrbare Bestätigungen der Verwaltung nach contracts/ui.md „Schaltflächen und Links“ angeben (spec FR-012): FA/AccountsPage.tsx, FA/InvitationsPage.tsx, FA/ApprovalsPage.tsx (nur Freischalten) und FA/RetentionPage.tsx (nicht „Löschung freigeben“). Tests zuerst in den zugehörigen Testdateien.
- [x] T042 [P] [US2] FM/TerminationDialog.tsx, FM/RevocationDialog.tsx und FM/CloseVersionDialog.tsx mit `Modal`, erster Fokus und Tasten nach der Tabelle in contracts/ui.md; Kündigung ist `danger`, wenn sie sofort archiviert. Tests zuerst in den zugehörigen Testdateien.
- [x] T043 [P] [US2] FM/ExclusionDialog.tsx, FM/ObjectionDialog.tsx und FM/DeletionDialog.tsx ebenso; „Weiter“ ist Hauptaktion, erst die Rückfrage ist `danger`. Tests zuerst in den zugehörigen Testdateien.
- [x] T044 [P] [US2] F/shared/UnsavedChanges.tsx mit `Modal`, „Verwerfen“ ist `danger`. Test zuerst in F/shared/UnsavedChanges.test.tsx.
- [x] T045 [US2] Alle E2E-Dateien in frontend/e2e und Vergleich der Ausdrucke wie T036, auch mit offener Rückfrage.

**Pull Request 4**: „Rückfragen“.

### Formulare neben dem Mandat

- [x] T046 [US2] Test in `E/us50-erscheinungsbild-mandat.spec.ts` (spec FR-020, FR-024, FR-025): Szenarien 6 und 7 aus US2; jedes fokussierbare Element außerhalb des Formulars ist gesperrt, außer „Abmelden“ und dem Lesebereich; „Abmelden“ fragt über dem Formular, „Abbrechen“ erhält alle Eingaben, Bestätigen zeigt die Anmeldung ohne Mandatsdaten; schmal ist auch „Abmelden“ gesperrt; Wechsel der Breite erhält Eingaben und Fokus; Mandat in zweiter Sitzung geändert: Speichern wird abgewiesen, Eingaben bleiben; mit blockierter CSS-Datei gelten die Sperren trotzdem.
- [x] T047 [P] [US2] Test UI/PageLock.test.tsx, danach UI/PageLock.tsx mit `PageLockContext`, `LockedArea` und `LockableLink` (research R6, data-model.md „Zustand der Sperre“): Schaltflächen und Felder gesperrt und angesagt, Link ohne Ziel mit `aria-disabled`, Text bleibt lesbar, `display: contents` in allen Medien (F/print.css), Sperre endet mit dem Formular, auch nach einem Fehler.
- [x] T048 [US2] Test UI/SidePanel.test.tsx, danach UI/SidePanel.tsx (research R6, R7; contracts/ui.md „Formulare neben dem Mandat“): `aria-modal` nur schmal, erster Fokus auf Entwurfsangebot oder Überschrift, Leseposition bleibt, Rückfrage darüber sperrt auch das Formular.
- [x] T049 [US2] F/app/Layout.tsx: `PageLockContext`, `LockedArea` um Logo, Titel, Menü und Hinweise; „Abmelden“ außerhalb, gesperrt nur auf schmalen Bildschirmen (spec FR-020). Test zuerst in F/app/Layout.test.tsx.
- [x] T050 [US2] FM/PositionForm.tsx, FM/PositionGroupForm.tsx und FM/BuildingForm.tsx mit `SidePanel`. Tests zuerst in FM/PositionForm.test.tsx, FM/PositionGroups.test.tsx und FM/BuildingForm.test.tsx.
- [x] T051 [US2] `LockedArea` und `LockableLink` in FM/MandateDetailPage.tsx, FM/PositionsSection.tsx, FM/VersionBar.tsx, FM/VersionHistory.tsx und FM/TerminationSection.tsx; Ziehen bei offenem Formular gesperrt in FM/useHouseholdDrag.ts; Lesebereich mit Tastatur erreichbar. Das Foto einer Position ist ein eigener Link (`<a>`, neuer Tab) und braucht ebenfalls `LockableLink`. Tests zuerst in FM/MandateDetailPage.test.tsx und FM/useHouseholdDrag.test.tsx.
- [x] T052 [US2] Trefferliste neben oder über der Seite in F/features/search/PositionSearchResults.tsx und F/features/search/search.css (research R6, spec „Edge Cases“): gesperrt bei offenem Formular; Kopfzeilen verdecken die gesuchte Position nicht. Test zuerst in F/features/search/PositionSearch.test.tsx.
- [x] T053 [US2] Alle E2E-Dateien und Vergleich der Ausdrucke wie T036, auch mit offenem Formular. Regel für neue Links auf der Mandatsseite in frontend/design.md.

**Pull Request 5**: „Formulare neben dem Mandat“.

### Mandatsseiten

- [x] T054 [US2] `E/us50-erscheinungsbild-mandat.spec.ts` ergänzen: Szenarien 1 und 2 aus US2, alle Seiten, jeder Dialog und jedes Formular aus Schritt 2 mit `E/support/appearance.ts` (spec SC-002), nur mit Tastatur, 200 % Schrift, Kontrastmodus.
- [x] T055 [P] [US2] Mandat anlegen und bearbeiten: FM/MandateForm.tsx, FM/MandateCreatePage.tsx, FM/MandateEditPage.tsx, F/shared/banking/BankInfo.tsx und FM/VatExplanation.tsx (spec FR-008, FR-009): Abschnitte, Fehler am Feld mit `aria-invalid`, eine Hauptaktion.
- [x] T056 [P] [US2] Mandat ansehen: FM/MandateDetailPage.tsx, FM/DetailEntry.tsx, FM/VersionBar.tsx, FM/VersionHistory.tsx, FM/TerminationSection.tsx, FM/LetterActions.tsx, FM/LetterField.tsx, FM/DocumentDownload.tsx und FM/VatConversionPreview.tsx, Status mit `StatusBadge`.
- [x] T057 [P] [US2] Positionen: FM/PositionsSection.tsx, FM/DepreciationPlan.tsx, F/features/search/PositionFilterField.tsx und F/features/search/MissingPosition.tsx (spec FR-010, FR-023): enge Zeilen, Beträge rechtsbündig mit gleich breiten Ziffern, haftende Überschriften; „Foto ersetzen“ ist `danger` (spec FR-012).
- [x] T058 [P] [US2] Frühere Versionen und Übernahme: FM/MandateVersionPage.tsx, FM/VersionPositions.tsx, FM/VersionSummaryView.tsx und FM/LegacyImportPage.tsx.
- [x] T059 [P] [US2] Entwürfe: F/features/drafts/DraftsPage.tsx, DraftOffer.tsx, DraftNotice.tsx, DraftKeptNotice.tsx, DraftStatus.tsx und DraftDifference.tsx im selben Ordner; „Entwurf verwerfen“ ist `danger`, ohne neue Rückfrage (spec FR-012).
- [x] T060 [US2] Alle E2E-Dateien und Vergleich der Ausdrucke wie T036; Release-Hinweise in docs/release-notes.md ergänzen.
- [x] T061 [US2] Freigabe von Schritt 2 durch Jochen (spec SC-007), nach quickstart.md „Von Hand“, Punkte 3, 4, 5, 7 und 8. Freigegeben am 2026-12-27.

**Pull Request 6**: „Mandatsseiten“. Ohne Freigabe beginnt Phase 7 nicht.

## Phase 7: User Story 3 - Verwaltung und übrige Aufgaben (Priority: P3)

**Goal**: Verwaltung, Einstellungen, Zugang, Export und Beitragseinzug sehen aus wie der Rest.

**Independent Test**: Als Administrator alle neun Seiten mit und ohne offene Aktion öffnen, mit den Rollen „Export“ und „Lastschrift“ deren Seiten.

### Verwaltung

- [x] T062 [US3] Test `E/us51-erscheinungsbild-verwaltung.spec.ts` (`e2eadmin.22`, `e2eexport.06`, `e2e.114`; `e2e.115` erhält die Rolle „Lastschrift“ im Test wie in us31): Szenarien 1 bis 3 aus US3; Organisation, Einladungen, Freigaben, Konten, Aufbewahrung und ihre Dialoge mit `E/support/appearance.ts`, nur mit Tastatur, 200 % Schrift, Kontrastmodus; endgültige und umkehrbare Bestätigungen unterscheiden sich ohne Farbe. Die übrigen acht Seiten kommen in T066 dazu.
- [x] T063 [P] [US3] FA/AdminNav.tsx nach contracts/ui.md „Navigation der Verwaltung“, neben dem Inhalt ab 64 rem, sonst darüber; Hinweise in FA/BankDirectoryNotice.tsx. Test zuerst in FA/AdminNav.test.tsx. Der gemeinsame Rahmen aller neun Seiten ist FA/AdminPage.tsx mit eigenem Test.
- [x] T064 [P] [US3] Seiten der Organisation: FA/OrganisationPage.tsx, FA/LetterheadSection.tsx, FA/LogoSection.tsx („Logo entfernen“ und das Speichern über ein vorhandenes Logo sind `danger`, spec FR-012), FA/LegacyImportSection.tsx und UI/OrganisationText.tsx.
- [x] T065 [P] [US3] Listen der Verwaltung: FA/AccountsPage.tsx, FA/ApprovalsPage.tsx, FA/InvitationsPage.tsx und FA/RetentionPage.tsx, Tabellen in `TableScroll` (seit T034 vorhanden).

**Pull Request 7**: „Verwaltung“, dazu Vergleich der Ausdrucke und alle E2E-Dateien wie in T036.

### Übrige Seiten

- [x] T066 [US3] `E/us51-erscheinungsbild-verwaltung.spec.ts` um die übrigen acht Seiten aus Schritt 3 und ihre Dialoge ergänzen. Alle Seiten prüft `e2eadmin.22`; außerhalb der Verwaltung meldet der Test dem Browser alle Rollen, weil die Zustände ohnehin aus erfundenen Antworten kommen (`E/support/valueStates.ts`). `e2eexport.06`, `e2e.114` und `e2e.115` braucht er deshalb nicht.
- [x] T067 [P] [US3] Werte der Verwaltung: FA/VatRatesPage.tsx, FA/SumLimitsPage.tsx, FA/SingleItemRulesPage.tsx, FA/ReferenceValuesSection.tsx, FA/ContributionSettingsPage.tsx und FA/ReductionCutoffFields.tsx.
- [x] T068 [P] [US3] F/features/settings/SettingsPage.tsx, F/features/auth/AccountPage.tsx und F/features/auth/Renewal.tsx; Passkey entfernen und neue Ersatzcodes sind `danger`, ohne neue Rückfrage (spec FR-012).
- [x] T069 [P] [US3] F/features/export/ExportPage.tsx, F/features/export/PasswordNotice.tsx, F/features/contribution/ContributionPage.tsx, F/features/contribution/RaisedList.tsx und F/features/contribution/ReferenceDateChoice.tsx; F/features/contribution/PrintMark.tsx und der Ausdruck bleiben unverändert.
- [x] T070 [US3] Alle E2E-Dateien in frontend/e2e und Vergleich der Ausdrucke wie T036.

**Checkpoint**: Alle 31 Seiten sind gestaltet.

## Phase 8: Polish & Cross-Cutting Concerns

- [x] T071 [P] Vollständigkeit (spec SC-001): alle 31 Seiten und alle Dialoge gegen frontend/design.md durchgehen; nicht mehr gebrauchte Klassen und Regeln in F/styles/components.css, FM/mandateList.css und F/features/search/search.css entfernen. Ergebnis: Jede Klasse im CSS wird verwendet. Acht Dialoge fehlten im Aussehenstest und stehen jetzt in `E/us50-erscheinungsbild-mandat.spec.ts`. Datumsfelder zeigen den Rahmen des Fokus auch am Kalendersymbol.
- [x] T072 [P] Endgültige Aktionen (spec FR-012): jede Schaltfläche mit `danger` gegen die Liste in spec FR-012 prüfen und umgekehrt; Abweichungen im Code oder in specs/031-erscheinungsbild/spec.md beheben. Ergebnis: keine Abweichung.
- [x] T073 [P] Dokumentation: docs/release-notes.md, docs/adr/0030-erscheinungsbild-mit-tailwind.md und frontend/design.md auf den Endstand bringen; keine echten Namen, Logos oder Mandatsdaten (spec FR-005).
- [x] T074 Gesamtprüfung: `cd frontend && npm run check`, `./gradlew -p backend check`, alle E2E-Dateien in frontend/e2e auf frischem Stack, Abdeckung neuer Zeilen mit .github/scripts/new-coverage.py.
- [x] T075 Freigabe von Schritt 3 durch Jochen (spec SC-007), nach specs/031-erscheinungsbild/quickstart.md „Von Hand“, alle Punkte. Freigegeben am 2026-12-27.

**Pull Request 8**: „Übrige Seiten“ und Phase 8.

## Dependencies & Execution Order

- **Setup (Phase 1)**: T001 vor jeder Änderung an der Gestaltung; T002 vorbereitet, Merge ab 2026-12-28; T003 bis T005 unabhängig.
- **Foundational (Phase 2)**: nach T001 und T002. T006 vor T007; T008 vor T009 und T010; T011 nach T007, T009 und T010; T013 vor T014; T015 nach T010; T012, T016 und T017 unabhängig.
- **US1 (Phase 3)**: nach Phase 2. T018 und T019 zuerst; T020 vor T021 (gleiche Testdatei); T021, T022, T023 und T024 danach unabhängig. T025 und T026 vor T027; T029 nach T027 und T028.
- **US4 (Phase 4)**: nach US1. T030, T031, T032 und T033 nacheinander (gleiche Dateien).
- **US5 (Phase 5)**: T034 nach T033 (gleiche Datei); T035 nach US1; T036 nach T034 und T035; T037 durch Jochen.
- **US2 (Phase 6)**: nach T037. T038 zuerst; T039 vor T040, T040 vor T041; T042 bis T044 unabhängig von T040; T045 nach allen Rückfragen. T046 zuerst; T047 vor T048 und T049; T048 vor T050; T051 nach T050; T052 nach T049; T053 nach T051 und T052. T054 nach T053; T055 bis T059 nach T054; T060 vor T061.
- **US3 (Phase 7)**: nach T061. T062 vor T063 bis T065; T066 vor T067 bis T069; T070 nach T067 bis T069.
- **Polish (Phase 8)**: nach US3; T071 bis T073 parallel, dann T074, dann T075.

## Parallel Example: Setup und Grundlage

```text
T003 Dependabot  ∥  T004 E2E-Konten  ∥  T005 ADR
T012 appearance.ts  ∥  T015 ActionMark  ∥  T016 design.md  ∥  T017 Release-Hinweise
```

## Parallel Example: User Story 1

```text
T023 Anmelden  ∥  T024 Konto anlegen und zurücksetzen
T025 Test Mandatsliste  ∥  T026 StatusBadge  ∥  T028 Filter
```

## Parallel Example: User Story 5

```text
T035 Sicherheits-Header  ∥  T030 bis T034 (nacheinander)
```

## Parallel Example: User Story 2

```text
T042 Kündigung, Version  ∥  T043 Ausschluss, Widerspruch, Löschung  ∥  T044 Ungesicherte Änderungen
T055 Formular  ∥  T056 Mandat  ∥  T057 Positionen  ∥  T058 Versionen  ∥  T059 Entwürfe
```

## Parallel Example: User Story 3

```text
T063 Navigation  ∥  T064 Organisation  ∥  T065 Listen
T067 Werte  ∥  T068 Konto  ∥  T069 Export, Beitragseinzug
```

US4 hat keine parallelen Aufgaben, weil fast alle dieselbe Testdatei ändern.

## Implementation Strategy

1. **MVP**: Phasen 1 bis 5 (Schritt 1, Pull Requests 1 bis 3). Anmeldung und Mandatsliste sind gestaltet, alles andere ist lesbar
   und auslieferbar. US1 allein genügt nicht, weil US4 und US5 die Bedingungen für jede Auslieferung sind.
2. **Schritt 2**: Phase 6 in drei Pull Requests. Rückfragen vor Formularen, weil die Rückfrage über dem Formular `Modal` braucht.
3. **Schritt 3**: Phasen 7 und 8 in zwei Pull Requests.
4. Jeder Pull Request lässt `main` auslieferbar und vergleicht die Ausdrucke neu.

## Phase 9: Convergence

- [x] T076 Fokus unter der Sitzungswarnung sichtbar halten: Bei 320 × 640 Bildpunkten verdeckt `.session-warning` in F/styles/components.css beim Zurückgehen mit der Tastatur Bedienelemente vollständig. Test zuerst in `E/us49-erscheinungsbild-grundlage.spec.ts`, ohne die Seite zu sperren oder beim Erscheinen zu verschieben (spec FR-011) per FR-013, US4/AC3 (partial)
- [x] T077 Fokus unter der haftenden Trefferliste sichtbar halten: Auf schmalen Bildschirmen verdeckt `.search-results` in F/features/search/search.css Bedienelemente des Mandats vollständig; T052 nennt nur die gesuchte Position. Test zuerst in `E/us50-erscheinungsbild-mandat.spec.ts`, Umsetzung am besten zusammen mit T052 per FR-013, US4/AC3 (partial)
- [ ] T078 Gegenprobe der Sperrdatei ab 2026-12-28, 09:26 Uhr, in `frontend` ausführen: `npm install --package-lock-only` endet ohne Fehler und ändert frontend/package-lock.json nicht; Ergebnis hier vermerken per plan: T-G3 (partial)
- [x] T079 Ersatzcodes (`.recovery-codes` in F/styles/components.css) in der Grundgröße statt in der Größe einer Überschrift zeigen; gleich breite Zeichen und Abstände bleiben per FR-023 (contradicts)
- [x] T080 Benutzte, aber ungeprüfte Farbpaare in `PAIRS` in frontend/scripts/check-styles.mjs und in data-model.md „Geprüfte Farbpaare“ aufnehmen: mindestens `accent` auf `danger-soft` (Link in einer Fehlermeldung), `muted` auf `accent-soft` (Entwurfshinweis unter dem Zeiger) und `control` auf `accent-soft` (Rand der Statusmarke unter dem Zeiger); Test zuerst in frontend/scripts/check-styles.test.mjs per FR-013, plan: `check:styles` (partial)
