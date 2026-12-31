# Feature Specification: Häufige Fragen (FAQ) in VERA

**Feature Branch**: `b-/project-thread-6oklt7`

**Created**: 2026-12-27

**Status**: Draft

**Issue**: [#67](https://github.com/t08094a/vera-next/issues/67)

**Input**: User description: "Issue #67: Eine FAQ in VERA mit häufigen Fragen für Vertrauenspersonen (und ggf.
Versicherungsnehmer), z. B. zu optierend/pauschalierend, netto/brutto, Ernte- und Referenzwerten, Ablauf der
Versionserstellung und Sitzungsende."

## Clarifications

### Session 2026-12-27

- Q: Für wen sind die häufigen Fragen in VERA gedacht? → A (Jochen): Nur für Vertrauenspersonen (FR-001).
- Q: Wer soll die Texte der häufigen Fragen pflegen? → A (Jochen): Administratoren in VERA, auf einer eigenen
  Verwaltungsseite mit Verlauf (FR-005 bis FR-011).

## Ausgangslage

- Erklärungen stehen heute nur dort, wo man sie im Formular aufklappt, zum Beispiel am Feld „Optierend“ (008 FR-002).
  Wer wissen will, wie eine Version entsteht oder was mit Eingaben beim Sitzungsende geschieht, findet in VERA nichts.
- Einstellungen der Organisation pflegen Administratoren unter „Verwaltung“ mit erneuter Anmeldung, Prüfung der gelesenen
  Version, Verlauf und Sicherheitsereignis (008 FR-013). Der Verlauf steht auf der Seite „Organisation“ und wird 731 Tage
  aufbewahrt (006 FR-016).
- Mitglieder haben keinen Zugang zu VERA (#87 ist noch nicht umgesetzt).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Antwort auf eine häufige Frage finden (Priority: P1)

Eine Vertrauensperson bereitet einen Hofbesuch vor und ist unsicher, ob sie Beträge netto oder brutto eintragen muss. Sie
öffnet im Hauptmenü „Häufige Fragen“, sieht die Fragen nach Themen geordnet, klappt die passende auf und liest die Antwort.

**Why this priority**: Das ist das Ziel des Issues. Falsch angesetzte Beträge führen zu Unterversicherung oder zu hohem
Beitrag.

**Independent Test**: Ohne jede Einstellung als Vertrauensperson „Häufige Fragen“ öffnen, jede Frage aufklappen und die
Antworten mit dem Verhalten von VERA vergleichen.

**Acceptance Scenarios**:

1. **Given** eine angemeldete Vertrauensperson, **When** sie „Häufige Fragen“ im Hauptmenü wählt, **Then** sieht sie alle
   Fragen nach Themen geordnet; die Antworten sind zugeklappt.
2. **Given** die Seite, **When** sie eine Frage aufklappt, **Then** steht die Antwort mit ihren Absätzen direkt darunter, und
   andere geöffnete Antworten bleiben offen.
3. **Given** ein Konto ohne die Rolle Vertrauensperson, **Then** fehlt der Menüpunkt, die Adresse der Seite führt zur
   Startseite des Kontos, und der Server gibt die Fragen über diesen Weg nicht heraus.
4. **Given** niemand ist angemeldet, **When** die Adresse der Seite geöffnet wird, **Then** erscheint die Anmeldung.
5. **Given** noch niemand hat die Fragen geändert, **Then** erscheinen die mit VERA ausgelieferten Fragen.

---

### User Story 2 - Fragen und Antworten pflegen (Priority: P1)

Der Geschäftsstelle fällt auf, dass immer wieder nach demselben Ablauf gefragt wird. Ein Administrator öffnet „Verwaltung →
Häufige Fragen“, ergänzt Frage und Antwort unter einem Thema, schiebt sie nach oben und speichert. Vertrauenspersonen sehen
sie beim nächsten Öffnen der Seite.

**Why this priority**: Entscheidung von Jochen (2026-12-27). Ohne Pflege in VERA bräuchte jede Textänderung eine neue
Version des Programms.

**Independent Test**: Als Administrator eine Frage hinzufügen, eine ändern, eine verschieben, eine entfernen und speichern;
als Vertrauensperson das Ergebnis ansehen; Verlauf auf „Organisation“ prüfen.

**Acceptance Scenarios**:

1. **Given** die Verwaltungsseite, **When** ein Administrator Fragen hinzufügt, ändert, verschiebt oder entfernt und
   speichert, **Then** gilt genau dieser Stand sofort für alle Vertrauenspersonen.
2. **Given** keine erneute Anmeldung, **When** gespeichert werden soll, **Then** verlangt VERA sie; bis dahin ändert sich
   nichts.
3. **Given** ein anderer Administrator hat inzwischen gespeichert, **When** gespeichert wird, **Then** weist VERA das ab, sagt
   es und lädt den aktuellen Stand.
4. **Given** eine ungültige Angabe, **When** gespeichert wird, **Then** steht der Fehler am betroffenen Feld, und nichts wird
   gespeichert.
5. **Given** eine gespeicherte Änderung, **Then** steht im Verlauf der Organisation, wer wann welche Fragen wie geändert hat.
6. **Given** nicht gespeicherte Eingaben, **When** der Administrator die Seite verlässt, **Then** fragt VERA nach (025
   FR-014).

### Edge Cases

- Alle Fragen werden entfernt: Das ist erlaubt. Die Seite sagt dann, dass noch keine Fragen hinterlegt sind; die
  ausgelieferten Fragen kommen nicht zurück.
- Eine Antwort enthält Zeichen wie `<b>` oder eine Internetadresse: Sie erscheinen als Text, nichts wird ausgeführt oder
  verlinkt.
- Fragen desselben Themas stehen nicht nebeneinander in der Liste: Die Seite fasst sie trotzdem unter einem Thema zusammen,
  Themen in der Reihenfolge ihres ersten Auftretens.
- Dieselbe Frage kommt im selben Thema zweimal vor: Fehler am zweiten Eintrag.
- Nur die Reihenfolge ändert sich: Auch das ist eine Änderung und steht im Verlauf.
- Speichern ohne Unterschied: kein neuer Stand, kein Eintrag im Verlauf.
- Die Fragen lassen sich nicht laden: Die Seite sagt das, statt leer zu bleiben.
- Eine neue Version von VERA bringt geänderte ausgelieferte Fragen mit: Sie erscheinen nur, solange niemand die Fragen
  geändert hat.

## Requirements *(mandatory)*

### Functional Requirements

**Lesen**

- **FR-001**: Vertrauenspersonen MÜSSEN im Hauptmenü die Seite „Häufige Fragen“ erreichen. Nicht angemeldete Personen und
  Konten ohne diese Rolle DÜRFEN sie nicht erhalten; das prüft der Server. Administratoren lesen den Inhalt nur auf der
  Verwaltungsseite.
- **FR-002**: Die Seite MUSS die Fragen nach Themen geordnet zeigen, in der Reihenfolge der Verwaltung. Jede Frage MUSS sich
  einzeln auf- und zuklappen lassen, auch nur mit der Tastatur und mit Screenreader. Beim Öffnen sind alle zugeklappt.
- **FR-003**: Fragen und Antworten MÜSSEN als reiner Text mit Zeilenumbrüchen erscheinen. Auszeichnungen, Skripte und
  Internetadressen DÜRFEN nicht wirken.
- **FR-004**: Fehlt eine Frage, MUSS die Seite auf die Geschäftsstelle verweisen, seit 050 mit dem Weg zu einer Frage in VERA.

**Pflegen**

- **FR-005**: Administratoren MÜSSEN unter „Verwaltung → Häufige Fragen“ die ganze Liste pflegen können: Eintrag hinzufügen,
  ändern, nach oben und unten verschieben, entfernen. Andere Rollen DÜRFEN das nicht; das prüft der Server.
- **FR-006**: Ein Eintrag hat Thema (2 bis 60 Zeichen), Frage (3 bis 200 Zeichen) und Antwort (3 bis 3000 Zeichen,
  Zeilenumbrüche erlaubt). Es gibt 0 bis 50 Einträge mit zusammen höchstens 20.000 Zeichen. Dieselbe Frage DARF je Thema nur
  einmal vorkommen. Das sind technische Grenzen, keine Einstellungen.
- **FR-007**: Der Server MUSS alle Angaben prüfen. Verboten sind Steuerzeichen (auch Tabulatoren; der Zeilenumbruch
  ist nur in der Antwort erlaubt), unsichtbare Formatzeichen einschließlich der Zeichen, die die Schreibrichtung ändern,
  die Unicode-Trennzeichen für Zeilen und Absätze und unvollständige Zeichen. Alle übrigen Zeichen sind erlaubt.
  Ungültige Angaben werden mit Feld und Grund abgewiesen, nie still geändert; einzige Ausnahme:
  Leerzeichen und Leerzeilen am Anfang und Ende entfallen.
- **FR-008**: Speichern MUSS eine erneute Anmeldung (höchstens 5 Minuten alt) verlangen und den zuvor gelesenen Stand
  mitsenden. Hat ihn inzwischen jemand geändert, MUSS der Server die ganze Änderung abweisen. Die Seite lädt den neuen Stand
  und fordert auf, die Änderung erneut einzutragen; die eigenen Eingaben gehen dabei verloren, zusammengeführt wird nichts.
- **FR-009**: Jede Änderung MUSS im Verlauf der Organisation stehen: Zeitpunkt, Person, betroffene Einträge mit altem und
  neuem Text, bei geänderter Reihenfolge die Reihenfolge. Das Sicherheitsereignis nennt nur, dass die häufigen Fragen
  geändert wurden, keinen Text. Verlauf und Sicherheitsereignis bleiben 731 Tage wie bei den
  übrigen Einstellungen (006 FR-016), auch wenn der Eintrag danach entfernt wird. Neuer Stand, Verlauf und
  Sicherheitsereignis entstehen gemeinsam oder gar nicht.
- **FR-010**: Eine Änderung MUSS ab dem nächsten Öffnen der Seite gelten, ohne neue Version des Programms.
- **FR-011**: Die Verwaltungsseite MUSS darauf hinweisen, dass alle Vertrauenspersonen die Texte sehen und deshalb keine
  Namen oder Angaben aus Mandaten hineingehören.

**Ausgelieferte Fragen**

- **FR-012**: Solange niemand die Fragen geändert hat, MUSS VERA mitgelieferte zeigen. Sie beantworten mindestens:
  - **Umsatzsteuer**: Was heißt optierend, was pauschalierend? Welche Beträge gelten netto, welche brutto? Was geschieht
    beim Umstellen eines Mandats auf „optierend“ und zurück?
  - **Versicherungsumfang** (Jochen 2026-12-29): Was ist eine Nebenversicherung?
  - **Erntewerte und Referenzwerte**: Wie entsteht der Betrag eines Erntewerts? Woher kommen die Referenzwerte, und
    übernimmt VERA sie? Warum ist ein Betrag auf volle 50 € aufgerundet? Was bedeutet der Hinweis zu den Aufräumarbeiten?
  - **Versicherungsschein und Versionen**: Wie entsteht die erste Version? Wie ändert man einen abgeschlossenen
    Versicherungsschein? Was lässt sich ohne neue Version ändern? Ab wann gilt eine Version? Wie nimmt man Änderungen einer
    offenen Version zurück?
  - **Sitzung und Entwürfe**: Wann endet die Sitzung? Was geschieht mit nicht gespeicherten Eingaben? Wo stehen die
    Entwürfe?
- **FR-013**: Die mitgelieferten Antworten MÜSSEN das Verhalten von VERA beschreiben und Menüpunkte, Schaltflächen und Felder
  so nennen, wie sie in VERA heißen. Sie DÜRFEN keinen Wert nennen, den Administratoren in den Einstellungen pflegen
  (Steuersätze, Prüfgrenzen, Fristen).
- **FR-014**: Die mitgelieferten Antworten zur Umsatzsteuer MÜSSEN sagen, dass VERA keine Steuerberatung gibt und die Auskunft
  vom Mitglied oder seinem Steuerberater kommt. Für die Einzelheiten verweisen sie auf die Erklärung am Feld „Optierend“.

**Datenschutz**

- **FR-015**: Die Seite DARF keine Mandatsdaten zeigen. Fragen und Antworten DÜRFEN nicht in technischen Logs, Adressen oder
  im Speicher des Browsers stehen; Fehler nennen Feld und Grund, nie den Text. An personenbezogenen Daten
  wird zu einer Änderung wie bei den übrigen Einstellungen nur gespeichert, wer sie wann vorgenommen hat.

### Key Entities

- **Eintrag**: Thema, Frage, Antwort; die Stelle in der Liste bestimmt die Reihenfolge.
- **Häufige Fragen**: Liste der Einträge mit Stand (Version), Zeitpunkt und Person der letzten Änderung.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Vertrauensperson erreicht jede Antwort von jeder Seite aus mit höchstens zwei Klicks: Menüpunkt, Frage.
- **SC-002**: Alle fünf Beispiele des Issues (optierend/pauschalierend, netto/brutto, Ernte- und Referenzwerte, Ablauf der
  Versionserstellung, Sitzungsende) sind ab der ersten Anmeldung beantwortet.
- **SC-003**: Ein Administrator ergänzt eine Frage in unter 3 Minuten, einschließlich erneuter Anmeldung, und
  Vertrauenspersonen sehen sie beim nächsten Öffnen.
- **SC-004**: Jede Aussage der mitgelieferten Antworten ist mit einer Anforderung der Spezifikation belegt.
- **SC-005**: Beide Seiten sind ab 320 Bildpunkten Breite ohne seitliches Scrollen bedienbar und haben keine automatisch
  erkennbaren Barrieren.

## Assumptions

- Antworten bleiben reiner Text. Fettdruck, Listenformate, Bilder und Links sind ein eigenes Thema, falls sie fehlen.
- Eine Änderung gilt sofort. Entwürfe, Freigabe durch eine zweite Person oder ein Gültigkeitsdatum braucht es für
  Erklärtexte nicht; das Gültigkeitsdatum aus CLAUDE.md gilt für fachliche Werte.
- Links aus den Formularen auf einzelne Fragen gehören nicht dazu. Am Feld „Optierend“ steht die Erklärung schon; weitere
  Links wären ein eigenes Issue.
- Neue personenbezogene Daten entstehen nur im Verlauf (wer, wann) wie bei jeder Einstellung. Anzupassen ist die Übersicht der
  Aufbewahrung (docs/data-retention.md).
- Eine Suche in den Fragen ist bei höchstens 50 Einträgen nach Themen nicht nötig.
- „Frage direkt an die Geschäftsstelle“ (#68) ist mit 050 umgesetzt; der Verweis aus FR-004 führt dorthin.
- Die Antwort zur ersten Version beschreibt den Ablauf nach Spec 033. 038 erscheint deshalb nicht vor 033.
