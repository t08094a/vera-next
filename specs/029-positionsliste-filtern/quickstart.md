# Quickstart: Positionsliste im Mandat filtern prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*search*'     # SearchCasesTest und die Tests aus 026
cd frontend && npm run check                     # Vergleich, Filterfeld, Mandatsseite, Versionsansicht
npx playwright test e2e/us47-positionsliste-filtern.spec.ts
```

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests. Ein Mandat mit offener Version, zwei Räumen „Küche“ und
„Keller“ mit je einem „Herd“, einem Kfz „Vario 724“ (Fendt, „NEA-AB 123“, Bemerkung intern „Rechnung fehlt“)
und einem Pflug.

1. **Filtern:** „fendt“ zeigt nur das Kfz unter seiner Summe, „1 von 4 Positionen“; alle Summen wie vorher.
2. **Regeln:** „neaab123“ zeigt das Kfz, „küche herd“ einen Herd, „küche“ allein keine Position.
3. **Zurücksetzen:** Alle Positionen erscheinen, der Fokus steht im leeren Feld.
4. **Weiterarbeiten:** Bei „herd“ den Betrag eines Herds ändern: Der Filter bleibt. Eine Position „Egge“ anlegen:
   Der Hinweis nennt sie als ausgeblendet. „Nach oben“ an einem Raum ist gesperrt.
5. **Sprung:** Bei „herd“ im Suchfeld nach „pflug“ suchen und den Treffer öffnen: Der Filter ist leer, der Pflug
   hervorgehoben.
6. **Drucken:** Bei „herd“ die Druckvorschau öffnen: alle Positionen, kein Filterfeld.
7. **Frühere Version:** Version 1 abschließen, ihre Ansicht öffnen: „rechnung“ zeigt das Kfz mit „gefunden in:
   Bemerkung intern“.
8. **Keine Spuren:** Beim Tippen zeigt die Netzwerkansicht des Browsers keine Anfrage; Adresse und Speicher sind
   frei vom Begriff. Nach dem Neuladen ist das Feld leer.

Erwartete Texte: [contracts/ui.md](contracts/ui.md).

## Ergebnis der Gesamtprüfung (2026-12-25/26)

| Prüfung | Ergebnis |
|---|---|
| `npm run check` (Teilprüfungen einzeln ausgeführt) | bestanden; 1.156 Tests, Abdeckung 90,9 % |
| `./gradlew -p backend check` (vor Phase 8, seitdem keine Änderung am Backend) | bestanden; 2.024 Tests |
| Gemeinsame Prüffälle | 63 Fälle, `SearchCasesTest` und `positionMatch.test.ts` bestanden |
| E2E `us47` auf frischem Stack | 3 Tests bestanden |
| E2E aller Dateien rund um die Mandatsseite, darunter `us34`, `us35`, `us45` | 47 Tests bestanden; `us34`, `us35` und `us45` nach Phase 8 erneut |
| SC-002: 200 Positionen, von der Eingabe bis zur gekürzten Liste | sechs Läufe: 329 bis 344 ms (Grenze 1 s) |
