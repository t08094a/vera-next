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
npm --prefix frontend run check
npm --prefix frontend run e2e       # neue Specs us8-einladung, us9-konto-anlegen, us10-freigabe, us11-warten,
                                    # us12-ersteinrichtung, us13-rollen
```

Erwartet: alle Befehle enden ohne Fehler.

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
