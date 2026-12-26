# Quickstart: Beitragsregel mit Stichtag für Reduzierungen prüfen

## Automatisch

```bash
./gradlew -p backend check        # ReductionCutoffTest, ContributionBasisTest, ContributionReferenceDateIT, …
./gradlew -p backend performanceTest --tests '*ContributionPreviewPerformanceTest'   # SC-005
cd frontend && npm run check      # Auswahl, Listen, Druck, Einstellungen, Hinweis
npx playwright test e2e/us31-beitragseinzug.spec.ts
```

Die Beispiele A bis D und die rückwirkenden Fälle brauchen eine verstellbare Uhr und laufen deshalb nur
automatisch. `performanceTest` gehört nicht zu `check`; in der CI läuft er nachts.

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests, Beitragseinstellungen gepflegt, ein Konto mit den
Rollen Vertrauensperson und Lastschrift. „Gültig ab“ von Version 1 liegt vor dem Stichtag des laufenden
Jahres, heute liegt danach.

1. **Voreinstellung:** Unter „Verwaltung → Beitragseinzug“ steht ohne Eingabe „Februar, letzter Tag“.
2. **Hinweis:** Mandat mit 150.000 € und Einzugsermächtigung, Version 1 abschließen. Version 2 mit
   120.000 € öffnen und „Abschließen“ wählen: Der Hinweis nennt 150.000,00 €. „Gültig ab“ auf Januar des
   nächsten Jahres setzen: Der Hinweis verschwindet. Mit heutigem Datum abschließen.
3. **Heute:** „Beitragseinzug“ mit „Heute“: Das Mandat steht unter „Mandate mit höherer
   beitragsrelevanter Summe“ mit beiden Summen und 90,00 €.
4. **Drucken:** Beide Listen einzeln drucken: Es erscheint nur die gewählte, ohne IBAN.
5. **Datei:** Erzeugen: 90.00 steht im Betrag, 150000 und 120000 kommen nicht vor.
6. **Rückwirkend:** „Bestimmter Tag“ zeigt den 31.12. des Vorjahres und das vorige Wirtschaftsjahr. Nur
   Mandate, die damals liefen, sind enthalten. Morgen lässt sich nicht wählen.
7. **Stichtag ändern:** 31.03. ab dem nächsten 01.01. eintragen (den ersten vorher beenden): Für das
   laufende Jahr bleibt es beim Februar. 29.02. als fester Tag wird abgewiesen.
8. **Rechte:** Ohne Rolle „Lastschrift“ sind Seite und Schnittstelle gesperrt; mit ihr allein lässt sich
   der Stichtag nicht ändern.

Texte: [contracts/ui.md](contracts/ui.md), Regeln: [data-model.md](data-model.md).
