# Datenmodell: Mandatsverwaltung

**Spec**: [spec.md](spec.md) · **API**: [contracts/openapi.yaml](contracts/openapi.yaml)

„🔒“ = anwendungsseitig mit dem Schlüssel des Mandats verschlüsselt, der seinerseits mit dem
Schlüssel der Organisation verschlüsselt ist (research R20). FR-Nummern verweisen auf die Spec.

## Begriffe (Oberfläche → Code)

| Fachbegriff | Code |
|-------------|------|
| Mandat / Mandatsnummer | `Mandate` / `mandateNumber` |
| Versicherungsnehmer (Kontaktdaten) | `policyholder` (`contact`) |
| Vertrauensperson (zuständiges Konto) | Rolle `TRUSTED_PERSON`; im Mandat `ownerId` |
| Unterlagen ausgehändigt am | `documentsHandedOverOn` |
| Einzugsermächtigung | `directDebit` |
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
| `ownerId` | UUID | genau eine Vertrauensperson, unveränderlich (FR-011, FR-012) |
| `status` | `ACTIVE` \| `ARCHIVED` \| `DELETED` | gespeicherter Stand |
| `deletedAt` | Instant? | nur bei `DELETED` |
| `termination` | Objekt? | `kind` (`ORDINARY` \| `ACQUIRER_IMMEDIATE` \| `ACQUIRER_YEAR_END` \| `NON_PAYMENT`; bis 042 auch `DEATH`, gelesen als `ORDINARY`), `endsOn` (Datum), `receivedOn` (fehlt bei `NON_PAYMENT`); `endsOn` vom System (FR-063), nur beim Ausschluss erfasst (FR-069); beim Ausschluss zugleich `status = ARCHIVED`; Fristbeginn für die spätere Löschung |
| `documentsHandedOverOn` | Datum? | nur beim Abschluss von Version 1 gesetzt ([033](../033-mandatsanlage-aushaendigung/data-model.md), ersetzt FR-071), danach nur mit Begründung berichtigt ([039](../039-aushaendigung-berichtigen/data-model.md)) |
| `sumsReviewedOn` | Datum? | Tag der letzten Überprüfung der Summen ohne Änderung; nur vom Server gesetzt ([040](../040-erinnerung-ueberpruefung/data-model.md)) |
| `dataKey` | Binär? | Schlüssel des Mandats, mit dem Schlüssel der Organisation verschlüsselt (R20); entfernt bei `DELETED` |
| `version` | long | Start 0, +1 je wirksamer Änderung |
| `creationRequestId` | UUID | gegen doppeltes Absenden (FR-021) |
| `createdAt`, `updatedAt` | Instant (UTC) | |
| `content` 🔒 | Binär? | `MandateContent` als JSON, mit `dataKey`; entfernt bei `DELETED` |

**Indizes**: eindeutig `mandateNumber`; eindeutig (`ownerId`, `creationRequestId`);
(`ownerId`, `status`, `mandateNumber`); (`status`, `termination.endsOn`) für die Archivierung.

### `MandateContent` und Feldregeln

Alle Texte: führende und nachfolgende Leerzeichen werden entfernt; leer gilt als fehlend.
Zulässig sind Buchstaben, Ziffern, Satzzeichen, Symbole und Leerzeichen nach Unicode;
Steuerzeichen sind verboten (in Bemerkungen sind Zeilenumbrüche erlaubt).

| Feld | Pflicht | Regel |
|------|---------|-------|
| `policyholder.company`, `.firstName`, `.lastName` | `company` oder `lastName` | je ≤ 200, Anzeige zusammen ≤ 200; `firstName` nur mit `lastName` (seit 028, vorher `policyholder.name`; [028 data-model.md](../028-mandatsliste-filtern/data-model.md)) |
| `policyholder.contact.phone`, `.mobile` | nein | ≤ 30; `[0-9 +\-/()]` |
| `policyholder.contact.email` | nein | gültiges Format, ≤ 254 |
| `address.street`, `.city` | ja | ≤ 200 |
| `address.houseNumber` | ja | ≤ 20 |
| `address.postalCode` | ja | genau 5 Ziffern |
| `directDebit` | ja | `true` oder `false` |
| `bankAccount.accountHolder` | genau bei `directDebit` | ≤ 200; sonst fehlt `bankAccount` (FR-070) |
| `bankAccount.iban` | genau bei `directDebit` | Großbuchstaben ohne Leerzeichen; seit 007 nur SEPA-Länder mit Länge und Aufbau ihres Landes und Prüfziffer mod 97 (specs/007-iban-pruefung/data-model.md) |
| `validFrom` | ja | ISO-Datum, 1900-01-01 bis 2100-12-31 |
| `memberSince` | nein | ab 1900-01-01, nicht in der Zukunft (Zeitzone Europe/Berlin) |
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
(neu) ──anlegen──▶ ACTIVE ──kündigen──▶ ACTIVE mit termination ──1.1. nach endsOn──▶ ARCHIVED
                     ▲                          │                                    (Endzustand)
                     └──────── zurücknehmen ────┘

ACTIVE (auch mit Kündigung) ──Ausschluss──▶ ARCHIVED (sofort)
```

- `ACTIVE` ohne Kündigung: lesen, ändern, kündigen, Ausschluss erfassen.
- Ausschluss (FR-069): aus `ACTIVE`, auch mit Kündigung; setzt `termination` mit `NON_PAYMENT`
  und sofort `ARCHIVED`.
- `ACTIVE` mit Kündigung: lesen, ändern, Kündigung zurücknehmen (FR-064), Ausschluss erfassen.
- `ARCHIVED`: nur lesen (FR-028); einzige Änderung ist der Widerruf der Einzugsermächtigung
  (027 FR-024).
- **Wirksamer Status** (FR-065): `ARCHIVED`, wenn gespeichert so oder wenn das Jahr von
  `termination.endsOn` vor dem heutigen Jahr (Europe/Berlin) liegt. Jede Prüfung und Ausgabe
  nutzt den wirksamen Status.
- `DELETED` (FR-066 bis FR-068): nur aus `ACTIVE` ohne `termination`; als Fehlanlage bis
  480 Stunden nach `createdAt`, durch Widerspruch bis zum Ablauf des 20. Tages nach
  `documentsHandedOverOn` (Eingang höchstens 14 Tage danach). `content` und `dataKey` werden
  entfernt, damit sind auch die Werte im Änderungsprotokoll unlesbar; der Eintrag bleibt mit Nummer, Zuständigem und
  `creationRequestId`, wird nie ausgegeben und verhält sich wie nicht vorhanden. Kein `remove`.
- Löschung nach Fristablauf ist ein eigenes Feature.
- Speichern ohne inhaltliche Änderung: keine neue Version, kein Protokolleintrag.

## Sammlung `sequences` (Modul `mandate`)

`{ _id: "mandateNumber", next: int }`, Start 10000. Vergabe nur solange `next ≤ 99999`.

## Sammlung `change_log` (Modul `audit`, nur Einfügen und Lesen)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | |
| `occurredAt` | Instant | |
| `actorId` | UUID? | Benutzer; leer bei `ARCHIVED` (Auslöser „System“) |
| `subjectType`, `subjectId` | Text, Text | `MANDATE`, Mandats-ID |
| `action` | `CREATED` \| `UPDATED` \| `TERMINATED` \| `TERMINATION_REVOKED` \| `TERMINATION_RECORDED_IN_ERROR`, `REVOCATION_RECORDED_IN_ERROR`, `LETTER_STORED`, `LETTER_REPLACED`, `LETTER_REMOVED` (030), `HANDOVER_CORRECTED` (039), `SUMS_REVIEWED` (040), `TRANSFERRED` (049) \| `ARCHIVED` \| `DELETED` \| `OBJECTED` | |
| `fields` | Liste | Namen der betroffenen Felder, unverschlüsselt |
| `changes` 🔒 | Binär? | Liste `{field, oldValue, newValue}`, mit dem `dataKey` des Mandats (R20) |
| `details` | Objekt? | nur bei `OBJECTED`: `documentsHandedOverOn`, `receivedOn` |

Anlage: alle Werte mit `oldValue = null`. Änderung: nur geänderte Felder einschließlich
Gesamtsummen. Kündigung, Ausschluss und Rücknahme: `kind`, `endsOn` und, falls vorhanden,
`receivedOn`. Löschung (`DELETED`) und Widerspruch (`OBJECTED`): keine Werte, nur `fields`; mit dem
Entfernen des `dataKey` werden die Werte aller Einträge des Mandats unlesbar (FR-067). Archivierung: `status` von
`ACTIVE` auf `ARCHIVED`.
**Index**: (`subjectId`, `occurredAt`).

## Sammlung `security_events` (Modul `audit`, nur Einfügen und Lesen)

`_id`, `occurredAt`, `type`, `userId` (nur wenn bekannt), `sourceAddress`, `correlationId`,
`subjectIds` (optional, Liste von Mandats-IDs), `factor` (optional: `PASSWORD`, `PASSKEY`,
`RECOVERY_CODE`). Zeitpunkte in UTC. Nie: Passwörter, Codes, Feldinhalte, eingegebene
Kennungen.

`type`: `LOGIN_PASSWORD_ACCEPTED`, `LOGIN_SUCCEEDED`, `LOGIN_FAILED`, `LOGIN_THROTTLED`,
`LOGIN_CONCURRENT_ATTEMPT`, `INITIAL_SETUP_COMPLETED`, `REAUTHENTICATED`, `RECOVERY_CODE_USED`,
`RECOVERY_CODES_REGENERATED`, `PASSWORD_CHANGED`, `PASSKEY_ADDED`, `PASSKEY_REMOVED`,
`SESSIONS_TERMINATED`, `SESSION_REVOKED`, `LOGOUT`, `ACCESS_DENIED`,
`MANDATE_NOT_ACCESSIBLE`, `ARCHIVED_CHANGE_REJECTED`, `DELETION_REJECTED`, `INPUT_REJECTED`,
`USAGE_LIMIT_EXCEEDED`, `MANDATE_LIST_READ`, `MANDATE_READ`, `KEY_MAINTENANCE_PERFORMED`.

**Lesezugriffe** (FR-045): `MANDATE_LIST_READ` mit allen IDs der ausgegebenen Seite (seit 028 bei gesetztem Filterbegriff mit
`scope=FILTERED`, nie mit dem Begriff),
`MANDATE_READ` mit der ID des ausgegebenen Mandats (auch bei wiederholtem Absenden einer
Anlage). Der Eintrag wird vor der Antwort gespeichert; gelingt das nicht, werden keine
Mandatsdaten ausgegeben. **Index**: (`subjectIds`, `occurredAt`).

## Sammlung `accounts` (Modul `identity`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | = `ownerId` |
| `username` | Text | eindeutig; `[a-z0-9._-]{3,64}` |
| `role` | `TRUSTED_PERSON` | Vertrauensperson |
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
`label` (≤ 100), Transportwege, Sicherungsmerkmale, `createdAt`, `lastUsedAt`, Attestierung der
Registrierung (`attestationObject`, `attestationClientDataJSON`; braucht die Prüfung der Anmeldung). Enthält keine
Geheimnisse und keine Biometrie. Entfernen ist erlaubt, solange mindestens ein Eintrag bleibt.

## Sammlung `login_throttles` (Modul `identity`)

Je (Konto-Schlüssel, Zählweg): Zahl der Fehlversuche und `nextAllowedAt`. Zählweg ist die
`deviceRef` eines bekannten Geräts oder `UNKNOWN`. Der Konto-Schlüssel ist ein Hash der
Kennung, damit sich unbekannte Kennungen gleich verhalten. Ablauf per TTL 24 Stunden nach dem
letzten Fehlversuch (FR-003). Während ein Passwort oder Ersatzcode geprüft wird, belegt der
Versuch den Zählweg (`claimedUntil`, höchstens 30 Sekunden, und `claimToken`); der Ablauf reicht
mindestens bis zum Ende der Belegung. Ein Versuch auf einem belegten Zählweg erhält dieselbe
Antwort wie während einer Wartezeit und wird als `LOGIN_CONCURRENT_ATTEMPT` protokolliert.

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
| `MANDATE_CHANGE` | 20 | Kalendertag (Europe/Berlin) | wirksame Änderungen, Kündigungen, Ausschlüsse, Rücknahmen, Löschungen und Widersprüche |
| `MANDATE_READ` | 300 | 10 Minuten | jedes Öffnen |
| `MANDATE_LIST` (seit 028) | 300 | 10 Minuten | jeder Abruf der Liste, auch abgewiesene |
| `SIGNED_DOCUMENT_CHANGE` (seit 044) | 100 | Kalendertag (Europe/Berlin) | Ablegen, auch nach dem Inhalt abgewiesene Dateien, und Entfernen unterschriebener Dokumente |

## Sammlung `sessions` (Modul `identity`)

Von Spring Session verwaltet; Sitzungs-ID mit 256 Bit Zufall. Enthält Benutzer-ID,
Anmeldeschritt, Berechtigungen mit Zeitpunkt je Faktor, Anmeldezeitpunkt, `deviceRef`,
Browserkennung (höchstens 300 Zeichen), Quelladresse und die Zeitpunkte der erneuten Anmeldung
(Passwort, Abschluss mit zweitem Faktor; je 5 Minuten gültig, FR-051, FR-052). Die `sessionRef` der
Übersicht wird nicht gespeichert, sondern per Einweg-Hash (SHA-256, 128 Bit) aus der Sitzungs-ID
abgeleitet; sie verrät die Sitzungs-ID nicht und folgt jedem Wechsel der ID. Ablauf per TTL.
