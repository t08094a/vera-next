# Feature Specification: Standardgruppen im Häuslichen Inventar, eigene Räume und Gebäude

**Feature Branch**: `016-hausrat-standardgruppen`

**Created**: 2026-12-18

**Status**: Draft (geklärt 2026-12-18)

**Input**: User description: "Im häuslichen Bereich soll es die Standardgruppen wie in der Legacy
Application (../Buchheim/VERA.xojo_binary_project) geben. Der Anwender soll aber die Möglichkeit
haben, weitere Räume oder Gebäude hinzuzufügen."

## Clarifications

### Session 2026-12-18

- Q: Was sind die „Standardgruppen“? → A (Jochen): Nur die beiden festen Rubriken des
  Altsystems („Sonstiges häusliches Inventar“, „Nicht Hauseigent. o. häusliches Inventar“). Räume
  legt die
  Vertrauensperson selbst an, wie im Altsystem und seit 015.
- Q: Wie stehen Gebäude zu Räumen? → A (Jochen): Gebäude sind eine Ebene über den Räumen, und
  jedes Gebäude hat seine eigenen Standardgruppen. Gibt es nur ein Gebäude, wird es nicht
  angezeigt; VERA zeigt dann nur Räume und Standardgruppen.
- Q: Wie heißt die zweite Standardgruppe? → A (Jochen): „Nicht Hauseigent. o. häusliches
  Inventar“, wie im Altprogramm angezeigt; von „gewerblich“ ist dort keine Rede.
- Q: Was zeigt der Druck bei leeren Gruppen? → A (Jochen): Leere Räume und Gebäude werden
  unterdrückt. Ist das Häusliche Inventar ganz leer, erscheint dort lediglich „0,00 €“.
- Q: Welches Gebäude ist das erste, und wie entsteht die Reihenfolge der Gebäude? → A (Jochen):
  Standardmäßig ist „Wohnhaus“ das erste Gebäude. Neu angelegte Gebäude kommen immer ans Ende.
  Die Vertrauensperson kann die Reihenfolge per Drag & Drop ändern. „Sonstiges häusliches
  Inventar“ und „Nicht Hauseigent. o. häusliches Inventar“ stehen immer am Ende und lassen sich
  nicht verschieben.
- Q: Sind auch Räume ziehbar? → A (Jochen): Ja, Räume sollen auch ziehbar sein.
- Q: Dürfen zwei Räume im selben Gebäude gleich heißen? → A (Jochen, nach dem Abgleich mit der
  Sicherung, in der 5 Mandate solche Räume haben): Ja, Räume mit identischen Namen sind erlaubt.
  VERA weist auf den Namenskonflikt hin; der Anwender soll den Raumnamen abändern.

## Ausgangslage

- Seit 015 kann die Vertrauensperson unter jeder Summe mit Positionen Gruppen anlegen, unter
  „4. Häusliches Inventar“ als **Räume** (Wohnzimmer, Esszimmer, Küche … sonstiger Raum). Ein
  neues Mandat hat keine Gruppen; Positionen ohne Raum stehen unter „ohne Raum“. Gruppen in
  Gruppen gibt es nicht (015, Assumptions).
- Im Altsystem (Analyse vom 2026-12-18, Quellcode `VERA.xojo_binary_project`, Methoden
  `DBCreateTableData` und `FillListBoxRaum`):
  - Beim Anlegen eines Mandats entstehen im Häuslichen Inventar zwei **feste Rubriken**:
    - **„Sonstiges häusliches Inventar“** (Vorlagen u. a. Bettzeug, Kleider aller Art, Wäsche,
      Fernseher, Kühlschrank, Waschautomat, Musikinstrumente),
    - **„Nicht Hauseigent. o. häusliches Inventar“** (Vorlagen Heizung, Herde, Öfen,
      Badeeinrichtung,
      Sonstiges).

    Beide lassen sich weder umbenennen noch löschen.
  - **Räume** legt der Anwender selbst an, aus einer festen Liste: Wohnzimmer, Schlafzimmer,
    Küche, Esszimmer, Kinderzimmer, Jugendzimmer, Fremdenzimmer, Büro, Näh- und Bügelzimmer,
    Diele/Flur, Bad, sonstiger Raum. Jede Art kann mehrfach angelegt werden und bekommt eine
    eigene Bezeichnung.
  - Die Anzeige zeigt zuerst die Räume in der Reihenfolge dieser Liste, danach die beiden
    festen Rubriken.
  - **Gebäude** kennt das Altsystem nicht. In der Sicherung steht das Gebäude deshalb in der
    Bezeichnung des Raums, etwa bei einem zweiten Wohnzimmer mit dem Namen des Nebengebäudes.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Standardgruppen sind in jedem Mandat da (Priority: P1)

Die Vertrauensperson öffnet ein Mandat, neu oder schon vorhanden, und findet unter
„4. Häusliches Inventar“ ohne eigenes Zutun die beiden Standardgruppen aus dem Altsystem.
Positionen, die zu keinem Raum gehören, erfasst sie dort, wie sie es aus dem Altsystem gewohnt
ist.

**Why this priority**: Das ist der Kern des Wunsches. Ohne die Standardgruppen fehlt die
gewohnte Gliederung, und Positionen wie Kleidung oder die Heizung eines Mieters haben keinen
passenden Platz.

**Independent Test**: Ein neues Mandat anlegen und prüfen, dass unter Summe 4 die beiden
Standardgruppen stehen, sich nicht löschen und nicht umbenennen lassen und eine Position
aufnehmen. Ein schon vorhandenes Mandat öffnen und prüfen, dass Summe 4 gleich geblieben ist.

**Acceptance Scenarios**:

1. **Given** ein neu angelegtes Mandat, **When** die Vertrauensperson das Häusliche Inventar
   öffnet, **Then** stehen dort „Sonstiges häusliches Inventar“ und „Nicht Hauseigent. o.
   häusliches Inventar“, jede mit Zwischensumme 0,00 €, und kein Gebäude ist zu sehen.
2. **Given** ein Mandat aus der Zeit vor diesem Feature mit Positionen unter Summe 4 ohne Raum,
   **When** die Vertrauensperson es öffnet, **Then** stehen diese Positionen in „Sonstiges
   häusliches Inventar“, und Summe 4 ist unverändert.
3. **Given** eine Standardgruppe, **When** die Vertrauensperson sie löschen oder umbenennen
   will, **Then** bietet VERA das nicht an und lehnt eine solche Änderung ab.
4. **Given** eine Position unter Summe 4, **When** sie angelegt oder bearbeitet wird, **Then**
   kann die Vertrauensperson einen Raum oder eine Standardgruppe wählen; ohne Wahl steht die
   Position in „Sonstiges häusliches Inventar“.
5. **Given** Räume und Standardgruppen mit Positionen in einem Mandat mit nur einem Gebäude,
   **Then** zeigen Detailseite und Druckansicht zuerst die Räume in ihrer Reihenfolge (FR-006b)
   und danach die beiden Standardgruppen, jede mit Positionen und Zwischensumme, ohne
   Gebäudeebene.

---

### User Story 2 - Weitere Räume hinzufügen (Priority: P1)

Neben den Standardgruppen legt die Vertrauensperson so viele Räume an, wie der Haushalt hat,
etwa zweimal „Kinderzimmer“ mit den Bezeichnungen „Kinderzimmer oben“ und „Kinderzimmer unten“.

**Why this priority**: Räume sind die übliche Gliederung des Hausrats; der Wunsch nennt das
Hinzufügen ausdrücklich. Anlegen, Umbenennen und Löschen von Räumen gibt es seit 015; neu ist
das Zusammenspiel mit den Standardgruppen.

**Independent Test**: Unter Summe 4 zwei Räume anlegen, eine Position aus „Sonstiges häusliches
Inventar“ in einen Raum verschieben und prüfen, dass sich beide Zwischensummen ändern und
Summe 4 gleich bleibt.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit Standardgruppen, **When** die Vertrauensperson einen Raum anlegt,
   **Then** kann sie jede Raumart des Altsystems wählen (siehe Ausgangslage), dieselbe Art
   mehrfach.
2. **Given** eine Position in „Sonstiges häusliches Inventar“, **When** sie dem Raum
   „Wohnzimmer“ zugeordnet wird, **Then** ändern sich beide Zwischensummen, Summe 4 bleibt
   gleich.
3. **Given** ein Raum mit Positionen, **When** die Vertrauensperson ihn löscht, **Then** gilt
   015 (Hinweis, dass die Positionen mitgelöscht werden); die Standardgruppen bleiben.
4. **Given** die Vertrauensperson legt einen Raum mit der Bezeichnung „Sonstiges häusliches
   Inventar“ an, **Then** lehnt VERA das ab („Diese Bezeichnung gibt es in diesem Gebäude
   schon.“).
5. **Given** die Räume „Wohnzimmer“, „Küche“ und „Bad“ in dieser Reihenfolge, **When** die
   Vertrauensperson „Bad“ per Drag & Drop vor „Wohnzimmer“ zieht, **Then** zeigt VERA „Bad“,
   „Wohnzimmer“, „Küche“, danach die beiden Standardgruppen; ein neu angelegter Raum steht
   danach als letzter Raum vor den Standardgruppen.
6. **Given** ein Raum „Küche“, **When** die Vertrauensperson im selben Gebäude einen zweiten
   Raum „Küche“ anlegt, **Then** weist der Raumdialog vor dem Speichern auf den Namenskonflikt
   hin, VERA speichert den Raum trotzdem, und in der Liste steht an beiden Räumen der Hinweis auf
   den Namenskonflikt mit der Bitte, einen Raum umzubenennen; nach dem Umbenennen verschwindet er.

---

### User Story 3 - Weitere Gebäude hinzufügen (Priority: P2)

Ein Hof hat neben dem Wohnhaus ein Altenteilerhaus. Die Vertrauensperson legt das
Altenteilerhaus als zweites Gebäude an. Ab jetzt zeigt VERA zwei Gebäude, jedes mit seinen
Räumen und seinen eigenen Standardgruppen, statt das Gebäude in jede Raumbezeichnung zu
schreiben.

**Why this priority**: Der Wunsch nennt Gebäude ausdrücklich, und in der Sicherung des
Altsystems behelfen sich Anwender mit Raumbezeichnungen. Für Höfe mit nur einem Wohnhaus ist
es aber nicht nötig; deshalb nach US1 und US2.

**Independent Test**: In einem Mandat mit Räumen ein zweites Gebäude anlegen, ihm Räume und
Positionen geben und prüfen, dass Detailseite und Druckansicht beide Gebäude mit Räumen,
Standardgruppen und Zwischensumme zeigen und Summe 4 unverändert die Summe aller Positionen
ist. Danach das zweite Gebäude löschen und prüfen, dass die Gebäudeebene wieder verschwindet.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit einem Gebäude und Räumen, **When** die Vertrauensperson ein
   Gebäude „Altenteilerhaus“ anlegt, **Then** zeigt VERA zwei Gebäude: das bisherige als
   „Wohnhaus“ mit allen vorhandenen Räumen und Positionen, das neue mit eigenen leeren
   Standardgruppen „Sonstiges häusliches Inventar“ und „Nicht Hauseigent. o. häusliches
   Inventar“.
2. **Given** zwei Gebäude, **When** in beiden ein Raum „Küche“ angelegt wird, **Then** nimmt
   VERA beide an, weil sie in verschiedenen Gebäuden liegen.
3. **Given** zwei Gebäude, **Then** zeigen Detailseite und Druckansicht je Gebäude seine Räume,
   seine Standardgruppen und eine Zwischensumme des Gebäudes.
4. **Given** zwei Gebäude, **When** die Vertrauensperson das bisherige Gebäude in
   „Haupthaus“ umbenennt, **Then** behalten alle Räume und Positionen ihre Zuordnung.
5. **Given** ein Raum im Wohnhaus, **When** die Vertrauensperson ihn ins Altenteilerhaus
   verschiebt, **Then** wandert er mit allen Positionen; beide Gebäudezwischensummen ändern
   sich, Summe 4 bleibt gleich.
6. **Given** zwei Gebäude, eines mit Räumen und Positionen, **When** die Vertrauensperson es
   löscht und den Hinweis bestätigt, dass seine Räume und alle Positionen mitgelöscht werden,
   **Then** sind Gebäude, Räume, Standardgruppen und Positionen (mit Fotos) weg, Summe 4 ist um
   ihre Werte kleiner, und VERA zeigt das verbleibende Gebäude wieder ohne Gebäudeebene.
7. **Given** nur ein Gebäude, **When** die Vertrauensperson es löschen will, **Then** bietet
   VERA das nicht an.
8. **Given** die Gebäude „Wohnhaus“ und „Altenteilerhaus“ in dieser Reihenfolge, **When** die
   Vertrauensperson „Altenteilerhaus“ per Drag & Drop vor „Wohnhaus“ zieht, **Then** zeigt VERA
   „Altenteilerhaus“ zuerst, und neue Positionen ohne Wahl kommen in dessen „Sonstiges
   häusliches Inventar“; ein danach angelegtes drittes Gebäude steht am Ende.
9. **Given** ein Gebäude mit Räumen, **Then** stehen seine beiden Standardgruppen immer nach den
   Räumen und lassen sich nicht verschieben.
10. **Given** zwei Gebäude, **When** die Vertrauensperson den Raum „Küche“ aus dem Wohnhaus per
    Drag & Drop zwischen zwei Räume des Altenteilerhauses zieht, **Then** gehört die Küche mit
    allen Positionen zum Altenteilerhaus und steht dort an dieser Stelle; beide
    Gebäudezwischensummen ändern sich, Summe 4 bleibt gleich.

---

### Edge Cases

- Mandate aus der Zeit vor diesem Feature: Sie bekommen ein Gebäude mit den beiden
  Standardgruppen ohne Umstellung; Räume aus 015 gehören zu diesem Gebäude, Positionen ohne Raum
  stehen in seiner Gruppe „Sonstiges häusliches Inventar“.
- Leere Räume, Standardgruppen und Gebäude: Auf der Detailseite erscheinen sie mit 0,00 €,
  damit die Vertrauensperson sie findet. In der Druckansicht werden sie unterdrückt.
- Häusliches Inventar ganz ohne Positionen: Die Druckansicht zeigt unter „4. Häusliches
  Inventar“ lediglich „0,00 €“, ohne Gebäude, Räume oder Standardgruppen.
- Ein Raum wird über den Raumdialog in ein anderes Gebäude verschoben: Er steht dort als
  letzter Raum vor den Standardgruppen.
- Eine Position wechselt aus Summe 4 in eine andere Summe (010): Die Zuordnung zu Raum oder
  Standardgruppe entfällt (015 FR-004). Wechselt sie in Summe 4 hinein, steht sie in
  „Sonstiges häusliches Inventar“ des ersten Gebäudes (FR-006a), bis die
  Vertrauensperson etwas anderes wählt.
- Ein Raum soll so heißen wie eine Standardgruppe: wird abgelehnt, sonst sind sie beim Drucken
  nicht unterscheidbar.
- Gleicher Raumname zweimal in demselben Gebäude (ohne Groß-/Kleinschreibung): ist erlaubt,
  VERA zeigt an den betroffenen Räumen einen Hinweis auf den Namenskonflikt (FR-007a). In
  verschiedenen Gebäuden ist er ohne Hinweis erlaubt. Auch Verschieben (Raumdialog, Drag & Drop)
  in ein Gebäude mit gleichnamigem Raum ist erlaubt und führt zum Hinweis.
- Gleicher Gebäudename zweimal im Mandat: wird abgelehnt („Diese Bezeichnung gibt es schon.“).
- Von zwei Gebäuden auf eines (durch Löschen): Die Gebäudeebene verschwindet aus Anzeige und
  Druck; die Bezeichnung des verbleibenden Gebäudes bleibt gespeichert und erscheint wieder,
  sobald ein zweites Gebäude dazukommt.
- Ein Mandat wird „optierend“ (008): Häusliches Inventar wird nie umgerechnet; an
  Standardgruppen und Gebäuden ändert sich nichts.
- Höchstgrenzen: Standardgruppen und Gebäude zählen nicht zur Grenze von 50 Gruppen je Mandat
  (015 FR-010), damit ein Mandat an der Grenze nicht durch die Einführung darüber liegt.
  Gebäude haben eine eigene Grenze (FR-013).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Jedes Mandat MUSS unter „4. Häusliches Inventar“ mindestens ein **Gebäude**
  haben. Jedes Gebäude MUSS die beiden **Standardgruppen** „Sonstiges häusliches Inventar“ und
  „Nicht Hauseigent. o. häusliches Inventar“ haben, in dieser Reihenfolge. Weitere Standardgruppen
  gibt es nicht; Räume legt die Vertrauensperson selbst an.
- **FR-002**: Das erste Gebäude mit seinen Standardgruppen MUSS beim Anlegen eines Mandats von
  selbst entstehen und für jedes schon vorhandene Mandat ab der Einführung bestehen, ohne dass
  jemand es anlegt. Legt die Vertrauensperson ein weiteres Gebäude an, MUSS es seine beiden
  Standardgruppen von selbst bekommen.
- **FR-003**: Standardgruppen DÜRFEN NICHT einzeln gelöscht, umbenannt, in ein anderes Gebäude
  oder in eine andere Summe verschoben werden. Sie stehen in jedem Gebäude immer nach den
  Räumen, zuerst „Sonstiges häusliches Inventar“, dann „Nicht Hauseigent. o. häusliches
  Inventar“; diese Reihenfolge lässt sich nicht ändern.
- **FR-004**: Eine Position unter Summe 4 MUSS genau einem Raum oder genau einer Standardgruppe
  angehören. Ohne Wahl gehört sie zu „Sonstiges häusliches Inventar“ des ersten Gebäudes. Die
  Rubrik „ohne Raum“ aus 015 entfällt unter Summe 4; unter den anderen Summen bleibt „ohne
  Gruppe“ unverändert.
- **FR-005**: Die Vertrauensperson MUSS unter Summe 4 weiterhin beliebig viele Räume anlegen,
  umbenennen und löschen können (015 FR-001 bis FR-007); geordnet werden sie nach FR-006b. Jeder Raum gehört zu genau
  einem Gebäude. Die Raumarten MÜSSEN alle Raumarten des Altsystems enthalten (Wohnzimmer,
  Schlafzimmer, Küche, Esszimmer, Kinderzimmer, Jugendzimmer, Fremdenzimmer, Büro, Näh- und
  Bügelzimmer, Diele/Flur, Bad, sonstiger Raum).
- **FR-006**: Die Vertrauensperson MUSS weitere Gebäude anlegen und Gebäude umbenennen können.
  Ein Gebäude hat eine Bezeichnung (1 bis 100 Zeichen, eindeutig im Mandat ohne
  Groß-/Kleinschreibung). Das erste Gebäude heißt anfangs „Wohnhaus“; beim Anlegen eines
  weiteren Gebäudes ist die Bezeichnung Pflicht.
- **FR-006a**: Die Gebäude MÜSSEN eine vom Anwender bestimmte Reihenfolge haben. „Wohnhaus“ ist
  anfangs das erste Gebäude; ein neu angelegtes Gebäude kommt immer ans Ende. Bei mehreren
  Gebäuden MUSS die Vertrauensperson die Reihenfolge per Drag & Drop ändern können, mit Maus
  und auf dem Mobiltelefon per Touch, sowie ohne Ziehen per Tastatur. Das **erste Gebäude** ist
  das erste dieser Reihenfolge.
- **FR-006b**: Die Räume jedes Gebäudes MÜSSEN eine vom Anwender bestimmte Reihenfolge haben.
  Ein neu angelegter Raum kommt ans Ende der Räume seines Gebäudes, ebenso ein Raum, der über
  den Raumdialog in ein anderes Gebäude wechselt. Die Vertrauensperson MUSS Räume per Drag &
  Drop innerhalb eines Gebäudes umordnen und in ein anderes Gebäude an eine bestimmte Stelle
  ziehen können (das verschiebt den Raum mit seinen Positionen, FR-008), mit Maus, per Touch
  und ohne Ziehen per Tastatur. Die Standardgruppen stehen immer nach den Räumen und sind nicht
  ziehbar. Unter Summe 4 haben Räume keine Sortierreihenfolge mehr; unter anderen Summen bleibt
  sie wie in 015.
- **FR-007**: Die Bezeichnung eines Raums DARF NICHT einer Standardgruppe seines Gebäudes
  gleichen (ohne Groß-/Kleinschreibung). Räume mit identischen Bezeichnungen im selben Gebäude
  sind erlaubt (Jochen 2026-12-18).
- **FR-007a**: Haben zwei oder mehr Räume eines Gebäudes dieselbe Bezeichnung (ohne
  Groß-/Kleinschreibung), MUSS VERA an jedem dieser Räume einen Hinweis auf den Namenskonflikt
  zeigen, mit der Bitte, den Raum umzubenennen. Der Raumdialog MUSS schon vor dem Speichern
  darauf hinweisen, wenn die eingegebene Bezeichnung im gewählten Gebäude vergeben ist, das
  Speichern aber zulassen. Der Hinweis erscheint nicht im Druck.
- **FR-008**: Die Vertrauensperson MUSS einen Raum mit allen seinen Positionen in ein anderes
  Gebäude verschieben und eine Position einem Raum oder einer Standardgruppe eines beliebigen
  Gebäudes des Mandats zuordnen können.
- **FR-009**: Die Vertrauensperson MUSS ein Gebäude löschen können, solange das Mandat danach
  noch mindestens ein Gebäude hat. Hat das Gebäude Positionen, MUSS VERA vorher darauf
  hinweisen, dass seine Räume und alle Positionen mit ihren Fotos mitgelöscht werden; nach der
  Bestätigung werden Gebäude, Räume, Standardgruppen und Positionen gelöscht und Summe 4 neu
  berechnet (wie beim Löschen einer Gruppe, 015 FR-007).
- **FR-010**: Detailseite, Positionsliste und Druckansicht MÜSSEN Summe 4 so zeigen:
  - **Ein Gebäude**: ohne Gebäudeebene; zuerst die Räume in ihrer Reihenfolge (FR-006b),
    danach die beiden Standardgruppen.
  - **Mehrere Gebäude**: die Gebäude in ihrer Reihenfolge (FR-006a), jedes mit Bezeichnung,
    seinen Räumen, danach seinen Standardgruppen und einer Zwischensumme des Gebäudes.

  Jeder Raum und jede Standardgruppe zeigt Positionen und Zwischensumme. In der Druckansicht
  werden Gebäude, Räume und Standardgruppen ohne Positionen unterdrückt; hat Summe 4 gar keine
  Positionen, zeigt die Druckansicht dort lediglich „0,00 €“.
- **FR-011**: Summe 4 MUSS unverändert die Summe aller Positionen unter Summe 4 sein;
  Zwischensummen von Gebäuden, Räumen und Standardgruppen sind reine Anzeige.
- **FR-012**: Gebäude und Standardgruppen MÜSSEN wie Räume zum Inhalt des Mandats gehören:
  gleiche Berechtigungen (nur die zuständige Vertrauensperson), gleiche Verschlüsselung, gleiche
  Historie und Protokollierung und gleiche Aufbewahrung (015 FR-008). Der Export eines Mandats
  MUSS Gebäude, die Zuordnung der Räume zu Gebäuden und die Zuordnung der Positionen zu
  Standardgruppen enthalten (015 FR-009).
- **FR-013**: Ein Mandat MUSS höchstens 20 Gebäude haben können (Schutz vor Missbrauch).
  Gebäude und Standardgruppen zählen nicht zur Grenze von 50 Gruppen je Mandat (015 FR-010).

### Key Entities

- **Gebäude**: gehört zu einem Mandat und zu Summe 4; Bezeichnung und Platz in der Reihenfolge
  der Gebäude; hat genau zwei Standardgruppen und beliebig viele Räume. Jedes Mandat hat
  mindestens eines.
- **Standardgruppe**: feste Gruppe eines Gebäudes („Sonstiges häusliches Inventar“, „Nicht
  Hauseigent. o. häusliches Inventar“); Bezeichnung und Reihenfolge fest, entsteht und verschwindet
  nur mit ihrem Gebäude.
- **Raum** (015): gehört unter Summe 4 zu genau einem Gebäude.
- **Position** (010): gehört unter Summe 4 genau einem Raum oder einer Standardgruppe.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100 % der neuen und der schon vorhandenen Mandate zeigen unter Summe 4 die beiden
  Standardgruppen, ohne dass eine Vertrauensperson etwas anlegt.
- **SC-002**: Bei 100 % der vorhandenen Mandate ist Summe 4 vor und nach der Einführung gleich,
  und keine Position fehlt.
- **SC-003**: Ein Mandat mit einem Gebäude sieht in Detailseite und Druckansicht ohne
  Gebäudeebene aus; in 0 Fällen erscheint dort eine Gebäudebezeichnung.
- **SC-004**: Ein Häusliches Inventar mit 2 Gebäuden, 8 Räumen, ihren Standardgruppen und
  40 Positionen lässt sich so erfassen, dass die Druckansicht jede Zwischensumme richtig zeigt
  (Abgleich mit dem Altsystem an mindestens einem Mandat der Sicherung, dessen Gebäude dort in
  den Raumbezeichnungen stehen).
- **SC-005**: Eine Vertrauensperson legt ein zweites Gebäude mit drei Räumen in unter 2 Minuten
  an.
- **SC-006**: In keinem Fall lässt sich eine Standardgruppe einzeln löschen oder umbenennen und
  in keinem Fall das letzte Gebäude eines Mandats löschen.

## Assumptions

- Die Liste der Raumarten aus 015 enthält alle Raumarten des Altsystems (dort
  „Arbeitszimmer/Büro“ für „Büro“, „Bad/WC“ für „Bad“) und zusätzlich Keller, Dachboden und
  Garage; sie bleibt.
- „Sonstiges häusliches Inventar“ übernimmt die Rolle von „ohne Raum“ aus 015. Deshalb müssen
  vorhandene Positionen nicht umgestellt werden.
- Das erste Gebäude heißt „Wohnhaus“; die Bezeichnung ist nur sichtbar, wenn es mehrere
  Gebäude gibt, und dann änderbar.
- Drag & Drop gilt für Gebäude und Räume unter Summe 4. Gruppen und Ställe unter anderen
  Summen behalten ihre Sortierreihenfolge aus 015.
- Beim Übergang behalten Räume aus 015 ihre bisherige Reihenfolge (Sortierreihenfolge, dann
  Bezeichnung); danach gilt nur noch die Reihenfolge per Drag & Drop.
- Wird das erste Gebäude gelöscht, ist das nächste der Reihenfolge das erste.
- Beim Löschen eines Gebäudes werden Räume und Positionen mitgelöscht, wie beim Löschen einer
  Gruppe in 015 (Jochen 2026-12-17). Wer sie behalten will, verschiebt die Räume vorher in ein
  anderes Gebäude (FR-008).
- Gebäude gibt es nur unter Summe 4 („im häuslichen Bereich“), nicht unter Totes Inventar oder
  anderen Summen.
- Leere Räume, Standardgruppen und Gebäude werden in der Druckansicht unterdrückt (Jochen
  2026-12-18; abweichend von 015, wo leere Gruppen mit 0,00 € erscheinen). Das gilt nur unter
  Summe 4; unter den anderen Summen bleibt es bei 015.

## Out of Scope

- Vorlagen mit vorgeschlagenen Positionen je Raum oder Standardgruppe (das Altsystem legt beim
  Anlegen eines Raums Vorlagepositionen an); wie in 015 eine mögliche Erweiterung.
  (Ergänzt durch 037: Vorlagen zum Auswählen, ohne Positionen von selbst anzulegen.)
- Gebäude unter anderen Summen, insbesondere Ställe in Wirtschaftsgebäuden.
- Übernahme von Mandaten aus dem Altsystem.
