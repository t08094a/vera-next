# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 004

**Stand**: 2026-12-07 · **Grundlage**: die asvs-level2.md aus 001 bis 003 · **Maßstab**:
001-FR-048

**Umfang**: Nur die Kapitel, die 004 berührt. Die Nummern sind beim Abgleich am 2026-12-07 aus
ASVS 5.0.0 übernommen. Bei der Umsetzung sind sie wie in 003 (Abschnitt C) einzeln
nachzuprüfen. Den Nachweis liefern die genannten Tests.

## A. Befunde des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V14 Datenschutz: Aufbewahrung und Löschung nach festgelegter Frist (14.2.7) | Fristen in 001 bis 003 festgelegt, aber nicht umgesetzt | FR-001 bis FR-013, research R3 bis R9 |
| V14 Löschung auch in Sicherungen (14.2.7 sinngemäß) | Sicherungen mindestens, aber nicht höchstens 35 Tage | FR-015, research R17 |
| V8 Autorisierung auf Funktionsebene (8.2.1), Prinzip der geringsten Rechte (8.1) | Rechte zum Entfernen fehlten oder hätten der Webanwendung gegeben werden müssen | eigene Rolle `veraRetention`, eigener Prozess (R1, R2) |
| V8 Datenbezogene Autorisierung, keine Aufzählung (8.2.2) | Löschsperre per Mandatsnummer könnte den Bestand verraten | Annahme jeder Nummer ohne Lesen der Mandate (FR-011a, R10) |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen | – | FR-011a, FR-005a, FR-016 |
| V2 Geschäftslogik: Schutz vor Missbrauch irreversibler Abläufe (2.3.x) | Aufhebung einer Sperre oder großer Lauf wirkt sofort und unumkehrbar | 7 Tage Wartezeit mit eigener Beobachtung des Laufs (R10), Freigabe großer Läufe (R11) |
| V2 Nebenläufigkeit (2.3.4) | Sperre während einer Löschung könnte übersehen werden | Wächterdokument (R5a) |
| V16 Protokollierung sicherheitsrelevanter Vorgänge (16.3.x), keine sensiblen Daten (16.2.5) | – | neue Ereignistypen ohne Vermerk (R19); Ausfall des Laufs gemeldet (R13) |

## B. Zuordnung

Nachweise nach der Umsetzung (2026-12-08). Abweichend vom Plan sind einige Tests anders
geschnitten; die Spalte nennt die tatsächlichen.

| Kapitel | Anforderungen 004 | Nachweis (Test) |
|---------|-------------------|-----------------|
| V14.2 | FR-002, FR-003, FR-006, FR-008, FR-012, FR-013 | `RetentionFieldsTest`, `MandateRetentionFindDueIT`, `RetentionRunIT` (Fristen, Löschnachweise), `ReduceIT`, `ChangeLogRetentionIT`, `EraseIT` (vollständige Löschung, Reste), `RestrictIT`, `RestrictedMandateIT`, `SecurityEventTtlIT` |
| V14.2 (Sicherungen) | FR-015, FR-016 | `RestoreIT`, `RestoreRunIT`; Aufbewahrungsdauer organisatorisch (backup-restore.md, P-19/P-20) |
| V8.1/8.2 | FR-011a, FR-014 | `DatabaseRoleIT`, `RetentionProcessIT`, `AuthorizationMatrixIT`, `RetentionCsrfIT`, `RetentionModuleTest` (Architektur) |
| V8.2.2 | FR-011a | `DeletionHoldIT.sameAnswerForUnknownNumber`, `RetentionModuleTest` (Webteil ohne `MandateRetention`) |
| V7.5 | FR-011a, FR-005a, FR-016 | `DeletionHoldIT.needsRenewedLogin`, `HoldLiftIT`, `RetentionAdministrationIT.approval`, `RestoreIT` |
| V2.3 | FR-011, FR-005a, SC-002 | `HoldLiftIT`, `HoldLiftRunIT`, `HoldGuardIT`, `HoldRaceIT`, `RetentionRunIT` (Freigabe erster Lauf und über 100) |
| V16 | FR-009, FR-011, SC-004 | `RetentionAdministrationIT.missedRun`, `RetentionRunIT` (Laufprotokoll und Übersicht), `DeletionHoldIT.listAndEvent`, `HoldNoteLeakIT`, `RetentionMarkerLeakIT` |
