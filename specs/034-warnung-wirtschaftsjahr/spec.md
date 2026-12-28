# Feature Specification: Warnung vor weiterer Einzugsdatei nach Umstellung des Wirtschaftsjahres

**Feature Branch**: `b-/project-thread-kuuctg`

**Created**: 2026-12-27

**Status**: Draft

**Issue**: [#132](https://github.com/t08094a/vera-next/issues/132)

**Input**: User description: "Issue #132: Stellt ein Administrator den Beginn des Wirtschaftsjahres um, zum
Beispiel von 01.01. auf 01.07., findet VERA die früheren Einzugsdateien nicht mehr, obwohl sich die Zeiträume
überschneiden. Beim nächsten Einzug fehlt dann die Warnung (009 FR-018), und Beiträge könnten doppelt
eingezogen werden. Vor jeder Datei warnen, deren Wirtschaftsjahr sich mit dem gewählten überschneidet, nicht
nur bei gleichem ersten Tag."

## Clarifications

### Session 2026-12-27

- Q: Was gilt für die Monate, in denen sich altes und neues Wirtschaftsjahr überschneiden? → A (Jochen): Voller
  Jahresbeitrag wie in 009 FR-015. VERA warnt, und die Person mit der Rolle „Lastschrift“ entscheidet. Kein
  Teilbetrag, keine Sperre (FR-002, FR-006).

## Ausgangslage

- Vor einer weiteren Datei für dasselbe Wirtschaftsjahr warnt VERA und verlangt eine Bestätigung (009
  FR-018). Frühere Dateien findet VERA nur, wenn ihr Wirtschaftsjahr denselben ersten Tag hat.
- Ein Administrator kann den Beginn des Wirtschaftsjahres ändern (009 FR-003). VERA warnt ihn dabei, wenn es
  für das laufende oder das vorige Jahr schon eine Datei gibt (027 FR-023). Wer später den Einzug erzeugt,
  erfährt davon nichts.
- Die Warnung zeigt Formatversion und Fälligkeitstag der früheren Datei bisher nicht, obwohl 009 FR-018 beides
  verlangt. Beides steht nur in der Tabelle „Erzeugte Dateien“, und dort fehlen Dateien überschneidender Jahre
  (FR-005).
- Je Wirtschaftsjahr wird ein voller Jahresbeitrag eingezogen, kein Teilbetrag (009 FR-015).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Warnung auch nach der Umstellung (Priority: P1)

Für 2026 gibt es schon eine Einzugsdatei. Danach stellt ein Administrator das Wirtschaftsjahr auf den 01.07.
um. Der Geschäftsführer will den Beitrag für 2026/27 einziehen. VERA zeigt ihm die Datei für 2026 und
erzeugt die neue erst, wenn er das bestätigt.

**Why this priority**: Ohne die Warnung wird der Beitrag für dieselben Monate unbemerkt doppelt eingezogen.

**Independent Test**: Datei für 2026 erzeugen, Beginn auf 01.07. umstellen, Vorschau für 2025/26 und 2026/27
anzeigen und jeweils versuchen, ohne Bestätigung eine Datei zu erzeugen.

**Acceptance Scenarios**:

1. **Given** eine Datei für 2026 und danach die Umstellung von 01.01. auf 01.07., **When** die Vorschau für
   2026/27 angezeigt wird, **Then** erscheint die Warnung mit den Angaben der Datei für 2026, auch mit
   Formatversion und Fälligkeitstag.
2. **Given** dieselbe Lage, **When** ohne Bestätigung eine Datei angefordert wird, **Then** entsteht keine.
3. **Given** die Bestätigung, **Then** entsteht die Datei, und die Bestätigung steht im Sicherheitsereignis.
4. **Given** dieselbe Lage, **When** die Vorschau für 2025/26 angezeigt wird, **Then** erscheint die Warnung
   ebenfalls, weil sich auch 2025/26 mit 2026 überschneidet.

### Edge Cases

- Das Wirtschaftsjahr der früheren Datei endet am Tag vor dem gewählten oder beginnt am Tag danach: keine
  Warnung. Der normale Einzug Jahr für Jahr bleibt ohne Rückfrage.
- Die Jahre haben nur einen Tag gemeinsam: Warnung.
- Mehrere frühere Dateien überschneiden sich, zum Beispiel für 2026 und für 2026/27: Die Warnung nennt alle.
- Der Beginn wird zurückgestellt: Dateien aus der Zwischenzeit zählen ebenso.
- Zwischen Vorschau und Erzeugung entsteht eine überschneidende Datei: Der Server weist die Erzeugung ohne
  Bestätigung ab.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Die Vorschau MUSS vor jeder früheren Datei warnen, deren Wirtschaftsjahr mindestens einen Tag
  mit dem gewählten gemeinsam hat, unabhängig vom heute eingestellten Beginn. Das gilt auch für Dateien, die
  vor diesem Feature erzeugt wurden. Je Datei MUSS sie alle Angaben nach 009 FR-018 zeigen: Zeitpunkt, Person,
  Bezugstag, Formatversion, Fälligkeitstag, Zahl und Summe der Lastschriften.
- **FR-002**: Gibt es eine solche Datei, DARF der Server ohne Bestätigung keine weitere erzeugen. Er
  prüft das bei jeder Erzeugung neu, nicht nur in der Vorschau. Bestätigung und abgewiesener Versuch stehen
  wie bisher im Sicherheitsereignis (009 FR-021).
- **FR-003**: Dateien angrenzender Wirtschaftsjahre ohne gemeinsamen Tag DÜRFEN keine Warnung auslösen.
- **FR-004**: Der Text der Warnung und die Meldung bei fehlender Bestätigung MÜSSEN sagen, dass die frühere
  Datei auch zu einem überschneidenden Wirtschaftsjahr gehören kann.
- **FR-005**: Die Tabelle „Erzeugte Dateien“ MUSS weiter nur die Dateien des Jahres zeigen, das in ihrer
  Überschrift steht. Die Rückfrage an den Administrator (027 FR-023) bleibt unverändert.
- **FR-006**: Beträge, Auswahl der Mandate und Inhalt der Datei DÜRFEN sich nicht ändern. Auch für
  überschneidende Monate gilt der volle Jahresbeitrag (009 FR-015).
- **FR-007**: Rollen, erneute Anmeldung, gespeicherte Angaben je Datei und ihre Aufbewahrung (009 FR-020,
  FR-021) DÜRFEN sich nicht ändern. Die Warnung DARF keine Namen von Versicherungsnehmern, Mandatsnummern oder
  IBANs zeigen. Aufbewahrungsübersicht, Verzeichnis der Verarbeitungstätigkeiten und Sicherheitsinventar
  bleiben deshalb unverändert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Nach einer Umstellung von 01.01. auf 01.07. erscheint bei jedem der beiden wählbaren
  Wirtschaftsjahre, das sich mit einer vorhandenen Datei überschneidet, die Warnung.
- **SC-002**: Keine weitere Datei für einen überschneidenden Zeitraum entsteht ohne Bestätigung.
- **SC-003**: Ohne Umstellung gibt es keine zusätzliche Warnung gegenüber bisher.

## Assumptions

- Angaben früherer Dateien werden drei Jahre aufbewahrt (009). Ältere können sich mit keinem wählbaren Jahr
  überschneiden, weil höchstens das vorige Wirtschaftsjahr wählbar ist (027 FR-018).
- Die Warnung nennt das Wirtschaftsjahr der früheren Datei nicht einzeln. Zeitpunkt und Stand der Datei
  stehen wie bisher dabei.
