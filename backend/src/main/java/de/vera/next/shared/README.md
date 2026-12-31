# Modul `shared`

Kleine, stabile Grundtypen, die alle Module nutzen; keine Abhängigkeiten auf andere Module.

**Veröffentlicht**: `UserId`, `AuthenticatedUser`, `Authorities` (Rolle `TRUSTED_PERSON`,
Faktoren), `CorrelationIds`, `UsageKind` und `UsageLimiter` (umgesetzt in `web`), `DownloadMonitor` (Ergebnis
eines Abrufs, umgesetzt in `monitoring`), fachliche
Ausnahmen `ResourceNotAccessibleException` (→ 404), `StateConflictException` (→ 409, optional mit
`mandateId`), `ValidationFailedException` (→ 422), `UsageLimitExceededException` (→ 429).

`TransactionRetries` wiederholt eine Transaktion nach einem Schreibkonflikt mit einer gleichzeitigen, höchstens
5 Sekunden lang (ADR 0006).

**Regeln**: Ausnahmen tragen nur Codes und Feldnamen, nie Eingabewerte (FR-031). Jede Transaktion, die eine Anfrage
auslöst, läuft über `TransactionRetries.run`; ein Versuch hat außerhalb seiner Transaktion keine Wirkung.

**Tests**: `SharedTypesTest`, `TransactionRetriesTest`; über HTTP mit `SlowConcurrentWriter`. Vertrag: specs/001-mandatsverwaltung/contracts/modules.md.

## Ergänzung Feature 037

`UsageKind.TEMPLATE_CHANGE`: höchstens 500 Änderungen am Katalog der Positionsvorlagen je Administrator und
Tag (`UsageLimiterIT`).

## Ergänzung Feature 041

`UsageKind.ANNEX_TEXT_PUBLISH`: höchstens 50 Veröffentlichungen von Texten der Anlagen je Administrator und Tag
(`UsageLimiterIT`).

## Ergänzung Feature 046

`Authorities` für die Rollen `OFFICE_MANAGER` und `OFFICE_CLERK`. `UsageKind.OFFICE_READ` (600 Lesezugriffe der Geschäftsstelle je 10
Minuten), `OFFICE_CHANGE` (500 Änderungen je Tag) und `QUERY_ANSWER` (100 Antworten je Vertrauensperson und Tag) (`UsageLimiterIT`).

## Ergänzung Feature 049

`UsageKind.TRANSFER_CHANGE` (50 Änderungen an Übergaben je Konto und Tag) und `TRANSFER_READ` (300 Abrufe je 10 Minuten) (`UsageLimiterIT`).

## Ergänzung Feature 050

**Veröffentlicht zusätzlich**, statt weiterer Kopien in den Modulen:

- `RandomIds`: zufällige Kennungen mit 128 Bit.
- `TextCharacters`: Positivliste der Zeichen für eingegebene Texte, ohne Steuerzeichen und Zeilenumbrüche.
- `LoggedIn`: angemeldetes Konto mit beiden Faktoren und einer der genannten Rollen, sonst `AccessDeniedException`.
- `RequestOrigin`: Konto und Adresse, von denen die laufende Anfrage kommt.

`UsageKind.QUESTION_ASK` (20 Fragen je Vertrauensperson und Tag), `QUESTION_REPLY` (100 Beiträge oder Abschlüsse je Tag) und `QUESTION_READ` (300 Abrufe je
10 Minuten) (`UsageLimiterIT`).

**Tests zusätzlich**: `RandomIdsTest`, `TextCharactersTest`, `LoggedInTest`.
