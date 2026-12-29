# Feature Specification: Kündigung und Rücknahme mit Termin und Schreiben

**Feature Branch**: `030-kuendigung-ruecknahme-schreiben`

**Created**: 2026-12-26

**Status**: Draft

**Issue**: [#95](https://github.com/t08094a/vera-next/issues/95)

**Input**: User description: "Issue #95 „Kündigung und Rücknahme: Termin erfassen, Schreiben optional
eingescannt speichern“. Eine Kündigung lässt sich wie bisher bis zur Archivierung des Mandats zurücknehmen
(001 FR-064), nur schriftlich. Neu: Die Rücknahme wird mit ihrem Termin (Eingangsdatum des
Rücknahmeschreibens) erfasst; ohne Termin keine Rücknahme; nicht in der Zukunft, nicht vor dem Eingang der
Kündigung. Das eingescannte Rücknahmeschreiben und ebenso das eingescannte Kündigungsschreiben (PDF oder
Bild) lassen sich optional hochladen, auch nachträglich; verschlüsselt am Mandat gespeichert, Prüfung von Typ
und Größe, Lesezugriffe protokolliert. Archivierte Mandate: keine Rücknahme. Termin und Verweis auf das
Schreiben stehen im Änderungsprotokoll; das Mandat zeigt die Rücknahme mit Termin und Schreiben. Die Schreiben
werden so lange aufbewahrt wie das Mandat und mit ihm gelöscht (004). Abgrenzung: Information der
Geschäftsstelle ist #78, vorzeitig auf 0,00 € setzen ist #94, allgemeine Dokumentablage ist #60, PDF-Vorschau
ist #61."

## Clarifications

### Session 2026-12-26

- Q: Wie wird eine falsch erfasste Kündigung berichtigt, zu der es kein Rücknahmeschreiben gibt? → A (Jochen):
  Eigene Funktion „Kündigung irrtümlich erfasst“: entfernt sie nach Nachfrage ohne Termin und Schreiben, solange
  das Mandat nicht archiviert ist; eigener Vorgang im Änderungsprotokoll, keine Rücknahme (FR-006, FR-007).
- Q: Darf ein Schreiben nach der Archivierung nachgereicht werden? → A (Jochen): Ja, nur ein fehlendes, bis das
  Mandat ab dem 1.1. X+4 gesperrt ist. Alles andere bleibt unveränderbar, auch Ersetzen und Entfernen (FR-014).
  Ergänzt, siehe unten: Entfernen in den ersten 24 Stunden.
- Q: Wie viele Dateien je Schreiben? → A (Jochen): Eine, ein PDF (auch mehrseitig) oder ein Bild (FR-010).
- Q: Wie wird eine falsch erfasste Rücknahme berichtigt? → A (Jochen): Eigene Funktion „Rücknahme irrtümlich
  erfasst“: Die Kündigung gilt wieder mit Eingang, Vertragsende und Schreiben, das Rücknahmeschreiben wird gelöscht; nur
  für die letzte Rücknahme und solange nicht erneut gekündigt wurde; Warnung, wenn das Mandat dadurch sofort archiviert
  wird (FR-008).
- Q (Checkliste, CHK012): Was gilt, wenn an einem archivierten Mandat das falsche Schreiben abgelegt wurde? → A (Jochen):
  Es lässt sich 24 Stunden lang nach dem Nachreichen wieder entfernen, mit Protokolleintrag (FR-014).
- Aus der Checkliste ergänzt (Jochen, 2026-12-26): Schutz vor stark komprimierten PDFs, Verweise in PDFs, Metadaten von
  PDFs, Umgang mit nicht prüfbaren Dateien (FR-012), Hinweis gegen Sterbeurkunden (FR-011), Zahlen der Nutzungsgrenzen
  (FR-025), Inhalt des Lesezugriffs (FR-022) und der Sicherheitsereignisse (FR-024), Auslieferung (FR-021), Zweck und
  Grundlage (FR-030), Frist für Reste und Sicherungen (FR-031, SC-006), Unterlagen (FR-033).

## Ausgangslage

- Eine Kündigung wird mit Eingangsdatum und Art erfasst; VERA bestimmt das Vertragsende (001 FR-027, FR-063).
- Bis zur Archivierung lässt sie sich nach einer Nachfrage zurücknehmen (001 FR-064). VERA fragt dabei kein
  Datum ab. Danach zeigt das Mandat weder die Kündigung noch die Rücknahme; beides steht nur im
  Änderungsprotokoll, das in der Oberfläche nicht zu sehen ist.
- Dieselbe Funktion dient heute auch dazu, eine falsch erfasste Kündigung zu berichtigen.
- Schreiben lassen sich nicht ablegen. Dateien am Mandat gibt es bisher nur als Fotos von Positionen (010).
- Archivierte Mandate sind unveränderbar (001 FR-028).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Rücknahme mit Termin erfassen (Priority: P1)

Ein Mitglied hat gekündigt und nimmt die Kündigung schriftlich zurück. Die Vertrauensperson erfasst die
Rücknahme mit dem Tag, an dem das Schreiben eingegangen ist. Das Mandat läuft weiter und zeigt, wann gekündigt
und wann zurückgenommen wurde.

**Why this priority**: Kern von #95. Ohne Termin lässt sich nicht belegen, ob die Rücknahme rechtzeitig war.

**Independent Test**: Ein Mandat kündigen, die Rücknahme ohne, mit falschem und mit richtigem Termin erfassen,
danach Mandat und Änderungsprotokoll prüfen.

**Acceptance Scenarios**:

1. **Given** ein gekündigtes, nicht archiviertes Mandat mit Eingang der Kündigung am 10.03., **When** die
   Rücknahme mit Eingang am 02.05. erfasst und bestätigt wird, **Then** hat das Mandat kein Vertragsende mehr und
   zeigt die Kündigung vom 10.03. mit ihrer Rücknahme vom 02.05.
2. **Given** dasselbe Mandat, **When** kein Termin, ein Termin in der Zukunft oder einer vor dem 10.03. angegeben
   wird, **Then** wird die Rücknahme abgewiesen, VERA nennt den Grund am Feld, und nichts ändert sich.
3. **Given** dasselbe Mandat, **When** der Termin der 10.03. oder der heutige Tag ist, **Then** wird die Rücknahme
   angenommen.
4. **Given** ein archiviertes Mandat, **When** dennoch eine Rücknahme übermittelt wird, **Then** wird sie
   abgewiesen und der Versuch protokolliert.
5. **Given** eine zurückgenommene Kündigung, **When** das Mitglied erneut kündigt, **Then** zeigt das Mandat die
   neue Kündigung und weiterhin die frühere mit ihrer Rücknahme.

---

### User Story 2 - Schreiben beim Erfassen oder später ablegen (Priority: P1)

Die Vertrauensperson hat das Kündigungsschreiben eingescannt oder mit dem Handy fotografiert. Sie legt es gleich
beim Erfassen ab oder holt es später nach. Zur Rücknahme geht das genauso.

**Why this priority**: Das Schreiben ist der Nachweis. Kündigung und Rücknahme sind nur schriftlich gültig.

**Independent Test**: Zu Kündigung und Rücknahme je ein PDF und ein Bild ablegen, beim Erfassen und nachträglich,
öffnen, ersetzen und entfernen.

**Acceptance Scenarios**:

1. **Given** der Dialog „Kündigung erfassen“, **When** zusätzlich ein PDF gewählt und bestätigt wird, **Then** ist
   die Kündigung erfasst und das Mandat bietet ihr Schreiben zum Öffnen an.
2. **Given** eine Kündigung oder Rücknahme ohne Schreiben, **Then** steht dort „Schreiben nicht hinterlegt“, und es
   lässt sich nachreichen.
3. **Given** ein hinterlegtes Schreiben an einem nicht archivierten Mandat, **When** es ersetzt oder entfernt wird,
   **Then** fragt VERA nach, danach ist die bisherige Datei gelöscht und der Vorgang protokolliert.
4. **Given** eine Datei mit falschem Inhalt, zu großer Größe oder Passwortschutz, **When** sie hochgeladen wird,
   **Then** wird sie abgewiesen, VERA nennt den Grund und die erlaubten Formate, und ein vorhandenes Schreiben
   bleibt.
5. **Given** die Kündigung ist erfasst, das Hochladen ihres Schreibens scheitert, **Then** bleibt die Kündigung
   erfasst, und VERA sagt, dass nur das Schreiben fehlt und nachgereicht werden kann.

---

### User Story 3 - Falsch erfasste Kündigung oder Rücknahme berichtigen (Priority: P1)

Die Vertrauensperson hat beim falschen Mandat eine Kündigung erfasst oder sich im Eingangsdatum vertippt. Sie
entfernt die Kündigung als irrtümlich erfasst und erfasst sie bei Bedarf neu. Ebenso macht sie eine falsch erfasste
Rücknahme ungeschehen; die Kündigung gilt dann wieder.

**Why this priority**: Sobald die Rücknahme einen Termin verlangt, gäbe es sonst keinen ehrlichen Weg mehr, einen
Fehler zu berichtigen.

**Independent Test**: Eine Kündigung mit Schreiben erfassen, als irrtümlich entfernen und prüfen, dass Mandat und
Schreiben bereinigt sind und das Protokoll den eigenen Vorgang nennt. Dasselbe mit einer Rücknahme.

**Acceptance Scenarios**:

1. **Given** ein gekündigtes, nicht archiviertes Mandat, **When** „Kündigung irrtümlich erfasst“ gewählt und
   bestätigt wird, **Then** hat das Mandat kein Vertragsende mehr, zeigt diese Kündigung nicht mehr, und ihr
   Schreiben ist gelöscht.
2. **Given** dieser Vorgang, **Then** steht er im Änderungsprotokoll als eigener Vorgang mit den bisherigen Werten,
   nicht als Rücknahme.
3. **Given** die Nachfrage, **When** abgebrochen wird, **Then** ändert sich nichts.
4. **Given** ein archiviertes Mandat, **Then** gibt es beide Funktionen nicht, und ein übermittelter Versuch wird
   abgewiesen und protokolliert.
5. **Given** eine zurückgenommene Kündigung vom 10.03. mit Schreiben, **When** „Rücknahme irrtümlich erfasst“ bestätigt
   wird, **Then** gilt die Kündigung wieder mit Eingang 10.03., demselben Vertragsende und ihrem Schreiben; das
   Rücknahmeschreiben ist gelöscht.
6. **Given** nach der Rücknahme wurde erneut gekündigt, **Then** gibt es „Rücknahme irrtümlich erfasst“ für die
   frühere Rücknahme nicht, und ein übermittelter Versuch wird abgewiesen.
7. **Given** das Vertragsende der zurückgenommenen Kündigung liegt in einem früheren Jahr, **When** „Rücknahme
   irrtümlich erfasst“ gewählt wird, **Then** warnt VERA vor der Bestätigung, dass das Mandat damit sofort und endgültig
   archiviert wird; nach der Bestätigung ist es archiviert.

---

### User Story 4 - Schreiben an einem archivierten Mandat nachreichen (Priority: P2)

Eine rechtzeitig eingegangene Kündigung wurde erst im Folgejahr erfasst, das Mandat war damit sofort archiviert.
Die Vertrauensperson reicht das Schreiben nach.

**Why this priority**: Seltener, aber gerade bei archivierten Mandaten ist das Schreiben der wichtigste Nachweis.

**Independent Test**: Ein archiviertes Mandat öffnen, ein fehlendes Schreiben ergänzen und prüfen, dass es sich
nicht ersetzen und nur in den ersten 24 Stunden entfernen lässt.

**Acceptance Scenarios**:

1. **Given** ein archiviertes Mandat mit einer Kündigung ohne Schreiben, **When** ein Schreiben gewählt wird,
   **Then** nennt VERA vor dem Ablegen Datei, Mandatsnummer und Versicherungsnehmer und sagt, dass es sich danach
   nicht ersetzen und nur 24 Stunden lang entfernen lässt.
2. **Given** die Bestätigung, **Then** ist das Schreiben hinterlegt, alle anderen Angaben sind unverändert.
3. **Given** ein archiviertes Mandat mit einem Schreiben, das vor der Archivierung oder vor mehr als 24 Stunden abgelegt
   wurde, **When** Ersetzen oder Entfernen übermittelt wird, **Then** wird es abgewiesen und protokolliert.
4. **Given** ein vor weniger als 24 Stunden nachgereichtes Schreiben, **When** es nach einer Nachfrage entfernt wird,
   **Then** ist die Datei gelöscht, das Entfernen steht im Änderungsprotokoll, und ein Schreiben lässt sich wieder ergänzen.

### Edge Cases

- Kündigung und Rücknahme gehen am selben Tag ein: erlaubt.
- Eine Kündigung beim falschen Mandat wurde auch noch zurückgenommen: erst die Rücknahme, dann die Kündigung als
  irrtümlich erfasst entfernen (FR-008, FR-006).
- Mehrfach gekündigt und zurückgenommen: Das Mandat zeigt alle Vorgänge, den neuesten zuerst.
- Ein Ausschluss wegen Nichtzahlung nach einer Kündigung ersetzt das Vertragsende (001 FR-069). Die Kündigung bleibt
  mit ihrem Schreiben als früherer Vorgang sichtbar. Zum Ausschluss selbst gibt es kein Schreiben.
- Zwei Fenster: Nimmt eines die Kündigung zurück, während das andere ein Schreiben ablegt, gewinnt der erste
  Vorgang; der zweite wird als veraltet abgewiesen, keine Datei bleibt übrig (001 FR-026).
- Das Mandat wird während des Hochladens archiviert (Jahreswechsel): Es gelten die Regeln für archivierte Mandate.
- Eine Kündigung, die sofort archiviert, wird zusammen mit einem Schreiben erfasst: Das Schreiben gilt als nachgereicht.
  Die Nachfrage vor der Archivierung nennt dann auch die Datei; eine zweite Nachfrage gibt es nicht.
- Mehrseitiges Schreiben als einzelne Fotos: VERA nimmt eine Datei je Schreiben und nennt PDF als Weg für mehrere
  Seiten.
- Fehlanlage oder Widerspruch nach einer Rücknahme (001 FR-066, FR-068): Die Schreiben werden mit dem Mandat gelöscht.
- Mandate, deren Kündigung vor diesem Feature erfasst wurde: Sie lassen sich wie neue zurücknehmen und um ein
  Schreiben ergänzen. Frühere Rücknahmen ohne Termin werden nicht nachgetragen.

## Requirements *(mandatory)*

### Functional Requirements

#### Rücknahme

- <a id="fr-001"></a>**FR-001**: Eine Rücknahme MUSS den Termin enthalten, an dem das Rücknahmeschreiben eingegangen
  ist. Maßgeblich ist der früheste Eingang bei der Vertrauensperson oder bei der Geschäftsstelle (wie 001 FR-027).
  Ohne Termin DARF keine Rücknahme möglich sein.
- <a id="fr-002"></a>**FR-002**: Der Termin DARF weder in der Zukunft noch vor dem Eingang der Kündigung liegen; beide
  Grenztage sind erlaubt. Tage gelten nach Europe/Berlin. Eine Ablehnung MUSS den Grund am Feld nennen.
- <a id="fr-003"></a>**FR-003**: Die Frist bleibt die aus 001 FR-064: bis zur Archivierung, ohne weitere Frist. Vor der
  Rücknahme MUSS VERA nachfragen und darauf hinweisen, dass sie nur schriftlich gilt und das Vertragsende entfällt.
  *(ergänzt durch [045 FR-013 und FR-017](../045-mandat-auf-null-setzen/spec.md): Eine Version über 0,00 € wird dabei aufgehoben; die
  Nachfrage nennt es.)*
- <a id="fr-004"></a>**FR-004**: Eine zurückgenommene Kündigung MUSS mit Eingang, Art, damaligem Vertragsende, Termin der
  Rücknahme und den Schreiben am Mandat sichtbar bleiben, auch nach weiteren Kündigungen oder einem Ausschluss. Für
  Status, Liste, Suche, Beitrag und Fristen zählt nur die geltende Kündigung.
- <a id="fr-005"></a>**FR-005**: Ein Ausschluss bleibt nicht rücknehmbar (001 FR-069).

#### Irrtümlich erfasste Kündigung oder Rücknahme

- <a id="fr-006"></a>**FR-006**: Die zuständige Vertrauensperson MUSS eine geltende Kündigung eines nicht archivierten
  Mandats als irrtümlich erfasst entfernen können, ohne Termin und ohne Schreiben. Die Nachfrage MUSS Mandatsnummer und
  Versicherungsnehmer nennen und sagen, dass das Schreiben mit gelöscht wird und dass bei einem schriftlichen Wunsch des
  Mitglieds die Rücknahme der richtige Weg ist.
- <a id="fr-007"></a>**FR-007**: Danach DARF das Mandat diese Kündigung nicht mehr zeigen; ihr Schreiben MUSS gelöscht
  sein. Der Vorgang MUSS im Änderungsprotokoll eine eigene Art haben. Eine zurückgenommene Kündigung lässt sich so nicht
  entfernen; dafür ist zuerst ihre Rücknahme nach FR-008 aufzuheben.
  *(ergänzt durch [045 FR-015](../045-mandat-auf-null-setzen/spec.md): Eine Version über 0,00 € wird ebenso aufgehoben.)*
- <a id="fr-008"></a>**FR-008**: Die zuständige Vertrauensperson MUSS die letzte Rücknahme eines nicht archivierten Mandats
  als irrtümlich erfasst aufheben können, solange keine neue Kündigung erfasst ist. Danach MUSS die Kündigung wieder mit
  ihrem Eingang, ihrer Art, ihrem Vertragsende und ihrem Schreiben gelten, und das Rücknahmeschreiben MUSS gelöscht sein.
  Die Nachfrage MUSS Mandatsnummer, Versicherungsnehmer und Vertragsende nennen. Läge die Archivierung (001 FR-065) schon
  zurück, MUSS sie davor warnen; mit der Bestätigung ist das Mandat dann archiviert. Der Vorgang MUSS im
  Änderungsprotokoll eine eigene Art haben.
  *(ergänzt durch [045 FR-016](../045-mandat-auf-null-setzen/spec.md): Eine dabei aufgehobene Version über 0,00 € gilt wieder, wenn es
  seither keine offene oder abgeschlossene Version gibt.)*

#### Schreiben

- <a id="fr-010"></a>**FR-010**: Zu jeder Kündigung und zu jeder Rücknahme MUSS sich höchstens ein Schreiben ablegen
  lassen: ein PDF mit höchstens 20 Seiten oder ein Bild (JPEG oder PNG), jeweils höchstens 10 MB, Bilder höchstens
  40 Megapixel. Das Schreiben ist freiwillig; fehlt es, MUSS VERA das am Vorgang anzeigen.
- <a id="fr-011"></a>**FR-011**: Das Ablegen MUSS beim Erfassen und nachträglich möglich sein, auf dem Handy auch über die
  Kamera. Scheitert es beim Erfassen, bleibt der Vorgang erfasst, und VERA MUSS das eindeutig sagen.
  An der Dateiauswahl MUSS stehen, dass nur das Schreiben selbst hochgeladen werden soll, keine Sterbeurkunde und keine
  anderen Unterlagen.
- <a id="fr-012"></a>**FR-012**: VERA MUSS jede Datei an ihrem Inhalt prüfen, nicht an Endung oder Typangabe, und alles
  andere abweisen, auch PDFs mit Passwortschutz, Skripten, eingebetteten Dateien oder automatischen Aktionen. Verweise auf
  Webseiten und eine Startansicht sind erlaubt. Eine Datei, die sich nicht vollständig prüfen lässt, MUSS abgewiesen werden.
  Auch kleine, stark komprimierte Dateien DÜRFEN VERA nicht überlasten: Die Prüfung MUSS den Umfang beim Entpacken begrenzen.
  Bilder MÜSSEN ohne Metadaten (Ort, Gerät) gespeichert werden und lesbar bleiben (längste Seite höchstens auf 3.500
  Bildpunkte verkleinert). Ein PDF wird als Nachweis unverändert gespeichert, auch mit Angaben wie Verfasser und Titel; nur
  die zuständige Vertrauensperson, die es hochgeladen hat, kann es öffnen.
- <a id="fr-013"></a>**FR-013**: Bis zur Archivierung MUSS sich ein Schreiben nach einer Nachfrage ersetzen und entfernen
  lassen; die bisherige Datei MUSS dann gelöscht sein. Das gilt auch für Schreiben früherer, zurückgenommener
  Kündigungen.
- <a id="fr-014"></a>**FR-014**: An einem archivierten Mandat DARF nur ein fehlendes Schreiben ergänzt werden, und nur bis
  zum 31.12. X+3 (X: Jahr des Vertragsendes, 004 FR-001). VERA MUSS vorher nachfragen und Datei,
  Mandatsnummer und Versicherungsnehmer nennen. Ein so nachgereichtes Schreiben MUSS sich bis 24 Stunden nach dem Ablegen
  nach einer Nachfrage wieder entfernen lassen; die Datei MUSS dann gelöscht sein und das Entfernen im Änderungsprotokoll
  stehen. Ersetzen, späteres Entfernen, das Entfernen vor der Archivierung abgelegter Schreiben und jede andere Änderung
  bleiben ausgeschlossen. Löschsperren (004 FR-011) halten nur automatische Löschungen auf, nicht dieses Entfernen. Das ist
  eine Ausnahme von 001 FR-028 und dort zu vermerken.
- <a id="fr-015"></a>**FR-015**: Ein Schreiben MUSS sich öffnen bzw. herunterladen lassen. Der vorgeschlagene Dateiname
  besteht aus Art, Mandatsnummer und Eingangsdatum. Den ursprünglichen Dateinamen DARF VERA nicht speichern, weil er
  Personennamen enthalten kann.

#### Schutz und Nachweis

- <a id="fr-020"></a>**FR-020**: Nur die zuständige Vertrauensperson DARF Schreiben ablegen, öffnen, ersetzen und entfernen.
  Fremde und nicht vorhandene Schreiben MÜSSEN sich gleich verhalten (001 FR-013). Administratoren haben keinen Zugriff.
- <a id="fr-021"></a>**FR-021**: Schreiben MÜSSEN wie Mandatsinhalte verschlüsselt gespeichert werden, mit dem Schlüssel des
  Mandats. Auslieferungen DÜRFEN nicht zwischengespeichert werden. Damit eine Datei im Browser nichts ausführen kann, MUSS
  sie immer als Download und mit dem beim Prüfen erkannten Format ausgeliefert werden, nie mit einem Format aus der Anfrage.
  *(Ergänzt 2026-12-27 durch 032: VERA zeigt das Schreiben neben dem Download auch selbst an, nur als Bild der Seiten;
  032 FR-020, FR-021.)*
- <a id="fr-022"></a>**FR-022**: Jedes Öffnen eines Schreibens MUSS vor der Ausgabe als Lesezugriff protokolliert sein; ohne
  Eintrag keine Ausgabe (001 FR-045, ADR 0007). Der Eintrag nennt Konto, Zeitpunkt und Mandat, nicht das einzelne Schreiben,
  wie beim gespeicherten Versicherungsschein (021).
- <a id="fr-023"></a>**FR-023**: Kündigung, Rücknahme, „irrtümlich erfasst“ (beide Arten) sowie Ablegen, Ersetzen und
  Entfernen eines Schreibens MÜSSEN im Änderungsprotokoll stehen, mit Termin und Verweis auf das Schreiben, ohne dessen
  Inhalt und ohne Dateinamen. Kann das Protokoll nicht geschrieben werden, findet der Vorgang nicht statt.
- <a id="fr-024"></a>**FR-024**: Abgewiesene Dateien und abgewiesene Versuche an archivierten oder fremden Mandaten MÜSSEN
  als Sicherheitsereignis protokolliert werden, mit Konto und Zeitpunkt, bei archivierten und fremden Mandaten auch mit der
  Kennung des Mandats, nie mit Inhalt oder Namen der Datei. Ausgenommen sind Dateien über 10 MB: VERA weist sie ab, bevor
  es sie liest, und protokolliert und zählt sie nicht.
- <a id="fr-025"></a>**FR-025**: Hochladen und Öffnen von Schreiben MÜSSEN je Vertrauensperson begrenzt sein: 100-mal je
  Kalendertag ablegen (auch nach dem Inhalt abgewiesene Dateien), ersetzen oder entfernen; das Öffnen zählt zu den 300 Lesezugriffen je
  10 Minuten. Rücknahme und „irrtümlich erfasst“ zählen wie bisher als Änderung (001 FR-056). Diese Grenzen und die
  Grenzen aus FR-010 und FR-012 sind technische Schutzgrenzen und nicht einstellbar.

#### Aufbewahrung und Zusammenspiel

- <a id="fr-030"></a>**FR-030**: Schreiben und alle Angaben zu Kündigungen und Rücknahmen MÜSSEN so lange aufbewahrt
  werden wie das Mandat (bis 31.12. X+10) und mit ihm gelöscht werden (Jochen, 2026-12-19). Sie gehören zur Klasse 004
  FR-002 und bleiben bei der Kürzung ab X+4 erhalten. Zweck ist der Nachweis, wann und wie der Vertrag beendet oder
  fortgesetzt wurde; Grundlage ist Art. 6 Abs. 1 lit. b DSGVO, wie bei der Mandatsverwaltung (vom Verantwortlichen zu
  bestätigen). Sobald das Mandat eingeschränkt ist (004 FR-010), kann sie niemand mehr über VERA öffnen.
- <a id="fr-031"></a>**FR-031**: Bei jeder Löschung des Mandats (Fristablauf, Fehlanlage, Widerspruch) MÜSSEN alle Schreiben
  mit gelöscht werden. Unterbrochene Vorgänge DÜRFEN keine Dateien ohne Bezug zurücklassen; solche Reste MÜSSEN spätestens
  nach zwei Tagen gelöscht sein. In Sicherungen verschwinden gelöschte Schreiben nach höchstens 35 Tagen (004 FR-015).
- <a id="fr-032"></a>**FR-032**: Versicherungsschein (021), Versionen (020) und Beitragseinzug (009) bleiben
  unverändert. Der Export an die Finanzbehörde (005) enthält im Verlauf wie bisher Kündigung und Rücknahme, neu mit dem
  Termin der Rücknahme und mit den beiden Vorgängen „irrtümlich erfasst“ (005 FR-006). Die Schreiben selbst und ihr
  Ablegen, Ersetzen und Entfernen sind, wie Fotos (010 FR-032), nicht im Export.
- <a id="fr-033"></a>**FR-033**: 001 (FR-028, FR-064), 004 (FR-002), das Aufbewahrungskonzept und das Sicherheitsinventar
  MÜSSEN mit diesem Feature angepasst werden, ebenso die Anleitung zu den Datenbankrechten und die Release-Hinweise. Das
  Aufbewahrungskonzept MUSS dem Verantwortlichen nennen, was er im Verzeichnis der Verarbeitungstätigkeiten ergänzt. Die
  Datenschutzhinweise in VERA richten sich an Vertrauenspersonen mit Konto und bleiben unverändert.

### Key Entities

- **Kündigungsvorgang**: Eingang, Art, Vertragsende; dazu, falls zurückgenommen, Termin der Rücknahme; je ein optionaler
  Verweis auf Kündigungs- und Rücknahmeschreiben. Ein Mandat hat beliebig viele frühere und höchstens eine geltende.
- **Schreiben**: eine Datei (PDF oder Bild) zu genau einer Kündigung oder Rücknahme, mit Format, Größe und Zeitpunkt der
  Ablage; verschlüsselt mit dem Schlüssel des Mandats.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Eine Rücknahme mit Termin und vorhandenem Scan ist in unter einer Minute erfasst.
- <a id="sc-002"></a>**SC-002**: 100 % der neuen Rücknahmen haben einen gültigen Termin; ungültige Termine werden in allen
  geprüften Fällen abgewiesen.
- <a id="sc-003"></a>**SC-003**: 100 % der geprüften Zugriffe auf fremde Schreiben (Öffnen, Ablegen, Ersetzen, Entfernen,
  geratene Kennung) werden ohne Hinweis auf ihre Existenz abgewiesen.
- <a id="sc-004"></a>**SC-004**: Keine der geprüften unzulässigen Dateien (falscher Inhalt, zu groß, zu viele Seiten,
  Passwort, Skript, eingebettete Datei) wird gespeichert.
- <a id="sc-005"></a>**SC-005**: Ein Schreiben von 10 MB öffnet sich in höchstens 3 Sekunden, ohne die Übertragungszeit.
- <a id="sc-006"></a>**SC-006**: Nach der Löschung eines Mandats ist keines seiner Schreiben mehr in VERA vorhanden oder
  lesbar; in Sicherungen nach höchstens 35 Tagen.

## Assumptions

- Ein Hinweis an die Geschäftsstelle folgt mit #78; dieses Feature benachrichtigt niemanden. Umgesetzt mit 046 (FR-006).
- VERA prüft nicht, ob das Schreiben inhaltlich zum Mandat passt oder unterschrieben ist.
- Ein Virenscanner ist nicht vorgesehen. Dateien sieht nur, wer sie hochgeladen hat; aktive Inhalte werden abgewiesen
  (FR-012). Der Plan bewertet das im Bedrohungsmodell. Sobald andere die Dateien öffnen können, durch Übergabe (#75) oder
  an der Geschäftsstelle (#78), ist das neu zu bewerten.
- Fällt erst nach mehr als 24 Stunden auf, dass an einem archivierten Mandat das falsche Schreiben liegt, lässt es sich in
  VERA nicht mehr entfernen. Der Verantwortliche muss den Einzelfall dann außerhalb von VERA entscheiden.
- Es gibt noch keine echten Mandate, deshalb werden frühere Rücknahmen nicht nachgetragen.
- 027 (#136) ergänzt dieselben Stellen um den Widerruf der Einzugsermächtigung. Wer später gemergt wird, übernimmt den
  anderen Stand; fachlich gibt es keine Überschneidung.

## Out of Scope

- Information der Geschäftsstelle (#78), Mandat vorzeitig auf 0,00 € setzen und Wiederaufsetzen auf der vorletzten Version
  (#94), allgemeine Dokumentablage (#60), Vorschau in VERA (#61), Unterschrift in VERA (#59).
- Bescheid zum Ausschluss, mehrere Dateien je Schreiben, Texterkennung.
