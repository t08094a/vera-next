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
- Q: Wie lang und in welcher Form ist ein Einladungscode? → A: 12 Zeichen in drei Viererblöcken (rund 60 Bit), ohne verwechselbare Zeichen.
- Q: Darf der Administrator, der den Code erzeugt hat, das Konto auch freischalten? → A: Ja; jeder Administrator darf freischalten, kein Vier-Augen-Prinzip.
- Q: Darf eine Vertrauensperson vor der Freigabe ihren eigenen Zugang verwalten? → A: Ja; gesperrt bleiben nur die Mandatsfunktionen.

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
5. **Given** eine begonnene, nicht abgeschlossene Kontoeinrichtung, **When** sie abgebrochen wird oder ihre Frist abläuft, **Then** entsteht kein Konto, keine Angaben bleiben gespeichert, und der Code bleibt bis zu seinem Ablauf verwendbar.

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

### Edge Cases

- Der Code wird zwischen Eingabe und Abschluss der Kontoeinrichtung widerrufen oder läuft ab: die Einrichtung wird abgewiesen, es entsteht kein Konto.
- Ein Code wurde abgefangen und von einer fremden Person verwendet: der Administrator erkennt an Vermerk und Anlagezeitpunkt (bzw. an der Rückmeldung der eigentlichen Person), dass das Konto nicht passt, und lehnt es ab; für die richtige Person erzeugt er einen neuen Code.
- Ein Konto bleibt lange im Zustand „Freigabe ausstehend“: nach 30 Tagen ohne Freigabe wird es automatisch wie abgelehnt behandelt und protokolliert.
- Ein Bot ruft die Kontoanlage massenhaft ohne gültigen Code auf: es werden keine Konten oder Angaben gespeichert, Fehlversuche führen zu Wartezeiten je Browser bzw. Gerät; verteilt er sie auf viele Geräte und Adressen, greift nach 100 Fehlversuchen je Stunde die Bremse für die ganze Instanz, und ein Sicherheitsereignis wird gemeldet. Eine berechtigte Person muss dann bis zum Ende des Stundenfensters warten.
- Die künftige Vertrauensperson gibt bei der Einrichtung ein unzulässiges Passwort ein oder bricht die Registrierung des Passkeys ab: das Konto ist erst angelegt, wenn die Einrichtung vollständig abgeschlossen ist.
- Der einzige Administrator verliert seinen Zugang: Codes können nicht erzeugt und Konten nicht freigeschaltet werden, bis der Betreiber den Zugang wiederherstellt (außerhalb dieses Features).
- Das Sicherheitsereignis zu Erzeugung, Widerruf, Kontoanlage, Freigabe oder Ablehnung kann nicht gespeichert werden: der Vorgang unterbleibt.

## Requirements *(mandatory)*

### Functional Requirements

#### Einladungscodes

- **FR-001**: Nur angemeldete Benutzer mit der Rolle Administrator DÜRFEN Einladungscodes erzeugen, einsehen und widerrufen. Jede dieser Funktionen MUSS unabhängig von der Oberfläche die Anmeldung und die Rolle prüfen.
- **FR-002**: Ein Einladungscode MUSS zufällig erzeugt werden und aus 12 Zeichen in drei Viererblöcken bestehen (z. B. `K7QM-4XHT-9WRP`), gebildet aus einem Zeichenvorrat von 32 Zeichen ohne leicht verwechselbare Zeichen (0/O, 1/I/L), sodass er rund 60 Bit Zufall enthält. Bei der Eingabe MÜSSEN Groß- und Kleinschreibung sowie Bindestriche und Leerzeichen zwischen den Blöcken ignoriert werden. Er DARF keine personenbezogenen Daten enthalten.
- **FR-003**: Ein Code MUSS beim Erzeugen genau einmal vollständig angezeigt werden. Er DARF nicht im Klartext oder wiederherstellbar gespeichert werden.
- **FR-004**: Beim Erzeugen MUSS der Administrator einen kurzen Vermerk zur vorgesehenen Person angeben (z. B. Name oder Bezirk), der ihm später bei der Freigabe angezeigt wird. Der Vermerk ist nur eine Gedächtnisstütze für den Administrator; bei der Kontoanlage wird er weder abgefragt noch geprüft.
- **FR-005**: Ein Code MUSS 7 Tage nach Erzeugung ablaufen, für genau eine Kontoanlage verwendbar sein und durch den Administrator jederzeit vor seiner Verwendung widerrufen werden können.
- **FR-006**: Administratoren MÜSSEN eine Übersicht der offenen Codes sehen können (Vermerk, Erzeugungs- und Ablaufzeitpunkt, erzeugender Administrator), ohne Wert des Codes.
- **FR-007**: Je Administrator DÜRFEN höchstens 10 Codes je Tag erzeugt werden; höchstens 20 Codes DÜRFEN gleichzeitig offen sein.

#### Kontoanlage

- **FR-008**: Die Kontoanlage MUSS ohne Anmeldung erreichbar sein, aber vor jeder weiteren Eingabe einen gültigen Einladungscode verlangen. Ohne gültigen Code DÜRFEN keine Angaben angenommen oder gespeichert werden.
- **FR-009**: Fehlermeldungen zur Code-Eingabe MÜSSEN neutral sein und DÜRFEN nicht unterscheiden, ob ein Code nie existiert hat, abgelaufen, widerrufen oder bereits verwendet ist.
- **FR-010**: Auf falsche Code-Eingaben MUSS das System je Browser bzw. Gerät wie bei der Anmeldung mit exponentiell steigenden Wartezeiten reagieren (ab dem 3. Fehlversuch 30 Sekunden, danach jeweils doppelt so lang, höchstens 15 Minuten), zusätzlich zur plattformseitigen Begrenzung je Quelladresse. Versuche während einer Wartezeit werden abgewiesen, ohne sie zu verlängern.
- **FR-022**: Zusätzlich MUSS eine Obergrenze für alle falschen Code-Eingaben der Instanz gelten: höchstens 100 je Stunde. Wird sie überschritten, MUSS die Code-Eingabe für alle bis zum Ende des laufenden Stundenfensters gebremst (jeder Versuch abgewiesen, ohne ein Konto anzulegen) und ein Sicherheitsereignis zur Meldung an den Verantwortlichen erzeugt werden. Die Bremse DARF bestehende Konten und deren Anmeldung nicht beeinträchtigen.
- **FR-011**: Mit gültigem Code MUSS die künftige Vertrauensperson ihr Konto vollständig einrichten: ein eigenes Passwort nach den Regeln der Anmeldung festlegen, einen Passkey registrieren und bestätigen, dass sie die einmalig angezeigten Ersatzcodes gesichert hat. Die Benutzerkennung MUSS vom System vergeben, angezeigt und für Passwortmanager speicherbar sein; sie DARF nicht aus dem Namen abgeleitet werden.
- **FR-012**: Die Kontoeinrichtung MUSS innerhalb von 60 Minuten nach Eingabe des Codes abgeschlossen sein; erst mit dem Abschluss entsteht das Konto und wird der Code verbraucht. Ein Code DARF auch bei gleichzeitiger Verwendung höchstens ein Konto erzeugen.
- **FR-013**: Ein neu angelegtes Konto MUSS die Rolle Vertrauensperson und den Zustand „Freigabe ausstehend“ erhalten. Rolle und Zustand DÜRFEN durch Eingaben bei der Kontoanlage weder gesetzt noch geändert werden; manipulierte Eingaben MÜSSEN abgewiesen und als Sicherheitsereignis protokolliert werden.

#### Freigabe

- **FR-014**: Solange ein Konto nicht freigeschaltet ist, DARF es keine Mandatsfunktion nutzen und keine Mandatsdaten lesen, anlegen, ändern oder löschen. Diese Prüfung MUSS bei jeder Anfrage unabhängig von der Oberfläche erfolgen und den Zugriff standardmäßig verweigern. Erlaubt sind nur Anmeldung, Abmelden, die Anzeige des Hinweises auf die ausstehende Freigabe und die Verwaltung des eigenen Zugangs aus der Mandatsverwaltung (Passwort ändern, Passkeys und Ersatzcodes verwalten, Sitzungen ansehen und beenden) mit unveränderten Regeln zu erneuter Anmeldung und Protokollierung.
- **FR-015**: Administratoren MÜSSEN eine Liste der Konten im Zustand „Freigabe ausstehend“ sehen können, mit Benutzerkennung, Anlagezeitpunkt und Vermerk des verwendeten Codes.
- **FR-016**: Administratoren MÜSSEN ein ausstehendes Konto nach ausdrücklicher Bestätigung freischalten oder ablehnen können; das darf jeder Administrator, auch derjenige, der den verwendeten Code erzeugt hat (kein Vier-Augen-Prinzip). Freigabe und Ablehnung wirken spätestens mit der nächsten Anfrage des Kontos.
- **FR-017**: Ein abgelehntes Konto DARF sich nicht mehr anmelden; seine Sitzungen und bekannten Geräte MÜSSEN ungültig werden und seine Zugangsdaten entfernt werden. Seine Benutzerkennung DARF nicht neu vergeben werden.
- **FR-018**: Ein Konto, das 30 Tage nach Anlage nicht freigeschaltet wurde, MUSS automatisch wie abgelehnt behandelt werden.
- **FR-019**: Freigabe und Ablehnung DÜRFEN nur für Konten im Zustand „Freigabe ausstehend“ möglich sein; ein Administrator DARF sein eigenes Konto nicht freischalten.
- **FR-020**: Über diese Funktionen DÜRFEN Administratoren weder Zugangsdaten der Vertrauensperson noch Mandatsinhalte sehen (vgl. Mandatsverwaltung FR-015).

#### Protokollierung

- **FR-021**: Erzeugung, Widerruf und Ablauf von Codes, abgewiesene Code-Eingaben, Kontoanlage, Freigabe, Ablehnung (auch automatische) und verweigerte Zugriffe MÜSSEN als Sicherheitsereignisse mit Benutzer (sofern bekannt), Zeitpunkt und Ergebnis protokolliert werden, nie mit dem Wert eines Codes oder Passworts. Kann das Ereignis nicht gespeichert werden, MUSS der Vorgang unterbleiben.

### Key Entities *(include if feature involves data)*

- **Einladungscode**: Einmal verwendbare, zeitlich begrenzte Berechtigung zur Anlage genau eines Kontos. Attribute: geschützter Codewert, Vermerk zur vorgesehenen Person, erzeugender Administrator, Erzeugungs- und Ablaufzeitpunkt, Zustand (offen, verwendet, widerrufen, abgelaufen), ggf. angelegtes Konto.
- **Konto einer Vertrauensperson**: wie in der Mandatsverwaltung, ergänzt um den Freigabezustand (Freigabe ausstehend, freigeschaltet, abgelehnt), Zeitpunkt und Administrator der Freigabe bzw. Ablehnung und den verwendeten Einladungscode.
- **Administrator**: Benutzer mit der Rolle Administrator; erzeugt und widerruft Codes, schaltet Konten frei oder lehnt sie ab. Hat keinen Zugriff auf Mandatsinhalte.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ohne gültigen Einladungscode entsteht kein einziges Konto; in automatisierten Tests mit 10.000 zufälligen Code-Eingaben wird kein Code getroffen und kein Konto angelegt.
- **SC-002**: Ein Administrator erzeugt einen Code in unter 1 Minute; eine künftige Vertrauensperson schließt die Kontoanlage mit Code in unter 10 Minuten ab.
- **SC-003**: 100 % der Zugriffsversuche nicht freigeschalteter Konten auf Mandatsfunktionen werden abgewiesen und protokolliert.
- **SC-004**: Ein freigeschaltetes Konto kann spätestens mit seiner nächsten Anfrage nach der Freigabe Mandatsfunktionen nutzen; ein abgelehntes kann ab diesem Zeitpunkt nichts mehr tun.
- **SC-005**: Jeder Code und jedes angelegte Konto lässt sich lückenlos aus den Sicherheitsereignissen nachvollziehen (wer hat erzeugt, wann verwendet, wer hat freigeschaltet oder abgelehnt).

## Assumptions

- Dieses Feature setzt auf der Anmeldung aus `001-mandatsverwaltung` auf (Passwort und Passkey, Ersatzcodes, Wartezeiten, Sitzungsregeln) und verwendet deren Regeln für Passwörter und zweiten Faktor unverändert.
- Neue Konten von Vertrauenspersonen entstehen ausschließlich über die Kontoanlage mit Einladungscode; die Bereitstellung neuer Konten mit Startpasswort (001, Annahme „Konten werden außerhalb angelegt …“) entfällt. Für das Zurücksetzen eines bestehenden Kontos (z. B. bei Verlust aller Faktoren) bleiben Startpasswort und Erstanmeldung aus 001 (FR-005) erhalten; das Zurücksetzen selbst ist nicht Teil dieses Features.
- Administratoren melden sich wie Vertrauenspersonen mit Passwort und Passkey an. Das erste Administratorkonto einer Instanz richtet der Betreiber ein; dessen Anlage ist nicht Teil dieses Features.
- Der Administrator übergibt den Code außerhalb der Anwendung auf einem sicheren Weg (z. B. persönlich oder telefonisch) und vergewissert sich vor der Freigabe, dass das Konto der vorgesehenen Person gehört (z. B. durch Rückfrage nach der angezeigten Benutzerkennung).
- Die Anwendung versendet keine E-Mails oder Nachrichten; die Vertrauensperson erfährt die Freigabe bei ihrer nächsten Anmeldung oder durch den Administrator.
- Die künftige Vertrauensperson verfügt bei der Kontoanlage über einen Passkey-fähigen Sicherheitsschlüssel, ein Gerät oder einen Passwortmanager.
- Sperren, Entsperren, Zurücksetzen und Löschen freigeschalteter Konten sowie die Pflege der Kontaktdaten der Vertrauensperson sind nicht Teil dieses Features.
- Sicherheitsereignisse werden wie in der Mandatsverwaltung 2 Jahre aufbewahrt; eine Oberfläche zu ihrer Einsicht ist nicht Teil dieses Features.
