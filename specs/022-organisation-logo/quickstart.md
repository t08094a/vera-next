# Quickstart: Logo prüfen

1. Backend: `cd backend && ../gradlew test --tests '*Logo*' --tests '*LetterheadIT' --tests '*InsuranceDocumentTest'`,
   danach `../gradlew check`. Frontend: `cd frontend && npm run check`.
2. Lokaler Stack mit Administratoren bis `e2eadmin.20`, dann
   `npx playwright test e2e/us41-organisation-logo.spec.ts`.
3. Manuell als Administrator unter „Organisation“ → „Logos“:
   - PNG für den Versicherungsschein auswählen: Vorschau, Probedokument zeigt es links neben dem
     Vereinsnamen auf jeder Seite (höchstens 25 × 40 mm), nichts gespeichert; speichern.
   - Version abschließen: Dokument mit Logo; ältere Dokumente byte-gleich.
   - SVG für das Programm speichern: Kopfzeile und Anmeldeseite zeigen es.
4. Ablehnungen (FR-002, FR-003, FR-006): Datei über 1 MB, PDF mit Endung `.png`, SVG mit
   `<script>`, mit `onload`, mit `<image href="https://…">`, mit `<text>`, mit `<!DOCTYPE`,
   PNG mit 6.000 Bildpunkten Breite: jeweils Meldung, altes Logo bleibt.
5. `/api/organisation/logo` direkt öffnen: Bild, kein Skript (CSP `sandbox`).
6. Höchstgröße auf 0,5 MB: Datei mit 0,8 MB abgelehnt.
