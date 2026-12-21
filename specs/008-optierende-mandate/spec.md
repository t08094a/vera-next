# Feature Specification: Optierende Mandate

**Feature Branch**: `008-optierende-mandate`

**Created**: 2026-12-10

**Status**: Draft

**Input**: User description: "Bei der Mandatsanlage soll die Option bestehen, einem Mandat zu
hinterlegen, ob es optierend ist. Erkläre dem Anwender die Auswirkungen. Fokus speziell
optierende Landwirte. Nachträglich soll es möglich sein, auf optierend zu ändern. Dabei soll
die Vorschau auf die umgerechneten Werte erscheinen. Die Vorschau soll ausdruckbar sein (auch
PDF), Hinweis auf die Situation. Die Umrechnung bezieht sich nicht auf häusliches Inventar."

## Ausgangslage

- Das Feld „Optierend“ gibt es seit 001 (FR-017, `vatDeductible`): drei Möglichkeiten (keine
  Angabe, Ja, Nein); „Ja“ heißt, die Umsatzsteuer ist im Schadenfall als Vorsteuer abziehbar.
  Es ist bei Anlage und Bearbeitung wählbar, wird protokolliert und ab X+4 gelöscht
  (004 FR-003).
- Der Hinweis am Feld ist ein Satz. Was die Wahl für die Versicherungssummen bedeutet, sagt
  VERA nicht.
- Ändert eine Vertrauensperson „Optierend“ auf „Ja“, bleiben die Versicherungssummen, wie sie
  sind. Sie wurden bisher in der Regel mit Umsatzsteuer (brutto) erfasst.
- Ein Mandat hat neun Versicherungssummen; Summe neu und Summe alt berechnet der Server
  (001 FR-018, FR-019).

## Fachlicher Hintergrund (Kurzfassung, Belege in research.md)

- Land- und Forstwirte mit höchstens 600.000 Euro Gesamtumsatz im Vorjahr versteuern nach
  Durchschnittssätzen (§ 24 Abs. 1 UStG, „Pauschalierung“). Die Vorsteuer ist pauschal
  abgegolten; ein weiterer Vorsteuerabzug entfällt. Bei einer Wiederbeschaffung nach einem
  Schaden trägt der Landwirt die Umsatzsteuer selbst.
- Der Landwirt kann gegenüber dem Finanzamt auf die Pauschalierung verzichten und zur
  Regelbesteuerung „optieren“ (§ 24 Abs. 4 UStG). Die Erklärung geht bis zum 10. Tag eines
  Kalenderjahres ein, wirkt ab Beginn des Vorjahres und bindet mindestens fünf Kalenderjahre.
  Dann ist er zum Vorsteuerabzug berechtigt.
- Wer zum Vorsteuerabzug berechtigt ist, bekommt in der Sachversicherung die Umsatzsteuer
  nicht ersetzt; der Versicherungswert wird ohne Umsatzsteuer bemessen (Muster der
  Feuerversicherung AFB 2010 § 7 Nr. 3, § 8 Nr. 8). Bleiben die Summen brutto, zahlt das
  Mitglied Beitrag für einen Teil der Summe, der im Schadenfall nicht ersetzt wird.
- Häusliches Inventar ist privat. Dafür gibt es keinen Vorsteuerabzug; es bleibt brutto.

## Clarifications

### Session 2026-12-10

- Q: Was ist „optierend“? → A (Annahme, aus 001 FR-017 und Recherche): zum Vorsteuerabzug
  berechtigt; bei Landwirten der Verzicht auf die Durchschnittssatzbesteuerung nach
  § 24 Abs. 4 UStG. Das bestehende Feld wird weiterverwendet, kein neues.
- Q: Mit welchem Satz werden die Summen umgerechnet? → A (Jochen, 2026-12-10): „Häusliches
  Inventar darf nicht mit dem Prozentsatz reduziert werden. Der Prozentsatz richtet sich nach dem
  aktuellen Gesetz. Aktuell 19 %. Informiere den Anwender über die möglichen Prozentwerte und lass
  auswählen.“ Umsetzung: Die Vorschau bietet die Sätze des geltenden Rechts zur Auswahl
  (19 % allgemein, vorausgewählt; 7 % ermäßigt) mit Erläuterung, wann welcher gilt; der gewählte
  Satz gilt für alle Summen außer Häuslichem Inventar (FR-005). Verworfen: Satz je Summe fest
  vorgegeben (Vorschlag 7 %/19 %).
- Q: Sollen Administratoren die möglichen Steuersätze verwalten können? → A (Jochen,
  2026-12-10): „Ja, Admin pflegt die Sätze.“ Umsetzung: Verwaltungsseite „Umsatzsteuersätze“
  (FR-012, FR-013); ausgeliefert wird mit den Sätzen des geltenden Rechts (19 % vorausgewählt,
  7 %). Eine Gesetzesänderung braucht damit keine neue Version.
- Q: Kann der Steuersatz mit einer Periode versehen werden? → A (Jochen, 2026-12-10): „Offenes
  Ende bedeutet bis in alle Ewigkeit, bis ein Ende der Periode eingetragen wird. Überschneidungen
  sind nicht erlaubt.“ Umsetzung: Jede Satzart (z. B. allgemeiner Satz) hat Zeiträume mit
  Beginn, optionalem Ende und Satz; Zeiträume derselben Satzart dürfen sich nicht überschneiden
  (verschiedene Satzarten gelten nebeneinander). Die Vorschau bietet je Satzart den Satz des
  heutigen Tages an (FR-012).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - „Optierend“ bei der Anlage verstehen und richtig wählen (Priority: P1)

Eine Vertrauensperson legt ein Mandat für einen Landwirt an. Am Feld „Optierend“ öffnet sie
eine Erklärung: was „optierend“ heißt, woran sie erkennt, ob es zutrifft (Frage an das
Mitglied: „Haben Sie beim Finanzamt zur Regelbesteuerung optiert / ziehen Sie Vorsteuer ab?“),
und was es für die Summen bedeutet: bei „Ja“ werden alle Summen außer Häuslichem Inventar ohne
Umsatzsteuer eingetragen. Die Erklärung nennt ihre Rechtsgrundlagen.

**Why this priority**: Falsch erfasste Summen kosten das Mitglied Beitrag (zu hoch) oder
Entschädigung (Unterversicherung). Die richtige Wahl bei der Anlage vermeidet spätere
Korrekturen.

**Independent Test**: Anlageformular öffnen, Erklärung aufklappen, Inhalt und Quellen prüfen;
„Ja“ wählen und den Hinweis zu Netto-Summen sehen; ohne Speichern.

**Acceptance Scenarios**:

1. **Given** das Anlageformular, **When** die Vertrauensperson die Erklärung zu „Optierend“
   öffnet, **Then** sieht sie Bedeutung, Auswirkung auf die Summen, Ausnahme Häusliches
   Inventar, Bindung der Option und die Rechtsgrundlagen.
2. **Given** das Anlageformular, **When** „Ja“ gewählt wird, **Then** sagt ein Hinweis bei den
   Versicherungssummen, dass alle Summen außer Häuslichem Inventar ohne Umsatzsteuer
   einzutragen sind; die Summen werden nicht verändert.
3. **Given** „keine Angabe“ oder „Nein“, **When** das Mandat gespeichert wird, **Then**
   verhält sich alles wie bisher.

---

### User Story 2 - Nachträglich auf „optierend“ wechseln mit Vorschau (Priority: P1)

Ein Mitglied teilt mit, dass es zur Regelbesteuerung optiert hat. Die Vertrauensperson öffnet
das Mandat zur Bearbeitung und stellt „Optierend“ auf „Ja“. Sofort erscheint eine Vorschau:
je Versicherungssumme der bisherige Betrag, der umgerechnete Betrag ohne Umsatzsteuer und der
verwendete Satz; Häusliches Inventar unverändert mit Begründung; die neue Gesamtsumme. Sie
übernimmt die umgerechneten Beträge mit einem Klick in das Formular, kann sie dort noch
anpassen und speichert.

**Why this priority**: Das ist der Kern des Wunsches; ohne Umrechnung müsste die
Vertrauensperson neun Beträge von Hand rechnen.

**Independent Test**: Bestehendes Mandat mit „keine Angabe“ öffnen, auf „Ja“ stellen, Vorschau
gegen von Hand gerechnete Werte prüfen, übernehmen, speichern; Detailansicht und
Änderungsprotokoll prüfen.

**Acceptance Scenarios**:

1. **Given** ein aktives Mandat mit „Optierend“ = keine Angabe oder Nein und Erntewert
   10.700,00 €, Totes Inventar 119.000,00 €, Häusliches Inventar 50.000,00 €, **When** die
   Vertrauensperson „Ja“ wählt, **Then** ist 19 % vorausgewählt und die Vorschau
   zeigt 8.991,60 € und 100.000,00 € sowie 50.000,00 € (unverändert, privat) und die
   Gesamtsumme vorher und nachher.
7. **Given** die Vorschau, **When** die Vertrauensperson die Erläuterung der Sätze liest und
   7 % wählt, **Then** zeigt die Vorschau für den Erntewert 10.000,00 €; sind die Beträge schon
   übernommen, folgen sie dem gewählten Satz.
2. **Given** die Vorschau, **When** die Vertrauensperson „Umgerechnete Beträge übernehmen“
   wählt, **Then** stehen die Beträge in den Feldern der Versicherungssummen; gespeichert wird
   erst mit „Änderungen speichern“.
3. **Given** die Vorschau, **When** die Vertrauensperson die Beträge nicht übernimmt und
   speichert, **Then** werden „Optierend = Ja“ und die Summen so gespeichert, wie sie im
   Formular stehen.
4. **Given** ein Mandat, das schon „Ja“ hat, **When** es bearbeitet wird, **Then** erscheint
   keine Vorschau.
5. **Given** die Vorschau, **When** die Vertrauensperson „Optierend“ zurück auf den
   gespeicherten Wert stellt, **Then** verschwindet die Vorschau; schon übernommene Beträge
   bleiben im Formular, bis sie „Übernahme rückgängig“ wählt oder abbricht.
6. **Given** eine gespeicherte Umstellung, **When** das Änderungsprotokoll geöffnet wird,
   **Then** stehen „Optierend“ und jede geänderte Summe mit altem und neuem Wert darin
   (001 FR-027).

---

### User Story 3 - Vorschau drucken oder als PDF sichern (Priority: P2)

Die Vertrauensperson will dem Mitglied die Umrechnung zeigen oder zu den Unterlagen nehmen.
Aus der Vorschau druckt sie ein Blatt oder sichert es als PDF. Das Blatt nennt Mandatsnummer,
Versicherungsnehmer, Datum, die Tabelle der Beträge, einen Hinweis auf die Situation
(Wechsel zur Regelbesteuerung, Folgen für die Summen, Häusliches Inventar bleibt brutto,
Bindung fünf Jahre, keine Steuerberatung) und dass es eine Vorschau ist, solange nicht
gespeichert wurde.

**Why this priority**: Vom Wunsch ausdrücklich verlangt, aber nachgelagert zur Umrechnung.

**Independent Test**: Vorschau öffnen, „Drucken / als PDF sichern“ wählen, Druckbild in einem
Desktop-Browser und einem Mobiltelefon prüfen (nur das Blatt, keine Navigation, eine Seite A4).

**Acceptance Scenarios**:

1. **Given** die Vorschau, **When** „Drucken / als PDF sichern“ gewählt wird, **Then** öffnet
   sich der Druckdialog des Browsers, in dem auch „Als PDF speichern“ möglich ist; das Druckbild
   enthält nur das Blatt.
2. **Given** das Druckbild, **Then** enthält es keine IBAN, keine Kontaktdaten und keine
   Bemerkungen, nur Mandatsnummer, Name des Versicherungsnehmers und die Summen.
3. **Given** die Vorschau vor dem Speichern, **Then** trägt das Blatt sichtbar
   „Vorschau – noch nicht gespeichert“.

---

### Edge Cases

- Ein Betrag im Formular ist ungültig (z. B. „12,3,4“) oder leer: die Zeile zeigt „nicht
  umrechenbar“, die übrigen werden umgerechnet; die Übernahme betrifft nur gültige Beträge.
- Betrag 0,00 €: bleibt 0,00 €.
- Rundung: kaufmännisch auf volle Cent (ab 0,5 Cent aufrunden; ein genau halber Cent kommt bei
  den Teilern 107 und 119 nicht vor); die neue Gesamtsumme ist die Summe der gerundeten Beträge,
  berechnet vom Server wie bisher.
- Die Vertrauensperson wechselt den Satz, nachdem sie übernommen hat: die Beträge im Formular
  werden mit dem neuen Satz aus den Beträgen vor der Übernahme neu berechnet.
- Wechsel von „Ja“ auf „Nein“ oder „keine Angabe“ (Widerruf der Option, Rückkehr zur
  Pauschalierung): keine Umrechnung; ein Hinweis sagt, dass die Summen außer Häuslichem
  Inventar wieder mit Umsatzsteuer anzusetzen sind und zu prüfen sind.
- Die Vertrauensperson übernimmt zweimal: die zweite Übernahme rechnet nicht noch einmal von
  den schon umgerechneten Beträgen; Grundlage sind immer die Beträge vor der ersten Übernahme.
- Archivierte, eingeschränkte oder reduzierte Mandate sind nicht bearbeitbar; keine Vorschau.
- Der Druck auf dem Mobiltelefon: das Blatt passt in die Breite und bricht Tabellen nicht
  mitten in der Zeile um.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Das Feld „Optierend“ bleibt mit drei Möglichkeiten (keine Angabe, Ja, Nein) bei
  Anlage und Bearbeitung erhalten (001 FR-017); Speicherung, Protokoll, Löschfristen und Export
  ändern sich nicht.
- **FR-002**: Anlage- und Bearbeitungsformular MÜSSEN am Feld eine aufklappbare Erklärung
  bieten: Bedeutung (Vorsteuerabzug), Fall Landwirt (Durchschnittssatz nach § 24 UStG, Option
  nach § 24 Abs. 4 UStG mit Frist und fünfjähriger Bindung, Pflicht zur Regelbesteuerung über
  600.000 Euro Vorjahresumsatz), andere vorsteuerabzugsberechtigte Mitglieder (z. B.
  Gewerbebetrieb mit Regelbesteuerung), Folge für die Summen, Ausnahme Häusliches Inventar,
  Hinweis, dass die Angabe vom Mitglied stammt und VERA keine Steuerberatung ist, und die
  Rechtsgrundlagen.
- **FR-003**: Ist „Ja“ gewählt, MUSS das Formular bei den Versicherungssummen darauf hinweisen,
  dass alle Summen außer Häuslichem Inventar ohne Umsatzsteuer gelten. *(Ergänzt durch 018: Der
  Hinweis nennt auch die Positionen; das Positionsformular weist vor dem Betrag auf netto bzw. bei
  Häuslichem Inventar brutto hin, und die Mandatsseite kennzeichnet die Summen.)*
- **FR-004**: Wechselt „Optierend“ bei der Bearbeitung von einem gespeicherten Wert ungleich
  „Ja“ auf „Ja“, MUSS eine Vorschau erscheinen: je Summe bisheriger Betrag, Satz,
  umgerechneter Betrag; Häusliches Inventar unverändert mit Begründung; Gesamtsumme vorher und
  nachher.
- **FR-005**: Umgerechnet wird je Summe: Betrag ÷ (1 + Satz), kaufmännisch gerundet auf Cent,
  ohne Gleitkommarechnung. Die Vorschau MUSS die von Administratoren gepflegten Sätze (FR-012)
  zur Auswahl anbieten, mit Bezeichnung und Erläuterung, wann welcher gilt; der als
  vorausgewählt markierte ist gewählt. Ausgeliefert wird mit den Sätzen des geltenden Rechts
  (Stand 2026-12-10: 19 % allgemeiner Satz,
  § 12 Abs. 1 UStG, vorausgewählt; 7 % ermäßigter Satz, § 12 Abs. 2 Nr. 1 UStG mit Anlage 2,
  z. B. Getreide, Kartoffeln, Gemüse, Futterpflanzen, Stroh, Nutztiere ohne Pferde). Der gewählte
  Satz gilt für alle Summen außer Häuslichem Inventar.
- **FR-006**: Häusliches Inventar DARF NICHT umgerechnet werden.
- **FR-007**: Die Vorschau DARF nichts speichern. Die Übernahme MUSS ausdrücklich gewählt werden
  und setzt nur Formularwerte; gespeichert wird über die bestehende Änderung des Mandats mit
  allen Prüfungen des Servers (001 FR-022, FR-025) und Protokoll (001 FR-027).
- **FR-008**: Die Übernahme MUSS sich rückgängig machen lassen, solange nicht gespeichert ist.
- **FR-009**: Die Vorschau MUSS sich drucken und über den Druckdialog des Browsers als PDF
  sichern lassen. Das Druckbild enthält nur das Blatt nach User Story 3, keine Navigation,
  keine IBAN, Kontaktdaten oder Bemerkungen.
- **FR-010**: Für Vorschau, Umrechnung und Druck DÜRFEN keine Daten an Dienste außerhalb von VERA
  gehen; es entsteht kein PDF auf dem Server.
- **FR-011**: Wechselt „Optierend“ bei der Bearbeitung von „Ja“ auf einen anderen Wert, MUSS ein
  Hinweis erscheinen, dass die Summen außer Häuslichem Inventar wieder mit Umsatzsteuer
  anzusetzen sind; eine Umrechnung findet nicht statt.
- **FR-012**: Administratoren MÜSSEN unter „Verwaltung → Umsatzsteuersätze“ die Sätze pflegen
  können: 1 bis 6 Satzarten, je Satzart Bezeichnung (3 bis 100 Zeichen, eindeutig), freiwillige
  Erläuterung (bis 300 Zeichen), genau eine vorausgewählt, und 1 bis 20 Zeiträume. Ein Zeitraum
  hat einen Satz in Prozent (0,1 bis 99,9, höchstens eine Nachkommastelle), einen ersten Tag und
  einen optionalen letzten Tag (beide eingeschlossen, 01.01.1968 bis 31.12.2199, Ende nicht vor
  Beginn). Ohne Ende gilt der Zeitraum, bis ein Ende eingetragen wird. Zeiträume derselben
  Satzart DÜRFEN sich NICHT überschneiden. Die Vorschau bietet je Satzart den Satz an, dessen
  Zeitraum den heutigen Tag (Europe/Berlin) enthält; gilt die vorausgewählte Satzart heute nicht,
  ist die erste geltende vorausgewählt; gilt heute keine, ist keine Vorschau möglich und das
  Formular sagt es. Solange niemand die Sätze geändert hat, gelten die ausgelieferten nach
  FR-005 mit ihren Zeiträumen seit 2007 bzw. 1983 (einschließlich 16 % und 5 % vom 01.07. bis
  31.12.2020). Alle angemeldeten Vertrauenspersonen dürfen die heute gültigen Sätze lesen; nur
  Administratoren sehen und ändern alle Zeiträume.
- **FR-013**: Eine Änderung der Sätze MUSS eine erneute Anmeldung (höchstens 5 Minuten alt)
  verlangen, die zuvor gelesene Version mitsenden (sonst „inzwischen geändert“ und Neuladen),
  im Änderungsverlauf der Organisation mit altem und neuem Stand erscheinen und als
  Sicherheitsereignis protokolliert werden. Ungültige Angaben werden je Feld abgewiesen, nie
  still korrigiert. Bereits gespeicherte Mandate ändern sich durch eine Änderung der Sätze nicht.

### Key Entities

- **Mandat** (bestehend, 001): unverändert; `vatDeductible` = „Optierend“.
- **Umsatzsteuersätze** (neu, Dokument `vat_rates` in der Sammlung `organisation`): Satzarten
  aus Bezeichnung, Erläuterung, vorausgewählt und Zeiträumen (Satz, gültig ab, gültig bis oder
  offen); Version, letzte Änderung mit Zeitpunkt und Person. Verlauf in `organisation_history` (Feld `VAT_RATES`).
- **Umrechnungsvorschau** (nur im Browser, nicht gespeichert): gewählter Satz; je Summe bisheriger Betrag, Satz,
  umgerechneter Betrag; Gesamtsummen; Zeitpunkt; Stand „Vorschau“.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Für alle Testfälle (darunter Rundungsgrenzen, 0, Höchstbetrag 999.999.999,99)
  stimmen die umgerechneten Beträge auf den Cent mit der Rechnung nach FR-005 überein.
- **SC-002**: Eine Vertrauensperson stellt ein Mandat in unter einer Minute auf „optierend“ um,
  ohne selbst zu rechnen.
- **SC-003**: Das Druckbild passt auf eine Seite A4 und enthält keine Angaben außer den in
  FR-009 genannten.
- **SC-004**: Beim Öffnen, Umrechnen und Drucken gehen keine Anfragen an Hosts außerhalb von VERA;
  an den Server geht außer dem einmaligen Laden der Sätze beim Öffnen der Vorschau keine
  zusätzliche Anfrage (Ende-zu-Ende-Prüfung).
- **SC-005**: Ein Administrator ändert die Sätze ohne neue Version von VERA; die nächste
  geöffnete Vorschau zeigt den neuen Stand.

## Assumptions

- „Optierend“ = zum Vorsteuerabzug berechtigt; das bestehende Feld trägt die Angabe.
- Die Brandversicherung ersetzt bei vorsteuerabzugsberechtigten Mitgliedern die Umsatzsteuer
  nicht und bemisst den Versicherungswert netto (wie AFB 2010). Maßgeblich sind ihre eigenen
  Bedingungen und ihre Satzung; die Erklärung verweist darauf.
- Bisherige Summen nicht optierender Mandate sind brutto erfasst.
- Druck und PDF über den Browser reichen (Desktop und Mobiltelefon können „Als PDF
  speichern“); ein PDF-Erzeuger im Server ist nicht nötig.

## Out of Scope

- Umrechnung beim Wechsel zurück zur Pauschalierung (nur Hinweis, FR-011).
- Prüfung beim Finanzamt, ob das Mitglied wirklich optiert hat.
- Beitragsberechnung.
- Speichern des Druckblatts in VERA.
- Neuberechnung gespeicherter Mandate nach einer Änderung der Sätze.
