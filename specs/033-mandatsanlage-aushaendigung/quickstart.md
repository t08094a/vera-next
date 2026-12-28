# Quickstart: Mandatsanlage mit Entwurf und Aushändigung prüfen

Voraussetzungen und Start wie [017 quickstart](../017-summen-aus-positionen/quickstart.md).

1. Backend: `./gradlew -p backend check` → grün. Schwerpunkte: `CreateMandateIT`, `UpdateMandateIT`,
   `MandateHandoverIT`, `LegacyImportIT`, `ObjectionIT`, `HandoverRulesIT`, `AuthorizationMatrixIT`, `MarkerValueLeakIT`.
2. Frontend: `cd frontend && npm run check` → grün.
3. Manuell, Anlage: „Neues Mandat“ zeigt keine Summen und kein Datum. Nach dem Speichern nennt die Überschrift
   Nummer und Namen; alle Summen stehen auf 0,00 € (US1, US3).
4. Manuell, Entwurf: „Bearbeiten“ → 5 bis 7 eintragen und speichern (US1 Szenario 3).
5. Manuell, Abschluss: Version 1 ohne Datum, mit morgen und mit einem Datum vor 21 Tagen abschließen → Fehler am
   Feld. Mit einem Datum vor 20 Tagen → abgeschlossen, das Datum steht auf der Mandatsseite, ein Widerspruch
   lässt sich erfassen (US2).
6. Manuell, Version 2 öffnen, ändern, abschließen → kein Feld für die Aushändigung (US2 Szenario 6).
7. Manuell, Mandat aus dem Altsystem übernehmen und Version 1 abschließen → kein Feld für die Aushändigung,
   der Abschluss gelingt (US2 Szenario 8).
8. Manuell, Verwaltung → „Aushändigung der Unterlagen“: ab heute 5 Tage speichern → der Dialog nennt 5 Tage, ein
   Datum vor 6 Tagen wird abgewiesen (US4).
