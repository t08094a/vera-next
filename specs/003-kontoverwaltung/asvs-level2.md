# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 003

**Stand**: 2026-12-06 · **Grundlage**: [001 asvs-level2.md](../001-mandatsverwaltung/asvs-level2.md),
[002 asvs-level2.md](../002-kontofreigabe/asvs-level2.md) · **Maßstab**: 001-FR-048

**Umfang**: Nur die Kapitel, die 003 berührt. Alles, was 003 unverändert aus 001 und 002
übernimmt, bleibt mit den dortigen Nachweisen abgedeckt (FR-018). Die Nummern sind am 2026-12-06
gegen ASVS 5.0.0 abgeglichen (Abschnitt C); den Nachweis liefern Tests und Dokumente. Eine
Auslegung ist entschieden (Abschnitt D).

## A. Beim Abgleich gefundene Lücken des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V6 Wiederherstellung von Zugängen (6.4.1, 6.4.3, 6.4.4; Benachrichtigung: 6.3.7, Stufe 3) | Startpasswort war dem Betreiber bekannt; Verlust aller Faktoren ohne Weg | Rücksetzcode, FR-010 bis FR-013; Hinweise bei Anmeldung, FR-007, FR-009 |
| V6 Wiederherstellung umgeht keine stärkeren Faktoren (6.4.3) | Neueinrichtung nur mit Passwort wäre schwächer als Passwort + Passkey | Passkey-Pflicht beim Abschluss, FR-013 |
| V7 Sitzungen nach Sperre oder Zurücksetzen beenden (7.4.2, 7.4.3) | in 001 als Anforderung, aber ohne Funktion | FR-006, FR-011, research R3 |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen (7.5.1 wie in 002 ausgelegt; der Sache nach 7.5.3, Stufe 3) | – | FR-001 |
| V2.4 Schutz vor Automatisierung (2.4.1; dazu 6.1.1, 6.3.1) | eigenes Ratebudget für Rücksetzcodes hätte das Budget verdoppelt | gemeinsame Obergrenze, FR-012 |
| Schutz vor Aussperren der Verwaltung (keine eigene ASVS-Anforderung; Nebenläufigkeit 2.3.4) | gegenseitiges Sperren zweier Administratoren | FR-008, research R7 |
| V16 keine sensiblen Daten in Protokollen (16.2.5) | Vermerk zur Sperre | FR-005, FR-016 |
| V14 Datenschutz, Minimierung (14.2.4) | Vermerk ohne Löschfrist | Löschung beim Entsperren, FR-005 |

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

Die einzelnen Anforderungsnummern zu diesen Kapiteln stehen in Abschnitt C.

## C. Abgleich der Nummern

Quelle: github.com/OWASP/ASVS, Tag `v5.0.0_release`, Kapitel V2, V3, V6, V7, V8, V11, V14, V16
(abgerufen 2026-12-06). Aufgeführt sind die Anforderungen der Stufen 1 und 2, die 003 berührt,
und die Anforderungen der Stufe 3, die 003 zusätzlich erfüllt oder auf die sich Restrisiko und
Auslegung beziehen. Klassen ohne Paket wie in Abschnitt B.

| Nummer | Stufe | Status | Nachweis und Anmerkung |
|--------|-------|--------|------------------------|
| 2.1.3 | 2 | erfüllt | Grenzen je Administrator und je Instanz dokumentiert (spec.md FR-010, FR-012, FR-015) |
| 2.3.1 | 1 | erfüllt | Neueinrichtung nur in der Reihenfolge Code, Passwort, Passkey (`ResetIT.noCompletionWithoutPasskey`) |
| 2.3.2 | 2 | erfüllt | `AccountLockIT.limitsLocksPerDay`, `ResetCodeIT.limitsCodesPerDay`, `ResetCodeIT.limitsOpenCodes` |
| 2.3.3 | 2 | erfüllt | Zustandswechsel und Ereignis in einer Transaktion (`AccountLockIT.noLockWithoutEvent`, `AccountUnlockIT.noUnlockWithoutEvent`, `ResetCodeIT.noCodeWithoutEvent`) |
| 2.3.4 | 2 | erfüllt | bedingte Aktualisierung gegen gleichzeitige Vorgänge (`MutualLockIT.exactlyOneLockSucceeds`, `ResetConcurrencyIT.completesOnce`, `ResetConcurrencyIT.lockOrResetSucceeds`) |
| 2.3.5 | 3 | nicht erfüllt, über Stufe 2 hinaus | kein Vier-Augen-Prinzip für das Zurücksetzen; Restrisiko R-16 (Abschnitt E) |
| 2.4.1 | 2 | erfüllt | gemeinsame Wartezeit und Obergrenze mit der Code-Eingabe (`security/ResetThrottleIT.sharesWaitingTime`, `security/ResetThrottleIT.sharesInstanceLimit`) |
| 3.5.1 | 1 | erfüllt | CSRF-Token für alle ändernden Vorgänge (`AccountManagementCsrfIT.refusesWithoutToken`, `security/AuthorizationMatrixIT.csrf`) |
| 3.5.3 | 1 | erfüllt | ändernde Vorgänge nur per `POST` und `DELETE`, die Übersicht per `GET` (contracts/openapi.yaml) |
| 6.1.1 | 1 | erfüllt | Wartezeiten und Obergrenze für Rücksetzcodes dokumentiert (spec.md FR-012, 002 research R6) |
| 6.3.1 | 1 | erfüllt | `security/ResetThrottleIT.sharesWaitingTime`, `security/ResetThrottleIT.sharesInstanceLimit` |
| 6.3.4 | 2 | erfüllt | neue Anmeldeschritte `RESET_PASSWORD` und `RESET_PASSKEY` dokumentiert (contracts/openapi.yaml) und nur mit beiden neuen Faktoren abschließbar (`ResetIT.completesReset`, `ResetIT.noCompletionWithoutPasskey`) |
| 6.3.5 | 3 | teilweise, über Stufe 2 hinaus | Hinweis auf die Sperre bei der Anmeldung, Zugangsverlauf (`AccountUnlockIT.showsNoticeUntilAcknowledged`, `AccountUnlockIT.showsAccessHistory`) |
| 6.3.7 | 3 | teilweise, über Stufe 2 hinaus | letzte Neueinrichtung im Zugangsverlauf (`AccountUnlockIT.showsAccessHistory`); keine Nachricht außerhalb der Anwendung |
| 6.3.8 | 3 | erfüllt, über Stufe 2 hinaus | neutrale Antworten und gleiche Antwortzeit (`ResetIT.rejectsInvalidCombinations`, `ResetIT.alwaysHashesAndLooksUp`, `LockedLoginIT.wrongFactorsNeutral`) |
| 6.4.1 | 1 | erfüllt | Rücksetzcode zufällig (`SecureRandom`), 24 Stunden gültig, einmalig, ersetzt den vorherigen (`ResetCodeIT.replacesOpenCode`, `ResetCodeIT.expiresAndRevokesExpired`, `ResetConcurrencyIT.completesOnce`) |
| 6.4.3 | 2 | erfüllt | Neueinrichtung verlangt neues Passwort und neuen Passkey; danach gelten die alten Faktoren nicht mehr (`ResetIT.completesReset`, `ResetIT.noCompletionWithoutPasskey`, `ResetIT.oldFactorsRefused`) |
| 6.4.4 | 2 | erfüllt | Übergabe des Codes persönlich oder telefonisch wie beim Einladungscode (spec.md US2, 002 spec.md Annahmen) |
| 6.4.6 | 3 | erfüllt, über Stufe 2 hinaus | der Administrator stößt das Zurücksetzen an, wählt aber kein Passwort (FR-013) |
| 6.5.1 | 2 | erfüllt | Ersatzcodes auch bei Abweisung verbraucht (`LockedLoginIT.recoveryCodeRefusedAndUsed`) |
| 7.4.1 | 1 | erfüllt | beendete Sitzungen serverseitig ungültig (`SessionLifetimeIT.lockedAccountEndsSessions`, `ResetIT.endsOnChanges`) |
| 7.4.2 | 1 | erfüllt | Sperre beendet alle Sitzungen des Kontos (`SessionLifetimeIT.lockedAccountEndsSessions`, `AccountLockIT.locksAfterRenewal`) |
| 7.4.3 | 2 | erfüllt | der Rücksetzcode beendet alle Sitzungen des Kontos, ohne Wahl; die Neueinrichtung beginnt eine neue (`SessionLifetimeIT.resetPendingEndsSessions`, `ResetIT.completesReset`) |
| 7.4.5 | 2 | erfüllt | Administratoren beenden die Sitzungen eines Kontos durch Sperren, der Betreiber die aller Konten (`maintenance/MaintenanceIT`) |
| 7.5.1 | 2 | Auslegung wie 002 | erneute Anmeldung vor Sperren, Entsperren und Rücksetzcode (`AccountLockIT.locksAfterRenewal`, `AccountUnlockIT.unlocksAfterRenewal`, `ResetCodeIT.createsAfterRenewal`); der Sache nach 7.5.3 (Stufe 3) |
| 8.2.1 | 1 | erfüllt | `/api/admin/**` nur mit Rolle Administrator (`security/AuthorizationMatrixIT`, `AccountOverviewIT.trustedPersonRefused`) |
| 8.2.2 | 1 | erfüllt | eigene, unbekannte und unzulässige Konten abgewiesen (`AccountLockIT.refusesOwnUnknownAndLocked`, `AccountUnlockIT.refusesInvalidTargets`, `ResetCodeIT.refusesOwnAccount`) |
| 8.2.3 | 2 | erfüllt | Übersicht nur mit den Feldern des Vertrags, ohne Faktoren und Mandate (`AccountOverviewIT.viewHasOnlyContractFields`, `AccountOverviewIT.containsNoFactorsOrMandates`) |
| 8.3.1 | 1 | erfüllt | Prüfung nur im Backend (`security/AuthorizationMatrixIT`) |
| 8.3.2 | 3 | erfüllt, über Stufe 2 hinaus | Status und Sperre je Anfrage gelesen (`SessionLifetimeIT.lockedAccountEndsSessions`) |
| 11.4.1 | 1 | erfüllt | HMAC-SHA-256 wie 002 (`InvitationCodesTest`) |
| 11.5.1 | 2 | Auslegung | Rücksetzcode mit `SecureRandom`, aber nur etwa 59 Bit (Abschnitt D, mitgetragen 2026-12-06) |
| 14.1.1 | 2 | erfüllt | neue Felder und Codeart im Sicherheitsinventar (docs/operations/security-inventory.md) |
| 14.2.4 | 2 | erfüllt | Vermerk beim Entsperren gelöscht, Fristen für Codes und Ereignisse (`AccountUnlockIT.unlocksAfterRenewal`, `ResetCodeIT.expiresAndRevokesExpired`) |
| 14.2.6 | 3 | erfüllt, über Stufe 2 hinaus | Übersicht ohne Faktoren und Mandate (`AccountOverviewIT.containsNoFactorsOrMandates`) |
| 16.2.5 | 2 | erfüllt | kein Code, Passwort oder Vermerk in Protokollen (`ResetMarkerLeakIT.markersNowhere`) |
| 16.3.1 | 2 | erfüllt | abgewiesene Anmeldungen gesperrter und zurückzusetzender Konten protokolliert (`ResetPendingLoginIT.noSessionWithoutRefusalEvent`) |
| 16.3.2 | 2 | erfüllt | abgewiesene Verwaltungsvorgänge als `ACCESS_DENIED` (`AccountLockIT.refusesOwnUnknownAndLocked`) |
| 16.3.3 | 2 | erfüllt | jeder Vorgang nur mit Ereignis (`AccountLockIT.noLockWithoutEvent`, `AccountUnlockIT.noUnlockWithoutEvent`, `ResetCodeIT.noCodeWithoutEvent`); Betreiber als Akteur `OPERATOR` (`maintenance/MaintenanceIT.unlocksAccounts`) |

## D. Auslegung (entschieden 2026-12-06)

Die Auslegung wird mitgetragen; die Codes bleiben bei zwölf Zeichen.

**11.5.1 (Stufe 2)** verlangt für alle nicht erratbaren Zufallswerte mindestens 128 Bit. Der
Rücksetzcode hat wie der Einladungscode aus 002 zwölf Zeichen aus 31 (etwa 59 Bit, 002 research
R5), damit er sich vorlesen und abtippen lässt. Online ist er durch die gemeinsame Wartezeit, die
Obergrenze je Instanz und die Gültigkeit von 24 Stunden nicht erratbar; gespeichert ist nur ein
HMAC mit getrenntem Schlüssel, so dass auch eine abgeflossene Datenbank ihn nicht preisgibt. Die
spezielleren Anforderungen an Codes zum Abtippen sind erfüllt (6.4.1; 6.5.4 verlangt für
Einmalcodes mindestens 20 Bit).

Dieselbe Frage betrifft die Einladungs- und Einrichtungscodes aus 002: Dort ist 11.5.1 nicht
abgeglichen, und 001 asvs-level2.md Abschnitt F führt 11.5.1 als erfüllt, weil 002 damals noch
nicht bestand. Die Auslegung gilt deshalb für alle drei Codearten; sie steht auch in 001
Abschnitt D. Verworfen wurde die Alternative, die Codes zu verlängern (mindestens 26 Zeichen aus
31 für 128 Bit), weil sie sich dann schlechter vorlesen und abtippen ließen.

## E. Restrisiko

Kontoübernahme durch einen Administrator über einen selbst erzeugten Rücksetzcode (research
R16, plan.md T-K2): ASVS verlangt das Vier-Augen-Prinzip erst in Stufe 3 (2.3.5); die Abweichung vom
Schutzziel der ursprünglichen Beschreibung („Administrator ohne Zugriff auf Mandatsinhalte“)
ist als R-16 akzeptiert (entschieden 2026-12-06, docs/risk-acceptance.md).
