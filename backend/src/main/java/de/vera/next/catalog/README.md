# Modul `catalog`

Vorlagen für Versicherungspositionen, aus denen alle Vertrauenspersonen wählen und die Administratoren
pflegen (Feature 037; ADR 0034; specs/037-auswahllisten-positionen).

**Nutzt**: `mandate.TemplateRules` (Regeln und Liste des Altsystems) und den Port
`mandate.PositionTemplates`, den es umsetzt; `audit.SecurityEventLog`; `shared` (`AuthenticatedUser`,
`UsageLimiter`, Fehlerklassen). `mandate` kennt dieses Modul nicht.

**Veröffentlicht**: nichts; `TemplateDirectory` implementiert `mandate.PositionTemplates`.

**Eigene Daten**: `position_templates` (ein Dokument je Vorlage mit `version`; eindeutiger Index auf
`activeKey` aus Summe, Gruppe und Titel, der bei zurückgezogenen Vorlagen fehlt; eindeutiger Index auf
`legacyArticleId`), `position_template_history` (nur anhängen, alte und neue Werte, TTL 731 Tage auf
`expiresAt`). `veraApp` darf in beiden nichts löschen. Die Indizes legt nur die Webanwendung an.

**Pakete**:

- `internal`: `TemplateAdministration` (Anlegen, Ändern, Zurückziehen, Wiederaufnehmen, Übernahme der
  Liste; Vorlage, Verlauf und Ereignis in einer Transaktion über `CatalogTransactions`), `LegacyList`
  (welche Vorlagen des Altsystems fehlen), `TemplateStore`, `StoredTemplate`, `TemplateIndexes`,
  `TemplateHistory`, `TemplateFields` (Feldnamen und Unterschiede), `Author`, `TemplateDirectory`.
- `internal.web`: `TemplateController` (`GET /api/position-templates` für Vertrauenspersonen, mit
  zurückgezogenen), `AdminTemplateController` (`/api/admin/position-templates`, `/{id}`,
  `/{id}/withdrawal`, `/{id}/restoration`, `/legacy-list`, `/history`), `TemplateRequests`,
  `TemplateViews`.

**Regeln**:

- Vorlagen werden zurückgezogen, nie gelöscht, weil Positionen auf sie verweisen.
- Eine zurückgezogene Vorlage lässt sich erst nach dem Wiederaufnehmen ändern (`NOT_ACTIVE`), jede nur mit
  der gelesenen Version (`STALE_VERSION`). Eine Änderung ohne Unterschied schreibt nichts.
- Höchstens 2.000 Vorlagen und 500 Änderungen je Administrator und Tag (`TEMPLATE_CHANGE`), beides feste
  Schutzgrenzen.
- Das Ereignis `POSITION_TEMPLATES_CHANGED` nennt nur Aktion und Anzahl, nie Titel. Titel stehen nie im Log.
- Eine Änderung am Katalog ändert keine Position.

**Tests**: `TemplateAdministrationIT`, `LegacyListIT`, `CatalogModuleTest`; außerdem
`PositionTemplateRulesTest`, `PositionTemplateIT` (Modul `mandate`), `AuthorizationMatrixIT`,
`DatabaseRoleIT`, `UsageLimiterIT`.
