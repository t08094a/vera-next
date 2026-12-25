# Security Checklist: Positionsliste im Mandat filtern

**Purpose**: Vor der Umsetzung prüfen, ob die Anforderungen zu Sicherheit und Datenschutz gut genug geschrieben sind (OWASP ASVS 5.0 Stufe 2, DSGVO). Betroffen sind Spuren des Filterbegriffs (oft ein Kennzeichen), die Fundstellen in der Versionsansicht, der Verzicht auf Serveraufruf und Protokolleintrag und falsche Entscheidungen durch unbemerkt ausgeblendete Positionen.
**Created**: 2026-12-25
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [contracts/ui.md](../contracts/ui.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-implement`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. Er setzt `[x]` nur, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Keine Spuren des Begriffs

- [x] CHK001 Sind alle Orte aufgezählt, an denen der Begriff nicht stehen darf, auch Fehlermeldungen und technische Meldungen des Browsers? [Completeness, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK002 Ist das Ende des Filters für jeden Fall eindeutig: Zurücksetzen, Verlassen der Ansicht, Wechsel der Version, Neuladen, Abmelden, Sitzungsende? [Clarity, Spec §FR-015, Edge Cases]
  - Regelung: [FR-015](../spec.md#fr-015), [Edge Cases](../spec.md#edge-cases)
- [x] CHK003 Ist festgelegt, ob der Filter leer ist, wenn der Browser die Seite mit „Zurück“ aus seinem Zwischenspeicher wiederherstellt? [Gap, Edge Case, Spec §FR-015]
  - Regelung: [FR-015](../spec.md#fr-015)
- [x] CHK004 Lässt sich „0 Vorkommen“ des Begriffs objektiv prüfen, weil Orte und Verfahren (Markerwerte) genannt sind? [Measurability, Spec §SC-005]
  - Regelung: [SC-005](../spec.md#sc-005)

## Datensparsamkeit und Lesezugriffe (DSGVO)

- [x] CHK005 Ist begründet, warum das Filtern keinen eigenen Protokolleintrag braucht, und gilt die Begründung für Mandatsseite und Versionsansicht? [Clarity, Spec §FR-016]
  - Regelung: [FR-016](../spec.md#fr-016)
- [x] CHK006 Ist eindeutig, dass Fundstellen in der Versionsansicht Angaben sichtbar machen, die diese Ansicht bisher nicht zeigt (z. B. Kennzeichen, Beschreibung), und passt das zu „zeigt nur einen Teil dessen, was schon ausgegeben wurde“? [Consistency, Spec §FR-008, §FR-016]
  - Regelung: [FR-008](../spec.md#fr-008), [FR-016](../spec.md#fr-016)
- [x] CHK007 Ist festgelegt, welche Angaben eine Fundstelle höchstens zeigt, samt Länge des Ausschnitts? [Completeness, Spec §FR-008]
  - Regelung: [FR-008](../spec.md#fr-008)
- [x] CHK008 Ist die Regel zur internen Bemerkung in beiden Ansichten eindeutig, obwohl die Mandatsseite den Text ohnehin zeigt? [Consistency, Spec §FR-008]
  - Regelung: [FR-008](../spec.md#fr-008)
- [x] CHK009 Ist festgelegt, nach welchen Angaben bei reduzierten und archivierten Mandaten (004) gefiltert wird? [Coverage, Spec §FR-001, Edge Cases]
  - Regelung: [FR-001](../spec.md#fr-001), [Edge Cases](../spec.md#edge-cases)
- [x] CHK010 Ist festgelegt, ob Aufbewahrungsübersicht, Verzeichnis der Verarbeitungstätigkeiten und Sicherheitsinventar ergänzt werden müssen oder ausdrücklich unverändert bleiben? [Gap, Dependency]
  - Regelung: [FR-018](../spec.md#fr-018)

## Zugriff

- [x] CHK011 Ist ausdrücklich festgehalten, dass Rollen und Zugriffsrechte unverändert bleiben und der Filter nur in schon berechtigt geöffneten Ansichten wirkt? [Completeness, Spec §FR-001, Assumptions]
  - Regelung: [FR-001](../spec.md#fr-001), [Assumptions](../spec.md#assumptions)

## Eingabe

- [x] CHK012 Sind Mindest- und Höchstlänge, erlaubte Zeichen und das Verhalten bei ungültigem Begriff vollständig festgelegt, auch für Steuerzeichen und Zahlzeichen, die der Vergleich nicht als Ziffer zählt? [Completeness, Spec §FR-003]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK013 Ist festgelegt, dass kein Zeichen als Platzhalter oder Befehl wirkt? [Clarity, Spec §FR-003, Plan T-F3]
  - Regelung: [FR-003](../spec.md#fr-003)
- [x] CHK014 Sind Begriffslänge und Wartezeit als technische Grenzen begründet und von einstellbaren fachlichen Werten abgegrenzt? [Clarity, Assumptions]
  - Regelung: [Assumptions](../spec.md#assumptions)

## Richtigkeit trotz ausgeblendeter Positionen

- [x] CHK015 Ist eindeutig, woran die Vertrauensperson erkennt, dass Positionen ausgeblendet sind und dass Summen für alle gelten, in beiden Ansichten? [Clarity, Spec §FR-006, §FR-007]
  - Regelung: [FR-006](../spec.md#fr-006), [FR-007](../spec.md#fr-007) (die Versionsansicht zeigt keine Zwischensummen bei den Positionen)
- [x] CHK016 Ist für jede Änderung bei aktivem Filter (Anlegen, Ändern, Löschen, Foto) festgelegt, wie Ausgeblendetes gemeldet und gezählt wird? [Coverage, Spec §FR-011, §FR-012, §FR-014]
  - Regelung: [FR-011](../spec.md#fr-011), [FR-012](../spec.md#fr-012), [FR-014](../spec.md#fr-014)
- [x] CHK017 Ist für den Ausdruck beider Ansichten festgelegt, dass er vollständig ist und keine Spuren des Filters trägt? [Completeness, Spec §FR-010]
  - Regelung: [FR-010](../spec.md#fr-010)
- [x] CHK018 Ist „dieselben Regeln wie die Suche“ messbar festgelegt, damit Filter und Suche keine widersprüchlichen Auskünfte geben? [Measurability, Spec §FR-002, §SC-003, Plan T-F5]
  - Regelung: [FR-002](../spec.md#fr-002), [SC-003](../spec.md#sc-003)

## Notes

- Die Prüfpunkte bewerten die Qualität der Anforderungen, nicht die Umsetzung.
- Bewertet am 2026-12-25 im Auftrag von Jochen: 13 Punkte waren durch die Spec abgedeckt; für CHK001, CHK003, CHK006, CHK010 und CHK012 wurde die Spec ergänzt (siehe Clarifications).
- `/speckit-implement` liest die Marker als Schranke und ändert sie nicht.
