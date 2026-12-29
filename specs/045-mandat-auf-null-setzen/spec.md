# Feature Specification: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

**Feature Branch**: `045-mandat-auf-null-setzen`

**Created**: 2026-12-29

**Status**: Umgesetzt

**Issue**: [#94](https://github.com/t08094a/vera-next/issues/94)

**Input**: User description: "Hat ein Mitglied gekündigt, kann die Vertrauensperson das Mandat vorzeitig auf 0,00 € setzen. Geschieht das bis
spätestens Ende Februar, zahlt das Mitglied am Jahresende keinen Mitgliedsbeitrag. Bei Rücknahme der Kündigung gilt wieder die letzte
Version mit allen Positionen."

## Clarifications

### Entscheidungen von Jochen im Issue (2026-12-18 und 2026-12-19)

- Nur gekündigte Mandate lassen sich auf 0,00 € setzen. Es entsteht eine neue Version (Art: Reduzierung), in der alle Positionen gelöscht
  sind (FR-001, FR-003).
- Für die Frist zählt „gültig ab“ dieser Version, bis einschließlich Ende Februar bzw. des eingestellten Stichtags (FR-010).
- Nach der Rücknahme der Kündigung gilt rückwirkend die letzte Version mit allen Positionen; die 0-€-Version bleibt sichtbar und heißt
  „aufgehoben“. Für das Jahr ist wieder der volle Beitrag fällig (FR-013, FR-014).
- Unterschrieben wird vorerst auf Papier, bis #59 umgesetzt ist (FR-008).

### Session 2026-12-29 (`/speckit-clarify`)

- Q: Entfällt der Beitrag bei einer 0-€-Version bis Ende Februar auch, wenn der Erwerber nach einer Hofübergabe gekündigt hat? → A: Ja,
  gleiche Regel für alle (Jochen, 2026-12-29; FR-012).

Festgelegt statt gefragt, weil es aus Entscheidungen oder bestehenden Regeln folgt: „Gültig ab“ liegt wie bei jeder Version nicht in der
Vergangenheit und nicht nach dem Vertragsende (FR-002). Fotos bleiben für die Rücknahme erhalten (FR-009). „Kündigung irrtümlich erfasst“ hebt
die 0-€-Version ebenso auf (FR-015). Ein Beitrag entfällt nach dem Stichtag der Einstellungen, nicht nach einem festen Datum (FR-010).

## Ausgangslage

- Eine Kündigung wirkt zum 31.12. (001 FR-063). Der Beitrag wird im Dezember rückwirkend für das laufende Jahr eingezogen (009), nach der
  höheren Summe aus Bezugstag und Stichtag (027 FR-002). Wer kündigt, zahlt also auch das letzte Jahr voll.
- Ein gekündigtes Mandat lässt sich bis zur Archivierung über „Versicherungsschein aktualisieren“ ändern (020). Man müsste jede Position
  einzeln löschen; ein Beitrag von 0,00 € stünde danach auf der Liste der Mandate ohne Lastschrift (009 FR-016), und nach einer
  Rücknahme der Kündigung wären alle Positionen von Hand neu zu erfassen.
- Eine aufgehobene Version ist in 020 FR-001 und FR-006 vorgesehen, aber noch nicht gebaut.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Mandat auf 0,00 € setzen (Priority: P1)

Ein Mitglied hat gekündigt und will bis zum Vertragsende nicht mehr versichert sein. Die Vertrauensperson wählt auf der Mandatsseite „Auf
0,00 € setzen“, gibt „gültig ab“ an, liest die Folgen und bestätigt. Sie druckt den Versicherungsschein über 0,00 € aus und lässt ihn
unterschreiben.

**Why this priority**: Das ist der Zweck des Features.

**Independent Test**: Ein gekündigtes Mandat mit Positionen und Einzelwerten auf 0,00 € setzen. Es hat eine neue abgeschlossene Version mit
Gesamtsumme 0,00 € ohne Positionen, ein Dokument dazu, und die vorige Version ist unverändert abrufbar.

**Acceptance Scenarios**:

1. **Given** ein gekündigtes Mandat ohne offene Version, **When** die Vertrauensperson es mit „gültig ab“ heute auf 0,00 € setzt, **Then**
   gibt es eine neue abgeschlossene Version der Art „Reduzierung“ ohne Positionen und mit Gesamtsumme 0,00 €, und ihr Versicherungsschein
   nennt, ab wann kein Versicherungsschutz mehr besteht.
2. **Given** der Dialog, **Then** steht dort vor dem Bestätigen, dass ab „gültig ab“ kein Versicherungsschutz mehr besteht und alle
   Positionen aus dem Mandat entfernt werden.
3. **Given** ein nicht gekündigtes oder archiviertes Mandat, **Then** gibt es die Funktion nicht, und der Server weist sie ab.
4. **Given** eine offene Version, **Then** nennt VERA, dass sie zuerst abzuschließen oder zu verwerfen ist, und der Server weist die Funktion ab.
5. **Given** ein auf 0,00 € gesetztes Mandat, **Then** zeigt die Mandatsseite das mit dem Tag, ab dem es gilt, und es lässt sich weder
   eine neue Version noch ein Wechsel des Versicherungsnehmers beginnen, solange die Kündigung gilt.

---

### User Story 2 - Kein Beitrag bis Ende Februar (Priority: P1)

Die Rolle „Lastschrift“ erstellt im Dezember die Einzugsdatei. Mandate, die spätestens am Stichtag auf 0,00 € gesetzt waren, kommen nicht
vor; später gesetzte zahlen voll.

**Why this priority**: Ohne diese Regel hätte das Mitglied keinen Vorteil, und ein Einzug wäre falsch.

**Independent Test**: Je ein Mandat zum 28.02., zum 29.02. eines Schaltjahres und zum 01.03. auf 0,00 € setzen und Vorschau und Datei prüfen.

**Acceptance Scenarios**:

1. **Given** Stichtag Ende Februar und eine 0-€-Version „gültig ab“ 28.02., **When** der Einzug dieses Jahres erstellt wird, **Then** steht
   das Mandat weder in der Datei noch auf der Liste.
2. **Given** dieselbe Version „gültig ab“ 01.03., **Then** ist der Beitrag nach dem Stand vom Stichtag fällig, und der Dialog hat vor dem
   Bestätigen darauf hingewiesen, mit Jahr und Stichtag.
3. **Given** eine Kündigung vom 15.10. zum 31.12. des Folgejahres und eine 0-€-Version „gültig ab“ 15.01., **Then** ist für das Jahr der
   Kündigung der volle Beitrag fällig, auch bei einem rückwirkenden Einzug, und für das Folgejahr keiner.

---

### User Story 3 - Kündigung zurücknehmen (Priority: P1)

Das Mitglied nimmt die Kündigung schriftlich zurück. Die Vertrauensperson erfasst die Rücknahme (030). VERA setzt das Mandat auf die letzte
Version mit allen Positionen zurück.

**Why this priority**: Ohne das Zurücksetzen gingen Positionen, Räume und Fotos verloren.

**Independent Test**: Ein Mandat mit Positionen und Foto kündigen, auf 0,00 € setzen, die Kündigung zurücknehmen und Mandat, Versionen und
Einzug mit einem gleichen, nie gekündigten Mandat vergleichen.

**Acceptance Scenarios**:

1. **Given** Version 3 mit Positionen und Version 4 über 0,00 €, **When** die Kündigung zurückgenommen wird, **Then** gilt wieder Version 3
   ab ihrem „gültig ab“, das Mandat zeigt alle Positionen, Gruppen, Einzelwerte und Fotos, und Version 4 steht als „aufgehoben“ mit Tag und
   Grund in der Übersicht.
2. **Given** dieselbe Rücknahme, **When** der Einzug des Jahres erstellt wird, **Then** ist der volle Beitrag nach Version 3 fällig.
3. **Given** die Nachfrage zur Rücknahme, **Then** nennt sie, dass Version 4 aufgehoben wird, Version 3 rückwirkend gilt und der volle
   Beitrag wieder fällig ist.
4. **Given** die aufgehobene Version 4, **When** der Versicherungsschein aktualisiert wird, **Then** beginnt Version 5 mit dem Stand von
   Version 3, und ihr Vergleich bezieht sich auf Version 3.

---

### User Story 4 - Irrtümer berichtigen (Priority: P2)

Die Vertrauensperson hat die Kündigung beim falschen Mandat erfasst und es auf 0,00 € gesetzt, oder sie hat eine Rücknahme irrtümlich
erfasst.

**Why this priority**: Beide Berichtigungen gibt es seit 030; sie dürfen kein Mandat ohne Positionen oder ohne Kündigung hinterlassen.

**Independent Test**: Beide Funktionen aus 030 an einem auf 0,00 € gesetzten Mandat ausführen.

**Acceptance Scenarios**:

1. **Given** ein auf 0,00 € gesetztes Mandat, **When** „Kündigung irrtümlich erfasst“ bestätigt wird, **Then** gilt wieder die letzte Version
   davor wie bei der Rücknahme, und die 0-€-Version ist aufgehoben.
2. **Given** eine Rücknahme, durch die eine 0-€-Version aufgehoben wurde, **When** „Rücknahme irrtümlich erfasst“ bestätigt wird und es seither
   keine offene oder abgeschlossene Version gibt, **Then** gilt die 0-€-Version wieder ab ihrem „gültig ab“.
3. **Given** dasselbe, aber es gibt schon eine spätere oder offene Version, **Then** gilt nur die Kündigung wieder, die 0-€-Version bleibt
   aufgehoben, und das Mandat lässt sich erneut auf 0,00 € setzen. Die Nachfrage nennt vorher, welcher Fall vorliegt.

### Edge Cases

- „Gültig ab“ liegt in der Zukunft: Bis dahin gilt die vorige Version mit vollem Schutz; die Mandatsseite nennt beides.
- Die vorige Version gilt selbst erst später: „gültig ab“ darf nicht davor liegen (020 FR-005).
- Kündigung des Erwerbers mit sofortiger Wirkung: Der Vertrag ist schon beendet; die Funktion gibt es nicht. Zum Jahresende gibt es sie.
- Die Version mit dem Wechsel ist noch offen und der Erwerber hat gekündigt: Sie ist zuerst abzuschließen (042 FR-016).
- Das Mandat hat schon die Gesamtsumme 0,00 €: Es gibt nichts zu ändern; die Funktion wird nicht angeboten und abgewiesen.
- Ausschluss wegen Nichtzahlung nach dem Setzen auf 0,00 €: möglich, das Mandat ist archiviert, die 0-€-Version gilt weiter.
- Jahreswechsel nach dem Vertragsende: Das Mandat wird archiviert wie jedes gekündigte; eine Rücknahme ist dann nicht mehr möglich.
- „Gültig ab“ versehentlich nach dem Stichtag gewählt: Über „Kündigung irrtümlich erfasst“ lässt sich alles neu erfassen; das
  Kündigungsschreiben ist dann neu abzulegen.
- Zwischen Setzen und Rücknahme geänderte Stammdaten (Anschrift, Konto): Sie bleiben, nur der Versicherungsschein kehrt zurück.
- Eine Erhöhung oder Reduzierung innerhalb der vorigen Versionen: Für den Beitrag zählen sie nach der Rücknahme wieder wie vorher.
- Zwei Fenster setzen auf 0,00 € oder nehmen zurück: Nur die erste Änderung gelingt.
- Mandat aus dem Altsystem ohne abgeschlossene Version: Version 1 ist offen und zuerst abzuschließen.
- Eine schon erzeugte Einzugsdatei ändert sich nicht (034).

## Requirements *(mandatory)*

### Functional Requirements

#### Auf 0,00 € setzen

- **FR-001**: Die zuständige Vertrauensperson MUSS ein eigenes aktives, gekündigtes Mandat ohne offene Version auf 0,00 € setzen können,
  solange der Vertrag noch nicht beendet ist. Bei anderen Mandaten DARF es die Funktion weder in der Oberfläche noch in der Schnittstelle geben.
- **FR-002**: „Gültig ab“ MUSS angegeben werden. Es liegt frühestens heute, nicht vor „gültig ab“ der vorigen geltenden Version, spätestens am
  Vertragsende und höchstens so weit in der Zukunft wie jede Version (020 FR-005, FR-019). Tage gelten nach Europe/Berlin.
- **FR-003**: Das Setzen MUSS in einem Schritt eine abgeschlossene Version erzeugen: ohne Positionen, alle Versicherungssummen 0,00 €, Art
  „Reduzierung“, mit Zusammenfassung wie jede Version. Gebäude, Räume und Gruppen, Name, Bemerkung, „optierend“ und „gewerblich“ bleiben.
- **FR-004**: Vor der ausdrücklichen Bestätigung MUSS VERA deutlich nennen, dass ab „gültig ab“ kein Versicherungsschutz mehr besteht, dass
  alle Positionen aus dem Mandat entfernt werden und dass der Versicherungsschein zu unterschreiben ist.
- **FR-005**: Liegt „gültig ab“ nach dem Stichtag für Reduzierungen des Wirtschaftsjahres, MUSS VERA vor dem Bestätigen mit Jahr und Stichtag
  darauf hinweisen, dass der Beitrag dieses Jahres trotzdem fällig ist; sonst, dass er entfällt. Der Hinweis verhindert nichts.
- **FR-006**: Eine Mindestsumme DARF das Setzen auf 0,00 € nicht verhindern (Ausnahme zu Satzung, 001 Out of Scope).
- **FR-007**: Solange die Kündigung gilt, MÜSSEN Mandatsseite und Versicherungsschein zeigen, dass und ab wann das Mandat auf 0,00 € gesetzt
  ist. Bis zur Rücknahme DÜRFEN weder eine weitere Version noch ein Wechsel des Versicherungsnehmers (042) begonnen werden. Stammdaten
  bleiben änderbar.
- **FR-008**: Zur 0-€-Version MUSS ein Versicherungsschein wie zu jeder Version entstehen (021), mit den Feldern für die Unterschrift und dem
  Satz, ab wann kein Versicherungsschutz mehr besteht. Fehlen Angaben dafür (021 FR-021, 023 FR-007), findet das Setzen nicht statt.
- **FR-009**: Die Fotos der entfernten Positionen MÜSSEN erhalten bleiben, solange das Mandat auf 0,00 € gesetzt ist, damit eine Rücknahme sie
  wieder zeigt. Sie folgen der Aufbewahrung des Mandats (004).

#### Beitrag

- **FR-010**: Gilt die 0-€-Version spätestens am Stichtag des Wirtschaftsjahres (027 FR-002, FR-007) und am Bezugstag, DARF das Mandat für
  dieses Jahr weder in der Einzugsdatei noch auf der Liste der Mandate ohne Lastschrift stehen, mit und ohne Einzugsermächtigung. Ergänzt
  009 FR-016. Gibt es am Stichtag keinen Stand oder liegt er nach dem Bezugstag, zählt nur der Bezugstag (027 FR-003).
- **FR-011**: Gilt sie erst nach dem Stichtag, MUSS der Beitrag nach dem Stand am Stichtag fällig sein (027 FR-002).
- **FR-012**: Dieselbe Regel gilt bei einer Kündigung des Erwerbers nach einer Hofübergabe (042 FR-014): Liegt die 0-€-Version bis zum Stichtag
  vor, zahlt auch der bisherige Versicherungsnehmer nichts.

#### Rücknahme und Berichtigung

- **FR-013**: Mit der Rücknahme der Kündigung (030 FR-001) MUSS die 0-€-Version aufgehoben sein und die letzte Version davor wieder ab ihrem
  ursprünglichen „gültig ab“ gelten: für Mandatsseite, Beitrag, Export, Suche, Überprüfung der Summen und jede weitere Version. Positionen,
  Gruppen, Räume, Gebäude, Einzelwerte und vorhandene Fotos MÜSSEN wieder am Mandat stehen; Stammdaten bleiben auf ihrem aktuellen Stand.
- **FR-014**: Eine aufgehobene Version MUSS mit Inhalt, Zusammenfassung und Dokument einsehbar bleiben, in der Übersicht als „aufgehoben“ mit
  Tag und Grund gekennzeichnet, und DARF für keinen Stichtag zählen. Die Aufhebung ist ein eigener Eintrag; die Version selbst ändert sich nicht
  (020 FR-006). Ihre Nummer wird nicht neu vergeben. In der Historie der Positionen erscheint sie nicht, weil nichts entfernt blieb.
- **FR-015**: „Kündigung irrtümlich erfasst“ (030 FR-006) MUSS eine 0-€-Version auf dieselbe Weise aufheben.
- **FR-016**: „Rücknahme irrtümlich erfasst“ (030 FR-008) MUSS die durch diese Rücknahme aufgehobene 0-€-Version wieder gelten lassen, wenn
  es seither keine offene oder abgeschlossene Version gibt; sonst bleibt sie aufgehoben und nur die Kündigung gilt wieder.
- **FR-017**: Die Nachfragen zu Rücknahme und beiden Berichtigungen MÜSSEN die Folgen für die Versionen und den Beitrag nennen, wenn eine
  0-€-Version betroffen ist.

#### Protokoll, Export, Schutz

- **FR-018**: Das Setzen auf 0,00 € MUSS als eigener Vorgang im Änderungsprotokoll stehen, mit Nummer, „gültig ab“ und allen geänderten Werten;
  Rücknahme und Berichtigungen nennen zusätzlich die aufgehobene oder wieder geltende Version und die geänderten Werte. Änderung und Eintrag
  entstehen zusammen oder gar nicht und zählen einmal zu den Änderungen des Tages (001 FR-056).
- **FR-019**: Der Export (005) MUSS die 0-€-Version wie jede Version enthalten und eine aufgehobene mit dem Tag der Aufhebung kennzeichnen. Die
  neuen Angaben gehören zu den aufbewahrungspflichtigen (004 FR-002).
- **FR-020**: Der Server MUSS alle Angaben prüfen und ungültige ganz abweisen; veraltete Stände ergeben „inzwischen geändert“. Fremde,
  gelöschte und unbekannte Mandate MÜSSEN sich gleich verhalten (001 FR-013). Inhalte DÜRFEN nicht in Logs, Adressen oder im
  Browser-Speicher stehen.

### Key Entities

- **0-€-Version**: abgeschlossene Version ohne Positionen, die zu genau einer Kündigung gehört.
- **Aufhebung**: Nummer der Version, Zeitpunkt und Grund (Rücknahme oder irrtümlich erfasste Kündigung); gehört zum Mandat.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson setzt ein Mandat mit 100 Positionen in unter einer Minute auf 0,00 €.
- **SC-002**: In allen geprüften Fällen bis einschließlich Stichtag erscheint das Mandat in keiner Datei und auf keiner Liste; ab dem Tag danach
  entspricht der Beitrag dem Stand am Stichtag (28.02., 29.02. und 01.03. geprüft).
- **SC-003**: Nach einer Rücknahme stimmen Positionen, Gruppen, Summen, Fotos und Beitrag zu 100 % mit dem Stand vor dem Setzen überein, ohne
  eine einzige neue Eingabe.
- **SC-004**: Keine abgeschlossene Version ändert sich durch Setzen, Rücknahme oder Berichtigung.
- **SC-005**: Jedes Setzen, Aufheben und Wiedergelten steht mit Benutzer und Zeitpunkt im Änderungsprotokoll.

## Assumptions

- Der Stichtag ist die Einstellung aus 027 (Voreinstellung Ende Februar); eine eigene Frist gibt es nicht.
- „Gültig ab“ liegt wie bei jeder Version nicht in der Vergangenheit. Geht ein Wunsch im Februar ein und wird erst im März erfasst, zahlt das
  Mitglied; das ist wie bei jeder Reduzierung (020, 027).
- VERA prüft nicht, ob der Versicherungsschein unterschrieben wurde (bis #59).
- Eine 0-€-Version allein aufzuheben und die Kündigung zu behalten, sieht das Issue nicht vor.
- Keine Mindestsumme ist heute in VERA geprüft; FR-006 bindet ein künftiges Feature.

## Out of Scope

- Unterschrift in VERA (#59), Meldung an die Geschäftsstelle (#78), Einhebegebühr (#88), Ablage des unterschriebenen Scheins (#60).
- Aufheben anderer Versionen als der 0-€-Version.
