# UI-Vertrag (React) – Ergänzung zu 001

Ergänzt [001 ui.md](../../001-mandatsverwaltung/contracts/ui.md); dessen Regeln zu
Passwortmanagern, Passkeys, Ersatzcodes, Sitzungen und Datenschutz gelten unverändert.

## Routen

| Route | Inhalt | Anmeldeschritt | Rolle |
|-------|--------|----------------|-------|
| `/anmelden` | zusätzlich Link „Konto mit Einladungscode anlegen“ | `ANONYMOUS` | – |
| `/konto-anlegen` | Datenschutzhinweise nach Art. 13 DSGVO (FR-025), darunter Feld Einladungscode | `ANONYMOUS` | – |
| `/konto-anlegen/passwort` | vergebene Benutzerkennung (hervorgehoben, kopierbar), neues Passwort, verbleibende Zeit | `REGISTRATION_PASSWORD` | – |
| `/konto-anlegen/passkey` | Passkey registrieren, Ersatzcodes sichern (Komponenten der Erstanmeldung) | `REGISTRATION_PASSKEY` | – |
| `/freigabe-ausstehend` | Hinweis „Ihr Konto wartet auf Freigabe durch den Administrator“, Benutzerkennung, Link „Zugang verwalten“ | `AWAITING_APPROVAL` | `TRUSTED_PERSON` |
| `/konto` | wie 001 | `AUTHENTICATED`, `AWAITING_APPROVAL` | jede |
| `/verwaltung/einladungen` | offene Codes, „Neuen Code erzeugen“, Widerrufen | `AUTHENTICATED` | `ADMINISTRATOR` |
| `/verwaltung/freigaben` | ausstehende Konten, Freischalten, Ablehnen | `AUTHENTICATED` | `ADMINISTRATOR` |
| `/verwaltung/konten` | freigeschaltete Konten mit Rollen, „Rollen ändern“ | `AUTHENTICATED` | `ADMINISTRATOR` |

Nach der Anmeldung führt `AUTHENTICATED` mit Rolle `TRUSTED_PERSON` zu `/mandate`, nur mit
`ADMINISTRATOR` zu `/verwaltung/freigaben`, `AWAITING_APPROVAL` zu `/freigabe-ausstehend`.
Konten mit beiden Rollen landen bei `/mandate` und sehen zusätzlich die Navigation
„Verwaltung“. Passt die Route nicht zu Schritt oder Rollen, wird umgeleitet. Die Navigation
zeigt nur Bereiche der vorhandenen Rollen; geschützt wird serverseitig.

`/freigabe-ausstehend` fragt beim Laden und beim Zurückkehren in den Tab `/api/auth/session`
ab; nach der Freigabe genügt Neuladen (Story 4, Szenario 3).

## Kontoanlage

- Code-Feld: `autocomplete="one-time-code"`, `autocapitalize="characters"`, `spellcheck="false"`,
  Einfügen erlaubt; Anzeige gruppiert, Bindestriche und Leerzeichen erlaubt.
- Fehlermeldung bei `INVITATION_REJECTED`: „Der Code ist nicht gültig. Bitte prüfen Sie die
  Eingabe oder wenden Sie sich an Ihren Administrator.“ – ohne Grund (FR-009).
- Bei `TOO_MANY_ATTEMPTS`: „Zu viele Versuche. Bitte warten Sie …“ mit Zeit aus `Retry-After`.
- Passwortseite: Benutzerkennung sichtbar und im versteckten Feld `username`
  (`autocomplete="username"`), damit Passwortmanager beides speichern; Hinweis, sie zu notieren.
- Restzeit der Frist (60 min) sichtbar; „Abbrechen“ ruft `DELETE /api/registration` auf und
  erklärt, dass der Code weiter gilt.
- Bei `REGISTRATION_EXPIRED`: Hinweis und zurück zu `/konto-anlegen`.
- Nach Abschluss: Seite `/freigabe-ausstehend`.

## Verwaltung

- **Erneute Anmeldung**: „Neuen Code erzeugen“, „Freischalten“ und „Rollen ändern“ verlangen
  wie `/konto` in 001 eine erneute Anmeldung mit beiden Faktoren (gilt 5 Minuten); „Ablehnen“
  und „Widerrufen“ nicht.
- **Code erzeugen**: Pflichtfeld „Vermerk“ (z. B. Name oder Bezirk, höchstens 60 Zeichen,
  `autocomplete="off"`). Der Code erscheint danach genau einmal in großer, gruppierter Schrift
  mit „Kopieren“ und Ablaufzeitpunkt sowie dem Hinweis, ihn persönlich oder telefonisch zu
  übergeben. Nach Verlassen der Anzeige ist er nicht mehr abrufbar.
- **Offene Codes**: Vermerk, erzeugt am/von, gültig bis, „Widerrufen“ mit Nachfrage.
- **Freigaben**: Benutzerkennung, angelegt am, Entscheidung bis, Vermerk des Codes. „Freischalten“
  und „Ablehnen“ jeweils mit Nachfrage, die Benutzerkennung und Folgen nennt (Ablehnung ist
  endgültig) und empfiehlt, die Benutzerkennung bei der Person zu erfragen.
- **Konten**: Benutzerkennung, Rollen (Kästchen Vertrauensperson, Administrator). Ändern verlangt
  eine erneute Anmeldung (wie `/konto` in 001) und eine Nachfrage mit den Folgen. Für das eigene
  Konto und für den letzten Administrator ist das Entfernen der Rolle Administrator nicht
  angeboten; der Server prüft beides unabhängig davon.
- **Ersteinrichtung**: Die Kontoanlage mit Einrichtungscode sieht aus wie mit Einladungscode; nach
  dem Abschluss führt sie direkt zu `/verwaltung/einladungen` mit dem Hinweis, einen zweiten
  Administrator zu ernennen.
- Leere Listen: Hinweis statt Tabelle.
- Fehler `NOT_PENDING`/`NOT_OPEN`: Liste neu laden und Hinweis, dass bereits entschieden wurde.
