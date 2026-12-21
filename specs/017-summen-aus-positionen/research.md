# Research: Summen nur aus Positionen

Grundlage: Spec 017 (geklärt 2026-12-18), Umsetzung bis 016 (Stand `main`, 2026-12-19):
`PositionSums`, `MandateContent.withPositions/withBuildings`, `MandateService.create/update`
(`requireSumsOfPositions`), `ContentProtection.decrypt`, `TotalSums`, `ClearanceCap`,
Frontend `MandateForm.tsx`, `positionsApi.ts` (`computedSums`), `vatConversion.ts`.

## R1 Berechnung der Summen 1 bis 4

- **Decision**: `PositionSums.apply` setzt künftig alle sechs Positionssummen (`harvestValue`,
  `deadStock`, `deadStockCommercial`, `deadStockSingleItems`, `livestock`,
  `householdContents`): Summe von Betrag × Anzahl ihrer Positionen, ohne Positionen `0.00`. Die
  Einzelwerte (`InsuredSums.SINGLE_VALUES`: 5 bis 7) übernimmt es unverändert. Eine neue
  Konstante `InsuredSums.POSITION_SUMS` nennt die sechs Felder (Gegenstück zu
  `SINGLE_VALUES`). `PositionSums.computed` entfällt, weil jetzt alle Positionssummen berechnet
  werden.
- **Rationale**: Jede Änderung an Positionen läuft schon heute über `withPositions` bzw.
  `withBuildings` (einzeln, Gruppe, Raum, Gebäude, Verschieben, Umrechnung 008/010 FR-030,
  Erntewert 014). Damit erfüllt eine Änderung an einer Stelle FR-001 und FR-003 für alle Wege,
  auch beim Löschen der letzten Position (US1 Szenarien 1 bis 3, SC-004).
- **Alternatives considered**: Die Summen 1 bis 4 gar nicht mehr speichern, sondern nur bei der
  Ausgabe berechnen. Das hätte Speicherformat, Änderungsprotokoll, Export und Aufbewahrung
  berührt, ohne dass es etwas bringt; die gespeicherte Summe ist ohnehin immer das Ergebnis der
  Berechnung (Prinzip VIII).

## R2 Gespeicherte Mandate: Berechnen beim Lesen

- **Decision**: `ContentProtection.decrypt` gibt `StoredContent.withSumsFromPositions()` zurück:
  den Inhalt mit neu berechneten Summen (`content.withPositions(content.positions())`) und die
  Gesamtsummen nach 001 FR-019 (`totals.afterChange(...)`): Weicht die berechnete Gesamtsumme ab, wird sie „neu“, die
  gespeicherte wird „alt“. Gespeichert wird das erst mit der nächsten Änderung des Mandats.
  `decryptRaw` (Schlüsselpflege) bleibt unverändert, damit dort nur umverschlüsselt wird. Die
  Reduzierung der Aufbewahrung (004) liest über `decryptStored` den gespeicherten Stand ohne
  Neuberechnung, weil sie den Inhalt ohne fachliche Änderung zurückschreibt (Befund der
  Code-Review 2026-12-21).
- **Rationale**: `decrypt` ist der einzige Weg, auf dem gespeicherte Inhalte gelesen werden
  (Anzeige, Änderung, Beitrag 009, Export 005, Aufbewahrung 004). So zeigt jedes Mandat ab der
  Einführung die Summen aus seinen Positionen (FR-006), und Beitrag und Export arbeiten mit
  denselben Werten (FR-007). Alter und neuer Inhalt einer Änderung sind gleich berechnet, das
  Änderungsprotokoll bekommt keine Scheineinträge.
- **Alternatives considered**:
  - Im kanonischen Konstruktor von `MandateContent` berechnen (wie die Normalisierung aus 016).
    Abgelehnt: Mit diesem Konstruktor entsteht auch der geprüfte Eingabeinhalt
    (`MandateInputValidator`). Ein eingegebener abweichender Wert würde still auf die Summe der
    Positionen gesetzt, statt abgelehnt zu werden. Das verstößt gegen FR-002 und Prinzip II.
  - Einmalige Migration beim Start, die alle Mandate entschlüsselt, berechnet und speichert.
    Abgelehnt: Nach der Annahme der Spec gibt es keine Produktivmandate mit Summen 1 bis 4 ohne
    Positionen (Jochen 2026-12-18). Eine Migration hätte Änderungsprotokoll, Versionen und
    archivierte Mandate (004) berührt (Prinzip VIII).
  - Prüflauf beim Start, der abweichende Mandate nur zählt und protokolliert. Abgelehnt: Er
    müsste bei jedem Start alle Inhalte entschlüsseln. Die Annahme bestätigt der Betrieb
    stattdessen vor dem Einspielen (Release-Hinweis, R10).

## R3 API: Summen 1 bis 4 bleiben Pflichtfelder und müssen stimmen

- **Decision**: `MandateInput.insuredSums` behält alle neun Pflichtfelder. Für die sechs
  Positionssummen akzeptiert der Server nur den Wert, der sich aus den Positionen ergibt; ohne
  Positionen `0.00`. Jeder andere Wert führt zu 422 mit Feldfehler
  `insuredSums.<feld>` / `COMPUTED_FROM_POSITIONS`, beim Bearbeiten wie bisher und jetzt auch
  beim Anlegen. OpenAPI 1.19.0 → 1.20.0, nur Beschreibungen und Fehlerfälle (contracts/api.md).
- **Rationale**: `MandateInput` ist zugleich `Mandate.content` in den Antworten. Bleibt das
  Schema gleich, ändert sich die Struktur für keinen Client; das Formular schickt die
  angezeigten Werte unverändert zurück. Das Ablehnen statt Überschreiben folgt FR-002 und
  Prinzip II. Haben sich die Positionen zwischen Laden und Speichern geändert, greift vorher die
  Versionsprüfung (`STALE_VERSION`).
- **Alternatives considered**: Die sechs Felder in der Eingabe optional machen oder verbieten.
  Abgelehnt: Dafür bräuchte es ein eigenes Eingabeschema neben `Mandate.content`, und optional
  hieße, eine fehlende Angabe still zu ergänzen.

## R4 Prüfreihenfolge beim Anlegen und Bearbeiten

- **Decision**: `requireSumsOfPositions(entered, positions)` vergleicht alle sechs
  Positionssummen mit `PositionSums.totals` (fehlende Summe = `0.00`). `create` ruft es mit einer
  leeren Positionsliste auf, vor `ClearanceCap.require`; `update` bleibt bei der Reihenfolge
  Umrechnung → Summenprüfung → Höchstbetrag.
- **Rationale**: Der Höchstbetrag der Aufräumungskosten (013) hängt an den übrigen Summen und
  ist nur sinnvoll, wenn diese stimmen. Ein neues Mandat ohne Positionen hat damit als
  Höchstbetrag den Anteil aus 5 und 6 (Clarification 2026-12-18, US2 Szenario 3).

## R5 Hinweise, Vorschlag und Höchstbetrag aus 013

- **Decision**: Am Server keine Änderung: `ClearanceCap` rechnet mit den berechneten Summen. Im
  Formular rechnen Hinweise, Vorsorge-Vorschlag und Kürzung der Aufräumungskosten weiter mit
  `values.sums`. Dort stehen für 1 bis 4 jetzt immer die Werte des Mandats bzw. `0.00`.
- **Rationale**: FR-007 verlangt kein neues Verhalten, nur andere Ausgangswerte. Die Kürzung beim
  Öffnen des Formulars (013) gilt unverändert, auch wenn der Höchstbetrag nach dem Löschen von
  Positionen gefallen ist (Edge Case der Spec).

## R6 Gesamtsummen und Beitrag

- **Decision**: `TotalSums.forCreation` und `afterChange` bleiben. Beitrag (009) und Export (005)
  lesen die Gesamtsumme aus dem entschlüsselten Inhalt, also nach R2.
- **Rationale**: 001 FR-018/FR-019 gelten unverändert (Key Entities der Spec). Der Beitrag ändert
  sich nur über die Gesamtsumme (Out of Scope).

## R7 Formular und Mandatsseite

- **Decision**:
  - `mandateFormValues.ts`: `POSITION_SUM_FIELDS` (1 bis 4) und `SINGLE_VALUE_FIELDS` (5 bis 7)
    als Teilmengen von `SUM_FIELDS`.
  - `MandateForm.tsx`: Die Positionssummen erscheinen als Anzeige ohne Eingabefeld (Beschriftung
    und Betrag im deutschen Format, beim Anlegen „0,00 €“) mit dem Hinweis „aus Positionen
    berechnet“. Nur die Einzelwerte sind Eingabefelder. Das Formular schickt für die
    Positionssummen den Wert des Mandats bzw. `0.00` mit. Der Hinweis zum Ändern über die
    Positionen steht immer da. Der Optierend-Hinweis nennt nur noch die Einzelwerte.
  - `positionsApi.ts`: `computedSums` und die Eigenschaft `computedSums` am Formular entfallen.
    Ob eine Summe berechnet ist, hängt nur noch am Feld.
  - `MandateDetailPage.tsx`: Der Zusatz „(aus Positionen)“ steht immer bei 1 bis 4.
  - `vatConversion.ts`: Die Logik bleibt. Positionssummen mit Positionen kommen schon heute aus
    den umgerechneten Positionen, solche ohne Positionen sind `0.00` und bleiben es. Mit dem
    gewählten Satz umgerechnet werden damit nur noch die Einzelwerte 5 bis 7 (wie in 008).
    Anzupassen sind nur Doku-Kommentar und Tests.
  - Fehlertext für `COMPUTED_FROM_POSITIONS`: „Diese Summe ergibt sich aus den Positionen. Bitte
    die Seite neu laden.“
- **Rationale**: FR-005 und US2. Eine Anzeige ohne Eingabefeld ist für Tastatur und
  Bildschirmleser eindeutiger als ein schreibgeschütztes Eingabefeld.
- **Alternatives considered**: Schreibgeschützte Eingabefelder wie bisher bei Summen mit
  Positionen. Abgelehnt: Die Spec verlangt „Anzeige ohne Eingabefeld“, und ein Feld, in das man
  nie tippen kann, verwirrt.

## R8 Testdaten in Backend- und E2E-Tests

- **Decision**: Viele Tests legen Mandate mit Summen 1 bis 4 ungleich 0 an (`MandateTestData`,
  `RetentionTestMandates`, `frontend/e2e/support/session.ts` und `mandates.ts`). Die Helfer legen
  künftig das Mandat mit `0.00` an und danach je gewünschter Summe eine Position mit diesem
  Betrag und Anzahl 1 (Erntewert über die Eingaben aus 014). So behalten Beitrags-, Export-,
  Prüfgrenzen- und Aufbewahrungstests ihre Gesamtsummen. Tests, die gerade das freie Erfassen
  prüfen (`CreateMandateIT`, `UpdateMandateIT`, `PositionSumsTest`, us2, us4), werden auf das
  neue Verhalten umgeschrieben.
- **Rationale**: Die Tests prüfen weiter ihr Thema, nur mit Daten, die nach 017 möglich sind.
- **Umsetzung (2026-12-19)**: Einfacher als geplant. `MandateTestData.valid()` trägt die bisherige
  Gesamtsumme 3400.00 über die Einzelwerte 5 bis 7; Tests, die Summen 1 bis 4 ≠ 0 brauchen,
  legen ihre Positionen schon selbst an. Ein gemeinsamer Positions-Helfer entfällt (Prinzip VIII).
  Die E2E-Helfer verfahren ebenso.
- **Alternatives considered**: Gespeicherte Inhalte direkt in MongoDB schreiben. Abgelehnt:
  Wegen R2 würden die Summen beim Lesen ohnehin auf 0 fallen, und die Tests würden die
  Verschlüsselung umgehen.

## R9 Neuer E2E-Test

- **Decision**: `frontend/e2e/us36-summen-aus-positionen.spec.ts` mit Konto `e2e.90`; die Seeds
  in `.github/workflows/ci.yml` gehen bis `e2e.90`. Ablauf: neues Mandat (Summen 1 bis 4 als
  Anzeige mit 0,00 €), Positionen unter 2a und 4, Löschen einzeln, über einen Raum und über ein
  Gebäude, Verschieben von 2a nach 2b. Danach je 0,00 € und eine passende Gesamtsumme.
- **Rationale**: Prinzip VII: jedes Szenario aus US1 und US2 mit mindestens einem
  automatisierten Test. Das Ablehnen über die API (US1 Szenario 4) prüft `UpdateMandateIT` bzw.
  `CreateMandateIT`, weil die Oberfläche keinen solchen Wert mehr schicken kann.

## R10 Einführung und Dokumentation

- **Decision**: ADR 0018 „Versicherungssummen nur aus Positionen“ (ersetzt die Regel „ohne
  Positionen frei erfassbar“ aus ADR 0015). Hinweise „geändert durch 017“ an 010 FR-005, 010 US1
  Szenario 2 und 001 FR-016. `docs/release-notes.md` mit dem Schritt „vor dem Einspielen
  bestätigen, dass kein Produktivmandat Summen 1 bis 4 ohne Positionen hat“. Dazu die sichtbaren
  Änderungen, OpenAPI 1.20.0 und Modul-README `mandate` (Regel der Summen).
- **Rationale**: Prinzip V. Der Bestätigungsschritt sichert die Annahme ab, auf der R2 beruht.
