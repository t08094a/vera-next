# Feature Specification: Wechsel des Versicherungsnehmers

**Feature Branch**: `042-versicherungsnehmer-wechsel`

**Created**: 2026-12-28

**Status**: Umgesetzt

**Issue**: [#83](https://github.com/t08094a/vera-next/issues/83)

**Input**: User description: "Ein Mandat geht auf einen neuen Versicherungsnehmer über, z. B. bei Hofübergabe an den
Nachfolger oder im Erbfall. Positionen und Historie bleiben erhalten."

## Ausgangslage

- Heute geht ein Wechsel nur über Kündigung und Neuanlage. Dabei gehen Historie, Positionen und Fotos verloren.
- Name und Versicherungsumfang gehören zur Version (020), Anschrift und Bankverbindung ändern sich sofort. Trüge man den
  neuen Versicherungsnehmer einfach ins Formular ein, mischten sich im Beitragseinzug bis zum Abschluss der Version der
  alte Name und das neue Konto.
- Die Kündigung „außerordentlich wegen Todesfalls“ (001 FR-027) hat keine Grundlage: Im Erbfall geht die Versicherung auf
  die Erben über (Satzung § 11), die nur regulär kündigen können.

## Clarifications

### Entscheidungen von Jochen im Issue (2026-12-27)

- Mandatsnummer und „Mitglied seit“ bleiben beim Wechsel gleich (FR-004).
- Den Beitrag für das Jahr des Wechsels zahlt der neue Versicherungsnehmer (FR-013). Kündigt der Erwerber außerordentlich,
  zahlt der bisherige den vollen Jahresbeitrag, auch bei sofortiger Wirkung (FR-014, FR-015).
- Die Daten des bisherigen Versicherungsnehmers bleiben in den älteren Versionen und werden mit dem Mandat gelöscht; eine
  eigene Frist ab dem Wechsel gibt es nicht (FR-020).
- Erben haben kein Sonderkündigungsrecht; die Art „wegen Todesfalls“ entfällt (FR-012).
- Am 2026-12-28 zu #176: Die Berichtigung der Aushändigung gilt auch für den Wechsel (FR-010).

### Session 2026-12-28 (`/speckit-clarify`)

- Q: Welche Mandatsreferenz hat das SEPA-Lastschriftmandat des neuen Versicherungsnehmers? → A: Unverändert die
  Mandatsnummer (Jochen, 2026-12-28); empfohlen war ein Zusatz wie 10001-2 (FR-017).

Festgelegt statt gefragt, weil es aus Entscheidungen oder Gesetz folgt: Der Erwerber kann schon vor dem Abschluss der Version
kündigen (FR-011). Zahler ist je Wirtschaftsjahr genau eine Person (FR-013). Bis zum Abschluss gilt der bisherige (FR-006).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Mandat an den neuen Versicherungsnehmer übertragen (Priority: P1)

Die Vertrauensperson erfährt von einer Hofübergabe. Sie wählt auf der Mandatsseite „Versicherungsnehmer wechseln“, gibt
Grund und Tag des Übergangs an und erfasst Name, Anschrift, Kontakt und gegebenenfalls Bankverbindung des neuen
Versicherungsnehmers. Sie passt bei Bedarf Positionen an, übergibt die Unterlagen und schließt die Version ab.

**Why this priority**: Das ist der Zweck des Features; alles Weitere baut darauf auf.

**Independent Test**: An einem Mandat mit Positionen einen Wechsel erfassen und die Version abschließen. Nummer, „Mitglied
seit“, Positionen und Fotos sind noch da, Version 1 zeigt den bisherigen, Version 2 den neuen Versicherungsnehmer.

**Acceptance Scenarios**:

1. **Given** ein aktives Mandat ohne offene Version, **When** die Vertrauensperson einen Wechsel mit gültigen Angaben
   speichert, **Then** ist die nächste Version in Bearbeitung, das Mandat zeigt den neuen Versicherungsnehmer, und
   Mandatsnummer, „Mitglied seit“, Positionen und Fotos sind unverändert.
2. **Given** eine offene Version ab Version 2, **When** der Wechsel gespeichert wird, **Then** gehört er zu dieser Version,
   und ihre übrigen Änderungen bleiben.
3. **Given** eine offene Version mit Wechsel, **When** sie ohne „Unterlagen ausgehändigt am“ abgeschlossen wird, **Then**
   weist der Server das ab; mit gültigem Datum gelingt es, und das Datum der ersten Aushändigung bleibt.
4. **Given** die abgeschlossene Version, **Then** tragen Versicherungsschein und Versionsübersicht den Hinweis „Wechsel des
   Versicherungsnehmers“; frühere Versionen zeigen weiter den bisherigen.
5. **Given** ein erfasster, noch nicht abgeschlossener Wechsel, **When** die Vertrauensperson ihn zurücknimmt oder die
   Version verwirft, **Then** stehen Name, Anschrift, Kontakt und Bankverbindung des bisherigen wieder am Mandat.
6. **Given** ein abgeschlossener Wechsel, **Then** bietet VERA keinen Widerspruch mehr an, und der Server weist ihn ab.
7. **Given** ein falsches Datum der Aushändigung beim Wechsel, **When** die Vertrauensperson es mit Begründung berichtigt,
   **Then** gilt das neue Datum, das der ersten Aushändigung bleibt.

---

### User Story 2 - Außerordentliche Kündigung nach Hofübergabe (Priority: P2)

Der Erwerber möchte die Versicherung nicht fortführen und kündigt innerhalb der Frist, sofort oder zum Jahresende. Die
Vertrauensperson erfasst die Kündigung mit dem Eingangsdatum; VERA zeigt Vertragsende und Frist.

**Why this priority**: Das Recht steht im Gesetz (§ 96 Abs. 2 VVG); ohne die Kündigungsart wäre das Vertragsende falsch.

**Independent Test**: Nach einer Hofübergabe eine Kündigung am letzten Tag der Frist erfassen und einen Tag danach abgewiesen
bekommen; im Erbfall wird die Art nicht angeboten.

**Acceptance Scenarios**:

1. **Given** eine Hofübergabe am 10.03. und die Voreinstellung 1 Monat, **When** die Kündigung am 10.04. eingeht, **Then**
   endet der Vertrag bei sofortiger Wirkung am 10.04., sonst am 31.12. desselben Jahres; ein Eingang am 11.04. wird
   abgewiesen.
2. **Given** der Erwerber erfuhr erst am 05.05. von der Versicherung, **Then** läuft die Frist bis zum 05.06.
3. **Given** ein Erbfall oder kein Wechsel, **Then** bietet VERA diese Arten nicht an, und der Server weist sie ab. Reguläre
   Kündigungen gelten wie bisher.
4. **Given** irgendein Mandat, **Then** gibt es die Art „außerordentlich wegen Todesfalls“ weder in der Oberfläche noch in
   der Schnittstelle noch im Export.

---

### User Story 3 - Der richtige zahlt den Beitrag (Priority: P2)

Die Rolle „Lastschrift“ erzeugt die Einzugsdatei. VERA zieht vom neuen Versicherungsnehmer ein, bei außerordentlicher
Kündigung des Erwerbers vom bisherigen.

**Why this priority**: Ein Einzug vom falschen Konto ist ein Schaden für das Mitglied und den Verein.

**Independent Test**: Für je ein Mandat mit offenem Wechsel, mit abgeschlossenem Wechsel und mit gekündigtem Wechsel die
Vorschau und die Datei prüfen.

**Acceptance Scenarios**:

1. **Given** ein abgeschlossener Wechsel im Wirtschaftsjahr, **When** die Datei für dieses Jahr erzeugt wird, **Then** steht
   der neue Versicherungsnehmer mit seinem Konto und seinem SEPA-Lastschriftmandat darin.
2. **Given** derselbe Wechsel, **When** eine Datei für ein früheres Wirtschaftsjahr erzeugt wird, **Then** steht der
   bisherige darin.
3. **Given** ein erfasster, noch nicht abgeschlossener Wechsel, **Then** zahlt weiter der bisherige.
4. **Given** eine außerordentliche Kündigung des Erwerbers mit sofortiger Wirkung am 10.04., **When** die Datei zum Bezugstag
   01.12. desselben Jahres erzeugt wird, **Then** steht der bisherige mit dem vollen Jahresbeitrag darin.

---

### User Story 4 - Frist für die Sonderkündigung pflegen (Priority: P3)

Ein Administrator legt fest, wie viele Monate der Erwerber für die außerordentliche Kündigung hat, mit dem Tag, ab dem das
gilt.

**Why this priority**: Die gesetzliche Voreinstellung genügt; geändert wird sie nur bei einer großzügigeren Satzung.

**Independent Test**: Einen Eintrag „ab 01.07.: 2 Monate“ speichern; für frühere Übergänge gilt weiter 1 Monat.

**Acceptance Scenarios**:

1. **Given** die Einstellungen, **When** der Administrator 0 Monate speichert, **Then** weist der Server das ab (§ 98 VVG).
2. **Given** ein Eintrag mit späterem Beginn, **Then** zählt für jede Frist der Eintrag, der an ihrem ersten Tag gilt.

### Edge Cases

- Version 1 ist noch offen: Es gibt noch keinen Versicherungsschein; der Name lässt sich im Formular ändern, einen Wechsel
  gibt es nicht.
- Vater und Sohn heißen gleich, die Summen bleiben gleich: Die Version lässt sich trotzdem abschließen.
- Ein Mandat aus dem Altsystem ohne erste Aushändigung: Der Wechsel verlangt eine Aushändigung, die erste bleibt leer.
- Falsche Angaben vor dem Abschluss: Der Wechsel lässt sich erneut speichern; bisheriger bleibt, wer es vor dem ersten
  Speichern war.
- Mehrere Wechsel nacheinander (Erbfall, dann Hofübergabe): je Version einer; jeder darf nicht vor dem vorigen liegen.
- Der Erwerber kündigt, bevor die Version mit dem Wechsel abgeschlossen ist: Das ist möglich. Danach lassen sich der Wechsel
  erst wieder ändern und die Version erst wieder verwerfen, wenn die Kündigung zurückgenommen oder entfernt ist.
- Kündigung schon vor der Hofübergabe: Der Wechsel ist möglich, die Kündigung bleibt. Für eine sofortige Kündigung des
  Erwerbers muss die frühere erst zurückgenommen werden.
- Die Frist beginnt am 31.01.: Sie endet am letzten Tag des Februars. Der letzte Tag zählt auch am Wochenende oder Feiertag.
- Mehrere Erben: Die Erbengemeinschaft steht im Feld Firma.
- Zwei Fenster ändern dasselbe Mandat: Nur die erste Änderung gelingt.
- SEPA-Formular (041) nach einem Wechsel: Zu jeder Version zeigt es die zuletzt gespeicherten Angaben ihres Versicherungsnehmers,
  nie das Konto des anderen. Hat dieser keine Einzugsermächtigung (mehr), entfällt es.
- Überprüfung der Summen (040): Der Abschluss der Version mit dem Wechsel beginnt die Frist neu, wie jeder Abschluss.
- Der Abschluss nennt einen späteren Tag bei „gültig ab“: Bis dahin gelten Schein und Angaben des bisherigen, den Beitrag des
  Jahres zahlt trotzdem der neue.

## Requirements *(mandatory)*

### Functional Requirements

#### Wechsel erfassen

- **FR-001**: Die zuständige Vertrauensperson MUSS bei einem eigenen aktiven Mandat mit abgeschlossener Version 1 einen Wechsel
  erfassen können: Grund (Hofübergabe oder Erbfall), Tag des Übergangs, bei Hofübergabe optional den Tag, an dem der Erwerber
  von der Versicherung erfuhr, sowie Name, Anschrift, Kontakt, Einzugsermächtigung und Bankverbindung des neuen
  Versicherungsnehmers. Für die Angaben zur Person gelten die Regeln der Anlage (001 FR-015, 028 FR-022, 007).
- **FR-002**: Der Tag des Übergangs DARF weder in der Zukunft noch vor „gültig ab“ des Mandats oder dem vorigen Wechsel liegen.
  Der Tag der Kenntnis DARF nicht vor dem Übergang und nicht in der Zukunft liegen und nur bei Hofübergabe angegeben werden.
- **FR-003**: Ein Wechsel MUSS zu einer Version ab Version 2 gehören. Ist keine offen, öffnet das Speichern die nächste. Je
  Version gibt es höchstens einen; erneutes Speichern ersetzt ihn.
  *(ergänzt durch [045 FR-007](../045-mandat-auf-null-setzen/spec.md): nicht, solange das Mandat auf 0,00 € gesetzt ist.)*
- **FR-004**: Mandatsnummer, „Mitglied seit“, „gültig ab“ des Mandats, Positionen, Gruppen, Fotos, Bemerkungen, Schreiben und
  Historie MÜSSEN erhalten bleiben. Positionen MÜSSEN sich in derselben Version anpassen lassen.
- **FR-005**: Bankverbindung und Einzugsermächtigung des bisherigen DÜRFEN nicht auf den neuen übergehen; das Formular füllt sie
  nicht vor und weist auf ein neues SEPA-Lastschriftmandat hin.
- **FR-006**: Bis zum Abschluss MUSS der bisherige Versicherungsnehmer mit allen seinen Angaben für Beitragseinzug und Export
  gelten. Der Wechsel MUSS sich bis dahin zurücknehmen lassen; Zurücknehmen und Verwerfen der Version stellen Name, Anschrift,
  Kontakt, Einzugsermächtigung und Bankverbindung wieder her. Steht in der offenen Version schon ein anderer Name als in der
  letzten abgeschlossenen, MUSS der Server den Wechsel abweisen, bis der bisherige wieder eingetragen oder die Version abgeschlossen
  ist; sonst gälte der Nachfolger als bisheriger.

#### Version, Aushändigung und Widerspruch

- **FR-007**: Versicherungsschein, Versionsübersicht und Zusammenfassung der Version MÜSSEN den Hinweis „Wechsel des
  Versicherungsnehmers“ tragen, zusätzlich zur Art der Version (020 FR-009). Der Versicherungsschein nennt den Grund nicht.
  Eine Version mit Wechsel MUSS sich auch ohne weitere Änderung abschließen lassen.
- **FR-008**: Beim Abschluss einer Version mit Wechsel MUSS „Unterlagen ausgehändigt am“ angegeben werden, nach denselben Regeln
  wie bei Version 1 (033 FR-007). Das Datum der ersten Aushändigung bleibt.
- **FR-009**: Nach dem Abschluss eines Wechsels DARF kein Widerspruch erfasst werden können (ergänzt 001 FR-068).
- **FR-010**: Das Datum der Aushändigung eines Wechsels MUSS sich wie das erste berichtigen lassen (039 FR-014), bezogen auf den
  Tag des Abschlusses seiner Version, auch bei gekündigten und archivierten Mandaten.

#### Kündigung

- **FR-011**: Nach einer Hofübergabe MUSS eine außerordentliche Kündigung des Erwerbers mit sofortiger Wirkung (Vertragsende ist
  der Tag des Eingangs) oder zum Jahresende (31.12. des Eingangsjahres) erfassbar sein. Der Eingang MUSS zwischen dem Übergang
  und dem Ende der Frist liegen und DARF nicht in der Zukunft liegen. Die Frist beginnt mit dem Übergang oder, falls erfasst, mit
  dem Tag der Kenntnis. Maßgeblich ist der letzte Wechsel, auch wenn seine Version noch offen ist. Schreiben und Rücknahme (030)
  gelten wie bei der regulären Kündigung.
- **FR-012**: Die Kündigungsart „außerordentlich wegen Todesfalls“ MUSS in Oberfläche, Schnittstelle und Export entfallen. Schon
  gespeicherte Kündigungen dieser Art gelten mit ihrem Vertragsende als reguläre. Ändert 001 FR-027 und FR-063 sowie 030.
- **FR-016**: Solange eine Kündigung des Erwerbers gilt, DÜRFEN der letzte Wechsel weder geändert noch zurückgenommen und eine offene
  Version mit ihm nicht verworfen werden, und weder ein weiterer Wechsel noch ein Ausschluss wegen Nichtzahlung DARF erfasst werden. Abschließen bleibt
  möglich. Eine zurückgenommene Kündigung DARF nur für denselben Wechsel wieder aufleben. Ändert 001 FR-069.

#### Beitrag

- **FR-013**: Zahler eines Wirtschaftsjahres MUSS sein, wer nach allen abgeschlossenen Wechseln mit Übergang bis zum letzten Tag
  dieses Jahres Versicherungsnehmer ist. Name, Anschrift und Bankverbindung in Datei und Liste MÜSSEN von derselben Person sein.
  Ändert 027 FR-020.
- **FR-014**: Gilt eine außerordentliche Kündigung des Erwerbers, MUSS der bisherige Versicherungsnehmer Zahler bleiben, für das
  Jahr des Wechsels und jedes spätere bis zum Vertragsende. Die Einzugsermächtigung des bisherigen MUSS sich ab dem Erfassen des
  Wechsels jederzeit widerrufen lassen, auch bei aktivem Mandat, weil er auch für frühere Jahre und bis zum Abschluss zahlt
  (ergänzt 027 FR-024).
  *(ergänzt durch [045 FR-012](../045-mandat-auf-null-setzen/spec.md): Ist das Mandat spätestens am Stichtag auf 0,00 € gesetzt, zahlt
  auch er für dieses Jahr nichts.)*
- **FR-015**: Endete der Vertrag durch eine außerordentliche Kündigung des Erwerbers im Wirtschaftsjahr vor dem Bezugstag, MUSS das
  Mandat trotzdem mit dem vollen Jahresbeitrag enthalten sein; statt des Bezugstags zählt der Tag des Vertragsendes.
- **FR-017**: Das SEPA-Lastschriftmandat des neuen Versicherungsnehmers behält als Mandatsreferenz die Mandatsnummer (009
  FR-014). Datum der Unterschrift MUSS für ihn der Tag des Abschlusses der Version mit dem Wechsel sein. Folge: Bisheriger und neuer
  Zahler sind in der Einzugsdatei nur an Name, Konto und Unterschriftsdatum zu unterscheiden.

#### Einstellung, Protokoll, Schutz

- **FR-018**: Administratoren MÜSSEN die Frist in ganzen Monaten mit dem ersten Tag ihrer Gültigkeit pflegen können, nach denselben
  Regeln wie die Einstellung zur Aushändigung (033 FR-010). Voreinstellung ist 1 Monat, kürzer DARF nicht einstellbar sein;
  technische Obergrenze sind 12 Monate. Maßgeblich ist der Eintrag am ersten Tag der Frist.
- **FR-019**: Erfassen, Ändern und Zurücknehmen eines Wechsels MÜSSEN mit Benutzer, Zeitpunkt und altem und neuem Wert im
  Änderungsprotokoll stehen, zusammen mit der Änderung oder gar nicht, und zu den Änderungen des Tages zählen. Der Export für die
  Finanzbehörde MUSS Wechsel mit Grund, Übergang und altem und neuem Namen enthalten, aber keine Aushändigung.
- **FR-020**: Die Angaben des bisherigen Versicherungsnehmers MÜSSEN mit dem Mandat nach 004 gekürzt und gelöscht werden, ohne
  eigene Frist. Beim Kürzen entfallen auch seine Kontaktdaten und die Aushändigung des Wechsels.
- **FR-021**: Der Server MUSS alle Angaben prüfen und ungültige ganz abweisen. Fremde, gelöschte und unbekannte Mandate MÜSSEN sich
  gleich verhalten (001 FR-013). Grund, Daten und Angaben zur Person DÜRFEN weder in Logs, Adressen und Sicherheitsereignissen
  noch im Browser-Speicher stehen; der Grund liegt nur verschlüsselt in der Datenbank.

### Key Entities

- **Wechsel**: Nummer der Version, Grund, Übergang, Kenntnis, Aushändigung und die Angaben des bisherigen Versicherungsnehmers;
  Teil des Mandatsinhalts.
- **Kündigung des Erwerbers**: Kündigung (030) mit der Art „sofort“ oder „zum Jahresende“.
- **Frist der Sonderkündigung**: Einstellung des Vereins mit Gültigkeitsbeginn.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson erfasst einen Wechsel in unter 5 Minuten, ohne eine Position neu einzugeben.
- **SC-002**: Nach 100 % der Wechsel sind Mandatsnummer, „Mitglied seit“, Positionen und Fotos unverändert.
- **SC-003**: In keiner Einzugsdatei stehen Name und Konto verschiedener Personen in einer Lastschrift, und jedes Mandat hat genau
  einen Zahler.
- **SC-004**: Jede Kündigung des Erwerbers außerhalb der Frist wird abgewiesen, jede innerhalb angenommen (Grenztage geprüft).
- **SC-005**: Jeder Wechsel steht mit Benutzer und Zeitpunkt im Änderungsprotokoll.

## Assumptions

- Der Tag des Übergangs ist der Tag des Eigentumsübergangs bzw. der Todestag; die Vertrauensperson trägt ihn ein, VERA kann ihn
  nicht prüfen.
- Ein Wechsel wird erst nach dem Übergang erfasst.
- Der Erwerber kann kündigen, ohne Unterlagen bekommen zu haben; deshalb genügt der erfasste Wechsel (FR-011).
- § 193 BGB (Fristende am Wochenende oder Feiertag) bildet VERA wie beim Widerspruch nicht ab.
- Das Ende der Versicherungsperiode ist der 31.12., wie bei jeder Kündigung.
- Einzüge, die vor dem Wechsel schon erzeugt wurden, korrigiert VERA nicht; die Warnung vor einer weiteren Datei (034) bleibt.
- Es genügt die normale Anmeldung. Die Eingaben des Wechsels werden nicht als Entwurf gesichert; das Formular warnt beim Verlassen.
- Gespeicherte Todesfall-Kündigungen gibt es nur in Testdaten; VERA ist noch nicht im Echtbetrieb.

## Out of Scope

- Unterschrift der neuen Unterlagen (#59), Erzeugen der Anlagen (#72) und Meldung an die Geschäftsstelle (#78, umgesetzt mit 046).
- Kündigung durch den Verein nach einer Hofübergabe (docs/data-retention.md, K3).
- Teilung eines Hofs auf mehrere Mandate und Wechsel der Vertrauensperson (#75).
- Anteiliger Beitrag bei Vertragsende im Jahr (Hinweis zu § 39 VVG im Issue).
