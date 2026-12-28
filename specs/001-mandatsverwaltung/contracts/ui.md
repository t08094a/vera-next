# UI-Vertrag (React)

Oberfläche auf Deutsch, nutzbar an Arbeitsplatz- und Mobilgeräten. Daten kommen
ausschließlich über [openapi.yaml](openapi.yaml). Das Frontend entscheidet nie über
Berechtigungen; es bildet nur ab, was der Server zulässt.

## Routen

| Route | Inhalt | Anmeldeschritt |
|-------|--------|----------------|
| `/anmelden` | Benutzerkennung und Passwort | `ANONYMOUS` |
| `/erstanmeldung/passwort` | eigenes Passwort festlegen | `PASSWORD_CHANGE` |
| `/erstanmeldung/passkey` | Passkey registrieren, Ersatzcodes sichern | `PASSKEY_ENROLLMENT` |
| `/anmelden/zweiter-faktor` | Passkey, ersatzweise Ersatzcode | `SECOND_FACTOR` |
| `/mandate` | Hinweis zur letzten Anmeldung, „Neues Mandat“, Liste mit Filter, Status und Sortierung ([028 ui.md](../../028-mandatsliste-filtern/contracts/ui.md)) | `AUTHENTICATED` |
| `/mandate/neu` | Anlageformular | `AUTHENTICATED` |
| `/mandate/:id` | Detailansicht | `AUTHENTICATED` |
| `/mandate/:id/bearbeiten` | Bearbeitungsformular (nur aktiv) | `AUTHENTICATED` |
| `/konto` | Passwort, Passkeys, Ersatzcodes, Sitzungen | `AUTHENTICATED` |

Passt die Route nicht zum Anmeldeschritt, wird zur passenden Seite umgeleitet. Links
enthalten nur die zufällige Mandats-ID (FR-014). „Abmelden“ ist auf jeder Seite nach der
Anmeldung sichtbar.

## Passwortmanager und Passkeys (FR-008, FR-001)

Echte `<form>`-Elemente mit Absende-Schaltfläche; Einfügen wird nirgends blockiert.

| Feld | `autocomplete` |
|------|----------------|
| Benutzerkennung | `username` |
| Passwort bei Anmeldung, aktuelles Passwort | `current-password` |
| Neues Passwort | `new-password`, `minlength="15"`, `maxlength="128"` |
| Seiten mit neuem Passwort | zusätzlich verstecktes Feld `username` |
| Ersatzcode | `one-time-code` |

Passwörter werden unverändert gesendet. „Passwort anzeigen“ ist möglich.

- Passkeys über die Browser-Schnittstelle WebAuthn; Registrierung und Nutzung nur nach
  ausdrücklichem Klick.
- Bei der Registrierung wird ein Name vergeben; ein zweiter Passkey wird empfohlen.
- Fehlt die Browser-Unterstützung oder wird abgebrochen: verständlicher Hinweis, erneuter
  Versuch oder Ersatzcode.
- Ersatzcodes werden gruppiert angezeigt, ohne Gruppierung gesendet, lassen sich kopieren;
  „Weiter“ erst nach Bestätigung, dass sie gesichert sind.

## Zugang verwalten (FR-049 bis FR-053)

- Vor Änderungen an Passwort, Passkeys oder Ersatzcodes wird die erneute Anmeldung mit beiden
  Faktoren verlangt (gilt 5 Minuten); zum Beenden von Sitzungen genügt ein Faktor.
- Der letzte Passkey hat keine Entfernen-Möglichkeit.
- Nach Änderung von Passwort oder Passkeys wird „Andere Sitzungen beenden“ angeboten.
- Der Hinweis nach der Anmeldung nennt vorherige Anmeldung und Fehlversuche seither.

## Formulare

- Alle Mandatsfelder und das Formular tragen `autocomplete="off"` (FR-032); Browser befolgen
  das nicht in jedem Fall. Die Anmeldefelder oben sind ausgenommen.
- Pflichtfelder sind gekennzeichnet. Serverfehler (`errors[].field` und `code`) erscheinen am
  Feld; Eingaben bleiben erhalten.
- Beträge: Eingabe und Anzeige im deutschen Format (`1.234,50`), Übertragung als `1234.50`,
  ohne Gleitkommarechnung. Mehrdeutige Eingaben werden als Fehler angezeigt, nicht geraten.
- „Einzugsermächtigung“: Ja/Nein, Voreinstellung Ja. Bankverbindungsfelder erscheinen nur
  bei Ja; beim Wechsel auf Nein weist das Formular darauf hin, dass die gespeicherte
  Bankverbindung beim Speichern entfernt wird.
- „Unterlagen ausgehändigt am“ steht seit 033 nicht mehr im Formular, sondern im Dialog „Version
  abschließen“ von Version 1 ([033 contracts/ui.md](../../033-mandatsanlage-aushaendigung/contracts/ui.md)).
- IBAN: Gruppierungsleerzeichen werden vor dem Senden entfernt, Buchstaben großgeschrieben.
- Mandatsnummer, Summe neu und Summe alt werden nur angezeigt.
- „Optierend“: drei Auswahlmöglichkeiten (keine Angabe, Ja, Nein).
- `creationRequestId` entsteht beim Öffnen des Anlageformulars; die Schaltfläche ist während
  des Sendens gesperrt.
- `STALE_VERSION`: Hinweis auf zwischenzeitliche Änderung und Angebot, neu zu laden; die
  eigenen Eingaben werden nicht automatisch gespeichert.
- Kündigen: Eingangsdatum erfassen (bei Eingang ab 1.10. zusätzlich Auswahl
  „außerordentlich wegen Todesfalls“), Vertragsende vom Server anzeigen, dann bestätigen. Wird
  sofort archiviert, sagt der Dialog das ausdrücklich und nennt es endgültig. Liegt der Jahreswechsel
  zwischen Anzeige und Bestätigung (`WOULD_ARCHIVE`), ändert VERA nichts; der Dialog behält die Eingaben,
  zeigt die Warnung und verlangt eine erneute Bestätigung (#139).
- „Ausschluss wegen Nichtzahlung“: eigenes Datumsfeld „wirksam zum (laut Bescheid)“; die Nachfrage
  (FR-072) nennt Mandatsnummer, Versicherungsnehmer und die Folgen: sofort und endgültig
  archiviert, keine Änderung oder Rücknahme, Korrektur nur durch Neuanlage mit neuer Nummer.
- Am Feld für das Eingangsdatum steht: „frühester Eingang bei der Vertrauensperson oder bei der
  Geschäftsstelle“.
- Gekündigte Mandate zeigen in Liste und Ansicht „gekündigt zum TT.MM.JJJJ“ und bieten bis
  zur Archivierung Bearbeiten und „Kündigung zurücknehmen“ (mit Bestätigung). Ausgeschlossene
  Mandate zeigen „ausgeschlossen zum TT.MM.JJJJ“.
- „Als Fehlanlage löschen“ nur, solange `deletableUntil` gesetzt ist; „Widerspruch“ nur,
  solange `objectionPossibleUntil` gesetzt ist, mit Eingangsdatum. Die Nachfrage (FR-072) nennt
  Mandatsnummer, Versicherungsnehmer, Frist und die Folgen: unwiderruflich entfernt, auch
  die Werte im Änderungsprotokoll, keine Wiederherstellung, Nummer wird nicht neu vergeben.
- Bei Ausschluss, Löschung und Widerspruch ist „Abbrechen“ voreingestellt und reagiert auf die
  Eingabetaste; bestätigt wird nur mit der eigens beschrifteten Schaltfläche. Es gibt keine Schaltfläche zum Archivieren.
- Archivierte Mandate sind deutlich gekennzeichnet und haben keine Bearbeiten-Schaltfläche.

## Sitzung und Datenschutz (FR-004, FR-032)

- Inaktivität heißt: keine Benutzereingabe (FR-004).
- Bei Aktivität höchstens einmal je Minute `GET /api/auth/session`; so beendet reines Tippen
  die Sitzung nicht.
- Nach 15 Minuten ohne Aktivität, bei `401` oder beim Abmelden: Zustand verwerfen und per
  vollständigem Seitenwechsel zu `/anmelden`.
- Bei `pageshow` mit `persisted = true` (Zurück-Navigation) wird die Seite neu geladen.
- Das Geräte-Cookie setzt und liest nur der Server; es bleibt beim Abmelden bestehen. Die
  Anmeldeseite weist darauf hin, dass dieses technisch notwendige Cookie gesetzt wird.
- Während einer Wartezeit erscheint dieselbe neutrale Meldung wie bei falschen Angaben, mit
  dem allgemeinen Hinweis, es später erneut zu versuchen.
- Keine Mandatsdaten, Passwörter oder Codes in `localStorage`, `sessionStorage`, IndexedDB,
  URLs oder Konsolenausgaben. Kein Service Worker.
- Keine externen Skripte, Schriften oder Analysedienste; kein `dangerouslySetInnerHTML`.
