# Quickstart: Summen nur aus Positionen prüfen

Voraussetzungen und Start wie [016 quickstart](../016-hausrat-standardgruppen/quickstart.md):
MongoDB per `docker compose up mongodb`, Backend-JAR, Frontend gebaut. Für E2E den lokalen Stack
frisch anlegen (Port 18080, Seeds wie in CI, Konten bis `e2e.90`).

1. Backend: `cd backend && ../gradlew test --tests '*PositionSums*' --tests '*CreateMandateIT'
   --tests '*UpdateMandateIT' --tests '*MandatePositionsIT' --tests '*MandatePositionGroupsIT'
   --tests '*MandateBuildingsIT' --tests '*StoredContentTest' --tests '*MandateClearanceLimitIT'
   --tests '*ContributionIT' --tests '*MandateExportIT' --tests '*MandateModuleTest'`, danach
   die ganze Suite (`../gradlew check`) → grün.
2. Frontend: `cd frontend && npx vitest run src/features/mandates` → grün.
3. E2E: `npx playwright test e2e/us36-summen-aus-positionen.spec.ts`, danach die ganze Suite.
   Die Helfer in `e2e/support` legen Summen jetzt über Positionen an (research R8) → grün.
4. Manuell, neues Mandat: „Neues Mandat“ → 1 bis 4 als Anzeige mit „0,00 €“, kein Eingabefeld;
   Vorsorge, Feuerwehrkosten und Aufräumungskosten eintragbar. Aufräumungskosten über dem
   Anteil aus 5 und 6 → Kürzung mit Hinweis nach 013 (US2 Szenarien 1 und 3).
5. Manuell, Löschen: Positionen unter 2a und 4 (in einem Raum und in einem zweiten Gebäude)
   anlegen → Summen und Gesamtsumme steigen. Position unter 2a nach 2b verschieben → 2a 0,00 €,
   2b mit ihrem Betrag. Raum löschen, dann das Gebäude → 4 zeigt 0,00 €, „Gesamtsumme alt“ ist
   der vorherige Wert (US1 Szenarien 1 bis 3, SC-004).
6. Manuell, Bearbeiten: Mandat mit Positionen bearbeiten → 1 bis 4 als Anzeige mit den Werten
   der Mandatsseite; nur 5 bis 7 änderbar (US2 Szenario 2).
7. API, abweichender Wert (US1 Szenario 4, SC-002): `PUT /api/mandates/{id}` mit
   `insuredSums.deadStock` ≠ Summe der Positionen → 422 mit `insuredSums.deadStock` /
   `COMPUTED_FROM_POSITIONS`, nichts gespeichert. Ebenso `POST /api/mandates` mit
   `householdContents: "1.00"`. Abgedeckt durch `UpdateMandateIT`/`CreateMandateIT`.
8. Bestandsdaten (FR-006): Ein in der Entwicklungsdatenbank vor 017 angelegtes Mandat mit von
   Hand eingetragener Summe ohne Positionen öffnen → die Summe zeigt 0,00 €, „Gesamtsumme neu“
   ist berechnet, „alt“ ist der gespeicherte Wert; Beitragslauf und Export nutzen dieselbe
   Gesamtsumme. Abgedeckt durch `StoredContentTest`.
9. Optierend (008): Mandat mit Positionen auf optierend umstellen und Umrechnung übernehmen →
   1 bis 4 aus den umgerechneten Positionen, 5 bis 7 mit dem Satz umgerechnet.
