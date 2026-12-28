# Quickstart: Druck- und PDF-Profile prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*OutputProfile*' --tests '*OutputComposer*' --tests '*VersionOutput*'
cd frontend && npx vitest run src/features/settings src/features/mandates src/shared/preview
npx playwright test us56-druck-pdf-profile --trace off   # braucht die laufende Anwendung, Konten e2e.127 und e2e.128
```

## Von Hand

1. Als Vertrauensperson eine Version abschließen, „Drucken …“ wählen: „Gesamtausdruck (Favorit)“ ist gewählt, darunter steht
   „3× Versicherungsschein, 2× Inhalt“. Im Druckdialog zählen.
2. „Einstellungen“ → „Druck- und PDF-Profile“: bei „Gesamtausdruck“ Leerseiten einschalten und beidseitig drucken. Jedes Exemplar
   beginnt auf einer Vorderseite.
3. Eigenes PDF-Profil nur mit „Versicherungsschein“ anlegen und zum Standard machen. „Herunterladen“ liefert eine Seite.
4. Das eigene Profil löschen: Standard ist wieder „Versicherungsschein und Inhalt“, die Datei gleicht der gespeicherten.
5. Mit Safari auf dem iPhone und einem beidseitigen Drucker am Rechner wiederholen.

Regeln und Grenzen: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
