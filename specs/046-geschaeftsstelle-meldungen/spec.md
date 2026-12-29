# Feature Specification: Meldungen an die Geschäftsstelle

**Feature Branch**: `046-geschaeftsstelle-meldungen`

**Created**: 2026-12-29

**Status**: Draft

**Issues**: [#78](https://github.com/t08094a/vera-next/issues/78), [#62](https://github.com/t08094a/vera-next/issues/62)

**Input**: User description: "Rolle Geschäftsstelle; VERA meldet der Geschäftsstelle neue und aktualisierte Mandate
(abgeschlossene Versionen) mit Änderungszusammenfassung und Versicherungsschein; Meldungen mit Status neu, gesehen, erledigt.
Schließt #62 ein."

## Ausgangslage

- Schließt eine Vertrauensperson eine Version ab (020), erfährt die Geschäftsstelle davon nur auf Papier.
- Die Geschäftsstelle besteht aus Geschäftsführer und Schreibkraft (Jochen im Issue, 2026-12-18). Beide haben bisher in VERA
  keinen Zugriff auf Versicherungsscheine (001 FR-010, 021 FR-013).
- 030 (Kündigung und Rücknahme) und 042 (Wechsel des Versicherungsnehmers) verweisen für den Hinweis an die Geschäftsstelle auf
  dieses Feature.
- VERA kann keine E-Mails senden.

## Clarifications

### Session 2026-12-29 (`/speckit-clarify`)

Jochen hat fünf Fragen beantwortet:

- Q: Was sieht die Geschäftsstelle zu einer Meldung? → A: Nur den Versicherungsschein, dazu eine Zusammenfassung ohne einzelne
  Positionen (FR-010, FR-011).
- Q: Darf sie Rückfragen stellen oder zurückweisen? → A: Rückfrage als Text; die Vertrauensperson sieht und beantwortet sie in VERA.
  Kein Zurückweisen (FR-014, FR-020 bis FR-025).
- Q: Haben Geschäftsführer und Schreibkraft dieselben Rechte? → A: Nein, zwei Rollen. Nur der Geschäftsführer erledigt, die
  Schreibkraft liest nur (FR-001, FR-012).
- Q: Mit welchen Rollen dürfen sie kombiniert werden? → A: Mit allen, auch mit Administrator (FR-004). Das ändert 001 FR-015.
- Q: Wie wird benachrichtigt? → A: Nur als Hinweis in VERA (FR-015).

Daraus abgeleitet und von Jochen bestätigt („passt“, 2026-12-29): Nur das Öffnen durch den Geschäftsführer macht eine Meldung
„gesehen“; sonst verschwände sie aus seiner Zahl, wenn die Schreibkraft zuerst liest. Nach einer Antwort ist die Meldung wieder
„neu“. Erledigen schließt eine unbeantwortete Rückfrage. Ihm genannt und nicht beanstandet: Nur der Geschäftsführer schreibt
Rückfragen, und niemand gibt sich eine der Rollen selbst.

Festgelegt statt gefragt, weil es aus Vorgängern folgt oder leicht zu ändern ist: #62 geht hier auf, als Information ohne Freigabe.
Kündigung, Aufhebung und Löschung werden mitgemeldet, weil 030 dafür auf #78 verweist (FR-006, FR-007). Erledigte Meldungen bleiben
zwei Jahre (FR-019).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Neue und aktualisierte Mandate sehen und erledigen (Priority: P1)

Der Geschäftsführer meldet sich an und sieht im Menü, dass es neue Meldungen gibt. Er öffnet eine Meldung, liest, was sich geändert
hat, sieht den Versicherungsschein an und markiert die Meldung als erledigt. Die Schreibkraft liest dieselben Meldungen und sieht, wer
sie erledigt hat.

**Why this priority**: Das ersetzt den Papierweg und ist der Zweck des Features.

**Independent Test**: Eine Vertrauensperson schließt Version 1 und später Version 2 ab. Ein Konto mit der Rolle „Geschäftsführer“
sieht zwei Meldungen, öffnet eine mit Versicherungsschein und erledigt sie; ein Konto mit der Rolle „Schreibkraft“ sieht den neuen
Status und kann ihn nicht ändern.

**Acceptance Scenarios**:

1. **Given** ein Entwurf, **When** die Vertrauensperson Version 1 abschließt, **Then** steht in der Liste der Geschäftsstelle eine
   Meldung „Neues Mandat“ mit Status „neu“.
2. **Given** ein Mandat mit Version 1, **When** Version 2 mit höherer, niedrigerer oder gleicher Gesamtsumme abgeschlossen wird,
   **Then** entsteht eine Meldung „Erhöhung“, „Reduzierung“ oder „Datenänderung“ mit Gesamtsumme vorher und nachher.
3. **Given** eine neue Meldung, **When** der Geschäftsführer sie öffnet, **Then** wird sie „gesehen“, und Person und Zeitpunkt sind für
   alle in der Geschäftsstelle sichtbar; öffnet die Schreibkraft sie, bleibt sie „neu“.
4. **Given** eine geöffnete Meldung, **When** der Versicherungsschein aufgerufen wird, **Then** erscheint genau die Seite
   „Versicherungsschein“ der gemeldeten Version, ohne Inhalt und Anlagen.
5. **Given** eine gesehene Meldung, **When** der Geschäftsführer sie als erledigt markiert, **Then** verschwindet sie aus den offenen Meldungen und
   steht unter „Erledigt“ mit Person und Zeitpunkt; sie lässt sich wieder öffnen.
6. **Given** der Abschluss einer Version scheitert, **Then** gibt es keine Meldung; scheitert das Speichern der Meldung, ist auch die
   Version nicht abgeschlossen.
7. **Given** die Schreibkraft, **When** sie eine Meldung erledigen, wieder öffnen oder eine Rückfrage schreiben will, **Then** gibt es
   dafür keine Aktion, und der Server weist den Versuch ab.

---

### User Story 2 - Rollen der Geschäftsstelle vergeben (Priority: P1)

Ein Administrator gibt den Konten der Geschäftsstelle die Rolle „Geschäftsführer“ oder „Schreibkraft“ und entzieht sie wieder.

**Why this priority**: Ohne die Rollen sieht niemand die Meldungen.

**Independent Test**: Rolle vergeben, Meldungen aufrufen, Rolle entziehen, der nächste Aufruf wird abgewiesen.

**Acceptance Scenarios**:

1. **Given** ein freigeschaltetes Konto, **When** ein Administrator eine der Rollen vergibt, **Then** sieht es Meldungen, aber keine
   fremden Mandate, keine Verwaltung, keinen Export und keinen Beitragseinzug.
2. **Given** ein Konto mit einer der Rollen, **When** sie entzogen wird, **Then** weist der Server schon die nächste Anfrage ab.
3. **Given** ein Administrator, **When** er sich selbst eine der Rollen geben will, **Then** weist der Server das ab; **When** ein
   anderer Administrator sie ihm gibt, **Then** sieht er Meldungen und Versicherungsscheine.
4. **Given** ein Konto mit den Rollen Vertrauensperson und Geschäftsführer, **Then** stehen beide Bereiche im Menü.
5. **Given** ein Konto ohne die Rollen, auch Administrator, Vertrauensperson, Export und Lastschrift, **Then** sind Liste, Meldung und
   Versicherungsschein nicht zugänglich.

---

### User Story 3 - Von Kündigung und Löschung erfahren (Priority: P2)

Die Geschäftsstelle erfährt, wenn eine Kündigung oder ein Ausschluss erfasst oder aufgehoben wurde und wenn ein schon gemeldetes
Mandat nach Widerspruch oder als Fehlanlage gelöscht wurde.

**Why this priority**: Ohne diese Meldungen führt die Geschäftsstelle Mandate weiter, die es nicht mehr gibt; 030 verweist dafür
hierher.

**Independent Test**: An einem gemeldeten Mandat eine Kündigung erfassen und zurücknehmen; an einem anderen einen Widerspruch
erfassen. Die Meldungen erscheinen, der gelöschte Inhalt nirgends mehr.

**Acceptance Scenarios**:

1. **Given** ein aktives Mandat, **When** eine Kündigung oder ein Ausschluss erfasst wird, **Then** entsteht eine Meldung mit Art,
   Eingang und Vertragsende.
2. **Given** ein gekündigtes Mandat, **When** die Kündigung zurückgenommen oder als irrtümlich entfernt wird, **Then** entsteht eine
   Meldung „Kündigung aufgehoben“.
3. **Given** ein gemeldetes Mandat, **When** es nach Widerspruch oder als Fehlanlage gelöscht wird, **Then** verschwinden alle seine
   Meldungen, und eine neue nennt nur noch die Mandatsnummer und dass es gelöscht wurde.
4. **Given** ein nie gemeldetes Mandat, **When** es gelöscht wird, **Then** entsteht keine Meldung.
5. **Given** ein gekündigtes Mandat, das auf 0,00 € gesetzt und als Reduzierung gemeldet ist, **When** die Kündigung wegfällt, **Then**
   sagt die Meldung zur Reduzierung, dass ihre Version aufgehoben ist, und „Kündigung aufgehoben“ nennt die wieder geltende Version.

---

### User Story 4 - Rückfrage stellen und beantworten (Priority: P2)

Dem Geschäftsführer ist an einer Meldung etwas unklar. Er schreibt eine Rückfrage. Die Vertrauensperson sieht nach der Anmeldung über
ihrer Mandatsliste, dass eine Rückfrage wartet, öffnet das Mandat und antwortet dort. Die Meldung erscheint beim Geschäftsführer wieder
als neu, mit der Antwort.

**Why this priority**: Ersetzt den Anruf und hält die Klärung beim Vorgang; die Meldungen sind aber auch ohne sie nützlich.

**Independent Test**: Rückfrage zu einer Meldung schreiben, als zuständige Vertrauensperson antworten, Antwort an der Meldung lesen.

**Acceptance Scenarios**:

1. **Given** eine geöffnete Meldung, **When** der Geschäftsführer eine Rückfrage schreibt, **Then** steht sie an der Meldung, und die
   zuständige Vertrauensperson sieht über ihrer Mandatsliste einen Hinweis mit Verweis auf das Mandat.
2. **Given** eine offene Rückfrage, **When** die Vertrauensperson am Mandat antwortet, **Then** verschwindet der Hinweis, die Meldung
   ist wieder „neu“ und zeigt Frage und Antwort mit Zeitpunkt.
3. **Given** eine offene Rückfrage, **When** der Geschäftsführer die Meldung erledigt, **Then** ist die Rückfrage geschlossen, der
   Hinweis verschwindet, und eine Antwort ist nicht mehr möglich.
4. **Given** eine offene Rückfrage, **When** eine zweite zur selben Meldung geschrieben wird, **Then** weist der Server sie ab.
5. **Given** eine andere Vertrauensperson, **Then** sieht sie weder Hinweis noch Rückfrage und kann nicht antworten.
6. **Given** eine gerade eingegangene Antwort, **When** der Geschäftsführer die Meldung erledigt, ohne die Antwort gesehen zu haben,
   **Then** weist der Server das ab und VERA zeigt die Antwort.

### Edge Cases

- Zwei Geschäftsführer öffnen oder erledigen dieselbe Meldung gleichzeitig: Es zählt die erste; die zweite sieht den gespeicherten Stand.
- Ein Mandat aus dem Altsystem (024) schließt Version 1 ab: Die Meldung heißt „Übernahme aus dem Altsystem“, nicht „Neues Mandat“.
- Versionen, die VERA beim Start selbst für ältere Mandate anlegt (020), und Abschlüsse vor diesem Feature lösen keine Meldung aus.
- Mehrere Versionen desselben Mandats: je Abschluss eine Meldung. Jede zeigt den Schein ihrer Version.
- Eine Version mit Wechsel des Versicherungsnehmers (042) trägt den Hinweis darauf; der Name ist der dieser Version.
- Das gespeicherte Dokument ist beschädigt: VERA liefert nichts aus, meldet das in der Oberfläche und protokolliert es (021 FR-015).
- Das Mandat ist nach 004 eingeschränkt oder gelöscht: Eine noch offene Meldung sagt nur, dass das Mandat nicht mehr verfügbar ist,
  und lässt sich erledigen.
- Es gibt noch kein Konto mit einer der Rollen: Meldungen entstehen trotzdem und warten.
- Eine Person ist Vertrauensperson und Geschäftsführer: Sie sieht auch Meldungen zu eigenen Mandaten, darf sie erledigen und eigene
  Rückfragen beantworten.
- Ein Konto hat beide Rollen der Geschäftsstelle: Es hat die Rechte des Geschäftsführers.
- Das Mandat ist gekündigt oder archiviert: Eine Rückfrage lässt sich weiter stellen und beantworten, solange es nicht eingeschränkt
  oder gelöscht ist.
- Das Mandat wird gelöscht, eingeschränkt oder gekürzt (004): Rückfragen und Antworten verschwinden mit.
- Erledigen und Antworten gleichzeitig: Genau eines gelingt; das andere wird mit Grund abgewiesen.
- Hunderte offene Meldungen: Die Liste blättert; die Zahl im Menü zählt alle neuen.

## Requirements *(mandatory)*

### Functional Requirements

#### Rolle

- **FR-001**: VERA MUSS die Rollen „Geschäftsführer“ und „Schreibkraft“ kennen, jede mit eigenem Konto. Beide lesen Meldungen und
  Versicherungsscheine. Nur der Geschäftsführer DARF eine Meldung erledigen, wieder öffnen und Rückfragen schreiben.
- **FR-002**: Meldungen und die darüber erreichbaren Versicherungsscheine DÜRFEN nur Konten mit einer dieser Rollen, vollständiger
  Anmeldung mit beiden Faktoren und Freigabe sehen. Die Rollen geben kein weiteres Recht: keinen Zugriff auf Mandate, Inhalt, Fotos, interne
  Bemerkungen, Schreiben, Anlagen, Verwaltung, Export und Beitragseinzug.
- **FR-003**: Administratoren MÜSSEN die Rollen wie jede andere vergeben und entziehen können (002 FR-023), nach erneuter Anmeldung und
  mit Sicherheitsereignis. Ein Entzug MUSS ab der nächsten Anfrage wirken.
- **FR-004**: Beide Rollen DÜRFEN mit jeder anderen verbunden sein, auch mit „Administrator“. Ein Administrator DARF sie sich nicht
  selbst geben, auch nicht bei gleichzeitigen Änderungen; dafür braucht es einen anderen Administrator. Das ergänzt 001 FR-015: Die
  Rolle „Administrator“ allein gibt weiterhin keinen Zugriff auf Mandatsinhalte.

#### Meldungen

- **FR-005**: Beim Abschluss jeder Version durch eine Vertrauensperson MUSS eine Meldung entstehen, zusammen mit der Version oder gar
  nicht. Ihre Art ist „Neues Mandat“, „Übernahme aus dem Altsystem“, „Erhöhung“, „Reduzierung“ oder „Datenänderung“ (020 FR-009).
- **FR-006**: Beim Erfassen einer Kündigung oder eines Ausschlusses und beim Aufheben (Rücknahme oder irrtümlich erfasst) MUSS je eine
  Meldung entstehen, zusammen mit der Änderung oder gar nicht, sofern zu dem Mandat schon eine Version abgeschlossen ist.
- **FR-007**: Wird ein Mandat nach Widerspruch oder als Fehlanlage gelöscht und gab es dazu Meldungen, MÜSSEN diese in derselben
  Änderung entfernt und durch eine Meldung „Mandat gelöscht“ ersetzt werden, die nur die Mandatsnummer nennt.
- **FR-008**: Eine Meldung MUSS selbst keine Mandatsinhalte speichern, nur den Verweis auf Mandat und Version, Art, Zeitpunkt und
  Bearbeitungsstand. Alles andere liest VERA beim Anzeigen aus dem Mandat.
- **FR-009**: Die Geschäftsstelle MUSS eine Liste der Meldungen sehen, getrennt nach „Offen“ (neu und gesehen) und „Erledigt“, neueste
  zuerst, seitenweise. Jede Zeile nennt Zeitpunkt, Art, Mandatsnummer, Versicherungsnehmer, Vertrauensperson, Gesamtsumme und Status.
- **FR-010**: Eine geöffnete Meldung MUSS zusätzlich zeigen: Nummer und „gültig ab“ der Version, Gesamtsumme vorher und nachher, die
  geänderten Versicherungssummen, die Anzahl neuer, geänderter und entfernter Positionen, einen Wechsel des Versicherungsnehmers sowie
  eine Kündigung mit Art, Eingang und Vertragsende. Bei einer aufgehobenen Version über 0,00 € (045) MUSS sie Tag und Aufhebung
  nennen; eine spätere Version vergleicht sie mit der, die davor galt. Einzelne Positionen, Bemerkungen und Schreiben DARF sie nicht zeigen.
- **FR-011**: Aus einer Meldung zu einer Version MUSS sich die Seite „Versicherungsschein“ genau dieser Version ansehen, drucken und
  herunterladen lassen. Die Seiten mit dem Inhalt DARF der Server nicht ausliefern.
- **FR-026**: Hat die Vertrauensperson zu dieser Version unterschriebene Versicherungsscheine abgelegt (044), MUSS die Meldung sie mit
  Zeitpunkt nennen und ansehen, drucken und herunterladen lassen, auch bei einer aufgehobenen Version. Es ist die Datei, wie sie
  abgelegt wurde, mit allen Seiten. Andere unterschriebene Dokumente und andere Versionen DARF sie nicht zeigen. Jeder Abruf zählt und
  steht im Protokoll wie beim Versicherungsschein. Das Ablegen selbst ergibt keine neue Meldung.

#### Bearbeitungsstand

- **FR-012**: Eine Meldung ist „neu“, bis ein Geschäftsführer sie öffnet, dann „gesehen“. Ein Geschäftsführer MUSS eine gesehene Meldung
  als „erledigt“ markieren und wieder öffnen können; danach ist sie „gesehen“. Der Stand gilt für alle gemeinsam.
- **FR-013**: VERA MUSS zu jedem Wechsel des Stands Person und Zeitpunkt festhalten und zeigen, wer die Meldung zuerst gesehen und wer
  sie zuletzt erledigt hat. Bei gleichzeitigen Änderungen DARF keine verloren gehen oder doppelt zählen.
- **FR-014**: Die Geschäftsstelle DARF weder eine Meldung zurückweisen noch das Mandat ändern.
- **FR-015**: Das Menü MUSS die Zahl der neuen Meldungen zeigen. Andere Benachrichtigungen gibt es nicht.

#### Rückfragen

- **FR-020**: Ein Geschäftsführer MUSS zu einer nicht erledigten Meldung, deren Mandat verfügbar ist, eine Rückfrage als Text schreiben
  können (1 bis 2.000 Zeichen, mehrzeilig, ohne Steuerzeichen). Je Meldung DARF höchstens eine offen sein; höchstens 20 insgesamt.
- **FR-021**: Die zuständige Vertrauensperson MUSS über ihrer Mandatsliste sehen, zu welchen eigenen Mandaten Rückfragen offen sind, und
  am Mandat alle Rückfragen mit Antworten lesen. Andere Vertrauenspersonen DÜRFEN davon nichts erfahren.
- **FR-022**: Nur die zuständige Vertrauensperson DARF antworten, einmal je Rückfrage, mit denselben Regeln für den Text. Frage und
  Antwort sind danach unveränderlich. Die Antwort MUSS die Meldung in derselben Änderung wieder auf „neu“ setzen.
- **FR-023**: Erledigen MUSS eine offene Rückfrage in derselben Änderung ohne Antwort schließen. Eine Meldung mit ungelesener Antwort
  DARF nicht erledigt werden.
- **FR-024**: Texte von Rückfragen und Antworten sind Mandatsdaten: Sie MÜSSEN wie das Mandat verschlüsselt sein und bei Kürzung,
  Löschung und Schlüsselwechsel des Mandats mitbehandelt werden (004). Sie enden spätestens mit ihrer Meldung (FR-019).
- **FR-025**: Beide Formulare MÜSSEN darauf hinweisen, dass die andere Seite den Text liest. Die Vertrauensperson sieht als Absender
  „Geschäftsstelle“, die Geschäftsstelle den Namen der Vertrauensperson.

#### Protokoll, Schutz und Löschung

- **FR-016**: Jeder Lesezugriff (Liste, Meldung, Versicherungsschein, Rückfragen am Mandat) MUSS vor der Ausgabe mit Konto und
  betroffenen Mandaten protokolliert werden (ADR 0007); gelingt das nicht, gibt es keine Daten.
- **FR-017**: Der Server MUSS alle Eingaben prüfen. Unbekannte und nicht zugängliche Meldungen MÜSSEN sich gleich verhalten. Zugriffe
  und Änderungen MÜSSEN je Konto begrenzt sein: 600 Lesezugriffe je 10 Minuten, 500 Änderungen und 100 Antworten je Tag.
- **FR-018**: Namen, Summen, Texte der Rückfragen und andere Mandatsinhalte DÜRFEN weder in Logs, Adressen und
  Sicherheitsereignissen noch im Browser-Speicher stehen.
- **FR-019**: Erledigte Meldungen MÜSSEN zwei Jahre nach dem Erledigen gelöscht werden, wie Lesezugriffe (docs/data-retention.md, D5).
  Offene enden nicht von selbst, damit keine unbearbeitet verschwindet.
  Eingeschränkte und gelöschte Mandate (004) DARF eine Meldung nicht mehr zeigen.

### Key Entities

- **Meldung**: Verweis auf Mandat und gegebenenfalls Version, Art, Zeitpunkt, Stand (neu, gesehen, erledigt) und dessen Verlauf mit
  Person und Zeitpunkt. Nur bei gelöschten Mandaten zusätzlich die Mandatsnummer.
- **Rückfrage**: Text zu einer Meldung und ihrem Mandat, Zeitpunkt, Stand (offen, beantwortet, geschlossen) und höchstens eine Antwort.
- **Rollen „Geschäftsführer“ und „Schreibkraft“**: Recht eines Kontos, alle Meldungen des Vereins und ihre Versicherungsscheine zu
  lesen; der Geschäftsführer bearbeitet sie auch.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Zu 100 % der abgeschlossenen Versionen gibt es genau eine Meldung, sichtbar beim nächsten Aufruf der Liste.
- **SC-002**: Ein Geschäftsführer findet eine neue Meldung, sieht den Versicherungsschein an und erledigt sie in unter
  einer Minute.
- **SC-003**: 100 % der geprüften Zugriffe ohne eine der Rollen und 100 % der geprüften Änderungen durch die Schreibkraft werden
  abgewiesen, auch von Administratoren.
- **SC-004**: Keine der geprüften Antworten an die Geschäftsstelle enthält Positionen, Bemerkungen, Fotos oder Schreiben. Ausgenommen ist,
  was die Vertrauensperson selbst als unterschriebenen Versicherungsschein eingescannt hat (FR-026).
- **SC-005**: Die Liste mit 5.000 Meldungen öffnet sich in höchstens 2 Sekunden.
- **SC-006**: Zu jeder erledigten Meldung ist erkennbar, wer sie wann erledigt hat.
- **SC-007**: Eine beantwortete Rückfrage ist beim nächsten Aufruf der Liste als neue Meldung sichtbar; keine Antwort bleibt ungelesen
  in einer erledigten Meldung.

## Assumptions

- Die Seite „Versicherungsschein“ ist das „Deckblatt“ aus dem Issue. Sie enthält Name, Anschrift, IBAN und die Versicherungssummen.
- #62 geht in diesem Feature auf: Es ist eine Information, keine Freigabe.
- Die Meldung entsteht beim Abschluss der Version. Unterschreiben in VERA (#59) gibt es noch nicht.
- VERA hat noch keine echten Mandate; frühere Abschlüsse werden nicht nachgemeldet.
- #94 (gekündigtes Mandat auf 0,00 €) schließt eine Version ab und hebt sie bei einer Rücknahme wieder auf. Die Meldung zur Version
  entsteht damit von selbst. Eine eigene Meldung zur Aufhebung gibt es nicht, weil „Kündigung aufgehoben“ im selben Moment entsteht.
- Der unterschriebene Versicherungsschein aus #60 (044) wird meist erst nach dem Abschluss abgelegt. Er steht dann an der Meldung zu
  seiner Version.

## Out of Scope

- Zurückweisen einer Meldung; Fragen, die die Vertrauensperson von sich aus stellt (#68)
- Rückfragen im Datenexport (005), Prüfcodes (#73), Übergabe von Mandaten (#75), Auswertungen und Listen aller Mandate (#91, #97).
- E-Mail und andere Kanäle außerhalb von VERA.
- Hinweis an die Vertrauensperson, dass die Geschäftsstelle ihre Meldung gesehen oder erledigt hat.
- Anhänge an Rückfragen.
