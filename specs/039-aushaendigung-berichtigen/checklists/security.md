# Security Checklist: Datum der Aushändigung berichtigen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind das Datum als Beginn der Widerspruchsfrist, die neue Begründung als Freitext und die Ausnahme für archivierte Mandate.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` vor dem Plan erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Datum und Widerspruchsfrist

- [ ] CHK001 Ist eindeutig, auf welchen Tag und welche Zeitzone sich der erlaubte Zeitraum bezieht, auch wenn Version 1 lange zurückliegt? [Clarity, Spec §FR-002, Edge Cases]
- [ ] CHK002 Ist festgelegt, welcher Wert der Einstellung gilt, wenn die Höchstzahl der Tage seit dem Abschluss geändert wurde? [Clarity, Spec §FR-002, §Assumptions]
- [ ] CHK003 Sind beide Grenztage und die Tage daneben so beschrieben, dass sie sich objektiv prüfen lassen? [Measurability, Spec Edge Cases]
- [ ] CHK004 Ist abschließend festgelegt, welche Wege das Datum setzen oder ändern, und gibt es dafür ein Erfolgskriterium? [Completeness, Spec §FR-001, §SC-004]
- [ ] CHK005 Ist beschrieben, wie die Berichtigung auf den Widerspruch wirkt, auch wenn sie eine abgelaufene Frist wieder öffnet oder eine laufende beendet? [Coverage, Spec §FR-004, §FR-008, User Story 2]
- [ ] CHK006 Ist das Risiko benannt, dass jemand die Frist absichtlich verschiebt, und sind die Gegenmaßnahmen festgelegt? [Gap, Spec Edge Cases, §FR-002, §FR-003, §FR-006]

## Berechtigung und Ausnahmen

- [ ] CHK007 Ist festgelegt, wer berichtigen darf und dass keine Freigabe nötig ist? [Completeness, Spec §FR-001, Clarifications]
- [ ] CHK008 Ist das Verhalten für fremde, gelöschte und unbekannte Mandate widerspruchsfrei zu den übrigen Funktionen? [Consistency, Spec §FR-011]
- [ ] CHK009 Ist die Ausnahme für archivierte Mandate eng genug beschrieben, sodass alle übrigen Angaben geschützt bleiben? [Clarity, Spec §FR-009]
- [ ] CHK010 Ist festgelegt, was bei gekürzten, eingeschränkten und aus dem Altsystem übernommenen Mandaten gilt? [Coverage, Spec §FR-009, §FR-010]
- [ ] CHK011 Ist eine Mengenbegrenzung mit Zahl festgelegt? [Measurability, Spec §FR-015]

## Eingaben und Fehlerfälle

- [ ] CHK012 Sind Länge, zulässige Zeichen und Ausgabe der Begründung festgelegt? [Completeness, Spec §FR-003]
- [ ] CHK013 Ist festgelegt, dass der Server alle Angaben prüft und eine ungültige Berichtigung ganz abweist? [Completeness, Spec §FR-005]
- [ ] CHK014 Ist festgelegt, was bei gleichzeitigen Änderungen, teilweisem Speichern und nicht lesbarer Einstellung gilt? [Coverage, Exception Flow, Spec §FR-006, Edge Cases]

## Nachweis und Datenschutz

- [ ] CHK015 Ist festgelegt, was der Eintrag im Änderungsprotokoll enthält und dass er als Berichtigung erkennbar ist? [Completeness, Spec §FR-006, §SC-002]
- [ ] CHK016 Sind die Orte genannt, an denen Datum und Begründung nicht stehen dürfen, und gibt es dafür ein Erfolgskriterium? [Acceptance Criteria, Spec §FR-007, §SC-005]
- [ ] CHK017 Ist geregelt, wie die Begründung auf das Nötige begrenzt bleibt (Datenminimierung)? [Coverage, Spec §FR-003]
- [ ] CHK018 Sind Speicherdauer und Empfänger der Begründung festgelegt, auch für Vollexport und Export für die Finanzbehörde? [Completeness, Spec §FR-013, §Assumptions]
- [ ] CHK019 Ist geklärt, wie weit die Funktion für den Wechsel des Versicherungsnehmers gilt? [Ambiguity, Spec §FR-014, Out of Scope]

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK006, CHK010 (eingeschränkte Mandate), CHK012 und CHK017; die Spec ist an den genannten Stellen ergänzt.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
