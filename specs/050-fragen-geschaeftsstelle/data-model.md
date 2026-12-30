# Data Model: Fragen an die Geschäftsstelle

## Sammlung `office_questions` (Modul `question`)

| Feld | Typ | Inhalt |
|------|-----|--------|
| `_id` | Text, 22 Zeichen Base64url | 128 Bit Zufall |
| `askedBy` | UUID | Vertrauensperson, die gefragt hat |
| `mandateId`, `mandateNumber` | Text, Zahl | Bezug; beide oder keines |
| `status` | `WAITING`, `ANSWERED`, `CLOSED` | |
| `dataKey` | Binär | Datenschlüssel der Frage, verpackt mit dem Schlüssel der Organisation |
| `subject` | Binär | verschlüsselt, gebunden an `office_questions.subject` und `_id` |
| `entries` | Liste, 1 bis 50 | Beiträge in ihrer Reihenfolge; der erste ist die Frage |
| `entries.by` | UUID | wer geschrieben hat |
| `entries.office` | Wahrheitswert | Beitrag der Geschäftsstelle |
| `entries.at` | Zeitpunkt | |
| `entries.text` | Binär | verschlüsselt, gebunden an `office_questions.entries`, `_id` und die Stelle in der Liste |
| `askedAt` | Zeitpunkt | erster Beitrag |
| `changedAt` | Zeitpunkt | letzter Beitrag oder Abschluss |
| `since` | Zeitpunkt | seit wann `status` gilt |
| `unread` | Wahrheitswert | die Vertrauensperson hat Neues noch nicht gesehen |
| `expiresAt` | Zeitpunkt | `changedAt` + 731 Tage; fehlt bei `WAITING` |

Indizes: `askedBy` + `changedAt` absteigend + `_id`; `status` + `since` + `_id` (für beide Richtungen); `askedBy` + `unread`; `mandateId`; TTL auf `expiresAt`.

## Eingaben

| Feld | Regel | Codes |
|------|-------|-------|
| `subject` | 3 bis 120 Zeichen ohne Leerraum am Rand, einzeilig | `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS` |
| `text` | 1 bis 2.000 Zeichen ohne Leerraum am Rand, mehrzeilig | `REQUIRED`, `LENGTH`, `INVALID_CHARACTERS` |
| `mandateId` | fehlt, `null` oder Kennung eines eigenen Mandats mit abgeschlossener Version | `NOT_ALLOWED` |
| `seenEntries` | ganze Zahl 1 bis 50 | `REQUIRED`, `OUT_OF_RANGE` |

Erlaubt sind Buchstaben, Zeichen, Ziffern, Satzzeichen, Symbole und Leerzeichen nach Unicode; Zeilenumbrüche nur im Text.

## Übergänge

| Von | Nach | Wer | Bedingung | Wirkung |
|-----|------|-----|-----------|---------|
| – | `WAITING` | Vertrauensperson | – | `ASKED` |
| `WAITING`, `ANSWERED` | `WAITING` | fragende Person schreibt | weniger als 50 Beiträge | `REPLIED`; `unread` aus; `since` neu nur aus `ANSWERED` |
| `WAITING`, `ANSWERED` | `ANSWERED` | Geschäftsstelle schreibt | weniger als 50 Beiträge | `ANSWERED`; `unread` an; `since` neu nur aus `WAITING` |
| `WAITING`, `ANSWERED` | `CLOSED` | fragende Person | – | `CLOSED`; `unread` aus |
| `WAITING`, `ANSWERED` | `CLOSED` | Geschäftsstelle | mindestens ein Beitrag der Geschäftsstelle | `CLOSED`; `unread` an |

Jede Änderung verlangt `seenEntries` gleich der gespeicherten Zahl. Abweisungen in dieser Reihenfolge: `QUESTION_CLOSED`, `QUESTION_CHANGED`,
`TOO_MANY_ENTRIES`, `QUESTION_UNANSWERED` (alle 409).

Öffnet die fragende Person die Frage, wird `unread` gelöscht. `MandateRemoved` löscht alle Fragen mit dieser `mandateId` in derselben Transaktion.

## Sicherheitsereignisse

| Typ | Wann | Betroffene | Details |
|-----|------|------------|---------|
| `QUESTIONS_READ` | Geschäftsstelle liest Liste oder Frage | Kennungen der Fragen und ihrer Mandate | – |
| `QUESTION_CHANGED` | jede Änderung | Frage und Mandat | `action`: `ASKED`, `REPLIED`, `ANSWERED`, `CLOSED` |

## Grenzen (technische Schutzgrenzen, fest)

`QUESTION_ASK` 20 je Tag, `QUESTION_REPLY` 100 je Tag, `QUESTION_READ` 300 je 10 Minuten; Geschäftsstelle `OFFICE_READ` und `OFFICE_CHANGE` wie bisher.
