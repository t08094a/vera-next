# Abgleich mit OWASP ASVS 5.0, Stufe 2

**Stand**: 2026-11-28 · **Quelle**: offizielle Anforderungsliste ASVS 5.0.0 (englische CSV) ·
**Maßstab**: FR-048, SC-015

**Umfang**: Stufen 1 und 2 umfassen 253 Anforderungen; 52 davon liegen in den hier nicht
zutreffenden Kapiteln V5, V9, V10 und V17. Die übrigen wurden **auf dem Papier** mit Spec und
Plan verglichen. Das ist **kein Nachweis**: Den liefert erst die Umsetzung mit Tests und
Dokumenten (SC-015).

## A. Beim Abgleich gefundene Verstöße des Entwurfs (jetzt eingearbeitet)

| ASVS | Stufe | Befund | Lösung |
|------|-------|--------|--------|
| 6.2.2, 6.2.3 | 1 | kein Passwortwechsel | FR-049, US6 |
| 6.1.1 | 1 | feste Sperre erlaubte böswilliges Aussperren | FR-003 |
| 6.2.8 | 1 | Passwort wurde vor dem Hashen normalisiert | R4, FR-006 |
| 7.2.3 | 1 | voreingestellte Sitzungs-ID (UUID) unter 128 Bit | R3, FR-057 |
| 11.5.1 | 2 | Mandats-ID und CSRF-Token als UUID; Ersatzcodes 80 Bit | FR-014, FR-057, R17 |
| 13.2.1 | 2 | Datenbankzugang mit unveränderlichem Passwort | FR-058 |
| 15.2.3 | 2 | Testkonten und lokale Sperrliste im Produktivartefakt | FR-059 |
| 2.4.1 | 2 | keine Mengenbegrenzung; ein Konto hätte den Nummernraum füllen können | FR-056 |
| 6.1.2, 6.2.11 | 2 | keine kontextbezogene Wortliste | FR-054 |
| 7.4.3, 7.5.1, 7.5.2 | 2 | keine Sitzungsübersicht, keine erneute Anmeldung vor Änderungen | FR-050 bis FR-052 |
| 7.4.5 | 2 | Betreiber konnte Sitzungen nicht beenden | FR-055 |
| 3.3.3 | 2 | CSRF-Cookie ohne `__Host-` | R17 |
| 16.4.3 | 2 | Protokolle nicht an getrenntes System | FR-061 |
| 11.1, 13.1.1, 14.1, 15.1, 16.1.1 | 1–2 | geforderte Dokumente fehlten | FR-060 |

## B. Nachweise, die der Betrieb liefern muss

| ASVS | Vorgabe |
|------|---------|
| 3.4.1, 3.5.4 | HSTS mit Subdomains; eigener Hostname je Instanz |
| 4.1.2, 4.1.3, 4.2.1, 15.3.4 | Weiterleitung nur für Seiten; vertrauenswürdige Proxy-Header; Schutz gegen Request Smuggling |
| 12.1, 12.2, 12.3 | TLS 1.2/1.3 mit empfohlenen Verfahren, öffentliche Zertifikate, geprüfte Zertifikate zu allen Diensten |
| 13.2.4, 13.2.5 | ausgehende Verbindungen nur zu Datenbank und Passwortprüfdienst |
| 13.3.1, 13.3.2 | Secret-Dienst mit minimalen Rechten (kein Hardware-Modul nötig) |
| 16.2.2, 16.4.2, 16.4.3 | synchronisierte Zeit; geschützte, getrennt gespeicherte Protokolle |

## C. Nicht zutreffend

V5 (keine Uploads in diesem Feature), V9, V10, V17; 6.6 (keine Out-of-Band-Verfahren), 6.8
(kein externer Identitätsdienst), 4.3 (kein GraphQL), 4.4 (keine WebSockets) sowie die
Injektionsarten in V1 für nicht verwendete Techniken (z. B. LDAP, XPath, LaTeX, E-Mail).
Die Einzelbegründungen gehören in den Nachweis.

## D. Auslegungen, die der Geschäftsführer mitträgt

Inhaltlich bestätigt am 2026-11-28.

- 6.4.1 verlangt eine „kurze“ Gültigkeit des Startpassworts; festgelegt sind 7 Tage.
- 11.4.1: SHA-1 wird nur verwendet, weil der Passwortprüfdienst es vorgibt.
- 7.1.2: Die Zahl gleichzeitiger Sitzungen ist unbegrenzt (dokumentiert, sichtbar, beendbar).

## Entscheidungen zu den früheren Punkten F1–F7

| Nr. | Ergebnis |
|-----|----------|
| F1 | Passkey nach FIDO2 (bei Stufe 2 nicht vorgeschrieben, freiwillig) |
| F2 | in 001 aufgenommen |
| F3 | ansteigende Wartezeiten |
| F4 | entfällt: Hardware-Modul erst ab Stufe 3; Secret-Dienst genügt |
| F5 | entfällt: Speicherverschlüsselung und ECH erst Stufe 3 |
| F6 | keine Maskierung der IBAN (erst Stufe 3) |
| F7 | Hinweis nach der Anmeldung aufgenommen (freiwillig); Kontextregeln erst Stufe 3 |

## E. Nachweise der Umsetzung (Stand 2026-11-30)

Nachweise je Kapitel mit den automatischen Prüfungen (`./gradlew -p backend check`,
`npm --prefix frontend run check`, E2E nach quickstart.md) und Dokumenten. Betriebliche
Nachweise aus Abschnitt B stehen in docs/operations/production-readiness.md.

**Noch offen (SC-015)**: Der zeilenweise Abgleich jeder der 201 zutreffenden Anforderungen mit
der offiziellen Liste (ASVS 5.0.0, CSV) gegen diese Tabelle; je Zeile Nachweis, „n. z.“ mit
Begründung oder akzeptierte Abweichung. Erst dann ist P-06 der Freigabeliste erfüllt.

| Kapitel | Umsetzung | Nachweis |
|---------|-----------|----------|
| V1 Kodierung und Bereinigung | React kodiert alle Ausgaben, kein `dangerouslySetInnerHTML`; MongoDB nur über Kriterien-API mit Werten, keine zusammengesetzten Abfragen; Operatorobjekte in Eingaben werden als Typfehler abgewiesen | `AuthorizationMatrixIT.hostileInput`, `MandateInputValidationTest.keepsSymbols`, ESLint-Regeln |
| V2 Validierung und Geschäftslogik | Positivlisten je Feld (data-model.md), Formatfehler an der Grenze (400), Feldregeln (422) ohne Teilspeicherung; Mengengrenzen (2.4.1); Fristen, Zustände und Bestätigungen serverseitig | `MandateInputValidationTest`, `TerminationRulesTest`, `CreateMandateIT`, `UpdateMandateIT`, `TerminationIT`, `ErroneousDeletionIT`, `ObjectionIT`, `UsageLimiterIT` |
| V3 Sicherheit der Weboberfläche | CSP, HSTS, `nosniff`, `no-referrer`, `frame-ancestors 'none'`; Cookies `__Host-`, HttpOnly, Secure, SameSite=Strict; CSRF-Token (3.3.3, 3.5.1); kein Browser-Speicher, Neuladen bei Rückkehr | `WebHardeningIT`, `AuthorizationMatrixIT.csrf`, `privacy.spec.ts`, `Router.test.tsx` |
| V4 API | strenges JSON, 64 KB, Problemantworten ohne Interna, nur benötigte Methoden | `WebHardeningIT`, `RequestSizeLimitFilterTest`, `AuthorizationMatrixIT` |
| V6 Authentifizierung | Passwort und Passkey mit Benutzerprüfung; 15 bis 128 Zeichen, unverändert geprüft, Liste kompromittierter Passwörter mit sicherem Scheitern, Kontextwörter (6.1.2, 6.2.x); ansteigende Wartezeiten ohne Sperre (6.1.1, 6.3.1); Startpasswort 7 Tage (6.4.1); Ersatzcodes 128 Bit einmalig (6.5.x); neutrale Meldungen; Passwortwechsel (6.2.2, 6.2.3) | `PasswordPolicyTest`, `PwnedPasswordCheckerTest`, `LoginThrottleTest`, `LoginIT`, `InitialSetupIT`, `AccountManagementIT`, `us1-anmelden.spec.ts`, `us6-zugang.spec.ts` |
| V7 Sitzungen | 256-Bit-IDs, neue ID je Anmeldeschritt und nach Änderungen, alte ID ungültig (7.2.x, ADR 0004); 15 Minuten Inaktivität, 8 Stunden Höchstdauer (7.3.x); Abmelden; Sitzungsübersicht und Beenden (7.4.3); Betreiber beendet Sitzungen (7.4.5); erneute Anmeldung vor Änderungen (7.5.x) | `SessionLifetimeIT`, `LoginIT.newSessionIdPerStep`, `AccountManagementIT`, `MaintenanceIT`, `SessionContext.test.tsx` |
| V8 Autorisierung | deny-by-default in Filterkette und Service; nur eigene Mandate; fremde wie nicht vorhandene; Administratoren ohne Inhaltszugriff | `AuthorizationMatrixIT`, `ForeignMandateAccessIT`, `ForeignMandateReadIT`, `MandateModuleTest.serviceChecksCaller` |
| V11 Kryptografie | AES-256-GCM (Tink), Schlüssel je Mandat unter Organisationsschlüssel, Wechsel und Neuverschlüsselung; Argon2id; `SecureRandom` mit mindestens 128 Bit (11.5.1); Kryptoinventar | ADR 0005, `StoredDataEncryptionIT`, `DataProtectorTest`, `MaintenanceIT`, `SessionLifetimeIT.randomValuesHaveEnoughBits`, docs/operations/security-inventory.md |
| V12 Sichere Kommunikation | TLS zur Datenbank Pflicht, sonst kein Start; TLS vor der Anwendung durch die Plattform | `StartupSafetyTest`, production-readiness.md P-09 |
| V13 Konfiguration | Geheimnisse nur aus Umgebung/Secret-Dienst; X.509 zur Datenbank (13.2.1); minimale Datenbankrollen; keine Testfunktionen im Produktivartefakt (15.2.3); Dokumente nach FR-060 | `StartupSafetyTest`, `DatabaseRoleIT`, `bootJar` ohne `localDev`, ADR 0006, deploy/mongodb/README.md |
| V14 Datenschutz | Datenklassen und Fristen; Inhalt anwendungsseitig verschlüsselt; keine Mandatsdaten in Logs, Ereignissen, Fehlern, Links; `no-store`; Formulare ohne Vervollständigung | `MarkerValueLeakIT`, `StoredDataEncryptionIT`, `privacy.spec.ts`, docs/operations/security-inventory.md, docs/data-retention.md |
| V15 Sicheres Programmieren und Architektur | Modulgrenzen geprüft, Stückliste, keine bekannten hohen Schwachstellen als Release-Sperre, Nebenläufigkeit mit optimistischer Sperre und Transaktionen | `ModuleStructureTest`, `cyclonedxBom`, `CreateMandateIT.concurrentRepeatedSubmission`, `ArchivingJobIT.parallelRuns`, ADR 0006 |
| V16 Protokollierung und Fehlerbehandlung | Sicherheitsereignisse nach FR-037 mit UTC, ohne Geheimnisse; Lesezugriffe vor Ausgabe; ohne Protokoll keine Änderung bzw. keine Anmeldung; Fehler ohne Interna; Weiterleitung an getrenntes System im Betrieb (16.4.3) | `SecurityEventLogIT`, `ChangeLogIT`, `ReadMandatesIT`, `LoginIT.refusesLoginWithoutEvent`, `WebHardeningIT.hidesInternalErrors`, ADR 0007, production-readiness.md P-03 |
