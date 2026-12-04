# Quickstart: Kontofreigabe prüfen

Voraussetzungen, Einrichtung und Varianten A/B wie in
[001 quickstart.md](../001-mandatsverwaltung/quickstart.md). Ergänzungen:

- `generateLocalSecrets` schreibt zusätzlich `VERA_INVITATION_KEY` (256 Bit) in `.env`.
  Fehlt er außerhalb des Profils `local`, startet die Anwendung nicht.
- Das Profil `local` legt zusätzlich das Administratorkonto `admin.a` an (Startpasswort wie
  `VERA_SEED_START_PASSWORD`) und für E2E-Tests feste Einladungscodes aus
  `VERA_SEED_INVITATION_CODES` (nur Quellsatz `localDev`). Für die Ersteinrichtung ohne
  Testdaten: `VERA_SEED=none` setzen, Datenbank leeren und den Einrichtungscode mit dem
  Wartungswerkzeug erzeugen (docs/operations/maintenance.md, Befehl `setup-code`).

## Automatische Prüfungen

```bash
./gradlew -p backend check          # inkl. Matrixtest Schritt × Rolle × Endpunkt, neue Architekturregeln
npm --prefix frontend run check     # inkl. Prüfung der Datenschutzhinweise
```

E2E (Variante A, Datenbank wird geleert):

```bash
export VERA_PORT=18080 VERA_PUBLIC_ORIGIN=http://localhost:18080 \
       VERA_SEED_EXTRA_ACCOUNTS=$(seq -f "e2e.%02g" 1 80 | paste -sd,) \
       VERA_SEED_EXTRA_ADMINS=$(seq -f "e2eadmin.%02g" 1 10 | paste -sd,) \
       VERA_SEED_INVITATION_CODES=$(node frontend/e2e/support/codes.mjs)
docker compose --profile app down -v && docker compose --profile app up --build --detach --wait
cd frontend && E2E_BASE_URL=http://localhost:18080 \
  E2E_START_PASSWORD=$(grep '^VERA_SEED_START_PASSWORD=' ../.env | cut -d= -f2-) npm run e2e

# Ersteinrichtung (US5) nur auf einer leeren Instanz:
cd .. && VERA_SEED=none docker compose --profile app down -v \
  && VERA_SEED=none docker compose --profile app up --detach --wait
cd frontend && E2E_BASE_URL=http://localhost:18080 npm run e2e:setup
```

Erwartet: alle Befehle enden ohne Fehler. **Stand 2026-12-01**: `check` in Backend und Frontend
grün; E2E 45 bestanden, 1 übersprungen (US5, läuft getrennt); `e2e:setup` bestanden.

## Manuelle Abnahme (Variante A, echter Passkey)

| # | Schritt | Erwartet | Spec |
|---|---------|----------|------|
| 0 | Leere Instanz ohne Testdaten: `setup-code` ausführen, unter `/konto-anlegen` einlösen, Einrichtung abschließen; danach `setup-code` erneut ausführen | Konto sofort freigeschaltet mit Rolle Administrator; zweiter Aufruf von `setup-code` abgewiesen, alter Code neutral abgewiesen | US5 |
| 1 | Als `admin.a` Erstanmeldung durchlaufen, `/verwaltung/einladungen` öffnen, Code mit Vermerk „Test Bezirk Nord“ erzeugen | Code einmal sichtbar (`XXXX-XXXX-XXXX`), danach in der Liste ohne Wert; Ereignis `INVITATION_CREATED` | US1-1 |
| 2 | In einem privaten Fenster `/konto-anlegen`, Code in Kleinbuchstaben ohne Bindestriche eingeben | Benutzerkennung `vp-…` erscheint; Code gilt noch als offen | FR-002, US2 |
| 3 | Passwort mit Passwortmanager erzeugen, Passkey registrieren, Ersatzcodes bestätigen | Seite „Freigabe ausstehend“; Code nicht mehr in der Liste offener Codes; `ACCOUNT_REGISTERED` | US2-1, US4-1 |
| 4 | Im privaten Fenster `/mandate` direkt aufrufen; `GET /api/mandates` per Entwicklerwerkzeug | Umleitung bzw. `403`; `ACCESS_DENIED` | US4-2, SC-003 |
| 5 | Im privaten Fenster `/konto` öffnen und zweiten Passkey anlegen | erlaubt nach erneuter Anmeldung | FR-014 |
| 6 | Denselben Code in einem dritten Fenster erneut eingeben | neutrale Meldung „Der Code ist nicht gültig …“ | US2-2, FR-009 |
| 7 | Dreimal einen falschen Code eingeben, dann den richtigen eines neuen Codes | Wartezeit 30 s, auch der richtige Code wird bis dahin abgewiesen | US2-3 |
| 8 | Als `admin.a` `/verwaltung/freigaben` öffnen, Konto freischalten | Liste leer; im privaten Fenster nach Neuladen Mandatsliste ohne neue Anmeldung | US3-2, US4-3 |
| 9 | Zweites Konto anlegen, als Admin ablehnen | Im zweiten Fenster führt die nächste Anfrage zur Anmeldung; Anmeldung neutral abgewiesen | US3-3 |
| 10 | Als Admin `/mandate` bzw. `GET /api/mandates` aufrufen | `403`; keine Mandatsinhalte | FR-020 |
| 11 | Code erzeugen, widerrufen, dann einlösen | neutrale Abweisung; `INVITATION_REVOKED` | US1-2 |
| 12 | Kontoanlage beginnen, „Abbrechen“ | Code bleibt einlösbar; kein Eintrag in `accounts` mit Status `REGISTERING` | US2-5 |
| 13 | Als `admin.a` unter `/verwaltung/konten` dem in Schritt 8 freigeschalteten Konto die Rolle Administrator geben, dann eigene Rolle entfernen wollen | erneute Anmeldung verlangt; Konto hat beide Rollen und sieht Verwaltung und eigene Mandate; eigenes Konto nicht änderbar | US6 |

### Abdeckung der manuellen Schritte (T073)

| # | Automatischer Nachweis | Nur manuell |
|---|------------------------|-------------|
| 0 | `FirstAdministratorSetupIT`, `MaintenanceIT.createsSetupCode`, E2E `us12-ersteinrichtung` | echter Passkey, Übergabe des Codes |
| 1 | `InvitationIT.createsCode`, E2E `us8` US1-1 | – |
| 2 | `RegistrationIT.createsPendingAccount` (Kleinschreibung, Leerzeichen), E2E `us9` US2-1 | – |
| 3 | `RegistrationIT.createsPendingAccount`, E2E `us9` US2-1 | Passwortmanager |
| 4 | `AwaitingApprovalIT.refusesMandates`, E2E `us11` | – |
| 5 | `AwaitingApprovalIT.managesOwnAccess` | zweiter echter Passkey |
| 6 | `RegistrationIT.rejectsInvalidCodesNeutrally`, E2E `us9` US2-2 | – |
| 7 | `InvitationThrottleIT.waitsPerBrowser`, E2E `us9` US2-3 | – |
| 8 | `ApprovalIT.approves`, E2E `us10`, `us11` | – |
| 9 | `ApprovalIT.rejects`, E2E `us10` | – |
| 10 | `AuthorizationMatrixIT` (Administrator ohne Mandatsoperationen), E2E `us8` US1-3 | – |
| 11 | `InvitationIT.revokesCode`, E2E `us8` US1-2 | – |
| 12 | `RegistrationIT.abortKeepsCode`, E2E `us9` US2-5 | – |
| 13 | `RoleManagementIT`, E2E `us13` | – |

**Zeitziele** (gemessen mit den E2E-Tests, virtueller Passkey): Code erzeugen einschließlich
erneuter Anmeldung unter 10 Sekunden; Kontoanlage mit Code unter 10 Sekunden; Ersteinrichtung bis
zur Seite der Einladungscodes 11 Sekunden (`e2e:setup`). SC-002 (unter 1 bzw. 10 Minuten) und
SC-006 (unter 15 Minuten) sind damit technisch erfüllt; die Messung mit echten Personen, echtem
Passkey und Übergabe des Codes steht für die Abnahme auf der Zielumgebung aus.

## Prüfung der Zeitabläufe (automatisiert, mit festgelegter Uhr)

Integrationstests mit steuerbarer `Clock` decken ab: Ablauf eines Codes nach 7 Tagen,
Frist der Kontoanlage von 60 Minuten, automatische Ablehnung nach 30 Tagen
(`RegistrationExpiryJob`), Obergrenze von 100 Fehlversuchen je Stunde mit Freigabe im
nächsten Fenster, Tagesgrenze von 10 Codes und Grenze von 20 offenen Codes bei gleichzeitiger
Erzeugung.

## Ereignisse prüfen

```bash
docker compose exec mongodb mongosh vera --quiet --eval \
  'db.security_events.find({type: /^(INVITATION|ACCOUNT_)/}, {_id:0, type:1, userId:1, subjectIds:1}).sort({occurredAt:-1}).limit(20)'
```

Erwartet: zu jedem Code und Konto die Kette Erzeugung → Anlage → Freigabe/Ablehnung (SC-005);
kein Codewert, kein Vermerk, kein Passwort in irgendeinem Eintrag.
