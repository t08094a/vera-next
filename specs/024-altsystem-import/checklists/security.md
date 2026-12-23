# Security Checklist: Mandate aus dem Altsystem übernehmen

**Purpose**: Vor `/speckit-tasks` prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind der Upload verschlüsselter Dateien und ZIP-Pakete, der Schlüssel des Altsystems, Klartext nur im Speicher, der Leser für das Datenbankformat, die Übernahme personenbezogener und finanzieller Daten, Doppelanlagen, der Schalter in den Einstellungen und das Protokoll.
**Created**: 2026-12-23
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Verfügbarkeit

- [x] CHK001 Ist eindeutig festgelegt, dass nur die Rolle Vertrauensperson importieren darf und übernommene Mandate immer der importierenden Person gehören? [Completeness, Spec §FR-002]
  - Regelung: [FR-002](../spec.md#fr-002)
- [x] CHK002 Ist festgelegt, dass der Import nur mit eingeschaltetem Schalter und konfiguriertem Schlüssel verfügbar ist, und gilt das für Vorschau und Übernahme gleichermaßen? [Consistency, Spec §FR-001, Contracts api.md]
  - Regelung: [FR-001](../spec.md#fr-001)
- [x] CHK003 Ist festgelegt, wer den Schalter bedienen darf, mit erneuter Anmeldung, Verlauf und Sicherheitsereignis? [Completeness, Spec §FR-001, US4]
  - Regelung: [FR-001](../spec.md#fr-001)
- [x] CHK004 Ist festgelegt, was mit einer laufenden Vorschau geschieht, wenn der Import zwischenzeitlich ausgeschaltet wird? [Edge Case, Spec Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)
- [x] CHK005 Ist das Restrisiko des fehlenden Abgleichs der Vertrauensperson (wer die Datei hat, darf sie übernehmen) als bewusste Entscheidung mit Nachweis und Risikoakzeptanz beschrieben? [Assumption, Spec §FR-011, Plan T-A7]
  - Regelung: [FR-011](../spec.md#fr-011)

## Schlüssel und Entschlüsselung

- [x] CHK006 Ist festgelegt, woher der Schlüssel kommt, dass er nie im Repository, in Issues, Logs oder Fehlern erscheint, und wie seine Länge geprüft wird? [Completeness, Spec Assumptions, Data Model]
  - Regelung: [Assumptions](../spec.md#assumptions), [FR-001](../spec.md#fr-001)
- [x] CHK007 Ist festgelegt, dass entschlüsselte Inhalte nur im Arbeitsspeicher verarbeitet werden, auch nicht in temporären Dateien einer Bibliothek? [Clarity, Spec §FR-004, Plan R2]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK008 Ist festgelegt, wie eine Datei mit falschem Schlüssel, falscher Länge oder ohne gültigen Datenbankkopf abgelehnt wird, ohne Inhalte preiszugeben? [Coverage, Spec §FR-004]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK009 Ist festgelegt, dass der Server nur „Schlüssel vorhanden“ an die Einstellungen weitergibt, nie den Schlüssel selbst? [Clarity, Plan R6]
  - Regelung: [FR-001](../spec.md#fr-001)

## Upload, Pakete und Dateiformat

- [x] CHK010 Sind alle festen Grenzen (Anfragegröße, Größe je Datei, Einträge, entpackte Gesamtgröße, Verhältnis, Importe je Stunde) mit Zahlen festgelegt und als nicht änderbar gekennzeichnet? [Measurability, Spec §FR-012, Plan R3]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK011 Ist festgelegt, dass Pfadangaben (`../`, absolute Pfade) abgelehnt und nichts auf die Festplatte entpackt wird? [Completeness, Spec §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK012 Ist festgelegt, dass die größere Anfragegrenze nur für die Import-Endpunkte gilt und alle anderen bei 001 FR-044 bleiben? [Consistency, Spec §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK013 Ist festgelegt, wie eine Datei anderer Art (z. B. PDF mit Endung `.vera`, ZIP ohne `.vera`) erkannt und abgelehnt wird – am Inhalt, nicht an der Endung? [Clarity, Spec US2, Contracts api.md]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK014 Sind Schutzanforderungen für das Lesen manipulierter Datenbankdateien (Zyklen, falsche Längen, zu tiefe Strukturen) festgelegt? [Gap, Plan R2, T-A3]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK015 Ist festgelegt, wie mit anderen Einträgen im Paket (z. B. `vera.pref`, versteckte Dateien, Unterordner) umgegangen wird? [Coverage, Spec Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)

## Übernommene Daten

- [x] CHK016 Ist festgelegt, dass alle übernommenen Felder dieselben Prüfungen wie beim Anlegen durchlaufen, und was mit ungültigen Pflicht- und freiwilligen Angaben geschieht? [Consistency, Spec §FR-006]
  - Regelung: [FR-006](../spec.md#fr-006)
- [x] CHK017 Ist festgelegt, welche Angaben aus dem Altsystem bewusst nicht übernommen werden (Fax, Telefon und Name der Vertrauensperson) und dass sie nirgends gespeichert werden? [Completeness, Spec §FR-006, §FR-011]
  - Regelung: [FR-006](../spec.md#fr-006), [FR-011](../spec.md#fr-011)
- [x] CHK018 Ist festgelegt, dass Notizen als öffentliche Bemerkung erst nach Prüfung durch die Vertrauensperson auf einem Versicherungsschein erscheinen (offene Version 1)? [Clarity, Spec §FR-006, §FR-007]
  - Regelung: [FR-006](../spec.md#fr-006), [FR-007](../spec.md#fr-007)
- [x] CHK019 Ist festgelegt, dass eine Datei nur ganz oder gar nicht übernommen wird und Fehler einer Datei die übrigen nicht verhindern? [Completeness, Spec §FR-005]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK020 Ist festgelegt, wie Abweichungen der Gesamtsumme angezeigt werden und dass sie die Übernahme nicht verhindern? [Clarity, Spec §FR-009, §SC-002]
  - Regelung: [FR-009](../spec.md#fr-009), [SC-002](../spec.md#sc-002)

## Doppelanlagen und fremde Mandate

- [x] CHK021 Ist festgelegt, dass eine Mandatsnummer einer anderen Vertrauensperson zur Ablehnung führt, ohne Angaben über das andere Mandat preiszugeben? [Completeness, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK022 Ist „Ersetzen“ eindeutig auf eigene Mandate ohne abgeschlossene Version begrenzt und beschrieben, was ersetzt wird? [Clarity, Spec §FR-010, US3]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK023 Ist festgelegt, dass eine in der Vorschau eingegebene Mandatsnummer dieselben Prüfungen durchläuft und vor der Übernahme erneut geprüft wird? [Consistency, Spec §FR-003, §FR-010]
  - Regelung: [FR-003](../spec.md#fr-003), [FR-010](../spec.md#fr-010)
- [x] CHK024 Ist festgelegt, dass die Übernahme alle Prüfungen der Vorschau wiederholt (geänderte Datei, gleichzeitige Übernahme, Schalter aus)? [Gap, Spec Edge Cases, Plan R5]
  - Regelung: [Edge Cases](../spec.md#edge-cases)

## Protokoll, Logs und Datenschutz

- [x] CHK025 Ist festgelegt, wie die Übernahme im Änderungsprotokoll erscheint und welche Zahlen das Sicherheitsereignis enthält, ohne Inhalte? [Completeness, Spec §FR-013]
  - Regelung: [FR-013](../spec.md#fr-013)
- [x] CHK026 Ist festgelegt, dass Dateinamen und Inhalte der Dateien nicht in Logs, Fehlermeldungen oder Ereignissen erscheinen, und ist das messbar (Markerwerte)? [Measurability, Spec §FR-013, §SC-003]
  - Regelung: [FR-013](../spec.md#fr-013), [SC-003](../spec.md#sc-003)
- [x] CHK027 Ist die Rechtsgrundlage der Übernahme (Fortführung der bestehenden Verträge, Art. 6 Abs. 1 lit. b DSGVO) und der Hinweis an die Mitglieder (Systemwechsel) beschrieben oder bewusst als nicht nötig festgehalten? [Gap]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK028 Ist festgelegt, dass für Tests nur künstliche Dateien verwendet werden und echte Sicherungen nur lokal und nur mit Zahlen ausgewertet werden? [Completeness, Spec Input, Plan R4, R10]
  - Regelung: [FR-015](../spec.md#fr-015)

## Sperren und Grenzen

- [x] CHK029 Ist festgelegt, dass der Import wie das Anlegen gesperrt ist, solange Briefkopf oder Angaben der Vertrauensperson fehlen? [Consistency, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK030 Ist begründet, warum die Nutzungsgrenze für einzelne Anlagen (10 je Tag) nicht gilt, und ist die eigene Grenze festgelegt? [Clarity, Spec Assumptions, §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012), [Assumptions](../spec.md#assumptions)
- [x] CHK031 Ist ein messbares Ziel für Last und Speicher bei großen Paketen festgelegt? [Measurability, Spec §SC-001, §SC-004]
  - Regelung: [SC-001](../spec.md#sc-001), [SC-004](../spec.md#sc-004)

## Nachvollziehbarkeit

- [x] CHK032 Ist jede Bedrohung aus dem Bedrohungsmodell (T-A1 bis T-A11) mindestens einer Anforderung der Spec zugeordnet? [Traceability, Plan Threat Model]
  - Regelung: [plan Threat Model](../plan.md#threat-model)
- [x] CHK033 Ist festgelegt, dass Sicherheitsinventar, Aufbewahrung und Release-Hinweise (Schlüssel, Schalter) ergänzt werden? [Gap, Constitution V]
  - Regelung: [FR-016](../spec.md#fr-016)

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- „Regelung: –“ heißt: Die Spec enthält noch keine Regel dafür; der Link folgt, sobald sie ergänzt ist.
