# Datenmodell: Organisation

**Spec**: [spec.md](spec.md) · **Research**: [research.md](research.md)

Alle Sammlungen gehören dem Modul `organisation` (research R1). Keine enthält Mandatsinhalte
oder Schlüssel; die Angaben sind nicht verschlüsselt, weil sie öffentlich angezeigt werden
(FR-008, FR-009).

## `organisation` (genau ein Dokument)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | String | immer `"organisation"`; erzwingt höchstens eine Organisation (FR-001, R3) |
| `name` | String | 3–150 Zeichen, NFC, Positivliste (R5) |
| `shortName` | String | 2–30 Zeichen, NFC, Positivliste |
| `accessContact.label` | String | 2–80 Zeichen, NFC, Positivliste |
| `accessContact.email` | String? | R5; mindestens eins aus `email`, `phone` |
| `accessContact.phone` | String? | R5 |
| `version` | Long | 0 bei Anlage, +1 je Änderung (FR-012) |
| `createdAt` | Instant | Zeitpunkt der Anlage |
| `createdBy` | UserId | Administrator der Anlage |
| `lastChangedAt` | Instant | = `createdAt` bis zur ersten Änderung |
| `lastChangedBy` | UserId | = `createdBy` bis zur ersten Änderung |

Zustände: **fehlt** (kein Dokument) → **angelegt**. Es gibt keinen Übergang zurück (keine
Löschung, Spec Edge Cases).

## `organisation_history`

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | zufällig; steht in `subjectIds` des Sicherheitsereignisses |
| `occurredAt` | Instant | |
| `userId` | UserId | Administrator |
| `action` | Enum | `CREATED`, `CHANGED` |
| `changes` | Liste | je Feld `{ field, before?, after? }`; `field` aus `NAME`, `SHORT_NAME`, `ACCESS_CONTACT_LABEL`, `ACCESS_CONTACT_EMAIL`, `ACCESS_CONTACT_PHONE` |
| `expiresAt` | Instant | `occurredAt` + 731 Tage; TTL-Index (FR-016) |

Nur anhängen; die Rolle `veraApp` hat kein `update` und kein `remove` (R11).

## Sicherheitsereignisse (Sammlung `security_events`, Modul `audit`)

| Typ | Details | `subjectIds` |
|-----|---------|--------------|
| `ORGANISATION_CREATED` | `kind` = `ALL` | ID des Verlaufseintrags |
| `ORGANISATION_CHANGED` | `kind` = geänderte Feldgruppen als Konstante, z. B. `NAME_SHORT_NAME` | ID des Verlaufseintrags |
| `ACCESS_DENIED` | `reason` = `ORGANISATION_MISSING` (Einladungscode ohne Organisation) bzw. bestehende Gründe bei fehlender Rolle | – |
| `INPUT_REJECTED` | wie 001 | – |

## Abgeleitete Daten

- **Kontextwörter** (R7): im Speicher von `organisation`, neu berechnet bei Anlage, Änderung und
  Start; nicht gespeichert.

## Indizes

- `organisation_history`: `{ expiresAt: 1 }` mit `expireAfterSeconds: 0`; `{ occurredAt: -1 }`
  für die Liste.
