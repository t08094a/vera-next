# Quickstart: Übernahme aus dem Altsystem prüfen

## Automatisch

```bash
./gradlew -p backend check     # LegacyFileDecryptorTest, SqliteReaderTest, LegacyArticleMappingTest, LegacyImportIT, …
cd frontend && npm run check   # LegacyImportPage, LegacyImportSection
npx playwright test e2e/us43-altsystem-uebernahme.spec.ts
```

Die Testdateien unter `backend/src/test/resources/legacy/` sind künstlich und mit einem
Testschlüssel verschlüsselt (`generate.py`).

## Von Hand (lokaler Stack, `VERA_LEGACY_IMPORT_KEY` mit Testschlüssel)

1. Als Administrator unter „Organisation“ den Import einschalten (erneute Anmeldung).
2. Als Vertrauensperson „Meine Mandate“ → „Aus dem Altsystem übernehmen“, das Testpaket
   `legacy/paket.zip` wählen. Die Vorschau zeigt drei übernehmbare Dateien, eine beschädigte und
   eine ohne Ausdruck (Datum eingeben).
3. Übernehmen; die Mandate stehen mit offener Version 1 in der Liste, Gesamtsumme wie im letzten
   Ausdruck oder mit genannter Abweichung.
4. Dasselbe Paket erneut: Die Vorschau bietet „ersetzen“ für nicht abgeschlossene Mandate an.
5. Import ausschalten: Die Seite meldet „derzeit nicht verfügbar“.

## Prüfung gegen echte Daten (nur lokal, research R4)

Mit dem lokalen Prüfwerkzeug eine echte Sicherung im Speicher prüfen; es meldet nur Zahlen. Keine
Ergebnisse, Dateien oder Auszüge ins Repository.
