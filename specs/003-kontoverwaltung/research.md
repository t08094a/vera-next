# Research: Kontoverwaltung durch Administrator

Grundlage sind Spec 003, die Constitution 1.1.0 und der umgesetzte Stand von
`001-mandatsverwaltung` und `002-kontofreigabe` (Modul `identity`, Pakete
`identity.internal.invitation` und `identity.internal.registration`, ADR 0003, 0005, 0008).
Technik, Werkzeuge und Versionen bleiben unverändert; es kommt keine neue Abhängigkeit hinzu.

## R1 Modulzuschnitt

**Decision**: Sperren, Entsperren und Zurücksetzen liegen im Modul `identity`, als neues
internes Paket `identity.internal.administration` (Sperre, Rücksetzcode, Kontenübersicht für
Administratoren) und `identity.internal.reset` (Einlösen und Neueinrichtung ohne Anmeldung).
Codes, Wartezeiten und Obergrenze kommen aus `identity.internal.invitation`, die Neueinrichtung
nutzt die Bausteine der Kontoanlage aus `identity.internal.registration`.

**Rationale**: Alle Vorgänge ändern Kontostatus, Faktoren, Sitzungen und bekannte Geräte, also
Daten und Regeln von `identity` (Prinzip III). Ein eigenes Modul müsste diese Interna
veröffentlichen. Die in 002 R1 genannte Option, die Konto-Administration auszugliedern, lohnt
sich erst, wenn sie weitere Aufrufer bekommt (Prinzip VIII).

**Alternatives considered**: eigenes Modul `accountadmin` – mehr öffentliche API ohne zweiten
Aufrufer; Erweiterung von `registration` – vermischt Kontoanlage und Verwaltung bestehender
Konten.

## R2 Sperre als eigenes Merkmal statt Kontostatus

**Decision**: Die Sperre ist ein eigenes Unterdokument `accounts.lock` (`lockedAt`, `lockedBy`,
`note`) und kein Wert von `status`. Ein Konto ist gesperrt, solange `lock` existiert; sein
Status (`ACTIVE` oder `RESET_PENDING`) bleibt dabei erhalten. Entsperren entfernt `lock`.
`Account.canLogIn` und `Account.sessionValid` liefern für gesperrte Konten `false`. Der bisher
ungenutzte Status `DISABLED` entfällt; eine idempotente Migration beim Start setzt vorhandene
`DISABLED`-Konten auf `ACTIVE` mit `lock` (Vermerk „aus früherem Stand übernommen“, Akteur
`SYSTEM`), damit keine gesperrte Altlast entsperrt wird.

**Rationale**: Die Spec verlangt, dass ein gesperrtes Konto beim Entsperren in seinen Zustand
vor der Sperre zurückkehrt, auch „Zurücksetzen ausstehend“ (FR-009, US3-3). Ein orthogonales
Merkmal bildet das ohne gespeicherten Vorzustand ab; Sperren und Zurücksetzen lassen sich
unabhängig kombinieren (Edge Case „Verdacht betrifft die Faktoren“).

**Alternatives considered**: Status `LOCKED` mit Feld `statusBeforeLock` – zwei Felder müssen
zueinander passen, jede Prüfung auf `ACTIVE` muss beide kennen; `DISABLED` weiterverwenden –
derselbe Nachteil und der Name passt nicht zur Oberfläche.

## R3 Status „Zurücksetzen ausstehend“ und Behandlung der alten Faktoren

**Decision**: Neuer Status `AccountStatus.RESET_PENDING`. Beim Erzeugen eines Rücksetzcodes
wechselt das Konto in einer Transaktion nach `RESET_PENDING`; danach beendet
`SessionTermination` alle Sitzungen, und `KnownDevices` vergisst die Geräte. Passwort-Hash,
Passkeys und Ersatzcodes bleiben unverändert gespeichert (Klärung 1), aber `canLogIn` liefert
`false`, sodass keiner der alten Faktoren zu einer Sitzung führt. Erst der Abschluss ersetzt
sie in einer Transaktion: `passwordHash` ← `reset.pendingPasswordHash`, alte Passkeys gelöscht,
neue Passkeys ohne `pendingUntil`, neue Ersatzcodes. Der Widerruf entfernt `reset` und die
vorläufigen Passkeys und setzt `ACTIVE`.

**Rationale**: Klärung 1 (Option C): Faktoren bleiben bis zum Abschluss erhalten, damit ein
versehentliches Zurücksetzen per Widerruf ohne Verlust rückgängig gemacht werden kann; die
Anmeldung ist trotzdem sofort gesperrt. Status je Anfrage aus der Datenbank (wie 002 R7) lässt
laufende Sitzungen spätestens mit der nächsten Anfrage enden, die aktive Beendigung räumt die
Sitzungsdaten auf.

**Alternatives considered**: Faktoren beim Erzeugen löschen (Option A) – vom Nutzer verworfen;
Faktoren gültig lassen (Option B) – ein Angreifer mit gestohlenen Faktoren könnte bis zum
Abschluss weiterarbeiten.

## R4 Rücksetzcode: Erzeugung, Speicherung, Gültigkeit

**Decision**: Rücksetzcodes liegen in der Sammlung `invitations` mit `kind = RESET` und
gebundenem `accountId`. Format, Alphabet, Normalisierung und HMAC-Speicherung übernimmt
`InvitationCodes` unverändert (002 R5, Schlüssel `VERA_INVITATION_KEY`). Gültigkeit 24 Stunden
(Klärung 2). Je Konto höchstens ein offener Rücksetzcode: das Erzeugen setzt einen vorhandenen
offenen Code in derselben Transaktion auf den neuen Status `REPLACED`. Rücksetzcodes zählen
nicht zur Grenze von 20 offenen Einladungscodes, haben aber eine eigene Grenze von 20 offenen
Rücksetzcodes je Instanz (FR-010; Zähler `invitation_counter/open_resets` wie 002 R10; ein
ersetzter Code gibt seinen Platz in derselben Transaktion frei). Tagesgrenzen über
`UsageKind.RESET_CODE_CREATE` und `UsageKind.ACCOUNT_LOCK` (je 10 je Administrator und
Kalendertag, FR-015; Überschreitung wie in 001 als `USAGE_LIMIT_EXCEEDED`); für den Betreiber
gelten sie nicht. Der Ablaufjob aus 002 setzt abgelaufene
Rücksetzcodes wie Einladungscodes auf `EXPIRED` und protokolliert `RESET_CODE_EXPIRED`; das
Konto bleibt `RESET_PENDING`.

**Rationale**: Ein eindeutiger HMAC-Index über alle Codearten schließt Verwechslungen aus;
Erzeugung, Prüfung, Ablauf und Aufbewahrung (2 Jahre, `retainUntil`) sind schon gebaut und
getestet (Prinzip VIII). 24 Stunden halten das Fenster für einen abgefangenen Code klein.

**Alternatives considered**: eigene Sammlung `reset_codes` – doppelte Logik für Hash, Index,
Ablauf und Aufbewahrung; Startpasswort wie in 001 – der Administrator kennte ein Passwort
(von der Spec ausgeschlossen).

## R5 Einlösen ohne Anmeldung, Wartezeiten und Obergrenze

**Decision**: `POST /api/reset/code` mit `username` und `code` (Klärung 4). Ablauf wie
`RegistrationService.redeem`: zuerst Bremse der Instanz, dann Wartezeit je Browser
(`InvitationThrottle`, Zählweg über das Cookie der Kontoanlage), dann Prüfung. Gültig ist die
Eingabe nur, wenn der HMAC zu einem offenen Code `kind = RESET` passt, dessen Konto die
Benutzerkennung trägt, im Status `RESET_PENDING` und nicht gesperrt ist. Alle anderen Fälle
ergeben dieselbe Antwort `400 RESET_REJECTED`, zählen als Fehlversuch für die Wartezeit je
Browser (derselbe Zählweg wie die Kontoanlage) und die Obergrenze (`InvitationAttemptLimit`,
gemeinsam mit Einladungs- und Einrichtungscodes, FR-012)
und erzeugen `RESET_CODE_REJECTED` ohne Konto mit Ablauf nach 1 Monat (FR-017). Die Prüfung
berechnet immer den HMAC und sucht das Konto immer, damit die Antwortzeit nicht verrät, ob die
Benutzerkennung existiert.

**Rationale**: Eine gemeinsame Obergrenze verhindert, dass ein Angreifer zwei Budgets zum Raten
hat; die Rechnung aus 002 (SC-001) gilt damit unverändert auch für Rücksetzcodes (SC-003):
höchstens 100 geprüfte Fehlversuche je Stunde gegen 2⁵⁹ mögliche Codes. Die Benutzerkennung
schützt zusätzlich gegen einen abgefangenen Code allein.

**Alternatives considered**: nur Code (Klärung 4 verworfen); eigene Obergrenze je Codeart –
verdoppelt das Ratebudget.

## R6 Neueinrichtung des Zugangs

**Decision**: Nach gültigem Einlösen erhält die Sitzung (neu erzeugt, Sitzungs-ID gewechselt)
den Zustand `ResetSession` (Code-ID, Konto-ID, Frist = Einlösen + 60 min) und den Schritt
`RESET_PASSWORD`. Das neue Passwort wird nach den Regeln aus 001 geprüft (FR-006, FR-054;
Prüfung gegen kompromittierte Passwörter Pflicht) und als `accounts.reset.pendingPasswordHash`
mit `reset.expiresAt` gespeichert. Danach erhält die Sitzung eine Authentifizierung mit dem
eigenen Faktor `FACTOR_RESET_CODE` (nicht `FACTOR_PASSWORD`), und `LoginSteps` liefert für
`RESET_PENDING` mit diesem Faktor und gültiger Frist den Schritt `RESET_PASSKEY`. Die
Passkey-Registrierung läuft über die vorhandenen Endpunkte; `PasskeyStore` setzt
`pendingUntil` jetzt auch für Konten im Status `RESET_PENDING` (= `reset.expiresAt`). Ersatzcodes
und Bestätigung nutzen die Komponenten der Kontoanlage; der Abschluss läuft über
`RegistrationCompletion`, das je nach Schritt die Kontoanlage oder das Zurücksetzen abschließt.
Abbruch und Fristablauf entfernen `reset.pendingPasswordHash` und vorläufige Passkeys; Konto
und Code bleiben unverändert (Edge Case).

**Rationale**: Ein eigener Faktor trennt die Rücksetz-Sitzung sicher von einer echten
Anmeldung; keine Prüfung, die `FACTOR_PASSWORD` verlangt, wird versehentlich erfüllt. Die
Wiederverwendung der Kontoanlage (002 R4) spart neue Passkey- und Ersatzcode-Logik.

**Alternatives considered**: neues Passwort sofort als `passwordHash` speichern – widerspricht
Klärung 1 (alte Faktoren bis zum Abschluss); vorläufiges Passwort nur in der Sitzung – das
Sitzungsdokument liegt ebenfalls in der Datenbank, gewinnt nichts und erschwert TTL.

## R7 Schutz des letzten Administrators bei Sperre und Zurücksetzen

**Decision**: Sperren und Erzeugen eines Rücksetzcodes laufen in einer Transaktion, die zuerst
`RoleChanges.lockAdministrators()` aufruft (Zähler `invitation_counter/admins`, 002 R17), dann
prüft, dass das handelnde Konto weiterhin `ACTIVE`, nicht gesperrt und Administrator ist, und
erst dann das Zielkonto ändert. `RoleChanges.activeAdministrators()` zählt künftig nur Konten
mit `status = ACTIVE`, Rolle Administrator und ohne `lock`. Gleichzeitige gegenseitige Vorgänge
laufen in einen Schreibkonflikt; die Wiederholung sieht das handelnde Konto als gesperrt bzw.
zurückgesetzt und weist mit `409 ACTOR_NOT_ACTIVE` ab. Über das Wartungswerkzeug darf der
letzte Administrator nur mit `--confirm-last-administrator` gesperrt werden (FR-014).
Rollenänderungen sind für gesperrte Konten nicht möglich (`409 NOT_ACTIVE`, wie 002 für
nicht freigeschaltete).

**Rationale**: Über die Oberfläche kann das eigene Konto nicht betroffen sein, also bleibt der
Handelnde stets übrig – außer bei gleichzeitigem gegenseitigem Vorgehen (US1-5, SC-005). Der
vorhandene Zähler erzwingt die Reihenfolge ohne neue Mechanik.

**Alternatives considered**: Zählung nach dem Vorgang ohne Zähler – Wettlauf möglich;
Sperrdokument je Konto – löst das gegenseitige Sperren nicht.

## R8 Anmeldung an gesperrten oder zurückgesetzten Konten

**Decision**: Der Passwortschritt behandelt gesperrte und `RESET_PENDING`-Konten wie aktive
(gleiche Prüfung, gleiche Antwort, gleiche Wartezeiten), damit die erste Antwort nichts verrät.
Gelingt danach der zweite Faktor (Passkey oder Ersatzcode), entsteht keine Sitzung mit Zugriff:
die Sitzung wird beendet, `LOGIN_REFUSED_LOCKED` bzw. `LOGIN_REFUSED_RESET_PENDING`
protokolliert und `403 ACCOUNT_LOCKED` bzw. `403 RESET_PENDING` geantwortet (FR-007, FR-011).
Ein verwendeter Ersatzcode bleibt verbraucht. Bei `RESET_PENDING` zählt nur der alte Faktor
(vorläufige Passkeys mit `pendingUntil` werden für die Anmeldung nie akzeptiert). Ein falscher
Faktor ergibt die neutrale Antwort aus 001.

**Rationale**: Nur wer beide Faktoren besitzt, erfährt den Grund; für alle anderen bleibt die
Antwort neutral (001-FR-002). Ohne Hinweis würde die Person an der Anwendung zweifeln, statt
den Administrator anzusprechen.

**Alternatives considered**: Sperre schon im Passwortschritt melden – verrät gesperrte Konten
an jeden, der das Passwort kennt oder errät; nie melden – widerspricht FR-007.

## R9 Hinweis nach dem Entsperren und Zugangsverlauf

**Decision**: Entsperren setzt `accounts.lastLock` (`lockedAt`, `unlockedAt`; ersetzt einen
früheren Eintrag) und `accounts.unlockNoticePending = true`; `lock.lockedBy` und `lock.note`
entfallen dabei (FR-005, FR-017). Der Abschluss eines Zurücksetzens setzt `accounts.lastResetAt`.
Die Kontoseite liest `lastResetAt` und `lastLock` über den neuen Endpunkt
`GET /api/account/access-history` (FR-020; 001 hat keinen Endpunkt für das ganze Konto). Ein offener Hinweis wird wie folgt angezeigt: Die Antwort
von `GET /api/auth/session` enthält ihn im Schritt `AUTHENTICATED` als `notice`; die Oberfläche
quittiert ihn mit `POST /api/account/notice/acknowledgement`, `unlockNoticePending` wird
entfernt. Gespeichert bleibt nur der jeweils letzte Sperrzeitraum (Datenminimierung).

**Rationale**: „Einmalig bei der ersten vollständigen Anmeldung“ (FR-009) verlangt einen
gespeicherten Hinweis, weil zwischen Entsperren und Anmeldung beliebig Zeit liegen kann.
Ausdrückliche Quittung statt Entfernen beim Lesen, damit ein Neuladen ihn nicht verschluckt.

**Alternatives considered**: Hinweis aus Sicherheitsereignissen ableiten – `identity` müsste
Ereignisse lesen; Entfernen beim ersten Lesen – geht bei Abbruch der Seite verloren.

## R10 Vermerk zur Sperre

**Decision**: `lock.note`: 1–200 Zeichen, Allowlist wie der Vermerk der Einladung
(`[\p{L}0-9 .,\-/()]`, keine Steuerzeichen), Pflicht (Klärung 3). Nur in der Kontenübersicht
für Administratoren, nie in Ereignissen, Logs oder Antworten an die betroffene Person; wird
mit `lock` beim Entsperren entfernt.

**Rationale**: Klärung 3; gleiche Regeln wie 002 R9 halten Datenschutz und Prüfung einheitlich.

**Alternatives considered**: feste Gründe zur Auswahl (Klärung 3 Option C) – verworfen.

## R11 Kontenübersicht

**Decision**: `GET /api/admin/accounts` (002) liefert zusätzlich `status`
(`ACTIVE` \| `RESET_PENDING`), `locked`, `lockedAt`, `lockedBy` (Benutzerkennung des
Administrators bzw. `Betreiber`), `lockNote` und `resetCodeExpiresAt`. Aufgenommen werden Konten
mit Status `ACTIVE` oder `RESET_PENDING`, gesperrt oder nicht. Keine Angaben zu Mandaten,
Faktoren oder Anmeldungen.

**Rationale**: FR-004 und Prinzip VIII; die Übersicht existiert, nur ihre Felder wachsen. Der
Antworttyp bleibt eigener DTO ohne Mandatstypen (Architekturregel aus 002).

## R12 Wartungswerkzeug

**Decision**: Neue Befehle `lock --user KENNUNG --note TEXT [--confirm-last-administrator]`,
`unlock --user KENNUNG`, `reset-code --user KENNUNG` (Code nur auf der Konsole, nie im
Anwendungslog). Akteur in Ereignissen `OPERATOR`. Die Tagesgrenze FR-015 gilt nur für
Administratoren.

**Rationale**: Klärung 5; der Notweg muss auch beim einzigen oder kompromittierten
Administrator funktionieren. Sitzungen beenden konnte der Betreiber schon (001-FR-055), das
genügt bei kompromittierten Faktoren nicht.

## R13 Ereignisse und Aufbewahrung

**Decision**: Neue `SecurityEventType`-Werte `ACCOUNT_LOCKED`, `ACCOUNT_UNLOCKED`,
`RESET_CODE_CREATED`, `RESET_CODE_REVOKED`, `RESET_CODE_EXPIRED`, `RESET_CODE_REJECTED`,
`RESET_CODE_THROTTLED`, `RESET_COMPLETED`, `LOGIN_REFUSED_LOCKED`,
`LOGIN_REFUSED_RESET_PENDING`. `RESET_CODE_CREATED` nennt einen dabei ersetzten Code in
`subjectIds`. Abgewiesene Versuche am eigenen Konto oder am letzten handlungsfähigen
Administrator erzeugen `ACCESS_DENIED`. Sperren, Entsperren, Erzeugen, Widerrufen, Ablauf und
Abschluss schreiben ihr Ereignis mit `requireInTransaction` (ohne Ereignis kein Vorgang,
FR-016); der Ablaufjob holt einen unterbliebenen Ablauf beim nächsten Lauf nach.
`RESET_CODE_REJECTED` und `RESET_CODE_THROTTLED` erhalten `expiresAt` = + 1 Monat (FR-017).

**Rationale**: Gleiches Muster wie 002 R8/R15; die Ereignisse sind Nachweis für SC-006.

## R14 Startpasswort

**Decision**: Das Zurücksetzen mit Startpasswort entfällt (Spec, Annahmen). `AccountProvisioning`
mit Startpasswort bleibt ausschließlich für erfundene Testkonten im Quellsatz `localDev` und in
Tests; Produktionscode ruft es nicht auf. Die Status `PENDING_PASSWORD` und `PENDING_MFA`
bleiben für diese Testkonten erhalten. ADR 0003 und 002 data-model.md werden ergänzt.

**Rationale**: Kein Passwort einer Vertrauensperson ist dem Administrator oder Betreiber bekannt.
Die E2E-Tests aus 001 und 002 bleiben unverändert lauffähig.

**Alternatives considered**: Erstanmeldung mit Startpasswort ganz entfernen – viele bestehende
Tests und Testdaten müssten umgebaut werden, ohne Sicherheitsgewinn in Produktion.

## R15 Oberfläche

**Decision**: Neue Routen `/zugang-zuruecksetzen` (Benutzerkennung, Rücksetzcode),
`/zugang-zuruecksetzen/passwort`, `/zugang-zuruecksetzen/passkey`; Komponenten der Kontoanlage
werden wiederverwendet. `/verwaltung/konten` erhält Zustand, Vermerk und die Aktionen Sperren,
Entsperren, Zurücksetzen, Rücksetzcode widerrufen (alle mit erneuter Anmeldung, FR-001). Die
Anmeldeseite zeigt bei `ACCOUNT_LOCKED` und `RESET_PENDING` eigene Hinweise; die neutrale
Meldung bei fehlgeschlagener Anmeldung empfiehlt bei wiederholtem Scheitern den Administrator
(FR-020). `/zugang-zuruecksetzen` zeigt vor den Eingabefeldern die Datenschutzhinweise der
Kontoanlage mit einer Ergänzung zum Zurücksetzen (FR-021; der Text kommt vom Verantwortlichen,
der Produktions-Build bricht wie in 002 R16 ohne freigegebenen Text ab). Details: [contracts/ui.md](contracts/ui.md).

## R16 Restrisiko: Kontoübernahme durch einen Administrator

**Decision**: Ein Administrator kann für jedes Konto außer seinem eigenen einen Rücksetzcode
erzeugen und ihn selbst einlösen; danach arbeitet er als diese Vertrauensperson und sieht ihre
Mandate. Maßnahmen: erneute Anmeldung mit beiden Faktoren, Tagesgrenze, lückenlose Ereignisse
(`RESET_CODE_CREATED` mit Administrator, `RESET_COMPLETED`), die betroffene Person kann sich
danach nicht mehr anmelden und meldet sich, Lesezugriffe auf Mandate sind mit dem Konto
protokolliert (001-FR-045). Ein Vier-Augen-Prinzip ist bewusst nicht vorgesehen (wie 002,
Klärung F3). Das Restrisiko braucht eine Akzeptanz durch den Geschäftsführer (neuer Eintrag
R-16 in docs/risk-acceptance.md).

**Rationale**: Jeder Zurücksetzweg ohne zweite Person hat diese Eigenschaft; auch das bisherige
Startpasswort war dem Betreiber bekannt. Die ursprüngliche Anforderung „Administrator hat
keinen UI-Zugriff auf Mandatsinhalte“ bleibt technisch erfüllt (keine Funktion zeigt Inhalte),
aber nicht gegen Missbrauch der Rücksetzfunktion abgesichert.

**Alternatives considered**: Freigabe jedes Rücksetzcodes durch einen zweiten Administrator –
verhindert die Übernahme, scheitert aber bei nur einem Administrator und widerspricht der
Entscheidung aus 002; Neueinrichtung nur mit Rückruf an hinterlegte Kontaktdaten – Kontaktdaten
gibt es noch nicht (eigenes Feature).
