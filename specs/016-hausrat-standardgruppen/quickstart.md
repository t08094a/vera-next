# Quickstart: Standardgruppen, Räume und Gebäude prüfen

Voraussetzungen und Start wie [014 quickstart](../014-erntewert-berechnung/quickstart.md)
(MongoDB per `docker compose up mongodb`, Backend-JAR, Frontend gebaut). Für E2E den lokalen
Stack frisch anlegen (Port 18080, Seeds wie in CI, Konten bis `e2e.89`).

1. Backend: `cd backend && ../gradlew test --tests '*MandateContentNormalization*' --tests
   '*Building*' --tests '*PositionGroup*' --tests '*MandateExportIT' --tests
   '*AuthorizationMatrixIT' --tests '*MandateModuleTest' --tests '*ModuleStructureTest'` → grün.
2. Frontend: `cd frontend && npx vitest run src/features/mandates` → grün.
3. E2E: `npx playwright test e2e/us35-gebaeude-standardgruppen.spec.ts` und
   `e2e/us34-raeume-staelle.spec.ts` (angepasst: „Sonstiges häusliches Inventar“ statt
   „ohne Raum“) → grün.
4. Manuell, bestehendes Mandat (vor 016 angelegt, mit Positionen unter 4 ohne Raum und einem
   Raum aus 015): öffnen → Räume, dann „Sonstiges häusliches Inventar“ mit den Positionen ohne
   Raum und „Nicht Hauseigent. o. häusliches Inventar“ mit 0,00 €; kein Gebäude sichtbar;
   Summe 4 wie vorher (SC-002, SC-003). Änderungsprotokoll nach einer beliebigen Änderung: keine
   Einträge zu Gebäuden oder Standardgruppen.
5. Manuell, Gebäude: „Gebäude hinzufügen“ → „Altenteilerhaus“ → zwei Abschnitte „Wohnhaus“ und
   „Altenteilerhaus“ mit je zwei Standardgruppen; im Altenteilerhaus „Küche“ anlegen (gleicher
   Name wie im Wohnhaus wird angenommen); einen Raum ins Altenteilerhaus verschieben →
   Zwischensummen beider Gebäude ändern sich, Summe 4 nicht (SC-004, SC-005). „Altenteilerhaus“
   per Drag & Drop (Maus und auf dem Mobiltelefon per Finger) vor „Wohnhaus“ ziehen → neue
   Reihenfolge bleibt nach Neuladen; „Nach oben“/„Nach unten“ per Tastatur ebenso; ein drittes
   Gebäude erscheint am Ende. Räume innerhalb eines Gebäudes umordnen und die „Küche“ zwischen
   zwei Räume des Altenteilerhauses ziehen → Küche samt Positionen dort an dieser Stelle; ein
   neuer Raum steht als letzter Raum; Standardgruppen bleiben in jedem Gebäude nach den Räumen
   und haben keinen Ziehgriff.
6. Manuell, Löschen: Altenteilerhaus mit Positionen löschen → Hinweis auf Räume, Positionen und
   Fotos; nach Bestätigung keine Gebäudeebene mehr; das verbleibende Gebäude hat keine
   Schaltfläche „Löschen“ (SC-006).
7. Druck (Browser-Druckvorschau): leere Räume, Standardgruppen und Gebäude fehlen; ein Mandat
   ohne Positionen unter 4 zeigt dort nur „4. Häusliches Inventar: 0,00 €“.
8. Export eines Mandats mit zwei Gebäuden → `gebaeude`, `gruppen[].gebaeude`,
   `positionen[].gebaeude` und die Arten `SONSTIGES_HAUSRAT`, `NICHT_HAUSEIGENTUM`
   ([contracts/api.md](contracts/api.md)).
9. Abgleich mit dem Altsystem auf „buero“: ein Mandat der Sicherung, dessen Raumbezeichnungen
   ein Gebäude nennen, mit Gebäuden nacherfassen; Zwischensummen je Raum und Summe 4 gleich
   (SC-004).
