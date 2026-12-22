# Quickstart: Versicherungsdokument prüfen

1. Backend: `cd backend && ../gradlew test --tests '*VersionDocument*' --tests '*LetterheadIT'`,
   danach `../gradlew check`. Frontend: `cd frontend && npm run check`.
2. Lokaler Stack (Konten bis `e2e.94`), dann `npx playwright test e2e/us40-versicherungsschein-dokument.spec.ts`.
3. Manuell: Administrator pflegt unter „Organisation“ den Briefkopf; Vertrauensperson legt ein
   Mandat mit Erntewert, Totem Inventar in Gruppen, Schlepper 60.000 € und Mähdrescher an,
   schließt Version 1 ab und lädt das Dokument: A4 hoch, Seite 1 mit allen Blöcken, „davon
   Mähdrescher“ und „davon Schlepper über 50.000 €“, ab Seite 2 Inhalt ohne leere Gruppen.
4. Anschrift ändern, Briefkopf ändern, Version 2 abschließen: Dokument der Version 1 unverändert
   (byte-gleich), Version 2 mit neuen Angaben.
5. 2.000 Zeichen Bemerkung: Seite 1 bleibt eine Seite. 200 Positionen: Umbruch ohne einzelne
   Überschrift am Seitenende, „Seite n von m“.
6. Drucken in Originalgröße auf A4: nichts abgeschnitten.
7. Zeiten (SC-001): Abschluss mit 200 Positionen unter 5 Sekunden, Abruf unter 1 Sekunde (auch in `VersionDocumentIT` geprüft).
