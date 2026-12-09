# Abnahme 006 – Organisation (manuell, Zielumgebung)

**Grundlage**: [quickstart.md](../quickstart.md), [spec.md](../spec.md) SC-001 bis SC-006,
Release-Hinweise 006 · **Aufgabe**: tasks.md T047 · **Stand**: 2026-12-09

Diese Liste prüft, was die automatischen Tests nicht abdecken: das **Produktionsartefakt** (ohne
Quellsatz `localDev`, also ohne Testorganisation), die echte Datenbankrolle, echte Browser und
Passkeys sowie die Abläufe mit mehreren Personen. Jede Zeile abhaken und mit Kürzel und Datum
abzeichnen. Weicht ein Ergebnis ab, die Zeile nicht abhaken, sondern unter „Abweichungen“
eintragen.

Benötigt: zwei Administratorkonten (A und B) mit eigenen Passkeys, ein drittes Gerät oder ein
privates Browserfenster ohne Anmeldung, Zugriff auf `security_events` (Lesezugriff des Betriebs).
Nur erfundene Testangaben verwenden.

## 0. Vorbereitung

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 0.1 | Datenbankrolle `veraApp` aus `deploy/mongodb/app-role.js` neu einspielen | Rechte auf `organisation`, `organisation_reviews` (ohne Entfernen) und `organisation_history` (nur anhängen) | ☑ | Jochen, 2026-12-09 |
| 0.2 | Version mit Feature 006 einspielen (Produktionsimage, nicht `local`) | Anwendung startet; im Log keine Fehler zu `organisationIndexes` | ☐ | |
| 0.3 | Löschlauf einmal mit `STATUS` starten (004) | startet und endet ohne Rechtefehler zu `organisation_history` | ☐ | |

## 1. Ohne Organisation (US1, SC-002)

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 1.1 | Anmeldeseite ohne Anmeldung öffnen | Titel „VERA next“, kein Organisationsname, kein Kasten „Fragen zum Zugang“ | ☐ | |
| 1.2 | Als A anmelden, „Verwaltung“ öffnen | „Organisation“ steht zuerst und trägt den Hinweispunkt | ☐ | |
| 1.3 | „Einladungscodes“ öffnen | Hinweis „Zuerst die Organisation anlegen“ mit Link; „Neuen Code erzeugen“ gesperrt | ☐ | |
| 1.4 | Betrieb: `security_events` nach einem Versuch über die Schnittstelle prüfen (optional) | `ACCESS_DENIED` mit Grund `ORGANISATION_MISSING`; kein Code erzeugt | ☐ | |

## 2. Anlage (US1, SC-001)

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 2.1 | Stoppuhr starten; Link „Organisation anlegen“ folgen, erneut anmelden (Passwort und Passkey) | Formular mit Name, Kurzname, Bezeichnung, E-Mail, Telefon | ☐ | |
| 2.2 | Speichern mit leerem Formular | Fehler je Feld, nichts gespeichert | ☐ | |
| 2.3 | Echte Angaben des Vereins eintragen, Kontakt als **Funktionsadresse** (z. B. Geschäftsstelle), speichern | „Die Organisation wurde angelegt.“; Kopfzeile „VERA next – Kurzname“; Stoppuhr unter 3 Minuten | ☐ | |
| 2.4 | „Einladungscodes“: Code erzeugen | gelingt | ☐ | |
| 2.5 | Seite „Organisation“ | „Zuletzt geändert am … von A“, Verlauf mit „Angelegt“ | ☐ | |

## 3. Anzeige ohne Anmeldung (US2)

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 3.1 | Im privaten Fenster `/anmelden`, `/konto-anlegen`, `/zugang-zuruecksetzen` öffnen | jeweils Name und Kasten „Fragen zum Zugang“ mit Bezeichnung, E-Mail und/oder Telefon; Fenstertitel mit Kurzname | ☐ | |
| 3.2 | E-Mail und Telefon anklicken (Desktop und Mobiltelefon) | Mailprogramm bzw. Wählen öffnet sich mit der richtigen Adresse/Nummer | ☐ | |
| 3.3 | `GET /api/organisation` im Browser aufrufen | nur `name`, `shortName`, `accessContact`; keine Version, keine Benutzerkennung | ☐ | |

## 4. Änderung und Hinweis an die anderen Administratoren (US3, R-19, SC-003)

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 4.1 | A ändert den Kontakt nach mehr als 5 Minuten seit der letzten Anmeldung | erneute Anmeldung wird verlangt; danach gespeichert | ☐ | |
| 4.2 | A sieht danach keinen Prüfhinweis | kein Hinweis „Bitte prüfen“ bei A | ☐ | |
| 4.3 | B meldet sich an | auf jeder Seite der Verwaltung Hinweis „…von A geändert. Bitte prüfen …“ mit Link; „Organisation“ markiert | ☐ | |
| 4.4 | B öffnet „Organisation“ | Kasten „Änderung prüfen“; im Verlauf alter und neuer Kontakt | ☐ | |
| 4.5 | B klickt „Angaben geprüft“ | Hinweis verschwindet, auch nach Neuladen und nach erneuter Anmeldung | ☐ | |
| 4.6 | A und B öffnen „Organisation“ gleichzeitig, A speichert, dann B | B erhält „Die Organisation wurde inzwischen geändert“ und sieht den aktuellen Stand | ☐ | |
| 4.7 | Kurzname `<b>Test</b>` eingeben | abgewiesen (unerlaubte Zeichen), nichts gespeichert | ☐ | |
| 4.8 | Name mit `„ “ & ( )` speichern, Anmeldeseite im privaten Fenster | Zeichen erscheinen wörtlich | ☐ | |
| 4.9 | Betrieb: `security_events` prüfen | `ORGANISATION_CREATED`/`ORGANISATION_CHANGED` nur mit Feldgruppen, **keine Werte**; alte und neue Werte nur im Verlauf | ☐ | |
| 4.10 | Angaben wieder auf die echten Werte setzen; B bestätigt erneut | Verlauf vollständig, Hinweis bei B erledigt | ☐ | |

## 5. Passwortregel (US4, SC-005)

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 5.1 | Mit einem Einladungscode ein Testkonto anlegen; Passwort mit dem Kurznamen wählen | abgewiesen | ☐ | |
| 5.2 | Passwort mit einem Wort des Namens ab 4 Zeichen (z. B. Vereinsname ohne Rechtsform) | abgewiesen | ☐ | |
| 5.3 | Passwort nur mit Füllwörtern wie „für“ oder „und“ | angenommen, sofern sonst regelkonform | ☐ | |
| 5.4 | Testkonto ablehnen bzw. entfernen | keine Testkonten bleiben zurück | ☐ | |

## 6. Abschluss

| Nr. | Schritt | Erwartet | OK | Kürzel, Datum |
|---|---|---|---|---|
| 6.1 | `docs/operations/production-readiness.md` P-13 abzeichnen (SC-006) | Spalte „Erledigt“ mit Name und Datum | ☐ | |
| 6.2 | tasks.md T047 abhaken, Ergebnis dieser Liste verlinken | – | ☐ | |

## Abweichungen

| Nr. | Beobachtung | Folge (Fehler, Hinweis, akzeptiert) |
|---|---|---|
| | | |
