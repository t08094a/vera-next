# Security Checklist: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind Versicherungsschutz und Beitrag des Mitglieds, die Positionen und Fotos bis zur Rücknahme und der Nachweis der Vorgänge.
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung und Geschäftsregeln

- [x] CHK001 Ist festgelegt, wer ein Mandat auf 0,00 € setzen darf und in welchem Zustand es dafür sein muss? [Completeness, Spec §FR-001]
- [x] CHK002 Ist das Verhalten für fremde, gelöschte und unbekannte Mandate widerspruchsfrei zu den übrigen Funktionen? [Consistency, Spec §FR-020]
- [x] CHK003 Sind frühester und spätester Tag für „gültig ab“ so beschrieben, dass sie sich objektiv prüfen lassen? [Measurability, Spec §FR-002]
- [x] CHK004 Ist abschließend festgelegt, was gesperrt ist, solange das Mandat auf 0,00 € gesetzt ist, und wie die Sperre endet? [Completeness, Spec §FR-007]

## Beitrag

- [x] CHK005 Ist eindeutig, für welche Wirtschaftsjahre der Beitrag entfällt, auch am Stichtag selbst, im Schaltjahr und im Jahr der Kündigung? [Clarity, Spec §FR-010, §FR-011, §SC-002]
- [x] CHK006 Ist festgelegt, was gilt, wenn es am Stichtag noch keinen Stand gibt? [Edge Case, Spec §FR-010]
- [x] CHK007 Ist für die Kündigung des Erwerbers nach einer Hofübergabe geregelt, ob und wer zahlt? [Coverage, Spec §FR-012]

## Schutz des Mitglieds

- [x] CHK008 Ist festgelegt, wie und an welchen Stellen das Ende des Versicherungsschutzes genannt wird? [Completeness, Spec §FR-004, §FR-007, §FR-008]
- [x] CHK009 Ist die Annahme benannt, dass VERA die Unterschrift nicht prüft? [Assumption, Spec §Assumptions]

## Wiederherstellung und Fehlerfälle

- [x] CHK010 Ist vollständig aufgezählt, was nach der Rücknahme wiederkehrt und was auf dem aktuellen Stand bleibt? [Completeness, Spec §FR-013, §SC-003]
- [x] CHK011 Ist festgelegt, dass eine aufgehobene Version nirgends mehr zählt, und sind die Stellen genannt? [Clarity, Spec §FR-013, §FR-014]
- [x] CHK012 Sind beide Fälle der irrtümlich erfassten Rücknahme eindeutig voneinander abgegrenzt? [Clarity, Spec §FR-016]
- [x] CHK013 Ist festgelegt, was bei gleichzeitigen Änderungen und teilweisem Speichern gilt? [Exception Flow, Spec §FR-018, §FR-020, Edge Cases]

## Nachweis und Datenschutz

- [x] CHK014 Ist festgelegt, welche Vorgänge und Werte im Änderungsprotokoll stehen? [Completeness, Spec §FR-018, §SC-005]
- [x] CHK015 Ist festgelegt, dass abgeschlossene Versionen unverändert bleiben, und wie die Aufhebung dann nachgewiesen wird? [Consistency, Spec §FR-014, §SC-004]
- [x] CHK016 Sind Aufbewahrung und Löschung der Fotos und der neuen Angaben festgelegt? [Completeness, Spec §FR-009, §FR-019]
- [x] CHK017 Sind die Orte genannt, an denen Mandatsdaten nicht stehen dürfen? [Completeness, Spec §FR-020]

## Notes

- Am 2026-12-29 hat Jochen Claude beauftragt, die Punkte in seinem Namen zu bewerten. Alle 17 sind erfüllt, ohne Änderung an der Spec.
- Zu CHK004: Die Sperre endet mit der Rücknahme (FR-013) oder mit „Kündigung irrtümlich erfasst“ (FR-015).
- Zu CHK009: Die Annahme steht in der Spec unter Assumptions und gilt bis #59.
- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
