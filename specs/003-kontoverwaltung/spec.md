# Feature Specification: Kontoverwaltung durch Administrator

**Feature Branch**: `003-kontoverwaltung`

**Created**: 2026-12-05

**Status**: Draft

**Input**: User description: "Feature: Kontoverwaltung durch Administrator. Ein Administrator kann freigeschaltete Konten von Vertrauenspersonen sperren, entsperren und zurücksetzen. Sperren: Ein gesperrtes Konto kann sich nicht mehr anmelden; seine laufenden Sitzungen enden sofort; seine Mandate bleiben unverändert erhalten. Entsperren: Das Konto wird wieder freigeschaltet. Zurücksetzen: für den Verlust aller Faktoren (Passwort, Passkeys und Ersatzcodes weg). Der Administrator erzeugt dafür einen einmaligen, befristeten Rücksetzcode, den er der Person außerhalb der Anwendung übergibt; damit legt die Person ein neues Passwort und einen neuen Passkey fest; alle bisherigen Faktoren und Sitzungen werden ungültig. Der Rücksetzcode ersetzt das in 002 für das Zurücksetzen vorgesehene Startpasswort, damit der Administrator nie ein Passwort kennt. Alle drei Funktionen verlangen eine erneute Anmeldung des Administrators und werden mit Administrator, Zeitpunkt und betroffenem Konto protokolliert. Die betroffene Person wird bei der nächsten Anmeldung informiert. Ein Administrator kann sein eigenes Konto weder sperren noch zurücksetzen. Der letzte Administrator kann nicht gesperrt werden; für ihn bleibt das Wartungswerkzeug des Betreibers der Notweg. Der Administrator sieht dabei keine Mandatsinhalte. Die Mandate eines gesperrten Kontos bleiben bei ihm; eine Übergabe an eine andere Vertrauensperson ist nicht vorgesehen. Nicht Teil: Löschen von Konten, Pflege der Kontaktdaten, Ändern von Rollen."

## Clarifications

### Session 2026-12-05

- Q: Wann werden Passwort, Passkeys und Ersatzcodes beim Zurücksetzen ungültig? → A: Erst mit dem Abschluss des Zurücksetzens; schon beim Erzeugen des Codes wird das Konto für jede Anmeldung mit den bisherigen Faktoren gesperrt, sodass nur noch der Code eingelöst werden kann.
- Q: Wie lange ist ein Rücksetzcode gültig? → A: 24 Stunden nach Erzeugung (wie der Einrichtungscode, kürzer als der Einladungscode).
- Q: Muss beim Sperren ein Grund angegeben werden? → A: Ja, als Pflichtvermerk mit höchstens 200 Zeichen, nur für Administratoren sichtbar, nie in Sicherheitsereignissen, beim Entsperren gelöscht.
- Q: Genügt beim Einlösen der Rücksetzcode allein? → A: Nein; Benutzerkennung und Code sind Pflicht. Kennt die Person ihre Benutzerkennung nicht mehr, nennt der Administrator sie ihr bei der Übergabe des Codes aus der Kontenübersicht.
- Q: Was kann der Betreiber über das Wartungswerkzeug als Notweg tun? → A: Für jedes freigeschaltete Konto einen Rücksetzcode erzeugen sowie das Konto sperren und entsperren; den letzten Administrator sperrt er nur nach ausdrücklicher Bestätigung; alles wird protokolliert, Mandatsinhalte sieht er nie.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Konto sperren (Priority: P1)

Ein Administrator sperrt das Konto einer Vertrauensperson, etwa weil ihr Zugang in falsche Hände geraten sein könnte oder sie vorübergehend nicht mehr tätig ist. Ab sofort kann mit diesem Konto niemand mehr arbeiten; die Mandate bleiben unverändert erhalten.

**Why this priority**: Sperren ist die Sofortmaßnahme bei Verdacht auf Missbrauch. Ohne sie bleibt bei einem kompromittierten Zugang nur der Betreiber über das Wartungswerkzeug; das ist für den Alltag zu langsam.

**Independent Test**: Mit einer angemeldeten Vertrauensperson und einem Administrator das Konto sperren und prüfen, dass die laufende Sitzung mit der nächsten Anfrage endet, eine neue Anmeldung nicht gelingt, die Mandate unverändert sind und die Sperre protokolliert ist.

**Acceptance Scenarios**:

1. **Given** ein Administrator, der sich in den letzten 5 Minuten mit beiden Faktoren erneut ausgewiesen hat, und ein freigeschaltetes Konto einer Vertrauensperson, **When** er das Konto mit einem kurzen Vermerk sperrt und bestätigt, **Then** ist das Konto gesperrt, die Sperre ist mit Administrator, Zeitpunkt und betroffenem Konto protokolliert, und alle Sitzungen des Kontos enden spätestens mit seiner nächsten Anfrage.
2. **Given** ein gesperrtes Konto, **When** sich jemand mit seinen richtigen Faktoren anmelden will, **Then** entsteht keine Sitzung mit Zugriff auf Mandate oder Verwaltung; nach beiden richtigen Faktoren erfährt die Person, dass ihr Konto gesperrt ist und sie sich an den Administrator wenden soll; bei falschen Faktoren bleibt die Antwort neutral wie bei jeder fehlgeschlagenen Anmeldung.
3. **Given** ein gesperrtes Konto mit Mandaten, **When** es gesperrt bleibt, **Then** bleiben seine Mandate unverändert, sind für niemanden sonst sichtbar und laufen nach den Regeln der Mandatsverwaltung weiter (Fristen, Aufbewahrung).
4. **Given** ein Administrator, **When** er sein eigenes Konto sperren will, **Then** wird das abgewiesen.
5. **Given** zwei Administratoren, **When** sie sich gleichzeitig gegenseitig sperren oder zurücksetzen, **Then** gelingt höchstens einer der beiden Vorgänge; es bleibt immer mindestens ein handlungsfähiger Administrator (FR-008).
6. **Given** ein Administrator ohne erneute Anmeldung in den letzten 5 Minuten, **When** er ein Konto sperren will, **Then** wird nichts geändert und eine erneute Anmeldung verlangt.

---

### User Story 2 - Konto zurücksetzen (Priority: P2)

Eine Vertrauensperson hat Passwort, Passkeys und Ersatzcodes verloren. Der Administrator erzeugt für ihr Konto einen einmaligen Rücksetzcode und übergibt ihn ihr persönlich oder telefonisch. Mit Benutzerkennung und Rücksetzcode richtet sie ihren Zugang neu ein und arbeitet danach mit ihren bisherigen Mandaten weiter.

**Why this priority**: Ohne Zurücksetzen ist ein Konto nach Verlust aller Faktoren endgültig unbrauchbar, und seine Mandate sind für niemanden mehr erreichbar. Das ist im Produktivbetrieb früher oder später der Fall.

**Independent Test**: Für ein freigeschaltetes Konto einen Rücksetzcode erzeugen, prüfen, dass die alten Faktoren sofort ungültig sind, mit Benutzerkennung und Code ein neues Passwort, einen neuen Passkey und neue Ersatzcodes einrichten und danach die bisherigen Mandate unverändert sehen.

**Acceptance Scenarios**:

1. **Given** ein Administrator, der sich in den letzten 5 Minuten erneut ausgewiesen hat, und ein freigeschaltetes Konto, **When** er einen Rücksetzcode für dieses Konto erzeugt und bestätigt, **Then** wird der Code genau einmal vollständig angezeigt, das Konto ist im Zustand „Zurücksetzen ausstehend“, alle seine Sitzungen enden spätestens mit der nächsten Anfrage, seine bekannten Geräte sind ungültig, mit den bisherigen Faktoren ist keine Anmeldung mehr möglich, und die Erzeugung ist protokolliert.
2. **Given** ein Konto im Zustand „Zurücksetzen ausstehend“ und ein gültiger Rücksetzcode, **When** die Person Benutzerkennung und Code eingibt und die Einrichtung vollständig abschließt (neues Passwort, neuer Passkey, Bestätigung der neuen Ersatzcodes), **Then** ersetzen die neuen Faktoren Passwort, Passkeys und Ersatzcodes vollständig, das Konto ist wieder freigeschaltet mit unveränderten Rollen und Mandaten, der Code ist verbraucht, und der Abschluss ist protokolliert.
3. **Given** eine falsche Kombination aus Benutzerkennung und Code oder ein abgelaufener, widerrufener oder bereits verwendeter Code, **When** sie eingegeben wird, **Then** wird nichts geändert und die Antwort ist neutral, ohne zu verraten, ob die Benutzerkennung existiert oder aus welchem Grund der Code abgewiesen wurde.
4. **Given** ein Administrator, **When** er für sein eigenes Konto einen Rücksetzcode erzeugen will, **Then** wird das abgewiesen.
5. **Given** ein Konto im Zustand „Zurücksetzen ausstehend“, **When** der Administrator einen neuen Rücksetzcode erzeugt, **Then** wird der vorherige ungültig.
6. **Given** ein Rücksetzcode, der nach 24 Stunden nicht verwendet wurde, **When** er eingegeben wird, **Then** wird er abgewiesen; das Konto bleibt im Zustand „Zurücksetzen ausstehend“, bis ein neuer Code verwendet oder der Vorgang widerrufen wird.
7. **Given** ein Konto im Zustand „Zurücksetzen ausstehend“, etwa nach einem versehentlich ausgelösten Zurücksetzen, **When** der Administrator den offenen Rücksetzcode widerruft, **Then** ist das Konto wieder freigeschaltet, und die Person meldet sich mit ihren bisherigen Faktoren an.

---

### User Story 3 - Konto entsperren (Priority: P3)

Der Administrator hebt die Sperre eines Kontos wieder auf, etwa nachdem der Verdacht ausgeräumt ist. Die Vertrauensperson meldet sich danach wie gewohnt an und erfährt, dass ihr Konto entsperrt wurde.

**Why this priority**: Ohne Entsperren wäre jede Sperre endgültig. Es wird seltener gebraucht als Sperren und Zurücksetzen.

**Independent Test**: Ein gesperrtes Konto entsperren und prüfen, dass die Anmeldung mit den bisherigen Faktoren wieder gelingt, die Person einen Hinweis auf die Entsperrung sieht und ihre Mandate unverändert vorfindet.

**Acceptance Scenarios**:

1. **Given** ein Administrator, der sich in den letzten 5 Minuten erneut ausgewiesen hat, und ein gesperrtes Konto, **When** er es entsperrt und bestätigt, **Then** ist das Konto wieder freigeschaltet, die Entsperrung ist mit Administrator, Zeitpunkt und betroffenem Konto protokolliert, und der Vermerk zur Sperre wird gelöscht.
2. **Given** ein entsperrtes Konto, **When** sich die Vertrauensperson mit ihren bisherigen Faktoren anmeldet, **Then** gelingt die Anmeldung, und sie sieht einmalig einen Hinweis mit dem Zeitpunkt der Sperre und der Entsperrung.
3. **Given** ein Konto, das gesperrt wurde, während ein Zurücksetzen ausstand, **When** es entsperrt wird, **Then** ist es wieder im Zustand „Zurücksetzen ausstehend“, und ein noch gültiger Rücksetzcode kann verwendet werden.
4. **Given** ein nicht gesperrtes Konto, **When** eine Entsperrung übermittelt wird, **Then** wird sie abgewiesen und nichts geändert.

---

### User Story 4 - Übersicht der Konten (Priority: P1)

Der Administrator sieht in der bestehenden Kontenübersicht der Verwaltung bei jedem Konto seinen Zustand (freigeschaltet, gesperrt, Zurücksetzen ausstehend) und ruft dort Sperren, Entsperren und Zurücksetzen auf.

**Why this priority**: Ohne Übersicht findet der Administrator das betroffene Konto nicht und erkennt nicht, welche Konten gesperrt sind oder auf ein Zurücksetzen warten. Sie ist Voraussetzung für Story 1 bis 3.

**Independent Test**: Mit Konten in allen drei Zuständen die Übersicht öffnen und prüfen, dass Zustand, Rollen und die jeweils möglichen Funktionen angezeigt werden, aber keine Zugangsdaten und keine Mandatsinhalte.

**Acceptance Scenarios**:

1. **Given** freigeschaltete, gesperrte und auf ein Zurücksetzen wartende Konten, **When** ein Administrator die Kontenübersicht öffnet, **Then** sieht er je Konto Benutzerkennung, Rollen, Zustand, bei gesperrten Konten Vermerk und Zeitpunkt der Sperre und bei ausstehendem Zurücksetzen den Ablaufzeitpunkt des Rücksetzcodes, aber keine Zugangsdaten, keine Mandatsinhalte und keine Zahl von Mandaten.
2. **Given** ein Benutzer ohne Rolle Administrator, **When** er die Übersicht aufruft oder eine der Funktionen direkt übermittelt, **Then** wird der Zugriff verweigert, nichts geändert und der Versuch protokolliert.

---

### Edge Cases

- Zwei Administratoren sperren oder setzen sich gleichzeitig gegenseitig zurück: höchstens ein Vorgang gelingt, sodass immer mindestens ein handlungsfähiger Administrator übrig bleibt (FR-008).
- Ein Konto wird gesperrt, während die Vertrauensperson gerade ein Mandat speichert: Änderungen, die vor der Sperre gespeichert wurden, bleiben erhalten; jede spätere Anfrage wird abgewiesen.
- Der Verdacht auf Missbrauch betrifft die Faktoren selbst: der Administrator sperrt das Konto, erzeugt einen Rücksetzcode (mit den alten Faktoren ist keine Anmeldung mehr möglich) und entsperrt erst, wenn er der Person den Code übergeben kann. Ein gesperrtes Konto kann seinen Rücksetzcode nicht verwenden.
- Ein Rücksetzcode wurde abgefangen und von einer fremden Person verwendet: sie braucht zusätzlich die Benutzerkennung; gelingt ihr das Zurücksetzen trotzdem, scheitert der Versuch der richtigen Person, sie meldet sich beim Administrator, und dieser sperrt das Konto und setzt es erneut zurück. Der Abschluss jedes Zurücksetzens ist protokolliert.
- Der einzige Administrator verliert alle Faktoren oder sein Zugang ist kompromittiert: kein Administrator kann ihn über die Oberfläche zurücksetzen oder sperren; der Betreiber erzeugt über das Wartungswerkzeug einen Rücksetzcode oder sperrt das Konto (FR-014).
- Ein Administrator mit beiden Rollen wird gesperrt oder zurückgesetzt: er verliert mit der nächsten Anfrage auch den Zugriff auf die Verwaltung; seine Rollen bleiben unverändert und gelten nach Entsperren bzw. Abschluss des Zurücksetzens wieder.
- Die Person bricht die Einrichtung mit dem Rücksetzcode ab oder überschreitet die Frist von 60 Minuten: das Konto bleibt im Zustand „Zurücksetzen ausstehend“, vorläufige Angaben werden entfernt, und der Code bleibt bis zu seinem Ablauf verwendbar.
- Das Sicherheitsereignis zum Sperren, Entsperren, Erzeugen eines Rücksetzcodes oder Abschluss des Zurücksetzens kann nicht gespeichert werden: der Vorgang unterbleibt (FR-016).
- Ein Bot probiert Rücksetzcodes durch: es gelten dieselben Wartezeiten und dieselbe Obergrenze für die ganze Instanz wie bei Einladungscodes; existierende Konten können sich weiterhin anmelden.
- Ein Konto ist noch nicht freigeschaltet oder wurde abgelehnt: Sperren, Entsperren und Zurücksetzen sind nicht möglich; dafür gelten Freigabe und Ablehnung aus der Kontofreigabe.

## Requirements *(mandatory)*

### Functional Requirements

#### Allgemein

- **FR-001**: Nur angemeldete Benutzer mit der Rolle Administrator DÜRFEN Konten sperren, entsperren und zurücksetzen sowie Rücksetzcodes widerrufen. Jede dieser Funktionen MUSS unabhängig von der Oberfläche Anmeldung und Rolle prüfen und den Zugriff standardmäßig verweigern. Alle vier verlangen zusätzlich eine erneute Anmeldung mit beiden Faktoren innerhalb der letzten 5 Minuten (wie Mandatsverwaltung FR-051), auch das Widerrufen, weil es die bisherigen Faktoren wieder gültig macht und damit Zugang schafft (Regel der Kontofreigabe: Funktionen, die Zugang schaffen, verlangen eine erneute Anmeldung).
- **FR-002**: Sperren, Entsperren und Zurücksetzen DÜRFEN nur für freigeschaltete Konten und deren Folgezustände (gesperrt, Zurücksetzen ausstehend) möglich sein, nie für Konten im Zustand „Freigabe ausstehend“ oder „abgelehnt“. Sie gelten für jedes solche Konto unabhängig von seinen Rollen, MÜSSEN aber für das Konto, mit dem der Administrator selbst angemeldet ist, abgewiesen werden. Rollen DÜRFEN dabei nicht verändert werden. Rollen ändern (Kontofreigabe FR-023) DARF ein Administrator nur bei Konten, die freigeschaltet, nicht gesperrt und nicht im Zustand „Zurücksetzen ausstehend“ sind.
- **FR-003**: Über diese Funktionen DÜRFEN Administratoren weder Zugangsdaten noch Mandatsinhalte, Zahl oder Fristen von Mandaten sehen (vgl. Mandatsverwaltung FR-015, Kontofreigabe FR-020). Die Mandate eines Kontos MÜSSEN durch Sperren, Entsperren und Zurücksetzen unverändert bleiben und weiterhin ausschließlich der zuständigen Vertrauensperson zugeordnet sein; eine Übergabe an ein anderes Konto gibt es hier nicht. *(ergänzt durch [049 FR-013 bis FR-016](../049-mandate-uebergeben/spec.md): Mandate eines gesperrten Kontos können Geschäftsführer und Administratoren einer anderen Vertrauensperson anbieten. Administratoren sehen dabei Zahl, Nummern und Status der Mandate, keine Namen.)*
- **FR-004**: Die Kontenübersicht der Verwaltung MUSS je freigeschaltetem, gesperrtem oder auf ein Zurücksetzen wartendem Konto Benutzerkennung, Rollen und Zustand zeigen, bei gesperrten Konten zusätzlich Vermerk und Zeitpunkt der Sperre, bei ausstehendem Zurücksetzen den Ablaufzeitpunkt des Rücksetzcodes, und nur die im jeweiligen Zustand zulässigen Funktionen anbieten.

#### Sperren und Entsperren

- **FR-005**: Beim Sperren MUSS der Administrator einen kurzen Vermerk zum Grund angeben (höchstens 200 Zeichen), der nur Administratoren angezeigt wird. Der Vermerk DARF keine Angaben aus Mandaten und keine besonderen Kategorien personenbezogener Daten (Art. 9 DSGVO) enthalten; die Oberfläche MUSS bei der Eingabe darauf hinweisen. Er DARF nicht in Sicherheitsereignissen erscheinen und MUSS beim Entsperren zusammen mit dem handelnden Administrator der Sperre gelöscht werden. Dass die Anwendung den Vermerk der betroffenen Person nicht anzeigt (FR-007), schränkt ihr Auskunftsrecht nach Art. 15 DSGVO nicht ein; die Auskunft erteilt der Verantwortliche außerhalb der Anwendung.
- **FR-006**: Ein gesperrtes Konto DARF keine Funktion außer der Anmeldung erreichen. Alle seine Sitzungen MÜSSEN spätestens mit der nächsten Anfrage enden (Mandatsverwaltung FR-038); so ist „sofort“ aus der Beschreibung umgesetzt: eine bereits geöffnete Seite zeigt bis dahin nur schon geladene Inhalte und kann nichts mehr laden oder ändern. Seine bekannten Geräte MÜSSEN ungültig werden (Mandatsverwaltung FR-062) und werden beim Entsperren nicht wiederhergestellt. Passwort, Passkeys und Ersatzcodes bleiben erhalten.
- **FR-007**: Meldet sich jemand an einem gesperrten Konto mit beiden richtigen Faktoren an (Passwort und Passkey oder Passwort und Ersatzcode), MUSS die Anwendung ohne Sitzung mit Zugriff mitteilen, dass das Konto gesperrt ist und die Person sich an den Administrator wenden soll; Vermerk, Zeitpunkt und handelnder Administrator DÜRFEN dabei nicht angezeigt werden. Ein dabei verwendeter Ersatzcode bleibt verbraucht. Bei falschen Faktoren MUSS die Antwort dieselbe neutrale Antwort sein wie bei jeder fehlgeschlagenen Anmeldung. Wartezeiten nach Fehlversuchen gelten unverändert.
- **FR-008**: Ein Administrator ist **handlungsfähig**, wenn sein Konto freigeschaltet, nicht gesperrt und nicht im Zustand „Zurücksetzen ausstehend“ ist. Sperren und das Erzeugen eines Rücksetzcodes über die Oberfläche DÜRFEN nie dazu führen, dass kein handlungsfähiger Administrator mehr bleibt; das MUSS auch bei gleichzeitigen Vorgängen gelten. Für Vorgänge des Betreibers gilt FR-014.
- **FR-009**: Entsperren MUSS das Konto in den Zustand vor der Sperre zurückversetzen (freigeschaltet oder Zurücksetzen ausstehend). Bei der ersten vollständigen Anmeldung nach dem Entsperren MUSS die Vertrauensperson einmalig einen Hinweis mit den Zeitpunkten von Sperre und Entsperrung sehen, ohne Vermerk und ohne handelnden Administrator.

#### Zurücksetzen

- **FR-010**: Ein Rücksetzcode MUSS dasselbe Format und dieselbe Speicherung haben wie ein Einladungscode (Kontofreigabe FR-002, FR-003): genau einmal vollständig angezeigt, nie im Klartext oder wiederherstellbar gespeichert, nie in URLs, Protokollen oder im Browser. Er MUSS genau an ein Konto gebunden sein, 24 Stunden nach Erzeugung ablaufen und genau einmal verwendbar sein. Je Konto DARF höchstens ein Rücksetzcode gültig sein; ein neuer macht den vorherigen ungültig. Instanzweit DÜRFEN höchstens 20 Rücksetzcodes gleichzeitig offen sein, zusätzlich zur Grenze für Einladungscodes. Der Administrator KANN einen offenen oder abgelaufenen Rücksetzcode widerrufen; das Konto kehrt dann mit seinen bisherigen Faktoren in den Zustand „freigeschaltet“ zurück (bzw. „gesperrt“, falls es inzwischen gesperrt wurde).
- **FR-011**: Mit dem Erzeugen des Rücksetzcodes MUSS das Konto in den Zustand „Zurücksetzen ausstehend“ wechseln: alle seine Sitzungen MÜSSEN spätestens mit der nächsten Anfrage enden, seine bekannten Geräte ungültig werden, und eine Anmeldung mit Passwort, Passkeys oder Ersatzcodes DARF nicht mehr gelingen. Die bisherigen Faktoren bleiben gespeichert, bis sie mit dem Abschluss des Zurücksetzens vollständig ersetzt werden (FR-013) oder das Zurücksetzen widerrufen wird (FR-010). Bei einem Anmeldeversuch gilt FR-007 entsprechend: nach beiden richtigen Faktoren erfährt die Person, dass ihr Zugang zurückgesetzt wird und sie den Rücksetzcode verwenden soll; sonst bleibt die Antwort neutral.
- **FR-012**: Das Zurücksetzen MUSS ohne Anmeldung erreichbar sein und vor jeder weiteren Eingabe Benutzerkennung und gültigen Rücksetzcode verlangen. Fehlermeldungen MÜSSEN neutral sein und DÜRFEN nicht unterscheiden, ob die Benutzerkennung existiert, ob der Code falsch, abgelaufen, widerrufen oder verbraucht ist, ob er zu einem anderen Konto gehört oder ob das Konto gesperrt ist; auch die Antwortzeit DARF das nicht erkennbar machen. Für Wartezeiten und Obergrenze gelten die Regeln der Code-Eingabe der Kontofreigabe (FR-010, FR-022, FR-024); Wartezeit je Browser bzw. Gerät und Obergrenze der Instanz gelten gemeinsam für Einladungs-, Einrichtungs- und Rücksetzcodes, sodass Fehlversuche bei einer Codeart auch die Eingabe der anderen bremsen.
- **FR-013**: Mit gültigem Rücksetzcode MUSS die Person ihren Zugang wie bei der Kontoanlage vollständig neu einrichten (Kontofreigabe FR-011, FR-012): neues Passwort nach den Regeln der Anmeldung (Mandatsverwaltung FR-006, FR-054), einen neuen Passkey und Bestätigung der neuen, einmalig angezeigten Ersatzcodes, innerhalb von 60 Minuten nach Eingabe des Codes. Erst mit dem Abschluss wird der Code verbraucht und das Konto wieder freigeschaltet; Benutzerkennung, Rollen und Mandate bleiben unverändert. Vor dem Abschluss DÜRFEN das neue Passwort und neue Passkeys für keine Anmeldung gelten. Auch bei gleichzeitiger Verwendung DARF ein Rücksetzcode höchstens einmal zu einem Abschluss führen. Wird das Konto während der Neueinrichtung gesperrt oder der Code widerrufen oder ersetzt, endet die Neueinrichtung spätestens mit der nächsten Anfrage mit derselben Antwort wie bei abgelaufener Frist, und vorläufige Angaben werden entfernt.
- **FR-014**: Der Betreiber MUSS über das Wartungswerkzeug (dokumentiertes, protokolliertes Wartungsverfahren mit eigenen Zugangsdaten zur Datenbank wie Mandatsverwaltung FR-046 und FR-055, keine Oberfläche) ohne Zugriff auf Mandatsinhalte für jedes freigeschaltete Konto einen Rücksetzcode erzeugen sowie ein Konto sperren und entsperren können, auch für den einzigen Administrator (Notweg). Der Code wird nur auf der Konsole des Betreibers ausgegeben. Würde eine Sperre keinen handlungsfähigen Administrator übrig lassen, MUSS der Befehl ohne eine eigens dafür vorgesehene zusätzliche Angabe beim Aufruf abbrechen und den Grund nennen. Jede Ausführung wird wie über die Oberfläche protokolliert.
- **FR-015**: Je Administrator DÜRFEN höchstens 10 Rücksetzcodes und höchstens 10 Sperren je Kalendertag (Europe/Berlin) erzeugt werden; jeder wegen einer erreichten Grenze abgewiesene Versuch MUSS als Sicherheitsereignis protokolliert werden. Für den Betreiber gelten diese Grenzen nicht, damit er bei einem Vorfall viele Konten sperren kann.

#### Protokollierung und Aufbewahrung

- **FR-016**: Sperren, Entsperren, Erzeugen (mit Verweis auf einen dabei ersetzten Code), Widerrufen und Ablauf von Rücksetzcodes, abgewiesene Eingaben von Rücksetzcodes, Abschluss des Zurücksetzens, abgewiesene Anmeldungen an gesperrten oder zurückgesetzten Konten, wegen einer Tagesgrenze abgewiesene Versuche und verweigerte Zugriffe, auch abgewiesene Versuche, das eigene Konto oder den letzten handlungsfähigen Administrator zu sperren oder zurückzusetzen, MÜSSEN als Sicherheitsereignisse mit handelndem Administrator bzw. Betreiber (sofern zutreffend), betroffenem Konto, Zeitpunkt und Ergebnis protokolliert werden, nie mit dem Wert eines Codes, einem Passwort, dem Vermerk oder einer eingegebenen Benutzerkennung. Kann das Ereignis nicht gespeichert werden, MÜSSEN alle Zustandsänderungen unterbleiben (Sperren, Entsperren, Erzeugen, Widerrufen und Ablauf eines Rücksetzcodes, Abschluss des Zurücksetzens; ein unterbliebener Ablauf wird beim nächsten Lauf nachgeholt); Abweisungen bleiben bestehen, der Ausfall erscheint im technischen Log.
- **FR-017**: Beendete Rücksetzcodes (verwendet, widerrufen, abgelaufen, ersetzt) werden ohne Wert 2 Jahre aufbewahrt und dann gelöscht. Sicherheitsereignisse mit bekanntem Konto werden wie in der Mandatsverwaltung 2 Jahre aufbewahrt; Ereignisse zu abgewiesenen Eingaben von Rücksetzcodes und zu Wartezeiten, die keinem Konto zugeordnet werden, MÜSSEN samt Quelladresse 1 Monat nach ihrem Entstehen gelöscht werden (wie Kontofreigabe FR-024). Am Konto selbst werden zu Sperre und Zurücksetzen nur der letzte Sperrzeitraum und der Zeitpunkt der letzten Neueinrichtung gespeichert (FR-020); Vermerk und handelnder Administrator der Sperre werden beim Entsperren gelöscht.
- **FR-018**: Für alle Konten gelten Anmeldung, Sitzungsregeln, Wartezeiten, bekannte Geräte und Zugangsverwaltung der Mandatsverwaltung und der Kontofreigabe unverändert, soweit diese Spezifikation nichts anderes regelt.

#### Missbrauch, Information der betroffenen Person und Datenschutz

- **FR-019**: Ein Administrator kann über einen selbst erzeugten und selbst eingelösten Rücksetzcode ein fremdes Konto übernehmen und dann dessen Mandate sehen. Dieses Restrisiko MUSS vor dem Produktivbetrieb vom Verantwortlichen schriftlich akzeptiert sein. Es wird begrenzt durch die erneute Anmeldung (FR-001), die Tagesgrenzen (FR-015), lückenlose Ereignisse mit dem handelnden Administrator (FR-016), die Protokollierung jedes Lesezugriffs auf Mandate mit dem lesenden Konto (Mandatsverwaltung FR-045) und dadurch, dass die betroffene Person sich danach nicht mehr anmelden kann und den Verlust bemerkt (FR-020).
- **FR-020**: Auf der Seite zur Verwaltung des eigenen Zugangs MUSS die Vertrauensperson den Zeitpunkt der letzten Neueinrichtung ihres Zugangs und den letzten Sperrzeitraum sehen (ohne Vermerk und ohne handelnden Administrator). Weil die Anwendung keine Nachrichten versendet, erfährt eine Person, deren Zugang ohne ihr Wissen neu eingerichtet wurde, davon dadurch, dass ihre bisherigen Faktoren nicht mehr gelten; die neutrale Meldung bei fehlgeschlagener Anmeldung MUSS deshalb empfehlen, sich bei wiederholtem Scheitern an den Administrator zu wenden. Nach einem selbst abgeschlossenen Zurücksetzen ist kein weiterer Hinweis nötig, weil die Person den Vorgang gerade selbst durchgeführt hat.
- **FR-021**: Vor Eingabe von Benutzerkennung und Rücksetzcode MUSS die Seite zum Zurücksetzen die Datenschutzhinweise nach Art. 13 DSGVO anzeigen wie die Kontoanlage (Kontofreigabe FR-025), ergänzt um die Verarbeitung beim Zurücksetzen (Quelladresse abgewiesener Versuche, Löschung nach 1 Monat); ihr Inhalt wird vom Verantwortlichen bereitgestellt.

### Key Entities *(include if feature involves data)*

- **Konto**: wie in Mandatsverwaltung und Kontofreigabe, ergänzt um die Zustände „gesperrt“ und „Zurücksetzen ausstehend“, Vermerk, Zeitpunkt und Administrator der laufenden Sperre, den letzten Sperrzeitraum, den Zeitpunkt der letzten Neueinrichtung und einen einmaligen Hinweis auf eine Entsperrung für die nächste Anmeldung.
- **Rücksetzcode**: einmal verwendbare, 24 Stunden gültige Berechtigung, den Zugang genau eines Kontos neu einzurichten. Attribute: geschützter Codewert, betroffenes Konto, erzeugender Administrator bzw. Betreiber, Erzeugungs- und Ablaufzeitpunkt, Zustand (offen, verwendet, widerrufen, abgelaufen, ersetzt).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Nach dem Sperren wird 100 % der Anfragen des Kontos ab seiner nächsten Anfrage abgewiesen; nach dem Erzeugen eines Rücksetzcodes gelingt mit keinem der bisherigen Faktoren mehr eine Anmeldung, nach dem Abschluss des Zurücksetzens nie wieder.
- **SC-002**: Ein Administrator sperrt, entsperrt oder erzeugt einen Rücksetzcode in unter 1 Minute (ohne erneute Anmeldung gerechnet); eine Vertrauensperson schließt das Zurücksetzen in unter 10 Minuten ab.
- **SC-003**: Ohne gültige Kombination aus Benutzerkennung und Rücksetzcode wird kein Zugang neu eingerichtet. Bei voll ausgeschöpfter gemeinsamer Obergrenze (100 Fehlversuche je Stunde, also höchstens 876.000 je Jahr) und höchstens 40 gleichzeitig gültigen Codes (20 Einladungs- und 20 Rücksetzcodes) liegt die Wahrscheinlichkeit, binnen eines Jahres irgendeinen gültigen Code zu erraten, bei höchstens 876.000 × 40 / 31¹² ≈ 4,5 · 10⁻¹¹ und damit unter 10⁻⁹, ohne die zusätzlich nötige Benutzerkennung zu berücksichtigen; nachgewiesen durch diese Rechnung und automatisierte Tests der Grenzen und Wartezeiten.
- **SC-004**: Nach Sperren, Entsperren und Zurücksetzen sind 100 % der Mandate des Kontos inhaltlich unverändert und für die zuständige Vertrauensperson wieder vollständig einsehbar.
- **SC-005**: Über die Oberfläche entsteht in keinem Ablauf, auch nicht bei gleichzeitigen Vorgängen, eine Instanz ohne handlungsfähigen Administrator (FR-008).
- **SC-006**: Die Sicherheitsereignisse sind lückenlos: jede Sperre, Entsperrung, Erzeugung, jeder Widerruf und Ablauf eines Rücksetzcodes und jeder Abschluss eines Zurücksetzens mit Akteur, betroffenem Konto und Zeitpunkt; keines enthält einen Codewert, ein Passwort oder einen Vermerk.

## Assumptions

- Abhängigkeit: die umgesetzte Anmeldung aus `001-mandatsverwaltung` und die Verwaltung (Kontenübersicht, Rollen, Code-Eingabe mit Wartezeiten und Obergrenze) aus `002-kontofreigabe`.
- Ersetzt werden: das Zurücksetzen mit Startpasswort und Erstanmeldung (Mandatsverwaltung FR-005 und die Annahme „Konten werden außerhalb angelegt …“) sowie die Klärung und Annahme der Kontofreigabe, das Zurücksetzen bestehender Konten laufe weiter über ein Startpasswort. Der Administrator und der Betreiber kennen damit nie ein Passwort einer Vertrauensperson. Die Bereitstellung mit Startpasswort bleibt nur für erfundene Testkonten der lokalen Entwicklung.
- Die Schlüssel zur Verschlüsselung der Mandate hängen nicht von den Faktoren der Vertrauensperson ab (ADR 0005: ein Schlüsselsatz je Organisation, ein Datenschlüssel je Mandat, keine Schlüssel je Vertrauensperson); ein Zurücksetzen macht Mandate daher nicht unlesbar.
- Der Administrator übergibt den Rücksetzcode außerhalb der Anwendung auf sicherem Weg (persönlich oder telefonisch) und vergewissert sich vorher, dass er mit der richtigen Person spricht. Kennt die Person ihre Benutzerkennung nicht mehr, nennt er sie ihr bei der Übergabe aus der Kontenübersicht.
- Die Anwendung versendet keine E-Mails oder Nachrichten; die Person erfährt Sperre, Entsperrung und Zurücksetzen durch den Administrator, bei ihrer nächsten Anmeldung oder auf der Seite ihres Zugangs (FR-020).
- Ein gesperrtes Konto bleibt beliebig lange gesperrt; es wird weder automatisch entsperrt noch gelöscht. Das Löschen von Konten und die Aufbewahrung ihrer Mandate regelt das Feature Aufbewahrung und Löschung.
- Die Rolle Administrator gewährt keinen Zugriff auf Mandatsinhalte, und keine Funktion dieses Features zeigt sie an. Über das Zurücksetzen kann ein Administrator ein fremdes Konto jedoch übernehmen; dieses Restrisiko und seine Begrenzung regelt FR-019.
- Nicht Teil dieses Features: Löschen von Konten, Pflege der Kontaktdaten, Ändern von Rollen (bereits Kontofreigabe), Übergabe von Mandaten an eine andere Vertrauensperson, eine Oberfläche zur Einsicht der Sicherheitsereignisse.
