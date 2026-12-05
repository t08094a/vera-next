# Modulverträge – Ergänzung zu 001 und 002

Ergänzt [001 modules.md](../../001-mandatsverwaltung/contracts/modules.md) und
[002 modules.md](../../002-kontofreigabe/contracts/modules.md). Die Abhängigkeiten zwischen
Modulen ändern sich nicht; es entsteht kein neues Modul (research R1).

## Abhängigkeiten

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `identity` | `shared`, `audit` | Sperre, Rücksetzcode, Neueinrichtung, Kontenübersicht | Felder `accounts.lock`, `accounts.reset`, `accounts.lastLock`, `accounts.unlockNoticePending`, `accounts.lastResetAt` |
| `maintenance` | `shared`, `identity`, `mandate`, `audit` | Befehle `lock`, `unlock`, `reset-code` | – |
| `web` | `shared`, `audit` | `UsageKind.RESET_CODE_CREATE`, `UsageKind.ACCOUNT_LOCK` | – |

## `shared`

```text
UsageKind
  RESET_CODE_CREATE                      // neu, 10 je Kalendertag
  ACCOUNT_LOCK                           // neu, 10 je Kalendertag
```

## `audit`

`SecurityEventType` um die Typen aus [data-model.md](../data-model.md) ergänzt.

## `identity`

Neue veröffentlichte Schnittstelle für das Wartungswerkzeug (Paket `de.vera.next.identity`):

```text
AccountAdministration
  LockResult lock(String username, String note, boolean confirmLastAdministrator)
  UnlockResult unlock(String username)
  ResetCodeResult createResetCode(String username)   // Code nur im Ergebnis, nie geloggt
```

Ergebnisse sind Aufzählungen bzw. Records ohne Kontodaten außer Benutzerkennung und
Ablaufzeitpunkt; Akteur ist immer `OPERATOR`. Intern:

```text
identity.internal.administration   // neu: AccountLockService, ResetCodeService,
                                   //      AccountAdministrationController, ManagedAccountView
identity.internal.reset            // neu: ResetController, ResetService
identity.internal                  // ResetSession neben RegistrationSession, weil LoginSteps
                                   // sie liest (vermeidet einen Paketzyklus)
identity.internal.invitation       // InvitationKind.RESET, InvitationStatus.REPLACED
identity.internal.registration     // RegistrationCompletion unterscheidet Kontoanlage/Zurücksetzen;
                                   // Ablaufjob räumt abgelaufene Neueinrichtungen auf
identity.internal                  // AccountStatus.RESET_PENDING, LoginStep.RESET_*,
                                   // Authorities-Faktor RESET_CODE, LoginSteps, AuthFlow (R8),
                                   // RoleChanges.activeAdministrators zählt ohne Sperre
```

## Architekturregeln (zusätzlich)

- Klassen in `identity.internal.administration` und `identity.internal.reset` dürfen keine
  Typen aus `mandate` verwenden (wie die Admin-Controller in 002).
- Antworttypen der Kontenübersicht enthalten keine Felder zu Faktoren
  (`passwordHash`, `recoveryCodes`, Passkeys) und keine Mandatsangaben; Test über die
  Felder von `ManagedAccountView`.
- `maintenance` nutzt nur `AccountAdministration`, nicht die internen Dienste.
