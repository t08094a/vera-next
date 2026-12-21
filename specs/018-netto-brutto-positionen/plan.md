# Implementation Plan: Netto oder brutto bei optierenden Mandaten

**Branch**: `018-netto-brutto-positionen` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) |
**Issue**: [#58](https://github.com/t08094a/vera-next/issues/58)

**Input**: Feature specification from `/specs/018-netto-brutto-positionen/spec.md`

## Summary

Bei einem optierenden Mandat gelten alle Beträge außer im Häuslichen Inventar netto; die
Vertrauensperson gibt sie so ein, VERA rechnet nicht um. 018 macht das sichtbar, ohne Daten oder
Schnittstellen zu ändern:

- Eine reine Funktion `valueBasis(vatDeductible, field)` leitet den Wertansatz ab.
- Das Positionsformular zeigt vor dem Betrag einen gut sichtbaren Hinweis „netto“ bzw. bei 4
  „brutto“.
- Das Mandatsformular ersetzt den Optierend-Hinweis aus 017 durch einen Hinweis für alle
  Bereiche.
- Die Mandatsseite kennzeichnet Summen und Positionsüberschriften mit „netto“ oder „brutto“, auch
  im Druck.

Details: [research.md](research.md).

## Technical Context

**Language/Version**: TypeScript 5.9 (`strict`), React, Node 26; Backend (Java 25) nur die
Aufbewahrungsklasse von `vatDeductible` (FR-008)

**Primary Dependencies**: unverändert, keine neue Abhängigkeit

**Storage**: keine neuen Felder (FR-007); `vatDeductible` bleibt nach X+4 erhalten, Löschung erst
ab X+11 mit den Summen (FR-008, research R9)

**Security Standard**: OWASP ASVS 5.0 Stufe 2; berührt V14 (Anzeige) und die Speicherdauer eines
Felds (Datenschutz, 004)

**Testing**: Vitest `sumGroups.test.ts`, `PositionForm.test.tsx`, `MandateForm.test.tsx`,
`MandateDetailPage.test.tsx`, `PositionsSection.test.tsx`; Playwright
`us37-netto-brutto.spec.ts` (neu, Konto `e2e.91`)

**Target Platform**: wie 001 (Arbeitsplatz und Mobiltelefon)

**Project Type**: Webanwendung; nur Frontend-Feature `features/mandates`

**Performance Goals**: unverändert

**Constraints**: Beschriftungen und `aria-label` bleiben unverändert (Tests, Bildschirmleser);
Hinweis ohne Bestätigung; keine fest eingebauten Sätze

**Scale/Scope**: 1 neue Funktion, 4 geänderte Komponenten, 1 neuer E2E-Test, 1 geänderte
Aufbewahrungsklasse im Backend (FR-008)

Keine offenen NEEDS CLARIFICATION: Die Spec ist am 2026-12-21 geklärt (fünf Antworten von
Jochen), die technischen Entscheidungen stehen in research.md (R1–R8).

## Threat Model

**Schützenswert**: Richtigkeit der Versicherungssummen (Über- oder Unterversicherung durch falsch
angesetzte Beträge).

**Vertrauensgrenzen**: unverändert; 018 fügt weder Eingaben noch Endpunkte hinzu.

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-N1 | Bruttowert bei einem optierenden Mandat eingegeben (Überversicherung) | Hinweis vor dem Betrag, abhängig von der Summe; Kennzeichnung auf der Mandatsseite | `PositionForm.test.tsx`, E2E `us37` |
| T-N2 | Widersprüchliche Angaben zwischen Formular, Mandatsseite und Druck | eine Ableitung (`valueBasis`) für alle Anzeigen | `sumGroups.test.ts`, `MandateDetailPage.test.tsx` |
| T-N3 | Hinweis bei nicht optierendem Mandat verleitet zu Nettowerten | Hinweis und Kennzeichnung nur bei `vatDeductible === true` | `PositionForm.test.tsx`, `MandateDetailPage.test.tsx` |
| T-N4 | „Optierend“ länger gespeichert als bisher (Datenminimierung, DSGVO Art. 5 Abs. 1 lit. c, e) | nur dieses eine Feld; Zweck: Auslegung der aufbewahrungspflichtigen Summen (netto/brutto); Löschung ab X+11 mit den Summen; Doku in `docs/data-retention.md` und 004 | `RetentionFieldsTest`, `ReduceIT` |
| T-N5 | Gekürztes Mandat zeigt netto gespeicherte Summen ohne Kennzeichnung (wie brutto) | „Optierend“ bleibt erhalten und wird nach X+4 weiter angezeigt (FR-008) | `ReduceIT`, `MandateDetailPage.test.tsx`, E2E `us20` |

Restrisiko: Die Vertrauensperson kann trotz Hinweis einen Bruttowert eingeben; VERA kann das nicht
erkennen (Entscheidung Jochen: keine Umrechnung durch VERA).

## Constitution Check

*GATE: geprüft vor Phase 0 und erneut nach Phase 1 (Constitution 1.1.0).*

| Prinzip | Umsetzung im Plan | Vor P0 | Nach P1 |
|---------|-------------------|--------|---------|
| I Security-First | Threat Model; keine neuen Daten, Endpunkte oder Abhängigkeiten; nur statische Texte über React | ✅ | ✅ |
| II Eingabeprüfung | keine neue Eingabe; bestehende Prüfungen unverändert | ✅ | ✅ |
| III Modulith | kein Backend-Modul berührt | ✅ | ✅ |
| IV Lesbarkeit | eine benannte Ableitung `valueBasis` statt verstreuter Bedingungen | ✅ | ✅ |
| V Dokumentation | TSDoc, `contracts/ui.md`, Release-Hinweise, Verweis in 008 FR-003 | ✅ | ✅ |
| VI Test-First | jede Aufgabe beginnt mit fehlschlagendem Test | ✅ | ✅ |
| VII Testschichten | Unit (`valueBasis`), Komponenten, E2E je Story (`us37`) | ✅ | ✅ |
| VIII Einfachheit | keine Speicherung, keine Backend-Änderung, keine Umrechnungshilfe | ✅ | ✅ |

**Ergebnis**: bestanden, keine Abweichungen.

## Project Structure

### Documentation (this feature)

```text
specs/018-netto-brutto-positionen/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/ui.md
├── tasks.md                # /speckit-tasks
└── checklists/requirements.md
```

### Source Code (repository root)

```text
frontend/src/features/mandates/
├── sumGroups.ts (+ .test.ts)            # valueBasis (R1)
├── PositionForm.tsx (+ .test.tsx)       # Hinweis netto/brutto nach der Summenauswahl (R3)
├── MandateForm.tsx (+ .test.tsx)        # Optierend-Hinweis für alle Bereiche (R4)
├── MandateDetailPage.tsx (+ .test.tsx)  # Zusatz netto/brutto an den Summen (R5)
└── PositionsSection.tsx (+ .test.tsx)   # Zusatz an den Überschriften je Summe (R5)
frontend/e2e/us37-netto-brutto.spec.ts   # neu (Konto e2e.91)
frontend/e2e/us20-reduzierte-angaben.spec.ts  # „Optierend“ nach X+4 sichtbar (FR-008)
backend/src/main/java/de/vera/next/mandate/internal/
├── RetentionFields.java                 # vatDeductible pflichtig (FR-008, R9)
└── MandateRetentionService.java         # Kürzung behält vatDeductible
specs/004-aufbewahrung-loeschung/        # FR-003, R4, data-model, contracts/ui.md, Entwurf Datenschutzhinweise
docs/data-retention.md                   # Zuordnung der Felder
frontend/e2e/us29-optierend-anlegen.spec.ts  # neuer Optierend-Hinweistext
.github/workflows/ci.yml                 # E2E-Konten bis 91
specs/008-optierende-mandate/spec.md     # „ergänzt durch 018“ an FR-003
docs/release-notes.md
```

**Structure Decision**: bestehende Webanwendung; Änderung im Frontend-Feature `mandates` und an
der Aufbewahrungsklasse von `vatDeductible` im Backend-Modul `mandate` (FR-008).

## Umsetzungsreihenfolge und Risiken

1. `valueBasis` mit Tests (FR-001).
2. Positionsformular: Hinweis (US1, FR-003).
3. Mandatsformular: Hinweis ersetzt (US1, FR-004); bestehende Tests und E2E zum alten Text anpassen.
4. Mandatsseite und Positionsüberschriften: Zusätze (US2, FR-005), Druck prüfen.
5. E2E `us37`, CI-Konten bis 91, Release-Hinweise, Verweis in 008.
6. Nachtrag aus dem Code-Review: „optierend“ bis X+11 aufbewahren (FR-008), Mandatsseite zeigt es
   nach X+4, 004 und `docs/data-retention.md` angepasst.

Risiken:

- Bestehende Tests und E2E prüfen den alten Optierend-Hinweis aus 017 (`MandateForm.test.tsx`,
  `VatConversionPreview.test.tsx`, `us29`); sie müssen den neuen Text erwarten.
- Zusätze in Überschriften dürfen Abfragen über `aria-label` und `dt` nicht brechen; deshalb
  bleiben diese unverändert (R5).

## Complexity Tracking

Keine Abweichungen.
