# Quickstart: Berichtigung der Aushändigung prüfen

Voraussetzungen und Start wie [017 quickstart](../017-summen-aus-positionen/quickstart.md).

1. Backend: `./gradlew -p backend check` → grün. Schwerpunkte: `HandoverCorrectionIT`, `MandateHandoverIT`, `ObjectionIT`,
   `ForeignMandateAccessIT`, `AuthorizationMatrixIT`, `MarkerValueLeakIT`, `RetentionFieldsTest`, `ExportFormatContractTest`.
2. Frontend: `cd frontend && npm run check` → grün.
3. Manuell, Berichtigung: Version 1 mit gestern abschließen, „Aushändigung berichtigen“ → heute und eine Begründung
   eintragen → die Nachfrage nennt beide Daten und beide Fristen → danach steht das neue Datum auf der Seite (US1).
4. Manuell, Fehler: ohne Datum, ohne Begründung, mit dem bisherigen Datum, mit morgen und mit einem Datum vor 21 Tagen →
   Meldung am Feld, nichts ändert sich (US1 Szenario 3).
5. Manuell, archiviert: Mandat ausschließen → „Aushändigung berichtigen“ bleibt möglich, „Bearbeiten“ nicht; die Nachfrage
   sagt, dass weiterhin kein Widerspruch möglich ist (US2 Szenario 2).
6. Manuell, ohne Datum: Mandat aus dem Altsystem übernehmen und Version 1 abschließen → keine Schaltfläche (US2
   Szenario 3).
7. Manuell, Dialog „Version abschließen“ und Häufige Fragen → kein „nicht mehr änderbar“ (FR-012).
