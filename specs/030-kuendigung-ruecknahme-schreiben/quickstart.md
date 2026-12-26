# Quickstart: Kündigung und Rücknahme prüfen

## Automatisch

```bash
./gradlew -p backend check
cd frontend && npm run check
npx playwright test e2e/us5-kuendigen.spec.ts e2e/us48-kuendigungsschreiben.spec.ts
```

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests, ein eigenes aktives Mandat, ein kleines PDF und ein Handyfoto.

1. **Kündigen mit Schreiben:** Eingang 10.03., PDF wählen. Der Bereich „Kündigung“ zeigt Eingang, Vertragsende und Schreiben;
   der Download heißt `Kuendigung-<Nummer>-2026-03-10.pdf`.
2. **Rücknahme:** ohne Datum, mit morgen und mit 09.03. abgewiesen, mit 10.03. angenommen. Der Verlauf zeigt beides,
   „Schreiben nicht hinterlegt“ bei der Rücknahme.
3. **Nachreichen:** Handyfoto zur Rücknahme hinzufügen, öffnen, ersetzen, entfernen; jeweils mit Nachfrage.
4. **Rücknahme irrtümlich:** Die Kündigung gilt wieder mit Eingang, Vertragsende und PDF.
5. **Kündigung irrtümlich:** Der Bereich „Kündigung“ verschwindet.
6. **Archiviert:** Kündigung mit Eingang im Vorjahr vor dem 1.10. ohne Schreiben erfassen, das Mandat ist sofort archiviert.
   Schreiben nachreichen: Nachfrage nennt Datei, Nummer und Namen. Danach gibt es kein
   „Ersetzen“, aber 24 Stunden lang „Entfernen“; nach dem Entfernen lässt sich wieder ein Schreiben ergänzen.
7. **Unzulässige Dateien:** umbenannte Textdatei, PDF mit Passwort, PDF mit Skript, PDF mit 21 Seiten, 11 MB: jeweils die
   Meldung aus [contracts/ui.md](contracts/ui.md), nichts gespeichert.
8. **Datenbank:** `mandate_letters` enthält nur verschlüsselte Inhalte und keinen Dateinamen; nach dem Löschen eines Mandats
   als Fehlanlage keine Datei dieses Mandats.
9. **Export:** Der Verlauf enthält Kündigung, Rücknahme mit Termin und die Berichtigungen, aber keine Schreiben.

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
