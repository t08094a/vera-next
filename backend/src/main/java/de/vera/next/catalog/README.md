# Modul `catalog`

Vorlagen für Versicherungspositionen, aus denen alle Vertrauenspersonen wählen und die Administratoren
pflegen (Feature 037; ADR 0034; specs/037-auswahllisten-positionen). Dazu Vorschläge der Vertrauenspersonen sowie
Auswertung und Zuordnung freier („sonstiger“) Positionen aller laufenden Mandate (Feature 048; ADR 0043;
specs/048-sonstige-positionen).

**Nutzt**: `mandate.TemplateRules` (Regeln und Liste des Altsystems) und den Port
`mandate.PositionTemplates`, den es umsetzt; `mandate.FreePositions` (freie Positionen mit festen Feldern) und das
Ereignis `mandate.PositionProposed`; `identity` und `trustedperson` (Namen der Vertrauenspersonen); `audit.SecurityEventLog`; `shared`
(`AuthenticatedUser`, `UsageLimiter`, Fehlerklassen). `mandate` kennt dieses Modul nicht.

**Veröffentlicht**: nichts; `TemplateDirectory` implementiert `mandate.PositionTemplates`.

**Eigene Daten**: `position_templates` (ein Dokument je Vorlage mit `version`; eindeutiger Index auf
`activeKey` aus Summe, Gruppe und Titel, der bei zurückgezogenen Vorlagen fehlt; eindeutiger Index auf
`legacyArticleId`), `position_template_history` (nur anhängen, alte und neue Werte, TTL 731 Tage auf
`expiresAt`). `veraApp` darf in beiden nichts löschen. Seit 048 `position_template_proposals` (Vorschläge mit Stand;
höchstens ein offener je Position durch den eindeutigen Index auf `openPositionId`; TTL 731 Tage) und
`position_assignments` (Position → Vorlage, neben dem Mandat; `AssignmentCleanup` entfernt sie nachts, wenn es das
Mandat nicht mehr gibt). Die Indizes legt nur die Webanwendung an.

**Pakete**:

- `internal`: `TemplateAdministration` (Anlegen, Ändern, Zurückziehen, Wiederaufnehmen, Übernahme der
  Liste; Vorlage, Verlauf und Ereignis in einer Transaktion über `CatalogTransactions`), `LegacyList`
  (welche Vorlagen des Altsystems fehlen), `TemplateStore`, `StoredTemplate`, `TemplateIndexes`,
  `TemplateHistory`, `TemplateFields` (Feldnamen und Unterschiede), `Author`, `TemplateDirectory`.
  Seit 048: `ProposalRecorder` (hört auf `PositionProposed`, in der Transaktion der Position), `OwnProposals`,
  `ProposalDecisions`, `ProposalStore`, `OtherPositions` (Auswertung, Zuordnung, Aufhebung), `TitleGroups` (gleiche und
  ähnliche Titel), `AssignmentStore`, `AssignmentCleanup`, `NewTemplates` (Vorlage mit Verlauf anlegen).
- `internal.web`: `TemplateController` (`GET /api/position-templates` für Vertrauenspersonen, mit
  zurückgezogenen), `AdminTemplateController` (`/api/admin/position-templates`, `/{id}`,
  `/{id}/withdrawal`, `/{id}/restoration`, `/legacy-list`, `/history`), `TemplateRequests`,
  `TemplateViews`. Seit 048: `OwnProposalController` (`/api/position-proposals`, eigene Vorschläge),
  `OfficeProposalController` (`/api/office/position-proposals`) und `OtherPositionsController`
  (`/api/office/other-positions`), beide nur für Geschäftsführer und Administratoren.

**Regeln**:

- Vorlagen werden zurückgezogen, nie gelöscht, weil Positionen auf sie verweisen.
- Eine zurückgezogene Vorlage lässt sich erst nach dem Wiederaufnehmen ändern (`NOT_ACTIVE`), jede nur mit
  der gelesenen Version (`STALE_VERSION`). Eine Änderung ohne Unterschied schreibt nichts.
- Höchstens 2.000 Vorlagen und 500 Änderungen je Administrator und Tag (`TEMPLATE_CHANGE`), beides feste
  Schutzgrenzen.
- Das Ereignis `POSITION_TEMPLATES_CHANGED` nennt nur Aktion und Anzahl, nie Titel. Titel stehen nie im Log.
- Eine Änderung am Katalog ändert keine Position. Auch eine Zuordnung ändert kein Mandat.
- Eine Entscheidung über einen Vorschlag gilt nur, solange er offen ist (`PROPOSAL_DECIDED`); der Erste entscheidet.
- Die Auswertung protokolliert `OTHER_POSITIONS_READ` vor der Ausgabe und nennt nie ein Mandat oder eine Position.
  Höchstens 60 je 10 Minuten, 1.000 Zeilen, Ähnlichkeit je Summe unter den 2.000 häufigsten.
- Beim Zuordnen zählt, was in diesem Moment frei ist; fehlt eine Zeile, ändert sich nichts (`NO_FREE_POSITIONS`).

**Tests**: `TemplateAdministrationIT`, `LegacyListIT`, `CatalogModuleTest`; außerdem
`PositionTemplateRulesTest`, `PositionTemplateIT` (Modul `mandate`), `AuthorizationMatrixIT`,
`DatabaseRoleIT`, `UsageLimiterIT`. Seit 048: `PositionProposalsIT`, `OtherPositionsIT`, `OtherPositionsLoadIT`,
`AssignmentCleanupIT`, `TitleGroupsTest`; `FreePositionsIT` im Modul `mandate`.
