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

`e2e/ausdrucke.spec.ts` erzeugt acht PDFs: Umstellungsvorschau (008), beide Listen des Beitragseinzugs (009, 027),
frühere Version und Mandat, dieses auch mit offener Rückfrage, offenem Formular und Sitzungswarnung. Uhr des Browsers,
Mandatsnummer, Bank, Zeitpunkte und die Vorschau des Beitragseinzugs sind fest vorgegeben. Zwei Läufe desselben Stands
sind deshalb in Text, Seitenzahl und Bild gleich, auch an verschiedenen Tagen.

1. **Stand vorher:** `main` bei `54e09bc`, erzeugt am 2026-12-26. Ändert `main` später selbst einen Ausdruck, den Stand
   vorher von dem Commit neu erzeugen, auf dem der Teil aufsetzt.
2. **Nach jedem Teil** auf frischem Stack und allein ausführen, weil die Datei ein eigenes Testkonto einrichtet:

   ```bash
   cd frontend
   E2E_PRINTS=<Ordner nachher> npx playwright test e2e/ausdrucke.spec.ts   # ohne E2E_PRINTS übersprungen
   for pdf in <Ordner vorher>/*.pdf; do
     neu="<Ordner nachher>/$(basename "$pdf")"
     diff <(pdftotext -layout "$pdf" -) <(pdftotext -layout "$neu" -) && echo "Text gleich: $(basename "$pdf")"
     diff <(pdfinfo "$pdf" | grep Pages) <(pdfinfo "$neu" | grep Pages)
   done
   ```

   Die Ordner liegen außerhalb des Repositorys.
3. Beide Fassungen nebeneinander ansehen. Erlaubt sind nur die Abweichungen aus FR-004 und die Farben
   gesperrter Bedienelemente in `mandat-formular.pdf`.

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
