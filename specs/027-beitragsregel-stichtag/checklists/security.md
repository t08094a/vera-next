# Security Checklist: Beitragsregel mit Stichtag für Reduzierungen

**Purpose**: Vor `/speckit-tasks` prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind ein rückwirkender Einzug mit archivierten Mandaten, eine neue Liste mit Namen und Versicherungssummen, die Richtigkeit der eingezogenen Beträge, der Schutz vor doppeltem Einzug und der Nachweis je Erzeugung.
**Created**: 2026-12-25
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Rollen

- [x] CHK001 Ist eindeutig festgelegt, welche Rolle die Liste der abweichenden Mandate erhält, und sind Administratoren ohne die Rolle „Lastschrift“ ausgeschlossen? [Completeness, Spec §FR-015, §SC-006]
  - Regelung: [FR-015](../spec.md#fr-015), [SC-006](../spec.md#sc-006)
- [x] CHK002 Ist festgelegt, dass die Untergrenze nach FR-013 nur die zuständige Vertrauensperson erhält und ein fremdes Mandat dieselbe Antwort ergibt wie ein nicht vorhandenes? [Clarity, Spec §FR-015, Plan T-B6]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK003 Ist geregelt, ob das Lesen der Untergrenze im Abschlussdialog als Lesezugriff auf das Mandat protokolliert wird? [Gap, Spec §FR-013, research R5]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK004 Ist bewertet, ob das Vier-Augen-Prinzip aus 009 (Administrator pflegt, Rolle „Lastschrift“ erzeugt) für den Stichtag ebenso gilt, auch wenn ein Konto beide Rollen hat? [Consistency, Spec §FR-008]
  - Regelung: [FR-008](../spec.md#fr-008)

## Datensparsamkeit und Zweckbindung (DSGVO)

- [x] CHK005 Ist abschließend aufgezählt, welche Angaben die Liste der abweichenden Mandate enthält, und ist jede davon für das Nachvollziehen des Beitrags nötig (Art. 5 Abs. 1 lit. c DSGVO)? [Completeness, Spec §FR-009, §FR-015]
  - Regelung: [FR-009](../spec.md#fr-009), [FR-015](../spec.md#fr-015)
- [x] CHK006 Ist begründet, warum Mitglieder mit Lastschrift jetzt mit Namen in der Vorschau stehen, obwohl 009 dort nur Zahl und Summe vorsah? [Assumption, Spec §FR-009, Ausgangslage]
  - Regelung: [FR-009](../spec.md#fr-009), [Assumptions](../spec.md#assumptions)
- [x] CHK007 Ist der Zweck, für den archivierte Mandate gelesen werden, so eng gefasst, dass er sich nicht auf andere Auswertungen übertragen lässt (Art. 5 Abs. 1 lit. b DSGVO)? [Clarity, Spec §FR-020, Assumptions]
  - Regelung: [FR-020](../spec.md#fr-020), [Assumptions](../spec.md#assumptions)
- [x] CHK008 Ist festgelegt, welche Angaben eines archivierten Mandats in Datei und Listen gelangen, und bleiben Kontaktdaten und Bemerkungen ausgeschlossen? [Coverage, Spec §FR-020, §FR-015]
  - Regelung: [FR-020](../spec.md#fr-020), [FR-015](../spec.md#fr-015)
- [x] CHK009 Ist eindeutig, dass weder Versicherungssumme noch beitragsrelevante Summe in die SEPA-Datei gelangen, auch nicht über den Verwendungszweck? [Clarity, Spec §FR-011]
  - Regelung: [FR-011](../spec.md#fr-011)
- [x] CHK010 Ist festgelegt, wie mit gedruckten oder als PDF gesicherten Listen umzugehen ist, die VERA nicht mehr löschen kann? [Gap, Spec §FR-009]
  - Regelung: [FR-009](../spec.md#fr-009)

## Aufbewahrung und Löschung

- [x] CHK011 Ist für jede Stufe aus 004 (archiviert, reduziert, eingeschränkt, gelöscht, widersprochen) festgelegt, ob das Mandat im rückwirkenden Einzug enthalten ist? [Completeness, Spec §FR-020]
  - Regelung: [FR-020](../spec.md#fr-020)
- [x] CHK012 Ist festgelegt, dass Listen und beitragsrelevante Summen nicht gespeichert werden, und ist abgegrenzt, welche Zahlen je Erzeugung gespeichert bleiben? [Consistency, Spec §FR-016, §FR-012]
  - Regelung: [FR-016](../spec.md#fr-016), [FR-012](../spec.md#fr-012)
- [x] CHK013 Ist geregelt, wie lange die neuen Angaben je Erzeugung aufbewahrt werden, oder gilt ausdrücklich die Frist der bestehenden Einträge? [Gap, Spec §FR-012, data-model.md]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK014 Ist festgelegt, wie sich ein rückwirkender Einzug während einer Wiederherstellung aus einer Sicherung (004) verhält, damit keine schon gelöschten Mandate eingezogen werden? [Gap, Recovery Flow, Spec §FR-020]
  - Regelung: [FR-022](../spec.md#fr-022)
- [x] CHK015 Sind Verzeichnis der Verarbeitungstätigkeiten und Aufbewahrungsübersicht mit der Nutzung archivierter Mandate als Anpassung genannt? [Dependency, Spec §FR-017]
  - Regelung: [FR-017](../spec.md#fr-017)

## Richtigkeit des Beitrags

- [x] CHK016 Ist für jeden Grenztag (Stichtag, Tag danach, 28.02., 29.02., Bezugstag vor dem Stichtag) eindeutig, welcher Stand zählt? [Clarity, Spec §FR-002 bis §FR-004, Edge Cases]
  - Regelung: [FR-002](../spec.md#fr-002), [FR-003](../spec.md#fr-003), [FR-004](../spec.md#fr-004), [Edge Cases](../spec.md#edge-cases)
- [x] CHK017 Ist festgelegt, dass die Summe für den Beitrag aus einer gegen Veränderung geschützten Quelle stammt? [Gap, Plan T-B1, research R3]
  - Regelung: [FR-004](../spec.md#fr-004)
- [x] CHK018 Ist festgelegt, was geschieht, wenn sich ein einzelnes Mandat nicht lesen lässt: Abbruch ohne Datei oder unvollständiger Einzug? [Gap, Exception Flow, research R8]
  - Regelung: [FR-022](../spec.md#fr-022)
- [x] CHK019 Ist geregelt, ob Vorschau und Datei übereinstimmen müssen, wenn sich zwischen beiden Mandate, Bankverbindungen oder Einstellungen ändern? [Ambiguity, Spec §FR-001, Edge Cases]
  - Regelung: [FR-021](../spec.md#fr-021), [Edge Cases](../spec.md#edge-cases)
- [x] CHK020 Ist die Regel „aktuelle Bankverbindung und Einzugsermächtigung“ für zurückliegende Bezugstage begründet, auch für eine inzwischen widerrufene Einzugsermächtigung? [Coverage, Spec §FR-020, Edge Cases]
  - Regelung: [FR-020](../spec.md#fr-020), [Edge Cases](../spec.md#edge-cases)
- [x] CHK021 Lässt sich „dieselben Mandate und Beträge wie am 31.12.“ objektiv prüfen, weil die Ausnahme „nichts nacherfasst“ abgegrenzt ist? [Measurability, Spec §SC-007, §FR-001]
  - Regelung: [SC-007](../spec.md#sc-007), [FR-001](../spec.md#fr-001)

## Missbrauch und Fehlbedienung

- [x] CHK022 Ist festgelegt, dass die Warnung vor einem doppelten Einzug am Wirtschaftsjahr hängt und nicht durch einen anderen Bezugstag umgangen werden kann? [Coverage, Spec §FR-019, Plan T-B3]
  - Regelung: [FR-019](../spec.md#fr-019)
- [x] CHK023 Ist bewertet, dass ein früher gewählter Bezugstag im laufenden Jahr Beträge verändert, und ist dieses Restrisiko mit Gegenmaßnahme angenommen? [Assumption, Spec §FR-018, §FR-012, Plan Restrisiko]
  - Regelung: [FR-018](../spec.md#fr-018), [FR-012](../spec.md#fr-012), [Assumptions](../spec.md#assumptions)
- [x] CHK024 Sind die Grenzen des Bezugstags samt Zeitzone vollständig festgelegt und ist die Abweisung auf dem Server verlangt? [Completeness, Spec §FR-018]
  - Regelung: [FR-018](../spec.md#fr-018)
- [x] CHK025 Ist „deutlich zeigen“ beim Wirtschaftsjahr so bestimmt, dass sich prüfen lässt, ob eine Verwechslung im Januar ausgeschlossen ist? [Ambiguity, Spec §FR-019, Edge Cases]
  - Regelung: [FR-019](../spec.md#fr-019), [Edge Cases](../spec.md#edge-cases)
- [x] CHK026 Ist festgelegt, ob eine Änderung des Stichtags für ein Wirtschaftsjahr, für das schon eine Datei erzeugt wurde, zulässig ist und erkennbar wird? [Gap, Spec §FR-007, §FR-008]
  - Regelung: [FR-023](../spec.md#fr-023), [FR-012](../spec.md#fr-012)

## Nachweis und Protokoll

- [x] CHK027 Ist abschließend festgelegt, welche Angaben Eintrag und Sicherheitsereignis zusätzlich enthalten, und welche nie? [Completeness, Spec §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK028 Ist festgelegt, ob auch die Vorschau mit Bezugstag und Zahl der archivierten Mandate protokolliert wird, da sie Namen zeigt, ohne dass eine Datei entsteht? [Gap, Spec §FR-012, §FR-009, research R7]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK029 Ist festgelegt, ob abgewiesene Bezugstage und ein fehlender Stichtag als abgewiesener Versuch protokolliert werden wie die übrigen Fälle aus 009 FR-021? [Consistency, Gap, Spec §FR-018, §FR-007]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK030 Sind alle Orte genannt, an denen Namen, Mandatsnummern und Summen nicht stehen dürfen, und deckt die Regel auch den Hinweis im Abschlussdialog ab? [Coverage, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-25 im Auftrag von Jochen: Für CHK002 bis CHK004, CHK006 bis CHK008, CHK010, CHK013,
  CHK014, CHK017 bis CHK021, CHK025, CHK026, CHK028 und CHK029 wurde die Spec ergänzt (siehe
  Clarifications); die übrigen abgehakten Punkte waren schon abgedeckt.
- CHK023: Jochen hat das Restrisiko am 2026-12-25 angenommen; es kommt mit der Umsetzung als R-24 in
  `docs/risk-acceptance.md`.
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
