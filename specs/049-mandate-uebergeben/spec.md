# Feature Specification: Mandate an eine andere Vertrauensperson übergeben

**Feature Branch**: `049-mandate-uebergeben`

**Created**: 2026-12-29

**Status**: Draft

**Issue**: [#75](https://github.com/t08094a/vera-next/issues/75)

**Input**: User description: "Eine Vertrauensperson kann einzelne, mehrere oder alle ihre Mandate an eine andere Vertrauensperson
übergeben, mit Protokoll und Meldung an die Geschäftsstelle."

## Ausgangslage

- Jedes Mandat gehört genau einer Vertrauensperson (001 FR-011). Bisher lässt sich das nicht ändern (001 FR-012, 003 FR-003).
- Gründe für einen Wechsel: Das Mitglied wünscht eine andere Vertrauensperson, es zieht um, oder die Vertrauensperson bekommt einen
  Nachfolger.
- Im Altsystem ging das nur über Export und Import der Mandatsdatei.
- 025 verlangt, dass Entwürfe zu einem Mandat bei einer Übergabe im selben Schritt gelöscht werden.

## Clarifications

### Session 2026-12-29 (`/speckit-clarify`)

- Q: Muss die neue Vertrauensperson eine Übergabe erst annehmen? → A: Ja, sie nimmt an oder lehnt ab. Bis zur Annahme bleibt die
  bisherige Person zuständig (FR-007, FR-011).
- Q: Behält ein Mandat bei der Übergabe seine Mandatsnummer? → A: Ja, die Nummer bleibt, und mit ihr die SEPA-Mandatsreferenz
  (FR-010).
- Q: Wer übergibt, wenn die bisherige Vertrauensperson ausfällt, etwa bei Tod? → A: Geschäftsführer oder Administrator bei gesperrtem
  Konto (FR-013).

Daraus abgeleitet: Der Administrator sieht wie bisher keine Mitgliedsdaten, also Nummern und Status, aber keine Namen (FR-014).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Mandate anbieten und annehmen (Priority: P1)

Eine Vertrauensperson wählt einzelne, mehrere oder alle ihre Mandate aus, bestimmt die neue Vertrauensperson und den Grund und bietet
die Übergabe an. Die neue Vertrauensperson sieht das Angebot nach der Anmeldung über ihrer Mandatsliste und nimmt es an. Danach ist sie
für die Mandate zuständig, mit allem, was dazugehört. Die bisherige Person hat keinen Zugriff mehr.

**Why this priority**: Das ist der Zweck des Features und ersetzt den Weg über Export und Import.

**Independent Test**: Ein Konto bietet zwei von drei Mandaten an, ein zweites nimmt an. Das zweite öffnet beide Mandate mit Versionen
und Dokumenten, das erste sieht nur noch das dritte.

**Acceptance Scenarios**:

1. **Given** drei eigene Mandate, **When** die Vertrauensperson zwei auswählt, eine andere Vertrauensperson und einen Grund angibt und
   sich erneut anmeldet, **Then** steht das Angebot bei beiden Personen, und die Mandate bleiben bis zur Annahme bei der bisherigen.
2. **Given** ein offenes Angebot, **When** die neue Vertrauensperson es öffnet, **Then** sieht sie Absender, Grund, Zeitpunkt und die
   Mandatsnummern, aber keine Namen und keine anderen Mandatsdaten.
3. **Given** ein offenes Angebot, **When** sie annimmt, **Then** stehen die Mandate in ihrer Liste, mit denselben Nummern, Versionen,
   Dokumenten, Fotos, Schreiben, Rückfragen und demselben Änderungsprotokoll.
4. **Given** eine angenommene Übergabe, **When** die bisherige Person eines der Mandate über einen alten Link öffnet, **Then** antwortet
   VERA wie bei einem unbekannten Mandat.
5. **Given** eine angenommene Übergabe, **Then** nennt das Änderungsprotokoll jedes Mandats Zeitpunkt, bisherige und neue
   Vertrauensperson, Grund, wer übergeben und wer angenommen hat.
6. **Given** „alle Mandate“, **Then** umfasst die Auswahl auch gekündigte und archivierte.

---

### User Story 2 - Ungeklärte Mandate zurückhalten (Priority: P1)

Ein Mandat mit offener Version oder mit einem offenen Entwurf lässt sich erst übergeben, wenn die Vertrauensperson das geklärt hat.
VERA sagt bei der Auswahl, welche Mandate das betrifft und was zu tun ist.

**Why this priority**: Sonst übernimmt jemand halbfertige Angaben, oder Eingaben gehen verloren.

**Independent Test**: Ein Mandat mit offener Version, eines mit Entwurf und ein drittes ohne beides auswählen: Nur das dritte lässt sich
anbieten.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit offener Version, **When** die Auswahl geöffnet wird, **Then** ist es nicht wählbar und trägt den Hinweis
   „offene Version“ mit Verweis auf das Mandat; ein Mandat mit Entwurf entsprechend „offener Entwurf“.
2. **Given** „alle Mandate“ mit ungeklärten darunter, **Then** werden die übrigen gewählt, und VERA nennt die Zahl der zurückgehaltenen.
3. **Given** ein offenes Angebot, **When** die bisherige Person danach in einem der Mandate eine Version öffnet und die neue annimmt,
   **Then** gehen die übrigen über, dieses bleibt bei der bisherigen Person, und beide sehen, welche Nummern nicht übergegangen sind.

---

### User Story 3 - Angebot ablehnen oder zurückziehen (Priority: P1)

Die neue Vertrauensperson lehnt ein Angebot ab, oder die bisherige zieht es zurück, etwa weil sie sich in der Person geirrt hat.

**Why this priority**: Ohne diesen Weg bliebe ein falsches Angebot stehen und sperrte die Mandate für ein richtiges.

**Independent Test**: Ein Angebot ablehnen, ein zweites zurückziehen; die Mandate bleiben, wo sie waren, und lassen sich neu anbieten.

**Acceptance Scenarios**:

1. **Given** ein offenes Angebot, **When** die neue Person ablehnt, **Then** ändert sich an den Mandaten nichts, und die bisherige sieht
   „abgelehnt“ mit Zeitpunkt.
2. **Given** ein offenes Angebot, **When** die bisherige Person es zurückzieht, **Then** kann es nicht mehr angenommen werden.
3. **Given** Annehmen und Zurückziehen gleichzeitig, **Then** gelingt genau eines, und die andere Person sieht den gespeicherten Stand.

---

### User Story 4 - Mandate einer ausgefallenen Vertrauensperson übergeben (Priority: P2)

Eine Vertrauensperson ist verstorben oder kann nicht mehr handeln. Ein Administrator sperrt ihr Konto. Der Geschäftsführer oder ein
Administrator wählt sie aus, verteilt ihre Mandate auf eine oder mehrere andere Vertrauenspersonen, und diese nehmen an.

**Why this priority**: Selten, aber ohne diesen Weg sind die Mandate dauerhaft unerreichbar.

**Independent Test**: Konto sperren, die Mandate als Geschäftsführer an eine und als Administrator an eine zweite Person übergeben, beide
nehmen an.

**Acceptance Scenarios**:

1. **Given** ein gesperrtes Konto mit Mandaten, **When** der Geschäftsführer es auswählt, **Then** sieht er zu jedem Mandat nur Nummer,
   Name des Versicherungsnehmers, Status und Hinderungsgrund und kann einzelne oder alle übergeben. Ein Administrator sieht und kann
   dasselbe, aber ohne den Namen.
2. **Given** ein nicht gesperrtes Konto, **Then** steht es nicht zur Auswahl, und der Server weist den
   Versuch ab.
3. **Given** ein Mandat der ausgefallenen Person mit offener Version, **When** es übergeht, **Then** bleibt die Version offen, und die
   neue Person schließt sie ab oder verwirft sie; Entwürfe der bisherigen Person sind gelöscht.
4. **Given** der Geschäftsführer oder Administrator ist selbst Vertrauensperson, **Then** kann er sich auf diesem Weg keine Mandate geben.
5. **Given** die Schreibkraft oder eine Vertrauensperson ohne weitere Rolle, **Then** gibt es die Funktion nicht, und der Server weist den
   Versuch ab.

---

### User Story 5 - Die Geschäftsstelle erfährt von der Übergabe (Priority: P2)

Nach einer Annahme sieht die Geschäftsstelle unter „Meldungen“ eine Meldung „Übergabe“ mit bisheriger und neuer Vertrauensperson, Grund
und den Mandatsnummern.

**Why this priority**: Die Geschäftsstelle muss wissen, wer ihr Ansprechpartner ist; die Übergabe wirkt aber auch ohne Meldung.

**Independent Test**: Eine Übergabe mit drei Mandaten annehmen; es erscheint genau eine Meldung, die sich erledigen lässt.

**Acceptance Scenarios**:

1. **Given** eine angenommene Übergabe mit mehreren Mandaten, **Then** entsteht genau eine Meldung, gemeinsam mit der Übergabe.
2. **Given** ein nur angebotenes, abgelehntes oder zurückgezogenes Angebot, **Then** entsteht keine Meldung.
3. **Given** eine frühere Meldung zu einem übergebenen Mandat mit offener Rückfrage, **Then** sieht und beantwortet sie die neue
   Vertrauensperson.

### Edge Cases

- Dasselbe Mandat in zwei Angeboten: Der Server weist das zweite ab, solange das erste offen ist, auch bei gleichzeitigen Anfragen.
- Die neue Vertrauensperson wird vor der Annahme gesperrt oder verliert die Rolle: Sie kann nicht annehmen; das Angebot lässt sich
  zurückziehen.
- Die bisherige Vertrauensperson wird nach ihrem eigenen Angebot gesperrt: Das Angebot gilt weiter. Soll anders
  verteilt werden, ziehen Geschäftsführer oder Administrator es zurück.
- Das Konto der ausgefallenen Person wird vor der Annahme entsperrt: Die Übergabe durch Geschäftsführer oder Administrator lässt sich
  nicht mehr annehmen, nur noch ablehnen oder zurückziehen.
- Ein Mandat wird nach dem Angebot gelöscht, eingeschränkt oder als Fehlanlage entfernt: Es geht nicht über und wird als nicht
  übergegangen genannt; die übrigen gehen über.
- Kein Mandat des Angebots kann noch übergehen: Die Annahme wird mit Grund abgewiesen, das Angebot bleibt offen.
- Die bisherige Person hat das Mandat beim Übergang geöffnet und speichert: VERA antwortet wie bei einem unbekannten Mandat und speichert
  nichts.
- Die neue Vertrauensperson hat Name oder Telefon noch nicht hinterlegt (023): Sie steht nicht zur Auswahl.
- Es gibt keine andere Vertrauensperson: VERA sagt das und bietet kein Formular an.
- Ein abgeschlossener Versicherungsschein nennt weiter die Vertrauensperson, die ihn abgeschlossen hat. Erst die nächste Version nennt
  die neue.
- Zurück an die bisherige Person: Das ist eine neue Übergabe mit eigener Annahme.
- Vorschläge für Positionsvorlagen (048) bleiben bei der Person, die sie gemacht hat; sie sieht darin kein Mandat und keinen Betrag. Die
  Zuordnung einer Position zu einer Vorlage geht mit.
- Ein laufender Beitragseinzug oder Export ist nicht betroffen; Mandatsreferenz und Gläubiger bleiben gleich.

## Requirements *(mandatory)*

### Functional Requirements

#### Anbieten

- **FR-001**: Eine Vertrauensperson MUSS eigene Mandate einzeln, mehrere zugleich oder alle auswählen und einer anderen Vertrauensperson
  anbieten können, höchstens 1.000 je Angebot. Wählbar sind aktive, gekündigte und archivierte Mandate.
- **FR-002**: Zur Auswahl als neue Vertrauensperson DÜRFEN nur freigeschaltete, nicht gesperrte Konten mit dieser Rolle und vollständigen
  Angaben (023) stehen, nie die bisherige Person selbst. Angezeigt werden Name und Telefon, keine Benutzerkennung.
- **FR-003**: Ein Angebot MUSS einen Grund aus einer festen Liste tragen: „Wunsch des Mitglieds“, „Umzug des Mitglieds“, „Nachfolge“,
  „Ausfall der Vertrauensperson“ oder „Anderer Grund“. Freitext gibt es nicht, damit keine Angaben zu Personen im Angebot stehen.
- **FR-004**: Ein Mandat mit offener Version oder mit einem Entwurf der bisherigen Person im Zustand „offen“ (025 FR-007) DARF sie nicht
  anbieten können. Ein Entwurf im Zustand „gespeichert“ hindert nicht, weil seine Eingaben schon im Mandat stehen. VERA
  MUSS zu jedem solchen Mandat den Hinderungsgrund nennen.
- **FR-005**: Ein Mandat DARF zu jeder Zeit in höchstens einem offenen Angebot stehen.
- **FR-006**: Anbieten MUSS eine erneute Anmeldung mit beiden Faktoren verlangen, höchstens 5 Minuten alt.

#### Annehmen, ablehnen, zurückziehen

- **FR-007**: Erst die Annahme durch die neue Vertrauensperson DARF die Zuständigkeit ändern. Bis dahin arbeitet die bisherige Person
  unverändert weiter.
- **FR-008**: Die neue Vertrauensperson MUSS über ihrer Mandatsliste sehen, dass ein Angebot wartet. Vor der Annahme DARF sie nur
  Absender, Grund, Zeitpunkt und Mandatsnummern sehen.
- **FR-009**: Bei der Annahme MUSS der Server jedes Mandat erneut prüfen. Was noch zur bisherigen Person gehört und nicht nach FR-004
  zurückzuhalten ist, geht über, alle zusammen in einem Schritt oder gar nicht. Die übrigen Nummern MÜSSEN beide Personen sehen. Kann keines
  übergehen, MUSS die Annahme mit Grund scheitern.
- **FR-010**: Mit der Annahme MUSS die neue Person allein zuständig sein; die bisherige DARF ab der nächsten Anfrage nichts mehr lesen
  oder ändern. Mandatsnummer, Inhalt, Versionen, Versicherungsscheine, Dokumente, Schreiben, Fotos, Rückfragen und Änderungsprotokoll
  MÜSSEN unverändert bleiben.
- **FR-011**: Die neue Vertrauensperson MUSS ablehnen, die bisherige zurückziehen können, solange das Angebot offen ist, auch ein Angebot
  nach FR-013, wenn ihr Konto wieder entsperrt ist. Bei gleichzeitigen Entscheidungen DARF genau eine gelten.
- **FR-012**: Beide Personen MÜSSEN den Stand ihrer Übergaben sehen: offen, angenommen, abgelehnt oder zurückgezogen, mit Zeitpunkt.

#### Ausfall der bisherigen Vertrauensperson

- **FR-013**: Ist das Konto der bisherigen Person gesperrt, MÜSSEN ein Geschäftsführer und ein Administrator ihre Mandate nach denselben
  Regeln anbieten können. Bei jedem anderen Konto MUSS der Server das abweisen, auch noch bei der Annahme. Eine vorübergehende Sperre nach
  Fehlversuchen bei der Anmeldung zählt nicht.
- **FR-014**: Der Geschäftsführer DARF dabei zu jedem Mandat nur Nummer, Name des Versicherungsnehmers, Status und Hinderungsgrund sehen, der
  Administrator dasselbe ohne den Namen. Keiner von beiden DARF sich selbst als neue Vertrauensperson wählen. Die „Schreibkraft“ DARF die
  Funktion nicht haben.
- **FR-015**: Abweichend von FR-004 DÜRFEN hier auch Mandate mit offener Version oder Entwurf übergehen. Die offene Version bleibt offen.
- **FR-016**: Geschäftsführer und Administrator MÜSSEN offene Angebote zu einer ausgefallenen Person sehen und zurückziehen können,
  auch deren eigene. Den Stand der Übergaben, die einer von
  ihnen angeboten hat, MÜSSEN sie auch danach sehen.
- **FR-017**: Entwürfe der bisherigen Person zu einem übergehenden Mandat MÜSSEN im selben Schritt gelöscht werden (025).

#### Protokoll und Meldung

- **FR-018**: Jeder Übergang MUSS im Änderungsprotokoll des Mandats stehen, zusammen mit ihm oder gar nicht: Zeitpunkt, bisherige und neue
  Vertrauensperson, Grund, wer angeboten und wer angenommen hat. Im vollständigen Export (005) MUSS der Eintrag erscheinen.
- **FR-019**: Jede angenommene Übergabe MUSS in derselben Änderung genau eine Meldung „Übergabe“ an die Geschäftsstelle erzeugen (046), mit
  bisheriger und neuer Person, Grund und den Nummern der übergegangenen Mandate. Sie wird wie jede andere gesehen und erledigt; eine
  Rückfrage und ein Versicherungsschein gehören nicht dazu.
- **FR-020**: Anbieten, Annehmen, Ablehnen und Zurückziehen sowie jeder Abruf von Mandatsnummern oder Namen MÜSSEN als Sicherheitsereignis mit
  Konto und betroffenen Mandaten protokolliert werden, Abrufe vor der Ausgabe. Ohne Protokoll DARF VERA keine Daten ausgeben.

#### Schutz und Löschung

- **FR-021**: Der Server MUSS alle Eingaben prüfen. Unbekannte, fremde und falsch geformte Übergaben und Mandate MÜSSEN sich gleich
  verhalten. Je Konto und Kalendertag sind höchstens 50 Änderungen an Übergaben möglich, je 10 Minuten höchstens 300 Abrufe.
- **FR-022**: Namen und andere Mandatsinhalte DÜRFEN weder in der gespeicherten Übergabe noch in Logs, Adressen, Sicherheitsereignissen oder
  im Browser-Speicher stehen. Die gespeicherte Übergabe nennt Mandate nur mit Kennung und Nummer.
- **FR-023**: Beendete Übergaben MÜSSEN nach zwei Jahren gelöscht werden, wie Lesezugriffe (docs/data-retention.md, D5). Offene enden nicht von
  selbst. Der Eintrag im Änderungsprotokoll bleibt so lange wie das Mandat.

### Key Entities

- **Übergabe**: bisherige und neue Vertrauensperson, wer sie angeboten hat, Grund, Mandate mit Kennung und Nummer, Stand (offen,
  angenommen, abgelehnt, zurückgezogen) mit Zeitpunkten und den nicht übergegangenen Mandaten.
- **Mandat**: wechselt die zuständige Vertrauensperson; sonst ändert sich nichts.
- **Meldung „Übergabe“**: Verweis auf die übergegangenen Mandate, beide Personen und Grund, mit dem Bearbeitungsstand aus 046.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson bietet 100 Mandate in unter 2 Minuten an; die neue nimmt sie in unter 1 Minute an.
- **SC-002**: Nach der Annahme werden 100 % der geprüften Zugriffe der bisherigen Person auf übergegangene Mandate, ihre Versionen, Dokumente,
  Fotos, Schreiben, Rückfragen und Entwürfe abgewiesen.
- **SC-003**: Zu 100 % der übergegangenen Mandate gibt es genau einen Eintrag im Änderungsprotokoll, und je Übergabe genau eine Meldung.
- **SC-004**: Zu keinem Zeitpunkt hat ein Mandat zwei oder keine zuständige Vertrauensperson, auch nicht nach einem Abbruch.
- **SC-005**: Die Annahme von 1.000 Mandaten dauert höchstens 10 Sekunden.
- **SC-006**: Vor der Annahme enthält keine der geprüften Antworten an die neue Person einen Namen, eine Anschrift, eine Summe oder eine
  Bankverbindung.

## Assumptions

- Die Zustimmung des Mitglieds und das Gespräch zwischen den Vertrauenspersonen finden außerhalb von VERA statt.
- Interne Bemerkungen, Schreiben, Fotos und abgelegte Dokumente gehen mit über. Die Auswahl weist darauf hin.
- Eine Genehmigung durch die Geschäftsstelle ist nicht nötig; sie wird informiert (#78).
- Alle Vertrauenspersonen dürfen Name und Telefon der anderen sehen. Beides steht auf jedem Versicherungsschein.
- Unter „kann nicht mehr handeln“ fällt nur, was ein Administrator durch Sperren des Kontos festgestellt hat. Wer die Rolle
  „Vertrauensperson“ nicht mehr hat, aber weiter arbeitet, bekommt sie für die Übergabe zurück.
- Das ändert 001 FR-012 und 003 FR-003: Die Zuständigkeit wechselt nur durch eine angenommene Übergabe.

## Out of Scope

- Einhebegebühr und ihre Aufteilung zwischen den Vertrauenspersonen.
- Neuer Versicherungsschein oder Schreiben an das Mitglied aus Anlass der Übergabe.
- E-Mail oder andere Benachrichtigung außerhalb von VERA.
- Zeitlich begrenzte Vertretung mit Zugriff beider Personen.
- Übergabe an einen anderen Verein.
