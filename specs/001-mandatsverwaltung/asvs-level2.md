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
- 11.5.1 (ergänzt 2026-12-06, Features 002 und 003): Einladungs-, Einrichtungs- und
  Rücksetzcodes haben etwa 59 statt 128 Bit, damit sie sich vorlesen lassen; ausgeglichen durch
  Wartezeiten, Obergrenze, kurze Gültigkeit und HMAC (003 asvs-level2.md Abschnitt D).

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

Der Nachweis je Anforderung steht in Abschnitt F.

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

## F. Nachweis je Anforderung (SC-015, Stand 2026-11-30)

Quelle: OWASP ASVS 5.0.0, englische CSV aus dem offiziellen Repository, Stufen 1 und 2 ohne
die Kapitel V5, V9, V10 und V17: **201 Anforderungen**.

| Status | Bedeutung | Anzahl |
|--------|-----------|--------|
| erfüllt | Nachweis durch Test, Konfiguration oder Dokument | 146 |
| n. z. | nicht zutreffend, Begründung in der Zeile | 32 |
| Betrieb | Nachweis durch die Plattform; Punkt der Freigabeliste (docs/operations/production-readiness.md) | 16 |
| Auslegung | inhaltlich bestätigte Auslegung (Abschnitt D) bzw. vom Geschäftsführer zu bestätigen | 4 |
| offen | kommt mit dem Feature Kontoverwaltung (Freigabepunkt P-13) | 3 |

Vor dem Produktivbetrieb (P-06) müssen „Betrieb“ nachgewiesen, „Auslegung“ bestätigt und
„offen“ umgesetzt oder als Abweichung in docs/risk-acceptance.md akzeptiert sein.

| ASVS | Stufe | Status | Nachweis |
|------|-------|--------|----------|
| 1.1.1 | 2 | erfüllt | Spring decodiert Pfad und Body genau einmal; JSON nur über Jackson in typisierte DTOs |
| 1.1.2 | 2 | erfüllt | Kodierung erst beim Ausgeben: React-JSX, Jackson, ECS-Logformat; kein Zusammensetzen von HTML oder Abfragen |
| 1.2.1 | 1 | erfüllt | React kodiert alle Ausgaben, kein `dangerouslySetInnerHTML` (ESLint `no-restricted-syntax`); API nur JSON |
| 1.2.2 | 1 | erfüllt | IDs in Pfaden mit `encodeURIComponent` (`client.ts`); IDs serverseitig nur Base64url (`MandateService`) |
| 1.2.3 | 1 | erfüllt | JSON nur über Jackson bzw. `JSON.stringify`; kein dynamisches JavaScript |
| 1.2.4 | 1 | erfüllt | MongoDB nur über Criteria-API mit Werten; Operatorobjekte als Eingabe abgewiesen (`AuthorizationMatrixIT.hostileInput`, `WebHardeningIT`) |
| 1.2.5 | 1 | n. z. | keine Betriebssystemaufrufe |
| 1.2.6 | 2 | n. z. | kein LDAP |
| 1.2.7 | 2 | n. z. | kein XPath |
| 1.2.8 | 2 | n. z. | kein LaTeX |
| 1.2.9 | 2 | n. z. | keine regulären Ausdrücke aus Eingaben, auch keine `$regex`-Abfragen |
| 1.3.1 | 1 | n. z. | keine HTML-Eingaben; Bemerkungen sind Klartext und werden als Text dargestellt |
| 1.3.2 | 1 | erfüllt | kein `eval`, kein `new Function`, kein SpEL mit Eingaben (ESLint `no-eval`, `no-implied-eval`); CSP ohne `unsafe-eval` (`WebHardeningIT.hardensPageHeaders`) |
| 1.3.3 | 2 | erfüllt | Positivlisten je Feld (data-model.md), Steuerzeichen abgewiesen (`MandateInputValidationTest`) |
| 1.3.4 | 2 | n. z. | keine Uploads, keine SVG von Nutzern |
| 1.3.5 | 2 | n. z. | kein Markdown, CSS oder andere Skriptinhalte von Nutzern |
| 1.3.6 | 2 | erfüllt | einziger ausgehender Aufruf mit fester URL und SHA-1-Präfix aus Hex (`PwnedPasswordRangeCheck`); keine Ziel-URLs aus Eingaben |
| 1.3.7 | 2 | n. z. | keine Templates; Oberfläche ist statisch ausgeliefertes React |
| 1.3.8 | 2 | n. z. | kein JNDI mit Eingaben |
| 1.3.9 | 2 | n. z. | kein Memcache |
| 1.3.10 | 2 | erfüllt | Logs nur mit SLF4J-Platzhaltern; kein `String.format` mit Eingaben |
| 1.3.11 | 2 | n. z. | kein E-Mail-Versand |
| 1.4.1 | 2 | erfüllt | Java und TypeScript sind speichersicher |
| 1.4.2 | 2 | erfüllt | Beträge mit Ober- und Untergrenze, Summen centgenau als `BigDecimal` (`TotalSumsTest`, `MandateInputValidationTest`) |
| 1.4.3 | 2 | erfüllt | Speicherverwaltung der JVM; Ressourcen mit try-with-resources |
| 1.5.1 | 1 | n. z. | kein XML |
| 1.5.2 | 2 | erfüllt | Sitzungen als JSON mit Positivliste der Typen (ADR 0004, `SessionStoreSpikeIT`); keine Java-Serialisierung; Jackson ohne Default Typing |
| 2.1.1 | 1 | erfüllt | data-model.md (Felder mit Länge, Muster, Pflicht), contracts/openapi.yaml |
| 2.1.2 | 2 | erfüllt | data-model.md: Einzugsermächtigung ↔ Bankverbindung, Kündigungsart ↔ Datum, Aushändigung ↔ Widerspruch |
| 2.1.3 | 2 | erfüllt | FR-056 und security-inventory.md Abschnitt 6: 10 Anlagen, 20 Änderungen je Tag, 300 Abrufe je 10 Minuten; Fristen FR-063 bis FR-071 |
| 2.2.1 | 1 | erfüllt | Positivlisten je Feld (`MandateInputValidator`), Formatprüfung der DTOs (`TerminationRequests`) (`MandateInputValidationTest`, `ObjectionIT.malformedReceipt`) |
| 2.2.2 | 1 | erfüllt | Prüfung im Service; Browserprüfung nur zur Bedienung (`CreateMandateIT`, `us2-anlegen.spec.ts` Szenario 4) |
| 2.2.3 | 2 | erfüllt | Kombinationen geprüft (`MandateInputValidationTest`, `TerminationRulesTest`, `CreateMandateIT`) |
| 2.3.1 | 1 | erfüllt | Anmeldeschritte als Zustand der Sitzung; jeder Endpunkt nur im passenden Schritt (`AuthorizationMatrixIT`, `InitialSetupIT`) |
| 2.3.2 | 2 | erfüllt | Mengengrenzen und Fristen (`UsageLimiterIT`, `CreateMandateIT`, `ErroneousDeletionIT.periodExpired`, `ObjectionIT.objectionPeriod`) |
| 2.3.3 | 2 | erfüllt | Änderung, Zählung und Protokolleintrag in einer Transaktion (ADR 0006, `MandateModuleTest`) |
| 2.3.4 | 2 | erfüllt | eindeutige Mandatsnummern unter Last, optimistische Sperre (`CreateMandateIT`, `UpdateMandateIT`, ADR 0006) |
| 2.4.1 | 2 | erfüllt | Mengengrenzen je Konto, Wartezeiten der Anmeldung (`UsageLimiterIT`, `LoginThrottleTest`); Ratenbegrenzung der Plattform P-01 |
| 3.2.1 | 1 | erfüllt | API mit `Content-Type: application/json`, `nosniff` und CSP `sandbox` (`WebHardeningIT.hardensApiHeaders`) |
| 3.2.2 | 1 | erfüllt | React rendert Werte als Text; kein `innerHTML` |
| 3.3.1 | 1 | erfüllt | Cookies `__Host-VERA_SESSION`, `__Host-XSRF-TOKEN`, Gerätecookie mit `Secure` (`SessionLifetimeIT`, `LoginIT`) |
| 3.3.2 | 2 | erfüllt | alle Cookies `SameSite=Strict` (`SessionStoreSpikeIT`, `LoginIT`) |
| 3.3.3 | 2 | erfüllt | Präfix `__Host-` für alle Cookies (`SessionLifetimeIT`) |
| 3.3.4 | 2 | erfüllt | Sitzungs- und Gerätecookie `HttpOnly`; Sitzungs-ID nie im Body (`SessionStoreSpikeIT`) |
| 3.4.1 | 1 | erfüllt | HSTS `max-age=31536000; includeSubDomains` auf allen Antworten (`WebHardeningIT`); TLS davor P-09 |
| 3.4.2 | 1 | erfüllt | kein CORS; fremde Ursprünge erhalten keine Freigabe (`HttpSurfaceIT.noCrossOriginSharing`) |
| 3.4.3 | 2 | erfüllt | CSP für Seiten und API (`WebHardeningIT.hardensPageHeaders`, `hardensApiHeaders`) |
| 3.4.4 | 2 | erfüllt | `X-Content-Type-Options: nosniff` (`WebHardeningIT`) |
| 3.4.5 | 2 | erfüllt | `Referrer-Policy: no-referrer` (`WebHardeningIT`) |
| 3.4.6 | 2 | erfüllt | `frame-ancestors 'none'` (`WebHardeningIT`) |
| 3.5.1 | 1 | erfüllt | CSRF-Token für jede ändernde Anfrage, `SameSite=Strict` (`AuthorizationMatrixIT.csrf`) |
| 3.5.2 | 1 | erfüllt | kein Verlass auf Preflight: CSRF-Token und strikter Content-Type (`AuthorizationMatrixIT.csrf`, `WebHardeningIT`) |
| 3.5.3 | 1 | erfüllt | Änderungen nur mit POST, PUT oder DELETE (contracts/openapi.yaml, `AuthorizationMatrixIT`) |
| 3.5.4 | 2 | Betrieb | eigener Hostname je Instanz, P-09 |
| 3.5.5 | 2 | n. z. | kein `postMessage` |
| 3.7.1 | 2 | erfüllt | React 19, aktuelle Browser; keine Plugins; Abhängigkeiten geprüft in der CI |
| 3.7.2 | 2 | erfüllt | keine Weiterleitung auf fremde Hosts; einzige Weiterleitung `/anmelden` (`client.ts`) |
| 4.1.1 | 1 | erfüllt | `application/json` bzw. `application/problem+json` (RFC 8259: UTF-8 ohne Parameter), Seiten `text/html;charset=UTF-8` |
| 4.1.2 | 2 | Betrieb | Weiterleitung von HTTP nur für Seiten, nicht für `/api` (quickstart.md, P-09) |
| 4.1.3 | 2 | Betrieb | `server.forward-headers-strategy: native`; Plattform überschreibt `X-Forwarded-*` (P-09) |
| 4.2.1 | 2 | Betrieb | Grenzen der Nachrichten durch Tomcat und Load Balancer; Schutz gegen Request Smuggling durch die Plattform (P-09) |
| 4.3.1 | 2 | n. z. | kein GraphQL |
| 4.3.2 | 2 | n. z. | kein GraphQL |
| 4.4.1 | 1 | n. z. | keine WebSockets |
| 4.4.2 | 2 | n. z. | keine WebSockets |
| 4.4.3 | 2 | n. z. | keine WebSockets |
| 4.4.4 | 2 | n. z. | keine WebSockets |
| 6.1.1 | 1 | erfüllt | research R4, FR-003, FR-047, FR-062: Wartezeiten je Gerät, Plattformbegrenzung, Meldung gehäufter Fehlversuche |
| 6.1.2 | 2 | erfüllt | Kontextwörter in FR-054 (Name der Anwendung, Organisation, Benutzerkennung) |
| 6.1.3 | 2 | erfüllt | ein Anmeldeweg: Passwort und Passkey, ersatzweise Ersatzcode (ADR 0003, contracts/modules.md) |
| 6.2.1 | 1 | erfüllt | mindestens 15 Zeichen (`PasswordPolicyTest`, `InitialSetupIT`) |
| 6.2.2 | 1 | erfüllt | Passwortwechsel (`AccountManagementIT`, `us6-zugang.spec.ts` Szenario 1) |
| 6.2.3 | 1 | erfüllt | Wechsel nach erneuter Anmeldung mit Passwort und zweitem Faktor (`AccountManagementIT`); Auslegung: die erneute Anmeldung ersetzt das aktuelle Passwort im Formular |
| 6.2.4 | 1 | erfüllt | Liste kompromittierter Passwörter (Pwned Passwords, umfasst die häufigsten) (`PwnedPasswordCheckerTest`, `InitialSetupIT`) |
| 6.2.5 | 1 | erfüllt | keine Zeichenregeln (`PasswordPolicyTest`) |
| 6.2.6 | 1 | erfüllt | `type="password"` in allen Passwortfeldern (`LoginPage.test.tsx`, `AccountPage.test.tsx`) |
| 6.2.7 | 1 | erfüllt | kein Einfügeverbot; `autocomplete` für Passwortmanager (`InitialPasswordPage.tsx`, `AccountPage.tsx`, contracts/ui.md) |
| 6.2.8 | 1 | erfüllt | Passwort unverändert geprüft (`PasswordPolicyTest`, research R4) |
| 6.2.9 | 2 | erfüllt | bis 128 Zeichen (`PasswordPolicyTest`) |
| 6.2.10 | 2 | erfüllt | kein Ablauf außer Startpasswort (FR-005) |
| 6.2.11 | 2 | erfüllt | Kontextwörter abgewiesen (`PasswordPolicyTest`, `InitialSetupIT`) |
| 6.2.12 | 2 | erfüllt | Pwned Passwords mit k-Anonymität, sicheres Scheitern (`PwnedPasswordCheckerTest`) |
| 6.3.1 | 1 | erfüllt | ansteigende Wartezeiten, bekannte Geräte (`LoginThrottleTest`, `LoginIT`) |
| 6.3.2 | 1 | erfüllt | keine Standardkonten; Testkonten nur in `localDev`, Produktivartefakt startet nicht mit ihnen (`StartupSafetyTest`) |
| 6.3.3 | 2 | erfüllt | Passwort und Passkey verpflichtend (`AuthorizationMatrixIT`, `LoginIT`) |
| 6.3.4 | 2 | erfüllt | keine weiteren Anmeldewege; alle Endpunkte je Schritt geprüft (`AuthorizationMatrixIT`) |
| 6.4.1 | 1 | Auslegung | Startpasswort zufällig, nach Richtlinie, 7 Tage gültig (FR-005; Auslegung D) |
| 6.4.2 | 1 | erfüllt | keine Hinweise oder Sicherheitsfragen |
| 6.4.3 | 2 | offen | Zurücksetzen vergessener Passwörter kommt mit dem Feature Kontoverwaltung (P-13) |
| 6.4.4 | 2 | offen | Ersatzcodes vorhanden; Identitätsprüfung bei verlorenen Faktoren kommt mit dem Feature Kontoverwaltung (P-13) |
| 6.5.1 | 2 | erfüllt | Ersatzcodes einmal nutzbar (`LoginIT`, `us6-zugang.spec.ts` Szenario 4) |
| 6.5.2 | 2 | erfüllt | 128 Bit; dennoch mit Salz gehasht gespeichert |
| 6.5.3 | 2 | erfüllt | `SecureRandom` (`RecoveryCodes`) |
| 6.5.4 | 2 | erfüllt | 128 Bit (`SessionLifetimeIT.randomValuesHaveEnoughBits`) |
| 6.5.5 | 2 | n. z. | keine Out-of-Band-Codes und kein TOTP; Ersatzcodes gelten bis zur Neuerzeugung |
| 6.6.1 | 2 | n. z. | kein Out-of-Band-Verfahren |
| 6.6.2 | 2 | n. z. | kein Out-of-Band-Verfahren |
| 6.6.3 | 2 | n. z. | kein Out-of-Band-Verfahren |
| 6.8.1 | 2 | n. z. | kein externer Identitätsdienst |
| 6.8.2 | 2 | n. z. | kein externer Identitätsdienst |
| 6.8.3 | 2 | n. z. | kein SAML |
| 6.8.4 | 2 | n. z. | kein externer Identitätsdienst |
| 7.1.1 | 2 | erfüllt | 15 Minuten Inaktivität, 8 Stunden Höchstdauer, erneute Anmeldung (FR-004, FR-057, security-inventory.md) |
| 7.1.2 | 2 | Auslegung | unbegrenzt, sichtbar und beendbar (Auslegung D, FR-052) |
| 7.1.3 | 2 | n. z. | keine föderierte Anmeldung |
| 7.2.1 | 1 | erfüllt | Sitzungen nur serverseitig in MongoDB (ADR 0004) |
| 7.2.2 | 1 | erfüllt | dynamische Referenztoken (Spring Session) |
| 7.2.3 | 1 | erfüllt | 256 Bit aus `SecureRandom` (`SessionLifetimeIT.randomValuesHaveEnoughBits`) |
| 7.2.4 | 1 | erfüllt | neue ID je Anmeldeschritt und nach erneuter Anmeldung, alte ungültig (`LoginIT`, `SessionStoreSpikeIT`, `AccountManagementIT`) |
| 7.3.1 | 2 | erfüllt | 15 Minuten (`SessionLifetimeIT`, `SessionContext.test.tsx`) |
| 7.3.2 | 2 | erfüllt | 8 Stunden (`SessionLifetimeIT`) |
| 7.4.1 | 1 | erfüllt | Abmelden und Ablauf löschen die Sitzung (`SessionLifetimeIT`) |
| 7.4.2 | 1 | offen | Sperren und Löschen von Konten kommt mit dem Feature Kontoverwaltung (P-13); bis dahin `sessions --user` (docs/operations/maintenance.md) |
| 7.4.3 | 2 | erfüllt | Angebot nach Änderung eines Faktors (`AccountManagementIT`, `us6-zugang.spec.ts`) |
| 7.4.4 | 2 | erfüllt | „Abmelden“ auf jeder angemeldeten Seite (`Router.test.tsx`, `privacy.spec.ts`) |
| 7.4.5 | 2 | erfüllt | Wartungswerkzeug `sessions --user`/`--all` (`MaintenanceIT`, docs/operations/maintenance.md) |
| 7.5.1 | 2 | erfüllt | erneute Anmeldung mit beiden Faktoren vor Änderungen am Zugang (`AccountManagementIT`) |
| 7.5.2 | 2 | erfüllt | Sitzungsübersicht, Beenden nach erneutem Passwort (`AccountManagementIT`, `us6-zugang.spec.ts` Szenario 5) |
| 7.6.1 | 2 | n. z. | kein externer Identitätsdienst |
| 7.6.2 | 2 | erfüllt | Sitzung entsteht nur durch Anmelden |
| 8.1.1 | 1 | erfüllt | contracts/modules.md, contracts/openapi.yaml, security-inventory.md Abschnitt 4 |
| 8.1.2 | 2 | erfüllt | data-model.md: Nummer, Zuständige, Summen, Status nur durch das System; contracts/openapi.yaml |
| 8.2.1 | 1 | erfüllt | deny-by-default in Filterkette und Service (`AuthorizationMatrixIT`, `MandateModuleTest`) |
| 8.2.2 | 1 | erfüllt | nur eigene Mandate (`ForeignMandateAccessIT`, `ForeignMandateReadIT`) |
| 8.2.3 | 2 | erfüllt | vom System gesetzte Felder abgewiesen (`CreateMandateIT`, `us2-anlegen.spec.ts` Szenario 4) |
| 8.3.1 | 1 | erfüllt | Prüfung im Service (`MandateModuleTest`, `ForeignMandateAccessIT`) |
| 8.4.1 | 2 | erfüllt | eine Instanz mit eigenem Schlüssel je Organisation (FR-040, SC-011, `StoredDataEncryptionIT`, `SessionLifetimeIT`) |
| 11.1.1 | 2 | erfüllt | ADR 0005, docs/operations/maintenance.md, backup-restore.md |
| 11.1.2 | 2 | erfüllt | Kryptoinventar (security-inventory.md Abschnitt 2) |
| 11.2.1 | 2 | erfüllt | Google Tink, Spring Security (Argon2 über Bouncy Castle), JDK `SecureRandom`, webauthn4j |
| 11.2.2 | 2 | erfüllt | Tink-Schlüsselsatz mit Wechsel und Neuverschlüsselung (`MaintenanceIT`); Argon2-Parameter im Hash gespeichert, neue Parameter gelten ab dem nächsten Passwortwechsel |
| 11.2.3 | 2 | erfüllt | AES-256, Zufallswerte mindestens 128 Bit, SHA-256 |
| 11.3.1 | 1 | erfüllt | nur AES-GCM (`DataProtectorTest`) |
| 11.3.2 | 1 | erfüllt | AES-256-GCM (`TinkConfig2026`) |
| 11.3.3 | 2 | erfüllt | authentifizierte Verschlüsselung mit Zusatzdaten (`DataProtectorTest`, `StoredDataEncryptionIT`) |
| 11.4.1 | 1 | Auslegung | SHA-1 nur für den Passwortprüfdienst (Auslegung D) |
| 11.4.2 | 2 | erfüllt | Argon2id, 19 MiB, 2 Durchläufe (`PasswordHashing`, research R4) |
| 11.4.3 | 2 | erfüllt | SHA-256; Signaturen der Passkeys durch webauthn4j |
| 11.4.4 | 2 | n. z. | keine Schlüssel aus Passwörtern |
| 11.5.1 | 2 | erfüllt | `SecureRandom`, mindestens 128 Bit (`SessionLifetimeIT.randomValuesHaveEnoughBits`); Einladungs-, Einrichtungs- und Rücksetzcodes aus 002 und 003 haben etwa 59 Bit (Auslegung D) |
| 11.6.1 | 2 | erfüllt | Schlüsselerzeugung durch Tink; Signaturprüfung der Passkeys mit den Verfahren von WebAuthn |
| 12.1.1 | 1 | Betrieb | TLS 1.2/1.3 am Load Balancer (P-09) |
| 12.1.2 | 2 | Betrieb | empfohlene Cipher Suites am Load Balancer (P-09) |
| 12.1.3 | 2 | n. z. | keine mTLS-Clientzertifikate an der Anwendung |
| 12.2.1 | 1 | Betrieb | nur HTTPS nach außen (P-09) |
| 12.2.2 | 1 | Betrieb | öffentliche Zertifikate (P-09) |
| 12.3.1 | 2 | erfüllt | TLS zur Datenbank Pflicht (`StartupSafetyTest`); zu Pwned Passwords HTTPS; Log-System P-03 |
| 12.3.2 | 2 | erfüllt | Standardprüfung der Zertifikate im MongoDB-Treiber und `HttpClient`; keine Ausnahmen |
| 12.3.3 | 2 | erfüllt | keine weiteren internen HTTP-Dienste; Load Balancer → Anwendung nach Plattform (P-09) |
| 12.3.4 | 2 | Betrieb | Zertifikate der Plattform und von Atlas (P-07, P-09) |
| 13.1.1 | 2 | erfüllt | Kommunikationsbeziehungen (security-inventory.md Abschnitt 5) |
| 13.2.1 | 2 | erfüllt | Datenbank mit X.509 ohne Passwort im Produktivbetrieb; Start mit Passwort verweigert (`StartupSafetyTest`, P-07) |
| 13.2.2 | 2 | erfüllt | minimale Rollen `veraApp`, `veraMaintenance` (`DatabaseRoleIT`, ADR 0006) |
| 13.2.3 | 2 | erfüllt | keine Standardzugangsdaten; lokale Passwörter zufällig (`LocalSecretsGenerator`) |
| 13.2.4 | 2 | Betrieb | ausgehend nur Datenbank und Pwned Passwords (security-inventory.md Abschnitt 5); Durchsetzung per Egress-Regel der Plattform |
| 13.2.5 | 2 | Betrieb | wie 13.2.4 |
| 13.3.1 | 2 | Betrieb | Schlüsselsatz und Zertifikate aus dem Secret-Dienst (P-08) |
| 13.3.2 | 2 | Betrieb | wenige benannte Personen, protokollierter Zugriff (P-08, Risikoakzeptanz R-04) |
| 13.4.1 | 1 | erfüllt | Image ohne `.git`; Pfad nicht erreichbar (`HttpSurfaceIT.hidesInternalPaths`) |
| 13.4.2 | 2 | erfüllt | keine Devtools, Fehlerseiten ohne Details (`application.yaml`, `WebHardeningIT.hidesInternalErrors`) |
| 13.4.3 | 2 | erfüllt | keine Verzeichnislisten (`HttpSurfaceIT.hidesInternalPaths`) |
| 13.4.4 | 2 | erfüllt | TRACE abgewiesen (`HttpSurfaceIT.rejectsTrace`) |
| 13.4.5 | 2 | erfüllt | kein Actuator, keine API-Dokumentation ausgeliefert (`HttpSurfaceIT.hidesInternalPaths`) |
| 14.1.1 | 2 | erfüllt | Datenklassen (security-inventory.md Abschnitt 1) |
| 14.1.2 | 2 | erfüllt | Schutz und Aufbewahrung je Datenklasse (security-inventory.md, docs/data-retention.md) |
| 14.2.1 | 1 | erfüllt | keine sensiblen Daten in URLs; Mandats-IDs zufällig (`MarkerValueLeakIT`) |
| 14.2.2 | 2 | erfüllt | `Cache-Control: no-store` für API und Seiten (`WebHardeningIT`, `privacy.spec.ts`) |
| 14.2.3 | 2 | erfüllt | keine Dritten, keine Tracker; CSP nur eigener Ursprung (`WebHardeningIT.hardensPageHeaders`) |
| 14.2.4 | 2 | erfüllt | security-inventory.md Abschnitte 1 und 3, ADR 0005, ADR 0007 |
| 14.3.1 | 1 | erfüllt | `Clear-Site-Data` beim Abmelden, Neuladen bei Rückkehr (`SessionLifetimeIT`, `privacy.spec.ts`) |
| 14.3.2 | 2 | erfüllt | `no-store` (`WebHardeningIT`, `privacy.spec.ts`) |
| 14.3.3 | 2 | erfüllt | kein Browser-Speicher, kein Service Worker (`privacy.spec.ts`) |
| 15.1.1 | 1 | Auslegung | Fristen vorgeschlagen (security-inventory.md Abschnitt 7), Bestätigung P-11 |
| 15.1.2 | 2 | erfüllt | CycloneDX-Stückliste, Abhängigkeiten nur aus Maven Central und npm mit Lockfile (security-inventory.md Abschnitt 8) |
| 15.1.3 | 2 | erfüllt | security-inventory.md Abschnitt 6 |
| 15.2.1 | 1 | erfüllt | Schwachstellenprüfung der Abhängigkeiten in der CI (`.github/workflows/ci.yml`), Release-Sperre |
| 15.2.2 | 2 | erfüllt | Parallelität der Passwortprüfung, Mengengrenzen, 64 KB (`UsageLimiterIT`, `RequestSizeLimitFilterTest`, `PasswordHashing`) |
| 15.2.3 | 2 | erfüllt | keine Test- oder Entwicklungsfunktionen im Produktivartefakt (`StartupSafetyTest`) |
| 15.3.1 | 1 | erfüllt | Antworten nur mit den Feldern aus contracts/openapi.yaml; ohne Schlüssel, Inhaber-ID und Versionsinterna |
| 15.3.2 | 2 | erfüllt | keine Weiterleitungen (`PwnedPasswordRangeCheck`: `Redirect.NEVER`) |
| 15.3.3 | 2 | erfüllt | unbekannte Felder abgewiesen, Systemfelder nicht setzbar (`WebHardeningIT`, `CreateMandateIT`) |
| 15.3.4 | 2 | Betrieb | `forward-headers-strategy: native`; vertrauenswürdige Proxy-Header durch die Plattform (P-09) |
| 15.3.5 | 2 | erfüllt | keine Typumwandlungen in JSON (`WebHardeningIT`); TypeScript strikt, `===` (ESLint `eqeqeq`) |
| 15.3.6 | 2 | erfüllt | kein Zusammenführen fremder Objekte in Objektliterale; JSON nur in typisierte Strukturen (ESLint `no-misused-spread`) |
| 15.3.7 | 2 | erfüllt | Daten nur aus dem JSON-Body, doppelte Schlüssel abgewiesen (`WebHardeningIT`); Abfrage nur `page` und `size` als Zahl |
| 16.1.1 | 2 | erfüllt | Protokollinventar (security-inventory.md Abschnitt 3) |
| 16.2.1 | 2 | erfüllt | Zeitpunkt, Benutzer, Quelladresse, Korrelations-ID, Typ, Mandats-IDs (`SecurityEventLogIT`) |
| 16.2.2 | 2 | Betrieb | Zeitpunkte als UTC (`SecurityEvent`); Zeitsynchronisation der Plattform |
| 16.2.3 | 2 | erfüllt | nur Datenbank und Standardausgabe (security-inventory.md Abschnitt 3) |
| 16.2.4 | 2 | erfüllt | ECS-JSON (`application.yaml`: `logging.structured.format.console: ecs`) |
| 16.2.5 | 2 | erfüllt | keine Passwörter, Codes, Feldinhalte (`MarkerValueLeakIT`, `SecurityEventLogIT`) |
| 16.3.1 | 2 | erfüllt | Erfolg und Fehlschlag je Faktor (`LoginIT`, `SecurityEventLogIT`) |
| 16.3.2 | 2 | erfüllt | `ACCESS_DENIED`, `MANDATE_NOT_ACCESSIBLE` (`ForeignMandateAccessIT`, `WebHardeningIT`) |
| 16.3.3 | 2 | erfüllt | `INPUT_REJECTED`, `USAGE_LIMIT_EXCEEDED`, Wartezeiten (`WebHardeningIT`, `UsageLimiterIT`, `InitialSetupIT`) |
| 16.3.4 | 2 | erfüllt | unerwartete Fehler mit Ausnahmeklasse und Korrelations-ID (`WebHardeningIT.hidesInternalErrors`); TLS-Fehler über den Treiber |
| 16.4.1 | 2 | erfüllt | strukturiertes JSON kodiert alle Werte; keine Eingabewerte in Logs (`MarkerValueLeakIT`) |
| 16.4.2 | 2 | erfüllt | Ereignisse nur einfügbar (`DatabaseRoleIT`); Log-System P-03 |
| 16.4.3 | 2 | Betrieb | Weiterleitung an getrenntes System (P-03, FR-061) |
| 16.5.1 | 2 | erfüllt | Problemantworten ohne Interna (`WebHardeningIT.hidesInternalErrors`) |
| 16.5.2 | 2 | erfüllt | Passwortprüfdienst nicht erreichbar → sicheres Scheitern (`PwnedPasswordCheckerTest`, R-08); Protokoll nicht schreibbar → 503 (`ReadMandatesIT`) |
| 16.5.3 | 2 | erfüllt | ohne Protokoll keine Änderung, keine Ausgabe, keine Anmeldung (`MandateModuleTest`, `ReadMandatesIT`, `LoginIT`) |
