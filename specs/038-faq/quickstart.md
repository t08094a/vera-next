# Quickstart: Häufige Fragen prüfen

Voraussetzungen und Start wie [017 quickstart](../017-summen-aus-positionen/quickstart.md).

1. Backend: `./gradlew -p backend check` → grün. Schwerpunkte: `FaqValidationTest`, `FaqDefaultsTest`, `FaqIT`,
   `AuthorizationMatrixIT`.
2. Frontend: `cd frontend && npm run check` → grün.
3. E2E: `us58-haeufige-fragen.spec.ts` und `us51-erscheinungsbild-verwaltung.spec.ts`.
4. Manuell, Vertrauensperson: „Häufige Fragen“ zeigt vier Themen, alles zugeklappt. Mit Tab und Eingabetaste aufklappen (US1).
5. Manuell, Administrator: „Verwaltung → Häufige Fragen“, erneut anmelden, Frage mit `<b>Test</b>` in der Antwort hinzufügen,
   nach oben schieben, speichern. Die Vertrauensperson sieht sie dort mit `<b>` als Text (US2).
6. Manuell: Verlauf auf „Organisation“ nennt die neue Frage.
