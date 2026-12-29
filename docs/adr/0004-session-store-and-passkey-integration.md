# ADR 0004: Sitzungen in MongoDB und Passkey als zweiter Faktor

**Status**: Angenommen (Ergebnis der Risikotests T013 und T014, vom Auftraggeber bestätigt
am 2026-11-29)

## Kontext

Research R3 und R5 nennen zwei technische Risiken, die vor allem anderen geprüft werden:

- `mongodb-spring-session` 4.0.0 ist gegen Spring Boot 4.0 gebaut, geplant ist 4.2.
- Die Mehrfaktor-Unterstützung von Spring Security 7.2 soll Passwort und Passkey so verbinden,
  dass ein Faktor allein, ein fremder Passkey oder eine Registrierung zur falschen Zeit
  keinen Zugriff gibt.

Für beide gibt es einen Ausweichweg: ein eigenes `SessionRepository` bzw. eigene Endpunkte auf
Basis der Bibliotheksoperationen.

Geprüft wurde mit Spring Boot 4.2.0, Spring Security 7.2.0, `mongodb-spring-session` 4.0.0,
MongoDB 8.0 als Replica Set mit der eingeschränkten Anwendungsrolle (R9) und echten
WebAuthn-Abläufen eines Software-Authentifikators (webauthn4j-test 0.31.11).

Tests: `backend/src/test/java/de/vera/next/identity/SessionStoreSpikeIT.java` (12 Fälle) und
`PasskeySecondFactorSpikeIT.java` (7 Fälle), alle bestanden. Gegenprobe: Ohne die unten
genannten Ergänzungen schlagen die betroffenen Fälle fehl.

## Ergebnis T013: Sitzungen

Die Bibliothek funktioniert mit Spring Boot 4.2: Speichern, Laden, Ablauf nach 15 Minuten
Inaktivität, TTL-Index, 256-Bit-Sitzungs-IDs und die HTTP-Filterkette mit Cookie
`HttpOnly`, `Secure`, `SameSite=Strict`. Gespeichert wird JSON (Jackson 3 mit den
Sicherheitsmodulen von Spring Security), keine Java-Serialisierung. Der Sicherheitskontext mit
beiden Faktoren und ihren Zeitpunkten übersteht Speichern und Laden.

Drei Befunde:

1. **Alte Sitzungs-ID bleibt gültig.** Nach `changeSessionId()` entfernt
   `MongoIndexedSessionRepository.save()` das Dokument der alten ID nicht. Ein vorher
   bekannter Sitzungsschlüssel bliebe bis zum Ablauf gültig (Session Fixation, ASVS 7.2.4).
2. **Nur freigegebene Typen.** Attribute werden mit Typangabe gespeichert und beim Laden gegen
   eine Positivliste geprüft. Ein nicht freigegebener Typ (schon `Long`) macht die ganze
   Sitzung unlesbar; sie gilt dann als abgemeldet.
3. **Passkey-Optionen von Spring Security nicht speicherbar.** Die Anfrageoptionen der
   Anmeldung lassen sich nicht mit Typangabe schreiben, die Registrierungsoptionen nicht wieder
   lesen. Die Voreinstellung von Spring Security, beides in der Sitzung abzulegen, scheitert
   deshalb.

## Ergebnis T014: Passkey als zweiter Faktor

Mit `@EnableMultiFactorAuthentication` (Faktoren Passwort und WebAuthn) gilt nachweislich:

- Passwort allein und Passkey allein geben keinen Zugriff.
- Passwort und eigener Passkey geben Zugriff. Spring Security führt beide Anmeldungen nur
  zusammen, wenn der Benutzername übereinstimmt.
- Ein fremder Passkey nach dem eigenen Passwort gibt keinen Zugriff: Er ersetzt die
  Anmeldung durch eine mit nur einem Faktor.
- Ohne Benutzerprüfung (PIN oder Biometrie) wird die Passkey-Anmeldung abgewiesen.
- Mit dem Passwort allein lässt sich kein Passkey registrieren, sobald einer besteht; mit
  beiden Faktoren schon.

Zwei Befunde:

4. **Registrierungsoptionen ohne Regelprüfung.** Der Endpunkt `POST /webauthn/register/options`
   läuft vor den Autorisierungsregeln und prüft nur, ob jemand angemeldet ist. Ohne Gegenmittel
   bekäme jemand mit dem Passwort allein die Optionen für einen weiteren Passkey. Den Abschluss
   `POST /webauthn/register` decken die Regeln ab.
5. **Benutzerprüfung nur „bevorzugt“.** Die Bibliothek fordert die Benutzerprüfung in ihrer
   Voreinstellung nur an, verlangt sie aber nicht.

## Entscheidung

Der Hauptweg aus R3 und R5 bleibt: `mongodb-spring-session` und die WebAuthn-Unterstützung von
Spring Security. Folgende Ergänzungen sind Pflicht und werden in US1 umgesetzt (tasks.md T047
bis T049):

| Befund | Ergänzung |
|--------|-----------|
| 1 | eigene Unterklasse von `MongoIndexedSessionRepository`, die beim Speichern das Dokument der vorherigen ID löscht; Test „alte ID ungültig“ |
| 2 | in der Sitzung nur Zeichenketten und ausdrücklich freigegebene eigene Typen; Positivliste zentral im Sitzungsmodul |
| 3 | eigene Speicher für die Passkey-Abläufe: Challenge und Parameter als JSON-Text in der Sitzung, beim Laden neu aufgebaut. Den Speicher für Registrierungen nimmt die Konfiguration direkt an; den für Anmeldungen setzt die Sicherheitskonfiguration nach dem Aufbau an den beiden Filtern |
| 4 | Schutzfilter vor dem Optionen-Endpunkt mit derselben Regel wie für `/webauthn/register`: Passwort und noch kein Passkey (Erstanmeldung) oder beide Faktoren; die 5 Minuten nach FR-051 kommen in US6 hinzu |
| 5 | Benutzerprüfung `required` für Anmeldung und Registrierung, Passkeys als auffindbare Zugangsdaten (`residentKey` `required`) |

Die Klassen der Risikotests dienen als Vorlage; die Produktivfassung entsteht testgetrieben in
den Modulen `identity` und `web`.

## Folgen

- Kein eigenes `SessionRepository`, kein eigener Ablauf für WebAuthn nötig.
- Bei einem Wechsel der Bibliotheksversionen müssen beide Risikotests erneut laufen. Insbesondere
  ist zu prüfen, ob Befund 1, 3 und 4 behoben sind und die Ergänzungen entfallen können.
- Befund 1 sollte den Entwicklern von `mongodb-spring-session` gemeldet werden.
- Die Anmeldung mit dem Passwort läuft im Risikotest über das Formular von Spring Security. Die
  JSON-Anmeldung nach contracts/openapi.yaml wird in US1 mit denselben Faktoren gebaut.
- Verworfen: Passkey-Optionen in einem eigenen Speicher außerhalb der Sitzung (zusätzliche
  Sammlung und Aufräumen ohne Vorteil); Java-Serialisierung der Sitzung (Angriffsfläche beim
  Deserialisieren).

## Nachtrag vom 2026-12-29: nur Änderungen speichern

`MongoIndexedSessionRepository.save()` schreibt am Ende jeder Anfrage die ganze Sitzung. Hat eine
parallele Anfrage die Sitzung vorher geladen und speichert danach, gehen die Änderungen der anderen
verloren. Unter Last fehlte so nach richtigem Passwort der Passwortschritt der erneuten Anmeldung;
ebenso konnte ein bereits entferntes Merkmal, etwa eine verbrauchte Challenge, zurückkehren.

Entscheidung: Die Unterklasse aus Befund 1 merkt sich beim Laden den Stand der Sitzung (nur im
Arbeitsspeicher) und schreibt beim Speichern nur die Unterschiede (`$set`, `$unset`). Jedes
Schreiben verlangt in derselben Datenbankoperation, dass die Sitzung noch besteht und nicht
abgelaufen ist. Bei neuer Sitzungs-ID wird das alte Dokument zuerst entfernt und dann unter der
neuen ID angelegt; scheitert das Anlegen, ist die Person abgemeldet.

Verworfen: Versionsnummer mit Abweisen des späteren Speicherns (jede Anfrage schreibt den letzten
Zugriff, also gäbe es ständig Konflikte); Sperre je Sitzung (parallele Anfragen würden warten).
Die Datenbankrolle bleibt unverändert.
