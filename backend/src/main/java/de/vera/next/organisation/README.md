# Modul `organisation`

Die eine Organisation der Instanz: Anlage und Änderung durch Administratoren, öffentlicher Name
und Kontakt für Fragen zum Zugang, Änderungsverlauf (Feature 006; ADR 0012;
specs/006-organisation). Dazu die Umsatzsteuersätze für die Vorschau optierender Mandate, die
Administratoren pflegen (Feature 008, FR-012, FR-013, research R9).

**Nutzt**: `identity.RecentReauthentication` und die Ports `identity.InvitationPrerequisite`
und `identity.ContextWordSource`, die es umsetzt; `audit.SecurityEventLog`; `shared`
(`AuthenticatedUser`, Fehlerklassen, `TransactionRetries`, `CorrelationIds`). `identity` kennt dieses
Modul nicht.

**Veröffentlicht**: `OrganisationDirectory` (`current()`), `PublicOrganisation`, `AccessContact`,
`TodayVatRates`, `ClearanceCostLimit` (Höchstanteil der Aufräumungskosten, 013).

**Eigene Daten**: `organisation` (ein Dokument mit fester `_id: "organisation"` und `version`;
dazu das Dokument `_id: "vat_rates"` mit Satzarten und ihren Zeiträumen, `version` und letzter
Änderung, das erst die erste Änderung anlegt, vorher gelten `VatRateKind.LEGAL_DEFAULTS` mit
Version 0; ebenso das Dokument `_id: "sum_limits"` mit dem Höchstanteil der
Aufräumungskosten, Vorgabe 15 % mit Version 0, Verlaufsfeld `CLEARANCE_LIMIT`, 013),
`organisation_history` (nur anhängen, alte und neue Werte, TTL 731 Tage auf `expiresAt`, Index
auf `occurredAt`), `organisation_reviews` (je Administrator die zuletzt bestätigte Version, für
den Hinweis nach Änderungen, R-19). Die Indizes legt nur die Webanwendung an; der Löschprozess hat keine Rechte
auf diese Sammlungen.

**Pakete**:

- `internal`: `OrganisationService` (Anlage und Änderung in einer Transaktion aus Dokument,
  Verlauf und Ereignis, mit Wiederholung bei vorübergehenden Transaktionsfehlern),
  `OrganisationValidation` und `OrganisationInput` (Positivliste, NFC, Fehler je Feld ohne Wert),
  `OrganisationStore` (Lesen, setzt `OrganisationDirectory` um), `OrganisationHistory`,
  `VatRateKind`, `VatRatePeriod`, `VatRate` (heute gültiger Satz), `VatRatesInput` und
  `VatRateValidation` (Umsatzsteuersätze mit Zeiträumen, Positivliste, keine Überschneidung),
  `OrganisationPresence` (`InvitationPrerequisite`), `OrganisationReviews` (Hinweis an die anderen
  Administratoren nach einer Änderung, R-19), `ContextWords` (`ContextWordSource`, mit
  `organisation/filler-words.txt`), `OrganisationIndexes`, `Administrator`.
- `internal.web`: `OrganisationController` (`GET /api/organisation`, ohne Anmeldung, 204 ohne
  Organisation, `Cache-Control: no-cache`; `GET /api/organisation/vat-rates` für angemeldete
  Vertrauenspersonen und Administratoren), `AdminOrganisationController`
  (`/api/admin/organisation`, `/history`, `/review`, `/vat-rates`), `OrganisationViews`.
- Quellsatz `localDev`: `LocalOrganisationSeeder` legt im Profil `local` eine Testorganisation
  an, außer mit `VERA_SEED=none`.

**Regeln**: genau eine Organisation (`ORGANISATION_EXISTS`); erneute Anmeldung innerhalb
5 Minuten; Änderung nur mit der gelesenen Version (`STALE_VERSION`); Änderung ohne Unterschied
schreibt nichts; Ereignisse `ORGANISATION_CREATED`/`ORGANISATION_CHANGED` nur mit Feldgruppen und
der ID des Verlaufseintrags, nie mit Werten; Werte nie im Log. Die öffentlichen Angaben und die
Kontextwörter werden bei jedem Aufruf aus der Datenbank gelesen, damit eine Änderung sofort und
auf allen Instanzen gilt.

**Tests**: `OrganisationIT`, `VatRatesIT`, `VatRateValidationTest`, `OrganisationModuleTest`, `OrganisationInputTest`,
`ContextWordsTest`; außerdem `AuthorizationMatrixIT`, `DatabaseRoleIT`, `SecurityEventLogIT`,
`PasswordPolicyTest`, `HttpSurfaceIT`.

## Ergänzung Feature 010

**Veröffentlicht zusätzlich**: `TodayVatRates` (heute gültige Umsatzsteuersätze), genutzt von
`mandate` zur Prüfung des Satzes, mit dem Positionsbeträge beim Wechsel auf optierend
umgerechnet werden (010 FR-030).

## Ergänzung Feature 019

**Veröffentlicht zusätzlich**: `SingleItemRules` (`validOn(day)`, `today()`) und
`SingleItemRuleValues` (Wertgrenze, Anteil außerhalb, Abschreibung je Kalenderjahr, Untergrenze;
`DEFAULT` 50.000 € / 50 % / 10 % / 50.000 €), genutzt von `mandate` für die Prüfung der
Einzelstücke und die Abschreibungspläne (019 FR-011, FR-014).

**Eigene Daten zusätzlich**: Dokument `_id: "single_item_rules"` in `organisation` mit den
Zeiträumen (lückenlos ab 01.01.1900, der letzte offen), `version` und letzter Änderung; erst die
erste Änderung legt es an, vorher gilt die Voreinstellung mit Version 0. Verlaufsfeld
`SINGLE_ITEM_RULES`.

**Klassen**: `SingleItemRulesPeriod`, `SingleItemRulesInput`, `SingleItemRulesValidation`,
`SingleItemRulesService`; Endpunkte `GET /api/organisation/single-item-rules` (heute gültige
Fassung) und `GET`/`PUT /api/admin/organisation/single-item-rules`.

**Tests**: `SingleItemRulesPeriodTest`, `SingleItemRulesValidationTest`, `SingleItemRulesIT`.

## Ergänzung Feature 021

Briefkopf und feste Texte des Versicherungsscheins (021 FR-011, FR-018): Dokument `letterhead` in
`organisation`, `LetterheadValidation`, `OrganisationService.changeLetterhead` (erneute Anmeldung,
Version, Verlauf `LETTERHEAD`/`DOCUMENT_TEXTS` ohne Werte, Sicherheitsereignis), veröffentlicht als
`Letterhead`/`LetterheadValues`; Endpunkte `GET`/`PUT /api/admin/organisation/letterhead`. Neue
Prüfgrenze `tractorValueLimit` (Verlauf `TRACTOR_VALUE_LIMIT`), veröffentlicht über `VersionRules`.

**Tests**: `LetterheadIT`, `SumLimitsIT`, `ClearanceLimitValidationTest`.

## Ergänzung Feature 022

Logos der Organisation (specs/022-organisation-logo, ADR 0022): Dokumente `logo_program`,
`logo_certificate` (Typ, Inhalt, Abmessungen, Größe, SHA-256, Version, letzte Änderung) und
`logo_settings` (Höchstgröße, Vorgabe 1.000.000 Byte mit Version 0) in `organisation`.
`internal.logo` prüft Dateien (`LogoChecks`: Größe, Typ am Inhalt; `PngLogoCheck` schreibt neu,
`SvgLogoCheck` mit Positivliste und Probezeichnung durch JSVG; feste Grenzen in `LogoLimits`).
`LogoService` prüft, speichert und entfernt mit erneuter Anmeldung, Version, Verlauf
(`PROGRAM_LOGO`, `CERTIFICATE_LOGO`, `LOGO_MAX_BYTES`, Werte nur Typ/Größe/Prüfsumme),
Sicherheitsereignis und Nutzungsgrenze `LOGO_UPLOAD`; er setzt den veröffentlichten Port
`OrganisationLogo` um. `OrganisationService` prüft die Passung des Kopfes mit Logo
(`requireLogoFits`, Briefkopf und Name mit gespeichertem Logo) und zeigt im Probedokument das
ausgewählte Logo. Die Oberfläche zeigt das Probedokument in der Vorschau oder lädt es herunter (032
FR-002), beides mit demselben Endpunkt und nur für Administratoren. Endpunkte:
`GET /api/organisation/logo` (ohne Anmeldung, nur Bild), `programLogo` in `GET /api/organisation`,
`LogoController` unter `/api/admin/organisation/logos` und `/logo-settings`;
`ReauthenticationAdvice` beantwortet fehlende erneute Anmeldung für beide Verwaltungs-Controller.

**Veröffentlicht zusätzlich**: `OrganisationLogo`, `LogoImage`, `LogoNotDrawableException`;
`CertificateLayout.sample` mit Logo.

**Tests**: `SvgLogoCheckTest`, `PngLogoCheckTest`, `LogoIT`; `AuthorizationMatrixIT`.

## Ergänzung Feature 024

**Veröffentlicht zusätzlich**: Port `LegacyImportSetting` (`enabled()`): wahr nur, wenn ein
Administrator den Import aus dem Altsystem eingeschaltet hat und `vera.legacy-import.key` gesetzt
ist. `LegacyImportSettingService` hält das Dokument `organisation/legacy_import` (Voreinstellung
aus, Version, letzte Änderung), verlangt beim Ändern eine erneute Anmeldung, schreibt den Verlauf
`LEGACY_IMPORT` (an/aus) und das Ereignis `ORGANISATION_CHANGED`; ohne Schlüssel lehnt das
Einschalten mit `KEY_MISSING` ab. Vom Schlüssel liest das Modul nur, ob er gesetzt ist. Endpunkte
`GET`/`PUT /api/admin/organisation/legacy-import` (`LegacyImportSettingController`).

Die Prüfgrenzen (`sum_limits`) enthalten zusätzlich `maxPositions` (Voreinstellung 5000) und
`firstMandateNumber` (Voreinstellung 30000) mit den Verlaufsfeldern `MAX_POSITIONS` und
`FIRST_MANDATE_NUMBER`; `mandate` liest sie über den veröffentlichten Port `MandateLimits`.

**Tests zusätzlich**: `LegacyImportSettingIT`, `AuthorizationMatrixIT`, `ClearanceLimitValidationTest`.

## Ergänzung Feature 033

**Veröffentlicht zusätzlich**: `HandoverRules` (`maxDaysBeforeClosing(day)`), genutzt von `mandate` beim
Abschluss von Version 1.

**Eigene Daten zusätzlich**: Dokument `_id: "handover_rules"` in `organisation` mit Einträgen „ab Tag X
höchstens N Tage“, `version` und letzter Änderung; vorher gilt die Voreinstellung 20 Tage mit Version 0.
Verlaufsfeld `HANDOVER_RULES`.

**Klassen**: `HandoverRulesPeriod`, `HandoverRulesInput`, `HandoverRulesValidation`,
`HandoverRulesService`; `CalendarDays` prüft Kalendertage für alle datierten Einstellungen. Endpunkte
`GET`/`PUT /api/admin/organisation/handover-rules`; `GET /api/organisation/sum-limits` nennt den heute
gültigen Wert als `documentsHandoverDays`.

**Tests**: `HandoverRulesPeriodTest`, `HandoverRulesValidationTest`, `HandoverRulesIT`.

## Ergänzung Feature 038

**Eigene Daten zusätzlich**: Dokument `_id: "faq"` in `organisation` mit der geordneten Liste der häufigen Fragen
(Thema, Frage, Antwort), `version` und letzter Änderung. Vorher gelten die mitgelieferten Fragen aus
`organisation/faq.json` mit Version 0. Verlaufsfeld `FAQ`; der Verlauf nennt nur hinzugefügte, geänderte und entfernte
Fragen, bei geänderter Reihenfolge nur diese.

**Klassen**: `FaqEntry`, `FaqInput`, `FaqValidation`, `FaqDefaults`, `FaqService`, `web.FaqController`. Endpunkte
`GET /api/organisation/faq` (Vertrauenspersonen) und `GET`/`PUT /api/admin/organisation/faq` (Administratoren, Ändern
mit erneuter Anmeldung). Der `FaqService` liest sein Dokument selbst; gespeichert wird über
`OrganisationService.replaceSetting`, damit Stand, Verlauf und Sicherheitsereignis zusammen entstehen.

**Texte**: `faq.json` nennt keine Werte, die Administratoren einstellen, und beschreibt den ausgelieferten Stand von VERA.
Ändert sich ein beschriebener Ablauf, gehört die Antwort dort angepasst. Eine schon geänderte Liste einer Instanz bleibt
davon unberührt.

**Tests**: `FaqValidationTest`, `FaqDefaultsTest`, `FaqIT`.

## Ergänzung Feature 040

**Veröffentlicht zusätzlich**: `SumReviewRules` (`on(day)`) mit `SumReviewRule` (Jahre nach einer Version, Jahre nach
einer Überprüfung ohne Änderung, Abweichung des Erntewerts in Prozent),
genutzt von `mandate` für die Erinnerung an die Überprüfung der Summen.

**Eigene Daten zusätzlich**: Dokument `_id: "review_rules"` in `organisation` mit Einträgen „ab Tag X“ mit diesen drei
Werten, `version` und letzter Änderung; vorher gelten 5 Jahre, 1 Jahr und 20 % mit Version 0. Verlaufsfeld `REVIEW_RULES`.

**Klassen**: `SumReviewRulesPeriod`, `SumReviewRulesInput`, `SumReviewRulesValidation` (je 1 bis 10 Jahre, 5 bis 100 Prozent),
`SumReviewRulesService`. Endpunkte `GET`/`PUT /api/admin/organisation/review-rules`, Ändern mit erneuter Anmeldung.

**Tests**: `SumReviewRulesPeriodTest`, `SumReviewRulesValidationTest`, `SumReviewRulesIT`.

## Ergänzung Feature 042

**Veröffentlicht zusätzlich**: `AcquirerTerminationRules` (Monate für die außerordentliche Kündigung des Erwerbers an einem Tag),
genutzt von `mandate`.

**Eigene Daten zusätzlich**: Dokument `_id: "acquirer_termination_rules"` in `organisation`, aufgebaut wie `handover_rules`, mit 1
bis 12 Monaten. Ohne Dokument gilt 1 Monat, das gesetzliche Mindestmaß (§§ 96, 98 VVG). Verlaufsfeld `ACQUIRER_TERMINATION_RULES`.

**Klassen**: `AcquirerTerminationRulesPeriod`, `AcquirerTerminationRulesInput`, `AcquirerTerminationRulesValidation`,
`AcquirerTerminationRulesService`. Endpunkte `GET`/`PUT /api/admin/organisation/acquirer-termination-rules`, Ändern mit erneuter
Anmeldung.

**Tests**: `AcquirerTerminationRulesPeriodTest`, `AcquirerTerminationRulesValidationTest`, `AcquirerTerminationRulesIT`.

## Ergänzung Feature 043

**Veröffentlicht zusätzlich**: `InsurerLicence` (`number()`), genutzt von `annex` für den Kopf des Informationsblatts.

**Eigene Daten zusätzlich**: Dokument `_id: "licence"` in `organisation` mit der freiwilligen Zulassungsnummer, `version` und letzter
Änderung. Ohne Dokument gibt es keine Nummer und Version 0. Verlaufsfeld `LICENCE_NUMBER`.

**Klassen**: `LicenceNumberService` (setzt `InsurerLicence` um), `LicenceNumberValidation` (Positivliste, höchstens 60 Zeichen),
`web.LicenceNumberController`. Endpunkte `GET`/`PUT /api/admin/organisation/licence`, Ändern mit erneuter Anmeldung; eine leere
Eingabe entfernt die Nummer.

**Tests**: `LicenceNumberIT`, `AuthorizationMatrixIT`.
