# API-Delta 020 (openapi.yaml 1.21.0 → 1.22.0)

Alle Endpunkte: Rolle VERTRAUENSPERSON, nur eigene Mandate (sonst 404), Änderungen mit der Version
des Mandats (`409 STALE_VERSION`), archivierte Mandate `409 ARCHIVED`, Änderungsgrenze je Mandat
(`429 USAGE_LIMIT_EXCEEDED`, Antwort `LimitExceeded`); Lesen von Versionen, Zusammenfassungen und Historie schreibt einen Lesezugriff.

## Neu

| Methode und Pfad | Zweck | Antworten |
|---|---|---|
| `POST /api/mandates/{id}/versions` | Body `{version}`: neue Version öffnen (US1) | 200 `Mandate`; 409 `VERSION_ALREADY_OPEN` |
| `POST /api/mandates/{id}/versions/open/close` | Body `{version, validFrom}` (bei V1 ohne `validFrom`): abschließen | 200 `Mandate`; 409 `VERSION_NOT_OPEN`; 422 `validFrom` mit `REQUIRED`, `DATE_RANGE` (vor heute, über der Grenze, vor der Vorversion); 422 `NO_CHANGES`; seit 033 bei V1 zusätzlich `documentsHandedOverOn` ([033](../../033-mandatsanlage-aushaendigung/contracts/api.md)) |
| `POST /api/mandates/{id}/versions/open/discard` | Body `{version}`: verwerfen (FR-017) | 200 `Mandate`; 409 `VERSION_NOT_OPEN`, `FIRST_VERSION` |
| `POST /api/mandates/{id}/versions/open/reset` | Body `{version, kind: POSITION\|GROUP\|BUILDING, itemId}`: zurücksetzen (US4) | 200 `Mandate`; 409 `VERSION_NOT_OPEN`; 422 `itemId` `NOT_CHANGED` |
| `GET /api/mandates/{id}/versions` | Liste der abgeschlossenen Versionen mit Zusammenfassung (US3, US5) | 200 `VersionList` |
| `GET /api/mandates/{id}/versions/{number}` | Stand einer abgeschlossenen Version (Versicherungsschein, Stammdaten, Summen), seit 032 mit `mandateNumber` | 200 `MandateVersion`; 404 |
| `GET /api/mandates/{id}/history` | Historie je Position, Gruppe, Raum, Gebäude (US3) | 200 `History` |

## Geändert

- `Mandate`: neu `openVersion` (`{number, startedAt, preview: VersionSummary}`, fehlt ohne offene
  Version), `lastVersion` (`{number, validFrom, closedAt, kind}` oder fehlt), `effective`-Summen
  bleiben in Beitrag/Export intern.
- Positionen, Gruppen, Gebäude, Reihenfolge, Fotos: ohne offene Version `409 VERSION_NOT_OPEN`.
- `PUT /api/mandates/{id}`: Felder des Versicherungsscheins ohne offene Version nur unverändert,
  sonst 422 Feldfehler `VERSION_NOT_OPEN` am Feld; `validFrom` nur bei offener Version 1;
  Stammdaten immer.
- `Mandate.lastVersion` mit `validFrom` in der Zukunft: Oberfläche zeigt „gilt ab …“; wirksam am
  Stichtag ist die Version mit höchstem `validFrom` ≤ Stichtag.
- Organisation: `SumLimits`/`AdminSumLimits`/`SumLimitsChange` mit `versionValidFromMonths`
  (1 bis 36).

## Schemas (Auszug)

```yaml
VersionSummary:
  type: object
  required: [positions, groups, buildings, values, totals]
  properties:
    positions: { type: array, items: { $ref: "#/components/schemas/VersionItemChange" } }
    groups: { type: array, items: { $ref: "#/components/schemas/VersionNamedChange" } }
    buildings: { type: array, items: { $ref: "#/components/schemas/VersionNamedChange" } }
    values: { type: array, items: { $ref: "#/components/schemas/VersionFieldChange" } }
    totals: { type: object, required: [before, after], properties: { before: TotalAmount, after: TotalAmount } }
VersionItemChange: { id, change: ADDED|CHANGED|REMOVED, title, fields: [VersionFieldChange] }
VersionNamedChange: { id, change: ADDED|RENAMED|REMOVED, name, before?, after? }
VersionFieldChange: { field, before?, after? }
VersionListEntry: { number, status, startedAt, closedAt, validFrom, kind, totalSumNew, totalSumPrevious, summary }
History: { items: [{ kind: POSITION|GROUP|BUILDING, id, name, events: [{ versionNumber, closedAt, change }] }] }
```

## Export (005, Version 1 bleibt)

Je Mandat `versionen[]` mit `nummer`, `gueltigAb`, `abgeschlossenAm`, `art`
(`NEUAUFNAHME`/`ERHOEHUNG`/`REDUZIERUNG`/`DATENAENDERUNG`), `gesamtsummeNeu`, `gesamtsummeAlt`,
`zusammenfassung` (Finanzbehörde: nur aufbewahrungspflichtige Felder; Vollexport: alle). Mandate
ohne abgeschlossene Version fehlen im Export an die Finanzbehörde; der Vollexport enthält sie mit
dem Entwurf und `entwurf: true`.
