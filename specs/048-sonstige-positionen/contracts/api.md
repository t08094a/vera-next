# Contract: API (OpenAPI 1.50.0)

Maßgeblich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`. Fehler überall: 401, 403, dazu 429 `USAGE_LIMIT_EXCEEDED`, wo
eine Grenze gilt (FR-024). Feldfehler 422, falsch
geformte Anfragen 400.

## Vertrauensperson (`TRUSTED_PERSON`)

| Anfrage                                                  | Operation                  | Antwort und eigene Fehler                                                                                                                              |
| -------------------------------------------------------- | -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `POST`, `PUT /api/mandates/{id}/positions…`              | wie bisher                 | neues Feld `proposeTemplate`; 422 `proposeTemplate` `NOT_ALLOWED` mit Vorlage; Feldfehler wie bei Vorlagen; 409 `ALREADY_PROPOSED`, `ALREADY_ASSIGNED` |
| `GET /api/mandates/{id}/positions/{positionId}/template` | `getPositionTemplateState` | `{ "templateId": null, "proposed": true }`; `templateId` aus Herkunft oder Zuordnung; 404                                                              |
| `GET /api/position-proposals`                            | `listOwnProposals`         | eigene, neueste zuerst, höchstens 200                                                                                                                  |
| `GET /api/position-proposals/unseen-count`               | `countUnseenProposals`     | `{ "unseen": 1 }`                                                                                                                                      |
| `POST /api/position-proposals/seen`                      | `markProposalsSeen`        | 204                                                                                                                                                    |
| `DELETE /api/position-proposals/{proposalId}`            | `withdrawProposal`         | 204; 404, 409 `PROPOSAL_DECIDED`                                                                                                                       |

## Geschäftsführer oder Administrator (`OFFICE_MANAGER`, `ADMINISTRATOR`)

| Anfrage                                                 | Operation                 | Antwort und eigene Fehler                                                                                                                                           |
| ------------------------------------------------------- | ------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET /api/office/position-proposals?status=OPEN&page=0` | `listProposals`           | Seite zu 50; `OPEN` älteste zuerst, `DECIDED` neueste zuerst                                                                                                        |
| `GET /api/office/position-proposals/count`              | `countOpenProposals`      | `{ "open": 2 }`                                                                                                                                                     |
| `GET /api/office/position-proposals/templates`          | `listAssignableTemplates` | gültige Vorlagen, Form wie `GET /api/position-templates`                                                                                                            |
| `POST /api/office/position-proposals/{id}/acceptance`   | `acceptProposal`          | Angaben der Vorlage; 422 wie 037 (`title` `DUPLICATE`, `templates` `TOO_MANY`), 404, 409 `PROPOSAL_DECIDED`                                                         |
| `POST /api/office/position-proposals/{id}/merge`        | `mergeProposal`           | `{ "templateId": "…" }`; 422 `templateId` `UNKNOWN`, 404, 409 `PROPOSAL_DECIDED`                                                                                    |
| `POST /api/office/position-proposals/{id}/rejection`    | `rejectProposal`          | `{ "reason": "…" }`; 422 `reason`, 404, 409 `PROPOSAL_DECIDED`                                                                                                      |
| `GET /api/office/other-positions?assigned=false`        | `evaluateOtherPositions`  | `rows`, `totalRows`, `mandates`, `unreadable`; 503 ohne Protokoll                                                                                                   |
| `POST /api/office/other-positions/assignments`          | `assignOtherPositions`    | `{ "rows": […], "templateId": "…" }` oder `{ "rows": […], "template": {…} }`; `{ "assigned": 12 }`; 422 `rows`, `templateId`, `template.*`; 409 `NO_FREE_POSITIONS` |
| `POST /api/office/other-positions/assignment-removals`  | `removeAssignments`       | `{ "row": {…}, "templateId": "…" }`; `{ "removed": 3 }`; 409 `NO_ASSIGNED_POSITIONS`                                                                                |

`rows` hat 1 bis 100 Einträge mit `insuredSum`, `group`, `key`, alle mit derselben Summe wie die Vorlage (`SUM_MISMATCH`). Unbekannte, falsch
geformte und fremde Kennungen antworten gleich (404).

Keine Antwort nennt Mandat oder Position. Vorschläge nennen den Entscheidenden den Namen der Vertrauensperson, ihr nicht den der
entscheidenden Person.

Nach einer Wiederherstellung (004 FR-016) antworten `/api/office/**` und die Pfade unter `/api/mandates` mit 503 `RESTORE_IN_PROGRESS`.
Eigene Vorschläge sind Angaben für den Katalog und bleiben wie dieser erreichbar.
