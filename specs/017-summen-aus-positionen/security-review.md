# Sicherheitsprüfung: Summen nur aus Positionen

**Feature**: 017-summen-aus-positionen · **Stand**: 2026-12-19 · **Grundlage**: Threat Model in
[plan.md](plan.md), Konstitution I und II · Selbstprüfung des Autors (Solo-Maintainer,
Development Workflow der Konstitution)

| # | Bedrohung | Umsetzung | Nachweis | Status |
|---|-----------|-----------|----------|--------|
| T-S1 | Summe 1 bis 4 per API von Hand gesetzt (über- oder unterversichert) | `MandateService.requireSumsOfPositions` prüft alle `InsuredSums.POSITION_SUMS` gegen `PositionSums.apply` (ohne Positionen `0.00`), beim Anlegen mit leerer Positionsliste und beim Bearbeiten nach einer etwaigen Umrechnung; Ablehnung mit 422 `COMPUTED_FROM_POSITIONS`, ein Feldfehler je Summe, nie still korrigiert (Konstitution II); geprüft vor `ClearanceCap` | `CreateMandateIT` (`positionSumsMustBeZero`), `UpdateMandateIT` (`sumWithoutPositionsCannotBeEntered`), `MandatePositionsIT` (`computedSumCannotBeEntered`, Umrechnung mit `harvestValue` ≠ 0) | erledigt |
| T-S2 | Veraltetes Formular überschreibt Summen nach Positionsänderungen in einem anderen Tab | `requireChangeable` prüft die Version vor der Summenprüfung (`STALE_VERSION`, 409); das Formular schickt für 1 bis 4 nur die Werte des geladenen Stands | `UpdateMandateIT` (`sumWithoutPositionsCannotBeEntered`), `MandateEditPage.test.tsx` | erledigt |
| T-S3 | Summe bleibt nach dem Löschen über Raum, Gruppe oder Gebäude stehen | eine Berechnungsstelle `PositionSums.apply`, aufgerufen von `MandateContent.withPositions`/`withBuildings`, über die alle Positions-, Gruppen-, Raum- und Gebäudeänderungen laufen | `PositionSumsTest`, `MandatePositionsIT` (`lastPositionMovedOrRemoved`), `MandatePositionGroupsIT` (`lastPositionsRemovedWithGroup`), `MandateBuildingsIT` (`lastPositionsRemovedWithBuilding`), E2E `us36` | erledigt |
| T-S4 | Ungewollter Verlust von Summen in Bestands- und archivierten Mandaten durch die Neuberechnung beim Lesen | Annahme der Spec (keine Produktivmandate mit Summen 1 bis 4 ohne Positionen, Jochen 2026-12-18); Bestätigung vor dem Einspielen in `docs/release-notes.md`; reduzierte Mandate behalten Betrag und Anzahl ihrer Positionen und damit ihre Summen; Neuberechnung ist idempotent und schreibt nichts; die Reduzierung (004) liest über `ContentProtection.decryptStored` und schreibt die gespeicherten Summen und Gesamtsummen unverändert zurück (Befund der Code-Review 2026-12-21) | `StoredContentTest` (`reducedMandateKeepsSums`, `computedContentStaysTheSame`), `ReduceIT` (gespeicherte Altsummen bleiben), ADR 0018 | erledigt; Restrisiko akzeptiert in ADR 0018 |
| T-S5 | Beitrag oder Export mit anderer Gesamtsumme als die Anzeige | Anzeige, Änderung, Beitrag (009) und Export (005) lesen über `ContentProtection.decrypt` → `StoredContent.withSumsFromPositions()`; Gesamtsummen nach 001 FR-019 | `ContributionIT` (Mandat mit entfernter Position), `MandateExportIT` (`computedSums`), `StoredContentTest` | erledigt |
| T-S6 | Summenwerte in Logs oder Fehlermeldungen | Feldfehler nennen nur Feld und Code; abgelehnte Eingaben werden wie bisher als `INPUT_REJECTED` ohne Werte protokolliert (`ProblemResponses.validationFailed`); `toString()` von `StoredContent` und `InsuredSumsInput` bleibt geschwärzt | `CreateMandateIT` (Antwort ohne Betrag), `UpdateMandateIT` (Antwort ohne Betrag), `MarkerValueLeakIT` | erledigt |

Keine neuen Endpunkte, keine neue Sammlung, keine Änderung an der Datenbankrolle oder an der
Autorisierung (zuständige Vertrauensperson, Status, Version wie bisher), keine neue Abhängigkeit,
CSP unverändert. Die Anzeige der Summen 1 bis 4 im Formular ist ein `output` mit Betrag aus der
Serverantwort, über React ausgegeben.
