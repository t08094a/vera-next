# Security Checklist: „Sonstige“ Positionen vorschlagen und auswerten

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind eine Auswertung über die Positionen aller Mandate, Vorschläge mit frei eingegebenem Titel und Zuordnungen neben dem Mandat.
**Created**: 2026-12-29
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist abschließend festgelegt, welche Rollen Vorschläge lesen, entscheiden, auswerten und zuordnen, und welche nicht? [Completeness, Spec §FR-005, §FR-013]
  - Regelung: FR-005 (Geschäftsführer und Administrator; Schreibkraft ausdrücklich nicht), FR-004 (Vertrauensperson nur eigene), FR-013, FR-017
- [x] CHK002 Ist der neue Zugriff der Administratoren auf Titel und Beträge widerspruchsfrei zu den bisherigen Rollenregeln und als Entscheidung belegt? [Consistency, Spec Clarifications, Plan R-38]
  - Regelung: Clarifications (Entscheidung von Jochen, 2026-12-29); 001 FR-015 bekommt den Verweis (tasks T024); Restrisiko R-38 (tasks T025)
- [x] CHK003 Ist festgelegt, was eine Vertrauensperson von fremden Vorschlägen und von der entscheidenden Person erfährt? [Clarity, Spec §FR-004, §FR-011]
  - Regelung: FR-004 (keine fremden), FR-011 (die Entscheidung, nicht die Person)
- [x] CHK004 Ist geregelt, dass jemand über einen eigenen Vorschlag entscheiden darf, und wie das nachvollziehbar bleibt? [Coverage, Spec Edge Cases, §FR-022]
  - Regelung: Edge Cases (erlaubt; Verlauf und Protokoll nennen sie), FR-022

## Auswertung und Protokoll

- [x] CHK005 Sind die ausgelieferten Angaben der Auswertung abschließend aufgezählt und die ausgeschlossenen benannt? [Completeness, Spec §FR-016, §SC-006]
  - Regelung: FR-016 (abschließend: Titel, Summe, Gruppenart, Häufigkeit, Beträge), User Story 3 (5), SC-006
- [x] CHK006 Ist festgelegt, welche Mandate zählen und dass gekürzte, eingeschränkte und gelöschte ausgeschlossen sind? [Clarity, Spec §FR-013]
  - Regelung: FR-013 (aktive und gekündigte bis zum Vertragsende; archivierte, gekürzte, eingeschränkte und gelöschte nicht)
- [x] CHK007 Ist für jede Auswertung festgelegt, dass sie vor der Ausgabe protokolliert wird und was bei einem Fehler geschieht? [Completeness, Spec §FR-023]
  - Regelung: FR-023 (vor der Ausgabe; gelingt es nicht, keine Daten)
- [x] CHK008 Ist begründet, warum das Protokoll die Zahl der Mandate statt ihrer Kennungen nennt? [Clarity, Research R8]
  - Regelung: research R8 (es sind immer alle laufenden), Nachtrag in ADR 0007 (tasks T024)
- [x] CHK009 Ist geregelt, was gilt, wenn sich ein Mandat nicht entschlüsseln lässt? [Edge Case, Spec Edge Cases]
  - Regelung: Edge Cases (Zahl der fehlenden, übrige werden gezeigt)
- [x] CHK010 Sind die Grenzen für Auswerten, Vorschlagen, Entscheiden und Zuordnen beziffert? [Measurability, Spec §FR-003, §FR-017, §FR-024]
  - Regelung: FR-003 (50 je Tag), FR-017 (100 Zeilen), FR-024 (60 je 10 Minuten, 500 je Tag), FR-015 (1.000 Zeilen)

## Vorschlagen, Entscheiden, Zuordnen

- [x] CHK011 Ist abschließend festgelegt, welche Angaben aus der Position in den Vorschlag gelangen? [Completeness, Spec §FR-002]
  - Regelung: FR-002 (abschließend, mit Aufzählung des Ausgeschlossenen)
- [x] CHK012 Ist festgelegt, dass Position und Vorschlag sowie Vorlage, Entscheidung und Zuordnung nur gemeinsam entstehen? [Coverage, Spec §FR-001, §FR-022, User Story 4]
  - Regelung: FR-001, FR-009 (um „gemeinsam mit der Entscheidung“ ergänzt), FR-022, User Story 4 (2)
- [x] CHK013 Sind gleichzeitige Entscheidungen und ein veralteter Stand der Auswertung eindeutig geregelt? [Clarity, Spec §FR-010, Edge Cases]
  - Regelung: FR-010 (nur eine gilt), Edge Cases (beim Zuordnen zählt der Stand dieses Moments)
- [x] CHK014 Ist messbar festgelegt, dass eine Zuordnung kein Mandat ändert? [Measurability, Spec §FR-018, §SC-003]
  - Regelung: FR-018, SC-003 (0 Mandate, Versionen, Summen, Versicherungsscheine). FR-018 hat Jochen am 2026-12-29 bestätigt
- [x] CHK015 Sind Länge und erlaubte Zeichen von Titel und Begründung festgelegt? [Clarity, Spec §FR-003, §FR-008, §FR-024]
  - Regelung: FR-003 mit 037 FR-002 (Titel), FR-008 (1 bis 500 Zeichen; um Richtungszeichen ergänzt), FR-024

## Datenschutz

- [x] CHK016 Weiß die Vertrauensperson vor dem Absenden, wer Titel und Name liest, und wird sie vor Namen im Titel gewarnt? [Completeness, Spec §FR-002, contracts/ui.md]
  - Regelung: FR-002 (wer liest, keine Namen), contracts/ui.md (Wortlaut, nennt auch den eigenen Namen)
- [x] CHK017 Ist das Restrisiko von Namen in freien Titeln benannt und zur Annahme vorgelegt? [Traceability, Plan T-S3, R-38]
  - Regelung: Edge Cases, plan T-S3 und R-38; die Annahme durch Jochen steht noch aus
- [x] CHK018 Sind Aufbewahrung und Ende von Vorschlägen und Zuordnungen beziffert? [Measurability, Spec §FR-026]
  - Regelung: FR-026 (731 Tage; Zuordnung einen Tag nach Kürzung oder Löschung)
- [x] CHK019 Ist geregelt, wie lange ein offener Vorschlag bestehen darf, über den niemand entscheidet? [Measurability, Spec §FR-026, Edge Cases]
  - Regelung: FR-026 (offene 731 Tage nach dem Absenden; Lücke beim Erstellen der Aufgaben geschlossen)
- [x] CHK020 Sind die Orte genannt, an denen Titel, Beträge und Begründungen nicht stehen dürfen? [Completeness, Spec §FR-025]
  - Regelung: FR-025 (Logs, Adressen, Sicherheitsereignisse, Browser-Speicher)
- [x] CHK021 Ist geregelt, in welchen Exporten die zugeordnete Vorlage steht? [Coverage, Spec §FR-021]
  - Regelung: FR-021 (Vollexport ja, Finanzbehörde nein)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
- Geprüft am 2026-12-29 von Claude im Auftrag von Jochen („Ja, Claude prüft und hakt ab“). Ergänzt wurden dabei FR-008
  (Richtungszeichen) und FR-009 (gemeinsam mit der Entscheidung).
