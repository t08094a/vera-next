# Feature Specification: Kontofreigabe durch Administrator

**Feature Branch**: `002-kontofreigabe`

**Created**: 2026-12-01

**Status**: Draft

**Input**: User description: "Feature: Kontofreigabe durch Administrator. UseCase: Ein neues Benutzerkonto einer Vertrauensperson soll angelegt werden. Rahmenbedingungen: Um eine Massenanlage durch Bots zu erschweren, muss der Administrator vorher einen Code erzeugen, der von der neuen Vertrauensperson bei der Kontoanlage einzugeben ist. Dieser wird validiert. Solange das Konto vom Administrator nicht freigeschalten wurde, kann die Vertrauensperson nichts bearbeiten."

## Clarifications

### Session 2026-12-01

- Q: Wird der Einladungscode an die Person gebunden? → A: Nein; der Vermerk ist nur eine Gedächtnisstütze für den Administrator, die Zuordnung prüft er bei der Freigabe.
- Q: Ersetzt die Kontoanlage mit Code die Bereitstellung mit Startpasswort aus 001? → A: Ja für neue Konten; das Zurücksetzen bestehender Konten läuft weiter über ein Startpasswort.
- Q: Für wen gilt die Wartezeit nach falschen Code-Eingaben? → A: Je Browser bzw. Gerät, zusätzlich eine Obergrenze für die ganze Instanz (100 Fehlversuche je Stunde) mit vorübergehender Bremse und Meldung.
- Q: Wie lang und in welcher Form ist ein Einladungscode? → A: 12 Zeichen in drei Viererblöcken (rund 60 Bit), ohne verwechselbare Zeichen (präzisiert in FR-002: 31 Zeichen, rund 59 Bit).
- Q: Darf der Administrator, der den Code erzeugt hat, das Konto auch freischalten? → A: Ja; jeder Administrator darf freischalten, kein Vier-Augen-Prinzip.
- Q: Darf eine Vertrauensperson vor der Freigabe ihren eigenen Zugang verwalten? → A: Ja; gesperrt bleiben nur die Mandatsfunktionen.
- Q: Darf ein Konto zugleich Administrator und Vertrauensperson sein? → A: Ja, das kann vorkommen.
- Q: Wie lange werden der Rest abgelehnter Konten und die Quelladressen anonymer Versuche der Kontoanlage aufbewahrt? → A: 1 Monat.
- Q: Wer wird Administrator? → A: Der Erste, der sich an der Anwendung anmeldet (ersetzt die Anlage des ersten Administratorkontos durch den Betreiber).
- Q: Wie wird diese erste Kontoanlage geschützt? → A: Mit einem einmaligen Einrichtungscode, den nur der Betreiber erhält.
- Q: Wer vergibt die Rolle Administrator an weitere Konten? → A: Administratoren; das Wartungswerkzeug des Betreibers bleibt Notweg.
- Q: Welche Verwaltungsfunktionen verlangen eine erneute Anmeldung? → A: Alle, die Zugang schaffen: Code erzeugen, Konto freischalten, Rollen ändern; Ablehnen und Widerrufen nicht.
- Q: Wird während der Bremse jeder abgewiesene Versuch einzeln protokolliert? → A: Nein; das erste Ereignis wird protokolliert, die weiteren Abweisungen bis zum Fensterende gezählt und in einem abschließenden Ereignis zusammengefasst.
- Q: Ab wann ist eine Meldung an den Geschäftsführer notwendig? → A: Ab 10.000 abgewiesenen Code-Eingaben (je Stundenfenster).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Einladungscode erzeugen (Priority: P1)

Ein angemeldeter Administrator erzeugt für eine künftige Vertrauensperson einen Einladungscode und übergibt ihn ihr auf einem sicheren Weg außerhalb der Anwendung. Ohne einen solchen Code kann niemand ein Konto anlegen.

**Why this priority**: Der Code ist die Schranke gegen massenhafte Kontoanlage. Ohne ihn gibt es keinen kontrollierten Zugang zur Kontoanlage; alle weiteren Stories setzen darauf auf.

**Independent Test**: Als Administrator einen Code erzeugen und prüfen, dass er genau einmal vollständig angezeigt wird, in der Übersicht offener Codes mit Ablaufzeitpunkt erscheint, widerrufen werden kann und die Erzeugung protokolliert ist.

**Acceptance Scenarios**:

1. **Given** ein angemeldeter Administrator, **When** er einen Einladungscode für eine künftige Vertrauensperson erzeugt, **Then** wird der Code genau einmal vollständig angezeigt, erscheint ab dann nur noch ohne seinen Wert in der Übersicht offener Codes (mit Erzeugungs- und Ablaufzeitpunkt und Vermerk zur vorgesehenen Person), und die Erzeugung ist mit Administrator und Zeitpunkt protokolliert.
2. **Given** ein offener, unbenutzter Code, **When** der Administrator ihn widerruft, **Then** ist er sofort ungültig und der Widerruf ist protokolliert.
3. **Given** ein Benutzer ohne Rolle Administrator (z. B. eine Vertrauensperson), **When** er einen Code erzeugen, einsehen oder widerrufen will, **Then** wird der Zugriff verweigert und protokolliert.
4. **Given** ein Administrator hat die Tagesgrenze für erzeugte Codes erreicht, **When** er einen weiteren Code erzeugen will, **Then** wird die Erzeugung abgewiesen und protokolliert.

---

### User Story 2 - Konto mit Einladungscode anlegen (Priority: P2)

Die künftige Vertrauensperson ruft die Kontoanlage auf, gibt ihren Einladungscode ein und richtet ihr Konto ein. Danach ist das Konto angelegt, aber noch nicht freigeschaltet.

**Why this priority**: Das ist der eigentliche Anwendungsfall; er liefert erst zusammen mit Story 1 Nutzen und muss gegen automatisierte Massenanlage geschützt sein.

**Independent Test**: Mit einem gültigen Code ein Konto anlegen und prüfen, dass es im Zustand „Freigabe ausstehend“ entsteht und der Code verbraucht ist; mit ungültigem, abgelaufenem, widerrufenem oder bereits benutztem Code prüfen, dass kein Konto entsteht.

**Acceptance Scenarios**:

1. **Given** ein gültiger, unbenutzter Code, **When** die künftige Vertrauensperson ihn eingibt und die Kontoeinrichtung vollständig abschließt, **Then** ist ein Konto im Zustand „Freigabe ausstehend“ angelegt, der Code ist verbraucht, und die Anlage ist mit Zeitpunkt und verwendetem Code (ohne seinen Wert) protokolliert.
2. **Given** ein falscher, abgelaufener, widerrufener oder bereits verwendeter Code, **When** er eingegeben wird, **Then** entsteht kein Konto, es werden keine weiteren Angaben angenommen, und die Fehlermeldung ist neutral, ohne zu verraten, aus welchem dieser Gründe der Code abgewiesen wurde.
3. **Given** wiederholte falsche Code-Eingaben, **When** innerhalb der Wartezeit ein weiterer Versuch erfolgt, **Then** wird er auch mit gültigem Code abgewiesen und protokolliert; nach Ablauf der Wartezeit gelingt die Eingabe mit gültigem Code.
4. **Given** derselbe gültige Code wird gleichzeitig in zwei Kontoanlagen verwendet, **When** beide abgeschlossen werden, **Then** entsteht höchstens ein Konto.
5. **Given** eine begonnene, nicht abgeschlossene Kontoeinrichtung, **When** sie abgebrochen wird oder ihre Frist abläuft, **Then** entsteht kein Konto, vorläufige Angaben werden entfernt (FR-012), und der Code bleibt bis zu seinem Ablauf verwendbar.

---

### User Story 3 - Konto freischalten oder ablehnen (Priority: P3)

Der Administrator sieht alle Konten, deren Freigabe aussteht, prüft, ob das Konto zu der Person gehört, für die er den Code erzeugt hat, und schaltet es frei oder lehnt es ab.

**Why this priority**: Erst die Freigabe macht aus einem angelegten Konto eine arbeitsfähige Vertrauensperson; sie ist die zweite Schranke, falls ein Code in falsche Hände geraten ist.

**Independent Test**: Ein Konto mit Code anlegen, als Administrator freischalten und prüfen, dass die Vertrauensperson danach Mandatsfunktionen nutzen kann; ein zweites ablehnen und prüfen, dass es sich nicht mehr anmelden kann.

**Acceptance Scenarios**:

1. **Given** ein Konto im Zustand „Freigabe ausstehend“, **When** der Administrator die Liste ausstehender Freigaben öffnet, **Then** sieht er Benutzerkennung, Anlagezeitpunkt und den Vermerk des zugehörigen Codes, aber keine Zugangsdaten.
2. **Given** ein Konto im Zustand „Freigabe ausstehend“, **When** der Administrator es freischaltet und bestätigt, **Then** ist das Konto aktiv, die Freigabe ist mit Administrator und Zeitpunkt protokolliert, und die Vertrauensperson erhält spätestens mit ihrer nächsten Anfrage Zugriff auf die Mandatsfunktionen.
3. **Given** ein Konto im Zustand „Freigabe ausstehend“, **When** der Administrator es ablehnt und bestätigt, **Then** kann es sich nicht mehr anmelden, alle seine Sitzungen enden spätestens mit der nächsten Anfrage, seine Zugangsdaten werden entfernt, und die Ablehnung ist protokolliert.
4. **Given** ein bereits freigeschaltetes oder abgelehntes Konto, **When** erneut eine Freigabe oder Ablehnung übermittelt wird, **Then** wird sie abgewiesen und nichts geändert.
5. **Given** ein Benutzer ohne Rolle Administrator, **When** er eine Freigabe oder Ablehnung übermittelt, **Then** wird nichts geändert und der Versuch als Sicherheitsereignis protokolliert.

---

### User Story 4 - Warten auf Freigabe (Priority: P4)

Eine Vertrauensperson mit noch nicht freigeschaltetem Konto meldet sich an und sieht, dass ihre Freigabe aussteht. Sie kann keine Mandate sehen oder bearbeiten, wohl aber ihren eigenen Zugang verwalten.

**Why this priority**: Stellt die zweite Rahmenbedingung sicher und gibt der Person eine verständliche Rückmeldung; der Schutz selbst wird bereits durch die Zugriffsprüfung erreicht.

**Independent Test**: Mit einem Konto im Zustand „Freigabe ausstehend“ anmelden und prüfen, dass nur der Hinweis, die Abmeldung und die Verwaltung des eigenen Zugangs erreichbar sind und jeder direkte Aufruf einer Mandatsfunktion abgewiesen und protokolliert wird.

**Acceptance Scenarios**:

1. **Given** ein Konto im Zustand „Freigabe ausstehend“, **When** die Vertrauensperson sich mit beiden Faktoren anmeldet, **Then** sieht sie einen Hinweis, dass die Freigabe durch den Administrator aussteht, kann sich abmelden und ihren eigenen Zugang verwalten (Passwort, Passkeys, Ersatzcodes, Sitzungen); Mandatslisten, Mandate und Mandatsfunktionen sind nicht erreichbar.
2. **Given** ein Konto im Zustand „Freigabe ausstehend“, **When** eine Mandatsfunktion direkt aufgerufen wird (Link, geratene Adresse oder manipulierte Anfrage), **Then** wird nichts gelesen oder geändert und der Versuch protokolliert.
3. **Given** ein Konto, das während einer bestehenden Sitzung freigeschaltet wird, **When** die Vertrauensperson die Seite neu lädt, **Then** gelangt sie ohne erneute Anmeldung zu ihrer Mandatsliste.

---

### User Story 5 - Ersteinrichtung durch den ersten Administrator (Priority: P1)

Auf einer neuen Instanz gibt es noch kein Konto. Der Betreiber erzeugt einen einmaligen Einrichtungscode und übergibt ihn der Person, die die Anwendung verwalten soll. Wer sich als Erster mit diesem Code ein Konto anlegt, wird Administrator.

**Why this priority**: Ohne ersten Administrator können keine Einladungscodes erzeugt und keine Konten freigeschaltet werden; Story 1 bis 4 setzen sie voraus. Sie hat dieselbe Priorität wie Story 1 und wird vor ihr umgesetzt.

**Independent Test**: Auf einer leeren Instanz einen Einrichtungscode erzeugen, damit ein Konto anlegen und prüfen, dass es sofort freigeschaltet ist, die Rolle Administrator hat und der Einrichtungscode danach weder gilt noch neu erzeugt werden kann.

**Acceptance Scenarios**:

1. **Given** eine Instanz ohne Administrator, **When** der Betreiber einen Einrichtungscode erzeugt, **Then** wird er genau einmal auf der Konsole des Betreibers angezeigt, ein früher erzeugter Einrichtungscode wird ungültig, und die Erzeugung ist protokolliert.
2. **Given** ein gültiger Einrichtungscode, **When** eine Person ihn bei der Kontoanlage eingibt und die Einrichtung vollständig abschließt, **Then** ist ihr Konto ohne Freigabe sofort freigeschaltet, hat die Rolle Administrator, und der Einrichtungscode ist verbraucht.
3. **Given** eine Instanz mit mindestens einem Administrator, **When** der Betreiber einen Einrichtungscode erzeugen will oder ein früher erzeugter eingegeben wird, **Then** wird beides abgewiesen; die Eingabe erhält dieselbe neutrale Antwort wie ein ungültiger Einladungscode.
4. **Given** eine Instanz ohne Administrator und ohne Einrichtungscode, **When** jemand ein Konto ohne Code anlegen will, **Then** ist das nicht möglich.

---

### User Story 6 - Rolle Administrator vergeben und entziehen (Priority: P5)

Ein Administrator gibt einem freigeschalteten Konto die Rolle Administrator oder Vertrauensperson oder entzieht sie ihm.

**Why this priority**: Vertretung und Wechsel der Zuständigkeit für die Verwaltung; ohne sie hängt die Instanz an einer Person. Selten benötigt.

**Independent Test**: Mit zwei Administratoren und einer Vertrauensperson Rollen vergeben und entziehen und prüfen, dass Rechte mit der nächsten Anfrage wirken, der letzte Administrator erhalten bleibt und jede Änderung protokolliert ist.

**Acceptance Scenarios**:

1. **Given** ein Administrator, der sich soeben mit beiden Faktoren erneut ausgewiesen hat, und ein freigeschaltetes Konto einer Vertrauensperson, **When** er diesem Konto die Rolle Administrator gibt und bestätigt, **Then** hat das Konto beide Rollen, kann mit seiner nächsten Anfrage Verwaltungsfunktionen nutzen, und die Änderung ist protokolliert.
2. **Given** ein Konto mit beiden Rollen, **When** ein anderer Administrator ihm die Rolle Administrator entzieht, **Then** verliert es mit seiner nächsten Anfrage den Zugriff auf die Verwaltung und behält seine Mandate.
3. **Given** genau ein Administrator, **When** ihm die Rolle Administrator entzogen werden soll, **Then** wird das abgewiesen.
4. **Given** ein Administrator, **When** er die Rollen seines eigenen Kontos ändern will, **Then** wird das abgewiesen.
5. **Given** ein Administrator ohne erneute Anmeldung in den letzten 5 Minuten, **When** er Rollen ändern will, **Then** wird nichts geändert und eine erneute Anmeldung verlangt.

---

### Edge Cases

- Der Code wird zwischen Eingabe und Abschluss der Kontoeinrichtung widerrufen oder läuft ab: die Einrichtung wird abgewiesen, es entsteht kein Konto.
- Ein Code wurde abgefangen und von einer fremden Person verwendet: der Administrator erkennt an Vermerk und Anlagezeitpunkt (bzw. an der Rückmeldung der eigentlichen Person), dass das Konto nicht passt, und lehnt es ab; für die richtige Person erzeugt er einen neuen Code.
- Ein Konto bleibt lange im Zustand „Freigabe ausstehend“: nach 30 Tagen ohne Freigabe wird es automatisch wie abgelehnt behandelt und protokolliert.
- Ein Bot ruft die Kontoanlage massenhaft ohne gültigen Code auf: es werden keine Konten oder Angaben gespeichert, Fehlversuche führen zu Wartezeiten je Browser bzw. Gerät; verteilt er sie auf viele Geräte und Adressen, greift nach 100 Fehlversuchen je Stunde die Bremse für die ganze Instanz, und ein Sicherheitsereignis wird gemeldet. Eine berechtigte Person muss dann bis zum Ende des Stundenfensters warten.
- Die künftige Vertrauensperson gibt bei der Einrichtung ein unzulässiges Passwort ein oder bricht die Registrierung des Passkeys ab: das Konto ist erst angelegt, wenn die Einrichtung vollständig abgeschlossen ist.
- Der einzige Administrator verliert seinen Zugang: Codes können nicht erzeugt und Konten nicht freigeschaltet werden, bis der Betreiber über das Wartungswerkzeug einem anderen freigeschalteten Konto die Rolle Administrator gibt; das Zurücksetzen des Zugangs liegt außerhalb dieses Features. Ein neuer Einrichtungscode ist nicht möglich, solange ein Administrator existiert.
- Zwei Personen legen gleichzeitig mit demselben Einrichtungscode ein Konto an: höchstens eine wird Administrator; die andere Kontoanlage scheitert wie bei einem verbrauchten Einladungscode.
- Das Sicherheitsereignis zu Erzeugung, Widerruf, Kontoanlage, Freigabe, Ablehnung oder Rollenänderung kann nicht gespeichert werden: der Vorgang unterbleibt (FR-021).
- Ein Administrator schaltet ein Konto frei, während es gleichzeitig nach 30 Tagen automatisch abgelehnt wird: die zuerst wirksame Entscheidung gilt; die andere wird als bereits entschieden abgewiesen.
- Eine Person verliert vor der Freigabe Passkey und Ersatzcodes: der Administrator lehnt das wartende Konto ab und erzeugt einen neuen Code; ohne Ablehnung wird es nach 30 Tagen automatisch abgelehnt.

## Requirements *(mandatory)*

### Functional Requirements

#### Einladungscodes

- **FR-001**: Nur angemeldete Benutzer mit der Rolle Administrator DÜRFEN Einladungscodes erzeugen, einsehen und widerrufen. Jede dieser Funktionen MUSS unabhängig von der Oberfläche die Anmeldung und die Rolle prüfen. Das Erzeugen verlangt zusätzlich eine erneute Anmeldung mit beiden Faktoren innerhalb der letzten 5 Minuten (wie Mandatsverwaltung FR-051); Einsehen und Widerrufen nicht.
- **FR-002**: Ein Einladungscode MUSS zufällig erzeugt werden und aus 12 Zeichen in drei Viererblöcken bestehen (z. B. `K7QM-4XHT-9WRP`), gebildet aus einem Zeichenvorrat von 31 Zeichen (Großbuchstaben und Ziffern 2–9 ohne leicht verwechselbare Zeichen 0/O, 1/I/L), sodass er rund 59 Bit Zufall enthält. Bei der Eingabe MÜSSEN Groß- und Kleinschreibung sowie Bindestriche und Leerzeichen zwischen den Blöcken ignoriert werden. Er DARF keine personenbezogenen Daten enthalten.
- **FR-003**: Ein Code MUSS beim Erzeugen genau einmal vollständig angezeigt werden. Er DARF nicht im Klartext oder wiederherstellbar gespeichert werden, auch nicht so, dass er mit Zugriff auf die Datenbank allein durch Durchprobieren ermittelt werden kann; der dafür nötige geheime Schlüssel MUSS getrennt von der Datenbank gehalten werden. Der Codewert DARF nicht in URLs erscheinen und nicht im Browser gespeichert werden.
- **FR-004**: Beim Erzeugen MUSS der Administrator einen kurzen Vermerk zur vorgesehenen Person angeben (z. B. Name oder Bezirk), der ihm später bei der Freigabe angezeigt wird. Der Vermerk ist nur eine Gedächtnisstütze für den Administrator; bei der Kontoanlage wird er weder abgefragt noch geprüft. Er ist höchstens 60 Zeichen lang, nur für Administratoren sichtbar und MUSS gelöscht werden, sobald über das zugehörige Konto entschieden oder der Code widerrufen bzw. abgelaufen ist.
- **FR-005**: Ein Code MUSS 7 Tage nach Erzeugung ablaufen, für genau eine Kontoanlage verwendbar sein und durch den Administrator jederzeit vor seiner Verwendung widerrufen werden können. Beendete Codes (verwendet, widerrufen, abgelaufen) werden ohne Wert und ohne Vermerk 2 Jahre aufbewahrt und dann gelöscht.
- **FR-006**: Administratoren MÜSSEN eine Übersicht der offenen Codes sehen können (Vermerk, Erzeugungs- und Ablaufzeitpunkt, erzeugender Administrator), ohne Wert des Codes.
- **FR-007**: Je Administrator DÜRFEN höchstens 10 Codes je Kalendertag (Europe/Berlin) erzeugt werden; jede Erzeugung zählt, auch ein später widerrufener Code. Höchstens 20 Einladungscodes DÜRFEN gleichzeitig offen sein.

#### Kontoanlage

- **FR-008**: Die Kontoanlage MUSS ohne Anmeldung erreichbar sein, aber vor jeder weiteren Eingabe einen gültigen Einladungscode verlangen. Ohne gültigen Code DÜRFEN keine Angaben angenommen oder gespeichert werden.
- **FR-009**: Fehlermeldungen zur Code-Eingabe MÜSSEN neutral sein und DÜRFEN nicht unterscheiden, ob ein Code nie existiert hat, abgelaufen, widerrufen oder bereits verwendet ist. Scheitert der Abschluss der Einrichtung, weil die Frist abgelaufen oder der Code inzwischen ungültig ist, MUSS die Antwort für alle diese Gründe gleich sein.
- **FR-010**: Auf falsche Code-Eingaben MUSS das System je Browser bzw. Gerät wie bei der Anmeldung mit exponentiell steigenden Wartezeiten reagieren (ab dem 3. Fehlversuch 30 Sekunden, danach jeweils doppelt so lang, höchstens 15 Minuten), zusätzlich zur plattformseitigen Begrenzung je Quelladresse. Versuche während einer Wartezeit werden abgewiesen, ohne sie zu verlängern. Browser ohne Kennung (z. B. nach Löschen der Cookies) teilen sich eine gemeinsame Wartezeit.
- **FR-022**: Zusätzlich MUSS eine Obergrenze für alle falschen Code-Eingaben der Instanz gelten: höchstens 100 je Stunde. Wird sie überschritten, MUSS die Code-Eingabe für alle bis zum Ende des laufenden Stundenfensters gebremst (jeder Versuch abgewiesen, ohne ein Konto anzulegen) und ein Sicherheitsereignis erzeugt werden. Erreichen die abgewiesenen Code-Eingaben eines Stundenfensters insgesamt 10.000 (falsche Codes, Abweisungen wegen Wartezeit und wegen der Bremse), MUSS einmal je Fenster ein Sicherheitsereignis entstehen, das im Verfahren zur Protokollauswertung (Mandatsverwaltung, Voraussetzung für den Produktivbetrieb) als an den Geschäftsführer zu meldendes Ereignis gilt; darunter ist keine Meldung notwendig. Es zählen nur geprüfte falsche Codes; während einer Wartezeit oder der Bremse abgewiesene Eingaben zählen nicht. Während der Bremse werden abgewiesene Eingaben nicht einzeln protokolliert, sondern gezählt und nach Ende des Fensters in einem Ereignis mit ihrer Anzahl zusammengefasst. Die Bremse DARF bestehende Konten und deren Anmeldung nicht beeinträchtigen.
- **FR-011**: Mit gültigem Code MUSS die künftige Vertrauensperson ihr Konto vollständig einrichten: ein eigenes Passwort nach den Regeln der Anmeldung festlegen, einen Passkey registrieren und bestätigen, dass sie die einmalig angezeigten Ersatzcodes gesichert hat. Die Benutzerkennung MUSS vom System vergeben, angezeigt und für Passwortmanager speicherbar sein; sie DARF nicht aus dem Namen abgeleitet werden und ist weder wählbar noch änderbar.
- **FR-012**: Die Kontoeinrichtung MUSS innerhalb von 60 Minuten nach Eingabe des Codes abgeschlossen sein; erst mit dem Abschluss entsteht das Konto und wird der Code verbraucht. Ein Code DARF auch bei gleichzeitiger Verwendung höchstens ein Konto erzeugen. Die Inaktivitätsgrenze von 15 Minuten (Mandatsverwaltung FR-004) gilt auch während der Einrichtung; endet die Sitzung oder wird abgebrochen, ist die Einrichtung beendet und der Code bleibt gültig. Vorläufige Angaben werden bei Abbruch sofort, bei Frist- oder Sitzungsende spätestens 5 Minuten danach entfernt; Sicherheitsereignisse bleiben nach FR-021 und FR-024 erhalten.
- **FR-013**: Ein mit Einladungscode angelegtes Konto MUSS genau die Rolle Vertrauensperson und den Zustand „Freigabe ausstehend“ erhalten (Ersteinrichtung: FR-027). Rolle und Zustand DÜRFEN durch Eingaben bei der Kontoanlage weder gesetzt noch geändert werden; manipulierte Eingaben MÜSSEN abgewiesen und als Sicherheitsereignis protokolliert werden.

#### Freigabe

- **FR-014**: Solange ein Konto nicht freigeschaltet ist, DARF es keine Mandatsfunktion nutzen und keine Mandatsdaten lesen, anlegen, ändern oder löschen. Diese Prüfung MUSS bei jeder Anfrage unabhängig von der Oberfläche erfolgen und den Zugriff standardmäßig verweigern. Erlaubt sind nur Anmeldung, Abmelden, die Anzeige des Hinweises auf die ausstehende Freigabe und die Verwaltung des eigenen Zugangs aus der Mandatsverwaltung (Passwort ändern, Passkeys und Ersatzcodes verwalten, Sitzungen ansehen und beenden) mit unveränderten Regeln zu erneuter Anmeldung und Protokollierung.
- **FR-015**: Administratoren MÜSSEN eine Liste der Konten im Zustand „Freigabe ausstehend“ sehen können, mit Benutzerkennung, Anlagezeitpunkt und Vermerk des verwendeten Codes.
- **FR-016**: Administratoren MÜSSEN ein ausstehendes Konto nach ausdrücklicher Bestätigung freischalten oder ablehnen können; das Freischalten verlangt zusätzlich eine erneute Anmeldung mit beiden Faktoren innerhalb der letzten 5 Minuten, das Ablehnen nicht; das darf jeder Administrator, auch derjenige, der den verwendeten Code erzeugt hat (kein Vier-Augen-Prinzip). Freigabe und Ablehnung wirken spätestens mit der nächsten Anfrage des Kontos.
- **FR-017**: Ein abgelehntes Konto DARF sich nicht mehr anmelden; seine Sitzungen und bekannten Geräte MÜSSEN ungültig werden und seine Zugangsdaten entfernt werden. Die übrigen Angaben des Kontos (Zeitpunkte, Bezug zum Code) MÜSSEN 1 Monat nach der Ablehnung gelöscht werden; danach bleibt nur die Benutzerkennung als gesperrte Kennung ohne weitere Angaben erhalten, damit sie nicht neu vergeben wird.
- **FR-018**: Ein Konto, das 30 Tage nach Anlage nicht freigeschaltet wurde, MUSS automatisch wie abgelehnt behandelt werden.
- **FR-019**: Freigabe und Ablehnung DÜRFEN nur für Konten im Zustand „Freigabe ausstehend“ möglich sein und DÜRFEN die Rollen eines Kontos nicht verändern; Freigabe oder Ablehnung des Kontos, mit dem der Administrator selbst angemeldet ist, MUSS abgewiesen werden.
- **FR-023**: Ein Konto KANN zugleich die Rollen Administrator und Vertrauensperson haben; es hat immer mindestens eine Rolle. Die erste Rolle Administrator entsteht durch die Ersteinrichtung (FR-026). Danach DÜRFEN Administratoren die Rollen Administrator und Vertrauensperson freigeschalteter Konten vergeben und entziehen, nur nach erneuter Anmeldung mit beiden Faktoren innerhalb der letzten 5 Minuten (wie Mandatsverwaltung FR-051), nicht für das eigene Konto und nie so, dass kein Administrator mehr bleibt. Ersatzweise kann der Betreiber die Rolle Administrator über das Wartungswerkzeug vergeben oder entziehen. Rollenänderungen wirken spätestens mit der nächsten Anfrage des Kontos; jede wird als Sicherheitsereignis protokolliert. Jede Funktion MUSS die für sie nötige Rolle prüfen: Mandatsfunktionen die Rolle Vertrauensperson und die Zuständigkeit (Mandatsverwaltung FR-010), Verwaltungsfunktionen die Rolle Administrator. Die Rolle Administrator gewährt keinen Zugriff auf Mandatsinhalte; ein Konto mit beiden Rollen sieht ausschließlich die eigenen Mandate.
- **FR-020**: Über diese Funktionen DÜRFEN Administratoren weder Zugangsdaten der Vertrauensperson noch Mandatsinhalte sehen (vgl. Mandatsverwaltung FR-015).
- **FR-028**: Für jedes Konto gelten unabhängig von seinen Rollen Anmeldung, Sitzungsregeln, Wartezeiten, bekannte Geräte und Zugangsverwaltung der Mandatsverwaltung (FR-001 bis FR-008, FR-038, FR-039, FR-049 bis FR-055, FR-062) unverändert.

#### Ersteinrichtung

- **FR-026**: Solange kein Konto mit der Rolle Administrator existiert, MUSS der Betreiber über das Wartungswerkzeug einen Einrichtungscode erzeugen können; er wird genau einmal auf der Konsole des Betreibers ausgegeben, nie in Protokollen der Anwendung, hat dasselbe Format und dieselbe Speicherung wie ein Einladungscode, ist 24 Stunden gültig und macht einen früheren Einrichtungscode ungültig. Existiert ein Administrator, MUSS die Erzeugung abgewiesen werden.
- **FR-027**: Ein Einrichtungscode MUSS bei der Kontoanlage wie ein Einladungscode eingegeben werden; es gelten dieselben Regeln für Prüfung, Fehlermeldungen, Wartezeiten, Obergrenze und Einrichtung (FR-008 bis FR-012, FR-022). Das so angelegte Konto MUSS ohne Freigabe freigeschaltet sein und genau die Rolle Administrator erhalten. Mit dem ersten Administrator MUSS jeder Einrichtungscode ungültig werden; auch bei gleichzeitiger Verwendung DARF höchstens ein Konto über die Ersteinrichtung entstehen. Ohne gültigen Code DARF es keine Kontoanlage geben, auch nicht auf einer Instanz ohne Konten.

#### Protokollierung

- **FR-021**: Erzeugung, Widerruf und Ablauf von Einladungs- und Einrichtungscodes, Rollenänderungen, abgewiesene Code-Eingaben, Kontoanlage, Freigabe, Ablehnung (auch automatische) und verweigerte Zugriffe MÜSSEN als Sicherheitsereignisse mit Benutzer (sofern bekannt), Zeitpunkt und Ergebnis protokolliert werden, nie mit dem Wert eines Codes, einem Passwort, dem Vermerk oder einer eingegebenen Benutzerkennung. Kann das Ereignis nicht gespeichert werden, MÜSSEN Erzeugung, Widerruf, Kontoanlage, Freigabe, Ablehnung und Rollenänderung unterbleiben; Abweisungen bleiben bestehen, der Ausfall erscheint im technischen Log (wie in der Mandatsverwaltung).
- **FR-024**: Sicherheitsereignisse zu Versuchen der Kontoanlage, die keinem Konto zugeordnet sind (abgewiesene Code-Eingaben, Abweisungen wegen Wartezeit oder Obergrenze), MÜSSEN samt Quelladresse 1 Monat nach ihrem Entstehen gelöscht werden; Zähler für Wartezeiten und Obergrenze werden spätestens 24 Stunden nach dem letzten Versuch gelöscht.

#### Datenschutz

- **FR-025**: Vor Eingabe des Codes MUSS die Kontoanlage die Datenschutzhinweise nach Art. 13 DSGVO anzeigen (Verantwortlicher, Zweck, verarbeitete Daten einschließlich Quelladresse, Speicherdauer, Rechte); ihr Inhalt wird vom Verantwortlichen bereitgestellt.

### Key Entities *(include if feature involves data)*

- **Einladungscode**: Einmal verwendbare, zeitlich begrenzte Berechtigung zur Anlage genau eines Kontos. Attribute: geschützter Codewert, Vermerk zur vorgesehenen Person, erzeugender Administrator, Erzeugungs- und Ablaufzeitpunkt, Zustand (offen, verwendet, widerrufen, abgelaufen), ggf. angelegtes Konto.
- **Konto**: wie in der Mandatsverwaltung, ergänzt um die Rollen (Vertrauensperson, Administrator oder beide), den Freigabezustand (Freigabe ausstehend, freigeschaltet, abgelehnt), Zeitpunkt und Administrator der Freigabe bzw. Ablehnung und den verwendeten Einladungscode.
- **Einrichtungscode**: einmaliger, 24 Stunden gültiger Code des Betreibers für die Ersteinrichtung; nur solange kein Administrator existiert; höchstens einer gültig.
- **Administrator**: Konto mit der Rolle Administrator; erzeugt und widerruft Codes, schaltet Konten frei oder lehnt sie ab. Die Rolle gewährt keinen Zugriff auf Mandatsinhalte; hat das Konto zusätzlich die Rolle Vertrauensperson, gelten für seine eigenen Mandate die Regeln der Mandatsverwaltung.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ohne gültigen Einladungs- oder Einrichtungscode entsteht kein einziges Konto, auch nicht auf einer leeren Instanz. Bei voll ausgeschöpfter Obergrenze (FR-022) und 20 offenen Codes liegt die Wahrscheinlichkeit, binnen eines Jahres einen gültigen Code zu erraten, unter 10⁻⁹; nachgewiesen durch Rechnung und automatisierte Tests der Grenzen und Wartezeiten.
- **SC-002**: Ein Administrator erzeugt einen Code in unter 1 Minute; eine künftige Vertrauensperson schließt die Kontoanlage mit Code in unter 10 Minuten ab.
- **SC-003**: 100 % der Zugriffsversuche nicht freigeschalteter Konten auf Mandatsfunktionen werden abgewiesen und protokolliert.
- **SC-004**: Ein freigeschaltetes Konto kann spätestens mit seiner nächsten Anfrage nach der Freigabe Mandatsfunktionen nutzen; ein abgelehntes kann ab diesem Zeitpunkt nichts mehr tun.
- **SC-005**: Die Sicherheitsereignisse sind lückenlos: je Code genau eine Erzeugung und höchstens ein Endereignis (Verwendung, Widerruf, Ablauf); je Konto die Anlage und, sobald entschieden, genau eine Freigabe oder Ablehnung (auch automatisch); jede Rollenänderung mit Akteur und Zielkonto.
- **SC-006**: Eine neue Instanz ist vom Erzeugen des Einrichtungscodes bis zum ersten erzeugten Einladungscode in unter 15 Minuten eingerichtet; danach gibt es genau einen Administrator.

## Assumptions

- Dieses Feature setzt auf der Anmeldung aus `001-mandatsverwaltung` auf (Passwort und Passkey, Ersatzcodes, Wartezeiten, Sitzungsregeln) und verwendet deren Regeln für Passwörter und zweiten Faktor unverändert.
- Neue Konten von Vertrauenspersonen entstehen ausschließlich über die Kontoanlage mit Einladungscode; die Bereitstellung neuer Konten mit Startpasswort (001, Annahme „Konten werden außerhalb angelegt …“) entfällt. Für das Zurücksetzen eines bestehenden Kontos (z. B. bei Verlust aller Faktoren) bleiben Startpasswort und Erstanmeldung aus 001 (FR-005) erhalten; das Zurücksetzen selbst ist nicht Teil dieses Features.
- Den Einrichtungscode übergibt der Betreiber auf sicherem Weg an die Person, die die Anwendung verwalten soll; sie richtet die Instanz zeitnah nach der Bereitstellung ein.
- Der Administrator übergibt den Code außerhalb der Anwendung auf einem sicheren Weg (z. B. persönlich oder telefonisch) und vergewissert sich vor der Freigabe, dass das Konto der vorgesehenen Person gehört (z. B. durch Rückfrage nach der angezeigten Benutzerkennung).
- Die Anwendung versendet keine E-Mails oder Nachrichten; die Vertrauensperson erfährt die Freigabe bei ihrer nächsten Anmeldung oder durch den Administrator.
- Die künftige Vertrauensperson verfügt bei der Kontoanlage über einen Passkey-fähigen Sicherheitsschlüssel, ein Gerät oder einen Passwortmanager.
- Sperren, Entsperren, Zurücksetzen und Löschen freigeschalteter Konten sowie die Pflege der Kontaktdaten der Vertrauensperson sind nicht Teil dieses Features.
- Sicherheitsereignisse werden wie in der Mandatsverwaltung 2 Jahre aufbewahrt, ausgenommen die nicht zugeordneten Versuche der Kontoanlage (1 Monat, FR-024); eine Oberfläche zu ihrer Einsicht ist nicht Teil dieses Features.
