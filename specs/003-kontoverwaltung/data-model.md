# Datenmodell: Kontoverwaltung durch Administrator

Ergänzt [001 data-model.md](../001-mandatsverwaltung/data-model.md) und
[002 data-model.md](../002-kontofreigabe/data-model.md). Alle Sammlungen gehören dem Modul
`identity`; Zeitpunkte in UTC, Kalendergrenzen in Europe/Berlin.

## Begriffe (Oberfläche → Code)

| Oberfläche | Code |
|------------|------|
| sperren / entsperren | `lock` / `unlock`, Unterdokument `accounts.lock` |
| gesperrt | `accounts.lock` vorhanden |
| Zurücksetzen ausstehend | `AccountStatus.RESET_PENDING` |
| Rücksetzcode | `Invitation` mit `kind = RESET` |
| Zugang neu einrichten | `Reset`, Schritte `RESET_PASSWORD`, `RESET_PASSKEY` |
| Vermerk zur Sperre | `accounts.lock.note` |

## Sammlung `accounts` (Änderungen)

| Feld | Typ | Regel |
|------|-----|-------|
| `status` | wie 002 ohne `DISABLED`, zusätzlich `RESET_PENDING` | Migration `DISABLED` → `ACTIVE` mit `lock` (research R2) |
| `lock` | Unterdokument? | vorhanden = gesperrt (FR-006); nur bei `ACTIVE` oder `RESET_PENDING` |
| `lock.lockedAt` | Instant | |
| `lock.lockedBy` | UUID \| `OPERATOR` \| `SYSTEM` | `SYSTEM` nur bei der Migration |
| `lock.note` | Text | 1–200 Zeichen, Allowlist (FR-005, research R10); nie in Ereignissen |
| `reset` | Unterdokument? | nur bei `RESET_PENDING` und laufender Neueinrichtung (research R6) |
| `reset.pendingPasswordHash` | Text | Argon2id wie `passwordHash`; ersetzt ihn erst beim Abschluss |
| `reset.expiresAt` | Instant | Einlösen + 60 min (FR-013), bei jeder Anfrage der Neueinrichtung höchstens bis letzte Anfrage + 15 min (002-FR-012); abgelaufen gilt wie nicht vorhanden, der Ablaufjob entfernt es samt vorläufigen Passkeys |
| `reset.recoveryCodes` | Objekt `{salt, hashes}` wie `recoveryCodes` | neue Ersatzcodes der Neueinrichtung nach dem neuen Passkey; ersetzen die bisherigen erst beim Abschluss, entfallen mit `reset` |
| `lastLock` | Unterdokument? | `lockedAt`, `unlockedAt` des letzten beendeten Sperrzeitraums; ersetzt beim nächsten Entsperren (FR-017, FR-020) |
| `unlockNoticePending` | bool? | gesetzt beim Entsperren, entfernt nach Quittung (FR-009, research R9) |
| `lastResetAt` | Instant? | Abschluss des letzten Zurücksetzens (FR-020) |

`passwordHash`, `recoveryCodes` und die Passkeys bleiben bei `RESET_PENDING` unverändert
gespeichert, führen aber zu keiner Sitzung (research R3).

### Zustände

```text
Kontoverwaltung (003):
  ACTIVE ──Rücksetzcode erzeugt (Administrator oder Betreiber)──▶ RESET_PENDING
  RESET_PENDING ──Code eingelöst, Passwort, Passkey, Ersatzcodes quittiert,
                  Code OPEN→USED, Faktoren ersetzt (eine Transaktion)──▶ ACTIVE
  RESET_PENDING ──Rücksetzcode widerrufen──▶ ACTIVE (bisherige Faktoren gelten wieder)
  RESET_PENDING ──Code abgelaufen──▶ RESET_PENDING (neuer Code oder Widerruf nötig)
  RESET_PENDING ──neuer Rücksetzcode──▶ RESET_PENDING (alter Code REPLACED)

Sperre (orthogonal zum Status, nur ACTIVE und RESET_PENDING):
  (ohne lock) ──sperren──▶ (mit lock) ──entsperren──▶ (ohne lock, lastLock und unlockNoticePending gesetzt)
```

Ein gesperrtes Konto im Status `RESET_PENDING` kann seinen Code nicht einlösen; ein neuer
Rücksetzcode darf trotzdem erzeugt werden (Edge Case „Verdacht betrifft die Faktoren“).

### Anmeldeschritte (`LoginStep`, Ergänzung)

| Schritt | Bedingung |
|---------|-----------|
| `RESET_PASSWORD` | Sitzung mit gültigem Zustand `reset` (Code geprüft, Frist läuft), noch kein vorläufiges Passwort |
| `RESET_PASSKEY` | Faktor `FACTOR_RESET_CODE`, Konto `RESET_PENDING`, nicht gesperrt, `reset.expiresAt` in der Zukunft |

`ACTIVE` oder `RESET_PENDING` mit `lock` führt zu `ANONYMOUS`; ebenso `RESET_PENDING` mit
`FACTOR_PASSWORD` (alte Faktoren). Alle Sitzungen enden spätestens mit der nächsten Anfrage
(001-FR-038).

### Index

(`status`, `lock`) für Kontenübersicht und Zählung der Administratoren.

## Sammlung `invitations` (Ergänzung)

| Feld | Typ | Regel |
|------|-----|-------|
| `kind` | zusätzlich `RESET` | Rücksetzcode (FR-010) |
| `accountId` | UUID? | bei `RESET` von Anfang an gesetzt: das betroffene Konto |
| `note` | – | bei `RESET` immer leer |
| `status` | zusätzlich `REPLACED` | nur `RESET`: durch einen neueren Code desselben Kontos ersetzt |
| `expiresAt` | Instant | `RESET`: `createdAt` + 24 Stunden (Klärung 2) |
| `createdBy` | UUID \| `OPERATOR` | |
| `replacedAt` | Instant? | bei `REPLACED` |

Gültig ist ein Rücksetzcode genau dann, wenn `kind = RESET`, `status = OPEN`, `now < expiresAt`,
das Konto `accountId` die eingegebene Benutzerkennung trägt, im Status `RESET_PENDING` und
nicht gesperrt ist. Höchstens ein `RESET`-Code je `accountId` ist `OPEN` (Prüfung in der
Transaktion der Erzeugung, eindeutiger Teilindex auf `accountId` für `kind = RESET, status =
OPEN`). `RESET`-Codes zählen nicht zur Grenze von 20 offenen Einladungscodes.

```text
OPEN ──Zurücksetzen abgeschlossen──▶ USED
OPEN ──Administrator oder Betreiber widerruft──▶ REVOKED   (Konto → ACTIVE)
OPEN ──neuer Code für dasselbe Konto──▶ REPLACED
OPEN ──expiresAt erreicht (Job)──▶ EXPIRED                  (Konto bleibt RESET_PENDING)
```

Ein Widerruf ist auch nach `EXPIRED` möglich und betrifft dann nur das Konto (FR-010: „offenen
oder abgelaufenen“); er setzt das Konto auf `ACTIVE` und protokolliert `RESET_CODE_REVOKED`.

Aufbewahrung beendeter Codes: `retainUntil` = Endzustand + 2 Jahre (FR-017, wie 002).

## Sammlung `invitation_counter` (Nutzung)

`_id = "open_resets"`: Erzeugung, Ersetzen und jeder Übergang eines Rücksetzcodes aus `OPEN`
(Grenze von 20 offenen Rücksetzcodes je Instanz, FR-010).

`_id = "admins"` wird zusätzlich in jeder Transaktion erhöht, die ein Konto mit der Rolle
Administrator sperrt oder auf `RESET_PENDING` setzt (research R7).

## Sammlung `invitation_attempts` und `login_throttles` (Nutzung)

Unverändert; falsche Rücksetzcodes zählen in dasselbe Stundenfenster und denselben Zählweg je
Browser wie Einladungscodes (FR-012, research R5).

## Sammlung `passkeys` (Ergänzung)

`pendingUntil` wird auch bei Registrierung für ein Konto im Status `RESET_PENDING` mit laufender
Neueinrichtung gesetzt (= `reset.expiresAt`). Beim Abschluss: Passkeys des Kontos ohne
`pendingUntil` gelöscht, bei den neuen `pendingUntil` entfernt. Beim Widerruf, Abbruch oder
Fristablauf: Passkeys mit `pendingUntil` gelöscht (bzw. TTL). Passkeys mit `pendingUntil` sind
für die Anmeldung nie gültig. Während einer Neueinrichtung schließen die Registrierungsoptionen
nur diese vorläufigen Passkeys aus (`excludeCredentials`), nicht die bisherigen, damit ein
Authenticator, der noch einen alten Passkey hält, den neuen registrieren kann.

## Sammlung `usage_limits` (Ergänzung, Modul `web`)

| Art | Grenze | Zeitfenster | zählt |
|-----|--------|-------------|-------|
| `RESET_CODE_CREATE` | 10 | Kalendertag | erzeugte Rücksetzcodes je Administrator (FR-015) |
| `ACCOUNT_LOCK` | 10 | Kalendertag | Sperren je Administrator (FR-015) |

Überschreitung: `USAGE_LIMIT_EXCEEDED` wie in 001. Für den Betreiber gelten die Grenzen nicht.

## Sammlung `security_events` (neue Typen)

Nie mit Codewert, Vermerk, Passwort oder eingegebener Kennung.

| Typ | Benutzer | `subjectIds` | Anlass |
|-----|----------|--------------|--------|
| `ACCOUNT_LOCKED` | Administrator bzw. `OPERATOR` | Konto-ID | FR-005 |
| `ACCOUNT_UNLOCKED` | Administrator bzw. `OPERATOR` | Konto-ID | FR-009 |
| `RESET_CODE_CREATED` | Administrator bzw. `OPERATOR` | Konto-ID, Code-ID, ggf. ID des ersetzten Codes | FR-010, FR-011, FR-016 |
| `RESET_CODE_REVOKED` | Administrator bzw. `OPERATOR` | Konto-ID, Code-ID | FR-010 |
| `RESET_CODE_EXPIRED` | – (`SYSTEM`) | Konto-ID, Code-ID | Ablaufjob |
| `RESET_CODE_REJECTED` | – | – | falsche Kombination; `expiresAt` 1 Monat (FR-017) |
| `RESET_CODE_THROTTLED` | – | – | Eingabe während der Wartezeit; `expiresAt` 1 Monat |
| `RESET_COMPLETED` | betroffenes Konto | Code-ID | FR-013 |
| `LOGIN_REFUSED_LOCKED` | betroffenes Konto | – | beide Faktoren richtig, Konto gesperrt (FR-007) |
| `LOGIN_REFUSED_RESET_PENDING` | betroffenes Konto | – | beide alten Faktoren richtig, Zurücksetzen ausstehend (FR-011) |

Abgewiesene Versuche am eigenen Konto oder am letzten handlungsfähigen Administrator erzeugen
`ACCESS_DENIED`. Abweisungen während der Bremse der Instanz zählen wie in 002 in `invitation_attempts` und
werden nicht einzeln protokolliert. Vorhandene Typen `ACCESS_DENIED`, `INPUT_REJECTED` und
`SESSIONS_TERMINATED` werden mitbenutzt.

## Validierungsregeln (Modulgrenze)

| Eingabe | Regel |
|---------|-------|
| `note` (Sperre) | 1–200 Zeichen, `[\p{L}0-9 .,\-/()]`, keine Steuerzeichen; Pflicht |
| `username` (Einlösen) | höchstens 64 Zeichen roh, sonst Fehlversuch mit neutraler Antwort |
| `code` | wie 002 (höchstens 32 Zeichen roh, normalisiert 12 Zeichen) |
| `newPassword` | wie 001-FR-006, -008, -054 |
| Pfad-IDs | UUID; unbekannt, `REGISTERING`, `PENDING_APPROVAL`, `REJECTED` → `404`; falscher Zustand → `409` |
| unbekannte Felder | `400` (wie 001-T6); `status`, `roles`, `lock`, `username` (außer beim Einlösen) werden nie angenommen |
