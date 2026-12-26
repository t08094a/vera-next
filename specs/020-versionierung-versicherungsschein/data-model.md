# Data Model: Versionierung des Versicherungsscheins

Grundlage: [research.md](research.md) R1–R10.

## Versicherungsschein und Stammdaten (Abgrenzung, FR-003, FR-004)

| Teil | Felder von `MandateContent` |
|------|-----------------------------|
| Versicherungsschein (nur in offener Version änderbar) | `positions`, `groups`, `buildings`, `insuredSums.precautionaryCover`, `insuredSums.fireBrigadeCosts`, `insuredSums.clearanceAndSalvageCosts`, `vatDeductible`, `commercialOperation`, `policyholder.company`, `policyholder.firstName`, `policyholder.lastName` (seit 028), `publicNote` (Summen 1 bis 4 folgen den Positionen, 017) |
| Stammdaten (jederzeit) | `policyholder.contact.*`, `address.*`, `directDebit`, `bankAccount.*`, `memberSince`, `internalNote`; am Dokument `documentsHandedOverOn` |
| „gültig ab“ des Mandats (nur bis Abschluss von V1) | `validFrom`; wird zum `MandateVersion.validFrom` von V1 und steht danach fest (FR-004) |

## MandateDocument (bestehend)

| Feld | Typ | Regel |
|------|-----|-------|
| `openVersion` | Objekt, nullable | `{ number: int ≥ 1, startedAt: Instant }`; höchstens eine (FR-001); technisch, keine personenbezogenen Daten |

## MandateVersion (neu, Sammlung `mandate_versions`; Anwendung: einfügen, lesen, mit dem Mandat löschen, nie ändern)

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | String | zufällig |
| `mandateId` | String | Index mit `number`, eindeutig |
| `number` | int | 1, 2, … lückenlos je Mandat |
| `status` | `CLOSED` | abgeschlossen; „aufgehoben“ kommt mit #94 als eigener Eintrag (Zeitpunkt, Grund, Bezug), die Version ändert sich nicht (FR-006) |
| `startedAt`, `closedAt` | Instant | Beginn und Abschluss |
| `validFrom` | LocalDate | V1: „gültig ab“ des Mandats; ab V2: heute ≤ x ≤ heute + `versionValidFromMonths` Monate, ≥ `validFrom` der Vorversion (FR-005, FR-019) |
| `kind` | `NEW` \| `INCREASE` \| `DECREASE` \| `DATA_CHANGE` | abgeleitet aus `totalSumNew` gegen Vorversion (FR-009) |
| `totalSumNew`, `totalSumPrevious` | BigDecimal | Gesamtsumme dieser und der Vorversion (V1: 0) |
| `dataKeyVersion` | – | wie Mandat; Schlüssel ist der des Mandats |
| `content` | verschlüsselt, gebunden an `mandateId` und `number` | Schnappschuss `MandateContent` zum Abschluss (Versicherungsschein und alle Stammdaten, FR-004, FR-021) |
| `summary` | verschlüsselt, gebunden an `mandateId` und `number` | `VersionSummary` (FR-011, FR-021) |
| `retention` | Objekt, nullable | Marken der Kürzung wie am Mandat (004) |

## VersionSummary (verschlüsselt, Teil der Version)

| Teil | Inhalt |
|------|--------|
| `positions` | Einträge `{id, change: ADDED\|CHANGED\|REMOVED, title, fields: [{field, before, after}]}`; Felder wie `Position.putValues` ohne Foto und Sortierreihenfolge, Gruppe als Name |
| `groups`, `buildings` | Einträge `{id, change: ADDED\|RENAMED\|REMOVED, name, before, after}` |
| `values` | `{field, before, after}` für Einzelwerte 5 bis 7, `vatDeductible`, `commercialOperation`, `policyholder.company`, `policyholder.firstName`, `policyholder.lastName` (seit 028), `publicNote` |
| `totals` | `{before, after}` Gesamtsumme neu |

Netto: Basis ist der letzte Schnappschuss (bei V1 leer); Elemente, die in Basis und Entwurf fehlen,
gibt es nicht; gleiche Werte erscheinen nicht (FR-007).

## Historie (abgeleitet, nicht gespeichert)

Je Element (Position, Gruppe, Raum, Gebäude) die Einträge aller Zusammenfassungen in
Versionsreihenfolge: `{versionNumber, closedAt, change}` (FR-008).

## Wirksamer Stand (abgeleitet)

`effective(stichtag) = Stammdaten(aktueller Inhalt) + Versicherungsschein(Schnappschuss mit
höchstem validFrom ≤ stichtag)`; ohne solche Version keiner (FR-018). Stichtag Europe/Berlin:
Beitrag Tag der Erzeugung, Export Tag des Exports, Abschreibung heute.

## Zustände

```text
(Anlage) → V1 offen ──Abschluss──▶ V1 abgeschlossen ──aktualisieren──▶ V2 offen
                                         ▲                                   │
                                         └────────────Verwerfen──────────────┤
                                                                             └─Abschluss─▶ V2 abgeschlossen
Archivierung: offene Version bleibt als Entwurf, nur lesbar (FR-020)
```

## Einstellung (organisation, Dokument `sum_limits`)

| Feld | Typ | Regel |
|------|-----|-------|
| `versionValidFromMonths` | int | 1 bis 36, Voreinstellung 12; Verlaufsfeld `VERSION_VALID_FROM_MONTHS` |

## Aufbewahrung (004)

Felder der Versionen folgen den Klassen von `RetentionFields` (pflichtig bis X+10, nicht pflichtig
ab X+4 auch in Schnappschüssen und Zusammenfassungen gelöscht); `mandateId`, `number`, `status`,
Zeitpunkte, `validFrom`, `kind`, Summen: pflichtig. Fehlanlage und Widerspruch löschen die
Versionen sofort mit dem Mandat; eingeschränkte Verarbeitung gilt auch für sie (FR-014).
