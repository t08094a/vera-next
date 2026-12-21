# Quickstart: Einzelstücke mit Abschreibung prüfen

Voraussetzungen wie [018 quickstart](../018-netto-brutto-positionen/quickstart.md); für E2E den
lokalen Stack frisch anlegen (Port 18080, Seeds wie in CI, Konten bis `e2e.92`, Administratoren
bis `e2eadmin.19`).

1. Backend: `cd backend && ../gradlew test --tests '*DepreciationPlanTest' --tests '*SingleItem*'`,
   danach `../gradlew check` → grün.
2. Frontend: `cd frontend && npm run check` → grün.
3. E2E: `npx playwright test e2e/us38-einzelstueck-abschreibung.spec.ts`, danach die ganze Suite.
4. Manuell, Mandat mit „gültig ab“ 01.01.2021: in 2c Maschine mit 140.000 € anlegen, „gewerblich“
   am Mandat Ja → Abschnitt „Einzelstück“ erscheint, „Erste Abschreibung zum“ 01.01.2022.
   Mandatsseite: Plan wie Beispiel 1 (letzte Zeile 01.01.2028, 6.000 € gekappt, 50.000 €,
   Vorsorge 90.000 €); 2c und Vorsorge „heute“ passend zum Datum; Gesamtsumme unverändert.
5. Betrag auf 60.000 € ändern → Plan wie Beispiel 2.
6. „Gewerblich“ auf Nein → Plan entfällt, „heute“-Werte verschwinden (FR-019).
7. Position mit 70.000 € in 2a, Bedingung Ja → Hinweis „gehört nach 2c“, kein Plan.
8. Administrator: Seite „Einzelstücke“ zeigt die Voreinstellung; Satz ab einem künftigen
   1. Januar auf 5 % → Pläne mit erster Abschreibung davor bleiben gleich (FR-011); Verlauf
   zeigt alten und neuen Stand.
9. Manuell (SC-005): ein Einzelstück mit allen Angaben in unter 2 Minuten erfassen.
