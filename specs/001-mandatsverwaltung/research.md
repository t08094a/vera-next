# Research: Mandatsverwaltung für Vertrauenspersonen

**Stand**: 2026-11-27 · **Spec**: [spec.md](spec.md) · **Plan**: [plan.md](plan.md)

Versionen wurden am 2026-11-27 in Maven Central, npm und Docker Hub abgefragt.

## R1 – Plattform und Versionen

**Entscheidung** (Stack durch den Auftraggeber vorgegeben, Versionen aus der Recherche):

| Bereich | Wahl |
|---------|------|
| Sprache Backend | Java 25 (LTS) |
| Backend | Spring Boot 4.2.0, Spring Security 7.2.0, Spring Data MongoDB, Spring Modulith 2.2.0 |
| Build Backend | Gradle 9.9.3 über Wrapper (das lokal installierte Gradle 4.4.1 ist unbrauchbar alt) |
| Sprache Frontend | TypeScript 5.9.3, `strict` |
| Frontend | React 19.3, React Router 8.5, Vite 8.4 |
| Node | 26 LTS |
| Datenbank | MongoDB 8.0, Replica Set; online MongoDB Atlas |

**Begründung**: Aktuelle stabile Linien. TypeScript bleibt auf 5.9, weil `openapi-typescript`
`^5.x` verlangt und `typescript-eslint` TypeScript ab 6.1 nicht unterstützt. Node 26, weil
es die aktive LTS-Linie ist (Node 24 nur noch in Wartung) und `eslint-plugin-jsdoc` mindestens
Node 22.22.2 verlangt. Die Version steht in `.nvmrc` und `package.json` (`engines`).
MongoDB 8.0 statt 9.0, weil die ältere Hauptversion bei Hostern breiter verfügbar ist.

**Verworfen**: TypeScript 7 (Werkzeuge noch nicht kompatibel); Thymeleaf (Vorgabe React).

## R2 – Auslieferung und Frontend-Anbindung

**Entscheidung**: Ein Deployable. Spring Boot liefert die gebaute React-Anwendung unter
derselben Herkunft aus. Anmeldung über serverseitige Sitzung mit Cookie (`HttpOnly`,
`Secure`, `SameSite=Strict`, in Produktion mit `__Host-`-Präfix), CSRF-Schutz über
`csrf.spa()`. Kein CORS. In der Entwicklung leitet der Vite-Server `/api` an das Backend weiter.

**Begründung**: Erfüllt Constitution III. Keine Token im Browser-Speicher, sofortiger Widerruf
von Sitzungen.

**Verworfen**: Getrennt gehostetes Frontend mit JWT (Token-Diebstahl über XSS, Widerruf
aufwendig); OAuth2/externer Identitätsdienst (nicht verlangt, bindet an Anbieter).

## R3 – Sitzungen

**Entscheidung**: Sitzungen in MongoDB über `org.mongodb:mongodb-spring-session` 4.0.0,
Serialisierung als JSON (keine Java-Serialisierung). Inaktivität 15 Minuten; ein eigener
Filter erzwingt 8 Stunden Höchstdauer und prüft je Anfrage den Kontostatus. Neue Sitzungs-ID
nach jedem Anmeldeschritt. Eigener `SessionIdGenerator` mit 256 Bit Zufall: Die
Voreinstellung (UUID) erfüllt ASVS 11.5.1 nicht.

**Begründung**: Mehrere Instanzen und Neustarts in der Cloud ohne „sticky sessions“.

**Risiko**: Die Bibliothek wurde gegen Spring Boot 4.0 gebaut, geplant ist 4.2. Die erste
technische Aufgabe ist ein Integrationstest dafür. Scheitert er, wird die
`SessionRepository`-Schnittstelle selbst über Spring Data implementiert.

**Verworfen**: Sitzungen im Arbeitsspeicher (bricht bei Skalierung); Redis (zusätzlicher Dienst).

## R4 – Passwörter

**Entscheidung**: Argon2id (19 MiB, 2 Durchläufe, Parallelität 1) über
`Argon2PasswordEncoder` mit BouncyCastle. Länge 15–128 Codepoints, **unverändert** geprüft
(keine Normalisierung, kein Trimmen; ASVS 6.2.8), keine Zusammensetzungsregeln. Abgewiesen
werden Passwörter, die Benutzerkennung oder Kontextwörter enthalten (FR-054). Gleichzeitige
Hash-Berechnungen werden begrenzt. Startpasswort und Erstanmeldung: Frist 7 Tage (FR-005).

Prüfung auf kompromittierte Passwörter hinter einer eigenen Schnittstelle:
- Produktion: Have-I-Been-Pwned-Bereichsabfrage (nur 5 Zeichen des SHA-1-Hashs verlassen das
  System; SHA-1 gibt der Dienst vor und dient hier nur dem Nachschlagen). Der Client folgt
  keinen Weiterleitungen.
- Lokal und in Tests: kleine Sperrliste ohne Netzzugriff, nicht im Produktivartefakt.

Ist der Dienst nicht erreichbar, wird die Passwortvergabe abgewiesen.

**Begründung**: `HaveIBeenPwnedRestApiPasswordChecker` aus Spring Security 7.2.0 fängt
Netzfehler ab und meldet „nicht kompromittiert“ (im Quelltext geprüft). Das widerspricht
„sicher scheitern“, daher ein eigener Adapter.

**Verworfen**: BCrypt (72-Byte-Grenze); Unicode-Normalisierung (verändert die Eingabe);
vollständige Offline-Hashliste (zig Gigabyte).

## R5 – Zweiter Faktor: Passkeys (FIDO2)

**Entscheidung**: WebAuthn über `spring-security-webauthn` 7.2.0 (mit webauthn4j). Passkey
nur **nach** angenommenem Passwort; Benutzerprüfung (PIN oder Biometrie) wird verlangt
(Voreinstellung der Bibliothek ist „bevorzugt“ und wird überschrieben); keine
Attestierungsprüfung. Synchronisierte Passkeys und Sicherheitsschlüssel sind zulässig.
Eigene MongoDB-Umsetzungen von `PublicKeyCredentialUserEntityRepository` und
`UserCredentialRepository` (mitgeliefert werden nur JDBC und Arbeitsspeicher).

10 Ersatzcodes je 128 Bit (Base32), als SHA-256 mit Zufallssalz gespeichert (ASVS 6.5.2
erlaubt das ab 112 Bit).

**Begriffe**: FIDO2 ist der Standard (WebAuthn im Browser, CTAP zum Sicherheitsschlüssel).
Ein Passkey ist ein FIDO2-Zugangsnachweis, gerätegebunden oder synchronisiert.

**Risiken**: Passkeys sind an den Hostnamen gebunden. Zusammenspiel mit der
Mehrfaktor-Unterstützung von Spring Security ist in einem ersten Integrationstest zu belegen:
kein Zugriff mit Passkey allein, kein fremder Passkey nach eigenem Passwort, Registrierung nur
in den erlaubten Schritten. Ausweichweg: eigene Endpunkte auf Basis der Bibliotheksoperationen.

**Verworfen**: TOTP (nicht phishing-resistent; vom Auftraggeber ersetzt); Passkey ohne
Passwort (Spec verlangt zwei Faktoren).

## R6 – Fehlversuche, Wartezeiten und bekannte Geräte

**Entscheidung** (FR-003, FR-062): Ab dem 3. Fehlversuch 30 s, dann Verdopplung (60, 120,
240, 480 s) bis höchstens 15 min ab dem 8. Fehlversuch. Zählweg ist entweder ein **bekanntes
Gerät** des Kontos oder der **gemeinsame Weg aller unbekannten Geräte** dieses Kontos.
Atomare Zähler in `login_throttles`; Abweisung ohne Warten im Server, gleiche neutrale
Antwort; unbekannte Kennungen verhalten sich gleich, einschließlich Vergleichs-Hash.

Bekanntes Gerät: Cookie `__Host-VERA_DEVICE` (`HttpOnly`, `Secure`, `SameSite=Strict`,
256 Bit Zufall), serverseitig nur als SHA-256 gespeichert, 180 Tage ab letzter erfolgreicher
Anmeldung, höchstens 10 je Konto. Beim Abmelden darf `Clear-Site-Data` deshalb **nicht**
`"cookies"` enthalten; das Sitzungs-Cookie wird gezielt gelöscht.

Ratenbegrenzung je Quelladresse zusätzlich durch die Plattform (FR-047).

**Begründung**: Verteiltes Raten teilt sich eine Wartezeit; Dritte können bekannte Geräte
nicht aussperren (ASVS 6.1.1).

**Restrisiko**: Von einem unbekannten Gerät, auch bei der Erstanmeldung, kann ein
anhaltender Angriff die Anmeldung verhindern, bei der Erstanmeldung bis über die Frist von
7 Tagen hinaus.

**Verworfen**: feste Kontosperre; Wartezeit nur je Quelladresse (verteiltes Raten kaum
gebremst); gemeinsame Wartezeit für alle (Aussperren möglich); Schlafen im Anfragethread.

## R7 – Verschlüsselung

**Entscheidung**: Anwendungsseitig mit Google Tink 1.24.0 (AES-256-GCM). Verschlüsselt werden
der gesamte fachliche Inhalt eines Mandats und die Werte im Änderungsprotokoll. Zusatzdaten (AAD) binden jeden Chiffretext an Datentyp und Dokument-ID.
Je Organisation (Instanz) gilt **ein** Schlüssel für die Daten aller Vertrauenspersonen; es gibt keine
Schlüssel je Vertrauensperson (FR-040). Die Trennung zwischen Vertrauenspersonen leistet allein die
Zugriffsprüfung (FR-010 bis FR-015). Je Mandat kommt ein Datenschlüssel hinzu, der mit dem
Schlüssel der Organisation verschlüsselt ist (R20); er dient dem Löschen, nicht der Trennung. Technisch liegt der Schlüssel in einem Tink-Schlüsselsatz,
der nach einem Wechsel zusätzlich die früheren Schlüssel zum Lesen enthält.
Der Schlüsselsatz kommt aus Umgebung bzw. Secret-Dienst; ohne ihn startet die Anwendung nicht.
Rotation über mehrere Schlüssel im Satz: neue Schreibvorgänge nutzen den neuen Schlüssel, alte
bleiben zum Lesen erhalten. Bei einem **kompromittierten** Schlüssel verschlüsselt ein
Wartungswerkzeug des Betreibers mit eigener, erhöhter Datenbankrolle alle betroffenen Daten
einschließlich Änderungsprotokoll neu, prüft die Inhalte auf Gleichheit und protokolliert die
Durchführung (FR-046).

Alles Übrige (z. B. Benutzerkennung, Sicherheitsereignisse) schützt die Verschlüsselung der
Datenhaltung (bei Atlas immer aktiv; bei Eigenbetrieb Pflicht).

**Begründung**: Bei jedem Hoster gleich, auch lokal mit MongoDB Community; Datenbankbetreiber
sehen keine Inhalte. Den ganzen Inhalt zu verschlüsseln ist einfacher und sicherer als eine
Auswahl einzelner Felder.

**Folge**: Datenbankseitiges Suchen oder Sortieren nach Inhalten ist nicht möglich. Die Liste
sortiert nach Mandatsnummer; Suche gehört nicht zum Feature.

**Verworfen**: Schlüssel je Vertrauensperson (nicht gewünscht); MongoDB Queryable Encryption/CSFLE (zusätzliche native Bibliothek, Funktionen
teils an Atlas/Enterprise gebunden); eigene JCA-Verschlüsselung (fehleranfällig bei
Rotation); nur Datenträgerverschlüsselung (schützt nicht gegen Datenbankzugriff).

## R8 – Konsistenz in MongoDB

**Entscheidung**:
- Mandatsänderung und Protokolleintrag in **einer Transaktion** (`MongoTransactionManager`,
  Write Concern `majority`).
- Optimistische Sperre über `version`; Aktualisierung filtert auf ID, Zuständigen, Status
  `ACTIVE` und Version.
- Mandatsnummer über Zählerdokument (`findOneAndUpdate`, Bereich 10000–99999) **außerhalb**
  der Transaktion; eindeutiger Index als zweite Sicherung. Lücken sind zulässig.
- Doppeltes Absenden: Client erzeugt je Formular eine `creationRequestId`; eindeutiger Index
  auf (`ownerId`, `creationRequestId`). Gleicher Inhalt liefert das vorhandene Mandat,
  abweichender Inhalt einen Konflikt.

**Begründung**: Ein Zähler innerhalb der Transaktion erzeugt bei gleichzeitigen Anlagen
Schreibkonflikte.

**Verworfen**: Asynchrone Protokollierung über Ereignisse (verletzt „ohne Protokoll keine
Änderung“); Zufallsnummern (Kollisionen im kleinen Nummernraum).

## R9 – Unveränderlichkeit und Löschverbot

**Entscheidung**: Der Datenbankbenutzer der Anwendung erhält eine eigene Rolle: kein `remove`
auf `mandates` und `accounts`; nur `find` und `insert` auf `change_log` und
`security_events`. Skript für lokal und Anleitung für Atlas; ein Test prüft die Rechte.

**Begründung**: Löschverbot und Unveränderlichkeit gelten dann auch bei Programmfehlern. Das
künftige Feature zur Aufbewahrung und Löschung braucht dafür eine eigene Regelung der Rechte.

**Restrisiko**: Ein Datenbankadministrator kann Einträge entfernen (nicht lesen). Kryptografische
Verkettung des Protokolls ist nicht verlangt.

## R10 – Eingabeprüfung

**Entscheidung**: Unveränderliche Request-Records mit Jakarta Bean Validation und eigenen
Prüfern (IBAN mit Format, Länge für DE und Prüfziffer mod 97). Jackson: unbekannte Felder,
Typumwandlungen und doppelte Schlüssel werden abgewiesen. Anfragen höchstens 64 KB. Beträge
als Zeichenkette (`"1234.50"`) und `BigDecimal`, nie als Gleitkommazahl. Fehlerantworten nach
RFC 9457 mit Feldname und Fehlercode, ohne Eingabewerte; deutsche Texte erzeugt das Frontend.
Leerzeichen im IBAN-Feld und deutsches Zahlenformat wandelt nur das Frontend um.

**Verworfen**: Aus OpenAPI generierter Servercode (mehr Werkzeug als Nutzen bei rund 20 Endpunkten).
Der Vertrag wird stattdessen durch Tests geprüft; Frontend-Typen werden daraus erzeugt.

## R11 – Keine sensiblen Daten in technischen Protokollen

**Entscheidung**: Strukturierte Logs ohne Anfrage- und Antwortinhalte. Sensible Typen
überschreiben `toString()` (Records geben sonst alle Felder aus). Die Fehlerbehandlung
protokolliert bei Eingabe- und Datenbankfehlern nur Ausnahmeklasse und Korrelations-ID, weil
deren Meldungen Werte enthalten. Log-Stufen für Web- und MongoDB-Pakete sind auf `WARN`
festgelegt. Ein Test mit Markerwerten durchsucht alle Ausgaben (SC-008).

## R12 – Modulgrenzen, Qualität und CI

**Entscheidung**: Spring Modulith `ApplicationModules.verify()`; Spotless; Error Prone mit
NullAway (JSpecify); `-Xlint:all -Werror`; Checkstyle für Javadoc-Pflicht; ESLint mit
`typescript-eslint` und `eslint-plugin-jsdoc`; Prettier; JaCoCo und Vitest-Coverage.
GitHub Actions (Repository liegt auf GitHub) mit Semgrep (SAST), OSV-Scanner (Abhängigkeiten
und Image) und gitleaks (Geheimnisse). Aktionen werden auf Commit-Hashes fixiert.

**Verworfen**: CodeQL (bei privaten Repositories kostenpflichtig).

## R13 – Teststrategie

**Entscheidung**: JUnit 6, AssertJ, Spring Security Test, Testcontainers 2.0.5 (MongoDB mit
Replica Set und Rollen), Modul- und Architekturtests; Vitest mit Testing Library; Playwright
für jedes Akzeptanzszenario (Passkeys mit dem virtuellen Authentifikator in Chromium; andere
Browser und echte Geräte werden manuell abgenommen). Zeit über injizierte `Clock`. Leistung (SC-004): automatischer
Test mit 1.000 Mandaten.

## R14 – Betrieb lokal und in der Cloud

**Entscheidung**: Ein mehrstufiges `Dockerfile` (Node baut Frontend, Gradle baut JAR, schlankes
Java-25-Laufzeitimage, Nicht-Root). `compose.yaml` mit MongoDB (Replica Set, Authentifizierung)
und optional der Anwendung. Online: beliebiger Containerdienst (z. B. AWS ECS/Fargate, Google
Cloud Run, Azure Container Apps), MongoDB Atlas, Secrets aus dem Secret-Dienst, TLS am Load
Balancer. Ohne Profil `local` gelten sichere Voreinstellungen; der Start scheitert ohne
TLS zur Datenbank, ohne Schlüsselsatz oder mit lokaler Passwortliste.

Je Organisation eine Instanz mit eigener Datenbank, eigenen Zugangsdaten und eigenem
Schlüsselsatz.

**Verworfen**: Anbieterspezifische Infrastrukturskripte jetzt (noch kein Zielanbieter gewählt);
DocumentDB und andere MongoDB-Nachbauten (nur teilweise kompatibel, nicht geprüft).

## R15 – Protokollierung von Lesezugriffen

**Entscheidung**: Je Listenabruf ein Ereignis mit den IDs der Seite, je geöffnetem Mandat ein
Ereignis; synchron vor der Antwort in `security_events` (FR-045).

**Begründung**: Vorgabe des Auftraggebers mit Blick auf den künftigen Lesezugriff der
Geschäftsstelle. Ohne Eintrag keine Daten („sicher scheitern“).

**Folge**: Eine Schreiboperation je Lesezugriff; im Leistungstest (SC-004) enthalten.

**Verworfen**: Ereignis je Listenzeile (bis zu 100 Schreiboperationen); asynchrones Schreiben
(Daten ohne Nachweis möglich).

## R16 – Datensicherung

**Entscheidung**: Online tägliche, verschlüsselte Sicherung durch MongoDB Atlas (oder
gleichwertig beim Eigenbetrieb); Schlüsselsatz getrennt gesichert; Wiederherstellung
einschließlich Schlüssel halbjährlich erprobt und dokumentiert (FR-041). Die Anwendung enthält keine eigene
Sicherungsfunktion.

## R17 – Weitere Maßnahmen aus ASVS Stufe 2

| Thema | Entscheidung |
|-------|--------------|
| Zufallswerte (11.5.1) | Mandats-ID und `sessionRef` 128 Bit; CSRF-Token über eigenes `CsrfTokenRepository` (Voreinstellung ist eine UUID); Cookie `__Host-XSRF-TOKEN`, `Secure`, `SameSite=Strict` |
| Datenbankanmeldung (13.2.1) | Produktion: X.509-Clientzertifikat (oder kurzlebige Cloud-Identität); Start ohne Profil `local` weist Passwortanmeldung ab. Lokal Passwort aus `.env` |
| Entwicklungsfunktionen (15.2.3) | Testkonten und lokale Sperrliste im Quellsatz `localDev`; nicht im Produktiv-JAR und -Image |
| Betreiberwartung (7.4.5, FR-046, FR-055) | eigener Programmstart ohne Web-Server für Sitzungsende und Schlüsselwartung |
| Mengenbegrenzung (2.4.1) | atomare Zähler in `usage_limits`, Antwort 429, Sicherheitsereignis (FR-056); Anlage und Änderung zählen in derselben Transaktion nur bei wirksamer Speicherung |
| Header (3.2.1, 3.4) | HSTS 1 Jahr mit Subdomains; CSP mit `object-src 'none'`, `base-uri 'none'`; API-Antworten `default-src 'none'; sandbox` |
| Fristen für Schwachstellen (15.1.1) | kritisch 7 Tage, hoch 30, mittel 90; kritisch und hoch blockieren das Release (Constitution I) |
| Nachweise (15.1.2) | Stückliste (CycloneDX) je Build |
| Protokolltransport (16.4.3) | Sicherheitsereignisse zusätzlich als strukturierte Logzeile; Weiterleitung durch die Plattform |

## R18 – Kündigung und automatische Archivierung

**Entscheidung** (FR-063 bis FR-065, FR-069): Der wirksame Status wird bei jedem Zugriff aus
Status, Jahr des Vertragsendes und heutigem Datum (Europe/Berlin) abgeleitet. Ein zeitgesteuerter Lauf (beim
Start und stündlich) speichert den Statuswechsel je Mandat in einer Transaktion mit dem
Protokolleintrag; er ändert nur Mandate mit passender Version und darf auf mehreren Instanzen
gleichzeitig laufen. Die Uhr ist injizierbar, damit Stichtage und Jahreswechsel testbar sind.
Das Vertragsende einer Kündigung berechnet nur der Server aus Eingangsdatum und Art; beim
Ausschluss wird der Tag aus dem Bescheid erfasst, auf seine Grenzen geprüft und das Mandat
in derselben Transaktion archiviert.

**Begründung**: Die Sperre gilt pünktlich, auch wenn der Lauf ausfällt oder verspätet ist.

**Verworfen**: Verlassen auf einen Lauf um Mitternacht (Ausfall ließe Änderungen zu);
Berechnung in der Oberfläche (zweite Quelle der Regel).

## R19 – Löschen bei Fehlanlage und Widerspruch

**Entscheidung** (FR-066 bis FR-068): Der Mandatseintrag erhält den Status `DELETED`, sein Inhalt
und sein Schlüssel (R20) werden in derselben Transaktion wie der Protokolleintrag entfernt. Nummer, Zuständiger und
`creationRequestId` bleiben. Die Datenbankrolle bleibt ohne `remove` (R9).

**Begründung**: Nummern werden nicht neu vergeben, wiederholtes Absenden bleibt wirkungslos,
und die Anwendung braucht keine zusätzlichen Rechte.

**Verworfen**: Entfernen des Eintrags (zusätzliches Recht und eigener Merker nötig).

**Folge**: Die Werte im Änderungsprotokoll werden mit dem Schlüssel unlesbar (R20); erhalten
bleiben Vorgang, Benutzer, Zeitpunkt, Feldnamen und beim Widerspruch die beiden Daten.

## R20 – Schlüssel je Mandat zum Löschen von Protokollwerten

**Entscheidung** (FR-035, FR-067): Jedes Mandat erhält bei der Anlage einen zufälligen
Datenschlüssel (Tink, AES-256-GCM), der mit dem Schlüssel der Organisation verschlüsselt im
Mandat liegt (`dataKey`). Mandatsinhalt und Werte seiner Protokolleinträge werden damit
verschlüsselt. Beim Löschen werden Inhalt und `dataKey` in derselben Transaktion wie der
Protokolleintrag entfernt; `change_log` bleibt für die Anwendung „nur Einfügen und Lesen“ (R9).

**Begründung**: Werte werden unlesbar, ohne Protokolleinträge zu ändern. Das künftige Feature
zur Aufbewahrung und Löschung kann denselben Weg nutzen. Ein Wechsel des
Organisationsschlüssels muss nur die Datenschlüssel neu verschlüsseln.

**Verworfen**: Ändern der Protokolleinträge (Schreibrecht auf `change_log`, widerspricht R9);
Werte behalten (widerspricht der Entscheidung vom 2026-11-28).

**Grenzen**: Es ist kein Schlüssel je Vertrauensperson (FR-040 bleibt erfüllt). Sicherungen
enthalten Inhalt und Schlüssel, bis sie selbst ablaufen; die Aufbewahrungsdauer der
Sicherungen legt das Feature zur Aufbewahrung und Löschung fest.
