# Security Checklist: Mandatsverwaltung für Vertrauenspersonen

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz vor `/speckit-tasks` prüfen (Anmeldung, Zugriffsschutz, Verschlüsselung, Protokolle)
**Created**: 2026-11-27
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor.
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Anmeldung, Zugangsdaten und Sitzungen

- [ ] CHK001 Ist festgelegt, wann der Fehlversuchszähler zurückgesetzt wird, insbesondere ob ein korrektes Passwort allein ihn zurücksetzt? [Completeness, Spec §FR-003, Gap]
- [ ] CHK002 Ist eindeutig, ob falsche Codes bei der Einrichtung des zweiten Faktors als Fehlversuche zählen? [Clarity, Spec §FR-003, §FR-005, Gap]
- [ ] CHK003 Sind Gültigkeitsdauer, Stärke und Übergabeweg des Startpassworts als Anforderung oder als benannte Abhängigkeit festgelegt? [Completeness, Spec §FR-005, Assumption]
- [ ] CHK004 Sind Anforderungen für eine nach dem Passwortwechsel abgebrochene Erstanmeldung definiert (Frist, Absicherung der Fortsetzung)? [Coverage, Exception Flow, Spec §FR-005, Plan §Threat Model]
- [ ] CHK005 Stimmen Spec und Plan darin überein, ab wann die Erstanmeldung abgeschlossen ist (Quittierung der Ersatzcodes)? [Consistency, Spec §US1 Szenario 6, §FR-007]
- [ ] CHK006 Ist festgelegt, was bei der Passwortvergabe gilt, wenn die Prüfung auf kompromittierte Passwörter nicht möglich ist? [Edge Case, Spec §FR-006, Gap]
- [ ] CHK007 Ist „Inaktivität“ so definiert, dass klar ist, ob Eingaben ohne Speichern zählen und was nach Ablauf am Bildschirm sichtbar bleiben darf? [Clarity, Spec §FR-004, §FR-032]
- [ ] CHK008 Ist gefordert, dass laufende Sitzungen enden, wenn ein Konto gesperrt oder zurückgesetzt wird? [Gap, Spec §Assumptions]
- [ ] CHK009 Sind gleichzeitige Sitzungen derselben Vertrauensperson ausdrücklich erlaubt, begrenzt oder ausgeschlossen? [Coverage, Gap]
- [ ] CHK010 Sind Anforderungen gegen massenhafte Anmeldeversuche über viele Konten oder aus einer Quelle definiert, einschließlich der Zuständigkeit (Anwendung oder Plattform)? [Gap, Spec §FR-003, Plan §T13]

## Zuständigkeit und Zugriffsschutz

- [ ] CHK011 Ist messbar, was „nicht unterscheidbar“ umfasst (Inhalt, Statusangabe, Antwortzeit)? [Measurability, Spec §FR-013]
- [ ] CHK012 Ist der Ausschluss des Administrators klar abgegrenzt zwischen Zugriff über die Oberfläche und Zugriff auf Datenbank, Schlüssel und Betrieb? [Clarity, Spec §FR-015, Plan §Threat Model]
- [ ] CHK013 Ist bewertet, ob die fortlaufende Mandatsnummer schutzwürdige Informationen preisgibt, und ist das Ergebnis dokumentiert? [Assumption, Spec §FR-020, §Assumptions]
- [ ] CHK014 Ist die Trennung zwischen Instanzen verschiedener Organisationen mit prüfbaren Kriterien beschrieben (Daten, Zugangsdaten, Schlüssel)? [Measurability, Spec §FR-009]

## Datenschutz und Verschlüsselung

- [ ] CHK015 Ist „personenbezogene Daten“ abschließend definiert, auch für Angaben zur Vertrauensperson, Quelladressen und Versicherungssummen? [Ambiguity, Spec §FR-030, §FR-031]
- [ ] CHK016 Ist das Verbot personenbezogener Daten im Protokoll der Sicherheitsereignisse vereinbar mit der Pflicht, Benutzer (und laut Plan Quelladressen) festzuhalten? [Conflict, Spec §FR-031, §FR-037, §SC-008]
- [ ] CHK017 Deckt die Verschlüsselungsanforderung alle im Datenmodell vorgesehenen Speicherorte ab, einschließlich Konten, Sitzungen und Sicherheitsereignissen? [Consistency, Spec §FR-030, Plan §Threat Model]
- [ ] CHK018 Sind Anforderungen an Verwaltung, Wechsel, Sicherung und Verlust des Schlüsselsatzes definiert? [Gap, Plan §Risiken]
- [ ] CHK019 Ist geklärt, wie ein Schlüsselwechsel mit dem unveränderlichen Änderungsprotokoll vereinbar ist (alte Schlüssel behalten oder neu verschlüsseln)? [Conflict, Spec §FR-035, Plan §R7/R9]
- [ ] CHK020 Sind Anforderungen an Datensicherung und Wiederherstellung beschrieben, einschließlich Schutz der Sicherungen? [Gap]
- [ ] CHK021 Ist festgelegt, ob der Browser Eingaben aus Mandatsformularen (z. B. IBAN) zur späteren Vervollständigung speichern darf? [Gap, Spec §FR-032]
- [ ] CHK022 Sind Aufbewahrungsfristen, Auskunft und Löschansprüche (DSGVO) mit Verantwortlichem und Zeitpunkt als Voraussetzung für den Produktivbetrieb benannt? [Dependency, Spec §Assumptions, §FR-029]

## Protokollierung und Nachvollziehbarkeit

- [ ] CHK023 Ist ausdrücklich entschieden, ob lesende Zugriffe auf Mandate protokolliert werden? [Coverage, Spec §FR-033, §FR-037, Gap]
- [ ] CHK024 Gelten Unveränderlichkeit und Schutz ausdrücklich auch für die Sicherheitsereignisse? [Completeness, Spec §FR-035, §FR-037]
- [ ] CHK025 Ist festgelegt, wie sich das System verhält, wenn ein Sicherheitsereignis nicht gespeichert werden kann? [Edge Case, Spec §FR-037, Gap]
- [ ] CHK026 Ist definiert, wer die Protokolle auf welchem Weg auswertet und wann auffällige Ereignisse gemeldet werden? [Gap, Spec §Assumptions]

## Erfolgskriterien, Bedrohungsmodell und Abhängigkeiten

- [ ] CHK027 Haben Sperre, Sitzungsende, Erstanmeldung und Verschlüsselung prüfbare Abnahmekriterien in Szenarien oder Erfolgskriterien? [Acceptance Criteria, Spec §FR-003, §FR-004, §FR-005, §FR-030]
- [ ] CHK028 Ist für „bei Prüfung null Vorkommen“ festgelegt, welche Ausgaben mit welchen Testdaten geprüft werden? [Measurability, Spec §SC-008]
- [ ] CHK029 Stehen die Schutzanforderungen des Bedrohungsmodells (z. B. gegen Anfragenfälschung, Einbettung fremder Seiten, Überlastung) auch in der Spec, wie es Constitution I verlangt? [Consistency, Plan §T7–T9, §T13, Constitution §I]
- [ ] CHK030 Ist festgelegt, welche OWASP-ASVS-Stufe als Maßstab gilt? [Clarity, Constitution §I, Gap]
- [ ] CHK031 Ist geregelt, wer die Restrisiken bis wann schriftlich akzeptiert, und ist diese Akzeptanz dokumentiert? [Completeness, Plan §Threat Model, Constitution §Governance]
- [ ] CHK032 Sind Sicherheitsanforderungen an das fehlende Anlegen, Entsperren und Zurücksetzen von Konten (einschließlich Identitätsprüfung) als Abhängigkeit festgehalten? [Dependency, Spec §Assumptions, Plan §Risiken]
- [ ] CHK033 Sind Anforderungen für den Fall eines Sicherheitsvorfalls definiert (Sitzungen beenden, Konten sperren, Schlüssel wechseln, Meldepflichten)? [Gap, Recovery Flow]

## Notes

- `[x]` nur setzen, wenn die Prüfung bestätigt, dass das Kriterium erfüllt ist.
- Offene Punkte bleiben unmarkiert, solange Klärung, Korrektur oder Bewertung fehlt.
- `/speckit-implement` liest den Stand der Kästchen als Gate und ändert ihn nicht.
- `checklists/requirements.md` wird separat von `/speckit-specify` und `/speckit-clarify` gepflegt.
- Anmerkungen können direkt unter dem jeweiligen Punkt ergänzt werden.
