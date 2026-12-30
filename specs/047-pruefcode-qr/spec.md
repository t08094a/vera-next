# Feature Specification: Prüfcode als QR-Code auf dem Versicherungsschein

**Feature Branch**: `047-pruefcode-qr`

**Created**: 2026-12-29

**Status**: Draft

**Issue**: [#73](https://github.com/t08094a/vera-next/issues/73)

**Input**: User description: "Prüfcode als QR-Code auf allen Seiten des Versicherungsscheins; die Geschäftsstelle prüft ihn mit
Smartphone-Kamera, Kamera in VERA oder Handscanner; Prüfcodes aus dem Altsystem bleiben prüfbar."

## Ausgangslage

- Jede Seite des Versicherungsscheins hält oben rechts eine Fläche für den Prüfcode frei (021 FR-010). Sie ist bisher leer.
- Die Geschäftsstelle hat seit 046 eigene Rollen und sieht Versicherungsscheine. Ob ein vorgelegter Ausdruck echt ist, kann sie nur
  durch Vergleich mit der Meldung feststellen.
- Das Altsystem druckt einen Prüfcode aus 20 Zeichen. Er deckt nur Gesamtsumme und Anzahl der Positionen ab, und jeder Anwender des
  Altprogramms kann ihn bilden.

## Clarifications

### Session 2026-12-29 (`/speckit-clarify`)

Keine Frage offen. Jochen hat am 2026-12-18 und 2026-12-19 im Issue entschieden: QR-Code mit Verweis auf die Prüfseite, Prüfdaten im
Fragment der Adresse, kein Prüfcode als Text darunter, QR-Code auf allen Seiten, alte Prüfcodes bleiben prüfbar.

Festgelegt statt gefragt, weil es aus Vorgängern folgt oder leicht zu ändern ist:

- **Beide Rollen der Geschäftsstelle prüfen.** Prüfen ändert nichts, und lesen dürfen nach 046 FR-001 beide.
- **Ein echter, aber überholter Ausdruck** wird als echt gemeldet, mit dem Hinweis auf die neuere Version, die Aufhebung oder die
  Kündigung (FR-009). Sonst hielte die Geschäftsstelle einen veralteten Schein für aktuell.
- **Schon gespeicherte Versicherungsscheine** bekommen keinen QR-Code. Sie ändern sich nie (021 FR-002), und VERA hat noch keine echten
  Mandate.
- **Wer den QR-Code ohne passende Rolle öffnet**, erfährt nur, dass die Geschäftsstelle prüft (FR-007).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Versicherungsschein mit QR-Code (Priority: P1)

Eine Vertrauensperson schließt eine Version ab und druckt den Versicherungsschein. Auf jeder Seite steht oben rechts ein QR-Code.

**Why this priority**: Ohne den Code auf dem Ausdruck gibt es nichts zu prüfen.

**Independent Test**: Version abschließen, Dokument abrufen, den QR-Code jeder Seite lesen.

**Acceptance Scenarios**:

1. **Given** ein Entwurf, **When** Version 1 abgeschlossen wird, **Then** trägt jede Seite, auch jede Inhaltsseite, denselben QR-Code;
   darunter steht kein Prüfcode als Text.
2. **Given** ein Ausdruck in Schwarzweiß, eine Kopie davon oder ein Scan, **When** der QR-Code gelesen wird, **Then** ist der Inhalt
   unverändert.
3. **Given** ein Druckprofil mit mehreren Exemplaren oder nur einer Seite (036), **Then** steht der QR-Code auf jeder Seite des
   Versicherungsscheins und des Inhalts; Leerseiten und Anlagen haben keinen.
4. **Given** das Probedokument eines Administrators (021 FR-020), **Then** zeigt es einen QR-Code an derselben Stelle, der keine Prüfung
   besteht.

---

### User Story 2 - Vorgelegten Ausdruck prüfen (Priority: P1)

Der Geschäftsstelle liegt ein Ausdruck vor. Sie scannt den QR-Code mit dem Smartphone oder mit einem Handscanner und sieht, ob er echt
ist, und die Eckdaten der Version zum Vergleich.

**Why this priority**: Das ist der Zweck des Features.

**Independent Test**: Den Link aus dem QR-Code einer abgeschlossenen Version ohne Anmeldung öffnen, als Geschäftsstelle anmelden,
Ergebnis lesen. Danach ein Zeichen der Signatur ändern.

**Acceptance Scenarios**:

1. **Given** ein echter QR-Code und eine angemeldete Geschäftsstelle, **When** sie den Link öffnet, **Then** zeigt VERA „echt“ mit
   Mandatsnummer, Name, Gesamtsumme, Anzahl der Positionen, „gültig ab“ und Zeitpunkt des Abschlusses.
2. **Given** niemand ist angemeldet, **When** der Link geöffnet wird, **Then** erscheint die Anmeldung mit dem Hinweis, dass die
   Geschäftsstelle prüft, und nach der vollständigen Anmeldung als Geschäftsstelle das Ergebnis, ohne erneut zu scannen.
3. **Given** eine angemeldete Vertrauensperson oder ein Administrator ohne Rolle der Geschäftsstelle, **When** der Link geöffnet wird,
   **Then** erscheint nur, dass die Geschäftsstelle Prüfcodes prüft; der Server weist eine Prüfung ab.
4. **Given** die Prüfseite, **When** ein Handscanner den QR-Code in das Eingabefeld schreibt und mit der Eingabetaste endet, **Then**
   prüft VERA sofort, und das Feld ist für den nächsten Ausdruck bereit.
5. **Given** ein Code mit veränderter Mandatsnummer, Version oder Signatur, **When** er geprüft wird, **Then** zeigt VERA „nicht echt“ und
   keine Angaben zu irgendeinem Mandat.
6. **Given** ein echter Ausdruck einer überholten oder aufgehobenen Version oder eines gekündigten Mandats, **Then** zeigt VERA „echt“
   und dazu die geltende Version, die Aufhebung oder das Vertragsende.

---

### User Story 3 - Mit der Kamera in VERA scannen (Priority: P2)

Die Geschäftsstelle öffnet die Prüfseite auf Tablet, Smartphone oder Notebook, startet die Kamera und hält den Ausdruck davor.

**Why this priority**: Bequemer bei mehreren Ausdrucken; Smartphone-Kamera und Handscanner genügen zur Not.

**Independent Test**: Kamera starten, QR-Code davor halten, Ergebnis erscheint, Kamera ist aus.

**Acceptance Scenarios**:

1. **Given** die Prüfseite, **When** „Mit Kamera scannen“ gewählt und ein echter QR-Code erfasst wird, **Then** erscheint das Ergebnis, und
   die Kamera ist aus.
2. **Given** die Kamera ist verboten, belegt oder nicht vorhanden, **Then** sagt VERA das und verweist auf das Eingabefeld.
3. **Given** ein fremder QR-Code vor der Kamera, **Then** sagt VERA, dass das kein Prüfcode von VERA ist, und scannt weiter; der
   fremde Inhalt wird weder geöffnet noch übertragen.
4. **Given** die Kamera läuft, **When** die Seite verlassen oder „Abbrechen“ gewählt wird, **Then** ist die Kamera aus.

---

### User Story 4 - Prüfcode aus dem Altsystem prüfen (Priority: P2)

Der Ausdruck stammt aus dem Altsystem. Die Geschäftsstelle gibt Gesamtsumme, Anzahl der Positionen und Prüfcode ein.

**Why this priority**: Alte Ausdrucke sind noch jahrelang im Umlauf, werden mit der Zeit aber seltener.

**Independent Test**: Einen mit erfundenem Geheimnis gebildeten Code prüfen, danach mit anderer Summe.

**Acceptance Scenarios**:

1. **Given** ein alter Ausdruck, **When** Gesamtsumme, Anzahl und Prüfcode zusammenpassen, **Then** zeigt VERA „Prüfcode passt“, nennt das
   alte Verfahren und dass es weder Mandatsnummer noch Name und Datum abdeckt.
2. **Given** eine andere Summe, Anzahl oder ein anderer Code, **Then** zeigt VERA „Prüfcode passt nicht“.
3. **Given** der Betreiber hat das Geheimnis des Altsystems nicht hinterlegt, **Then** sagt VERA, dass alte Prüfcodes hier nicht
   geprüft werden können.

### Edge Cases

- Zur Mandatsnummer gibt es kein Mandat, es ist gelöscht oder nach 004 eingeschränkt: dieselbe Antwort wie bei falscher Signatur. Der Text
  nennt diese Möglichkeiten, damit ein echter alter Ausdruck nicht vorschnell als Fälschung gilt.
- Das Mandat ist nach 004 gekürzt: Der Code bleibt prüfbar, weil Summe, Anzahl und Daten erhalten bleiben.
- Eine Mandatsnummer wird nach einer Übernahme (024) neu vergeben: Der alte Code passt nicht, weil Datum und Summe abgedeckt sind.
- Der Inhalt einer Version lässt sich nicht entschlüsseln: VERA sagt, dass die Prüfung derzeit nicht möglich ist, nicht „nicht echt“.
- Ein Handscanner mit englischer Tastaturbelegung verändert Zeichen der Adresse: Der Teil mit den Prüfdaten bleibt lesbar (FR-004).
- Ein QR-Code wird geöffnet, während eine andere Prüfung angezeigt wird: Das neue Ergebnis ersetzt das alte vollständig.
- Die Sitzung läuft während der Prüfung ab: Nach der Anmeldung ist erneut zu scannen.
- Der Betreiber wechselt den Schlüssel: Codes mit dem früheren Schlüssel bleiben prüfbar, solange er als früherer hinterlegt ist.
- Die Versicherungssumme ist 0,00 € (045): Der Code wird gebildet und geprüft wie sonst.

## Requirements *(mandatory)*

### Functional Requirements

#### QR-Code auf dem Dokument

- **FR-001**: Jedes beim Abschluss einer Version erzeugte Dokument MUSS auf jeder Seite, auch auf den Inhaltsseiten, denselben QR-Code in
  der Fläche nach 021 FR-010 tragen. Darunter DARF kein Prüfcode als Text stehen.
- **FR-002**: Der QR-Code MUSS ein Verweis auf die Prüfseite der eigenen Instanz sein. Er enthält Mandatsnummer, Nummer der Version und eine
  Signatur, sonst keine Angaben zum Mandat. Diese Prüfdaten MÜSSEN im Fragment der Adresse stehen, damit sie nicht zum Server oder
  Proxy gelangen.
- **FR-003**: Die Signatur MUSS Mandatsnummer, Version, Gesamtsumme, Anzahl der Positionen, „gültig ab“ und Zeitpunkt des Abschlusses
  abdecken und einen geheimen Schlüssel voraussetzen, der nur im Betrieb liegt. Ohne ihn DARF sich kein gültiger Code bilden lassen,
  auch nicht aus beliebig vielen echten Codes.
- **FR-004**: Der QR-Code MUSS mindestens Fehlerkorrekturstufe M haben, ohne Farbe und Graustufen gedruckt sein und eine Ruhezone von
  mindestens vier Modulen haben. Die Prüfdaten MÜSSEN aus Zeichen bestehen, die deutsche und englische Tastaturbelegung gleich
  eingeben, und ohne Beachtung der Groß- und Kleinschreibung gelten.
- **FR-005**: Das Probedokument MUSS einen QR-Code an derselben Stelle tragen, der als Prüfcode ungültig ist.

#### Prüfen

- **FR-006**: Eine Prüfung DARF nur ein Konto mit der Rolle „Geschäftsführer“ oder „Schreibkraft“, vollständiger Anmeldung mit beiden
  Faktoren und Freigabe ausführen. Der Server MUSS alle anderen abweisen, auch Vertrauenspersonen und Administratoren ohne diese Rolle.
- **FR-007**: Wird der Link ohne Anmeldung geöffnet, MUSS VERA nach der Anmeldung als Geschäftsstelle ohne erneutes Scannen prüfen. Vorher
  und für andere Konten DARF nur erscheinen, dass die Geschäftsstelle Prüfcodes prüft.
- **FR-008**: Die Prüfseite MUSS drei Wege anbieten: geöffneter Link, Kamera und ein Eingabefeld, in das ein Handscanner schreibt und das
  mit der Eingabetaste prüft. Nach einer Prüfung MUSS das Feld leer und für die nächste bereit sein.
- **FR-009**: Passt der Code, MUSS VERA „echt“ und die Eckdaten der Version zeigen: Mandatsnummer, Name des Versicherungsnehmers,
  Gesamtsumme, Anzahl der Positionen, Version, „gültig ab“ und Abschluss, mit der Aufforderung, sie mit dem Ausdruck zu vergleichen. Gilt
  inzwischen eine neuere Version, ist diese aufgehoben (045) oder das Mandat gekündigt, MUSS VERA das nennen.
- **FR-010**: Passt der Code nicht, MUSS die Antwort in jedem Fall gleich sein, ob Mandat, Version oder Signatur falsch sind oder das Mandat
  gelöscht oder eingeschränkt ist (004), und keine Angaben zu einem Mandat enthalten.
- **FR-011**: Bilder der Kamera DÜRFEN den Browser nicht verlassen und nicht gespeichert werden. Die Kamera DARF nur auf ausdrückliche
  Aktion laufen und MUSS nach einem Treffer, beim Abbrechen und beim Verlassen der Seite aus sein. Nur die eigene Anwendung DARF sie
  anfordern.
- **FR-012**: Inhalte gescannter Codes MÜSSEN als nicht vertrauenswürdig gelten: VERA übernimmt nur die Prüfdaten nach FR-002, öffnet keine
  Adresse daraus und überträgt anderes nicht.

#### Prüfcodes aus dem Altsystem

- **FR-013**: Die Geschäftsstelle MUSS Gesamtsumme (ganze Euro), Anzahl der Positionen und Prüfcode (20 Zeichen) eingeben können. VERA
  MUSS den Code nach dem Verfahren des Altsystems nachbilden und vergleichen.
- **FR-014**: Das Ergebnis MUSS das alte Verfahren nennen und sagen, dass es nur Gesamtsumme und Anzahl der Positionen abdeckt und
  schwächer ist als der QR-Code.
- **FR-015**: Das Geheimnis des Altsystems MUSS aus der Konfiguration des Betriebs kommen. Fehlt es, MUSS VERA alles andere anbieten und
  alte Prüfcodes mit Hinweis ablehnen.

#### Schutz, Protokoll, Betrieb

- **FR-016**: Jede Prüfung MUSS vor der Antwort mit Konto, Verfahren und Ergebnis protokolliert werden, bei Erfolg des QR-Codes auch mit dem
  Mandat (ADR 0007). Gelingt das nicht, gibt es kein Ergebnis.
- **FR-017**: Prüfungen MÜSSEN je Konto begrenzt sein: 300 je 10 Minuten. Nach 20 nicht passenden Codes je 10 Minuten, über beide
  Verfahren gezählt, MUSS VERA bis zum Ende dieses Zeitfensters jede weitere Prüfung abweisen.
- **FR-018**: Der Server MUSS alle Eingaben auf Länge, Bereich und erlaubte Zeichen prüfen.
- **FR-019**: Schlüssel, das Geheimnis des Altsystems, Signaturen, eingegebene Prüfcodes, Namen und Summen DÜRFEN weder in Logs und Sicherheitsereignissen noch im
  Browser-Speicher stehen. Die Prüfdaten MÜSSEN aus der Adresszeile verschwinden, sobald VERA sie übernommen hat.
- **FR-020**: Ohne Schlüssel für die Signatur DARF VERA im Produktivbetrieb nicht starten. Frühere Schlüssel MÜSSEN sich zum Prüfen
  hinterlegen lassen, damit ein Wechsel alte Ausdrucke nicht entwertet. Wird ein Schlüssel bekannt, MUSS er sich entfernen lassen; seine
  Codes gelten dann nicht mehr.

### Key Entities

- **Prüfcode**: Mandatsnummer, Nummer der Version und Signatur. Er wird aus der Version gebildet und nicht gespeichert, außer als Bild im
  Dokument.
- **Prüfergebnis**: echt oder nicht, Verfahren und bei einem echten QR-Code die Eckdaten der Version. Es wird nicht gespeichert.
- **Alter Prüfcode**: 20 Zeichen aus Gesamtsumme und Anzahl der Positionen, gebildet mit dem Geheimnis des Altsystems.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100 % der Seiten „Versicherungsschein“ und „Inhalt“ neu abgeschlossener Versionen tragen einen lesbaren QR-Code, der die
  Prüfung besteht.
- **SC-002**: Der QR-Code ist in 100 % der Testfälle lesbar: Schwarzweiß, 150 dpi, unscharf, leicht gedreht und auf 71 % verkleinert (A4 auf A5).
- **SC-003**: Vom Scannen bis zum Ergebnis vergehen bei angemeldeter Geschäftsstelle höchstens 2 Sekunden.
- **SC-004**: 100 % der geprüften Veränderungen an Mandatsnummer, Version, Signatur, Summe, Anzahl oder Datum werden als „nicht echt“
  erkannt.
- **SC-005**: 100 % der geprüften Zugriffe ohne Rolle der Geschäftsstelle werden abgewiesen, ohne Angaben zum Mandat.
- **SC-006**: Alle Testfälle mit bekannten Codes des alten Verfahrens werden richtig beurteilt.
- **SC-007**: Fünf Ausdrucke lassen sich mit einem Handscanner nacheinander prüfen, ohne Maus oder Tastatur zu berühren.

## Assumptions

- Ein echter Code beweist, dass VERA diese Version abgeschlossen hat, nicht, dass der übrige Text des Ausdrucks unverändert ist. Dafür zeigt
  VERA die Eckdaten zum Vergleich. Die einzelnen Positionen sind nicht abgedeckt; nach 046 sieht die Geschäftsstelle sie nicht.
- Wer den QR-Code eines echten Scheins auf einen anderen kopiert, fällt nur beim Vergleich der Eckdaten auf.
- Das alte Verfahren hat Jochen am 2026-12-19 an einem echten Ausdruck nachgerechnet. Tests nutzen ein erfundenes Geheimnis; die Probe mit dem
  echten macht der Betreiber nach dem Einspielen.
- Die Mandatsnummer im Verlauf des Browsers ist hinnehmbar, weil der Verweis so entschieden ist und nur Nummer und Signatur enthält.
- Unterschriebene, eingescannte Scheine (044) werden nicht automatisch geprüft.

## Out of Scope

- Prüfung durch Vertrauenspersonen, Mitglieder oder die Öffentlichkeit.
- QR-Code auf Anlagen (041), Informationsblatt (043) und Schreiben (030).
- Nachträglicher QR-Code auf gespeicherten Dokumenten; Prüfen eines hochgeladenen Fotos oder PDFs.
- Verlauf der eigenen Prüfungen in der Oberfläche.
