# Research: Netto oder brutto bei optierenden Mandaten

Grundlage: Spec 018 (geklärt 2026-12-21), Umsetzung bis 017 (Stand `main`, 2026-12-21):
`PositionForm.tsx` (kennt `vatDeductible`, Erntewert-Preis „ohne Umsatzsteuer“ aus 014 FR-010),
`MandateForm.tsx` (Optierend-Hinweis zu 5 bis 7 aus 017), `MandateDetailPage.tsx` (Einträge der
Summen mit „(aus Positionen)“), `PositionsSection.tsx` (Überschrift je Summe), `sumGroups.ts`,
Stil `.notice` (z. B. `BankDirectoryNotice.tsx`).

## R1 Ableitung des Wertansatzes an einer Stelle

- **Decision**: Neue reine Funktion `valueBasis(vatDeductible, field)` in
  `frontend/src/features/mandates/sumGroups.ts`: `undefined`, wenn das Mandat nicht optierend ist
  (`vatDeductible !== true`); sonst `'brutto'` für `householdContents` und `'netto'` für alle
  anderen acht Summen. Alle Anzeigen fragen nur diese Funktion.
- **Rationale**: FR-001 ist eine feste Zuordnung aus zwei Werten; eine Funktion hält Formular,
  Mandatsseite und Druck gleich (SC-002) und ist ohne Oberfläche testbar.
- **Alternatives considered**: Ableitung im Backend und Auslieferung je Summe in der Antwort.
  Abgelehnt: keine neue Information, nur ein zweiter Ort für dieselbe Regel (FR-007: keine
  Schnittstellenänderung).

## R2 Welcher „optierend“-Wert zählt

- **Decision**: Positionsformular und Mandatsseite nutzen den gespeicherten Wert des Mandats
  (`mandate.content.vatDeductible`). Das Formular „Mandat bearbeiten“ nutzt den aktuellen
  Formularwert, wie der bestehende Optierend-Hinweis (008 FR-003).
- **Rationale**: Positionen werden am gespeicherten Mandat erfasst. Im Mandatsformular soll der
  Hinweis sofort erscheinen, wenn die Vertrauensperson „Ja“ wählt (Edge Case: Wechsel auf
  „optierend“), und nach dem Speichern auch auf der Mandatsseite.

## R3 Hinweis im Positionsformular

- **Decision**: Ein eigener Absatz mit Stil `notice` direkt nach der Auswahl der
  Versicherungssumme und vor Gruppe, Titel und Betrag; Text nach R1 und der gewählten Summe
  (contracts/ui.md). Das Betragsfeld (bzw. bei Erntewerten das Preisfeld) verweist per
  `aria-describedby` zusätzlich auf den Absatz, damit Bildschirmleser ihn beim Betrag vorlesen.
  Kein Dialog, keine Bestätigung (Clarification 2026-12-21).
- **Rationale**: „Gut sichtbar vor der Eingabe des Betrags“ (FR-003); der Wechsel der Summe
  ändert den Text sofort, weil er aus dem Formularwert berechnet wird.
- **Alternatives considered**: Hinweis nur als Feldhinweis des Betrags (zu unauffällig);
  Bestätigung (von Jochen abgelehnt).

## R4 Hinweis im Formular „Mandat bearbeiten“ und bei der Anlage

- **Decision**: Der bisherige Optierend-Hinweis aus 017 („Die Einzelwerte 5 bis 7 ohne
  Umsatzsteuer (netto) eintragen.“) wird durch einen Absatz mit Stil `notice` ersetzt, der alle
  Bereiche nennt (contracts/ui.md). Er gilt für Anlage und Bearbeitung gleich, weil beide dasselbe
  Formular nutzen.
- **Rationale**: FR-004; ein Text statt zwei widersprüchlicher Hinweise.

## R5 Kennzeichnung auf der Mandatsseite und im Druck

- **Decision**: Auf der Mandatsseite erhält jeder Eintrag einer Summe (1 bis 7) im Wert einen
  Zusatz „netto“ oder „brutto“ (Stil `hint`, wie „(aus Positionen)“); die Überschrift jeder
  Summe im Abschnitt Positionen erhält denselben Zusatz. Bei nicht optierenden Mandaten entfällt
  er (FR-006). Der Druck nutzt dieselben Elemente; `print.css` blendet `hint` nicht aus (geprüft).
- **Rationale**: FR-005; Beschriftungen (`dt`, `aria-label` der Abschnitte) bleiben unverändert,
  damit bestehende Tests und Bildschirmleser-Namen gleich bleiben.

## R6 Kein neues Feld, keine Schnittstelle

- **Decision**: Keine Änderung an OpenAPI, Export oder gespeicherten Feldern (FR-007). Keine neue
  Abhängigkeit. Die einzige Backend-Änderung ist die Aufbewahrungsklasse von `vatDeductible`
  (R9).
- **Rationale**: Die Spec verlangt nur Anzeige; der Wertansatz ist abgeleitet und wird nie
  gespeichert.

## R7 Tests

- **Decision**: Vitest für `valueBasis` (`sumGroups.test.ts`), Positionsformular
  (`PositionForm.test.tsx`), Mandatsformular (`MandateForm.test.tsx`, ersetzter Hinweis),
  Mandatsseite (`MandateDetailPage.test.tsx`) und Positionsliste (`PositionsSection.test.tsx`).
  E2E `frontend/e2e/us37-netto-brutto.spec.ts` mit Konto `e2e.91` (CI-Seeds bis 91): optierendes
  Mandat, Hinweise im Positionsformular für 2a und 4, Kennzeichnung auf der Mandatsseite, kein
  Hinweis bei einem nicht optierenden Mandat.
- **Rationale**: Prinzip VII: jede User Story mit mindestens einem automatisierten
  Akzeptanztest.

## R8 Dokumentation

- **Decision**: `docs/release-notes.md` (sichtbare Änderungen, keine Schritte vor dem
  Einspielen), Hinweis „ergänzt durch 018“ an 008 FR-003, Issue #58 mit Verweis auf die
  Klärungen. Kein ADR, weil keine Architektur- oder Sicherheitsentscheidung fällt.

## R9 „Optierend“ bis X+11 aufbewahren (Code-Review, FR-008)

- **Decision**: `vatDeductible` wechselt in `RetentionFields` von „nicht pflichtig“ zu
  „pflichtig“; `MandateRetentionService.withoutNotMandatory` behält es bei der Kürzung, und
  `ChangeLogRetention.stripValues` lässt es in den Protokollwerten stehen (über
  `RetentionFields::isNotMandatory`). Die Mandatsseite zeigt bei gekürzten Mandaten einen
  Abschnitt „Steuer“ mit „Optierend“; der Hinweis auf die gelöschten Angaben nennt „optierend“
  nicht mehr. Export (005) unverändert: „optierend“ bleibt im Vollexport.
- **Rationale**: Die Summen eines optierenden Mandats sind netto gespeichert. Ohne „optierend“
  zeigt die Mandatsseite nach X+4 keine Kennzeichnung, und netto gespeicherte Summen sehen wie
  brutto aus. „Optierend“ gehört damit zur Auslegung der aufbewahrungspflichtigen Summen
  (Entscheidung Jochen 2026-12-21).
- **Alternatives considered**: Hinweis „Wertansatz nicht mehr bekannt“ nach X+4 (abgelehnt:
  Angabe verloren); Wertansatz getrennt speichern (abgelehnt: dieselbe Information unter anderem
  Namen); Lücke dokumentieren (abgelehnt: irreführende Anzeige).
- **Bestand**: Es gibt noch keine eingespielten Mandate (Entwicklung, Jochen 2026-12-21); keine
  Nachbearbeitung nötig.
