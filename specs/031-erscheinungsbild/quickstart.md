# Quickstart: Erscheinungsbild prüfen

## Automatisch

```bash
cd frontend
npm run check                                      # enthält check:styles: Druck, Farben, Kontraste
npx playwright test e2e/us49-erscheinungsbild-grundlage.spec.ts    # Schritt 1
npx playwright test e2e/us50-erscheinungsbild-mandat.spec.ts       # Schritt 2
npx playwright test e2e/us51-erscheinungsbild-verwaltung.spec.ts   # Schritt 3
npx playwright test                                # alle vorhandenen Abnahmetests (SC-004)
```

Erwartet: 0 Barrieren (A und AA), 0 Verstöße gegen die CSP, 0 Anfragen an fremde Server, kein waagrechtes Scrollen
bei 320, 768 und 1280 Bildpunkten. Die Bildschirmfotos für die Freigabe stehen im Playwright-Bericht.

## Ausdrucke vergleichen (SC-005)

1. **Vor der ersten Änderung** auf `main` mit festen, erfundenen Testdaten je ein PDF erzeugen: Umstellungsvorschau
   (008), Beitragseinzug (009), Mandat (auch mit offener Rückfrage und offenem Formular), frühere Version.
2. Nach jedem Teil dieselben PDFs erzeugen. Text, Reihenfolge und Seitenzahl müssen gleich sein.
3. Mandat zusätzlich mit offener Rückfrage und mit offenem Formular drucken und vergleichen.
   Die PDFs erzeugt `E2E_PRINTS=<Ordner> npx playwright test e2e/ausdrucke.spec.ts`, ohne `E2E_PRINTS` läuft die Datei
   nicht. Text und Seitenzahl vergleichen `pdftotext -layout` mit `diff` und `pdfinfo`. Die Ordner liegen außerhalb des
   Repositorys. Enthält ein Ausdruck das Tagesdatum, den Stand von `main` am selben Tag neu erzeugen.
4. Beide Fassungen nebeneinander ansehen. Erlaubt sind nur die Abweichungen aus FR-004.

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests.

1. **Anmelden:** Falsches Passwort: Die Meldung ist auch in Graustufen als Fehler erkennbar.
2. **Mandatsliste am Smartphone:** Seitlich wischen, dabei auf einem Namen beginnen: Der Name bleibt stehen, kein
   Mandat öffnet sich. Antippen des Namens öffnet es.
3. **Rückfrage:** „Als Fehlanlage löschen“: Tab bleibt im Fenster, Eingabetaste bricht ab, danach steht der Fokus
   wieder auf der Schaltfläche.
4. **Formular neben dem Mandat:** „Position hinzufügen“ am breiten Bildschirm: Das Mandat scrollt mit Maus und
   Pfeiltasten, nichts darin lässt sich auslösen. Fenster schmal ziehen: Das Formular füllt alles, Eingaben bleiben.
   Am breiten Bildschirm „Abmelden“ wählen: Die Rückfrage steht über dem Formular, „Abbrechen“ führt mit allen Eingaben
   zurück. Danach wirklich abmelden: Die Anmeldung erscheint, Mandatsdaten sind auch über „Zurück“ nicht zu sehen.
5. **Sitzungswarnung:** Bei offenem Dialog warten, bis sie erscheint: „Sitzung verlängern“ ist bedienbar, der Dialog
   danach unverändert.
6. **Offene Aktion:** Verwaltung mit Zeiger, Tastatur und Smartphone: „!“ immer, Text bei Zeiger und Fokus.
7. **Vergrößern:** Schrift des Browsers auf 200 %; Kontrastmodus; „Bewegung reduzieren“; dunkles Betriebssystem.
8. **Screenreader (Stichprobe):** Anmeldung, Mandatsliste, Position hinzufügen, eine Rückfrage.

Erwartetes Aussehen: [contracts/ui.md](contracts/ui.md).
