# Security Checklist: Mandate an eine andere Vertrauensperson übergeben

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind der Wechsel des Zugriffs auf ganze Mandate, das Angebot durch Geschäftsführer oder Administrator bei gesperrtem Konto und der Nachweis der Übergabe.
**Created**: 2026-12-30
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [ ] CHK001 Ist abschließend festgelegt, wer anbieten, annehmen, ablehnen und zurückziehen darf? [Completeness, Spec §FR-001, §FR-011, §FR-013, §FR-016]
- [ ] CHK002 Ist eindeutig, ab wann die bisherige Person keinen Zugriff mehr hat und worauf sich das erstreckt? [Clarity, Spec §FR-010, §SC-002]
- [ ] CHK003 Ist „gesperrt“ so beschrieben, dass eine Drosselung nach falschen Anmeldungen nicht darunter fällt? [Clarity, Spec §FR-013]
- [ ] CHK004 Ist geregelt, was gilt, wenn das Konto vor der Annahme entsperrt wird? [Coverage, Spec §FR-013, Edge Cases]
- [ ] CHK005 Ist ausgeschlossen, dass Geschäftsführer oder Administrator sich selbst Mandate geben, und ist das verbleibende Risiko benannt? [Completeness, Spec §FR-014, Plan R-39]
- [ ] CHK006 Ist für jede Rolle festgelegt, welche Angaben sie bei einer Übergabe sieht? [Completeness, Spec §FR-008, §FR-014]
- [ ] CHK007 Sind die Anforderungen an die erneute Anmeldung für alle Anbietenden gleich und beziffert, und ist begründet, wo sie fehlt? [Consistency, Spec §FR-006, §FR-013, Research R11]

## Unversehrtheit

- [ ] CHK008 Ist festgelegt, dass Mandate einer Annahme zusammen oder gar nicht übergehen? [Completeness, Spec §FR-009, §SC-004]
- [ ] CHK009 Sind gleichzeitige Entscheidungen und zwei Angebote für dasselbe Mandat eindeutig geregelt? [Coverage, Spec §FR-005, §FR-011]
- [ ] CHK010 Ist geregelt, was mit offenen Versionen und Entwürfen geschieht, getrennt nach eigenem Angebot und Ausfall? [Consistency, Spec §FR-004, §FR-015, §FR-017]
- [ ] CHK011 Ist festgelegt, was mit Mandaten geschieht, die zwischen Angebot und Annahme gelöscht oder eingeschränkt werden? [Coverage, Spec §FR-009, Edge Cases]

## Nachweis

- [ ] CHK012 Sind die Angaben des Eintrags im Änderungsprotokoll abschließend genannt und an die Übergabe gebunden? [Completeness, Spec §FR-018, §SC-003]
- [ ] CHK013 Ist festgelegt, welche Schritte und Abrufe protokolliert werden und dass das vor der Ausgabe geschieht? [Completeness, Spec §FR-020]
- [ ] CHK014 Ist festgelegt, wann die Geschäftsstelle von einer Übergabe erfährt und wann nicht? [Clarity, Spec §FR-019]

## Eingaben und Grenzen

- [ ] CHK015 Sind Anzahl der Mandate, Änderungen je Tag und Abrufe beziffert? [Measurability, Spec §FR-001, §FR-021]
- [ ] CHK016 Ist festgelegt, dass fremde, unbekannte und falsch geformte Kennungen gleich beantwortet werden? [Coverage, Spec §FR-021]
- [ ] CHK017 Ist begründet, warum es keinen Freitext gibt? [Clarity, Spec §FR-003]

## Datenschutz

- [ ] CHK018 Ist begrenzt, welche Angaben über andere Vertrauenspersonen sichtbar werden? [Completeness, Spec §FR-002, Assumptions]
- [ ] CHK019 Sind die Orte genannt, an denen Namen und Mandatsinhalte nicht stehen dürfen? [Completeness, Spec §FR-022]
- [ ] CHK020 Ist die Aufbewahrung beendeter und offener Übergaben und des Eintrags am Mandat festgelegt? [Measurability, Spec §FR-023]
- [ ] CHK021 Ist benannt, dass interne Bemerkungen und hochgeladene Dateien mit übergehen, und erfährt die anbietende Person davon? [Coverage, Spec Assumptions, contracts/ui.md]
- [ ] CHK022 Sind R-26 und R-28 für den erweiterten Kreis der Öffnenden neu bewertet? [Dependency, Research R13]

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
