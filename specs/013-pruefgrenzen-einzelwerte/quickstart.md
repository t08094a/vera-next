# Quickstart: Prüfgrenzen der Einzelwerte prüfen

## Voraussetzungen

Lokale Umgebung wie in `docs/` beschrieben (MongoDB per `docker compose up mongodb`, Backend
als Jar, Frontend gebaut), ein Administrator und eine Vertrauensperson mit Passkey.

## Automatisch

```bash
cd backend && ../gradlew test --tests '*ClearanceLimitValidationTest' --tests '*ClearanceCapTest' \
  --tests '*SumLimitsIT' --tests '*MandateClearanceLimitIT' --tests '*AuthorizationMatrixIT'
cd frontend && npx vitest run src/features/mandates/sumLimits.test.ts \
  src/features/mandates/MandateForm.test.tsx src/features/mandates/MandateDetailPage.test.tsx \
  src/features/admin/SumLimitsPage.test.tsx
npx playwright test e2e/us32-pruefgrenzen.spec.ts --trace off
```

## Von Hand (Abnahme)

1. Vertrauensperson: Mandat mit übrigen Summen 850.000 € anlegen, Aufräumung 200.000 €
   eingeben, Feld verlassen → 150.000,00 € und Hinweis „gedeckelt auf 15,0 %“ (US1/4).
2. Vorsorge 300.000 € → Hinweis über 20 %; Feuerwehr 0 € → Hinweis unter 5.000 €;
   Aufräumung 10.000 € → Hinweis unter 7,5 %. Speichern geht.
3. Vorsorge leeren, „Vorsorge vorschlagen“ bei übrigen 850.100 € → 150.900,00 € (US2).
4. Administrator: „Prüfgrenzen“ auf 12 % setzen → Verlauf auf „Organisation“ zeigt 15 → 12;
   51 und 12,55 werden abgewiesen (US3).
5. Vertrauensperson: gespeichertes Mandat über 12 % öffnen → Detailseite „über dem
   Höchstbetrag“, Formular setzt den Höchstbetrag mit Hinweis.
6. Anfrage mit Aufräumung über dem Höchstbetrag direkt senden → 422 `ABOVE_LIMIT`.
