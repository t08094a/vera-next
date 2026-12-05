# UI-Vertrag (React) – Ergänzung zu 001 und 002

Ergänzt [001 ui.md](../../001-mandatsverwaltung/contracts/ui.md) und
[002 ui.md](../../002-kontofreigabe/contracts/ui.md); deren Regeln zu Passwortmanagern,
Passkeys, Ersatzcodes, erneuter Anmeldung und Datenschutz gelten unverändert.

## Routen

| Route | Inhalt | Anmeldeschritt | Rolle |
|-------|--------|----------------|-------|
| `/anmelden` | zusätzlich Link „Zugang verloren? Mit Rücksetzcode neu einrichten“; Hinweise bei `ACCOUNT_LOCKED` und `RESET_PENDING` | `ANONYMOUS` | – |
| `/zugang-zuruecksetzen` | Datenschutzhinweise nach Art. 13 DSGVO (FR-021), darunter Felder Benutzerkennung und Rücksetzcode | `ANONYMOUS` | – |
| `/konto` | zusätzlich Abschnitt „Verlauf Ihres Zugangs“: letzte Neueinrichtung, letzter Sperrzeitraum (FR-020) | wie 001 | jede |
| `/zugang-zuruecksetzen/passwort` | Benutzerkennung (nur Anzeige, versteckt `autocomplete="username"`), neues Passwort, verbleibende Zeit | `RESET_PASSWORD` | – |
| `/zugang-zuruecksetzen/passkey` | Passkey registrieren, Ersatzcodes sichern (Komponenten der Kontoanlage) | `RESET_PASSKEY` | – |
| `/verwaltung/konten` | Kontenübersicht mit Zustand und Aktionen (unten) | `AUTHENTICATED` | `ADMINISTRATOR` |

Nach dem Abschluss des Zurücksetzens gilt die Person als vollständig angemeldet und landet wie
nach einer Anmeldung bei `/mandate` bzw. `/verwaltung/freigaben`.

## Anmeldung

- Die neutrale Meldung bei fehlgeschlagener Anmeldung (001) wird ergänzt: „Wenn die Anmeldung
  wiederholt scheitert, wenden Sie sich an Ihren Administrator.“ (FR-020)
- `ACCOUNT_LOCKED` (nach beiden Faktoren): „Ihr Konto ist gesperrt. Bitte wenden Sie sich an
  Ihren Administrator.“ Kein Vermerk, kein Zeitpunkt.
- `RESET_PENDING` (nach beiden alten Faktoren): „Ihr Zugang wird zurückgesetzt. Bitte richten
  Sie ihn mit dem Rücksetzcode Ihres Administrators neu ein.“ mit Link zu
  `/zugang-zuruecksetzen`.
- **Hinweis nach Entsperrung**: Enthält `/api/auth/session` ein `notice`, erscheint oberhalb der
  Startseite ein Hinweis „Ihr Konto war vom … bis … gesperrt.“ mit „Verstanden“, das
  `POST /api/account/notice/acknowledgement` aufruft.

## Zugang zurücksetzen

- Feld Benutzerkennung: `autocomplete="username"`, `autocapitalize="none"`,
  `spellcheck="false"`. Feld Rücksetzcode wie der Einladungscode in 002
  (`autocomplete="one-time-code"`, gruppierte Anzeige, Einfügen erlaubt).
- Fehlermeldung bei `RESET_REJECTED`: „Benutzerkennung oder Rücksetzcode sind nicht gültig.
  Bitte prüfen Sie die Eingabe oder wenden Sie sich an Ihren Administrator.“ – ohne Grund
  (FR-012).
- Bei `TOO_MANY_ATTEMPTS`: wie 002 mit Zeit aus `Retry-After`.
- Restzeit der Frist (60 min) sichtbar; „Abbrechen“ ruft `DELETE /api/reset` auf und erklärt,
  dass der Code bis zu seinem Ablauf gilt und die bisherigen Faktoren weiterhin nicht
  funktionieren.
- Bei `RESET_EXPIRED`: Hinweis und zurück zu `/zugang-zuruecksetzen`.
- Hinweis auf der Passwortseite: Passwortmanager mit dem neuen Passwort aktualisieren; alte
  Passkeys werden mit dem Abschluss entfernt.

## Verwaltung: Kontenübersicht

- Spalten: Benutzerkennung, Rollen, Zustand („freigeschaltet“, „gesperrt seit … von …“,
  „Zurücksetzen ausstehend, Code gültig bis …“ bzw. „Code abgelaufen“), bei gesperrten Konten
  der Vermerk.
- Aktionen je Zeile, nur im passenden Zustand angeboten, nie für das eigene Konto:
  - **Sperren**: Dialog mit Pflichtfeld „Grund“ (höchstens 200 Zeichen, `autocomplete="off"`,
    Hinweis „keine Angaben aus Mandaten, keine Gesundheits- oder vergleichbar sensiblen Angaben“, FR-005), Nachfrage mit Benutzerkennung und Folgen (Sitzungen
    enden sofort, Mandate bleiben erhalten).
  - **Entsperren**: Nachfrage mit Benutzerkennung.
  - **Zurücksetzen**: Nachfrage mit Folgen (Anmeldung mit bisherigen Faktoren sofort nicht mehr
    möglich, Sitzungen enden, Code 24 Stunden gültig); danach Anzeige des Codes genau einmal
    wie in 002 mit „Kopieren“, Ablaufzeitpunkt, der Benutzerkennung und dem Hinweis, beides
    persönlich oder telefonisch zu übergeben. Bei „Zurücksetzen ausstehend“ heißt die Aktion
    „Neuen Rücksetzcode erzeugen“ (ersetzt den alten).
  - **Rücksetzcode widerrufen**: bei „Zurücksetzen ausstehend“; Nachfrage, dass danach die
    bisherigen Faktoren wieder gelten.
- Sperren, Entsperren, Zurücksetzen und Widerrufen verlangen eine erneute Anmeldung (FR-001).
- „Rollen ändern“ wird für gesperrte Konten und bei „Zurücksetzen ausstehend“ nicht angeboten.
- Fehler `ALREADY_LOCKED`, `NOT_LOCKED`, `NOT_RESET_PENDING`, `ACTOR_NOT_ACTIVE`: Liste neu
  laden und Hinweis, dass sich der Zustand inzwischen geändert hat. `LAST_ADMINISTRATOR`:
  Hinweis, dass immer ein handlungsfähiger Administrator bleiben muss. `USAGE_LIMIT_EXCEEDED`: Hinweis
  auf die Tagesgrenze. `TOO_MANY_OPEN_RESET_CODES`: Hinweis, zuerst offene Rücksetzcodes zu
  widerrufen oder ablaufen zu lassen.
