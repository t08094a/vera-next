# Feature Specification: SEPA-Einzugsdatei für den Jahresbeitrag

**Feature Branch**: `009-sepa-einzug`

**Created**: 2026-12-10

**Status**: Draft

**Input**: User description: "Für den Jahresabschluss soll es durch die Geschäftsstelle bzw. den
Geschäftsführer möglich sein, eine SEPA-Einzugsdatei zu erzeugen. Die aktuell gültigen Versionen
werden angezeigt. Es kann mit jeweils einer gültigen Version eine Einzugsdatei erzeugt werden.
Diese basiert, vom Betrag her, auf der Höhe der Versicherungssumme, aufgerundet auf volle
Tausender, multipliziert mit der Versicherungsprämie, die die Vorstandschaft jährlich festlegt.
Aktuell 60 Cent je 1000 €."

## Ausgangslage

- Ein Mandat hat eine Einzugsermächtigung (Ja/Nein) und nur dann eine Bankverbindung aus
  Kontoinhaber und IBAN (001 FR-070); die IBAN wird seit 007 geprüft, die Bank und ihr BIC
  werden für deutsche IBANs aus dem Bankleitzahlenverzeichnis angezeigt, aber nicht gespeichert.
- Die „Gesamte Versicherungssumme neu“ berechnet der Server als Summe der neun
  Versicherungssummen (001 FR-018).
- Eine Mandatsreferenz und ein Unterschriftsdatum der Einzugsermächtigung gibt es bisher nicht.
- Mandatsinhalte sehen bisher nur die zuständige Vertrauensperson und, als Datei, die Rolle
  „Export“ (005). Administratoren sehen keine Mandatsinhalte.
- Den Beitrag zieht der Verein jedes Jahr im Dezember für das laufende Wirtschaftsjahr ein.

## Fachlicher Hintergrund (Kurzfassung, Belege in research.md)

- Banken in Deutschland nehmen SEPA-Lastschriften als XML-Datei im Format ISO 20022
  „pain.008“ an. Welche Formatversionen gelten, legt die Deutsche Kreditwirtschaft im
  DFÜ-Abkommen (Anlage 3) jeweils für einen Zeitraum fest; mehrere Versionen gelten oft
  nebeneinander. Heute gilt pain.008.001.08; pain.008.001.02 nehmen viele Banken seit
  14./15.11.2026 nicht mehr an, die Deutsche Kreditwirtschaft hat das allgemeine Ende aber
  ausgesetzt.
- Für jede Lastschrift braucht die Datei die Gläubiger-Identifikationsnummer des Vereins, die
  Mandatsreferenz und das Datum der Unterschrift des Mandats, Name und IBAN des Zahlers, Betrag,
  Fälligkeitstag und Verwendungszweck. Seit November 2016 darf auch eine Erstlastschrift als
  Folgelastschrift (RCUR) eingereicht werden; Vorlauf ist ein Bankarbeitstag.

## Clarifications

### Session 2026-12-10

- Q: Wie hoch ist die Prämie? → A (Jochen): 0,6 Promille, also 60 Cent je 1.000 € (aufgerundete)
  Versicherungssumme.
- Q: Was ist das Wirtschaftsjahr? → A (Jochen): „Unser Wirtschaftsjahr ist immer vom 01.01. bis
  31.12. Das soll in den Einstellungen separat hinterlegt werden können.“ (FR-003)
- Q: Wann wird eingezogen? → A (Jochen): „Wir ziehen den Mitgliedsbeitrag jedes Jahr im
  Dezember ein. D. h. die SEPA-Datei wird im Dezember erzeugt, und der Mitgliedsbeitrag wird für
  das laufende Wirtschaftsjahr eingezogen. D. h. die SEPA-Datei muss auch für das jeweilige
  Wirtschaftsjahr gültig sein.“
- Q: Was sind die „aktuell gültigen Versionen“? → A (Jochen): Je Wirtschaftsjahr kann es mehrere
  gültige SEPA-Versionen geben; gemeint sind die Formatversionen der Lastschriftdatei (pain.008),
  die die Banken für einen Zeitraum annehmen. VERA zeigt die gültigen an, man wählt eine.
  (FR-010, FR-011)
- Q: Wie viele Versionen werden angezeigt? → A (Jochen, 2026-12-11): „Zeige maximal die 2
  neuesten Versionen an.“ (FR-012)
- Q: Wer darf die Einzugsdatei erzeugen? → A (Jochen): Eine neue Rolle „Lastschrift“, die
  Administratoren vergeben; sie erlaubt nur die Einzugsdatei, keinen Mandatszugriff in der
  Oberfläche. (FR-001)
- Q: Welche Versicherungssumme zählt bei Mandaten, die sich im Jahr geändert haben? → A (Jochen):
  Der Stand am Tag der Erzeugung, voller Jahresbeitrag, kein Teilbetrag. (FR-013)
- Q: Welche Mandate kommen in die Datei? → A (Jochen): Alle Mandate mit Einzugsermächtigung,
  deren Vertrag am Erzeugungstag läuft; Mandate ohne Einzugsermächtigung kommen auf eine eigene
  Liste mit Betrag für die Rechnung. (FR-012, FR-016)
- Q: Woher kommen Mandatsreferenz und Unterschriftsdatum? → A (Jochen): Mandatsreferenz ist die
  Mandatsnummer, Unterschriftsdatum ist „gültig ab“; keine neuen Felder im Mandat. (FR-014)
- Q: Wer pflegt Prämiensatz, Wirtschaftsjahr und Gläubigerdaten? → A (Jochen): Administratoren;
  die Rolle „Lastschrift“ erzeugt nur die Datei (Vier-Augen-Prinzip). (FR-002 bis FR-005)
- Q: Was passiert, wenn für ein Wirtschaftsjahr schon eine Datei erzeugt wurde? → A (Jochen):
  Erneut möglich mit Warnhinweis: VERA zeigt, wann und von wem schon erzeugt wurde, und verlangt
  eine ausdrückliche Bestätigung. (FR-018)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Einzugsdatei für das laufende Wirtschaftsjahr erzeugen (Priority: P1)

Im Dezember öffnet der Geschäftsführer mit der Rolle „Lastschrift“ die Seite „Beitragseinzug“.
VERA zeigt das laufende Wirtschaftsjahr, den dafür geltenden Prämiensatz, die Gläubigerdaten
des Vereins und die für das Wirtschaftsjahr gültigen Formatversionen. Er wählt eine
Formatversion und den Fälligkeitstag, sieht eine Vorschau mit Zahl der Lastschriften und
Gesamtbetrag, meldet sich zur Bestätigung erneut an und lädt die Datei herunter. Die Datei lädt
er im Online-Banking des Vereins hoch.

**Why this priority**: Das ist der Wunsch; ohne die Datei muss der Einzug von Hand oder in einem
anderen Programm vorbereitet werden.

**Independent Test**: Mit Testmandaten (mit und ohne Einzugsermächtigung, verschiedene Summen)
eine Datei erzeugen, gegen das XML-Schema der gewählten Version prüfen und Beträge, Referenzen und
Summen von Hand nachrechnen.

**Acceptance Scenarios**:

1. **Given** ein Konto mit der Rolle „Lastschrift“, Prämiensatz 0,6 ‰ für das Wirtschaftsjahr
   und ein laufendes Mandat mit Einzugsermächtigung und Gesamtsumme neu 123.456,78 €,
   **When** die Datei erzeugt wird, **Then** enthält sie für dieses Mandat 74,40 €
   (124.000 € × 0,6 ‰), Mandatsreferenz = Mandatsnummer, Unterschriftsdatum = „gültig ab“,
   Name des Kontoinhabers und IBAN.
2. **Given** die Seite „Beitragseinzug“, **Then** sind nur die Formatversionen wählbar, die an
   mindestens einem Tag des Wirtschaftsjahres gelten und heute noch gelten, höchstens die zwei
   neuesten.
3. **Given** eine Vorschau, **When** der Geschäftsführer bestätigt, **Then** verlangt VERA eine
   erneute Anmeldung mit beiden Faktoren (höchstens 5 Minuten alt) und liefert die Datei danach
   sofort zum Download.
4. **Given** eine erzeugte Datei, **Then** ist die Erzeugung als Sicherheitsereignis mit
   Person, Zeitpunkt, Wirtschaftsjahr, Formatversion, Fälligkeitstag, Zahl der Lastschriften,
   Gesamtbetrag und Prüfwert der Datei protokolliert, ohne IBANs oder Namen.
5. **Given** ein Konto ohne die Rolle „Lastschrift“, auch ein Administrator, **When** es die
   Seite oder die Schnittstelle aufruft, **Then** wird der Zugriff verweigert und protokolliert.

---

### User Story 2 - Liste der Mandate ohne Einzugsermächtigung (Priority: P1)

Zusammen mit der Datei bekommt der Geschäftsführer eine Liste aller laufenden Mandate ohne
Einzugsermächtigung mit Mandatsnummer, Versicherungsnehmer, Anschrift, Gesamtsumme und Beitrag,
damit die Geschäftsstelle ihnen eine Rechnung schickt. Die Liste kann er drucken oder als PDF
sichern.

**Why this priority**: Ohne Liste gingen Beiträge der Mitglieder ohne Lastschrift verloren.

**Independent Test**: Mandate ohne Einzugsermächtigung anlegen, Datei erzeugen, Liste mit den
erwarteten Beträgen vergleichen, Druckbild prüfen.

**Acceptance Scenarios**:

1. **Given** zwei laufende Mandate ohne Einzugsermächtigung, **When** die Datei erzeugt wird,
   **Then** stehen beide mit Beitrag auf der Liste und nicht in der Datei.
2. **Given** die Liste, **When** „Drucken / als PDF sichern“ gewählt wird, **Then** öffnet
   sich der Druckdialog des Browsers; das Druckbild enthält keine IBAN und keine Bemerkungen.
3. **Given** ein laufendes Mandat mit Einzugsermächtigung, dessen Bankverbindung unvollständig
   oder ungültig ist (Altdaten), **Then** steht es mit Grund auf der Liste statt in der Datei.

---

### User Story 3 - Prämiensatz, Wirtschaftsjahr und Gläubigerdaten pflegen (Priority: P1)

Ein Administrator trägt unter „Verwaltung → Beitragseinzug“ den Beginn des Wirtschaftsjahres
(Tag und Monat), die Prämiensätze mit Zeiträumen, die Gläubiger-Identifikationsnummer, den
Namen des Vereins als Zahlungsempfänger, das Vereinskonto (IBAN) und den Text des
Verwendungszwecks ein. Er kann außerdem für jede von VERA unterstützte Formatversion festlegen,
ab wann und bis wann sie gilt.

**Why this priority**: Ohne diese Angaben lässt sich keine Datei erzeugen.

**Independent Test**: Als Administrator die Einstellungen setzen, ändern, ungültige Werte
(falsche Gläubiger-ID, überlappende Zeiträume) eingeben und die Abweisung prüfen; den Verlauf
prüfen.

**Acceptance Scenarios**:

1. **Given** ein Administrator, **When** er eine Gläubiger-ID mit falscher Prüfziffer
   speichert, **Then** wird sie mit Hinweis abgewiesen.
2. **Given** ein Prämiensatz 0,6 ‰ ab 01.01.2026 ohne Ende, **When** ein zweiter Satz ab
   01.01.2027 eingetragen wird, ohne den ersten zu beenden, **Then** wird die Überschneidung
   abgewiesen.
3. **Given** eine Änderung, **Then** steht sie mit altem und neuem Stand im Änderungsverlauf der
   Organisation und als Sicherheitsereignis im Protokoll; eine erneute Anmeldung war nötig.
4. **Given** ein Konto mit der Rolle „Lastschrift“ ohne Rolle Administrator, **Then** kann es
   die Einstellungen lesen, aber nicht ändern.

---

### User Story 4 - Rolle „Lastschrift“ vergeben (Priority: P1)

Ein Administrator gibt dem Geschäftsführer die Rolle „Lastschrift“ oder entzieht sie; die
Kontenübersicht zeigt sie wie die übrigen Rollen.

**Independent Test**: Rolle vergeben, Seite „Beitragseinzug“ wird erreichbar; Rolle entziehen,
Seite und Schnittstelle sind gesperrt.

**Acceptance Scenarios**:

1. **Given** ein Administrator, **When** er die Rolle vergibt oder entzieht, **Then** wirkt das
   sofort und ist als Sicherheitsereignis protokolliert (wie 005 FR-018 bis FR-020).
2. **Given** ein Administrator, **When** er sich die Rolle selbst gibt, **Then** ist das
   möglich, protokolliert und in der Kontenübersicht sichtbar.

---

### User Story 5 - Zweite Datei für dasselbe Wirtschaftsjahr (Priority: P2)

Die Bank hat die Datei abgelehnt oder es fehlte ein Mandat. Der Geschäftsführer erzeugt erneut
eine Datei. VERA warnt, dass für dieses Wirtschaftsjahr schon Dateien erzeugt wurden, nennt
Zeitpunkt, Person, Formatversion, Zahl der Lastschriften und Gesamtbetrag jeder früheren Datei
und verlangt eine ausdrückliche Bestätigung, dass keine doppelte Abbuchung entsteht.

**Acceptance Scenarios**:

1. **Given** eine frühere Datei für 2026, **When** eine neue erzeugt werden soll, **Then**
   erscheint die Warnung mit den Angaben; ohne Bestätigung entsteht keine Datei.
2. **Given** die Bestätigung, **Then** wird sie im Sicherheitsereignis vermerkt.

---

### Edge Cases

- Gesamtsumme neu ist schon ein voller Tausender (z. B. 50.000,00 €): kein Aufrunden, Beitrag
  30,00 €. Gesamtsumme 0,00 €: Beitrag 0,00 €; das Mandat steht mit Grund auf der Liste, nicht
  in der Datei (Lastschriften über 0 € sind unzulässig).
- Beitrag: kaufmännisch auf volle Cent gerundet, ohne Gleitkommarechnung.
- Für das Wirtschaftsjahr gilt kein Prämiensatz, keine Formatversion oder die Gläubigerdaten
  fehlen: VERA sagt, was fehlt und wer es nachtragen kann; keine Datei.
- Mandat beginnt nach dem Erzeugungstag („gültig ab“ in der Zukunft): läuft noch nicht, nicht
  in Datei und nicht auf der Liste.
- Mandat ist gekündigt, Vertragsende liegt am oder nach dem Erzeugungstag: läuft, wird
  eingezogen. Vertragsende vor dem Erzeugungstag: nicht enthalten.
- Archivierte, eingeschränkte (004), reduzierte, gelöschte und widersprochene Mandate sind nie
  enthalten.
- Name des Kontoinhabers enthält Zeichen außerhalb des SEPA-Zeichensatzes (z. B. „ß“, „ä“):
  VERA wandelt sie nach den Regeln der Deutschen Kreditwirtschaft um (ä → ae, ß → ss usw.);
  länger als 70 Zeichen wird gekürzt. Beides wird in der Vorschau gezählt.
- Fälligkeitstag kein TARGET2-Geschäftstag oder zu früh: abgewiesen mit dem nächsten möglichen
  Tag.
- Rolle wird während der Erzeugung entzogen: die Datei wird nicht ausgeliefert.
- Ein Konto hat sowohl „Lastschrift“ als auch „Administrator“: zulässig, beide Rechte gelten;
  das Vier-Augen-Prinzip ist dann organisatorisch zu sichern (Hinweis in der Verwaltung).

## Requirements *(mandatory)*

### Functional Requirements

#### Rolle und Zugriff

- **FR-001**: Es MUSS eine neue Rolle „Lastschrift“ geben. Administratoren vergeben und entziehen
  sie wie die Rolle „Export“ (005 FR-018 bis FR-020), auch sich selbst; die Kontenübersicht
  zeigt sie. Die Rolle berechtigt nur zum Lesen der Einstellungen nach FR-002 bis FR-005, zur
  Vorschau und zur Erzeugung der Einzugsdatei samt Liste; sie gewährt keinen Zugang zu einzelnen
  Mandaten in der Oberfläche. Die Rolle Administrator allein berechtigt nicht zur Erzeugung.
  Jede Funktion prüft das unabhängig von der Oberfläche; abgewiesene Zugriffe werden
  protokolliert.

#### Einstellungen (nur Administratoren ändern)

- **FR-002**: Administratoren MÜSSEN unter „Verwaltung → Beitragseinzug“ die Gläubigerdaten
  pflegen: Gläubiger-Identifikationsnummer (Format nach EPC, Prüfziffer nach ISO 7064 MOD 97-10
  geprüft), Name des Zahlungsempfängers (1 bis 70 Zeichen im SEPA-Zeichensatz), IBAN des
  Vereinskontos (geprüft wie 007) und optional BIC (8 oder 11 Zeichen).
- **FR-003**: Administratoren MÜSSEN den Beginn des Wirtschaftsjahres als Tag und Monat pflegen;
  voreingestellt ist der 01.01. Ein Wirtschaftsjahr dauert 12 Monate; es wird nach dem
  Kalenderjahr seines Beginns benannt, bei einem Beginn nach dem 01.01. als „2026/27“. Der
  29.02. ist nicht wählbar.
- **FR-004**: Administratoren MÜSSEN Prämiensätze mit Zeiträumen pflegen: 1 bis 50 Zeiträume aus
  Satz in Promille (0,001 bis 99,999, höchstens drei Nachkommastellen), erstem Tag und
  optionalem letztem Tag (wie 008 FR-012: eingeschlossen, ohne Ende offen, keine
  Überschneidungen), dazu optional ein Vermerk (bis 200 Zeichen, z. B. Datum des
  Vorstandsbeschlusses). Für ein Wirtschaftsjahr gilt der Satz, dessen Zeitraum den ersten Tag
  des Wirtschaftsjahres enthält. Ausgeliefert wird ohne Satz.
- **FR-005**: Administratoren MÜSSEN den Verwendungszweck als Vorlage pflegen (1 bis 140 Zeichen
  nach Einsetzen, SEPA-Zeichensatz) mit den Platzhaltern `{Wirtschaftsjahr}` und
  `{Mandatsnummer}`; voreingestellt ist „Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}“.
- **FR-006**: Jede Änderung nach FR-002 bis FR-005 und FR-011 MUSS eine erneute Anmeldung
  (höchstens 5 Minuten alt) verlangen, die zuvor gelesene Version mitsenden (sonst „inzwischen
  geändert“), im Änderungsverlauf der Organisation mit altem und neuem Stand erscheinen und als
  Sicherheitsereignis protokolliert werden. Ungültige Angaben werden je Feld abgewiesen, nie
  still korrigiert.
- **FR-007**: Ändert sich die Gläubiger-ID oder das Vereinskonto, MÜSSEN alle übrigen
  Administratoren und alle Konten mit der Rolle „Lastschrift“ beim nächsten Öffnen der
  Verwaltung bzw. der Seite „Beitragseinzug“ einen Hinweis mit altem und neuem Wert (IBAN
  maskiert bis auf die letzten vier Stellen), Zeitpunkt und Person sehen, bis sie ihn als
  geprüft bestätigen. Solange ein solcher Hinweis bei einem Konto mit der Rolle „Lastschrift“
  offen ist, kann es keine Datei erzeugen.

#### Formatversionen

- **FR-010**: VERA MUSS die Formatversionen pain.008.001.08 und pain.008.001.02 nach der
  Spezifikation der Deutschen Kreditwirtschaft (DFÜ-Abkommen Anlage 3) erzeugen können, jeweils
  in der Basislastschrift (CORE). Ausgeliefert gilt pain.008.001.08 ab 17.11.2023 ohne Ende und
  pain.008.001.02 bis 14.11.2026.
- **FR-011**: Administratoren MÜSSEN für jede unterstützte Formatversion ersten und letzten
  gültigen Tag pflegen können (letzter Tag optional). Neue Formatversionen kommen nur mit einer
  neuen Version von VERA hinzu.
- **FR-012**: Die Seite „Beitragseinzug“ MUSS von den Formatversionen, die an mindestens einem
  Tag des gewählten Wirtschaftsjahres und am Tag der Erzeugung gelten, höchstens die zwei
  neuesten anzeigen (neueste zuerst und vorausgewählt); genau eine davon wird für die Datei
  gewählt. Gilt keine, ist keine Erzeugung möglich.

#### Erzeugung

- **FR-013**: Wählbar sind das laufende Wirtschaftsjahr (vorausgewählt) und das vorige. Seit 027
  wird statt des Jahres der Bezugstag gewählt, heute oder ein Tag ab dem Beginn des vorigen
  Wirtschaftsjahres; das Wirtschaftsjahr ergibt sich daraus (027 FR-018, FR-019).
- **FR-014**: Eine Lastschrift MUSS jedes Mandat enthalten, das am Erzeugungstag (Europe/Berlin)
  läuft (aktiv, nicht eingeschränkt, „gültig ab“ am oder vor dem Tag, kein Vertragsende vor dem
  Tag) und eine Einzugsermächtigung mit gültiger Bankverbindung hat. Mandatsreferenz ist die
  Mandatsnummer, Datum der Unterschrift ist „gültig ab“, Zahler ist der Kontoinhaber mit IBAN;
  ein BIC wird nur angegeben, wenn die Formatversion ihn verlangt und er sich aus dem
  Bankleitzahlenverzeichnis (007) ergibt. Sequenztyp ist für alle Lastschriften RCUR. Seit 020 zählt der Versicherungsschein der Version, die am Erzeugungstag gilt; ein Mandat ohne solche Version fehlt (020 FR-018).
  Seit 027 tritt der gewählte Bezugstag an die Stelle des Erzeugungstags; auch inzwischen archivierte
  Mandate zählen, wenn ihr Vertrag an diesem Tag noch lief (027 FR-001, FR-020).
  *(ergänzt durch [042 FR-017](../042-versicherungsnehmer-wechsel/spec.md): Nach einem Wechsel des Versicherungsnehmers bleibt die
  Referenz; Unterschriftsdatum ist der Tag, an dem die Version mit dem Wechsel abgeschlossen wurde.)*
- **FR-015**: Der Beitrag MUSS je Mandat berechnet werden als: Gesamtsumme neu am Erzeugungstag,
  aufgerundet auf volle 1.000 €, multipliziert mit dem Prämiensatz des Wirtschaftsjahres in
  Promille, kaufmännisch gerundet auf Cent, ohne Gleitkommarechnung. Es gibt keine Teilbeträge
  für Teile des Jahres. Seit 027 zählt statt der Gesamtsumme am Erzeugungstag die beitragsrelevante
  Summe: der höhere Wert aus dem Stand am Bezugstag und am Stichtag für Reduzierungen (027 FR-002 bis
  FR-005).
- **FR-016**: Laufende Mandate ohne Einzugsermächtigung, mit unvollständiger oder ungültiger
  Bankverbindung oder mit Beitrag 0,00 € MÜSSEN auf einer Liste mit Mandatsnummer,
  Versicherungsnehmer, Anschrift, Gesamtsumme neu, Beitrag und Grund erscheinen. Die Liste
  enthält keine IBAN und keine Bemerkungen; sie lässt sich drucken und über den Druckdialog des
  Browsers als PDF sichern. Seit 027 zeigt sie bei abweichenden Mandaten auch die beitragsrelevante
  Summe (027 FR-010).
  *(geändert durch [045 FR-010](../045-mandat-auf-null-setzen/spec.md): Ein gekündigtes Mandat, das spätestens am
  Stichtag auf 0,00 € gesetzt war, steht nicht auf der Liste.)*
- **FR-017**: Vor der Erzeugung MUSS eine Vorschau Wirtschaftsjahr, Prämiensatz, Gläubigerdaten,
  Formatversion, Fälligkeitstag, Zahl und Summe der Lastschriften, Zahl und Summe der Liste und
  die Zahl umgewandelter oder gekürzter Namen zeigen. Die Vorschau enthält keine einzelnen IBANs.
  Seit 027 nennt sie auch Bezugstag und Stichtag und listet die Mandate mit höherer beitragsrelevanter
  Summe (027 FR-009).
- **FR-018**: Wurde für das Wirtschaftsjahr schon eine Datei erzeugt, MUSS die Vorschau jede
  frühere Erzeugung mit Zeitpunkt, Person, Formatversion, Fälligkeitstag, Zahl und Summe der
  Lastschriften zeigen und eine eigene, nicht voreingestellte Bestätigung verlangen; die
  Bestätigung wird im Sicherheitsereignis vermerkt. Seit 027 nennt die Vorschau je früherer Erzeugung
  auch den Bezugstag; die Warnung gilt je Wirtschaftsjahr, nicht je Bezugstag (027 FR-019). Seit 034 gilt sie auch
  für Dateien, deren Wirtschaftsjahr sich mit dem gewählten überschneidet (034 FR-001).
- **FR-019**: Der Fälligkeitstag MUSS ein TARGET2-Geschäftstag sein, frühestens der zweite
  TARGET2-Geschäftstag nach dem Erzeugungstag und höchstens 30 Tage nach ihm. Voreingestellt
  ist der früheste zulässige Tag.
- **FR-020**: Die Erzeugung MUSS eine erneute Anmeldung mit beiden Faktoren verlangen, die
  höchstens 5 Minuten zurückliegt. Die Datei wird sofort ausgeliefert und DARF auf dem Server
  nicht gespeichert werden; gespeichert werden nur die Angaben nach FR-021.
- **FR-021**: Jede Erzeugung und jeder abgewiesene Versuch MUSS als Sicherheitsereignis
  protokolliert werden: Person, Zeitpunkt, Wirtschaftsjahr, Formatversion, Fälligkeitstag,
  Prämiensatz, Zahl und Summe der Lastschriften, Zahl der Liste, Prüfwert (SHA-256) der Datei,
  gegebenenfalls Bestätigung nach FR-018; ohne Namen, IBANs oder Mandatsnummern. Diese Angaben
  dienen auch der Warnung nach FR-018 und werden wie andere Sicherheitsereignisse aufbewahrt.
  Seit 027 kommen Bezugstag, Stichtag und die Zahl der abweichenden und der archivierten Mandate dazu
  (027 FR-012).
- **FR-022**: Die Datei MUSS gegen das XML-Schema der gewählten Formatversion gültig sein, eine
  eindeutige Nachrichtenkennung haben, Kontroll­summe und Anzahl in Gruppenkopf und
  Zahlungsblock tragen, und ausschließlich Zeichen des SEPA-Zeichensatzes enthalten. Umlaute und
  ß werden umgeschrieben (ä → ae, ö → oe, ü → ue, ß → ss), andere unzulässige Zeichen durch
  Leerzeichen ersetzt.
- **FR-023**: Erzeugung und Liste DÜRFEN keine Daten an Dienste außerhalb von VERA senden.

### Key Entities

- **Einstellungen Beitragseinzug** (neu, ein Dokument in der Sammlung `organisation`):
  Gläubiger-ID, Name, IBAN, BIC, Beginn des Wirtschaftsjahres, Verwendungszweck,
  Prämiensätze mit Zeiträumen und Vermerk, Gültigkeit je Formatversion; Version, letzte Änderung.
  Verlauf in `organisation_history`.
- **Hinweis auf geänderte Gläubigerdaten** (neu): alter und neuer Wert (IBAN maskiert),
  Zeitpunkt, Person; Bestätigungen je Konto.
- **Einzugslauf** (Sicherheitsereignis): Angaben nach FR-021, keine Mandatsdaten.
- **Mandat** (bestehend): unverändert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Jede erzeugte Datei ist gegen das offizielle XML-Schema der gewählten Version
  gültig (automatisierte Prüfung für beide Versionen).
- **SC-002**: Für alle Testfälle (volle Tausender, 0,01 € darüber, 0 €, Höchstbetrag
  999.999.999,99 €, Sätze mit drei Nachkommastellen) stimmt der Beitrag auf den Cent mit FR-015.
- **SC-003**: Die Summe aus Datei und Liste umfasst 100 % der am Erzeugungstag laufenden Mandate,
  keines doppelt.
- **SC-004**: Der Geschäftsführer erzeugt die Datei vom Öffnen der Seite bis zum Download in
  unter 3 Minuten, auch auf dem Mobiltelefon.
- **SC-005**: Kein Konto ohne die Rolle „Lastschrift“ erhält eine Datei, Vorschau oder Liste
  (Tests je Rolle über die Schnittstelle).

## Assumptions

- Lastschriftart ist die Basislastschrift (CORE); Firmenlastschrift (B2B) ist nicht nötig.
- Die Vorabankündigung (Pre-Notification) an die Mitglieder erfolgt wie bisher außerhalb von
  VERA, z. B. mit der Beitragsrechnung oder durch Satzung/Bedingungen mit verkürzter Frist.
- Alle Lastschriften einer Datei haben denselben Fälligkeitstag.
- Der Fälligkeitstag liegt höchstens 30 Tage nach der Erzeugung; die Bank prüft ihre eigenen
  Einreichungsfristen.
- Die Datei wird im Online-Banking des Vereins hochgeladen; eine Anbindung an die Bank (EBICS,
  FinTS) gibt es nicht.
- Die Datei wird unverschlüsselt als XML ausgeliefert, weil das Online-Banking sie so annimmt;
  der Schutz liegt in Rolle, erneuter Anmeldung, keiner Speicherung auf dem Server und dem
  Protokoll.

## Out of Scope

- Rückläufer, Widersprüche gegen Lastschriften und Mahnwesen.
- Rechnungen an Mitglieder ohne Einzugsermächtigung (nur die Liste).
- Teilbeträge bei unterjährigem Beginn oder Ende.
- Weitere Beiträge oder Gebühren außer dem Beitrag nach FR-015.
- Überweisungen (pain.001).
- Eine Anbindung an das Online-Banking.
