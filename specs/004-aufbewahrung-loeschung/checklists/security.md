# Security Checklist: Aufbewahrung und Löschung

**Purpose**: Qualität der Anforderungen zu Sicherheit und Datenschutz (OWASP ASVS 5.0 Stufe 2, DSGVO) vor `/speckit-tasks` prüfen: Fristen und Feldklassen, Löschlauf und Freigabe, Löschsperren, Wiederherstellung, Protokolle und Nachweise, Rechte von Administrator und Betreiber
**Created**: 2026-12-07 · **Bewertet**: 2026-12-07 (Nachweise vom Assistenten, Bestätigung durch den Prüfer)
**Feature**: [spec.md](../spec.md) · [plan.md](../plan.md) · [research.md](../research.md) · [data-model.md](../data-model.md) · [asvs-level2.md](../asvs-level2.md)

**Note**: Diese Checkliste wurde mit `/speckit-checklist` erzeugt. Tiefe: Standard. Prüfer: Autor (vor `/speckit-tasks`).
**Review Ownership**: Die Checkliste gehört dem Prüfer. `[x]` nur setzen, wenn er das Qualitätskriterium der Anforderung als erfüllt bewertet.
**Marker Semantics**: `[x]` heißt „Anforderung geprüft und ausreichend“, nicht „umgesetzt“.

## Fristen und Feldklassen

- [x] CHK001 Sind alle Angaben eines Mandats einer der beiden Klassen aus FR-002 und FR-003 zugeordnet, insbesondere „gültig ab“, Lastschrift und die Kündigungsdaten, die bisher nur im Plan als pflichtig ausgelegt sind? [Gap, Spec §FR-002, §FR-003, research R4]
  - Nachweis: FR-002: „gültig ab“, Lastschrift und Angaben zur Beendigung wie pflichtige Angaben; jede Angabe genau einer Klasse. Auslegung bleibt mit P-12 zu bestätigen (research R4, `RetentionFieldsTest`).
- [x] CHK002 Ist festgelegt, was ab X+4 von den Protokolleinträgen eines Mandats erhalten bleibt (Akteur, Zeitpunkt, Feldname, Werte pflichtiger Felder), wenn nur die Werte nicht pflichtiger Angaben entfernt werden? [Clarity, Spec §FR-003]
  - Nachweis: FR-003 letzter Satz: Akteur, Zeitpunkt, Art, Feldnamen und Werte pflichtiger Angaben bleiben; data-model `change_log`.
- [x] CHK003 Ist die Frist „2 Jahre“ für Sicherheitsereignisse und Lesezugriffe eindeutig bestimmt (Kalenderjahre ab Entstehen oder feste Zahl von Tagen), sodass die Grenze in Tests prüfbar ist? [Clarity, Spec §FR-013, research R9]
  - Nachweis: FR-013: Frist endet 731 Tage nach Entstehen, nie vor 2 Kalenderjahren (research R9).
- [x] CHK004 Ist festgelegt, ob die Reste einer Fehlanlage oder eines Widerspruchs (FR-012) unter eine Löschsperre auf dieselbe Mandatsnummer fallen? [Clarity, Spec §FR-011, §FR-012]
  - Nachweis: FR-012 letzter Satz: Sperre auf Nummer oder Instanz hält auch die Reste zurück (research R7).
- [x] CHK005 Ist festgelegt, ob die Löschung nicht pflichtiger Angaben ab X+4 bei fehlendem Export (FR-010a) ebenfalls der Freigabe nach FR-005a unterliegt und in die Schwelle von 100 Mandaten eingeht? [Clarity, Spec §FR-005a, §FR-010a]
  - Nachweis: FR-005a: Löschung nicht pflichtiger Angaben ist eine der gezählten Arten und braucht Freigabe; Einschränkung nur mit Export.

## Löschlauf und Freigabe

- [x] CHK006 Ist eindeutig, was bei der Schwelle von „mehr als 100 Mandaten“ gezählt wird (je Art oder zusammen, mit oder ohne Reste nach FR-012 und Löschnachweise)? [Clarity, Spec §FR-005a]
  - Nachweis: FR-005a: jedes Mandat einmal über alle Arten; Löschnachweise, Ereignisse und Wirksamwerden von Aufhebungen ohne Freigabe; openapi `counts.mandates`.
- [x] CHK007 Ist festgelegt, wie lange eine erteilte Freigabe gilt und was mit ihr geschieht, wenn zwischen Freigabe und Ausführung Mandate durch eine neue Löschsperre wegfallen? [Gap, Spec §FR-005a]
  - Nachweis: FR-005a: Freigabe gilt, bis ein Lauf sie vollständig ausgeführt hat; inzwischen gesperrte oder nicht mehr fällige Mandate werden übersprungen (research R11, data-model Zustände).
- [x] CHK008 Ist bewusst entschieden und begründet, dass ein einzelner Administrator die Freigabe erteilt (kein Vier-Augen-Prinzip), obwohl die Löschung unumkehrbar ist? [Assumption, Spec §FR-005a]
  - Nachweis: Annahme „Freigabe durch einen Administrator“: bewusst ohne Vier-Augen-Prinzip, mit Begründung und Ausgleich.
- [x] CHK009 Ist der scheinbare Widerspruch zwischen FR-011a („weder Bestand noch Zahl der Mandate ermitteln“) und der Anzeige der Zahl fälliger Mandate nach FR-005a in der Spec ausdrücklich aufgelöst? [Conflict, Spec §FR-005a, §FR-011a, §Assumptions]
  - Nachweis: FR-011a: Zahlen nach FR-005a als einzige Ausnahme von 003 FR-003 ausdrücklich genannt; Annahme zur jährlichen Freigabe.
- [x] CHK010 Ist festgelegt, dass der Betreiber die Freigabe nach FR-005a nicht umgehen kann (kein Befehl zum Erzwingen eines Laufs ohne Freigabe), so wie es FR-011a für Löschsperren regelt? [Gap, Spec §FR-005a, §FR-011a]
  - Nachweis: FR-005a: weder Wartungswerkzeug noch Löschlauf können die Freigabe erteilen oder umgehen (research R11).
- [x] CHK011 Ist „ausgebliebener Lauf“ in FR-009 quantifiziert (z. B. 36 Stunden ohne erfolgreichen Lauf wie im Plan), sodass die Meldung prüfbar ist? [Measurability, Spec §FR-009, Edge Case „Ausfall“, research R13]
  - Nachweis: FR-009: ausgeblieben = mehr als 36 Stunden seit dem letzten erfolgreichen oder wartenden Lauf, Meldung höchstens einmal je Kalendertag (research R13).
- [x] CHK012 Ist festgelegt, wie ein teilweise fehlgeschlagener Lauf behandelt wird (bereits gelöschte Mandate bleiben gelöscht, übrige beim nächsten Lauf) und wie er in der Übersicht erscheint? [Coverage, Exception Flow, Spec §FR-005, §FR-009]
  - Nachweis: FR-005: Ausgeführtes bleibt, der nächste Lauf führt den Rest aus; FR-009 meldet den Fehlschlag; Freigabe bleibt `APPROVED` (research R11).
- [x] CHK013 Ist „ohne dass sich die Antwortzeiten spürbar verschlechtern“ in SC-005 mit einer messbaren Grenze versehen? [Measurability, Spec §SC-005, research R16]
  - Nachweis: SC-005: Grenze aus 001 SC-004 (95 % in 2 Sekunden) gilt während des Laufs (research R16).

## Löschsperre

- [x] CHK014 Stimmt „wirksam 7 Tage nach dem Aufheben“ (FR-011, Key Entity Löschsperre) mit dem Plan überein, nach dem die Aufhebung erst wirkt, wenn der Löschlauf sie selbst beobachtet hat, und ist die angezeigte Angabe „frühestens wirksam am“ entsprechend gefasst? [Consistency, Spec §FR-011, research R10, contracts/ui.md]
  - Nachweis: FR-011, US2 Szenario 3, Key Entity: „frühestens 7 Tage“ und erst mit einem Lauf, der die Aufhebung seit 7 Tagen kennt; ui.md „frühestens wirksam am“.
- [x] CHK015 Ist festgelegt, wie der Verantwortliche oder andere Administratoren innerhalb der 7 Tage von einer Aufhebung erfahren, wenn die Anwendung keine Nachrichten versendet? [Gap, Spec §FR-011, §Assumptions]
  - Nachweis: FR-011: Hinweis an alle Administratoren bei angesetzter Aufhebung; ui.md Hinweispunkt und Text; FR-009 Zahl angesetzter Aufhebungen für den Betreiber.
- [x] CHK016 Ist geregelt, wie eine missbräuchliche oder vergessene Löschsperre für die ganze Instanz erkannt wird, die die Speicherbegrenzung dauerhaft aushebelt (z. B. Teil der jährlichen Prüfung nach FR-017, Anzeige der Dauer)? [Gap, Spec §FR-011, §FR-017]
  - Nachweis: FR-009: Übersicht zeigt Instanzsperre, Zahl der Einzelsperren, Art des Grundes, Alter der ältesten; Grundlage der jährlichen Prüfung nach FR-017.
- [x] CHK017 Ist festgelegt, wie lange eine aufgehobene Löschsperre mit Vermerk, setzendem und aufhebendem Administrator nach dem Wirksamwerden gespeichert bleibt? [Gap, DSGVO Art. 5 Abs. 1 e, Spec §FR-011, Key Entity Löschsperre]
  - Nachweis: FR-011: mit Wirksamwerden der Aufhebung wird die Sperre samt Vermerk entfernt; Key Entity ergänzt.
- [x] CHK018 Passt die Frist von 2 Jahren für Sicherheitsereignisse zu Löschsperren, die länger bestehen können, sodass der Nachweis über das Setzen einer noch wirksamen Sperre nicht vor ihr verschwindet? [Consistency, Spec §FR-011, §FR-013]
  - Nachweis: FR-011: die bestehende Sperre belegt selbst Setzenden und Zeitpunkt, auch nach Löschung der Ereignisse.
- [x] CHK019 Ist festgelegt, wie sich die gleiche Antwort für jede Nummer (FR-011a) mit der Regel „höchstens eine Löschsperre je Mandatsnummer“ verträgt, ohne dass `HOLD_EXISTS` den Bestand verrät? [Consistency, Spec §FR-011a, US2 Szenario 5, contracts/ui.md]
  - Nachweis: FR-011a: Abweisung einer zweiten Sperre hängt nur von den sichtbaren Sperren ab (research R10).
- [x] CHK020 Ist das Verhältnis einer Einzelsperre zu einer Instanzsperre festgelegt (beide gleichzeitig zulässig, Aufheben der einen lässt die andere unberührt)? [Coverage, Spec §FR-011]
  - Nachweis: FR-011: Instanz- und Einzelsperren unabhängig, Mandat gesperrt, solange eine wirkt.
- [x] CHK021 Ist „gleichzeitige Vorgänge“ in SC-002 so bestimmt, dass auch eine Löschsperre erfasst ist, die gesetzt wird, während der Lauf dasselbe Mandat bearbeitet (welcher Vorgang gewinnt)? [Clarity, Spec §SC-002, Edge Case „Gleichzeitiger Zugriff“, research R5a]
  - Nachweis: Edge Case „Löschsperre während eines Laufs“: nach bestätigtem Setzen keine Löschung mehr, auch im laufenden Lauf (research R5a).

## Wiederherstellung

- [x] CHK022 Ist festgelegt, woran VERA eine Wiederherstellung erkennt bzw. welcher Schritt des Betreibers sie auslöst, und was gilt, wenn dieser Schritt vergessen wird? [Gap, Dependency, Spec §FR-016, research R12]
  - Nachweis: FR-016: Beginn durch vorgeschriebenen Schritt des Betreibers vor dem Start; Annahme zum vergessenen Schritt mit Prüfliste (research R12).
- [x] CHK023 Ist festgelegt, wie der Administrator nach einer Wiederherstellung erfährt, welche Löschsperren nach dem Sicherungszeitpunkt gesetzt worden waren (z. B. Aufzeichnung des Verantwortlichen außerhalb der Anwendung)? [Gap, Assumption, US5 Szenario 2]
  - Nachweis: Annahme: Verantwortlicher führt Liste der angewiesenen Sperren außerhalb der Anwendung; FR-016 und research R12.
- [x] CHK024 Ist die Nichtverfügbarkeit der Mandate nach einer Wiederherstellung begrenzt oder eskaliert, wenn kein Administrator die Löschsperren bestätigt? [Gap, Non-Functional, Spec §FR-016]
  - Nachweis: FR-016: keine Höchstdauer, bewusst; Hinweis in der Verwaltung und Zustand in der Übersicht des Betreibers; Notweg nach FR-011a.
- [x] CHK025 Ist eindeutig, welche Löschungen während der ausgesetzten Löschung weiterlaufen (Reste nach FR-012, Löschnachweise nach FR-008, X+4-Löschung), da FR-016 nur „Mandate“ aussetzt? [Clarity, Spec §FR-016]
  - Nachweis: FR-016: ausgesetzt sind alle sperrbaren Löschungen (FR-003, FR-006, FR-008, FR-012) und das Wirksamwerden von Aufhebungen; Einschränkung und FR-013 laufen weiter.
- [x] CHK026 Ist festgelegt, ob eine erneute Löschung nach einer Wiederherstellung einen neuen Löschnachweis erzeugt und wie mit Freigaben umzugehen ist, die nach dem Sicherungszeitpunkt erteilt wurden? [Coverage, Recovery, Spec §FR-008, §FR-005a, §FR-016]
  - Nachweis: FR-016: neue Löschnachweise; Freigaben nach dem Sicherungszeitpunkt verloren, FR-005a gilt neu.
- [x] CHK027 Deckt FR-007 auch Mandatsnummern ab, die nach dem Sicherungszeitpunkt vergeben wurden und durch die Wiederherstellung verloren gehen, oder ist deren erneute Vergabe bewusst zugelassen? [Edge Case, Gap, Spec §FR-007]
  - Nachweis: Annahme: Nummern nach dem Sicherungszeitpunkt angelegter Mandate dürfen erneut vergeben werden; Hinweis im Verfahren (plan Restrisiken, research R12).
- [x] CHK028 Ist geklärt, wie SC-003 („auch nicht mit dem Schlüssel der Organisation lesbar“) mit FR-015 zusammenpasst, nach dem Inhalte bis zu 35 Tage in Sicherungen samt Schlüssel lesbar bleiben? [Consistency, Spec §SC-003, §FR-015]
  - Nachweis: SC-003: in Sicherungen spätestens nach 35 Tagen (FR-015).

## Rechte, Trennung und Betreiber

- [x] CHK029 Ist in der Spec festgehalten, dass die Webanwendung selbst weiterhin nichts aus Protokoll und Mandaten entfernen darf (Zusicherung aus ADR 0006), oder steht das nur im Plan? [Traceability, Spec §FR-014, research R1, R2]
  - Nachweis: FR-014: die Anwendung für Benutzeranfragen erhält keine Rechte zum Entfernen; Löschung getrennt mit eigenen Rechten (research R1, R2).
- [x] CHK030 Ist die Vertrauensannahme zum Betreiber benannt, der mit den Zugangsdaten des Löschlaufs Löschsperren, Freigaben und Beobachtungen direkt in der Datenbank ändern könnte? [Assumption, Gap, Spec §FR-011a, Plan Threat Model]
  - Nachweis: Annahme „Betreiber“: Zugang zur Datenbank, organisatorisch gebunden, nicht technisch beschränkt.
- [x] CHK031 Ist das Restrisiko, dass eine übernommene Webanwendung eine Freigabe vortäuschen kann, in der Spec genannt und an eine Akzeptanz durch den Verantwortlichen geknüpft (wie 003 FR-019), oder steht es nur im Plan als R-17? [Traceability, Gap, plan.md R-17]
  - Nachweis: FR-020: Restrisiko (Freigabe und Bestätigung vortäuschbar) mit schriftlicher Akzeptanz vor Produktivbetrieb; plan.md R-17 verweist darauf.
- [x] CHK032 Ist festgelegt, wer den Export als „in Betrieb“ erklärt (FR-010a), wie dieser Schalter geschützt ist und ob das Umschalten protokolliert wird? [Clarity, Gap, Spec §FR-010a, research R14]
  - Nachweis: FR-010a: Einstellung nur durch den Betreiber, erst mit Inbetriebnahme des Exports; je Lauf festgehalten, erstes Einschalten als Ereignis `RETENTION_RESTRICTION_ENABLED` (research R14, R19).
- [x] CHK033 Sind abgewiesene Versuche ohne erneute Anmeldung (US2 Szenario 9) und ohne Rolle (US2 Szenario 6) für alle neuen Vorgänge (Freigabe, Bestätigung nach Wiederherstellung) einheitlich als Sicherheitsereignis gefordert? [Consistency, Spec §FR-005a, §FR-011a, §FR-016]
  - Nachweis: FR-011a letzter Satz: abgewiesene Versuche bei Sperren, Freigabe und Bestätigung als Sicherheitsereignis; data-model `RETENTION_ACTION_REJECTED`.

## Nachweise, Protokolle und Datenminimierung

- [x] CHK034 Ist festgelegt, welche Angaben der Grabstein über die Mandatsnummer hinaus behält (Zeitpunkte, Status), und passt das zu „ohne weitere Angaben“ in FR-007? [Conflict, Spec §FR-007, data-model.md Grabstein]
  - Nachweis: FR-007 und Key Entity: nur Kennzeichen „gelöscht“, ohne Zeitpunkte; data-model Grabstein mit `erased` statt `erasedAt`/`deletedAt`.
- [x] CHK035 Ist festgelegt, ob Lesezugriffe und Sicherheitsereignisse, die auf ein gelöschtes Mandat verweisen, bis zum Ablauf ihrer eigenen Frist bestehen bleiben dürfen? [Gap, Spec §FR-006, §FR-013]
  - Nachweis: FR-013: Einträge zu gelöschten Mandaten bleiben bis zum Ablauf ihrer Frist, ohne Mandatsinhalte.
- [x] CHK036 Ist der Widerspruch aufgelöst zwischen der Pflicht aus 001, jede Änderung eines Mandats zu protokollieren, und der Löschung ab X+4 ohne Protokolleintrag (nur Löschnachweis)? [Conflict, Spec §FR-008, §FR-019, research R5]
  - Nachweis: FR-019: 001 FR-033/FR-034 gelten für Benutzervorgänge und Archivierung; dieses Feature belegt durch Löschnachweise.
- [x] CHK037 Ist festgelegt, dass die Übersicht des Betreibers (FR-009) und die Anzeige der Freigabe keine Mandatsnummern enthalten, oder dürfen Mandatsnummern dort erscheinen? [Clarity, Spec §FR-009, §SC-004]
  - Nachweis: FR-009: Übersicht ohne Mandatsnummern und Vermerke; Freigabe ohne Mandatsnummern nach FR-005a.

## Datenschutz (DSGVO)

- [x] CHK038 Ist gefordert, die Datenschutzhinweise (002 FR-025) und das Verzeichnis der Verarbeitungstätigkeiten um die neuen Fristen, die Einschränkung und die Löschnachweise zu ergänzen? [Completeness, Spec §Assumptions, research R18]
  - Nachweis: FR-021: Datenschutzhinweise ergänzen und freigeben; Verzeichnis der Verarbeitungstätigkeiten durch den Verantwortlichen (research R18).
- [x] CHK039 Ist festgelegt, wie ein Löschverlangen nach Art. 17 vor Fristablauf technisch umgesetzt wird, wenn VERA dafür keine Funktion bietet (z. B. Verweis auf Fehlanlage/Widerspruch aus 001 oder auf den Betreiber)? [Gap, Spec §Assumptions „Nicht Teil“]
  - Nachweis: Annahme Art. 17: Aufbewahrungspflicht steht bis X+11 entgegen; Lücke für nicht pflichtige Angaben vor X+4 mit P-12 zu bewerten.
- [x] CHK040 Sind die Anforderungen an Barrierefreiheit und Bestätigungsdialoge für die neue Seite „Aufbewahrung“ in der Spec verankert oder ausdrücklich an 001 bis 003 verwiesen? [Completeness, contracts/ui.md]
  - Nachweis: Keine Änderung: 001 bis 003 regeln Barrierefreiheit und Rückfragen in den UI-Verträgen, nicht als FR; contracts/ui.md übernimmt sie ausdrücklich. Zu entscheiden, ob das genügt.

## Notes

- Mark items `[x]` only after review confirms the requirement-quality criterion is satisfied
- Leave items unchecked when they still require clarification, correction, or reviewer evaluation
- `/speckit-implement` reads checklist checkbox state as a gate and must not modify markers
- `checklists/requirements.md` has a separate built-in lifecycle maintained by `/speckit-specify` and `/speckit-clarify`
- Schwerpunkte nach Risiko: CHK001 (Feldklassen), CHK010, CHK030, CHK031 (Umgehung von Freigabe und Sperren), CHK016 (Dauersperre), CHK022 bis CHK024 (Wiederherstellung), CHK027 (Nummernvergabe nach Wiederherstellung)
