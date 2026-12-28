# API-Delta 037 (openapi.yaml → 1.38.0)

## Lesen für Vertrauenspersonen

- `GET /api/position-templates`: Rolle TRUSTED_PERSON, beide Faktoren. 200 `PositionTemplates`; 401; 403. `Cache-Control:
  no-store` wie bei allen Antworten. Enthält auch zurückgezogene Vorlagen (`active: false`), damit das Formular die Herkunft alter
  Positionen nennen kann. Reihenfolge: Summe, Gruppe, Titel.

```yaml
PositionTemplate: { required: [id, insuredSum, title, kind, active], group?, machineType?, vehicleType?, cropType?, measureUnit? }
PositionTemplates: { required: [templates], templates: [PositionTemplate] }
```

## Pflege für Administratoren

Alle unter `/api/admin/position-templates`, Rolle ADMINISTRATOR mit beiden Faktoren, ohne erneute Anmeldung (research R6).
Jeweils 401, 403; schreibend zusätzlich 429 `USAGE_LIMIT_EXCEEDED`.

| Aufruf | Rumpf | Antwort |
|--------|-------|---------|
| `GET /` | – | 200 `AdminPositionTemplates` (`templates`, `legacyListComplete`) |
| `POST /` | `PositionTemplateInput` | 201 `AdminPositionTemplate`; 422 |
| `PUT /{id}` | `PositionTemplateChange` | 200 `AdminPositionTemplate`; 404; 409 `STALE_VERSION`, `NOT_ACTIVE`; 422 |
| `POST /{id}/withdrawal` | `{ version }` | 200 `AdminPositionTemplate`; 404; 409 `STALE_VERSION` |
| `POST /{id}/restoration` | `{ version }` | 200 `AdminPositionTemplate`; 404; 409 `STALE_VERSION`; 422 `title`/`DUPLICATE` |
| `POST /legacy-list` | – | 200 `{ added }`; 422 `templates`/`TOO_MANY` |
| `GET /history` | – | 200 Liste `PositionTemplateHistoryEntry`, die neuesten 100 |

```yaml
PositionTemplateInput: { insuredSum, title, kind, group?, machineType?, vehicleType?, cropType?, measureUnit? }
PositionTemplateChange: PositionTemplateInput + { version }
AdminPositionTemplate: PositionTemplate + { version, updatedAt }
PositionTemplateHistoryEntry: { required: [occurredAt, userName, action, changes], title?, count? }
```

Fehler je Feld (422): `insuredSum`: `REQUIRED`, `FORMAT`, `SINGLE_VALUE`, `KIND_NOT_ALLOWED`; `kind`: `REQUIRED`, `FORMAT`,
`KIND_NOT_ALLOWED`; `title`: `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS`, `DUPLICATE`; `group`: `FORMAT`, `KIND_NOT_ALLOWED`;
`machineType`, `vehicleType`, `measureUnit`: `FORMAT`, `NOT_ALLOWED`; `cropType`: `REQUIRED`, `FORMAT`, `NOT_ALLOWED`; `version`:
`REQUIRED`; `templates`: `TOO_MANY`. Ändern ohne Unterschied: 200 ohne neue Version und ohne Verlauf. Zurückziehen einer
zurückgezogenen und Wiederaufnehmen einer gültigen Vorlage mit aktueller Version: 200 ohne Wirkung.

## Position

- `PositionInput`: neu `templateId` (optional). Beim Anlegen 422 `templateId` mit `FORMAT` oder `UNKNOWN`, wenn es die Vorlage nicht
  gibt. Beim Ändern 422 `templateId`/`NOT_ALLOWED`, wenn sie von der gespeicherten abweicht; fehlt sie, bleibt die gespeicherte.
- `Position`: neu `templateId` (optional).

## Vollexport (005)

`positionen[].vorlage`: Titel der Vorlage, nur im Vollexport und nur, wenn die Position eine hat.

## Übergabe zwischen Modulen

```text
mandate.TemplateProperties(insuredSum, group, title, kind, machineType, vehicleType, cropType, measureUnit)
mandate.TemplateRules            // in mandate erfüllt
  TemplateProperties check(TemplateProperties unchecked)          // ValidationFailedException mit allen Feldfehlern
  List<LegacyTemplate> legacyList()                               // LegacyTemplate(articleId, properties), 378 Einträge
mandate.PositionTemplates        // Port, in catalog erfüllt
  boolean exists(String templateId)
  Map<String, String> idsByLegacyArticle(Set<String> articleIds)  // Artikelnummer → ID
  Map<String, String> titles(Set<String> templateIds)             // ID → heutiger Titel
```
