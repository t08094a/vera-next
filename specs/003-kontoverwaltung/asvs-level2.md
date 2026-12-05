# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 003

**Stand**: 2026-12-05 · **Grundlage**: [001 asvs-level2.md](../001-mandatsverwaltung/asvs-level2.md),
[002 asvs-level2.md](../002-kontofreigabe/asvs-level2.md) · **Maßstab**: 001-FR-048

**Umfang**: Nur die Kapitel, die 003 berührt. Alles, was 003 unverändert aus 001 und 002
übernimmt, bleibt mit den dortigen Nachweisen abgedeckt (FR-018). Der Abgleich ist **auf dem
Papier** erfolgt; Nummern sind bei der Umsetzung gegen ASVS 5.0.0 zu bestätigen, den Nachweis
liefern Tests und Dokumente.

## A. Beim Abgleich gefundene Lücken des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V6 Wiederherstellung von Zugängen (6.4: sicherer Rücksetzweg ohne Preisgabe vorhandener Faktoren, Benachrichtigung) | Startpasswort war dem Betreiber bekannt; Verlust aller Faktoren ohne Weg | Rücksetzcode, FR-010 bis FR-013; Hinweise bei Anmeldung, FR-007, FR-009 |
| V6 Wiederherstellung umgeht keine stärkeren Faktoren | Neueinrichtung nur mit Passwort wäre schwächer als Passwort + Passkey | Passkey-Pflicht beim Abschluss, FR-013 |
| V7 Sitzungen nach Sperre oder Zurücksetzen beenden (7.4) | in 001 als Anforderung, aber ohne Funktion | FR-006, FR-011, research R3 |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen | – | FR-001 |
| V2.4 Schutz vor Automatisierung | eigenes Ratebudget für Rücksetzcodes hätte das Budget verdoppelt | gemeinsame Obergrenze, FR-012 |
| V8 Autorisierung, Schutz vor Aussperren der Verwaltung | gegenseitiges Sperren zweier Administratoren | FR-008, research R7 |
| V16 keine sensiblen Daten in Protokollen | Vermerk zur Sperre | FR-005, FR-016 |
| V14 Datenschutz, Minimierung | Vermerk ohne Löschfrist | Löschung beim Entsperren, FR-005 |

## B. Zuordnung der berührten Kapitel

Je Zeile die Tests, die den Nachweis führen (Stand Umsetzung Phase 7, 2026-12-05). Klassen ohne
Paket liegen in `backend/src/test/java/de/vera/next/identity/`.

| Kapitel | Anforderungen 003 | Nachweis (Test) |
|---------|-------------------|-----------------|
| V6 Wiederherstellung: sicherer Rücksetzweg | FR-010, FR-011, FR-013 | `ResetIT.completesReset`, `ResetIT.oldFactorsRefused`, `ResetIT.pendingFactorsUnusable`, `ResetConcurrencyIT.completesOnce`, E2E `frontend/e2e/us15-zuruecksetzen.spec.ts` |
| V6 Wiederherstellung umgeht keine stärkeren Faktoren | FR-013 | `ResetIT.noCompletionWithoutPasskey`, `ResetIT.checksPassword`, `ResetIT.doesNotExcludeOldPasskeys` |
| V6 neutrale Antworten, keine Kontoaufzählung | FR-007, FR-012 | `ResetIT.rejectsInvalidCombinations`, `ResetIT.alwaysHashesAndLooksUp`, `LockedLoginIT.wrongFactorsNeutral`, `ResetPendingLoginIT.wrongFactorNeutral` |
| V6 Abweisung gesperrter und zurückzusetzender Konten | FR-007, FR-011 | `LockedLoginIT.passkeyRefusedWithReason`, `LockedLoginIT.recoveryCodeRefusedAndUsed`, `ResetPendingLoginIT.passkeyRefusedWithReason`, `ResetPendingLoginIT.recoveryCodeRefusedAndUsed` |
| V6 Benachrichtigung der Person | FR-009, FR-020 | `AccountUnlockIT.showsNoticeUntilAcknowledged`, `AccountUnlockIT.showsAccessHistory`, E2E `us16-entsperren.spec.ts` |
| V7 Sitzungen nach Sperre oder Zurücksetzen beenden | FR-006, FR-011, FR-013 | `SessionLifetimeIT.lockedAccountEndsSessions`, `SessionLifetimeIT.resetPendingEndsSessions`, `SessionLifetimeIT.resetSessionEndsAtDeadlineOrLock`, `AccountLockIT.locksAfterRenewal`, `ResetCodeIT.createsAfterRenewal`, `ResetIT.endsAfterSixtyMinutes`, `ResetIT.endsOnChanges` |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen | FR-001 | `AccountLockIT.locksAfterRenewal`, `AccountUnlockIT.unlocksAfterRenewal`, `ResetCodeIT.createsAfterRenewal` |
| V8 Autorisierung je Rolle und Funktion | FR-001, FR-002 | `security/AuthorizationMatrixIT`, `AccountOverviewIT.trustedPersonRefused`, `AccountLockIT.refusesOwnUnknownAndLocked`, `AccountUnlockIT.refusesInvalidTargets`, `ResetCodeIT.refusesOwnAccount` |
| V8 keine Mandatsinhalte und Faktoren für Administratoren | FR-003 | `AccountOverviewIT.containsNoFactorsOrMandates`, `AccountOverviewIT.viewHasOnlyContractFields`, `architecture/ModuleStructureTest` |
| V3/V8 CSRF der ändernden Vorgänge | FR-018 | `AccountManagementCsrfIT.refusesWithoutToken`, `security/AuthorizationMatrixIT.csrf` |
| V8 Schutz vor Aussperren der Verwaltung | FR-008 | `MutualLockIT.exactlyOneLockSucceeds`, `ResetConcurrencyIT.lockOrResetSucceeds`, `ResetCodeIT.refusesLastAdministrator` |
| V2 Geschäftslogik, Missbrauchsgrenzen | FR-012, FR-015 | `security/ResetThrottleIT.sharesWaitingTime`, `security/ResetThrottleIT.sharesInstanceLimit`, `AccountLockIT.limitsLocksPerDay`, `ResetCodeIT.limitsCodesPerDay`, `ResetCodeIT.limitsOpenCodes`, `web/UsageLimiterIT` |
| V2 Nebenläufigkeit | FR-008, FR-013 | `ResetConcurrencyIT.completesOnce`, `ResetConcurrencyIT.exactlyOneResetSucceeds`, `MutualLockIT.exactlyOneLockSucceeds` |
| V11 Kryptografie | FR-010 (HMAC wie 002) | `InvitationCodesTest` (unverändert), `ResetCodeIT.createsAfterRenewal` (nur HMAC gespeichert) |
| V16 Protokollierung, lückenlos | FR-016 | `AccountLockIT.noLockWithoutEvent`, `AccountUnlockIT.noUnlockWithoutEvent`, `ResetCodeIT.noCodeWithoutEvent`, `ResetCodeIT.expiryWaitsForEvent`, `ResetPendingLoginIT.noSessionWithoutRefusalEvent`, `maintenance/MaintenanceIT` (Akteur `OPERATOR`) |
| V16 keine sensiblen Daten in Protokollen | FR-005, FR-016 | `ResetMarkerLeakIT.markersNowhere`, `AccountLockIT.locksAfterRenewal` (Vermerk nicht im Ereignis), `maintenance/MaintenanceIT` (Code nicht im Log) |
| V14 Datenschutz, Minimierung und Fristen | FR-005, FR-017 | `AccountUnlockIT.unlocksAfterRenewal` (Vermerk gelöscht), `ResetCodeIT.replacesOpenCode` und `ResetCodeIT.expiresAndRevokesExpired` (`retainUntil`), `security/ResetThrottleIT.sharesWaitingTime` (Ereignisse anonymer Versuche mit `expiresAt` 1 Monat) |

Die Kapitelnummern sind weiterhin nur auf dem Papier gegen ASVS 5.0.0 abgeglichen; die Zuordnung
der einzelnen Anforderungsnummern steht noch aus (wie in 001 und 002).

## C. Restrisiko

Kontoübernahme durch einen Administrator über einen selbst erzeugten Rücksetzcode (research
R16, plan.md T-K2): ASVS verlangt für Stufe 2 kein Vier-Augen-Prinzip; die Abweichung vom
Schutzziel der ursprünglichen Beschreibung („Administrator ohne Zugriff auf Mandatsinhalte“)
braucht die Akzeptanz des Geschäftsführers (R-16).
