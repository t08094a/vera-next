# Quickstart: Kontoverwaltung prüfen

Voraussetzungen, Einrichtung und Varianten A/B wie in
[001 quickstart.md](../001-mandatsverwaltung/quickstart.md) und
[002 quickstart.md](../002-kontofreigabe/quickstart.md). Ergänzungen:

- Keine neuen Geheimnisse; Rücksetzcodes nutzen `VERA_INVITATION_KEY` aus 002.
- Es gibt keine festen Rücksetzcodes, auch nicht für Tests: Die E2E-Tests lesen den Code aus der
  einmaligen Anzeige beim Administrator (tasks.md T052 entfallen).
- Die CI sät 12 Administratoren `e2eadmin.01` bis `e2eadmin.12` (`.github/workflows/ci.yml`).

## Automatische Prüfungen

```bash
./gradlew -p backend check          # inkl. Matrixtest Schritt × Rolle × Endpunkt um RESET_* und Sperre erweitert
npm --prefix frontend run check
```

E2E (Variante A) wie in 002 mit den zusätzlichen Spezifikationen `us14` bis `us17`
(Sperren, Zurücksetzen, Entsperren, Kontenübersicht):

```bash
cd frontend && E2E_BASE_URL=http://localhost:18080 \
  E2E_START_PASSWORD=$(grep '^VERA_SEED_START_PASSWORD=' ../.env | cut -d= -f2-) npm run e2e
```

Erwartet: alle Befehle enden ohne Fehler.

## Manuelle Abnahme (Variante A, echter Passkey)

Zwei Administratoren `admin.a`, `admin.b` und eine Vertrauensperson `vp` mit mindestens einem
Mandat; drei Browserfenster.

| # | Schritt | Erwartet | Spec | Automatisch abgedeckt durch |
|---|---------|----------|------|-----------------------------|
| 1 | `vp` angemeldet; `admin.a` sperrt `vp` mit Vermerk „Test Sperre“ | erneute Anmeldung verlangt; Zustand „gesperrt“ mit Vermerk; in `vp`s Fenster führt die nächste Aktion zur Anmeldung; `ACCOUNT_LOCKED` | US1-1, FR-006 | E2E `us14-sperren`; `AccountLockIT.locksAfterRenewal`, `SessionLifetimeIT.lockedAccountEndsSessions` |
| 2 | `vp` meldet sich mit falschem, dann mit richtigem Passwort und Passkey an | erst neutrale Meldung, dann „Ihr Konto ist gesperrt …“ ohne Vermerk; keine Sitzung; `LOGIN_REFUSED_LOCKED` | US1-2, FR-007 | E2E `us14-sperren`; `LockedLoginIT.passkeyRefusedWithReason`, `LockedLoginIT.wrongFactorsNeutral` |
| 3 | `admin.a` entsperrt `vp`; `vp` meldet sich an | Anmeldung gelingt, einmaliger Hinweis mit Zeitraum der Sperre; Mandat unverändert; nach „Verstanden“ und Neuladen kein Hinweis | US3-1, US3-2, SC-004 | E2E `us16-entsperren` (mit Mandat, SC-004); `AccountUnlockIT.unlocksAfterRenewal`, `AccountUnlockIT.showsNoticeUntilAcknowledged` |
| 4 | `admin.a` erzeugt einen Rücksetzcode für `vp` | Code einmal sichtbar mit Benutzerkennung; Zustand „Zurücksetzen ausstehend“; `vp`s Sitzung endet; Anmeldung mit alten Faktoren endet mit Hinweis auf den Rücksetzcode | US2-1, FR-011 | E2E `us15-zuruecksetzen`; `ResetCodeIT.createsAfterRenewal`, `ResetPendingLoginIT.passkeyRefusedWithReason` |
| 5 | `admin.a` widerruft den Rücksetzcode; `vp` meldet sich mit alten Faktoren an | Anmeldung gelingt | US2-7 | E2E `us15-zuruecksetzen` (Test 2); `ResetCodeIT.revokesOpenCode` |
| 6 | Neuer Rücksetzcode; unter `/zugang-zuruecksetzen` falsche Benutzerkennung mit richtigem Code, dann richtige | erst neutrale Meldung, dann Passwortseite | US2-3, FR-012 | E2E `us15-zuruecksetzen` (ersetzter Code); `ResetIT.rejectsInvalidCombinations` |
| 7 | Neues Passwort, neuer Passkey, Ersatzcodes bestätigen | angemeldet; Mandat unverändert; alter Passkey im Passwortmanager funktioniert nicht mehr; `RESET_COMPLETED` | US2-2, SC-001, SC-004 | E2E `us15-zuruecksetzen` (mit Mandat, SC-004); `ResetIT.completesReset`, `ResetIT.oldFactorsRefused` |
| 8 | `admin.a` will das eigene Konto sperren bzw. zurücksetzen | Aktionen nicht angeboten; direkter API-Aufruf `403 OWN_ACCOUNT` | US1-4, US2-4 | E2E `us14-sperren` (Szenario 4); `AccountLockIT.refusesOwnUnknownAndLocked`, `ResetCodeIT.refusesOwnAccount`, `AccountUnlockIT.refusesInvalidTargets` |
| 9 | Als `vp` `GET /api/admin/accounts` aufrufen | `403`, `ACCESS_DENIED` | US4-2 | `AccountOverviewIT.trustedPersonRefused`, `AuthorizationMatrixIT` |
| 10 | Wartungswerkzeug: `reset-code --user admin.a`, dann `lock --user admin.b --note Test` ohne und mit `--confirm-last-administrator`, dann `unlock --user admin.b` | Code nur auf der Konsole; Sperre des letzten nicht gesperrten Administrators nur mit Bestätigung; Ereignisse mit Akteur `OPERATOR` | FR-014 | `MaintenanceIT.locksAccounts`, `MaintenanceIT.unlocksAccounts`, `MaintenanceIT.createsResetCodes` |

Die manuelle Abnahme mit echtem Passkey auf der Zielumgebung steht aus (wie 001 P-15).

## Prüfung der Zeitabläufe und Gleichzeitigkeit (automatisiert, festgelegte Uhr)

Integrationstests decken ab: Ablauf eines Rücksetzcodes nach 24 Stunden (Konto bleibt
„Zurücksetzen ausstehend“), Frist der Neueinrichtung von 60 Minuten, gemeinsame Obergrenze der
Code-Eingaben je Stunde, Tagesgrenzen von je 10 Rücksetzcodes und Sperren, Grenze von 20 offenen
Rücksetzcodes (wieder frei nach Widerruf, Ersetzen, Ablauf und Abschluss), gleichzeitiges gegenseitiges Sperren
bzw. Zurücksetzen zweier Administratoren (genau einer gelingt), doppeltes Einlösen desselben
Codes (höchstens ein Abschluss).

## Erfolgskriterien SC-002 und SC-006

- **SC-002 (Zeiten)**: Die Systemzeit ist durch die E2E-Tests begrenzt: Jeder Test der Dateien
  `us14` bis `us16` läuft samt zwei Ersteinrichtungen, erneuter Anmeldung und dem vollständigen
  Ablauf innerhalb der Standardgrenze von Playwright (30 Sekunden je Test). Die Bedienzeit von
  Menschen (unter 1 bzw. 10 Minuten) zeigt erst die manuelle Abnahme.
- **SC-006 (Ereignisse)**: je Vorgang mit Akteur und Konto geprüft in
  `AccountLockIT.locksAfterRenewal`, `AccountUnlockIT.unlocksAfterRenewal`,
  `ResetCodeIT.createsAfterRenewal`, `ResetCodeIT.replacesOpenCode`, `ResetCodeIT.revokesOpenCode`,
  `ResetCodeIT.expiresAndRevokesExpired` (Akteur `SYSTEM`), `ResetIT.completesReset`,
  `MaintenanceIT` (Akteur `OPERATOR`); ohne Ereignis kein Vorgang: `*.no*WithoutEvent`,
  `ResetCodeIT.expiryWaitsForEvent`; ohne Codewert, Passwort und Vermerk:
  `ResetMarkerLeakIT.markersNowhere`.

## Ereignisse prüfen

```bash
docker compose exec mongodb mongosh vera --quiet --eval \
  'db.security_events.find({type: /^(ACCOUNT_(UN)?LOCKED|RESET_|LOGIN_REFUSED_)/}, {_id:0, type:1, userId:1, subjectIds:1, details:1}).sort({occurredAt:-1}).limit(20)'
```

Erwartet: jede Sperre, Entsperrung, Erzeugung, jeder Widerruf und Abschluss mit Akteur und
Konto (SC-006); kein Codewert, kein Vermerk, kein Passwort in irgendeinem Eintrag.
