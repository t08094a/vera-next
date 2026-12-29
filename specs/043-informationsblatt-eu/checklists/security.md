# Security Checklist: Informationsblatt im EU-Layout

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind 13 frei eingegebene Texte, die an alle Mitglieder gehen, und eine neue Einstellung.
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [ ] CHK001 Ist für Blatt und Zulassungsnummer festgelegt, welche Rolle sie liest und ändert? [Completeness, Spec §FR-010, §FR-014, §FR-020]
- [ ] CHK002 Ist die erneute Anmeldung für beide Änderungen mit einer Höchstdauer beziffert? [Clarity, Spec §FR-014, §FR-022]

## Eingaben und Dokument

- [ ] CHK003 Sind Länge, Zeilenzahl, Zeichenvorrat und Pflicht für jedes der 13 Felder festgelegt? [Completeness, Spec §FR-012, data-model „sheet“]
- [ ] CHK004 Ist abschließend beschrieben, welche Auszeichnung in welchen Feldern wirkt? [Clarity, Spec §FR-011, data-model „Auszeichnung“]
- [ ] CHK005 Ist die Zulassungsnummer mit einer Positivliste und einer Länge beschrieben? [Clarity, Spec §FR-020]
- [ ] CHK006 Ist festgelegt, was mit Text statt Blatt und Blatt statt Text geschieht? [Coverage, Spec §FR-013]
- [ ] CHK007 Ist ausgeschlossen, dass Zeichen, Logo oder Text aktive oder fremde Inhalte in das Dokument bringen? [Coverage, Spec §FR-008, plan T-S5]

## Nachweis der Fassung

- [ ] CHK008 Ist geregelt, dass vorhandene Textfassungen unverändert bleiben und wann sie weiter erscheinen? [Consistency, Spec §FR-013, §US2]
- [ ] CHK009 Ist benannt, welche Angaben des Blattes nicht zur Fassung gehören, sondern den heutigen Stand zeigen? [Clarity, Spec §FR-021]
- [ ] CHK010 Ist festgelegt, wie die Empfangsbestätigung ein Blatt bezeichnet, damit der Nachweis eindeutig ist? [Clarity, Spec §FR-030]

## Fehlerfälle und Last

- [ ] CHK011 Ist beschrieben, was bei fehlendem oder nicht darstellbarem Logo und ohne Zulassungsnummer geschieht? [Coverage, Spec Edge Cases, §US3]
- [ ] CHK012 Sind Umfang, Seitenzahl und Zeit für das größte Blatt beziffert? [Measurability, Spec §FR-012, §SC-004]
- [ ] CHK013 Ist geregelt, dass Zulassungsnummer, Verlauf und Ereignis nur gemeinsam entstehen? [Completeness, Spec §FR-022]

## Datenschutz

- [ ] CHK014 Ist festgelegt, dass das Blatt keine Angaben zum Mitglied enthält? [Clarity, Spec §FR-007]
- [ ] CHK015 Sind die Orte genannt, an denen Texte und Nummer nicht stehen dürfen? [Completeness, Spec §FR-014, §FR-022]

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
