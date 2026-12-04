# Modulverträge – Ergänzung zu 001

Ergänzt [001 modules.md](../../001-mandatsverwaltung/contracts/modules.md). Die
Abhängigkeiten zwischen Modulen ändern sich nicht; es entsteht kein neues Modul (research R1).

## Abhängigkeiten

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `identity` | `shared`, `audit` | Einladungscodes, Kontoanlage, Freigabe, Rolle Administrator | `invitations`, `invitation_counter`, `invitation_attempts` |
| `maintenance` | `shared`, `identity`, `mandate`, `audit` | Befehl `admin` | – |
| `web` | `shared`, `audit` | `UsageKind.INVITATION_CREATE` | – |

## `shared`

```text
Authorities
  ADMINISTRATOR, ADMINISTRATOR_ROLE      // neu
UsageKind
  INVITATION_CREATE                      // neu, 10 je Kalendertag
```

## `audit`

`SecurityEventType` um die Typen aus [data-model.md](../data-model.md) ergänzt.
`SecurityEvent` erhält das optionale Feld `expiresAt` (TTL, research R15).
`ChangeActor.SYSTEM` wird für automatische Ablehnung und Ablauf verwendet.

## `identity`

```text
AccountProvisioning                      // nur Wartungswerkzeug und Tests (FR-023)
  UserId provision(String username, char[] startPassword, Instant setupDeadline,
                   Set<AccountRole> roles)          // neu: roles
  void grantRole(String username, AccountRole role) // Notweg des Betreibers; nur ACTIVE; ROLE_GRANTED
  void revokeRole(String username, AccountRole role)// ein Administrator bleibt; ohne andere Rolle → TRUSTED_PERSON
SetupCodes                               // nur Wartungswerkzeug (FR-026)
  String create()                        // wirft IllegalStateException, wenn ein Administrator existiert
AccountRole { TRUSTED_PERSON, ADMINISTRATOR }   // neu, öffentlich wegen AccountProvisioning
SessionTermination                       // unverändert
```

Interne Pakete (nicht veröffentlicht):

- `identity.internal.invitation`: `Invitation`, `InvitationRepository`, `InvitationCodes`
  (Erzeugen, Normalisieren, HMAC), `InvitationService` (Erzeugen, Widerrufen, Einlösen),
  `InvitationAttemptLimit` (Obergrenze je Stunde), Web-Controller `/api/admin/invitations/**`.
- `identity.internal.registration`: `RegistrationService` (Einlösen, Passwort, Abschluss,
  Abbruch), `ApprovalService` (Liste, Freischalten, Ablehnen), `RegistrationExpiryJob`,
  Web-Controller `/api/registration/**`, `/api/admin/pending-accounts/**`.

Zugriffsregeln: Tabelle in [research.md](../research.md) R7. Jede andere `/api/**`-Anfrage
verlangt weiterhin Rolle `TRUSTED_PERSON`, Status `ACTIVE` und beide Faktoren; `/api/admin/**`
verlangt Rolle `ADMINISTRATOR`, Status `ACTIVE` und beide Faktoren. Alles nicht ausdrücklich
Erlaubte wird verweigert.

## `maintenance`

```text
setup-code                           // Einrichtungscode, nur ohne Administrator; Ausgabe einmal
                                       // auf stdout des Werkzeugs, 24 h gültig (research R3)
admin grant  --user BENUTZERKENNUNG   // Notweg: Rolle ADMINISTRATOR für bestehendes ACTIVE-Konto
admin revoke --user BENUTZERKENNUNG   // Notweg: Rolle entziehen; mind. eine Rolle und ein Admin bleiben
```

## Architekturtests (Ergänzung)

- `identity.internal.invitation` und `identity.internal.registration` greifen nicht auf
  `mandate` zu (bereits durch Modulregeln abgedeckt).
- Kein Controller unter `/api/admin/**` liefert Typen aus `mandate` oder `audit.ChangeRecord`
  (ArchUnit-Regel, FR-020).
