# Quickstart: Unterschriebene Dokumente prüfen

## Automatisch

```bash
./gradlew -p backend check
cd frontend && npm run check
npx playwright test e2e/us64-unterschriebene-dokumente.spec.ts
```

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests, ein eigenes Mandat mit einer abgeschlossenen Version, ein kleines PDF und ein
Handyfoto.

1. **Ablegen**: PDF als Versicherungsschein. Version 1 ist vorgewählt, der Eintrag erscheint oben in der Liste.
2. **Sonstiges**: ohne Bezeichnung abgewiesen, mit Bezeichnung und Handyfoto angenommen; die Datei bleibt beim Fehler gewählt.
3. **Ansehen und Herunterladen**: Der Dateiname heißt `Versicherungsschein-<Nummer>-V1.pdf`.
4. **Parallel bearbeiten**: Das Mandat in einem zweiten Fenster ändern, hier ein Dokument ablegen, dort speichern: geht.
5. **Entfernen**: Nachfrage nennt Art und Version; danach ist der Eintrag weg.
6. **Archiviert**: Ablegen nennt die 24 Stunden; „Entfernen“ nennt das Ende der Frist, ältere Dokumente haben es nicht.
7. **Unzulässige Dateien**: umbenannte Textdatei, PDF mit Passwort, mit Skript, mit 21 Seiten, 11 MB: Meldung aus
   [contracts/ui.md](contracts/ui.md), nichts gespeichert.
8. **Datenbank**: `signed_documents` enthält weder lesbare Bezeichnung noch Dateinamen; nach dem Löschen des Mandats als Fehlanlage
   keinen Eintrag dazu.

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
