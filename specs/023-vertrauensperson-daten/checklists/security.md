# Security Checklist: Angaben der Vertrauensperson in ihren Einstellungen

**Purpose**: Vor `/speckit-tasks` prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind personenbezogene Kontaktdaten und die Bankverbindung der Vertrauensperson, der Zugriff nur auf die eigenen Angaben, das Leserecht des Administrators, die erneute Anmeldung, die Verschlüsselung, das Protokoll, die Sperre und der Versicherungsschein.
**Created**: 2026-12-23
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Autorisierung

- [x] CHK001 Ist eindeutig festgelegt, dass nur das angemeldete Konto mit der Rolle Vertrauensperson seine Angaben lesen und ändern darf und die Schnittstelle keine Kontokennung annimmt? [Completeness, Spec §FR-005, US4]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK002 Ist abschließend festgelegt, welche Angaben der Administrator sieht (nur Name und Telefon), wo er sie sieht (nur in der Kontenübersicht) und dass er sie nur lesen darf? [Clarity, Spec §FR-005, Clarifications]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK003 Ist für die übrigen Rollen (Export, Beitragseinzug) und für Konten, die noch auf ihre Freigabe warten, ausdrücklich festgelegt, dass sie keinen Zugriff haben? [Coverage, Spec §FR-005, Assumptions]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK004 Ist festgelegt, ob das Lesen von Name und Telefon durch den Administrator protokolliert wird, wie Lesezugriffe auf Mandate? [Gap]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK005 Ist der Zweck festgelegt, zu dem der Administrator Name und Telefon sieht (Erreichbarkeit bei Sperre oder Rücksetzcode), damit die Zweckbindung nach DSGVO nachvollziehbar ist? [Clarity, Spec §FR-005]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK006 Ist festgelegt, ob die Angaben der Vertrauensperson in den Export aus 005 (Finanzbehörde, Vollexport) gehören oder ausdrücklich nicht? [Gap]
  - Regelung: [FR-011](../spec.md#fr-011)

## Erneute Anmeldung und Zahlungsziel

- [x] CHK007 Ist eindeutig festgelegt, bei welchen Änderungen eine erneute Anmeldung nötig ist: beim Hinzufügen, Ändern und Entfernen der Bankverbindung, und auch dann, wenn sich nur der Kontoinhaber ändert? [Clarity, Spec §FR-006, Plan R7]
  - Regelung: [FR-006](../spec.md#fr-006)
- [x] CHK008 Stimmen Spec und Plan darin überein, dass schon das erstmalige Hinzufügen einer Bankverbindung eine erneute Anmeldung verlangt? Die Spec nennt nur „Ändern oder Entfernen“. [Conflict, Spec §FR-006, Plan R7]
  - Regelung: [FR-006](../spec.md#fr-006), [research R7](../research.md#r7-erneute-anmeldung-und-sicherheitsereignis-bei-der-bankverbindung)
- [x] CHK009 Ist festgelegt, wie die Vertrauensperson von einer Änderung ihrer Bankverbindung erfährt, die sie nicht selbst vorgenommen hat (z. B. Hinweis bei der nächsten Anmeldung)? Oder ist bewusst festgelegt, dass der Verlauf genügt? [Gap, Exception Flow]
  - Regelung: [FR-006](../spec.md#fr-006), [FR-009](../spec.md#fr-009)
- [x] CHK010 Ist festgelegt, welche Angaben das Sicherheitsereignis zur Bankverbindung enthält und welche nicht (keine IBAN, kein Kontoinhaber)? [Completeness, Spec §FR-006, Data Model]
  - Regelung: [FR-006](../spec.md#fr-006)

## Eingabeprüfung

- [x] CHK011 Sind für jedes Feld Länge, erlaubte Zeichen und Format festgelegt, und stimmen sie mit den Feldern des Mandats überein? [Consistency, Spec §FR-004]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK012 Ist festgelegt, dass Eingaben mit Feldfehlern abgelehnt werden, ohne still korrigiert zu werden? Gilt das auch für die IBAN mit Leerzeichen, die ohne Leerzeichen gespeichert wird? [Consistency, Spec §FR-004]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK013 Ist eindeutig, wann Anschrift und Bankverbindung als „ganz oder gar nicht“ gelten und welcher Fehler bei teilweiser Eingabe erscheint? [Clarity, Spec §FR-004, Data Model]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK014 Sind die Fehlermeldungen so festgelegt, dass sie keine gespeicherten Werte oder Angaben anderer Konten preisgeben? [Completeness, Spec §FR-009]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK015 Ist festgelegt, ob die E-Mail-Adresse bestätigt werden muss oder bewusst ungeprüft auf den Versicherungsschein kommt? [Assumption, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003), [Assumptions](../spec.md#assumptions)

## Schutz gespeicherter Daten

- [x] CHK016 Ist festgelegt, welche Angaben verschlüsselt gespeichert werden: alle Angaben oder nur die Bankverbindung? [Clarity, Spec §FR-011, Plan R2]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK017 Ist festgelegt, dass die Schlüsselpflege des Betriebs die Angaben und die Werte des Verlaufs mit erfasst? [Completeness, Spec §FR-011, Plan R3]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK018 Ist festgelegt, was geschieht, wenn gespeicherte Angaben nicht entschlüsselt werden können: Gilt die Sperre, gibt es eine Meldung oder ein Sicherheitsereignis? [Gap, Exception Flow]
  - Regelung: [FR-011](../spec.md#fr-011), [Edge Cases](../spec.md#edge-cases)
- [x] CHK019 Ist festgelegt, wie lange die Angaben und ihr Verlauf aufbewahrt werden, und was beim späteren Löschen eines Kontos mit ihnen geschieht? [Gap, Spec §FR-011]
  - Regelung: [FR-011](../spec.md#fr-011)

## Protokoll und Auskunft

- [x] CHK020 Ist festgelegt, welche Werte der Verlauf enthält (alte und neue Werte, IBAN gekürzt), und ist die Kürzung der IBAN eindeutig definiert? [Clarity, Spec §FR-009, Data Model]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK021 Ist festgelegt, dass die Angaben nicht in technischen Logs, Fehlermeldungen und URLs erscheinen, und gilt das auch für die Antworten mit Konflikt- oder Sperrcodes? [Completeness, Spec §FR-009]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK022 Reicht die Seite „Einstellungen“ mit Verlauf als Auskunft nach Art. 15 DSGVO, und ist auch der Teil der Auskunft geregelt, den das Konto selbst nicht sieht (z. B. die Sicherheitsereignisse)? [Assumption, Spec §FR-011]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK023 Ist festgelegt, ob Antworten mit Angaben nicht zwischengespeichert werden dürfen? Die Verträge nennen `no-store`, die Spec nicht. [Gap, Contracts api.md]
  - Regelung: [FR-009](../spec.md#fr-009)

## Sperre und Versicherungsschein

- [x] CHK024 Ist festgelegt, dass die Sperre serverseitig bei jedem Anlegen und Abschließen gilt, unabhängig von Hinweisen in der Oberfläche? [Completeness, Spec §FR-007, §FR-012]
  - Regelung: [FR-007](../spec.md#fr-007), [FR-012](../spec.md#fr-012)
- [x] CHK025 Ist eindeutig festgelegt, welche Angaben der Vertrauensperson in das Dokument dürfen (Name, Telefon, Mobil, E-Mail) und welche nie (Anschrift, Bankverbindung)? [Clarity, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK026 Ist festgelegt, dass spätere Änderungen kein gespeichertes Dokument ändern, und ist das messbar (Prüfsumme)? [Measurability, Spec §FR-008, §SC-003]
  - Regelung: [FR-008](../spec.md#fr-008), [SC-003](../spec.md#sc-003)
- [x] CHK027 Ist für nachträglich erzeugte Dokumente (021 FR-015a) eindeutig festgelegt, welche Angaben sie zeigen und wann sie entstehen? [Clarity, Spec §FR-008, Clarifications „Beim Planen“]
  - Regelung: [FR-008](../spec.md#fr-008)

## Missbrauch und Verfügbarkeit

- [x] CHK028 Ist festgelegt, ob das Speichern eine Nutzungsgrenze braucht? Der Plan verzichtet bewusst darauf; ist das begründet? [Gap, Contracts api.md]
  - Regelung: [FR-010](../spec.md#fr-010), [Edge Cases](../spec.md#edge-cases)
- [x] CHK029 Ist festgelegt, wie gleichzeitige Änderungen erkannt werden und dass keine Änderung verloren geht? [Completeness, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK030 Ist der Zustand nach dem Einspielen (alle Vertrauenspersonen gesperrt) als Anforderung mit Hinweis und Release-Hinweis beschrieben? [Coverage, Spec Edge Cases, §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012), [Edge Cases](../spec.md#edge-cases)

## Nachvollziehbarkeit

- [x] CHK031 Ist jede Bedrohung aus dem Bedrohungsmodell (T-V1 bis T-V11) mindestens einer Anforderung der Spec zugeordnet? [Traceability, Plan Threat Model]
  - Regelung: [plan Threat Model](../plan.md#threat-model)
- [x] CHK032 Ist festgelegt, dass das Sicherheitsinventar und das Verzeichnis der Verarbeitungstätigkeiten die neue Datenart „Angaben der Vertrauensperson“ aufnehmen? [Gap, Constitution V]
  - Regelung: [FR-011](../spec.md#fr-011), [Assumptions](../spec.md#assumptions)

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- „Regelung: –“ heißt: Die Spec enthält noch keine Regel dafür; der Link folgt, sobald sie ergänzt ist.
