# Security Checklist: Logo der Organisation für Programmoberfläche und Versicherungsschein

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Datei-Upload (PNG, SVG), öffentliche Auslieferung des Programm-Logos, Logo im Versicherungsschein, Einstellungen, neue Abhängigkeit
**Created**: 2026-12-22
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Autorisierung

- [x] CHK001 Ist festgelegt, dass nur Administratoren Logos prüfen, speichern, ersetzen und entfernen dürfen, und dass Zugriffe anderer Rollen verweigert und protokolliert werden? [Completeness, Spec §FR-001]
  - Regelung: [FR-001](../spec.md#fr-001)
- [x] CHK002 Ist festgelegt, wer das gespeicherte Logo für den Versicherungsschein abrufen darf (nur Administratoren oder alle Angemeldeten)? [Gap, Plan R7]
  - Regelung: [FR-001](../spec.md#fr-001), [FR-007](../spec.md#fr-007)
- [x] CHK003 Ist ausdrücklich festgelegt, welche Angaben ohne Anmeldung abrufbar sind (nur das Programm-Logo, nicht Zeitpunkt, Urheber oder das Logo des Versicherungsscheins)? [Clarity, Spec §FR-007, US2]
  - Regelung: [FR-007](../spec.md#fr-007)
- [x] CHK004 Ist für alle schreibenden Aktionen einheitlich festgelegt, dass erneute Anmeldung und Schutz vor gleichzeitiger Änderung gelten, auch für das Entfernen und für die Höchstgröße? [Consistency, Spec §FR-001, §FR-008]
  - Regelung: [FR-001](../spec.md#fr-001), [FR-008](../spec.md#fr-008)

## Datei-Upload: Größe, Typ, Abmessungen

- [x] CHK005 Ist festgelegt, dass die Größe geprüft wird, bevor die Datei verarbeitet wird, und welche technische Obergrenze unabhängig von der Einstellung gilt? [Clarity, Spec §FR-002, §FR-008, Plan R8]
  - Regelung: [FR-002](../spec.md#fr-002), [FR-008](../spec.md#fr-008)
- [x] CHK006 Ist festgelegt, dass der Typ allein am Inhalt erkannt wird und Endung sowie angegebener Typ nicht genügen? [Completeness, Spec §FR-002]
  - Regelung: [FR-002](../spec.md#fr-002)
- [x] CHK007 Sind die Grenzen der Abmessungen (16 bis 5.000 je Seite) für PNG und SVG eindeutig definiert, einschließlich der Regel für SVG ohne Breite und Höhe? [Clarity, Spec §FR-006, Edge Cases]
  - Regelung: [FR-006](../spec.md#fr-006)
- [x] CHK008 Ist festgelegt, dass ein PNG ohne eingebettete Zusatzdaten (Textblöcke, Metadaten wie Autor oder Software) gespeichert wird? [Gap, Plan R3]
  - Regelung: [FR-002](../spec.md#fr-002)
- [x] CHK009 Ist eine Nutzungsgrenze für Prüfungen und Uploads je Konto festgelegt, damit wiederholte große Uploads den Server nicht belasten? [Gap, Plan T-L8]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK010 Ist festgelegt, dass auch die ausgewählte Datei im Probedokument dieselben Prüfungen durchläuft wie beim Prüfen und Speichern? [Gap, Spec §FR-004, Plan R5]
  - Regelung: [FR-001](../spec.md#fr-001), [FR-004](../spec.md#fr-004)

## SVG-Inhalte

- [x] CHK011 Ist die Liste der abgelehnten SVG-Inhalte vollständig (Skripte, Ereignis-Attribute, eingebettetes HTML, Animationen, externe Verweise, Dokumenttyp und Entitäten, Text)? [Completeness, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK012 Stimmt die Positivliste der Spec mit der des Plans überein (Plan erlaubt zusätzlich `use`, `symbol`, `style`, `image`, `title`, `desc`, `metadata` und Editor-Daten von Inkscape)? [Conflict, Spec §FR-003, Plan R2]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK013 Ist festgelegt, wie Stilangaben im SVG behandelt werden (Attribut `style` und Element `style` mit `url()` oder `@import`)? [Clarity, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK014 Ist festgelegt, dass ein im SVG eingebettetes PNG denselben Prüfungen unterliegt wie ein PNG-Logo (Typ, Abmessungen)? [Clarity, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003), [FR-006](../spec.md#fr-006)
- [x] CHK015 Ist festgelegt, dass die Prüfung vor jedem Einlesen durch die Zeichenbibliothek stattfindet und diese keine externen Inhalte laden darf? [Gap, Plan T-L2, T-L3]
  - Regelung: [FR-003](../spec.md#fr-003)

## Anzeige und Auslieferung

- [x] CHK016 Ist gefordert, dass ein SVG in der Oberfläche nie als Markup oder Skript ausgeführt wird, auch wenn die Prüfung versagt (zweite Schutzschicht)? [Completeness, Spec §FR-007]
  - Regelung: [FR-007](../spec.md#fr-007)
- [x] CHK017 Sind für die Auslieferung Inhaltstyp, Verbot des Typ-Ratens, Darstellung als Bild statt Download und Sicherheitsrichtlinie gegen Skripte beim direkten Öffnen festgelegt? [Clarity, Spec §FR-011, Plan R7]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK018 Ist festgelegt, wie Zwischenspeicher sich verhalten, damit ein geändertes oder entferntes Logo spätestens beim nächsten Laden nicht mehr erscheint? [Measurability, Spec §FR-007, SC-004]
  - Regelung: [FR-007](../spec.md#fr-007)
- [x] CHK019 Ist die Vorschau der ausgewählten, noch nicht gespeicherten Datei im Browser so beschrieben, dass sie erst nach erfolgreicher Prüfung und nur als Bild erscheint? [Gap, Spec US1, Plan R5]
  - Regelung: [FR-001](../spec.md#fr-001)

## Versicherungsschein

- [x] CHK020 Ist festgelegt, dass das Logo im PDF keine aktiven Inhalte und keine eingebettete Datei erzeugt? [Completeness, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK021 Ist festgelegt, was beim Abschluss geschieht, wenn das gespeicherte Logo nicht gezeichnet werden kann (Abschluss abgelehnt wie bei 021 oder Dokument ohne Logo)? [Exception Flow, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK022 Ist gefordert, dass Hochladen, Ersetzen und Entfernen gespeicherte Dokumente nicht verändern? [Completeness, Spec §FR-010, SC-003]
  - Regelung: [FR-010](../spec.md#fr-010)

## Nachvollziehbarkeit und Protokolle

- [x] CHK023 Ist festgelegt, welche Angaben Verlauf und Sicherheitsereignis zu einer Logoänderung enthalten (Typ, Größe, Prüfsumme, Benutzerkennung, Zeitpunkt; nie das Bild)? [Clarity, Spec §FR-001]
  - Regelung: [FR-001](../spec.md#fr-001)
- [x] CHK024 Ist festgelegt, dass eine Änderung der Höchstgröße ein Sicherheitsereignis erzeugt und die erneute Anmeldung verlangt? [Gap, Spec §FR-008]
  - Regelung: [FR-008](../spec.md#fr-008)
- [x] CHK025 Ist festgelegt, dass weder Inhalt noch Dateiname in technischen Logs, Fehlermeldungen oder Sicherheitsereignissen erscheinen, auch bei Ablehnungen? [Completeness, Spec §FR-011, US3]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK026 Sind die Fehlermeldungen so festgelegt, dass sie den Grund nennen, aber keine technischen Interna (Parserfehler, Stellen im Dokument)? [Clarity, Spec §FR-002, US3]
  - Regelung: [FR-002](../spec.md#fr-002)

## Datenschutz (DSGVO)

- [x] CHK027 Ist die Annahme begründet, dass Logos keine personenbezogenen Daten sind, und festgelegt, was gilt, wenn ein Logo doch eine Person zeigt? [Assumption, Spec Assumptions]
  - Regelung: [Annahmen](../spec.md#assumptions)
- [x] CHK028 Ist die Aufbewahrung der Verlaufseinträge mit Benutzerkennung des Administrators festgelegt (wie 006, 731 Tage)? [Consistency, Spec §FR-001]
  - Regelung: [FR-001](../spec.md#fr-001)
- [x] CHK029 Ist festgelegt, dass frühere Logos nicht aufbewahrt werden und ein entferntes Logo vollständig gelöscht ist? [Clarity, Spec §FR-001, Assumptions]
  - Regelung: [FR-001](../spec.md#fr-001)

## Abhängigkeiten und Betrieb

- [x] CHK030 Ist die neue Zeichenbibliothek mit ihren Schutzmaßnahmen (Prüfsummen, Schwachstellenprüfung, keine Netzfunktionen) im Plan begründet? [Dependency, Plan R1, T-L10]
  - Regelung: [research R1](../research.md#r1-svg-im-pdf-mit-jsvg), [plan T-L10](../plan.md#threat-model)
- [x] CHK031 Ist festgelegt, dass Logos mit den Organisationsdaten gesichert und wiederhergestellt werden und welche Prüfung nach einer Wiederherstellung gilt? [Coverage, Spec Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases)
- [x] CHK032 Ist die feste Abmessungsgrenze in der Betriebsdokumentation als Anforderung genannt? [Traceability, Spec §FR-006]
  - Regelung: [FR-006](../spec.md#fr-006)

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- „Regelung: –“ heißt: Die Spec enthält noch keine Regel dafür; der Link folgt, sobald sie ergänzt ist.
