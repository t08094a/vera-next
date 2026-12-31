# Contract: API

Verbindlich ist `specs/001-mandatsverwaltung/contracts/openapi.yaml`, Version 1.52.0. Alle Antworten `no-store`, Änderungen mit CSRF-Schutz.

## Vertrauensperson

| Methode und Pfad | Zweck | Antwort |
|------------------|-------|---------|
| `GET /api/questions?page=` | eigene Fragen, zuletzt geänderte zuerst, 50 je Seite | `QuestionPage` |
| `POST /api/questions` | Frage stellen | 201 `QuestionDetails` |
| `GET /api/questions/count` | Zahl der Fragen mit Neuem | `{ unread }` |
| `GET /api/questions/{questionId}` | Frage mit Verlauf; danach gelesen | `QuestionDetails` |
| `POST /api/questions/{questionId}/entries` | nachfragen oder antworten | `QuestionDetails` |
| `POST /api/questions/{questionId}/completion` | abschließen | `QuestionDetails` |

## Geschäftsstelle

| Methode und Pfad | Zweck | Antwort |
|------------------|-------|---------|
| `GET /api/office/questions?status=&page=` | `WAITING` (am längsten wartende zuerst), `ANSWERED` oder `CLOSED` (neueste zuerst), 50 je Seite | `OfficeQuestionPage` |
| `GET /api/office/questions/count` | Zahl der wartenden | `{ waiting }` |
| `GET /api/office/questions/{questionId}` | Frage mit Verlauf und Telefonnummer | `OfficeQuestionDetails` |
| `POST /api/office/questions/{questionId}/entries` | antworten, beide Rollen | `OfficeQuestionDetails` |
| `POST /api/office/questions/{questionId}/completion` | abschließen, beide Rollen | `OfficeQuestionDetails` |

`writtenBy` nennt der Geschäftsstelle bei ihren Beiträgen die Benutzerkennung, der Vertrauensperson nie. `subject` und `text` sind `null`, wenn sie sich nicht
entschlüsseln lassen. Die Kennung des Mandats steht in keiner Antwort.

## Anfragen

- Fragen: `{ "subject", "text", "mandateId": Kennung oder null }`
- Beitrag: `{ "text", "seenEntries" }`
- Abschluss: `{ "seenEntries" }`

| Fall | Antwort |
|------|---------|
| Eingabe nicht zulässig (data-model.md „Eingaben“) | 422 `VALIDATION_FAILED` mit Feld |
| `page` außerhalb von 0 bis 100.000 | 422, Feld `page`, `OUT_OF_RANGE` |
| Mandat fremd, unbekannt, eingeschränkt, gelöscht, nie abgeschlossen oder Kennung falsch geformt | 422, Feld `mandateId`, `NOT_ALLOWED` |
| Frage fremd, unbekannt oder Kennung falsch geformt | 404 |
| Rolle fehlt | 403 |
| abgeschlossen | 409 `QUESTION_CLOSED` |
| inzwischen ein weiterer Beitrag | 409 `QUESTION_CHANGED` |
| 50 Beiträge | 409 `TOO_MANY_ENTRIES` |
| Geschäftsstelle schließt ab, ohne geantwortet zu haben | 409 `QUESTION_UNANSWERED` |
| Grenze erreicht | 429 `USAGE_LIMIT_EXCEEDED` |
| Lesen nicht protokolliert | 503 |
| Wiederherstellung läuft | 503 `RESTORE_IN_PROGRESS` |
