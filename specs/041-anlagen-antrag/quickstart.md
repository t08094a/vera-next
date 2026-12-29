# Quickstart: Anlagen zum Antrag prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*Annex*' --tests '*OutputComposer*' --tests '*OutputSequence*' --tests '*VersionOutput*' --tests '*VersionAnnexes*' --tests '*SepaMandate*'
cd frontend && npx vitest run src/features/admin src/features/settings src/features/mandates
npx playwright test us61-anlagen-zum-antrag --trace off   # laufende Anwendung, Konten e2e.135, e2e.136 und e2eadmin.30
```

## Von Hand

1. Als Administrator „Verwaltung → Anlagen zum Antrag“: Für jede Anlage den Text des Vereins eintragen, „Probedokument ansehen“,
   veröffentlichen.
2. Als Vertrauensperson zu einer abgeschlossenen Version „Drucken …“, „Datenschutzinformation“ wählen: Name, Anschrift und
   Mandatsnummer stimmen, unten steht die Fassung.
3. „Einstellungen“: PDF-Profil mit Versicherungsschein, Inhalt und allen Anlagen anlegen, herunterladen, Reihenfolge prüfen.
4. Den Text der Datenschutzinformation ändern und veröffentlichen. Die Ausgabe zur alten Version nennt weiter die alte Fassung.
5. Dasselbe Profil für ein Mandat ohne Einzugsermächtigung ausgeben: Das SEPA-Lastschriftmandat fehlt.
6. Eine Empfangsbestätigung und ein SEPA-Lastschriftmandat ausdrucken und prüfen, ob der Platz zum Unterschreiben reicht.

Regeln und Grenzen: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
