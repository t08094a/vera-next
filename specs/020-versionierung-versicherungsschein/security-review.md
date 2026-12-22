# Sicherheitsprüfung 020: Versionierung des Versicherungsscheins

**Stand**: 2026-12-22, nach der Umsetzung (tasks.md T038). Prüfmaßstab: Threat Model in
[plan.md](plan.md) (T-V1 bis T-V9), [checklists/security.md](checklists/security.md), OWASP ASVS
5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-V1 | Abgeschlossene Version nachträglich geändert | Kein Änderungsweg für Versionen; Rolle `veraApp` auf `mandate_versions` nur `find`/`insert`/`remove`; Verschlüsselung mit `mandateId/number` als zugeordnete Daten | `DatabaseRoleIT` (020-Test), `MandateVersionStoreIT`, `MandateVersionsIT.closedVersionUnchanged` | erfüllt |
| T-V2 | Versicherungsschein ohne offene Version geändert | `MandateService.changeContent` → `409 VERSION_NOT_OPEN`; `update` weist Felder des Versicherungsscheins und „gültig ab“ nach V1 am Feld ab | `MandateVersionsIT.firstVersion`, `masterData` | erfüllt |
| T-V3 | Entwurf wirkt auf Beitrag oder Export | `MandateVersions.effective(…, Stichtag)` in `ContributionMandatesService` und `MandateExportService` | `ContributionIT`, `MandateExportIT` (u. a. `computedSums`) | erfüllt |
| T-V4 | Rückwirkendes oder fernes „gültig ab“ | Prüfung heute ≤ x ≤ heute + Einstellung (1–36 Monate), ≥ Vorversion; `DATE_RANGE`; Format per Bean Validation vor der Mandatssuche | `MandateVersionsIT.laterVersions`, `SumLimitsIT.versionValidFromMonths`, `AuthorizationMatrixIT` | erfüllt |
| T-V5 | Zwei Fenster schließen oder verwerfen gleichzeitig | Versionsprüfung des Mandats (`STALE_VERSION`) und eindeutiger Index (`mandateId`, `number`) in einer Transaktion | `MandateVersionStoreIT.insertAndRead` (Duplikat), Versionsfilter wie alle Änderungen | erfüllt |
| T-V6 | Stammdaten in Schnappschüssen länger als erlaubt | Kürzung (X+4) kürzt Schnappschüsse und Zusammenfassungen; Löschung (X+11, Fehlanlage, Widerspruch) entfernt Versionen | `ReduceIT.reducesVersions`, `EraseIT`, `MandateVersionsIT.erroneousDeletionRemovesVersions` | erfüllt |
| T-V7 | Fremde Versionen lesen | Alle Endpunkte über `MandateService` mit Besitzprüfung; fremd → 404 und `MANDATE_NOT_ACCESSIBLE` | `MandateVersionsIT.firstVersionAndForeign`, `AuthorizationMatrixIT` | erfüllt |
| T-V8 | Werte in Logs | Schnappschuss und Zusammenfassung verschlüsselt; `toString()` von `MandateVersion`, `VersionSummary`, `ClosedVersion`, Einträgen geschwärzt; Änderungsprotokoll mit Werten nur verschlüsselt | `MarkerValueLeakIT` (um Versionen erweitert) | erfüllt |
| T-V9 | Lesen alter Versionen unbemerkt; massenhaftes Öffnen/Verwerfen | `readOwn` schreibt `MANDATE_READ` und zählt `MANDATE_READ`; Schritte zählen `MANDATE_CHANGE` bzw. `POSITION_CHANGE` | `MandateVersionsIT` (über Lesezugriff), Grenzen wie bestehende Änderungen | erfüllt |

## Weitere Punkte

- **Schlüsselpflege**: `KeyMaintenance` verschlüsselt die Versionen mit dem neuen Datenschlüssel
  neu; die Wartungsrolle erhält dafür `update` auf `mandate_versions` (`maintenance-role.js`).
- **Startschritt**: `VersionBootstrap` läuft nur in der Webanwendung, ist wiederholbar und durch
  den eindeutigen Index vor Doppeln geschützt (`VersionBootstrapIT`).
- **Fotos**: Beim Zurücksetzen oder Verwerfen wiederhergestellte Positionen verweisen nie auf
  gelöschte Fotos (`MandateVersions.withExistingPhotos`).

## Restrisiken

- Der Löschprozess (eigene Rolle) kann Versionen ändern; das ist für die Kürzung nach 004 nötig
  und wie beim Mandat auf diesen Prozess beschränkt.
- Die Aufhebung einer Version (#94) ist noch nicht umgesetzt; FR-006 legt fest, dass sie als
  eigener Eintrag kommt.
