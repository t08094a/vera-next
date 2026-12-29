# Modul `contribution`

SEPA-Lastschriftdatei (pain.008, CORE, wiederkehrend) für den Jahresbeitrag (Features 009, 027 und 034;
ADR 0014 und 0027; specs/009-sepa-einzug, specs/027-beitragsregel-stichtag,
specs/034-warnung-wirtschaftsjahr). Wer die Rolle `DIRECT_DEBIT`
(„Lastschrift“) hat, wählt den Bezugstag, Version der Datei und Fälligkeitstag, sieht eine Vorschau mit
den Listen der Mandate ohne Lastschrift und mit höherer beitragsrelevanter Summe und lädt die Datei
herunter. Das Wirtschaftsjahr folgt aus dem Bezugstag. Administratoren pflegen Gläubigerdaten, Beginn
des Wirtschaftsjahres, Verwendungszweck, Prämiensätze, Stichtage für Reduzierungen und die Gültigkeit
der Versionen.

**Beitragsregel** (027): Es zählt der höhere Wert aus der Gesamtsumme am Bezugstag und am Stichtag
(`ContributionBasis`), aufgerundet auf volle 1.000 €, mal Prämiensatz (`ContributionAmount`).

**Weitere Datei** (034): Vor jeder Datei, deren Wirtschaftsjahr sich mit dem gewählten überschneidet, warnt
die Vorschau, und die Erzeugung verlangt eine Bestätigung (`ContributionRuns.overlapping`), auch nach einer
Umstellung des Wirtschaftsjahres. Die Liste der erzeugten Dateien und die Rückfrage beim Ändern der
Einstellungen richten sich nach dem genauen Jahr (`ContributionRuns.of`).

**Nutzt**: `mandate.ContributionMandates` (laufende Mandate an einem Tag, nur für dieses Modul),
`banking` (IBAN-Prüfung der Gläubiger-IBAN), `identity.RecentReauthentication`,
`audit.SecurityEventLog`, `shared`. Kein anderes Modul nutzt `contribution`
(`ContributionModuleTest`, `ModuleStructureTest`).

**Veröffentlicht**: nichts; `CutoffDirectory` implementiert `mandate.ContributionCutoffs`.

**Eigene Daten**:

- `contribution_settings`: ein Dokument `_id: "settings"` mit `version`, `creditorVersion`,
  bisherigem Gläubiger und letzter Änderung; vor dem ersten Speichern gelten die Vorgaben
  (`ContributionSettings.defaults`, ohne Gläubiger und Prämiensatz).
- `contribution_history`: Verlauf mit altem und neuem Stand je Gruppe, IBAN maskiert, nur
  anhängen, TTL 731 Tage.
- `contribution_reviews`: je Person die zuletzt geprüfte `creditorVersion` (vier Augen, R7).
- `contribution_runs`: je erzeugter Datei Zeitpunkt, Person, Version, Fälligkeit, Anzahl, Summe,
  Prämiensatz, SHA-256, seit 027 Bezugstag, Stichtag und Zahl der abweichenden und archivierten
  Mandate, nur anhängen, TTL drei Jahre. Die Datei selbst wird nie gespeichert.

Die Indizes legt nur die Webanwendung an (`ContributionIndexes`); der Löschprozess hat keine Rechte
auf diese Sammlungen.

**Pakete**:

- `internal`: Rechenbausteine ohne Datenbank (`ContributionAmount`, `ContributionBasis`, `SepaText`,
  `CollectionDates` mit TARGET2-Feiertagen, `CreditorId`, `FiscalYear`, `PremiumRate`,
  `ReductionCutoff`, `FormatVersion`, `Pain008Writer` mit StAX), Einstellungen (`ContributionSettings`,
  `ContributionSettingsInput`, `ContributionSettingsValidation`, `ContributionSettingsService`,
  `ContributionStore`, `ContributionHistory`, `CreditorReviews`, `CutoffDirectory` für den Hinweis
  beim Abschluss einer Version) und Erzeugung
  (`ContributionService`, `CollectionCalculator`, `ContributionEvents`, `ContributionRuns`,
  `CollectionResult`).
- `internal.web`: `ContributionController` (`/api/contribution`, Rolle `DIRECT_DEBIT`) und
  `AdminContributionController` (`/api/admin/contribution`, Rolle `ADMINISTRATOR`).

**Sicherheitsereignisse**: `CONTRIBUTION_SETTINGS_CHANGED` (Art `CREDITOR` oder `SETTINGS`),
`CREDITOR_CHANGE_CONFIRMED`, `CONTRIBUTION_PREVIEWED`, `CONTRIBUTION_FILE_CREATED` (Version,
Anzahl, Zeitraum, SHA-256), `CONTRIBUTION_REJECTED` (Grund); seit 027 mit Bezugstag, Stichtag und Zahl
der abweichenden und archivierten Mandate. Keine Namen, IBANs oder Beträge.

## Ergänzung Feature 041

`CreditorDirectory` setzt den Port `annex.AnnexCreditor` um: Name und Gläubiger-ID für das SEPA-Lastschriftmandat,
leer, solange der Beitragseinzug nicht eingerichtet ist. IBAN und BIC des Vereins gibt der Port nicht heraus.

**Tests**: `SepaMandateIT`, `ContributionModuleTest`.

## Ergänzung Feature 042

`CollectionCalculator` übernimmt Name, Anschrift, Konto und Unterschriftsdatum so, wie `mandate` sie je Zahler liefert, und
entscheidet nie selbst, wer zahlt. Nach einer Kündigung des Erwerbers ist ein Mandat auch dann mit vollem Jahresbeitrag enthalten,
wenn sein Vertrag im Wirtschaftsjahr vor dem Bezugstag endete (042 FR-013 bis FR-015).

**Tests zusätzlich**: `ContributionPayerIT`.

## Ergänzung Feature 045

Ein gekündigtes Mandat, das spätestens am Stichtag auf 0,00 € gesetzt war, liefert `mandate` für dieses Wirtschaftsjahr nicht; es steht
weder in der Datei noch auf der Liste. Hier gibt es dafür keine eigene Regel (045 FR-010 bis FR-012).

**Tests zusätzlich**: `ContributionZeroVersionIT`.
