# Quickstart: Erntewert-Berechnung prüfen

## Voraussetzungen

Lokale Umgebung wie in `docs/` (MongoDB per `docker compose up mongodb`, Backend als Jar,
Frontend gebaut), ein Administrator und eine Vertrauensperson mit Passkey. Für den echten
Abruf: `VERA_GENESIS_TOKEN`, `VERA_REFERENCE_YIELDS_DOWNLOAD=true`,
`VERA_REFERENCE_PRICES_DOWNLOAD=true` (Preise erst nach Einwilligung der LfL, research R8) und
Zugriff auf `genesis.destatis.de` und `www.lfl.bayern.de`.

## Automatisch

```bash
cd backend && ../gradlew test --tests '*HarvestCalculationTest' --tests '*HarvestValidationTest' \
  --tests '*MandateHarvestIT' --tests '*PositionVatConversionTest' --tests '*SumLimitsIT' \
  --tests '*PriceTelegramTest' --tests '*LfLOverviewPageTest' --tests '*GenesisYieldsTest' \
  --tests '*ReferenceUpdateIT' --tests '*AuthorizationMatrixIT' --tests '*ModuleTests'
cd frontend && npx vitest run src/features/mandates/harvest.test.ts \
  src/features/mandates/PositionsSection.test.tsx src/features/mandates/sumLimits.test.ts \
  src/features/admin/SumLimitsPage.test.tsx
npx playwright test e2e/us33-erntewert.spec.ts --trace off
```

## Von Hand (Abnahme)

1. Unter „1. Erntewerte“ Position anlegen: nur „Erntewert“ wählbar (US1-7).
2. Getreide 70 ha × 80 dt × 20 € → 112.000,00 €; Futterzukauf 150 dt × 25 € → 3.750,00 €;
   Silomais 400 m³ × 30 € → 12.000,00 €; 12,5 × 65,5 × 18,40 → 15.065,00 €; Sonderkultur
   „Hopfen“ 10 ha × 2.000 kg × 6,50 € → 130.000,00 € (US1-1 bis 6).
3. Mandat auf optierend mit 7 % umstellen: Position aus Schritt 2 (18,40 €) → 17,20 €,
   ungerundet 14.082,50 €, Betrag 14.100,00 € mit Hinweis (US1-8).
4. Aufräumarbeiten 5 % / 10 % / 35 % der Summe 1 → Hinweis, kein Hinweis, Hinweis; „darunter“
   auf der Detailseite (US2).
5. Administrator: Spanne auf 10–25 % setzen, Verlauf prüfen; 30–20 wird abgewiesen (FR-012).
6. Referenzwerte: mit Fixtures (`ReferenceUpdateIT`) bzw. nach echtem Abruf Anzeige im Formular
   und Stand auf „Prüfgrenzen“ (FR-013 bis FR-021).
7. SC-002: Erntewert mit drei Fruchtarten stoppen (unter zwei Minuten, ohne eigene Rechnung).
8. SC-001: die zehn Erntewerte der Sicherung auf „buero“ nachrechnen und vergleichen.
