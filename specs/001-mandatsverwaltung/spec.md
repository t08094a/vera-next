# Feature Specification: Mandatsverwaltung für Vertrauenspersonen

**Feature Branch**: `001-mandatsverwaltung`

**Created**: 2026-11-27

**Status**: Draft

**Input**: User description: "Eine Vertrauensperson der Brandversicherung meldet sich sicher mit Passwort und zweitem Faktor an und verwaltet ihren Stamm von Versicherungsmandaten. Funktionen: Neues Mandat anlegen (anlegende Vertrauensperson wird automatisch zuständig; jedes Mandat gehört immer genau einer Vertrauensperson); Liste ausschließlich der eigenen Mandate, Mandat öffnen und bearbeiten; Mandate werden nie gelöscht, sondern nur archiviert (nicht mehr bearbeitbar, für die zuständige Vertrauensperson weiter einsehbar). Pflichtfelder: Versicherungsnehmer, Mandatsnummer (eindeutig über den gesamten Mandatsstamm aller Vertrauenspersonen), Adresse, Bankverbindung, gültig ab, Vertrauensperson mit Kontaktdaten, Versicherungssummen Erntewert, Totes Inventar, Totes Inventar Gewerbebetrieb, Totes Inventar Einzelstücke, Lebendes Inventar, Häusliches Inventar, Vorsorgeversicherung, Feuerwehrkosten, Aufräumungs- und Rettungskosten, Gesamte Versicherungssumme neu, Gesamte Versicherungssumme alt. Optional: Kontaktdaten des Versicherungsnehmers, Mitglied seit, Bemerkung (öffentlich), Bemerkung (intern), optierend (Ja/Nein: Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar). Sicherheit: Eine Vertrauensperson darf Mandate anderer Vertrauenspersonen weder sehen noch bearbeiten, auch nicht über direkte Links oder geratene Kennungen; Bankverbindung und personenbezogene Daten sind besonders schutzwürdig; jede Anlage, Änderung und Archivierung wird mit Benutzer, Zeitpunkt und geänderten Werten nachvollziehbar protokolliert. Nicht Teil: Transfer von Mandaten zwischen Vertrauenspersonen, Zugriff für Geschäftsstelle und Kunden, Administrationsfunktionen. Der Administrator hat grundsätzlich keinen Zugriff auf Mandatsinhalte über die Oberfläche."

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
- Q: Wie viele Mandate darf eine Vertrauensperson manuell anlegen? → A: 10 je Tag.
- Q: Wie viele Änderungen und Archivierungen sind erlaubt? → A: 20 je Tag.
- Q: Wird je Vertrauensperson mit eigenen Schlüsseln verschlüsselt? → A: Nein, je Organisation mit einem Schlüssel.
- Q: Dürfen Mandate gelöscht werden? → A: Nicht vor Ablauf der Aufbewahrungsfristen; Löschung danach ist ein eigenes Feature (ersetzt „nie gelöscht“ aus der ursprünglichen Beschreibung).
- Q: Wie wird nach Ablauf der Frist gelöscht? → A: Automatisch.
- Q: Wann beginnt die Aufbewahrungsfrist? → A: Mit dem Ende des Jahres, in dem das Mandat endet (Jahr vor der Archivierung).
- Q: Wie wird archiviert? → A: Nur über eine Kündigung, zu Beginn des auf das Vertragsende folgenden Kalenderjahres (ersetzt das sofortige Archivieren).
- Q: Bis wann muss gekündigt werden? → A: Bis spätestens 30.09. eines Jahres (drei Monate vor Jahresende); bei späterer Kündigung besteht das Mandatsverhältnis ein weiteres Jahr.
- Q: Was gilt zwischen Kündigung und Archivierung? → A: Das Mandat bleibt änderbar, die Kündigung ist widerrufbar.
- Q: Gibt es außerordentliche Kündigungen? → A: *(überholt durch 042 FR-012)* Im Todesfall; sie sind nicht an die Dreimonatsfrist zum Jahresende gebunden. Während des Jahres verhält sie sich wie eine reguläre Kündigung; alle Kündigungen in den ersten neun Monaten sind regulär.
- Q: Dürfen Fehlanlagen gelöscht werden? → A: Ja, durch dieselbe Vertrauensperson, binnen 7 Tagen nach der Anlage.
- Q: Was geschieht dabei mit dem Änderungsprotokoll? → A: Es bleibt samt Werten erhalten.
- Q: Ist VERA das führende System für die Mandatsdaten? → A: Ja. Ein maschineller Zugriff der Finanzbehörde ist nicht vorgesehen.
- Q: Welche Löschfristen gelten für das Änderungsprotokoll? → A: Keine; es wird nicht gelöscht.
- Q: Wie lange kann ein Mandat gelöscht werden? → A: 20 Tage nach der Anlage, damit auch Widersprüche erfasst werden können, die nach Ablauf von 14 Tagen eingehen (ersetzt 7 Tage).
- Q: Wie wird ein Widerspruch erfasst? → A: Mit einer eigenen Funktion „Widerspruch“.
- Q: Ist die Bankverbindung ein Pflichtfeld? → A: Nein; sie wird nur bei Einzugsermächtigung benötigt (ersetzt das Pflichtfeld).
- Q: Wie ist die Einzugsermächtigung voreingestellt? → A: Mit „Ja“.
- Ergänzung: Obmann und Vertrauensperson sind dieselbe Person; verwendet wird nur der Begriff „Vertrauensperson“ (ersetzt „Obmann“, auch in der zitierten ursprünglichen Beschreibung). Das Pflichtfeld „Vertrauensperson mit Kontaktdaten“ je Mandat entfällt; zuständig ist die Vertrauensperson, die das Mandat führt.
- Q: Woher kommen die Kontaktdaten der Vertrauensperson? → A: Sie pflegt sie selbst in einem eigenen Feature; sie erscheinen im Versicherungsschein.
- Q: Werden die Vorsorgeversicherung (höchstens 15 % der Gesamtsumme) und die Mindestsumme von 10.000 € geprüft? → A: Ja, in einem eigenen Feature.
- Q: Wie wird die Widerspruchsfrist von 14 Tagen geprüft? → A: Anhand des Datums der Aushändigung der Unterlagen, das im Mandat erfasst wird (ersetzt „prüft das System nicht“).
- Q: Wann wird ein ausgeschlossenes Mandat archiviert? → A: Sofort mit der Erfassung, nicht erst zum Jahreswechsel.
- Q: Wie lange bleibt das Änderungsprotokoll erhalten? → A: Bis die Aufbewahrungsfrist des archivierten Mandats abgelaufen ist; dann werden seine Einträge mit dem Mandat gelöscht (ersetzt „wird nicht gelöscht“).
- Q: Was geschieht mit den Protokollwerten von Fehlanlagen und Widersprüchen? → A: Sie werden mit der Löschung entfernt; erhalten bleiben Vorgang, Benutzer, Zeitpunkt, Feldnamen und die Daten des Widerspruchs (ersetzt „bleibt samt Werten erhalten“).
- Q: Wie lange werden Sicherheitsereignisse und Lesezugriffe aufbewahrt? → A: 2 Jahre; vom Datenschutz zu bestätigen.
- Q: Wie erhält die Finanzbehörde bei einer Außenprüfung die Daten? → A: Über einen Export (eigenes Feature).
- Q: Bildet VERA die übrigen Beendigungsgründe der Satzung ab? → A: Nein; nur Kündigung, Kündigung wegen Todesfalls und Ausschluss wegen Nichtzahlung.
- Q: Wann wird der Jahresbeitrag eingezogen? → A: Im Dezember, rückwirkend für das laufende Jahr.
- Q: Wie werden versehentliche Ausschlüsse und Löschungen verhindert? → A: Durch eine ausdrückliche Nachfrage mit Hinweis auf die Folgen.
- Q: Was gilt, wenn das Sicherheitsereignis einer Änderung am Zugang nicht gespeichert werden kann? → A: Die Änderung unterbleibt; Abmelden und Beenden von Sitzungen gelingen trotzdem.
- Q: Welches Eingangsdatum zählt? → A: Das früheste bei der Vertrauensperson oder bei der Geschäftsstelle.
- Q: Welche weitere Beendigung neben der Kündigung wegen Todesfalls wird erfasst? → A: Der Ausschluss wegen Nichtzahlung.
- Q: Welches Vertragsende gilt beim Ausschluss? → A: Der im Bescheid genannte Tag, an dem er wirksam wird, auch mitten im Jahr.

- Q: Wie wird verteiltes Raten gebremst, ohne die Vertrauensperson auszusperren? → A: Bekannte Geräte behalten eine eigene Wartezeit; alle unbekannten teilen sich eine exponentielle Wartezeit je Konto.
- Q: Passen die Tagesgrenzen für Anlagen, Änderungen und Archivierungen? → A: Ja.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Sicher anmelden (Priority: P1)

Eine Vertrauensperson meldet sich mit Benutzerkennung, Passwort und einem Passkey als zweitem Faktor an und gelangt erst danach zu ihrem Mandatsbereich. Bei der Erstanmeldung ersetzt sie das Startpasswort durch ein eigenes, registriert einen Passkey und erhält Ersatzcodes. Sie kann sich jederzeit abmelden.

**Why this priority**: Ohne verlässliche Identität gibt es keine Zuständigkeit, keine Trennung der Mandatsstämme und kein nachvollziehbares Protokoll. Alle weiteren Stories setzen darauf auf.

**Independent Test**: Mit einem neu bereitgestellten Konto einer Vertrauensperson lässt sich prüfen, dass die Erstanmeldung vollständig durchlaufen werden muss, die Anmeldung nur mit beiden Faktoren gelingt, Fehlversuche begrenzt werden und nach Abmeldung oder Inaktivität kein geschützter Inhalt mehr erreichbar ist.

**Acceptance Scenarios**:

1. **Given** ein aktives Konto einer Vertrauensperson, **When** die Vertrauensperson das korrekte Passwort eingibt und sich mit ihrem Passkey bestätigt, **Then** ist sie angemeldet, sieht ihre Mandatsliste und den Zeitpunkt ihrer letzten Anmeldung samt Zahl der seither fehlgeschlagenen Versuche.
2. **Given** ein aktives Konto einer Vertrauensperson, **When** nur das Passwort korrekt eingegeben wurde, **Then** sind keine Mandatsdaten und keine Mandatsfunktionen erreichbar.
3. **Given** eine falsche Benutzerkennung oder ein falsches Passwort, **When** die Anmeldung versucht wird, **Then** erscheint eine neutrale Fehlermeldung, die nicht verrät, ob das Konto existiert.
4. **Given** drei aufeinanderfolgende Fehlversuche von demselben bekannten Gerät oder von unbekannten Geräten, **When** innerhalb der Wartezeit ein weiterer Versuch erfolgt, **Then** wird er auch mit korrekten Angaben abgewiesen und protokolliert; nach Ablauf der Wartezeit gelingt die Anmeldung mit korrekten Angaben.
5. **Given** eine angemeldete Vertrauensperson, **When** sie sich abmeldet oder die Sitzung wegen Inaktivität endet, **Then** führt jeder Zugriff auf Mandatsinhalte, auch über Zurück-Navigation oder gespeicherte Links, zur Anmeldung.
6. **Given** ein neu bereitgestelltes Konto mit Startpasswort, **When** die Vertrauensperson sich erstmals anmeldet, ein eigenes Passwort festlegt, einen Passkey registriert und bestätigt, dass sie die Ersatzcodes gesichert hat, **Then** ist die Erstanmeldung abgeschlossen, sie gelangt zu ihrer Mandatsliste, und das Startpasswort ist ungültig.
7. **Given** eine begonnene, nicht abgeschlossene Erstanmeldung, **When** die Vertrauensperson Mandatsfunktionen aufruft oder sich erneut anmeldet, **Then** erhält sie keinen Zugriff und wird zum Abschluss der Einrichtung geführt.
8. **Given** ein eingerichtetes Konto ohne verfügbaren Passkey, **When** die Vertrauensperson korrektes Passwort und einen unbenutzten Ersatzcode eingibt, **Then** ist sie angemeldet, der Code ist verbraucht und die Verwendung protokolliert.
9. **Given** eine Vertrauensperson mit Passwortmanager, **When** sie sich anmeldet oder bei der Erstanmeldung ein neues Passwort vergibt, **Then** kann der Passwortmanager die Felder ausfüllen und das neue Passwort erzeugen und speichern; auch das Einfügen aus der Zwischenablage ist möglich.
10. **Given** eine seit 8 Stunden bestehende Sitzung, **When** die Vertrauensperson trotz laufender Nutzung weiterarbeitet, **Then** endet die Sitzung und sie muss sich neu anmelden.
11. **Given** eine angemeldete Vertrauensperson, **When** ihr Konto gesperrt oder zurückgesetzt wird, **Then** wird jede ihrer Sitzungen spätestens mit der nächsten Anfrage beendet.
12. **Given** wiederholte Fehlversuche eines Angreifers von unbekannten Geräten, **When** die Vertrauensperson sich mit korrekten Angaben von einem bekannten Gerät anmeldet, **Then** wird sie nicht durch die Wartezeit des Angreifers aufgehalten.
13. **Given** Fehlversuche von mehreren unbekannten Geräten und Quelladressen auf dasselbe Konto, **When** ein weiteres unbekanntes Gerät es innerhalb der Wartezeit versucht, **Then** wird auch dieser Versuch abgewiesen.

---

### User Story 2 - Neues Mandat anlegen (Priority: P2)

Eine angemeldete Vertrauensperson erfasst ein neues Versicherungsmandat mit allen Pflichtfeldern und beliebigen optionalen Feldern. Mit dem Speichern wird sie automatisch zuständig, und das System vergibt die Mandatsnummer und berechnet die Gesamtversicherungssumme.

**Why this priority**: Der Mandatsstamm entsteht erst durch die Anlage; sie ist der erste fachliche Nutzen nach der Anmeldung.

**Independent Test**: Ein Mandat anlegen und prüfen, dass es gespeichert, der anlegenden Vertrauensperson zugeordnet, bei fehlenden oder ungültigen Angaben abgewiesen und im Änderungsprotokoll erfasst wird.

**Acceptance Scenarios**:

1. **Given** eine angemeldete Vertrauensperson, **When** sie alle Pflichtfelder gültig ausfüllt und speichert, **Then** wird das Mandat angelegt, sie ist zuständig, und die Anlage ist mit Benutzer, Zeitpunkt und allen Werten protokolliert.
2. **Given** ein unvollständiges Formular, **When** die Vertrauensperson speichert, **Then** wird nichts angelegt, jedes fehlende oder ungültige Feld wird benannt, und die bereits eingegebenen Werte bleiben im Formular erhalten.
3. **Given** ein gültig ausgefülltes neues Mandat, **When** es gespeichert wird, **Then** erhält es eine bisher nie vergebene fünfstellige Mandatsnummer, „Gesamte Versicherungssumme neu“ ist die Summe der neun Versicherungsbeträge, und „Gesamte Versicherungssumme alt“ ist 0.
4. **Given** eine manipulierte Eingabe, die zuständige Vertrauensperson, Mandatsnummer oder eine Gesamtversicherungssumme vorgibt, **When** sie übermittelt wird, **Then** wird sie abgewiesen und als Sicherheitsereignis protokolliert.
5. **Given** ein neues Mandat ohne Einzugsermächtigung, **When** die Vertrauensperson es ohne Bankverbindung speichert, **Then** wird es angelegt; mit Einzugsermächtigung wird es ohne Kontoinhaber und IBAN abgewiesen.

---

### User Story 3 - Eigene Mandate auflisten und öffnen (Priority: P3)

Eine Vertrauensperson sieht eine Liste ausschließlich ihrer eigenen Mandate und öffnet eines davon, um alle Angaben einzusehen.

**Why this priority**: Das Wiederfinden und Einsehen der Mandate ist der häufigste Anwendungsfall und die Stelle, an der die Trennung zwischen den Vertrauenspersonen wirksam sein muss.

**Independent Test**: Mit zwei Konten von Vertrauenspersonen und je eigenen Mandaten prüfen, dass jede nur ihre Mandate sieht und öffnen kann, auch bei direktem Aufruf fremder Mandate.

**Acceptance Scenarios**:

1. **Given** Vertrauensperson A und Vertrauensperson B mit je eigenen Mandaten, **When** A ihre Liste aufruft, **Then** enthält sie alle Mandate von A und keines von B.
2. **Given** ein Mandat in der eigenen Liste, **When** die Vertrauensperson es öffnet, **Then** sieht sie alle erfassten Felder.
3. **Given** ein Mandat von Vertrauensperson B, **When** A es über einen direkten Link oder eine geratene Kennung aufruft, **Then** erhält A dieselbe Antwort wie bei einem nicht existierenden Mandat, und der Versuch wird protokolliert.
4. **Given** eine Vertrauensperson ohne Mandate, **When** sie die Liste aufruft, **Then** sieht sie einen Hinweis auf die leere Liste und die Möglichkeit, ein Mandat anzulegen.
5. **Given** ein eigenes Mandat, **When** die Vertrauensperson die Liste aufruft oder das Mandat öffnet, **Then** ist der Lesezugriff mit Benutzer, Zeitpunkt und den angezeigten Mandaten protokolliert.

---

### User Story 4 - Mandat bearbeiten (Priority: P4)

Eine Vertrauensperson ändert Angaben eines eigenen, aktiven Mandats und speichert sie. Jede Änderung ist nachvollziehbar.

**Why this priority**: Mandatsdaten ändern sich laufend (Adresse, Bankverbindung, Versicherungssummen); ohne Pflege veraltet der Bestand.

**Independent Test**: Ein eigenes Mandat ändern und prüfen, dass die neuen Werte angezeigt werden, das Protokoll alte und neue Werte enthält und ungültige oder fremde Änderungen abgewiesen werden.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives Mandat, **When** die Vertrauensperson gültige Änderungen speichert, **Then** werden sie übernommen und mit Benutzer, Zeitpunkt, geänderten Feldern sowie alten und neuen Werten protokolliert.
2. **Given** ein eigenes aktives Mandat, **When** ein Pflichtfeld geleert oder ein ungültiger Wert eingegeben wird, **Then** wird die gesamte Änderung abgewiesen und der gespeicherte Stand bleibt unverändert.
3. **Given** dasselbe Mandat ist zweimal geöffnet und wurde in einem Fenster gespeichert, **When** im anderen Fenster auf dem veralteten Stand gespeichert wird, **Then** wird die Speicherung abgewiesen und auf die zwischenzeitliche Änderung hingewiesen.
4. **Given** ein fremdes Mandat, **When** A eine Änderung dafür übermittelt, **Then** wird nichts geändert, A erhält dieselbe Antwort wie bei einem nicht existierenden Mandat, und der Versuch wird protokolliert.
5. **Given** ein eigenes aktives Mandat mit „Gesamte Versicherungssumme neu“ von 100.000 €, **When** ein Versicherungsbetrag um 5.000 € erhöht und gespeichert wird, **Then** ist „neu“ 105.000 € und „alt“ 100.000 €.
6. **Given** ein eigenes aktives Mandat, **When** eine Änderung gespeichert wird, die die Gesamtsumme nicht verändert, **Then** bleiben „neu“ und „alt“ unverändert.

---

### User Story 5 - Mandat kündigen und archivieren (Priority: P5)

Eine Vertrauensperson erfasst die Kündigung eines eigenen Mandats oder den Ausschluss wegen Nichtzahlung. Bei einer Kündigung bestimmt das System das Vertragsende und archiviert das Mandat zu Beginn des folgenden Jahres; ein ausgeschlossenes Mandat archiviert es sofort. Danach bleibt es einsehbar, ist aber nicht mehr änderbar.

**Why this priority**: Archivierung statt Löschen hält den aktiven Bestand übersichtlich und bewahrt die Daten auf; sie wird seltener benötigt als Anlage und Pflege.

**Independent Test**: Für ein eigenes Mandat eine Kündigung erfassen, das angezeigte Vertragsende prüfen, den Jahreswechsel simulieren und prüfen, dass das Mandat weiter angezeigt und geöffnet, aber auf keinem Weg mehr geändert oder gelöscht werden kann.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives Mandat, **When** die Vertrauensperson eine Kündigung mit Eingang am 30.09. des laufenden Jahres erfasst und bestätigt, **Then** ist das Vertragsende der 31.12. dieses Jahres, das Mandat bleibt aktiv und als gekündigt gekennzeichnet, und die Kündigung ist protokolliert.
2. **Given** ein eigenes aktives Mandat, **When** die Vertrauensperson eine reguläre Kündigung mit Eingang am 01.10. erfasst, **Then** ist das Vertragsende der 31.12. des Folgejahres.
3. **Given** ein gekündigtes, noch nicht archiviertes Mandat, **When** die Vertrauensperson es bearbeitet oder die Kündigung zurücknimmt, **Then** wird die Änderung bzw. Rücknahme gespeichert und protokolliert; nach der Rücknahme hat das Mandat kein Vertragsende.
4. **Given** ein gekündigtes Mandat, **When** das auf das Vertragsende folgende Jahr beginnt, **Then** ist es ohne Zutun eines Benutzers archiviert und die Archivierung mit Zeitpunkt und Statuswechsel protokolliert.
5. **Given** ein archiviertes eigenes Mandat, **When** die Vertrauensperson die Ansicht der archivierten Mandate wählt und es öffnet, **Then** sieht sie alle Angaben, deutlich als archiviert gekennzeichnet und ohne Bearbeitungsmöglichkeit.
6. **Given** ein archiviertes Mandat, **When** dennoch eine Änderung, Kündigung oder Rücknahme übermittelt wird, **Then** wird sie abgewiesen, nichts geändert und der Versuch protokolliert.
7. **Given** ein vor mehr als 20 Tagen angelegtes Mandat, **When** eine Vertrauensperson es entfernen oder ohne Kündigung oder Ausschluss archivieren möchte, **Then** steht ihr dafür keine Funktion zur Verfügung.
8. **Given** ein eigenes aktives Mandat, **When** die Vertrauensperson eine außerordentliche Kündigung wegen Todesfalls mit Eingang am 15.11. erfasst, **Then** ist das Vertragsende der 31.12. desselben Jahres.
9. **Given** ein Eingangsdatum zwischen 1.1. und 30.09., **When** eine außerordentliche Kündigung übermittelt wird, **Then** wird sie abgewiesen; die Kündigung ist als reguläre zu erfassen.
10. **Given** ein eigenes aktives Mandat, **When** die Vertrauensperson einen Ausschluss wegen Nichtzahlung mit Wirksamkeit am 15.05. des laufenden Jahres erfasst und bestätigt, **Then** ist das Vertragsende der 15.05., das Mandat ist sofort archiviert und als ausgeschlossen gekennzeichnet, und der Ausschluss ist protokolliert.
11. **Given** ein eigenes aktives Mandat, **When** die Vertrauensperson einen Ausschluss erfassen will, **Then** fragt das System nach und nennt Mandatsnummer, Versicherungsnehmer und die Folgen (sofortige, endgültige Archivierung, keine Rücknahme, Korrektur nur durch Neuanlage); bricht sie ab, bleibt das Mandat unverändert.

---

### User Story 6 - Eigenen Zugang verwalten (Priority: P6)

Eine Vertrauensperson ändert ihr Passwort, verwaltet ihre Passkeys und Ersatzcodes und sieht und beendet ihre Sitzungen.

**Why this priority**: Nötig, um bei Verdacht oder Geräteverlust selbst reagieren zu können; die Mandatsfunktionen sind davon unabhängig.

**Independent Test**: Mit einem eingerichteten Konto Passwort und Passkeys ändern, eine zweite Sitzung eröffnen und beenden und prüfen, dass ohne erneute Anmeldung nichts änderbar ist.

**Acceptance Scenarios**:

1. **Given** eine angemeldete Vertrauensperson, die sich soeben mit beiden Faktoren erneut ausgewiesen hat, **When** sie mit aktuellem und neuem Passwort ihr Passwort ändert, **Then** gilt nur noch das neue, die Änderung ist protokolliert, und sie kann alle anderen Sitzungen beenden.
2. **Given** eine angemeldete Vertrauensperson ohne erneute Anmeldung in den letzten 5 Minuten, **When** sie Passwort, Passkeys oder Ersatzcodes ändern will, **Then** wird nichts geändert und eine erneute Anmeldung mit beiden Faktoren verlangt.
3. **Given** eine erneute Anmeldung, **When** die Vertrauensperson einen Passkey hinzufügt oder entfernt, **Then** gilt die Änderung sofort und ist protokolliert; der letzte Passkey lässt sich nicht entfernen.
4. **Given** eine erneute Anmeldung, **When** die Vertrauensperson neue Ersatzcodes erzeugt, **Then** werden sie einmalig angezeigt und alle früheren sind ungültig.
5. **Given** zwei Sitzungen einer Vertrauensperson, **When** sie die Sitzungsübersicht öffnet und nach erneuter Bestätigung mit mindestens einem Faktor die andere beendet, **Then** führt deren nächste Anfrage zur Anmeldung.

---

### User Story 7 - Mandat löschen: Fehlanlage oder Widerspruch (Priority: P7)

Eine Vertrauensperson löscht ein Mandat, das sie versehentlich angelegt hat, oder erfasst den Widerspruch gegen den Vertrag, worauf das Mandat gelöscht wird.

**Why this priority**: Ohne diese Möglichkeit würden Fehlanlagen und nicht zustande gekommene Verträge wie echte Mandate weitergeführt und aufbewahrt; sie wird selten benötigt.

**Independent Test**: Je ein Mandat anlegen und als Fehlanlage bzw. durch Widerspruch löschen und prüfen, dass es nirgends mehr angezeigt oder geöffnet werden kann, die Nummer nicht neu vergeben wird und das Protokoll den Vorgang enthält.

**Acceptance Scenarios**:

1. **Given** ein eigenes aktives, nicht gekündigtes Mandat, das höchstens 20 Tage alt ist, **When** die Vertrauensperson es als Fehlanlage löscht und bestätigt, **Then** erscheint es in keiner Liste mehr, sein Link wirkt wie ein nicht vorhandener, die Löschung ist mit Benutzer und Zeitpunkt protokolliert, und die Werte des Mandats sind auch im Änderungsprotokoll nicht mehr lesbar.
2. **Given** ein Mandat, das älter als 20 Tage, gekündigt oder archiviert ist, **When** eine Löschung als Fehlanlage übermittelt wird, **Then** wird sie abgewiesen, nichts geändert und der Versuch protokolliert.
3. **Given** ein fremdes Mandat, **When** eine Löschung übermittelt wird, **Then** ist die Antwort dieselbe wie bei einem nicht vorhandenen Mandat.
4. **Given** ein gelöschtes Mandat, **When** der ursprüngliche Anlagevorgang erneut abgesendet wird, **Then** entsteht kein neues Mandat.
5. **Given** ein eigenes aktives, nicht gekündigtes Mandat mit Aushändigung der Unterlagen am 01.03., **When** die Vertrauensperson einen Widerspruch mit Eingang am 15.03. erfasst und bestätigt, **Then** wird das Mandat gelöscht, der Widerspruch ist mit Benutzer, Zeitpunkt, Aushändigung und Eingang protokolliert, und die Werte des Mandats sind auch im Änderungsprotokoll nicht mehr lesbar.
6. **Given** ein Mandat mit Aushändigung am 01.03., **When** ein Widerspruch mit Eingang am 16.03. oder zu einem Mandat ohne erfasste Aushändigung übermittelt wird, **Then** wird er abgewiesen, und das Mandat bleibt bestehen.
7. **Given** ein Mandat mit gespeicherter Aushändigung oder ein vor mehr als 20 Tagen angelegtes Mandat, **When** das Datum der Aushändigung gesetzt oder geändert werden soll, **Then** wird die Änderung abgewiesen. *(ersetzt durch 033 FR-006 und [039 FR-001](../039-aushaendigung-berichtigen/spec.md))*
8. **Given** ein löschbares Mandat, **When** die Vertrauensperson die Löschung als Fehlanlage oder einen Widerspruch auslöst, **Then** fragt das System nach und nennt Mandatsnummer, Versicherungsnehmer und die Folgen (unwiderrufliches Entfernen auch der Protokollwerte, keine Wiederherstellung, Nummer nicht neu vergeben); bricht sie ab, bleibt das Mandat unverändert.

---

### Edge Cases

- Zwei Vertrauenspersonen speichern gleichzeitig ein neues Mandat: beide Mandate erhalten verschiedene Mandatsnummern.
- Alle fünfstelligen Mandatsnummern sind vergeben: die Anlage wird mit verständlichem Hinweis abgewiesen, nichts wird gespeichert.
- Dasselbe Anlageformular wird mehrfach abgeschickt (Doppelklick, erneutes Laden): es entsteht genau ein Mandat.
- Ein Mandat wird gekündigt oder archiviert, während es in einem anderen Fenster bearbeitet wird: die spätere Speicherung wird abgewiesen.
- Eine rechtzeitig eingegangene Kündigung wird erst im Folgejahr erfasst und das Vertragsende liegt bereits in der Vergangenheit: nach ausdrücklicher Bestätigung wird das Mandat sofort archiviert; eine Rücknahme ist dann nicht mehr möglich.
- Das System ist zum Jahreswechsel nicht in Betrieb: fällige Mandate gelten dennoch ab dem 1.1. als archiviert; Statuswechsel und Protokoll werden nachgeholt.
- Ein Mandat wird gelöscht, während es in einem anderen Fenster bearbeitet wird: die spätere Speicherung wird wie bei einem nicht vorhandenen Mandat abgewiesen.
- Die Sitzung läuft während der Erfassung ab: nichts wird gespeichert, die Vertrauensperson muss sich neu anmelden, und es verbleiben keine Mandatsdaten sichtbar.
- Ein Speichervorgang enthält keine tatsächliche Änderung: es entsteht kein Änderungseintrag.
- Das Änderungsprotokoll kann nicht geschrieben werden: der zugehörige Vorgang (Anlage, Änderung, Kündigung, Ausschluss, Rücknahme, Archivierung, Löschung oder Widerspruch) wird nicht durchgeführt.
- Eingaben enthalten Schadcode, Steuerzeichen oder überlange Werte: sie werden abgewiesen bzw. niemals als ausführbarer Inhalt dargestellt.
- Versicherungssumme ist 0: zulässig. Negative Beträge, mehr als zwei Nachkommastellen oder Nicht-Zahlen: abgewiesen.
- Ungültige IBAN (Format oder Prüfziffer): abgewiesen.
- Einzugsermächtigung „Ja“ ohne vollständige Bankverbindung oder „Nein“ mit Bankverbindung: abgewiesen.
- Ein Ausschluss wird bestätigt: das Mandat ist sofort archiviert; ein versehentlicher Ausschluss lässt sich in diesem Feature nicht zurücknehmen.
- Ein Widerspruch geht mehr als 14 Tage nach der Aushändigung ein, oder die Aushändigung ist nicht erfasst: er wird abgewiesen; das Mandat bleibt bestehen und kann nur gekündigt werden.
- „Gültig ab“ liegt in der Vergangenheit oder Zukunft: zulässig, sofern es ein gültiges Datum ist. „Mitglied seit“ in der Zukunft: abgewiesen.
- Ein Benutzer ohne Rolle Vertrauensperson (z. B. Administrator) ruft Mandatsfunktionen auf: Zugriff verweigert und protokolliert.
- Ein bereits verwendeter Ersatzcode oder eine wiederholt übermittelte Passkey-Antwort wird abgewiesen.
- Eine Vertrauensperson überschreitet eine Mengenbegrenzung (FR-056): die Anfrage wird abgewiesen, nichts geändert und das Ereignis protokolliert.
- Gelöschte Cookies, privates Fenster oder neues Gerät: der Browser gilt als unbekannt. Während eines laufenden Angriffs kann die Anmeldung von dort verzögert oder verhindert werden.
- Der Browser unterstützt keine Passkeys: die Vertrauensperson erhält einen verständlichen Hinweis; ein Ersatzcode bleibt nutzbar.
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
- **FR-005**: Bei der Erstanmeldung MUSS die Vertrauensperson vor jedem weiteren Zugriff nacheinander das Startpasswort durch ein eigenes Passwort ersetzen und einen Passkey registrieren. Das Startpasswort MUSS mit dem Wechsel ungültig werden. Es ist höchstens 7 Tage gültig; innerhalb derselben Frist MUSS die Erstanmeldung abgeschlossen sein, andernfalls ist ein Zurücksetzen erforderlich.
- **FR-006**: Eigene Passwörter MÜSSEN mindestens 15 Zeichen lang sein, sich vom Startpasswort unterscheiden und DÜRFEN nicht in Listen bekannt kompromittierter Passwörter vorkommen; lange Passwörter (mindestens 64 Zeichen) MÜSSEN möglich sein. Ist die Prüfung auf Kompromittierung nicht möglich, MUSS die Passwortvergabe abgewiesen werden. Passwörter MÜSSEN genau so geprüft werden, wie sie eingegeben wurden.
- **FR-007**: Nach Registrierung des ersten Passkeys MUSS das System 10 Ersatzcodes erzeugen und genau einmal anzeigen. Die Erstanmeldung gilt erst als abgeschlossen, wenn die Vertrauensperson bestätigt hat, dass sie die Codes gesichert hat. Passwörter und Ersatzcodes DÜRFEN nicht im Klartext oder wiederherstellbar gespeichert werden.
- **FR-008**: Anmeldung und Erstanmeldung MÜSSEN Passwortmanager unterstützen: Eingabefelder für Benutzerkennung, Passwort, neues Passwort und Ersatzcode sind für automatisches Ausfüllen erkennbar; Einfügen aus der Zwischenablage ist erlaubt; Passwörter dürfen alle druckbaren Zeichen einschließlich Leerzeichen und Umlauten enthalten und werden nicht gekürzt. Es DARF weder Zusammensetzungsregeln (z. B. Pflicht zu Sonderzeichen) noch erzwungene regelmäßige Passwortwechsel geben.
- **FR-038**: Wird ein Konto gesperrt oder zurückgesetzt, MÜSSEN alle seine Sitzungen spätestens mit der nächsten Anfrage enden.
- **FR-039**: Eine Vertrauensperson DARF mehrere Sitzungen gleichzeitig haben.
- **FR-049**: Vertrauenspersonen MÜSSEN ihr Passwort unter Angabe des aktuellen und eines neuen Passworts ändern können; es gelten die Regeln aus FR-006.
- **FR-050**: Vertrauenspersonen MÜSSEN Passkeys hinzufügen, benennen und entfernen sowie neue Ersatzcodes erzeugen können. Mindestens ein Passkey MUSS bestehen bleiben; neue Ersatzcodes machen alle früheren ungültig.
- **FR-051**: Änderungen nach FR-049 und FR-050 MÜSSEN eine erneute Anmeldung mit beiden Faktoren voraussetzen, die höchstens 5 Minuten zurückliegt.
- **FR-052**: Vertrauenspersonen MÜSSEN ihre aktiven Sitzungen sehen und nach erneuter Bestätigung mit mindestens einem Faktor einzelne oder alle anderen beenden können. Nach Änderung von Passwort oder Passkeys MUSS das Beenden der anderen Sitzungen angeboten werden.
- **FR-053**: Nach der Anmeldung MUSS die Vertrauensperson den Zeitpunkt der vorherigen Anmeldung und die Zahl der seither fehlgeschlagenen Versuche sehen.
- **FR-054**: Passwörter, die die Benutzerkennung oder ein Wort aus einer dokumentierten Liste kontextbezogener Begriffe (z. B. Produkt- und Organisationsname) enthalten, MÜSSEN abgewiesen werden.
- **FR-055**: Der Betreiber MUSS ohne Zugriff auf Mandatsinhalte die Sitzungen eines einzelnen oder aller Konten beenden können (dokumentiertes, protokolliertes Wartungsverfahren, keine Oberfläche).
- **FR-062**: Nach vollständiger Anmeldung MUSS der Browser für das Konto als bekanntes Gerät gelten: für 180 Tage ab der letzten erfolgreichen Anmeldung, höchstens 10 je Konto (das älteste entfällt). Die Kennung MUSS zufällig sein (FR-057), DARF keine personenbezogenen Daten enthalten und gewährt keinerlei Zugriff. Sie MUSS ungültig werden, wenn die zugehörige Sitzung durch die Vertrauensperson oder den Betreiber beendet wird, beim Passwortwechsel für alle anderen Geräte und beim Sperren oder Zurücksetzen des Kontos für alle Geräte. Abmelden allein lässt sie bestehen.

#### Organisation und Instanz

- **FR-009**: Eine Instanz der Anwendung MUSS genau einer Organisation dienen; alle Vertrauenspersonen und Mandate der Instanz gehören zu ihr. Jede Instanz MUSS eine eigene Datenhaltung haben; zwischen Instanzen DÜRFEN keine Daten, Zugangsdaten oder Schlüssel geteilt werden.

#### Zuständigkeit und Zugriffsschutz

- **FR-010**: Zugriff MUSS standardmäßig verweigert sein; jede Mandatsfunktion (Auflisten, Anlegen, Öffnen, Bearbeiten, Kündigen, Kündigung zurücknehmen, Ausschluss erfassen, Fehlanlage löschen, Widerspruch erfassen) MUSS unabhängig von der Oberfläche prüfen, dass der Benutzer angemeldet ist, die Rolle Vertrauensperson hat und für das betroffene Mandat zuständig ist.
- **FR-011**: Jedes Mandat MUSS zu jedem Zeitpunkt genau einer Vertrauensperson zugeordnet sein.
- **FR-012**: Bei der Anlage MUSS das System die anlegende Vertrauensperson automatisch als zuständig setzen. Die Zuständigkeit DARF durch Benutzereingaben weder gesetzt noch geändert werden können. *(geändert durch [049](../049-mandate-uebergeben/spec.md): Sie wechselt, wenn eine andere Vertrauensperson eine Übergabe annimmt.)*
- **FR-013**: Zugriffe auf fremde Mandate MÜSSEN für den Anfragenden nicht von Zugriffen auf nicht existierende Mandate unterscheidbar sein: gleicher Status und gleicher Inhalt (abgesehen von einer je Anfrage vergebenen Vorgangskennung) und gleicher Verarbeitungsweg.
- **FR-014**: In Links verwendete Mandatskennungen MÜSSEN nicht erratbar sein (zufällig, mindestens 128 Bit) und DÜRFEN keine Mandatsnummer, personenbezogenen oder Bankdaten enthalten. Der Zugriffsschutz DARF sich nicht auf diese Nichterratbarkeit verlassen.
- **FR-015**: Administratoren DÜRFEN über die Oberfläche keine Mandatsinhalte sehen oder ändern, auch nicht indirekt über Protokolle, Fehlermeldungen oder Übersichten. Seit 046 gilt das für die Rolle „Administrator“ allein: Gibt ihnen ein anderer Administrator eine Rolle der Geschäftsstelle, sehen sie Meldungen und Versicherungsscheine (046 FR-004). Seit 048 lesen Administratoren Titel, Häufigkeit und Beträge freier Positionen, immer ohne Mandat, Versicherungsnehmer und Vertrauensperson (048 FR-013, FR-016).

#### Mandate anlegen, auflisten, bearbeiten

- **FR-016**: Vertrauenspersonen MÜSSEN neue Mandate mit folgenden **Pflichtfeldern** anlegen können:
  - Versicherungsnehmer (Name bzw. Firmenbezeichnung) *(geändert durch [028 FR-022](../028-mandatsliste-filtern/spec.md#fr-022): Firma, Vorname und Nachname einzeln; Firma oder Nachname ist Pflicht)*
  - Adresse (Straße, Hausnummer, Postleitzahl, Ort)
  - Einzugsermächtigung (Ja/Nein, Voreinstellung „Ja“)
  - Gültig ab (Datum)
  - Versicherungssummen, je ein Euro-Betrag ≥ 0 mit höchstens zwei Nachkommastellen: Erntewert; Totes Inventar; Totes Inventar Gewerbebetrieb; Totes Inventar Einzelstücke; Lebendes Inventar; Häusliches Inventar; Vorsorgeversicherung; Feuerwehrkosten; Aufräumungs- und Rettungskosten *(geändert durch 017 FR-005: eingegeben werden nur Vorsorgeversicherung, Feuerwehrkosten sowie Aufräumungs- und Rettungskosten; die Summen 1 bis 4 ergeben sich aus den Positionen und sind bei der Anlage 0,00 €; geändert durch [033 FR-001 bis FR-003](../033-mandatsanlage-aushaendigung/spec.md): bei der Anlage gibt es keine Summen, danach stehen alle auf 0,00 €, 5 bis 7 werden in der Version in Bearbeitung erfasst)*
- **FR-070**: Bei Einzugsermächtigung „Ja“ MUSS die Bankverbindung (Kontoinhaber und IBAN) angegeben sein. Bei „Nein“ DARF keine Bankverbindung erfasst oder im Mandat gespeichert werden; eine Änderung auf „Nein“ MUSS sie aus dem Mandat entfernen. Frühere Werte bleiben im Änderungsprotokoll.
- **FR-017**: Das System MUSS folgende **optionale Felder** unterstützen: Kontaktdaten des Versicherungsnehmers (Telefon, Mobiltelefon, E-Mail), Mitglied seit (Datum), Unterlagen ausgehändigt am (Datum der Aushändigung von Versicherungsschein und Satzung, FR-071) *(geändert durch [033 FR-005, FR-006](../033-mandatsanlage-aushaendigung/spec.md): nicht mehr im Mandatsformular, sondern Pflicht beim Abschluss von Version 1; danach nur nach [039 FR-001](../039-aushaendigung-berichtigen/spec.md) berichtigt)*, Bemerkung (öffentlich), Bemerkung (intern), Optierend (Ja/Nein; „Ja“ bedeutet, die Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar). „Optierend“ ohne Angabe MUSS von „Nein“ unterscheidbar bleiben.
- **FR-071**: Das Datum „Unterlagen ausgehändigt am“ DARF nicht in der Zukunft und höchstens 20 Tage vor der Anlage liegen. Es DARF nur bis 20 × 24 Stunden nach der Anlage erfasst werden; einmal gespeichert, DARF es weder geändert noch entfernt werden. *(ersetzt durch [033 FR-006 bis FR-008, FR-013](../033-mandatsanlage-aushaendigung/spec.md): erfasst nur beim Abschluss von Version 1, höchstens so viele Tage davor wie eingestellt, Voreinstellung 20; keine Frist ab der Anlage; bei Mandaten aus dem Altsystem entfällt das Datum; ein gespeichertes Datum lässt sich nach [039 FR-001 bis FR-010](../039-aushaendigung-berichtigen/spec.md) mit Begründung berichtigen, aber nicht entfernen)*
- **FR-018**: Das System MUSS „Gesamte Versicherungssumme neu“ automatisch als Summe aller neun Versicherungsbeträge aus FR-016 berechnen und bei jeder Speicherung aktuell halten.
- **FR-019**: „Gesamte Versicherungssumme alt“ MUSS bei einem neuen Mandat 0 sein. Verändert eine Speicherung die Gesamtsumme, MUSS „alt“ den bisherigen Wert von „neu“ erhalten; andernfalls bleibt „alt“ unverändert. Beide Gesamtsummen DÜRFEN durch Benutzereingaben weder gesetzt noch geändert werden können.
- **FR-020**: Das System MUSS bei der Anlage automatisch eine fünfstellige Mandatsnummer vergeben, die über alle Mandate aller Vertrauenspersonen eindeutig ist, einschließlich archivierter Mandate und bei gleichzeitigen Speichervorgängen. Die Mandatsnummer DARF weder durch Benutzereingaben gesetzt noch nachträglich geändert werden und DARF nie erneut vergeben werden.
- **FR-021**: Mehrfaches Absenden desselben Anlagevorgangs DARF höchstens ein Mandat erzeugen.
- **FR-022**: Das System MUSS jede Eingabe unabhängig von der Oberfläche auf Pflichtangabe, Typ, Länge, Format und zulässige Werte prüfen, ungültige Eingaben vollständig abweisen (keine Teilspeicherung, keine stillschweigende Korrektur) und die betroffenen Felder verständlich benennen. Das Entfernen führender und nachfolgender Leerzeichen gilt nicht als Korrektur.
- **FR-023**: Vertrauenspersonen MÜSSEN eine Liste ausschließlich ihrer eigenen Mandate sehen, mit mindestens Mandatsnummer, Versicherungsnehmer, Ort, Gültig ab, Status und gegebenenfalls Vertragsende. Die Liste zeigt standardmäßig aktive Mandate; archivierte MÜSSEN wählbar sein. Die Liste DARF keine Bankverbindung enthalten. *(ergänzt durch [028](../028-mandatsliste-filtern/spec.md): Filter über einen Begriff, Status „Laufende“, „Nur gekündigte“, „Archivierte“ oder „Alle“, Sortierung nach jeder Spalte; zusätzlich Postleitzahl, Gesamtsumme und letzte Änderung; durch [040](../040-erinnerung-ueberpruefung/spec.md): darüber die Zahl der Mandate, deren Summen zu überprüfen sind)*
- **FR-024**: Vertrauenspersonen MÜSSEN eigene Mandate öffnen und alle erfassten Felder einsehen können.
- **FR-025**: Vertrauenspersonen MÜSSEN alle selbst erfassten Felder eigener aktiver Mandate ändern können; es gelten dieselben Regeln wie bei der Anlage. Vom System geführte Werte (zuständige Vertrauensperson, Mandatsnummer, Gesamtversicherungssummen, Status) sind nicht frei änderbar. Seit 020: Felder des Versicherungsscheins (Positionen, Gruppen, Räume, Gebäude, Name, öffentliche Bemerkung, Einzelwerte 5 bis 7, optierend, gewerblich) nur in einer offenen Version; „gültig ab“ nur bis zum Abschluss von Version 1 (020 FR-003, FR-004).
- **FR-026**: Das System MUSS verhindern, dass eine Speicherung auf veraltetem Stand eine zwischenzeitliche Änderung, Kündigung, Rücknahme oder Archivierung überschreibt.

#### Kündigung und Archivierung

- **FR-027**: Vertrauenspersonen MÜSSEN für eigene aktive, nicht gekündigte Mandate eine Kündigung mit ihrem Eingangsdatum und ihrer Art (regulär oder außerordentlich wegen Todesfalls) erfassen können. Vor der ausdrücklichen Bestätigung MUSS das System das Vertragsende anzeigen. Maßgeblich ist der früheste Eingang bei der Vertrauensperson oder bei der Geschäftsstelle. Das Eingangsdatum DARF weder in der Zukunft noch vor dem 1.1. des Vorjahres liegen. *(geändert durch [042 FR-011 und FR-012](../042-versicherungsnehmer-wechsel/spec.md): Die Art „wegen Todesfalls“ entfällt; nach einer Hofübergabe kann der Erwerber außerordentlich kündigen.)* *(ergänzt durch [045 FR-001](../045-mandat-auf-null-setzen/spec.md): Ein gekündigtes Mandat lässt sich vorzeitig auf 0,00 € setzen.)*
- **FR-063**: Das System MUSS das Vertragsende einer Kündigung bestimmen: bei Eingang bis einschließlich 30.09. der 31.12. desselben Jahres; bei Eingang ab dem 1.10. der 31.12. des Folgejahres, bei einer außerordentlichen Kündigung wegen Todesfalls der 31.12. desselben Jahres. Eine außerordentliche Kündigung DARF nur bei Eingang ab dem 1.10. erfasst werden. Daten gelten nach Europe/Berlin. Das Vertragsende einer Kündigung DARF nicht von Hand gesetzt werden. *(geändert durch [042 FR-011 und FR-012](../042-versicherungsnehmer-wechsel/spec.md): Außerordentlich ist nur noch die Kündigung des Erwerbers; der Vertrag endet mit dem Eingang oder am 31.12. desselben Jahres.)*
- **FR-069**: Vertrauenspersonen MÜSSEN für eigene aktive Mandate, auch nach einer Kündigung, einen Ausschluss wegen Nichtzahlung erfassen können. Vertragsende ist der im Bescheid genannte Tag, an dem der Ausschluss wirksam wird; er DARF weder in der Zukunft noch vor dem 1.1. des Vorjahres liegen. Vor dem Ausschluss MUSS das System nach FR-072 nachfragen. Mit der Bestätigung MUSS das Mandat archiviert sein; eine vorherige Kündigung wird ersetzt. Ein Ausschluss DARF nicht zurückgenommen werden können. *(geändert durch [042 FR-016](../042-versicherungsnehmer-wechsel/spec.md): nicht, solange eine Kündigung des Erwerbers gilt.)*
- **FR-064**: Ein gekündigtes Mandat MUSS bis zur Archivierung änderbar bleiben, und die Vertrauensperson MUSS die Kündigung bis dahin nach Bestätigung zurücknehmen können. (Geändert durch 030 FR-001 bis FR-008: nur mit dem Eingangsdatum der schriftlichen Rücknahme; die zurückgenommene Kündigung bleibt am Mandat sichtbar.) *(ergänzt durch [045 FR-013](../045-mandat-auf-null-setzen/spec.md): War das Mandat auf 0,00 € gesetzt, gilt nach der Rücknahme wieder die Version davor mit allen Positionen.)*
- **FR-065**: Das System MUSS ein gekündigtes Mandat ab dem 1.1. nach dem Vertragsende ohne Zutun eines Benutzers als archiviert behandeln, auch wenn der Statuswechsel erst später gespeichert wird; liegt dieser Zeitpunkt bei der Erfassung schon zurück, sofort. Ausgeschlossene Mandate archiviert es mit der Erfassung des Ausschlusses (FR-069). Einen anderen Weg zur Archivierung DARF es nicht geben. Würde die Erfassung das Mandat sofort archivieren, MUSS das System davor warnen; ohne diese Warnung DARF es nicht archivieren, auch wenn der Jahreswechsel zwischen Anzeige und Bestätigung liegt (#139).
- **FR-028**: Archivierte Mandate DÜRFEN auf keinem Weg geändert werden, ausgenommen der Widerruf der Einzugsermächtigung nach 027 FR-024 sowie das Nachreichen eines fehlenden Schreibens und dessen Entfernen binnen 24 Stunden nach 030 FR-014 und die Berichtigung des Datums der Aushändigung nach [039 FR-009](../039-aushaendigung-berichtigen/spec.md) und das Ablegen unterschriebener Dokumente samt Entfernen binnen 24 Stunden nach [044 FR-021](../044-unterschriebene-dokumente/spec.md#fr-021), und MÜSSEN für die zuständige Vertrauensperson vollständig einsehbar bleiben, solange nicht nach den Regeln zur Aufbewahrung und Löschung (eigenes Feature) die Verarbeitung eingeschränkt oder gelöscht wird. Siehe 004 FR-019.
- **FR-029**: Angaben, die einer gesetzlichen Aufbewahrungspflicht unterliegen, DÜRFEN vor Ablauf der Frist nicht gelöscht werden. Dieses Feature DARF Mandate ausschließlich als Fehlanlage (FR-066) oder aufgrund eines Widerspruchs (FR-068) löschen; Löschung nach Fristablauf und Einschränkung der Verarbeitung regelt ein eigenes Feature (004 FR-019).
- **FR-066**: Die zuständige Vertrauensperson, die das Mandat angelegt hat, MUSS ein eigenes aktives, nicht gekündigtes Mandat bis 20 × 24 Stunden nach der Anlage nach ausdrücklicher Bestätigung als Fehlanlage löschen können. Später oder auf anderem Weg als nach dieser Anforderung und FR-068 DARF keine Löschung möglich sein.
- **FR-068**: Die zuständige Vertrauensperson, die das Mandat angelegt hat, MUSS für ein eigenes aktives, nicht gekündigtes Mandat mit erfasster Aushändigung (FR-071) mit einer eigenen Funktion einen Widerspruch mit Eingangsdatum erfassen können. Maßgeblich ist der früheste Eingang bei der Vertrauensperson oder bei der Geschäftsstelle. Das Eingangsdatum MUSS zwischen dem Tag der Aushändigung und dem 14. Tag danach liegen und DARF nicht in der Zukunft liegen. Erfasst werden kann der Widerspruch bis zum Ablauf des 20. Tages nach der Aushändigung (Europe/Berlin). Nach ausdrücklicher Bestätigung MUSS das Mandat nach FR-067 gelöscht und der Widerspruch mit Aushändigung und Eingangsdatum im Änderungsprotokoll festgehalten werden. Nach einer Berichtigung ([039 FR-008](../039-aushaendigung-berichtigen/spec.md)) zählt das berichtigte Datum. *(ergänzt durch [042 FR-009](../042-versicherungsnehmer-wechsel/spec.md): nicht mehr nach dem Abschluss eines Wechsels des Versicherungsnehmers.)*
- **FR-072**: Vor jedem Ausschluss, jeder Löschung als Fehlanlage und jedem Widerspruch MUSS das System ausdrücklich nachfragen. Die Nachfrage MUSS Mandatsnummer und Versicherungsnehmer nennen und die Folgen beschreiben: beim Ausschluss die sofortige, endgültige Archivierung ohne Möglichkeit zu Änderung oder Rücknahme, Korrektur nur durch Neuanlage mit neuer Mandatsnummer; bei Löschung und Widerspruch das unwiderrufliche Entfernen des Mandats einschließlich der Werte im Änderungsprotokoll, ohne Wiederherstellung und ohne erneute Vergabe der Mandatsnummer. Die Bestätigung MUSS eine eigene, bewusste Handlung sein: weder voreingestellt noch über die Standardschaltfläche oder die Eingabetaste auslösbar. Bei Abbruch DARF nichts geändert werden. Die Schnittstelle MUSS die Bestätigung in der Anfrage ausdrücklich verlangen.
- **FR-067**: Die Löschung als Fehlanlage oder aufgrund eines Widerspruchs MUSS die Mandatsdaten unwiderruflich aus dem Mandatsbestand entfernen; das Mandat DARF danach weder angezeigt noch geöffnet oder geändert werden und verhält sich wie ein nicht vorhandenes (FR-013). Seine Nummer DARF nicht neu vergeben werden, und der ursprüngliche Anlagevorgang DARF kein neues Mandat erzeugen. Zugleich MÜSSEN die Werte aller Einträge dieses Mandats im Änderungsprotokoll unlesbar werden; erhalten bleiben Vorgangsart, Benutzer, Zeitpunkt, Namen der betroffenen Felder und beim Widerspruch Aushändigung und Eingangsdatum.

#### Schutz sensibler Daten

- **FR-030**: Alle Daten MÜSSEN bei der Übertragung verschlüsselt sein. Mandatsdaten, Änderungsprotokollwerte und Geheimnisse der Anmeldung MÜSSEN zusätzlich schon durch die Anwendung verschlüsselt gespeichert werden; alle übrigen Daten MÜSSEN mindestens auf Speicherebene verschlüsselt sein. Ohne Speicherverschlüsselung DÜRFEN nur erfundene Testdaten verwendet werden.
- **FR-031**: Mandatsdaten DÜRFEN nicht in technischen Protokollen, im Protokoll der Sicherheitsereignisse, in Fehlermeldungen oder Links erscheinen; Fehlermeldungen DÜRFEN keine internen Details preisgeben.
- **FR-032**: Mandatsinhalte DÜRFEN nach Abmeldung oder Sitzungsende nicht aus lokal zwischengespeicherten Seiten auf dem Gerät abrufbar sein. Eingabefelder für Mandatsdaten DÜRFEN keine Speicherung zur späteren Vervollständigung anfordern.
- **FR-040**: Die anwendungsseitige Verschlüsselung MUSS je Organisation (Instanz) einen eigenen Schlüssel verwenden, gemeinsam für die Daten aller ihrer Vertrauenspersonen; Schlüssel je Vertrauensperson DARF es nicht geben. Der Schlüssel MUSS getrennt von den Daten verwahrt, gesichert und wechselbar sein. Nach einem Wechsel wird nur noch mit dem neuen Schlüssel verschlüsselt; frühere Schlüssel derselben Organisation bleiben ausschließlich zum Lesen älterer Daten erhalten. Ohne verfügbaren Schlüssel DARF die Anwendung nicht starten.
- **FR-046**: Für einen kompromittierten Schlüssel MUSS ein dokumentiertes Wartungsverfahren des Betreibers mit erhöhten Rechten bestehen, das betroffene Daten einschließlich des Änderungsprotokolls neu verschlüsselt und seine Durchführung protokolliert; Inhalte DÜRFEN dabei nicht verändert werden.
- **FR-041**: Daten MÜSSEN mindestens täglich verschlüsselt gesichert werden (höchstens 24 Stunden Datenverlust). Die Wiederherstellung MUSS mindestens halbjährlich erprobt und dokumentiert werden, einschließlich der Wiederherstellung des Schlüssels aus seiner getrennt verwahrten Kopie.
- **FR-042**: Zustandsändernde Anfragen MÜSSEN gegen Anfragefälschung durch fremde Seiten geschützt sein.
- **FR-043**: Die Anwendung DARF nicht in fremde Seiten eingebettet werden können und DARF keine Inhalte fremder Herkunft ausführen oder nachladen.
- **FR-044**: Anfragegröße, Ergebnismengen und gleichzeitige rechenintensive Anmeldeprüfungen MÜSSEN begrenzt sein.
- **FR-047**: Der Betrieb MUSS Anmeldeversuche je Quelladresse durch die Plattform begrenzen. Ohne diese Begrenzung DARF die Anwendung nicht produktiv betrieben werden.
- **FR-048**: Maßstab für die Sicherheitsmaßnahmen ist OWASP ASVS 5.0, Stufe 2 (alle zutreffenden Anforderungen der Stufen 1 und 2). Jede Abweichung MUSS begründet, mit Ausgleichsmaßnahmen dokumentiert und vom Geschäftsführer akzeptiert werden.
- **FR-056**: Je Vertrauensperson MÜSSEN begrenzt sein: manuelle Anlagen auf 10 je Tag, Änderungen, Kündigungen, Ausschlüsse, Rücknahmen, Löschungen von Fehlanlagen und Widersprüche zusammen auf 20 je Tag, Abrufe von Mandaten (Liste und Öffnen) auf 300 je 10 Minuten *(geändert durch [028 FR-018](../028-mandatsliste-filtern/spec.md#fr-018): je 300 für Liste und Öffnen)*. Ein Tag ist der Kalendertag (Europe/Berlin). Bei Anlagen, Änderungen, Kündigungen, Ausschlüssen, Rücknahmen, Löschungen und Widersprüchen zählen nur wirksam gespeicherte Vorgänge; eine Löschung gibt die verbrauchte Anlage nicht zurück; die automatische Archivierung zählt nicht.
- **FR-057**: Alle Werte, die nicht erratbar sein müssen (Sitzungs- und Schutzkennungen, Mandatskennungen in Links, Startpasswörter, Ersatzcodes), MÜSSEN kryptografisch zufällig mit mindestens 128 Bit erzeugt werden.
- **FR-058**: Im Produktivbetrieb MÜSSEN sich Systemkomponenten untereinander mit Zertifikaten oder kurzlebigen Zugangsmitteln ausweisen, nicht mit unveränderlichen Passwörtern. Geheimnisse MÜSSEN aus einem Geheimnisverwaltungsdienst stammen.
- **FR-059**: Die produktive Auslieferung DARF keine Test- oder Entwicklungsfunktionen enthalten.
- **FR-060**: Vor dem Produktivbetrieb MÜSSEN dokumentiert sein: Datenklassen mit Schutz- und Aufbewahrungsregeln, Schlüsselverwaltung und Kryptoinventar, Protokollinventar, Berechtigungsregeln, Kommunikationsbeziehungen, ressourcenintensive Funktionen, Fristen zur Behebung von Schwachstellen und eine Stückliste der Fremdkomponenten.

#### Protokollierung

- **FR-033**: Das System MUSS jede Anlage, Änderung, Kündigung, jeden Ausschluss, jede Rücknahme, Archivierung, Löschung einer Fehlanlage und jeden Widerspruch mit Benutzer (bei der automatischen Archivierung: „System“), Zeitpunkt, betroffenem Mandat, Art des Vorgangs und den vollständigen geänderten Werten (alt und neu, einschließlich vom System geführter Werte) protokollieren.
- **FR-034**: Fachliche Änderung und Protokolleintrag MÜSSEN untrennbar sein: ohne Protokolleintrag keine Änderung.
- **FR-035**: Änderungsprotokoll, Sicherheitsereignisse und Lesezugriffe DÜRFEN über die Anwendung weder geändert noch gelöscht werden können; ausgenommen ist allein das Unlesbarmachen von Werten nach FR-067. Einträge des Änderungsprotokolls MÜSSEN erhalten bleiben, solange das zugehörige Mandat aufbewahrt wird. Ausnahmen regelt 004 FR-019.
- **FR-036**: Das Änderungsprotokoll ist ein geschützter Fachdatenbestand, getrennt von technischen Protokollen. Es MUSS mindestens so stark geschützt sein wie die Mandate selbst: verschlüsselt bei Übertragung und Speicherung, ohne Zugriff für Unbefugte und ohne Einsicht für Administratoren über die Oberfläche.
- **FR-037**: Das System MUSS sicherheitsrelevante Ereignisse (erfolgreiche und fehlgeschlagene Anmeldungen mit verwendetem Faktor, Wartezeiten, Abschluss der Erstanmeldung, Verwendung von Ersatzcodes, Änderungen an Passwort, Passkeys und Ersatzcodes, Beenden von Sitzungen, Abmeldungen, verweigerte Zugriffe, abgewiesene Eingaben, überschrittene Mengenbegrenzungen) mit Zeitpunkt in UTC und, soweit bekannt, Benutzer protokollieren, ohne Passwörter, Codes oder abgewiesene Feldinhalte zu speichern. Kann eine erfolgreiche Anmeldung nicht protokolliert werden, MUSS sie verweigert werden; ebenso MÜSSEN Änderungen an Passwort, Passkeys und Ersatzcodes unterbleiben, wenn ihr Ereignis nicht gespeichert werden kann. Abmelden und das Beenden von Sitzungen gelingen auch dann, weil sie nur Zugang entziehen. Abweisungen bleiben bestehen, und der Ausfall MUSS im technischen Protokoll erscheinen.
- **FR-045**: Das System MUSS jeden Lesezugriff auf Mandate (Liste und geöffnetes Mandat) mit Benutzer, Zeitpunkt und den angezeigten Mandaten protokollieren, ohne Mandatsdaten zu speichern. Ohne Protokolleintrag DÜRFEN keine Mandatsdaten ausgegeben werden.
- **FR-061**: Im Produktivbetrieb MÜSSEN technische Protokolle und Sicherheitsereignisse an ein getrenntes System übertragen werden; Mandatsdaten DÜRFEN darin nicht enthalten sein.

#### Abgrenzung (nicht Teil dieses Features)

- Transfer von Mandaten zwischen Vertrauenspersonen
- Pflege der eigenen Kontaktdaten durch die Vertrauensperson (eigenes Feature); sie erscheinen im Versicherungsschein, dessen Erstellung ebenfalls nicht Teil dieses Features ist
- Plausibilitätsprüfungen der Versicherungssummen, z. B. Vorsorgeversicherung höchstens 15 % der Gesamtsumme (Satzung § 33) und Mindestsumme 10.000 € (eigenes Feature)
- Export von Mandatsdaten, auch für die Finanzbehörde bei einer Außenprüfung (§ 147 Abs. 6 AO; eigenes Feature)
- Anlage und Pflege der Organisation durch den Administrator (eigenes Feature, umgesetzt mit [006](../006-organisation/spec.md))
- Zugriff für Geschäftsstelle und Kunden
- Administrationsfunktionen (einschließlich Anlage, Sperrung und Zurücksetzen von Benutzerkonten); Kontoanlage mit Einladungscode, Freigabe, Ersteinrichtung des ersten Administrators und Rollenverwaltung regelt `002-kontofreigabe`
- Wiederherstellung bei vergessenem Passwort oder bei Verlust aller Passkeys und Ersatzcodes

### Key Entities *(include if feature involves data)*

Begriffe: **Mandatsdaten** sind alle zu einem Mandat erfassten Felder einschließlich Versicherungssummen, Gesamtsummen und Bemerkungen. **Kontodaten** sind Benutzerkennung, Quelladresse und die Angaben in Sicherheitsereignissen. „Personenbezogene Daten“ umfasst beides.

- **Organisation**: Die eine Organisation einer Instanz, zu der alle Vertrauenspersonen und Mandate gehören. Ihre Angaben legt das eigene Feature zur Organisationsanlage fest ([006](../006-organisation/spec.md): Name, Kurzname, Kontakt für Fragen zum Zugang).
- **Vertrauensperson**: Benutzerin bzw. Benutzer mit Zugangsdaten (Passwort, Passkeys, Ersatzcodes) und Kontostatus (Erstanmeldung offen, eingerichtet, gesperrt); nimmt nach der Satzung Aufnahmeanträge und Kündigungen entgegen und ist für beliebig viele Mandate zuständig (bisher „Obmann“). Ihre Kontaktdaten pflegt sie in einem eigenen Feature.
- **Mandat**: Versicherungsverhältnis mit vom System vergebener, eindeutiger Mandatsnummer, Versicherungsnehmer (mit optionalen Kontaktdaten), Adresse, Einzugsermächtigung (nur dann mit Bankverbindung), Gültig ab, Versicherungssummen, optionalen Angaben (darunter die Aushändigung der Unterlagen), gegebenenfalls Kündigung (Eingangsdatum, Vertragsende) oder Ausschluss (Vertragsende) und Status (aktiv oder archiviert). Gehört genau einer Vertrauensperson; Statuswechsel nur von aktiv nach archiviert oder, als Fehlanlage oder durch Widerspruch, nach gelöscht (ohne Mandatsdaten).
- **Versicherungssummen**: Neun erfasste Euro-Beträge eines Mandats gemäß FR-016 sowie die vom System geführten Gesamtsummen „neu“ und „alt“.
- **Änderungsprotokoll-Eintrag**: Nachweis einer Anlage, Änderung, Kündigung, eines Ausschlusses, einer Rücknahme, Archivierung, Löschung oder eines Widerspruchs mit Benutzer, Zeitpunkt, Mandat, Vorgangsart und Werten; unveränderlich bis auf das Unlesbarmachen der Werte nach FR-067.
- **Sicherheitsereignis**: Protokollierter Vorgang rund um Anmeldung, Zugriffsverweigerung und abgewiesene Eingaben.
- **Bekanntes Gerät**: Ein Browser, von dem aus sich die Vertrauensperson erfolgreich angemeldet hat; beeinflusst nur die Wartezeit.
- **Lesezugriff**: Protokollierter Abruf mit Benutzer, Zeitpunkt und angezeigten Mandaten, ohne Mandatsdaten.
- **Sitzung**: Eine laufende Anmeldung mit Beginn, letzter Aktivität, Browser und Quelladresse, die die Vertrauensperson sehen und beenden kann.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine eingerichtete Vertrauensperson kann sich einschließlich zweitem Faktor in unter 1 Minute anmelden; die Erstanmeldung ist in unter 5 Minuten abgeschlossen.
- **SC-002**: Eine Vertrauensperson mit vorliegenden Unterlagen legt ein vollständiges Mandat in unter 5 Minuten an.
- **SC-003**: 90 % der Vertrauenspersonen legen ihr erstes Mandat ohne fremde Hilfe erfolgreich an.
- **SC-004**: Mandatsliste und geöffnetes Mandat sind bei bis zu 1.000 Mandaten je Vertrauensperson in 95 % der Aufrufe innerhalb von 2 Sekunden sichtbar.
- **SC-005**: 100 % der geprüften Zugriffsversuche auf fremde Mandate (Liste, Öffnen, Bearbeiten, Kündigen, Ausschluss, Rücknahme, Löschen, Widerspruch, direkter Link, geratene Kennung, manipulierte Eingabe) werden ohne jede Preisgabe von Mandatsdaten abgewiesen.
- **SC-006**: Zu 100 % der Anlagen, Änderungen, Kündigungen, Ausschlüsse, Rücknahmen, Archivierungen, Löschungen und Widersprüche existiert ein vollständiger Protokolleintrag.
- **SC-007**: Es existieren zu keinem Zeitpunkt zwei Mandate mit derselben Mandatsnummer.
- **SC-008**: Mit eindeutigen Markerwerten in allen Mandatsfeldern finden sich in technischen Protokollen, Sicherheitsereignissen, Fehlerantworten und Links null Vorkommen.
- **SC-009**: 100 % der archivierten Mandate sind für die zuständige Vertrauensperson einsehbar und auf keinem Weg änderbar.
- **SC-010**: Bei 100 % der Mandate entspricht „Gesamte Versicherungssumme neu“ centgenau der Summe der neun Versicherungsbeträge.
- **SC-011**: Zugangsdaten, Sitzungen und verschlüsselte Daten einer Instanz sind in einer anderen Instanz wertlos.
- **SC-012**: In Datenbank und Sicherungen sind ohne Schlüssel keine Mandatsdaten lesbar.
- **SC-013**: Zu 100 % der Ausgaben von Mandatsdaten beim Auflisten und Öffnen existiert ein Protokolleintrag.
- **SC-014**: Eine erprobte Wiederherstellung gelingt mit höchstens 24 Stunden Datenverlust.
- **SC-015**: Vor dem Produktivbetrieb ist für 100 % der zutreffenden ASVS-Anforderungen der Stufen 1 und 2 ein Nachweis oder eine akzeptierte Abweichung dokumentiert.
- **SC-016**: In 100 % der geprüften Stichtagsfälle (30.09., 01.10., Jahreswechsel) stimmt das Vertragsende, kein gekündigtes Mandat ist ab dem 1.1. nach dem Vertragsende noch änderbar, und jedes ausgeschlossene Mandat ist mit der Erfassung archiviert.
- **SC-017**: 100 % der geprüften Löschversuche an Mandaten, die älter als 20 Tage, gekündigt, archiviert oder fremd sind, und der Widersprüche mit Eingang mehr als 14 Tage nach der Aushändigung oder ohne erfasste Aushändigung werden abgewiesen.
- **SC-018**: 100 % der Mandate ohne Einzugsermächtigung enthalten keine Bankverbindung.
- **SC-020**: 100 % der Ausschlüsse, Löschungen als Fehlanlage und Widersprüche ohne ausdrückliche Bestätigung werden abgewiesen, ohne etwas zu ändern.
- **SC-019**: Nach jeder Löschung als Fehlanlage oder durch Widerspruch ist in Mandatsbestand und Änderungsprotokoll der laufenden Datenhaltung kein Wert des Mandats mehr lesbar.

## Assumptions

- Abhängigkeit: Die Organisation der Instanz ist angelegt, bevor Vertrauenspersonen das System nutzen. Bis das Feature zur Organisationsanlage umgesetzt ist, wird sie für Entwicklung und Test vorbereitet bereitgestellt. Mit [006](../006-organisation/spec.md) legt sie ein Administrator an; ohne sie sind keine Einladungscodes möglich.
- Konten von Vertrauenspersonen werden außerhalb dieses Features angelegt, gesperrt und zurückgesetzt; dabei wird ein zufällig erzeugtes Startpasswort (FR-057) auf sicherem Weg übergeben. Ab Feature `002-kontofreigabe` entstehen neue Konten über einen Einladungscode mit Freigabe durch den Administrator; das Startpasswort bleibt für das Zurücksetzen bestehender Konten. Seit 002 hat ein Konto eine Menge von Rollen (Vertrauensperson, Administrator oder beide); die Rolle Administrator gewährt keinen Zugriff auf Mandatsinhalte (FR-015 gilt für sie unverändert), ein Konto mit beiden Rollen sieht nur die eigenen Mandate.
- Der zweite Faktor ist ein Passkey nach FIDO2: entweder auf einem Sicherheitsschlüssel oder in einem Gerät bzw. Passwortmanager (auch synchronisiert), jeweils mit Entsperrung durch PIN oder Biometrie. Die Biometrie bleibt auf dem Gerät.
- Jede Vertrauensperson verfügt über ein geeignetes Gerät; ein zweiter Passkey wird empfohlen.
- Jede Instanz ist unter einem eigenen Hostnamen erreichbar; Passkeys sind an ihn gebunden, ein Wechsel macht sie ungültig.
- Die Anwendung wird auf Deutsch im Webbrowser an Arbeitsplatz- und Mobilgeräten genutzt; ein Offline-Betrieb ist nicht vorgesehen.
- Alle Beträge sind in Euro, höchstens 999.999.999,99 je erfasstem Betrag; die Gesamtsummen müssen die Summe aller Höchstbeträge aufnehmen können.
- Feldregeln, soweit nicht anders festgelegt: Namen, Straße und Ort höchstens 200 Zeichen; Hausnummer höchstens 20 Zeichen; Postleitzahl deutsch (5 Ziffern); Telefonnummern höchstens 30 Zeichen (Ziffern, Leerzeichen, `+`, `-`, `/`, Klammern); E-Mail-Adressen in gültigem Format, höchstens 254 Zeichen; Bemerkungen höchstens 2.000 Zeichen.
- Eine Bankverbindung wird nur bei Einzugsermächtigung als IBAN mit Kontoinhaber erfasst; die zuständige Vertrauensperson sieht sie beim Öffnen des Mandats vollständig.
- Ein Mandat hat genau einen Versicherungsnehmer, eine Adresse und höchstens eine Bankverbindung; zuständig ist genau eine Vertrauensperson.
- Die Mandatsnummer wird fortlaufend aus dem Bereich 10000–99999 vergeben (höchstens 90.000 Mandate je Instanz); Lücken sind zulässig.
- Die Archivierung ist endgültig; eine Reaktivierung ist nicht vorgesehen.
- Außerordentlich ist seit 042 allein die Kündigung des Erwerbers nach einer Hofübergabe (bis dahin die wegen Todesfalls). Andere Kündigungen enden zum 31.12.; mitten im Jahr endet ein Mandat nur durch sie oder durch Ausschluss wegen Nichtzahlung. Ein Ausschluss wird erst ab seinem Wirksamkeitstag erfasst. Die übrigen Beendigungsgründe der Satzung (§§ 9, 11, 14) bildet VERA bewusst nicht ab.
- Der Jahresbeitrag wird im Dezember rückwirkend für das laufende Jahr eingezogen; Belege zum letzten Vertragsjahr entstehen daher im Jahr des Vertragsendes.
- Die 20 Tage für die Fehlanlage zählen ab der Anlage im System, die Fristen des Widerspruchs ab der erfassten Aushändigung. Ist die Aushändigung nicht binnen 20 Tagen nach der Anlage erfasst, ist kein Widerspruch mehr möglich; das Mandat kann dann nur gekündigt werden.
- Status, Eingangsdatum und Art der Beendigung sowie Vertragsende sind vom System geführte Verwaltungsangaben; für FR-030 gilt für sie der Schutz auf Speicherebene.
- „Bemerkung (öffentlich)“ und „Bemerkung (intern)“ sind in diesem Feature nur für die zuständige Vertrauensperson sichtbar; die Unterscheidung wird erst mit späterem Zugriff Dritter wirksam.
- Eine Oberfläche zur Einsicht in Änderungsprotokoll und Sicherheitsereignisse ist nicht Teil dieses Features; die Daten müssen aber vollständig auswertbar vorliegen.
- VERA ist das führende System für die Mandatsdaten. Die Finanzbehörde erhält Daten über einen Export (eigenes Feature); einen direkten Zugriff erhält sie nicht.
- Personenbezogene Daten sind, auch im Änderungsprotokoll, zu löschen, sobald sie nicht mehr erforderlich sind und weder eine Aufbewahrungspflicht noch Rechtsansprüche entgegenstehen (Vorprüfung: [data-retention.md](../../docs/data-retention.md), noch rechtlich zu bestätigen). Dieses Feature löscht nur nach FR-066 bis FR-068.
- Das künftige Feature zur Aufbewahrung und Löschung MUSS als Fristbeginn das Ende des Jahres verwenden, in dem das Vertragsende liegt, die Verarbeitung einschränken, sobald nur noch die Aufbewahrung der Zweck ist, Daten nach Ablauf ihrer Frist unverzüglich und automatisch, ohne manuellen Anstoß, löschen, die Löschung aussetzen, solange ein Hinderungsgrund besteht (z. B. offene Betriebsprüfung oder offener Anspruch), aus einer Sicherung wiederhergestellte fällige Daten erneut löschen, die Einträge des Änderungsprotokolls zusammen mit dem Mandat löschen, Sicherheitsereignisse und Lesezugriffe nach 2 Jahren löschen (vom Datenschutz zu bestätigen), eine Aufbewahrungsdauer für Sicherungen festlegen, jede Löschung ohne die gelöschten Inhalte protokollieren und gelöschte Mandatsnummern nicht neu vergeben (FR-020). Dafür sind FR-028, FR-029 und FR-035 anzupassen.
- Verantwortlich für Datenschutz (einschließlich Aufbewahrung, Auskunft, Löschansprüchen), Auswertung der Protokolle, Risikoakzeptanz und Sicherheitsvorfälle ist der Geschäftsführer.
- Voraussetzungen für den Produktivbetrieb: geklärte Aufbewahrungs- und Löschregeln; der Export für die Finanzbehörde; bis zum Feature zur Aufbewahrung und Löschung ein dokumentiertes Verfahren, fällige Löschungen und berechtigte Löschverlangen fristgerecht zu erfüllen; ein Vorgehen zur Auswertung der Protokolle mit Meldung mindestens bei gehäuften Fehlversuchen und Zugriffsverweigerungen; ein Vorgehen bei Sicherheitsvorfällen (Sitzungen beenden, Konten sperren, Schlüssel wechseln, Meldung nach Art. 33 DSGVO, in der Regel binnen 72 Stunden).
- Das künftige Feature zur Kontoverwaltung MUSS vor einem Zurücksetzen die Identität prüfen, Startpasswörter sicher und getrennt von der Benutzerkennung übergeben und jede Kontoänderung protokollieren. Benutzerkennungen DÜRFEN nicht aus Namen abgeleitet werden; Konten werden erst kurz vor der Nutzung angelegt. Die Anlage neuer Konten regelt `002-kontofreigabe` (Einladungscode, Kontoanlage durch die Vertrauensperson, Freigabe durch den Administrator); Sperren und Zurücksetzen bleiben einem eigenen Feature vorbehalten.
- Vertrauenspersonen werden angewiesen, Passwort, Passkey und Ersatzcodes getrennt aufzubewahren, ihr Anbieterkonto mit einem zweiten Faktor zu schützen, einen zweiten Passkey anzulegen, Ersatzcodes nur bei Ausfall des Passkeys zu nutzen und Auffälligkeiten sofort zu melden.
- Wer Laufzeitumgebung und Schlüssel verwaltet, kann technisch auf Daten zugreifen; der Schutz davor ist dort organisatorisch zu regeln. Der Ausschluss des Administrators in FR-015 bezieht sich auf die Oberfläche.
- Ein künftiger lesender Zugriff der Geschäftsstelle (zumindest auf Deckblätter) wird in einem eigenen Feature festgelegt, einschließlich der Frage, was ein Deckblatt enthält. In diesem Feature hat die Geschäftsstelle keinen Zugriff. Umgesetzt mit 046 (Rollen „Geschäftsführer“ und „Schreibkraft“).
- Suche, Export und Import von Mandaten sowie die Übernahme eines Altbestands sind nicht Teil dieses Features.
