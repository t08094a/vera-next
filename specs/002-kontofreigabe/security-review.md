# Sicherheitsprüfung: Kontofreigabe durch Administrator

**Stand**: 2026-12-01 · **Art**: ausdrückliche Sicherheitsprüfung nach Constitution
(Änderungen an Authentifizierung, Autorisierung, Kryptografie und Eingabeprüfung) ·
**Prüfer**: Autor (Selbstprüfung gegen Constitution, plan.md §Threat Model und
checklists/security.md), Bestätigung durch eine zweite Person steht aus.

## Ergebnis

Alle Bedrohungen T-A1 bis T-A15 sind durch Code und automatisierte Tests abgedeckt. Es gibt keine
offenen Befunde mit hoher Schwere. Drei Befunde mit niedriger Schwere und zwei offene
Nachweise sind unten aufgeführt.

## Bedrohungen und Nachweise

| Bedrohung | Umsetzung | Test |
|-----------|-----------|------|
| T-A1 Massenanlage, Raten von Codes | Code Pflicht vor jeder Angabe; 31¹² Möglichkeiten; Wartezeit je Browser-Cookie, gemeinsame Wartezeit ohne Cookie; Cookie schon beim Laden der Seite, damit Bots ohne Cookie berechtigte Erstversuche nicht blockieren; Obergrenze 100 je Stunde | `InvitationThrottleIT`, `RegistrationIT`, Rechnung in asvs-level2.md |
| T-A2 abgefangener Code | einmalig, 7 Tage, widerrufbar; Freigabe mit Rückfrage nach der Benutzerkennung; Ablehnung entfernt Zugangsdaten | `InvitationIT`, `ApprovalIT` |
| T-A3 Zugriff vor der Freigabe | Schritt `AWAITING_APPROVAL`; Rollen erst ab `ACTIVE`, je Anfrage aus der Datenbank (`SessionPolicyFilter`); `TrustedPersons` prüft zusätzlich im Dienst | `AwaitingApprovalIT`, `AuthorizationMatrixIT` |
| T-A4 Rechteausweitung | eigene Eingabetypen, unbekannte Felder → 400; Rollen nie aus Eingaben der Kontoanlage | `RegistrationIT.refusesManipulatedFields`, Matrix (feindliche Eingaben) |
| T-A5 Administrator sieht Mandate oder Zugangsdaten | Admin-Rolle ohne Mandatszugriff; Antworten ohne Zugangsdaten; ArchUnit-Regel | `AuthorizationMatrixIT`, `ApprovalIT`, `RoleManagementIT`, `ModuleStructureTest` |
| T-A6 doppelte Verwendung eines Codes | bedingter Übergang `OPEN → USED` in einer Transaktion mit dem Konto | `RegistrationConcurrencyIT`, `InvitationRepositoryIT` |
| T-A7 Codewert abgeflossen | nur HMAC mit getrenntem Schlüssel; Startabbruch ohne Schlüssel; Wert nie in Logs, Ereignissen, URLs, Browserspeicher | `RegistrationMarkerLeakIT`, `InvitationKeyStartupTest`, `InvitationsPage.test.tsx`, E2E us8 |
| T-A8 Aufzählung über Fehler | eine Antwort für alle Gründe, auch beim Abschluss (`410 REGISTRATION_EXPIRED`) | `RegistrationIT` |
| T-A9 Aussperren über die Obergrenze | Bremse nur bis Stundenende, nur Code-Eingabe | `InvitationThrottleIT.limitsInstancePerHour` |
| T-A10 liegengebliebene Konten | gleitende Frist 15/60 Minuten mit TTL; automatische Ablehnung nach 30 Tagen | `RegistrationIT`, `RegistrationExpiryJobIT` |
| T-A11 übernommener Administratorzugang | Passkey-Pflicht, erneute Anmeldung, Grenzen, lückenlose Ereignisse | `InvitationIT`, `ApprovalIT`, `RoleManagementIT`; Restrisiko R-15 |
| T-A12 Übernahme einer neuen Instanz | Einrichtungscode nur über das Wartungswerkzeug, nur ohne Administrator, höchstens eine Ersteinrichtung | `FirstAdministratorSetupIT`, `MaintenanceIT` |
| T-A13 CSRF | CSRF-Prüfung aller zustandsändernden Operationen | `AuthorizationMatrixIT.csrf` |
| T-A14 personenbezogene Daten | Vermerk und anonyme Ereignisse mit Fristen; Datenschutzhinweise | `RegistrationExpiryJobIT`, `SecurityEventLogIT`, `RegistrationCodePage.test.tsx` |
| T-A15 unbefugte Rollenvergabe | nur Administratoren mit erneuter Anmeldung, nicht das eigene Konto, letzter Administrator geschützt (Transaktion mit Wiederholung) | `RoleManagementIT`, `AccountProvisioningIT`, `MaintenanceIT` |

## Befunde

| Nr. | Schwere | Befund | Umgang |
|-----|---------|--------|--------|
| S-1 | niedrig | Beim Abbruch der Kontoanlage werden Passwort-Hash und Passkeys sofort entfernt; den restlichen vorläufigen Datensatz (Benutzerkennung, Handle) löscht die Datenbank über den TTL-Index innerhalb von etwa einer Minute, weil die Anwendung keine Konten löschen darf (Datenbankrolle, ADR 0006). | als Auslegung von FR-012 „sofort“ dokumentiert (research R4); keine Zugangsdaten bleiben |
| S-2 | niedrig | Ereignisse zu Freigabe, Ablehnung und Rollenänderung werden vor der Änderung geschrieben. Verliert die Änderung einen gleichzeitigen Wettlauf, bleibt ein Ereignis ohne wirksame Änderung. | bewusst: lieber ein Ereignis zu viel als eine Änderung ohne Ereignis (FR-021); Vorprüfungen machen den Fall selten |
| S-3 | niedrig | Ein Passwortwechsel eines wartenden Kontos meldete Erfolg, ohne das Passwort zu ändern. | behoben, Regressionstest in `AwaitingApprovalIT` |

## Offene Nachweise

- Erledigt 2026-12-01: ASVS-Nummern bestätigt (asvs-level2.md, Abschnitt E); E2E-Suite
  vollständig grün (quickstart.md). Manuelle Abnahme mit echtem Passkey auf der Zielumgebung
  steht aus.
- Bestätigung dieser Prüfung durch eine zweite Person (Constitution, Development Workflow).

## Hinweis außerhalb von 002

Mehrere Integrationstests aus 001 setzen ihre Uhr auf November 2026. Datensätze mit Ablauf nach
dieser Uhr (Wartezeiten, Mengenzähler) können vom TTL-Dienst der Datenbank, der mit Echtzeit
arbeitet, mitten im Test gelöscht werden. **Erledigt 2026-12-04**: Der TTL-Dienst ist im
Test-Container abgeschaltet (`MongoTestSupport`, `ttlMonitorEnabled=false`); die Tests prüfen nur,
dass die TTL-Indizes bestehen. Die Uhren der Tests können damit beliebig liegen.

## Nachträge aus dem Code-Review vom 2026-12-04

Alle sieben Befunde sind behoben, jeweils mit Test zuerst:

| Nr. | Befund | Behebung | Test |
|-----|--------|----------|------|
| R-1 | Abgelaufene erneute Anmeldung galt auf den Verwaltungsseiten und unter „Zugang verwalten“ (001) weiter; kein neues Formular | gültig nur bis zur Zeit in der Zukunft, Neuladen des Anmeldestands nach `REAUTHENTICATION_REQUIRED` | `AccountPage.test.tsx`, `AccountsPage.test.tsx`, `ApprovalsPage.test.tsx`, `InvitationsPage.test.tsx` |
| R-2, R-3 | Ereignisse vor der bedingten Änderung (Rollen, Freigabe, Ablehnung, Abschluss, Widerruf); bei verlorenem Wettlauf Ereignis ohne Änderung | Ereignis nur nach wirksamer Änderung (ersetzt S-2). **Korrektur**: Die Aussage „in derselben Transaktion, rollt zurück“ traf zunächst nicht zu, weil das Protokoll außerhalb jeder Transaktion schrieb; behoben mit dem zweiten Review (R2-1) | `DecisionEventsIT`, `RoleManagementIT` |
| R-4 | Ersteinrichtung ohne Wiederholung bei Schreibkonflikt | Wiederholung wie bei Rollenänderungen | `DecisionEventsIT.retriesFirstSetupOnConflict` |
| R-5 | gültiger Code setzte die Wartezeit des Browsers zurück | Zurücksetzen erst nach abgeschlossener Kontoanlage | `InvitationThrottleIT.validCodeDoesNotResetCounter` |
| R-6 | Konto ohne gespeicherte Rollen führte zu Fehler 500 | Rollendifferenz ohne `EnumSet.copyOf` | `RoleManagementIT.handlesAccountWithoutRoles` |
| R-7 | `admin revoke` beim einzigen Administrator ohne andere Rolle unmöglich | Rolle Vertrauensperson ersetzt die Rolle Administrator | `AccountProvisioningIT.revokesOnlyRoleOfAdministrator` |

## Nachträge aus dem zweiten Code-Review vom 2026-12-04

| Nr. | Befund | Behebung | Test |
|-----|--------|----------|------|
| R2-1 | Ereignisse zu Änderungen wurden außerhalb der Transaktion geschrieben (`NOT_SUPPORTED`): nach gescheitertem Commit blieben sie stehen, nach Wiederholung doppelt | neue Schreibmethode `recordInTransaction` (`MANDATORY`), Protokollzeile erst nach dem Commit; genutzt für Rollen, Freigabe, Ablehnung, Abschluss, Erzeugen und Widerruf von Codes | `DecisionEventsIT.roleEventOnceAfterRetriedConflict`, `failedApprovalLeavesNoEvent` |
| R2-2 | gleichzeitige Entscheidungen über ein Konto: Fehler 500, Job brach ab | Wiederholung bei Schreibkonflikt (dann 409); Job fängt Fehler je Konto | `DecisionEventsIT.retriesApprovalOnConflict`, `rejectOverdueContinuesAfterFailure` |
| R2-3 | Code gespeichert, obwohl das Tageslimit 429 meldete | Kontingent zuerst atomar verbrauchen, bei nicht gespeichertem Code zurückgeben | `DecisionEventsIT.refusedCreationStoresNoCode` |
| R2-4 | `INVITATION_CREATED` vor dem Speichern | Ereignis in der Transaktion des Codes | `DecisionEventsIT.noCreatedEventWithoutCode` |
| R2-5 | ein scheiternder Schritt des stündlichen Jobs stoppte die folgenden, beim Start auch den Start | jeder Schritt einzeln abgesichert | `JobRobustnessIT.failingStepDoesNotStopOthers` |
| R2-6 | Zusammenfassung der Bremse ging bei Schreibfehler verloren | Markierung wird bei Fehler zurückgenommen | `JobRobustnessIT.lostSummaryIsRetried` |
| R2-7 | doppelte Stunde der Zeitumstellung teilte einen Zähler | Stundenfenster in UTC | `AttemptWindowTest` |
| R2-8 | gleiche Benutzerkennung für zwei Kontoanlagen: Fehler 500 | bei Kollision neue Kennung ziehen | `DecisionEventsIT.drawsNewUsernameOnCollision` |
| R2-9 | Abschluss ohne Cookie setzte die gemeinsame Wartezeit aller Browser ohne Cookie zurück | gemeinsamer Zählweg wird nie zurückgesetzt | `InvitationThrottleIT.completionWithoutCookieKeepsSharedWait` |

## Nachträge aus dem Review von PR #3 (2026-12-04)

| Befund | Umgang | Test |
|--------|--------|------|
| Wartezeit je Browser lässt sich mit einem neuen oder erfundenen `VERA_REG`-Cookie je Versuch umgehen | **nicht behoben, bewertet**: Auch ein signiertes Cookie hilft nicht, weil der Server jedem Besucher beim Laden der Seite ein neues ausgibt. Gegen Skripte schützt die Obergrenze je Instanz (Rechnung SC-001 unverändert); deren Bremse kann berechtigte Personen bis Stundenende aussperren (T-A9, akzeptiert). Doku in `InvitationThrottle` korrigiert | – |
| Ereignisse der Obergrenze und der Meldung gingen bei Schreibfehler verloren; Stunde wurde neu von der Uhr gelesen | Stunde des gerade gezählten Dokuments, Markierung bei Fehler zurückgenommen; Zusammenfassung auch ohne Ereignis der Obergrenze | `JobRobustnessIT.lostLimitEventIsRetried` |
| doppelte Bestätigung der Ersatzcodes beendete die Sitzung des gerade angelegten Kontos | `409 REGISTRATION_COMPLETED` ohne Sitzungsende, wenn das Konto schon angelegt ist | `DecisionEventsIT.duplicateAcknowledgementKeepsSession` |
| `PASSWORD_CHANGED` vor dem bedingten Passwortwechsel | Wechsel und Ereignis in einer Transaktion | `DecisionEventsIT.noPasswordEventWithoutChange`, `AccountManagementIT.noChangeWithoutEvent` |
| Abschluss der Kontoanlage ohne Prüfung auf Passkey | Prüfung wie in 001 | `RegistrationIT.refusesCompletionWithoutPasskey` |
| Rückgabe des Tageskontingents nach Mitternacht traf den falschen Tag | Rückgabe im Zeitfenster der Zählung | `UsageLimiterIT.releasesTheCountedDay` |
| `SETUP_CODE_CREATED` vor dem Speichern, Prüfung auf Administrator außerhalb der Transaktion | beides in der Transaktion des Codes | `DecisionEventsIT.noSetupCodeWithoutEvent` |
| `.env` ohne abschließenden Zeilenumbruch: neue Variable an letzte Zeile angehängt | Zeilenumbruch ergänzt | manuell geprüft |
| Rollen im AuthState bei wartendem Konto | **nicht geändert**: so im Vertrag festgelegt; das Frontend prüft zusätzlich den Schritt | – |

