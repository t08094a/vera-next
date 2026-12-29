# Security Checklist: Anlagen zum Antrag

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind frei eingegebene Texte, die an alle Mitglieder gehen, neue Dokumente mit Name, Anschrift und IBAN und der Nachweis, welche Fassung galt.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist für jede Rolle festgelegt, ob sie Texte lesen, veröffentlichen und Anlagen ausgeben darf? [Completeness, Spec §FR-010, §FR-011, §FR-030]
  - Regelung: FR-010 (nur Administratoren pflegen), FR-011 (sie lesen alle Fassungen), FR-030 (nur die zuständige Vertrauensperson gibt aus)
- [x] CHK002 Ist festgelegt, dass fremde und unbekannte Mandate bei einzelnen Anlagen gleich behandelt werden, auch wenn zugleich ein Text oder die Gläubigerdaten fehlen? [Coverage, Spec §FR-030, §US2]
  - Regelung: FR-030 (fremd und unbekannt gleich; fehlende Texte oder Gläubigerdaten erst nach der Prüfung des Rechts), User Story 2 (7)
- [x] CHK003 Ist die erneute Anmeldung mit einer Höchstdauer beziffert und auf die richtigen Handlungen begrenzt? [Clarity, Spec §FR-013]
  - Regelung: FR-013 (höchstens 5 Minuten, nur zum Veröffentlichen); contracts/api.md (Probedokument ohne erneute Anmeldung)

## Eingaben und Dokument

- [x] CHK004 Sind Länge, Zeilenzahl und erlaubte Zeichen eines Textes abschließend und mit Zahlen festgelegt? [Clarity, Spec §FR-012]
  - Regelung: FR-012 (20.000 Zeichen, 1.000 Zeilen), data-model „Prüfregeln“ (Zeichenvorrat Windows-1252)
- [x] CHK005 Ist festgelegt, dass Ungültiges abgewiesen und nicht still geändert wird, und ist die Ausnahme genannt? [Clarity, Spec §FR-012]
  - Regelung: FR-012 (Abweisen mit Grund; nur Leerraum am Anfang und Ende entfällt)
- [x] CHK006 Ist abschließend beschrieben, welche Auszeichnungen wirken, und lässt sich prüfen, dass andere es nicht tun? [Measurability, Spec §FR-003, §FR-004]
  - Regelung: FR-003 (abschließende Liste), FR-004, data-model „Auszeichnung“
- [x] CHK007 Ist festgelegt, wie Angaben eines Mandats behandelt werden, die wie eine Auszeichnung beginnen oder nicht druckbar sind? [Coverage, Edge Case, Spec Edge Cases]
  - Regelung: Edge Cases (Angabe mit `# ` erscheint wörtlich; unbekannte Zeichen wie beim Versicherungsschein)

## Nachweis der Fassung

- [x] CHK008 Ist eindeutig, welche Fassung zu einer Version gehört, auch bei Abschluss vor der ersten Fassung? [Clarity, Spec §FR-020, Edge Cases]
  - Regelung: FR-020, Edge Cases (vor der ersten Fassung gilt Fassung 1), data-model „Gültige Fassung“
- [x] CHK009 Ist festgelegt, dass veröffentlichte Fassungen weder über VERA noch über die Rolle der Anwendung in der Datenbank änderbar sind? [Completeness, Spec §FR-011, §FR-033]
  - Regelung: FR-011 (um die Datenbankrolle ergänzt), data-model „Sammlung“
- [x] CHK010 Ist begründet, warum das SEPA-Lastschriftmandat vom heutigen Stand ausgeht und die übrigen Anlagen nicht? [Consistency, Spec §FR-020, §FR-021]
  - Regelung: Clarifications (für künftige Einzüge; eine alte IBAN wäre falsch), FR-020, FR-021
- [x] CHK011 Ist festgelegt, dass Fassung und Sicherheitsereignis nur gemeinsam entstehen und was das Ereignis nicht enthält? [Completeness, Spec §FR-031]
  - Regelung: FR-031 (gemeinsam oder gar nicht, ohne Text)

## Fehlerfälle und Last

- [x] CHK012 Ist für jeden fehlenden Bestandteil (Text, Gläubigerdaten, Einzugsermächtigung) festgelegt, ob die Ausgabe scheitert oder der Teil entfällt? [Coverage, Exception Flow, Spec §FR-022, §FR-024]
  - Regelung: FR-022 (Formular entfällt im Profil), FR-024 (ganze Ausgabe abgelehnt), Edge Cases (Bank unbekannt)
- [x] CHK013 Ist festgelegt, was bei gleichzeitigem Veröffentlichen gilt und was mit der eigenen Eingabe geschieht? [Coverage, Spec §FR-013, §US1]
  - Regelung: FR-013, User Story 1 (4) (Eingabe bleibt stehen), Edge Cases
- [x] CHK014 Sind die Grenzen für Veröffentlichungen und Ausgaben beziffert, und ist die Last durch Probedokumente bedacht? [Clarity, Spec §FR-013, §FR-030, §SC-004]
  - Regelung: FR-013 (50 je Tag), FR-014 (um Probedokumente ergänzt), FR-030 mit der bestehenden Grenze der Lesezugriffe (001 FR-056), 036 (20 Exemplare), SC-004

## Datenschutz

- [x] CHK015 Ist festgelegt, welche Angaben eines Mitglieds in welche Anlage gelangen, und ist das auf das Nötige begrenzt? [Completeness, Spec §FR-002, §FR-007]
  - Regelung: FR-002, FR-007, data-model „Eingesetzte Angaben“ (Bankverbindung nur im SEPA-Lastschriftmandat)
- [x] CHK016 Sind die Orte genannt, an denen Texte und eingesetzte Angaben nicht stehen dürfen? [Completeness, Spec §FR-026, §FR-032]
  - Regelung: FR-026, FR-032
- [x] CHK017 Ist die unbefristete Aufbewahrung der Fassungen begründet, und ist geregelt, dass sie keine Person nennen? [Clarity, Spec §FR-015, §FR-031, §FR-033]
  - Regelung: FR-033 (Nachweis zu jeder Version), FR-031 (keine Person an der Fassung), FR-015 (Hinweis gegen Personenangaben im Text)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK002 und CHK007; FR-030 und die Edge Cases sind ergänzt.
- Bewertet am 2026-12-29 im Auftrag von Jochen: alle 17 Punkte erfüllt. Für CHK009 nennt FR-011 jetzt auch die Datenbankrolle,
  für CHK014 begründet FR-014, warum Probedokumente keine eigene Grenze haben. Beides war schon so umgesetzt; das Verhalten
  ändert sich nicht.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
