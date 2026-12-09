# Quickstart: Export an die Finanzbehörde prüfen

Ziel ist, Feature 005 lokal von Anfang bis Ende nachzuvollziehen. Regeln:
[data-model.md](data-model.md), Schnittstellen: [contracts/](contracts/), Dateiformat:
[contracts/export-format.md](contracts/export-format.md).

## Voraussetzungen

- Lokaler Stack wie 004 (`compose.yaml`, Testdaten aus `localDev`), Port nach Bedarf
  (`VERA_PORT`).
- Exportverzeichnis: `VERA_EXPORT_DIRECTORY` (lokal ein `tmpfs` im Container der Anwendung).
- Ein Administrator und mindestens eine Vertrauensperson mit Mandaten in verschiedenen Zuständen
  (aktiv, gekündigt, archiviert, reduziert); Testdaten aus 004 genügen.
- 7-Zip (oder ein anderes Programm mit WinZip-AES) zum Öffnen der Datei.

## Automatische Tests

```bash
./gradlew -p backend test --tests 'de.vera.next.export.*' --tests '*MandateExportIT' \
  --tests '*ChangeLogExportIT' --tests '*AccountDirectoryIT' --tests 'AuthorizationMatrixIT' \
  --tests '*RoleManagementIT' --tests 'ModuleStructureTest' --tests '*RestoreIT'
npm --prefix frontend test -- export
npm --prefix frontend run e2e -- e2e/us21* e2e/us22* e2e/us23*
./gradlew -p backend performanceTest --tests '*ExportPerformanceTest'   # SC-001
```

## Ablauf von Hand

1. **Rolle vergeben** (US5): Als Administrator unter „Verwaltung → Konten und Rollen“ einer
   Vertrauensperson die Rolle „Export“ geben (erneute Anmeldung, Rückfrage). Die Übersicht zeigt
   die Rolle; `security_events` enthält `ROLE_GRANTED` mit `role = EXPORT`. Dasselbe am eigenen
   Konto ist möglich; andere eigene Rollen bleiben gesperrt.
2. **Ohne Rolle** (US1-5): Ein Administrator ohne „Export“ ruft `/api/exports` auf → 403 und
   `ACCESS_DENIED`.
3. **Export für die Finanzbehörde** (US1): Mit der Rolle „Export“ unter `/export` „Alle Mandate“
   wählen, erneut anmelden, erzeugen. Das Passwort erscheint einmal. Nach dem Status „bereit“
   herunterladen.
   - Die Datei lässt sich ohne Passwort nicht öffnen; mit Passwort öffnet 7-Zip sie.
   - `export.json` enthält je Mandat einen Datensatz ohne Kontaktdaten, Bemerkungen und
     Zuständigkeit; Kontrollsummen stimmen mit der Zahl der Datensätze überein.
   - `schema.json` validiert `export.json`.
   - `security_events`: `EXPORT_CREATED` mit Zahl und Prüfwert, `EXPORT_DOWNLOADED` je
     Download; nirgends ein Inhalt oder das Passwort.
4. **Umfang** (US1-6, US1-7): Export für eine Vertrauensperson und für einen Zeitraum; nur die
   passenden Mandate sind enthalten.
5. **Verlauf** (US2): Versicherungssummen eines Mandats zweimal ändern, exportieren; `verlauf`
   enthält beide Änderungen, keine Änderung von Kontaktdaten.
6. **Vollexport** (US6): Art „Vollexport“, Zweck bestätigen, erzeugen. Enthält Kontaktdaten,
   Bemerkungen und `zustaendig`; reduzierte Mandate ohne die gelöschten Angaben.
7. **Ablauf** (US3): Mit der Testuhr 24 Stunden weiter; Download → 404, Datei im
   Exportverzeichnis entfernt.
8. **Einschränkung** (US4): `VERA_RETENTION_RESTRICTION_ENABLED=true`, Löschlauf; ein
   eingeschränktes Mandat fehlt in der Liste der Vertrauensperson, ist im Export aber enthalten.
9. **Wiederherstellung**: `RetentionApplication restored` → `/api/exports` antwortet 503.

## Abdeckung je Schritt

| Schritt | Abdeckender Test |
|---------|------------------|
| 1 Rolle vergeben | `RoleManagementIT.exportRole`, `RoleManagementIT.ownAccountOnlyExport`, `AccountsPage.test.tsx`, E2E `us22-rolle-export.spec.ts` |
| 2 Ohne Rolle | `AuthorizationMatrixIT`, `ExportRoleRevocationIT` |
| 3 Export für die Finanzbehörde | `ExportContentIT`, `ExportRequestIT`, `ExportEventsIT`, `EncryptedArchiveTest`, `ExportFormatContractTest`, E2E `us21-export.spec.ts` |
| 4 Umfang | `MandateExportIT.trustedPersonScope`, `MandateExportIT.periodScope`, `ExportEventsIT.period` |
| 5 Verlauf | `MandateExportIT.history`, `ChangeLogExportIT`, `ExportContentIT.contentAndChecksums` |
| 6 Vollexport | `FullExportIT`, `MandateExportIT.full`, `ExportPage.test.tsx`, E2E `us23-vollexport.spec.ts` |
| 7 Ablauf | `ExportCleanupIT.expiry`, `ExportAccessIT.sameAnswer` |
| 8 Einschränkung | `RestrictedExportIT`, `MandateExportIT.inclusionsAndExclusions` |
| 9 Wiederherstellung | `RestoreIT.exportsBlocked`, `ExportCleanupIT.restart` |

Lokaler Stack für die E2E-Tests: zusätzlich
`VERA_SEED_EXTRA_EXPORTERS="$(seq -f 'e2eexport.%02g' 1 5 | paste -sd,)"` und
`VERA_EXPORT_FULL_ENABLED=true`.

## Sicherheitsprüfungen

- `AuthorizationMatrixIT`: `/api/exports/**` nur mit Rolle `EXPORT` und beiden Faktoren.
- `ExportMarkerLeakIT`: Markerwerte und Passwort erscheinen in keinem Log, Ereignis, Fehler,
  Header oder Dateinamen.
- `ExportAccessIT`: fremde, unbekannte und abgelaufene Exporte antworten gleich mit 404.
