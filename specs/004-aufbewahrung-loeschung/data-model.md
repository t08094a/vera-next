# Datenmodell: Aufbewahrung und Löschung

Ergänzt [001 data-model.md](../001-mandatsverwaltung/data-model.md),
[002](../002-kontofreigabe/data-model.md) und [003](../003-kontoverwaltung/data-model.md).
Zeitpunkte sind in UTC gespeichert, Kalendergrenzen gelten in Europe/Berlin. J ist das laufende
Jahr. Rechte je Rolle stehen in research R2.

## Begriffe (Oberfläche → Code)

| Oberfläche | Code |
|------------|------|
| Löschlauf | `RetentionRun`, Prozess `RetentionApplication run` |
| Löschsperre | `DeletionHold`, Sammlung `deletion_holds` |
| Aufhebung (angesetzt, wirksam ab) | `liftRequestedAt`, `liftEffectiveAt` |
| Freigabe | `RetentionApproval`, Sammlung `retention_approvals` |
| Löschnachweis | `DeletionRecord`, Sammlung `deletion_records` |
| Löschung nicht pflichtiger Angaben | Regel `REDUCE`, `retention.reducedAt` |
| Einschränkung | Regel `RESTRICT`, `retention.restrictedAt` |
| vollständige Löschung | Regel `ERASE`, Grabstein |

## Sammlung `mandates` (Änderungen, Modul `mandate`)

| Feld | Typ | Regel |
|------|-----|-------|
| `retention.reducedAt` | Instant? | gesetzt durch `REDUCE`; danach fehlen die nicht pflichtigen Felder (R4) im Inhalt und `documentsHandedOverOn` |
| `retention.restrictedAt` | Instant? | nur mit `vera.retention.restriction-enabled` (R14); Mandat gilt für Vertrauenspersonen als nicht vorhanden |
| `erased` | bool? | `true` nach `ERASE` bzw. `ERASE_RESIDUE`; Grabstein, ohne Zeitpunkt (FR-007) |

**Grabstein** (`status = DELETED`, `erased = true`): nur `_id`, `mandateNumber`, `status`,
`erased`, `version` und die zufällige, technische `creationRequestId` (ohne Personenbezug; nötig
für den eindeutigen Index mit `ownerId`, der sonst nur einen Grabstein zuließe). Zeitpunkte bleiben nicht erhalten; den Zeitpunkt belegt allein der
Löschnachweis, solange er besteht (FR-007, FR-008). Der eindeutige Index auf `mandateNumber` und der Zähler
`sequences` halten die Nummer dauerhaft belegt (FR-007).

**Neue Indizes**: (`status`, `deletedAt`) für `ERASE_RESIDUE`; (`retention.reducedAt`) als
dünner Index.

### Zustände

```text
ACTIVE ──Archivierung (001)──▶ ARCHIVED
ARCHIVED ──1.1. X+4, REDUCE──▶ ARCHIVED + reducedAt
ARCHIVED(+reducedAt) ──1.1. X+4, RESTRICT (nur mit Export)──▶ ARCHIVED + restrictedAt
ARCHIVED(…) ──1.1. X+11, ERASE──▶ DELETED + erased (Grabstein, Protokoll entfernt)
ACTIVE ──Fehlanlage/Widerspruch (001)──▶ DELETED (Inhalt, Schlüssel entfernt; Protokoll ohne Werte)
DELETED ──1.1. des 4. Jahres nach deletedAt, ERASE_RESIDUE──▶ DELETED + erased (deletedAt entfernt)
```

Jeder Übergang des Löschlaufs: eine Transaktion, bedingt auf `version`, keine wirksame Sperre
(Instanz oder `M-<Nummer>`), Wächter erhöht (R5a), Löschnachweis geschrieben. `REDUCE` vor
`ERASE` ist nicht nötig. Ein Mandat, das bei der ersten Prüfung schon X+11 erreicht hat, wird
gleich vollständig gelöscht.

### Feldklassen (`RetentionFields`, research R4)

| Klasse | Felder (Pfade wie `MandateContent.values()` bzw. Dokument) |
|--------|-------------------------------------------------------------|
| pflichtig | `policyholder.company`, `policyholder.firstName`, `policyholder.lastName` (seit 028, vorher `policyholder.name`), `address.street`, `address.houseNumber`, `address.postalCode`, `address.city`, `directDebit`, `bankAccount.accountHolder`, `bankAccount.iban`, `validFrom`, `insuredSums.*`, `mandateNumber`, `termination.*`, `status`, `vatDeductible` (seit 018 FR-008), `commercialOperation` und `positions.*.singleItem.*` (seit 019 FR-016) |
| nicht pflichtig | `policyholder.contact.phone`, `policyholder.contact.mobile`, `policyholder.contact.email`, `memberSince`, `publicNote`, `internalNote`, `documentsHandedOverOn` |

Jedes Feld von `MandateContent.values()` und jedes Dokumentfeld gehört genau einer Klasse an.
Das prüft der Test `RetentionFieldsTest`.

## Sammlung `change_log` (Änderungen, Modul `audit`)

- `REDUCE`: In jedem Eintrag des Mandats werden aus den entschlüsselten `changes` die
  Änderungen nicht pflichtiger Felder entfernt; der Rest wird neu verschlüsselt. Bleibt nichts,
  entfällt `changes`. `fields` (Feldnamen) bleibt.
- `ERASE` und `ERASE_RESIDUE`: Alle Einträge mit `subjectId = Mandats-ID` werden entfernt.
- Sonst unverändert; die Webanwendung darf weiterhin nur lesen und ergänzen.

## Sammlung `security_events` (Änderungen, Modul `audit`)

| Index | Regel |
|-------|-------|
| `occurredAt`, TTL 731 Tage (neu) | FR-013, gilt für alle Ereignisse einschließlich Lesezugriffen |
| `expiresAt`, TTL 0 (besteht) | kürzere Fristen aus 002/003 |

### Neue Typen

Nie mit Vermerk, Mandatsinhalt oder IDs einer Freigabeliste.

| Typ | Benutzer | Details | Anlass |
|-----|----------|---------|--------|
| `DELETION_HOLD_SET` | Administrator | `scope`, `mandateNumber`?, `kind` | FR-011 |
| `DELETION_HOLD_LIFT_REQUESTED` | Administrator | `scope`, `mandateNumber`? | FR-011 |
| `DELETION_HOLD_LIFT_REVOKED` | Administrator | `scope`, `mandateNumber`? | FR-011 |
| `DELETION_HOLD_LIFTED` | `SYSTEM` | `scope`, `mandateNumber`? | Wirksamwerden, Löschlauf |
| `RETENTION_ACTION_REJECTED` | Benutzer | `action` (`HOLD_SET`, `HOLD_LIFT`, `HOLD_LIFT_REVOKE`, `APPROVE`, `CONFIRM_HOLDS`), `reason` (`HOLD_EXISTS`, `LIFT_ALREADY_REQUESTED`, `NO_LIFT_REQUESTED`, `INVALID_INPUT`, `REAUTHENTICATION_REQUIRED`, `APPROVAL_NOT_PENDING`, `NO_RESTORE_IN_PROGRESS`, `ALREADY_CONFIRMED`) | abgewiesene Vorgänge im Controller (FR-011a); fehlende Rolle: `ACCESS_DENIED` der Filterkette |
| `RETENTION_RESTRICTION_ENABLED` | `SYSTEM` | – | erster Lauf mit eingeschalteter Einschränkung (FR-010a) |
| `RETENTION_APPROVAL_REQUESTED` | `SYSTEM` | `count` | FR-005a |
| `RETENTION_APPROVED` | Administrator | `count` | FR-005a |
| `RETENTION_RUN_FAILED` | `SYSTEM` | `reason` | FR-009 |
| `RETENTION_RUN_MISSED` | `SYSTEM` | – | FR-009, höchstens 1 je Tag |
| `RETENTION_RESTORE_STARTED` | `OPERATOR` | – | FR-016 |
| `RETENTION_HOLDS_CONFIRMED` | Administrator | – | FR-016 |
| `RETENTION_RESTORE_COMPLETED` | `SYSTEM` | – | FR-016 |

## Sammlung `deletion_holds` (neu, Modul `retention`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | Text | `INSTANCE` oder `M-` + Mandatsnummer (`M-10000` … `M-99999`); damit höchstens eine Sperre je Umfang |
| `scope` | `INSTANCE \| MANDATE` | |
| `mandateNumber` | int? | nur bei `MANDATE`; 10000–99999; **ohne** Prüfung, ob es das Mandat gibt (Klärung 1) |
| `reasonKind` | `TAX_AUDIT \| CLAIM \| OTHER_LEGAL` | Außenprüfung, Anspruch, sonstiger gesetzlicher Grund |
| `note` | Text | 1–200 Zeichen, `[\p{L}0-9 .,\-/()]`, keine Steuerzeichen; nie in Ereignissen, Logs, Status |
| `setBy`, `setByName`, `setAt` | UUID, Text, Instant | `setByName` ist die Benutzerkennung für die Liste der Administratoren |
| `liftRequestedBy`, `liftRequestedByName`, `liftRequestedAt` | UUID?, Text?, Instant? | angesetzte Aufhebung |
| `liftEffectiveAt` | Instant? | `liftRequestedAt + 7 Tage` |

```text
(keine) ──setzen──▶ AKTIV
AKTIV ──aufheben──▶ AUFHEBUNG ANGESETZT (wirkt weiter)
AUFHEBUNG ANGESETZT ──zurücknehmen──▶ AKTIV
AUFHEBUNG ANGESETZT ──Löschlauf: liftEffectiveAt ≤ jetzt und selbst ≥ 7 Tage beobachtet (retention_observations)──▶ (entfernt)
```

## Sammlung `retention_state` (neu, Modul `retention`)

| `_id` | Felder | Regel |
|-------|--------|-------|
| `guard` | `seq` (long) | Wächter: jede ändernde Transaktion von Löschlauf, Sperren, Freigabe und Bestätigung erhöht ihn (R5a) |
| `state` | `restore`? {`startedAt`, `holdsConfirmedAt`?, `holdsConfirmedBy`?, `holdsConfirmedByName`?}, `monitorSince`, `lastMissedReportOn`? | `restore.startedAt` setzt `restored`, `holdsConfirmed*` die Webanwendung, `lastMissedReportOn` die Überwachung der Webanwendung |

## Sammlung `retention_observations` (neu, Modul `retention`)

Nur der Löschlauf liest und schreibt sie; die Webanwendung hat keinen Zugriff (research R2,
weil MongoDB Rechte nicht je Feld vergibt).

| `_id` | Felder | Regel |
|-------|--------|-------|
| `run` | `firstApprovalAt`?, `restrictionEnabledAt`?, `liftObservations` {Sperren-ID → {`requestedAt`, `firstSeenAt`}} | `liftObservations`: Eintrag beim ersten Lauf, der eine angesetzte Aufhebung sieht; `requestedAt` bindet ihn an genau diesen Antrag, ein neuer Antrag beginnt von vorn; entfernt, wenn die Aufhebung zurückgenommen oder wirksam ist |

## Sammlung `retention_approvals` (neu, Modul `retention`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | |
| `status` | `PENDING \| APPROVED \| EXECUTED \| SUPERSEDED` | höchstens eine `PENDING` oder `APPROVED` |
| `createdAt` | Instant | |
| `counts` | {`mandates`, `reduce`, `restrict`, `erase`, `eraseResidue`} | wird dem Administrator angezeigt; `mandates` zählt jedes Mandat einmal und ist maßgeblich für die Schwelle |
| `items` | Liste von `REGEL:Mandats-ID` | nie ausgegeben; Umfang der Freigabe. Der Lauf führt nur die Paare aus, die noch mit derselben Regel fällig sind; ist keines mehr fällig, wird die Freigabe `SUPERSEDED` und eine neue angefordert |
| `firstRun` | bool | Anlass „erster Lauf“ |
| `approvedBy`, `approvedByName`, `approvedAt` | UUID?, Text?, Instant? | |

```text
PENDING ──Administrator gibt frei──▶ APPROVED ──erfolgreicher Lauf──▶ EXECUTED
APPROVED ──Lauf bricht ab──▶ APPROVED (nächster Lauf setzt fort)
APPROVED ──kein Paar mehr mit derselben Regel fällig──▶ SUPERSEDED (neue PENDING)
PENDING ──neuer Lauf mit anderer Menge──▶ SUPERSEDED (neue PENDING)
```

Entfernt durch den Löschlauf 400 Tage nach `createdAt`.

## Sammlung `retention_runs` (neu, Modul `retention`)

| Feld | Typ |
|------|-----|
| `_id` | UUID |
| `startedAt`, `finishedAt` | Instant |
| `outcome` | `SUCCEEDED \| FAILED \| WAITING_FOR_APPROVAL \| WAITING_FOR_HOLD_CONFIRMATION` |
| `counts` | {`reduced`, `restricted`, `erased`, `residuesErased`, `recordsExpired`, `holdsLifted`} |
| `deferredByHold` | int |
| `pendingRestrictions` | int (R14) |
| `restrictionEnabled` | bool (FR-010a) |
| `errorCode` | Text? (Klassenname, ohne Inhalte) |

Entfernt durch den Löschlauf 400 Tage nach `startedAt`.

## Sammlung `deletion_records` (neu, Modul `retention`)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | UUID | |
| `mandateNumber` | int | |
| `kind` | `REDUCED \| RESTRICTED \| ERASED \| RESIDUE_ERASED` | |
| `rule` | `X_PLUS_4 \| X_PLUS_11 \| RESIDUE_PLUS_4` | |
| `occurredAt` | Instant | |
| `deleteFrom` | LocalDate | 1.1. des 4. Jahres nach `occurredAt` (FR-008) |

Ohne Vertrauensperson und Inhalte. Es gibt keine Schnittstelle für die Webanwendung. Der Lauf
entfernt die Nachweise ab `deleteFrom`, außer bei einer Sperre für die Instanz oder für
`M-<mandateNumber>`. Index (`deleteFrom`).

## Validierungsregeln (Modulgrenze)

| Eingabe | Regel |
|---------|-------|
| `scope` | `INSTANCE` oder `MANDATE` |
| `mandateNumber` | bei `MANDATE` Pflicht, ganze Zahl 10000–99999; bei `INSTANCE` verboten |
| `reasonKind` | Aufzählung oben |
| `note` | wie `deletion_holds.note`; Pflicht |
| Pfad `holdId` | `INSTANCE` oder `M-[0-9]{5}`, sonst `404` |
| Pfad `approvalId` | UUID, sonst `404`; nicht `PENDING` → `409 APPROVAL_NOT_PENDING` |
| unbekannte Felder | `400` (wie 001-T6) |
