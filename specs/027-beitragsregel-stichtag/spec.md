# Feature Specification: Beitragsregel mit Stichtag für Reduzierungen

**Feature Branch**: `027-beitragsregel-stichtag`

**Created**: 2026-12-25

**Status**: Draft

**Issue**: [#93](https://github.com/t08094a/vera-next/issues/93)

**Input**: User description: "Issue #93 „Beitrag: Reduzierungen nur bis Ende Februar, Erhöhungen
immer wirksam“. Reduzierungen der Versicherungssumme senken den Beitrag des laufenden Jahres nur,
wenn sie bis zum Stichtag (Voreinstellung Ende Februar) gültig sind; Erhöhungen wirken immer voll.
Beitragsrelevante Summe = Gesamtsumme am Tag des Einzugs, jedoch nicht weniger als die Gesamtsumme am
Stichtag; danach wie bisher auf volle 1.000 € aufrunden, mal Prämiensatz. Maßgeblich ist das „gültig
ab“ jeder abgeschlossenen Version (020), nicht das Datum der Versionserstellung. Der Stichtag wird in
den Einstellungen gepflegt. Beitragsliste und SEPA-Datei (009) zeigen beide Summen, wenn sie
abweichen. Hinweis bei einer Reduzierung nach dem Stichtag. Offen: Neuaufnahmen im laufenden Jahr,
Abschreibung von Einzelstücken (#92). Abgrenzung: #94, #88. …"

## Clarifications

### Session 2026-12-25

- Q: Gilt für Neuaufnahmen nach dem Stichtag eine Untergrenze, z. B. die Summe zu Beginn der
  Versicherung? → A (Jochen): Nein. Ohne Stand am Stichtag zählt nur die Summe am Bezugstag; eine
  Reduzierung im Aufnahmejahr senkt den Beitrag (FR-003).
- Q: Welcher Tag zählt, wenn die Datei für das vorige Wirtschaftsjahr erst im neuen Jahr erzeugt
  wird? → A (Jochen): Der letzte Tag des vorigen Wirtschaftsjahres. Änderungen im neuen Jahr wirken
  nur auf das neue Jahr. Danach ergänzt (Jochen): Beim Erstellen ist wählbar, ob der Stand von heute
  oder von einem bestimmten Tag zählt, damit der Einzug auch rückwirkend im Januar für das vorige Jahr
  möglich ist (FR-001, FR-018 bis FR-020).
- Q: Wo stehen Gesamtsumme und beitragsrelevante Summe, wenn sie abweichen? → A (Jochen): Nur in
  VERA, als druckbare Liste in der Vorschau, auch für Mandate mit Lastschrift. Die SEPA-Datei
  enthält nur den richtigen Betrag; der Verwendungszweck bleibt unverändert (FR-009 bis FR-011).
  Das weicht vom Wortlaut in #93 ab.
- Q: Was gilt beim rückwirkenden Einzug, wenn die Einzugsermächtigung inzwischen widerrufen ist? → A
  (Jochen): Das Mandat wird auf Barzahler umgestellt. Es wird für keinen Bezugstag mehr eingezogen und
  steht mit seinem Beitrag auf der Liste (FR-020).
- Q: Was gilt, wenn das Mandat beim Widerruf schon archiviert ist und nicht mehr geändert werden kann?
  → A (Jochen): Die zuständige Vertrauensperson darf bei einem archivierten Mandat die
  Einzugsermächtigung widerrufen, sonst nichts (FR-024).
- Sicherheits- und Datenschutz-Checkliste (checklists/security.md) bewertet, Regeln mit Zustimmung von
  Jochen ergänzt (2026-12-25): Quelle der Summe (FR-004), beide Rollen in einem Konto (FR-008), Hinweis
  auf Ausdrucken (FR-009), Protokoll und Aufbewahrung (FR-012), Lesen der Untergrenze und keine
  Kontaktdaten (FR-015), Anzeige des Wirtschaftsjahres (FR-019), Zweckbindung (FR-020), Abweichung von
  der Vorschau (FR-021), nicht lesbares Mandat und Wiederherstellung (FR-022), Stichtag bei schon
  erzeugter Datei (FR-023).
- Beim Planen (2026-12-25): Der Bezugstag der Vorschau gilt auch für die Datei, selbst wenn dazwischen
  Mitternacht liegt (Edge Cases, research R1).

## Ausgangslage

- Der Beitrag wird heute aus der Gesamtsumme am Tag der Erzeugung berechnet (009 FR-015), und zwar
  aus der abgeschlossenen Version, die an diesem Tag gilt (020 FR-018). Eine Reduzierung im Herbst
  senkt deshalb den Beitrag des ganzen Jahres.
- Die Datei lässt sich für das laufende und für das vorige Wirtschaftsjahr erzeugen (009 FR-013).
  Auch für das vorige Jahr zählt heute der Stand am Tag der Erzeugung.
- Zum Jahresende gekündigte Mandate sind ab dem 01.01. archiviert (001 FR-065) und fehlen deshalb
  heute in einer Datei, die erst im Januar für das vorige Jahr erzeugt wird. Bankverbindung, „gültig
  ab“ und Angaben zur Beendigung bleiben für den Beitragseinzug gespeichert (004 FR-002).
- „gültig ab“ liegt ab Version 2 frühestens am Tag des Abschlusses und höchstens so weit in der
  Zukunft, wie in den Einstellungen festgelegt (020 FR-005, FR-019).
- Mandate mit Lastschrift erscheinen in der Vorschau heute nur als Zahl und Summe (009 FR-017).
  Einzeln steht dort nur die Liste der Mandate ohne Lastschrift (009 FR-016).
- Der Prämiensatz hat Zeiträume. Für ein Wirtschaftsjahr gilt der Satz, dessen Zeitraum den ersten
  Tag des Wirtschaftsjahres enthält (009 FR-004).

**Begriffe**:

- **Bezugstag**: Tag, dessen Stand für den Einzug zählt, beim Erstellen wählbar: heute oder ein
  bestimmter früherer Tag.
- **Stichtag**: letzter Tag, bis zu dem eine Reduzierung den Beitrag des Wirtschaftsjahres senkt
  (Voreinstellung Ende Februar). Er steht in den Einstellungen und ist nicht der Bezugstag.
- **Stand an einem Tag**: Gesamtsumme der abgeschlossenen Version, die an diesem Tag gilt (020
  FR-018).
- **Beitragsrelevante Summe**: Summe, aus der der Beitrag berechnet wird.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Beitrag nach der Stichtagsregel einziehen (Priority: P1)

Der Geschäftsführer mit der Rolle „Lastschrift“ erzeugt im Dezember die Einzugsdatei. Hat ein
Mitglied seine Versicherungssumme erst nach Ende Februar reduziert, berechnet VERA den Beitrag
mindestens aus der Summe von Ende Februar. Erhöhungen zählen voll.

**Why this priority**: Das ist der Kern von #93. Ohne die Regel zieht der Verein bei jeder späten
Reduzierung zu wenig Beitrag ein.

**Independent Test**: Mandate mit den Versionen aus den Beispielen A bis D anlegen, die Datei
erzeugen und die Beträge vergleichen.

Beispiele mit Stichtag Ende Februar, Einzug im Dezember und Prämiensatz 0,6 ‰:

| Beispiel | Versionen („gültig ab“: Gesamtsumme) | Stand am Stichtag | Stand am Bezugstag | Beitragsrelevant | Beitrag |
|---|---|---|---|---|---|
| A | 01.01.: 200.000 €; 15.02.: 150.000 €; 10.04.: 180.000 €; 01.10.: 160.000 € | 150.000 € | 160.000 € | 160.000 € | 96,00 € |
| B | wie A, aber 01.10.: 120.000 € | 150.000 € | 120.000 € | 150.000 € | 90,00 € |
| C | 01.01.: 100.000 €; 01.11.: 250.000 € | 100.000 € | 250.000 € | 250.000 € | 150,00 € |
| D | Neuaufnahme 01.04.: 200.000 €; 01.10.: 120.000 € | keiner | 120.000 € | 120.000 € | 72,00 € |

**Acceptance Scenarios**:

1. **Given** die Beispiele A bis D, **When** die Datei erzeugt wird, **Then** stimmen
   beitragsrelevante Summe und Beitrag mit der Tabelle überein.
2. **Given** eine Reduzierung mit „gültig ab“ am Stichtag, **Then** senkt sie den Beitrag; mit
   „gültig ab“ am Tag danach senkt sie ihn nicht.
3. **Given** eine am 20.02. abgeschlossene Reduzierung mit „gültig ab“ 01.03., **Then** senkt sie
   den Beitrag nicht, denn es zählt „gültig ab“ und nicht der Abschluss.
4. **Given** ein Schaltjahr und eine Reduzierung mit „gültig ab“ 29.02., **Then** senkt sie den
   Beitrag.
5. **Given** eine offene Version mit niedrigerer oder höherer Summe, **Then** ändert sie den Beitrag
   nicht.

---

### User Story 2 - Bezugstag wählen und rückwirkend einziehen (Priority: P1)

Beim Erstellen des Einzugs wählt der Geschäftsführer, ob der Stand von heute oder von einem
bestimmten Tag zählt. Im Januar wählt er den 31.12. und erstellt damit den Einzug für das vorige Jahr,
so als hätte er ihn an diesem Tag erzeugt.

**Why this priority**: Wird der Einzug im Dezember nicht fertig oder lehnt die Bank die Datei ab, muss
er sich im Januar mit den richtigen Beträgen und allen Mitgliedern nachholen lassen.

**Independent Test**: Am 15.01.2027 den 31.12.2026 wählen: Wirtschaftsjahr ist 2026, Beträge und
Mandate entsprechen einer Vorschau vom 31.12.2026.

**Acceptance Scenarios**:

1. **Given** die Seite „Beitragseinzug“, **Then** ist „Heute“ vorausgewählt; daneben gibt es
   „Bestimmter Tag“ mit dem letzten Tag des vorigen Wirtschaftsjahres als Vorschlag.
2. **Given** ein gewählter Tag, **Then** zeigt die Seite deutlich, für welches Wirtschaftsjahr
   eingezogen wird, mit Prämiensatz und Stichtag dieses Jahres.
3. **Given** Bezugstag 31.12.2026 und eine Erhöhung mit „gültig ab“ 01.01.2027, **Then** zählt für
   2026 die Summe vor der Erhöhung.
4. **Given** Bezugstag 31.12.2026 und ein zum 31.12.2026 gekündigtes, inzwischen archiviertes Mandat,
   **Then** wird sein Beitrag für 2026 eingezogen.
5. **Given** Bezugstag 31.12.2026 und ein Mandat mit Beginn 01.01.2027, **Then** steht es weder in der
   Datei noch auf einer Liste.
6. **Given** ein Tag in der Zukunft oder vor dem ersten Tag des vorigen Wirtschaftsjahres, **Then**
   weist VERA ihn am Feld ab.
7. **Given** für 2026 gibt es schon eine Datei, **When** erneut ein Bezugstag in 2026 gewählt wird,
   **Then** erscheint die Warnung aus 009 mit dem Bezugstag jeder früheren Datei.
8. **Given** ein zum 31.12.2026 gekündigtes, archiviertes Mandat mit Einzugsermächtigung, **When** die
   Vertrauensperson am 05.01.2027 den Widerruf erfasst, **Then** steht es beim Einzug für den
   31.12.2026 mit seinem Beitrag auf der Liste und nicht in der Datei.

---

### User Story 3 - Abweichende Summen nachvollziehen (Priority: P2)

Fragt ein Mitglied, warum der Beitrag höher ist als erwartet, sieht der Geschäftsführer in der
Vorschau, bei welchen Mandaten die beitragsrelevante Summe von der Gesamtsumme abweicht. Die Liste
kann er drucken oder als PDF sichern.

**Why this priority**: Ohne die Liste sieht der Betrag im Vergleich zum Versicherungsschein falsch
aus. Der Einzug selbst ist mit User Story 1 schon richtig.

**Independent Test**: Vorschau mit den Beispielen A bis D aufrufen. Nur B steht auf der Liste, mit
120.000 € und 150.000 €.

**Acceptance Scenarios**:

1. **Given** Beispiel B mit Einzugsermächtigung, **When** die Vorschau berechnet wird, **Then** steht
   das Mandat mit beiden Summen, Stichtag und Beitrag auf der Liste der abweichenden Mandate.
2. **Given** Beispiel B ohne Einzugsermächtigung, **Then** steht es auf dieser Liste, und die Liste
   der Mandate ohne Lastschrift zeigt ebenfalls beide Summen.
3. **Given** kein Mandat weicht ab, **Then** sagt die Vorschau das ausdrücklich, statt eine leere
   Liste zu zeigen.
4. **Given** die Liste, **When** sie gedruckt wird, **Then** enthält das Druckbild weder IBAN noch
   Bemerkungen.
5. **Given** ein abweichendes Mandat mit Lastschrift, **Then** enthält die SEPA-Datei nur den Betrag
   und den Verwendungszweck nach der Vorlage, keine Versicherungssumme.

---

### User Story 4 - Stichtag in den Einstellungen pflegen (Priority: P2)

Ändert die Satzung den Stichtag, trägt ein Administrator ihn unter „Verwaltung → Beitragseinzug“ mit
dem Zeitraum ein, ab dem er gilt. Eine neue Programmversion ist dafür nicht nötig.

**Why this priority**: Fachliche Regeln dürfen nicht fest im Programm stehen (Jochen 2026-12-19). Bis
zu einer Satzungsänderung reicht die Voreinstellung.

**Independent Test**: Ohne Eingabe gilt Ende Februar. Einen Stichtag 31.03. ab 01.01.2028 eintragen:
Für 2027 zählt weiter Ende Februar, für 2028 der 31.03.

**Acceptance Scenarios**:

1. **Given** eine neue oder bestehende Installation ohne Eingabe, **Then** gilt der letzte Tag im
   Februar für jedes Wirtschaftsjahr.
2. **Given** ein Stichtag ohne Ende, **When** ein zweiter mit überschneidendem Zeitraum gespeichert
   wird, **Then** wird die Überschneidung am Feld abgewiesen.
3. **Given** ein neuer Stichtag mit Beginn mitten im Wirtschaftsjahr, **Then** gilt er erst ab dem
   nächsten Wirtschaftsjahr.
4. **Given** ein Konto mit der Rolle „Lastschrift“ ohne Rolle Administrator, **Then** sieht es den
   Stichtag und kann ihn nicht ändern.

---

### User Story 5 - Hinweis bei später Reduzierung (Priority: P3)

Schließt die Vertrauensperson eine Version ab, deren Summe unter dem Stand am Stichtag liegt und die
erst nach dem Stichtag gilt, sagt VERA ihr vor dem Bestätigen, dass der Beitrag dieses Jahres nicht
unter den Stand am Stichtag sinkt. So kann sie es dem Mitglied gleich erklären.

**Why this priority**: Der Hinweis erspart Rückfragen, ändert aber keinen Beitrag.

**Independent Test**: In Beispiel B die Version mit 120.000 € abschließen: Der Hinweis nennt
150.000 €, Stichtag und Jahr. In Beispiel A mit 160.000 € erscheint er nicht.

**Acceptance Scenarios**:

1. **Given** ein Stand am Stichtag von 150.000 €, **When** die Vertrauensperson eine Version mit
   120.000 € und „gültig ab“ 01.10. abschließen will, **Then** erscheint der Hinweis vor dem
   Bestätigen, und der Abschluss bleibt möglich.
2. **Given** derselbe Dialog, **When** sie „gültig ab“ auf einen Tag im Januar des nächsten Jahres
   ändert, **Then** verschwindet der Hinweis, weil die Reduzierung dort vor dem Stichtag gilt.
3. **Given** eine Neuaufnahme nach dem Stichtag, **Then** erscheint bei einer Reduzierung im selben
   Jahr kein Hinweis.

---

### Edge Cases

- Der Bezugstag liegt vor dem Stichtag (z. B. „Heute“ im Januar): Es zählt nur der Stand am
  Bezugstag.
- Im Januar bleibt versehentlich „Heute“ gewählt: Der Einzug gilt dann für das neue Jahr. Die Seite
  zeigt das Wirtschaftsjahr deshalb vor und in der Vorschau (FR-019).
- Um Mitternacht wechselt der Tag zwischen Vorschau und Erzeugung: Es zählt weiter der Bezugstag der
  Vorschau, auch wenn „Heute“ gewählt war.
- Die Bankverbindung hat sich nach dem Bezugstag geändert: Es zählt die aktuelle (020 FR-004).
- Die Einzugsermächtigung wurde nach dem Bezugstag widerrufen: Das Mandat ist Barzahler und steht auf
  der Liste, nicht in der Datei, auch wenn die Ermächtigung am Bezugstag noch bestand.
- Eine Kündigung wurde nach dem Bezugstag zurückgenommen oder erst danach erfasst: Es zählt, was bei der
  Erzeugung erfasst ist.
- Ein Ausschluss (001 FR-069) mit Vertragsende nach dem Bezugstag: Das Mandat lief am Bezugstag und
  wird eingezogen.
- Mehrere Versionen haben dasselbe „gültig ab“: Es zählt die zuletzt abgeschlossene, wie in 020.
- Ein Mandat wurde nach dem Stichtag auf 0,00 € reduziert und läuft noch: Der Beitrag ergibt sich aus
  dem Stand am Stichtag. Das Mandat kommt in die Datei bzw. mit Beitrag auf die Liste und nicht mehr
  mit dem Grund „Beitrag 0,00 €“.
- Ein rückwirkend angelegtes Mandat hat „gültig ab“ vor dem Stichtag, Version 1 wurde aber erst danach
  abgeschlossen: Es zählt „gültig ab“, Version 1 liefert also den Stand am Stichtag.
- Aus dem Altsystem übernommene Mandate (024) beginnen mit dem letzten Ausdruck als Version 1.
  Frühere Stände kennt VERA nicht. Liegt „gültig ab“ des letzten Ausdrucks nach dem Stichtag, zählt
  das Mandat im Jahr der Übernahme wie eine Neuaufnahme.
- Das Wirtschaftsjahr beginnt nicht am 01.01.: Der Stichtag ist der Tag, an dem Tag und Monat
  innerhalb des Wirtschaftsjahres liegen, bei „2026/27“ mit Beginn 01.07. also der 28.02.2027.
- Gesamtsumme und Stand am Stichtag weichen ab, ergeben aufgerundet aber denselben Beitrag: Das Mandat
  steht trotzdem auf der Liste, wenn die beitragsrelevante Summe höher ist.
- Für ein Wirtschaftsjahr gilt kein Stichtag, weil die Zeiträume eine Lücke haben: VERA nennt die
  fehlende Einstellung und erzeugt keine Datei, wie beim fehlenden Prämiensatz (009).

## Requirements *(mandatory)*

### Functional Requirements

#### Berechnung

- <a id="fr-001"></a>**FR-001**: Für den Einzug MUSS der Stand am gewählten Bezugstag (FR-018) zählen,
  so wie er bei der Erzeugung erfasst ist. Das ersetzt den Erzeugungstag in 009 FR-014 und FR-015.
- <a id="fr-002"></a>**FR-002**: Die beitragsrelevante Summe MUSS der höhere Wert aus dem Stand am
  Bezugstag und dem Stand am Stichtag des gewählten Wirtschaftsjahres sein. Stände zwischen beiden
  Tagen zählen nicht.
  *(ergänzt durch [045 FR-010 bis FR-012](../045-mandat-auf-null-setzen/spec.md): Ist ein gekündigtes Mandat an beiden
  Tagen auf 0,00 € gesetzt, fehlt es in Datei und Liste.)*
- <a id="fr-003"></a>**FR-003**: Gibt es am Stichtag keinen Stand, weil die Versicherung erst danach
  beginnt oder der Stichtag nach dem Bezugstag liegt, MUSS allein der Stand am Bezugstag zählen.
- <a id="fr-004"></a>**FR-004**: Maßgeblich MUSS das „gültig ab“ der abgeschlossenen Versionen sein,
  nicht der Zeitpunkt ihres Abschlusses. Eine Version mit „gültig ab“ am Stichtag zählt zum Stand am
  Stichtag. Offene Versionen zählen nie. Beide Summen MÜSSEN aus dem verschlüsselten, gegen Veränderung
  geschützten Stand der Version stammen (020 FR-021), nicht aus ungeschützten Kopien.
- <a id="fr-005"></a>**FR-005**: Aus der beitragsrelevanten Summe MUSS der Beitrag wie bisher entstehen:
  auf volle 1.000 € aufgerundet, mal Prämiensatz des Wirtschaftsjahres, kaufmännisch auf Cent
  gerundet, ohne Teilbeträge für Teile des Jahres. Das ersetzt die Gesamtsumme am Erzeugungstag in
  009 FR-015. Der Grund „Beitrag 0,00 €“ (009 FR-016) richtet sich nach diesem Beitrag.

#### Wahl des Bezugstags

- <a id="fr-018"></a>**FR-018**: Beim Erstellen des Einzugs MUSS wählbar sein, ob der Stand von heute
  (Europe/Berlin, vorausgewählt) oder von einem bestimmten Tag zählt. Zulässig sind die Tage vom ersten
  Tag des vorigen Wirtschaftsjahres bis heute, beide eingeschlossen; der Server weist andere am Feld ab.
  Für „Bestimmter Tag“ schlägt VERA den letzten Tag des vorigen Wirtschaftsjahres vor.
- <a id="fr-019"></a>**FR-019**: Das Wirtschaftsjahr MUSS sich aus dem Bezugstag ergeben; die eigene Wahl
  des Wirtschaftsjahres (009 FR-013) entfällt. Prämiensatz, Stichtag, Verwendungszweck und die Warnung
  vor einer zweiten Datei (009 FR-018) richten sich danach. Seite und Vorschau MÜSSEN Bezugstag und
  Wirtschaftsjahr zeigen: Bezeichnung, erster und letzter Tag des Jahres stehen direkt unter der Wahl des
  Tages, Bezeichnung und Bezugstag in der Überschrift der Vorschau, die Bezeichnung auch auf der
  Schaltfläche zum Erzeugen. Die Warnung nennt auch den Bezugstag früherer Dateien und gilt
  seit 034 auch für überschneidende Wirtschaftsjahre (034 FR-001). Fälligkeitstag und Formatversion prüft
  VERA weiter gegen den Tag der Erzeugung (009 FR-012, FR-019).
- <a id="fr-020"></a>**FR-020**: Enthalten sein MUSS jedes Mandat, das am Bezugstag lief: Eine
  abgeschlossene Version gilt an diesem Tag, und der Vertrag endet nicht davor. Das gilt auch, wenn das
  Mandat seitdem archiviert wurde. Nach 004 eingeschränkte, reduzierte und gelöschte sowie
  widersprochene Mandate bleiben ausgeschlossen. Einzugsermächtigung, Bankverbindung und Anschrift
  zählen in der aktuellen Fassung. Ein Mandat ohne Einzugsermächtigung ist Barzahler: Es DARF für keinen
  Bezugstag in der Datei stehen, auch wenn die Ermächtigung erst nach dem Bezugstag widerrufen wurde,
  und MUSS mit seinem Beitrag auf der Liste stehen (009 FR-016). Archivierte Mandate DÜRFEN hier nur für
  den Einzug eines Tages gelesen werden, an dem ihr Vertrag noch lief, für keinen anderen Zweck.
  *(geändert durch [042 FR-013 bis FR-015](../042-versicherungsnehmer-wechsel/spec.md): Zahler ist je Wirtschaftsjahr genau eine
  Person; nach einer Kündigung des Erwerbers zahlt der bisherige den vollen Jahresbeitrag.)*
- <a id="fr-024"></a>**FR-024**: Die zuständige Vertrauensperson MUSS bei einem eigenen archivierten
  Mandat die Einzugsermächtigung nach ausdrücklicher Bestätigung widerrufen können; eine andere Änderung
  bleibt ausgeschlossen (Ausnahme zu 001 FR-028). Dabei entfallen Einzugsermächtigung und Bankverbindung,
  alles andere bleibt, auch Status und Vertragsende. Der Widerruf wird wie jede Änderung protokolliert und
  zählt zum Tageslimit. Sind Angaben nach 004 FR-003 schon gelöscht oder ist das Mandat nach 004 FR-010
  eingeschränkt, ist er nicht mehr möglich. Der bisherige Wert bleibt im Änderungsprotokoll, so lange 004
  es vorsieht. Bei aktiven Mandaten geschieht der Widerruf wie bisher über „Bearbeiten“.
  *(ergänzt durch [042 FR-014](../042-versicherungsnehmer-wechsel/spec.md): für den bisherigen
  Versicherungsnehmer jederzeit ab dem Erfassen des Wechsels, auch bei aktiven Mandaten.)*
- <a id="fr-021"></a>**FR-021**: Weichen bei der Erzeugung Anzahl oder Summe der Lastschriften oder der
  Liste von der zuletzt gezeigten Vorschau ab, weil sich inzwischen Mandate oder Einstellungen geändert
  haben, DARF keine Datei entstehen; VERA sagt das und verlangt eine neue Vorschau. Sonst zählt, was bei
  der Erzeugung erfasst ist.
- <a id="fr-022"></a>**FR-022**: Lässt sich ein Mandat nicht lesen, MÜSSEN Vorschau und Erzeugung ganz
  abbrechen; ein unvollständiger Einzug DARF nie als vollständig erscheinen. Während einer
  Wiederherstellung aus einer Sicherung bleibt der Einzug gesperrt, bis die fälligen Löschungen nachgeholt
  sind (004 FR-016).

#### Einstellungen

- <a id="fr-006"></a>**FR-006**: Administratoren MÜSSEN den Stichtag unter „Verwaltung →
  Beitragseinzug“ mit Zeiträumen pflegen können: 1 bis 50 Einträge aus Stichtag, erstem Tag,
  optionalem letztem Tag und optionalem Vermerk (bis 200 Zeichen), ohne Überschneidungen. Der
  Stichtag ist entweder ein fester Tag mit Monat, den es in jedem Jahr gibt, oder „letzter Tag“ eines
  Monats. Der 29.02. ist nicht als fester Tag wählbar.
- <a id="fr-007"></a>**FR-007**: Für ein Wirtschaftsjahr MUSS der Stichtag gelten, dessen Zeitraum den
  ersten Tag des Wirtschaftsjahres enthält. Voreingestellt ist der letzte Tag im Februar ohne zeitliche
  Grenze, auch für bestehende Installationen. Gilt für das gewählte Wirtschaftsjahr kein Stichtag,
  MUSS VERA das nennen und DARF keine Datei erzeugen.
- <a id="fr-008"></a>**FR-008**: Für Änderungen am Stichtag MÜSSEN dieselben Regeln gelten wie für den
  Prämiensatz (009 FR-006): nur Administratoren, erneute Anmeldung, Prüfung auf zwischenzeitliche
  Änderung, Änderungsverlauf mit altem und neuem Stand, Sicherheitsereignis, Abweisung je Feld ohne
  stille Korrektur. Die Rolle „Lastschrift“ darf den Stichtag lesen. Hat ein Konto beide Rollen, gilt wie
  in 009, dass das Vier-Augen-Prinzip organisatorisch zu sichern ist.
- <a id="fr-023"></a>**FR-023**: Ändert sich durch das Speichern der Stichtag des laufenden oder des
  vorigen Wirtschaftsjahres und gibt es für dieses Jahr schon eine Datei, MUSS VERA vorher warnen und
  eine ausdrückliche Bestätigung verlangen; ohne sie speichert auch der Server nicht. Welche Jahre das
  sind, richtet sich nach den bisherigen Einstellungen. Eine Änderung liegt vor, wenn die neuen
  Einstellungen für ein solches Jahr nicht dasselbe Jahr (gleicher erster Tag) mit demselben Stichtag
  ergeben, also auch, wenn der Stichtag wegfällt oder das Wirtschaftsjahr anders beginnt. Die Änderung
  steht im Verlauf, und jede Erzeugung nennt ihren Stichtag (FR-012).

#### Vorschau, Listen und Datei

- <a id="fr-009"></a>**FR-009**: Die Vorschau MUSS Bezugstag und Stichtag nennen und alle Mandate
  auflisten, deren beitragsrelevante Summe höher ist als der Stand am Bezugstag, mit und ohne
  Lastschrift: Mandatsnummer, Versicherungsnehmer, beide Summen, Beitrag und Art der Zahlung
  (Lastschrift, Barzahler oder Bankverbindung unvollständig). Gibt es keine, sagt sie das. Die Liste
  MUSS sich drucken und über den Druckdialog als PDF sichern lassen. Jedes Druckblatt dieser Seite trägt
  den Vermerk „Vertraulich – nur für den Beitragseinzug, danach vernichten“.
- <a id="fr-010"></a>**FR-010**: Die Liste der Mandate ohne Lastschrift (009 FR-016) MUSS bei
  abweichenden Mandaten beide Summen zeigen, sonst wie bisher eine.
- <a id="fr-011"></a>**FR-011**: Die SEPA-Datei MUSS den Betrag nach FR-005 enthalten und DARF keine
  Versicherungssumme enthalten. Aufbau und Verwendungszweck bleiben unverändert.
- <a id="fr-012"></a>**FR-012**: Die gespeicherten Angaben zu einer Erzeugung und das
  Sicherheitsereignis (009 FR-021) MÜSSEN zusätzlich Bezugstag, Stichtag und Zahl der abweichenden
  und der enthaltenen archivierten Mandate enthalten, weiter ohne Namen, IBANs, Mandatsnummern und
  einzelne Summen. Frühere Einträge ohne diese Angaben bleiben lesbar. Die neuen Angaben werden so lange
  aufbewahrt wie der Eintrag bisher (3 Jahre). Auch das Ereignis zur Vorschau MUSS Bezugstag, Stichtag und
  diese Zahlen enthalten. Ein Bezugstag außerhalb des zulässigen Zeitraums, ein fehlender Stichtag und
  eine Abweichung nach FR-021 MÜSSEN als abgewiesener Versuch protokolliert werden (009 FR-021), ein
  fehlendes oder unlesbares Datum nicht.

#### Hinweis beim Abschluss

- <a id="fr-013"></a>**FR-013**: Liegt „gültig ab“ einer Version nach dem Stichtag des
  Wirtschaftsjahres, in das es fällt, und ist ihre Gesamtsumme niedriger als der Stand an diesem
  Stichtag, MUSS VERA im Abschlussdialog vor dem Bestätigen darauf hinweisen, dass der Beitrag dieses
  Jahres nicht unter den Stand am Stichtag sinkt. Der Hinweis nennt Stichtag, Wirtschaftsjahr und den
  Stand und richtet sich nach dem gerade eingegebenen „gültig ab“.
- <a id="fr-014"></a>**FR-014**: Der Hinweis DARF den Abschluss nicht verhindern, auch nicht, wenn er
  sich nicht ermitteln lässt. Ohne Stand am Stichtag erscheint er nicht. Er nennt weder Prämiensatz
  noch Beitrag.

#### Sicherheit und Datenschutz

- <a id="fr-015"></a>**FR-015**: Abweichende Mandate und beide Summen DÜRFEN nur Konten mit der Rolle
  „Lastschrift“ erhalten; der Server prüft das unabhängig von der Oberfläche. Den Hinweis nach FR-013
  erhält nur die zuständige Vertrauensperson des Mandats; ein fremdes Mandat ergibt dieselbe Antwort wie
  ein nicht vorhandenes. Das Lesen der Untergrenze wird vor der Ausgabe wie das Lesen des Mandats
  protokolliert (ADR 0007). Die Listen enthalten keine IBAN, keine Kontaktdaten und keine Bemerkungen.
- <a id="fr-016"></a>**FR-016**: Listen und beitragsrelevante Summen DÜRFEN auf dem Server nicht
  gespeichert werden; sie werden bei jeder Vorschau neu berechnet. Namen, Mandatsnummern und Summen
  DÜRFEN nicht in Adressen, technischen Logs, Fehlermeldungen oder im Browser-Speicher stehen.

#### Dokumentation

- <a id="fr-017"></a>**FR-017**: 009 (FR-013 bis FR-018, FR-021), 020 (FR-018, Bezugstag),
  Release-Hinweise und Verzeichnis der Verarbeitungstätigkeiten MÜSSEN mit diesem Feature angepasst
  werden; im Verzeichnis auch die Nutzung archivierter Mandate für den rückwirkenden Einzug (FR-020).
  Die Release-Hinweise nennen, dass sich Beiträge gegenüber dem bisherigen Stand ändern können.

### Key Entities

- **Stichtag für Reduzierungen** (neu, Teil der Einstellungen Beitragseinzug): fester Tag mit Monat
  oder letzter Tag eines Monats, Zeitraum, Vermerk.
- **Beitragsrelevante Summe** (berechnet, nicht gespeichert): je Mandat und Wirtschaftsjahr aus Stand
  am Bezugstag und Stand am Stichtag.
- **Einzugslauf** (bestehend, 009): zusätzlich Bezugstag, Stichtag und Zahl der
  abweichenden und der archivierten Mandate.
- **Version** (bestehend, 020): unverändert; liefert „gültig ab“ und Gesamtsumme.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Für die Beispiele A bis D und alle Grenzfälle (Stichtag, Tag danach,
  28.02. und 29.02., zurückliegender Bezugstag, 0,00 €) stimmt der Beitrag auf den Cent.
- <a id="sc-002"></a>**SC-002**: Eine Reduzierung mit „gültig ab“ nach dem Stichtag senkt bei keinem
  Mandat mit Stand am Stichtag den Beitrag unter den Betrag aus diesem Stand.
- <a id="sc-003"></a>**SC-003**: 100 % der abweichenden Mandate stehen auf der Liste, kein anderes
  Mandat.
- <a id="sc-004"></a>**SC-004**: Ein Administrator ändert den Stichtag in unter 2 Minuten ohne neue
  Programmversion; die Beiträge früherer Wirtschaftsjahre ändern sich dadurch nicht.
- <a id="sc-005"></a>**SC-005**: Die Vorschau für 1.000 laufende Mandate mit je fünf abgeschlossenen
  Versionen erscheint in unter 10 Sekunden.
- <a id="sc-006"></a>**SC-006**: Kein Konto ohne die Rolle „Lastschrift“ erhält die Liste der
  abweichenden Mandate (Tests je Rolle über die Schnittstelle).
- <a id="sc-007"></a>**SC-007**: Ein im Januar mit Bezugstag 31.12. erstellter Einzug enthält dieselben
  Mandate und Beträge wie einer vom 31.12., wenn dazwischen weder Versionen, Kündigungen, Ausschlüsse,
  Rücknahmen, Einzugsermächtigungen noch Beitragseinstellungen erfasst oder geändert wurden.

## Assumptions

- Abschreibungen von Einzelstücken (019) ändern die Gesamtsumme nicht, weil der frei werdende Betrag
  in die Vorsorge geht. Sie brauchen deshalb keine eigene Beitragsregel; die offene Frage aus #93 ist
  damit beantwortet.
- „Tag des Einzugs“ in #93 ist der Bezugstag, nicht der Fälligkeitstag.
- Ein Bezugstag in der Zukunft ist nicht zulässig, weil sich Versionen und Kündigungen bis dahin noch
  ändern können. Weiter zurück als das vorige Wirtschaftsjahr geht es wie in 009 nicht.
- Die Nutzung archivierter Mandate ist auf den Einzug für einen Tag beschränkt, an dem ihr Vertrag noch
  lief; dafür werden die Angaben nach 004 FR-002 aufbewahrt.
- Mitglieder mit Lastschrift stehen nur dann mit Namen in der Vorschau, wenn ihre beitragsrelevante Summe
  abweicht. Ohne Namen und beide Summen ließe sich eine Rückfrage zum Beitrag nicht beantworten. Die Rolle
  „Lastschrift“ sieht diese Namen schon in der Datei.
- Ein früher gewählter Bezugstag im laufenden Jahr ergibt andere Beträge und umgeht vor dem Stichtag die
  Untergrenze. Gegenmaßnahmen: Bezugstag in Vorschau, Eintrag und Ereignis (FR-012, FR-019), Warnung vor
  einer weiteren Datei für das Jahr. Jochen hat dieses Restrisiko am 2026-12-25 angenommen.
- Der Stichtag hat immer eine Voreinstellung. Er gehört deshalb nicht zu den Einstellungen, die vor dem
  Anlegen von Mandaten gepflegt sein müssen.
- Die Regel gilt ab dem Einspielen für jede neue Erzeugung, auch für das vorige Wirtschaftsjahr.
  Bereits erzeugte Dateien bleiben unberührt.
- Der Hinweis erscheint nur im Abschlussdialog, nicht dauerhaft am Mandat und nicht auf dem
  Versicherungsschein.

## Out of Scope

- Gekündigtes Mandat vorzeitig auf 0,00 € setzen und Rücknahme der Kündigung (#94).
- Einhebegebühr der Vertrauenspersonen (#88); ob sie dieselbe beitragsrelevante Summe nutzt, klärt #88.
- Beitragsrelevante Summe im Verwendungszweck oder in einem Schreiben an das Mitglied.
- Automatische Umstellung auf Barzahler nach einer Rücklastschrift und der Hinweis dazu am Mandat (#81);
  hier zählt nur, ob das Mandat eine Einzugsermächtigung hat.
- Teilbeträge bei unterjährigem Beginn oder Ende (wie 009).
