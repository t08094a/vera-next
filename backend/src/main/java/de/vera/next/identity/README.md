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

## Ergänzung Feature 003 (Kontoverwaltung)

Sperren, Entsperren und Zurücksetzen von Konten durch Administratoren und den Betreiber,
Neueinrichtung des Zugangs durch die Person mit Rücksetzcode, Kontenübersicht
(specs/003-kontoverwaltung). Das Zurücksetzen mit Startpasswort entfällt; `AccountProvisioning`
mit Startpasswort bleibt nur für Testdaten (`localDev`) und Tests (research R14).

**Veröffentlicht zusätzlich**: `AccountAdministration` (`lock`, `unlock`, `createResetCode`) für
das Wartungswerkzeug; Akteur ist immer `OPERATOR`, ohne Tagesgrenzen.

**Daten zusätzlich**: Felder in `accounts`: `lock` (Zeitpunkt, Akteur, Vermerk), `reset`
(vorläufiges Passwort, neue Ersatzcodes, Frist), `lastLock`, `unlockNoticePending`,
`lastResetAt`; Codes der Art `RESET` in `invitations` (Status `REPLACED` zusätzlich), Zähler
`open_resets`; `passkeys.pendingUntil` auch während einer Neueinrichtung.

**Pakete**: `internal.administration` (Kontenübersicht, Sperren und Entsperren, Rücksetzcodes,
Notweg des Betreibers), `internal.reset` (Einlösen des Codes, neues Passwort, Abbruch);
`internal` (`AccountLocking`, `AccountResets`, `ResetSession`, `ResetCompletion`,
Anmeldeschritte `RESET_PASSWORD` und `RESET_PASSKEY`, Faktor `FACTOR_RESET_CODE`).

**Endpunkte zusätzlich**: `GET /api/admin/accounts` (Kontenübersicht),
`POST /api/admin/accounts/{id}/lock`, `…/unlock`, `…/reset-code`, `…/reset-code/revocation`;
`POST /api/reset/code`, `POST /api/reset/password`, `DELETE /api/reset`;
`POST /api/account/notice/acknowledgement`, `GET /api/account/access-history`.

**Regeln zusätzlich**: Sperren, Entsperren und Rücksetzcodes verlangen eine erneute Anmeldung,
nie für das eigene Konto; je Administrator höchstens 10 Sperren und 10 Rücksetzcodes je
Kalendertag, höchstens 20 offene Rücksetzcodes; immer ein handlungsfähiger Administrator.
Gesperrte und auf ein Zurücksetzen wartende Konten werden erst nach dem zweiten Faktor
abgewiesen (`ACCOUNT_LOCKED`, `RESET_PENDING`), sonst neutrale Antwort. Rücksetzcodes nur als
HMAC, 24 Stunden gültig, ein neuer ersetzt den offenen; falsche Codes teilen Wartezeit und
Obergrenze mit den Einladungscodes. Die neuen Faktoren ersetzen die alten erst beim Abschluss;
Neueinrichtung höchstens 60 Minuten, 15 Minuten ohne Eingabe. Jede Änderung in einer
Transaktion mit ihrem Sicherheitsereignis. Nach dem Entsperren einmaliger Hinweis mit dem
Sperrzeitraum, ohne Vermerk und Administrator.

**Tests zusätzlich**: `AccountOverviewIT`, `AccountLockIT`, `LockedLoginIT`, `MutualLockIT`,
`LockMigrationIT`, `AccountUnlockIT`, `ResetCodeIT`, `ResetIT`, `ResetConcurrencyIT`,
`ResetMarkerLeakIT`, `ResetPendingLoginIT`, `ResetPasskeySpikeIT`, `ResetThrottleIT`,
`SessionLifetimeIT`, `MaintenanceIT`, `ModuleStructureTest`.

## Ergänzung Feature 004

**Veröffentlicht zusätzlich**: `RecentReauthentication` (`bothFactorsWithin5Minutes`), damit
`retention` Löschsperren, Freigaben und Bestätigungen nur nach erneuter Anmeldung annimmt.
`/api/admin/retention/**` steht unter der Regel für `/api/admin/**` (`ADMINISTRATOR`, beide
Faktoren).

## Ergänzung Feature 005

**Veröffentlicht zusätzlich**: `AccountRole.EXPORT` (`ROLE_EXPORT`) und `AccountDirectory`
(`trustedPersons`, `usernames`) mit `DirectoryAccount`, nur für das Modul `export`; liefert nur
ID und Benutzerkennung, nie Faktoren oder Zustände. `/api/exports/**` verlangt beide Faktoren
und die Rolle `EXPORT`. Administratoren vergeben die Rolle, auch sich selbst; am eigenen Konto
ist nur `EXPORT` änderbar, abgewiesene Änderungen protokolliert `ROLE_CHANGE_REJECTED`.

**Tests zusätzlich**: `AccountDirectoryIT`, `RoleManagementIT`, `ExportRoleRevocationIT`.

## Ergänzung Feature 006 (Organisation)

**Veröffentlicht zusätzlich**: die Ports `InvitationPrerequisite` und `ContextWordSource`, die
das Modul `organisation` umsetzt (specs/006-organisation, research R2). `InvitationService`
prüft vor allen anderen Schritten, ob die Organisation angelegt ist (`ORGANISATION_MISSING`,
Ereignis `ACCESS_DENIED` mit Grund); `PasswordPolicy` prüft die Wörter der Organisation bei jeder
Prüfung zusätzlich zur Datei `identity/context-words.txt`, aus der die Organisationswörter
entfernt wurden. Ohne Umsetzung (nur Modultests) gilt die Organisation als vorhanden und die
Wortmenge als leer.

**Zugriffsregeln zusätzlich**: `GET /api/organisation` ohne Anmeldung; `/api/admin/organisation/**`
wie alle `/api/admin/**`.

## Ergänzung Feature 023

**Veröffentlicht zusätzlich**: Port `AccountContactSource` (Name und Telefon je Konto), umgesetzt
von `trustedperson`. `AccountOverviewService` ergänzt jede Zeile der Kontenübersicht um
`contactName` und `contactPhone` (nur lesend, sonst `null`); weitere Angaben der Vertrauensperson
kennt `identity` nicht. Ohne Umsetzung (nur Modultests) bleiben beide leer.

**Tests zusätzlich**: `AccountOverviewIT.showsNameAndPhoneOnly`.

## Ergänzung Feature 025

Beim Abmelden speichert `AuthFlow` den Zeitpunkt am Konto (`accounts.lastLogoutAt`). Bei der
Anmeldung hält `LoginService` in der Sitzung fest, ob die vorige Anmeldung ohne Abmelden endete
(`vera.login.previousExpired`). `AuthState` liefert in `AUTHENTICATED` zusätzlich
`sessionEndsAt` (Anmeldung plus 8 Stunden) und `previousSessionExpired`; das Frontend warnt damit
vor dem Ende der Sitzung und führt nach einem Ablauf ins zuletzt bearbeitete Mandatsformular
(025 FR-005, FR-013). Test: `SessionLifetimeIT`.

## Gleichzeitige Anfragen einer Sitzung

`RotatingMongoSessionRepository` speichert am Ende einer Anfrage nur, was diese Anfrage an der
Sitzung geändert hat, nicht das ganze Dokument (ADR 0004, Nachtrag). Sonst löschte eine parallele
Anfrage, die vorher geladen hat, den gerade gelungenen Passwortschritt der erneuten Anmeldung, und
der Passkey-Schritt endete mit `WRONG_LOGIN_STEP`. Ändern zwei Anfragen dasselbe Merkmal, gilt die
spätere. Eine beendete oder abgelaufene Sitzung wird nie wieder angelegt. Tests:
`SessionRevivalIT`, `SessionLifetimeIT.parallelRequestKeepsAttributes`.

## Ergänzung Feature 046

**Rollen zusätzlich**: `AccountRole.OFFICE_MANAGER` („Geschäftsführer“) und `OFFICE_CLERK` („Schreibkraft“), mit jeder anderen
verbindbar. Beide stehen nicht in `SELF_GRANTABLE`: Ein Administrator gibt sie sich nicht selbst, geprüft in der Transaktion.

**Zugriffsregeln zusätzlich**: `/api/office/**` mit beiden Faktoren und einer der Rollen, jede andere Methode als `GET` nur
`OFFICE_MANAGER`; die Seiten unter `/geschaeftsstelle` sind erreichbar wie alle übrigen.

**Tests zusätzlich**: `RoleManagementIT`, `AuthorizationMatrixIT`, `HttpSurfaceIT`.

## Ergänzung Feature 047

**Zugriffsregeln zusätzlich**: `POST /api/office/checks` und `POST /api/office/legacy-checks` mit beiden Faktoren und einer der beiden Rollen der
Geschäftsstelle, weil eine Prüfung nichts ändert. Die Seite `/pruefung` ist ohne Anmeldung erreichbar wie alle übrigen und zeigt dann
nur die Anmeldung.

**Tests zusätzlich**: `AuthorizationMatrixIT`, `HttpSurfaceIT`.

## Ergänzung Feature 049

**Veröffentlicht zusätzlich** in `AccountDirectory`, für die Übergabe von Mandaten in `mandate`: `availableTrustedPersons` (freigeschaltet, nicht
gesperrt, Rolle „Vertrauensperson“), `lockedAccounts` und `locked`. „Gesperrt“ ist nur die Sperre durch einen Administrator oder den Betreiber,
nicht die Wartezeit nach Fehlversuchen. Geliefert werden nur Kennungen.

**Zugriffsregeln zusätzlich**: `/api/absence-transfers/**` mit beiden Faktoren und der Rolle `OFFICE_MANAGER` oder `ADMINISTRATOR`.

**Tests zusätzlich**: `AccountDirectoryIT`, `AuthorizationMatrixIT`.

## Ergänzung Feature 050

**Zugriffsregeln zusätzlich**: `/api/questions/**` mit beiden Faktoren und der Rolle `TRUSTED_PERSON`; `POST /api/office/questions/**` mit beiden Faktoren und
einer der beiden Rollen der Geschäftsstelle, weil auch die Schreibkraft antwortet. Die Seiten unter `/fragen` und `/geschaeftsstelle/fragen` sind
erreichbar wie alle übrigen.

**Tests zusätzlich**: `AuthorizationMatrixIT`, `HttpSurfaceIT`.
