# Datenmodell: Mandatsverwaltung

**Spec**: [spec.md](spec.md) · **API**: [contracts/openapi.yaml](contracts/openapi.yaml)

„🔒“ = anwendungsseitig mit dem Schlüssel der Organisation verschlüsselt. FR-Nummern verweisen auf die Spec.

## Begriffe (Oberfläche → Code)

| Fachbegriff | Code |
|-------------|------|
| Mandat / Mandatsnummer | `Mandate` / `mandateNumber` |
| Versicherungsnehmer (Kontaktdaten) | `policyholder` (`contact`) |
| Vertrauensperson | `trustedPerson` |
| Bankverbindung (Kontoinhaber) | `bankAccount` (`accountHolder`, `iban`) |
| Gültig ab / Mitglied seit | `validFrom` / `memberSince` |
| Bemerkung öffentlich / intern | `publicNote` / `internalNote` |
| Optierend | `vatDeductible` (`true`, `false`, `null` = keine Angabe) |
| Erntewert | `insuredSums.harvestValue` |
| Totes Inventar | `insuredSums.deadStock` |
| Totes Inventar Gewerbebetrieb | `insuredSums.deadStockCommercial` |
| Totes Inventar Einzelstücke | `insuredSums.deadStockSingleItems` |
| Lebendes Inventar | `insuredSums.livestock` |
| Häusliches Inventar | `insuredSums.householdContents` |
| Vorsorgeversicherung | `insuredSums.precautionaryCover` |
| Feuerwehrkosten | `insuredSums.fireBrigadeCosts` |
| Aufräumungs- und Rettungskosten | `insuredSums.clearanceAndSalvageCosts` |
| Gesamte Versicherungssumme neu / alt | `totalSumNew` / `totalSumPrevious` |

## Sammlung `mandates` (Modul `mandate`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Text (22) | 128 Bit Zufall, Base64url; öffentliche Kennung in Links (FR-014, FR-057) |
| `mandateNumber` | int | 10000–99999, eindeutig, unveränderlich (FR-020) |
| `ownerId` | UUID | genau ein Obmann, unveränderlich (FR-011, FR-012) |
| `status` | `ACTIVE` \| `ARCHIVED` | |
| `version` | long | Start 0, +1 je wirksamer Änderung |
| `creationRequestId` | UUID | gegen doppeltes Absenden (FR-021) |
| `createdAt`, `updatedAt` | Instant (UTC) | |
| `content` 🔒 | Binär | `MandateContent` als JSON |

**Indizes**: eindeutig `mandateNumber`; eindeutig (`ownerId`, `creationRequestId`);
(`ownerId`, `status`, `mandateNumber`).

### `MandateContent` und Feldregeln

Alle Texte: führende und nachfolgende Leerzeichen werden entfernt; leer gilt als fehlend.
Zulässig sind Buchstaben, Ziffern, Satzzeichen, Symbole und Leerzeichen nach Unicode;
Steuerzeichen sind verboten (in Bemerkungen sind Zeilenumbrüche erlaubt).

| Feld | Pflicht | Regel |
|------|---------|-------|
| `policyholder.name` | ja | ≤ 200 |
| `policyholder.contact.phone`, `.mobile` | nein | ≤ 30; `[0-9 +\-/()]` |
| `policyholder.contact.email` | nein | gültiges Format, ≤ 254 |
| `address.street`, `.city` | ja | ≤ 200 |
| `address.houseNumber` | ja | ≤ 20 |
| `address.postalCode` | ja | genau 5 Ziffern |
| `bankAccount.accountHolder` | ja | ≤ 200 |
| `bankAccount.iban` | ja | Großbuchstaben ohne Leerzeichen, 15–34 Zeichen, DE = 22, Prüfziffer mod 97 |
| `validFrom` | ja | ISO-Datum, 1900-01-01 bis 2100-12-31 |
| `memberSince` | nein | ab 1900-01-01, nicht in der Zukunft (Zeitzone Europe/Berlin) |
| `trustedPerson.name` | ja | ≤ 200 |
| `trustedPerson.phone`, `.email` | mindestens eines | Regeln wie oben |
| `publicNote`, `internalNote` | nein | ≤ 2.000 |
| `vatDeductible` | nein | `true`, `false` oder `null` |
| `insuredSums.*` (9 Felder) | ja | 0 bis 999999999.99, höchstens 2 Nachkommastellen |
| `totalSumNew` | System | Summe der 9 Beträge (FR-018) |
| `totalSumPrevious` | System | Start 0 (FR-019) |

Die Grenze 1900–2100 für Daten ist eine Planungsannahme.

### Regel Gesamtsummen

```text
Anlage:   totalSumNew = Summe(insuredSums);  totalSumPrevious = 0.00
Änderung: neu = Summe(insuredSums)
          falls neu ≠ totalSumNew:  totalSumPrevious = totalSumNew;  totalSumNew = neu
          sonst:                    beide unverändert
```

### Zustände

```text
(neu) ──anlegen──▶ ACTIVE ──archivieren──▶ ARCHIVED   (Endzustand)
```

- `ACTIVE`: lesen, ändern, archivieren.
- `ARCHIVED`: nur lesen (FR-028).
- Kein Löschen (FR-029).
- Speichern ohne inhaltliche Änderung: keine neue Version, kein Protokolleintrag.

## Sammlung `sequences` (Modul `mandate`)

`{ _id: "mandateNumber", next: int }`, Start 10000. Vergabe nur solange `next ≤ 99999`.

## Sammlung `change_log` (Modul `audit`, nur Einfügen und Lesen)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | |
| `occurredAt` | Instant | |
| `actorId` | UUID | Benutzer |
| `subjectType`, `subjectId` | Text, Text | `MANDATE`, Mandats-ID |
| `action` | `CREATED` \| `UPDATED` \| `ARCHIVED` | |
| `changes` 🔒 | Binär | Liste `{field, oldValue, newValue}` |

Anlage: alle Werte mit `oldValue = null`. Änderung: nur geänderte Felder einschließlich
Gesamtsummen. Archivierung: `status` von `ACTIVE` auf `ARCHIVED`.
**Index**: (`subjectId`, `occurredAt`).

## Sammlung `security_events` (Modul `audit`, nur Einfügen und Lesen)

`_id`, `occurredAt`, `type`, `userId` (nur wenn bekannt), `sourceAddress`, `correlationId`,
`subjectIds` (optional, Liste von Mandats-IDs), `factor` (optional: `PASSWORD`, `PASSKEY`,
`RECOVERY_CODE`). Zeitpunkte in UTC. Nie: Passwörter, Codes, Feldinhalte, eingegebene
Kennungen.

`type`: `LOGIN_PASSWORD_ACCEPTED`, `LOGIN_SUCCEEDED`, `LOGIN_FAILED`, `LOGIN_THROTTLED`,
`INITIAL_SETUP_COMPLETED`, `REAUTHENTICATED`, `RECOVERY_CODE_USED`,
`RECOVERY_CODES_REGENERATED`, `PASSWORD_CHANGED`, `PASSKEY_ADDED`, `PASSKEY_REMOVED`,
`SESSIONS_TERMINATED`, `SESSION_REVOKED`, `LOGOUT`, `ACCESS_DENIED`,
`MANDATE_NOT_ACCESSIBLE`, `ARCHIVED_CHANGE_REJECTED`, `INPUT_REJECTED`,
`USAGE_LIMIT_EXCEEDED`, `MANDATE_LIST_READ`, `MANDATE_READ`, `KEY_MAINTENANCE_PERFORMED`.

**Lesezugriffe** (FR-045): `MANDATE_LIST_READ` mit allen IDs der ausgegebenen Seite,
`MANDATE_READ` mit der ID des ausgegebenen Mandats (auch bei wiederholtem Absenden einer
Anlage). Der Eintrag wird vor der Antwort gespeichert; gelingt das nicht, werden keine
Mandatsdaten ausgegeben. **Index**: (`subjectIds`, `occurredAt`).

## Sammlung `accounts` (Modul `identity`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | = `ownerId` |
| `username` | Text | eindeutig; `[a-z0-9._-]{3,64}` |
| `role` | `OBMANN` | |
| `status` | `PENDING_PASSWORD` \| `PENDING_MFA` \| `ACTIVE` \| `DISABLED` | |
| `passwordHash` | Text | Argon2id |
| `setupDeadline` | Instant? | höchstens 7 Tage; gilt für `PENDING_PASSWORD` und `PENDING_MFA` (FR-005) |
| `webAuthnUserHandle` | Binär | zufällig, ohne Personenbezug |
| `recoveryCodes` | `{salt, hashes[]}`? | SHA-256 mit Zufallssalz (Codes haben 128 Bit); benutzte werden entfernt |
| `lastLoginAt` | Instant? | für den Hinweis nach der Anmeldung (FR-053) |
| `failedSinceLastLogin` | int | für den Hinweis; Rücksetzen bei vollständiger Anmeldung |

### Zustände

```text
PENDING_PASSWORD ──eigenes Passwort──▶ PENDING_MFA ──Passkey registriert und
                                                     Ersatzcodes quittiert──▶ ACTIVE
DISABLED: wird nur außerhalb dieses Features gesetzt oder aufgehoben
Nach Ablauf von setupDeadline ist in PENDING_* keine Anmeldung mehr möglich
```

Ohne Quittierung bleibt das Konto `PENDING_MFA`; die nächste Anmeldung führt zur
Passkey-Registrierung bzw. erzeugt die Ersatzcodes neu. Wird ein Konto gesperrt oder zurückgesetzt, enden alle Sitzungen mit der
nächsten Anfrage (FR-038). Mehrere gleichzeitige Sitzungen sind erlaubt (FR-039).

## Sammlung `passkeys` (Modul `identity`)

`credentialId` (eindeutig), `webAuthnUserHandle`, öffentlicher Schlüssel, Signaturzähler,
`label` (≤ 100), Transportwege, Sicherungsmerkmale, `createdAt`, `lastUsedAt`. Enthält keine
Geheimnisse und keine Biometrie. Entfernen ist erlaubt, solange mindestens ein Eintrag bleibt.

## Sammlung `login_throttles` (Modul `identity`)

Je (Konto-Schlüssel, Zählweg): Zahl der Fehlversuche und `nextAllowedAt`. Zählweg ist die
`deviceRef` eines bekannten Geräts oder `UNKNOWN`. Der Konto-Schlüssel ist ein Hash der
Kennung, damit sich unbekannte Kennungen gleich verhalten. Ablauf per TTL 24 Stunden nach dem
letzten Fehlversuch (FR-003).

## Sammlung `known_devices` (Modul `identity`)

`deviceRef`, `tokenHash` (SHA-256, eindeutig), `userId`, `createdAt`, `lastSuccessAt`; Ablauf
per TTL 180 Tage nach `lastSuccessAt`. Eindeutig je (`tokenHash`, `userId`), damit ein
gemeinsam genutzter Browser für mehrere Konten bekannt sein kann. Höchstens 10 je Konto;
Entfernen nach FR-062.

## Sammlung `usage_limits` (Modul `web`)

Zähler je (Benutzer, Art, Zeitfenster) für FR-056; atomar erhöht; Ablauf per TTL.

| Art | Grenze | Zeitfenster | zählt |
|-----|--------|-------------|-------|
| `MANDATE_CREATE` | 10 | Kalendertag (Europe/Berlin) | nur wirksame Anlagen |
| `MANDATE_CHANGE` | 20 | Kalendertag (Europe/Berlin) | wirksame Änderungen und Archivierungen |
| `MANDATE_READ` | 300 | 10 Minuten | jeder Abruf (Liste, Öffnen) |

## Sammlung `sessions` (Modul `identity`)

Von Spring Session verwaltet; Sitzungs-ID mit 256 Bit Zufall. Enthält Benutzer-ID,
Anmeldeschritt, Berechtigungen mit Zeitpunkt je Faktor, Anmeldezeitpunkt, `sessionRef`
(eigene Zufallskennung für die Übersicht), `deviceRef`, Browserkennung und Quelladresse. Ablauf per TTL.
