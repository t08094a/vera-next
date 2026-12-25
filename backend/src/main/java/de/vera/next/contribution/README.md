# Modul `contribution`

SEPA-Lastschriftdatei (pain.008, CORE, wiederkehrend) für den Jahresbeitrag (Feature 009; ADR 0014;
specs/009-sepa-einzug). Wer die Rolle `DIRECT_DEBIT` („Lastschrift“) hat, wählt Wirtschaftsjahr,
Version der Datei und Fälligkeitstag, sieht eine Vorschau mit der Liste der Mandate ohne
Lastschrift und lädt die Datei herunter. Administratoren pflegen Gläubigerdaten, Beginn des
Wirtschaftsjahres, Verwendungszweck, Prämiensätze und die Gültigkeit der Versionen.

**Nutzt**: `mandate.ContributionMandates` (laufende Mandate an einem Tag, nur für dieses Modul),
`banking` (IBAN-Prüfung der Gläubiger-IBAN), `identity.RecentReauthentication`,
`audit.SecurityEventLog`, `shared`. Kein anderes Modul nutzt `contribution`
(`ContributionModuleTest`, `ModuleStructureTest`).

**Veröffentlicht**: nichts.

**Eigene Daten**:

- `contribution_settings`: ein Dokument `_id: "settings"` mit `version`, `creditorVersion`,
  bisherigem Gläubiger und letzter Änderung; vor dem ersten Speichern gelten die Vorgaben
  (`ContributionSettings.defaults`, ohne Gläubiger und Prämiensatz).
- `contribution_history`: Verlauf mit altem und neuem Stand je Gruppe, IBAN maskiert, nur
  anhängen, TTL 731 Tage.
- `contribution_reviews`: je Person die zuletzt geprüfte `creditorVersion` (vier Augen, R7).
- `contribution_runs`: je erzeugter Datei Zeitpunkt, Person, Version, Fälligkeit, Anzahl, Summe,
  Prämiensatz und SHA-256, nur anhängen, TTL drei Jahre. Die Datei selbst wird nie gespeichert.

Die Indizes legt nur die Webanwendung an (`ContributionIndexes`); der Löschprozess hat keine Rechte
auf diese Sammlungen.

**Pakete**:

- `internal`: Rechenbausteine ohne Datenbank (`ContributionAmount`, `SepaText`,
  `CollectionDates` mit TARGET2-Feiertagen, `CreditorId`, `FiscalYear`, `PremiumRate`,
  `ReductionCutoff`, `FormatVersion`, `Pain008Writer` mit StAX), Einstellungen (`ContributionSettings`,
  `ContributionSettingsInput`, `ContributionSettingsValidation`, `ContributionSettingsService`,
  `ContributionStore`, `ContributionHistory`, `CreditorReviews`, `CutoffDirectory` für den Hinweis
  beim Abschluss einer Version) und Erzeugung
  (`ContributionService`, `ContributionRuns`, `CollectionResult`).
- `internal.web`: `ContributionController` (`/api/contribution`, Rolle `DIRECT_DEBIT`) und
  `AdminContributionController` (`/api/admin/contribution`, Rolle `ADMINISTRATOR`).

**Sicherheitsereignisse**: `CONTRIBUTION_SETTINGS_CHANGED` (Art `CREDITOR` oder `SETTINGS`),
`CREDITOR_CHANGE_CONFIRMED`, `CONTRIBUTION_PREVIEWED`, `CONTRIBUTION_FILE_CREATED` (Version,
Anzahl, Zeitraum, SHA-256), `CONTRIBUTION_REJECTED` (Grund). Keine Namen, IBANs oder Beträge.
