# Feature Specification: Vorschau für Dokumente und Bilder

**Feature Branch**: `032-dokumentvorschau`

**Created**: 2026-12-26

**Status**: Draft

**Issue**: [#61](https://github.com/t08094a/vera-next/issues/61)

**Input**: User description: "Issue #61 „PDF-Viewer bzw. -Vorschau“. PDFs (z. B. Versicherungsschein, Vorschau der
Netto-Umrechnung aus 008, abgelegte unterschriebene Dokumente) lassen sich direkt in VERA ansehen, ohne Download.
Vorschau im Browser mit Blättern und Zoom; Download und Drucken aus der Vorschau; Bilder (z. B. Fotos von Positionen)
ebenfalls in der Vorschau anzeigbar; vereinbar mit der Content Security Policy, keine externen Dienste. Offene Frage:
Browser-eigener Viewer oder eingebettete Bibliothek?"

## Clarifications

### Session 2026-12-26

- Q: Erscheinen auch hochgeladene Kündigungs- und Rücknahmeschreiben in der Vorschau, obwohl 030 FR-021 sie nur als
  Download ausliefert? → A (Jochen): Ja, sicher dargestellt. VERA zeigt nur das Seitenbild; Skripte, Formulare und Links
  der Datei bleiben wirkungslos. 030 FR-021 und ADR 0029 werden angepasst (FR-020, FR-021, FR-040).
- Q: Was geschieht mit der Vorschau der Netto-Umrechnung (008), die das Issue nennt? → A (Jochen): Unverändert lassen. Sie
  ist kein PDF, steht schon ohne Download in VERA und ist druckbar (Out of Scope).
- Q: Zeigt die Vorschau auch eine ausgewählte Datei vor dem Hochladen? → A (Jochen): Nein, nur gespeicherte Dateien (Out of
  Scope).
- Q: Wie bewegt man sich durch ein mehrseitiges PDF, scrollend oder Seite für Seite? → A (Jochen): Auf breiten Bildschirmen
  alle Seiten untereinander zum Scrollen, auf schmalen immer eine Seite (FR-006, FR-009).
- Q: Lässt sich eine quer oder auf dem Kopf eingescannte Seite drehen? → A (Jochen): Ja, nur für die Anzeige und bis zum
  Schließen, für das ganze Dokument. Datei, Download und Ausdruck bleiben unverändert (FR-014).
- Q: Bleibt neben der Vorschau ein direkter Download, auch bei Schreiben? → A (Jochen): Standardmäßig öffnet sich die
  Vorschau, das Herunterladen ist aber auch möglich (FR-002).
- Q (beim Planen): Genügt für den Ausdruck ein Seitenbild mit 300 dpi? → A (Jochen): Ja. Wer es schärfer braucht, druckt die
  heruntergeladene Datei (FR-011).
- Q (beim Planen): Was gilt für Browser, die VERA unterstützt, die Vorschau aber nicht? → A (Jochen): VERA bleibt dort
  nutzbar, sagt, dass die Vorschau nicht möglich ist, und bietet das Herunterladen an (FR-034).
- Q (Checkliste, CHK006): Was gilt bei einer Sicherheitslücke in dem Teil, der fremde Dateien darstellt? → A (Jochen): Feste
  Fristen, kein Schalter zum Abschalten der Vorschau. Nach dem Abgleich mit dem Sicherheitsinventar: kritisch 3 Tage, hoch 7
  Tage; ohne Korrektur erscheint ein Release ohne Vorschau für Schreiben (FR-028).
- Q (Analyse): Wie werden Schreiben gedruckt, deren Seiten nicht DIN A4 sind? → A (Jochen): Größere Seiten auf DIN A4
  verkleinern, kleinere nicht vergrößern (FR-011).
- Aus der Checkliste ergänzt (Jochen, 2026-12-26): unveränderte Content-Security-Policy (FR-022), Zahlen der Schutzgrenzen und
  Verzicht auf ein Sicherheitsereignis (FR-023), gezählte Abrufe (FR-025), Rückkehr über den Browser (FR-026), Titel des
  Druckauftrags (FR-027), Druck unvollständiger Seiten (FR-030), Datenschutzunterlagen und Risikoakzeptanz (FR-040, FR-041),
  gesperrtes Konto (Edge Cases), Erfolgskriterien (SC-008, SC-009).

## Ausgangslage

- Den Versicherungsschein einer abgeschlossenen Version (021) gibt es nur als Download, angeboten auf der Mandatsseite, in
  der Versionsliste und auf der Seite der Version.
- Kündigungs- und Rücknahmeschreiben (030) sind PDFs oder Bilder und werden beim Anklicken heruntergeladen.
- Fotos von Positionen (010) stehen verkleinert in der Position. Ein Klick öffnet das Bild in einem neuen Tab, ohne
  Bezug zum Mandat und ohne eigene Bedienung.
- Das Probedokument zum Briefkopf (021 FR-020, 022 FR-004) lädt der Administrator herunter, um das Ergebnis zu prüfen.
- Jeder Download legt eine unverschlüsselte Kopie auf dem Gerät ab, auch wenn nur kurz nachgesehen wird.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Versicherungsschein ansehen (Priority: P1)

Die Vertrauensperson möchte beim Gespräch mit dem Mitglied im Versicherungsschein nachsehen. Sie öffnet ihn am Mandat,
blättert zur gesuchten Seite, vergrößert sie und schließt die Vorschau wieder. Auf dem Gerät bleibt keine Datei zurück.

**Why this priority**: Kern von #61 und häufigster Fall. Er liefert allein schon den Nutzen.

**Independent Test**: Die Vorschau eines mehrseitigen Versicherungsscheins an allen drei Stellen öffnen, blättern, zoomen
und schließen, am Rechner und auf dem Handy; danach prüfen, dass nichts heruntergeladen wurde.

**Acceptance Scenarios**:

1. **Given** ein Mandat mit abgeschlossener Version, **When** „Versicherungsschein ansehen“ gewählt wird, **Then**
   erscheint Seite 1 über der Mandatsseite, mit Bezeichnung, Mandatsnummer, Version und „Seite 1 von n“.
2. **Given** die offene Vorschau, **When** vor- und zurückgeblättert oder eine Seitenzahl eingegeben wird, **Then**
   erscheint die gewünschte Seite; vor der ersten und nach der letzten Seite geht es nicht weiter.
   Auf einem breiten Bildschirm lässt sich außerdem durch alle Seiten scrollen, und „Seite x von n“ läuft mit.
3. **Given** die offene Vorschau, **When** vergrößert wird, **Then** bleibt die Schrift scharf, und jeder Teil der Seite
   lässt sich erreichen.
4. **Given** ein Mandat mit ungespeicherten Eingaben, **When** die Vorschau geöffnet und geschlossen wird, **Then** sind die
   Eingaben unverändert, und der Fokus steht wieder auf dem auslösenden Element. Neben einem offenen Formular für Position,
   Gruppe/Raum oder Gebäude ist „Versicherungsschein ansehen“ gesperrt (031 FR-020).
5. **Given** ein beschädigtes oder nicht vorhandenes Dokument, **When** es angesehen werden soll, **Then** nennt VERA den
   Grund wie beim Download, statt eine leere Fläche zu zeigen.

---

### User Story 2 - Aus der Vorschau drucken und herunterladen (Priority: P1)

Die Vertrauensperson hat den Versicherungsschein geprüft und druckt ihn zur Unterschrift, oder sie speichert ihn, um ihn
weiterzugeben.

**Why this priority**: Der Versicherungsschein wird auf Papier unterschrieben. Ohne Drucken und Herunterladen wäre die
Vorschau eine Sackgasse.

**Independent Test**: Aus der Vorschau herunterladen und mit der bisherigen Datei vergleichen; drucken und die Seiten mit dem
PDF vergleichen.

**Acceptance Scenarios**:

1. **Given** die Vorschau eines Versicherungsscheins, **When** „Herunterladen“ gewählt wird, **Then** entsteht dieselbe Datei
   mit demselben Namen wie beim bisherigen Download.
2. **Given** die Vorschau, **When** „Drucken“ gewählt wird, **Then** öffnet sich der Druckdialog mit allen Seiten des
   Dokuments auf DIN A4, ohne Mandatsseite und Bedienelemente.
3. **Given** eine vergrößerte Seite 3, **When** gedruckt wird, **Then** enthält der Ausdruck trotzdem alle Seiten in
   normaler Größe.
4. **Given** ein Gerät, dessen Browser das Drucken nicht anbietet, **Then** verweist VERA auf das Herunterladen.

---

### User Story 3 - Kündigungs- und Rücknahmeschreiben ansehen (Priority: P2)

Die Vertrauensperson prüft, ob das richtige Schreiben am Mandat liegt oder welches Datum darauf steht. Sie öffnet es direkt
in VERA, gleich ob es ein PDF oder ein Bild ist.

**Why this priority**: Ein falsches Schreiben muss schnell auffallen; an archivierten Mandaten lässt es sich nur 24 Stunden
lang entfernen (030 FR-014). Es sind aber fremde Dateien, die Darstellung braucht zusätzlichen Schutz.

**Independent Test**: Je ein mehrseitiges PDF, ein Bild und präparierte PDFs mit Links und Formularfeldern ansehen; prüfen,
dass nichts ausgeführt, geöffnet oder nachgeladen wird und das Öffnen protokolliert ist.

**Acceptance Scenarios**:

1. **Given** ein hinterlegtes PDF oder Bild, **When** es angeklickt wird, **Then** erscheint es in der Vorschau mit Art
   des Schreibens, Mandatsnummer und Eingangsdatum.
2. **Given** ein PDF mit Verweisen auf Webseiten, **When** in der Vorschau darauf geklickt wird, **Then** geschieht nichts, und
   es entsteht keine Verbindung zu einer fremden Adresse.
3. **Given** ein Schreiben, das sich nicht oder nur teilweise darstellen lässt, **Then** sagt VERA das deutlich und bietet das
   Herunterladen an.
4. **Given** ein Schreiben eines fremden Mandats, **When** es abgerufen wird, **Then** verhält sich VERA, als gäbe es das
   Schreiben nicht.
5. **Given** der Lesezugriff lässt sich nicht protokollieren, **When** ein Schreiben geöffnet wird, **Then** zeigt VERA es
   nicht an und nennt eine allgemeine Störung.
6. **Given** ein quer eingescanntes Schreiben, **When** „Drehen“ gewählt wird, **Then** ist es aufrecht zu lesen; Download und
   Ausdruck entsprechen weiter der gespeicherten Datei, und beim nächsten Öffnen erscheint es wieder wie gespeichert.
7. **Given** ein hinterlegtes Schreiben, **When** daneben „Herunterladen“ gewählt wird, **Then** entsteht die Datei wie bisher,
   ohne dass sich die Vorschau öffnet, und der Lesezugriff ist protokolliert.

---

### User Story 4 - Foto einer Position groß ansehen (Priority: P2)

Die Vertrauensperson möchte auf dem Foto einer Maschine das Typenschild lesen. Sie tippt auf das kleine Bild, vergrößert den
Ausschnitt und kehrt an dieselbe Stelle im Mandat zurück.

**Why this priority**: Fotos sind schon heute groß zu sehen, aber in einem eigenen Tab ohne Bedienung und Rückweg.

**Independent Test**: Auf Handy und Rechner ein Foto öffnen, vergrößern, verschieben, herunterladen, drucken und schließen.

**Acceptance Scenarios**:

1. **Given** eine Position mit Foto, **When** das kleine Bild gewählt wird, **Then** erscheint das Foto in der Vorschau mit
   dem Titel der Position; ein neuer Tab entsteht nicht.
2. **Given** die Vorschau eines Fotos, **Then** gibt es Zoom, Drehen, Herunterladen und Drucken, aber kein Blättern.
3. **Given** die Vorschau wird geschlossen, **Then** steht die Mandatsseite an derselben Stelle wie vorher.

---

### User Story 5 - Probedokument zum Briefkopf ansehen (Priority: P3)

Der Administrator passt den Briefkopf oder das Logo an und sieht sich das Probedokument an, ohne nach jeder Änderung eine
Datei herunterzuladen.

**Why this priority**: Angenehm beim mehrfachen Anpassen, aber selten nötig; der Download reicht notfalls aus.

**Independent Test**: Briefkopf ändern, ohne zu speichern, Probedokument ansehen, schließen, erneut ändern und ansehen.

**Acceptance Scenarios**:

1. **Given** geänderte, nicht gespeicherte Angaben zum Briefkopf, **When** „Probedokument ansehen“ gewählt wird, **Then**
   zeigt die Vorschau das Probedokument mit diesen Angaben, und es wird nichts gespeichert.
2. **Given** ungültige Angaben, **When** das Probedokument angesehen werden soll, **Then** erscheinen die Fehler wie beim
   Download, und die Vorschau öffnet sich nicht.

### Edge Cases

- Langsame Verbindung: Die Vorschau zeigt, dass das Dokument lädt, und lässt sich dabei schließen. Eine danach noch
  eintreffende Datei wird nicht mehr angezeigt.
- Doppeltes Antippen: Es öffnet sich eine Vorschau, und das Dokument wird einmal abgerufen.
- Die Sitzung endet bei offener Vorschau: Das Dokument verschwindet mit den übrigen Mandatsdaten vom Bildschirm; die Warnung
  davor bleibt über der Vorschau sichtbar und bedienbar (025 FR-013).
- Das Schreiben oder Foto wurde in einem anderen Fenster entfernt oder ersetzt: Ein entferntes gilt als nicht vorhanden, ein
  ersetztes erscheint in der neuen Fassung. Eine schon offene Vorschau zeigt weiter den geladenen Stand.
- Das Mandat ist nach 004 eingeschränkt oder gelöscht: Es gibt keine Vorschau, wie es keinen Download gibt.
- Während eine Vorschau offen ist, wird das Konto gesperrt oder das Mandat eingeschränkt oder gelöscht: Der schon geladene
  Stand bleibt wie die übrigen angezeigten Mandatsdaten bis zum Schließen oder bis zum Ende der Sitzung sichtbar. Jeder
  weitere Abruf wird abgewiesen.
- Die Grenze der Lesezugriffe ist erreicht: VERA nennt die Grenze wie beim Download; eine offene Vorschau bleibt benutzbar.
- Seiten im Querformat, in anderen Größen als DIN A4 oder mit gemischten Größen: Jede Seite ist vollständig und unverzerrt
  zu sehen.
- Sehr große Seitenmaße oder aufwendige Zeichnungen in einem fremden PDF: VERA begrenzt die Darstellung, die Seite bleibt
  bedienbar (FR-023).
- Schmale Bildschirme ab 320 Bildpunkten und gedrehtes Handy: Die Vorschau füllt die Fläche und passt sich an;
  die aktuelle Seite bleibt (FR-009).

## Requirements *(mandatory)*

### Functional Requirements

#### Umfang und Öffnen

- <a id="fr-001"></a>**FR-001**: VERA MUSS diese gespeicherten oder von VERA erzeugten Dateien ohne Download anzeigen können:
  Versicherungsschein je abgeschlossener Version (021), Kündigungs- und Rücknahmeschreiben als PDF oder Bild (030), Foto
  einer Position (010) und Probedokument zum Briefkopf (021, 022).
- <a id="fr-002"></a>**FR-002**: Die Vorschau MUSS überall dort angeboten werden, wo die Datei heute heruntergeladen oder
  geöffnet wird, und dort die vorrangige Aktion sein: Ein Klick auf Schreiben oder Foto öffnet sie. Bei Versicherungsschein,
  Schreiben und Probedokument MUSS daneben ein direkter Download stehen, der ohne Vorschau auskommt (021 FR-013, 030 FR-015).
  Fotos lassen sich aus der Vorschau herunterladen.
- <a id="fr-003"></a>**FR-003**: Die Vorschau MUSS als Dialog über der Seite erscheinen und den Regeln für Dialoge folgen (031
  FR-011), auch für Fokus, Escape-Taste und Klick daneben. Öffnen und Schließen DÜRFEN weder Eingaben noch die Leseposition
  der Seite verändern.
- <a id="fr-004"></a>**FR-004**: Die Vorschau MUSS nennen, was sie zeigt: Art des Dokuments und Mandatsnummer, dazu Version,
  Eingangsdatum oder Titel der Position. Beim Probedokument MUSS erkennbar sein, dass es eine Probe ist.
- <a id="fr-005"></a>**FR-005**: Eine Datei DARF erst abgerufen werden, wenn die Person sie öffnet. Darüberfahren, Tastaturfokus
  und vorsorgliches Laden DÜRFEN keinen Abruf auslösen (wie 031 FR-022). Verkleinerte Fotos in der Position bleiben
  davon unberührt.

#### Blättern und Zoom

- <a id="fr-006"></a>**FR-006**: Bei PDFs MUSS die Vorschau aktuelle Seite und Seitenzahl zeigen und das Blättern vor und
  zurück sowie den Sprung zu einer eingegebenen Seite erlauben. Eine ungültige Seitenzahl DARF die angezeigte Seite nicht
  ändern. Auf breiten Bildschirmen MÜSSEN alle Seiten untereinander stehen und sich durchscrollen lassen; als aktuell gilt
  die Seite, die den größten Teil der Fläche einnimmt. Auf schmalen Bildschirmen MUSS immer genau eine Seite zu sehen
  sein; Scrollen und Wischen bewegen dort nur den Ausschnitt und wechseln die Seite nicht.
- <a id="fr-007"></a>**FR-007**: Beim Öffnen MUSS die Seite oder das Bild in der Breite vollständig zu sehen sein. Vergrößern und
  Verkleinern MUSS in Stufen möglich sein, mindestens bis zum Vierfachen dieser Größe, dazu ein Schritt zurück zur
  Ausgangsgröße. Text aus PDFs MUSS dabei scharf bleiben. Auf Touch-Geräten MUSS auch die Zwei-Finger-Geste zoomen.
- <a id="fr-008"></a>**FR-008**: Jeder Teil einer vergrößerten Seite MUSS mit Maus, Finger und Tastatur erreichbar sein. Die
  Bedienelemente MÜSSEN dabei sichtbar bleiben.
- <a id="fr-009"></a>**FR-009**: Breit und schmal MÜSSEN an derselben Grenze wechseln wie bei den Formularen (031 FR-020). Wechselt
  die Breite bei offener Vorschau, etwa beim Drehen des Handys, MUSS die aktuelle Seite erhalten bleiben.
- <a id="fr-014"></a>**FR-014**: Dokumente und Bilder MÜSSEN sich in Schritten von 90 Grad drehen lassen. Die Drehung gilt für alle
  Seiten und nur bis zum Schließen. Nach jedem Drehen MUSS die Seite wieder in die Breite passen (FR-007) und die aktuelle
  Seite erhalten bleiben.
  Gespeicherte Datei, Download und Ausdruck DÜRFEN sich dadurch nicht ändern.

#### Herunterladen und Drucken

- <a id="fr-010"></a>**FR-010**: „Herunterladen“ in der Vorschau MUSS die unveränderte Datei mit dem festgelegten Namen
  liefern (021 FR-019, 030 FR-015). Fotos MÜSSEN „Foto“ und die Mandatsnummer im Namen tragen, nicht den Titel der Position, weil er
  Personennamen enthalten kann. Beim Versicherungsschein öffnet „Herunterladen …“ die Wahl des PDF-Profils (036 FR-020).
- <a id="fr-011"></a>**FR-011**: „Drucken“ MUSS alle Seiten des Dokuments oder das ganze Bild ausgeben, unabhängig von
  angezeigter Seite, Zoom und Drehung, ohne die Seite dahinter und ohne Bedienelemente. Der Versicherungsschein MUSS dabei Inhalt,
  Seitenaufteilung und Maße des PDFs auf DIN A4 behalten (Abweichung höchstens 0,5 mm) und mit mindestens 300 dpi gedruckt
  werden. Bilder MÜSSEN auf eine Seite passen. Seiten von
  Schreiben, die größer als DIN A4 sind, MÜSSEN vollständig auf ein Blatt verkleinert werden; kleinere behalten ihre Größe.
  Beim Versicherungsschein legt das gewählte Druckprofil fest, welche Seiten wie oft gedruckt werden (036 FR-010).
- <a id="fr-012"></a>**FR-012**: Kann der Browser nicht drucken, MUSS VERA auf das Herunterladen verweisen. Bestehende Ausdrucke
  der Mandatsseite und anderer Seiten DÜRFEN sich nicht ändern (031 FR-017).
- <a id="fr-013"></a>**FR-013**: Blättern, Zoomen, Drehen, Drucken und Herunterladen in der offenen Vorschau MÜSSEN die schon geladene
  Datei verwenden und DÜRFEN keinen weiteren Abruf auslösen. Ausgenommen sind Drucken und Herunterladen des
  Versicherungsscheins: Sie rufen das nach Profil zusammengestellte Dokument ab (036 FR-031).

#### Schutz

- <a id="fr-020"></a>**FR-020**: Die Vorschau DARF nichts aus einer Datei ausführen: keine Skripte, Aktionen, Formulare oder
  eingebetteten Dateien. Links in Dateien MÜSSEN wirkungslos sein. Eine Datei DARF weder das Aussehen noch die Bedienung von
  VERA außerhalb ihrer Seitenfläche verändern.
- <a id="fr-021"></a>**FR-021**: Schreiben sind fremde Dateien. Aus ihnen DARF VERA nur das Bild der Seiten zeigen, keine
  Texte, Titel oder anderen Angaben der Datei. Ihre Prüfung beim Hochladen (030 FR-012) bleibt bestehen. Wer die Adresse einer
  Datei unmittelbar aufruft, MUSS weiter nur einen Download mit dem beim Prüfen erkannten Format erhalten (030 FR-021).
- <a id="fr-022"></a>**FR-022**: Die Vorschau DARF keine fremden Dienste oder Adressen ansprechen und keine Datei an sie
  übermitteln. Alles zur Darstellung Nötige, auch Schriften und Hilfsdateien, MUSS VERA selbst ausliefern. Die
  Content-Security-Policy DARF für die Vorschau nicht geändert werden.
- <a id="fr-023"></a>**FR-023**: Eine Datei DARF den Browser nicht überlasten: Ein Bild in einem PDF DARF höchstens 40
  Megapixel haben (wie 030 FR-010), Laden und Darstellen einer Seite höchstens 15 Sekunden dauern; beim
  Darstellen zählt die Zeit in einem verdeckten Tab nicht. Wird eine Grenze
  erreicht, gilt FR-030, und die Vorschau MUSS schließbar bleiben. Diese Grenzen und die des Zooms sind technische
  Schutzgrenzen und nicht einstellbar. Ein Sicherheitsereignis entsteht dabei nicht: Die Darstellung geschieht im Browser,
  dessen Meldung der Server nicht prüfen könnte; Abruf und Prüfung beim Hochladen sind schon protokolliert.
- <a id="fr-024"></a>**FR-024**: Für die Vorschau gelten dieselben Rechte wie für den Download: Mandatsdateien nur für die
  zuständige Vertrauensperson, das Probedokument nur für Administratoren. Fremde und nicht vorhandene Dateien MÜSSEN sich
  gleich verhalten (001 FR-013).
- <a id="fr-025"></a>**FR-025**: Jedes Öffnen eines Versicherungsscheins oder Schreibens in der Vorschau MUSS wie ein Download
  vor der Ausgabe als Lesezugriff protokolliert sein und zur Grenze der Lesezugriffe zählen (021 FR-014, 030 FR-022); ohne
  Eintrag keine Anzeige. Jeder Abruf vom Server zählt einzeln, auch ein erneuter Versuch, ein erneutes Öffnen und ein direkter
  Download neben der Vorschau. Abrufe von Fotos gehören wie bisher zum schon protokollierten Öffnen des Mandats.
- <a id="fr-026"></a>**FR-026**: Dateien und daraus erzeugte Seitenbilder DÜRFEN nur im Arbeitsspeicher der geöffneten Seite
  liegen, nicht im Zwischenspeicher oder Speicher des Browsers. Mit dem Schließen, dem Abmelden und dem Ende der Sitzung
  MÜSSEN sie verworfen sein und DÜRFEN auch über „Zurück“ im Browser nicht wieder erscheinen. Auf dem Gerät DARF
  eine Datei nur nach „Herunterladen“ oder „Drucken“ entstehen.
- <a id="fr-027"></a>**FR-027**: Inhalte, Namen und Titel DÜRFEN nicht in Adressen, im Verlauf des Browsers, in technischen Logs
  oder in Fehlermeldungen stehen, auch nicht, wenn die Darstellung scheitert. Der Titel des Druckauftrags DARF höchstens Art des
  Dokuments und Mandatsnummer nennen, nie einen Namen.
- <a id="fr-028"></a>**FR-028**: Fremde Programmteile für die Darstellung MÜSSEN in fester, geprüfter Version ausgeliefert und auf
  bekannte Sicherheitslücken überwacht werden. Eine Lücke, die sich über eine angezeigte Datei ausnutzen lässt, MUSS nach
  Erscheinen der Korrektur in einer neuen Version von VERA behoben sein: eine kritische spätestens nach 3 Tagen, eine hohe
  nach 7 Tagen. Gibt es noch keine Korrektur, MUSS innerhalb derselben Frist ab Bekanntwerden ein Release erscheinen, das
  Schreiben nur zum Herunterladen anbietet. Bis dahin blockiert die Lücke jedes andere Release (Verfassung I). Bei jeder
  neuen Version MÜSSEN die präparierten und defekten Prüfdateien erneut bestehen.

#### Störungen und Zugänglichkeit

- <a id="fr-030"></a>**FR-030**: Lässt sich eine Datei nicht oder nicht vollständig darstellen, MUSS VERA das an der Seite
  deutlich sagen und das Herunterladen anbieten. Eine unvollständige Seite DARF nie wie eine vollständige wirken.
  Unvollständig ist eine Seite, wenn beim Darstellen ein Inhalt ausgelassen, abgeschnitten oder nicht lesbar war; im Zweifel
  MUSS der Hinweis erscheinen. Ist mindestens eine Seite unvollständig, DARF VERA das Dokument nicht aus der Vorschau drucken und
  MUSS stattdessen auf das Herunterladen verweisen.
- <a id="fr-031"></a>**FR-031**: Scheitert der Abruf, MUSS VERA dieselben Gründe nennen wie beim Download (nicht vorhanden,
  beschädigt, Grenze erreicht, Störung), und ein neuer Versuch MUSS möglich sein.
- <a id="fr-032"></a>**FR-032**: Die Vorschau MUSS WCAG 2.2 AA erfüllen (031 FR-013), sich ganz mit der Tastatur bedienen lassen
  und ab 320 Bildpunkten Breite ohne Funktionsverlust nutzbar sein. Laden, Seitenwechsel und Störungen MÜSSEN für
  Screenreader angesagt werden.
- <a id="fr-033"></a>**FR-033**: Der Text von Dokumenten, die VERA selbst erzeugt, MUSS in der Vorschau für Screenreader lesbar
  sein. Schreiben und Fotos MÜSSEN eine Beschreibung aus den Angaben in VERA haben, bei Schreiben mit dem Hinweis, dass ihr
  Text nicht vorgelesen werden kann.
- <a id="fr-034"></a>**FR-034**: In aktuellen Browsern am Rechner und auf dem Handy MUSS die Vorschau mit allen Funktionen
  arbeiten, bis auf das Scrollen nach FR-006 gleich, unabhängig davon, ob der Browser selbst PDFs anzeigen kann oder darf.
  Die ältesten Versionen dafür MÜSSEN in den Release-Hinweisen stehen. In älteren, von VERA noch unterstützten Browsern (031
  FR-026) MUSS VERA sagen, dass die Vorschau dort nicht möglich ist, und das Herunterladen anbieten.

#### Unterlagen

- <a id="fr-040"></a>**FR-040**: Mit diesem Feature MÜSSEN angepasst werden: 030 FR-021 und ADR 0029 (Anzeige in VERA neben dem
  Download), 010 (Foto in der Vorschau statt im neuen Tab), 021 (Ansehen neben Herunterladen), das Sicherheitsinventar mit der
  Bewertung fremder PDFs, die Risikoakzeptanz (R-26 anpassen, R-28 neu), die README der betroffenen Module und die Release-Hinweise. Die
  Wahl der Darstellung MUSS als ADR festgehalten sein.
- <a id="fr-041"></a>**FR-041**: Zweck, Empfänger, Rechtsgrundlage und Speicherdauer der angezeigten Daten ändern sich nicht: Es
  sieht dieselbe Person dieselbe Datei wie beim Download, und VERA speichert nichts zusätzlich. Datenschutzhinweise und Verzeichnis
  der Verarbeitungstätigkeiten brauchen deshalb keine Änderung; das Aufbewahrungskonzept MUSS das festhalten.

### Key Entities

Das Feature speichert keine neuen Daten. Es zeigt:

- **Versicherungsschein**: unveränderliches, von VERA erzeugtes PDF einer abgeschlossenen Version (021).
- **Schreiben**: fremde, geprüfte Datei (PDF oder Bild) zu einer Kündigung oder Rücknahme (030).
- **Foto**: von VERA neu geschriebenes Bild zu einer Position (010).
- **Probedokument**: nicht gespeichertes PDF mit erfundenen Daten und den eingegebenen Angaben des Briefkopfs (021, 022).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- <a id="sc-001"></a>**SC-001**: Vom Mandat aus ist eine bestimmte Seite des Versicherungsscheins in höchstens 3 Schritten und
  unter 15 Sekunden zu sehen, ohne dass eine Datei auf dem Gerät entsteht.
- <a id="sc-002"></a>**SC-002**: Die erste Seite eines Versicherungsscheins mit 200 Positionen ist nach höchstens 2 Sekunden zu
  sehen, die eines Schreibens mit 10 MB und 20 Seiten nach höchstens 3 Sekunden, jeweils ohne die Übertragungszeit. Ein
  Seitenwechsel dauert höchstens 1 Sekunde, auch beim Scrollen und beim Sprung ans Ende.
- <a id="sc-003"></a>**SC-003**: Der Ausdruck aus der Vorschau stimmt bei allen geprüften Versicherungsscheinen in Seitenzahl,
  Seitenaufteilung und Inhalt mit dem heruntergeladenen PDF überein; die heruntergeladenen Dateien sind identisch.
- <a id="sc-004"></a>**SC-004**: Bei 100 % der geprüften präparierten Dateien (Links, Formulare, Skripte, riesige Seitenmaße,
  beschädigter Aufbau) wird nichts ausgeführt, keine fremde Adresse angesprochen, und VERA bleibt bedienbar.
- <a id="sc-005"></a>**SC-005**: 100 % der geöffneten Versicherungsscheine und Schreiben stehen genau einmal je Öffnen im
  Zugriffsprotokoll, auch wenn danach gedruckt und heruntergeladen wird.
- <a id="sc-006"></a>**SC-006**: Nach Schließen oder Abmelden finden sich in Speicher und Zwischenspeicher des Browsers keine
  Inhalte der angezeigten Dateien.
- <a id="sc-007"></a>**SC-007**: Alle Funktionen der Vorschau sind bei 320, 768 und 1280 Bildpunkten Breite und allein mit der
  Tastatur nutzbar; die automatische Prüfung der Barrierefreiheit meldet keine Verstöße.
- <a id="sc-008"></a>**SC-008**: 100 % der geprüften Zugriffe auf fremde Dateien über die Vorschau (Versicherungsschein, Schreiben,
  Foto, geratene Kennung) und auf das Probedokument ohne Administratorrolle werden abgewiesen, bei Mandatsdateien ohne Hinweis
  auf ihre Existenz.
- <a id="sc-009"></a>**SC-009**: Alle geprüften defekten Dateien (ungültiges, abgeschnittenes, fehlendes und übergroßes Bild) lösen
  den Hinweis aus und lassen sich nicht aus der Vorschau drucken; keine der geprüften heilen Dateien löst ihn aus.

## Assumptions

- Die offene Frage aus #61 (Viewer des Browsers oder eingebettete Bibliothek) entscheidet der Plan mit einem ADR. Maßstab sind
  vor allem FR-011, FR-020 bis FR-023 und FR-034. Eine neue Abhängigkeit ist dort zu begründen (Verfassung VIII).
- Vorschau und Download geben dieselbe Datei mit denselben Rechten aus. Einen eigenen Protokolleintrag „Vorschau“ braucht es
  nicht; das Protokoll unterscheidet beide nicht.
- Ein Bildschirmfoto oder eine Kopie, die Browser oder Betriebssystem beim Drucken anlegen, kann VERA nicht verhindern. Eine
  heruntergeladene Datei liegt unverschlüsselt auf dem Gerät; für sie ist wie bisher die Person verantwortlich.
- Eine Vorschau ersetzt keine Prüfung: Ob ein Schreiben zum Mandat passt, beurteilt die Vertrauensperson (030).
- Dokumente aus #60, #72 und #80 sollen später dieselbe Vorschau nutzen. Eigene Vorkehrungen dafür enthält dieses Feature
  nicht. Können dann andere als die hochladende Person Dateien öffnen, ist das Risiko neu zu bewerten (030).
- Das Feature setzt auf den Dialogen und der Gestaltung aus 031 (#146) auf und wird nach 031 umgesetzt.

## Out of Scope

- Vorschau der Netto-Umrechnung (008): bleibt auf der Seite und druckbar wie bisher.
- Vorschau einer ausgewählten Datei vor dem Hochladen.
- Suchen im Dokument, dauerhaftes Drehen der gespeicherten Datei, Kommentieren, Ausfüllen und Unterschreiben (#59), Texterkennung.
- Ablage weiterer Dokumente (#60), Druck- und PDF-Profile (#71), Anlagen zum Antrag (#72).
- Vorschau von Exporten (005) und SEPA-Dateien (009); Logos (022) werden wie bisher auf ihrer Seite angezeigt.
