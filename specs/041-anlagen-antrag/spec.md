# Feature Specification: Anlagen zum Antrag

**Feature Branch**: `b-/project-thread-xw0otg`

**Created**: 2026-12-28

**Status**: Draft

**Issue**: [#72](https://github.com/t08094a/vera-next/issues/72)

**Input**: User description: "Issue #72 „Anlagen zum Antrag erzeugen“: Neben Versicherungsschein und Inhalt erzeugt VERA
Produktinformationsblatt nach § 4 VVG-InfoV, Beratungsprotokoll, Empfangsbestätigung mit Unterschriftsfeldern,
Datenschutzinformation und SEPA-Lastschriftmandat. Die Anlagen lassen sich einzeln auswählen und in Druck- und PDF-Profile
aufnehmen (#71). Die Texte unterscheiden sich je Verein, der Administrator pflegt sie, Änderungen sind versioniert, damit klar
ist, welche Fassung ein Mitglied erhalten hat. Angaben des Mandats werden eingesetzt. Das SEPA-Formular erscheint nur bei
Einzugsermächtigung. Das Formular „Zahlungsweise“ des Altsystems entfällt."

## Clarifications

### Session 2026-12-28

Die ersten beiden Fragen hat Jochen am 2026-12-28 beantwortet. Die übrigen drei hat Claude als **vorläufige Annahme**
entschieden, Jochen bestätigt oder ändert sie im Review.

- Q: Wird die Datenschutzinformation als Text gepflegt oder als fertige PDF hinterlegt? → A: Als Text, wie die
  übrigen Anlagen (FR-010).
- Q: Soll VERA vermerken, welche Anlagen ausgehändigt wurden? → A: Nein. Die Empfangsbestätigung nennt die Fassung
  jeder Anlage und wird unterschrieben (FR-006); welche Fassung zu einer Version gehört, steht ohne Eintrag fest (FR-020).
- Q: Welche Fassung gilt für eine abgeschlossene Version? → A (vorläufig): Die beim Abschluss gültige, auch bei späterem
  Nachdruck (FR-020).
- Q: Welche Angaben stehen auf dem SEPA-Lastschriftmandat? → A (vorläufig): Der heutige Stand, nicht der des Abschlusses. Das
  Mandat wird für künftige Einzüge unterschrieben; ein Vordruck mit einer alten IBAN wäre falsch (FR-021).
- Q: Was geschieht, wenn für eine verlangte Anlage kein Text hinterlegt ist? → A (vorläufig): VERA gibt nichts aus und nennt den
  Grund. So bleibt eine fehlende Anlage nicht unbemerkt (FR-024).

## Ausgangslage

- VERA gibt zu einer abgeschlossenen Version „Versicherungsschein“ und „Inhalt“ aus, zusammengestellt nach Druck- und
  PDF-Profilen (021, 036). 036 FR-006 sieht vor, dass Anlagen als weitere Dokumente dazukommen.
- Die Anlagen entstehen heute außerhalb von VERA. Name, Anschrift und Mandatsnummer werden von Hand eingetragen.
- Gläubiger-ID und Zahlungsempfänger pflegt ein Administrator im Beitragseinzug (009), Bank und BIC ergeben sich aus der IBAN
  (007). Mandatsreferenz der Lastschrift ist die Mandatsnummer (009).
- Die Texte der Anlagen liegen im Projekt nicht vor.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Texte der Anlagen pflegen (Priority: P1)

Ein Administrator trägt die Texte des Vereins für die fünf Anlagen ein, prüft sie an einem Probedokument und veröffentlicht sie.
Ändert sich später etwas, veröffentlicht er eine neue Fassung; die alten bleiben einsehbar.

**Why this priority**: Ohne Texte gibt es keine Anlagen.

**Independent Test**: Text eingeben, Probedokument ansehen, veröffentlichen, ändern, erneut veröffentlichen; beide Fassungen
ansehen.

**Acceptance Scenarios**:

1. **Given** eine Anlage ohne Text, **When** ein Administrator einen Text einträgt und nach erneuter Anmeldung veröffentlicht,
   **Then** gilt er sofort als Fassung 1 mit Datum.
2. **Given** eine veröffentlichte Fassung, **When** ein geänderter Text veröffentlicht wird, **Then** entsteht Fassung 2, und
   Fassung 1 bleibt unverändert lesbar.
3. **Given** ein noch nicht veröffentlichter Text, **When** „Probedokument ansehen“ gewählt wird, **Then** erscheint die Anlage
   mit erfundenen Angaben; veröffentlicht ist damit nichts.
4. **Given** ein anderer Administrator hat inzwischen veröffentlicht, **When** veröffentlicht wird, **Then** weist VERA das ab und
   sagt es; die Eingabe bleibt stehen.
5. **Given** keine erneute Anmeldung, **When** veröffentlicht werden soll, **Then** verlangt VERA sie; bis dahin ändert sich
   nichts.
6. **Given** ein leerer oder zu langer Text oder ein nicht druckbares Zeichen, **When** veröffentlicht oder das Probedokument
   verlangt wird, **Then** steht der Fehler am Feld.

---

### User Story 2 - Anlagen zu einem Mandat ausgeben (Priority: P1)

Die Vertrauensperson druckt nach dem Abschluss einer Version die Anlagen mit den Angaben des Mitglieds, einzeln oder zusammen mit
dem Versicherungsschein nach einem eigenen Profil.

**Why this priority**: Das ist der Zweck von #72.

**Independent Test**: Version abschließen, eine Anlage einzeln wählen und drucken; ein Profil mit Versicherungsschein, Inhalt und
Anlagen anlegen und ausgeben; Seiten und eingesetzte Angaben prüfen.

**Acceptance Scenarios**:

1. **Given** eine abgeschlossene Version, **When** „Drucken“ oder „Herunterladen“ gewählt wird, **Then** stehen neben den
   Profilen alle Dokumente einzeln zur Wahl.
2. **Given** die Wahl „Datenschutzinformation“, **When** ausgegeben wird, **Then** enthält das Ergebnis nur diese Anlage mit Name,
   Anschrift und Mandatsnummer des Mitglieds und der Nummer und dem Datum der Fassung.
3. **Given** die Einstellungen, **When** ein Profil bearbeitet wird, **Then** lassen sich die fünf Anlagen wie Versicherungsschein
   und Inhalt aufnehmen, mit Anzahl und Reihenfolge; Leerseiten gelten auch für sie.
4. **Given** nach dem Abschluss wurde eine neue Fassung veröffentlicht, **When** die Anlage zu dieser Version erneut ausgegeben
   wird, **Then** erscheint die beim Abschluss gültige Fassung.
5. **Given** eine Empfangsbestätigung, **Then** nennt sie Produktinformationsblatt, Beratungsprotokoll und
   Datenschutzinformation mit ihrer Fassung und hat Felder für Ort, Datum und Unterschrift von Mitglied und Vertrauensperson.
6. **Given** ein Profil mit einer Anlage ohne hinterlegten Text, **When** ausgegeben wird, **Then** entsteht nichts, und VERA sagt,
   dass der Text fehlt.
7. **Given** ein fremdes Mandat, **When** eine Anlage abgerufen wird, **Then** verhält sich VERA, als gäbe es das Mandat nicht.

---

### User Story 3 - SEPA-Lastschriftmandat ausgeben (Priority: P2)

Das Mitglied erteilt eine Einzugsermächtigung. Die Vertrauensperson druckt das SEPA-Lastschriftmandat ausgefüllt zur Unterschrift.

**Why this priority**: Betrifft nur Mitglieder mit Einzug und setzt die Gläubigerdaten voraus.

**Independent Test**: Dasselbe Profil mit SEPA-Lastschriftmandat für ein Mandat mit und eines ohne Einzugsermächtigung ausgeben.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit Einzugsermächtigung, **When** das Formular ausgegeben wird, **Then** enthält es Zahlungsempfänger,
   Gläubiger-ID, Mandatsreferenz, wiederkehrende Zahlung, Kontoinhaber, Anschrift, IBAN, BIC und Bank, den Text des Vereins und
   Felder für Ort, Datum und Unterschrift.
2. **Given** ein Mandat ohne Einzugsermächtigung und ein Profil mit dem Formular, **When** ausgegeben wird, **Then** fehlt das
   Formular, alles andere erscheint.
3. **Given** ein Mandat ohne Einzugsermächtigung, **When** nur das Formular gewählt wird, **Then** sagt VERA, dass keine
   Einzugsermächtigung vorliegt.
4. **Given** die IBAN wurde nach dem Abschluss geändert, **When** das Formular ausgegeben wird, **Then** steht die neue IBAN darauf.
5. **Given** im Beitragseinzug fehlen die Gläubigerdaten, **When** das Formular ausgegeben werden soll, **Then** sagt VERA das.

### Edge Cases

- Die Version wurde abgeschlossen, bevor es zu einer Anlage einen Text gab: Es gilt Fassung 1.
- Das Mandat ist archiviert: Anlagen lassen sich ausgeben wie der Versicherungsschein.
- Bank und BIC zur IBAN sind unbekannt: Die Felder bleiben leer, das Formular entsteht.
- Ein Name enthält ein Zeichen, das die Schrift nicht kennt: wie beim Versicherungsschein (021).
- Eine Angabe des Mandats beginnt wie eine Auszeichnung, etwa mit `# `: Sie erscheint wörtlich; Auszeichnungen wirken nur im Text
  der Fassung.
- Ein Text reicht über mehrere Seiten: Jede Seite nennt Anlage, Fassung, Mandatsnummer und Seitenzahl.
- Unterschriftsfelder passen nicht mehr auf die Seite: Sie stehen zusammen auf der nächsten.
- Veröffentlichen ohne Änderung am Text: keine neue Fassung.
- Zwei Administratoren veröffentlichen gleichzeitig: Einer gewinnt, der andere erhält die Meldung aus US1.4.
- Name der Organisation fehlt: kann nicht vorkommen, weil es ohne Organisation keine Mandate gibt (006).

## Requirements *(mandatory)*

### Functional Requirements

#### Anlagen

- **FR-001**: VERA MUSS fünf Anlagen kennen: „Produktinformationsblatt“, „Beratungsprotokoll“, „Empfangsbestätigung“,
  „Datenschutzinformation“ und „SEPA-Lastschriftmandat“.
- **FR-002**: Jede Anlage MUSS im Format DIN A4 hochkant enthalten: Name der Organisation, Titel, Block mit Name und Anschrift des
  Mitglieds und Mandatsnummer, Text der Fassung und auf jeder Seite Anlage, Fassung mit Datum, Mandatsnummer und „Seite n von m“.
- **FR-003**: Texte MÜSSEN als Absätze, Überschriften, Aufzählungen und Schreiblinien erscheinen. Dafür genügen Leerzeilen und die
  Zeilenanfänge `# ` und `- ` sowie eine Zeile aus `___`. Andere Auszeichnungen, Links und Skripte DÜRFEN nicht wirken.
- **FR-004**: Anlagen DÜRFEN keine aktiven Inhalte haben (021 FR-019).
- **FR-005**: Beratungsprotokoll, Produktinformationsblatt und Datenschutzinformation haben keine Unterschriftsfelder. Raum für
  handschriftliche Einträge schafft der Administrator mit Schreiblinien.
- **FR-006**: Die Empfangsbestätigung MUSS nach dem Text jede der drei anderen Unterlagen aus VERA (Produktinformationsblatt,
  Beratungsprotokoll, Datenschutzinformation) mit Fassung und Datum aufführen, soweit ein Text vorliegt, und Felder für „Ort,
  Datum“ und Unterschrift von Versicherungsnehmer und Vertrauensperson haben. Satzung und Sicherheitsvorschriften nennt der Text.
- **FR-007**: Das SEPA-Lastschriftmandat MUSS Zahlungsempfänger, Gläubiger-ID, Mandatsreferenz (Mandatsnummer), „wiederkehrende
  Zahlung“, Kontoinhaber, IBAN, BIC und Bank enthalten und ein Feld für „Ort, Datum“ und Unterschrift des Kontoinhabers.

#### Texte pflegen

- **FR-010**: Administratoren MÜSSEN unter „Verwaltung → Anlagen zum Antrag“ den Text jeder Anlage pflegen können. Andere Rollen
  DÜRFEN das nicht. VERA liefert keine Texte mit und sagt, für welche Anlagen noch keiner vorliegt.
- **FR-011**: Jede Veröffentlichung MUSS eine neue Fassung mit fortlaufender Nummer je Anlage und Zeitpunkt anlegen und sofort
  gelten. Fassungen DÜRFEN weder geändert noch gelöscht werden, auch nicht mit der Datenbankrolle der Anwendung; alle MÜSSEN
  Administratoren lesen können.
- **FR-012**: Ein Text hat 1 bis 20.000 Zeichen und höchstens 1.000 Zeilen. Erlaubt sind die Zeichen, die das Dokument darstellen
  kann, und Zeilenumbrüche; Steuer- und unsichtbare Formatzeichen nicht. Ungültiges MUSS der Server mit Grund abweisen, nie still
  ändern; nur Leerraum am Anfang und Ende entfällt. Das sind technische Grenzen.
- **FR-013**: Veröffentlichen MUSS eine erneute Anmeldung (höchstens 5 Minuten alt) und die zuvor gelesene Fassung verlangen. Gibt
  es inzwischen eine neuere, MUSS der Server ablehnen. Ein Konto DARF höchstens 50-mal je Tag veröffentlichen (feste
  Schutzgrenze).
- **FR-014**: Vor dem Veröffentlichen MUSS sich der eingegebene Text als Probedokument mit erfundenen Angaben ansehen lassen.
  Probedokumente haben keine eigene Grenze: Nur Administratoren fordern sie an, FR-012 begrenzt den Text, und nichts wird
  gespeichert.
- **FR-015**: Die Seite MUSS darauf hinweisen, dass die Texte an alle Mitglieder gehen und keine Angaben zu einzelnen Personen
  hineingehören, und welche Angaben VERA selbst einsetzt.

#### Ausgeben

- **FR-020**: Für eine abgeschlossene Version MUSS die Fassung gelten, die beim Abschluss gültig war; gab es noch keine, Fassung 1.
  Name und Anschrift MÜSSEN denen im Versicherungsschein dieser Version entsprechen.
- **FR-021**: Für das SEPA-Lastschriftmandat MÜSSEN dagegen heutige Fassung, heutige Gläubigerdaten und die heute gespeicherten
  Angaben des Mandats gelten. Seit 042 sind das nach einem Wechsel die zuletzt gespeicherten Angaben des Versicherungsnehmers der
  gewählten Version, damit niemand das Konto des anderen erhält.
- **FR-022**: Das SEPA-Lastschriftmandat DARF nur erscheinen, wenn heute eine Einzugsermächtigung vorliegt. In einem Profil entfällt
  es sonst; Auswahl und Einstellungen MÜSSEN darauf hinweisen. Bleibt nichts übrig, MUSS VERA das sagen.
- **FR-023**: Alle Dokumente MÜSSEN sich in Druck- und PDF-Profile aufnehmen und bei jedem Drucken und Herunterladen einzeln
  auswählen lassen. Es gelten die Regeln aus 036 für Anzahl, Reihenfolge, Leerseiten und Grenzen. Gespeicherte Profile bleiben
  gültig, die vorgegebenen unverändert.
- **FR-024**: Fehlt der Text einer verlangten Anlage oder fehlen die Gläubigerdaten, MUSS VERA die ganze Ausgabe mit Angabe des
  Grundes ablehnen.
- **FR-025**: Eine einzeln gewählte Anlage MUSS `<Anlage>-<Mandatsnummer>-V<Nummer>.pdf` heißen; Profile und die Dokumente
  „Versicherungsschein“ und „Inhalt“ behalten den Namen aus 036 FR-013.
- **FR-026**: Anlagen entstehen je Abruf und DÜRFEN weder am Server noch im Browser gespeichert werden. Das gespeicherte Dokument der
  Version DARF sich nicht ändern.

#### Schutz

- **FR-030**: Für Anlagen MÜSSEN dieselben Rechte gelten wie für den Versicherungsschein (036 FR-031): nur die zuständige
  Vertrauensperson, fremde und unbekannte Mandate gleich, keine Ausgabe für eingeschränkte Mandate, genau ein protokollierter
  Lesezugriff je Abruf, Grenze der Lesezugriffe. Ob Texte oder Gläubigerdaten fehlen, DARF VERA erst sagen, wenn das Recht am
  Mandat geprüft ist.
- **FR-031**: Jede Veröffentlichung MUSS ein Sicherheitsereignis mit Person, Anlage und Nummer der Fassung erzeugen, ohne Text;
  Fassung und Ereignis entstehen gemeinsam oder gar nicht. Zur Fassung selbst DARF keine Person gespeichert werden, weil sie auf
  Dauer bleibt.
- **FR-032**: Texte und eingesetzte Angaben DÜRFEN nicht in Logs, Adressen, Ereignissen oder im Speicher des Browsers stehen.
- **FR-033**: Fassungen bleiben, solange die Instanz besteht, damit sich jede Anlage zu jeder Version nachweisen lässt.
  Aufbewahrungsübersicht, Sicherheitsinventar und Anleitung zur Datenbankrolle MÜSSEN sie nennen.

#### Bedienung

- **FR-040**: Verwaltungsseite, Einstellungen und Auswahl MÜSSEN WCAG 2.2 AA erfüllen, mit der Tastatur bedienbar und ab 320
  Bildpunkten Breite nutzbar sein.

### Key Entities

- **Anlage**: eine der fünf Arten aus FR-001.
- **Fassung**: Anlage, laufende Nummer, Text, Zeitpunkt der Veröffentlichung; unveränderlich.
- **Dokument**: Versicherungsschein, Inhalt oder Anlage; Baustein eines Profils (036).
- **Gläubigerdaten**: Name und Gläubiger-ID des Zahlungsempfängers aus dem Beitragseinzug (009).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Anlage liegt vom Mandat aus in höchstens 3 Schritten ausgefüllt vor, ohne dass jemand Angaben abschreibt.
- **SC-002**: Zu jeder abgeschlossenen Version lässt sich jederzeit dieselbe Fassung jeder Anlage außer dem SEPA-Lastschriftmandat
  erneut ausgeben, auch nach beliebig vielen Änderungen.
- **SC-003**: 100 % der geprüften Zugriffe auf fremde Mandate und ohne passende Rolle werden abgewiesen; jede Ausgabe steht genau
  einmal im Zugriffsprotokoll.
- **SC-004**: Eine Zusammenstellung mit allen sieben Dokumenten und Texten der größten erlaubten Länge steht am Server nach
  höchstens 2 Sekunden bereit.
- **SC-005**: Die automatische Prüfung der Barrierefreiheit meldet auf den geänderten Seiten keine Verstöße.

## Assumptions

- Den Inhalt der Texte verantwortet der Verein. VERA prüft nicht, ob sie rechtlich vollständig sind.
- **Produktinformationsblatt**: § 4 VVG-InfoV verlangt für Verbraucher das EU-Standardformat der Durchführungsverordnung (EU)
  2017/1469 mit fester Gliederung und Bildzeichen. VERA gibt einen gegliederten Text aus und bildet dieses Format nicht nach. Ob
  der Verein es braucht, klärt er selbst. *Überholt durch [043](../043-informationsblatt-eu/spec.md): Neue Fassungen erscheinen im
  EU-Layout.*
- Der Wortlaut des SEPA-Lastschriftmandats kommt wie die übrigen Texte vom Verein, zum Beispiel aus dem Muster seiner Bank.
- Anlagen gibt es zu abgeschlossenen Versionen, wie den Versicherungsschein. Eine Ausgabe vor dem Abschluss gehört nicht dazu.
- Vorgegebene Profile bleiben, wie sie sind: Mit Anlagen ließen sie sich nicht ausgeben, solange Texte fehlen.
- Der feste Satz zum Empfang auf dem Versicherungsschein (021 FR-018) bleibt.

## Out of Scope

- Fertige PDF-Dateien als Anlage, Bilder und Logos in den Anlagen.
- Vermerk am Mandat, welche Anlagen ausgehändigt wurden.
- Das Formular „Zahlungsweise“ des Altsystems.
- Satzung und Sicherheitsvorschriften selbst; Unterschreiben am Gerät (#59) und Ablegen unterschriebener Unterlagen (#60).
- Fassungen mit einem Gültigkeitsdatum in der Zukunft.
- Angaben der Beratung am Mandat erfassen; das Beratungsprotokoll wird von Hand ausgefüllt.
