# Security Checklist: Datum der Aushändigung berichtigen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind das Datum als Beginn der Widerspruchsfrist, die neue Begründung als Freitext und die Ausnahme für archivierte Mandate.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` vor dem Plan erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Datum und Widerspruchsfrist

- [x] CHK001 Ist eindeutig, auf welchen Tag und welche Zeitzone sich der erlaubte Zeitraum bezieht, auch wenn Version 1 lange zurückliegt? [Clarity, Spec §FR-002, Edge Cases]
  - Regelung: FR-002 (Tag des Abschlusses von Version 1, Europe/Berlin), Edge Cases („nicht der heutige Tag“), data-model „Regel für das neue Datum“
- [x] CHK002 Ist festgelegt, welcher Wert der Einstellung gilt, wenn die Höchstzahl der Tage seit dem Abschluss geändert wurde? [Clarity, Spec §FR-002, §Assumptions]
  - Regelung: FR-002 und Assumptions (der Eintrag, der beim Berichtigen für den Tag des Abschlusses hinterlegt ist), Edge Cases
- [x] CHK003 Sind beide Grenztage und die Tage daneben so beschrieben, dass sie sich objektiv prüfen lassen? [Measurability, Spec Edge Cases]
  - Regelung: Edge Cases (beide Grenztage gültig, je ein Tag daneben nicht), FR-002
- [x] CHK004 Ist abschließend festgelegt, welche Wege das Datum setzen oder ändern, und gibt es dafür ein Erfolgskriterium? [Completeness, Spec §FR-001, §SC-004]
  - Regelung: FR-001, FR-010, SC-004
- [x] CHK005 Ist beschrieben, wie die Berichtigung auf den Widerspruch wirkt, auch wenn sie eine abgelaufene Frist wieder öffnet oder eine laufende beendet? [Coverage, Spec §FR-004, §FR-008, User Story 2]
  - Regelung: FR-004, FR-008, User Story 1 (1, 2) und User Story 2 (1, 2), contracts/ui.md „Schritt 2“
- [x] CHK006 Ist das Risiko benannt, dass jemand die Frist absichtlich verschiebt, und sind die Gegenmaßnahmen festgelegt? [Gap, Spec Edge Cases, §FR-002, §FR-003, §FR-006]
  - Regelung: Edge Cases, FR-002, FR-003, FR-006, plan T-B2, docs/risk-acceptance.md R-30 (akzeptiert)

## Berechtigung und Ausnahmen

- [x] CHK007 Ist festgelegt, wer berichtigen darf und dass keine Freigabe nötig ist? [Completeness, Spec §FR-001, Clarifications]
  - Regelung: FR-001, Clarifications, Out of Scope (keine Freigabe durch eine zweite Person)
- [x] CHK008 Ist das Verhalten für fremde, gelöschte und unbekannte Mandate widerspruchsfrei zu den übrigen Funktionen? [Consistency, Spec §FR-011]
  - Regelung: FR-011 mit Verweis auf 001 FR-013
- [x] CHK009 Ist die Ausnahme für archivierte Mandate eng genug beschrieben, sodass alle übrigen Angaben geschützt bleiben? [Clarity, Spec §FR-009]
  - Regelung: FR-009 (letzter Satz), data-model „Mandat“, plan T-B5
- [x] CHK010 Ist festgelegt, was bei gekürzten, eingeschränkten und aus dem Altsystem übernommenen Mandaten gilt? [Coverage, Spec §FR-009, §FR-010]
  - Regelung: FR-009 (eingeschränkt), FR-010 (übernommen, gekürzt), data-model „Wann berichtigt werden kann“
- [x] CHK011 Ist eine Mengenbegrenzung mit Zahl festgelegt? [Measurability, Spec §FR-015]
  - Regelung: FR-015 (20 Änderungen je Vertrauensperson und Tag)

## Eingaben und Fehlerfälle

- [x] CHK012 Sind Länge, zulässige Zeichen und Ausgabe der Begründung festgelegt? [Completeness, Spec §FR-003]
  - Regelung: FR-003, data-model „Berichtigung“
- [x] CHK013 Ist festgelegt, dass der Server alle Angaben prüft und eine ungültige Berichtigung ganz abweist? [Completeness, Spec §FR-005]
  - Regelung: FR-005, User Story 1 (3)
- [x] CHK014 Ist festgelegt, was bei gleichzeitigen Änderungen, teilweisem Speichern und nicht lesbarer Einstellung gilt? [Coverage, Exception Flow, Spec §FR-006, Edge Cases]
  - Regelung: FR-006, Edge Cases (zwei Fenster, Höchstzahl nicht lesbar, Änderung während des Dialogs)

## Nachweis und Datenschutz

- [x] CHK015 Ist festgelegt, was der Eintrag im Änderungsprotokoll enthält und dass er als Berichtigung erkennbar ist? [Completeness, Spec §FR-006, §SC-002]
  - Regelung: FR-006, SC-002, data-model „Berichtigung“
- [x] CHK016 Sind die Orte genannt, an denen Datum und Begründung nicht stehen dürfen, und gibt es dafür ein Erfolgskriterium? [Acceptance Criteria, Spec §FR-007, §SC-005]
  - Regelung: FR-007, SC-005 (um den Browser-Speicher ergänzt)
- [x] CHK017 Ist geregelt, wie die Begründung auf das Nötige begrenzt bleibt (Datenminimierung)? [Coverage, Spec §FR-003]
  - Regelung: FR-003 (Hinweis im Dialog, höchstens 500 Zeichen)
- [x] CHK018 Sind Speicherdauer und Empfänger der Begründung festgelegt, auch für Vollexport und Export für die Finanzbehörde? [Completeness, Spec §FR-013, §Assumptions]
  - Regelung: FR-013, Assumptions, docs/data-retention.md
- [x] CHK019 Ist geklärt, wie weit die Funktion für den Wechsel des Versicherungsnehmers gilt? [Ambiguity, Spec §FR-014, Out of Scope]
  - Regelung: FR-014, Clarifications, Out of Scope

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK006, CHK010 (eingeschränkte Mandate), CHK012 und CHK017; die Spec ist an den genannten Stellen ergänzt.
- Bewertet am 2026-12-28 im Auftrag von Jochen: alle 19 Punkte erfüllt. Für CHK006 fehlte die Risikoakzeptanz; Jochen hat
  das Risiko am 2026-12-28 akzeptiert (R-30). Für CHK016 nennt SC-005 jetzt auch den Browser-Speicher wie FR-007; das
  Verhalten ändert sich nicht.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
