# Feature Specification: Aufbewahrung und Löschung

**Feature Branch**: `004-aufbewahrung-loeschung`

**Created**: 2026-12-07

**Status**: Draft

**Input**: User description: "Aufbewahrung und Löschung von Mandaten und Protokollen. VERA löscht archivierte Mandate und die Einträge ihres Änderungsprotokolls automatisch, ohne manuellen Anstoß, sobald ihre Aufbewahrungsfrist abgelaufen ist. Die Frist beginnt mit dem Ende des Jahres X, in dem das Vertragsende liegt (Kündigung: 31.12.; Ausschluss: Tag des Wirksamwerdens). Aufbewahrungspflichtige Angaben (Name und Anschrift des Versicherungsnehmers, Versicherungssummen, Mandatsnummer, Bankverbindung soweit Teil von Buchungsbelegen) werden ab dem 1.1. des Jahres X+11 gelöscht; Angaben ohne Aufbewahrungspflicht (Kontaktdaten, Bemerkungen, Mitglied seit, optierend, Aushändigung der Unterlagen) schon ab dem 1.1. X+4. Sobald nur noch die Aufbewahrung Zweck ist, wird die Verarbeitung eingeschränkt: die Vertrauensperson sieht das Mandat nicht mehr im normalen Bestand; zugänglich bleibt es nur für den Export an die Finanzbehörde (eigenes Feature). Ein Hinderungsgrund (z. B. offene Außenprüfung, offener Anspruch) setzt die Löschung für einzelne Mandate oder die ganze Instanz aus; Setzen und Aufheben werden protokolliert, fällige Löschungen nach dem Aufheben nachgeholt. Aus einer Sicherung wiederhergestellte fällige Daten werden erneut gelöscht; Sicherungen werden höchstens [Dauer] aufbewahrt. Sicherheitsereignisse und Lesezugriffe werden nach 2 Jahren gelöscht; kürzere Fristen aus 002 und 003 bleiben. Jede Löschung wird ohne die gelöschten Inhalte protokolliert (Mandatsnummer, Art, Zeitpunkt, Grund); gelöschte Mandatsnummern werden nie neu vergeben. Fällige Löschungen werden mindestens täglich geprüft; der Verantwortliche prüft den Löschbedarf mindestens jährlich. FR-028, FR-029 und FR-035 aus 001 werden angepasst. Offen für /speckit-clarify: (1) wer die Löschsperre setzt (Administrator ohne Zugriff auf Mandatsinhalte, nur per Mandatsnummer oder instanzweit, oder Betreiber per Wartungsbefehl); (2) ab wann die Einschränkung gilt und was die Vertrauensperson danach sieht; (3) gestaffelte Löschung (X+4 / X+11) oder alles ab X+11; (4) Aufbewahrungsdauer der Sicherungen; (5) ob die Löschung von Konten freigeschalteter Vertrauenspersonen nach Ende der Tätigkeit dazugehört."

## Clarifications

### Session 2026-12-07

- Q: Gestaffelte Löschung (nicht pflichtige Angaben ab X+4, Rest ab X+11) oder alles zusammen ab X+11? → A: Gestaffelt: nicht pflichtige Angaben ab 1.1. X+4 aus Mandat und Protokollwerten, der Rest ab 1.1. X+11 (US3, FR-002, FR-003).
- Q: Wer setzt und hebt Löschsperren auf? → A: Nur ein Administrator über die Oberfläche (Mandatsnummer bzw. ganze Instanz, ohne Mandatsinhalte); kein Befehl im Wartungswerkzeug. Der Administrator bestätigt auch nach einer Wiederherstellung, dass die Löschsperren aktuell sind (FR-011a, FR-016).
- Q: Gehört die Löschung von Konten ausgeschiedener Vertrauenspersonen zu diesem Feature? → A: Nein, sie wird ein eigenes Feature (FR-018).
- Q: Was antwortet VERA, wenn ein Administrator eine Löschsperre für eine nicht vorhandene oder gelöschte Mandatsnummer setzt? → A: VERA nimmt jede formal gültige Nummer ohne Existenzprüfung an und antwortet immer gleich; kein Rückschluss auf den Bestand (US2 Szenario 5, FR-011a).
- Q: Wie wird das Aufheben einer Löschsperre abgesichert? → A: Erneute Anmeldung (höchstens 5 Minuten) und Wartezeit von 7 Tagen, in der jeder Administrator die Aufhebung zurücknehmen kann (FR-011, FR-011a, US2 Szenarien 8 und 9).
- Q: Darf die Löschung beim ersten Einschalten sofort alle schon fälligen Mandate löschen? → A: Nein. Der erste Lauf und jeder Lauf mit mehr als 100 fälligen Mandaten meldet nur die Zahl; gelöscht wird erst nach Freigabe durch einen Administrator mit erneuter Anmeldung (FR-005a, US1 Szenarien 6 und 7).
- Q: Wie kommt der Verein an ein eingeschränktes Mandat, solange es den Export nicht gibt? → A: Einschränkungen werden erst ausgeführt, wenn der Export in Betrieb ist; bis dahin bleiben archivierte Mandate für die Vertrauensperson einsehbar. Die Löschungen ab X+4 und X+11 laufen unabhängig davon (FR-010a).
- Q: Wie lange bleiben Löschnachweise erhalten? → A: Bis zum Ende des dritten vollen Jahres nach der Löschung, Löschung ab 1.1. des vierten Folgejahres; die Mandatsnummer bleibt ohne weitere Angaben dauerhaft reserviert (FR-008, FR-007).
- Q (Annahme, aus der Beschreibung entschieden): Ab wann gilt die Einschränkung? → A: Ab 1.1. X+4; davor bleibt das archivierte Mandat für die Vertrauensperson einsehbar.
- Q (Annahme, aus der Beschreibung entschieden): Wie lange werden Sicherungen aufbewahrt? → A: Höchstens 35 Tage (FR-015).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Automatische Löschung nach Ablauf der Aufbewahrungsfrist (Priority: P1)

Ein Mandat endete im Jahr X und wurde archiviert. Am 1.1. des Jahres X+11 ist die längste
Aufbewahrungsfrist abgelaufen. VERA löscht das Mandat und alle Einträge seines
Änderungsprotokolls von selbst, ohne dass jemand die Löschung anstoßen muss. Übrig bleibt nur
ein Löschnachweis ohne Inhalte, und die Mandatsnummer bleibt für immer vergeben.

**Why this priority**: Ohne diese Löschung bewahrt VERA personenbezogene Daten unbegrenzt auf.
Das widerspricht der Speicherbegrenzung (Art. 5 Abs. 1 Buchst. e DSGVO), der Löschpflicht
(Art. 17) und der eigenen Datenschutzerklärung des Vereins. Die Löschung ist Voraussetzung für
den Produktivbetrieb (001, Annahmen; production-readiness P-13).

**Independent Test**: Archivierte Mandate mit Vertragsende in verschiedenen Jahren anlegen, die
Uhr auf den 31.12. X+10 und den 1.1. X+11 (Europe/Berlin) stellen und prüfen, dass genau die
fälligen Mandate samt Protokolleinträgen gelöscht sind, für jedes ein Löschnachweis ohne
Inhalte besteht und ihre Mandatsnummern nicht neu vergeben werden.

**Acceptance Scenarios**:

1. **Given** ein archiviertes Mandat mit Vertragsende 31.12.2030 ohne Löschsperre, **When** der 1.1.2041 (Europe/Berlin) erreicht ist, **Then** ist das Mandat spätestens 24 Stunden danach mit allen Einträgen seines Änderungsprotokolls gelöscht, und ein Löschnachweis mit Mandatsnummer, Art der Löschung, Zeitpunkt und angewandter Regel besteht.
2. **Given** dasselbe Mandat am 31.12.2040, **When** die tägliche Prüfung läuft, **Then** wird es nicht gelöscht.
3. **Given** ein Mandat, das am 15.06.2030 durch Ausschluss wegen Nichtzahlung endete, **When** der 1.1.2041 erreicht ist, **Then** wird es wie ein zum 31.12.2030 gekündigtes Mandat gelöscht.
4. **Given** ein aktives oder gekündigtes, noch nicht archiviertes Mandat, **When** die tägliche Prüfung läuft, **Then** wird es nie gelöscht, gleich wie alt es ist.
5. **Given** ein gelöschtes Mandat, **When** die Vertrauensperson, ein Administrator oder sonst jemand es öffnen, in der Liste finden oder ändern will, **Then** verhält es sich wie ein nie vorhandenes Mandat (001 FR-013), und seine Mandatsnummer wird bei keiner späteren Anlage vergeben.
6. **Given** viele zum selben Tag fällige Mandate (alle Kündigungen eines Jahres enden am 31.12.), **When** die Löschung läuft, **Then** löscht VERA zunächst nichts, sondern wartet auf die Freigabe nach FR-005a (mehr als 100 Mandate); nach der Freigabe sind alle spätestens 24 Stunden danach gelöscht, und die Arbeit der Vertrauenspersonen wird dabei nicht spürbar beeinträchtigt.
7. **Given** der erste Lauf nach dem Einschalten der Löschung oder ein Lauf mit mehr als 100 Mandaten, deren Löschung oder Einschränkung fällig ist, **When** die Prüfung läuft, **Then** wird kein Mandat gelöscht oder eingeschränkt; Administratoren sehen in der Oberfläche die Zahl der fälligen Mandate je Art (ohne Mandatsnummern und Inhalte) und können nach erneuter Anmeldung freigeben; erst danach führt der nächste Lauf diese Löschungen aus. Freigabe und ausstehende Freigabe sind protokolliert.

---

### User Story 2 - Löschsperre bei Hinderungsgrund (Priority: P1)

Die Finanzbehörde kündigt eine Außenprüfung an, oder ein Versicherungsnehmer macht einen
Anspruch geltend. Solange das offen ist, dürfen die betroffenen Daten nicht gelöscht werden,
auch wenn ihre Frist abläuft. Ein Administrator setzt dafür in der Oberfläche eine Löschsperre
für einzelne Mandate (über die Mandatsnummer, ohne Mandatsinhalte zu sehen) oder für die ganze
Instanz und hebt sie wieder auf, wenn der Grund entfällt. Die
inzwischen fälligen Löschungen holt VERA danach von selbst nach.

**Why this priority**: Eine Löschung ist nicht rückgängig zu machen. Ohne Löschsperre würde die
automatische Löschung (US1) Daten vernichten, die für eine laufende Prüfung oder einen
Rechtsstreit gebraucht werden (§ 147 Abs. 3 Satz 5 AO, Art. 17 Abs. 3 Buchst. b und e DSGVO).
US1 DARF deshalb nicht ohne US2 in Betrieb gehen.

**Independent Test**: Für ein fälliges Mandat und für die ganze Instanz eine Löschsperre setzen,
die tägliche Prüfung laufen lassen und prüfen, dass nichts gelöscht wird; die Sperre aufheben
und prüfen, dass vor Ablauf der Wartezeit von 7 Tagen nichts und danach die fällige Löschung
beim nächsten Lauf erfolgt. Setzen und Aufheben sind
protokolliert.

**Acceptance Scenarios**:

1. **Given** ein archiviertes Mandat mit Löschsperre, **When** seine Frist abläuft, **Then** wird weder ganz noch teilweise gelöscht, und der Löschnachweis-Bestand bleibt unverändert.
2. **Given** eine Löschsperre für die ganze Instanz, **When** die tägliche Prüfung läuft, **Then** wird kein Mandat und kein Protokolleintrag zu Mandaten gelöscht; die Fristen der Konto- und Sicherheitsdaten aus 002 und 003 laufen unverändert weiter.
3. **Given** eine Löschsperre, deren Aufhebung wirksam geworden ist (frühestens 7 Tage nach dem Aufheben, FR-011), **When** die nächste tägliche Prüfung läuft, **Then** werden alle inzwischen fälligen Löschungen des Mandats bzw. der Instanz nachgeholt.
4. **Given** ein Administrator, **When** er eine Löschsperre setzt oder aufhebt, **Then** ist der Vorgang mit Akteur, Zeitpunkt, Umfang (Mandatsnummer oder Instanz) und Art des Grundes protokolliert, ohne Mandatsinhalte.
5. **Given** eine formal gültige Mandatsnummer (fünfstellig, 001 FR-020), die nicht existiert, noch nicht vergeben oder bereits gelöscht ist, **When** ein Administrator dafür eine Löschsperre setzt, **Then** nimmt VERA sie mit derselben Antwort an wie für ein vorhandenes Mandat; aus Antwort, Antwortzeit und Liste der Sperren ist nicht erkennbar, ob es ein Mandat mit dieser Nummer gibt. Eine formal ungültige Nummer wird abgewiesen.
6. **Given** ein Benutzer ohne die Rolle Administrator oder der Betreiber über das Wartungswerkzeug, **When** er eine Löschsperre setzen oder aufheben will, **Then** gibt es dafür keinen Weg; Versuche über die Schnittstelle werden abgewiesen und protokolliert.
7. **Given** ein Administrator, **When** er die Verwaltung der Löschsperren öffnet, **Then** sieht er alle bestehenden Löschsperren mit Umfang, Art des Grundes, Vermerk, Zeitpunkt und setzendem Administrator, bei angesetzter Aufhebung zusätzlich deren Wirksamkeitszeitpunkt und den aufhebenden Administrator, ohne Mandatsinhalte.
8. **Given** ein Administrator hebt eine Löschsperre auf, **When** die Aufhebung noch keine 7 Tage zurückliegt, **Then** wirkt die Sperre unverändert weiter, und jeder Administrator kann die Aufhebung zurücknehmen; danach besteht die Sperre ohne angesetzte Aufhebung fort.
9. **Given** ein Administrator ohne erneute Anmeldung in den letzten 5 Minuten, **When** er eine Löschsperre setzt, aufhebt, eine Aufhebung zurücknimmt oder die Löschsperren nach einer Wiederherstellung bestätigt, **Then** wird nichts geändert und eine erneute Anmeldung verlangt (wie 003).

---

### User Story 3 - Einschränkung und Löschung nicht aufbewahrungspflichtiger Angaben (Priority: P2)

Ab dem 1.1. des Jahres X+4 ist die regelmäßige Verjährung abgelaufen. Angaben ohne
Aufbewahrungspflicht werden gelöscht, und das Mandat dient nur noch der Aufbewahrung. Die
Vertrauensperson sieht es dann nicht mehr in ihrem Bestand; zugänglich ist es nur noch für den
Export an die Finanzbehörde und für die Löschung.

**Why this priority**: Die Speicherbegrenzung verlangt, nicht pflichtige Angaben nicht zehn Jahre
mitzuschleppen, und die Verhaltensregeln der Versicherungswirtschaft verlangen eine
Einschränkung der Verarbeitung. Wichtig, aber erst für Mandate fällig, die vor mindestens drei
Jahren geendet haben.

**Independent Test**: Ein archiviertes Mandat mit Vertragsende im Jahr X anlegen, die Uhr auf den
1.1. X+4 stellen und prüfen, dass die nicht pflichtigen Angaben aus dem Mandat und aus seinen
Protokolleinträgen entfernt sind, die pflichtigen erhalten sind und die Vertrauensperson das
Mandat bei in Betrieb genommenem Export weder in der Liste sieht noch öffnen kann, ohne Export
aber weiterhin einsehen kann.

**Acceptance Scenarios**:

1. **Given** ein archiviertes Mandat mit Vertragsende im Jahr X ohne Löschsperre, **When** der 1.1. X+4 erreicht ist, **Then** sind spätestens 24 Stunden danach Kontaktdaten, Bemerkungen (öffentlich und intern), „Mitglied seit“ und Aushändigung der Unterlagen aus dem Mandat und aus den Werten seiner Protokolleinträge entfernt; Name und Anschrift des Versicherungsnehmers, Versicherungssummen, Mandatsnummer und Bankverbindung bleiben bis X+11 erhalten.
2. **Given** ein eingeschränktes Mandat, **When** die zuständige Vertrauensperson ihre Mandatsliste öffnet oder das Mandat direkt aufruft, **Then** erscheint es nicht und verhält sich wie ein nicht vorhandenes Mandat.
3. **Given** ein archiviertes Mandat vor dem 1.1. X+4, **When** die Vertrauensperson es öffnet, **Then** ist es wie bisher vollständig einsehbar und unveränderbar (001 FR-028).
4. **Given** die Einschränkung, **When** sie wirksam wird, **Then** ist sie mit Mandatsnummer, Zeitpunkt und Regel protokolliert, ohne Inhalte.
5. **Given** ein Mandat mit Löschsperre am 1.1. X+4, **When** die Prüfung läuft, **Then** wird es eingeschränkt, die nicht pflichtigen Angaben bleiben aber bis zur Aufhebung der Sperre erhalten und werden danach beim nächsten Lauf gelöscht.
6. **Given** der Export an die Finanzbehörde ist noch nicht in Betrieb, **When** der 1.1. X+4 erreicht ist, **Then** werden die nicht pflichtigen Angaben gelöscht, das Mandat bleibt aber für die zuständige Vertrauensperson einsehbar, und die Einschränkung steht aus, bis der Export in Betrieb ist (FR-010a).

---

### User Story 4 - Löschung von Sicherheitsereignissen und Lesezugriffen (Priority: P2)

Sicherheitsereignisse mit bekanntem Konto und Lesezugriffe auf Mandate werden 2 Jahre nach ihrem
Entstehen automatisch gelöscht. Kürzere Fristen aus der Kontofreigabe und der Kontoverwaltung
(z. B. 1 Monat für abgewiesene Versuche ohne Konto) gelten weiter.

**Why this priority**: Beide Bestände enthalten personenbezogene Daten (Benutzer, Quelladresse,
angesehene Mandate) und wachsen ohne Löschung unbegrenzt. Die Frist von 2 Jahren ist in 001,
002 und 003 festgelegt, aber bisher nicht umgesetzt.

**Independent Test**: Ereignisse und Lesezugriffe mit Zeitpunkten knapp vor und nach der
2-Jahres-Grenze anlegen und prüfen, dass genau die älteren gelöscht werden und Ereignisse mit
kürzerer Frist unverändert nach ihrer Frist verschwinden.

**Acceptance Scenarios**:

1. **Given** ein Sicherheitsereignis oder Lesezugriff, der vor mehr als 2 Jahren entstand, **When** die tägliche Prüfung läuft, **Then** ist er spätestens 24 Stunden nach Fristablauf gelöscht.
2. **Given** ein Eintrag, der vor weniger als 2 Jahren entstand, **When** die Prüfung läuft, **Then** bleibt er erhalten.
3. **Given** eine Löschsperre für die ganze Instanz wegen einer Außenprüfung, **When** Sicherheitsereignisse 2 Jahre alt werden, **Then** werden sie trotzdem gelöscht, weil sie keine aufbewahrungspflichtigen Unterlagen sind (siehe Annahmen).

---

### User Story 5 - Fällige Löschungen nach Wiederherstellung einer Sicherung (Priority: P3)

Der Betreiber stellt die Datenbank aus einer Sicherung wieder her. Darin können Mandate und
Einträge enthalten sein, die inzwischen gelöscht waren. VERA löscht sie erneut, bevor die
Anwendung sie wieder ausgibt. Sicherungen selbst werden nur begrenzt aufbewahrt, sodass
gelöschte Daten auch dort nach einer festen Zeit verschwinden.

**Why this priority**: Selten, aber eine Wiederherstellung darf gelöschte Daten nicht dauerhaft
zurückbringen (Art. 17 DSGVO). Die Lösung ist überwiegend ein Betriebsverfahren.

**Independent Test**: Einen Datenbestand mit fälligen, aber nicht gelöschten Mandaten
einspielen, die Anwendung nach dem dokumentierten Verfahren starten und prüfen, dass die
fälligen Daten vor der ersten Ausgabe an Benutzer gelöscht sind.

**Acceptance Scenarios**:

1. **Given** eine wiederhergestellte Datenbank mit fälligen Daten, **When** die Anwendung nach dem Wiederherstellungsverfahren wieder in Betrieb geht, **Then** sind alle fälligen Daten gelöscht, bevor Vertrauenspersonen auf Mandate zugreifen können.
2. **Given** eine nach dem Zeitpunkt der Sicherung gesetzte Löschsperre, die in der Sicherung fehlt, **When** wiederhergestellt wird, **Then** bleibt die automatische Löschung von Mandaten ausgesetzt, bis ein Administrator in der Oberfläche bestätigt hat, dass alle Löschsperren dem aktuellen Stand entsprechen (fehlende hat er zuvor neu gesetzt).

---

### Edge Cases

- **Jahreswechsel und Zeitzone**: Fälligkeiten gelten nach Kalendertagen in Europe/Berlin; der 1.1. beginnt um 00:00 Ortszeit, nicht UTC.
- **Kündigung zurückgenommen**: Ein gekündigtes, noch nicht archiviertes Mandat ist kein Löschkandidat; nach einer Rücknahme gibt es kein Vertragsende mehr.
- **Ausschluss nach Kündigung**: Maßgeblich ist das Vertragsende des Ausschlusses, das die Kündigung ersetzt (001 FR-069).
- **Gesperrtes oder zurückgesetztes Konto der zuständigen Vertrauensperson**: Löschung und Einschränkung laufen unabhängig vom Zustand des Kontos.
- **Ausfall der täglichen Prüfung**: Fällt die Prüfung an einem oder mehreren Tagen aus, holt der nächste Lauf alle fälligen Löschungen nach; der Ausfall ist für den Betreiber erkennbar.
- **Abbruch mitten in einer Löschung**: Ein Mandat ist entweder vollständig (Inhalt und alle Protokolleinträge) gelöscht oder gar nicht; ein halb gelöschter Zustand darf nicht bestehen bleiben.
- **Gleichzeitiger Zugriff**: Öffnet eine Vertrauensperson ein Mandat, während es eingeschränkt oder gelöscht wird, erhält sie entweder den vorherigen vollständigen Stand oder die Antwort für ein nicht vorhandenes Mandat, nie einen Teilstand.
- **Löschsperre während eines Laufs**: Ist das Setzen einer Löschsperre dem Administrator bestätigt, wird kein Mandat ihres Umfangs mehr gelöscht, auch nicht von einem schon laufenden Lauf; eine vorher abgeschlossene Löschung bleibt bestehen.
- **Löschsperre auf ein eingeschränktes Mandat**: zulässig; sie verhindert die weitere Löschung, macht das Mandat für die Vertrauensperson aber nicht wieder sichtbar.
- **Fehlanlage und Widerspruch (001 FR-066 bis FR-068)**: Für die dort erhaltenen Protokolleinträge ohne Werte gilt eine eigene Frist (FR-012).
- **Schlüsselverlust**: Solange Mandate oder Protokollwerte aufbewahrt werden, muss der Schlüssel verfügbar bleiben (R-10); die Löschung ändert daran nichts.
- **Kein Export vorhanden**: Solange der Export an die Finanzbehörde nicht in Betrieb ist, wird kein Mandat eingeschränkt (FR-010a); archivierte Mandate bleiben für die zuständige Vertrauensperson einsehbar, sodass Unterlagen für eine Außenprüfung vorgelegt werden können. Die Löschung nicht pflichtiger Angaben ab X+4 und die vollständige Löschung ab X+11 laufen trotzdem.

## Requirements *(mandatory)*

### Functional Requirements

#### Fristen

- **FR-001**: Das System MUSS für jedes archivierte Mandat den Fristbeginn als Ende des Jahres X bestimmen, in dem das Vertragsende liegt: bei einer Kündigung der 31.12. aus 001 FR-063, bei einem Ausschluss der Tag, an dem er wirksam wird (001 FR-069). Der Fristbeginn DARF nicht von Hand gesetzt oder geändert werden. Daten gelten nach Europe/Berlin.
- **FR-002**: Angaben mit Aufbewahrungspflicht sind Name und Anschrift des Versicherungsnehmers, die Versicherungssummen, die Mandatsnummer und die Bankverbindung. Ebenso behandelt werden die Angaben, die Beitrag, Einzug und Fristbeginn bestimmen: „gültig ab“, die Lastschrift und die Angaben zur Beendigung (Vertragsende, Art; seit 030 FR-030 auch Eingang, frühere Kündigungen, Rücknahmen und die zugehörigen Schreiben; seit 044 FR-040 auch unterschriebene Versicherungsscheine und SEPA-Lastschriftmandate). Sie MÜSSEN bis einschließlich 31.12. X+10 erhalten bleiben und ab dem 1.1. X+11 gelöscht werden. Jede Angabe eines Mandats MUSS genau einer der beiden Klassen aus FR-002 und FR-003 angehören; eine neue Angabe ohne Zuordnung DARF es nicht geben.
- **FR-003**: Angaben ohne Aufbewahrungspflicht sind die Kontaktdaten des Versicherungsnehmers, die Bemerkungen (öffentlich und intern), „Mitglied seit“ und die Aushändigung der Unterlagen. (Geändert durch 018 FR-008: „optierend“ bestimmt, ob die Versicherungssummen netto oder brutto gelten, und wird wie diese nach FR-002 aufbewahrt.) Sie MÜSSEN ab dem 1.1. X+4 gelöscht werden, auch aus den Werten der Protokolleinträge des Mandats. Von diesen Einträgen bleiben Akteur, Zeitpunkt, Art des Vorgangs, die Namen der geänderten Felder und die Werte der Angaben nach FR-002 erhalten. Gilt seit 020 auch für Schnappschüsse und Zusammenfassungen der Versionen (020 FR-014), seit 044 FR-040 auch für unterschriebene Empfangsbestätigungen, Beratungsprotokolle und sonstige Dokumente.
- **FR-004**: Aktive und gekündigte, noch nicht archivierte Mandate DÜRFEN von diesem Feature nicht gelöscht oder eingeschränkt werden.

#### Automatische Löschung

- **FR-005**: Das System MUSS fällige Löschungen und Einschränkungen ohne manuellen Anstoß mindestens täglich ermitteln und ausführen. Fällige Daten MÜSSEN spätestens 24 Stunden nach Fälligkeit gelöscht sein, sofern keine Löschsperre besteht und keine Freigabe nach FR-005a aussteht; in diesem Fall spätestens 24 Stunden nach der Freigabe. Ausgefallene Läufe MUSS der nächste Lauf vollständig nachholen. Bricht ein Lauf ab, bleiben die bis dahin ausgeführten Löschungen bestehen (je Mandat vollständig oder gar nicht, FR-006), und der nächste Lauf führt die übrigen aus.
- **FR-005a**: Der erste Lauf nach dem Einschalten der Löschung und jeder Lauf, in dem für mehr als 100 Mandate eine Löschung oder Einschränkung fällig ist, DARF Mandate weder löschen noch einschränken, bis ein Administrator nach erneuter Anmeldung (höchstens 5 Minuten) in der Oberfläche freigegeben hat. Vor der Freigabe sieht er nur die Zahl der fälligen Mandate je Art (Einschränkung, vollständige Löschung, Protokolleinträge nach FR-012), keine Mandatsnummern und keine Inhalte. Gezählt wird jedes Mandat einmal, für das eine der Arten fällig ist: Löschung nicht pflichtiger Angaben (FR-003), Einschränkung (FR-010, nur mit Export nach FR-010a), vollständige Löschung (FR-006) oder Löschung der Protokolleinträge nach FR-012. Die Freigabe gilt für die bei ihr angezeigten fälligen Mandate, bis ein Lauf sie vollständig ausgeführt hat; Mandate, die bis dahin gesperrt oder nicht mehr fällig sind, werden übersprungen. Kommen bis zur Ausführung weitere hinzu und wird die Schwelle dadurch erneut überschritten, ist eine neue Freigabe nötig. Weder das Wartungswerkzeug noch der Löschlauf bieten einen Weg, die Freigabe zu erteilen oder zu umgehen. Ausstehende Freigabe und Freigabe MÜSSEN als Sicherheitsereignis protokolliert werden; eine länger als 7 Tage ausstehende Freigabe MUSS in der Übersicht des Betreibers (FR-009) erscheinen. Keine Freigabe brauchen die Löschung von Sicherheitsereignissen und Lesezugriffen (FR-013), die Löschung von Löschnachweisen (FR-008) und das Wirksamwerden aufgehobener Löschsperren (FR-011).
- **FR-006**: Die Löschung eines Mandats ab X+11 MUSS seine Inhalte und alle Einträge seines Änderungsprotokolls unwiderruflich entfernen, sodass sie mit den Mitteln der Anwendung und mit dem Schlüssel der Organisation nicht mehr lesbar sind. Für jedes Mandat MUSS die Löschung vollständig oder gar nicht erfolgen. Danach MUSS es sich für jeden Benutzer wie ein nie vorhandenes Mandat verhalten (001 FR-013).
- **FR-007**: Die Mandatsnummer eines gelöschten Mandats DARF nie erneut vergeben werden (001 FR-020); dafür bleibt sie dauerhaft vermerkt, nur mit dem Kennzeichen „gelöscht“, ohne Zeitpunkte, Inhalte oder Bezug zu Personen.
- **FR-008**: Jede Löschung und jede Einschränkung MUSS einen Löschnachweis erzeugen mit Mandatsnummer, Art (Einschränkung mit Löschung nicht pflichtiger Angaben, vollständige Löschung, Löschung von Protokolleinträgen), Zeitpunkt und angewandter Regel, ohne gelöschte Inhalte und ohne Bezug auf die zuständige Vertrauensperson. Löschnachweise DÜRFEN über die Anwendung weder geändert noch gelöscht werden. Sie MÜSSEN bis zum Ende des dritten vollen Kalenderjahres nach ihrer Entstehung erhalten bleiben und ab dem 1.1. des vierten Folgejahres automatisch gelöscht werden (wie FR-012); eine Löschsperre gilt auch für die Löschnachweise ihres Umfangs. Die Reservierung der Mandatsnummer nach FR-007 bleibt davon unberührt.
- **FR-009**: Der Betreiber MUSS über das Wartungswerkzeug ohne Zugriff auf Mandatsinhalte, Mandatsnummern und Vermerke eine Übersicht abrufen können: Zahl der im letzten Lauf gelöschten und eingeschränkten Mandate, Zahl der wegen einer Löschsperre zurückgestellten, Zeitpunkt des letzten erfolgreichen Laufs, Fehler, offene Freigabe mit ihrem Alter, Zustand einer Wiederherstellung sowie die bestehenden Löschsperren (Instanzsperre ja/nein, Zahl der Einzelsperren, Art des Grundes, Alter der ältesten, Zahl angesetzter Aufhebungen). Ein Lauf gilt als ausgeblieben, wenn seit dem letzten erfolgreichen oder auf Freigabe bzw. Bestätigung wartenden Lauf mehr als 36 Stunden vergangen sind. Ein fehlgeschlagener oder ausgebliebener Lauf MUSS als Sicherheitsereignis protokolliert und im Produktivbetrieb an das getrennte Protokollsystem gemeldet werden (001 FR-061); ein ausgebliebener Lauf höchstens einmal je Kalendertag.

#### Einschränkung der Verarbeitung

- **FR-010**: Ab dem 1.1. X+4 MUSS ein archiviertes Mandat eingeschränkt sein: Es DARF der Vertrauensperson weder in der Liste angezeigt noch geöffnet werden und verhält sich für sie wie ein nicht vorhandenes Mandat. Zugänglich bleibt es ausschließlich für den Export an die Finanzbehörde (eigenes Feature) und für seine Löschung. Bis dahin bleibt ein archiviertes Mandat für die zuständige Vertrauensperson vollständig einsehbar und unveränderbar (001 FR-028).
- **FR-010a**: Einschränkungen nach FR-010 DÜRFEN erst ausgeführt werden, wenn der Export an die Finanzbehörde in Betrieb ist. Bis dahin bleiben fällige Einschränkungen ausstehend, die Mandate bleiben für die zuständige Vertrauensperson einsehbar und unveränderbar, und die Übersicht des Betreibers (FR-009) zeigt die Zahl der ausstehenden Einschränkungen. Die Löschung nicht pflichtiger Angaben ab X+4 (FR-003) und die vollständige Löschung ab X+11 (FR-006) hängen davon nicht ab. Mit Inbetriebnahme des Exports holt der nächste Lauf alle ausstehenden Einschränkungen nach (mit Freigabe nach FR-005a). Eingeschaltet wird die Einschränkung durch eine Einstellung des Löschlaufs, die nur der Betreiber ändern kann und die er erst mit Inbetriebnahme des Exports setzt; jeder Lauf hält fest, ob sie eingeschaltet war, und der erste Lauf mit eingeschalteter Einschränkung wird als Sicherheitsereignis protokolliert.

#### Löschsperre

- **FR-011**: Eine Löschsperre MUSS für einzelne Mandate (über ihre Mandatsnummer) oder für die ganze Instanz gesetzt und aufgehoben werden können. Sie MUSS die Art des Grundes (Außenprüfung, Anspruch, sonstiger gesetzlicher Grund) und einen kurzen Vermerk ohne Mandatsinhalte (höchstens 200 Zeichen, Allowlist wie 003 FR-005) enthalten. Solange sie besteht, DÜRFEN die betroffenen Mandate und ihre Protokolleinträge weder ganz noch teilweise gelöscht werden; die Einschränkung nach FR-010 gilt trotzdem. Eine Sperre für die ganze Instanz und Sperren für einzelne Mandate bestehen unabhängig voneinander; ein Mandat ist gesperrt, solange eine davon wirkt. Eine Aufhebung wird frühestens 7 Tage nach dem Aufheben wirksam, und erst mit einem Löschlauf, der die Aufhebung selbst schon mindestens 7 Tage zuvor gesehen hat (im Regelbetrieb höchstens einen Lauf später); bis dahin wirkt die Sperre weiter, und jeder Administrator kann die Aufhebung zurücknehmen. Solange eine Aufhebung angesetzt ist, MUSS die Verwaltung allen Administratoren einen Hinweis zeigen. Mit dem Wirksamwerden der Aufhebung wird die Löschsperre samt Vermerk entfernt; nachvollziehbar bleibt sie über die Sicherheitsereignisse. Nach Wirksamwerden der Aufhebung MÜSSEN fällige Löschungen beim nächsten Lauf nachgeholt werden. Löschsperren laufen nicht von selbst ab. Setzen, Aufheben, Zurücknehmen einer Aufhebung und ihr Wirksamwerden MÜSSEN als Sicherheitsereignis protokolliert werden (Akteur bzw. System, Zeitpunkt, Umfang, Art des Grundes, ohne Vermerk). Solange eine Löschsperre besteht, belegt sie selbst, wer sie wann gesetzt hat, auch wenn die zugehörigen Ereignisse nach FR-013 schon gelöscht sind.
- **FR-011a**: Löschsperren DÜRFEN ausschließlich Benutzer mit der Rolle Administrator über die Oberfläche setzen und aufheben; das Wartungswerkzeug des Betreibers bietet dafür keinen Befehl. Der Administrator gibt dabei nur Mandatsnummer bzw. „ganze Instanz“, Art des Grundes und Vermerk an und erhält zu Mandaten keine Inhalte. VERA MUSS jede formal gültige Mandatsnummer ohne Prüfung auf Existenz annehmen und gleich beantworten (US2 Szenario 5), damit Administratoren weder Bestand noch Zahl der Mandate ermitteln können (003 FR-003; einzige Ausnahme sind die Zahlen fälliger Mandate nach FR-005a); eine Sperre auf eine Nummer ohne Mandat bleibt wirkungslos, bis sie aufgehoben wird. Je Mandatsnummer DARF höchstens eine Löschsperre bestehen; ein zweiter Versuch wird abgewiesen. Diese Antwort hängt nur von den Sperren ab, die der Administrator ohnehin sieht, nicht vom Mandatsbestand. Administratoren MÜSSEN die Liste aller bestehenden Löschsperren (Umfang, Art des Grundes, Vermerk, Zeitpunkt, setzender Administrator) einsehen können. Setzen, Aufheben, Zurücknehmen einer Aufhebung und die Bestätigung nach FR-016 verlangen eine erneute Anmeldung, die höchstens 5 Minuten zurückliegt (wie 003). Ist kein Administrator handlungsfähig, gilt der bestehende Notweg `admin grant` aus 002 FR-023. Abgewiesene Versuche bei Löschsperren, Freigabe und Bestätigung (fehlende Rolle, fehlende erneute Anmeldung, ungültige Eingabe, bestehende Sperre) MÜSSEN als Sicherheitsereignis protokolliert werden, ohne Vermerk.

#### Protokolle

- **FR-012**: Für die Protokolleinträge, die nach einer Löschung als Fehlanlage oder nach einem Widerspruch ohne Werte erhalten bleiben (001 FR-067), beginnt die Frist mit dem Ende des Jahres der Löschung; sie MÜSSEN ab dem 1.1. des vierten Folgejahres gelöscht werden (regelmäßige Verjährung als Anhalt, data-retention.md). Eine Löschsperre für die Mandatsnummer oder die Instanz hält auch diese Einträge zurück.
- **FR-013**: Sicherheitsereignisse und Lesezugriffe auf Mandate MÜSSEN 2 Jahre nach ihrem Entstehen gelöscht werden, spätestens 24 Stunden nach Fristablauf. Die Frist endet 731 Tage nach dem Entstehen und damit nie vor Ablauf von 2 Kalenderjahren. Einträge, die auf ein inzwischen gelöschtes Mandat verweisen, bleiben bis zum Ablauf ihrer eigenen Frist bestehen; sie enthalten keine Mandatsinhalte (001 FR-031, FR-045). Kürzere Fristen aus 002 (FR-017, FR-024) und 003 (FR-017) bleiben unverändert. Löschsperren gelten für diese Bestände nicht.
- **FR-014**: Abweichend von 001 FR-035 DÜRFEN Änderungsprotokoll, Sicherheitsereignisse und Lesezugriffe ausschließlich durch die Regeln dieses Features (und das Unlesbarmachen nach 001 FR-067) gelöscht oder verändert werden; über Funktionen der Oberfläche weiterhin nicht. Die Anwendung, die Anfragen von Benutzern bearbeitet, DARF dafür keine Rechte zum Entfernen von Mandaten, Änderungsprotokoll, Sicherheitsereignissen oder Löschnachweisen erhalten; die Löschung läuft getrennt von ihr mit eigenen Rechten.

#### Sicherung und Wiederherstellung

- **FR-015**: Sicherungen DÜRFEN höchstens 35 Tage aufbewahrt werden, damit gelöschte Daten auch dort spätestens nach dieser Zeit verschwinden; die Pflicht zur täglichen Sicherung und zur Erprobung der Wiederherstellung (001 FR-041) bleibt.
- **FR-016**: Nach einer Wiederherstellung MÜSSEN alle fälligen Löschungen und Einschränkungen ausgeführt sein, bevor die Anwendung Mandate an Benutzer ausgibt. Die automatische Löschung von Mandaten MUSS nach einer Wiederherstellung ausgesetzt bleiben, bis ein Administrator in der Oberfläche bestätigt hat, dass die Löschsperren dem aktuellen Stand entsprechen (protokolliert als Sicherheitsereignis); Ausgesetzt sind alle Löschungen, für die Löschsperren gelten (FR-003, FR-006, FR-008, FR-012), und das Wirksamwerden von Aufhebungen; Einschränkungen und die Löschung von Sicherheitsereignissen und Lesezugriffen laufen weiter. Als begonnen gilt eine Wiederherstellung mit einem Schritt des Betreibers, den das dokumentierte Wiederherstellungsverfahren vor dem Start der Anwendung vorschreibt. Erneut ausgeführte Löschungen erzeugen neue Löschnachweise; Freigaben, die nach dem Sicherungszeitpunkt erteilt wurden, sind mit der Sicherung verloren, es gilt FR-005a. Bis zur Bestätigung und zum Abschluss der fälligen Löschungen sind Mandate für Vertrauenspersonen nicht verfügbar; eine Höchstdauer gibt es nicht. Die Verwaltung zeigt Administratoren dafür einen Hinweis, und die Übersicht des Betreibers (FR-009) zeigt den Zustand.

#### Verantwortlicher und Konten

- **FR-017**: Für die mindestens jährliche Prüfung des Löschbedarfs durch den Verantwortlichen MUSS der Betreiber ihm die Übersicht nach FR-009 bereitstellen können; die Liste der bestehenden Löschsperren sehen Administratoren nach FR-011a.
- **FR-018**: Dieses Feature löscht keine Konten. Einschränkung und Löschung von Mandaten hängen nicht vom Zustand des Kontos der zuständigen Vertrauensperson ab. Die Löschung von Konten freigeschalteter Vertrauenspersonen nach Ende ihrer Tätigkeit regelt ein eigenes Feature.

#### Restrisiko und Datenschutzhinweise

- **FR-020**: Restrisiko: Wer die Anwendung übernimmt, kann eine Freigabe nach FR-005a oder die Bestätigung nach FR-016 vortäuschen und damit fällige, nicht gesperrte Daten früher löschen lassen, als ein Administrator es freigegeben hätte. Nicht fällige oder gesperrte Daten kann er so nicht löschen, und eine Aufhebung wirkt auch dann frühestens nach 7 Tagen (FR-011). Der Verantwortliche MUSS dieses Restrisiko vor dem Produktivbetrieb schriftlich akzeptieren.
- **FR-021**: Die Datenschutzhinweise (002 FR-025) MÜSSEN vor dem Produktivbetrieb um die Fristen der Mandate (X+4, X+11), die Einschränkung, die Löschnachweise und die Frist der Lesezugriffe ergänzt und wie diese freigegeben werden. Das Verzeichnis der Verarbeitungstätigkeiten passt der Verantwortliche an.

#### Anpassung früherer Spezifikationen

- **FR-019**: Mit diesem Feature gelten 001 FR-028 (archivierte Mandate einsehbar, bis eingeschränkt oder gelöscht nach FR-010 und FR-006), 001 FR-029 (Löschung nach Fristablauf nach FR-002 bis FR-006) und 001 FR-035 (nach FR-014) in der hier festgelegten Form. 001 FR-033 und FR-034 (Protokolleintrag zu jeder Änderung) gelten für Vorgänge von Benutzern und für die Archivierung; Löschungen und Einschränkungen dieses Features belegt stattdessen der Löschnachweis (FR-008). Die übrigen Anforderungen aus 001, 002 und 003 gelten unverändert.

### Key Entities *(include if feature involves data)*

- **Fristbeginn eines Mandats**: Ende des Jahres X des Vertragsendes; aus Vertragsende und Art der Beendigung abgeleitet, nie von Hand gesetzt.
- **Löschnachweis**: Mandatsnummer, Art, Zeitpunkt, angewandte Regel; ohne Inhalte und ohne zuständige Vertrauensperson; unveränderlich; gelöscht ab 1.1. des vierten Jahres nach seiner Entstehung.
- **Vergebene Mandatsnummer**: bleibt nach der Löschung nur mit dem Kennzeichen „gelöscht“ dauerhaft reserviert.
- **Löschsperre**: Umfang (Mandatsnummer oder Instanz), Art des Grundes, Vermerk ohne Mandatsinhalte, gesetzt von, gesetzt am, ggf. aufgehoben von und Aufhebung frühestens wirksam ab (aufgehoben am + 7 Tage); bis zum Wirksamwerden der Aufhebung wirksam, danach samt Vermerk entfernt.
- **Lauf der Löschprüfung**: Zeitpunkt, Ergebnis, Zahl der Löschungen, Einschränkungen und zurückgestellten Mandate, Fehler; ohne Inhalte.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100 % der fälligen Mandate, Angaben und Protokolleinträge ohne Löschsperre sind spätestens 24 Stunden nach Fälligkeit gelöscht bzw. eingeschränkt; nachgewiesen durch Tests an den Grenztagen 31.12./1.1. in Europe/Berlin.
- **SC-002**: Kein Mandat und kein Protokolleintrag wird vor Fälligkeit oder trotz Löschsperre gelöscht (0 Fälle in den Tests der Grenztage, der Löschsperren und gleichzeitiger Vorgänge).
- **SC-003**: Nach einer Löschung ist kein Inhalt des Mandats und keiner seiner Protokollwerte mehr lesbar, auch nicht mit dem Schlüssel der Organisation; in Sicherungen gilt das spätestens nach 35 Tagen (FR-015); die Mandatsnummer wird in 100 % der Fälle nicht neu vergeben.
- **SC-004**: Kein Löschnachweis, kein Ereignis zu Löschsperren und keine Übersicht des Betreibers enthält Mandatsinhalte oder Vermerke.
- **SC-005**: 10.000 am selben Tag fällige Mandate sind innerhalb von 24 Stunden nach der Freigabe (FR-005a) gelöscht, und die Grenze aus 001 SC-004 (95 % der Aufrufe innerhalb von 2 Sekunden) wird während des Laufs weiter eingehalten.
- **SC-006**: Nach einer Wiederherstellung gibt die Anwendung in 100 % der Proben keine fälligen Daten an Benutzer aus.

## Assumptions

- Abhängigkeit: die umgesetzte Mandatsverwaltung (001) mit Archivierung, Vertragsende und Änderungsprotokoll, Lesezugriffen und Sicherheitsereignissen sowie das Wartungswerkzeug des Betreibers; Kontofreigabe (002) und Kontoverwaltung (003) mit ihren bereits umgesetzten kürzeren Fristen.
- Rechtliche Grundlage ist die technische Vorprüfung in [data-retention.md](../../docs/data-retention.md) (Festlegungen vom 2026-11-28). Sie ist vor dem Produktivbetrieb durch Datenschutzbeauftragte oder Steuerberatung zu bestätigen (production-readiness P-12); geänderte Fristen werden als Änderung dieser Spezifikation umgesetzt.
- Die Bankverbindung wird vorsichtshalber wie eine aufbewahrungspflichtige Angabe behandelt (10 Jahre), weil VERA führendes System für den Beitragseinzug ist und sie Teil von Buchungsbelegen sein kann; ob sie getrennt früher gelöscht werden darf, ist mit der Bestätigung nach P-12 zu klären.
- Die Einschränkung beginnt mit dem 1.1. X+4, weil bis dahin offene Ansprüche (regelmäßige Verjährung 3 Jahre ab Jahresende) ein weiterer Zweck neben der Aufbewahrung sind; zwischen Archivierung und X+4 bleibt das archivierte Mandat für die Vertrauensperson einsehbar.
- Sicherheitsereignisse und Lesezugriffe sind keine aufbewahrungspflichtigen Unterlagen nach HGB oder AO; eine Löschsperre wegen einer Außenprüfung hält sie deshalb nicht zurück. Die Frist von 2 Jahren ist vom Datenschutz zu bestätigen (001, data-retention D5).
- Die Aufbewahrung der Sicherungen von höchstens 35 Tagen entspricht der bisherigen Mindestdauer aus docs/operations/backup-restore.md; damit gelten dort Mindest- und Höchstdauer gleichermaßen.
- Weil alle Kündigungen eines Jahres zum 31.12. enden, ist am 1.1. regelmäßig für viele Mandate gleichzeitig eine Löschung fällig; die Freigabe nach FR-005a fällt dann einmal im Jahr an und dient zugleich als Teil der jährlichen Prüfung des Löschbedarfs (FR-017). Die Zahl fälliger Mandate je Art sehen Administratoren abweichend von 003 FR-003 nur zu diesem Zweck, ohne Mandatsnummern.
- Löschsperren sind selten (Außenprüfung, Rechtsstreit). Ein Hinderungsgrund wird außerhalb der Anwendung festgestellt; VERA prüft ihn nicht, sondern setzt nur die Sperre um. Der Administrator handelt dabei auf Anweisung des Verantwortlichen; die Mandatsnummern erhält er von ihm oder von der zuständigen Vertrauensperson.
- Eine Freigabe nach FR-005a erteilt ein einzelner Administrator; ein Vier-Augen-Prinzip gibt es nicht, weil eine Instanz oft nur einen Administrator hat. Ausgleich sind die erneute Anmeldung, die Anzeige der Zahlen vor der Freigabe, die Löschsperren und die Protokollierung.
- Der Betreiber hat Zugang zur Datenbank und könnte Löschsperren, Freigaben und Daten dort unmittelbar ändern. Er ist wie in 001 organisatorisch gebunden (Auftragsverarbeitung), nicht technisch beschränkt; die Anforderungen schützen gegen Fehler, Administratoren und eine übernommene Anwendung, nicht gegen den Betreiber.
- Der Verantwortliche führt außerhalb der Anwendung eine Liste der von ihm angewiesenen Löschsperren. Nach einer Wiederherstellung setzt der Administrator anhand dieser Liste fehlende Sperren neu (FR-016).
- Vergisst der Betreiber bei einer Wiederherstellung den vorgeschriebenen Schritt (FR-016), werden fällige Daten trotzdem beim nächsten Lauf erneut gelöscht, weil sich die Fälligkeit aus den Daten ergibt; gefährdet sind dann nur Löschsperren, die nach dem Sicherungszeitpunkt gesetzt wurden. Das Verfahren enthält deshalb eine Prüfliste.
- Mandate, die nach dem Sicherungszeitpunkt angelegt wurden, gehen bei einer Wiederherstellung wie jede andere Änderung verloren; ihre Nummern können erneut vergeben werden. FR-007 betrifft gelöschte Mandate. Das Wiederherstellungsverfahren weist die Vertrauenspersonen darauf hin.
- Einem Löschverlangen nach Art. 17 DSGVO steht bei archivierten Mandaten bis X+11 für die Angaben nach FR-002 die Aufbewahrungspflicht entgegen (Art. 17 Abs. 3 Buchst. b). Für nicht pflichtige Angaben eines archivierten Mandats vor X+4 bietet VERA keine vorzeitige Löschung; diese Lücke ist mit der Bestätigung nach P-12 zu bewerten.
- Bis zum eigenen Feature für die Löschung von Konten bleiben gesperrte Konten ausgeschiedener Vertrauenspersonen bestehen; sie haben keinen Zugriff auf Mandate (003 FR-006, FR-007).
- Der Export an die Finanzbehörde ist ein eigenes Feature. Bis zu seiner Inbetriebnahme schränkt VERA keine Mandate ein (FR-010a); eine Außenprüfung wird bis dahin über die Einsicht der zuständigen Vertrauensperson in das archivierte Mandat bedient. Ohne Übernahme eines Altbestands wird die erste Einschränkung frühestens am 1.1. des vierten Jahres nach dem ersten Vertragsende in VERA fällig.
- Die Anwendung versendet keine Nachrichten; die Vertrauensperson wird über Einschränkung und Löschung nicht eigens benachrichtigt. Die Datenschutzhinweise nennen die Fristen (FR-021).
- Nicht Teil dieses Features: der Export selbst, Löschverlangen einzelner Betroffener vor Fristablauf (Art. 17 DSGVO auf Antrag; bleiben ein Verfahren des Verantwortlichen außerhalb der Anwendung), eine Oberfläche zur Einsicht in Protokolle und Löschnachweise, die Löschung von Konten, Änderungen an den Fristen der Konto- und Sicherheitsdaten aus 002 und 003.
