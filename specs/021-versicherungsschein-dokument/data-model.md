# Data Model: Versicherungsschein als DIN-A4-Dokument

## MandateVersionDocument (neu, Sammlung `mandate_version_documents`)

Anwendung: einfügen, lesen, mit dem Mandat löschen, nie ändern (wie `mandate_versions`).

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | String | gleich der ID der Version |
| `mandateId`, `number` | String, int | eindeutig zusammen; wie die Version |
| `content` | verschlüsselt, gebunden an `mandateId/number` | das PDF zum Abschluss (FR-002) |
| `sha256` | Text | Prüfsumme der Klartextdatei, vor Auslieferung verglichen |
| `size` | int | Bytes, höchstens 5 MB (sonst Abschluss abgelehnt, FR-002) |
| `createdAt` | Zeitpunkt | = Abschluss der Version |

Aufbewahrung: bleibt bei der Kürzung (X+4) unverändert, gelöscht mit dem Mandat (FR-015).

## Letterhead (organisation, Dokument `letterhead`)

| Feld | Typ | Regel |
|------|-----|-------|
| `website` | Text ≤ 200, optional | |
| `managerName` | Text ≤ 200, optional | Geschäftsführer |
| `officeAddress` | Text ≤ 300, optional | Anschrift der Geschäftsstelle, mehrzeilig |
| `officePhone` | Text ≤ 30, optional | |
| `chairman` | Text ≤ 200, optional | 1. Vorsitzender |
| `board` | Text ≤ 500, optional | weitere Vorstandsmitglieder, mehrzeilig |
| `bankAccountHolder`, `bankIban`, `bankName` | Text, optional | Bankverbindung des Vereins; IBAN geprüft wie 007 |
| `mutualityText` | Text ≤ 500, Pflicht | Voreinstellung FR-018 |
| `taxNoticeText` | Text ≤ 500, Pflicht | Voreinstellung FR-018 |
| `receiptText` | Text ≤ 500, Pflicht | Voreinstellung FR-018 |
| `version`, `lastChangedAt`, `lastChangedBy` | | wie `sum_limits` |

## SumLimits (organisation, erweitert)

| Feld | Typ | Regel |
|------|-----|-------|
| `tractorValueLimit` | Betrag | 0,01 ≤ x ≤ 10.000.000,00, zwei Nachkommastellen, Voreinstellung 50.000,00; Verlauf `TRACTOR_VALUE_LIMIT` |

## MachineType (011, erweitert)

| Wert | Bezeichnung |
|------|-------------|
| `COMBINE_HARVESTER` | Mähdrescher |

## Dokument (beim Abschluss erzeugt)

Seite 1 Versicherungsschein, ab Seite 2 Inhalt; beim Abschluss aus Schnappschuss, Art, „gültig
ab“, Gesamtsummen, aktuellem Briefkopf, Benutzerkennung der Vertrauensperson (bis #74), Bankname
mit BIC und Grenze für Schlepper erzeugt (FR-002, FR-012). Beträge kaufmännisch auf ganze Euro.
