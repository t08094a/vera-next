# Feature Specification: Unterschriebene Dokumente am Mandat ablegen

**Feature Branch**: `b-/project-thread-rhfsqu`

**Created**: 2026-12-29

**Status**: Draft

**Issue**: [#60](https://github.com/t08094a/vera-next/issues/60)

**Input**: User description: "Issue #60 „Unterschriebene Dokumente ablegen (Deckblatt, Einzugsermächtigung, …)“: Unterschriebene
Dokumente lassen sich als Scan oder Foto (PDF oder Bild) am Mandat ablegen und dem Mandat und gegebenenfalls einer Version
zuordnen. Die Dokumentart ist wählbar. Ansehen und Herunterladen nur für Berechtigte, Lesezugriffe werden protokolliert. Dateien
werden wie Mandatsinhalte verschlüsselt, Typ und Größe werden geprüft, Aufbewahrung und Löschung sind je Dokumentart geregelt.
Offen: Welche Dokumentarten gibt es, und wird ein in VERA unterschriebenes Dokument (#59) automatisch abgelegt?"

## Clarifications

### Session 2026-12-29

Die ersten beiden Fragen hat Jochen entschieden. Die übrigen hat Claude als **vorläufige Annahme** entschieden, Jochen bestätigt
oder ändert sie im Review.

- Q: Welche Dokumentarten gibt es? → A (Jochen): Versicherungsschein, SEPA-Lastschriftmandat, Empfangsbestätigung,
  Beratungsprotokoll und Sonstiges mit eigener Bezeichnung (FR-001, FR-002).
- Q: Wie lange werden die Dokumente nach dem Vertragsende aufbewahrt? → A (Jochen): Versicherungsschein und
  SEPA-Lastschriftmandat wie das Mandat bis X+10, die übrigen bis X+3 (FR-040).
- Q: Wird ein in VERA unterschriebenes Dokument automatisch abgelegt? → A (vorläufig): Das entscheidet #59; diese Ablage nimmt nur
  hochgeladene Dateien an (Assumptions).
- Q: Lässt sich ein abgelegtes Dokument ersetzen? → A (vorläufig): Nein. Entfernen und neu ablegen genügt und ergibt ein klares
  Protokoll (FR-020).
- Q: Was gilt an archivierten Mandaten? → A (vorläufig): Dasselbe, was Jochen für Schreiben entschieden hat: nachreichen bis X+3,
  Nachgereichtes 24 Stunden lang entfernbar (FR-021; 030 FR-014).

## Ausgangslage

- VERA druckt zu einer abgeschlossenen Version Versicherungsschein, Inhalt und Anlagen (021, 036, 041). Unterschrieben werden der
  Versicherungsschein, das SEPA-Lastschriftmandat und die Empfangsbestätigung, je nach Text des Vereins auch das
  Beratungsprotokoll. Die unterschriebenen Blätter liegen heute auf Papier oder außerhalb von VERA.
- Eingescannte Schreiben gibt es bisher nur zu Kündigung und Rücknahme (030), je Vorgang eines. Prüfung der Dateien,
  Verschlüsselung und Vorschau (032) sind dafür vorhanden.
- Eine Unterschrift in VERA (#59) und ein Zugang der Geschäftsstelle (#78) bestehen noch nicht.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Unterschriebenes Dokument ablegen (Priority: P1)

Die Vertrauensperson hat eine Version abgeschlossen, den Versicherungsschein gedruckt und vom Mitglied unterschreiben lassen. Sie
fotografiert oder scannt ihn, wählt Art und Version und legt ihn am Mandat ab.

**Why this priority**: Kern von #60 und Voraussetzung für #78.

**Independent Test**: Eine Version abschließen, zu jeder Art ein PDF oder Bild ablegen und die Liste am Mandat prüfen.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit abgeschlossener Version 2, **When** ein PDF als „Versicherungsschein“ zu Version 2 abgelegt wird,
   **Then** steht es im Bereich „Unterschriebene Dokumente“ mit Art, Version, Format, Größe und Tag der Ablage.
2. **Given** der Dialog zum Ablegen, **When** „Versicherungsschein“ gewählt ist, **Then** ist die letzte abgeschlossene Version
   vorgewählt, und ohne Version lässt es sich nicht ablegen.
3. **Given** die Art „Sonstiges“, **When** keine Bezeichnung angegeben ist, **Then** wird das Ablegen am Feld abgewiesen.
4. **Given** eine Datei mit falschem Inhalt, zu großer Größe, zu vielen Seiten, Passwortschutz oder aktiven Inhalten, **When** sie
   abgelegt werden soll, **Then** nennt VERA den Grund, speichert nichts, und die übrigen Eingaben bleiben stehen.
5. **Given** ein Mandat, dessen Version 1 noch offen ist, **Then** lässt sich „Versicherungsschein“ nicht wählen, und VERA nennt den
   Grund; die übrigen Arten sind möglich.
6. **Given** in einem anderen Fenster ist dasselbe Mandat zum Bearbeiten geöffnet, **When** hier ein Dokument abgelegt wird,
   **Then** lässt sich dort weiter speichern.

---

### User Story 2 - Ansehen und herunterladen (Priority: P1)

Die Vertrauensperson sieht ein abgelegtes Dokument direkt in VERA an oder lädt es herunter.

**Why this priority**: Ohne Zugriff ist die Ablage kein Nachweis.

**Independent Test**: Ein PDF und ein Bild ansehen und herunterladen; als andere Vertrauensperson versuchen; Protokoll prüfen.

**Acceptance Scenarios**:

1. **Given** ein abgelegtes Dokument, **When** es angesehen wird, **Then** erscheint es in der Vorschau mit Art, Mandatsnummer und
   Version, ohne Links, Formulare und Skripte.
2. **Given** dasselbe Dokument, **When** es heruntergeladen wird, **Then** ist ein PDF unverändert, und der Dateiname besteht aus
   Art, Mandatsnummer und gegebenenfalls Version.
3. **Given** eine andere Vertrauensperson, ein Administrator oder eine geratene Kennung, **When** ein Dokument abgerufen wird,
   **Then** verhält sich VERA, als gäbe es das Mandat nicht.
4. **Given** jeder Abruf, **Then** steht er vor der Ausgabe im Zugriffsprotokoll; ohne Eintrag gibt es keine Ausgabe.

---

### User Story 3 - Falsch abgelegtes Dokument entfernen (Priority: P1)

Die Vertrauensperson hat das falsche Blatt, die falsche Art oder die falsche Version gewählt. Sie entfernt das Dokument und legt es
richtig ab.

**Why this priority**: Fremde Unterlagen an einem Mandat sind ein Datenschutzverstoß und müssen sich sofort beheben lassen.

**Independent Test**: Ein Dokument ablegen und entfernen; prüfen, dass Datei und Eintrag weg sind und das Protokoll beides nennt.

**Acceptance Scenarios**:

1. **Given** ein nicht archiviertes Mandat, **When** ein Dokument nach einer Nachfrage entfernt wird, **Then** ist die Datei
   gelöscht, und Ablegen und Entfernen stehen im Änderungsprotokoll.
2. **Given** die Nachfrage, **Then** nennt sie Mandatsnummer, Versicherungsnehmer, Art und Version; bei Abbruch ändert sich nichts.
3. **Given** das Dokument wurde in einem anderen Fenster schon entfernt, **When** es hier entfernt wird, **Then** sagt VERA, dass es
   nicht mehr vorhanden ist, und lädt die Liste neu.

---

### User Story 4 - An einem archivierten Mandat nachreichen (Priority: P2)

Ein Blatt taucht erst nach dem Jahreswechsel auf. Die Vertrauensperson legt es am archivierten Mandat ab.

**Why this priority**: Seltener, folgt aber denselben Regeln wie Schreiben (030 FR-014).

**Independent Test**: An einem archivierten Mandat ablegen, innerhalb und nach 24 Stunden entfernen, nach Fristende ablegen.

**Acceptance Scenarios**:

1. **Given** ein archiviertes Mandat vor Ablauf von X+3, **When** ein Dokument abgelegt wird, **Then** weist VERA vorher darauf hin,
   dass es sich nur 24 Stunden lang entfernen lässt.
2. **Given** ein vor der Archivierung oder vor mehr als 24 Stunden abgelegtes Dokument, **When** das Entfernen übermittelt wird,
   **Then** wird es abgewiesen und als Sicherheitsereignis protokolliert.
3. **Given** ein archiviertes Mandat nach dem 31.12. X+3, **Then** lässt sich nichts mehr ablegen.

---

### User Story 5 - Aufbewahrung je Dokumentart (Priority: P1)

Nach dem Vertragsende löscht VERA die Dokumente von selbst, sobald ihre Frist abläuft.

**Why this priority**: Akzeptanzkriterium von #60 und Pflicht nach DSGVO.

**Independent Test**: Löschlauf für X+4 und X+11 mit Dokumenten aller Arten.

**Acceptance Scenarios**:

1. **Given** ein archiviertes Mandat mit Dokumenten aller Arten, **When** der Löschlauf ab dem 1.1. X+4 läuft, **Then** sind
   Empfangsbestätigung, Beratungsprotokoll und Sonstiges gelöscht, Versicherungsschein und SEPA-Lastschriftmandat noch da.
2. **Given** dasselbe Mandat, **When** der Löschlauf ab dem 1.1. X+11 läuft, **Then** ist kein Dokument mehr vorhanden.
3. **Given** eine Löschsperre, **Then** bleibt alles erhalten, solange sie gilt.
4. **Given** eine Fehlanlage oder ein Widerspruch, **Then** sind alle Dokumente sofort mit dem Mandat gelöscht.

### Edge Cases

- Mehrseitiges Dokument als einzelne Fotos: Zu Art und Version sind mehrere Dateien möglich; VERA empfiehlt ein PDF.
- Zwei Fenster legen gleichzeitig ab: Beide Dokumente entstehen.
- Das Mandat wird während des Ablegens gelöscht, eingeschränkt oder archiviert: Es entsteht keine Datei ohne Mandat; es gelten die
  Regeln des neuen Zustands.
- Schlüsselwechsel während des Ablegens: Das Dokument ist danach lesbar oder das Ablegen wurde abgewiesen.
- Wechsel des Versicherungsnehmers (042): Dokumente bleiben am Mandat, auch die des bisherigen.
- Widerruf der Einzugsermächtigung (027, 042): Das abgelegte SEPA-Lastschriftmandat bleibt als Nachweis früherer Einzüge.
- Ein Mandat mit 200 Dokumenten oder zusammen 200 MB: Das nächste wird abgewiesen, VERA nennt die Grenze.
- Das Mandat wird archiviert, während der Dialog offen ist: VERA nennt die Folge und lässt das Ablegen bestätigen.
- Die Bezeichnung enthält Steuerzeichen oder ist länger als 100 Zeichen: abgewiesen am Feld.

## Requirements *(mandatory)*

### Functional Requirements

#### Ablegen

- <a id="fr-001"></a>**FR-001**: VERA MUSS fünf Arten unterschriebener Dokumente kennen: „Versicherungsschein“ (Deckblatt),
  „SEPA-Lastschriftmandat“, „Empfangsbestätigung“, „Beratungsprotokoll“ und „Sonstiges“.
- <a id="fr-002"></a>**FR-002**: „Sonstiges“ MUSS eine Bezeichnung mit 1 bis 100 Zeichen haben, ohne Steuer- und unsichtbare
  Formatzeichen; Leerraum am Rand entfällt, Unzulässiges wird abgewiesen und nicht geändert. Andere Arten DÜRFEN keine haben.
- <a id="fr-003"></a>**FR-003**: Ein „Versicherungsschein“ MUSS einer abgeschlossenen Version des Mandats zugeordnet sein. Bei allen
  anderen Arten ist die Zuordnung freiwillig. Offene und nicht vorhandene Versionen MÜSSEN abgewiesen werden. Eine
  aufgehobene Version (045 FR-014) bleibt wählbar, weil ihr unterschriebener Schein ein Nachweis bleibt, und ist gekennzeichnet.
- <a id="fr-004"></a>**FR-004**: Je Dokument MUSS genau eine Datei abgelegt werden: ein PDF mit höchstens 20 Seiten oder ein Bild
  (JPEG oder PNG) mit höchstens 40 Megapixeln, jeweils höchstens 10 MB. Zu derselben Art und Version sind mehrere Dokumente möglich,
  je Mandat höchstens 200 und zusammen höchstens 200 MB. Das sind technische Schutzgrenzen.
- <a id="fr-005"></a>**FR-005**: Für die Prüfung MÜSSEN die Regeln aus 030 FR-012 gelten: Erkennung am Inhalt; Passwortschutz,
  Skripte, eingebettete Dateien und automatische Aktionen abgewiesen; Umfang beim Entpacken begrenzt; Bilder ohne Metadaten neu
  geschrieben, PDFs unverändert. Eine nicht vollständig prüfbare Datei MUSS abgewiesen werden.
- <a id="fr-006"></a>**FR-006**: Das Ablegen MUSS auf dem Handy auch über die Kamera möglich sein. An der Dateiauswahl MUSS stehen,
  dass nur das unterschriebene Dokument dieses Mandats hochgeladen werden soll, keine Ausweise und keine Gesundheitsangaben.
- <a id="fr-007"></a>**FR-007**: Ablegen und Entfernen DÜRFEN weder Inhalt, Version noch Bearbeitungsstand des Mandats ändern. Wer das
  Mandat gleichzeitig bearbeitet, MUSS weiter speichern können.
- <a id="fr-008"></a>**FR-008**: Den ursprünglichen Dateinamen DARF VERA weder übertragen noch speichern.

#### Anzeigen

- <a id="fr-010"></a>**FR-010**: Die Mandatsseite MUSS alle Dokumente mit Art, Bezeichnung, Version, Format, Größe und Tag der Ablage
  zeigen, die neuesten zuerst, oder sagen, dass keines abgelegt ist.
- <a id="fr-011"></a>**FR-011**: Jedes Dokument MUSS sich in der Vorschau (032, als fremde Datei) ansehen und herunterladen lassen. Der
  vorgeschlagene Dateiname MUSS aus Art, Mandatsnummer und gegebenenfalls Version bestehen, nie aus der Bezeichnung.

#### Entfernen und archivierte Mandate

- <a id="fr-020"></a>**FR-020**: Bis zur Archivierung MUSS sich jedes Dokument nach einer Nachfrage entfernen lassen; die Datei MUSS
  dann gelöscht sein. Ersetzen gibt es nicht: Das falsche Dokument wird entfernt, das richtige neu abgelegt.
- <a id="fr-021"></a>**FR-021**: An einem archivierten Mandat MUSS das Ablegen nach einer Bestätigung bis zum 31.12. X+3 möglich sein
  (X: Jahr des Vertragsendes) und das Entfernen nur für dort abgelegte Dokumente bis 24 Stunden nach dem Ablegen. Jede andere
  Änderung MUSS abgewiesen werden. Das ist wie 030 FR-014 eine Ausnahme von 001 FR-028 und dort zu vermerken.

#### Schutz und Nachweis

- <a id="fr-030"></a>**FR-030**: Nur die zuständige Vertrauensperson DARF Dokumente sehen, ablegen, abrufen und entfernen. Fremde,
  gelöschte, eingeschränkte und unbekannte Mandate und Dokumente MÜSSEN sich gleich verhalten (001 FR-013). Administratoren haben
  keinen Zugriff.
- <a id="fr-031"></a>**FR-031**: Datei und Bezeichnung MÜSSEN wie Mandatsinhalte mit dem Schlüssel des Mandats verschlüsselt sein und
  bei einem Schlüsselwechsel mitgeführt werden.
- <a id="fr-032"></a>**FR-032**: Die Auslieferung MUSS immer als Download erfolgen, mit dem beim Prüfen erkannten Format und ohne
  Zwischenspeicherung.
- <a id="fr-033"></a>**FR-033**: Die Liste und jeder Abruf eines Dokuments MÜSSEN vor der Ausgabe als Lesezugriff protokolliert sein
  und zu den 300 Lesezugriffen je 10 Minuten zählen (001 FR-045, ADR 0007).
- <a id="fr-034"></a>**FR-034**: Ablegen und Entfernen MÜSSEN mit Art und Version, aber ohne Bezeichnung, Inhalt und Dateinamen im
  Änderungsprotokoll stehen. Datei, Eintrag und Protokoll entstehen gemeinsam oder gar nicht.
- <a id="fr-035"></a>**FR-035**: Abgewiesene Dateien und abgewiesene Versuche an archivierten oder fremden Mandaten MÜSSEN als
  Sicherheitsereignis protokolliert werden, ohne Inhalt und Bezeichnung. Dateien über 10 MB werden abgewiesen, bevor VERA sie liest,
  und nicht protokolliert (030 FR-024).
- <a id="fr-036"></a>**FR-036**: Je Vertrauensperson und Kalendertag sind höchstens 100 Vorgänge erlaubt (Ablegen, auch nach dem Inhalt
  abgewiesene Dateien, und Entfernen), getrennt von den Schreiben gezählt; feste Schutzgrenze.
- <a id="fr-037"></a>**FR-037**: Bezeichnung, Art und Version DÜRFEN nicht in Adressen, Logs oder im Speicher des Browsers stehen.

#### Aufbewahrung

- <a id="fr-040"></a>**FR-040**: Versicherungsschein und SEPA-Lastschriftmandat MÜSSEN so lange wie das Mandat aufbewahrt werden (bis
  31.12. X+10). Empfangsbestätigung, Beratungsprotokoll und Sonstiges MÜSSEN mit der Kürzung ab dem 1.1. X+4 gelöscht werden.
- <a id="fr-041"></a>**FR-041**: Bei Löschung, Fehlanlage und Widerspruch MÜSSEN alle Dokumente in demselben Vorgang gelöscht werden.
  Dateien ohne Mandat DÜRFEN nicht entstehen. In Sicherungen verschwinden sie nach höchstens 35 Tagen (004 FR-015).
- <a id="fr-042"></a>**FR-042**: Der Export an die Finanzbehörde und der Vollexport (005) enthalten weder Dateien noch ihr Ablegen und
  Entfernen, wie bei Schreiben (030 FR-032).
- <a id="fr-043"></a>**FR-043**: 001 (FR-028), 004 (FR-002, FR-003), Aufbewahrungskonzept, Sicherheitsinventar, Risikoliste, ADR 0031,
  Anleitung zu den Datenbankrechten und Release-Hinweise MÜSSEN angepasst werden.

#### Nutzung durch andere Features

- <a id="fr-050"></a>**FR-050**: Die unterschriebenen Versicherungsscheine einer Version MÜSSEN sich innerhalb von VERA über eine
  veröffentlichte Schnittstelle lesen lassen, für #78. Wer sie benutzt, verantwortet Recht und Zugriffsprotokoll; die Schnittstelle
  liefert nichts zu eingeschränkten, reduzierten oder gelöschten Mandaten. Bis #78 ruft sie niemand auf.

#### Bedienung

- <a id="fr-060"></a>**FR-060**: Der Bereich und die Dialoge MÜSSEN WCAG 2.2 AA erfüllen, mit der Tastatur bedienbar und ab 320
  Bildpunkten Breite nutzbar sein.

### Key Entities

- **Unterschriebenes Dokument**: eine Datei (PDF oder Bild) zu genau einem Mandat mit Art, optionaler Version, Bezeichnung (nur
  „Sonstiges“), Format, Größe, Zeitpunkt der Ablage und dem Kennzeichen, ob es am archivierten Mandat abgelegt wurde.
- **Dokumentart**: eine der fünf Arten aus FR-001; bestimmt Zuordnung und Aufbewahrung.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Ein vorhandener Scan ist von der Mandatsseite aus in unter einer Minute abgelegt.
- **SC-002**: 100 % der geprüften Zugriffe auf fremde Dokumente (Liste, Ablegen, Abrufen, Entfernen, geratene Kennung) werden ohne
  Hinweis auf ihre Existenz abgewiesen.
- **SC-003**: Keine der geprüften unzulässigen Dateien (falscher Inhalt, zu groß, zu viele Seiten, Passwort, Skript, eingebettete
  Datei) wird gespeichert.
- **SC-004**: Ein Dokument von 10 MB steht am Server in höchstens 3 Sekunden bereit.
- **SC-005**: Nach der Löschung eines Mandats ist keines seiner Dokumente mehr vorhanden; nach der Kürzung nur noch die zwei Arten mit
  langer Frist.
- **SC-006**: Die automatische Prüfung der Barrierefreiheit meldet auf der geänderten Seite keine Verstöße.

## Assumptions

- **Unterschrift in VERA (#59)**: Gibt es noch nicht. Ob ein dort unterschriebenes Dokument automatisch hier abgelegt wird,
  entscheidet #59; Arten und Zuordnung zur Version sind darauf vorbereitet.
- VERA prüft nicht, ob ein Dokument unterschrieben ist oder inhaltlich zu Mandat, Art und Version passt.
- Das Datum der Unterschrift wird nicht erfasst; es steht auf dem Dokument.
- Zweck ist der Nachweis von Vertrag, Einzugsermächtigung und Übergabe der Unterlagen; Grundlage ist Art. 6 Abs. 1 lit. b und c
  DSGVO (vom Verantwortlichen zu bestätigen, P-12).
- Ein Virenscanner ist nicht vorgesehen (R-26). In diesem Feature sieht eine Datei nur, wer für das Mandat zuständig ist. #78 öffnet
  sie für andere und muss R-26 und R-28 vorher neu entscheiden lassen.
- Es gibt noch keine echten Mandate; ein Nachtragen in großer Zahl ist nicht vorgesehen.

## Out of Scope

- Unterschreiben in VERA (#59), Zugang und Meldungen der Geschäftsstelle (#78), Prüfcode (#73).
- Kündigungs- und Rücknahmeschreiben (030); sie bleiben am Vorgang der Kündigung.
- Texterkennung, Zusammenfügen mehrerer Bilder, Erinnerung an fehlende Unterschriften, Ablegen für mehrere Mandate zugleich.
