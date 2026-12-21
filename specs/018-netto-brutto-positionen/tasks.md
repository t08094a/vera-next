# Tasks: Netto oder brutto bei optierenden Mandaten

**Input**: Design documents from `/specs/018-netto-brutto-positionen/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Issue**: [#58](https://github.com/t08094a/vera-next/issues/58)

**Tests**: Pflicht nach Konstitution VI/VII (Test-First, alle Testschichten). Jede Aufgabe mit
„Test“ wird vor der zugehörigen Umsetzung geschrieben und muss zuerst fehlschlagen.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: parallel möglich (andere Dateien, keine offenen Abhängigkeiten)
- **[Story]**: US1 Hinweis auf Nettowerte bei der Bearbeitung, US2 Netto oder brutto an Summen und
  Positionen erkennen (spec.md)

## Phase 1: Setup

Keine Aufgaben: keine neue Abhängigkeit, keine Schnittstelle (plan.md, research R6).

## Phase 2: Foundational

**Purpose**: eine Ableitung des Wertansatzes für alle Anzeigen (research R1).

- [X] T001 Test `valueBasis` in frontend/src/features/mandates/sumGroups.test.ts: `vatDeductible` `true` → `'brutto'` für `householdContents`, `'netto'` für alle acht anderen Summen; `false`, `null` und `undefined` → `undefined` für alle neun Summen (data-model.md: Wertansatz aus `MandateContent.vatDeductible` und `Position.insuredSum`)
- [X] T002 `valueBasis(vatDeductible, field)` mit TSDoc in frontend/src/features/mandates/sumGroups.ts (data-model.md: Wertansatz aus `MandateContent.vatDeductible` und `Position.insuredSum`; FR-001)

**Checkpoint**: `sumGroups.test.ts` grün.

## Phase 3: User Story 1 - Hinweis auf Nettowerte bei der Bearbeitung (Priority: P1) 🎯 MVP

**Goal**: Bei einem optierenden Mandat sieht die Vertrauensperson vor jeder Betragseingabe, ob
netto oder (bei 4) brutto einzugeben ist; bei einem nicht optierenden nichts.

**Independent Test**: Optierendes Mandat, „Position hinzufügen“: Netto-Hinweis nach der
Summenauswahl, bei 4 Brutto-Hinweis; „Mandat bearbeiten“: Hinweis über den Summen; nicht
optierendes Mandat: keine Hinweise.

- [X] T003 [P] [US1] Test in frontend/src/features/mandates/PositionForm.test.tsx: optierendes Mandat (`vatDeductible: true`, data-model.md: `MandateContent.vatDeductible`) zeigt nach „Versicherungssumme“ den Netto-Text aus contracts/ui.md; Wechsel der Summe auf `householdContents` zeigt sofort den Brutto-Text; das Betragsfeld (bei Erntewert das Preisfeld) verweist per `aria-describedby` auf den Hinweis; `vatDeductible` `false` und `null` zeigen keinen Hinweis; Speichern ohne Bestätigung möglich
- [X] T004 [US1] Hinweis nach contracts/ui.md „Positionsformular“ (Stil `notice`, nach der Summenauswahl, `aria-describedby` am Betrag bzw. Preis) mit `valueBasis` und dem gespeicherten `mandate.content.vatDeductible` (research R2, R3; data-model.md: Wertansatz aus `MandateContent.vatDeductible` (gespeichert) und der gewählten Summe `Position.insuredSum`) in frontend/src/features/mandates/PositionForm.tsx
- [X] T005 [P] [US1] Test in frontend/src/features/mandates/MandateForm.test.tsx: bei „Optierend: Ja“ steht der neue Text aus contracts/ui.md „Formular … Mandat bearbeiten“ über den Summen (Anlage und Bearbeitung), der alte Text zu den Einzelwerten 5 bis 7 fehlt; bei „Nein“ oder ohne Angabe kein Hinweis; Wechsel auf „Nein“ blendet ihn sofort aus; bestehende Erwartungen an den alten Text in MandateForm.test.tsx und VatConversionPreview.test.tsx umstellen
- [X] T006 [US1] Optierend-Hinweis ersetzen (Stil `notice`, Text nach contracts/ui.md, Formularwert von „Optierend“ nach research R2, R4; data-model.md: `MandateContent.vatDeductible`, Quelle Formularwert) in frontend/src/features/mandates/MandateForm.tsx

**Checkpoint**: US1 vollständig; MVP.

## Phase 4: User Story 2 - Netto oder brutto an Summen und Positionen erkennen (Priority: P1)

**Goal**: Die Mandatsseite zeigt bei einem optierenden Mandat an den Summen 1 bis 7 und an den
Überschriften im Abschnitt Positionen „netto“ bzw. „brutto“, auch im Druck.

**Independent Test**: Optierendes Mandat mit Positionen unter 2a und 4: Summe 2a und ihre
Überschrift „netto“, 4 „brutto“, Einzelwerte „netto“; nicht optierendes Mandat ohne Zusätze.

- [X] T007 [P] [US2] Test in frontend/src/features/mandates/MandateDetailPage.test.tsx: optierendes Mandat zeigt im Wert der Summen 1 bis 3 und 5 bis 7 „netto“, bei 4 „brutto“ (data-model.md: Wertansatz aus `MandateContent.vatDeductible`); Beschriftungen (`term`) unverändert; nicht optierendes Mandat ohne Zusatz; archiviertes optierendes Mandat mit Zusatz
- [X] T008 [US2] Zusatz „netto“/„brutto“ (Stil `hint`) im Wert jeder Summe mit `valueBasis` (research R5; data-model.md: Wertansatz aus `MandateContent.vatDeductible` je Summe) in frontend/src/features/mandates/MandateDetailPage.tsx
- [X] T009 [P] [US2] Test in frontend/src/features/mandates/PositionsSection.test.tsx: Überschrift jeder Summe im Abschnitt Positionen mit Zusatz „netto“ bzw. bei 4 „brutto“ bei optierendem Mandat (data-model.md: Wertansatz aus `MandateContent.vatDeductible` und `Position.insuredSum`); `aria-label` der Abschnitte unverändert; nicht optierend ohne Zusatz
- [X] T010 [US2] Zusatz in der Überschrift je Summe (research R5; data-model.md: Wertansatz aus `MandateContent.vatDeductible` und `Position.insuredSum` der Summe) in frontend/src/features/mandates/PositionsSection.tsx

**Checkpoint**: US2 vollständig.

## Phase 5: Polish & Cross-Cutting Concerns

- [X] T011 E2E `us37-netto-brutto.spec.ts` (neu, Konto `e2e.91`, research R7): optierendes Mandat anlegen, Positionsformular mit Netto-Hinweis für 2a und Brutto-Hinweis für 4, Mandatsseite mit Zusätzen, im Druck (`page.emulateMedia({ media: 'print' })`) weiterhin sichtbar; zweites, nicht optierendes Mandat ohne Hinweise und Zusätze in frontend/e2e/us37-netto-brutto.spec.ts; E2E-Seeds `e2e.%02g` bis 91 in .github/workflows/ci.yml; Text des Optierend-Hinweises in frontend/e2e/us29-optierend-anlegen.spec.ts umstellen
- [X] T012 [P] Hinweis „ergänzt durch 018“ an 008 FR-003 in specs/008-optierende-mandate/spec.md; Abschnitt „Feature 018“ (keine Schritte vor dem Einspielen, sichtbare Änderungen) in docs/release-notes.md
- [X] T013 Sicherheitsprüfung gegen T-N1 bis T-N3 aus plan.md in specs/018-netto-brutto-positionen/security-review.md
- [X] T014 Volle Prüfung: `cd frontend && npm run check`, `cd backend && ../gradlew check` (unverändert, Absicherung), ganze E2E-Suite auf frischem Stack (Konten bis `e2e.91`), Abläufe 3–6 aus specs/018-netto-brutto-positionen/quickstart.md

## Phase 6: Nachtrag aus dem Code-Review („optierend“ bis X+11, FR-008)

**Goal**: Gekürzte archivierte Mandate behalten „optierend“ und damit die Kennzeichnung (research R9).

- [X] T015 [US2] Test: `vatDeductible` pflichtig in backend/src/test/java/de/vera/next/mandate/RetentionFieldsTest.java; Kürzung behält `vatDeductible` in backend/src/test/java/de/vera/next/retention/internal/run/ReduceIT.java
- [X] T016 [US2] `vatDeductible` in die Klasse „pflichtig“ (data-model.md: `MandateContent.vatDeductible`) in backend/src/main/java/de/vera/next/mandate/internal/RetentionFields.java; Kürzung behält es in backend/src/main/java/de/vera/next/mandate/internal/MandateRetentionService.java
- [X] T017 [US2] Test und Umsetzung: gekürztes Mandat zeigt Abschnitt „Steuer“ mit „Optierend“ und die Kennzeichnung, Hinweis ohne „optierend“ in frontend/src/features/mandates/MandateDetailPage.test.tsx und frontend/src/features/mandates/MandateDetailPage.tsx; E2E frontend/e2e/us20-reduzierte-angaben.spec.ts
- [X] T018 [P] Doku: 004 (spec.md FR-003 und US3-1, research R4, data-model.md, contracts/ui.md, Entwurf Datenschutzhinweise), docs/data-retention.md, docs/release-notes.md
- [X] T019 Volle Prüfung wie T014: `npm run check`, `../gradlew check`, ganze E2E-Suite auf frischem Stack

## Dependencies & Execution Order

- Phase 2 (T001 → T002) → US1 → US2 → Polish.
- T003 vor T004, T005 vor T006, T007 vor T008, T009 vor T010 (Test-First).
- US1 und US2 sind nach Phase 2 voneinander unabhängig; T004/T006 und T008/T010 berühren
  verschiedene Dateien.
- T011 braucht US1 und US2.

## Parallel Examples

```text
US1:    T003 PositionForm.test.tsx | T005 MandateForm.test.tsx
US2:    T007 MandateDetailPage.test.tsx | T009 PositionsSection.test.tsx
Polish: T012 Doku | T013 Sicherheitsprüfung
```

## Implementation Strategy

MVP = Phase 2 + US1 (Hinweise verhindern falsch angesetzte Beträge). Danach US2 (Kennzeichnung),
dann E2E und Doku. Ein PR für das ganze Feature. Der Nachtrag FR-008 (Phase 6) ändert nur die
Aufbewahrungsklasse eines Felds; kein Schritt vor dem Einspielen (noch keine Bestandsdaten).
