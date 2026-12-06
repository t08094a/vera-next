# Sicherheitsprüfung 003 – Kontoverwaltung

**Stand**: 2026-12-05 · **Anlass**: Constitution I, Änderungen an der Authentifizierung
(Abweisung gesperrter und zurückzusetzender Konten nach dem zweiten Faktor, neuer Faktor
`FACTOR_RESET_CODE`, neue Anmeldeschritte `RESET_PASSWORD` und `RESET_PASSKEY`) · **Grundlage**:
[plan.md §Threat Model](plan.md), [checklists/security.md](checklists/security.md),
[asvs-level2.md](asvs-level2.md) · **Durchgeführt**: vom Assistenten bei der Umsetzung (tasks.md
T065); von einem menschlichen Prüfer bestätigt am 2026-12-06.

## Vorgehen

Je Bedrohung aus dem Threat Model wurde der Code der Maßnahme gelesen und der nachweisende Test
geprüft, ob er die Maßnahme tatsächlich erzwingt (nicht nur, ob er grün ist). Die 32 Punkte der
Checkliste wurden gegen die Umsetzung gehalten. Fehlende Nachweise wurden als Test ergänzt,
zuerst ausgeführt und erst danach bewertet.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|-----------|-----------------------------|----------|-----------|
| T-K1 | Gesperrtes Konto arbeitet weiter | `SessionPolicyFilter` liest Status und Sperre je Anfrage; `AccountLocking` beendet Sitzungen und vergisst Geräte | `SessionLifetimeIT.lockedAccountEndsSessions`, `AccountLockIT.locksAfterRenewal` | erfüllt |
| T-K2 | Kontoübernahme durch Administrator | erneute Anmeldung, 10 Codes je Tag, Ereignisse mit Akteur, Verlauf für die Person | `ResetCodeIT`, `AccountUnlockIT.showsAccessHistory` | Restrisiko R-16, **Akzeptanz offen** |
| T-K3 | Abgefangener Rücksetzcode | Benutzerkennung nötig, 24 h, einmalig, Widerruf, Ersetzen; gesperrte Konten lösen nicht ein | `ResetIT.rejectsInvalidCombinations` (einschließlich gesperrtem Konto), `ResetCodeIT.replacesOpenCode`, `ResetCodeIT.revokesOpenCode` | erfüllt |
| T-K4 | Raten von Rücksetzcodes | 59 Bit; Wartezeit je Browser und Obergrenze gemeinsam mit Einladungscodes | `ResetThrottleIT.sharesWaitingTime`, `ResetThrottleIT.sharesInstanceLimit`; Rechnung SC-003: 876.000 × 40 / 31¹² ≈ 4,5 · 10⁻¹¹ | erfüllt |
| T-K5 | Aufzählen von Konten | eine Antwort `RESET_REJECTED`; HMAC und Kontosuche in jedem Fall; Grund der Abweisung erst nach beiden Faktoren | `ResetIT.alwaysHashesAndLooksUp`, `LockedLoginIT.wrongFactorsNeutral`, `ResetPendingLoginIT.wrongFactorNeutral` | erfüllt; Zeitverhalten nur strukturell geprüft (gleiche Aufrufe), nicht gemessen |
| T-K6 | Kein Administrator bleibt übrig | Zähler `admins` in derselben Transaktion, Prüfung des Handelnden | `MutualLockIT.exactlyOneLockSucceeds`, `ResetConcurrencyIT.lockOrResetSucceeds`, `ResetCodeIT.refusesLastAdministrator` | erfüllt |
| T-K7 | Alte Faktoren nach Zurücksetzen nutzbar | `RESET_PENDING` verweigert jede Sitzung; Abschluss ersetzt alle Faktoren in einer Transaktion | `ResetIT.oldFactorsRefused`, `ResetPendingLoginIT` | erfüllt |
| T-K8 | Vorläufige Faktoren vor Abschluss nutzbar | `pendingUntil`-Passkeys von `PasskeyStore.findByCredentialId` ignoriert; vorläufiger Hash in `accounts.reset`; ohne neuen Passkey weder Ersatzcodes noch Abschluss | `ResetIT.pendingFactorsUnusable`, `ResetIT.noCompletionWithoutPasskey` (neu) | erfüllt |
| T-K9 | Doppeltes Einlösen | bedingter Übergang `OPEN → USED` in der Abschlusstransaktion | `ResetConcurrencyIT.completesOnce` | erfüllt |
| T-K10 | Codewert oder Vermerk abgeflossen | HMAC mit getrenntem Schlüssel; Wert nie in Log, Ereignis, URL, Browserspeicher; Vermerk beim Entsperren gelöscht | `ResetMarkerLeakIT.markersNowhere`, `MaintenanceIT.createsResetCodes`, `AccountUnlockIT.unlocksAfterRenewal`, Frontend `AccountsPage.test.tsx` (kein Code im Speicher) | erfüllt |
| T-K11 | Rechteausweitung | `/api/admin/**` nur `ADMINISTRATOR`; unbekannte Felder → 400 (`StrictJsonConfiguration`) | `AuthorizationMatrixIT`, `AccountLockIT.validatesNote` (Feld `status` abgewiesen) | erfüllt |
| T-K12 | Mandatsangaben in der Kontenübersicht | `ManagedAccountView` ohne Faktor- und Mandatsfelder; keine Abhängigkeit auf `mandate` | `AccountOverviewIT.containsNoFactorsOrMandates`, `ModuleStructureTest` (neue Regeln) | erfüllt |
| T-K13 | Missbrauch durch den Betreiber | nur Wartungswerkzeug, eigene Datenbankrolle, Akteur `OPERATOR`; letzter Administrator nur mit `--confirm-last-administrator` | `MaintenanceIT`, `MaintenanceCommandTest` | erfüllt; Betriebsbuch offen (P-10) |
| T-K14 | CSRF | Token und `SameSite=Strict` wie 001 | `AccountManagementCsrfIT.refusesWithoutToken` (neu) | erfüllt |
| T-K15 | Vorgang ohne Ereignis | `requireInTransaction` bzw. `require` in allen ändernden Vorgängen | `AccountLockIT.noLockWithoutEvent`, `AccountUnlockIT.noUnlockWithoutEvent`, `ResetCodeIT.noCodeWithoutEvent`, `ResetCodeIT.expiryWaitsForEvent`, `ResetPendingLoginIT.noSessionWithoutRefusalEvent` (neu) | erfüllt |

## Bei der Prüfung gefundene Lücken (behoben)

1. **CSRF der Verwaltungsendpunkte nicht wirksam getestet.** Der CSRF-Test der Matrix sendet alle
   Operationen als Vertrauensperson; für `/api/admin/**` lautet die Antwort dort ohnehin 403 wegen
   der fehlenden Rolle. Neuer Test `AccountManagementCsrfIT` als Administrator nach erneuter
   Anmeldung und als anonymer Browser des Zurücksetzens: ohne oder mit falschem Token 403, keine
   Änderung, kein Ereignis. Der Code war bereits richtig.
2. **Abschluss ohne neuen Passkey nicht getestet** (ASVS V6: Wiederherstellung umgeht keine
   stärkeren Faktoren). Neuer Test `ResetIT.noCompletionWithoutPasskey`: Ersatzcodes 403,
   Abschluss 410, alte Faktoren unverändert. Der Code war bereits richtig.
3. **Abweisung bei ausgefallenem Ereignisspeicher nicht getestet** (FR-016). Neuer Test
   `ResetPendingLoginIT.noSessionWithoutRefusalEvent`: Antwort 503, trotzdem keine Sitzung;
   der Ausfall steht im technischen Log (`security_event_not_recorded`).

Bereits während der Umsetzung gefunden und behoben (Phase 5): alte Passkeys wurden bei der
Registrierung des neuen Passkeys ausgeschlossen (`ResetIT.doesNotExcludeOldPasskeys`); eine Sperre
während einer laufenden Neueinrichtung ließ die vorläufigen Angaben bis zum Ablaufjob liegen.

## Checkliste

Alle 32 Punkte von [checklists/security.md](checklists/security.md) sind als Anforderung erfüllt
markiert; die Umsetzung entspricht ihnen. Stichproben im Code: CHK008 (Ersatzcode bleibt
verbraucht, `LockedLoginIT.recoveryCodeRefusedAndUsed`), CHK011 (laufende Neueinrichtung endet
bei Sperre, Widerruf, neuem Code, `ResetIT.endsOnChanges`), CHK017 (Geräte nicht
wiederhergestellt, `AccountUnlockIT.unlocksAfterRenewal`), CHK018 (Bestätigungsschalter),
CHK024 (`RESET_CODE_CREATED` mit ersetztem Code), CHK025 (siehe Lücke 3), CHK030 (Hinweis beim
Vermerk in der Oberfläche).

## Offene Punkte vor dem Produktivbetrieb

| Punkt | Wo | Wer |
|-------|----|-----|
| Akzeptanz des Restrisikos R-16 (Kontoübernahme durch Administrator) | docs/risk-acceptance.md | Geschäftsführer |
| Freigegebener Text der Datenschutzhinweise zum Zurücksetzen | P-16, `frontend/src/features/reset/privacyNoticeReset.md` | Verantwortlicher |
| Abgleich der ASVS-Nummern gegen ASVS 5.0.0 bestätigen (am 2026-12-06 vorbereitet) | asvs-level2.md Abschnitt C | Prüfer |
| Auslegung zu ASVS 11.5.1 mittragen oder Codes verlängern (Rücksetz-, Einladungs- und Einrichtungscodes mit etwa 59 statt 128 Bit) | asvs-level2.md Abschnitt D | Geschäftsführer |

## Bewertung

Keine offene Schwachstelle in der Umsetzung gefunden. Die Änderungen an der Authentifizierung
sind aus Sicht dieser Prüfung mergefähig; produktiv nutzbar erst nach den offenen Punkten oben.
