# Quickstart: Netto oder brutto bei optierenden Mandaten prüfen

Voraussetzungen und Start wie [017 quickstart](../017-summen-aus-positionen/quickstart.md);
für E2E den lokalen Stack frisch anlegen (Port 18080, Seeds wie in CI, Konten bis `e2e.91`).

1. Frontend: `cd frontend && npx vitest run src/features/mandates`, danach `npm run check` → grün.
2. E2E: `npx playwright test e2e/us37-netto-brutto.spec.ts`, danach die ganze Suite → grün.
3. Manuell, optierendes Mandat: „Position hinzufügen“ → nach „Versicherungssumme“ steht der
   Netto-Hinweis; Summe auf „4. Häusliches Inventar“ wechseln → Brutto-Hinweis; Bildschirmleser
   liest den Hinweis beim Betragsfeld vor (contracts/ui.md).
4. Manuell, Mandatsseite desselben Mandats: Summen 1 bis 3 und 5 bis 7 mit „netto“, 4 mit
   „brutto“, ebenso die Überschriften im Abschnitt Positionen; Druckvorschau enthält die Zusätze.
5. Manuell, „Mandat bearbeiten“: Hinweis über den Versicherungssummen; „Optierend“ auf „Nein“
   stellen → Hinweis verschwindet sofort; nach dem Speichern keine Zusätze mehr auf der
   Mandatsseite.
6. Nicht optierendes Mandat: weder Hinweise noch Zusätze (FR-006).
7. Gekürztes archiviertes Mandat (E2E `us20`, Konto `e2e.78`, Mandat „Aufbewahrung Ende vor fünf
   Jahren“): Abschnitt „Steuer“ mit „Optierend: Ja“, Summe 4 mit „brutto“; der Hinweis auf
   gelöschte Angaben nennt „optierend“ nicht (FR-008).
8. Backend: `cd backend && ../gradlew test --tests '*RetentionFieldsTest' --tests '*ReduceIT'`,
   danach `../gradlew check` → grün.
