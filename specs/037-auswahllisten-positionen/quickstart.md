# Quickstart: Auswahllisten für Versicherungspositionen

## Automatisch

```bash
./gradlew -p backend test --tests '*catalog*' --tests '*TemplateRules*' --tests '*PositionTemplate*'
cd frontend && npx vitest run src/features/mandates src/features/admin/PositionTemplatesPage.test.tsx
cd frontend && npx playwright test us57 --trace off
```

## Von Hand (lokaler Stack)

1. Als Administrator „Verwaltung → Positionsvorlagen“ öffnen, „Liste des Altsystems übernehmen“ bestätigen: 378 Vorlagen.
2. Vorlage „Melkroboter“ (2a, Rinderstall, Maschine) anlegen und „Videogerät“ zurückziehen; der Verlauf nennt beides.
3. Als Vertrauensperson in einem aktiven Mandat „Position hinzufügen“, „grub“ suchen, „Grubber“ wählen, Fabrikat und Betrag
   ergänzen, speichern. „Position ändern“ nennt die Vorlage.
4. „Videogerät“ suchen: kein Treffer. „Melkroboter“ suchen: Treffer.
5. Als Administrator „Grubber“ umbenennen: Die Position aus Schritt 3 heißt weiter „Grubber“, die Vorlage im Formular neu.
6. Als Administrator den Export (005) erstellen: `vorlage` steht im Vollexport, nicht in dem für die Finanzbehörde.
7. Ein Mandat aus einer künstlichen Datei des Altsystems übernehmen: Positionen nennen ihre Vorlage.
