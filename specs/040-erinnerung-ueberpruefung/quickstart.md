# Quickstart: Prüfung der Erinnerung

Voraussetzungen und Start wie in [001](../001-mandatsverwaltung/quickstart.md). Regeln:
[data-model.md](data-model.md), Antworten: [contracts/api.md](contracts/api.md), Texte: [contracts/ui.md](contracts/ui.md).

## Automatisch

```bash
./gradlew -p backend test --tests '*SumReview*' --tests '*HarvestDeviation*' --tests '*DueCheck*' --tests '*GrainPriceHistory*'
cd frontend && npx vitest run SumReview MandateListPage MandateDetailPage
npm run e2e -- us60 --trace off
```

## Von Hand (Testumgebung)

1. **Fällig (US1)**: Mandat anlegen, Version 1 abschließen, in der Datenbank `closedAt` auf heute vor 5 Jahren setzen. Erwartet:
   Hinweis auf „Meine Mandate“, Eintrag in der Liste, Hinweis am Mandat. Einen Tag später gesetzt: nichts davon.
2. **Neue Version**: Im Hinweis „Neue Version anlegen“. Erwartet: Version 2 in Bearbeitung, Liste nennt sie; nach dem Abschluss
   ist das Mandat nicht mehr fällig.
3. **Zurückstellen (US2)**: „Überprüft, keine Änderung“ mit Vermerk. Erwartet: Hinweis weg, Tag am Mandat, Eintrag im Vollexport;
   mit `sumsReviewedOn` auf heute vor 1 Jahr wieder fällig.
4. **Erntewert (US3)**: Zwei Ausgaben in `reference_price_issues`, die zweite 25 % höher, Mandat mit Position „Getreide“ als
   einziger Position. Erwartet: Grund „Erntewert“ mit rund 25 %.
5. **Einstellung (US4)**: Eintrag ab heute mit 2 Jahren speichern. Erwartet: Mandate ab 2 Jahren fällig, Verlauf auf der Seite
   „Organisation“.
