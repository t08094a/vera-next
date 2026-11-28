# Feature Specification: Mandatsverwaltung für Obmänner

**Feature Branch**: `001-mandatsverwaltung`

**Created**: 2026-11-27

**Status**: Draft

**Input**: User description: "Ein Obmann der Brandversicherung meldet sich sicher mit Passwort und zweitem Faktor an und verwaltet seinen Stamm von Versicherungsmandaten. Funktionen: Neues Mandat anlegen (anlegender Obmann wird automatisch zuständig; jedes Mandat gehört immer genau einem Obmann); Liste ausschließlich der eigenen Mandate, Mandat öffnen und bearbeiten; Mandate werden nie gelöscht, sondern nur archiviert (nicht mehr bearbeitbar, für den zuständigen Obmann weiter einsehbar). Pflichtfelder: Versicherungsnehmer, Mandatsnummer (eindeutig über den gesamten Mandatsstamm aller Obmänner), Adresse, Bankverbindung, gültig ab, Vertrauensperson mit Kontaktdaten, Versicherungssummen Erntewert, Totes Inventar, Totes Inventar Gewerbebetrieb, Totes Inventar Einzelstücke, Lebendes Inventar, Häusliches Inventar, Vorsorgeversicherung, Feuerwehrkosten, Aufräumungs- und Rettungskosten, Gesamte Versicherungssumme neu, Gesamte Versicherungssumme alt. Optional: Kontaktdaten des Versicherungsnehmers, Mitglied seit, Bemerkung (öffentlich), Bemerkung (intern), optierend (Ja/Nein: Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar). Sicherheit: Ein Obmann darf Mandate anderer Obmänner weder sehen noch bearbeiten, auch nicht über direkte Links oder geratene Kennungen; Bankverbindung und personenbezogene Daten sind besonders schutzwürdig; jede Anlage, Änderung und Archivierung wird mit Benutzer, Zeitpunkt und geänderten Werten nachvollziehbar protokolliert. Nicht Teil: Transfer von Mandaten zwischen Obmännern, Zugriff für Geschäftsstelle und Kunden, Administrationsfunktionen. Der Administrator hat grundsätzlich keinen Zugriff auf Mandatsinhalte über die Oberfläche."

## Clarifications

### Session 2026-11-27

- Q: Welche Schritte rund um die Zugangsdaten gehören zum Feature? → A: Anmeldung und Erstanmeldung (Startpasswort ändern, zweiten Faktor selbst einrichten, Ersatzcodes erhalten). Zurücksetzen bei Verlust liegt außerhalb.
- Q: Wie entstehen „Gesamte Versicherungssumme neu“ und „alt“? → A: „neu“ wird automatisch aus allen Versicherungsbeträgen berechnet; „alt“ ist bei einem neuen Mandat immer 0.
- Q: Wie werden Bankverbindung und personenbezogene Daten im Änderungsprotokoll festgehalten? → A: Vollständig, in einem Protokoll, das so stark geschützt ist wie die Mandate.
- Ergänzung: Die Mandatsnummer wird automatisch vom System vergeben und ist über alle Mandate eindeutig. Dies ersetzt die Angabe in der ursprünglichen Beschreibung, wonach sie ein Pflichtfeld der Erfassung ist.
- Q: Gilt die Fortschreibung von „Gesamte Versicherungssumme alt“ mit dem bisherigen Wert von „neu“? → A: Ja.
- Q: Welches Format hat die Mandatsnummer? → A: Fünfstellig.
- Q: Welche Mindestlänge haben Passwörter? → A: 15 Zeichen (ersetzt die zunächst genannten 24); Passwortmanager werden unterstützt.
- Ergänzung: Alle Mandate gehören zur selben Organisation. Für eine weitere Organisation wird eine neue Instanz der Anwendung mit eigener Datenhaltung angelegt.
- Q: Gehört die Anlage der Organisation durch den Administrator zu diesem Feature? → A: Nein, sie wird als eigenes Feature spezifiziert.
- Q: Welche Frist gilt für Startpasswort und Abschluss der Erstanmeldung? → A: 7 Tage für beides.
- Q: Sind mehrere gleichzeitige Sitzungen erlaubt? → A: Ja.
- Q: Wer begrenzt Anmeldeversuche je Quelladresse? → A: Die Plattform, als verbindliche Betriebsanforderung.
- Q: Werden Lesezugriffe auf Mandate protokolliert? → A: Ja, da künftig auch die Geschäftsstelle Mandate, zumindest die Deckblätter, lesen kann.
- Q: Welche OWASP-ASVS-Stufe gilt? → A: Stufe 3.
- Q: Welche Datensicherung gilt? → A: Täglich, verschlüsselt, höchstens 24 Stunden Datenverlust, Wiederherstellung regelmäßig erprobt.
- Q: Wer verantwortet Datenschutz, Protokollauswertung, Risikoakzeptanz und Sicherheitsvorfälle? → A: Der Geschäftsführer.
- Q: Wie wird mit einem kompromittierten Schlüssel umgegangen? → A: Dokumentierte Wartung durch den Betreiber mit erhöhten Rechten: neu verschlüsseln und protokollieren.

### Session 2026-11-28

- Q: Welche OWASP-ASVS-Stufe gilt nach dem Abgleich? → A: Stufe 2 (ersetzt Stufe 3).
- Q: Welcher zweite Faktor wird verwendet? → A: Passkey nach FIDO2 (ersetzt den Einmalcode aus einer Authenticator-App).
- Q: Gehören Passwortwechsel und Verwaltung von Faktoren und Sitzungen zum Feature? → A: Ja.
- Q: Wie wird auf Fehlversuche reagiert? → A: Mit ansteigenden Wartezeiten statt fester Sperre.
- Q: Muss die IBAN maskiert werden? → A: Nein.
- Q: Soll nach der Anmeldung auf die letzte Anmeldung und auf Fehlversuche hingewiesen werden? → A: Ja.

- Q: Ab wann gilt eine Wartezeit? → A: Ab dem 3. Fehlversuch 30 Sekunden, danach exponentiell steigend.
- Q: Wie viele Mandate darf ein Obmann manuell anlegen? → A: 10 je Tag.
- Q: Wie viele Änderungen und Archivierungen sind erlaubt? → A: 20 je Tag.
- Q: Wird je Obmann mit eigenen Schlüsseln verschlüsselt? → A: Nein, je Organisation mit einem Schlüssel.
- Q: Dürfen Mandate gelöscht werden? → A: Nicht vor Ablauf der Aufbewahrungsfristen; Löschung danach ist ein eigenes Feature (ersetzt „nie gelöscht“ aus der ursprünglichen Beschreibung).
- Q: Wie wird nach Ablauf der Frist gelöscht? → A: Automatisch.
- Q: Wann beginnt die Aufbewahrungsfrist? → A: Mit dem Ende des Jahres, in dem das Mandat endet (Jahr vor der Archivierung).
- Q: Wie wird archiviert? → A: Nur über eine Kündigung, zu Beginn des auf das Vertragsende folgenden Kalenderjahres (ersetzt das sofortige Archivieren).
- Q: Bis wann muss gekündigt werden? → A: Bis spätestens 30.09. eines Jahres (drei Monate vor Jahresende); bei späterer Kündigung besteht das Mandatsverhältnis ein weiteres Jahr.
- Q: Was gilt zwischen Kündigung und Archivierung? → A: Das Mandat bleibt änderbar, die Kündigung ist widerrufbar.
- Q: Gibt es außerordentliche Kündigungen? → A: Im Todesfall; sie sind nicht an die Dreimonatsfrist zum Jahresende gebunden. Während des Jahres verhält sie sich wie eine reguläre Kündigung; alle Kündigungen in den ersten neun Monaten sind regulär.
- Q: Dürfen Fehlanlagen gelöscht werden? → A: Ja, durch denselben Obmann, binnen 7 Tagen nach der Anlage.
- Q: Was geschieht dabei mit dem Änderungsprotokoll? → A: Es bleibt samt Werten erhalten.
- Q: Ist VERA das führende System für die Mandatsdaten? → A: Ja. Ein maschineller Zugriff der Finanzbehörde ist nicht vorgesehen.
- Q: Welche Löschfristen gelten für das Änderungsprotokoll? → A: Keine; es wird nicht gelöscht.
- Q: Wie lange kann ein Mandat gelöscht werden? → A: 20 Tage nach der Anlage, damit auch Widersprüche erfasst werden können, die nach Ablauf von 14 Tagen eingehen (ersetzt 7 Tage).
- Q: Wie wird ein Widerspruch erfasst? → A: Mit einer eigenen Funktion „Widerspruch“.
- Q: Ist die Bankverbindung ein Pflichtfeld? → A: Nein; sie wird nur bei Einzugsermächtigung benötigt (ersetzt das Pflichtfeld).
- Q: Wie ist die Einzugsermächtigung voreingestellt? → A: Mit „Ja“.
- Q: Welches Eingangsdatum zählt? → A: Das früheste beim Obmann oder bei der Geschäftsstelle.
- Q: Welche weitere Beendigung neben der Kündigung wegen Todesfalls wird erfasst? → A: Der Ausschluss wegen Nichtzahlung.
- Q: Welches Vertragsende gilt beim Ausschluss? → A: Der im Bescheid genannte Tag, an dem er wirksam wird, auch mitten im Jahr.

- Q: Wie wird verteiltes Raten gebremst, ohne den Obmann auszusperren? → A: Bekannte Geräte behalten eine eigene Wartezeit; alle unbekannten teilen sich eine exponentielle Wartezeit je Konto.
- Q: Passen die Tagesgrenzen für Anlagen, Änderungen und Archivierungen? → A: Ja.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Sicher anmelden (Priority: P1)

Ein Obmann meldet sich mit Benutzerkennung, Passwort und einem Passkey als zweitem Faktor an und gelangt erst danach zu seinem Mandatsbereich. Bei der Erstanmeldung ersetzt er das Startpasswort durch ein eigenes, registriert einen Passkey und erhält Ersatzcodes. Er kann sich jederzeit abmelden.

**Why this priority**: Ohne verlässliche Identität gibt es keine Zuständigkeit, keine Trennung der Mandatsstämme und kein nachvollziehbares Protokoll. Alle weiteren Stories setzen darauf auf.

**Independent Test**: Mit einem neu bereitgestellten Obmann-Konto lässt sich prüfen, dass die Erstanmeldung vollständig durchlaufen werden muss, die Anmeldung nur mit beiden Faktoren gelingt, Fehlversuche begrenzt werden und nach Abmeldung oder Inaktivität kein geschützter Inhalt mehr erreichbar ist.

**Acceptance Scenarios**:

1. **Given** ein aktives Obmann-Konto, **When** der Obmann das korrekte Passwort eingibt und sich mit seinem Passkey bestätigt, **Then** ist er angemeldet, sieht seine Mandatsliste und den Zeitpunkt seiner letzten Anmeldung samt Zahl der seither fehlgeschlagenen Versuche.
2. **Given** ein aktives Obmann-Konto, **When** nur das Passwort korrekt eingegeben wurde, **Then** sind keine Mandatsdaten und keine Mandatsfunktionen erreichbar.
3. **Given** eine falsche Benutzerkennung oder ein falsches Passwort, **When** die Anmeldung versucht wird, **Then** erscheint eine neutrale Fehlermeldung, die nicht verrät, ob das Konto existiert.
4. **Given** drei aufeinanderfolgende Fehlversuche von demselben bekannten Gerät oder von unbekannten Geräten, **When** innerhalb der Wartezeit ein weiterer Versuch erfolgt, **Then** wird er auch mit korrekten Angaben abgewiesen und protokolliert; nach Ablauf der Wartezeit gelingt die Anmeldung mit korrekten Angaben.
5. **Given** ein angemeldeter Obmann, **When** er sich abmeldet oder die Sitzung wegen Inaktivität endet, **Then** führt jeder Zugriff auf Mandatsinhalte, auch über Zurück-Navigation oder gespeicherte Links, zur Anmeldung.
6. **Given** ein neu bereitgestelltes Konto mit Startpasswort, **When** der Obmann sich erstmals anmeldet, ein eigenes Passwort festlegt, einen Passkey registriert und bestätigt, dass er die Ersatzcodes gesichert hat, **Then** ist die Erstanmeldung abgeschlossen, er gelangt zu seiner Mandatsliste, und das Startpasswort ist ungültig.
7. **Given** eine begonnene, nicht abgeschlossene Erstanmeldung, **When** der Obmann Mandatsfunktionen aufruft oder sich erneut anmeldet, **Then** erhält er keinen Zugriff und wird zum Abschluss der Einrichtung geführt.
8. **Given** ein eingerichtetes Konto ohne verfügbaren Passkey, **When** der Obmann korrektes Passwort und einen unbenutzten Ersatzcode eingibt, **Then** ist er angemeldet, der Code ist verbraucht und die Verwendung protokolliert.
9. **Given** ein Obmann mit Passwortmanager, **When** er sich anmeldet oder bei der Erstanmeldung ein neues Passwort vergibt, **Then** kann der Passwortmanager die Felder ausfüllen und das neue Passwort erzeugen und speichern; auch das Einfügen aus der Zwischenablage ist möglich.
10. **Given** eine seit 8 Stunden bestehende Sitzung, **When** der Obmann trotz laufender Nutzung weiterarbeitet, **Then** endet die Sitzung und er muss sich neu anmelden.
11. **Given** ein angemeldeter Obmann, **When** sein Konto gesperrt oder zurückgesetzt wird, **Then** wird jede seiner Sitzungen spätestens mit der nächsten Anfrage beendet.
12. **Given** wiederholte Fehlversuche eines Angreifers von unbekannten Geräten, **When** der Obmann sich mit korrekten Angaben von einem bekannten Gerät anmeldet, **Then** wird er nicht durch die Wartezeit des Angreifers aufgehalten.
13. **Given** Fehlversuche von mehreren unbekannten Geräten und Quelladressen auf dasselbe Konto, **When** ein weiteres unbekanntes Gerät es innerhalb der Wartezeit versucht, **Then** wird auch dieser Versuch abgewiesen.

---

### User Story 2 - Neues Mandat anlegen (Priority: P2)

Ein angemeldeter Obmann erfasst ein neues Versicherungsmandat mit allen Pflichtfeldern und beliebigen optionalen Feldern. Mit dem Speichern wird er automatisch zuständiger Obmann, und das System vergibt die Mandatsnummer und berechnet die Gesamtversicherungssumme.

**Why this priority**: Der Mandatsstamm entsteht erst durch die Anlage; sie ist der erste fachliche Nutzen nach der Anmeldung.

**Independent Test**: Ein Mandat anlegen und prüfen, dass es gespeichert, dem anlegenden Obmann zugeordnet, bei fehlenden oder ungültigen Angaben abgewiesen und im Änderungsprotokoll erfasst wird.

**Acceptance Scenarios**:

1. **Given** ein angemeldeter Obmann, **When** er alle Pflichtfelder gültig ausfüllt und speichert, **Then** wird das Mandat angelegt, er ist zuständig, und die Anlage ist mit Benutzer, Zeitpunkt und allen Werten protokolliert.
2. **Given** ein unvollständiges Formular, **When** der Obmann speichert, **Then** wird nichts angelegt, jedes fehlende oder ungültige Feld wird benannt, und die bereits eingegebenen Werte bleiben im Formular erhalten.
3. **Given** ein gültig ausgefülltes neues Mandat, **When** es gespeichert wird, **Then** erhält es eine bisher nie vergebene fünfstellige Mandatsnummer, „Gesamte Versicherungssumme neu“ ist die Summe der neun Versicherungsbeträge, und „Gesamte Versicherungssumme alt“ ist 0.
4. **Given** eine manipulierte Eingabe, die zuständigen Obmann, Mandatsnummer oder eine Gesamtversicherungssumme vorgibt, **When** sie übermittelt wird, **Then** wird sie abgewiesen und als Sicherheitsereignis protokolliert.
5. **Given** ein neues Mandat ohne Einzugsermächtigung, **When** der Obmann es ohne Bankverbindung speichert, **Then** wird es angelegt; mit Einzugsermächtigung wird es ohne Kontoinhaber und IBAN abgewiesen.

---

### User Story 3 - Eigene Mandate auflisten und öffnen (Priority: P3)

Ein Obmann sieht eine Liste ausschließlich seiner eigenen Mandate und öffnet eines davon, um alle Angaben einzusehen.

**Why this priority**: Das Wiederfinden und Einsehen der Mandate ist der häufigste Anwendungsfall und die Stelle, an der die Trennung zwischen den Obmännern wirksam sein muss.

**Independent Test**: Mit zwei Obmann-Konten und je eigenen Mandaten prüfen, dass jeder nur seine Mandate sieht und öffnen kann, auch bei direktem Aufruf fremder Mandate.

**Acceptance Scenarios**:

1. **Given** Obmann A und Obmann B mit je eigenen Mandaten, **When** A seine Liste aufruft, **Then** enthält sie alle Mandate von A und keines von B.
2. **Given** ein Mandat in der eigenen Liste, **When** der Obmann es öffnet, **Then** sieht er alle erfassten Felder.
3. **Given** ein Mandat von Obmann B, **When** A es über einen direkten Link oder eine geratene Kennung aufruft, **Then** erhält A dieselbe Antwort wie bei einem nicht existierenden Mandat, und der Versuch wird protokolliert.
4. **Given** ein Obmann ohne Mandate, **When** er die Liste aufruft, **Then** sieht er einen Hinweis auf die leere Liste und die Möglichkeit, ein Mandat anzulegen.
5. **Given** ein eigenes Mandat, **When** der Obmann die Liste aufruft oder das Mandat öffnet, **Then** ist der Lesezugriff mit Benutzer, Zeitpunkt und den angezeigten Mandaten protokolliert.

---

### User Story 4 - Mandat bearbeiten (Priority: P4)

Ein Obmann ändert Angaben eines eigenen, aktiven Mandats und speichert sie. Jede Änderung ist nachvollziehbar.

**Why this priority**: Mandatsdaten ändern sich laufend (Adresse, Bankverbindung, Versicherungssummen); ohne Pflege veraltet der Bestand.

**Independent Test**: Ein eigenes Mandat ändern und prüfen, dass die neuen Werte angezeigt werden, das Protokoll alte und neue Werte enthält und ungültige oder fremde Änderungen abgewiesen werden.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives Mandat, **When** der Obmann gültige Änderungen speichert, **Then** werden sie übernommen und mit Benutzer, Zeitpunkt, geänderten Feldern sowie alten und neuen Werten protokolliert.
2. **Given** ein eigenes aktives Mandat, **When** ein Pflichtfeld geleert oder ein ungültiger Wert eingegeben wird, **Then** wird die gesamte Änderung abgewiesen und der gespeicherte Stand bleibt unverändert.
3. **Given** dasselbe Mandat ist zweimal geöffnet und wurde in einem Fenster gespeichert, **When** im anderen Fenster auf dem veralteten Stand gespeichert wird, **Then** wird die Speicherung abgewiesen und auf die zwischenzeitliche Änderung hingewiesen.
4. **Given** ein fremdes Mandat, **When** A eine Änderung dafür übermittelt, **Then** wird nichts geändert, A erhält dieselbe Antwort wie bei einem nicht existierenden Mandat, und der Versuch wird protokolliert.
5. **Given** ein eigenes aktives Mandat mit „Gesamte Versicherungssumme neu“ von 100.000 €, **When** ein Versicherungsbetrag um 5.000 € erhöht und gespeichert wird, **Then** ist „neu“ 105.000 € und „alt“ 100.000 €.
6. **Given** ein eigenes aktives Mandat, **When** eine Änderung gespeichert wird, die die Gesamtsumme nicht verändert, **Then** bleiben „neu“ und „alt“ unverändert.

---

### User Story 5 - Mandat kündigen und archivieren (Priority: P5)

Ein Obmann erfasst die Kündigung eines eigenen Mandats oder den Ausschluss wegen Nichtzahlung. Das System bestimmt bzw. übernimmt das Vertragsende und archiviert das Mandat zu Beginn des folgenden Jahres. Danach bleibt es einsehbar, ist aber nicht mehr änderbar.

**Why this priority**: Archivierung statt Löschen hält den aktiven Bestand übersichtlich und bewahrt die Daten auf; sie wird seltener benötigt als Anlage und Pflege.

**Independent Test**: Für ein eigenes Mandat eine Kündigung erfassen, das angezeigte Vertragsende prüfen, den Jahreswechsel simulieren und prüfen, dass das Mandat weiter angezeigt und geöffnet, aber auf keinem Weg mehr geändert oder gelöscht werden kann.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives Mandat, **When** der Obmann eine Kündigung mit Eingang am 30.09. des laufenden Jahres erfasst und bestätigt, **Then** ist das Vertragsende der 31.12. dieses Jahres, das Mandat bleibt aktiv und als gekündigt gekennzeichnet, und die Kündigung ist protokolliert.
2. **Given** ein eigenes aktives Mandat, **When** der Obmann eine reguläre Kündigung mit Eingang am 01.10. erfasst, **Then** ist das Vertragsende der 31.12. des Folgejahres.
3. **Given** ein gekündigtes, noch nicht archiviertes Mandat, **When** der Obmann es bearbeitet oder die Kündigung zurücknimmt, **Then** wird die Änderung bzw. Rücknahme gespeichert und protokolliert; nach der Rücknahme hat das Mandat kein Vertragsende.
4. **Given** ein gekündigtes Mandat, **When** das auf das Vertragsende folgende Jahr beginnt, **Then** ist es ohne Zutun eines Benutzers archiviert und die Archivierung mit Zeitpunkt und Statuswechsel protokolliert.
5. **Given** ein archiviertes eigenes Mandat, **When** der Obmann die Ansicht der archivierten Mandate wählt und es öffnet, **Then** sieht er alle Angaben, deutlich als archiviert gekennzeichnet und ohne Bearbeitungsmöglichkeit.
6. **Given** ein archiviertes Mandat, **When** dennoch eine Änderung, Kündigung oder Rücknahme übermittelt wird, **Then** wird sie abgewiesen, nichts geändert und der Versuch protokolliert.
7. **Given** ein vor mehr als 20 Tagen angelegtes Mandat, **When** ein Obmann es entfernen oder sofort archivieren möchte, **Then** steht ihm dafür keine Funktion zur Verfügung.
8. **Given** ein eigenes aktives Mandat, **When** der Obmann eine außerordentliche Kündigung wegen Todesfalls mit Eingang am 15.11. erfasst, **Then** ist das Vertragsende der 31.12. desselben Jahres.
9. **Given** ein Eingangsdatum zwischen 1.1. und 30.09., **When** eine außerordentliche Kündigung übermittelt wird, **Then** wird sie abgewiesen; die Kündigung ist als reguläre zu erfassen.
10. **Given** ein eigenes aktives Mandat, **When** der Obmann einen Ausschluss wegen Nichtzahlung mit Wirksamkeit am 15.05. des laufenden Jahres erfasst und bestätigt, **Then** ist das Vertragsende der 15.05., das Mandat bleibt bis zum 31.12. aktiv und als ausgeschlossen gekennzeichnet, und der Ausschluss ist protokolliert.

---

### User Story 6 - Eigenen Zugang verwalten (Priority: P6)

Ein Obmann ändert sein Passwort, verwaltet seine Passkeys und Ersatzcodes und sieht und beendet seine Sitzungen.

**Why this priority**: Nötig, um bei Verdacht oder Geräteverlust selbst reagieren zu können; die Mandatsfunktionen sind davon unabhängig.

**Independent Test**: Mit einem eingerichteten Konto Passwort und Passkeys ändern, eine zweite Sitzung eröffnen und beenden und prüfen, dass ohne erneute Anmeldung nichts änderbar ist.

**Acceptance Scenarios**:

1. **Given** ein angemeldeter Obmann, der sich soeben mit beiden Faktoren erneut ausgewiesen hat, **When** er mit aktuellem und neuem Passwort sein Passwort ändert, **Then** gilt nur noch das neue, die Änderung ist protokolliert, und er kann alle anderen Sitzungen beenden.
2. **Given** ein angemeldeter Obmann ohne erneute Anmeldung in den letzten 5 Minuten, **When** er Passwort, Passkeys oder Ersatzcodes ändern will, **Then** wird nichts geändert und eine erneute Anmeldung mit beiden Faktoren verlangt.
3. **Given** eine erneute Anmeldung, **When** der Obmann einen Passkey hinzufügt oder entfernt, **Then** gilt die Änderung sofort und ist protokolliert; der letzte Passkey lässt sich nicht entfernen.
4. **Given** eine erneute Anmeldung, **When** der Obmann neue Ersatzcodes erzeugt, **Then** werden sie einmalig angezeigt und alle früheren sind ungültig.
5. **Given** zwei Sitzungen eines Obmanns, **When** er die Sitzungsübersicht öffnet und nach erneuter Bestätigung mit mindestens einem Faktor die andere beendet, **Then** führt deren nächste Anfrage zur Anmeldung.

---

### User Story 7 - Mandat löschen: Fehlanlage oder Widerspruch (Priority: P7)

Ein Obmann löscht ein Mandat, das er versehentlich angelegt hat, oder erfasst den Widerspruch gegen den Vertrag, worauf das Mandat gelöscht wird.

**Why this priority**: Ohne diese Möglichkeit würden Fehlanlagen und nicht zustande gekommene Verträge wie echte Mandate weitergeführt und aufbewahrt; sie wird selten benötigt.

**Independent Test**: Je ein Mandat anlegen und als Fehlanlage bzw. durch Widerspruch löschen und prüfen, dass es nirgends mehr angezeigt oder geöffnet werden kann, die Nummer nicht neu vergeben wird und das Protokoll den Vorgang enthält.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives, nicht gekündigtes Mandat, das höchstens 20 Tage alt ist, **When** der Obmann es als Fehlanlage löscht und bestätigt, **Then** erscheint es in keiner Liste mehr, sein Link wirkt wie ein nicht vorhandener, und die Löschung ist mit Benutzer, Zeitpunkt und Werten protokolliert.
2. **Given** ein Mandat, das älter als 20 Tage, gekündigt oder archiviert ist, **When** eine Löschung oder ein Widerspruch übermittelt wird, **Then** wird sie abgewiesen, nichts geändert und der Versuch protokolliert.
3. **Given** ein fremdes Mandat, **When** eine Löschung übermittelt wird, **Then** ist die Antwort dieselbe wie bei einem nicht vorhandenen Mandat.
4. **Given** ein gelöschtes Mandat, **When** der ursprüngliche Anlagevorgang erneut abgesendet wird, **Then** entsteht kein neues Mandat.
5. **Given** ein eigenes aktives, nicht gekündigtes, vor 18 Tagen angelegtes Mandat, **When** der Obmann einen Widerspruch mit Eingangsdatum erfasst und bestätigt, **Then** wird das Mandat gelöscht, und der Widerspruch ist mit Benutzer, Zeitpunkt, Eingangsdatum und Werten protokolliert.

---

### Edge Cases

- Zwei Obmänner speichern gleichzeitig ein neues Mandat: beide Mandate erhalten verschiedene Mandatsnummern.
- Alle fünfstelligen Mandatsnummern sind vergeben: die Anlage wird mit verständlichem Hinweis abgewiesen, nichts wird gespeichert.
- Dasselbe Anlageformular wird mehrfach abgeschickt (Doppelklick, erneutes Laden): es entsteht genau ein Mandat.
- Ein Mandat wird gekündigt oder archiviert, während es in einem anderen Fenster bearbeitet wird: die spätere Speicherung wird abgewiesen.
- Eine rechtzeitig eingegangene Kündigung wird erst im Folgejahr erfasst und das Vertragsende liegt bereits in der Vergangenheit: nach ausdrücklicher Bestätigung wird das Mandat sofort archiviert; eine Rücknahme ist dann nicht mehr möglich.
- Das System ist zum Jahreswechsel nicht in Betrieb: fällige Mandate gelten dennoch ab dem 1.1. als archiviert; Statuswechsel und Protokoll werden nachgeholt.
- Ein Mandat wird gelöscht, während es in einem anderen Fenster bearbeitet wird: die spätere Speicherung wird wie bei einem nicht vorhandenen Mandat abgewiesen.
- Die Sitzung läuft während der Erfassung ab: nichts wird gespeichert, der Obmann muss sich neu anmelden, und es verbleiben keine Mandatsdaten sichtbar.
- Ein Speichervorgang enthält keine tatsächliche Änderung: es entsteht kein Änderungseintrag.
- Das Änderungsprotokoll kann nicht geschrieben werden: der zugehörige Vorgang (Anlage, Änderung, Kündigung, Ausschluss, Rücknahme, Archivierung, Löschung oder Widerspruch) wird nicht durchgeführt.
- Eingaben enthalten Schadcode, Steuerzeichen oder überlange Werte: sie werden abgewiesen bzw. niemals als ausführbarer Inhalt dargestellt.
- Versicherungssumme ist 0: zulässig. Negative Beträge, mehr als zwei Nachkommastellen oder Nicht-Zahlen: abgewiesen.
- Ungültige IBAN (Format oder Prüfziffer): abgewiesen.
- Einzugsermächtigung „Ja“ ohne vollständige Bankverbindung oder „Nein“ mit Bankverbindung: abgewiesen.
- Ein Mandat wird mit unterjährigem Vertragsende ausgeschlossen: es bleibt bis zum 31.12. aktiv, änderbar und als ausgeschlossen gekennzeichnet.
- Ein Widerspruch wird erst mehr als 20 Tage nach der Anlage erfasst: er wird abgewiesen; das Mandat bleibt bestehen.
- „Gültig ab“ liegt in der Vergangenheit oder Zukunft: zulässig, sofern es ein gültiges Datum ist. „Mitglied seit“ in der Zukunft: abgewiesen.
- Ein Benutzer ohne Obmann-Rolle (z. B. Administrator) ruft Mandatsfunktionen auf: Zugriff verweigert und protokolliert.
- Ein bereits verwendeter Ersatzcode oder eine wiederholt übermittelte Passkey-Antwort wird abgewiesen.
- Ein Obmann überschreitet eine Mengenbegrenzung (FR-056): die Anfrage wird abgewiesen, nichts geändert und das Ereignis protokolliert.
- Gelöschte Cookies, privates Fenster oder neues Gerät: der Browser gilt als unbekannt. Während eines laufenden Angriffs kann die Anmeldung von dort verzögert oder verhindert werden.
- Der Browser unterstützt keine Passkeys: der Obmann erhält einen verständlichen Hinweis; ein Ersatzcode bleibt nutzbar.
- Das Startpasswort ist abgelaufen: die Erstanmeldung wird abgewiesen; ein neues Startpasswort wird außerhalb des Features ausgegeben.
- Alle Passkeys verloren und kein Ersatzcode mehr verfügbar: keine Anmeldung möglich, bis das Konto außerhalb des Features zurückgesetzt wurde; danach ist erneut die Erstanmeldung zu durchlaufen.
- Die Erstanmeldung wird nicht innerhalb von 7 Tagen abgeschlossen: eine Anmeldung ist erst nach Zurücksetzen außerhalb des Features wieder möglich.
- Ein Lesezugriff kann nicht protokolliert werden: es werden keine Mandatsdaten angezeigt.

## Requirements *(mandatory)*

### Functional Requirements

#### Anmeldung und Sitzung

- **FR-001**: Das System MUSS vor jedem Zugriff auf Mandatsfunktionen oder -daten eine Anmeldung mit Passwort UND einem Passkey nach FIDO2 als zweitem Faktor (ersatzweise einem Ersatzcode) verlangen; ein einzelner Faktor, auch ein Passkey allein, gewährt keinerlei Zugriff.
- **FR-002**: Fehlermeldungen der Anmeldung MÜSSEN neutral sein und dürfen weder die Existenz eines Kontos noch Details zur Fehlerursache preisgeben.
- **FR-003**: Auf Fehlversuche (Passwort, Passkey, Ersatzcode, auch bei Erstanmeldung und erneuter Anmeldung) MUSS das System mit exponentiell steigender Wartezeit reagieren: ab dem 3. aufeinanderfolgenden Fehlversuch 30 Sekunden, bei jedem weiteren doppelt so lang, höchstens 15 Minuten. Jedes für das Konto bekannte Gerät hat eine eigene Wartezeit; alle unbekannten Geräte teilen sich je Konto eine gemeinsame, unabhängig von der Quelladresse. Versuche während einer Wartezeit werden abgewiesen, ohne sie zu verlängern. Eine feste Kontosperre DARF es nicht geben. Ein Zähler DARF nur durch eine vollständige Anmeldung auf demselben Weg (dasselbe bekannte Gerät bzw. ein unbekanntes Gerät) oder nach 24 Stunden ohne Fehlversuch zurückgesetzt werden. Ersatzcodes und Passkey-Antworten DÜRFEN nur einmal verwendbar sein.
- **FR-004**: Benutzer MÜSSEN sich abmelden können. Eine Sitzung MUSS nach 15 Minuten Inaktivität und spätestens 8 Stunden nach der Anmeldung enden. Inaktivität bedeutet, dass keine Benutzereingabe erfolgt; Eingaben ohne Speichern gelten als Aktivität. Nach Sitzungsende DÜRFEN keine Mandatsdaten mehr sichtbar sein.
- **FR-005**: Bei der Erstanmeldung MUSS der Obmann vor jedem weiteren Zugriff nacheinander das Startpasswort durch ein eigenes Passwort ersetzen und einen Passkey registrieren. Das Startpasswort MUSS mit dem Wechsel ungültig werden. Es ist höchstens 7 Tage gültig; innerhalb derselben Frist MUSS die Erstanmeldung abgeschlossen sein, andernfalls ist ein Zurücksetzen erforderlich.
- **FR-006**: Eigene Passwörter MÜSSEN mindestens 15 Zeichen lang sein, sich vom Startpasswort unterscheiden und DÜRFEN nicht in Listen bekannt kompromittierter Passwörter vorkommen; lange Passwörter (mindestens 64 Zeichen) MÜSSEN möglich sein. Ist die Prüfung auf Kompromittierung nicht möglich, MUSS die Passwortvergabe abgewiesen werden. Passwörter MÜSSEN genau so geprüft werden, wie sie eingegeben wurden.
- **FR-007**: Nach Registrierung des ersten Passkeys MUSS das System 10 Ersatzcodes erzeugen und genau einmal anzeigen. Die Erstanmeldung gilt erst als abgeschlossen, wenn der Obmann bestätigt hat, dass er die Codes gesichert hat. Passwörter und Ersatzcodes DÜRFEN nicht im Klartext oder wiederherstellbar gespeichert werden.
- **FR-008**: Anmeldung und Erstanmeldung MÜSSEN Passwortmanager unterstützen: Eingabefelder für Benutzerkennung, Passwort, neues Passwort und Ersatzcode sind für automatisches Ausfüllen erkennbar; Einfügen aus der Zwischenablage ist erlaubt; Passwörter dürfen alle druckbaren Zeichen einschließlich Leerzeichen und Umlauten enthalten und werden nicht gekürzt. Es DARF weder Zusammensetzungsregeln (z. B. Pflicht zu Sonderzeichen) noch erzwungene regelmäßige Passwortwechsel geben.
- **FR-038**: Wird ein Konto gesperrt oder zurückgesetzt, MÜSSEN alle seine Sitzungen spätestens mit der nächsten Anfrage enden.
- **FR-039**: Ein Obmann DARF mehrere Sitzungen gleichzeitig haben.
- **FR-049**: Obmänner MÜSSEN ihr Passwort unter Angabe des aktuellen und eines neuen Passworts ändern können; es gelten die Regeln aus FR-006.
- **FR-050**: Obmänner MÜSSEN Passkeys hinzufügen, benennen und entfernen sowie neue Ersatzcodes erzeugen können. Mindestens ein Passkey MUSS bestehen bleiben; neue Ersatzcodes machen alle früheren ungültig.
- **FR-051**: Änderungen nach FR-049 und FR-050 MÜSSEN eine erneute Anmeldung mit beiden Faktoren voraussetzen, die höchstens 5 Minuten zurückliegt.
- **FR-052**: Obmänner MÜSSEN ihre aktiven Sitzungen sehen und nach erneuter Bestätigung mit mindestens einem Faktor einzelne oder alle anderen beenden können. Nach Änderung von Passwort oder Passkeys MUSS das Beenden der anderen Sitzungen angeboten werden.
- **FR-053**: Nach der Anmeldung MUSS der Obmann den Zeitpunkt der vorherigen Anmeldung und die Zahl der seither fehlgeschlagenen Versuche sehen.
- **FR-054**: Passwörter, die die Benutzerkennung oder ein Wort aus einer dokumentierten Liste kontextbezogener Begriffe (z. B. Produkt- und Organisationsname) enthalten, MÜSSEN abgewiesen werden.
- **FR-055**: Der Betreiber MUSS ohne Zugriff auf Mandatsinhalte die Sitzungen eines einzelnen oder aller Konten beenden können (dokumentiertes, protokolliertes Wartungsverfahren, keine Oberfläche).
- **FR-062**: Nach vollständiger Anmeldung MUSS der Browser für das Konto als bekanntes Gerät gelten: für 180 Tage ab der letzten erfolgreichen Anmeldung, höchstens 10 je Konto (das älteste entfällt). Die Kennung MUSS zufällig sein (FR-057), DARF keine personenbezogenen Daten enthalten und gewährt keinerlei Zugriff. Sie MUSS ungültig werden, wenn die zugehörige Sitzung durch den Obmann oder Betreiber beendet wird, beim Passwortwechsel für alle anderen Geräte und beim Sperren oder Zurücksetzen des Kontos für alle Geräte. Abmelden allein lässt sie bestehen.

#### Organisation und Instanz

- **FR-009**: Eine Instanz der Anwendung MUSS genau einer Organisation dienen; alle Obmänner und Mandate der Instanz gehören zu ihr. Jede Instanz MUSS eine eigene Datenhaltung haben; zwischen Instanzen DÜRFEN keine Daten, Zugangsdaten oder Schlüssel geteilt werden.

#### Zuständigkeit und Zugriffsschutz

- **FR-010**: Zugriff MUSS standardmäßig verweigert sein; jede Mandatsfunktion (Auflisten, Anlegen, Öffnen, Bearbeiten, Kündigen, Ausschluss erfassen, beides zurücknehmen, Fehlanlage löschen, Widerspruch erfassen) MUSS unabhängig von der Oberfläche prüfen, dass der Benutzer angemeldet ist, die Rolle Obmann hat und für das betroffene Mandat zuständig ist.
- **FR-011**: Jedes Mandat MUSS zu jedem Zeitpunkt genau einem Obmann zugeordnet sein.
- **FR-012**: Bei der Anlage MUSS das System den anlegenden Obmann automatisch als zuständig setzen. Die Zuständigkeit DARF durch Benutzereingaben weder gesetzt noch geändert werden können.
- **FR-013**: Zugriffe auf fremde Mandate MÜSSEN für den Anfragenden nicht von Zugriffen auf nicht existierende Mandate unterscheidbar sein: gleicher Status und gleicher Inhalt (abgesehen von einer je Anfrage vergebenen Vorgangskennung) und gleicher Verarbeitungsweg.
- **FR-014**: In Links verwendete Mandatskennungen MÜSSEN nicht erratbar sein (zufällig, mindestens 128 Bit) und DÜRFEN keine Mandatsnummer, personenbezogenen oder Bankdaten enthalten. Der Zugriffsschutz DARF sich nicht auf diese Nichterratbarkeit verlassen.
- **FR-015**: Administratoren DÜRFEN über die Oberfläche keine Mandatsinhalte sehen oder ändern, auch nicht indirekt über Protokolle, Fehlermeldungen oder Übersichten.

#### Mandate anlegen, auflisten, bearbeiten

- **FR-016**: Obmänner MÜSSEN neue Mandate mit folgenden **Pflichtfeldern** anlegen können:
  - Versicherungsnehmer (Name bzw. Firmenbezeichnung)
  - Adresse (Straße, Hausnummer, Postleitzahl, Ort)
  - Einzugsermächtigung (Ja/Nein, Voreinstellung „Ja“)
  - Gültig ab (Datum)
  - Vertrauensperson (Name und mindestens Telefonnummer oder E-Mail-Adresse)
  - Versicherungssummen, je ein Euro-Betrag ≥ 0 mit höchstens zwei Nachkommastellen: Erntewert; Totes Inventar; Totes Inventar Gewerbebetrieb; Totes Inventar Einzelstücke; Lebendes Inventar; Häusliches Inventar; Vorsorgeversicherung; Feuerwehrkosten; Aufräumungs- und Rettungskosten
- **FR-070**: Bei Einzugsermächtigung „Ja“ MUSS die Bankverbindung (Kontoinhaber und IBAN) angegeben sein. Bei „Nein“ DARF keine Bankverbindung erfasst oder im Mandat gespeichert werden; eine Änderung auf „Nein“ MUSS sie aus dem Mandat entfernen. Frühere Werte bleiben im Änderungsprotokoll.
- **FR-017**: Das System MUSS folgende **optionale Felder** unterstützen: Kontaktdaten des Versicherungsnehmers (Telefon, Mobiltelefon, E-Mail), Mitglied seit (Datum), Bemerkung (öffentlich), Bemerkung (intern), Optierend (Ja/Nein; „Ja“ bedeutet, die Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar). „Optierend“ ohne Angabe MUSS von „Nein“ unterscheidbar bleiben.
- **FR-018**: Das System MUSS „Gesamte Versicherungssumme neu“ automatisch als Summe aller neun Versicherungsbeträge aus FR-016 berechnen und bei jeder Speicherung aktuell halten.
- **FR-019**: „Gesamte Versicherungssumme alt“ MUSS bei einem neuen Mandat 0 sein. Verändert eine Speicherung die Gesamtsumme, MUSS „alt“ den bisherigen Wert von „neu“ erhalten; andernfalls bleibt „alt“ unverändert. Beide Gesamtsummen DÜRFEN durch Benutzereingaben weder gesetzt noch geändert werden können.
- **FR-020**: Das System MUSS bei der Anlage automatisch eine fünfstellige Mandatsnummer vergeben, die über alle Mandate aller Obmänner eindeutig ist, einschließlich archivierter Mandate und bei gleichzeitigen Speichervorgängen. Die Mandatsnummer DARF weder durch Benutzereingaben gesetzt noch nachträglich geändert werden und DARF nie erneut vergeben werden.
- **FR-021**: Mehrfaches Absenden desselben Anlagevorgangs DARF höchstens ein Mandat erzeugen.
- **FR-022**: Das System MUSS jede Eingabe unabhängig von der Oberfläche auf Pflichtangabe, Typ, Länge, Format und zulässige Werte prüfen, ungültige Eingaben vollständig abweisen (keine Teilspeicherung, keine stillschweigende Korrektur) und die betroffenen Felder verständlich benennen. Das Entfernen führender und nachfolgender Leerzeichen gilt nicht als Korrektur.
- **FR-023**: Obmänner MÜSSEN eine Liste ausschließlich ihrer eigenen Mandate sehen, mit mindestens Mandatsnummer, Versicherungsnehmer, Ort, Gültig ab, Status und gegebenenfalls Vertragsende. Die Liste zeigt standardmäßig aktive Mandate; archivierte MÜSSEN wählbar sein. Die Liste DARF keine Bankverbindung enthalten.
- **FR-024**: Obmänner MÜSSEN eigene Mandate öffnen und alle erfassten Felder einsehen können.
- **FR-025**: Obmänner MÜSSEN alle selbst erfassten Felder eigener aktiver Mandate ändern können; es gelten dieselben Regeln wie bei der Anlage. Vom System geführte Werte (zuständiger Obmann, Mandatsnummer, Gesamtversicherungssummen, Status) sind nicht frei änderbar.
- **FR-026**: Das System MUSS verhindern, dass eine Speicherung auf veraltetem Stand eine zwischenzeitliche Änderung, Kündigung, Rücknahme oder Archivierung überschreibt.

#### Kündigung und Archivierung

- **FR-027**: Obmänner MÜSSEN für eigene aktive, nicht gekündigte Mandate eine Kündigung mit ihrem Eingangsdatum und ihrer Art (regulär oder außerordentlich wegen Todesfalls) erfassen können. Vor der ausdrücklichen Bestätigung MUSS das System das Vertragsende anzeigen. Maßgeblich ist der früheste Eingang beim Obmann oder bei der Geschäftsstelle. Das Eingangsdatum DARF weder in der Zukunft noch vor dem 1.1. des Vorjahres liegen.
- **FR-063**: Das System MUSS das Vertragsende einer Kündigung bestimmen: bei Eingang bis einschließlich 30.09. der 31.12. desselben Jahres; bei Eingang ab dem 1.10. der 31.12. des Folgejahres, bei einer außerordentlichen Kündigung wegen Todesfalls der 31.12. desselben Jahres. Eine außerordentliche Kündigung DARF nur bei Eingang ab dem 1.10. erfasst werden. Daten gelten nach Europe/Berlin. Das Vertragsende einer Kündigung DARF nicht von Hand gesetzt werden.
- **FR-069**: Obmänner MÜSSEN für eigene aktive, nicht gekündigte Mandate einen Ausschluss wegen Nichtzahlung erfassen können. Vertragsende ist der im Bescheid genannte Tag, an dem der Ausschluss wirksam wird, auch mitten im Jahr. Er DARF weder vor dem 1.1. des Vorjahres noch nach dem 31.12. des Folgejahres liegen. Vor der ausdrücklichen Bestätigung MUSS das System Vertragsende und Zeitpunkt der Archivierung anzeigen. Ein Mandat mit erfasstem Ausschluss gilt in dieser Spezifikation als gekündigt; FR-064 und FR-065 gelten auch für ihn.
- **FR-064**: Ein gekündigtes Mandat MUSS bis zur Archivierung änderbar bleiben, und der Obmann MUSS die Kündigung bis dahin nach Bestätigung zurücknehmen können.
- **FR-065**: Das System MUSS ein gekündigtes Mandat ab dem 1.1. nach dem Vertragsende ohne Zutun eines Benutzers als archiviert behandeln, auch wenn der Statuswechsel erst später gespeichert wird; liegt dieser Zeitpunkt bei der Erfassung schon zurück, sofort. Ein anderer Weg zur Archivierung DARF nicht bestehen.
- **FR-028**: Archivierte Mandate DÜRFEN auf keinem Weg geändert werden und MÜSSEN für den zuständigen Obmann vollständig einsehbar bleiben, solange nicht nach den Regeln zur Aufbewahrung und Löschung (eigenes Feature) die Verarbeitung eingeschränkt oder gelöscht wird.
- **FR-029**: Angaben, die einer gesetzlichen Aufbewahrungspflicht unterliegen, DÜRFEN vor Ablauf der Frist nicht gelöscht werden. Dieses Feature DARF Mandate ausschließlich als Fehlanlage (FR-066) oder aufgrund eines Widerspruchs (FR-068) löschen; Löschung nach Fristablauf und Einschränkung der Verarbeitung regelt ein eigenes Feature.
- **FR-066**: Der zuständige Obmann, der das Mandat angelegt hat, MUSS ein eigenes aktives, nicht gekündigtes Mandat bis 20 × 24 Stunden nach der Anlage nach ausdrücklicher Bestätigung als Fehlanlage löschen können. Später oder auf anderem Weg als nach dieser Anforderung und FR-068 DARF keine Löschung möglich sein.
- **FR-068**: Der zuständige Obmann, der das Mandat angelegt hat, MUSS für ein eigenes aktives, nicht gekündigtes Mandat bis 20 × 24 Stunden nach der Anlage mit einer eigenen Funktion einen Widerspruch mit Eingangsdatum erfassen können. Maßgeblich ist der früheste Eingang beim Obmann oder bei der Geschäftsstelle; das Datum DARF weder in der Zukunft noch vor dem 1.1. des Vorjahres liegen. Nach ausdrücklicher Bestätigung MUSS das Mandat nach FR-067 gelöscht und der Widerspruch mit Eingangsdatum im Änderungsprotokoll festgehalten werden. Die Widerspruchsfrist von 14 Tagen ab Aushändigung der Unterlagen prüft das System nicht.
- **FR-067**: Die Löschung als Fehlanlage oder aufgrund eines Widerspruchs MUSS die Mandatsdaten unwiderruflich aus dem Mandatsbestand entfernen; das Mandat DARF danach weder angezeigt noch geöffnet oder geändert werden und verhält sich wie ein nicht vorhandenes (FR-013). Seine Nummer DARF nicht neu vergeben werden, und der ursprüngliche Anlagevorgang DARF kein neues Mandat erzeugen. Die Einträge im Änderungsprotokoll bleiben samt Werten erhalten.

#### Schutz sensibler Daten

- **FR-030**: Alle Daten MÜSSEN bei der Übertragung verschlüsselt sein. Mandatsdaten, Änderungsprotokollwerte und Geheimnisse der Anmeldung MÜSSEN zusätzlich schon durch die Anwendung verschlüsselt gespeichert werden; alle übrigen Daten MÜSSEN mindestens auf Speicherebene verschlüsselt sein. Ohne Speicherverschlüsselung DÜRFEN nur erfundene Testdaten verwendet werden.
- **FR-031**: Mandatsdaten DÜRFEN nicht in technischen Protokollen, im Protokoll der Sicherheitsereignisse, in Fehlermeldungen oder Links erscheinen; Fehlermeldungen DÜRFEN keine internen Details preisgeben.
- **FR-032**: Mandatsinhalte DÜRFEN nach Abmeldung oder Sitzungsende nicht aus lokal zwischengespeicherten Seiten auf dem Gerät abrufbar sein. Eingabefelder für Mandatsdaten DÜRFEN keine Speicherung zur späteren Vervollständigung anfordern.
- **FR-040**: Die anwendungsseitige Verschlüsselung MUSS je Organisation (Instanz) einen eigenen Schlüssel verwenden, gemeinsam für die Daten aller ihrer Obmänner; Schlüssel je Obmann DARF es nicht geben. Der Schlüssel MUSS getrennt von den Daten verwahrt, gesichert und wechselbar sein. Nach einem Wechsel wird nur noch mit dem neuen Schlüssel verschlüsselt; frühere Schlüssel derselben Organisation bleiben ausschließlich zum Lesen älterer Daten erhalten. Ohne verfügbaren Schlüssel DARF die Anwendung nicht starten.
- **FR-046**: Für einen kompromittierten Schlüssel MUSS ein dokumentiertes Wartungsverfahren des Betreibers mit erhöhten Rechten bestehen, das betroffene Daten einschließlich des Änderungsprotokolls neu verschlüsselt und seine Durchführung protokolliert; Inhalte DÜRFEN dabei nicht verändert werden.
- **FR-041**: Daten MÜSSEN mindestens täglich verschlüsselt gesichert werden (höchstens 24 Stunden Datenverlust). Die Wiederherstellung MUSS mindestens halbjährlich erprobt und dokumentiert werden, einschließlich der Wiederherstellung des Schlüssels aus seiner getrennt verwahrten Kopie.
- **FR-042**: Zustandsändernde Anfragen MÜSSEN gegen Anfragefälschung durch fremde Seiten geschützt sein.
- **FR-043**: Die Anwendung DARF nicht in fremde Seiten eingebettet werden können und DARF keine Inhalte fremder Herkunft ausführen oder nachladen.
- **FR-044**: Anfragegröße, Ergebnismengen und gleichzeitige rechenintensive Anmeldeprüfungen MÜSSEN begrenzt sein.
- **FR-047**: Der Betrieb MUSS Anmeldeversuche je Quelladresse durch die Plattform begrenzen. Ohne diese Begrenzung DARF die Anwendung nicht produktiv betrieben werden.
- **FR-048**: Maßstab für die Sicherheitsmaßnahmen ist OWASP ASVS 5.0, Stufe 2 (alle zutreffenden Anforderungen der Stufen 1 und 2). Jede Abweichung MUSS begründet, mit Ausgleichsmaßnahmen dokumentiert und vom Geschäftsführer akzeptiert werden.
- **FR-056**: Je Obmann MÜSSEN begrenzt sein: manuelle Anlagen auf 10 je Tag, Änderungen, Kündigungen, Ausschlüsse, Rücknahmen, Löschungen von Fehlanlagen und Widersprüche zusammen auf 20 je Tag, Abrufe von Mandaten (Liste und Öffnen) auf 300 je 10 Minuten. Ein Tag ist der Kalendertag (Europe/Berlin). Bei Anlagen, Änderungen, Kündigungen, Ausschlüssen, Rücknahmen, Löschungen und Widersprüchen zählen nur wirksam gespeicherte Vorgänge; eine Löschung gibt die verbrauchte Anlage nicht zurück; die automatische Archivierung zählt nicht.
- **FR-057**: Alle Werte, die nicht erratbar sein müssen (Sitzungs- und Schutzkennungen, Mandatskennungen in Links, Startpasswörter, Ersatzcodes), MÜSSEN kryptografisch zufällig mit mindestens 128 Bit erzeugt werden.
- **FR-058**: Im Produktivbetrieb MÜSSEN sich Systemkomponenten untereinander mit Zertifikaten oder kurzlebigen Zugangsmitteln ausweisen, nicht mit unveränderlichen Passwörtern. Geheimnisse MÜSSEN aus einem Geheimnisverwaltungsdienst stammen.
- **FR-059**: Die produktive Auslieferung DARF keine Test- oder Entwicklungsfunktionen enthalten.
- **FR-060**: Vor dem Produktivbetrieb MÜSSEN dokumentiert sein: Datenklassen mit Schutz- und Aufbewahrungsregeln, Schlüsselverwaltung und Kryptoinventar, Protokollinventar, Berechtigungsregeln, Kommunikationsbeziehungen, ressourcenintensive Funktionen, Fristen zur Behebung von Schwachstellen und eine Stückliste der Fremdkomponenten.

#### Protokollierung

- **FR-033**: Das System MUSS jede Anlage, Änderung, Kündigung, jeden Ausschluss, jede Rücknahme, Archivierung, Löschung einer Fehlanlage und jeden Widerspruch mit Benutzer (bei der automatischen Archivierung: „System“), Zeitpunkt, betroffenem Mandat, Art des Vorgangs und den vollständigen geänderten Werten (alt und neu, einschließlich vom System geführter Werte) protokollieren.
- **FR-034**: Fachliche Änderung und Protokolleintrag MÜSSEN untrennbar sein: ohne Protokolleintrag keine Änderung.
- **FR-035**: Änderungsprotokoll, Sicherheitsereignisse und Lesezugriffe DÜRFEN über die Anwendung weder geändert noch gelöscht werden können. Das Änderungsprotokoll MUSS dauerhaft erhalten bleiben.
- **FR-036**: Das Änderungsprotokoll ist ein geschützter Fachdatenbestand, getrennt von technischen Protokollen. Es MUSS mindestens so stark geschützt sein wie die Mandate selbst: verschlüsselt bei Übertragung und Speicherung, ohne Zugriff für Unbefugte und ohne Einsicht für Administratoren über die Oberfläche.
- **FR-037**: Das System MUSS sicherheitsrelevante Ereignisse (erfolgreiche und fehlgeschlagene Anmeldungen mit verwendetem Faktor, Wartezeiten, Abschluss der Erstanmeldung, Verwendung von Ersatzcodes, Änderungen an Passwort, Passkeys und Ersatzcodes, Beenden von Sitzungen, Abmeldungen, verweigerte Zugriffe, abgewiesene Eingaben, überschrittene Mengenbegrenzungen) mit Zeitpunkt in UTC und, soweit bekannt, Benutzer protokollieren, ohne Passwörter, Codes oder abgewiesene Feldinhalte zu speichern. Kann eine erfolgreiche Anmeldung nicht protokolliert werden, MUSS sie verweigert werden; Abweisungen bleiben bestehen, und der Ausfall MUSS im technischen Protokoll erscheinen.
- **FR-045**: Das System MUSS jeden Lesezugriff auf Mandate (Liste und geöffnetes Mandat) mit Benutzer, Zeitpunkt und den angezeigten Mandaten protokollieren, ohne Mandatsdaten zu speichern. Ohne Protokolleintrag DÜRFEN keine Mandatsdaten ausgegeben werden.
- **FR-061**: Im Produktivbetrieb MÜSSEN technische Protokolle und Sicherheitsereignisse an ein getrenntes System übertragen werden; Mandatsdaten DÜRFEN darin nicht enthalten sein.

#### Abgrenzung (nicht Teil dieses Features)

- Transfer von Mandaten zwischen Obmännern
- Anlage und Pflege der Organisation durch den Administrator (eigenes Feature)
- Zugriff für Geschäftsstelle und Kunden
- Administrationsfunktionen (einschließlich Anlage, Sperrung und Zurücksetzen von Benutzerkonten)
- Wiederherstellung bei vergessenem Passwort oder bei Verlust aller Passkeys und Ersatzcodes

### Key Entities *(include if feature involves data)*

Begriffe: **Mandatsdaten** sind alle zu einem Mandat erfassten Felder einschließlich Versicherungssummen, Gesamtsummen und Bemerkungen. **Kontodaten** sind Benutzerkennung, Quelladresse und die Angaben in Sicherheitsereignissen. „Personenbezogene Daten“ umfasst beides.

- **Organisation**: Die eine Organisation einer Instanz, zu der alle Obmänner und Mandate gehören. Ihre Angaben legt das eigene Feature zur Organisationsanlage fest.
- **Obmann**: Benutzer mit Zugangsdaten (Passwort, Passkeys, Ersatzcodes) und Kontostatus (Erstanmeldung offen, eingerichtet, gesperrt); zuständig für beliebig viele Mandate.
- **Mandat**: Versicherungsverhältnis mit vom System vergebener, eindeutiger Mandatsnummer, Versicherungsnehmer (mit optionalen Kontaktdaten), Adresse, Einzugsermächtigung (nur dann mit Bankverbindung), Gültig ab, Vertrauensperson, Versicherungssummen, optionalen Angaben, gegebenenfalls Kündigung (Eingangsdatum, Vertragsende) oder Ausschluss (Vertragsende) und Status (aktiv oder archiviert). Gehört genau einem Obmann; Statuswechsel nur von aktiv nach archiviert oder, als Fehlanlage oder durch Widerspruch, nach gelöscht (ohne Mandatsdaten).
- **Vertrauensperson**: Ansprechperson eines Mandats mit Name und Kontaktdaten.
- **Versicherungssummen**: Neun erfasste Euro-Beträge eines Mandats gemäß FR-016 sowie die vom System geführten Gesamtsummen „neu“ und „alt“.
- **Änderungsprotokoll-Eintrag**: Unveränderlicher Nachweis einer Anlage, Änderung, Kündigung, eines Ausschlusses, einer Rücknahme, Archivierung, Löschung oder eines Widerspruchs mit Benutzer, Zeitpunkt, Mandat, Vorgangsart und Werten.
- **Sicherheitsereignis**: Protokollierter Vorgang rund um Anmeldung, Zugriffsverweigerung und abgewiesene Eingaben.
- **Bekanntes Gerät**: Ein Browser, von dem aus sich der Obmann erfolgreich angemeldet hat; beeinflusst nur die Wartezeit.
- **Lesezugriff**: Protokollierter Abruf mit Benutzer, Zeitpunkt und angezeigten Mandaten, ohne Mandatsdaten.
- **Sitzung**: Eine laufende Anmeldung mit Beginn, letzter Aktivität, Browser und Quelladresse, die der Obmann sehen und beenden kann.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein eingerichteter Obmann kann sich einschließlich zweitem Faktor in unter 1 Minute anmelden; die Erstanmeldung ist in unter 5 Minuten abgeschlossen.
- **SC-002**: Ein Obmann mit vorliegenden Unterlagen legt ein vollständiges Mandat in unter 5 Minuten an.
- **SC-003**: 90 % der Obmänner legen ihr erstes Mandat ohne fremde Hilfe erfolgreich an.
- **SC-004**: Mandatsliste und geöffnetes Mandat sind bei bis zu 1.000 Mandaten je Obmann in 95 % der Aufrufe innerhalb von 2 Sekunden sichtbar.
- **SC-005**: 100 % der geprüften Zugriffsversuche auf fremde Mandate (Liste, Öffnen, Bearbeiten, Kündigen, Ausschluss, Rücknahme, Löschen, Widerspruch, direkter Link, geratene Kennung, manipulierte Eingabe) werden ohne jede Preisgabe von Mandatsdaten abgewiesen.
- **SC-006**: Zu 100 % der Anlagen, Änderungen, Kündigungen, Ausschlüsse, Rücknahmen, Archivierungen, Löschungen und Widersprüche existiert ein vollständiger Protokolleintrag.
- **SC-007**: Es existieren zu keinem Zeitpunkt zwei Mandate mit derselben Mandatsnummer.
- **SC-008**: Mit eindeutigen Markerwerten in allen Mandatsfeldern finden sich in technischen Protokollen, Sicherheitsereignissen, Fehlerantworten und Links null Vorkommen.
- **SC-009**: 100 % der archivierten Mandate sind für den zuständigen Obmann einsehbar und auf keinem Weg änderbar.
- **SC-010**: Bei 100 % der Mandate entspricht „Gesamte Versicherungssumme neu“ centgenau der Summe der neun Versicherungsbeträge.
- **SC-011**: Zugangsdaten, Sitzungen und verschlüsselte Daten einer Instanz sind in einer anderen Instanz wertlos.
- **SC-012**: In Datenbank und Sicherungen sind ohne Schlüssel keine Mandatsdaten lesbar.
- **SC-013**: Zu 100 % der Ausgaben von Mandatsdaten beim Auflisten und Öffnen existiert ein Protokolleintrag.
- **SC-014**: Eine erprobte Wiederherstellung gelingt mit höchstens 24 Stunden Datenverlust.
- **SC-015**: Vor dem Produktivbetrieb ist für 100 % der zutreffenden ASVS-Anforderungen der Stufen 1 und 2 ein Nachweis oder eine akzeptierte Abweichung dokumentiert.
- **SC-016**: In 100 % der geprüften Stichtagsfälle (30.09., 01.10., Jahreswechsel) stimmt das Vertragsende, und kein gekündigtes Mandat ist ab dem 1.1. nach dem Vertragsende noch änderbar.
- **SC-017**: 100 % der geprüften Löschversuche und Widersprüche zu Mandaten, die älter als 20 Tage, gekündigt, archiviert oder fremd sind, werden abgewiesen.
- **SC-018**: 100 % der Mandate ohne Einzugsermächtigung enthalten keine Bankverbindung.

## Assumptions

- Abhängigkeit: Die Organisation der Instanz ist angelegt, bevor Obmänner das System nutzen. Bis das Feature zur Organisationsanlage umgesetzt ist, wird sie für Entwicklung und Test vorbereitet bereitgestellt.
- Obmann-Konten werden außerhalb dieses Features angelegt, gesperrt und zurückgesetzt; dabei wird ein zufällig erzeugtes Startpasswort (FR-057) auf sicherem Weg übergeben.
- Der zweite Faktor ist ein Passkey nach FIDO2: entweder auf einem Sicherheitsschlüssel oder in einem Gerät bzw. Passwortmanager (auch synchronisiert), jeweils mit Entsperrung durch PIN oder Biometrie. Die Biometrie bleibt auf dem Gerät.
- Jeder Obmann verfügt über ein geeignetes Gerät; ein zweiter Passkey wird empfohlen.
- Jede Instanz ist unter einem eigenen Hostnamen erreichbar; Passkeys sind an ihn gebunden, ein Wechsel macht sie ungültig.
- Die Anwendung wird auf Deutsch im Webbrowser an Arbeitsplatz- und Mobilgeräten genutzt; ein Offline-Betrieb ist nicht vorgesehen.
- Alle Beträge sind in Euro, höchstens 999.999.999,99 je erfasstem Betrag; die Gesamtsummen müssen die Summe aller Höchstbeträge aufnehmen können.
- Feldregeln, soweit nicht anders festgelegt: Namen, Straße und Ort höchstens 200 Zeichen; Hausnummer höchstens 20 Zeichen; Postleitzahl deutsch (5 Ziffern); Telefonnummern höchstens 30 Zeichen (Ziffern, Leerzeichen, `+`, `-`, `/`, Klammern); E-Mail-Adressen in gültigem Format, höchstens 254 Zeichen; Bemerkungen höchstens 2.000 Zeichen.
- Eine Bankverbindung wird nur bei Einzugsermächtigung als IBAN mit Kontoinhaber erfasst; der zuständige Obmann sieht sie beim Öffnen des Mandats vollständig.
- Ein Mandat hat genau einen Versicherungsnehmer, eine Adresse, höchstens eine Bankverbindung und eine Vertrauensperson.
- Die Mandatsnummer wird fortlaufend aus dem Bereich 10000–99999 vergeben (höchstens 90.000 Mandate je Instanz); Lücken sind zulässig.
- Die Archivierung ist endgültig; eine Reaktivierung ist nicht vorgesehen.
- Außerordentlich ist allein die Kündigung wegen Todesfalls. Kündigungen enden zum 31.12.; mitten im Jahr kann nur ein Ausschluss wegen Nichtzahlung wirksam werden. Weitere Beendigungsgründe der Satzung bildet dieses Feature nicht ab.
- Die 20 Tage für Fehlanlage und Widerspruch zählen ab der Anlage im System, nicht ab der Aushändigung der Unterlagen. Eine erst später bemerkte Fehlanlage oder ein erst später erfasster Widerspruch führt nicht zur Löschung.
- Status, Eingangsdatum und Art der Beendigung sowie Vertragsende sind vom System geführte Verwaltungsangaben; für FR-030 gilt für sie der Schutz auf Speicherebene.
- „Bemerkung (öffentlich)“ und „Bemerkung (intern)“ sind in diesem Feature nur für den zuständigen Obmann sichtbar; die Unterscheidung wird erst mit späterem Zugriff Dritter wirksam.
- Eine Oberfläche zur Einsicht in Änderungsprotokoll und Sicherheitsereignisse ist nicht Teil dieses Features; die Daten müssen aber vollständig auswertbar vorliegen.
- VERA ist das führende System für die Mandatsdaten. Ein maschineller Zugriff der Finanzbehörde ist nicht vorgesehen (steuerrechtlich noch zu bestätigen).
- Personenbezogene Daten sind, ausgenommen im Änderungsprotokoll, zu löschen, sobald sie nicht mehr erforderlich sind und weder eine Aufbewahrungspflicht noch Rechtsansprüche entgegenstehen (Vorprüfung: [data-retention.md](../../docs/data-retention.md), noch rechtlich zu bestätigen). Innerhalb dieses Features wird nichts gelöscht.
- Das künftige Feature zur Aufbewahrung und Löschung MUSS als Fristbeginn das Ende des Jahres verwenden, in dem das Vertragsende liegt, die Verarbeitung einschränken, sobald nur noch die Aufbewahrung der Zweck ist, Daten nach Ablauf ihrer Frist unverzüglich und automatisch, ohne manuellen Anstoß, löschen, die Löschung aussetzen, solange ein Hinderungsgrund besteht (z. B. offene Betriebsprüfung oder offener Anspruch), aus einer Sicherung wiederhergestellte fällige Daten erneut löschen, das Änderungsprotokoll unangetastet lassen (für Sicherheitsereignisse, Lesezugriffe und Sicherungen sind keine Löschfristen festgelegt), jede Löschung ohne die gelöschten Inhalte protokollieren und gelöschte Mandatsnummern nicht neu vergeben (FR-020). Dafür sind FR-028 und FR-029 anzupassen.
- Verantwortlich für Datenschutz (einschließlich Aufbewahrung, Auskunft, Löschansprüchen), Auswertung der Protokolle, Risikoakzeptanz und Sicherheitsvorfälle ist der Geschäftsführer.
- Voraussetzungen für den Produktivbetrieb: geklärte Aufbewahrungs- und Löschregeln; bis zum Feature zur Aufbewahrung und Löschung ein dokumentiertes Verfahren, fällige Löschungen und berechtigte Löschverlangen fristgerecht zu erfüllen; ein Vorgehen zur Auswertung der Protokolle mit Meldung mindestens bei gehäuften Fehlversuchen und Zugriffsverweigerungen; ein Vorgehen bei Sicherheitsvorfällen (Sitzungen beenden, Konten sperren, Schlüssel wechseln, Meldung nach Art. 33 DSGVO, in der Regel binnen 72 Stunden).
- Das künftige Feature zur Kontoverwaltung MUSS vor einem Zurücksetzen die Identität prüfen, Startpasswörter sicher und getrennt von der Benutzerkennung übergeben und jede Kontoänderung protokollieren. Benutzerkennungen DÜRFEN nicht aus Namen abgeleitet werden; Konten werden erst kurz vor der Nutzung angelegt.
- Obmänner werden angewiesen, Passwort, Passkey und Ersatzcodes getrennt aufzubewahren, ihr Anbieterkonto mit einem zweiten Faktor zu schützen, einen zweiten Passkey anzulegen, Ersatzcodes nur bei Ausfall des Passkeys zu nutzen und Auffälligkeiten sofort zu melden.
- Wer Laufzeitumgebung und Schlüssel verwaltet, kann technisch auf Daten zugreifen; der Schutz davor ist dort organisatorisch zu regeln. Der Ausschluss des Administrators in FR-015 bezieht sich auf die Oberfläche.
- Ein künftiger lesender Zugriff der Geschäftsstelle (zumindest auf Deckblätter) wird in einem eigenen Feature festgelegt, einschließlich der Frage, was ein Deckblatt enthält. In diesem Feature hat die Geschäftsstelle keinen Zugriff.
- Suche, Export und Import von Mandaten sowie die Übernahme eines Altbestands sind nicht Teil dieses Features.
