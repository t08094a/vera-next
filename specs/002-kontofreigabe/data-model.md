# Datenmodell: Kontofreigabe durch Administrator

Ergänzt [001 data-model.md](../001-mandatsverwaltung/data-model.md). Alle Sammlungen gehören
dem Modul `identity`; Zeitpunkte in UTC, Kalendergrenzen in Europe/Berlin.

## Begriffe (Oberfläche → Code)

| Oberfläche | Code |
|------------|------|
| Einladungscode | `Invitation`, Sammlung `invitations` |
| Vermerk | `Invitation.note` |
| Kontoanlage | `Registration` |
| Freigabe ausstehend | `AccountStatus.PENDING_APPROVAL`, `LoginStep.AWAITING_APPROVAL` |
| freischalten / ablehnen | `approve` / `reject` |
| Administrator | Rolle `ADMINISTRATOR` |

## Sammlung `accounts` (Änderungen)

| Feld | Typ | Regel |
|------|-----|-------|
| `roles` | Menge aus `TRUSTED_PERSON`, `ADMINISTRATOR` | mindestens eine; ersetzt `role` aus 001 (Migration: `role` → `[role]`); bei Kontoanlage genau `[TRUSTED_PERSON]`; durch Eingaben nicht setzbar (FR-013), `ADMINISTRATOR` nur über das Wartungswerkzeug (FR-023) |
| `status` | `PENDING_PASSWORD` \| `PENDING_MFA` \| `REGISTERING` \| `PENDING_APPROVAL` \| `ACTIVE` \| `REJECTED` \| `DISABLED` | |
| `registrationExpiresAt` | Instant? | nur bei `REGISTERING`; = früherer Zeitpunkt von Frist (Einlösen + 60 min) und letzter Anfrage der Kontoanlage + 15 min, bei jeder Anfrage neu gesetzt (FR-012); TTL-Index (Ablauf 0 s) entfernt den vorläufigen Datensatz |
| `registeredAt` | Instant? | Abschluss der Kontoanlage; Beginn der 30-Tage-Frist (FR-018) |
| `invitationId` | UUID? | verwendeter Code |
| `approvedAt`, `approvedBy` | Instant?, UUID? | Freigabe |
| `rejectedAt`, `rejectedBy` | Instant?, UUID \| `SYSTEM`? | Ablehnung |
| `purgeAt` | Instant? | `rejectedAt` + 1 Monat (31 Tage); danach bleiben nur `_id`, `username`, `status` und der zufällige `webAuthnUserHandle` ohne Personenbezug, den der eindeutige Index braucht (FR-017) |

`username` wird bei der Kontoanlage vom System vergeben (`vp-` + 8 Zeichen, research R11).
Bei `REJECTED` sind `passwordHash`, `recoveryCodes` entfernt und die Passkeys gelöscht; nach
`purgeAt` entfernt der Ablaufjob alle übrigen Angaben, die Kennung bleibt gesperrt.

**Index**: (`status`, `registeredAt`) für Liste und Ablaufjob.

### Zustände

```text
Kontoanlage (002):
  (Code gültig) ──Passwort──▶ REGISTERING ──Passkey, Ersatzcodes quittiert,
                                             Code OPEN→USED (eine Transaktion)──▶ PENDING_APPROVAL
  REGISTERING ──Abbruch oder Frist (60 min)──▶ (Datensatz entfernt, Code bleibt OPEN)
  PENDING_APPROVAL ──Administrator schaltet frei──▶ ACTIVE
  PENDING_APPROVAL ──Administrator lehnt ab / 30 Tage ohne Freigabe──▶ REJECTED (endgültig)

Ersteinrichtung (002): (Einrichtungscode gültig) ── wie oben bis zum Abschluss ──▶ ACTIVE mit roles = [ADMINISTRATOR]

Erstanmeldung mit Startpasswort (001, nur noch Testdaten; das Zurücksetzen mit Startpasswort entfällt mit 003, research R14):
  PENDING_PASSWORD ──▶ PENDING_MFA ──▶ ACTIVE
DISABLED: weiterhin außerhalb dieses Features
```

### Anmeldeschritte (`LoginStep`, Ergänzung)

| Schritt | Bedingung |
|---------|-----------|
| `REGISTRATION_PASSWORD` | Sitzung mit gültigem Zustand `registration`, noch kein Datensatz |
| `REGISTRATION_PASSKEY` | Passwortfaktor, Konto `REGISTERING`, Frist nicht abgelaufen |
| `AWAITING_APPROVAL` | beide Faktoren, Konto `PENDING_APPROVAL` |
| `AUTHENTICATED` | beide Faktoren, Konto `ACTIVE`; die Rollen entscheiden je Funktion über Mandatsbereich und Verwaltung |

`REJECTED` führt wie `DISABLED` zu `ANONYMOUS`; alle Sitzungen enden (001-FR-038).

## Sammlung `invitations` (neu)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | Code-ID; erscheint in Ereignissen statt des Werts |
| `kind` | `INVITATION` \| `SETUP` | `SETUP` = Einrichtungscode (FR-026); höchstens einer `OPEN` |
| `codeHash` | Binär (32 Byte) | HMAC-SHA-256 des normalisierten Codes; eindeutig (research R5) |
| `note` | Text? | 1–60 Zeichen, Allowlist; wird bei Endzustand bzw. nach Entscheidung über das Konto entfernt (R9) |
| `status` | `OPEN` \| `USED` \| `REVOKED` \| `EXPIRED` | |
| `createdAt`, `createdBy` | Instant, UUID \| `OPERATOR` | |
| `expiresAt` | Instant | `INVITATION`: `createdAt` + 7 Tage (FR-005); `SETUP`: + 24 Stunden (FR-026) |
| `usedAt`, `accountId` | Instant?, UUID? | bei `USED` |
| `revokedAt`, `revokedBy` | Instant?, UUID? | bei `REVOKED` |
| `retainUntil` | Instant? | Endzustand + 2 Jahre; TTL-Index |

**Gültig** ist ein Code genau dann, wenn `status = OPEN` und `now < expiresAt`. Der Wert wird
nie gespeichert oder ausgegeben, außer einmal in der Antwort auf die Erzeugung (FR-003).

```text
OPEN ──Kontoanlage abgeschlossen──▶ USED
OPEN ──Administrator widerruft──▶ REVOKED
OPEN ──expiresAt erreicht (Job; Einlösen prüft expiresAt selbst)──▶ EXPIRED
```

**Indizes**: `codeHash` (eindeutig); (`status`, `expiresAt`); `retainUntil` (TTL).

## Sammlung `invitation_counter` (neu)

Dokumente mit `version`, die in derselben Transaktion wie die geschützte Änderung erhöht
werden, damit gleichzeitige Vorgänge in einen Schreibkonflikt laufen:

- `_id = "open"`: Erzeugung und jeder Übergang aus `OPEN` (Grenze von 20 offenen
  Einladungscodes, research R10)
- `_id = "admins"`: Ersteinrichtung und jede Änderung der Rolle `ADMINISTRATOR` (höchstens
  eine Ersteinrichtung, mindestens ein Administrator bleibt; research R3, R17)

## Sammlung `invitation_attempts` (neu)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Text | Stundenfenster, z. B. `2026-12-01T14` (UTC) |
| `failures` | int | atomar per `$inc` |
| `limitReported` | bool | `INVITATION_INSTANCE_LIMIT_REACHED` schon protokolliert |
| `rejectedDuringLimit` | int | während der Bremse abgewiesene Eingaben (nicht einzeln protokolliert) |
| `summaryReported` | bool | `INVITATION_INSTANCE_LIMIT_ENDED` schon protokolliert |
| `rejectedTotal` | int | alle abgewiesenen Code-Eingaben des Fensters (falsch, Wartezeit, Bremse) |
| `attackReported` | bool | `INVITATION_ATTACK_REPORTABLE` schon protokolliert (ab 10.000) |
| `expiresAt` | Instant | Zeitpunkt des letzten Versuchs + 24 Stunden, bei jedem Versuch neu gesetzt (FR-024); TTL. Die Zusammenfassung nach Fensterende entsteht spätestens rund 2 Stunden nach dem letzten Versuch, also vor dem Löschen |

Grenze: 100 geprüfte falsche Codes je Fenster (FR-022); Abweisungen wegen Wartezeit oder Bremse zählen nicht.

## Sammlung `login_throttles` (Ergänzung)

Zählweg für die Code-Eingabe: Konto-Schlüssel `invitation`, Zählweg = SHA-256 des Cookies
`vera_reg` bzw. `NO_COOKIE` (research R6). Regeln wie in 001.

## Sammlung `passkeys` (Ergänzung)

`pendingUntil` (Instant?): gesetzt bei Registrierung während `REGISTERING` und mit accounts.registrationExpiresAt gleich gehalten, entfernt bei
Abschluss; TTL-Index entfernt verwaiste Einträge.

## Sammlung `usage_limits` (Ergänzung, Modul `web`)

| Art | Grenze | Zeitfenster | zählt |
|-----|--------|-------------|-------|
| `INVITATION_CREATE` | 10 | Kalendertag | erzeugte Codes je Administrator (FR-007) |

## Sammlung `security_events` (neue Typen, neues Feld)

Nie mit Codewert, Vermerk, Passwort oder eingegebener Kennung. Neues optionales Feld
`expiresAt` mit TTL-Index: nur bei nicht zugeordneten Versuchen der Kontoanlage gesetzt,
Entstehung + 1 Monat (FR-024, research R15).

| Typ | Benutzer | `subjectIds` | Anlass |
|-----|----------|--------------|--------|
| `INVITATION_CREATED` | Administrator | Code-ID | FR-001 |
| `INVITATION_REVOKED` | Administrator | Code-ID | |
| `INVITATION_EXPIRED` | – (`SYSTEM`) | Code-ID | Job |
| `INVITATION_CODE_REJECTED` | – | – | falscher/ungültiger Code; `expiresAt` 1 Monat |
| `INVITATION_THROTTLED` | – | – | Eingabe während der Wartezeit eines Browsers (nicht während der Bremse); `expiresAt` 1 Monat |
| `INVITATION_INSTANCE_LIMIT_REACHED` | – | – | erstes Überschreiten je Fenster (nicht meldepflichtig) |
| `INVITATION_ATTACK_REPORTABLE` | – (`SYSTEM`) | – | 10.000 abgewiesene Code-Eingaben im Fenster; meldepflichtig an den Geschäftsführer |
| `INVITATION_INSTANCE_LIMIT_ENDED` | – (`SYSTEM`) | – | nach Fensterende, Anzahl der Abweisungen während der Bremse in `details` |
| `ACCOUNT_REGISTERED` | neues Konto | Code-ID | Abschluss der Kontoanlage |
| `ACCOUNT_APPROVED` | Administrator | Konto-ID | |
| `ACCOUNT_REJECTED` | Administrator bzw. `SYSTEM` | Konto-ID | auch automatisch nach 30 Tagen |
| `SETUP_CODE_CREATED` | – (`OPERATOR`) | Code-ID | FR-026 |
| `ROLE_GRANTED`, `ROLE_REVOKED` | Administrator, `OPERATOR` oder `SYSTEM` (Ersteinrichtung) | Konto-ID; Rolle in `details` | FR-023, FR-027 |

Vorhandene Typen `ACCESS_DENIED` und `INPUT_REJECTED` decken FR-013/FR-014 ab.

## Validierungsregeln (Modulgrenze)

| Eingabe | Regel |
|---------|-------|
| `code` | höchstens 32 Zeichen roh; normalisiert genau 12 Zeichen aus dem Alphabet, sonst Fehlversuch |
| `note` | 1–60 Zeichen, `[\p{L}0-9 .,\-/()]`, keine Steuerzeichen |
| `newPassword` | wie 001-FR-006, -008, -054 |
| Pfad-IDs | UUID; unbekannt oder falscher Zustand → `404` bzw. `409` |
| unbekannte Felder | `400` (wie 001-T6); Felder `role`, `roles`, `status`, `username` werden nie angenommen |
