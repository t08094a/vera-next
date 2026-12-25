# Security Checklist: Suche nach Versicherungspositionen

**Purpose**: Vor `/speckit-tasks` prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind eine Suche über viele Mandate auf einmal mit Kennzeichen, FIN und Namen, die Trennung zwischen Konten, eine Trefferliste, die neben Mandaten anderer Mitglieder offen bleibt, Spuren in Adressen und Protokollen, Grenzen gegen Missbrauch und die Richtigkeit der Auskunft „versichert“.
**Created**: 2026-12-24
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/api.md](../contracts/api.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Zugriff und Trennung der Konten

- [x] CHK001 Ist eindeutig festgelegt, wer suchen darf, und sind Konten mit anderen Rollen (Administrator, Export, Lastschrift) ausdrücklich ausgeschlossen? [Completeness, Spec §FR-014]
  - Regelung: [FR-014](../spec.md#fr-014)
- [x] CHK002 Ist festgelegt, dass die Zuständigkeit bei jeder Suche auf dem Server geprüft wird und nicht nur aus der Seite folgt, von der aus gesucht wird? [Clarity, Spec §FR-014, §FR-001]
  - Regelung: [FR-014](../spec.md#fr-014), [FR-001](../spec.md#fr-001)
- [x] CHK003 Ist festgelegt, dass Trefferzahl, Fehlertext und die Meldung „unvollständig“ keinen Rückschluss auf fremde Mandate zulassen? [Coverage, Spec §FR-014, §FR-013, Plan T-S1]
  - Regelung: [FR-014](../spec.md#fr-014), [FR-013](../spec.md#fr-013)
- [x] CHK004 Ist für die Suche in einem Mandat festgelegt, dass ein fremdes, ein eingeschränktes, ein gelöschtes und ein nie vorhandenes Mandat dieselbe Antwort ergeben? [Consistency, Spec §FR-014, §FR-007]
  - Regelung: [FR-014](../spec.md#fr-014), [FR-007](../spec.md#fr-007)

## Datensparsamkeit in der Trefferliste (DSGVO)

- [x] CHK005 Ist abschließend aufgezählt, welche Angaben durchsucht werden, und sind Bankverbindung, Anschrift und Kontaktdaten ausdrücklich ausgenommen? [Completeness, Spec §FR-002, §FR-009]
  - Regelung: [FR-002](../spec.md#fr-002), [FR-009](../spec.md#fr-009)
- [x] CHK006 Ist abschließend festgelegt, welche Angaben ein Treffer zeigt, und ist jede davon für das Wiederfinden nötig (Art. 5 Abs. 1 lit. c DSGVO)? [Clarity, Spec §FR-009]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK007 Ist die Regel zur internen Bemerkung so eindeutig, dass ihr Text auch in der Antwort des Servers und nicht nur in der Anzeige fehlt? [Clarity, Spec §FR-009, research R9]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK008 Ist begründet, warum Beschreibung und externe Bemerkung anders als die interne Bemerkung mit Text erscheinen dürfen, obwohl die Liste neben Mandaten anderer Mitglieder offen bleibt? [Consistency, Spec §FR-009, §FR-012]
  - Regelung: [FR-009](../spec.md#fr-009), [FR-012](../spec.md#fr-012)
- [x] CHK009 Ist die Höchstlänge des gezeigten Textausschnitts in der Spec festgelegt oder steht sie nur im Plan? [Gap, Spec §FR-009, research R9]
  - Regelung: [FR-009](../spec.md#fr-009)
- [x] CHK010 Ist die Entscheidung, Angaben anderer Mitglieder neben einem geöffneten Mandat zu zeigen, mit Risiko und Gegenmaßnahme dokumentiert? [Assumption, Spec §FR-012, Assumptions]
  - Regelung: [FR-012](../spec.md#fr-012), [Assumptions](../spec.md#assumptions)
- [x] CHK011 Ist festgelegt, ob Trefferliste und Suchbegriff beim Drucken einer Mandatsseite ausgeblendet werden, damit keine Angaben anderer Mitglieder auf Papier gelangen? [Gap, Plan contracts/ui.md]
  - Regelung: [FR-012](../spec.md#fr-012)

## Keine Spuren auf Gerät, in Adressen und Protokollen

- [x] CHK012 Sind alle Orte aufgezählt, an denen Suchbegriff und Treffer nicht stehen dürfen (Adresse, Verlauf, Browser-Speicher, technische Protokolle, Ereignisse, Fehlermeldungen)? [Completeness, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK013 Ist geregelt, welche Kennungen im Link zu einem Treffer stehen dürfen, und ist klar, dass sie nicht erratbar sind und keine Mandatsdaten enthalten? [Gap, Spec §FR-011, §FR-016, research R8]
  - Regelung: [FR-011](../spec.md#fr-011), [FR-016](../spec.md#fr-016)
- [x] CHK014 Ist das Ende der Trefferliste für jeden Fall eindeutig: Schließen, neue Suche, Verlassen des Bereichs, Neuladen, Abmelden, Sitzungsende? [Clarity, Spec §FR-012, §FR-016]
  - Regelung: [FR-012](../spec.md#fr-012), [FR-016](../spec.md#fr-016)
- [x] CHK015 Ist festgelegt, was mit einer Antwort geschieht, die erst nach dem Abmelden, dem Schließen oder einer neuen Suche eintrifft? [Gap, Edge Case]
  - Regelung: [FR-012](../spec.md#fr-012)
- [x] CHK016 Lässt sich „0 Vorkommen“ des Suchbegriffs objektiv prüfen, weil Orte und Verfahren (Markerwerte) genannt sind? [Measurability, Spec §SC-005]
  - Regelung: [SC-005](../spec.md#sc-005)

## Protokoll der Lesezugriffe

- [x] CHK017 Ist eindeutig, welche Mandate protokolliert werden: nur die in der Trefferliste gezeigten oder alle durchsuchten? [Clarity, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK018 Ist festgelegt, was bei einer Suche ohne Treffer und bei mehr als 200 Treffern im Protokoll steht? [Coverage, Spec §FR-015, §FR-008]
  - Regelung: [FR-015](../spec.md#fr-015), [FR-008](../spec.md#fr-008)
- [x] CHK019 Ist festgelegt, dass eine Suche im Protokoll von der Mandatsliste zu unterscheiden ist, damit auffälliges Suchen erkennbar wird? [Gap, Plan T-S4, research R6]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK020 Ist das Verhalten eindeutig, wenn sich der Lesezugriff nicht protokollieren lässt? [Completeness, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK021 Ist die Aufbewahrung der neuen Ereignisse mit den Fristen der übrigen Sicherheitsereignisse abgestimmt? [Consistency, Gap]
  - Regelung: [FR-018](../spec.md#fr-018)

## Eingabeprüfung und Schutz vor Missbrauch

- [x] CHK022 Sind Mindest- und Höchstlänge, erlaubte Zeichen und unzulässige Kombinationen (z. B. „auch archivierte Mandate“ im geöffneten Mandat) vollständig festgelegt? [Completeness, Spec §FR-005, §FR-007]
  - Regelung: [FR-005](../spec.md#fr-005), [FR-007](../spec.md#fr-007)
- [x] CHK023 Ist festgelegt, dass abgewiesene Eingaben zur Mengenbegrenzung zählen, damit sie die Ereignisse nicht fluten können? [Gap, Spec §FR-017, research R6]
  - Regelung: [FR-017](../spec.md#fr-017)
- [x] CHK024 Sind 60 Suchen je 10 Minuten, 200 Treffer und 15 Sekunden als feste technische Schutzgrenzen begründet und von einstellbaren fachlichen Werten abgegrenzt? [Clarity, Spec §FR-008, §FR-013, §FR-017]
  - Regelung: [FR-008](../spec.md#fr-008), [FR-013](../spec.md#fr-013), [FR-017](../spec.md#fr-017), [Assumptions](../spec.md#assumptions)
- [x] CHK025 Ist bewertet, ob eine übernommene Sitzung mit den erlaubten 60 Suchen zu je 200 Treffern in kurzer Zeit einen Großteil der eigenen Positionen abgreifen kann, und ist dieses Restrisiko angenommen? [Assumption, Spec §FR-008, §FR-017, Plan T-S4]
  - Regelung: [FR-008](../spec.md#fr-008), [FR-017](../spec.md#fr-017), [Assumptions](../spec.md#assumptions)
- [x] CHK026 Ist festgelegt, ob ein Konto mehrere Suchen gleichzeitig ausführen darf? [Gap, Spec §FR-017]
  - Regelung: [FR-017](../spec.md#fr-017)

## Richtigkeit und Ausfall

- [x] CHK027 Ist für jede Abweichung vom heute gültigen Stand genau eine Kennzeichnung festgelegt, auch wenn ein Entwurf und eine künftig gültige Version zugleich bestehen? [Clarity, Spec §FR-010, data-model.md]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK028 Ist festgelegt, dass eine unvollständige Suche nie als Fehlanzeige erscheint, auch bei Zeitgrenze und nicht lesbarem Mandat? [Coverage, Spec §FR-013, Edge Cases]
  - Regelung: [FR-013](../spec.md#fr-013), [Edge Cases](../spec.md#edge-cases)
- [x] CHK029 Ist festgelegt, wie der Betrieb von einem nicht lesbaren Mandat erfährt, ohne dass Inhalte ins Protokoll gelangen? [Gap, Exception Flow]
  - Regelung: [FR-013](../spec.md#fr-013)
- [x] CHK030 Ist festgelegt, wie sich die Suche während einer Wiederherstellung aus einer Sicherung (004) und während der Schlüsselpflege verhält? [Gap, Recovery Flow]
  - Regelung: [FR-013](../spec.md#fr-013)

## Aufbewahrung und Löschung

- [x] CHK031 Ist für jede Aufbewahrungsstufe aus 004 (archiviert, reduziert, eingeschränkt, gelöscht) festgelegt, ob und mit welchen Angaben gefunden wird, auch für frühere Versionen? [Completeness, Spec §FR-007, Edge Cases]
  - Regelung: [FR-007](../spec.md#fr-007), [Edge Cases](../spec.md#edge-cases)
- [x] CHK032 Ist nach der Entscheidung gegen einen Suchindex noch eindeutig, was FR-018 verlangt, oder widersprechen sich Bedingung („Entstehen … Daten“) und Festlegung („Es entstehen keine“)? [Ambiguity, Spec §FR-018, Clarifications]
  - Regelung: [FR-018](../spec.md#fr-018)
- [x] CHK033 Ist festgelegt, dass Verzeichnis der Verarbeitungstätigkeiten, Aufbewahrungsübersicht und Sicherheitsinventar um die Suche ergänzt werden? [Dependency, Gap]
  - Regelung: [FR-020](../spec.md#fr-020)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-24 im Auftrag von Jochen: 13 Punkte waren durch die Spec abgedeckt; für CHK005, CHK006, CHK008, CHK009, CHK011, CHK013, CHK015, CHK017 bis CHK019, CHK021 bis CHK023, CHK026, CHK027, CHK029, CHK030, CHK032 und CHK033 wurde die Spec ergänzt (siehe Clarifications).
- CHK025: Jochen hat das Restrisiko am 2026-12-24 angenommen; es kommt mit der Umsetzung als R-23 in `docs/risk-acceptance.md`.
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
