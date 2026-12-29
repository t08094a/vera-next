# Security Checklist: Anlagen zum Antrag

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind frei eingegebene Texte, die an alle Mitglieder gehen, neue Dokumente mit Name, Anschrift und IBAN und der Nachweis, welche Fassung galt.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [ ] CHK001 Ist für jede Rolle festgelegt, ob sie Texte lesen, veröffentlichen und Anlagen ausgeben darf? [Completeness, Spec §FR-010, §FR-011, §FR-030]
- [ ] CHK002 Ist festgelegt, dass fremde und unbekannte Mandate bei einzelnen Anlagen gleich behandelt werden, auch wenn zugleich ein Text oder die Gläubigerdaten fehlen? [Coverage, Spec §FR-030, §US2]
- [ ] CHK003 Ist die erneute Anmeldung mit einer Höchstdauer beziffert und auf die richtigen Handlungen begrenzt? [Clarity, Spec §FR-013]

## Eingaben und Dokument

- [ ] CHK004 Sind Länge, Zeilenzahl und erlaubte Zeichen eines Textes abschließend und mit Zahlen festgelegt? [Clarity, Spec §FR-012]
- [ ] CHK005 Ist festgelegt, dass Ungültiges abgewiesen und nicht still geändert wird, und ist die Ausnahme genannt? [Clarity, Spec §FR-012]
- [ ] CHK006 Ist abschließend beschrieben, welche Auszeichnungen wirken, und lässt sich prüfen, dass andere es nicht tun? [Measurability, Spec §FR-003, §FR-004]
- [ ] CHK007 Ist festgelegt, wie Angaben eines Mandats behandelt werden, die wie eine Auszeichnung beginnen oder nicht druckbar sind? [Coverage, Edge Case, Spec Edge Cases]

## Nachweis der Fassung

- [ ] CHK008 Ist eindeutig, welche Fassung zu einer Version gehört, auch bei Abschluss vor der ersten Fassung? [Clarity, Spec §FR-020, Edge Cases]
- [ ] CHK009 Ist festgelegt, dass veröffentlichte Fassungen weder über VERA noch über die Rolle der Anwendung in der Datenbank änderbar sind? [Completeness, Spec §FR-011, §FR-033]
- [ ] CHK010 Ist begründet, warum das SEPA-Lastschriftmandat vom heutigen Stand ausgeht und die übrigen Anlagen nicht? [Consistency, Spec §FR-020, §FR-021]
- [ ] CHK011 Ist festgelegt, dass Fassung und Sicherheitsereignis nur gemeinsam entstehen und was das Ereignis nicht enthält? [Completeness, Spec §FR-031]

## Fehlerfälle und Last

- [ ] CHK012 Ist für jeden fehlenden Bestandteil (Text, Gläubigerdaten, Einzugsermächtigung) festgelegt, ob die Ausgabe scheitert oder der Teil entfällt? [Coverage, Exception Flow, Spec §FR-022, §FR-024]
- [ ] CHK013 Ist festgelegt, was bei gleichzeitigem Veröffentlichen gilt und was mit der eigenen Eingabe geschieht? [Coverage, Spec §FR-013, §US1]
- [ ] CHK014 Sind die Grenzen für Veröffentlichungen und Ausgaben beziffert, und ist die Last durch Probedokumente bedacht? [Clarity, Spec §FR-013, §FR-030, §SC-004]

## Datenschutz

- [ ] CHK015 Ist festgelegt, welche Angaben eines Mitglieds in welche Anlage gelangen, und ist das auf das Nötige begrenzt? [Completeness, Spec §FR-002, §FR-007]
- [ ] CHK016 Sind die Orte genannt, an denen Texte und eingesetzte Angaben nicht stehen dürfen? [Completeness, Spec §FR-026, §FR-032]
- [ ] CHK017 Ist die unbefristete Aufbewahrung der Fassungen begründet, und ist geregelt, dass sie keine Person nennen? [Clarity, Spec §FR-015, §FR-031, §FR-033]

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK002 und CHK007; FR-030 und die Edge Cases sind ergänzt.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
