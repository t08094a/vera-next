# Data Model: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

Keine neue Sammlung, keine Migration, keine neuen Rechte der Datenbankrolle.

## Kündigung (`mandates.termination`, `mandates.pastTerminations[]`)

| Feld | Regel | Klasse (004) |
|------|-------|--------------|
| `zeroVersion` | optional; Nummer der 0-€-Version dieser Kündigung; bleibt in der früheren Kündigung stehen | aufbewahrungspflichtig |

Ein Ausschluss übernimmt sie von der ersetzten Kündigung. Hat die geltende Kündigung eine `zeroVersion`, steht das Mandat auf 0,00 €.

## Aufhebung (`mandates.liftedVersions[]`)

| Feld | Regel | Klasse (004) |
|------|-------|--------------|
| `number` | Nummer einer abgeschlossenen 0-€-Version, eindeutig | aufbewahrungspflichtig |
| `liftedAt` | Zeitpunkt der Aufhebung | aufbewahrungspflichtig |
| `reason` | `REVOKED` (Rücknahme) oder `RECORDED_IN_ERROR` (Kündigung irrtümlich erfasst) | aufbewahrungspflichtig |

Fehlt die Liste, ist keine Version aufgehoben. Sie entfällt mit dem Mandat bei Löschung nach 004.

## 0-€-Version (`mandate_versions`, unverändert)

`positions` leer, neun Summen 0,00 €, übriger Versicherungsschein wie zuvor; `kind` `DECREASE`; `startedAt` gleich `closedAt`.

`validFrom`: vom späteren Tag aus heute und „gültig ab“ der vorigen geltenden Version bis zum früheren aus Vertragsende und heute plus
Grenze der Einstellung (020 FR-019), beide eingeschlossen.

## Zustände

| Zustand | Erkennbar an | Übergang |
|---------|--------------|----------|
| gekündigt | `termination` ohne `zeroVersion` | setzen → auf 0 gesetzt |
| auf 0 gesetzt | `termination.zeroVersion` = n | Rücknahme → n aufgehoben (`REVOKED`); irrtümliche Kündigung → n aufgehoben (`RECORDED_IN_ERROR`) |
| n aufgehoben | n in `liftedVersions` | irrtümliche Rücknahme, keine spätere oder offene Version → auf 0 gesetzt, Eintrag entfällt |
| n aufgehoben, spätere Version | dazu Nummer > n oder offene Version | irrtümliche Rücknahme → gekündigt, n bleibt aufgehoben, `termination` ohne `zeroVersion` |

## Änderungsprotokoll

| Vorgang | Felder zusätzlich zu den geänderten Werten |
|---------|--------------------------------------------|
| `MANDATE_ZEROED` (neu) | `versionNumber`, `versionValidFrom` |
| `TERMINATION_REVOKED`, `TERMINATION_RECORDED_IN_ERROR` | `versionLifted`: neu = Nummer |
| `REVOCATION_RECORDED_IN_ERROR` | `versionLifted`: alt = Nummer, wenn sie wieder gilt |
