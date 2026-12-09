# Quickstart: Organisation prüfen

Ziel ist, Feature 006 lokal nachzuvollziehen. Regeln: [data-model.md](data-model.md),
Schnittstellen: [contracts/](contracts/). Grundlage ist die lokale Umgebung aus 001
(`compose.yaml`, Replica Set, Quellsatz `localDev`).

## Automatische Tests

```bash
./gradlew -p backend test --tests 'de.vera.next.organisation.*' --tests '*InvitationPrerequisiteIT' \
  --tests '*PasswordPolicyTest' --tests 'AuthorizationMatrixIT' --tests 'DatabaseRoleIT' \
  --tests '*ArchitectureTest'
cd frontend && npm test -- organisation Layout && npx playwright test e2e/us25* e2e/us26* && npm run e2e:setup  # leere Instanz: us12 mit Anlage der Organisation
```

Erwartet: alle grün.

## Von Hand: neue Instanz (US1)

1. Stack mit leerer Datenbank und **ohne** Profil `local` starten (sonst legt `localDev` die
   Testorganisation an), Einrichtungscode mit dem Wartungswerkzeug erzeugen (002 US5) und den
   ersten Administrator anlegen.
2. Anmeldeseite zeigt nur „VERA next“ (US2 Szenario 4).
3. Verwaltung öffnen: „Organisation“ steht zuerst und ist markiert. Unter „Einladungen“ ist das
   Erzeugen gesperrt; `POST /api/admin/invitations` antwortet `409 ORGANISATION_MISSING`.
4. Organisation anlegen (Name „Versicherungsverein für Brandfälle Buchheim“, Kurzname
   „Brandversicherung“, Kontakt mit E-Mail). Bei mehr als 5 Minuten seit der Anmeldung wird
   zuerst eine erneute Anmeldung verlangt.
5. Einladungscode erzeugen: gelingt. Sicherheitsereignis `ORGANISATION_CREATED` und
   Verlaufseintrag `CREATED` sind vorhanden.

## Von Hand: Anzeige und Änderung (US2, US3)

1. Abmelden: Anmeldeseite, `/konto-anlegen` und `/zugang-zuruecksetzen` zeigen Name und Kontakt.
2. Anmelden: Kopfzeile und Fenstertitel „VERA next – Brandversicherung“.
3. Kurzname auf `<b>Test</b> & "x"` ändern: wird abgewiesen (`<`, `>` nicht erlaubt). Auf
   `Brand & Sturm "Test"` ändern: wird wörtlich angezeigt.
4. In zwei Tabs dieselbe Version bearbeiten, nacheinander speichern: der zweite erhält
   `STALE_VERSION`.
5. Verlauf zeigt alte und neue Werte; `security_events` enthält nur `ORGANISATION_CHANGED` mit
   `kind`, keine Werte.

## Von Hand: Passwort (US4)

Konto mit Einladungscode anlegen und Passwort `Brandversicherung-2026!x` wählen: abgewiesen.
Nach der Änderung aus Schritt 3 ist auch `Sturmwarnung-2026!x` abgewiesen, weil „Sturm“ mindestens
4 Zeichen hat; ein Passwort mit „und“ oder „für“ bleibt erlaubt (Füllwörter, R7).
