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
