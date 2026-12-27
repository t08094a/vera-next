# Quickstart: Warnung nach Umstellung des Wirtschaftsjahres

## Automatisch

```bash
./gradlew -p backend test --tests '*contribution*'
cd frontend && npx vitest run src/features/contribution
```

## Von Hand (lokaler Stack)

1. Als Administrator den Prämiensatz ab 01.01. des Vorjahres hinterlegen, als „Lastschrift“ eine Datei für heute
   erzeugen.
2. Als Administrator den Beginn des Wirtschaftsjahres auf 01.07. ändern und die Rückfrage bestätigen.
3. Als „Lastschrift“ die Vorschau für heute anzeigen: Die Warnung nennt die Datei aus Schritt 1
   ([contracts/ui.md](contracts/ui.md)). Ohne Haken bleibt die Schaltfläche gesperrt.
4. Dasselbe mit dem vorgeschlagenen Tag des vorigen Wirtschaftsjahres.
