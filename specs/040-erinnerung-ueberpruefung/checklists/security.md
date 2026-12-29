# Security Checklist: Erinnerung an die Überprüfung der Versicherungssummen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind die neue Liste über alle eigenen Mandate, der Vermerk als Freitext, die Preise aus fremder Quelle und die Einstellung der Administratoren.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` vor dem Plan erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [ ] CHK001 Ist festgelegt, wer fällige Mandate sieht und wer zurückstellen darf, auch für Administratoren? [Completeness, Spec §FR-011]
- [ ] CHK002 Ist das Verhalten für fremde, gelöschte und unbekannte Mandate widerspruchsfrei zu den übrigen Funktionen? [Consistency, Spec §FR-011]
- [ ] CHK003 Ist festgelegt, in welchen Zuständen eines Mandats das Zurückstellen abgewiesen wird? [Coverage, Spec §FR-007, User Story 2]
- [ ] CHK004 Ist für die Einstellung die erneute Anmeldung verlangt wie bei den übrigen Regeln? [Consistency, Spec §FR-010]

## Fälligkeit und Einstellung

- [ ] CHK005 Sind Beginn, Ende und Zeitzone der Frist so beschrieben, dass sich Grenztage objektiv prüfen lassen? [Measurability, Spec §FR-002, Edge Cases]
- [ ] CHK006 Ist die Rechnung für den Erntewert eindeutig, auch bei fehlenden Preisen oder Getreidearten? [Clarity, Spec §FR-003, Edge Cases]
- [ ] CHK007 Sind Wertebereiche und Voreinstellung der Einstellung mit Zahlen festgelegt? [Measurability, Spec §FR-010]
- [ ] CHK008 Ist ausgeschlossen, dass Preise aus fremder Quelle einen Betrag verändern? [Coverage, Spec §FR-016]

## Eingaben und Fehlerfälle

- [ ] CHK009 Sind Länge, zulässige Zeichen und Ausgabe des Vermerks festgelegt? [Completeness, Spec §FR-007]
- [ ] CHK010 Ist festgelegt, was bei gleichzeitigen Änderungen und teilweisem Speichern gilt? [Coverage, Exception Flow, Spec §FR-008, Edge Cases]
- [ ] CHK011 Ist beschrieben, was die Liste zeigt, wenn Mandate, Einstellung oder Preise nicht lesbar sind, damit keine Fälligkeit unbemerkt fehlt? [Coverage, Exception Flow, Spec Edge Cases]
- [ ] CHK012 Sind Mengenbegrenzungen für Abrufe und Zurückstellen mit Zahlen festgelegt? [Measurability, Spec §FR-013]

## Nachweis und Datenschutz

- [ ] CHK013 Ist festgelegt, welche Abrufe als Lesezugriff protokolliert werden, und ist die Ausnahme für die bloße Zahl begründet? [Clarity, Spec §FR-012]
- [ ] CHK014 Ist festgelegt, was der Eintrag zum Zurückstellen enthält und dass er als Überprüfung erkennbar ist? [Completeness, Spec §FR-008, §SC-004]
- [ ] CHK015 Sind die Orte genannt, an denen Vermerk, Namen und Beträge nicht stehen dürfen, und gibt es dafür ein Erfolgskriterium? [Acceptance Criteria, Spec §FR-014, §SC-006]
- [ ] CHK016 Ist geregelt, wie der Vermerk auf das Nötige begrenzt bleibt (Datenminimierung)? [Coverage, Spec §FR-007]
- [ ] CHK017 Sind Speicherdauer und Empfänger von Tag und Vermerk festgelegt, auch für beide Exporte? [Completeness, Spec §FR-015]
- [ ] CHK018 Ist benannt, was VERA nicht nachweist, nämlich ob das Gespräch wirklich stattgefunden hat? [Assumption, Spec Out of Scope]

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK012, CHK016 und CHK018; die Spec ist an den genannten Stellen ergänzt.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
