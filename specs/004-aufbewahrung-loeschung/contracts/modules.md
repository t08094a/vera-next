# Modulverträge – Ergänzung zu 001 bis 003

Ergänzt [001 modules.md](../../001-mandatsverwaltung/contracts/modules.md),
[002](../../002-kontofreigabe/contracts/modules.md) und
[003](../../003-kontoverwaltung/contracts/modules.md). Neu ist das Modul `retention`
(research R1).

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `retention` (neu) | `shared`, `audit`, `identity`, `mandate` | Löschlauf, Löschsperren, Freigabe, Wiederherstellung, Überwachung, Einstieg `RetentionApplication` | `deletion_holds`, `retention_approvals`, `retention_state`, `retention_observations`, `retention_runs`, `deletion_records` |
| `mandate` | `shared`, `protection`, `audit` | veröffentlicht `MandateRetention`; Einschränkung im Lesepfad; `retentionReduced` | Felder `retention.*`, `erased` |
| `audit` | `shared`, `protection` | veröffentlicht `ChangeLogRetention`; TTL auf `security_events.occurredAt`; neue Ereignistypen | – |
| `identity` | `shared`, `audit` | veröffentlicht `RecentReauthentication` | – |

`mandate` und `audit` kennen `retention` nicht. Den Filter für `/api/mandates/**` bei einer
Wiederherstellung registriert `retention`.

## `mandate`

```text
MandateRetention                          // nur Modul retention; Rolle veraRetention für ändernde Methoden
  List<DueMandate> findDue(LocalDate today, boolean restrictionEnabled)   // REDUCE, RESTRICT, ERASE, ERASE_RESIDUE
  boolean reduce(String mandateId, long version, Instant now)      // MANDATORY-Transaktion; false bei veralteter Version
  boolean restrict(String mandateId, long version, Instant now)    // MANDATORY
  boolean erase(String mandateId, long version, Instant now)       // MANDATORY; entfernt auch das Protokoll
  boolean eraseResidue(String mandateId, long version, Instant now)// MANDATORY
DueMandate(String mandateId, int mandateNumber, long version, DueRule rule)
DueRule { REDUCE, RESTRICT, ERASE, ERASE_RESIDUE }
```

- `findDue` gibt keine Inhalte zurück, nur ID, Nummer, Version und Regel.
- Die ändernden Methoden rufen `ChangeLogRetention` in derselben Transaktion auf.
- `MandateRetention` hat keinen HTTP-Endpunkt. Der Webteil von `retention` nutzt die
  Schnittstelle nicht; das prüft ein Architekturtest (Klärung 1: kein Rückschluss auf den
  Bestand).

## `audit`

```text
ChangeLogRetention                         // nur Modul mandate im Auftrag von retention
  int stripValues(String subjectId, Set<String> fields, WrappedDataKey key)   // MANDATORY; mit Gleichheitsprüfung des Rests
  int removeAll(String subjectId)                                             // MANDATORY
```

`SecurityEventType` wird um die Typen aus [data-model.md](../data-model.md) ergänzt.
`ChangeActor.system()` darf weiterhin nur `ARCHIVED` erzeugen; der Löschlauf schreibt keine
Protokolleinträge (research R5).

## `identity`

```text
RecentReauthentication
  boolean bothFactorsWithin5Minutes(HttpServletRequest request)
```

## `retention`

Veröffentlicht nichts für andere Module. Einstieg `RetentionApplication` (ohne Web-Server) mit
den Befehlen `run`, `status` und `restored`. Verbindung über `VERA_RETENTION_MONGODB_URI`
(Rolle `veraRetention`). Ohne diese Variable startet der Prozess nicht. Die Webanwendung
verbindet sich nie mit dieser Rolle.

Intern (Paket `retention.internal`): `RetentionRun`, `HoldGuard` (Wächter, R5a),
`DeletionHolds` (Webteil), `RetentionApprovals`, `RestoreState`, `RestoreFilter`,
`RunMonitor` (stündliche Prüfung in der Webanwendung), `RetentionIndexes`, `RetentionController`.

## Architekturregeln (neu)

- Nur `retention` darf `MandateRetention` nutzen, und nur `mandate` darf `ChangeLogRetention`
  nutzen.
- Klassen in `retention.internal.web` hängen nicht von `MandateRetention` ab.
- `RetentionApplication` und die Klassen des Löschlaufs werden in der Webanwendung nicht
  geladen (`@ConditionalOnProperty vera.retention.process`).
