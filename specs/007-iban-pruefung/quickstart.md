# Quickstart: IBAN-Prüfung und Bankanzeige prüfen

Ziel ist, Feature 007 lokal nachzuvollziehen. Regeln: [data-model.md](data-model.md),
Schnittstellen: [contracts/](contracts/). Grundlage ist die lokale Umgebung aus 001
(`compose.yaml`, Replica Set, Quellsatz `localDev`).

## Automatische Tests

```bash
./gradlew -p backend test --tests 'de.vera.next.banking.*' --tests '*MandateIbanIT' \
  --tests '*AuthorizationMatrixIT' --tests '*DatabaseRoleIT' --tests '*ModuleStructureTest'
# Tests gehen nie ins Internet: Abruf gegen einen lokalen Testserver, Schalter in Tests aus.
cd frontend && npm run check:iban && npx vitest run iban banking MandateForm \
  && npx playwright test e2e/us27* e2e/us28*
```

Erwartet: alle grün.

## Testwerte

| IBAN | Erwartung |
|------|-----------|
| `DE89 3704 0044 0532 0130 00` | gültig; Bank laut Verzeichnis (BLZ 37040044) mit BIC |
| `DE89 3704 0044 0532 0130 01` | `INVALID_CHECKSUM` |
| `DE89 3704 0044 0532 0130 0` | `INVALID_LENGTH` („IBANs aus Deutschland haben 22 Zeichen, eingegeben sind 21“) |
| `AT61 1904 3002 3457 3201` | gültig, keine Bankzeile |
| `BR18 0036 0305 0000 1000 9795 493C 1` | `COUNTRY_NOT_ALLOWED` (Prüfziffer gültig, Brasilien nicht im SEPA-Raum) |
| `DE97 9900 0000 0123 4567 89` | gültig, „Bank unbekannt …“ (99000000 steht nicht im Verzeichnis); Speichern möglich |
| `DE89-3704-0044-0532-0130-00` | `INVALID_CHARACTERS` |

## Von Hand (US1, US2)

1. Als Vertrauensperson ein neues Mandat öffnen, Einzugsermächtigung „Ja“.
2. Entwicklerwerkzeuge, Reiter Netzwerk: genau eine Anfrage `GET /api/bank-directory`, danach
   bei jeder IBAN-Eingabe keine weitere Anfrage (FR-012, SC-004).
3. Die Testwerte nacheinander eingeben bzw. einfügen und das Feld verlassen; Meldung und
   Bankzeile wie in der Tabelle.
4. Mit gültiger deutscher IBAN speichern, Mandat öffnen: Bank neben der IBAN. In der Liste keine
   Bankangaben.
5. Mit `curl` (Sitzungscookie, CSRF-Header) ein Mandat mit `BR18…` speichern: 422 mit
   `bankAccount.iban` / `COUNTRY_NOT_ALLOWED`, ohne IBAN in der Antwort und im Log.
6. `bank-directory.properties` lokal auf `validUntil=2000-01-01` setzen, Abruf abgeschaltet
   (`VERA_BANK_DIRECTORY_DOWNLOAD=false`) starten: Warnung `BANK_DIRECTORY_EXPIRED` im Protokoll,
   Anwendung läuft (FR-009). Änderung zurücknehmen.

## Von Hand: automatischer Abruf (FR-013 bis FR-016)

1. Mit Internetzugang und `VERA_BANK_DIRECTORY_DOWNLOAD=true` starten, leere Sammlung
   `bank_directory_versions`, Lauf über das Wartungswerkzeug oder durch Warten bis 05:30 Uhr
   auslösen.
2. Erwartet: ein Dokument mit Gültigkeit laut Bundesbank-Seite, Ereignis
   `BANK_DIRECTORY_UPDATED` mit Zahl der Einträge; zweiter Lauf ändert nichts.
3. `VERA_BANK_DIRECTORY_PAGE_URL=https://example.org/` setzen: Start schlägt fehl (Präfix).
4. Netzwerk zur Bundesbank sperren: Ereignis `BANK_DIRECTORY_REJECTED` mit `UNREACHABLE`,
   Anzeige arbeitet mit der bisherigen Fassung weiter.

## Von Hand: Hinweis an die Administratoren (FR-017, R-20)

1. Lokal mit `VERA_BANK_DIRECTORY_DOWNLOAD=false` starten und als Administrator mit beiden
   Faktoren anmelden: keine Hinweise (`GET /api/admin/bank-directory/notices` → `{"notices":[]}`).
2. Als Administrator der Datenbank einen Hinweis einfügen, z. B.
   `db.bank_directory_notices.insertOne({kind: "REJECTED", reason: "PAGE_CHANGED", occurrences: 1,
   createdAt: new Date(), lastOccurredAt: new Date(), expiresAt: new Date(Date.now() + 864e5)})`.
3. Erwartet: auf jeder Seite der Verwaltung „Hinweis zum Bankleitzahlenverzeichnis der
   Bundesbank“ mit dem Grund; „Zur Kenntnis genommen“ blendet ihn aus, ein zweiter Administrator
   sieht ihn weiter, bis er ihn ebenfalls bestätigt.
