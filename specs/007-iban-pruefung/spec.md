# Feature Specification: IBAN prüfen und vervollständigen

**Feature Branch**: `007-iban-pruefung`

**Created**: 2026-12-09

**Status**: Draft

**Input**: User description: "IBAN-Eingaben sollen verifiziert und vervollständigt werden."

## Ausgangslage

- Die IBAN wird nur bei Einzugsermächtigung zusammen mit dem Kontoinhaber erfasst (001 FR-070)
  und von der zuständigen Vertrauensperson vollständig gesehen (001 Annahmen).
- Der Server prüft heute das allgemeine Format (2 Buchstaben, 2 Ziffern, 11–30 Zeichen), die
  Länge nur für Deutschland (22 Zeichen) und die Prüfziffer nach ISO 13616 (mod 97)
  (001 research R10, `IbanValidator`). Länge und Aufbau anderer Länder werden nicht geprüft;
  jedes Land mit gültiger Prüfziffer wird angenommen.
- Das Formular entfernt Leerzeichen und wandelt in Großbuchstaben (`frontend/src/shared/format/iban.ts`).
  Ob die IBAN gültig ist, erfährt die Vertrauensperson erst nach dem Speichern.
- Bankname und BIC werden weder erfasst noch angezeigt. Der Export an die Finanzbehörde
  (005 FR-003) enthält Kontoinhaber und IBAN, keine Bankangaben.

## Clarifications

### Session 2026-12-09

- Q: Was bedeutet „vervollständigen“? → A (Jochen, 2026-12-09): Prüfung schon während der
  Eingabe, und für deutsche IBANs werden Bankname und BIC aus dem Bankleitzahlenverzeichnis
  der Deutschen Bundesbank ermittelt und angezeigt; nichts verlässt VERA. Nicht enthalten:
  Berechnung der IBAN aus Kontonummer und Bankleitzahl, externe IBAN-Dienste.
- Q (Annahme): Dürfen IBANs zur Prüfung an einen externen Dienst gehen? → A: Nein. Prüfung und
  Ermittlung der Bank geschehen vollständig innerhalb von VERA (FR-010).
- Q: Wie kommt eine neue Fassung des Bankleitzahlenverzeichnisses in VERA? → A (Jochen,
  2026-12-09): VERA lädt sie selbst von der Bundesbank herunter, ohne PR und ohne Release
  (FR-013 bis FR-016). Verworfen: Erneuerung per PR, Upload durch einen Administrator.

### Session 2026-12-10

- Q: Restrisiko R-20 (Datei nicht signiert) annehmen oder abmildern? → A (Jochen, 2026-12-10):
  abmildern durch einen Hinweis an die Administratoren bei auffälligen Änderungen (FR-017).
  Auffällig ist (Auslegung, analog R-19): eine neue Fassung ändert Bankname, Ort oder BIC einer
  schon bekannten Bankleitzahl, oder VERA lehnt eine Fassung ab, außer wenn die Bundesbank nur
  nicht erreichbar war. Neue und weggefallene Bankleitzahlen sind üblich und lösen keinen Hinweis
  aus.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Fehlerhafte IBAN schon bei der Eingabe erkennen (Priority: P1)

Eine Vertrauensperson tippt im Mandatsformular eine IBAN ab, etwa vom Lastschriftformular des
Mitglieds. Noch bevor sie speichert, sieht sie am Feld, ob die IBAN vollständig und gültig ist,
und bei einem Fehler, welcher Art er ist (zu kurz, zu lang, unbekanntes Land, Prüfziffer
falsch). Während der Eingabe wird die IBAN in Vierergruppen dargestellt.

**Why this priority**: Tippfehler in der IBAN führen zu geplatzten Lastschriften im Dezember
(001 Annahmen: Einzug rückwirkend im Dezember) und damit zu Rückfragen beim Mitglied. Die
frühe Rückmeldung verhindert das an der Quelle und braucht keine Bankdaten.

**Independent Test**: Im Mandatsformular gültige und ungültige IBANs eingeben, ohne zu
speichern; die Rückmeldung am Feld prüfen. Danach speichern und prüfen, dass Server und Formular
gleich urteilen.

**Acceptance Scenarios**:

1. **Given** das Mandatsformular mit Einzugsermächtigung „Ja“, **When** die Vertrauensperson
   eine gültige IBAN mit oder ohne Leerzeichen eingibt, **Then** erscheint sie in Vierergruppen
   und das Feld zeigt „gültig“.
2. **Given** eine deutsche IBAN mit 21 Zeichen, **When** die Vertrauensperson das Feld verlässt,
   **Then** nennt das Feld „IBANs aus Deutschland haben 22 Zeichen, eingegeben sind 21“.
3. **Given** eine IBAN mit vertauschten Ziffern, **When** die Vertrauensperson das Feld
   verlässt, **Then** meldet das Feld „Prüfziffer stimmt nicht“, ohne einen Korrekturvorschlag
   zu machen.
4. **Given** eine IBAN aus einem Land außerhalb des SEPA-Raums, **When** sie gespeichert werden
   soll, **Then** wird sie im Formular und vom Server abgewiesen (FR-003).
5. **Given** eine manipulierte Anfrage, die das Formular umgeht, **When** sie eine IBAN mit
   falscher Länge für ihr Land enthält, **Then** weist der Server sie ab (001 FR-022).

---

### User Story 2 - Bank und BIC zur deutschen IBAN sehen (Priority: P2)

Nach Eingabe einer gültigen deutschen IBAN zeigt das Formular unter dem Feld Bankname, Ort und
BIC der Bank. Die Vertrauensperson kann so mit dem Mitglied abgleichen, ob es die richtige Bank
ist („Volksbank Musterstadt, GENODEF1XYZ“). Beim Öffnen eines Mandats stehen Bankname und BIC
neben der IBAN.

**Why this priority**: Eine IBAN kann eine gültige Prüfziffer haben und trotzdem zur falschen
Bank gehören, wenn zwei Fehler sich aufheben oder eine andere IBAN des Mitglieds abgeschrieben
wurde. Der Bankname macht das für Menschen sichtbar. Baut auf US1 auf, ist aber ohne US1 nicht
nötig, um Fehler zu verhindern.

**Independent Test**: Eine gültige deutsche IBAN einer bekannten Bankleitzahl eingeben und
prüfen, dass Name und BIC laut Bundesbank-Verzeichnis erscheinen; die Netzwerkaufzeichnung zeigt
keine Anfrage an Dritte.

**Acceptance Scenarios**:

1. **Given** eine gültige deutsche IBAN mit einer Bankleitzahl aus dem Verzeichnis, **When** die
   Eingabe vollständig ist, **Then** zeigt das Formular Bankname, Ort und BIC der Bank.
2. **Given** eine gültige deutsche IBAN, deren Bankleitzahl nicht im Verzeichnis steht, **When**
   die Eingabe vollständig ist, **Then** zeigt das Formular den Hinweis „Bank unbekannt, bitte
   IBAN mit dem Mitglied abgleichen“; Speichern bleibt möglich (FR-007).
3. **Given** eine gültige IBAN eines anderen SEPA-Landes, **When** die Eingabe vollständig ist,
   **Then** wird sie als gültig angezeigt, ohne Bankangaben.
4. **Given** ein gespeichertes Mandat mit deutscher IBAN, **When** die zuständige
   Vertrauensperson es öffnet, **Then** sieht sie Bankname und BIC nach dem aktuell geltenden
   Verzeichnis.
5. **Given** die Mandatsliste, **When** sie angezeigt wird, **Then** enthält sie weiterhin
   keine Bankverbindung, auch keinen Bankname (001 FR-023).

---

### Edge Cases

- Leerzeichen, Tabulatoren, geschützte Leerzeichen und Kleinbuchstaben in der Eingabe: werden
  wie heute vor der Prüfung entfernt bzw. umgewandelt; das gilt nicht als Korrektur
  (001 FR-022). Andere Zeichen (Bindestriche, Punkte) werden nicht entfernt, sondern abgewiesen.
- Eine IBAN wird eingefügt statt getippt (Zwischenablage), mit „IBAN:“ davor: abgewiesen, das
  Feld nennt das unzulässige Zeichen nicht als Wert, sondern als Art („enthält unzulässige
  Zeichen“).
- Bestehende Mandate mit IBANs, die nach den neuen Länderregeln ungültig sind (falsche Länge
  eines anderen Landes, Land außerhalb des SEPA-Raums): bleiben unverändert gespeichert; beim
  Öffnen zeigt das Mandat einen Hinweis, und eine Änderung des Mandats ist erst nach Korrektur
  der IBAN speicherbar.
- Das Bankleitzahlenverzeichnis ist abgelaufen (neuere Fassung der Bundesbank gilt bereits),
  weil der Download scheitert oder abgeschaltet ist: Prüfung und Anzeige arbeiten mit der
  vorhandenen Fassung weiter; der Betrieb wird darauf hingewiesen (FR-009).
- Die Bundesbank-Seite ist nicht erreichbar, ändert ihren Aufbau oder liefert eine Datei, die
  die Feldregeln verletzt oder unplausibel ist (z. B. die Hälfte der Banken fehlt): die neue
  Fassung wird nicht übernommen, die bisherige bleibt in Gebrauch, der Betrieb wird gewarnt
  (FR-014, FR-015).
- Mehrere Instanzen von VERA laden gleichzeitig: dieselbe Fassung wird nur einmal übernommen.
- Eine Bankleitzahl ist im Verzeichnis zur Löschung vorgemerkt oder hat einen Nachfolger:
  angezeigt wird der Eintrag, wie er im Verzeichnis steht; VERA ändert die IBAN nicht.
- Eine Bankleitzahl hat mehrere Einträge (Filialen): angezeigt wird der Haupteintrag
  (Merkmal „bankleitzahlführender Zahlungsdienstleister“).
- Prüfziffer gültig, aber Kontonummer innerhalb der deutschen IBAN nach dem
  Prüfzifferverfahren der Bank ungültig: wird in diesem Feature nicht erkannt (Out of Scope).
- Ein Administrator kommt neu hinzu: er sieht die noch nicht abgelaufenen Hinweise der letzten
  100 Tage, bis er sie bestätigt (FR-017).
- Die Bundesbank ist tagelang nicht erreichbar: kein Hinweis; läuft die Fassung in Gebrauch ab,
  meldet das Betriebsprotokoll `BANK_DIRECTORY_EXPIRED` (FR-009).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Das System MUSS eine IBAN nach Land prüfen: Ländercode aus einer festen Liste,
  Länge und Aufbau des länderspezifischen Teils (Ziffern/Buchstaben je Stelle) nach dem
  IBAN-Register (ISO 13616) sowie die Prüfziffer (mod 97).
- **FR-002**: Formular und Server MÜSSEN nach denselben Regeln urteilen. Die Prüfung im Formular
  ist Hilfe zur Eingabe; maßgeblich bleibt die Prüfung des Servers (Constitution II).
- **FR-003**: Zulässig sind nur IBANs der Länder des SEPA-Lastschriftverfahrens; alle anderen
  Ländercodes MÜSSEN abgewiesen werden.
- **FR-004**: Das Formular MUSS während der Eingabe zeigen, ob die IBAN gültig ist, und beim
  Verlassen des Feldes einen Fehler mit seiner Art benennen: unzulässige Zeichen, Land nicht
  zulässig, Länge (mit erwarteter und eingegebener Zeichenzahl), Aufbau, Prüfziffer. Es DARF
  keinen Korrekturvorschlag machen und die Eingabe nicht verändern außer durch Entfernen von
  Leerzeichen und Großschreibung.
- **FR-005**: Das Formular MUSS die IBAN in Vierergruppen darstellen; gespeichert wird sie wie
  bisher ohne Leerzeichen in Großbuchstaben.
- **FR-006**: Für eine gültige deutsche IBAN MUSS das System aus der Bankleitzahl
  (Stellen 5–12) Bankname, Ort und BIC nach dem Bankleitzahlenverzeichnis der Deutschen
  Bundesbank ermitteln und im Formular sowie in der Detailansicht des Mandats anzeigen.
- **FR-007**: Steht die Bankleitzahl einer sonst gültigen deutschen IBAN nicht im Verzeichnis,
  MUSS das System darauf hinweisen; die IBAN DARF deshalb nicht abgewiesen werden.
- **FR-008**: Bankname, Ort und BIC DÜRFEN NICHT im Mandat gespeichert werden; sie werden bei
  jeder Anzeige aus dem geltenden Verzeichnis ermittelt. Änderungsprotokoll, Mandatsliste und
  Export an die Finanzbehörde bleiben unverändert.
- **FR-009**: Das Verzeichnis MUSS mit seiner Fassung und seinem Gültigkeitszeitraum vorliegen.
  Ist der Gültigkeitszeitraum abgelaufen, MUSS das System das im Betriebsprotokoll melden und
  weiterarbeiten.
- **FR-010**: Für Prüfung und Ermittlung der Bank DÜRFEN weder IBAN noch Bankleitzahl noch
  andere Daten aus VERA an Dienste außerhalb von VERA übermittelt werden. Einzige Verbindung
  nach außen dieses Features ist der Abruf des öffentlichen Verzeichnisses nach FR-013 (daneben
  besteht nur die Passwortprüfung aus 001 FR-054).
- **FR-011**: Abgewiesene IBANs MÜSSEN wie bisher mit Feldname und Fehlercode, ohne
  Eingabewert, beantwortet werden; IBANs und Bankleitzahlen DÜRFEN NICHT in technischen
  Protokollen erscheinen (001 research R10, R11).
- **FR-012**: Das Verzeichnis DARF nur angemeldeten Vertrauenspersonen bereitgestellt werden.
  Die Ermittlung der Bank während der Eingabe DARF weder IBAN noch Bankleitzahl an den Server
  oder an Dritte senden.

- **FR-013**: Das System MUSS mindestens einmal täglich prüfen, ob die Deutsche Bundesbank eine
  neue Fassung des Verzeichnisses veröffentlicht hat, und sie ohne Zutun von Menschen herunterladen
  und übernehmen. Abgerufen werden DÜRFEN nur Adressen der Bundesbank über HTTPS.
- **FR-014**: Eine heruntergeladene Fassung MUSS vor der Übernahme vollständig nach den
  Feldregeln geprüft werden und plausibel sein (Größe, Zahl der Einträge, Anteil weggefallener
  Bankleitzahlen gegenüber der bisherigen Fassung). Verletzt sie eine Regel, DARF sie nicht
  übernommen werden; die bisherige Fassung bleibt in Gebrauch.
- **FR-015**: Jede Übernahme und jede abgelehnte Fassung MUSS mit Fassung, Gültigkeit, Zahl der
  Einträge und Grund protokolliert werden (Betriebsprotokoll und Sicherheitsereignis), ohne
  Inhalte des Verzeichnisses.
- **FR-016**: Der automatische Abruf MUSS sich im Betrieb abschalten lassen (z. B. für
  Umgebungen ohne Internetzugang). Dann und vor dem ersten erfolgreichen Abruf gilt die mit VERA
  ausgelieferte Fassung.
- **FR-017** (R-20): Bei einer auffälligen Änderung MUSS jeder Administrator in der Verwaltung
  einen Hinweis sehen, bis er ihn bestätigt. Auffällig ist eine übernommene Fassung, die
  Bankname, Ort oder BIC einer bekannten Bankleitzahl ändert (der Hinweis nennt diese Änderungen
  mit altem und neuem Wert, höchstens 20, und ihre Zahl), und jede abgelehnte Fassung außer
  wegen fehlender Erreichbarkeit (der Hinweis nennt den Grund). Wiederholt sich dieselbe
  Ablehnung, entsteht kein neuer Hinweis. Der Hinweis enthält keine IBAN und keine Daten von
  Mandaten.

### Key Entities

- **Bankleitzahlenverzeichnis**: von der Deutschen Bundesbank veröffentlichtes Verzeichnis der
  deutschen Bankleitzahlen mit Bankname, Ort, BIC und Merkmalen; erscheint vierteljährlich
  mit festem Gültigkeitszeitraum. Öffentliche Daten, keine personenbezogenen Daten.
- **Fassung des Verzeichnisses**: eine übernommene Ausgabe mit Gültigkeit, Herkunft (ausgeliefert
  oder heruntergeladen), Prüfsumme und Zeitpunkt der Übernahme; genau eine ist in Gebrauch.
- **Länderregeln**: je SEPA-Land Länge und Aufbau der IBAN nach dem IBAN-Register.
- **Hinweis zum Verzeichnis** (R-20): Zeitpunkt, Art (geänderte Angaben oder Ablehnung), Grund
  oder Gültigkeit der Fassung, die geänderten Einträge; dazu je Administrator der Zeitpunkt
  des zuletzt bestätigten Hinweises.
- **Bankverbindung** (bestehend, 001): Kontoinhaber und IBAN; unverändert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Jede IBAN, die der Server abweist, zeigt das Formular schon vor dem Speichern als
  ungültig an (gleiches Urteil in 100 % der Testfälle aus dem IBAN-Register und den
  Negativfällen).
- **SC-002**: Die Rückmeldung am Feld erscheint ohne merkliche Verzögerung (unter 200 ms nach
  dem letzten Zeichen), auch auf einem Mobiltelefon.
- **SC-003**: Für alle Bankleitzahlen des geltenden Verzeichnisses zeigt VERA Bankname und BIC
  übereinstimmend mit dem Verzeichnis.
- **SC-004**: Bei Eingabe und Anzeige einer IBAN gehen keine Anfragen an Hosts außerhalb von
  VERA (in der Ende-zu-Ende-Prüfung nachgewiesen).
- **SC-005**: Eine neue Fassung der Bundesbank ist spätestens einen Tag nach Beginn ihrer
  Gültigkeit in VERA in Gebrauch (sofern die Bundesbank sie bis dahin veröffentlicht hat), ohne
  dass jemand etwas tut; vorher wird sie nicht verwendet.

## Assumptions

- „Vervollständigen“ heißt Anzeige von Bankname, Ort und BIC, nicht Berechnung der IBAN aus
  Kontonummer und Bankleitzahl (Clarifications).
- Bankangaben gibt es nur für deutsche IBANs; für andere Länder gibt es kein frei verfügbares,
  lokal nutzbares Verzeichnis, und Mitglieder mit ausländischem Konto sind selten.
- Eine Fassung wird mit VERA ausgeliefert (Start ohne Internetzugang); neue Fassungen
  (März, Juni, September, Dezember) lädt VERA selbst (FR-013). Die Produktionsumgebung erlaubt
  ausgehende HTTPS-Verbindungen zu `www.bundesbank.de`.
- Die Bundesbank signiert die Datei nicht. Ihre Echtheit stützt sich auf HTTPS und die
  Plausibilitätsprüfung; eine falsche Fassung kann nur falsche Bankangaben anzeigen, nichts
  speichern oder abweisen (FR-007, FR-008).
- Die Nutzungsbedingungen der Bundesbank erlauben die Verwendung des Verzeichnisses in VERA;
  das wird im Plan belegt.

## Out of Scope

- Berechnung einer IBAN aus Kontonummer und Bankleitzahl (IBAN-Regeln der Bundesbank).
- Prüfung der Kontonummer nach den Prüfzifferverfahren der Banken.
- Prüfung, ob das Konto existiert oder dem Kontoinhaber gehört (nur über Dritte möglich).
- Bankangaben für IBANs anderer Länder.
- Speichern oder Exportieren von BIC und Bankname.
