# Feature Specification: „Sonstige“ Positionen vorschlagen und auswerten

**Feature Branch**: `b-/project-thread-8b4dhu`

**Created**: 2026-12-29

**Status**: Draft

**Issue**: [#90](https://github.com/t08094a/vera-next/issues/90)

**Input**: User description: "Freie Positionen einmalig für ein Mandat anlegen oder zur Aufnahme in die Auswahllisten vorschlagen;
Vorschläge annehmen, zusammenführen oder ablehnen; Auswertung aller freien Positionen über alle Mandate; Abgleich mit bestehenden oder
neuen Vorlagen."

## Ausgangslage

- Seit 037 wählt die Vertrauensperson Positionen aus Vorlagen. Was dort fehlt, trägt sie als freie Position ein; im Altsystem hieß das
  „Sonstiges“. Eine freie Position gilt nur für ihr Mandat. Das bleibt so.
- Fehlt eine Vorlage, erfährt das niemand. Den Katalog pflegen Administratoren (037 FR-012), die keine Mandate sehen.
- 037 hat Vorschläge und den Abgleich freier Positionen ausdrücklich diesem Feature überlassen.
- Seit 046 gibt es die Rollen „Geschäftsführer“ und „Schreibkraft“. Beide sehen den Versicherungsschein, aber keine einzelnen Positionen.

**Freie Position** heißt hier: eine Position unter den Summen 1 bis 4 ohne Vorlage und ohne Zuordnung nach diesem Feature.

## Clarifications

### Session 2026-12-29 (`/speckit-clarify`)

- Q: Wer entscheidet über Vorschläge und sieht die Auswertung? → A: Geschäftsführer und Administratoren; wer zuerst entscheidet, zählt.
  Damit sehen auch Administratoren Titel und Beträge aus Mandaten (FR-005, FR-013).
- Q: Zeigt die Auswertung, aus welchem Mandat eine Position stammt? → A: Nein, nur Titel, Summe, Gruppenart, Häufigkeit und Beträge
  (FR-016).
- Q: Ändert der Abgleich den Titel auf dem Versicherungsschein oder erzeugt er eine neue Version? → A: Nein, die Zuordnung
  verknüpft nur (FR-018).

## User Scenarios & Testing _(mandatory)_

### User Story 1 - Freie Position für alle vorschlagen (Priority: P1)

Eine Vertrauensperson nimmt einen Melkroboter auf, den die Auswahlliste nicht kennt. Sie trägt ihn als freie Position ein und setzt den
Haken „Für alle vorschlagen“. Ohne den Haken bleibt die Position eine einmalige Angabe in diesem Mandat.

**Why this priority**: Ohne Vorschläge erfährt niemand, was in den Auswahllisten fehlt.

**Independent Test**: Freie Position einmal mit und einmal ohne Haken anlegen; nur die erste erscheint unter „Meine Vorschläge“ und bei
den offenen Vorschlägen.

**Acceptance Scenarios**:

1. **Given** das Formular einer freien Position, **When** sie mit dem Haken gespeichert wird, **Then** ist die Position wie jede andere
   angelegt, und es gibt einen offenen Vorschlag mit Titel, Summe, Gruppenart, Positionsart und Eigenschaften.
2. **Given** dasselbe ohne Haken, **Then** entsteht kein Vorschlag.
3. **Given** eine gewählte Vorlage, **Then** gibt es den Haken nicht, und der Server weist einen Vorschlag dazu ab.
4. **Given** eine schon gespeicherte freie Position in einer offenen Version, **When** sie bearbeitet und der Haken gesetzt wird,
   **Then** entsteht der Vorschlag; gibt es zu ihr schon einen offenen, zeigt das Formular das statt des Hakens.
5. **Given** ein offener eigener Vorschlag, **When** die Vertrauensperson ihn zurückzieht, **Then** ist er gelöscht; die Position bleibt.
6. **Given** das Speichern der Position scheitert, **Then** gibt es keinen Vorschlag; scheitert der Vorschlag, ist auch die Position
   nicht gespeichert.

---

### User Story 2 - Über Vorschläge entscheiden (Priority: P1)

Der Geschäftsführer sieht im Menü, dass zwei Vorschläge offen sind. Den Melkroboter nimmt er mit geändertem Titel an; ab sofort steht er
in der Auswahlliste aller. „Güllefaß 8 cbm“ führt er mit der Vorlage „Güllefass“ zusammen. Einen dritten lehnt er mit Begründung ab.
Die Vertrauenspersonen sehen nach der Anmeldung, wie entschieden wurde.

**Why this priority**: Erst die Entscheidung bringt den Vorschlag zu allen.

**Independent Test**: Drei Vorschläge annehmen, zusammenführen und ablehnen; Auswahlliste einer zweiten Vertrauensperson und Hinweis der
ersten prüfen.

**Acceptance Scenarios**:

1. **Given** ein offener Vorschlag, **When** er mit oder ohne Änderungen angenommen wird, **Then** steht die Vorlage beim nächsten Öffnen
   des Formulars in der Auswahlliste jeder Vertrauensperson, und die vorgeschlagene Position ist ihr zugeordnet.
2. **Given** eine gültige Vorlage mit gleichem Titel, gleicher Summe und Gruppe, **When** der Vorschlag angenommen werden soll, **Then**
   wird das abgelehnt und das Zusammenführen angeboten.
3. **Given** ein offener Vorschlag, **When** er mit einer vorhandenen Vorlage zusammengeführt wird, **Then** entsteht keine neue Vorlage,
   und die Position ist der vorhandenen zugeordnet.
4. **Given** ein offener Vorschlag, **When** er ohne Begründung abgelehnt werden soll, **Then** weist VERA das ab; mit Begründung ist er
   abgelehnt, und die Position bleibt frei.
5. **Given** ein entschiedener Vorschlag, **When** die Vertrauensperson ihre Mandatsliste öffnet, **Then** sieht sie einen Hinweis; unter
   „Meine Vorschläge“ stehen Ergebnis, Titel der Vorlage und gegebenenfalls die Begründung. Danach verschwindet der Hinweis.
6. **Given** zwei Personen entscheiden gleichzeitig, **Then** zählt die erste Entscheidung; die zweite wird mit Hinweis abgewiesen.
7. **Given** ein Konto ohne das Recht dazu, **Then** sieht es keine fremden Vorschläge und kann nicht entscheiden.

---

### User Story 3 - Alle „Sonstigen“ auswerten (Priority: P2)

Der Geschäftsführer will wissen, was über alle Mandate hinweg häufig frei eingetragen wird. Die Auswertung zeigt je Bezeichnung Summe,
Gruppe, Häufigkeit und Beträge. „Güllefass“, „Guellefass“ und „Güllefaß“ stehen in einer Zeile, „Gülefass“ direkt daneben als ähnlich.

**Why this priority**: Zeigt, welche Vorlagen fehlen, auch wenn niemand sie vorschlägt; die Vorschläge funktionieren ohne sie.

**Independent Test**: Künstliche Mandate mehrerer Vertrauenspersonen mit gleichen, ähnlichen und verschiedenen freien Positionen anlegen
und Zeilen, Häufigkeit und Beträge nachrechnen.

**Acceptance Scenarios**:

1. **Given** freie Positionen in Mandaten mehrerer Vertrauenspersonen, **When** die Auswertung geöffnet wird, **Then** steht je Summe,
   Gruppenart und Bezeichnung eine Zeile mit Häufigkeit, Gesamtbetrag, kleinstem und größtem Betrag.
2. **Given** Bezeichnungen, die sich nur in Groß- und Kleinschreibung, Umlauten, Akzenten, Satz- oder Leerzeichen unterscheiden,
   **Then** bilden sie eine Zeile mit der häufigsten Schreibweise.
3. **Given** Bezeichnungen derselben Summe mit einem Tippfehler oder anderer Wortfolge, **Then** stehen ihre Zeilen als „ähnlich“
   beieinander.
4. **Given** Positionen mit Vorlage oder Zuordnung, **Then** zählen sie nicht mit.
5. **Given** die Auswertung, **Then** nennt sie weder Mandat, Versicherungsnehmer noch Vertrauensperson und keine Bemerkungen,
   Beschreibungen, Kennzeichen oder Fotos.

---

### User Story 4 - Freie Positionen einer Vorlage zuordnen (Priority: P2)

Aus der Auswertung wählt der Geschäftsführer „Güllefass“ und „Gülefass“ und ordnet beide der Vorlage „Güllefass“ zu. Für „Holzspalter“
legt er dabei eine neue Vorlage an. Die Positionen gehören danach zur Vorlage und verschwinden aus der Auswertung.

**Why this priority**: Räumt den Bestand auf; setzt die Auswertung voraus.

**Independent Test**: Zwei Zeilen zuordnen; Mandate, Summen, Versionen, Beträge, Anzahl und Fotos vorher und nachher vergleichen.

**Acceptance Scenarios**:

1. **Given** eine oder mehrere Zeilen derselben Summe, **When** sie einer gültigen Vorlage dieser Summe zugeordnet werden, **Then** sind
   alle ihre Positionen verknüpft, VERA nennt die Anzahl, und die Zeilen verschwinden aus den freien.
2. **Given** keine passende Vorlage, **When** beim Zuordnen eine neue angelegt wird, **Then** entstehen Vorlage und Zuordnung gemeinsam
   oder gar nicht.
3. **Given** eine Zuordnung, **Then** sind Titel, Betrag, Anzahl, Fotos, Summen und Versionen der Mandate unverändert, und ein gerade
   offenes Formular der Vertrauensperson lässt sich speichern.
4. **Given** eine zugeordnete Position, **When** die Vertrauensperson sie öffnet, **Then** nennt das Formular die Vorlage.
5. **Given** eine falsche Zuordnung, **When** sie unter „Zugeordnet“ aufgehoben wird, **Then** sind die Positionen wieder frei.

### Edge Cases

- Die Position wird nach dem Vorschlag geändert: Der Vorschlag bleibt, wie er abgeschickt wurde.
- Position oder Mandat sind bei der Annahme gelöscht: Die Vorlage entsteht, eine Zuordnung entfällt ohne Fehler.
- Die Vorlage bekommt bei der Annahme eine andere Summe, oder die Position steht inzwischen in einer anderen: Auch dann entfällt die Zuordnung.
- Die Position wurde seit dem Vorschlag schon über die Auswertung zugeordnet: Die Entscheidung ersetzt die Zuordnung.
- Eine offene Version wird verworfen oder ein Element zurückgesetzt (020), auch wenn die Position darin schon entfernt war: Die Zuordnung
  gilt wieder.
- Während der Auswertung wird eine Position geändert oder kommt dazu: Beim Zuordnen zählt der Stand dieses Moments. Gibt es zu einer
  gewählten Zeile keine freie Position mehr, sagt VERA das und ordnet nichts zu.
- Die Vorlage wird zurückgezogen, während jemand ihr zuordnet: Das Zuordnen wird abgewiesen.
- Eine Vorlage wird später geändert oder zurückgezogen: Zugeordnete Positionen bleiben, wie sie sind (037 FR-013).
- Ein abgelehnter Vorschlag wird erneut vorgeschlagen: erlaubt.
- Wer entscheidet, ist selbst Vertrauensperson und hat vorgeschlagen: erlaubt; Verlauf und Protokoll nennen ihn.
- Ein Mandat lässt sich nicht entschlüsseln: Die Auswertung nennt die Zahl der fehlenden Mandate und zeigt die übrigen.
- Der Titel enthält einen Namen („Traktor von Max Muster“): Der Vorschlag weist vorher darauf hin, keine Namen einzutragen. In der
  Auswertung ist der Titel lesbar; das ist ein benanntes Restrisiko.
- Es gibt noch keine Person mit dem Recht zu entscheiden: Vorschläge bleiben offen und warten (Ende: FR-026).
- Der Katalog ist voll (2.000 Vorlagen): Annahme und neue Vorlage werden abgewiesen, Zusammenführen geht.

## Requirements _(mandatory)_

### Functional Requirements

#### Vorschlagen

- **FR-001**: Eine Vertrauensperson MUSS eine freie Position beim Anlegen oder Bearbeiten „für alle vorschlagen“ können. Ohne diese Wahl
  bleibt sie einmalig. Position und Vorschlag entstehen gemeinsam oder gar nicht.
- **FR-002**: Ein Vorschlag DARF nur enthalten, was eine Vorlage hat (037 FR-001): Titel, Summe, Gruppenart, Positionsart und vorbelegte
  Eigenschaften. Betrag, Anzahl, Bemerkungen, Beschreibung, Hersteller, Kennzeichen und Fotos DARF er nicht enthalten. Das Formular MUSS
  sagen, wer den Titel liest, und darauf hinweisen, keine Namen einzutragen.
- **FR-003**: Für Vorschläge gelten die Regeln der Vorlagen (037 FR-002). Zu einer Position DARF es höchstens einen offenen geben, zu
  Positionen mit Vorlage oder Zuordnung keinen. Je Konto sind höchstens 50 Vorschläge am Tag möglich (feste Schutzgrenze).
- **FR-004**: Die Vertrauensperson MUSS ihre eigenen Vorschläge mit Stand sehen und einen offenen zurückziehen können. Ein
  zurückgezogener wird gelöscht. Fremde Vorschläge DARF sie nicht sehen.

#### Entscheiden

- **FR-005**: Nur Konten mit der Rolle „Geschäftsführer“ oder „Administrator“, vollständiger Anmeldung und Freigabe DÜRFEN offene und entschiedene Vorschläge
  lesen und entscheiden. Sie sehen, wer vorgeschlagen hat. Die Schreibkraft DARF das nicht. Die übrige Pflege des
  Katalogs bleibt bei Administratoren (037 FR-012).
- **FR-006**: Ein offener Vorschlag MUSS sich annehmen lassen, wahlweise mit geänderten Angaben. Es gelten alle Regeln für neue Vorlagen
  (037 FR-001 bis FR-004).
- **FR-007**: Ein offener Vorschlag MUSS sich mit einer gültigen Vorlage zusammenführen lassen.
- **FR-008**: Ein offener Vorschlag MUSS sich ablehnen lassen, nur mit Begründung (1 bis 500 Zeichen, ohne Steuer- und Richtungszeichen).
- **FR-009**: Annahme und Zusammenführen MÜSSEN gemeinsam mit der Entscheidung die vorgeschlagene Position der Vorlage zuordnen, wenn es sie noch gibt, sie frei oder
  zugeordnet ist und zur Summe der Vorlage gehört.
- **FR-010**: Eine Entscheidung ist endgültig. Bei gleichzeitigen Entscheidungen DARF nur eine gelten.
- **FR-011**: Die vorschlagende Vertrauensperson MUSS über ihrer Mandatsliste sehen, dass entschieden wurde, bis sie „Meine Vorschläge“
  geöffnet hat. Sie sieht die Entscheidung, nicht die Person. Andere Benachrichtigungen gibt es nicht.
- **FR-012**: Das Menü MUSS die Zahl offener Vorschläge denen zeigen, die entscheiden dürfen.

#### Auswerten

- **FR-013**: Wer entscheiden darf (FR-005), MUSS alle freien Positionen der laufenden Mandate auswerten können: aktive und gekündigte bis
  zum Vertragsende, im heutigen Stand einschließlich offener Versionen. Archivierte, gekürzte, eingeschränkte und gelöschte Mandate
  zählen nicht.
- **FR-014**: Die Auswertung MUSS je Summe, Gruppenart und Bezeichnung eine Zeile zeigen, mit Häufigkeit (Zahl der Positionen),
  Gesamtbetrag, kleinstem und größtem Betrag einer Position (Betrag mal Anzahl), häufigste zuerst.
- **FR-015**: Bezeichnungen, die ohne Groß- und Kleinschreibung, Umlautschreibweise, Akzente, Satz- und Leerzeichen gleich sind, MÜSSEN
  eine Zeile bilden. Als ähnlich gelten Zeilen derselben Summe mit denselben Wörtern in anderer Folge oder mit Tippfehlern (ein
  abweichendes Zeichen ab 5, zwei ab 9 Zeichen); sie MÜSSEN erkennbar beieinander stehen. Gezeigt werden höchstens 1.000 Zeilen
  (feste Schutzgrenze); VERA sagt, wenn es mehr gibt.
- **FR-016**: Die Auswertung DARF nur Titel, Summe, Gruppenart, Häufigkeit und Beträge ausliefern, keinen Hinweis auf Mandat,
  Versicherungsnehmer oder Vertrauensperson.

#### Zuordnen

- **FR-017**: Aus der Auswertung MÜSSEN sich eine oder mehrere Zeilen (höchstens 100) einer Summe einer gültigen Vorlage dieser Summe
  zuordnen lassen, auch einer dabei neu angelegten.
- **FR-018**: Eine Zuordnung DARF weder das Mandat noch seine Versionen, den Versicherungsschein oder Titel, Betrag, Anzahl, Fotos und
  Summen ändern und kein offenes Formular ungültig machen.
- **FR-019**: Das Formular einer zugeordneten Position MUSS den heutigen Titel der Vorlage nennen, wie bei 037 FR-010.
- **FR-020**: Zuordnungen MÜSSEN sich unter „Zugeordnet“ in derselben Form ansehen (Zeilen mit Vorlage) und je Zeile aufheben lassen.
- **FR-021**: Der Vollexport (005) MUSS die zugeordnete Vorlage nennen, der Export an die Finanzbehörde nicht (037 FR-011).

#### Protokoll, Schutz und Löschung

- **FR-022**: Jede Entscheidung, Zuordnung und Aufhebung MUSS mit Zeitpunkt und Person im Verlauf des Katalogs stehen (037 FR-014,
  731 Tage) und ein Sicherheitsereignis ohne Titel und Begründung erzeugen, gemeinsam mit der Änderung oder gar nicht. Bei Zuordnungen
  nennt der Verlauf Vorlage und Anzahl, bei Ablehnungen nur die Tatsache; Titel freier Positionen und Begründungen nennt er nie.
- **FR-023**: Jede Auswertung MUSS vor der Ausgabe protokolliert werden, mit Konto und Zahl der ausgewerteten Mandate; gelingt das nicht,
  gibt es keine Daten (ADR 0007).
- **FR-024**: Der Server MUSS alle Eingaben gegen feste Listen, Längen und erlaubte Zeichen prüfen. Unbekannte und fremde Vorschläge
  MÜSSEN sich gleich verhalten. Auswertungen sind auf 60 je 10 Minuten, Entscheidungen und Zuordnungen zusammen mit der Pflege auf
  500 je Tag und Konto begrenzt (feste Schutzgrenzen).
- **FR-025**: Titel, Begründungen und Beträge DÜRFEN weder in Logs, Adressen und Sicherheitsereignissen noch im Browser-Speicher stehen.
- **FR-026**: Entschiedene Vorschläge MÜSSEN 731 Tage nach der Entscheidung gelöscht werden, offene 731 Tage nach dem Absenden. Eine Zuordnung MUSS spätestens einen Tag
  nach Kürzung oder Löschung ihres Mandats (004) gelöscht sein.

### Key Entities

- **Vorschlag**: Angaben einer Vorlage, vorschlagendes Konto, Verweis auf Mandat und Position, Zeitpunkt, Stand (offen, angenommen,
  zusammengeführt, abgelehnt), Entscheidung mit Person, Zeitpunkt, Vorlage oder Begründung, ob die Vertrauensperson sie gesehen hat.
- **Zuordnung**: Verweis von einer Position auf eine Vorlage, mit Zeitpunkt. Enthält keine Angaben aus dem Mandat.
- **Zeile der Auswertung**: berechnet, nie gespeichert.
- **Vorlage** (037): unverändert.

## Success Criteria _(mandatory)_

### Measurable Outcomes

- **SC-001**: Ein Vorschlag kostet die Vertrauensperson genau eine zusätzliche Eingabe.
- **SC-002**: Eine angenommene Vorlage steht beim nächsten Öffnen des Positionsformulars bei 100 % der Vertrauenspersonen zur Wahl.
- **SC-003**: Eine Zuordnung verändert 0 Mandate, Versionen, Summen und Versicherungsscheine.
- **SC-004**: Die Auswertung von 1.000 Mandaten mit je 50 Positionen erscheint in höchstens 5 Sekunden.
- **SC-005**: 100 % der geprüften Zugriffe ohne das Recht aus FR-005 werden abgewiesen.
- **SC-006**: Keine der geprüften Antworten der Auswertung enthält Mandatsnummer, Namen, Bemerkungen oder Kennung einer Position.
- **SC-007**: Zu jeder Entscheidung ist erkennbar, wer sie wann getroffen hat.

## Assumptions

- „Geschäftsstelle“ im Issue wurde vor den Rollen aus 046 geschrieben. Wo die User Stories den Geschäftsführer nennen, gilt dasselbe für
  Administratoren.
- Zugeordnet wird die einzelne Position, nicht ihre Bezeichnung: Trägt später jemand wieder „Gülefass“ ein, erscheint es neu in der
  Auswertung.
- Positionen aus der Übernahme des Altsystems (024) ohne passenden Artikel sind freie Positionen und zählen mit.
- Häufigkeit 1 nennt den Betrag einer einzelnen Position. Ohne Verweis auf das Mandat ist das hinnehmbar.

## Out of Scope

- Vorschläge für Räume, Ställe und Gruppen; Vorschläge zu den Einzelwerten 5 bis 7.
- Ändern des Titels in Mandaten, neue Versionen, Benachrichtigung der Vertrauenspersonen über Zuordnungen aus der Auswertung.
- Auswertung von Positionen mit Vorlage, Export der Auswertung (#91, #97), E-Mail.
- Pflege des Katalogs durch die Geschäftsstelle über Annahme und Zuordnung hinaus.
