# Modul `identity`

Konten, Anmeldung mit Passwort und Passkey, Erstanmeldung, Wartezeiten, bekannte Geräte,
Ersatzcodes, Sitzungen, Zugangsverwaltung und Zugriffsregeln (US1, US6; FR-001 bis FR-008,
FR-038, FR-039, FR-049 bis FR-055, FR-062; ADR 0003, ADR 0004).

**Veröffentlicht**: `AccountProvisioning` (nur Testdaten und Tests), `SessionTermination`
(nur Wartungswerkzeug).

**Daten**: `accounts`, `passkeys`, `login_throttles`, `known_devices`, `sessions`.

**Endpunkte**: `/api/auth/**`, `/api/account/**`, `/webauthn/**`, `/login/webauthn`
(contracts/openapi.yaml). Die Filterkette erlaubt jede Anfrage nur im passenden Anmeldeschritt
und jede andere `/api/**`-Anfrage nur mit beiden Faktoren und der Rolle `TRUSTED_PERSON`.

**Regeln**: neutrale Fehlermeldungen, Argon2id, Prüfung kompromittierter Passwörter mit sicherem
Scheitern, Wartezeiten je bekanntem Gerät bzw. für alle unbekannten, 15 Minuten Inaktivität und
8 Stunden Höchstdauer, erneute Anmeldung vor Änderungen am Zugang.

**Tests**: `LoginIT`, `InitialSetupIT`, `SessionLifetimeIT`, `AccountManagementIT`,
`PasswordPolicyTest`, `PwnedPasswordCheckerTest`, `LoginThrottleTest`, `IdentityModuleTest`,
`AuthorizationMatrixIT`.

## Ergänzung Feature 002 (Kontofreigabe)

Kontoanlage mit Einladungs- oder Einrichtungscode, Freigabe durch Administratoren,
Rollenmenge (Vertrauensperson, Administrator) und Ersteinrichtung (specs/002-kontofreigabe,
ADR 0008).

**Veröffentlicht zusätzlich**: `AccountRole`, `SetupCodes` (nur Wartungswerkzeug);
`AccountProvisioning` mit Rollen sowie `grantRole`/`revokeRole` (Notweg des Betreibers).

**Daten zusätzlich**: `invitations`, `invitation_counter`, `invitation_attempts`; neue Felder in
`accounts` (`roles`, Freigabe- und Ablehnungsdaten, `registrationExpiresAt`, `purgeAt`) und
`passkeys.pendingUntil`.

**Pakete**: `internal.invitation` (Codes, Wartezeiten, Obergrenze, Verwaltung der Codes),
`internal.registration` (Kontoanlage, Freigabe, Rollen, Ablaufjob).

**Endpunkte zusätzlich**: `/api/registration/**`, `/api/admin/invitations/**`,
`/api/admin/pending-accounts/**`, `/api/admin/accounts/**`. Die Filterkette erlaubt
`/api/account/**` auch wartenden Konten, `/api/admin/**` nur Administratoren und übrige
`/api/**` nur Vertrauenspersonen, jeweils mit beiden Faktoren; Rollen werden bei jeder Anfrage
aus `accounts` gelesen.

**Regeln zusätzlich**: Codes nur als HMAC mit `VERA_INVITATION_KEY`; neutrale Antworten;
Wartezeit je Browser und Obergrenze von 100 falschen Codes je Stunde; erneute Anmeldung vor
Code erzeugen, Freischalten und Rollen ändern; letzter Administrator geschützt.

**Tests zusätzlich**: `InvitationIT`, `RegistrationIT`, `RegistrationConcurrencyIT`,
`InvitationThrottleIT`, `RegistrationMarkerLeakIT`, `FirstAdministratorSetupIT`, `ApprovalIT`,
`RegistrationExpiryJobIT`, `AwaitingApprovalIT`, `RoleManagementIT`, `AccountProvisioningIT`,
`RoleMigrationIT`, `InvitationCodesTest`, `InvitationRepositoryIT`, `AccountStateTest`.
