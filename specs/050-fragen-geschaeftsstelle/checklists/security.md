# Security Checklist: Fragen an die Geschäftsstelle

**Purpose**: Prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind Freitexte mit möglichen Angaben zu Mitgliedern, der Lesezugriff der Geschäftsstelle und der Bezug zu einem Mandat.
**Created**: 2026-12-30
**Feature**: [spec.md](../spec.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard.
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Berechtigung

- [x] CHK001 Ist abschließend festgelegt, wer Fragen stellen, lesen, beantworten und abschließen darf? [Completeness, Spec §FR-001, §FR-004, §FR-006, §FR-008, §FR-010]
  - Regelung: FR-001, FR-004 (eigene Fragen), FR-006, FR-008 (Geschäftsführer und Schreibkraft lesen, antworten und schließen ab), FR-010, FR-013
- [x] CHK002 Ist festgelegt, dass fremde, unbekannte und falsch geformte Kennungen gleich beantwortet werden? [Coverage, Spec §FR-021]
  - Regelung: FR-021 (unbekannt, fremd und falsch geformt verhalten sich gleich)
- [x] CHK003 Ist eindeutig, welche Mandate als Bezug zulässig sind und dass die Abweisung den Grund nicht verrät? [Clarity, Spec §FR-005]
  - Regelung: FR-005 (eigene, mindestens eine abgeschlossene Version, nicht eingeschränkt; Abweisung ohne Grund)
- [x] CHK004 Ist geregelt, was für Konten mit mehreren Rollen und für gesperrte Konten gilt? [Coverage, Spec Edge Cases]
  - Regelung: Edge Cases (beide Bereiche bei beiden Rollen; Frage eines gesperrten Kontos bleibt für die Geschäftsstelle lesbar), FR-010
- [x] CHK005 Ist geregelt, wer eine Frage nach einer Übergabe des Mandats sieht? [Consistency, Spec Edge Cases, Assumptions]
  - Regelung: Edge Cases und Assumptions (die Frage bleibt bei der Person, die sie gestellt hat)

## Eingaben und Grenzen

- [x] CHK006 Sind Länge, erlaubte Zeichen und Darstellung von Betreff und Text beziffert und für beide Seiten gleich? [Measurability, Spec §FR-002, §FR-011]
  - Regelung: FR-002 (3 bis 120 und 1 bis 2.000 Zeichen, keine Steuerzeichen, reiner Text), FR-011 (dieselben Regeln für beide Seiten)
- [x] CHK007 Sind neue Fragen, Beiträge und Lesezugriffe je Konto sowie Beiträge je Frage begrenzt und beziffert? [Measurability, Spec §FR-011, §FR-021]
  - Regelung: FR-021 (20 Fragen, 100 Beiträge je Tag, 300 Lesezugriffe je 10 Minuten, Geschäftsstelle wie 046 FR-017), FR-011 (50 Beiträge je Frage)
- [x] CHK008 Sind gleichzeitige Beiträge und Abschlüsse so geregelt, dass kein Text verloren geht? [Coverage, Spec §FR-015]
  - Regelung: FR-015, US2 Szenario 4 (nichts gespeichert, Grund genannt, Eingabe bleibt)
- [x] CHK009 Ist festgelegt, wann ein Abschluss erlaubt ist und dass er endgültig ist? [Clarity, Spec §FR-013]
  - Regelung: FR-013 (Vertrauensperson jederzeit, Geschäftsstelle nach einer Antwort; endgültig)

## Datenschutz

- [x] CHK010 Ist begrenzt, was die Geschäftsstelle über eine Frage aus dem Mandat erfährt? [Completeness, Spec §FR-007, §SC-004]
  - Regelung: FR-007, SC-004 (nur die Mandatsnummer)
- [x] CHK011 Ist festgelegt, wie Angaben zu Mitgliedern im Freitext vermieden werden, und ist das verbleibende Risiko benannt? [Completeness, Spec §FR-016, Assumption]
  - Regelung: FR-016 (Hinweis an beiden Formularen), Assumptions und R-40 (benannt, von Jochen am 2026-12-30 angenommen)
- [x] CHK012 Sind die Orte genannt, an denen Betreff und Texte nicht stehen dürfen? [Completeness, Spec §FR-017, §SC-006]
  - Regelung: FR-017, SC-006 (Datenbank im Klartext, Logs, Adressen, Sicherheitsereignisse, Browser-Speicher)
- [x] CHK013 Ist die Verschlüsselung einschließlich des Schlüsselwechsels gefordert? [Completeness, Spec §FR-017]
  - Regelung: FR-017 (wie Mandatsinhalte, auch beim Schlüsselwechsel)
- [x] CHK014 Sind Aufbewahrung und Beginn der Frist für jeden Stand festgelegt, und ist begründet, warum wartende Fragen nicht enden? [Measurability, Spec §FR-019]
  - Regelung: FR-019 (zwei Jahre nach Abschluss oder letztem Beitrag; wartende bleiben, damit keine unbeantwortet verschwindet)
- [x] CHK015 Ist geregelt, was mit einer Frage geschieht, wenn ihr Mandat gelöscht, gekürzt oder eingeschränkt wird? [Coverage, Spec §FR-020, Edge Cases]
  - Regelung: FR-020 (gelöscht nach Widerspruch oder als Fehlanlage), Edge Cases (Kürzung, Einschränkung und Löschung nach Frist)
- [x] CHK016 Ist festgelegt, welche Namen und Kontaktdaten jede Seite von der anderen sieht? [Clarity, Spec §FR-007, §FR-016]
  - Regelung: FR-007 (Name, Telefon, bei eigenen Beiträgen der Verfasser), FR-016 (die Vertrauensperson sieht nur „Geschäftsstelle“)
- [x] CHK017 Ist ausgeschlossen, dass Inhalte VERA per E-Mail oder auf anderem Weg verlassen? [Completeness, Spec §FR-009, Out of Scope]
  - Regelung: FR-009, Out of Scope (keine E-Mail, kein anderer Kanal, kein Export)

## Nachweis und Ausnahmen

- [x] CHK018 Ist festgelegt, welche Zugriffe und Änderungen protokolliert werden, mit welchen Angaben und dass das vor der Ausgabe geschieht? [Completeness, Spec §FR-018]
  - Regelung: FR-018 (Konto, Fragen, Mandate; vor der Ausgabe, Änderungen zusammen mit dem Ereignis)
- [x] CHK019 Ist geregelt, was gilt, wenn das Protokollieren oder das Entschlüsseln misslingt? [Exception Flow, Spec §FR-018, Edge Cases]
  - Regelung: FR-018 (keine Daten und keine Änderung ohne Protokoll), Edge Cases (nicht lesbare Frage gekennzeichnet, übrige sichtbar)
- [x] CHK020 Sind Fragen während einer Wiederherstellung der Datenbank berücksichtigt? [Gap]
  - Regelung: Edge Cases (gesperrt bis zum Abschluss; Frage zu einem inzwischen gelöschten Mandat endet nach ihrer Frist)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Die Marker setzt der Prüfer; `/speckit-implement` liest sie und ändert sie nicht.
- Geprüft am 2026-12-30 von Claude im Auftrag von Jochen („Ja, Claude prüft und hakt ab“). Zwei Lücken wurden dabei in der Spezifikation geschlossen:
  Eingeschränkte Mandate sind kein zulässiger Bezug (FR-005), und eine Frage zu einem Mandat, das nach der Sicherung gelöscht wurde, ist nach einer
  Rücksicherung wieder da (Edge Cases). Der Server verhielt sich schon so.
