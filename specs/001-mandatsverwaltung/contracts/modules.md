# Modulverträge

Basispaket `de.vera.next`. Jedes Modul veröffentlicht nur die Typen in seinem Wurzelpaket;
alles unter `internal` ist privat. `ApplicationModules.verify()` prüft das in der CI.

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Verantwortung | eigene Daten |
|-------|-------------|---------------|--------------|
| `shared` | – | kleine, stabile Grundtypen | – |
| `protection` | `shared` | Ver- und Entschlüsselung | Schlüsselsatz (Konfiguration) |
| `audit` | `shared`, `protection` | Änderungsprotokoll, Sicherheitsereignisse | `change_log`, `security_events` |
| `identity` | `shared`, `audit` | Konten, Anmeldung, Passkeys, Sitzungen, Zugriffsregeln | `accounts`, `passkeys`, `login_throttles`, `known_devices`, `sessions` |
| `mandate` | `shared`, `protection`, `audit` | Mandate | `mandates`, `sequences` |
| `web` | `shared`, `audit` | Fehlerantworten, Sicherheitsheader, Korrelations-ID, Mengenbegrenzung | `usage_limits` |

`mandate` und `identity` kennen sich nicht. Beide nutzen den Principal-Typ aus `shared`.

## `shared`

- `UserId`
- `AuthenticatedUser { UserId id(); }`
- `Authorities`: Konstanten für Rolle `OBMANN` und die Anmeldefaktoren
- Fachliche Ausnahmen: `ResourceNotAccessibleException`, `StateConflictException(code)`,
  `ValidationFailedException(errors)`

## `protection`

```text
DataProtector
  byte[] encrypt(byte[] plaintext, ProtectionContext context)
  byte[] decrypt(byte[] ciphertext, ProtectionContext context)   // Fehler bei falschem Kontext
ProtectionContext(String dataType, String documentId)
```

## `audit`

```text
ChangeLog
  void record(ChangeRecord record)   // nur innerhalb einer laufenden Transaktion (MANDATORY)
ChangeRecord(ChangeActor actor,          // Benutzer oder SYSTEM
             String subjectType, UUID subjectId, ChangeAction action,
             List<FieldChange> changes, Instant occurredAt)
FieldChange(String field, String oldValue, String newValue)       // toString() ohne Werte

SecurityEventLog
  void record(SecurityEvent event)   // eigene Schreiboperation, übersteht Rollbacks
```

- Schlägt `record` im Änderungsprotokoll fehl, wird die fachliche Transaktion verworfen.
- Kann eine erfolgreiche Anmeldung nicht protokolliert werden, wird sie verweigert. Abweisungen
  bleiben bestehen; der Ausfall erscheint im technischen Log.
- `mandate` meldet Lesezugriffe (`MANDATE_LIST_READ`, `MANDATE_READ`) über `SecurityEventLog`,
  bevor Daten ausgegeben werden; schlägt das fehl, endet die Anfrage mit einem Fehler.

## `identity`

```text
AccountProvisioning
  UserId provision(String username, char[] startPassword, Instant setupDeadline)   // ≤ 7 Tage

SessionTermination                                   // Betreiberwartung (FR-055)
  void terminateFor(UserId user)
  void terminateAll()
```

`AccountProvisioning` dient nur dem Testdaten-Aufbau (Quellsatz `localDev`, nicht im
Produktivartefakt) und Tests. `SessionTermination` nutzt das Wartungswerkzeug des Betreibers.
Für beides gibt es bewusst keinen HTTP-Endpunkt.

Zugriffsregel: `/api/auth/**`, `/api/account/**`, `/webauthn/**` und `/login/webauthn` gemäß [openapi.yaml](openapi.yaml); jede andere `/api/**`-Anfrage
verlangt Rolle `OBMANN` **und** beide Faktoren; alles nicht ausdrücklich Erlaubte wird
verweigert. `mandate` prüft Rolle und Zuständigkeit zusätzlich selbst am Service.

## `web`

```text
UsageLimiter                                       // FR-056
  void consume(UserId user, UsageKind kind)        // wirft bei überschrittener Grenze
```

Anlage, Änderung, Kündigung, Ausschluss, Rücknahme, Löschung und Widerspruch rufen `consume` innerhalb ihrer Transaktion auf; speichert
nichts, zählt nichts. Die Schnittstelle liegt in `shared`, die Umsetzung in `web`.

## `mandate`

Keine Java-API für andere Module; Zugang nur über HTTP. Jeder Datenzugriff filtert nach
`ownerId` des angemeldeten Benutzers. Gelöscht werden nur Fehlanlagen und widersprochene Mandate durch
Entfernen des Inhalts (FR-066 bis FR-068). Ein
zeitgesteuerter Lauf im Modul speichert fällige Archivierungen (FR-065).

## Ereignisse

Keine Domain-Ereignisse in diesem Feature.
