# Quickstart: Fragen an die Geschäftsstelle prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*question*' --tests '*AuthorizationMatrix*' --tests '*ModuleStructure*' --tests '*DatabaseRole*' --tests '*UsageLimiter*' --tests '*Maintenance*'
cd frontend && npx vitest run src/features/questions src/features/faq src/features/mandates/MandateListPage.test.tsx src/app
npx playwright test us70-fragen --trace off   # laufende Anwendung, Konten e2e.156, e2e.157 und e2eadmin.38
```

## Von Hand

1. Als Vertrauensperson A unter „Häufige Fragen“ dem Verweis folgen, ohne Mandat fragen: VERA bestätigt den Eingang.
2. Eine zweite Frage zu einem abgeschlossenen Mandat stellen. Ein nie abgeschlossenes Mandat weist VERA ab, die Eingabe bleibt.
3. Als Schreibkraft: Im Menü steht „Fragen (2)“. Beide sind lesbar, zum Mandat steht nur die Nummer da. Die erste beantworten: Das Menü zeigt
   „Fragen (1)“.
4. Als Geschäftsführer die erste öffnen: An der Antwort steht der Benutzername der Schreibkraft.
5. Als A: Der Hinweis steht über der Mandatsliste. Die Antwort nennt „Geschäftsstelle“. Danach ist der Hinweis weg.
6. Zwei Fenster als A: In beiden dieselbe Frage öffnen, im ersten schreiben, dann im zweiten: VERA lehnt ab, zeigt den neuen Beitrag, der Text bleibt im Feld.
7. Als A abschließen: Es gibt kein Formular mehr, auch nicht für die Geschäftsstelle.
8. Das Mandat aus Schritt 2 als Fehlanlage löschen: Die Frage dazu ist weg.
9. Als Vertrauensperson B die Adresse einer Frage von A öffnen: „Diese Frage gibt es nicht.“

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
