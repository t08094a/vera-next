# Security Checklist: Mandatsanlage mit Entwurf und Aushändigung

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind das Datum der Aushändigung als Beginn der Widerspruchsfrist, Versicherungssummen, die neue Einstellung und der Name auf der Mandatsseite.
**Created**: 2026-12-27
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt, nachgeholt während der Umsetzung. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Datum der Aushändigung

- [x] CHK001 Ist abschließend festgelegt, auf welchem Weg das Datum entsteht und dass es keinen zweiten gibt? [Completeness, Spec §FR-005, §FR-006, §SC-003]
  - Regelung: [FR-005](../spec.md), [FR-006](../spec.md), [SC-003](../spec.md)
- [x] CHK002 Ist eindeutig, welcher Tag und welche Zeitzone für „nicht in der Zukunft“ und „höchstens N Tage davor“ zählen, auch über Mitternacht? [Clarity, Spec §FR-007]
  - Regelung: [FR-007](../spec.md) (ergänzt)
- [x] CHK003 Sind beide Grenztage mit Beispielen festgelegt, sodass sie sich objektiv prüfen lassen? [Measurability, Spec §FR-007, Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases), [data-model.md](../data-model.md)
- [x] CHK004 Ist festgelegt, was gilt, wenn Abschluss oder Speicherung nur teilweise gelingen oder zwei Fenster gleichzeitig abschließen? [Coverage, Exception Flow, Spec §FR-006, Edge Cases]
  - Regelung: [FR-006](../spec.md), [Edge Cases](../spec.md#edge-cases), T-H3 in [plan.md](../plan.md#threat-model)
- [x] CHK005 Ist festgelegt, wie der Server mit einem Datum an unzulässiger Stelle umgeht (Anlage, Änderung, ab Version 2)? [Coverage, Spec §FR-005, §FR-008, Edge Cases]
  - Regelung: [FR-005](../spec.md), [FR-008](../spec.md), [Edge Cases](../spec.md#edge-cases)
- [ ] CHK006 Ist geregelt, ob und wie sich ein falsch erfasstes Datum berichtigen lässt (Art. 16 DSGVO), oder ist der Verzicht begründet? [Gap, Spec §Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions), [FR-009](../spec.md) (ergänzt)
- [x] CHK007 Ist festgelegt, ob übernommene Mandate aus dem Altsystem dieselbe Pflicht haben, auch wegen des danach möglichen Widerspruchs? [Ambiguity, Spec Edge Cases, §FR-011]
  - Regelung: [FR-013](../spec.md#functional-requirements), [Edge Cases](../spec.md#edge-cases); Entscheidung von Jochen vom 2026-12-27

## Versicherungssummen

- [x] CHK008 Ist unterschieden, was eine fehlende Summe bei der Anlage und bei der Änderung bedeutet, sodass kein Betrag still verloren geht? [Consistency, Spec §FR-002]
  - Regelung: [FR-002](../spec.md), T-H6 in [plan.md](../plan.md#threat-model)
- [x] CHK009 Ist festgelegt, was mit Werten aus alten Formularentwürfen geschieht? [Edge Case, Spec Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)

## Einstellung und Berechtigung

- [x] CHK010 Sind Rolle, erneute Anmeldung, Verlauf und Sicherheitsereignis für das Ändern der Höchstzahl festgelegt? [Completeness, Spec §FR-010]
  - Regelung: [FR-010](../spec.md), T-H4 in [plan.md](../plan.md#threat-model)
- [x] CHK011 Sind Wertebereich und Regeln der Einträge mit Zahlen festgelegt, sodass eine Einstellung weder jeden Abschluss verhindert noch die Grenze aufhebt? [Clarity, Spec §Assumptions, Data Model]
  - Regelung: [Assumptions](../spec.md#assumptions), [data-model.md](../data-model.md), T-H5 in [plan.md](../plan.md#threat-model)
- [x] CHK012 Ist eindeutig, ab wann eine Änderung wirkt und dass sie erfasste Daten nicht berührt? [Clarity, Spec §FR-010]
  - Regelung: [FR-010](../spec.md) (ergänzt)
- [x] CHK013 Ist das Verhalten festgelegt, wenn die Einstellung nicht gelesen werden kann? [Gap, Exception Flow]
  - Regelung: [Edge Cases](../spec.md#edge-cases) (ergänzt)
- [x] CHK014 Ist festgelegt, wer Version 1 abschließen und damit das Datum setzen darf? [Completeness, Spec §FR-006]
  - Regelung: [FR-006](../spec.md) (ergänzt)

## Datenschutz und Nachweis

- [x] CHK015 Sind die Orte genannt, an denen der Name nicht stehen darf, und gibt es dafür ein Erfolgskriterium? [Acceptance Criteria, Spec §FR-012, §SC-004]
  - Regelung: [FR-012](../spec.md), [SC-004](../spec.md), T-H7 in [plan.md](../plan.md#threat-model)
- [x] CHK016 Ist festgelegt, was Änderungsprotokoll und Sicherheitsereignis zu Datum und abgewiesener Eingabe enthalten? [Completeness, Spec §FR-006, §FR-007]
  - Regelung: [FR-006](../spec.md), [FR-007](../spec.md), [data-model.md](../data-model.md) (ergänzt)
- [x] CHK017 Ist geklärt, ob sich Zweck, Empfänger oder Speicherdauer des Datums ändern und Unterlagen anzupassen sind? [Gap, Spec §Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions) (ergänzt)
- [x] CHK018 Ist der Widerspruch als unverändert beschrieben und der Wechsel des Versicherungsnehmers klar ausgenommen? [Consistency, Spec §FR-008, §FR-011, Out of Scope]
  - Regelung: [FR-008](../spec.md), [FR-011](../spec.md), [Out of Scope](../spec.md#out-of-scope)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK002, CHK006, CHK012 bis CHK014, CHK016 und CHK017; die Spec ist an den genannten Stellen ergänzt.
- Bewertet am 2026-12-27 im Auftrag von Jochen: 17 von 18 Punkten erfüllt. Für CHK005, CHK007, CHK009, CHK014 und CHK017 wurde die Spec dabei präzisiert, für CHK017 auch docs/data-retention.md; das Verhalten ändert sich nicht.
- Offen ist CHK006: Festgelegt ist, dass sich ein falsches Datum nicht über die Anwendung berichtigen lässt. Es fehlt, warum darauf verzichtet wird und wie einem Antrag auf Berichtigung (Art. 16 DSGVO) entsprochen wird. Das entscheidet Jochen.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
