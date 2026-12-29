# Quickstart: „Sonstige“ Positionen prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*catalog*' --tests '*FreePositions*' --tests '*PositionTemplateIT*' --tests '*AuthorizationMatrix*' --tests '*ModuleStructure*' --tests '*DatabaseRole*'
cd frontend && npx vitest run src/features/office src/features/mandates src/features/admin src/app
npx playwright test us68-sonstige-positionen --trace off   # laufende Anwendung, Konten e2e.150, e2e.151, e2eadmin.36
```

## Von Hand

1. Als Vertrauensperson eine freie Position mit Haken anlegen, eine zweite ohne. „Meine Vorschläge“ zeigt nur die erste.
2. Als Geschäftsführer: „Vorschläge (1)“ im Menü. Mit geändertem Titel annehmen.
3. Als andere Vertrauensperson das Positionsformular öffnen: Die neue Vorlage steht zur Wahl.
4. Als erste Vertrauensperson die Mandatsliste öffnen: Hinweis; „Meine Vorschläge“ zeigt „angenommen“, danach ist der Hinweis weg.
5. In zwei Mandaten „Güllefass“, „Guellefass“ und „Gülefass“ frei anlegen. Die Auswertung zeigt zwei Zeilen beieinander.
6. Beide einer Vorlage zuordnen: Sie verschwinden. Titel, Summen und Versionen der Mandate sind unverändert, das Formular der Position
   nennt die Vorlage.
7. Unter „Zugeordnet“ eine Zuordnung aufheben: Die Zeile ist wieder frei.
8. Als Administrator: dieselben Seiten. Als Schreibkraft: kein Menüpunkt, Adresse führt zurück.

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
