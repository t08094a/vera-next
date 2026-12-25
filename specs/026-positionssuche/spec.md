# Feature Specification: Suche nach Versicherungspositionen

**Feature Branch**: `026-positionssuche`

**Created**: 2026-12-24

**Status**: Draft

**Issue**: [#57](https://github.com/t08094a/vera-next/issues/57)

**Input**: User description: "Issue #57 „Suche nach Versicherungspositionen“. Eine Vertrauensperson
findet Versicherungspositionen in ihren eigenen Mandaten, z. B. „Wo ist der Traktor XY versichert?“
oder alle Positionen mit einem bestimmten Kennzeichen. Suche über Titel, Beschreibung, Bemerkungen
und Sonderfelder (z. B. Kfz-Kennzeichen, Hersteller, FIN, Maschinen); Ergebnis zeigt Mandat,
Versicherungssumme/Gruppe und Position, mit Sprung dorthin; Vertrauensperson nur eigene Mandate;
optional: Suche innerhalb eines Mandats (Filter in der Positionsliste). Offen: Sollen auch
Positionen früherer Versionen gefunden werden (#54)? Mandatsinhalte liegen verschlüsselt (001 R20).
Abgrenzung: Filtern der Mandatsliste ist #77, Auswertungen der Geschäftsstelle sind #91. Rahmen:
Lesezugriffe vor der Ausgabe protokollieren (ADR 0007); keine Suchbegriffe oder Mandatsdaten in
Adressen, Protokollen, Ereignissen und Browser-Speicher. …"

## Clarifications

### Session 2026-12-24

- Q: Sollen auch Positionen gefunden werden, die nur noch in älteren abgeschlossenen Versionen
  stehen? → A (Jochen): B – ja, mit der Auswahl „auch frühere Versionen“; ohne sie bleibt es beim
  aktuellen Stand (FR-006, FR-007).
- Q: Gehört der Filter in der Positionsliste eines geöffneten Mandats zu diesem Feature? → A
  (Jochen): B – nein, er wird ein eigenes Issue (Nicht Teil dieses Features).
- Q: Soll die Suche außer den Angaben der Position auch den Namen des Versicherungsnehmers und die
  Namen von Gruppen, Räumen und Gebäuden berücksichtigen? → A (Jochen): Es kommt darauf an, wo
  gesucht wird. Im geöffneten Mandat wird nur dort gesucht; in der Mandatsübersicht werden alle
  eigenen Mandate einbezogen, und dann helfen zusätzlich Name des Versicherungsnehmers, Raum und
  Gebäude (FR-001, FR-002, FR-003).
- Q: Wie sollen die Treffer erscheinen, wenn innerhalb eines geöffneten Mandats gesucht wird? → A
  (Jochen): Als Trefferliste; ein Klick springt zur Position, und die Liste bleibt geöffnet, damit
  man schnell zum nächsten Treffer kommt. Gesucht wird nur in der geöffneten Version bzw. im
  Entwurf, auf Auswahl auch in älteren Versionen (FR-006, FR-012).
- Q: Soll die Trefferliste auch dann offen bleiben, wenn aus der Mandatsübersicht gesucht und ein
  Treffer in einem Mandat geöffnet wird? → A (Jochen): A – ja, die ganze Liste bleibt neben dem
  Mandat offen, auch mit Treffern anderer Mandate (FR-012).
- Q: Soll die Trefferliste den Text einer internen Bemerkung anzeigen, wenn der Suchbegriff nur dort
  gefunden wurde? → A (Jochen): B – nein, nur „gefunden in: Bemerkung intern“ ohne den Text (FR-009).
- Q: Soll ein Treffer zeigen, dass das Mandat gekündigt ist, auch wenn es noch bis zum Vertragsende
  läuft? → A (Jochen): A – ja, „gekündigt zum …“ bzw. „ausgeschlossen zum …“ (FR-010).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet, Regeln ergänzt (Jochen
  2026-12-24): Zweck der gezeigten Angaben und Länge der Textausschnitte (FR-009), Kennungen im Link
  (FR-011), Drucken und verspätete Antworten (FR-012), nicht lesbare Mandate, Wiederherstellung und
  Schlüsselpflege (FR-013), eigene Ereignisart (FR-015), abgewiesene und gleichzeitige Suchen
  (FR-017), Verzicht auf zusätzliche Daten (FR-018), Dokumentation (FR-020).
- Nach `/speckit-analyze` (Jochen 2026-12-24): Vorrang der Kennzeichnungen nur für Fassungen aus
  abgeschlossenen Versionen (FR-010); Reihenfolge der Treffer aus älteren Versionen (FR-008);
  Fundstellen nur aus der Position, Name aus der gefundenen Fassung (FR-009); falsch geformte
  Mandatskennung wie unbekannt (FR-014).
- Beim Planen (2026-12-24):
  - Gesucht wird nach dem Entschlüsseln, ohne Suchindex; gemessen 0,4 s für 1.000 Mandate und 1,8 s
    mit 5.000 Versionen (research R1). FR-018 ist damit erfüllt: Es entstehen keine zusätzlichen Daten.
  - Kennzeichnung „ändert sich ab …“ ergänzt (FR-010); feste Zeitgrenze von 15 Sekunden (FR-013).

## Ausgangslage

- Positionen sieht die Vertrauensperson nur im geöffneten Mandat. Weiß sie nicht, zu welchem
  Mandat ein Gegenstand gehört, muss sie die Mandate einzeln öffnen.
- Mandatsinhalte sind je Mandat verschlüsselt gespeichert (001 R20). 001 hat die Suche deshalb
  ausdrücklich ausgeklammert.
- Eine Vertrauensperson kann bis zu 1.000 Mandate betreuen (001 SC-004).
- Die Mandatsseite zeigt bei offener Version deren Stand als Entwurf, sonst den Stand der letzten
  abgeschlossenen Version (020 FR-012). Versichert ist, was in der abgeschlossenen Version steht:
  Eine in der offenen Version neu angelegte Position ist noch nicht versichert, eine dort entfernte
  ist es bis zum Abschluss weiterhin. Gilt eine abgeschlossene Version erst künftig, gilt bis dahin
  die vorige (020 FR-012).
- Frühere abgeschlossene Versionen bleiben mit ihren Positionen am Mandat gespeichert und einzeln
  ansehbar (020 FR-012).
- Jeder Lesezugriff auf Mandate wird vor der Ausgabe protokolliert, ohne Mandatsdaten (001 FR-045).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Einen Gegenstand in allen eigenen Mandaten finden (Priority: P1)

Ein Mitglied ruft an und nennt nur das Kennzeichen seines Traktors, oder die Vertrauensperson
erinnert sich an einen Mähdrescher, aber nicht an das Mandat. Sie gibt den Begriff in der Suche
ein, sieht alle passenden Positionen mit Mandat und Fundstelle und öffnet die richtige direkt.

**Why this priority**: Das ist der Kern von #57. Ohne die Suche bleibt nur, Mandate einzeln zu
öffnen.

**Independent Test**: Mit einem Konto mehrere Mandate mit Positionen anlegen, nach einem Kennzeichen
suchen, den Treffer öffnen und prüfen, dass die Position im richtigen Mandat hervorgehoben ist.

**Acceptance Scenarios**:

1. **Given** mehrere eigene Mandate, in einem ein Kfz mit Kennzeichen „NEA-AB 123“, **When** die
   Vertrauensperson „nea ab123“ sucht, **Then** erscheint genau diese Position mit Mandatsnummer,
   Name des Versicherungsnehmers, Versicherungssumme, Gruppe, Titel und Betrag, und das Feld
   „Kennzeichen“ ist als Fundstelle genannt.
2. **Given** ein Kfz der Fahrzeugart „Traktor“ mit Hersteller „Fendt“ und dem Titel „Vario 724“,
   **When** sie „traktor fendt“ sucht, **Then** wird die Position gefunden, obwohl die beiden
   Wörter in verschiedenen Feldern stehen.
3. **Given** eine Trefferliste, **When** sie einen Treffer öffnet, **Then** öffnet VERA das Mandat,
   und die Position ist sichtbar und hervorgehoben.
4. **Given** Treffer in mehreren Mandaten, **When** sie einen Treffer öffnet, **Then** bleibt die
   ganze Trefferliste neben dem Mandat offen, und ein Klick auf einen Treffer eines anderen Mandats
   öffnet dieses; geht sie zurück zur Mandatsübersicht, stehen Suchbegriff und Treffer noch da.
5. **Given** ein Begriff, der nur in der internen Bemerkung einer Position steht, **When** sie
   sucht, **Then** erscheint die Position mit „gefunden in: Bemerkung intern“, aber ohne den Text
   der Bemerkung.
6. **Given** ein Begriff ohne passende Position, **When** sie sucht, **Then** sagt VERA „Keine
   Position gefunden“ und nennt, was durchsucht wurde (alle eigenen Mandate oder nur dieses).
7. **Given** zwei Mitglieder mit je einem Traktor, eines heißt Huber, **When** sie in der
   Mandatsübersicht „huber traktor“ sucht, **Then** erscheint nur der Traktor von Huber.
8. **Given** ein geöffnetes Mandat, **When** sie dort sucht, **Then** erscheinen nur Positionen
   dieses Mandats, auch wenn andere eigene Mandate passende Positionen enthalten.
9. **Given** mehrere Treffer in einem geöffneten Mandat, **When** sie den ersten anklickt, **Then**
   springt VERA zur Position, die Trefferliste bleibt geöffnet, und ein Klick auf den nächsten
   Treffer springt weiter.

---

### User Story 2 - Erkennen, ob der Gegenstand versichert ist (Priority: P1)

Die Vertrauensperson will wissen, ob der Gegenstand heute versichert ist. Ein Treffer aus einem
Entwurf darf nicht wie ein versicherter Gegenstand aussehen.

**Why this priority**: Eine falsche Auskunft „ist versichert“ kann im Schadenfall Geld kosten.

**Independent Test**: In einem Mandat mit abgeschlossener Version 1 eine Version 2 öffnen, eine
Position neu anlegen, eine ändern und eine entfernen; alle drei suchen und die Kennzeichnung prüfen.

**Acceptance Scenarios**:

1. **Given** eine Position, die in der offenen Version neu ist, **When** sie gefunden wird, **Then**
   trägt der Treffer „Entwurf – noch nicht abgeschlossen“.
2. **Given** eine Position der letzten abgeschlossenen Version, die in der offenen Version entfernt
   wurde, **When** danach gesucht wird, **Then** erscheint sie mit „in der offenen Version
   entfernt“, und der Treffer öffnet die letzte abgeschlossene Version.
3. **Given** ein archiviertes Mandat, **When** die Vertrauensperson ohne weitere Auswahl sucht,
   **Then** fehlen seine Positionen; wählt sie „auch archivierte Mandate“, erscheinen sie mit der
   Kennzeichnung „archiviert“.
4. **Given** ein zum Jahresende gekündigtes, noch laufendes Mandat, **When** eine seiner Positionen
   gefunden wird, **Then** trägt der Treffer „gekündigt zum 31.12.“ mit Jahr.

---

### User Story 3 - Frühere Versicherung nachschlagen (Priority: P2)

Ein Mitglied fragt, ob ein verkaufter Anhänger früher versichert war und bis wann. Die
Vertrauensperson sucht mit „auch frühere Versionen“ und sieht, in welcher Version er zuletzt stand.

**Why this priority**: Selten gebraucht, aber ohne die Suche müsste sie jede alte Version jedes
Mandats einzeln öffnen (Jochen 2026-12-24).

**Independent Test**: Eine Position mit Version 1 abschließen, mit Version 2 entfernen; mit und ohne
„auch frühere Versionen“ suchen und den Treffer öffnen.

**Acceptance Scenarios**:

1. **Given** eine mit Version 2 entfernte Position, **When** ohne weitere Auswahl gesucht wird,
   **Then** erscheint sie nicht; mit „auch frühere Versionen“ erscheint sie mit „nicht mehr
   versichert, zuletzt in Version 1“ und dem Datum, ab dem Version 2 gilt.
2. **Given** eine weiter bestehende Position, deren Kennzeichen mit Version 2 geändert wurde,
   **When** mit „auch frühere Versionen“ nach dem alten Kennzeichen gesucht wird, **Then**
   erscheint sie einmal, mit „frühere Fassung aus Version 1“.
3. **Given** ein solcher Treffer, **When** er geöffnet wird, **Then** zeigt VERA die genannte
   Version mit der hervorgehobenen Position.

---

### User Story 4 - Nur eigene Mandate, keine Spuren (Priority: P1)

Die Suche gibt niemals Auskunft über Mandate anderer Vertrauenspersonen und hinterlässt weder auf
dem Gerät noch in Protokollen Suchbegriffe oder Mandatsdaten.

**Why this priority**: Kennzeichen und FIN sind personenbezogene Daten; eine Suche über viele
Mandate ist der schnellste Weg, sie abzugreifen.

**Independent Test**: Zwei Konten mit gleichlautenden Positionen anlegen, mit einem suchen und
prüfen, dass nur eigene Treffer und keine Hinweise auf fremde erscheinen; danach Protokolle,
Adressen und Browser-Speicher nach dem Suchbegriff durchsehen.

**Acceptance Scenarios**:

1. **Given** dasselbe Kennzeichen in einem eigenen und einem fremden Mandat, **When** gesucht wird,
   **Then** erscheint nur der eigene Treffer, und weder Anzahl noch Hinweise verraten den fremden.
2. **Given** ein Konto ohne Rolle Vertrauensperson, **When** es die Suche aufruft, **Then** wird der
   Zugriff abgewiesen und protokolliert.
3. **Given** eine Suche, **When** Protokolle und Ereignisse geprüft werden, **Then** stehen dort
   Benutzer, Zeitpunkt und die angezeigten Mandate, aber nicht der Suchbegriff.
4. **Given** der Lesezugriff lässt sich nicht protokollieren, **When** gesucht wird, **Then** gibt
   VERA keine Treffer aus und meldet, dass die Suche gerade nicht möglich ist.

### Edge Cases

- Der Begriff ist kürzer als 2 Zeichen, länger als 100 Zeichen oder besteht nur aus Leer- und
  Trennzeichen: VERA sucht nicht und nennt den Grund am Eingabefeld.
- Sonderzeichen wie `*`, `%`, `(` oder `\` gelten als gewöhnliche Zeichen, nicht als Platzhalter.
- Es gibt mehr Treffer als die Höchstzahl (FR-008): VERA sagt das und bittet, genauer zu suchen.
- Eine Position wurde seit der Suche entfernt oder ihr Mandat gelöscht: Beim Öffnen sagt VERA, dass
  sie nicht mehr vorhanden ist; das Mandat öffnet sich, sofern es noch besteht.
- Ein reduziertes Mandat (004) und seine Versionen werden nur in den noch vorhandenen Angaben
  gefunden; eingeschränkte und gelöschte Mandate nie.
- Eine Position ist in der offenen Version geändert, und nur die alte Fassung passt zum Begriff
  (z. B. altes Kennzeichen): Die Suche in allen Mandaten findet sie mit der Fassung der letzten
  abgeschlossenen Version und kennzeichnet sie als „in der offenen Version geändert“; die Suche im
  geöffneten Entwurf findet sie nur mit „auch frühere Versionen“.
- Die Suche im geöffneten Mandat findet nichts: VERA nennt die durchsuchte Version und weist auf
  „auch frühere Versionen“ hin, falls es solche gibt.
- Die Sitzung endet auf der Trefferseite: Nach der Anmeldung ist die Suche leer.
- Ein einzelnes Mandat lässt sich nicht lesen: Die Suche liefert die übrigen Treffer und sagt, dass
  das Ergebnis unvollständig ist, statt eine falsche Fehlanzeige zu geben.

## Requirements *(mandatory)*

### Functional Requirements

**Suchen**

- <a id="fr-001"></a>**FR-001**: Vertrauenspersonen MÜSSEN an zwei Stellen nach Positionen suchen
  können; die Stelle bestimmt den Suchbereich (Jochen 2026-12-24): in der Mandatsübersicht in allen
  eigenen Mandaten, im geöffneten Mandat nur in diesem. Das Suchfeld MUSS den Suchbereich nennen.
  Die Suche startet erst auf ausdrückliche Auslösung (Schaltfläche oder Eingabetaste), nicht schon
  beim Tippen.
- <a id="fr-002"></a>**FR-002**: Die Suche MUSS diese Angaben einer Position berücksichtigen: Titel,
  Beschreibung, Bemerkung intern und extern; beim Kfz Kennzeichen, Hersteller, Modell, Fahrzeugart
  und FIN; bei der Maschine Fabrikat, Typ, Seriennummer, Baujahr, Ausführung und Maschinenart; beim
  Erntewert die Fruchtart; beim Einzelstück Bauart/Typ, Baujahr, Kennzeichen und Seriennummer. Bei
  Fahrzeug-, Maschinen- und Fruchtart zählt die angezeigte Bezeichnung (z. B. „Traktor“). Zum
  Eingrenzen MUSS sie zusätzlich die Namen von Gruppe, Raum und Gebäude der Position
  berücksichtigen, bei der Suche in allen Mandaten auch den Namen des Versicherungsnehmers (Person
  oder Firma). Alle übrigen Angaben werden nicht durchsucht, insbesondere Bankverbindung, Anschrift,
  Kontaktdaten, Bemerkungen zum Mandat, Beträge, Mengen und Fotos.
- <a id="fr-003"></a>**FR-003**: Eine Position MUSS als Treffer gelten, wenn jedes Wort des
  Suchbegriffs in mindestens einer der Angaben aus FR-002 vorkommt, auch als Wortteil und in
  verschiedenen Angaben, und mindestens ein Wort in einer Angabe der Position selbst. „huber
  traktor“ findet also den Traktor von Huber; „huber“ allein zeigt nicht alle Positionen dieses
  Mitglieds. Groß- und Kleinschreibung sind unerheblich; „ä/ae“, „ö/oe“, „ü/ue“ und „ß/ss“ gelten
  als gleich.
- <a id="fr-004"></a>**FR-004**: Bei Kennzeichen, FIN und Seriennummer MÜSSEN Leerzeichen,
  Bindestriche, Punkte und Schrägstriche im Suchbegriff und in der Angabe unerheblich sein („NEA-AB
  123“, „NEAAB123“ und „nea ab 123“ finden dasselbe).
- <a id="fr-005"></a>**FR-005**: Der Suchbegriff MUSS nach dem Entfernen äußerer Leerzeichen 2 bis
  100 Zeichen lang sein und mindestens einen Buchstaben oder eine Ziffer enthalten; der Server MUSS
  andere Eingaben mit Feldfehler abweisen, ebenso Steuerzeichen, unbekannte Angaben und die Auswahl
  „auch archivierte Mandate“ bei der Suche in einem Mandat. Kein Zeichen wirkt als Platzhalter oder
  Befehl.

**Umfang**

- <a id="fr-006"></a>**FR-006**: Welche Versionen durchsucht werden, hängt vom Suchbereich ab
  (Jochen 2026-12-24):
  - In allen Mandaten: der Stand, den die Mandatsseite zeigt (bei offener Version deren Entwurf,
    sonst die letzte abgeschlossene Version), dazu bei offener Version die letzte abgeschlossene
    Version und, wenn diese erst künftig gilt, die heute gültige. So fehlt kein heute versicherter
    Gegenstand.
  - Im geöffneten Mandat: nur die geöffnete Version bzw. der geöffnete Entwurf. Das Suchfeld gibt
    es auch in der Ansicht einer früheren Version; dann gilt es für diese.
  - Mit „auch frühere Versionen“ in beiden Fällen zusätzlich alle älteren abgeschlossenen Versionen.

  Dieselbe Position erscheint je Mandat höchstens einmal, mit der ersten passenden Fassung in dieser
  Reihenfolge: geöffneter Stand bzw. Stand der Mandatsseite, dann die abgeschlossenen Versionen von
  der neuesten zur ältesten.
- <a id="fr-007"></a>**FR-007**: Die Suche in allen Mandaten MUSS ohne weitere Auswahl die aktiven
  Mandate durchsuchen, mit „auch archivierte Mandate“ zusätzlich die archivierten. Im geöffneten
  Mandat entfällt diese Auswahl: Durchsucht wird dieses Mandat, auch wenn es archiviert ist. Beide
  Auswahlen sind unabhängig voneinander und anfangs nicht gewählt. Eingeschränkte und gelöschte
  Mandate (004) DÜRFEN nie gefunden werden, Entwürfe aus Formularen (025) ebenso wenig.

**Ergebnis**

- <a id="fr-008"></a>**FR-008**: Die Trefferliste MUSS die Anzahl der Treffer nennen, nach
  Mandatsnummer und innerhalb des Mandats wie auf der Mandatsseite geordnet sein, Treffer aus
  älteren Versionen dahinter, neuere Versionen zuerst. Sie zeigt höchstens 200 Treffer; gibt es
  mehr, MUSS VERA das sagen und zum Eingrenzen auffordern.
- <a id="fr-009"></a>**FR-009**: Jeder Treffer MUSS zeigen: Mandatsnummer, Name des
  Versicherungsnehmers, Versicherungssumme, Gruppe bzw. Gebäude und Raum (falls vorhanden), Titel,
  Betrag und Anzahl sowie die Fundstelle (Bezeichnung und Wert des Feldes), wenn der Begriff nicht
  im Titel steht; von längeren Texten höchstens einen Ausschnitt von 160 Zeichen. Fundstellen
  kommen nur aus der Position selbst, nicht aus Name, Gruppe oder Gebäude; der gezeigte Name ist der
  der gefundenen Fassung. Diese Angaben sind
  nötig, um den richtigen Gegenstand unter ähnlichen zu erkennen; weitere DÜRFEN nicht erscheinen,
  insbesondere keine Bankverbindung. Bei der internen Bemerkung DARF nur „gefunden in: Bemerkung
  intern“ erscheinen; ihr Text DARF auch in der Antwort des Servers nicht stehen (Jochen
  2026-12-24): Sie enthält eigene Einschätzungen der Vertrauensperson, und die Liste bleibt neben
  Mandaten anderer Mitglieder offen (FR-012). Beschreibung und externe Bemerkung beschreiben den
  Gegenstand und sind für den Versicherungsnehmer bestimmt; sie erscheinen als Ausschnitt.
- <a id="fr-010"></a>**FR-010**: Jeder Treffer MUSS kennzeichnen, wenn er nicht dem heute gültigen
  Stand entspricht, mit genau einer dieser Angaben. Eine Fassung, die nur im Entwurf steht, trägt
  die Kennzeichnung des Entwurfs. Bei einer Fassung aus einer abgeschlossenen Version geht die
  Abweichung durch eine andere abgeschlossene Version der durch den Entwurf vor:
  - „Entwurf – noch nicht abgeschlossen“: nur in der offenen Version vorhanden;
  - „in der offenen Version geändert“ bzw. „in der offenen Version entfernt“;
  - „gilt ab …“: Diese Fassung ist neu oder geändert und gilt erst mit einer künftigen Version;
  - „entfällt ab …“ bzw. „ändert sich ab …“: heute gültig, mit einer künftigen Version entfernt bzw.
    geändert;
  - „nicht mehr versichert, zuletzt in Version N“ mit dem Datum, ab dem die folgende Version gilt;
  - „frühere Fassung aus Version N“: Die Position besteht weiter, aber nur ihre frühere Fassung
    passt zum Begriff;
  - Zusätzlich zum Stand der Position den Status des Mandats, wie in der Mandatsliste: „gekündigt
    zum …“, auch solange das Mandat noch läuft, „ausgeschlossen zum …“ oder „archiviert“ (Jochen
    2026-12-24).
- <a id="fr-011"></a>**FR-011**: Ein Treffer MUSS sich öffnen lassen: VERA zeigt das Mandat in der
  Version, aus der der Treffer stammt, und darin die Position sichtbar und hervorgehoben. Ist die
  Position nicht mehr vorhanden, MUSS VERA das sagen. Im Link DÜRFEN nur die zufälligen Kennungen von
  Mandat und Position (001 FR-057) und die Versionsnummer stehen.
- <a id="fr-012"></a>**FR-012**: Die Trefferliste MUSS nach dem Öffnen eines Treffers vollständig
  geöffnet bleiben, in beiden Suchbereichen und auch, wenn der Treffer eine andere Version oder ein
  anderes Mandat öffnet (Jochen 2026-12-24). Der gewählte Treffer ist in der Liste gekennzeichnet.
  Sie bleibt mit Suchbegriff und Auswahl erhalten, bis die Vertrauensperson sie schließt, neu sucht
  oder Mandatsübersicht und Mandate verlässt; die Treffer einer Suche im geöffneten Mandat enden mit
  dem Verlassen dieses Mandats. Nach dem Neuladen der Seite, dem Abmelden oder dem Ende der Sitzung
  ist sie leer; eine Antwort, die erst nach Schließen, neuer Suche oder Abmelden eintrifft, wird
  verworfen. Beim Drucken einer Seite DÜRFEN Suchfeld und Trefferliste nicht erscheinen. Die Liste
  DARF die hervorgehobene Position nicht verdecken, auch nicht auf schmalen Bildschirmen.
- <a id="fr-013"></a>**FR-013**: Eine Suche endet spätestens nach 15 Sekunden mit den bis dahin
  gefundenen Treffern. Konnte VERA nicht alle Mandate durchsuchen, MUSS die Trefferliste
  als unvollständig gekennzeichnet sein; „Keine Position gefunden“ DARF nur nach einer
  vollständigen Suche erscheinen. Das gilt auch für ein nicht lesbares Mandat, etwa während der
  Schlüsselpflege; der Betrieb erfährt davon im technischen Protokoll, nur mit der Kennung des
  Mandats. Während einer Wiederherstellung (004) ist die Suche gesperrt wie alle Mandatsfunktionen.

**Schutz**

- <a id="fr-014"></a>**FR-014**: Die Suche MUSS nur Konten mit der Rolle Vertrauensperson
  offenstehen und nur Mandate berücksichtigen, für die das Konto zuständig ist; der Server MUSS das
  bei jeder Suche unabhängig von der Oberfläche prüfen. Die Suche in einem fremden Mandat MUSS sich
  verhalten wie die in einem nicht vorhandenen und protokolliert werden, ebenso eine falsch geformte
  Kennung. Antworten DÜRFEN keine
  Rückschlüsse auf fremde Mandate zulassen.
- <a id="fr-015"></a>**FR-015**: Jede Suche MUSS vor der Ausgabe als Lesezugriff protokolliert
  werden, mit Benutzer, Zeitpunkt und den Mandaten, deren Treffer ausgegeben werden (bei der Suche
  in einem Mandat immer mit diesem), auch wenn es keine Treffer gibt. Mandate, die durchsucht, aber
  nicht angezeigt wurden, stehen nicht im Protokoll. Die Suche MUSS eine eigene Ereignisart haben,
  damit auffälliges Suchen erkennbar ist. Ohne Protokolleintrag DÜRFEN keine Treffer ausgegeben
  werden (001 FR-045).
- <a id="fr-016"></a>**FR-016**: Suchbegriff und Mandatsdaten DÜRFEN weder in Adressen, im Verlauf, in
  technischen Protokollen, Ereignissen und Fehlermeldungen stehen noch auf dem Endgerät gespeichert
  werden; das Suchfeld DARF keine frühere Eingabe vorschlagen. Nach Sitzungsende und Abmelden DÜRFEN
  Suchbegriff und Treffer nicht mehr sichtbar sein.
- <a id="fr-017"></a>**FR-017**: Suchen MÜSSEN je Vertrauensperson auf 60 je 10 Minuten begrenzt
  sein; darüber weist VERA sie ab, nennt den Grund und protokolliert das Ereignis wie bei den
  übrigen Mengenbegrenzungen (001 FR-056). Auch abgewiesene Eingaben und Suchen in fremden Mandaten
  zählen. Mehrere Suchen zugleich sind erlaubt, etwa in zwei Fenstern; jede zählt.
- <a id="fr-018"></a>**FR-018**: Die Suche DARF keine zusätzlichen Mandatsdaten speichern: keinen
  Suchindex, keinen Zwischenspeicher und keine gespeicherten Suchen. Gespeichert werden nur der
  Zähler der Mengenbegrenzung und das Ereignis (FR-015), beide ohne Suchbegriff und Mandatsdaten.
  Die Ereignisse werden 731 Tage aufbewahrt wie alle Sicherheitsereignisse (004 FR-013).
- <a id="fr-020"></a>**FR-020**: Aufbewahrungsübersicht mit dem Hinweis zum Verzeichnis der
  Verarbeitungstätigkeiten, Sicherheitsinventar und die Beschreibung des Protokolls der Lesezugriffe
  MÜSSEN mit diesem Feature um die Suche ergänzt werden, die Liste der angenommenen Risiken um das
  Restrisiko aus den Assumptions (R-23).

**Bedienung**

- <a id="fr-019"></a>**FR-019**: Suche und Trefferliste MÜSSEN vollständig mit der Tastatur
  bedienbar sein; Anzahl der Treffer, laufende Suche und Fehler MÜSSEN auch für Screenreader
  angesagt werden. Kennzeichnungen DÜRFEN nicht allein durch Farbe erkennbar sein.

### Key Entities

- **Suchanfrage**: Begriff, Suchbereich (alle eigenen Mandate oder ein Mandat) und Auswahl „auch
  archivierte Mandate“ und „auch frühere Versionen“; wird nicht gespeichert.
- **Treffer**: eine Position mit Mandat, Versicherungssumme, Gruppe, Fundstelle und Kennzeichnung
  (Version, Abweichung vom gültigen Stand, Status des Mandats); entsteht je Suche und wird nicht
  gespeichert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Eine Vertrauensperson findet und öffnet eine Position, von der sie
  nur Kennzeichen oder Bezeichnung kennt, in höchstens 30 Sekunden.
- <a id="sc-002"></a>**SC-002**: Bei 1.000 Mandaten mit je 50 Positionen steht das Ergebnis in 95 %
  der Suchen nach höchstens 3 Sekunden; mit „auch frühere Versionen“ bei durchschnittlich 5
  Versionen je Mandat nach höchstens 10 Sekunden. Die Suche in einem Mandat dauert in 95 % der
  Fälle höchstens 2 Sekunden.
- <a id="sc-003"></a>**SC-003**: Mit je einem eindeutigen Wert in jeder Angabe aus FR-002 findet die
  Suche 100 % dieser Positionen.
- <a id="sc-004"></a>**SC-004**: 0 Treffer oder Hinweise aus fremden, eingeschränkten oder
  gelöschten Mandaten in allen geprüften Fällen.
- <a id="sc-005"></a>**SC-005**: Nach Suchen mit eindeutigen Markerwerten finden sich in
  Protokollen, Ereignissen, Adressen, Fehlermeldungen und Browser-Speicher 0 Vorkommen; zu 100 % der
  Suchen gibt es einen Protokolleintrag.
- <a id="sc-006"></a>**SC-006**: 100 % der Treffer, die nicht dem heute gültigen Stand entsprechen,
  sind nach FR-010 gekennzeichnet, ebenso 100 % der Treffer aus gekündigten Mandaten.

## Assumptions

- Die Suche ersetzt nicht das Filtern der Mandatsliste: Sie findet Positionen, nicht Mandate. Der
  Name des Versicherungsnehmers grenzt nur ein; Ort und Mandatsnummer sind keine Suchfelder (#77).
- Es sucht nur die Vertrauensperson. Eine Suche der Geschäftsstelle (#91) oder der Mitglieder (#87)
  bekommt mit deren Feature eigene Regeln.
- „Auch archivierte Mandate“ ist wie in der Mandatsliste (001 FR-023) eine bewusste Auswahl; die
  Vorgabe beantwortet die Frage nach bestehenden Verträgen.
- Mindest- und Höchstlänge, Höchstzahl der Treffer, Suchen je 10 Minuten und Höchstdauer sind technische
  Schutzgrenzen und stehen deshalb nicht in den Einstellungen (Jochen 2026-12-22). Fachliche
  Grenzwerte gibt es in diesem Feature nicht.
- Tippfehlertoleranz und verwandte Begriffe (z. B. „Schlepper“ für „Traktor“) sind nicht nötig;
  Wortteile genügen.
- Die offene Trefferliste kann neben einem Mandat Angaben anderer Mitglieder zeigen. Das ist
  bewusst so (Jochen 2026-12-24); schaut ein Mitglied mit auf den Bildschirm, schließt die
  Vertrauensperson die Liste.

- Restrisiko: Eine übernommene Sitzung könnte mit 60 Suchen zu je 200 Treffern in 10 Minuten bis zu
  12.000 Treffer abrufen. Das ist weniger als heute schon mit 300 geöffneten Mandaten je 10 Minuten
  möglich ist (001 FR-056; bei 50 Positionen je Mandat 15.000). Eigene Ereignisart und
  Mengenbegrenzung machen es erkennbar. Angenommen von Jochen am 2026-12-24 (R-23).

## Nicht Teil dieses Features

- Filter in der Positionsliste eines geöffneten Mandats zum Ausblenden unpassender Zeilen
  (eigenes Issue [#125](https://github.com/t08094a/vera-next/issues/125)).
- Filtern und Sortieren der Mandatsliste (#77).
- Suche und Auswertungen der Geschäftsstelle über alle Mandate (#91).
- Gespeicherte Suchen, Export oder Druck der Trefferliste.
- Suche in Entwürfen (025), Fotos und Dokumenten.
