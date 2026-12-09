# Sicherheitsprüfung 006 – Organisation

**Stand**: 2026-12-09 · **Anlass**: Constitution I, neuer Endpunkt ohne Anmeldung
(`GET /api/organisation`), neue Zugriffsregel `/api/admin/organisation/**`, neue Bedingung für
Einladungscodes, Änderung der Passwortregel · **Grundlage**: [plan.md §Threat Model](plan.md),
[asvs-level2.md](asvs-level2.md) · **Durchgeführt**: vom Assistenten bei der Umsetzung (tasks.md
T046); Bestätigung durch einen menschlichen Prüfer steht aus.

## Vorgehen

Für jede Bedrohung des Threat Models wurde der Code der Maßnahme gelesen und geprüft, ob der
nachweisende Test die Maßnahme tatsächlich erzwingt. Gefundene Lücken wurden behoben und mit
einem Test belegt.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|---|---|---|---|
| T-O1 | Übernommenes Administratorkonto ändert den Kontakt | `OrganisationService.requireReauthentication` vor Anlage und Änderung (5 Minuten); Verlauf mit alten und neuen Werten und `ORGANISATION_CHANGED` in derselben Transaktion; „zuletzt geändert am … von …“ auf der Seite; Hinweis an alle anderen Administratoren in der Verwaltung bis zur Bestätigung der Prüfung (`OrganisationReviews`, `POST /api/admin/organisation/review`) | `OrganisationIT.needsRenewedLogin`, `changesWithHistory`, `otherAdministratorsReviewChanges`; `AdminNav.test.tsx`, `OrganisationPage.test.tsx` | erfüllt; R-19 abgemildert |
| T-O2 | Gespeichertes XSS | Positivliste `OrganisationValidation.TEXT` ohne `<` `>`; React gibt nur Text aus, kein `dangerouslySetInnerHTML`; `mailtoHref`/`telHref` prüfen erneut mit denselben Mustern wie der Server und verwerfen sonst den Link | `OrganisationInputTest.refusesDangerousCharacters`, `OrganisationText.test.tsx` (Markup wörtlich, `javascript:` nicht verlinkt), E2E `us26` | erfüllt |
| T-O3 | Richtungssteuer- und unsichtbare Zeichen | Positivliste lässt nur Buchstaben, Ziffern, Leerzeichen und genannte Satzzeichen zu; NFC vor der Prüfung | `OrganisationInputTest.refusesBidirectionalControls`, `refusesDangerousCharacters` (U+200B, U+E000, U+0000) | erfüllt |
| T-O4 | Unberechtigte ändern die Organisation | `/api/admin/**` nur `ADMINISTRATOR` mit beiden Faktoren (Filterkette); `Administrator.current()` prüft bei Anlage und Änderung die Rolle zusätzlich | `AuthorizationMatrixIT`, `OrganisationIT.onlyAdministrators` | erfüllt |
| T-O5 | CSRF | CSRF-Token und `SameSite=Strict` wie 001; POST und PUT sind Teil der CSRF-Prüfung aller Operationen | `AuthorizationMatrixIT.csrf` | erfüllt |
| T-O6 | Öffentlicher Endpunkt verrät zu viel | `OrganisationViews.publicView` baut die Antwort nur aus Name, Kurzname und Kontakt; `no-cache` | `OrganisationIT.publicDetails`, E2E `us25` (genau drei Schlüssel) | erfüllt |
| T-O7 | Verlorene Änderung, zweite Organisation | feste `_id`, Einfügen scheitert am eindeutigen Schlüssel; Änderung nur mit `version`-Bedingung; vorübergehende Transaktionsfehler werden bis zu fünfmal wiederholt, dann neu geprüft | `OrganisationIT.createsOnce`, `staleVersion` (vier gleichzeitige Änderungen: genau eine gelingt) | erfüllt |
| T-O8 | Werte in Ereignissen oder Logs | Ereignis nur mit `kind` (Feldgruppen) und Verlaufs-ID; `OrganisationInput.toString` verbirgt Werte; Validierungsfehler ohne Werte | `OrganisationIT.changesWithHistory` (Log über `CapturedOutput`, `security_events`), `OrganisationInputTest.hidesValuesInToString` | erfüllt |
| T-O9 | Einladungscodes ohne Organisation | `InvitationService.create` prüft `InvitationPrerequisite` vor allen anderen Schritten, schreibt `ACCESS_DENIED` mit Grund und erzeugt keinen Code | `OrganisationIT.invitationsNeedTheOrganisation`, E2E `us12` (409 über die Schnittstelle, Schaltfläche gesperrt) | erfüllt |
| T-O10 | Organisation über Konfiguration in Produktion | kein Konfigurationsweg; `LocalOrganisationSeeder` nur im Quellsatz `localDev`, Profil `local`; Produktionsartefakt ohne `localDev` (bestehende Startprüfung) | `StartupSafetyTest` (bestehend), Prüfung im Code | erfüllt |
| T-O11 | Fehlende Port-Umsetzung hebt die Sperre auf | Rückfall `() -> true` nur, wenn keine Bean existiert; in der Anwendung kommt sie aus `organisation` | `OrganisationIT.portsComeFromOrganisation`, `OrganisationModuleTest` | erfüllt |
| T-O12 | Viele Aufrufe des öffentlichen Endpunkts | ein Zugriff per ID auf ein kleines Dokument; Begrenzung am Rand der Plattform (P-01) | – (Betrieb) | erfüllt im Rahmen des Plans |

## Bei der Prüfung und Umsetzung gefundene Lücken (behoben)

1. **Löschprozess startete nicht.** `OrganisationIndexes` legte die Indizes in jedem Prozess an,
   auch im Löschprozess, dessen Datenbankrolle `veraRetention` keine Rechte auf
   `organisation_history` hat. Die Indizes entstehen jetzt nur in der Webanwendung
   (`@ConditionalOnWebApplication`, wie `ExportIndexes`); `RetentionProcessIT` und die übrigen
   Tests des Löschlaufs sind wieder grün.
2. **Gleichzeitige Änderungen endeten mit 500.** Ein Schreibkonflikt der Transaktion wurde nicht
   wiederholt. `OrganisationService` wiederholt jetzt vorübergehende Transaktionsfehler; die
   Versionsbedingung entscheidet danach (`staleVersion`).
3. **Tiefer Link auf `/verwaltung/organisation` lieferte 404.** Die Route fehlte in
   `FrontendRoutes`; ergänzt und in `HttpSurfaceIT` geprüft.

## Offene Punkte

- Kein eigener Test mit Fehlerinjektion beim Schreiben des Sicherheitsereignisses (tasks.md
  T012). Dokument, Verlauf und Ereignis stehen in einer Transaktion; das Verhalten bei einem
  Fehler des Ereignisprotokolls ist durch die bestehenden Tests aus 001 belegt, nicht eigens für
  die Organisation.
- R-19: auf Entscheidung von Jochen (2026-12-09) durch den Hinweis an die anderen Administratoren abgemildert; der Hinweis wirkt erst beim nächsten Besuch der Verwaltung.
