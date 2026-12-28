# Modul `shared`

Kleine, stabile Grundtypen, die alle Module nutzen; keine Abhängigkeiten auf andere Module.

**Veröffentlicht**: `UserId`, `AuthenticatedUser`, `Authorities` (Rolle `TRUSTED_PERSON`,
Faktoren), `CorrelationIds`, `UsageKind` und `UsageLimiter` (umgesetzt in `web`), `DownloadMonitor` (Ergebnis
eines Abrufs, umgesetzt in `monitoring`), fachliche
Ausnahmen `ResourceNotAccessibleException` (→ 404), `StateConflictException` (→ 409, optional mit
`mandateId`), `ValidationFailedException` (→ 422), `UsageLimitExceededException` (→ 429).

**Regeln**: Ausnahmen tragen nur Codes und Feldnamen, nie Eingabewerte (FR-031).

**Tests**: `SharedTypesTest`. Vertrag: specs/001-mandatsverwaltung/contracts/modules.md.

## Ergänzung Feature 037

`UsageKind.TEMPLATE_CHANGE`: höchstens 500 Änderungen am Katalog der Positionsvorlagen je Administrator und
Tag (`UsageLimiterIT`).
