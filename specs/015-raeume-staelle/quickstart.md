# Quickstart: Räume und Ställe prüfen

Voraussetzungen und Start wie [014 quickstart](../014-erntewert-berechnung/quickstart.md)
(MongoDB per `docker compose up mongodb`, Backend-JAR, Frontend gebaut).

1. Backend: `cd backend && ../gradlew test --tests '*PositionGroup*' --tests
   '*MandatePositionGroupsIT'` → grün.
2. Frontend: `cd frontend && npx vitest run src/features/mandates` → grün.
3. E2E: `npx playwright test e2e/us34-raeume-staelle.spec.ts` → grün.
4. Manuell: Mandat anlegen, unter 4 die Räume „Wohnzimmer“ und „Kinderzimmer Anna“ anlegen, je
   zwei Positionen zuordnen → Zwischensummen stimmen, Summe 4 unverändert; „Kinderzimmer Anna“
   löschen und bestätigen → Positionen stehen „ohne Raum“; unter 2a einen Stall „Rinderstall
   Nord“ anlegen → erscheint mit Art.
5. Export eines Mandats mit Gruppen → `gruppen` und `positionen[].gruppe` vorhanden
   ([contracts/api.md](contracts/api.md), Export-Format).
