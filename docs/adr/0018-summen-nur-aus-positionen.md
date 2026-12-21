# ADR 0018: Versicherungssummen nur aus Positionen

**Status**: Angenommen (2026-12-19, mit der Umsetzung von Feature 017-summen-aus-positionen;
Grundlage research R1–R10). Ersetzt in ADR 0015 die Regel „Ohne Positionen bleibt die Summe eine
Eingabe wie bisher“.

## Kontext

Seit 010 berechnet der Server eine Summe aus ihren Positionen, sobald sie mindestens eine hat;
ohne Positionen blieb sie frei erfassbar und behielt nach dem Löschen der letzten Position ihren
letzten Wert. So konnte ein Mandat etwas versichern, das es in seinen Positionen nicht mehr gab.
Jochen (2026-12-18): Die Summen 1 bis 4 sind nie von Hand änderbar und berechnen sich immer aus
allen Positionen ihrer Summe, ohne Positionen 0,00 €. Einzige Ausnahme sind die Einzelwerte 5 bis
7. Im Altsystem gab es keine Summe 1 bis 4 ohne Positionen.

## Entscheidung

- **Eine Berechnungsstelle**: `PositionSums.apply` setzt alle sechs Positionssummen
  (`InsuredSums.POSITION_SUMS`) auf Σ Betrag × Anzahl, ohne Positionen auf `0.00`; die Einzelwerte
  bleiben. Jede Änderung an Positionen, Gruppen, Räumen und Gebäuden läuft über
  `MandateContent.withPositions`/`withBuildings` und damit über diese Stelle.
- **Berechnen beim Lesen, nicht im Konstruktor**: `ContentProtection.decrypt` gibt
  `StoredContent.withSumsFromPositions()` zurück; die Gesamtsummen folgen 001 FR-019 (berechnete
  wird „neu“, gespeicherte „alt“). Gespeichert wird erst mit der nächsten Änderung durch die
  Vertrauensperson; die Reduzierung der Aufbewahrung (004) liest über `decryptStored` den
  gespeicherten Stand und schreibt keine berechneten Summen. Im Konstruktor
  von `MandateContent` würde auch die geprüfte Eingabe still korrigiert statt abgelehnt.
- **API unverändert im Schema, strenger in der Prüfung**: Die sechs Felder bleiben Pflicht in
  `MandateInput.insuredSums`; jeder Wert, der von der Summe der Positionen abweicht (ohne
  Positionen von `0.00`), wird mit `COMPUTED_FROM_POSITIONS` abgewiesen, beim Anlegen und beim
  Bearbeiten, vor dem Höchstbetrag der Aufräumungskosten. OpenAPI 1.20.0.
- **Formular**: Die Summen 1 bis 4 sind eine Anzeige (`output` mit Label), beim Anlegen 0,00 €;
  nur die Einzelwerte sind Eingabefelder.

## Folgen

- Gespeicherte Summen 1 bis 4 ohne Positionen erscheinen ab der Einführung mit 0,00 €; Beitrag
  (009) und Export (005) nutzen dieselben berechneten Werte. Das beruht auf der Annahme, dass es
  keine Produktivmandate mit solchen Summen gibt (Restrisiko, plan.md T-S4); der Betrieb bestätigt
  sie vor dem Einspielen (`docs/release-notes.md`).
- Reduzierte Mandate (004) behalten ihre Summen, weil Betrag und Anzahl der Positionen
  aufbewahrungspflichtig sind.
- Tests legen Summen 1 bis 4 nur noch über Positionen an; Gesamtsummen der Testdaten tragen die
  Einzelwerte.

## Verworfene Alternativen

Summen 1 bis 4 gar nicht mehr speichern (berührt Speicherformat, Protokoll, Export und
Aufbewahrung ohne Nutzen); einmalige Migration beim Start (Versionen, Protokoll und archivierte
Mandate würden geändert, für Daten, die es im Betrieb nicht gibt); Prüflauf beim Start, der
abweichende Mandate zählt (entschlüsselt bei jedem Start alle Inhalte); die sechs Felder in der
Eingabe optional machen (eigenes Eingabeschema neben `Mandate.content`, fehlende Angabe würde
still ergänzt).
