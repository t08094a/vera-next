# Research: Kontofreigabe durch Administrator

Grundlage sind Spec 002, die Constitution 1.1.0 und der umgesetzte Stand von
`001-mandatsverwaltung` (Modul `identity`, ADR 0003, ADR 0004, ADR 0006). Technik, Werkzeuge
und Versionen übernimmt 002 unverändert aus 001; es kommen keine neuen Abhängigkeiten hinzu.

## R1 Modulzuschnitt

**Decision**: Einladungscodes, Kontoanlage und Freigabe liegen im Modul `identity`, als eigene
interne Pakete `identity.internal.invitation` (Codes, Wartezeiten, Obergrenze) und
`identity.internal.registration` (Kontoanlage, Freigabe, Ablaufjob). Neue Sammlungen
`invitations` und `invitation_attempts` gehören `identity`.

**Rationale**: Kontoanlage und Freigabe verändern Kontostatus, Anmeldeschritte, Sitzungen,
Passkeys und Ersatzcodes, also genau die Daten und Regeln von `identity`. Ein eigenes Modul
müsste diese Interna veröffentlichen oder doppelt führen (Prinzip III, VIII).

**Alternatives considered**: eigenes Modul `enrollment` mit veröffentlichter
Kontoanlage-Schnittstelle in `identity` – mehr öffentliche API, die nur ein Aufrufer nutzt;
Zuschnitt bleibt möglich, falls Konto-Administration (Sperren, Zurücksetzen) später wächst.

## R2 Rolle Administrator

**Decision**: `accounts.role` wird zu `accounts.roles` (Menge aus `TRUSTED_PERSON`,
`ADMINISTRATOR`, mindestens eine; Spec-FR-023). Anmeldung, Wartezeiten, Sitzungen und
Zugangsverwaltung gelten für alle Konten unverändert. Neue Endpunkte unter `/api/admin/**`
verlangen Anmeldeschritt `AUTHENTICATED` und Rolle `ADMINISTRATOR`; alle übrigen fachlichen
`/api/**`-Endpunkte verlangen weiterhin `TRUSTED_PERSON` und filtern nach Zuständigkeit
(001-FR-010). Die Rollen werden bei jeder Anfrage aus `accounts` gelesen, nicht aus der
Sitzung. Ein Konto mit beiden Rollen sieht als Vertrauensperson nur die eigenen Mandate; die
Rolle `ADMINISTRATOR` erweitert keine Mandatsabfrage (Spec-FR-020, FR-023, 001-FR-015).

**Rationale**: Ein einziger Kontobestand und ein einziger Anmeldeweg halten die
Angriffsfläche klein; da die Rollen je Funktion geprüft werden und Mandatszugriffe
ausschließlich über die Zuständigkeit laufen, verschafft die Kombination keinen Zugriff auf
fremde Mandate.

**Alternatives considered**: eigene Admin-Anmeldung oder getrennte Konten je Rolle (Klärung
lässt die Kombination ausdrücklich zu; zwei Konten je Person wären umständlich und würden
Passkeys doppeln).

## R3 Erstes Administratorkonto (Ersteinrichtung)

**Decision**: Klärung: Der Erste, der sich anmeldet, wird Administrator, geschützt durch einen
Einrichtungscode (Spec-FR-026, FR-027).

- Wartungswerkzeug `setup-code`: nur wenn kein Konto mit Rolle `ADMINISTRATOR` existiert
  (sonst Abbruch); erzeugt einen Code im Format der Einladungscodes, speichert ihn als
  `invitations`-Eintrag mit `kind = SETUP`, `expiresAt` = jetzt + 24 Stunden, setzt alle
  offenen `SETUP`-Einträge auf `REVOKED` und gibt den Wert einmal auf **stdout des
  Wartungswerkzeugs** aus, nicht über das Logging der Anwendung (Prinzip I). Ereignis
  `SETUP_CODE_CREATED`.
- Einlösen über denselben Endpunkt und dieselbe Drosselung wie Einladungscodes (R4–R6). Beim
  Abschluss prüft die Transaktion zusätzlich, dass noch kein Administrator existiert (Zähler
  `invitation_counter._id = "admins"` wird in derselben Transaktion geändert, damit zwei
  gleichzeitige Ersteinrichtungen in einen Schreibkonflikt laufen); das Konto wird direkt
  `ACTIVE` mit `roles = [ADMINISTRATOR]`, alle `SETUP`-Einträge werden ungültig. Ereignis
  `ACCOUNT_REGISTERED` plus `ROLE_GRANTED` mit Akteur `SYSTEM`.
- Notweg `admin grant|revoke --user` im Wartungswerkzeug bleibt (R17). Die Anlage eines
  Administratorkontos mit Startpasswort entfällt; `AccountProvisioning.provision` bleibt für
  Tests, Testdaten und das künftige Zurücksetzen.

**Rationale**: Erfüllt „der Erste wird Administrator“, ohne dass ein Fremder eine frisch
bereitgestellte, öffentlich erreichbare Instanz übernehmen kann (T-A12). Kein Geheimnis im
Anwendungslog; der Code hat die Stärke und Drosselung der Einladungscodes.

**Alternatives considered**: Kontoanlage ohne Code, solange es keinen Administrator gibt
(Übernahme durch Bots); Zeitfenster nach dem ersten Start (verkleinert, schließt nicht aus);
Ausgabe im Anwendungslog (Geheimnis in Logs, verstößt gegen Prinzip I); Startpasswort durch
den Betreiber (ersetzt durch Klärung).

## R4 Ablauf der Kontoanlage und vorläufiger Datensatz

**Decision**: Die Kontoanlage ist ein eigener Anmeldeweg ohne vorherige Anmeldung:

1. `POST /api/registration/invitation` prüft den Code (R6). Bei Erfolg erhält die Sitzung
   eine neue ID und den Zustand `registration` (Code-ID, vom System vergebene
   Benutzerkennung, Frist = jetzt + 60 Minuten). Der Code bleibt `OPEN`.
2. `POST /api/registration/password` prüft das Passwort nach 001-FR-006/-054 und legt einen
   **vorläufigen Datensatz** in `accounts` an: Status `REGISTERING`, Rolle `TRUSTED_PERSON`,
   `registrationExpiresAt` = früherer Zeitpunkt von Frist und letzter Anfrage + 15 Minuten
   (Inaktivitätsgrenze aus 001-FR-004); jede weitere Anfrage der Kontoanlage setzt ihn neu.
   Die Sitzung erhält den Passwortfaktor.
3. Passkey über die vorhandenen Endpunkte `/webauthn/register/options` und
   `/webauthn/register`; der Passkey-Eintrag erhält `pendingUntil` = `registrationExpiresAt`
   und wird mit ihm fortgeschrieben.
4. Ersatzcodes über die vorhandenen Endpunkte `POST /api/auth/recovery-codes` und
   `POST /api/auth/recovery-codes/acknowledge` (auch im Schritt `REGISTRATION_PASSKEY`
   erlaubt). Die Quittierung schließt die Kontoanlage ab: In **einer Transaktion**
   wird der Code bedingt von `OPEN` (nicht abgelaufen, nicht widerrufen) auf `USED` gesetzt
   und das Konto von `REGISTERING` auf `PENDING_APPROVAL`; `registrationExpiresAt` und
   `pendingUntil` werden entfernt. Danach ist die Person mit beiden Faktoren angemeldet
   (Schritt `AWAITING_APPROVAL`).

Vorläufige Datensätze entfernt MongoDB per TTL-Index auf `registrationExpiresAt` bzw.
`pendingUntil` (spätestens rund eine Minute nach Frist- oder Sitzungsende, also innerhalb der
5 Minuten aus Spec-FR-012); `DELETE /api/registration`
entfernt sie sofort. Ein vorläufiger Datensatz kann sich nicht anmelden, erscheint in keiner
Liste und zählt nicht als Konto im Sinne der Spec.

**Rationale**: Spring Security legt Passkeys über `PublicKeyCredentialUserEntityRepository`
und `UserCredentialRepository` an, die in 001 auf `accounts` und `passkeys` arbeiten
(`AccountUserEntities`, `PasskeyStore`). Ein vorläufiger Datensatz mit Ablauf nutzt diese
Wege unverändert; die bedingte Transaktion am Ende erfüllt FR-012 (höchstens ein Konto je
Code, Code erst mit Abschluss verbraucht) und Story 2 Szenario 5 (Abbruch: nichts bleibt, Code
weiter verwendbar).

**Nachweis des Risikos (T005, 2026-12-01)**: `AccountUserEntities` liefert die
WebAuthn-Entität zu jedem vorhandenen Kontodatensatz unabhängig vom Status, und `PasskeyStore`
verlangt beim Speichern nur ein Konto zum Handle und eine laufende Anfrage. Beides gilt für
`REGISTERING` wie für `PENDING_MFA` in 001; ein Ausweichweg ist nicht nötig. Der ausführbare
Nachweis steht als erster Test in `RegistrationIT` (T029), weil er die Schritte aus T013/T015
braucht. TTL-Löschungen werden wie in 001 über die Existenz der Indizes geprüft; der
TTL-Dienst der Datenbank arbeitet mit Echtzeit, Tests mit Ablaufzeitpunkten nutzen daher eine
Uhr in der Zukunft (wie `ThrottleClaimIT`).

**Alternatives considered**: alle Angaben bis zum Abschluss nur in der Sitzung halten – braucht
eigene Repository-Implementierungen für Passkeys und eine zweite Speicherlogik; Reservieren
des Codes beim ersten Schritt – ein abgebrochener Versuch würde den Code verbrauchen
(widerspricht Klärung zu Szenario 5).

## R5 Einladungscode: Erzeugung und Speicherung

**Decision**: 12 Zeichen aus dem Alphabet `ABCDEFGHJKMNPQRSTUVWXYZ23456789` (31 Zeichen, ohne
0/O, 1/I/L), erzeugt mit `SecureRandom`, angezeigt als drei Viererblöcke. Vor Prüfung und
Speicherung wird normalisiert (Großschreibung, Bindestriche und Leerraum entfernt, genau 12
Zeichen aus dem Alphabet, sonst Fehlversuch). Gespeichert wird nur
`HMAC-SHA-256(Schlüssel, normalisierter Code)` mit eindeutigem Index; der Schlüssel kommt aus
der Umgebung (`VERA_INVITATION_KEY`, mindestens 256 Bit), fehlt er außerhalb des Profils
`local`, bricht der Start ab (001-T16).

**Rationale**: 31¹² ≈ 2⁵⁹ ist online durch Wartezeiten und Obergrenze nicht erratbar
(SC-001). Ein einfacher Hash wäre bei abgeflossener Datenbank offline erratbar; HMAC mit
getrenntem Schlüssel verhindert das, ohne die Suche zu verlangsamen.

**Alternatives considered**: SHA-256 mit Salz wie bei Ersatzcodes (Ersatzcodes haben 128 Bit,
Codes nur 59); Argon2id (Suche per Index unmöglich, Rechenlast als Angriffsfläche);
Verschlüsselung über `protection` (neue Modulabhängigkeit, Wert wäre wiederherstellbar).

## R6 Wartezeiten und Obergrenze bei der Code-Eingabe

**Decision**:

- **Je Browser**: Beim ersten Aufruf der Kontoanlage setzt der Server ein zufälliges Cookie
  `vera_reg` (128 Bit, `HttpOnly`, `Secure`, `SameSite=Strict`, 24 Stunden). Sein Hash ist der
  Zählweg in `login_throttles` mit dem festen Konto-Schlüssel `invitation`. Es gelten
  `LoginThrottle.tryStart/finish` und `waitAfter` aus 001 (ab dem 3. Fehlversuch 30 s,
  verdoppelnd, höchstens 15 min, keine Verlängerung). Ohne Cookie zählt ein gemeinsamer
  Zählweg `NO_COOKIE`.
- **Instanz**: Sammlung `invitation_attempts` mit einem Dokument je Stundenfenster
  (UTC, damit die doppelte Stunde der Zeitumstellung ein eigenes Fenster ist), atomar per `$inc` gezählt. Gezählt werden nur geprüfte falsche Codes,
  nicht Abweisungen wegen Wartezeit oder Bremse (Spec-FR-022). Ab dem 101. Fehlversuch im
  Fenster wird jede Code-Eingabe bis zum Fensterende abgewiesen, ohne den Code zu prüfen; das
  erste Überschreiten erzeugt `INVITATION_INSTANCE_LIMIT_REACHED`. Weitere Abweisungen im
  Fenster werden nur in `rejectedDuringLimit` gezählt; der `RegistrationExpiryJob` schreibt
  nach Fensterende einmal `INVITATION_INSTANCE_LIMIT_ENDED` mit der Anzahl (Klärung CHK028).
  Das Dokument läuft 24 Stunden nach dem letzten Versuch ab (Spec-FR-024).
  `rejectedTotal` zählt jede abgewiesene Code-Eingabe des Fensters (falsch, Wartezeit, Bremse);
  beim Erreichen von 10.000 entsteht einmal `INVITATION_ATTACK_REPORTABLE`, das einzige
  meldepflichtige Ereignis der Kontoanlage (Klärung: Meldung ab 10.000).
- Abweisung wegen Wartezeit oder Obergrenze: `429 TOO_MANY_ATTEMPTS` mit `Retry-After`;
  falscher Code: `400 INVITATION_REJECTED` – beides ohne Hinweis auf den Grund (FR-009).
- Außerhalb der Bremse erzeugt jeder abgewiesene Versuch `INVITATION_CODE_REJECTED` bzw.
  `INVITATION_THROTTLED` (FR-021); deren Menge begrenzt die verbindliche Ratenbegrenzung der
  Plattform je Quelladresse (001-FR-047). Während der Bremse entsteht kein Einzelereignis, so
  dass ein verteilter Angriff das Protokoll nicht fluten kann.
- Browser ohne Cookie teilen sich den Zählweg `NO_COOKIE` (Spec-FR-010).

**Rationale**: Klärung F1 (Option B). Wiederverwendung des erprobten Drosselbausteins; die
Obergrenze für die Instanz begrenzt verteiltes Raten auf ≤ 100 Versuche je Stunde. Bei 20
offenen Codes trifft ein Versuch mit Wahrscheinlichkeit 20 / 31¹² ≈ 2,6 · 10⁻¹⁷; für eine
Trefferwahrscheinlichkeit von 50 % bräuchte es rund 3 · 10¹⁰ Jahre.

**Alternatives considered**: Sitzungs-ID als Zählweg (wechselt bei jeder neuen Sitzung);
`UsageLimiter` aus `shared` (ist je Benutzer gedacht, Anlage ist anonym).

## R7 Anmeldeschritt „Freigabe ausstehend“ und Zugriffsregeln

**Decision**: Neue Kontostatus `REGISTERING`, `PENDING_APPROVAL`, `REJECTED`; neue
Anmeldeschritte `REGISTRATION_PASSWORD`, `REGISTRATION_PASSKEY` und `AWAITING_APPROVAL`.
`LoginSteps` liest wie bisher den Status bei jeder Anfrage aus der Datenbank; daher wirken
Freigabe und Ablehnung mit der nächsten Anfrage (FR-016, SC-004). Zugriffsregeln:

| Anfrage | erlaubt in Schritt | Rolle |
|---------|--------------------|-------|
| `/api/registration/invitation` | `ANONYMOUS` | – |
| `/api/registration/password` | `REGISTRATION_PASSWORD` | – |
| `/webauthn/register/options`, `/webauthn/register`, `/api/auth/recovery-codes`, `/api/auth/recovery-codes/acknowledge` | `REGISTRATION_PASSKEY` zusätzlich zu den Schritten aus 001 | – |
| `DELETE /api/registration` | `REGISTRATION_*` | – |
| `/api/account/**` | `AUTHENTICATED`, `AWAITING_APPROVAL` | jede |
| `/api/admin/**` | `AUTHENTICATED` | `ADMINISTRATOR` |
| übrige `/api/**` | `AUTHENTICATED` | `TRUSTED_PERSON` |

Verweigerte Zugriffe nicht freigeschalteter Konten auf fachliche Endpunkte erzeugen
`ACCESS_DENIED` (FR-014, SC-003). Die erneute Anmeldung (001-FR-051) gilt auch in
`AWAITING_APPROVAL`.

Erneute Anmeldung (beide Faktoren, 5 Minuten, `Reauthentication.valid`) verlangen zusätzlich
`POST /api/admin/invitations`, `POST /api/admin/pending-accounts/{id}/approval` und
`PUT /api/admin/accounts/{id}/roles` – alles, was Zugang schafft (Spec-FR-001, FR-016,
FR-023). Ablehnen und Widerrufen entziehen nur Zugang und verlangen sie nicht. Ohne gültige
erneute Anmeldung: `403 REAUTHENTICATION_REQUIRED`, nichts geändert.

**Rationale**: Gleiches Muster wie Erstanmeldung in 001 (Schritte statt verstreuter Prüfungen);
die Matrix lässt sich je Schritt × Endpunkt testen (001-T5).

## R8 Freigabe, Ablehnung und automatischer Ablauf

**Decision**:

- Freigabe: bedingte Aktualisierung `PENDING_APPROVAL → ACTIVE` mit `approvedAt`,
  `approvedBy`; Ereignis `ACCOUNT_APPROVED` vorher (`events.require`, Vorgang unterbleibt,
  wenn es nicht gespeichert werden kann).
- Gleichzeitige Freigabe und automatische Ablehnung: beide sind bedingte Übergänge aus
  `PENDING_APPROVAL`; der zuerst wirksame gilt, der andere endet mit `409 NOT_PENDING` bzw.
  wird vom Job übergangen (Spec Edge Cases).
- Ablehnung: `PENDING_APPROVAL → REJECTED` mit `rejectedAt`, `rejectedBy` (bzw. `SYSTEM`) und
  `purgeAt` = `rejectedAt` + 1 Monat; in derselben Transaktion werden `passwordHash`,
  Ersatzcodes und Passkeys entfernt; danach beendet `SessionTermination` alle Sitzungen und
  vergisst bekannte Geräte. Ab `purgeAt` entfernt der Job alle Felder außer `_id`,
  `username` und `status` (Spec-FR-017); die Kennung bleibt gesperrt.
- Job `RegistrationExpiryJob` (stündlich und beim Start, wie `ArchivingJob`; idempotent durch
  bedingte Aktualisierungen, daher mehrere Instanzen unkritisch): lehnt Konten 30 Tage nach
  Anlage ab (`ACCOUNT_REJECTED` mit Akteur `SYSTEM`, FR-018), setzt abgelaufene Codes auf
  `EXPIRED` (`INVITATION_EXPIRED`, FR-021) und bereinigt abgelehnte Konten nach `purgeAt`
  (FR-017). Die Prüfung beim Einlösen hängt nicht vom Job ab.
- Eigenes Konto: Freigabe und Ablehnung verlangen, dass das Zielkonto die Rolle
  `TRUSTED_PERSON` hat; damit ist die Freigabe eines Administratorkontos ausgeschlossen
  (FR-019).

**Rationale**: Bedingte Zustandsübergänge verhindern doppelte Entscheidungen (Story 3
Szenario 4) ohne Sperren.

## R9 Vermerk zur vorgesehenen Person

**Decision**: Freitext, 1–60 Zeichen, Allowlist (Buchstaben inkl. Umlaute, Ziffern, Leerzeichen,
`.,-/()`). Nur für Administratoren sichtbar, nie in Ereignissen oder Logs. Nach Freigabe,
Ablehnung, Widerruf oder Ablauf wird er entfernt (Datenminimierung); erhalten bleiben Code-ID,
Zeitpunkte, Status und Administrator.

**Rationale**: Der Vermerk enthält typischerweise einen Namen; er wird nur bis zur Entscheidung
gebraucht (Klärung F1: nur Gedächtnisstütze). Kurze Lebensdauer macht eine eigene
Verschlüsselung entbehrlich.

## R10 Mengen- und Bestandsgrenzen für Codes

**Decision**: `UsageKind.INVITATION_CREATE` mit 10 je Kalendertag (Europe/Berlin) über den
vorhandenen `UsageLimiter` je Administrator. Höchstens 20 offene Codes: Zählung und Einfügen in
einer Transaktion, die zusätzlich ein Zählerdokument `invitation_counter` ändert, damit
gleichzeitige Erzeugungen in einen Schreibkonflikt laufen statt die Grenze zu überschreiten.

## R11 Benutzerkennung

**Decision**: Das System vergibt `vp-` + 8 Zeichen aus `a–z` und `2–9` ohne `l`, `o`
(≈ 40 Bit), eindeutig per Index, bei Kollision neu ziehen. Sie wird beim ersten Schritt
angezeigt und auf der Passwortseite im versteckten Feld `username` an Passwortmanager gegeben
(001 ui.md).

**Rationale**: Nicht aus dem Namen abgeleitet (001-Annahme), nicht aufzählbar, gut abzutippen.

## R12 Oberfläche

**Decision**: Neue Routen für Kontoanlage, Wartehinweis und Verwaltung (contracts/ui.md).
Die Passkey-Seite und die Ersatzcode-Anzeige der Erstanmeldung werden wiederverwendet. Kein
neues UI-Framework.

## R13 Test- und Entwicklungsdaten

**Decision**: `LocalAccountSeeder` (`localDev`) legt zusätzlich ein Administratorkonto und für
E2E-Tests feste Codes aus `VERA_SEED_INVITATION_CODES` an; der Code dafür steht nur im
Quellsatz `localDev` (001-FR-059). Der HMAC-Schlüssel steht auch lokal nicht im Quellcode,
sondern wird wie die übrigen lokalen Geheimnisse von `generateLocalSecrets` in `.env` erzeugt
(T001; Constitution I: keine Geheimnisse im Repository). E2E-Tests decken jede Akzeptanz-Story ab (Prinzip VII).

## R15 Aufbewahrung nicht zugeordneter Ereignisse

**Decision**: `SecurityEvent` erhält das optionale Feld `expiresAt`; `security_events` bekommt
einen TTL-Index darauf. `identity` setzt es für `INVITATION_CODE_REJECTED` und
`INVITATION_THROTTLED` auf Entstehung + 1 Monat (Spec-FR-024). Alle anderen Ereignisse
bleiben ohne `expiresAt` bei der Regel aus 001 (2 Jahre). Die Datenbankrolle der Anwendung
behält ihr Verbot von `remove`/`update` (ADR 0006); gelöscht wird nur durch den TTL-Dienst
der Datenbank. `INVITATION_INSTANCE_LIMIT_REACHED` ist der Instanz zugeordnet und bleibt
2 Jahre.

**Rationale**: Quelladressen von Personen ohne Konto sind personenbezogen und werden nach
einem Monat nicht mehr für die Auswertung gebraucht (Klärung).

**Alternatives considered**: eigene Sammlung für anonyme Ereignisse (zweiter Auswertungsweg);
Quelladresse kürzen statt löschen (Ereignisse ohne Bezug haben nach einem Monat keinen Zweck).

## R16 Datenschutzhinweise bei der Kontoanlage

**Decision**: Die Seite `/konto-anlegen` zeigt vor dem Codefeld die Hinweise nach Art. 13
DSGVO (Spec-FR-025). Der Text liegt als versionierte Datei
`frontend/src/features/registration/privacyNotice.md` vor, die der Verantwortliche
(Geschäftsführer) freigibt; der Build bricht ab, solange sie den Platzhalter `TODO-VERANTWORTLICHER`
enthält und das Ziel nicht `local` ist.

**Rationale**: Statischer Text ohne Laufzeitkonfiguration (Prinzip VIII); die Freigabe durch
den Verantwortlichen wird als Voraussetzung für den Produktivbetrieb sichtbar.

## R17 Rollenverwaltung durch Administratoren

**Decision**: Neue Endpunkte `GET /api/admin/accounts` (freigeschaltete Konten mit
Benutzerkennung und Rollen, ohne Zugangsdaten) und `PUT /api/admin/accounts/{id}/roles`
(vollständige neue Rollenmenge). Regeln (Spec-FR-023): Rolle `ADMINISTRATOR`, erneute
Anmeldung mit beiden Faktoren innerhalb von 5 Minuten (`Reauthentication.valid`, wie
001-FR-051), Zielkonto `ACTIVE` und nicht das eigene, Rollenmenge nicht leer. Die Prüfung
„mindestens ein Administrator bleibt“ läuft in einer Transaktion mit dem Zähler
`invitation_counter._id = "admins"`, damit zwei gleichzeitige Entzüge nicht beide gelingen.
Ereignisse `ROLE_GRANTED` / `ROLE_REVOKED` je Rolle mit Akteur und Zielkonto. Da `LoginSteps`
die Rollen je Anfrage liest, wirken Änderungen mit der nächsten Anfrage.

Wartungswerkzeug als Notweg: `admin grant --user X` und `admin revoke --user X` mit denselben
Regeln (außer erneuter Anmeldung), Akteur `OPERATOR`.

**Rationale**: Klärung (Administratoren vergeben die Rolle; Wartungswerkzeug bleibt Notweg).
Erneute Anmeldung begrenzt den Schaden einer offenen Sitzung (T-A15); der Schutz des letzten
Administrators verhindert eine Instanz ohne Verwaltung, für die es dann nur den Notweg gäbe.

**Alternatives considered**: einzelne Endpunkte je Rolle (mehr Fläche ohne Nutzen);
Selbständerung erlauben (ein Administrator könnte sich versehentlich aussperren).

## R14 Auswirkungen auf 001

- 001-T14 („keine Admin-Rolle, keine Admin-Endpunkte“) wird ersetzt durch T-A1/T-A2 dieses
  Plans; 001-FR-015 bleibt erfüllt (kein Admin-Endpunkt liefert Mandatsinhalte).
- `identity/README.md`, `contracts/modules.md` (001) und ADR 0003 werden im Zuge der Umsetzung
  ergänzt; neue ADR 0008 „Kontoanlage mit Einladungscode und Freigabe“.
