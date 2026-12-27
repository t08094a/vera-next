# Security Checklist: Warnung vor weiterer Einzugsdatei nach Umstellung des Wirtschaftsjahres

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind der Schutz vor doppeltem Einzug, die Prüfung am Server, die Nachvollziehbarkeit der Bestätigung und der Umfang der angezeigten Angaben.
**Created**: 2026-12-27
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt, nachträglich nach der ersten Umsetzung. Tiefe: Standard. Prüfer: Jochen (Review des PR).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Schutz vor doppeltem Einzug

- [x] CHK001 Ist „überschneidet sich“ so festgelegt, dass für zwei beliebige Wirtschaftsjahre eindeutig ist, ob gewarnt wird? [Clarity, Spec §FR-001, §FR-003]
  - Regelung: FR-001 (mindestens ein gemeinsamer Tag), FR-003, Edge Cases
- [x] CHK002 Ist festgelegt, dass auch Dateien aus der Zeit vor diesem Feature und nach einer Rückstellung zählen? [Coverage, Spec §FR-001, Edge Cases]
  - Regelung: FR-001, Edge Cases
- [x] CHK003 Ist festgelegt, was für die überschneidenden Monate selbst gilt? [Ambiguity, Spec §FR-006]
  - Regelung: FR-006 mit 009 FR-015, Clarifications (Jochen 2026-12-27)
- [x] CHK004 Ist begründet, warum die Rückfrage an den Administrator beim genauen Jahr bleibt, ohne dem Schutzziel zu widersprechen? [Consistency, Spec §FR-005, Research R2]
  - Regelung: FR-005, research R2

## Prüfung am Server und Nachvollziehbarkeit

- [x] CHK005 Ist ausdrücklich verlangt, dass der Server bei jeder Erzeugung prüft und nicht nur die Oberfläche warnt? [Completeness, Spec §FR-002]
  - Regelung: FR-002
- [x] CHK006 Ist der Fall geregelt, dass zwischen Vorschau und Erzeugung eine weitere Datei entsteht? [Edge Case, Spec §FR-002]
  - Regelung: FR-002, Edge Cases
- [x] CHK007 Ist festgelegt, dass Bestätigung und abgewiesener Versuch protokolliert werden? [Completeness, Spec §FR-002]
  - Regelung: FR-002, 009 FR-021
- [x] CHK008 Ist ausdrücklich festgehalten, dass Rollen und erneute Anmeldung unverändert bleiben? [Completeness, Spec §FR-007]
  - Regelung: FR-007

## Datenschutz (DSGVO)

- [x] CHK009 Ist festgelegt, welche Angaben die Warnung zeigt und dass keine Mandatsdaten darunter sind? [Completeness, Spec §FR-001, §FR-007]
  - Regelung: FR-001 mit 009 FR-018, FR-007
- [x] CHK010 Ist festgelegt, ob gespeicherte Angaben, Aufbewahrungsübersicht, Verarbeitungsverzeichnis und Sicherheitsinventar sich ändern? [Gap, Spec §FR-007]
  - Regelung: FR-007
- [x] CHK011 Ist begründet, dass die Aufbewahrung von drei Jahren für die Warnung reicht? [Assumption, Assumptions]
  - Regelung: Assumptions (höchstens das vorige Jahr ist wählbar)

## Verständliche Warnung

- [x] CHK012 Lässt sich an der Spec prüfen, ob der Text beide Fälle nennt und keine falsche Aussage über das Jahr der früheren Datei macht? [Measurability, Spec §FR-004]
  - Regelung: FR-004, contracts/ui.md, Assumptions

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen ergänzt: FR-002 (Prüfung bei jeder Erzeugung, abgewiesene Versuche), FR-007 und ein Edge Case.
- Bewertet am 2026-12-27 im Auftrag von Jochen gegen den gemergten Stand: 10 Punkte waren abgedeckt. Für CHK003 ist der Verweis auf 009 berichtigt (FR-015 statt FR-013), für CHK004 die Begründung in research R2 ergänzt.
