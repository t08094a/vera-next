# Quickstart: Mandatsverwaltung prüfen

**Stand**: 2026-11-30, alle Befehle mit dem Stand von 001-mandatsverwaltung durchlaufen
(T117). Die manuelle Abnahme ist durch die E2E-Tests abgedeckt, die Schritte mit echtem
Passkey und Passwortmanager bleiben manuell.

## Voraussetzungen

- Docker mit Compose
- Für die Entwicklung zusätzlich JDK 25 und Node 26 LTS (Version in `.nvmrc`) (Gradle kommt über den Wrapper)
- Browser mit Passkey-Unterstützung; lokal über `http://localhost` (nicht über eine IP-Adresse)

## Einrichten

```bash
./gradlew -p backend generateLocalSecrets   # erzeugt .env (nicht versioniert):
                                            # Datenbankpasswörter, Schlüsselsatz, Startpasswort
```

Eine vorhandene `.env` wird nicht überschrieben. Ist sie älter als das Wartungswerkzeug, fehlt
`MONGO_MAINTENANCE_PASSWORD`; dann entsteht lokal kein Wartungsbenutzer (nur für
docs/operations/maintenance.md nötig). Zum Neuerzeugen `.env` löschen und
`docker compose down -v` ausführen.

## Variante A – alles im Container

```bash
docker compose --profile app up --build     # Image-Ziel „local“, http://localhost:8080
```

## Variante B – Entwicklung

```bash
docker compose up -d mongodb
./gradlew -p backend bootRunLocal                                      # :8080, mit localDev
npm --prefix frontend ci
npm --prefix frontend run dev                                          # :5173
```

Das Profil `local` legt die Konten `vertrauensperson.a` und `vertrauensperson.b` an. Das Startpasswort steht in
`.env` (`VERA_SEED_START_PASSWORD`) und ist 7 Tage gültig.

## Automatische Prüfungen

```bash
./gradlew -p backend check          # Format, Analyse, Javadoc, Modulgrenzen, Tests (braucht Docker)
npm --prefix frontend run check     # Format, Lint, Typen, Doku-Lint, Unit-Tests
npm --prefix frontend run e2e       # Playwright gegen die laufende Anwendung (Variante A)
./gradlew -p backend performanceTest   # SC-004 mit 1.000 Mandaten
```

Erwartet: alle Befehle enden ohne Fehler.

Die E2E-Tests brauchen frische Testkonten, weil sie Erstanmeldungen durchlaufen. Vorbereitung für
Variante A (Datenbank wird dabei geleert):

```bash
export VERA_PORT=18080 VERA_PUBLIC_ORIGIN=http://localhost:18080 \
       VERA_SEED_EXTRA_ACCOUNTS=$(seq -f "e2e.%02g" 1 60 | paste -sd,)
docker compose --profile app down -v && docker compose --profile app up --build --detach --wait
sleep 8   # Testkonten werden nach „healthy“ angelegt; sonst scheitern alle Tests auf einmal
E2E_BASE_URL=http://localhost:18080 \
E2E_START_PASSWORD="$(grep '^VERA_SEED_START_PASSWORD=' .env | cut -d= -f2-)" \
  npm --prefix frontend run e2e
```

## Manuelle Abnahme

Testdaten sind frei erfunden zu wählen, z. B. IBAN `DE89370400440532013000`.

Die E2E-Tests (`frontend/e2e/`, Nummern = Akzeptanzszenarien) und Integrationstests
(`backend/src/test/`) prüfen jeden Schritt mit einem virtuellen Passkey. Auf der Zielumgebung
bleiben nur die Punkte der letzten Spalte von Hand zu prüfen (Freigabepunkt P-15).

| # | Schritt | Erwartung | Bezug | Automatisch geprüft durch | Nur manuell |
|---|---------|-----------|-------|---|---|
| 1 | Als `vertrauensperson.a` mit Startpasswort anmelden | Passwortwechsel wird erzwungen; 14 Zeichen werden abgewiesen | US1, FR-005/006 | `us1-anmelden` 6, `InitialSetupIT` | echter Passkey |
| 2 | Passwort mit Passwortmanager erzeugen, Passkey registrieren, Ersatzcodes sichern | 10 Ersatzcodes, danach leere Liste | US1 | `us1-anmelden` 6 und 9 (virtueller Authentifikator) | echter Passkey, Passwortmanager |
| 3 | Abmelden, „Zurück“ im Browser | keine Mandatsdaten, Anmeldeseite | FR-004, FR-032 | `us1-anmelden` 5, `privacy.spec` | – |
| 4 | Im selben Browser dreimal falsches Passwort, sofort richtiges, nach 30 s erneut | erst abgewiesen, dann Passkey-Abfrage; Hinweis auf Fehlversuche | FR-003, FR-053 | `us1-anmelden` 4, `LoginIT`, `MandateListPage.test` | – |
| 5 | Mandat anlegen | fünfstellige Nummer, Summe neu korrekt, alt `0,00` | US2 | `us2-anlegen` 1 und 3 | – |
| 6 | Mit Einzugsermächtigung speichern, dabei ein Pflichtfeld leer lassen und eine falsche IBAN eingeben; danach ein Mandat ohne Einzugsermächtigung anlegen | erst Feldfehler, nichts angelegt, Eingaben bleiben; dann Anlage ohne Bankverbindung | FR-022, FR-070 | `us2-anlegen` 2, 5a, 5b | – |
| 7 | Einen Betrag um 5.000 erhöhen | alt = bisherige Summe, neu = alt + 5.000 | US4 | `us4-bearbeiten` 5 und 6 | – |
| 8 | In zwei Tabs bearbeiten und nacheinander speichern | zweite Speicherung wird abgewiesen | FR-026 | `us4-bearbeiten` 3 | – |
| 9 | Als `vertrauensperson.b` (anderes Browserprofil) den Link aus Schritt 5 öffnen | gleiche Antwort wie bei erfundener ID | US3, SC-005 | `us3-auflisten` 1 bis 3, `us4-bearbeiten` 4, `ForeignMandateAccessIT` | zweites Browserprofil |
| 10 | Als A Kündigung mit Eingang heute erfassen, ändern, zurücknehmen; dann mit Eingang 30.09. des Vorjahres erfassen | zuerst Vertragsende nach Stichtag, änderbar, widerrufbar; danach nach Warnung sofort archiviert, nicht bearbeitbar, kein Löschen | US5, FR-063 bis FR-065 | `us5-kuendigen` 1 und 3, `TerminationIT` (früheres Jahr → sofort archiviert) | – |
| 11 | `security_events` ansehen | je Listenabruf und geöffnetem Mandat ein Lesezugriff ohne Mandatsdaten | FR-045 | `ReadMandatesIT`, Datenkontrolle unten | – |
| 12 | Unter „Konto“ Passwort ändern | erst erneute Anmeldung, dann Angebot, andere Sitzungen zu beenden | US6 | `us6-zugang` 1, `AccountManagementIT` | echter Passkey |
| 13 | Zweite Sitzung eröffnen und aus der ersten beenden | nächste Anfrage der zweiten führt zur Anmeldung | FR-052 | `us6-zugang` 5 | – |
| 14 | Abmelden, mit Passwort und Ersatzcode anmelden | gelingt einmal; derselbe Code danach abgewiesen | US1 | `us1-anmelden` 8 | – |
| 15 | Am selben Tag ein 11. Mandat anlegen; eine 21. Änderung speichern | abgewiesen, nichts gespeichert, Ereignis protokolliert | FR-056 | `CreateMandateIT`, `UsageLimiterIT`, `TerminationIT`, `MandateForm.test` | – |
| 16 | Dreimal falsches Passwort in einem privaten Fenster, dann im bekannten Browser anmelden; im zweiten privaten Fenster sofort versuchen | bekannter Browser gelingt sofort, zweites Fenster wird abgewiesen | FR-003, FR-062 | `us1-anmelden` 12 und 13 | privates Fenster des echten Browsers |
| 17 | Neues Mandat anlegen, Löschung als Fehlanlage auslösen und zuerst abbrechen, dann bestätigen, alten Link öffnen | Nachfrage nennt die Folgen, Abbruch ändert nichts; danach nicht in der Liste, Antwort wie bei erfundener ID, Protokolleintrag ohne lesbare Werte, Nummer nicht erneut vergeben | US7, FR-066, FR-067 | `us7-loeschen` 1, 4 und 8, `ErroneousDeletionIT` | – |
| 18 | Mandat mit Aushändigung heute anlegen und Widerspruch mit Eingang heute erfassen; zweites Mandat mit Aushändigung vor 15 Tagen anlegen, Widerspruch mit Eingang heute versuchen, dann die Aushändigung ändern | erstes wie Schritt 17, Eintrag `OBJECTED` mit beiden Daten; beim zweiten Widerspruch und Änderung abgewiesen | US7, FR-068, FR-071 | `us7-loeschen` 5 bis 7, `ObjectionIT` | – |
| 19 | Ausschluss wegen Nichtzahlung mit Wirksamkeit heute erfassen | Nachfrage nennt die Folgen; nach Bestätigung archiviert, nicht bearbeitbar, keine Rücknahme | US5, FR-069 | `us5-kuendigen` 5 bis 7, 10, 11 | – |

## Daten kontrollieren

```bash
docker compose exec mongodb sh -c \
  'mongosh "mongodb://root:$MONGO_INITDB_ROOT_PASSWORD@localhost:27017/vera?authSource=admin&directConnection=true"'
```

Erwartet: `mandates.content` und `change_log.changes` sind unlesbar (verschlüsselt); zu jeder
Anlage, Änderung, Kündigung, Ausschluss, Rücknahme, Archivierung, Löschung und Widerspruch gibt es
einen Eintrag; Zugriff aus Schritt 9 steht als
`MANDATE_NOT_ACCESSIBLE` in `security_events`; die Mandate aus Schritt 17 und 18 haben weder
`content` noch `dataKey`. In `docker compose logs app` kommt weder die
IBAN noch der Name des Versicherungsnehmers vor.

## Online betreiben (AWS, Google Cloud, Azure)

Dasselbe Image ohne Profil `local` in einem Containerdienst starten. Je Organisation eine
eigene Instanz.

| Einstellung | Inhalt |
|-------------|--------|
| `SPRING_MONGODB_URI` | Atlas-Verbindung mit TLS und X.509-Clientzertifikat; Benutzer mit der Anwendungsrolle aus `deploy/mongodb/` |
| Clientzertifikat | aus dem Secret-Dienst, mit Ablaufdatum und Wechselplan |
| `VERA_PUBLIC_ORIGIN` | eigener Hostname der Instanz (Passkeys sind daran gebunden) |
| `VERA_ENCRYPTION_KEYSET` | eigener Schlüsselsatz je Instanz, aus dem Secret-Dienst; sicher sichern, ohne ihn sind die Daten verloren |

Außerdem nötig: TLS am Load Balancer mit Weitergabe der Client-Adresse, ausgehender Zugriff
auf `api.pwnedpasswords.com` (sonst keine weiteren Ziele außer der Datenbank),
Weiterleitung der Protokolle an ein getrenntes System (FR-061), TLS 1.2 oder 1.3,
Weiterleitung von HTTP nur für Seiten, nicht für `/api`. Verpflichtend sind außerdem eine Ratenbegrenzung je
Quelladresse für `/api/auth/**` (FR-047), Speicherverschlüsselung (FR-030) und eine tägliche
verschlüsselte Sicherung mit halbjährlich erprobter Wiederherstellung (FR-041).
Prüfung auf Bereitschaft: `GET /anmelden` antwortet mit 200 (die Anwendung enthält bewusst keinen Actuator, ASVS 13.4.5).

Rollen und X.509: [deploy/mongodb/README.md](../../deploy/mongodb/README.md). Sitzungen beenden
und Neuverschlüsselung: [docs/operations/maintenance.md](../../docs/operations/maintenance.md).
Sicherung: [docs/operations/backup-restore.md](../../docs/operations/backup-restore.md).
Freigabe: [docs/operations/production-readiness.md](../../docs/operations/production-readiness.md).

**Noch nicht möglich**: Produktive Konten von Vertrauenspersonen kann derzeit kein Feature anlegen. Vor dem
Produktivbetrieb sind außerdem die Nachweise nach [asvs-level2.md](asvs-level2.md) zu führen.
