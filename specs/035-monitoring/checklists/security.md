# Security Checklist: Monitoring mit Dashboard, Alarmen und Protokollweiterleitung

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz prüfen (OWASP ASVS Stufe 2, DSGVO): Zugang zu den Messwerten,
Inhalt von Messwerten und Logs, Weiterleitung und Aufbewahrung in Splunk, Alarme
**Created**: 2026-12-27
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt, während der Umsetzung und nicht wie vorgesehen nach dem Plan.
Tiefe: Standard. Prüfer: wer den Pull Request prüft. „Nachweis“ nennt die Fundstelle als Vorschlag.
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugang zu den Messwerten

- [ ] CHK001 Ist festgelegt, dass Messwerte ohne ausdrückliche Einstellung nicht abrufbar sind? [Completeness, Spec §FR-005]
  - Nachweis: FR-005; US2 Szenario 1.
- [ ] CHK002 Ist „nicht öffentlich erreichbar“ so beschrieben, dass es sich ohne Kenntnis des Netzes prüfen lässt? [Measurability, Spec §FR-006, §SC-004]
  - Nachweis: FR-006 (eigener Anschluss, der öffentliche Zugang antwortet nie); SC-004.
- [ ] CHK003 Sind Mindestlänge, Herkunft und Prüfung des Tokens festgelegt? [Clarity, Spec §FR-007]
  - Nachweis: FR-007 (32 Zeichen, nur aus der Umgebung); data-model `vera.monitoring.token`.
- [ ] CHK004 Ist geregelt, was bei unsicheren Einstellungen geschieht und was die Meldung nicht nennen darf? [Exception Flow, Spec §FR-008]
  - Nachweis: FR-008; US2 Szenario 4.
- [ ] CHK005 Sind Anforderungen an den Wechsel des Tokens definiert, auch nach einem Verdacht? [Gap, Recovery]
  - Nachweis: ergänzt in FR-007.
- [ ] CHK006 Ist festgelegt, ob die Verbindung zum Anschluss der Messwerte verschlüsselt sein muss? [Gap, Plan §Threat Model]
  - Nachweis: ergänzt in FR-006.
- [ ] CHK007 Sind Anforderungen für die Oberflächen von Dashboard und Metriksammlung definiert (Erreichbarkeit, Anmeldung)? [Coverage, Spec §FR-012]
  - Nachweis: FR-012; Plan T-M9.

## Inhalt von Messwerten und Logs

- [ ] CHK008 Ist abschließend aufgezählt, was Messwerte nie enthalten dürfen? [Completeness, Spec §FR-004]
  - Nachweis: FR-004 mit Positivliste.
- [ ] CHK009 Ist geregelt, dass neue Messwerte einer Bibliothek nicht unbemerkt dazukommen? [Coverage, Spec §FR-004]
  - Nachweis: FR-004 (Positivliste); research R5.
- [ ] CHK010 Ist widerspruchsfrei festgelegt, ob Konto-IDs in Logs stehen dürfen, obwohl Issue #65 personenbezogene Daten ausschließt? [Conflict, Spec §FR-017, §Assumptions]
  - Nachweis: geklärt mit `/speckit-clarify`: keine Konto-ID im Log (FR-017).
- [ ] CHK011 Ist festgelegt, ob Mandats-IDs in Fehlerzeilen zulässig sind? [Gap, Spec §FR-017]
  - Nachweis: ergänzt in FR-017.
- [ ] CHK012 Sind die im Log verbotenen Inhalte einzeln genannt und mit Markerwerten prüfbar? [Measurability, Spec §FR-017, §SC-003]
  - Nachweis: FR-017; SC-003.

## Weiterleitung und Aufbewahrung in Splunk

- [ ] CHK013 Ist Verschlüsselung der Übertragung gefordert, einschließlich der Prüfung des Zertifikats? [Clarity, Spec §FR-015]
  - Nachweis: ergänzt in FR-015.
- [ ] CHK014 Ist beschrieben, was bei Ausfall des Empfängers mit VERA und mit den Logzeilen geschieht? [Exception Flow, Spec §FR-015]
  - Nachweis: FR-015; Plan „Restrisiko“.
- [ ] CHK015 Ist die Aufbewahrung als Zahl festgelegt, mit zulässigem Verzug der Löschung? [Measurability, Spec §FR-016]
  - Nachweis: FR-016 (90 Tage, höchstens ein Tag mehr); US4 Szenario 3.
- [ ] CHK016 Ist die Aufbewahrung in Splunk mit den 2 Jahren für Sicherheitsereignisse vereinbar? [Consistency, Spec §FR-016]
  - Nachweis: FR-016: Nachweis bleibt die Datenbank.
- [ ] CHK017 Ist festgelegt, wer in Splunk Zugriff auf die Logs haben darf? [Gap, Plan §Threat Model]
  - Nachweis: ergänzt in FR-016.
- [ ] CHK018 Ist die Pflicht zum Auftragsverarbeitungsvertrag und zum Ort der Verarbeitung benannt, falls Splunk von einem Dienstleister betrieben wird? [Gap, Dependency]
  - Nachweis: ergänzt in FR-016.

## Alarme

- [ ] CHK019 Ist für jeden kritischen Zustand eine Schwelle oder ein eindeutiger Auslöser dokumentiert? [Clarity, Spec §FR-011]
  - Nachweis: FR-011, Schwellen nach FR-013 in `alerts.yaml`.
- [ ] CHK020 Ist festgelegt, wer einen Alarm erhält und auf welchem Weg? [Ambiguity, Spec §Assumptions]
  - Nachweis: geklärt mit `/speckit-clarify`: erst mit der Zielumgebung (Assumptions, P-22).
- [ ] CHK021 Ist festgelegt, dass Alarmtexte keine schutzwürdigen Daten enthalten? [Gap, Spec §FR-011]
  - Nachweis: ergänzt in FR-011.
- [ ] CHK022 Sind Fehlalarme nach Neustart, bei mehreren Instanzen und bei ausgeschalteten Abrufen geregelt? [Edge Case, Spec §Edge Cases]
  - Nachweis: Edge Cases; US3 Szenario 2; SC-006.

## Annahmen und Abhängigkeiten

- [ ] CHK023 Ist benannt, was ohne eine echte Splunk-Instanz ungeprüft bleibt? [Assumption, Spec §Assumptions]
  - Nachweis: Assumptions (P-03 bleibt offen).
- [ ] CHK024 Sind Bedrohungen und Anforderungen einander zugeordnet? [Traceability, Plan §Threat Model]
  - Nachweis: T-M1 bis T-M9 mit Nachweisen.

## Notes

- Punkte ohne Nachweis zeigen Lücken der Spec zum Zeitpunkt der Erstellung. Wo sie geschlossen sind, steht die Fundstelle dabei.
- `/speckit-implement` liest die Markierungen, ändert sie aber nicht.
