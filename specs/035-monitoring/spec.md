# Feature Specification: Monitoring mit Dashboard, Alarmen und Protokollweiterleitung

**Feature Branch**: `035-monitoring`

**Created**: 2026-12-27

**Status**: Draft

**Issue**: [#65](https://github.com/t08094a/vera-next/issues/65)

**Input**: User description: "Monitoring: Grafana-Dashboard und Splunk-Logs. Betrieb und Fehleranalyse von
VERA über ein Grafana-Dashboard (Metriken) und Splunk (Logs). Metriken bereitstellen, Endpunkt nicht
öffentlich erreichbar; Dashboard mit Verfügbarkeit, Antwortzeiten, Fehlerraten, Anmeldungen und
Fehlversuchen, Jobs (Archivierung, Bankleitzahlenverzeichnis, Referenzwerte) und MongoDB; strukturierte
Logs mit Korrelations-ID und Weiterleitung an Splunk; keine personenbezogenen oder schutzwürdigen Daten in
Logs oder Metriken; Alarme für kritische Zustände; Doku in `docs/operations/`."

## Clarifications

### Session 2026-12-27

- Q: Gibt es bereits eine Grafana- oder Splunk-Instanz? → A (Jochen): Nein, noch nichts vorhanden. VERA
  liefert deshalb einen optionalen Aufbau für Metriken und Dashboard mit; für Splunk eine Anleitung und eine
  fertige Vorlage der Weiterleitung (FR-012, FR-015).
- Q: Wie lange bleiben die Logs in Splunk? → A (Jochen): 90 Tage. Die 2 Jahre für Sicherheitsereignisse
  (004 FR-013) erfüllt weiter die Datenbank von VERA (FR-016).
- Q: Soll die Konto-ID aus den Logs verschwinden, bevor sie an Splunk gehen? → A (Jochen): Ja, entfernen. Wer es war, steht nur
  noch in der Datenbank und ist dort über die Korrelations-ID zu finden (FR-017).
- Q: Wie sollen Alarme ankommen, etwa wenn VERA ausfällt? → A (Jochen): Erst mit der Zielumgebung. Bis dahin stehen sie nur im
  Dashboard und in Prometheus; die Betriebsdoku beschreibt den Anschluss (Assumptions, P-22).
- Q (Jochen, nach dem ersten Pull Request): Kann Loki mit verwendet werden, um die Logs auch direkt griffbereit zu haben? → A: Ja, im
  lokalen Aufbau zusätzlich zur Vorlage für Splunk (User Story 5, FR-019).

## Ausgangslage

- Ob VERA läuft, wie schnell es antwortet und ob die täglichen Aufgaben gelingen, sieht der Betrieb heute nur
  beim Lesen des Logs.
- Das technische Log ist schon strukturiert (eine JSON-Zeile je Eintrag) und trägt je Anfrage eine
  Korrelations-ID (001 FR-031, FR-061). Sicherheitsereignisse stehen in der Datenbank und als Zeile im Log.
- Die Übertragung an ein getrenntes Protokollsystem ist gefordert (001 FR-061, Freigabepunkt P-03), aber noch
  nicht eingerichtet.
- Scheitert der Abruf des Bankleitzahlenverzeichnisses oder der Referenzwerte, endet die Aufgabe ohne Fehler;
  der Grund steht nur im Log.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Zustand von VERA auf einen Blick (Priority: P1)

Der Betrieb öffnet ein Dashboard und sieht, ob VERA erreichbar ist, wie schnell es antwortet, wie viele
Anfragen scheitern, wie viele Anmeldungen gelingen und scheitern, ob die Aufgaben laufen und wie es der
Datenbank geht.

**Why this priority**: Ohne Messwerte gibt es weder Dashboard noch Alarme.

**Independent Test**: Aufbau lokal starten, anmelden, einmal falsch anmelden, eine Aufgabe laufen lassen; jede
Kachel zeigt Werte.

**Acceptance Scenarios**:

1. **Given** VERA mit eingeschaltetem Monitoring, **When** der Betrieb das Dashboard öffnet, **Then** zeigt es
   Verfügbarkeit, Antwortzeiten, Fehlerrate, Anmeldungen und Fehlversuche, Aufgaben und Datenbank.
2. **Given** eine gescheiterte Anmeldung, **Then** steigt die Zahl der Fehlversuche, ohne dass Konto oder
   Quelladresse erscheinen.
3. **Given** der Abruf des Bankleitzahlenverzeichnisses scheitert, weil die Bundesbank nicht erreichbar ist,
   **Then** zeigt das Dashboard diesen Abruf als gescheitert.
4. **Given** VERA ist aus, **Then** zeigt das Dashboard VERA als nicht erreichbar.

---

### User Story 2 - Messwerte bleiben intern (Priority: P1)

Niemand außerhalb des Betriebs kann die Messwerte abrufen, und selbst wer sie sieht, erfährt nichts über
Mitglieder, Mandate oder Konten.

**Why this priority**: Constitution I. Ein offener Endpunkt wäre schlechter als kein Monitoring.

**Independent Test**: Endpunkt über den öffentlichen Zugang, ohne Kennwort, mit falschem und mit richtigem
Kennwort abrufen; Ausgabe nach Markerwerten durchsuchen.

**Acceptance Scenarios**:

1. **Given** keine Einstellung zum Monitoring, **Then** gibt es keinen Endpunkt für Messwerte.
2. **Given** eingeschaltetes Monitoring, **When** jemand den öffentlichen Zugang von VERA nach Messwerten
   fragt, auch angemeldet, **Then** erhält er keine.
3. **Given** der interne Zugang, **When** der Abruf ohne oder mit falschem Kennwort kommt, **Then** wird er
   abgewiesen.
4. **Given** Monitoring eingeschaltet, aber ohne oder mit zu kurzem Kennwort oder auf demselben Zugang wie die
   Anwendung, **Then** startet VERA nicht und nennt den Grund.
5. **Given** Mandate und Anmeldungen mit Markerwerten, **Then** enthalten die Messwerte keinen davon.

---

### User Story 3 - Alarm bei kritischen Zuständen (Priority: P2)

Fällt VERA aus, häufen sich Fehler oder Fehlversuche oder bleibt eine Aufgabe aus, entsteht ein Alarm mit
Hinweis, was zu tun ist.

**Why this priority**: Niemand schaut ständig auf ein Dashboard. Die Alarme brauchen aber die Messwerte.

**Independent Test**: Jede Regel mit erfundenen Zeitreihen prüfen, einmal mit und einmal ohne kritischen
Zustand.

**Acceptance Scenarios**:

1. **Given** VERA antwortet 5 Minuten nicht, **Then** entsteht ein kritischer Alarm.
2. **Given** normale Nutzung, auch direkt nach einem Neustart, **Then** entsteht kein Alarm.
3. **Given** ein Alarm, **Then** nennt er die Stelle in der Betriebsdoku.

---

### User Story 4 - Fehler in Splunk nachvollziehen (Priority: P2)

Ein Benutzer nennt die Korrelations-ID aus einer Fehlermeldung. Der Betrieb sucht sie in Splunk und findet
alle Zeilen dieser Anfrage.

**Why this priority**: Erfüllt 001 FR-061; eine Splunk-Instanz fehlt noch, deshalb liefert das Feature eine
Vorlage.

**Independent Test**: Weiterleitung gegen einen Empfänger mit derselben Schnittstelle starten; eine Anfrage
stellen und ihre Korrelations-ID beim Empfänger suchen.

**Acceptance Scenarios**:

1. **Given** die Vorlage mit Adresse und Token, **When** eine Anfrage eine Logzeile auslöst, **Then** kommt sie
   als lesbare JSON-Zeile mit Korrelations-ID beim Empfänger an.
2. **Given** der Empfänger ist nicht erreichbar, **Then** arbeitet VERA ohne Einschränkung weiter.
3. **Given** ein Eintrag älter als 91 Tage, **Then** ist er nach der Vorlage in Splunk nicht mehr vorhanden.

### User Story 5 - Log direkt im Dashboard (Priority: P3)

Der Betrieb liest das Log neben den Messwerten, ohne das Werkzeug zu wechseln.

**Why this priority**: Nachträglich gewünscht (Jochen). Splunk bleibt das getrennte System nach 001 FR-061.

**Independent Test**: Aufbau starten, falsch anmelden, die Korrelations-ID der Antwort im Dashboard eingeben.

**Acceptance Scenarios**:

1. **Given** der Aufbau läuft, **When** eine Anfrage eine Logzeile auslöst, **Then** steht sie nach wenigen Sekunden im Dashboard.
2. **Given** eine Korrelations-ID, **Then** zeigt das Dashboard nur die Zeilen dieser Anfrage.
3. **Given** der Sammler ist aus, **Then** startet und antwortet VERA wie sonst.

### Edge Cases

- **Neustart**: Zähler beginnen bei 0. Regeln und Dashboard rechnen mit Zuwächsen, nicht mit Ständen; jeder
  Zähler ist schon vor dem ersten Ereignis vorhanden, damit der erste Vorfall zählt.
- **Mehrere Instanzen**: Eine Aufgabe zählt als erledigt, wenn sie auf irgendeiner Instanz gelang.
- **Monatliche Aufgabe**: Die Referenzwerte laufen nur vom 3. bis 10.; ihr Fehlen an anderen Tagen ist kein
  Alarm. Ausgeschaltete Abrufe lösen keinen Alarm aus.
- **Unbekannte Adressen**: Anfragen an beliebige Pfade erzeugen keine beliebig vielen Messreihen und
  schreiben den Pfad nicht in die Messwerte.
- **Löschlauf und Wartung** laufen als eigene, kurze Prozesse ohne Endpunkt. Ein ausgebliebener Löschlauf
  meldet sich über die Webanwendung (004 FR-009), ein gescheiterter über sein Ereignis im Log.
- **Ereignis nicht speicherbar**: Kann VERA ein Sicherheitsereignis nicht speichern, ist das ein kritischer
  Alarm.

## Requirements *(mandatory)*

### Functional Requirements

#### Messwerte

- **FR-001**: VERA MUSS Messwerte bereitstellen zu: Anfragen (Anzahl, Dauer, Status, Adressmuster), geplanten
  Aufgaben (Anzahl, Dauer, Ergebnis), Datenbank (Befehle, Fehler, Verbindungen), Sicherheitsereignissen (Anzahl
  je Art), Logzeilen je Stufe sowie Speicher, Prozessor und Threads.
- **FR-002**: Die Abrufe des Bankleitzahlenverzeichnisses, der Erträge und der Preise MÜSSEN je Ergebnis gezählt
  werden: übernommen, nichts Neues, abgelehnt, nicht erreichbar, aus anderem Grund abgebrochen, nicht eingerichtet.
- **FR-003**: Ein Sicherheitsereignis, das nicht gespeichert werden konnte, MUSS gezählt werden.
- **FR-004**: Messwerte DÜRFEN nur Zahlen und feste Bezeichnungen enthalten: nie Benutzer, Quelladresse, Sitzung,
  Mandat, Korrelations-ID, tatsächlichen Pfad, Abfragetext oder Eingabe. Welche Messwerte es gibt, MUSS eine
  Positivliste festlegen.

#### Zugang

- **FR-005**: Der Endpunkt MUSS ohne ausdrückliche Einstellung aus sein.
- **FR-006**: Der Endpunkt MUSS einen eigenen Anschluss getrennt vom öffentlichen Zugang nutzen; über den
  öffentlichen Zugang DARF er nie antworten. Verläuft der Abruf nicht allein im internen Netz des Betriebs, MUSS er
  verschlüsselt sein.
- **FR-007**: Jeder Abruf MUSS ein geheimes Zugriffskennwort (Token) mit mindestens 32 Zeichen vorweisen; ohne
  oder mit falschem Token antwortet VERA 401 ohne weitere Angaben. Das Token kommt nur aus der Umgebung und lässt sich
  mit einem Neustart wechseln; nach einem Verdacht MUSS der Betrieb es sofort wechseln.
- **FR-008**: Bei eingeschaltetem Endpunkt ohne gültiges Token oder auf dem Anschluss der Anwendung DARF VERA
  nicht starten; die Meldung nennt den Grund, nie das Token.
- **FR-009**: Außer den Messwerten DARF der Anschluss nichts anbieten.

#### Dashboard und Alarme

- **FR-010**: Es MUSS ein Dashboard geben mit Verfügbarkeit, Antwortzeiten (Median und 95 %), Fehlerraten,
  Anmeldungen und Fehlversuchen, Aufgaben (Archivierung, Bankleitzahlenverzeichnis, Referenzwerte) und MongoDB.
- **FR-011**: Es MUSS Alarme geben für: VERA nicht erreichbar; Anteil der Serverfehler; langsame Antworten;
  gehäufte Fehlversuche; meldepflichtiger Angriff auf Einladungscodes (002 FR-022); nicht gespeicherte
  Sicherheitsereignisse; ausgebliebener Löschlauf; Archivierung oder Bankleitzahlenverzeichnis ohne Erfolg;
  abgelehnte Referenzwerte; Datenbankfehler; Fehlerzeilen im Log; knapper Speicher. Jeder Alarm hat eine Stufe
  und verweist auf die Betriebsdoku; sein Text enthält nur feste Bezeichnungen, für die FR-004 gilt, und wo nötig den Namen
  der betroffenen Instanz aus der Metriksammlung.
- **FR-012**: Metriksammlung, Dashboard und Alarme MÜSSEN sich mit einem Befehl zusätzlich zum lokalen Stack
  starten lassen, ohne Einrichtung von Hand, und sind sonst aus. Ihre Oberflächen sind nur auf dem eigenen
  Rechner erreichbar und verlangen ein Kennwort, soweit sie Änderungen erlauben.
- **FR-013**: Schwellen der Alarme sind Einstellungen des Betriebs in einer Datei, nicht im Programm.

#### Logs

- **FR-014**: Jede Logzeile einer Anfrage MUSS im Produktivbetrieb als eine JSON-Zeile mit Zeitpunkt, Stufe und
  Korrelations-ID als eigenem Feld erscheinen.
- **FR-015**: Es MUSS eine Vorlage geben, die das Log ohne Änderung an VERA an Splunk weiterleitet, immer
  verschlüsselt, mit geprüftem Zertifikat und mit Token aus der Umgebung; ein Ausfall des Empfängers DARF VERA nicht aufhalten.
- **FR-016**: Die Vorlage für Splunk MUSS die Aufbewahrung auf 90 Tage festlegen; Splunk löscht tageweise, ein Eintrag bleibt also
  höchstens einen Tag länger. Die Datenbank von VERA bleibt der
  Nachweis der Sicherheitsereignisse (2 Jahre, 004 FR-013). Lesen DÜRFEN den Index nur Personen, die VERA betreiben; betreibt
  ein Dienstleister Splunk, nennt die Betriebsdoku Auftragsverarbeitung und Ort der Verarbeitung als Voraussetzung.
- **FR-017**: Logs DÜRFEN keine Konto-ID, Benutzerkennung, Quelladresse, IBAN, Mandatsinhalte, Angaben der Vertrauenspersonen (023
  FR-009), Sitzungs-IDs, Kennwörter, Codes oder Tokens enthalten; Tests weisen das mit Markerwerten nach. Die zufällige Mandats-ID ist nur
  in Zeilen über einen technischen Fehler an diesem Mandat zulässig, damit er sich finden lässt.

#### Dokumentation

- **FR-018**: `docs/operations/` MUSS Einrichtung, Zugang, Messwerte, Alarme mit Handlungsanweisung, Splunk und
  Aufbewahrung beschreiben; Sicherheitsinventar und Freigabeliste werden nachgezogen.

#### Log im Dashboard

- **FR-019**: Der lokale Aufbau MUSS das Log von VERA sammeln und im Dashboard zeigen, filterbar nach Stufe und Korrelations-ID. Es gelten
  FR-017 und dieselbe Aufbewahrung wie in Splunk (90 Tage). Lesen geht nur über das Dashboard mit Kennwort und nur für Personen, die VERA
  betreiben. Ein Ausfall des Sammlers DARF VERA nicht aufhalten, und der Sammler DARF keinen Zugriff auf die Steuerung der Container
  bekommen.

### Key Entities

- **Messwert**: Name, feste Bezeichnungen, Zahl; keine Speicherung in VERA.
- **Alarmregel**: Zustand, Dauer, Stufe, Text, Verweis auf die Doku.
- **Logzeile**: Zeitpunkt, Stufe, Text, Korrelations-ID, bei Sicherheitsereignissen die Art.

## Success Criteria *(mandatory)*

- **SC-001**: Der Betrieb erkennt einen Ausfall von VERA spätestens 6 Minuten nach seinem Beginn über einen Alarm.
- **SC-002**: Das Dashboard beantwortet die sechs Fragen aus FR-010 auf einer Seite; nach dem Start des Aufbaus
  ohne weitere Einrichtung.
- **SC-003**: 0 Markerwerte in Messwerten und Logs.
- **SC-004**: 100 % der Abrufe ohne gültiges Token und über den öffentlichen Zugang werden abgewiesen.
- **SC-005**: Zu einer Korrelations-ID findet der Betrieb alle Logzeilen der Anfrage mit einer Suche.
- **SC-006**: Jede Alarmregel ist automatisch geprüft, mit einem auslösenden und einem ruhigen Verlauf.

## Assumptions

- Zeilen mit Mandats-ID (FR-017) lassen sich nur mit Zugriff auf die Datenbank einer Person zuordnen. Die Aufbewahrung bleibt auch
  deshalb kurz.
- Alarme benachrichtigen niemanden, solange es keine Zielumgebung gibt. Das Feature liefert die Regeln und beschreibt den Anschluss;
  Empfänger und Versand sind Voraussetzung des Produktivbetriebs (P-22).
- Der mitgelieferte Aufbau ist für den lokalen Betrieb und als Vorlage gedacht; der Produktivbetrieb hat noch keine
  Zielumgebung.
- Splunk wird nicht mitgeliefert; der Beweis gegen eine echte Instanz bleibt offen, bis es eine gibt (P-03).

## Nicht Teil

- Ablaufverfolgung über mehrere Dienste (Tracing), Messwerte aus dem Browser, Überwachung der Server selbst.
- Änderungen an Oberfläche, Schnittstelle für Benutzer oder Datenbank.
- Endpunkte für Zustandsprüfungen der Plattform.
