# Modul `trustedperson`

Die eigenen Angaben einer Vertrauensperson (Feature 023; ADR 0023; specs/023-vertrauensperson-daten):
Name und Telefon (Pflicht), Mobil, E-Mail, Anschrift und Bankverbindung für die Einhebegebühr
(freiwillig). Nur die angemeldete Vertrauensperson liest und ändert sie.

**Nutzt**: `identity.RecentReauthentication` (erneute Anmeldung bei der Bankverbindung) und setzt
den Port `identity.AccountContactSource` um (Name und Telefon für die Kontenübersicht);
`protection.DataProtector`; `audit.ChangeLog`, `audit.ChangeLogExport`, `audit.ChangeLogMaintenance`,
`audit.SecurityEventLog`; `banking.IbanRules`; `shared` (`UsageLimiter`, Fehlerklassen).

**Veröffentlicht**: `TrustedPersonContact` (`contact`, `complete`) und `TrustedPersonLine` für
`mandate`; Ereignis `TrustedPersonDetailsCompleted`; `TrustedPersonKeyMaintenance` für das
Wartungswerkzeug.

**Eigene Daten**: `trusted_person_details`, ein Dokument je Konto (`_id` = Konto-ID): `version`,
`complete`, `dataKey` (eigener Datenschlüssel), `content` (Angaben als JSON, verschlüsselt mit
Kontext `TRUSTED_PERSON_DETAILS` + Konto-ID), `updatedAt`. Datenbankrolle der Anwendung ohne
Löschen. Der Verlauf steht im Änderungsprotokoll (`subjectType` `TRUSTED_PERSON`), die IBAN dort
gekürzt.

**Regeln**: Endpunkte unter `/api/trusted-person/details` nehmen keine Konto-ID an. Prüfung nach
den Feldregeln des Mandats, Feldfehler statt Korrektur; IBAN in Vierergruppen ist ein erlaubtes
Eingabeformat. Jede Änderung der Bankverbindung verlangt eine erneute Anmeldung und erzeugt
`TRUSTED_PERSON_BANK_ACCOUNT_CHANGED` (nur die Art). Höchstens 60 Speichervorgänge je Stunde
(`TRUSTED_PERSON_DETAILS_SAVE`, fest). Nicht entschlüsselbare Angaben werden nie gezeigt, erzeugen
`TRUSTED_PERSON_DETAILS_UNREADABLE` und zählen als unvollständig. `LocalTrustedPersonSeeder`
(nur Profil `local`) gibt den Testkonten Name und Telefon, außer `e2e.95`.

**Druck- und PDF-Profile** (Feature 036, ADR 0033): `OutputProfiles.require(Art, Kennung)` liefert `mandate`
ein Profil der angemeldeten Person (`OutputProfile` mit `OutputPart`, `OutputDocument`, `OutputKind`).
Vorgegebene Profile stehen in `PredefinedProfiles`; gespeichert werden nur eigene Profile, Favoriten und
die vorgegebenen mit Leerseiten, unverschlüsselt in `trusted_person_output_profiles` (ein Dokument je
Konto mit `version`, ohne Löschen). `GET` und `PUT /api/trusted-person/output-profiles` nehmen keine
Konto-ID an; höchstens 60 Speichervorgänge je Stunde (`OUTPUT_PROFILES_SAVE`, fest). Profile haben keinen
Verlauf und lösen kein Ereignis aus. `OutputDocument` nennt seit 041 auch die fünf Anlagen zum Antrag;
gespeicherte Profile ändern sich dadurch nicht.

**Tests**: `OutputProfilesIT`, `OutputProfilesValidationTest`, `PredefinedProfilesTest`, `TrustedPersonDetailsValidationTest`, `TrustedPersonDetailsIT`, `DetailsKeyMaintenanceIT`,
`TrustedPersonModuleTest`, `StoredDataEncryptionIT`, `AuthorizationMatrixIT`, `AccountOverviewIT`.
