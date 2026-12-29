# Security Checklist: Wechsel des Versicherungsnehmers

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind die Angaben zweier Personen an einem Mandat, die Bankverbindung des Zahlers, der Grund „Erbfall“ und die Frist der Sonderkündigung.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Richtiger Zahler

- [x] CHK001 Ist für jedes Wirtschaftsjahr eindeutig festgelegt, wer zahlt, auch bei mehreren Wechseln und bei einem Wechsel am letzten Tag des Jahres? [Clarity, Spec §FR-013]
- [x] CHK002 Ist festgelegt, dass Name, Anschrift, Konto, Mandatsreferenz und Unterschriftsdatum derselben Person gehören, und gibt es dafür ein messbares Kriterium? [Measurability, Spec §FR-013, §FR-017, §SC-003]
- [x] CHK003 Ist festgelegt, wessen Angaben zwischen Erfassen und Abschluss des Wechsels gelten? [Clarity, Spec §FR-006]
- [x] CHK004 Ist beschrieben, wer nach einer Kündigung des Erwerbers zahlt, auch wenn der Vertrag vor dem Bezugstag endete? [Coverage, Spec §FR-014, §FR-015]
- [x] CHK005 Ist ausgeschlossen, dass ein bestehendes SEPA-Lastschriftmandat stillschweigend auf eine andere Person übergeht? [Completeness, Spec §FR-005, §FR-017]

## Berechtigung und Geschäftsregeln

- [x] CHK006 Ist festgelegt, wer einen Wechsel erfassen, zurücknehmen und berichtigen darf und wer die Frist pflegt? [Completeness, Spec §FR-001, §FR-010, §FR-018]
- [x] CHK007 Ist das Verhalten für fremde, gelöschte und unbekannte Mandate widerspruchsfrei zu den übrigen Funktionen? [Consistency, Spec §FR-021]
- [x] CHK008 Sind beide Grenztage jeder Datumsregel (Übergang, Kenntnis, Eingang der Kündigung, Aushändigung) so beschrieben, dass sie sich objektiv prüfen lassen? [Measurability, Spec §FR-002, §FR-008, §FR-011, §SC-004]
- [x] CHK009 Ist abschließend festgelegt, was gesperrt ist, solange die Kündigung des Erwerbers gilt, und wie die Sperre endet? [Completeness, Spec §FR-016, Edge Cases]
- [x] CHK010 Ist die gesetzliche Untergrenze der Frist als nicht einstellbar festgelegt? [Clarity, Spec §FR-018]
- [x] CHK011 Ist das Risiko benannt, dass jemand Übergang oder Kenntnis absichtlich falsch angibt, und sind die Gegenmaßnahmen festgelegt? [Gap, Spec §FR-002, §FR-019, §Assumptions]

## Fehlerfälle und Wiederherstellung

- [x] CHK012 Ist vollständig aufgezählt, welche Angaben beim Zurücknehmen und beim Verwerfen wiederkehren? [Completeness, Spec §FR-006]
- [x] CHK013 Ist festgelegt, was bei gleichzeitigen Änderungen und teilweisem Speichern gilt? [Coverage, Exception Flow, Spec §FR-019, Edge Cases]
- [x] CHK014 Ist festgelegt, dass der Server jede Angabe prüft und eine ungültige Eingabe ganz abweist? [Completeness, Spec §FR-021]
- [x] CHK015 Ist geregelt, was mit schon gespeicherten Kündigungen „wegen Todesfalls“ geschieht? [Coverage, Spec §FR-012]

## Nachweis und Datenschutz

- [x] CHK016 Ist festgelegt, welche Vorgänge und Werte im Änderungsprotokoll stehen? [Completeness, Spec §FR-019, §SC-005]
- [x] CHK017 Sind die Orte genannt, an denen Grund, Daten und Angaben zur Person nicht stehen dürfen? [Completeness, Spec §FR-021]
- [x] CHK018 Sind Speicherdauer, Kürzung und Löschung der Angaben des bisherigen Versicherungsnehmers festgelegt, mit Begründung für die fehlende eigene Frist? [Clarity, Spec §FR-020, Clarifications]
- [x] CHK019 Ist festgelegt, was der Export für die Finanzbehörde über den Wechsel enthält und was nicht? [Completeness, Spec §FR-019]
- [x] CHK020 Ist geregelt, dass der Versicherungsschein nichts über den Grund des Wechsels verrät? [Coverage, Spec §FR-007]

## Notes

- Am 2026-12-28 hat Jochen Claude beauftragt, die Punkte in seinem Namen zu bewerten. Alle 20 sind erfüllt.
- Zu CHK002 und CHK005: Die Mandatsreferenz ist nach Jochens Entscheidung für jeden Zahler die Mandatsnummer (FR-017). Name, Anschrift,
  Konto und Unterschriftsdatum gehören weiter derselben Person (FR-013, SC-003); die alte Ermächtigung geht nicht über (FR-005).
- Zu CHK011: Das Risiko steht als R-33 in docs/risk-acceptance.md, akzeptiert am 2026-12-28 (Jochen).
- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
