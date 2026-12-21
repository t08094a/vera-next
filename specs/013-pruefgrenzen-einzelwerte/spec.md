# Feature Specification: Prüfgrenzen der Einzelwerte

**Feature Branch**: `013-pruefgrenzen-einzelwerte`

**Created**: 2026-12-17

**Status**: Draft

**Input**: User description: "Prüfgrenzen der Einzelwerte (aus dem Altsystem, in 012 ausgeklammert):
Vorsorgeversicherung über 20 %, Feuerwehrkosten unter 5.000 €, Aufräumungs- und Rettungskosten
über 15 %"

## Ausgangslage

- Seit 012 sind 5. Vorsorgeversicherung, 6. Feuerwehrkosten und 7. Aufräumungs- und
  Rettungskosten Einzelwerte: ein von Hand erfasster Betrag, keine Positionen. VERA prüft heute
  nur, dass der Betrag gültig ist (001 FR-022).
- Das Altsystem prüft die drei Beträge (gelesen im Xojo-Quelltext, Fenster
  `winVorsorgeversicherung`, Methoden `Calculate`, `PrepareVorsorge`, `CheckDataAndThenPrint`):
  - Grundlage der Prozentwerte ist die Gesamtversicherungssumme einschließlich der Vorsorge,
    auf volle 1.000 € aufgerundet.
  - **Vorsorge über 20 %**: Hinweis „Bitte prüfen Sie die Vorsorge. Diese übersteigt aktuell
    20%. Ist diese Eingabe korrekt?“; Drucken bleibt möglich.
  - **Feuerwehrkosten unter 5.000 €** (auch 0 €): Hinweis „Bitte überprüfen Sie die
    Feuerwehrkosten. Diese sollten in der Regel mind. 5.000 Euro entsprechen.“
  - **Aufräumungskosten unter 7,5 %**: Hinweis „… sollten in der Regel zwischen 7,5% bis 15%
    liegen.“ **Über 15 %**: derselbe Hinweis mit „Der aktuelle Wert ist zu hoch. Bitte
    korrigieren.“, und der Druck des Antrags ist gesperrt.
  - Die Vorsorge wird vorgeschlagen: 15 % der Gesamtsumme einschließlich der Vorsorge
    (Summe 1–4, 6, 7 ÷ 85 × 15); die Gesamtsumme wird dabei auf volle 1.000 € aufgerundet und
    die Rundung der Vorsorge zugeschlagen. Der Vorschlag kann von Hand geändert werden.
- VERA next druckt keinen Antrag; gespeichert wird das Mandat.

## Clarifications

### Session 2026-12-17

- Q: Was sperrt VERA bei Aufräumungs- und Rettungskosten über 15 %? → A (Jochen): Die
  Aufräumungskosten sind gedeckelt. Wird ein höherer Wert eingegeben, erscheint ein Hinweis, und
  der Maximalwert wird gesetzt. Den Maximalwert (Prozentwert) legt der Administrator in den
  Einstellungen fest. (US1, US3, FR-005, FR-010 bis FR-012)
- Q: Gehört der Vorsorge-Vorschlag (15 %, Gesamtsumme auf volle 1.000 € aufgerundet) zu 013?
  → A (Jochen): Ja. (US2, FR-009)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Hinweise bei auffälligen Einzelwerten (Priority: P1)

Die Vertrauensperson erfasst oder ändert die Summen eines Mandats. Liegt ein Einzelwert
außerhalb der üblichen Grenzen, zeigt VERA am Feld einen Hinweis mit der Grenze und dem
aktuellen Prozentwert, bevor gespeichert wird.

**Why this priority**: Die Grenzen verhindern Fehleingaben, die im Schadenfall zu Unter- oder
Überversicherung führen; das Altsystem prüft sie seit Jahren.

**Independent Test**: Ein Mandat mit bekannten Summen bearbeiten, die drei Einzelwerte über und
unter die Grenzen setzen und die Hinweise prüfen.

**Acceptance Scenarios**:

1. **Given** Summen 1–4, 6 und 7 von zusammen 800.000 € und Vorsorge 250.000 €
   (Anteil 23,8 %), **Then** zeigt VERA bei der Vorsorge den Hinweis „über 20 %“ mit dem
   Anteil; Speichern ist möglich.
2. **Given** Feuerwehrkosten 0 € oder 4.999 €, **Then** zeigt VERA den Hinweis
   „in der Regel mindestens 5.000 €“; Speichern ist möglich.
3. **Given** Aufräumungs- und Rettungskosten unter 7,5 % der Gesamtsumme, **Then** zeigt VERA
   den Hinweis „in der Regel zwischen 7,5 % und 15 %“; Speichern ist möglich.
4. **Given** Höchstanteil 15 % und übrige Summen von zusammen 850.000 €, **When** die
   Vertrauensperson 200.000 € als Aufräumungs- und Rettungskosten eingibt, **Then** setzt VERA
   das Feld auf den Höchstbetrag 150.000,00 € (15 % von 1.000.000 €) und zeigt den Hinweis
   „gedeckelt auf 15 %“; gespeichert wird der gesetzte Wert.
5. **Given** alle Einzelwerte innerhalb der Grenzen, **Then** erscheint kein Hinweis.

---

### User Story 2 - Vorschlag für die Vorsorge (Priority: P2)

Die Vertrauensperson lässt sich die Vorsorge vorschlagen: 15 % der Gesamtsumme, wobei die
Gesamtsumme auf volle 1.000 € aufgerundet wird. Sie kann den Vorschlag übernehmen und danach
von Hand ändern.

**Why this priority**: Im Altsystem ist der Vorschlag der übliche Weg zur Vorsorge; ohne ihn
rechnen Vertrauenspersonen von Hand.

**Independent Test**: Summen 1–4, 6 und 7 eingeben, Vorschlag übernehmen, Vorsorge und
Gesamtsumme prüfen.

**Acceptance Scenarios**:

1. **Given** Summen 1–4, 6 und 7 von zusammen 850.000 €, **When** der Vorschlag übernommen
   wird, **Then** ist die Vorsorge 150.000 € und die Gesamtsumme 1.000.000 €.
2. **Given** Summen 1–4, 6 und 7 von zusammen 850.100 €, **When** der Vorschlag übernommen
   wird, **Then** ist die Gesamtsumme 1.001.000 € (aufgerundet) und die Vorsorge
   150.900 €.
3. **Given** ein übernommener Vorschlag, **When** die Vorsorge von Hand geändert wird, **Then**
   gilt der eingegebene Betrag.

---

### User Story 3 - Höchstanteil der Aufräumungskosten einstellen (Priority: P2)

Ein Administrator legt in den Einstellungen fest, wie viel Prozent der Gesamtsumme die
Aufräumungs- und Rettungskosten höchstens betragen dürfen.

**Why this priority**: Der Deckel aus US1 braucht den Wert; Vorgaben des Versicherers können
sich ändern, ohne dass VERA neu ausgeliefert wird.

**Independent Test**: Als Administrator den Höchstanteil auf 12 % setzen, als
Vertrauensperson einen höheren Wert eingeben und den gesetzten Höchstbetrag prüfen.

**Acceptance Scenarios**:

1. **Given** eine neue Instanz, **Then** ist der Höchstanteil 15 %.
2. **Given** die Einstellungen, **When** ein Administrator 12 % speichert, **Then** gilt ab
   sofort 12 %, und die Änderung steht mit Administrator, Zeitpunkt, altem und neuem Wert im
   Verlauf.
3. **Given** eine Eingabe außerhalb von 1 % bis 50 % oder mit mehr als einer Nachkommastelle,
   **Then** weist VERA sie ab.
4. **Given** eine Vertrauensperson, **Then** kann sie den Höchstanteil nicht ändern.

---

### Edge Cases

- Gesamtsumme 0 €: Prozentwerte sind nicht bestimmbar; VERA zeigt nur den Hinweis zu den
  Feuerwehrkosten (0 € < 5.000 €).
- Grenzen: genau 20 % und genau 15 % lösen nichts aus (Altsystem: streng größer), genau 7,5 %
  auch nicht (streng kleiner); genau 5.000 € löst nichts aus.
- Summen mit Positionen (010) zählen mit ihrem berechneten Wert.
- Bestehende Mandate außerhalb der Grenzen: Hinweise erscheinen beim Öffnen von „Bearbeiten“
  und auf der Detailseite. Liegen die Aufräumungskosten über dem Höchstbetrag (z. B. nach
  Senken des Höchstanteils), setzt das Formular beim Öffnen den Höchstbetrag und zeigt den
  Hinweis; gespeichert wird erst mit „Speichern“.
- Ändern sich andere Summen, ändert sich der Höchstbetrag mit; liegt der eingetragene Wert
  danach darüber, setzt das Formular erneut den Höchstbetrag und zeigt den Hinweis.
- Archivierte und reduzierte Mandate (004): Hinweise nur lesend auf der Detailseite.
- Umrechnung auf optierend (008): Die Hinweise gelten für die umgerechneten Beträge.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Grundlage der Prozentwerte MUSS die Gesamte Versicherungssumme neu (001 FR-018)
  sein, also alle neun Summen einschließlich der Vorsorge; anders als im Altsystem ohne
  Aufrunden.
- **FR-002**: VERA MUSS einen Hinweis zeigen, wenn die Vorsorge mehr als 20 % der Grundlage
  beträgt; Speichern bleibt möglich. (Ergänzt durch 019 FR-009: Hinweise und Vorschlag rechnen nur mit den erfassten Werten; Beträge, die durch die Abschreibung von Einzelstücken in die Vorsorge fließen, lösen keinen Hinweis aus.)
- **FR-003**: VERA MUSS einen Hinweis zeigen, wenn die Feuerwehrkosten unter 5.000 € liegen,
  auch bei 0 €; Speichern bleibt möglich.
- **FR-004**: VERA MUSS einen Hinweis zeigen, wenn die Aufräumungs- und Rettungskosten weniger
  als 7,5 % der Grundlage betragen; Speichern bleibt möglich.
- **FR-005**: Die Aufräumungs- und Rettungskosten MÜSSEN gedeckelt sein: höchstens der
  Höchstanteil (FR-010) der Grundlage. Weil die Grundlage die Aufräumungskosten selbst enthält,
  ist der Höchstbetrag = übrige Summen × p ÷ (100 − p), abgerundet auf volle Cent. Liegt die
  Eingabe darüber, MUSS das Formular den Höchstbetrag setzen und einen Hinweis zeigen.
- **FR-006**: Jeder Hinweis MUSS die Grenze und den aktuellen Prozentwert (eine Nachkommastelle)
  bzw. den Betrag nennen und am betroffenen Feld stehen, im Formular sofort bei der Eingabe.
- **FR-007**: Die Detailseite MUSS dieselben Hinweise bei den Einzelwerten zeigen.
- **FR-008**: Prozentwerte MÜSSEN ohne Gleitkommarundungsfehler berechnet werden; die Grenzen
  gelten streng (über 20 %, über dem Höchstanteil, unter 7,5 %, unter 5.000 €).
- **FR-009** (US2): VERA MUSS im Formular einen Vorschlag für die Vorsorge anbieten:
  Gesamtsumme = (Summe 1–4, 6, 7) ÷ 0,85, aufgerundet auf volle 1.000 €; Vorsorge =
  Gesamtsumme − (Summe 1–4, 6, 7). Übernehmen setzt nur das Feld; gespeichert wird erst mit
  „Speichern“.
- **FR-010** (US3): Administratoren MÜSSEN in den Einstellungen den Höchstanteil der
  Aufräumungs- und Rettungskosten festlegen können: 1 % bis 50 %, höchstens eine
  Nachkommastelle, Vorgabe 15 %. Vertrauenspersonen sehen ihn nur.
- **FR-011**: Jede Änderung des Höchstanteils MUSS mit Administrator, Zeitpunkt, altem und neuem
  Wert nachvollziehbar sein (wie die Steuersätze, 008).
- **FR-012**: Der Server MUSS ein Mandat abweisen, dessen Aufräumungs- und Rettungskosten über
  dem Höchstbetrag liegen (Feldfehler an der Summe); er korrigiert nicht stillschweigend
  (001 FR-022). Das Formular verhindert diesen Fall durch FR-005.

### Key Entities

- **Höchstanteil der Aufräumungskosten**: Prozentwert mit einer Nachkommastelle, eine Einstellung
  je Instanz, mit Verlauf der Änderungen. Alle anderen Grenzen und der Vorschlag sind feste
  Regeln.

## Success Criteria *(mandatory)*

- **SC-001**: Für jede der vier Grenzen zeigt VERA den Hinweis genau dann, wenn der Wert sie
  überschreitet (Tests an der Grenze und je einen Cent darüber und darunter).
- **SC-002**: Der Vorschlag ergibt für die Beispiele aus US2 genau die dort genannten Beträge.
- **SC-003**: Eine Vertrauensperson erkennt beim Bearbeiten ohne Rechnen, welcher Einzelwert
  außerhalb der Grenzen liegt.

## Assumptions

- Grundlage ist die ungerundete Gesamtsumme; das Aufrunden auf volle 1.000 € gibt es nur im
  Vorschlag (FR-009).
- Die Hinweise sind keine Fehler; nur der Deckel der Aufräumungskosten wird auf dem Server
  geprüft (FR-012).
- Einstellbar ist nur der Höchstanteil der Aufräumungskosten; 20 %, 7,5 % und 5.000 € sind fest.
  Der Hinweis „unter 7,5 %“ bleibt, auch wenn der Höchstanteil darunter gesetzt wird.
- Eine Änderung des Höchstanteils braucht keine Freigabe durch einen zweiten Administrator.
- Die Prüfung der Aufräumarbeiten im Erntewert (7,5 % bis 30 %) gehört zur
  Erntewert-Berechnung (eigenes Feature).

## Out of Scope

- Erntewert-Berechnung und ihre Hinweisgrenzen.
- Räume und Ställe als Untergruppen.
- Druck eines Antrags.
