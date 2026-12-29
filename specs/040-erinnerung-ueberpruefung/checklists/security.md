# Security Checklist: Erinnerung an die Überprüfung der Versicherungssummen

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind die neue Liste über alle eigenen Mandate, der Vermerk als Freitext, die Preise aus fremder Quelle und die Einstellung der Administratoren.
**Created**: 2026-12-28
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` vor dem Plan erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist festgelegt, wer fällige Mandate sieht und wer zurückstellen darf, auch für Administratoren? [Completeness, Spec §FR-011]
  - Regelung: FR-011 (nur eigene Mandate; Administratoren sehen keine), FR-010 (Einstellung nur durch Administratoren)
- [x] CHK002 Ist das Verhalten für fremde, gelöschte und unbekannte Mandate widerspruchsfrei zu den übrigen Funktionen? [Consistency, Spec §FR-011]
  - Regelung: FR-011 mit Verweis auf 001 FR-013
- [x] CHK003 Ist festgelegt, in welchen Zuständen eines Mandats das Zurückstellen abgewiesen wird? [Coverage, Spec §FR-007, User Story 2]
  - Regelung: FR-007 (nur fällig, aktiv, nicht gekündigt, ohne offene Version), User Story 2 (3)
- [x] CHK004 Ist für die Einstellung die erneute Anmeldung verlangt wie bei den übrigen Regeln? [Consistency, Spec §FR-010]
  - Regelung: FR-010 mit Verweis auf 033 FR-010, User Story 4 (2)

## Fälligkeit und Einstellung

- [x] CHK005 Sind Beginn, Ende und Zeitzone der Frist so beschrieben, dass sich Grenztage objektiv prüfen lassen? [Measurability, Spec §FR-002, Edge Cases]
  - Regelung: FR-002 (Tag des Ablaufs eingeschlossen, Europe/Berlin), User Story 1 (1, 2), Edge Cases (29.02.)
- [x] CHK006 Ist die Rechnung für den Erntewert eindeutig, auch bei fehlenden Preisen oder Getreidearten? [Clarity, Spec §FR-003, Edge Cases]
  - Regelung: FR-003, User Story 3 (2, 3), Edge Cases (fehlende Arten, Erntewert 0,00 €)
- [x] CHK007 Sind Wertebereiche und Voreinstellung der Einstellung mit Zahlen festgelegt? [Measurability, Spec §FR-010]
  - Regelung: FR-010 (1 bis 10 Jahre, 5 bis 100 Prozent; 5 Jahre, 1 Jahr, 20 %), User Story 4 (3)
- [x] CHK008 Ist ausgeschlossen, dass Preise aus fremder Quelle einen Betrag verändern? [Coverage, Spec §FR-016]
  - Regelung: FR-016

## Eingaben und Fehlerfälle

- [x] CHK009 Sind Länge, zulässige Zeichen und Ausgabe des Vermerks festgelegt? [Completeness, Spec §FR-007]
  - Regelung: FR-007 (1 bis 500 Zeichen, zulässige Zeichen, Ausgabe nur als Text)
- [x] CHK010 Ist festgelegt, was bei gleichzeitigen Änderungen und teilweisem Speichern gilt? [Coverage, Exception Flow, Spec §FR-008, Edge Cases]
  - Regelung: FR-008 (ganz oder gar nicht), Edge Cases (zwei Fenster, verworfene Version)
- [x] CHK011 Ist beschrieben, was die Liste zeigt, wenn Mandate, Einstellung oder Preise nicht lesbar sind, damit keine Fälligkeit unbemerkt fehlt? [Coverage, Exception Flow, Spec Edge Cases]
  - Regelung: Edge Cases (Zahl der nicht lesbaren Mandate, Fehlermeldung statt scheinbar leerer Liste)
- [x] CHK012 Sind Mengenbegrenzungen für Abrufe und Zurückstellen mit Zahlen festgelegt? [Measurability, Spec §FR-013]
  - Regelung: FR-013 (300 Abrufe in 10 Minuten, 20 Änderungen am Tag)

## Nachweis und Datenschutz

- [x] CHK013 Ist festgelegt, welche Abrufe als Lesezugriff protokolliert werden, und ist die Ausnahme für die bloße Zahl begründet? [Clarity, Spec §FR-012]
  - Regelung: FR-012 (die Zahl nennt kein Mandat)
- [x] CHK014 Ist festgelegt, was der Eintrag zum Zurückstellen enthält und dass er als Überprüfung erkennbar ist? [Completeness, Spec §FR-008, §SC-004]
  - Regelung: FR-008, SC-004
- [x] CHK015 Sind die Orte genannt, an denen Vermerk, Namen und Beträge nicht stehen dürfen, und gibt es dafür ein Erfolgskriterium? [Acceptance Criteria, Spec §FR-014, §SC-006]
  - Regelung: FR-014, SC-006
- [x] CHK016 Ist geregelt, wie der Vermerk auf das Nötige begrenzt bleibt (Datenminimierung)? [Coverage, Spec §FR-007]
  - Regelung: FR-007 (Hinweis im Dialog, höchstens 500 Zeichen)
- [x] CHK017 Sind Speicherdauer und Empfänger von Tag und Vermerk festgelegt, auch für beide Exporte? [Completeness, Spec §FR-015]
  - Regelung: FR-015, Assumptions, docs/data-retention.md
- [x] CHK018 Ist benannt, was VERA nicht nachweist, nämlich ob das Gespräch wirklich stattgefunden hat? [Assumption, Spec Out of Scope]
  - Regelung: Out of Scope, plan.md „Restrisiko“

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fehlten Regelungen zu CHK012, CHK016 und CHK018; die Spec ist an den genannten Stellen ergänzt.
- Bewertet am 2026-12-29 im Auftrag von Jochen: alle 18 Punkte erfüllt, ohne Änderung an der Spec.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
