# Security Checklist: Unterschriebene Dokumente am Mandat ablegen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind hochgeladene fremde Dateien mit Name, Anschrift, IBAN und Unterschrift, ihre Aufbewahrung je Art und eine Schnittstelle für ein späteres Feature.
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist für jede Rolle festgelegt, ob sie Dokumente sehen, ablegen, abrufen und entfernen darf? [Completeness, Spec §FR-030]
  - Regelung: FR-030 (nur die zuständige Vertrauensperson, Administratoren nie)
- [x] CHK002 Ist festgelegt, dass fremde, gelöschte, eingeschränkte und unbekannte Mandate und Dokumente gleich behandelt werden? [Coverage, Spec §FR-030, §US2]
  - Regelung: FR-030, User Story 2 (3), SC-002
- [x] CHK003 Ist für die Schnittstelle zu #78 eindeutig, wer Recht und Protokoll verantwortet und was sie nie liefert? [Clarity, Spec §FR-050]
  - Regelung: FR-050, contracts/api.md „Modul mandate“, plan T-U12

## Hochgeladene Dateien

- [x] CHK004 Sind Formate, Größe, Seitenzahl, Bildgröße und Anzahl mit Zahlen festgelegt? [Clarity, Spec §FR-004]
  - Regelung: FR-004 (20 Seiten, 40 Megapixel, 10 MB, 200 und zusammen 200 MB je Mandat)
- [x] CHK005 Ist abschließend beschrieben, welche aktiven Inhalte abgewiesen werden und was bei nicht prüfbaren Dateien gilt? [Completeness, Spec §FR-005]
  - Regelung: FR-005 mit 030 FR-012
- [x] CHK006 Ist geregelt, was mit dem ursprünglichen Dateinamen geschieht? [Completeness, Spec §FR-008]
  - Regelung: FR-008 (weder übertragen noch gespeichert), contracts/api.md (nicht ausgewertet)
- [x] CHK007 Ist begründet, warum es keinen Virenscanner gibt, und an welche Bedingung die Annahme gebunden ist? [Assumption, Spec §Assumptions]
  - Regelung: Assumptions, R-26, research R8 (neu bewerten mit #78)

## Eingaben

- [x] CHK008 Ist für jede Art festgelegt, ob Version und Bezeichnung Pflicht, freiwillig oder unzulässig sind? [Completeness, Spec §FR-002, §FR-003]
  - Regelung: FR-002, FR-003, data-model „Dokumentarten“ und „Prüfregeln“
- [x] CHK009 Sind Länge und erlaubte Zeichen der Bezeichnung prüfbar festgelegt? [Measurability, Spec §FR-002]
  - Regelung: FR-002, data-model „Prüfregeln“

## Vertraulichkeit

- [x] CHK010 Ist festgelegt, was verschlüsselt wird und was beim Schlüsselwechsel geschieht, auch gleichzeitig mit dem Ablegen? [Coverage, Spec §FR-031, Edge Cases]
  - Regelung: FR-031, Edge Cases (Schlüsselwechsel), research R2
- [x] CHK011 Sind die Orte genannt, an denen Bezeichnung, Art, Version und Inhalt nicht stehen dürfen? [Completeness, Spec §FR-034, §FR-037]
  - Regelung: FR-034, FR-035, FR-037, FR-042
- [x] CHK012 Ist die Art der Auslieferung eindeutig, sodass eine Datei nie als Seite von VERA läuft? [Clarity, Spec §FR-032]
  - Regelung: FR-032, FR-011 (Vorschau als fremde Datei)

## Nachweis

- [x] CHK013 Ist festgelegt, dass ohne Protokolleintrag nichts ausgegeben wird und welche Zugriffe zählen? [Completeness, Spec §FR-033]
  - Regelung: FR-033, User Story 2 (4)
- [x] CHK014 Ist geregelt, wann ein Dokument entfernt werden darf und wie das Entfernen nachvollziehbar bleibt? [Coverage, Spec §FR-020, §FR-021, §FR-034]
  - Regelung: FR-020, FR-021, FR-034; Restrisiko R-34
- [x] CHK015 Ist festgelegt, dass Datei, Eintrag und Protokoll nur gemeinsam entstehen, auch bei gleichzeitiger Löschung? [Coverage, Exception Flow, Spec §FR-034, §FR-041]
  - Regelung: FR-034, FR-041, Edge Cases

## Aufbewahrung

- [x] CHK016 Ist für jede Art eine Frist mit Zeitpunkt und Begründung festgelegt? [Completeness, Spec §FR-040]
  - Regelung: FR-040, Clarifications (Jochen), research R5
- [x] CHK017 Sind Löschsperre, Fehlanlage, Widerspruch und Sicherungen geregelt? [Coverage, Spec §FR-041, §US5]
  - Regelung: FR-041, User Story 5 (3, 4)

## Last

- [x] CHK018 Sind Tagesgrenze, Lesezugriffe und gleichzeitige Prüfungen beziffert, und ist klar, welche Versuche zählen? [Clarity, Spec §FR-033, §FR-036]
  - Regelung: FR-033, FR-036, plan T-U3 und T-U5

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-29 im Auftrag von Jochen: alle 18 Punkte erfüllt. Für CHK009 nennt FR-002 jetzt auch den Leerraum am Rand und
  das Abweisen.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
