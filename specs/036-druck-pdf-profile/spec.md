# Feature Specification: Druck- und PDF-Profile

**Feature Branch**: `036-druck-pdf-profile`

**Created**: 2026-12-28

**Status**: Draft

**Issue**: [#71](https://github.com/t08094a/vera-next/issues/71)

**Input**: User description: "Issue #71 „Druck- und PDF-Profile in den Einstellungen“ (Teil von #70). Die Vertrauensperson legt
in ihren Einstellungen fest, wie die Versicherungsdokumente zusammengestellt werden, getrennt für Druck und PDF-Ausgabe.
Vorgegebene Druckprofile (Gesamtausdruck 3× Versicherungsschein, 2× Inhalt; Einzeldruck 1×, 1×; Mandant und Vertrauensperson
1×, 1×, 1×, 1×), eigene Profile mit Name und Abfolge der Dokumente mit Anzahl, ein Favorit, Option Duplex mit Leerseiten.
PDF-Profile ebenso mit Standardprofil und optionalen Leerseiten. Beim Drucken bzw. Erzeugen der PDF ist das Favoriten- bzw.
Standardprofil vorausgewählt. Profile gehören der Vertrauensperson. Jedes Dokument beginnt auf einer Vorderseite, auch bei
mehrseitigem Versicherungsschein. Anlagen (#72) lassen sich aufnehmen."

## Clarifications

### Session 2026-12-28

Jochen war bei dieser Klärung nicht erreichbar. Die Antworten sind deshalb **vorläufige Annahmen**, keine Entscheidungen von
ihm; er bestätigt oder ändert sie im Review.

- Q: Entsteht das Abschreibungsdokument je Einzelstück (Kommentar zu #71, 019 FR-017) mit diesem Feature? → A (vorläufig): Nein.
  Laut #92 fehlt noch seine Vorlage, und Dokumente einer abgeschlossenen Version bleiben danach unverändert. Sobald es das
  Dokument gibt, lässt es sich in Profile aufnehmen (FR-006, Out of Scope).
- Q: Lassen sich die vorgegebenen Profile ändern? → A (vorläufig): Nur ihre Leerseiten. Für alles andere übernimmt man sie als
  Vorlage. So kann VERA sie später um Anlagen ergänzen (FR-003).
- Q: Welches Profil ist zu Beginn Favorit? → A (vorläufig): „Gesamtausdruck“, das in #71 zuerst genannte. Vor jedem Druck steht
  die Zusammenstellung zur Bestätigung (FR-005, FR-020).
- Q: Werden beim Drucken aus der Vorschau dieselben Profile angeboten? → A (vorläufig): Ja. Sonst gäbe es zwei Arten zu drucken,
  eine davon ohne Favorit (FR-020, FR-023).

## Ausgangslage

- VERA erzeugt beim Abschluss einer Version ein unveränderliches PDF: Seite 1 „Versicherungsschein“, ab Seite 2 „Inhalt“
  (021). Es lässt sich ansehen, aus der Vorschau drucken und herunterladen (032), immer als Ganzes und einmal.
- Unterschrieben werden mehrere Exemplare. Wer drei Versicherungsscheine und zwei Inhalte braucht, muss heute mehrmals
  drucken und im Druckdialog Seiten auswählen.
- Beim beidseitigen Druck landet der Inhalt auf der Rückseite des Versicherungsscheins.
- Die Seite „Einstellungen“ enthält die Angaben der Vertrauensperson (023).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Versicherungsschein nach Profil drucken (Priority: P1)

Die Vertrauensperson hat eine Version abgeschlossen und druckt mit einem Vorgang alle Exemplare, die sie zur Unterschrift
braucht.

**Why this priority**: Das ist der Zweck von #71 und liefert schon mit den vorgegebenen Profilen den Nutzen.

**Independent Test**: Version abschließen, „Drucken“ wählen: Der Favorit ist vorausgewählt; der Ausdruck enthält die Dokumente
in Abfolge und Anzahl des gewählten Profils.

**Acceptance Scenarios**:

1. **Given** eine abgeschlossene Version und noch nie geänderte Profile, **When** „Drucken“ gewählt wird, **Then** ist
   „Gesamtausdruck“ vorausgewählt, und VERA nennt die Zusammenstellung „3× Versicherungsschein, 2× Inhalt“.
2. **Given** diese Auswahl, **When** „Einzeldruck“ gewählt und gedruckt wird, **Then** enthält der Ausdruck genau einen
   Versicherungsschein und danach einen Inhalt; der Favorit bleibt „Gesamtausdruck“.
3. **Given** das Profil „Mandant und Vertrauensperson“, **When** gedruckt wird, **Then** ist die Reihenfolge
   Versicherungsschein, Inhalt, Versicherungsschein, Inhalt.
4. **Given** die Vorschau eines Versicherungsscheins, **When** dort „Drucken“ gewählt wird, **Then** erscheint dieselbe Auswahl.
5. **Given** ein fremdes Mandat, **When** eine Zusammenstellung abgerufen wird, **Then** verhält sich VERA, als gäbe es das
   Mandat nicht.

---

### User Story 2 - PDF nach Profil herunterladen (Priority: P1)

Die Vertrauensperson speichert den Versicherungsschein als PDF, um ihn weiterzugeben, und wählt die Zusammenstellung.

**Why this priority**: Zweiter Teil des Issues. Ohne ihn hätten Druck und PDF verschiedene Regeln.

**Independent Test**: „Herunterladen“ wählen, Standardprofil bestätigen und die Datei mit dem gespeicherten Dokument vergleichen;
danach ein eigenes Profil wählen und die Seiten zählen.

**Acceptance Scenarios**:

1. **Given** noch nie geänderte PDF-Profile, **When** „Herunterladen“ gewählt und bestätigt wird, **Then** entsteht genau die
   Datei, die beim Abschluss der Version gespeichert wurde.
2. **Given** ein eigenes PDF-Profil als Standard, **When** „Herunterladen“ gewählt wird, **Then** ist es vorausgewählt, und die
   Datei enthält seine Dokumente in seiner Abfolge und Anzahl.
3. **Given** die Auswahl für PDF, **Then** stehen dort nur PDF-Profile, keine Druckprofile.

---

### User Story 3 - Eigene Profile pflegen (Priority: P2)

Die Vertrauensperson richtet in den Einstellungen ein Profil ein, das zu ihrer Arbeitsweise passt, und macht es zum Favoriten.

**Why this priority**: Die vorgegebenen Profile decken die üblichen Fälle ab; eigene braucht nicht jede Person.

**Independent Test**: Profil anlegen, ändern, zum Favoriten machen, löschen; jeweils neu laden und die Auswahl beim Drucken
prüfen.

**Acceptance Scenarios**:

1. **Given** die Einstellungen, **When** ein Druckprofil „Für das Büro“ mit 2× Versicherungsschein und 1× Inhalt angelegt wird,
   **Then** steht es in der Liste der Druckprofile und beim Drucken zur Wahl, nicht aber bei den PDF-Profilen.
2. **Given** ein eigenes Profil, **When** es zum Favoriten gemacht wird, **Then** ist es beim nächsten Drucken vorausgewählt,
   auch auf einem anderen Gerät.
3. **Given** ein eigenes Profil als Favorit, **When** es nach Rückfrage gelöscht wird, **Then** ist wieder das erste
   vorgegebene Profil Favorit.
4. **Given** ein vorgegebenes Profil, **Then** lassen sich Name und Abfolge nicht ändern und das Profil nicht löschen; es lässt
   sich als Vorlage für ein eigenes übernehmen.
5. **Given** zwei Vertrauenspersonen, **When** die eine ihre Profile ändert, **Then** sieht die andere ihre eigenen unverändert.
6. **Given** ein leerer Name, ein schon vergebener Name oder kein Dokument, **When** gespeichert wird, **Then** steht der Fehler
   am Feld, und nichts ist gespeichert.

---

### User Story 4 - Leerseiten für beidseitigen Druck (Priority: P2)

Die Vertrauensperson druckt beidseitig. Der Inhalt soll nicht auf der Rückseite des Versicherungsscheins stehen.

**Why this priority**: Der Versicherungsschein wird als einzelnes Blatt unterschrieben und abgelegt. Ohne Leerseiten ist der
beidseitige Druck unbrauchbar.

**Independent Test**: Leerseiten im Profil einschalten und die Seitenfolge von Druck und PDF prüfen, mit gerader und ungerader
Seitenzahl des Inhalts.

**Acceptance Scenarios**:

1. **Given** „Gesamtausdruck“ mit Leerseiten, **When** gedruckt wird, **Then** folgt auf jeden einseitigen Versicherungsschein
   eine leere Seite, und jedes Dokument beginnt auf einer Vorderseite.
2. **Given** ein Dokument mit gerader Seitenzahl, **Then** folgt darauf keine Leerseite.
3. **Given** das letzte Dokument hat eine ungerade Seitenzahl, **Then** folgt darauf keine Leerseite.
4. **Given** ein PDF-Profil mit Leerseiten, **When** die PDF erzeugt wird, **Then** gelten dieselben Regeln.
5. **Given** Leerseiten sind eingeschaltet, **When** gedruckt werden soll, **Then** weist VERA darauf hin, dass der beidseitige
   Druck im Druckdialog zu wählen ist.

### Edge Cases

- Das gewählte Profil wurde in einem anderen Fenster gelöscht: VERA druckt nichts, nennt den Grund und lädt die Auswahl neu.
- Profile wurden in einem anderen Fenster geändert: Speichern überschreibt sie nicht, sondern verlangt neues Laden.
- Das gespeicherte Dokument ist beschädigt oder fehlt, die Grenze der Lesezugriffe ist erreicht: dieselben Meldungen wie bisher.
- Die Profile lassen sich nicht laden: VERA sagt das und bietet einen neuen Versuch an; es druckt nichts Ungefragtes.
- Versionen, die vor diesem Feature abgeschlossen wurden, lassen sich genauso zusammenstellen.
- Doppeltes Antippen: Es entsteht ein Ausdruck oder eine Datei.
- Ein Browser kann nicht drucken: VERA verweist auf das Herunterladen (032 FR-012).
- Der Druck wird während der Vorbereitung abgebrochen: Es öffnet sich kein Druckdialog.

## Requirements *(mandatory)*

### Functional Requirements

#### Profile

- <a id="fr-001"></a>**FR-001**: VERA MUSS zwei getrennte Listen von Profilen führen, Druckprofile und PDF-Profile. Ein Profil
  besteht aus Name, Abfolge von Dokumenten mit Anzahl und der Angabe, ob Leerseiten eingefügt werden.
- <a id="fr-002"></a>**FR-002**: Vorgegeben MÜSSEN sein, in dieser Reihenfolge und ohne Leerseiten:
  - Druck: „Gesamtausdruck“ (3× Versicherungsschein, 2× Inhalt), „Einzeldruck“ (1× Versicherungsschein, 1× Inhalt) und
    „Mandant und Vertrauensperson“ (1× Versicherungsschein, 1× Inhalt, 1× Versicherungsschein, 1× Inhalt)
  - PDF: „Versicherungsschein und Inhalt“ (1× Versicherungsschein, 1× Inhalt)
- <a id="fr-003"></a>**FR-003**: Bei vorgegebenen Profilen DARF die Vertrauensperson nur die Leerseiten ändern. Name und Abfolge
  sind fest, und sie lassen sich nicht löschen. Jedes Profil MUSS sich als Vorlage für ein eigenes übernehmen lassen.
- <a id="fr-004"></a>**FR-004**: Eigene Profile MUSS die Vertrauensperson anlegen, ändern und nach Rückfrage löschen können,
  höchstens 20 je Liste. Der Name hat 1 bis 60 druckbare Zeichen und kommt in seiner Liste nur einmal vor, ohne Unterschied von
  Groß- und Kleinschreibung und auch gegenüber den vorgegebenen Namen. Die Abfolge hat 1 bis 10 Einträge mit Anzahl 1 bis 9,
  zusammen höchstens 20 Exemplare. Das sind technische Schutzgrenzen und nicht einstellbar.
- <a id="fr-005"></a>**FR-005**: In jeder Liste MUSS genau ein Profil als Favorit (Druck) oder Standard (PDF) gelten, zu Beginn das
  erste vorgegebene. Wird dieses eigene Profil gelöscht, gilt wieder das erste vorgegebene.
- <a id="fr-006"></a>**FR-006**: Zur Wahl stehen die Dokumente „Versicherungsschein“ und „Inhalt“. Weitere Dokumente, etwa die
  Anlagen aus #72, MÜSSEN sich später ergänzen lassen, ohne dass gespeicherte Profile ungültig werden oder umgestellt werden
  müssen.

#### Zusammenstellen

- <a id="fr-010"></a>**FR-010**: Die Ausgabe MUSS die Dokumente der abgeschlossenen Version in der Abfolge und Anzahl des Profils
  enthalten. Inhalt, Maße und Aussehen jeder Seite MÜSSEN dem beim Abschluss gespeicherten Dokument (021 FR-002) entsprechen; das
  gespeicherte Dokument DARF sich nicht ändern. Seitenangaben wie „Seite 2 von 5“ bleiben wie im gespeicherten Dokument.
- <a id="fr-011"></a>**FR-011**: Sind Leerseiten eingeschaltet, MUSS VERA nach jedem Exemplar mit ungerader Seitenzahl eine leere
  Seite im Format DIN A4 einfügen, außer nach dem letzten. So beginnt jedes Exemplar auf einer Vorderseite, gleich wie viele
  Seiten es hat.
- <a id="fr-012"></a>**FR-012**: Ergibt ein Profil genau ein Exemplar jedes Dokuments in der ursprünglichen Reihenfolge ohne
  Leerseite dazwischen, MUSS die unveränderte gespeicherte Datei ausgegeben werden (021 FR-002, FR-015).
- <a id="fr-013"></a>**FR-013**: Die Datei MUSS wie bisher `Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf` heißen, ohne aktive
  Inhalte sein und nicht zwischengespeichert werden (021 FR-019).

#### Drucken und Herunterladen

- <a id="fr-020"></a>**FR-020**: Überall, wo der Versicherungsschein einer Version angeboten wird, MÜSSEN Drucken und Herunterladen
  möglich sein, auch in der Vorschau. Beide MÜSSEN vorher nach dem Profil fragen, mit dem Favoriten bzw. Standard als Vorauswahl,
  und die Zusammenstellung des gewählten Profils nennen. Die Wahl gilt nur für diesen Vorgang.
- <a id="fr-021"></a>**FR-021**: Der Druck MUSS die Regeln der Vorschau einhalten: DIN A4, mindestens 300 dpi, Fortschritt, Abbruch
  und kein Druck unvollständiger Seiten (032 FR-011, FR-012, FR-030). Für die abgerufene Datei und ihre Seitenbilder gilt 032
  FR-026: nur im Arbeitsspeicher, verworfen nach Druck, Abbruch, Abmelden und beim Verlassen der Seite.
- <a id="fr-022"></a>**FR-022**: Hat das gewählte Druckprofil Leerseiten, MUSS VERA vor dem Drucken sagen, dass der beidseitige Druck
  im Druckdialog zu wählen ist. VERA kann ihn nicht selbst einschalten.
- <a id="fr-023"></a>**FR-023**: Die Vorschau MUSS weiter das gespeicherte Dokument zeigen, ohne Wiederholungen und Leerseiten.

#### Schutz

- <a id="fr-030"></a>**FR-030**: Profile gehören der Vertrauensperson. Nur sie selbst DARF sie lesen und ändern; kein Aufruf nimmt ein
  Konto entgegen. Administratoren und andere Rollen haben keinen Zugriff.
- <a id="fr-031"></a>**FR-031**: Für die Ausgabe nach Profil MÜSSEN dieselben Rechte, Prüfungen und Meldungen gelten wie für das
  gespeicherte Dokument (021 FR-014, FR-015): nur die zuständige Vertrauensperson, fremde und unbekannte Mandate und Versionen
  gleich, Prüfsumme vor der Ausgabe, keine Ausgabe für eingeschränkte Mandate (004). Jeder Abruf MUSS vorher als Lesezugriff
  protokolliert sein und zählt zur Grenze der Lesezugriffe. Die zusammengestellte Datei DARF der Server nicht speichern.
- <a id="fr-032"></a>**FR-032**: Alle Eingaben MÜSSEN am Server geprüft und bei Fehlern mit Angabe des Feldes abgewiesen werden, ohne
  die Eingabe zu wiederholen; unbekannte Dokumente, Profile und Felder werden abgewiesen. Korrigiert wird nichts, nur Leerraum am
  Rand eines Namens wird entfernt. Gespeichert wird nur auf dem gelesenen Stand.
- <a id="fr-033"></a>**FR-033**: Ein Konto DARF Profile höchstens 60-mal je Stunde speichern (feste Schutzgrenze).
- <a id="fr-034"></a>**FR-034**: Profile enthalten keine Mandatsdaten. Beim Namen MUSS stehen, dass keine Namen von Mitgliedern
  hineingehören. Namen von Profilen DÜRFEN nicht in Logs, Adressen, Sicherheitsereignissen oder im Zugriffsprotokoll stehen.
  Änderungen an Profilen brauchen weder erneute Anmeldung noch Verlauf.
- <a id="fr-035"></a>**FR-035**: Profile bleiben, solange das Konto besteht. Das Löschen von Konten (eigenes Feature) MUSS sie
  mitlöschen, und eine Auskunft nach Art. 15 DSGVO an die Vertrauensperson umfasst sie. Aufbewahrungsübersicht und
  Sicherheitsinventar MÜSSEN sie nennen.

#### Unterlagen

- <a id="fr-040"></a>**FR-040**: 021 FR-013 und 032 FR-010, FR-011 und FR-013 MÜSSEN auf die Auswahl nach Profil verweisen.
  Release-Hinweise, README der betroffenen Module und die Anleitung zur Datenbankrolle MÜSSEN angepasst sein.
- <a id="fr-041"></a>**FR-041**: Einstellungen und Auswahl MÜSSEN WCAG 2.2 AA erfüllen, sich ganz mit der Tastatur bedienen lassen und
  ab 320 Bildpunkten Breite nutzbar sein. Die Reihenfolge der Dokumente MUSS sich ohne Ziehen ändern lassen. Der Ausdruck der
  Mandatsseite selbst DARF sich nicht ändern.

### Key Entities

- **Profil**: Name, Abfolge aus Einträgen, Leerseiten ja oder nein; vorgegeben oder eigen; gehört zu Druck oder PDF.
- **Eintrag**: Dokument (Versicherungsschein, Inhalt, später Anlagen) und Anzahl.
- **Profile einer Vertrauensperson**: eigene Profile beider Listen, je ein Favorit bzw. Standard, Leerseiten der vorgegebenen
  Profile, Stand.
- **Zusammenstellung**: entsteht je Abruf aus dem gespeicherten Dokument und einem Profil und wird nicht gespeichert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Alle Exemplare eines Profils lassen sich vom Mandat aus in höchstens 2 Schritten bis zum Druckdialog drucken.
- **SC-002**: Bei allen geprüften Profilen und Seitenzahlen (Versicherungsschein mit 1 bis 3, Inhalt mit 1 bis 4 Seiten) stimmen
  Abfolge und Anzahl, und mit Leerseiten beginnt jedes Exemplar auf einer ungeraden Seite.
- **SC-003**: Mit dem vorgegebenen PDF-Profil ist die Datei Byte für Byte gleich der beim Abschluss gespeicherten.
- **SC-004**: Die Zusammenstellung mit 20 Exemplaren eines Versicherungsscheins mit 200 Positionen steht nach höchstens 2
  Sekunden bereit, ohne Übertragungszeit, und ist höchstens 1 MB größer als das gespeicherte Dokument.
- **SC-005**: 100 % der geprüften Zugriffe auf fremde Mandate und ohne die Rolle der Vertrauensperson werden abgewiesen; jede
  Ausgabe steht genau einmal im Zugriffsprotokoll.
- **SC-006**: Die automatische Prüfung der Barrierefreiheit meldet für Einstellungen und Auswahl keine Verstöße.

## Assumptions

- „Duplex“ und „Leerseite nach dem Versicherungsschein“ aus #71 sind dieselbe Option. Maßgeblich ist das Akzeptanzkriterium,
  dass jedes Dokument auf einer Vorderseite beginnt.
- Der Versicherungsschein ist nach 021 FR-003 immer genau eine Seite. Die Regel für Leerseiten hängt davon nicht ab.
- Die Antworten unter „Clarifications“ gelten vorläufig, bis Jochen sie bestätigt.
- Profile gehören zur Person und nicht zum Gerät oder Drucker.

## Out of Scope

- Anlagen zum Antrag (#72): Die Dokumente gibt es noch nicht.
- Abschreibungsdokument je Einzelstück (Kommentar zu #71, 019 FR-017): Die Vorlage fehlt noch, siehe #92.
- Beidseitigen Druck, Papierfach oder Drucker aus VERA heraus einstellen.
- Profile für Kündigungsschreiben, Fotos und Probedokument.
- Profile, die ein Administrator für alle vorgibt.
