# Security Checklist: Versionierung des Versicherungsscheins

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Unveränderlichkeit, Autorisierung, Protokolle, Schnappschüsse mit Stammdaten, Aufbewahrung, Export, Missbrauch
**Created**: 2026-12-21 · **Bewertet**: 2026-12-21 (Nachweise vom Assistenten, Bestätigung durch den Prüfer)
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Unveränderlichkeit und Integrität

- [x] CHK001 Ist in der Spec festgelegt, dass die Unveränderlichkeit abgeschlossener Versionen auch bei einem Fehler in der Anwendung gilt (Datenbankrolle nur Einfügen/Lesen), oder steht das nur im Plan? [Traceability, Spec §FR-006, Plan R2, T-V1]
  - Nachweis: FR-006 (technisch in der Datenbank erzwungen), Plan R2, T-V1.
- [x] CHK002 Ist definiert, welche Stellen eine abgeschlossene Version überhaupt noch verändern dürfen (Kürzung nach 004, künftig „aufgehoben“ durch #94) und mit welcher Berechtigung? [Completeness, Spec §FR-001, §FR-006, §FR-014]
  - Nachweis: FR-006: ändern nur Kürzung und Löschung nach 004.
- [x] CHK003 Ist eindeutig, ob „aufgehoben“ (#94) eine Änderung der Version ist oder ein zusätzlicher Eintrag, damit FR-006 nicht widersprochen wird? [Conflict, Spec §FR-001, §FR-006]
  - Nachweis: FR-006: Aufhebung als eigener, unveränderlicher Eintrag.
- [x] CHK004 Ist festgelegt, wie Manipulation an Schnappschuss oder Zusammenfassung erkannt würde (z. B. Bindung an Mandat und Nummer bei der Verschlüsselung)? [Gap, Spec §FR-006]
  - Nachweis: FR-021: Verschlüsselung gebunden an Mandat und Versionsnummer; research R13.
- [x] CHK005 Ist die Nummerierung der Versionen (lückenlos, eindeutig je Mandat) als Anforderung festgehalten, auch bei gleichzeitigem Abschluss aus zwei Fenstern? [Completeness, Spec §FR-001, Edge Case „Zwei Browserfenster“]
  - Nachweis: FR-001: lückenlos, eindeutig, gleichzeitiger Abschluss → „inzwischen geändert“.

## Autorisierung

- [x] CHK006 Ist in der Spec festgelegt, wer Versionen, Zusammenfassungen und Historie lesen darf (nur zuständige Vertrauensperson; Administrator ohne Zugriff wie 001)? [Gap, Spec §FR-008, §FR-011, §FR-012]
  - Nachweis: FR-022: nur zuständige Vertrauensperson, Administratoren ohne Zugriff.
- [x] CHK007 Ist festgelegt, dass Öffnen, Abschließen, Verwerfen und Zurücksetzen dieselbe Besitz- und Statusprüfung haben wie die übrigen Änderungen am Mandat (fremd → nicht vorhanden, archiviert → abgewiesen)? [Consistency, Spec §FR-002, §FR-010, §FR-017, §FR-020]
  - Nachweis: FR-022: dieselbe Besitz- und Statusprüfung.
- [x] CHK008 Ist geregelt, ob eine eingeschränkte Verarbeitung nach 004 (Mandat nur noch für Aufbewahrung) auch den Zugriff auf alte Versionen einschränkt? [Gap, Spec §FR-014]
  - Nachweis: FR-014: eingeschränkte Verarbeitung gilt auch für Versionen.

## Eingabeprüfung

- [x] CHK009 Sind für „gültig ab“ alle Grenzen samt Zeitzone, Grenztagen (heute, letzter erlaubter Tag) und Fehlercode festgelegt? [Clarity, Spec §FR-005, §FR-019]
  - Nachweis: FR-005: Europe/Berlin, Grenztage eingeschlossen, `DATE_RANGE`; FR-019.
- [x] CHK010 Ist festgelegt, wie Zurücksetzen mit unbekannten, fremden oder nicht geänderten Elementen umgeht (Feldfehler statt stiller Wirkung)? [Gap, Spec §FR-010]
  - Nachweis: FR-010: Feldfehler bei unbekanntem, fremdem, unverändertem Element.
- [x] CHK011 Ist die Teilung des Mandatsformulars eindeutig: welche Felder ohne offene Version abgewiesen werden und dass Stammdaten dabei nie mit abgewiesen werden? [Clarity, Spec §FR-003, §FR-004]
  - Nachweis: FR-003, FR-004: Stammdaten nie wegen fehlender Version abgewiesen.
- [x] CHK012 Ist festgelegt, dass Verwerfen und Abschließen eine ausdrückliche Bestätigung brauchen und mit der gelesenen Version des Mandats arbeiten? [Completeness, Spec §FR-005, §FR-017]
  - Nachweis: FR-005: ausdrückliche Bestätigung, gelesene Version.

## Protokolle und Nachvollziehbarkeit

- [x] CHK013 Ist festgelegt, welche Angaben die Einträge für Öffnen, Abschließen, Verwerfen und Zurücksetzen im Änderungsprotokoll tragen (Version, Element, Werte)? [Clarity, Spec §FR-013]
  - Nachweis: FR-013: Versionsnummer, Vorgang, beim Zurücksetzen Art und ID.
- [x] CHK014 Ist geregelt, ob Abschluss oder Verwerfen zusätzlich Sicherheitsereignisse sind oder bewusst nicht? [Gap, Spec §FR-013]
  - Nachweis: FR-013: fachliche Vorgänge, keine Sicherheitsereignisse.
- [x] CHK015 Ist festgelegt, ob das Lesen alter Versionen im Lesezugriffsprotokoll (ADR 0007) erscheint wie das Lesen eines Mandats? [Gap, Spec §FR-012]
  - Nachweis: FR-022: Lesezugriffsprotokoll wie beim Mandat (ADR 0007).
- [x] CHK016 Ist ausgeschlossen, dass Inhalte von Versionen (Namen, Beträge, Bankverbindung) in technische Logs, Fehlermeldungen oder Ereignisse gelangen? [Completeness, Plan T-V8]
  - Nachweis: FR-021, Plan T-V8, tasks T038 (MarkerValueLeakIT).

## Datenschutz (DSGVO)

- [x] CHK017 Ist die Rechtsgrundlage dafür benannt, alte Stammdaten (Anschrift, Bankverbindung) je Version weiter zu speichern, obwohl sie aktuell geändert sind (Zweck: Nachvollziehbarkeit des Versicherungsscheins)? [Gap, Spec §FR-004, DSGVO Art. 5 Abs. 1 lit. b, c]
  - Nachweis: Assumptions: Art. 6 Abs. 1 lit. b, c DSGVO; docs/data-retention.md.
- [x] CHK018 Ist geregelt, wie das Recht auf Berichtigung (Art. 16) mit unveränderlichen Versionen zusammenpasst, etwa bei einer falsch erfassten alten Bankverbindung? [Conflict, Spec §FR-006, DSGVO Art. 16]
  - Nachweis: Assumptions: Version wird nicht berichtigt; Vermerk eigenes Feature.
- [x] CHK019 Ist festgelegt, dass eine Auskunft (Art. 15) auch die in Versionen gespeicherten Daten umfasst? [Gap, DSGVO Art. 15]
  - Nachweis: FR-022: Auskunft umfasst Versionen; tasks T037.
- [x] CHK020 Ist für jede Angabe in Schnappschuss und Zusammenfassung (auch Bemerkung für den Versicherungsnehmer, Beschreibungen der Positionen) die Aufbewahrungsklasse nach 004 eindeutig? [Clarity, Spec §FR-014, data-model „Aufbewahrung“]
  - Nachweis: FR-014 (auch Einträge der Zusammenfassung), data-model „Aufbewahrung“.
- [x] CHK021 Ist festgelegt, dass Versionen bei Löschung als Fehlanlage und nach Widerspruch (001 FR-067, FR-068) sofort mitgelöscht werden, nicht erst nach X+11? [Gap, Spec §FR-014, Edge Case V1]
  - Nachweis: FR-014: sofortige Löschung bei Fehlanlage und Widerspruch.
- [x] CHK022 Ist geregelt, dass aus einer Sicherung wiederhergestellte, fällige Versionen erneut gelöscht werden wie Mandate (004)? [Gap, Spec §FR-014]
  - Nachweis: FR-014: erneute Löschung nach Wiederherstellung.
- [x] CHK023 Sind die gespeicherten Stammdaten und Zusammenfassungen als besonders schutzwürdig mit derselben Verschlüsselung wie das Mandat gefordert (Konstitution I)? [Gap, Spec §FR-004, Plan R1]
  - Nachweis: FR-021: verschlüsselt wie der Mandatsinhalt.

## Export und Weitergabe

- [x] CHK024 Ist eindeutig, welche Teile der Zusammenfassung beim Export für die Finanzbehörde weitergegeben werden (nur aufbewahrungspflichtige Felder) und welche im Vollexport? [Clarity, Spec §FR-015, Plan R9]
  - Nachweis: FR-015: Finanzbehörde nur pflichtige Einträge, Vollexport alle.
- [x] CHK025 Ist festgelegt, dass Mandate ohne abgeschlossene Version 1 nicht exportiert werden, und ist das mit 005 (vollständige Aufzeichnungen) vereinbar? [Consistency, Spec §FR-018, §FR-015]
  - Nachweis: FR-015: Finanzbehörde ohne, Vollexport mit Entwurf.

## Missbrauch und Verfügbarkeit

- [x] CHK026 Ist eine Grenze für häufiges Öffnen, Verwerfen oder Zurücksetzen festgelegt, oder gelten die bestehenden Änderungsgrenzen je Mandat ausdrücklich auch dafür? [Gap, Spec §FR-002, §FR-017]
  - Nachweis: FR-022: bestehende Änderungsgrenze je Mandat.
- [x] CHK027 Ist eine Obergrenze für die Zahl der Versionen je Mandat oder für Größe und Zahl der Einträge einer Zusammenfassung festgelegt? [Gap, Spec §FR-001, §FR-011]
  - Nachweis: Assumptions: Größe durch bestehende Obergrenzen begrenzt.
- [x] CHK028 Ist der Startschritt für Bestandsmandate (V1 anlegen) als wiederholbar und ohne doppelte Versionen gefordert, auch bei mehreren Instanzen? [Gap, Spec §Assumptions, Plan R8]
  - Nachweis: Assumptions, Plan R8: wiederholbar, eindeutige Nummer.

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- Schwerpunkte nach Risiko: CHK001–CHK004 (Unveränderlichkeit), CHK017–CHK021 (Datenschutz alter Stammdaten), CHK024–CHK025 (Export)
