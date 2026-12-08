# Quickstart: Aufbewahrung und Löschung prüfen

Ziel ist, Feature 004 lokal von Anfang bis Ende nachzuvollziehen. Die Regeln stehen in
[data-model.md](data-model.md), die Schnittstellen in [contracts/](contracts/). Grundlage ist die
lokale Umgebung aus 001 (`compose.yaml`, Replica Set, Testdaten aus `localDev`).

## Voraussetzungen

- Lokale Datenbank mit den Rollen aus `deploy/mongodb/app-role.js`,
  `maintenance-role.js` und neu `retention-role.js`. Lokal setzt
  `MONGO_RETENTION_PASSWORD` das Passwort des Benutzers `vera_retention`.
- `VERA_RETENTION_MONGODB_URI` zeigt auf `vera_retention`, und der Schlüsselsatz ist wie für die
  Anwendung gesetzt.
- Testdaten mit archivierten Mandaten und Vertragsende in verschiedenen Jahren. Der Quellsatz
  `localDev` legt dafür Mandate mit Vertragsende J−12, J−5 und J−1 an (J = laufendes Jahr), ebenso
  eine Fehlanlage von J−5, und zwar für jedes Konto aus `VERA_SEED_RETENTION_OWNERS` (in der CI
  `e2e.80` und `e2e.78`) auf einem frischen Stack. Den Lauf startet `npm --prefix frontend run retention:run`
  im Container der Anwendung als eigenen Prozess; `status` statt `run` zeigt die Übersicht.

## Automatische Tests

```bash
./gradlew -p backend test --tests 'de.vera.next.retention.*' --tests 'de.vera.next.mandate.*' \
  --tests '*SecurityEventTtlIT' --tests '*ChangeLogRetentionIT' --tests 'DatabaseRoleIT' \
  --tests 'AuthorizationMatrixIT' --tests 'MarkerValueLeakIT'
cd frontend && npm test -- retention && npx playwright test e2e/us18* e2e/us19* e2e/us20*
./gradlew -p backend performanceTest --tests '*RetentionPerformanceTest'   # SC-005, einige Minuten
```

Erwartet: alle grün. Die Uhr der Integrationstests steht auf dem 31.12.2025 bzw. dem 1.1.2026
(Europe/Berlin) und prüft die Grenzen aus US1 und US3.

## Ablauf von Hand

1. **Erster Lauf wartet auf Freigabe** (FR-005a):
   `java -cp backend/build/libs/vera-next.jar … RetentionApplication run` meldet
   `WAITING_FOR_APPROVAL`. Als Administrator unter `/verwaltung/aufbewahrung` stehen die Zahlen
   ohne Mandatsnummern. *Abgedeckt*: `RetentionRunIT` (erster Lauf), `RetentionAdministrationIT`,
   E2E `us19-freigabe`.
2. **Sperre vor Freigabe**: Für die Nummer des Mandats mit Vertragsende J−12 eine Löschsperre
   setzen (Grund „Außenprüfung“). Dasselbe mit einer nicht vergebenen Nummer, z. B. 99998: Die
   Antwort ist dieselbe (Klärung 1). *Abgedeckt*: `DeletionHoldIT.sameAnswerForUnknownNumber`, E2E
   `us18-loeschsperre`.
3. **Freigeben** nach erneuter Anmeldung, dann den Lauf erneut starten. Erwartet:
   - Das Mandat von J−12 ist gesperrt und bleibt unverändert.
   - Beim Mandat von J−5 fehlen Kontaktdaten und Bemerkungen; die Vertrauensperson sieht den
     Hinweis aus `contracts/ui.md`.
   - Die Fehlanlage von J−5 ist ohne Protokollreste.
   - `RetentionApplication status` zeigt die Zahlen und eine ausstehende Einschränkung
     (Export nicht in Betrieb).
   *Abgedeckt*: `RetentionRunIT`, `ReduceIT`, `EraseIT`, `HoldGuardIT`, E2E `us19-freigabe`,
   `us20-reduzierte-angaben`.
4. **Aufheben**: Die Sperre aufheben. Die Liste zeigt „frühestens wirksam am …“. Ein Lauf am
   selben Tag löscht nichts. Mit der Testuhr 8 Tage später entfernt der Lauf die Sperre und
   löscht das Mandat von J−12 vollständig. Seine Nummer bleibt belegt, und eine neue Anlage
   erhält eine andere Nummer. *Abgedeckt*: `HoldLiftIT`, `HoldLiftRunIT`, `EraseIT` (Nummer
   bleibt belegt).
5. **Wiederherstellung** (US5): Den Datenbestand vor Schritt 3 einspielen und
   `RetentionApplication restored` ausführen. `/api/mandates` antwortet mit 503. Der
   Administrator bestätigt die Sperren, dann läuft der Löschlauf. Danach ist der Bestand wie
   nach Schritt 4, und `/api/mandates` antwortet wieder. *Abgedeckt*: `RestoreIT`,
   `RestoreRunIT`, Frontend `RetentionPage.test.tsx`.
6. **Ausgefallener Lauf**: 36 Stunden ohne Lauf (Testuhr) führen zu `RETENTION_RUN_MISSED` in
   `security_events` und zu einer ERROR-Zeile im Log. *Abgedeckt*:
   `RetentionAdministrationIT.missedRun`.
7. **Sicherheitsereignisse**: Ein Ereignis mit `occurredAt` vor 732 Tagen ist innerhalb von
   etwa einer Minute verschwunden (TTL). *Abgedeckt*: `SecurityEventTtlIT`.

Die Erfolgskriterien SC-001 bis SC-006 decken ab: SC-001/SC-002 `RetentionRunIT`, `HoldRaceIT`;
SC-003 `EraseIT.failureRollsBack`; SC-004 `HoldNoteLeakIT`, `RetentionMarkerLeakIT`; SC-005
`RetentionPerformanceTest`; SC-006 `RestoreIT`, `RestoreRunIT`.

## Sicherheitsprüfungen

- `DatabaseRoleIT`: Ein `remove` als `vera_app` auf `change_log`, `mandates`,
  `deletion_holds` und `deletion_records` wird abgewiesen.
- `AuthorizationMatrixIT`: `/api/admin/retention/**` ist ohne Rolle `ADMINISTRATOR` gesperrt
  (403), und ohne erneute Anmeldung gibt es `403 REAUTHENTICATION_REQUIRED`.
- `HoldNoteLeakIT` und `RetentionMarkerLeakIT`: Ein Vermerk mit Markerwert und Mandatsinhalte
  erscheinen nie in Ereignissen, Logs, `status` oder Löschnachweisen.
- `RetentionApplicationStartIT`: Der Löschprozess verbindet sich auch dann als
  `vera_retention`, wenn die Umgebung eine andere Verbindung setzt.
