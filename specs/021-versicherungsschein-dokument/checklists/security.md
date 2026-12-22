# Security Checklist: Versicherungsschein als DIN-A4-Dokument

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Zugriff auf Dokumente, gespeicherte PDFs, Briefkopf in den Einstellungen, neue Abhängigkeit, Aufbewahrung
**Created**: 2026-12-22
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Autorisierung

- [x] CHK001 Ist festgelegt, wer das Dokument einer Version abrufen darf (nur zuständige Vertrauensperson; Administrator, Geschäftsstelle, Exporteur nicht) und dass fremde Mandate und unbekannte Versionen wie „nicht vorhanden“ beantwortet werden? [Completeness, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK002 Ist festgelegt, ob das Dokument eines archivierten oder eingeschränkten Mandats (004) abrufbar bleibt und ab wann nicht mehr? [Clarity, Spec §FR-014, Edge Cases]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK003 Ist der Abruf eines Dokuments als Lesezugriff protokolliert und mit derselben Lesegrenze versehen wie das Lesen eines Mandats? [Consistency, Spec §FR-014, Plan T-D5]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK004 Ist festgelegt, dass nur Administratoren den Briefkopf und die festen Texte ändern, mit erneuter Anmeldung, Version, Verlauf und Sicherheitsereignis wie in 006? [Completeness, Spec §FR-011]
  - Regelung: [FR-011](../spec.md#fr-011)

## Gespeichertes PDF und Integrität

- [x] CHK005 Ist gefordert, dass das gespeicherte PDF verschlüsselt, an Mandat und Versionsnummer gebunden und für die Anwendung unveränderlich ist (Datenbankrolle ohne Ändern)? [Completeness, Spec §FR-015, Plan T-D6]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK006 Ist festgelegt, wie VERA erkennt, dass ein gespeichertes PDF beschädigt oder vertauscht ist, und was dann geschieht (Fehler statt Auslieferung)? [Gap, Spec §FR-015, Research R3]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK007 Ist festgelegt, was beim Abschluss geschieht, wenn die Erzeugung des PDFs scheitert (Abschluss abgelehnt oder Version ohne Dokument)? [Gap, Exception Flow, Spec §FR-002]
  - Regelung: [FR-002](../spec.md#fr-002)
- [x] CHK008 Ist festgelegt, dass die Schlüsselpflege gespeicherte PDFs mit dem neuen Datenschlüssel verschlüsselt? [Gap, Research R4]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK009 Ist festgelegt, dass das PDF keine aktiven Inhalte enthält (JavaScript, Formularaktionen, eingebettete Dateien, externe Links)? [Gap, Plan T-D4]
  - Regelung: [FR-019](../spec.md#fr-019)
- [x] CHK010 Sind für die Auslieferung Dateiname (ohne Namen des Mitglieds), Inhaltstyp und Verbot des Zwischenspeicherns festgelegt? [Clarity, Plan T-D3, Research R8]
  - Regelung: [FR-019](../spec.md#fr-019)

## Inhalt des Dokuments (Datenminimierung)

- [x] CHK011 Ist abschließend festgelegt, welche Angaben des Mandats im Dokument stehen, und ausgeschlossen, dass interne Bemerkungen oder Fotos hineingelangen? [Completeness, Spec §FR-003, §FR-005, SC-005]
  - Regelung: [FR-005](../spec.md#fr-005), [FR-003](../spec.md#fr-003)
- [x] CHK012 Ist festgelegt, welche Angaben der Vertrauensperson erscheinen (bis #74 die Benutzerkennung) und ob das als personenbezogene Angabe der Vertrauensperson in Aufbewahrung und Auskunft berücksichtigt ist? [Clarity, Spec §FR-009]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK013 Ist festgelegt, wie mit Zeichen umgegangen wird, die die Schrift nicht darstellen kann, sodass keine Angabe verfälscht wirkt? [Clarity, Research R2]
  - Regelung: [FR-008](../spec.md#fr-008)

## Briefkopf und Eingaben

- [x] CHK014 Sind für alle Felder des Briefkopfs und der festen Texte Längen, erlaubte Zeichen und Pflicht/optional festgelegt, mit Feldfehlern statt stiller Korrektur? [Completeness, Spec §FR-011, data-model Letterhead]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK015 Ist die IBAN des Vereins im Briefkopf mit derselben Prüfung wie Mandats-IBANs (007) gefordert? [Consistency, data-model Letterhead]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK016 Ist die Grenze „Schlepper über …“ mit Wertebereich und Format festgelegt und ihre Änderung im Verlauf protokolliert? [Clarity, Spec §FR-017]
  - Regelung: [FR-017](../spec.md#fr-017)
- [x] CHK017 Ist festgelegt, dass Änderungen am Briefkopf nur für danach abgeschlossene Versionen gelten und bestehende Dokumente unverändert bleiben? [Consistency, Spec §FR-002, US4]
  - Regelung: [FR-002](../spec.md#fr-002), [User Story 4](../spec.md#user-story-4---briefkopf-des-vereins-pflegen-priority-p2)

## Aufbewahrung und Löschung (DSGVO)

- [x] CHK018 Ist die Abweichung von 004 (PDF mit Angaben ohne Aufbewahrungspflicht bleibt bis X+11) mit Rechtsgrundlage und der Bedingung „Bestätigung durch den Verantwortlichen vor Produktivbetrieb“ eindeutig dokumentiert? [Clarity, Spec §FR-015, Plan T-D8]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK019 Ist festgelegt, was geschieht, wenn der Verantwortliche die Aufbewahrung bis X+11 nicht bestätigt (Löschung des PDFs ab X+4)? [Gap, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK020 Ist festgelegt, dass gespeicherte PDFs bei Fehlanlage, Widerspruch und nach X+11 mit dem Mandat gelöscht werden und nach Wiederherstellung aus einer Sicherung erneut? [Completeness, Spec §FR-015, 020 FR-014]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK021 Ist festgelegt, dass eine Auskunft nach Art. 15 DSGVO die gespeicherten PDFs umfasst? [Gap]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK022 Ist festgelegt, wie mit Versionen verfahren wird, die vor diesem Feature abgeschlossen wurden (einmalige Erzeugung im aktuellen Layout), und ob das in den Release-Hinweisen steht? [Clarity, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)

## Abhängigkeiten und Betrieb

- [x] CHK023 Sind Lizenz, Herkunft und Prüfung der neuen Abhängigkeit (OpenPDF, nur Kernmodul, Prüfsummen, Schwachstellenscan) als Anforderung festgehalten? [Completeness, Research R1, Plan T-D7]
  - Regelung: [Assumptions](../spec.md#assumptions)
- [x] CHK024 Ist eine Obergrenze für Größe und Erzeugungszeit des PDFs festgelegt, die den Abschluss nicht blockiert? [Clarity, Spec §SC-001]
  - Regelung: [FR-002](../spec.md#fr-002), [SC-001](../spec.md#sc-001)
- [x] CHK025 Ist ausgeschlossen, dass Inhalte des PDFs oder des Briefkopfs in technische Logs, Fehlermeldungen oder Sicherheitsereignisse gelangen? [Gap, 020 FR-021]
  - Regelung: [FR-019](../spec.md#fr-019)

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- Schwerpunkte nach Risiko: CHK005–CHK007 (gespeichertes PDF), CHK018–CHK019 (Aufbewahrung), CHK023 (Abhängigkeit)
