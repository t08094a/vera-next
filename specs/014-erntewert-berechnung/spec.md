# Feature Specification: Erntewert-Berechnung

**Feature Branch**: `014-erntewert-berechnung`

**Created**: 2026-12-17

**Status**: Draft

**Geändert durch 040**: Die übernommenen Preise (FR-017 bis FR-020) lösen zusätzlich einen Hinweis aus, wenn sich der Erntewert
eines Mandats seit der letzten Überprüfung deutlich verändert hat ([040 FR-003](../040-erinnerung-ueberpruefung/spec.md),
ADR 0035). Sie gelangen weiterhin nie von selbst in ein Mandat.

**Input**: User description: "Erntewert-Berechnung aus Fläche, Ertrag und Preis (in 012
ausgeklammert)"

## Clarifications

### Session 2026-12-17

- Q: Soll Summe 1 nur noch berechnete Erntewert-Positionen annehmen? → A (Jochen): Ja,
  „Allgemein“ ist unter Summe 1 nicht mehr wählbar. Der Anwender soll aber auch
  Sonderkulturen erfassen können (neue Fruchtart „Sonderkultur“).
- Q: Wie wird ein berechneter Erntewert bei „optierend“ netto umgerechnet? → A (Jochen): Preis
  je Einheit netto, Betrag auf volle 50 € aufgerundet. Dieser Hinweis muss ersichtlich sein.
- Q: Ist die Spanne 7,5 % bis 30 % für die Aufräumarbeiten fest? → A (Jochen): Nein, der
  Administrator soll sie einstellen können (FR-012).
- Q: Wie kommen Referenzwerte für Erträge und Preise in den Erntewert? → A (Jochen): Automatisch
  von Destatis (FR-013 bis FR-016). Destatis liefert amtliche Hektarerträge je Fruchtart, aber
  keine Preise in € je dt.
- Q: Gilt die 50-€-Rundung auch für neu angelegte Erntewerte eines optierenden Mandats? → A
  (Jochen): Ja.
- Q: Woher kommen Referenzpreise? → A (Jochen): Aus dem monatlichen LfL-Preistelegramm
  (Bayerische Landesanstalt für Landwirtschaft), automatisch regelmäßig ausgewertet und
  eingepflegt, mit Historie der Werte (FR-017 bis FR-020).
- Q: Wie oft? → A (Jochen): Monatlich genügt, die Werte erscheinen nur monatlich. Im
  Verwaltungsbereich soll ein Hinweis auf das letzte Update stehen (FR-021).

## Ausgangslage

- Seit 010 bilden Positionen die Versicherungssumme; seit 012 heißt Summe 1 „Erntewerte“. Ein
  Erntewert ist heute eine Position „Allgemein“ mit Betrag von Hand.
- Das Altsystem hat für Summe 1 ein eigenes Formular mit festen Zeilen (gelesen im
  Xojo-Quelltext, `Calculate1Erntewerte`, und in 50 Mandatsdateien einer Sicherung):

  | Zeile | Eingaben | Betrag |
  |---|---|---|
  | Getreide | ha, dt je ha, € je dt | ha × dt × € |
  | Stroh | ha, dt je ha, € je dt | ha × dt × € |
  | Futter | Text, ha, dt je ha, € je dt | ha × dt × € |
  | Futterzukauf | Text, dt (gesamt), € je dt | dt × € |
  | Silomais | m³, € je m³ | m³ × € |
  | Hackfrüchte (2 Zeilen) | Text, ha, dt je ha, € je dt | ha × dt × € |
  | Vorräte aus alter Ernte | Betrag | Betrag |
  | Aufräumarbeiten | Betrag | Betrag |

  Summe 1 ist die Summe aller Zeilen. Jede Zeile gibt es genau einmal (Hackfrüchte zweimal).
  Es gibt keine Vorgabewerte für Erträge oder Preise. Beträge sind ganze Euro.
- Hinweis im Altsystem: Liegen die Aufräumarbeiten über 30 % oder unter 7,5 % der Summe 1
  (einschließlich der Aufräumarbeiten), erscheint „Bitte überprüfen Sie die Aufräumarbeiten.
  Diese sollten in der Regel zwischen 7,5% bis 30% liegen.“ Gesperrt wird nichts.
- Auf dem Antrag stehen unter „1. Erntewert“ zusätzlich „darunter Vorräte aus alter Ernte“ und
  „darunter Aufräumungsarbeiten“.
- In der Sicherung haben 10 von 50 Mandaten einen Erntewert; alle Eingaben sind ganze Zahlen
  (z. B. 70 ha × 80 dt × 20 € = 112.000 €).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Erntewert aus Fläche, Ertrag und Preis berechnen (Priority: P1)

Die Vertrauensperson legt unter „1. Erntewerte“ eine Position an, wählt die Fruchtart und gibt
Fläche, Ertrag und Preis ein. VERA berechnet den Betrag und daraus Summe 1.

**Why this priority**: Die Rechnung von Hand ist fehleranfällig; im Altsystem ist sie der
übliche Weg zum Erntewert.

**Independent Test**: Eine Position „Getreide“ mit 70 ha, 80 dt je ha und 20 € je dt anlegen
und Betrag und Summe 1 prüfen.

**Acceptance Scenarios**:

1. **Given** Fruchtart Getreide, 70 ha, 80 dt je ha, 20 € je dt, **Then** ist der Betrag
   112.000,00 €, und Summe 1 enthält ihn.
2. **Given** Fruchtart Futterzukauf, 150 dt, 25 € je dt, **Then** ist der Betrag 3.750,00 €.
3. **Given** Fruchtart Silomais, 400 m³, 30 € je m³, **Then** ist der Betrag 12.000,00 €.
4. **Given** Fläche 12,5 ha, 65,5 dt je ha, 18,40 € je dt, **Then** ist der Betrag 15.065,00 €
   (auf Cent gerundet).
5. **Given** eine berechnete Position, **When** eine Eingabe geändert wird, **Then** rechnet
   VERA Betrag und Summe 1 neu; der Betrag ist nicht von Hand änderbar.
6. **Given** Fruchtart Sonderkultur „Hopfen“, 10 ha, 2.000 kg je ha, 6,50 € je kg, **Then**
   ist der Betrag 130.000,00 €.
7. **Given** eine neue Position unter „1. Erntewerte“, **Then** ist nur die Art „Erntewert“
   wählbar.
8. **Given** ein optierendes Mandat und 7 %, **When** die Position aus Szenario 4 (18,40 € je dt
   brutto) umgerechnet wird, **Then** ist der Preis 17,20 € je dt, der ungerundete Wert
   14.082,50 € und der Betrag 14.100,00 €, mit dem Hinweis „Preis ohne Umsatzsteuer, Betrag auf
   volle 50 € aufgerundet“.

---

### User Story 2 - Vorräte und Aufräumarbeiten mit Hinweis (Priority: P1)

Die Vertrauensperson erfasst „Vorräte aus alter Ernte“ und „Aufräumarbeiten“ als Betrag. VERA
weist auf auffällige Aufräumarbeiten hin und nennt beide gesondert unter Summe 1.

**Why this priority**: Die Aufräumarbeiten sind Teil fast jedes Erntewerts (8 von 10 in der
Sicherung); der Hinweis verhindert Fehleingaben.

**Independent Test**: Erntewert-Positionen mit Summe 1 = 100.000 € anlegen und die
Aufräumarbeiten auf 5.000 €, 10.000 € und 35.000 € setzen.

**Acceptance Scenarios**:

1. **Given** Aufräumarbeiten unter 7,5 % oder über 30 % der Summe 1, **Then** zeigt VERA bei
   Summe 1 den Hinweis „in der Regel zwischen 7,5 % und 30 %“ (die eingestellte Spanne) mit dem
   aktuellen Anteil;
   Speichern bleibt möglich.
2. **Given** Aufräumarbeiten zwischen 7,5 % und 30 % (einschließlich), **Then** erscheint kein
   Hinweis.
3. **Given** Vorräte und Aufräumarbeiten, **Then** zeigt die Detailseite unter „1. Erntewerte“
   „darunter Vorräte aus alter Ernte“ und „darunter Aufräumarbeiten“ mit ihren Beträgen.

---

### User Story 3 - Referenzwerte als Orientierung (Priority: P2)

VERA holt monatlich amtliche Hektarerträge (Destatis) und Erzeugerpreise (LfL-Preistelegramm)
und zeigt sie im Formular neben Ertrag und Preis; Administratoren sehen Stand, Verlauf und
abgelehnte Abrufe auf der Seite „Prüfgrenzen“ (FR-013 bis FR-021).

**Why this priority**: Hilft bei der Plausibilität, ist für die Rechnung aber nicht nötig.

**Independent Test**: Mit einer Testausgabe des Telegramms und einer Testantwort von Destatis
abrufen und Anzeige im Formular sowie Stand und Verlauf auf „Prüfgrenzen“ prüfen; eine
unplausible Ausgabe wird abgelehnt und gemeldet.

**Acceptance Scenarios**:

1. **Given** eine übernommene Ausgabe 11/2026, **When** die Vertrauensperson bei Getreide den
   Preis eingibt, **Then** zeigt das Formular die Preise der Ausgabe mit Quelle als Text und
   setzt keinen Wert ein.
2. **Given** eine Ausgabe mit fehlender Zeile oder unplausiblem Wert, **Then** bleiben die
   bisherigen Werte, und „Prüfgrenzen“ zeigt die Ablehnung mit Grund.
3. **Given** die letzte übernommene Ausgabe ist älter als zwei Monate, **Then** hebt
   „Prüfgrenzen“ das hervor.

---

### Edge Cases

- Summe 1 ist 0 € oder es gibt keine Aufräumarbeiten: kein Prozentwert. Gibt es Erntewerte,
  aber keine Aufräumarbeiten, zeigt VERA den Hinweis „unter 7,5 %“ (Altsystem: 0 € zählt als
  unter 7,5 %).
- Mehrere Positionen derselben Fruchtart (z. B. zwei Getreideschläge) sind erlaubt.
- Fläche, Ertrag, Menge oder Preis 0: Betrag 0 €.
- Ergebnis über 999.999.999,99 €: abgewiesen wie jeder zu große Betrag (010).
- Umrechnung auf optierend (008, 010 FR-030): siehe FR-010 und FR-011.
- Bestehende Positionen „Allgemein“ oder „Maschine“ unter Summe 1 (vor 014 angelegt) bleiben
  sichtbar und lassen sich ändern, einer anderen Summe zuordnen oder löschen; neue lassen sich
  dort nicht anlegen.
- Export (005): Erntewert-Positionen erscheinen mit Fruchtart und Eingaben.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Es MUSS die Positionsart „Erntewert“ geben; sie gehört immer zu Summe 1
  (Erntewerte). Summe 1 MUSS nur Erntewert-Positionen annehmen; „Allgemein“ und „Maschine“ sind
  dort nicht wählbar, und der Server weist neue Positionen anderer Art unter Summe 1 ab.
- **FR-002**: Eine Erntewert-Position MUSS eine Fruchtart haben: Getreide, Stroh, Futter,
  Futterzukauf, Silomais, Hackfrüchte, Sonderkultur, Vorräte aus alter Ernte, Aufräumarbeiten.
- **FR-003**: Je Fruchtart MÜSSEN diese Angaben Pflicht sein und so gerechnet werden:
  - Getreide, Stroh, Futter, Hackfrüchte: Fläche in ha, Ertrag in dt je ha, Preis in € je dt;
    Betrag = Fläche × Ertrag × Preis.
  - Futterzukauf: Menge in dt, Preis in € je dt; Betrag = Menge × Preis.
  - Silomais: Menge in m³, Preis in € je m³; Betrag = Menge × Preis.
  - Sonderkultur (z. B. Hopfen, Wein, Obst, Gemüse): Bezeichnung als Titel (Pflicht, keine
    Vorgabe), Fläche in ha, Ertrag je ha in einer wählbaren Einheit (dt, kg, t, l, Stück),
    Preis in € je dieser Einheit; Betrag = Fläche × Ertrag × Preis.
  - Vorräte aus alter Ernte, Aufräumarbeiten: nur Betrag.
- **FR-004**: Fläche, Ertrag und Menge MÜSSEN größer oder gleich 0 sein, höchstens zwei
  Nachkommastellen; Preise höchstens zwei Nachkommastellen. Der berechnete Betrag MUSS auf Cent
  kaufmännisch gerundet werden, ohne Gleitkommarundungsfehler.
- **FR-005**: Der Betrag einer berechneten Erntewert-Position MUSS vom Server berechnet werden;
  ein mitgesendeter Betrag wird nicht übernommen.
- **FR-006**: Der Titel MUSS sich ohne Eingabe aus der Fruchtart ergeben und darf geändert
  werden (z. B. „Winterweizen“ statt „Getreide“); Anzahl ist bei Erntewerten immer 1.
- **FR-007**: VERA MUSS einen Hinweis zeigen, wenn die Aufräumarbeiten unter der Untergrenze oder
  über der Obergrenze der eingestellten Spanne (FR-012, Vorgabe 7,5 % bis 30 %) der Summe 1 liegen (Summe 1 einschließlich der Aufräumarbeiten); Speichern bleibt
  möglich.
- **FR-008**: Detailseite und Positionsliste MÜSSEN unter „1. Erntewerte“ „darunter Vorräte aus
  alter Ernte“ und „darunter Aufräumarbeiten“ zeigen, sobald es solche Positionen gibt.
- **FR-009**: Die Eingaben (Fruchtart, Fläche, Ertrag, Menge, Preis) MÜSSEN wie andere
  Positionsangaben verschlüsselt gespeichert, im Änderungsprotokoll nachvollziehbar und im
  Export enthalten sein; sie sind aufbewahrungspflichtig wie Betrag und Titel (010).
- **FR-010**: Bei optierenden Mandaten (008) MUSS der Preis je Einheit ohne Umsatzsteuer
  erfasst bzw. umgerechnet werden (Preis ÷ (1 + Satz), kaufmännisch auf Cent); Fläche, Ertrag
  und Menge bleiben. Der Betrag MUSS dann Fläche × Ertrag × Preis bzw. Menge × Preis sein,
  aufgerundet auf volle 50 €; das gilt bei der Umstellung und für jede neu angelegte oder
  geänderte Erntewert-Position eines optierenden Mandats. Erntewerte nur mit Betrag (Vorräte, Aufräumarbeiten) werden wie
  andere Positionen umgerechnet (010 FR-030: netto, auf volle 50 € aufgerundet).
- **FR-011**: Die Rundung auf volle 50 € MUSS ersichtlich sein: Bei jeder berechneten
  Erntewert-Position eines optierenden Mandats zeigen Formular, Positionsliste und Vorschau der
  Umrechnung den Hinweis „Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet“ und den
  ungerundeten Wert.
- **FR-012**: Administratoren MÜSSEN die Spanne für die Aufräumarbeiten auf der Seite
  „Prüfgrenzen“ (013) festlegen können: Unter- und Obergrenze in Prozent, je 0 bis 100 mit
  höchstens einer Nachkommastelle, Untergrenze kleiner als Obergrenze, Vorgabe 7,5 % und 30 %.
  Änderungen MÜSSEN wie der Höchstanteil aus 013 mit Administrator, Zeitpunkt, altem und neuem
  Wert nachvollziehbar sein; Vertrauenspersonen sehen die Spanne nur.
- **FR-013**: VERA MUSS die amtlichen Hektarerträge (dt je ha, Deutschland, letztes vorliegendes
  Erntejahr) der Fruchtarten Getreide, Stroh (soweit erhoben), Futter, Silomais und Hackfrüchte
  selbst aus GENESIS-Online von Destatis laden, ohne Zutun eines Administrators.
- **FR-014**: Das Formular MUSS bei Fläche und Ertrag einer Erntewert-Position den
  Referenzertrag als Orientierung zeigen („Durchschnitt Deutschland 2026: 72,4 dt/ha, Quelle:
  Statistisches Bundesamt (Destatis)“). Er wird nie selbst eingesetzt und nie gespeichert.
- **FR-015**: Geladene Werte MÜSSEN vor der Übernahme plausibel sein (Zahl, Einheit dt/ha, Bereich
  je Fruchtart, Erntejahr nicht in der Zukunft). Ist nichts ladbar oder unplausibel, gelten die
  zuletzt übernommenen Werte weiter, mit ihrem Erntejahr; ohne Werte zeigt VERA keine.
- **FR-016**: Die Seite „Prüfgrenzen“ MUSS Administratoren Stand, Erntejahr und letzten Ladeversuch
  der Referenzwerte zeigen; ein abgelehnter Ladeversuch MUSS dort mit Grund erscheinen.
- **FR-017**: VERA MUSS einmal im Monat die neueste Ausgabe des LfL-Preistelegramms selbst
  finden, laden und die Erzeugerpreise in € je dt der
  Fruchtarten auslesen, die es dort gibt, ohne Zutun eines Administrators.
- **FR-018**: Ausgelesene Preise MÜSSEN vor der Übernahme plausibel sein (Zahl, Einheit €/dt bzw.
  €/t umgerechnet, Bereich je Fruchtart, Ausgabe nicht älter als die letzte übernommene, nicht in
  der Zukunft). Ist die Ausgabe nicht lesbar, fehlt eine erwartete Zeile oder ist ein Wert
  unplausibel, MUSS VERA die ganze Ausgabe ablehnen, die bisherigen Werte behalten und
  Administratoren auf der Seite „Prüfgrenzen“ darauf hinweisen (wie 007 FR-017).
- **FR-019**: Jede übernommene Ausgabe MUSS mit Datum, Quelle und Werten je Fruchtart in einer
  Historie bleiben; Administratoren sehen die Historie auf der Seite „Prüfgrenzen“.
- **FR-020**: Das Formular MUSS beim Preis einer Erntewert-Position den Referenzpreis als
  Orientierung zeigen („LfL-Preistelegramm 11/2026: 21,40 €/dt, Quelle: LfL Bayern“), bei
  optierenden Mandaten mit dem Hinweis, ob der Wert mit oder ohne Umsatzsteuer gilt. Er wird nie
  selbst eingesetzt und nie gespeichert.
- **FR-021**: Der Verwaltungsbereich MUSS einen Hinweis auf das letzte Update der Referenzwerte
  zeigen: Datum der Übernahme und Ausgabe (z. B. „Referenzpreise: LfL-Preistelegramm 11/2026,
  übernommen am 03.12.2026“), ebenso für die Referenzerträge. Liegt das letzte Update der
  Referenzpreise mehr als zwei Monate zurück, MUSS der Hinweis das hervorheben.

### Key Entities

- **Erntewert-Angaben** einer Position: Fruchtart, Fläche (ha), Ertrag (dt je ha, bei
  Sonderkulturen je gewählter Einheit), Menge (dt oder m³), Preis (€ je Einheit). Welche
  Angaben es gibt, hängt von der Fruchtart ab.

## Success Criteria *(mandatory)*

- **SC-001**: Für die Beispiele aus US1 und alle Erntewerte der Sicherung (10 Mandate) ergibt
  VERA dieselben Beträge wie das Altsystem.
- **SC-002**: Eine Vertrauensperson erfasst einen Erntewert mit drei Fruchtarten in unter zwei
  Minuten, ohne selbst zu rechnen.
- **SC-003**: Der Hinweis zu den Aufräumarbeiten erscheint genau außerhalb der eingestellten
  Spanne (Vorgabe 7,5 % bis 30 %)
  (Tests an beiden Grenzen und je einen Cent daneben).

## Assumptions

- Erntewerte sind Positionen (010) und keine festen Formularzeilen; mehrere Schläge einer
  Fruchtart sind dadurch möglich. „Hackfrüchte 2“ entfällt.
- Text wie bei Futter und Hackfrüchte im Altsystem steht im Titel oder in der Beschreibung.
- Keine Vorgabewerte für Erträge und Preise (wie im Altsystem); Referenzerträge sind nur
  Orientierung (FR-014).
- Der Abruf bei GENESIS-Online braucht ein kostenloses Konto bzw. einen Token von Destatis; er wird
  wie andere Geheimnisse als Umgebungsvariable gesetzt. Der Betrieb muss den Zugriff auf den Host
  von GENESIS-Online erlauben (wie www.bundesbank.de für 007).
- Referenzerträge: Abruf einmal im Monat genügt ebenfalls; Erträge ändern sich jährlich.
- Monatlicher Lauf am 3. eines Monats (das Preistelegramm erscheint zum Monatsende); ist noch
  keine neue Ausgabe da, versucht VERA es bis zum 10. täglich erneut, danach erst im Folgemonat
  (Annahme).
- Preise gibt Destatis nur als Index; Referenzpreise kommen aus dem LfL-Preistelegramm (FR-017).
  Das Preistelegramm gilt für Bayern; Adresse und Dateiname wechseln von Ausgabe zu Ausgabe,
  deshalb sucht VERA die neueste Ausgabe auf der Übersichtsseite der LfL. Welche Zeile zu welcher
  Fruchtart gehört, legt der Plan nach Auswertung einer aktuellen Ausgabe fest.
- Der Betrieb muss den Zugriff auf www.lfl.bayern.de erlauben. Annahme: Übernahme und Anzeige
  der Zahlen mit Quellenangabe ist zulässig; das prüft der Plan anhand der Nutzungsbedingungen
  der LfL.
- Datenbasis der Preise (laut Jochen): BBV-Marktberichtstelle, AMI, LfL-IBA sowie LfL-IQE. Das
  Preistelegramm bündelt diese Quellen; ein eigenes AMI-Abo ist nicht nötig. Weil fremde Daten
  (u. a. AMI) enthalten sind, klärt der Plan die Nutzung in VERA bei der LfL
  (marktinformation@lfl.bayern.de) und zeigt die Quelle samt Datenbasis an.
- Einzige Preisquelle ist das LfL-Preistelegramm (Jochen 2026-12-17); BayMIS, AMI und KI-gestütztes
  Auslesen sind ausgeschlossen. Das Telegramm wird ohne KI ausgelesen und geprüft.
- Einheiten der Sonderkultur: dt, kg, t, l, Stück (Annahme; erweiterbar).
- Die Gesamtsumme wird nicht auf volle 1.000 € gerundet (das macht nur der
  Vorsorge-Vorschlag aus 013).

## Out of Scope

- Vorgabewerte; Referenzerträge und -preise sind nur Anzeige (FR-013 bis FR-020).
- Räume und Ställe als Untergruppen (eigenes Feature).
- Gesonderte Ausweisung von Mähdreschern und Schleppern über 50.000 € (2a).
