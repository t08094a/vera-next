# Security Checklist: Mandatsliste filtern und sortieren

**Purpose**: Vor `/speckit-tasks` prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind ein Filter mit Namen von Mitgliedern, neue Angaben in der Liste, die Trennung der Konten, Spuren auf Gerät und in Protokollen, Grenzen gegen Missbrauch und die getrennten Namensfelder.
**Created**: 2026-12-25
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor der Umsetzung).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Trennung der Konten

- [x] CHK001 Ist eindeutig festgelegt, wer Liste und Filter abrufen darf, und dass der Server das bei jedem Abruf unabhängig von der Oberfläche prüft? [Completeness, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK002 Ist festgelegt, dass Einträge, Anzahlen und der Hinweis auf nicht lesbare Mandate keinen Rückschluss auf fremde, eingeschränkte oder gelöschte Mandate zulassen? [Coverage, Plan T-L1, Spec §FR-015, §FR-014, §SC-005]
  - Regelung: [FR-015](../spec.md#fr-015), [FR-014](../spec.md#fr-014), [SC-005](../spec.md#sc-005)
- [x] CHK003 Ist für jede Statusstufe eindeutig, welche Mandate dazugehören, auch bei Kündigung, Ausschluss, Einschränkung und Löschung? [Clarity, Spec §FR-005]
  - Regelung: [FR-005](../spec.md#fr-005)
- [x] CHK004 Ist festgelegt, dass ein zweites Konto im selben Browserfenster weder Begriff noch Liste des ersten sieht, auch bei später Antwort? [Edge Case, Spec §FR-013, §FR-017]
  - Regelung: [FR-013](../spec.md#fr-013), [FR-017](../spec.md#fr-017)

## Datensparsamkeit (DSGVO)

- [x] CHK005 Ist abschließend aufgezählt, welche Angaben der Filter berücksichtigt, und sind Bankverbindung, Kontaktdaten und Bemerkungen ausgenommen? [Completeness, Spec §FR-001, §SC-003]
  - Regelung: [FR-001](../spec.md#fr-001), [SC-003](../spec.md#sc-003)
- [x] CHK006 Ist abschließend festgelegt, welche Angaben die Liste zeigt, und gilt der Ausschluss der übrigen auch für die Übertragung und nicht nur für die Anzeige? [Clarity, Spec §FR-009]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK007 Ist der Zweck der neuen Spalten Gesamtsumme und letzte Änderung genannt (Art. 5 Abs. 1 lit. b und c DSGVO)? [Completeness, Spec §FR-010, §Assumptions]
  - Regelung: [FR-010](../spec.md#fr-010), [Assumptions](../spec.md#assumptions)
- [x] CHK008 Ist festgelegt, dass Filter und Sortierung keine zusätzlichen Mandatsdaten speichern? [Completeness, Spec §FR-019]
  - Regelung: [FR-019](../spec.md#fr-019)
- [x] CHK009 Ist festgelegt, ob die Liste gedruckt oder exportiert werden darf? [Gap, Spec §Nicht Teil dieses Features]
  - Regelung: [Nicht Teil dieses Features](../spec.md#nicht-teil-dieses-features)

## Keine Spuren auf Gerät, in Adressen und Protokollen

- [x] CHK010 Sind alle Orte aufgezählt, an denen Begriff und Mandatsdaten nicht stehen dürfen, einschließlich der Vorschläge des Eingabefelds? [Completeness, Spec §FR-017]
  - Regelung: [FR-017](../spec.md#fr-017)
- [x] CHK011 Ist das Ende der gemerkten Auswahl für jeden Fall eindeutig: Bereichswechsel, Neuladen, Abmelden, Sitzungsende, zweites Fenster? [Clarity, Spec §FR-013, §FR-017, §Edge Cases]
  - Regelung: [FR-013](../spec.md#fr-013), [FR-017](../spec.md#fr-017), [Edge Cases](../spec.md#edge-cases)
- [x] CHK012 Lässt sich „0 Vorkommen“ des Begriffs objektiv prüfen, weil Orte und Verfahren (Markerwerte) genannt sind? [Measurability, Spec §SC-006]
  - Regelung: [SC-006](../spec.md#sc-006)

## Protokoll der Lesezugriffe

- [x] CHK013 Ist eindeutig, dass nur ausgegebene Mandate protokolliert werden und nicht alle geprüften? [Clarity, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK014 Ist festgelegt, was bei einem Abruf ohne passendes Mandat und bei Zwischenständen beim Tippen protokolliert wird? [Coverage, Gap, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK015 Ist festgelegt, dass ein gefilterter Abruf im Protokoll erkennbar ist, ohne den Begriff zu nennen? [Clarity, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK016 Ist das Verhalten eindeutig, wenn sich der Lesezugriff nicht protokollieren lässt? [Exception Flow, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK017 Ist die Aufbewahrung der Ereignisse mit den Fristen der übrigen Sicherheitsereignisse abgestimmt? [Consistency, Gap, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)

## Eingabeprüfung und Schutz vor Missbrauch

- [x] CHK018 Sind Mindest- und Höchstlänge, erlaubte Zeichen und unzulässige Werte für Begriff, Status, Sortierung und Seite festgelegt? [Completeness, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK019 Ist festgelegt, dass Fehlermeldungen den Begriff nicht wiederholen und kein Zeichen als Platzhalter oder Befehl wirkt? [Clarity, Spec §FR-003, §FR-017]
  - Regelung: [FR-003](../spec.md#fr-003), [FR-017](../spec.md#fr-017)
- [x] CHK020 Ist die Mengenbegrenzung mit Zahl, Zeitraum und Zählweise festgelegt, auch für abgewiesene Eingaben und Abrufe zugleich? [Clarity, Spec §FR-018]
  - Regelung: [FR-018](../spec.md#fr-018)
- [x] CHK021 Ist die Änderung an 001 FR-056 ausdrücklich genannt und widerspruchsfrei, weil Liste und Öffnen nun getrennt zählen? [Consistency, Spec §FR-018]
  - Regelung: [FR-018](../spec.md#fr-018)
- [x] CHK022 Ist begründet, warum die technischen Grenzen fest sind und nicht in den Einstellungen stehen? [Assumption, Spec §Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions)
- [x] CHK023 Ist das Restrisiko einer übernommenen Sitzung beschrieben, mit Gegenmaßnahmen versehen und angenommen? [Assumption, Plan T-L4, Spec §Assumptions, §FR-018, §FR-020]
  - Regelung: [Assumptions](../spec.md#assumptions), [FR-018](../spec.md#fr-018), [FR-020](../spec.md#fr-020)

## Richtigkeit und Ausfall

- [x] CHK024 Ist festgelegt, dass eine unvollständige Liste als solche erkennbar ist und nie als Fehlanzeige erscheint? [Coverage, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK025 Ist festgelegt, wie der Betrieb von einem nicht lesbaren Mandat erfährt, ohne dass Inhalte ins Protokoll gelangen? [Exception Flow, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK026 Ist das Verhalten während Wiederherstellung und Schlüsselpflege festgelegt? [Recovery Flow, Spec §FR-014, §Edge Cases]
  - Regelung: [FR-014](../spec.md#fr-014), [Edge Cases](../spec.md#edge-cases)
- [x] CHK027 Ist eindeutig, welchen Stand die Liste bei offener Version zeigt, und ist er gekennzeichnet? [Clarity, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)

## Getrennte Namensfelder

- [x] CHK028 Sind Pflicht, Kombinationen und Höchstlängen von Firma, Vorname und Nachname vollständig festgelegt, auch für die zusammengesetzte Anzeige? [Completeness, Spec §FR-022]
  - Regelung: [FR-022](../spec.md#fr-022)
- [x] CHK029 Ist die Schreibweise für alle Stellen festgelegt, an denen der Name erscheint, damit keine Stelle eine Angabe weglässt? [Consistency, Spec §FR-023]
  - Regelung: [FR-023](../spec.md#fr-023)
- [x] CHK030 Ist festgelegt, dass Aufbewahrung, Löschung, Einschränkung, Entwürfe und Änderungsprotokoll für alle drei Felder gelten? [Coverage, Plan T-L9, Spec §FR-022, §FR-025]
  - Regelung: [FR-022](../spec.md#fr-022), [FR-025](../spec.md#fr-025)
- [x] CHK031 Ist festgelegt, wie Empfänger eines Exports die geänderten Felder erkennen? [Gap, Spec §FR-025]
  - Regelung: [FR-025](../spec.md#fr-025)
- [x] CHK032 Ist das Vorgehen für bestehende Daten mit ungeteiltem Namen festgelegt, samt der Voraussetzung, unter der es gilt? [Assumption, Spec §Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions)
- [x] CHK033 Ist festgelegt, wie die Übernahme mit unvollständigen Namen umgeht und wie die Vertrauensperson davon erfährt? [Edge Case, Spec §FR-024, §SC-008]
  - Regelung: [FR-024](../spec.md#fr-024), [SC-008](../spec.md#sc-008)

## Nachweise und Dokumentation

- [x] CHK034 Ist festgelegt, dass Verzeichnis der Verarbeitungstätigkeiten, Aufbewahrungsübersicht, Sicherheitsinventar und Risikoliste ergänzt werden? [Dependency, Spec §FR-020]
  - Regelung: [FR-020](../spec.md#fr-020)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Beim Erstellen fielen Lücken auf; die Spec wurde dafür am 2026-12-25 ergänzt (siehe Clarifications). Betroffen sind CHK004, CHK009, CHK014, CHK017, CHK020, CHK030 bis CHK032 und CHK034.
- Bewertet am 2026-12-25 im Auftrag von Jochen: alle 34 Punkte sind durch die Spec abgedeckt. CHK033 war es zunächst nicht; FR-024 wurde um die Übernahme ohne Nachname und den Kontoinhaber ergänzt.
- CHK023: Jochen hat das Restrisiko am 2026-12-25 angenommen; es kommt mit der Umsetzung als R-25 in `docs/risk-acceptance.md`.
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
