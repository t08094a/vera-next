# Feature Specification: Export an die Finanzbehörde

**Feature Branch**: `005-export-finanzbehoerde`

**Created**: 2026-12-08

**Status**: Draft

**Input**: User description: "Export an die Finanzbehörde: Bei einer Außenprüfung kann die Finanzbehörde für die aufbewahrungspflichtigen Mandatsdaten Einsicht, maschinelle Auswertung oder Überlassung auf einem Datenträger verlangen (§ 147 Abs. 6 AO). VERA muss diese Daten dafür maschinell auswertbar ausgeben. Dazu gehören die aufbewahrungspflichtigen Angaben aller Mandate, auch archivierter und eingeschränkter, also Name und Anschrift des Versicherungsnehmers, Versicherungssummen, Mandatsnummer, Bankverbindung, „gültig ab“, Lastschrift und Beendigung, und die Aufzeichnungen zur Feuerschutzsteuer (§ 9 FeuerschStG). Mit dem Export kann die Einschränkung nach 004 FR-010a eingeschaltet werden. Offen und als Klärungsbedarf zu markieren: wer den Export auslöst (Administrator, Betreiber oder eigene Rolle; Administratoren sehen bisher keine Mandatsinhalte), das Format (CSV, Beschreibungsstandard der Finanzverwaltung mit index.xml oder anderes), der Umfang (alle Mandate, Zeitraum, Jahre der Vertragsenden), die Übergabe (Download, Datenträger, Verschlüsselung) und weitere Zwecke (z. B. eigener Export des Vereins)."

## Clarifications

### Session 2026-12-08

- Q: Wer darf einen Export auslösen? → A: Eine neue Rolle „Export“. Administratoren vergeben und entziehen sie und können sie selbst innehaben. Zur Kontrolle zeigt die Kontenübersicht der Verwaltung alle Konten mit ihren Rollen (003 FR-004), einschließlich „Export“ (FR-001, FR-018 bis FR-020).
- Q: Welchen Umfang hat ein Export? → A: Wählbar: alle Mandate, alle Mandate einer Vertrauensperson oder die Mandate eines Zeitraums (FR-007).
- Q: Welches Format hat der Export? → A: JSON, mit einer mitgelieferten maschinenlesbaren Beschreibung der Felder (FR-009).
- Q: Wie bekommt die Person mit der Rolle „Export“ den Schlüssel zur verschlüsselten Exportdatei? → A: VERA erzeugt ein zufälliges Passwort und zeigt es einmal getrennt von der Datei an; die Datei ist ein mit AES-256 (WinZip-AES) verschlüsseltes ZIP-Archiv, das sich ohne VERA mit verbreiteten frei verfügbaren Programmen wie 7-Zip öffnen lässt (FR-012).
- Q: Wie oft darf ein erzeugter Export innerhalb der Abholfrist heruntergeladen werden? → A: Beliebig oft innerhalb von 24 Stunden; jeder Download wird protokolliert (FR-013).
- Q: Sollen die übrigen Administratoren in der Verwaltung sehen, dass ein Export erzeugt wurde? → A: Nein; Exporte stehen nur in den Sicherheitsereignissen. Die Kontrolle erfolgt über die Rolle in der Kontenübersicht und die Auswertung der Protokolle (FR-011).
- Q: Welche Mandate gehören beim Umfang „Zeitraum“ in den Export? → A: Mandate, die an mindestens einem Tag des Zeitraums gültig waren, ab „gültig ab“ bis zum Vertragsende bzw. ohne Ende (FR-007).
- Q: Umfasst das Feature auch einen Export für den Verein selbst? → A: Ja, zusätzlich ein Vollexport aller noch vorhandenen Angaben einschließlich Kontaktdaten für einen Systemwechsel (User Story 6, FR-021 bis FR-024).
- Q: Soll der Vollexport sofort nutzbar sein, obwohl seine Rechtsgrundlage noch zu prüfen ist? → A: Nein; ein Schalter des Betreibers gibt ihn frei, standardmäßig aus (FR-025).
- Q: Braucht der Vollexport eine eigene Rolle? → A: Nein, dieselbe Rolle „Export“ (FR-021).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Datenüberlassung bei einer Außenprüfung (Priority: P1)

Die Finanzbehörde kündigt eine Außenprüfung an und verlangt die aufbewahrungspflichtigen
Mandatsdaten auf einem Datenträger zur maschinellen Auswertung (§ 147 Abs. 6 AO). Eine Person mit
der Rolle „Export“ wählt den Umfang (alle Mandate, die Mandate einer Vertrauensperson oder die
eines Zeitraums), erzeugt in VERA einen Export und übergibt ihn der Behörde. Der Export enthält
die aufbewahrungspflichtigen Angaben der betroffenen Mandate als JSON zusammen mit einer
maschinenlesbaren Beschreibung der Felder.

**Why this priority**: Ohne Export kann der Verein seiner Mitwirkungspflicht bei einer
Außenprüfung nicht nachkommen; der Export ist Voraussetzung für den Produktivbetrieb
(docs/data-retention.md, K2) und für die Einschränkung nach 004.

**Independent Test**: Mit Testdaten einen Export erzeugen und prüfen, dass jede Zeile einem
Mandat des Umfangs entspricht, alle aufbewahrungspflichtigen Felder vorhanden sind, keine nicht
pflichtigen Angaben enthalten sind und die Kontrollsummen stimmen.

**Acceptance Scenarios**:

1. **Given** aktive, gekündigte, archivierte, reduzierte und eingeschränkte Mandate, **When** die
   berechtigte Person einen Export für den gewählten Umfang erzeugt, **Then** enthält er je Mandat
   des Umfangs genau einen Datensatz mit Mandatsnummer, Name und Anschrift des
   Versicherungsnehmers, Versicherungssummen, „gültig ab“, Lastschrift, Bankverbindung und den
   Angaben zur Beendigung.
2. **Given** ein Mandat mit Kontaktdaten, Bemerkungen, „Mitglied seit“, „optierend“ und
   Aushändigungsdatum, **When** es exportiert wird, **Then** enthält der Export keine dieser
   Angaben.
3. **Given** ein vollständig gelöschtes Mandat (Grabstein) oder eine gelöschte Fehlanlage,
   **When** exportiert wird, **Then** erscheint es nicht im Export.
4. **Given** ein erzeugter Export, **When** die Behörde ihn maschinell einliest, **Then** sind
   Feldnamen, Datentypen und Bedeutung aus der mitgelieferten Beschreibung ersichtlich, der Export
   entspricht dieser Beschreibung, und Anzahl der Datensätze und Summe der Versicherungssummen
   stimmen mit den im Export angegebenen Kontrollsummen überein.
5. **Given** eine Person ohne die Rolle „Export“, auch ein Administrator ohne diese Rolle,
   **When** sie einen Export anfordern will, **Then** gibt es dafür keinen Weg; Versuche über die
   Schnittstelle werden abgewiesen und als Sicherheitsereignis protokolliert.
6. **Given** der Umfang „Mandate einer Vertrauensperson“, **When** exportiert wird, **Then**
   enthält der Export genau die Mandate, für die diese Person zuständig ist.
7. **Given** der Umfang „Zeitraum“, **When** exportiert wird, **Then** enthält der Export genau
   die Mandate, die an mindestens einem Tag des Zeitraums gültig waren (ab „gültig ab“ bis zum
   Vertragsende bzw. ohne Ende).

---

### User Story 2 - Verlauf der steuerrelevanten Angaben (Priority: P2)

Die Feuerschutzsteuer bemisst sich nach Versicherungssummen und Zeiträumen. Ändert eine
Vertrauensperson die Summen eines Mandats, braucht die Prüfung, welche Werte in welchem Zeitraum
galten. Der Export enthält daher neben dem aktuellen Stand den Verlauf der aufbewahrungspflichtigen
Angaben aus dem Änderungsprotokoll, mit Zeitpunkt jeder Änderung.

**Why this priority**: Der aktuelle Stand allein genügt für die meisten Prüfungen; der Verlauf
wird gebraucht, wenn Summen innerhalb des Prüfungszeitraums geändert wurden.

**Independent Test**: Ein Mandat anlegen, die Versicherungssummen zweimal ändern, exportieren
und prüfen, dass der Verlauf alle drei Stände mit Gültigkeitszeitpunkt enthält und keine Änderung
nicht pflichtiger Angaben.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit zwei Änderungen der Versicherungssummen, **When** exportiert wird,
   **Then** enthält der Verlauf je Änderung Zeitpunkt, Feld, alten und neuen Wert.
2. **Given** eine Änderung der Kontaktdaten oder Bemerkungen, **When** exportiert wird, **Then**
   erscheint sie nicht im Verlauf.
3. **Given** ein Mandat, dessen nicht pflichtige Angaben nach 004 schon gelöscht sind, **When**
   exportiert wird, **Then** ist der Verlauf der pflichtigen Angaben vollständig.

---

### User Story 3 - Schutz und Nachvollziehbarkeit des Exports (Priority: P1)

Der Export enthält Namen, Anschriften und Bankverbindungen aller betroffenen Versicherungsnehmer.
Jeder Export wird deshalb mit Person, Zeitpunkt, Umfang und Zahl der Datensätze protokolliert,
nie mit Inhalten. Die Datei ist verschlüsselt, steht nur kurz zum Abholen bereit und wird danach
in VERA nicht aufbewahrt. Der Verantwortliche kann jederzeit nachvollziehen, wer wann welchen
Umfang exportiert hat.

**Why this priority**: Ein Export bündelt die Daten aller Mandate; ein unbemerkter oder
ungeschützter Export wäre der schwerste denkbare Datenabfluss. Die Grundsätze aus 001 (nur
Zuständige sehen Mandate, vollständiges Protokoll) müssen auch hier gelten.

**Independent Test**: Einen Export erzeugen und prüfen, dass genau ein Sicherheitsereignis ohne
Inhalte entsteht, die Datei ohne das einmal angezeigte Passwort nicht lesbar ist, sich mit dem
Passwort in einem frei verfügbaren Programm öffnen lässt und nach Ablauf der Abholfrist nicht
mehr abgerufen werden kann.

**Acceptance Scenarios**:

1. **Given** ein erzeugter und zweimal heruntergeladener Export, **When** der Verantwortliche die
   Sicherheitsereignisse prüft, **Then** findet er die Erzeugung mit Person, Zeitpunkt, Umfang,
   Zahl der Datensätze und Prüfwert der Datei sowie beide Downloads mit Person und Zeitpunkt, aber
   keine Mandatsinhalte.
2. **Given** ein erzeugter Export, **When** jemand die Datei ohne das einmal angezeigte Passwort
   öffnet, **Then** sind die Inhalte nicht lesbar; mit dem Passwort öffnet sie ein frei
   verfügbares Programm wie 7-Zip ohne VERA.
3. **Given** ein Export, dessen Abholfrist abgelaufen ist, **When** er abgerufen werden soll,
   **Then** ist er nicht mehr vorhanden.
4. **Given** ein Export, **When** die technischen Protokolle und Ereignisse durchsucht werden,
   **Then** enthalten sie keine Mandatsinhalte.

---

### User Story 4 - Einschränkung einschalten (Priority: P2)

Solange es keinen Export gibt, bleiben fällige Einschränkungen nach 004 FR-010a ausgesetzt. Ist
der Export in Betrieb, kann der Betreiber die Einschränkung einschalten: Eingeschränkte Mandate
sehen Vertrauenspersonen dann nicht mehr, sie bleiben aber im Export enthalten.

**Why this priority**: Die Einschränkung ist eine Pflicht aus der DSGVO für Daten, die nur noch
wegen Aufbewahrungspflichten vorliegen; sie hängt am Export, ist aber nicht Teil seines Kerns.

**Independent Test**: Einschränkung einschalten, ein Mandat nach X+4 einschränken lassen und
prüfen, dass es für die Vertrauensperson nicht mehr erscheint, im Export aber enthalten ist.

**Acceptance Scenarios**:

1. **Given** ein eingeschränktes Mandat, **When** exportiert wird, **Then** ist es mit allen
   aufbewahrungspflichtigen Angaben enthalten.
2. **Given** ein eingeschränktes Mandat, **When** die zuständige Vertrauensperson ihre Liste
   öffnet, **Then** erscheint es nicht (004 FR-010).

---

### User Story 5 - Rolle „Export“ vergeben und kontrollieren (Priority: P1)

Ein Administrator gibt einer Person, etwa der Geschäftsführung, die Rolle „Export“ oder entzieht
sie wieder. Er kann sie auch selbst innehaben. Alle Administratoren sehen in der Kontenübersicht
jederzeit, welche Konten welche Rollen haben, und damit auch, wer exportieren darf.

**Why this priority**: Ohne Rolle kann niemand exportieren; die Rolle öffnet den Zugriff auf alle
Mandatsdaten und muss daher bewusst vergeben und jederzeit sichtbar sein.

**Independent Test**: Als Administrator einem Konto die Rolle „Export“ geben, prüfen, dass sie in
der Kontenübersicht erscheint und das Konto exportieren kann, die Rolle entziehen und prüfen, dass
der Export danach abgewiesen wird.

**Acceptance Scenarios**:

1. **Given** ein Administrator mit erneuter Anmeldung, **When** er einem freigeschalteten Konto
   die Rolle „Export“ gibt oder entzieht, **Then** ist die Änderung sofort wirksam und als
   Sicherheitsereignis mit handelndem Administrator, Konto und Rolle protokolliert.
2. **Given** ein Administrator, **When** er sich selbst die Rolle „Export“ gibt, **Then** ist das
   möglich und wie jede Rollenänderung protokolliert und in der Kontenübersicht sichtbar.
3. **Given** die Kontenübersicht, **When** ein Administrator sie öffnet, **Then** sieht er für
   jedes Konto alle Rollen, einschließlich „Export“.
4. **Given** eine Person ohne Rolle Administrator, **When** sie eine Rolle vergeben will,
   **Then** wird der Versuch abgewiesen und protokolliert.

---

### User Story 6 - Vollexport für einen Systemwechsel (Priority: P3)

Wechselt der Verein später von VERA zu einem anderen System, braucht er alle noch vorhandenen
Daten der Mandate in maschinenlesbarer Form. Eine Person mit der Rolle „Export“ erzeugt dafür
einen Vollexport: alle Mandate mit allen Angaben, die VERA noch hält, einschließlich Kontaktdaten,
Bemerkungen und Zuständigkeit, dazu das Änderungsprotokoll.

**Why this priority**: Ein Systemwechsel ist selten und nicht absehbar; der Export für die
Finanzbehörde ist dringender. Ohne Vollexport wäre der Verein aber an VERA gebunden.

**Independent Test**: Mit Testdaten einen Vollexport erzeugen und prüfen, dass jedes noch
vorhandene Mandat mit allen gespeicherten Angaben und seinem Änderungsprotokoll enthalten ist,
bereits gelöschte Angaben fehlen und die Datei wie der Export für die Finanzbehörde geschützt ist.

**Acceptance Scenarios**:

1. **Given** aktive, gekündigte, archivierte, reduzierte und eingeschränkte Mandate, **When** ein
   Vollexport erzeugt wird, **Then** enthält er je Mandat alle noch gespeicherten Angaben
   einschließlich Kontaktdaten, Bemerkungen, „Mitglied seit“, „optierend“, Aushändigung und
   Benutzerkennung der zuständigen Vertrauensperson.
2. **Given** ein Mandat, dessen nicht pflichtige Angaben nach 004 gelöscht sind, **When** ein
   Vollexport erzeugt wird, **Then** fehlen diese Angaben auch dort; der Export stellt nichts
   Gelöschtes wieder her.
3. **Given** ein Vollexport, **When** der Verantwortliche die Sicherheitsereignisse prüft,
   **Then** ist er als Vollexport von einem Export für die Finanzbehörde unterscheidbar.
4. **Given** der Vollexport ist vom Betreiber nicht freigegeben, **When** eine Person mit der
   Rolle „Export“ ihn anfordern will, **Then** bietet die Oberfläche ihn nicht an, und eine
   Anfrage über die Schnittstelle wird abgewiesen und protokolliert.

---

### Edge Cases

- **Mandat mit Löschsperre**: Es wird exportiert wie jedes andere; eine Sperre verhindert nur die
  Löschung.
- **Mandat wird während des Exports geändert, archiviert, eingeschränkt oder gelöscht**: Der
  Export zeigt für jedes Mandat einen in sich stimmigen Stand, entweder vor oder nach dem Vorgang.
- **Wiederherstellung läuft (004 FR-016)**: Ein Export ist erst möglich, wenn die fälligen
  Löschungen nachgeholt sind, damit er keine Daten enthält, deren Frist abgelaufen ist.
- **Leerer Umfang**: Enthält der gewählte Umfang kein Mandat, entsteht ein gültiger Export mit
  null Datensätzen und Kontrollsumme null.
- **Sonderzeichen**: Umlaute, ß, Anführungszeichen und Steuerzeichen in Namen und Anschriften
  werden so ausgegeben, dass der Export gültiges JSON bleibt und die Zeichen unverändert
  ankommen.
- **Vertrauensperson ohne Mandate oder mit gesperrtem Konto**: Der Umfang „Mandate einer
  Vertrauensperson“ ist für jedes Konto mit der Rolle Vertrauensperson wählbar, auch für gesperrte;
  ohne Mandate entsteht ein Export mit null Datensätzen.
- **Rolle während eines Exports entzogen**: Ein laufender Export wird noch fertig erzeugt, aber
  nur abrufbar, solange die Person die Rolle hat.
- **Abbruch**: Bricht die Erzeugung ab, bleibt keine Teildatei abrufbar.
- **Gleichzeitige Exporte**: Höchstens ein Export wird gleichzeitig erzeugt; ein zweiter Auftrag
  wird abgewiesen, bis der erste fertig ist.
- **Passwort verloren**: Geht das einmal angezeigte Passwort verloren, wird ein neuer Export
  erzeugt; der alte ist nicht mehr zu öffnen.

## Requirements *(mandatory)*

### Functional Requirements

#### Berechtigung

- **FR-001**: Einen Export DÜRFEN ausschließlich angemeldete Benutzer mit der neuen Rolle „Export“ auslösen und abrufen. Die Rolle berechtigt nur dazu; sie gewährt keinen Zugang zu einzelnen Mandaten in der Oberfläche. Die Rolle Administrator allein berechtigt nicht zum Export. Jeder Export verlangt eine erneute Anmeldung mit beiden Faktoren, die höchstens 5 Minuten zurückliegt (wie 003). Das Wartungswerkzeug bietet keinen Export.
- **FR-002**: Vertrauenspersonen DÜRFEN keinen Export auslösen; ihre Mandate sehen sie wie bisher nur einzeln (001).

#### Inhalt

- **FR-003**: Der Export für die Finanzbehörde MUSS je Mandat des Umfangs genau einen Datensatz mit den aufbewahrungspflichtigen Angaben nach 004 FR-002 enthalten: Mandatsnummer, Name und Anschrift des Versicherungsnehmers, Versicherungssummen je Art und Gesamtsumme, „gültig ab“, Lastschrift ja/nein, Kontoinhaber und IBAN, Status sowie Art und Datum der Beendigung. Seit 020: mit dem Versicherungsschein, der am Tag des Exports gilt, und den abgeschlossenen Versionen; Mandate ohne geltende Version fehlen (020 FR-015, FR-018). Seit 028: der Name als Firma, Vorname und Nachname einzeln, Formatversion 2 ([028 FR-025](../028-mandatsliste-filtern/spec.md#fr-025)).
- **FR-004**: Der Export für die Finanzbehörde DARF keine nicht pflichtigen Angaben nach 004 FR-003 enthalten (Kontaktdaten, Bemerkungen, „Mitglied seit“, „optierend“, Aushändigung) und keine Angaben zur zuständigen Vertrauensperson.
- **FR-005**: Der Export MUSS archivierte, reduzierte, eingeschränkte und gesperrte Mandate einschließen, aber keine vollständig gelöschten Mandate (Grabsteine) und keine Fehlanlagen oder widersprochenen Mandate.
- **FR-006**: Der Export für die Finanzbehörde MUSS den Verlauf der aufbewahrungspflichtigen Angaben aus dem Änderungsprotokoll enthalten: je Änderung Mandatsnummer, Zeitpunkt, Vorgang, Feld, alter und neuer Wert. Änderungen nicht pflichtiger Angaben DÜRFEN nicht enthalten sein. Der Verlauf enthält auch frühere Anschriften und Bankverbindungen, weil Änderungen an Aufzeichnungen nachvollziehbar bleiben müssen (§ 146 Abs. 4 AO).
- **FR-007**: Der Umfang eines Exports MUSS wählbar sein als (a) alle Mandate, (b) alle Mandate einer Vertrauensperson oder (c) alle Mandate eines Zeitraums, das heißt Mandate, die an mindestens einem Tag zwischen Anfangs- und Enddatum gültig waren (ab „gültig ab“ bis zum Vertragsende bzw. ohne Ende). Der gewählte Umfang MUSS im Export und im Sicherheitsereignis angegeben werden; bei (b) mit der Benutzerkennung der Vertrauensperson. Für (b) sieht die Person mit der Rolle „Export“ die Benutzerkennungen aller Konten mit der Rolle Vertrauensperson, ohne weitere Kontodaten. Der Verlauf nach FR-006 umfasst bei (c) die Änderungen bis zum Ende des Zeitraums.
- **FR-008**: Jeder Export MUSS Kontrollsummen enthalten: Zahl der Datensätze, Zahl der Verlaufseinträge, Summe der Versicherungssummen.

#### Format

- **FR-009**: Der Export MUSS maschinell auswertbar sein (§ 147 Abs. 2 Nr. 2 AO) und als JSON in UTF-8 ausgegeben werden. Er MUSS eine maschinenlesbare Beschreibung mitliefern, die je Feld Name, Datentyp, Pflicht und Bedeutung nennt, und der Export MUSS dieser Beschreibung entsprechen.
- **FR-010**: Beträge MÜSSEN ohne Rundung als Dezimalwerte mit zwei Nachkommastellen, Datumsangaben im Format JJJJ-MM-TT und Zeitpunkte mit Zeitzone ausgegeben werden; die Beschreibung nennt diese Regeln.

#### Schutz und Protokollierung

- **FR-011**: Jeder Export und jeder abgewiesene Versuch MUSS als Sicherheitsereignis protokolliert werden: auslösende Person, Zeitpunkt, Umfang, Zahl der Datensätze und ein Prüfwert der Datei, ohne Mandatsinhalte. Eine eigene Liste der Exporte in der Verwaltung gibt es nicht; die Kontrolle erfolgt über die Rolle „Export“ in der Kontenübersicht (FR-019) und die Auswertung der Sicherheitsereignisse im Verfahren zur Protokollauswertung (production-readiness P-17), in das die Ereignisse zu Exporten und zur Rolle „Export“ aufzunehmen sind.
- **FR-012**: Die Exportdatei MUSS ein mit AES-256 nach dem WinZip-AES-Verfahren verschlüsseltes ZIP-Archiv sein, das JSON, Feldbeschreibung und eine kurze Anleitung zum Öffnen enthält und sich ohne VERA mit verbreiteten frei verfügbaren Programmen (z. B. 7-Zip) öffnen lässt. Das schwache ZIP-Verfahren „ZipCrypto“ DARF nicht verwendet werden. Das Passwort MUSS VERA zufällig mit mindestens 20 Zeichen erzeugen und der auslösenden Person genau einmal, getrennt vom Download der Datei, anzeigen; es DARF nicht gespeichert, protokolliert oder erneut angezeigt werden.
- **FR-013**: Ein Export MUSS nach seiner Erzeugung höchstens 24 Stunden abrufbar sein und danach aus VERA entfernt werden; Sicherungen enthalten ihn nicht. Innerhalb dieser Frist DARF die auslösende Person ihn beliebig oft herunterladen; jeder Download MUSS als Sicherheitsereignis mit Person, Zeitpunkt und Export protokolliert werden, ohne Inhalte. Andere Personen, auch mit der Rolle „Export“, DÜRFEN ihn nicht abrufen.
- **FR-014**: Mandatsinhalte DÜRFEN weder in technischen Protokollen noch in Sicherheitsereignissen, Fehlermeldungen oder Dateinamen erscheinen.
- **FR-015**: Höchstens ein Export DARF in der ganzen Instanz gleichzeitig erzeugt werden, und je Person höchstens 10 je Kalendertag. Während einer Wiederherstellung (004 FR-016) sind weder Erzeugen noch Herunterladen möglich. Ein Neustart der Anwendung beendet alle Exporte: laufende werden als fehlgeschlagen, bereitliegende als abgelaufen behandelt und ihre Dateien gelöscht; das gilt damit auch für Exporte von vor einer Wiederherstellung.

#### Vollexport für einen Systemwechsel

- **FR-021**: Personen mit der Rolle „Export“ MÜSSEN statt eines Exports für die Finanzbehörde einen Vollexport erzeugen können. Er umfasst immer alle Mandate, die nicht vollständig gelöscht, keine Fehlanlagen und nicht widersprochen sind, mit allen noch gespeicherten Angaben einschließlich der nicht pflichtigen und der Benutzerkennung der zuständigen Vertrauensperson, sowie das Änderungsprotokoll dieser Mandate mit allen noch vorhandenen Werten.
- **FR-022**: Der Vollexport DARF keine Angaben enthalten, die nach 004 bereits gelöscht sind, und keine Zugangsdaten, Rollen oder sonstigen Kontodaten außer der Benutzerkennung. Verlaufseinträge, deren Werte nach 004 entfernt sind, entfallen.
- **FR-023**: Für den Vollexport gelten Format, Beschreibung, Verschlüsselung, Passwort, Abholfrist, Protokollierung und Ausschlüsse wie beim Export für die Finanzbehörde (FR-008 bis FR-015); das Sicherheitsereignis MUSS die Art „Vollexport“ nennen.
- **FR-024**: Vor dem Erzeugen eines Vollexports MUSS VERA den Zweck „Systemwechsel“ anzeigen und eine Bestätigung verlangen, dass der Export nur dafür verwendet wird.
- **FR-025**: Der Vollexport MUSS standardmäßig ausgeschaltet sein und DARF erst angeboten werden, wenn der Betreiber ihn auf Anweisung des Verantwortlichen einschaltet, nachdem dieser die Rechtsgrundlage geprüft hat. Ausgeschaltet wird eine Anfrage abgewiesen und als Sicherheitsereignis protokolliert.

#### Rolle „Export“

- **FR-018**: Ausschließlich Administratoren DÜRFEN die Rolle „Export“ an freigeschaltete Konten vergeben und entziehen, auch an das eigene Konto; am eigenen Konto bleibt jede andere Rollenänderung verboten (002). Jede Änderung verlangt eine erneute Anmeldung (höchstens 5 Minuten) und MUSS als Sicherheitsereignis mit handelndem Administrator, Konto und Rolle protokolliert werden; abgewiesene Versuche (fehlende Rolle, fehlende erneute Anmeldung, unzulässige Änderung am eigenen Konto) ebenso. Ein Konto KANN die Rolle „Export“ zusätzlich zu anderen Rollen haben oder als einzige Rolle; ein Konto nur mit „Export“ sieht nur die Seite für Exporte und sein Konto.
- **FR-019**: Die Kontenübersicht der Verwaltung (003 FR-004) MUSS für jedes Konto alle Rollen einschließlich „Export“ zeigen, damit Administratoren jederzeit sehen, wer exportieren darf.
- **FR-020**: Wird die Rolle entzogen oder das Konto gesperrt, DARF die Person keinen Export mehr auslösen oder abrufen; das gilt ab der nächsten Anfrage.

#### Zusammenspiel mit 004

- **FR-016**: Eingeschränkte Mandate MÜSSEN über den Export vollständig zugänglich bleiben (004 FR-010). Mit diesem Feature gilt der Export als in Betrieb im Sinne von 004 FR-010a; das Einschalten der Einschränkung bleibt eine Entscheidung des Betreibers.
- **FR-017**: Der Export DARF keine Daten verändern; Fristen, Löschsperren und Löschungen nach 004 bleiben unberührt.

### Key Entities *(include if feature involves data)*

- **Export**: ein erzeugter Auszug, entweder für die Finanzbehörde oder als Vollexport für einen Systemwechsel; Art, Umfang, Zeitpunkt, auslösende Person, Zahl der Datensätze, Kontrollsummen, Prüfwert, Ablauf der Abholfrist; die Datei selbst nur bis zum Abruf bzw. Ablauf.
- **Mandatsdatensatz**: aufbewahrungspflichtige Angaben eines Mandats zum Zeitpunkt des Exports.
- **Verlaufseintrag**: eine Änderung einer aufbewahrungspflichtigen Angabe mit Zeitpunkt, Feld, altem und neuem Wert.
- **Feldbeschreibung**: maschinenlesbare Beschreibung des JSON: Name, Datentyp, Pflicht und Bedeutung jedes Feldes, Format von Beträgen und Daten.
- **Rolle „Export“**: Berechtigung eines Kontos, Exporte auszulösen und abzurufen; vergeben von Administratoren, sichtbar in der Kontenübersicht.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein Export von 10.000 Mandaten mit je etwa 20 Verlaufseinträgen ist innerhalb von 10 Minuten abrufbar; die Grenze aus 001 SC-004 (95 % der Aufrufe innerhalb von 2 Sekunden) wird währenddessen eingehalten.
- **SC-002**: In 100 % der Testexporte stimmen Zahl der Datensätze und Summe der Versicherungssummen mit dem Bestand des Umfangs überein.
- **SC-003**: Kein Testexport enthält eine nicht pflichtige Angabe oder ein Mandat außerhalb des Umfangs; kein Protokoll und kein Ereignis enthält einen Mandatsinhalt (Markerwert-Test).
- **SC-004**: Jeder Testexport entspricht in 100 % der Fälle seiner mitgelieferten Beschreibung, und seine Mandatsliste lässt sich ohne manuelle Nacharbeit in eine Tabelle mit einer Zeile je Mandat und festen Spalten nach der Beschreibung überführen.
- **SC-005**: 100 % der Exporte, der abgewiesenen Versuche und der Änderungen der Rolle „Export“ sind als Sicherheitsereignis mit Person, Zeitpunkt und Umfang bzw. Rolle nachvollziehbar.
- **SC-006**: Ein Vollexport von Testdaten enthält in 100 % der Fälle jedes noch vorhandene Mandat mit allen gespeicherten Angaben und keine nach 004 gelöschte Angabe.

## Assumptions

- Beitrag (Versicherungsentgelt) und Steuerbetrag werden in VERA nicht geführt, sondern in der
  Buchhaltung des Vereins; der Export liefert die Angaben, die VERA dafür hält (Versicherungssummen
  und Zeiträume). Ob die Prüfung weitere Aufzeichnungen nach § 9 FeuerschStG verlangt, bestätigt
  die Steuerberatung (P-12).
- Unmittelbarer Datenzugriff der Prüfer auf VERA (Einsicht am System, § 147 Abs. 6 Satz 1 AO) ist
  nicht vorgesehen; Einsicht und mittelbarer Zugriff erfolgen über den Export auf einem Rechner des
  Vereins.
- Übergabe als Datei zum einmaligen Herunterladen; die auslösende Person bringt sie auf den
  Datenträger, den die Behörde verlangt. Ob ein anderer Weg nötig ist, klärt `/speckit-clarify`.
- Die Sicherheitsereignisse zu Exporten bleiben wie alle anderen 2 Jahre erhalten (004 FR-013); das genügt für die Rechenschaft über Exporte, weil Missbrauch im Verfahren zur Protokollauswertung (P-17) zeitnah auffallen soll.
- Was nach einem Systemwechsel mit den Daten in VERA geschieht, regelt ein eigenes Verfahren zur Stilllegung; bis dahin gelten die Lösch- und Aufbewahrungsregeln aus 004 unverändert.
- Ein eigener Export des Vereins für laufende Zwecke wie die Beitragsabrechnung gehört nicht zu
  diesem Feature; der Vollexport dient nur dem Systemwechsel. Seine Rechtsgrundlage und den
  Eintrag im Verzeichnis der Verarbeitungstätigkeiten klärt der Verantwortliche mit dem
  Datenschutz.
- JSON ist kein Format des Beschreibungsstandards der Finanzverwaltung (CSV mit `index.xml`). Es
  wird angenommen, dass die prüfende Behörde JSON mit der mitgelieferten Beschreibung annimmt;
  verlangt sie ein anderes Format, ist das eine spätere Erweiterung. Die Annahme bestätigt die
  Steuerberatung (P-12).
- Mandatsinhalte liegen verschlüsselt vor (ADR 0005); der Export entschlüsselt sie nur für die
  Erzeugung der Datei.
- Die Mandatsnummer ist die Versicherungsscheinnummer im Sinne von § 9 FeuerschStG
  (docs/data-retention.md).
