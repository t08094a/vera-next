# Security Checklist: Ansprechendes, einheitliches Erscheinungsbild

**Purpose**: Vor der Umsetzung prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind die Sperre der Seite hinter Dialogen und Formularen, endgültige Aktionen, die Sicherheitsvorgaben im Browser, protokollierte Lesezugriffe und Mandatsdaten in Ausdrucken und Bildschirmfotos.
**Created**: 2026-12-26
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/ui.md](../contracts/ui.md) · [quickstart.md](../quickstart.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-implement`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Sperre der Seite hinter Dialogen und Formularen

- [x] CHK001 Ist für jeden Dialog und jedes Formular eindeutig festgelegt, ob es als sperrendes Fenster oder neben dem Mandat erscheint? [Completeness, Spec §FR-011, §FR-020]
  - Regelung: [FR-011](../spec.md#fr-011), [FR-020](../spec.md#fr-020), [FR-019](../spec.md#fr-019)
- [x] CHK002 Ist festgelegt, wie man sich bei offenem Formular oder offener Rückfrage abmeldet, obwohl FR-020 auch die Bedienelemente der Kopfzeile sperrt und 001 FR-004 das Abmelden verlangt? [Conflict, Gap, Spec §FR-020]
  - Regelung: [FR-020](../spec.md#fr-020), [Zustand der Sperre](../data-model.md#zustand-der-sperre); dazu FR-004 in [Spec 001](../../001-mandatsverwaltung/spec.md)
- [x] CHK003 Nimmt die Spec die Warnung vor dem Sitzungsende auch von der Sperre durch die Formulare neben dem Mandat aus, nicht nur von der durch Dialoge? [Consistency, Spec §FR-011, §FR-020]
  - Regelung: [FR-011](../spec.md#fr-011), [FR-020](../spec.md#fr-020), [025 FR-013](../../025-entwuerfe-sitzungsende/spec.md#fr-013)
- [x] CHK004 Verlangt die Spec selbst, was gesperrt ist, wenn eine Rückfrage über einem offenen Formular erscheint, und was nach ihrem Schließen gilt? [Gap, Data Model, Zustand der Sperre]
  - Regelung: [FR-020](../spec.md#fr-020), [Zustand der Sperre](../data-model.md#zustand-der-sperre)
- [x] CHK005 Ist festgelegt, dass die Sperre auch bei unerwartetem Ende aufgehoben wird, z. B. nach einem Fehler oder wenn das Mandat nicht mehr besteht? [Gap, Recovery Flow]
  - Regelung: [FR-024](../spec.md#fr-024), [Edge Cases](../spec.md#edge-cases)
- [x] CHK006 Hält die Spec fest, dass die Sperre nur Bedienfehler verhindert und die Prüfungen am Server allein maßgeblich bleiben? [Gap, Plan T-G5]
  - Regelung: [FR-024](../spec.md#fr-024), [T-G5](../plan.md#threat-model)
- [x] CHK007 Ist geregelt, was gilt, wenn das neben dem Formular lesbare Mandat inzwischen in einer anderen Sitzung geändert wurde? [Edge Case, Gap]
  - Regelung: [FR-024](../spec.md#fr-024), [Edge Cases](../spec.md#edge-cases)
- [x] CHK008 Ist die „sinnvolle Stelle“, an die der Fokus zurückkehrt, so bestimmt, dass sie nie eine endgültige Aktion ist? [Clarity, Spec §FR-011, Research R7]
  - Regelung: [FR-011](../spec.md#fr-011), [Research R7](../research.md#r7--fokus-nach-dem-schließen)

## Endgültige Aktionen

- [x] CHK009 Ist abschließend aufgezählt, welche Aktionen als endgültig gelten? [Completeness, Ambiguity, Spec §FR-012]
  - Regelung: [FR-012](../spec.md#fr-012), [Schaltflächen und Links](../contracts/ui.md#schaltflächen-und-links)
- [x] CHK010 Sind „deutlich unterscheiden“ und „Abstand zu ‚Abbrechen‘“ messbar festgelegt, auch für Kontrastmodus und schmale Bildschirme? [Measurability, Spec §FR-012, §FR-016]
  - Regelung: [FR-012](../spec.md#fr-012), [FR-016](../spec.md#fr-016), [Schaltflächen und Links](../contracts/ui.md#schaltflächen-und-links)
- [x] CHK011 Ist „wie bisher“ für ersten Fokus, Eingabe- und Escape-Taste je Dialog nachlesbar, und passt es zu 001 FR-072? [Clarity, Consistency, Spec §FR-011]
  - Regelung: [FR-011](../spec.md#fr-011), [Tabelle der Dialoge](../contracts/ui.md#rückfragen-und-kurze-dialoge-fr-011-fr-012), FR-072 in [Spec 001](../../001-mandatsverwaltung/spec.md)
- [x] CHK012 Ist verlangt, dass Mandatsnummer, Versicherungsnehmer und Folgen auch bei 320 Bildpunkten und 200 % Schrift vor der Bestätigung lesbar sind? [Coverage, Spec §FR-011, §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015), [FR-011](../spec.md#fr-011), FR-072 in [Spec 001](../../001-mandatsverwaltung/spec.md)

## Sicherheitsvorgaben im Browser und Lieferkette

- [x] CHK013 Ist eindeutig, welche „Sicherheitsvorgaben für Inhalte“ unverändert bleiben müssen? [Clarity, Spec §FR-018]
  - Regelung: [FR-018](../spec.md#fr-018), [SC-006](../spec.md#sc-006)
- [x] CHK014 Gilt SC-006 auch ausdrücklich für Dialoge, Formulare neben dem Mandat, Meldungen und die Druckansicht, nicht nur für „alle Seiten“? [Coverage, Spec §SC-006]
  - Regelung: [SC-006](../spec.md#sc-006), [FR-018](../spec.md#fr-018)
- [x] CHK015 Lässt sich „keine Mandatsdaten in Adressen oder Namen von Gestaltungsmerkmalen“ objektiv prüfen? [Measurability, Spec §FR-018]
  - Regelung: [FR-018](../spec.md#fr-018)
- [x] CHK016 Ist festgelegt, was Benutzer mit einem Browser unterhalb der Untergrenze erleben, wenn Gestaltung oder Sperre dort nur teilweise wirken? [Gap, Assumption, Plan]
  - Regelung: [FR-026](../spec.md#fr-026), [Research R1](../research.md#r1--tailwind-css-v4-zur-bauzeit), [Research R5](../research.md#r5--rückfragen-und-kurze-dialoge)
- [x] CHK017 Ist für „Die Gestaltung lädt nicht“ geklärt, ob die Sperre aus FR-011 und FR-020 dann weiter gelten muss? [Consistency, Exception Flow, Spec §Edge Cases]
  - Regelung: [Edge Cases](../spec.md#edge-cases), [FR-011](../spec.md#fr-011), [FR-020](../spec.md#fr-020)
- [x] CHK018 Sind für die neuen Pakete Begründung, Lizenz, feste Version, Mindestalter und Schwachstellenprüfung vollständig dokumentiert? [Completeness, Dependency, Plan T-G3]
  - Regelung: [Assumptions](../spec.md#assumptions), [T-G3](../plan.md#threat-model), [Research R1](../research.md#r1--tailwind-css-v4-zur-bauzeit), [Research R9](../research.md#r9--prüfungen)

## Protokollierte Lesezugriffe

- [x] CHK019 Ist festgelegt, dass nur bewusstes Auslösen eines Links das Mandat abruft, also weder Darüberfahren noch Tastaturfokus noch Vorabladen? [Clarity, Gap, Spec §FR-022]
  - Regelung: [FR-022](../spec.md#fr-022), FR-045 in [Spec 001](../../001-mandatsverwaltung/spec.md)
- [x] CHK020 Ist „Scrollen DARF kein Mandat öffnen“ messbar, auch wenn die Bewegung auf einem Link beginnt? [Measurability, Spec §FR-022, User Story 4]
  - Regelung: [FR-022](../spec.md#fr-022), [User Story 4](../spec.md#user-story-4---mit-jedem-gerät-und-mit-hilfsmitteln-arbeiten-priority-p1)

## Mandatsdaten auf Bildschirm, Papier und Fotos (DSGVO)

- [x] CHK021 Ist verlangt, dass nach dem Sitzungsende auch in offenen Dialogen, Formularen und dem Mandat daneben keine Mandatsdaten sichtbar bleiben? [Coverage, Gap]
  - Regelung: [FR-025](../spec.md#fr-025), FR-004 und FR-032 in [Spec 001](../../001-mandatsverwaltung/spec.md), [025 FR-013](../../025-entwuerfe-sitzungsende/spec.md#fr-013)
- [x] CHK022 Ist festgelegt, was ein Ausdruck bei offenem Dialog, offenem Formular oder sichtbarer Sitzungswarnung enthält? [Edge Case, Spec §FR-017]
  - Regelung: [FR-017](../spec.md#fr-017), [SC-005](../spec.md#sc-005)
- [x] CHK023 Verlangt die Spec, dass Bildschirmfotos, Vergleichsausdrucke und die Freigabe der Schritte nur erfundene Daten zeigen, obwohl SC-007 von „echten Seiten“ spricht? [Ambiguity, Gap, Spec §SC-007, Plan T-G8]
  - Regelung: [FR-005](../spec.md#fr-005), [SC-007](../spec.md#sc-007), [T-G8](../plan.md#threat-model)
- [x] CHK024 Ist festgelegt, dass Dokumentation, Beispiele und Testdaten im öffentlichen Repository weder Logo noch Namen einer echten Organisation enthalten? [Gap, Spec §FR-005]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK025 Ist die Annahme, dass sich gespeicherte Daten und Datenschutzdokumente nicht ändern, begründet und mit FR-018 vereinbar? [Assumption, Consistency, Spec §Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions), [FR-018](../spec.md#fr-018)

## Einführung in Schritten

- [x] CHK026 Ist festgelegt, dass Schutz vor versehentlichen endgültigen Aktionen auch auf Seiten erhalten bleibt, die nach Schritt 1 oder 2 noch nicht umgestellt sind? [Coverage, Spec §FR-019]
  - Regelung: [FR-019](../spec.md#fr-019), [FR-012](../spec.md#fr-012), FR-072 in [Spec 001](../../001-mandatsverwaltung/spec.md)
- [x] CHK027 Ist eindeutig, wann ein vorhandener Abnahmetest angepasst werden darf, damit kein Test zu Rechten oder Bestätigungen abgeschwächt wird? [Clarity, Spec §SC-004, Plan]
  - Regelung: [SC-004](../spec.md#sc-004), [FR-004](../spec.md#fr-004), [Risiken im Plan](../plan.md#umsetzungsreihenfolge-und-risiken)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-26 im Auftrag von Jochen. Durch die Spec schon abgedeckt waren CHK001, CHK018 und CHK020. Für die übrigen 24 Punkte wurden Spec und Entwurf ergänzt oder genauer gefasst (siehe Clarifications); neu sind FR-024, FR-025 und FR-026.
- Die Fragen zitieren teilweise den Stand vor der Ergänzung.
- Zu CHK016 offen: ob eine Vertrauensperson ein Gerät mit einem Browser unterhalb der Untergrenze nutzt. Das ändert die Regel nicht, wohl aber, ob vor der Einführung ein Gerät zu ersetzen ist.
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
