# Sicherheitsprüfung 009 – SEPA-Lastschriftdatei

**Stand**: 2026-12-11 · **Anlass**: Constitution I; neue Ausgabe von Bankdaten aller Mandate ·
**Grundlage**: [plan.md §Threat Model](plan.md), [asvs-level2.md](asvs-level2.md) ·
**Durchgeführt**: vom Assistenten bei der Umsetzung; Bestätigung durch einen menschlichen Prüfer
steht aus.

Die im Plan genannten Testklassen sind in `ContributionIT` zusammengefasst; die Tabelle nennt die
tatsächlichen Nachweise.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|---|---|---|---|
| T-C1 | Unbefugter erzeugt Datei oder sieht Liste | `SecurityConfiguration`: `/api/contribution/**` nur `DIRECT_DEBIT`; `Actor.currentDirectDebit` prüft erneut | `AuthorizationMatrixIT`, `RoleManagementIT`, `ContributionIT` „nur die Rolle …“ | erfüllt |
| T-C2 | Übernommenes Admin-Konto lenkt Beiträge um | erneute Anmeldung, Verlauf, Ereignis `CREDITOR`, `creditorVersion`; Erzeugung gesperrt bis Bestätigung durch andere Person; Punkt in der Verwaltungsnavigation | `ContributionIT` „Vier Augen …“, `AdminNav.test.tsx`, E2E `us31` | erfüllt, Restrisiko unten |
| T-C3 | Datei bleibt liegen | Antwort direkt aus dem Speicher; `contribution_runs` ohne Inhalt; `no-store` | `ContributionIT` | erfüllt |
| T-C4 | Session-Übernahme erzeugt Datei | `RecentReauthentication` vor `create` | `ContributionIT` (403 ohne erneute Anmeldung) | erfüllt |
| T-C5 | XML-Injektion über Namen | `Pain008Writer` mit StAX; `SepaText` | `SepaTextTest`, `Pain008WriterTest` (XSD), `ContributionIT` (XSD) | erfüllt |
| T-C6 | Falsche Beträge | Ganzzahlen in Cent, Aufrundung auf 1.000 €, Rundung auf Cent | `ContributionAmountTest`, `ContributionIT`, E2E `us31` (150,60 €) | erfüllt |
| T-C7 | Doppelter Einzug | `REPEAT_NOT_CONFIRMED` ohne Bestätigung; Warnung in der Vorschau | `ContributionIT`, `ContributionPage.test.tsx` | erfüllt |
| T-C8 | Daten im Log | Ereignisse nur mit erlaubten Schlüsseln/Werten (`SecurityEvent`), `toString` von `Creditor`/`CreditorInput` maskiert | `ContributionIT` (Ereignis ohne IBAN und Namen) | erfüllt |
| T-C9 | CSRF auf Erzeugung | bestehender CSRF-Schutz; `apiDownload` sendet Token | `AuthorizationMatrixIT` (CSRF über alle Operationen) | erfüllt |
| T-C10 | Manipulierte Einstellungen | `ContributionSettingsValidation` (Positivliste, Längen, SEPA-Zeichensatz, Prüfziffer) | `ContributionSettingsValidationTest`, `ContributionIT` | erfüllt |

## Restrisiken

- Zwei zusammenwirkende oder übernommene Konten (Administrator und Lastschrift) können das
  Zielkonto ändern und bestätigen. Das bleibt im Verlauf und in den Sicherheitsereignissen
  sichtbar; die Bank zeigt das Gutschriftkonto beim Einreichen an.
- Die heruntergeladene Datei liegt auf dem Gerät der Person in deren Verantwortung, ebenso die
  gedruckte Liste.
- Die Gültigkeit der Versionen pflegen Administratoren nach Angaben der Bank; eine falsche Angabe
  führt höchstens zur Abweisung der Datei durch die Bank.
