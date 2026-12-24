# ADR 0025: Entwürfe der Mandatsformulare auf dem Server

**Status**: Angenommen (2026-12-23, mit der Umsetzung von Feature 025-entwuerfe-sitzungsende;
Grundlage research R1 bis R11, Issue #64).

## Kontext

Eine Sitzung endet nach 15 Minuten ohne Eingabe und spätestens 8 Stunden nach der Anmeldung (001
FR-004). Bisher wechselte das Frontend dann zur Anmeldung, und ungespeicherte Eingaben gingen
verloren. Eingaben dürfen nicht verloren gehen (Jochen 2026-12-18), auf dem Endgerät dürfen aber
keine Mandatsdaten bleiben (001 FR-004, FR-032). Lokale Speicherung im Browser war deshalb
verworfen.

## Entscheidung

- **Entwurf auf dem Server**: Formulare mit Mandatsdaten (Mandat anlegen und bearbeiten, Gebäude,
  Position, Positionsgruppe) sichern ihre rohen Werte etwa 2 Sekunden nach der letzten Eingabe in
  der Sammlung `mandate_drafts` des Moduls `mandate`. Je Konto und Formularziel gibt es höchstens
  einen Entwurf; ein neues Objekt hat das Ziel „neu“. Nach dem Speichern eines neuen Objekts wird
  der Entwurf daran gebunden.
- **Verschlüsselung**: eigener Datenschlüssel je Entwurf, verschlüsselt mit dem Schlüssel der
  Organisation, Kontext `mandate_drafts` und Entwurfs-ID. Die Schlüsselpflege verschlüsselt auch
  die Entwürfe neu.
- **Prüfung**: Positivliste je Formular (`mandate/draft-fields.json`, vom Frontend mitgeprüft) mit
  Feldname, Typ und Höchstlänge; keine fachlichen Regeln; höchstens 80 Felder, 32 KB, 500 Entwürfe
  je Konto, 1.200 Sicherungen je Stunde. Eine abgewiesene Sicherung erzeugt höchstens ein
  Ereignis `INPUT_REJECTED` je Konto, Formular und Stunde.
- **Nur das eigene Konto**: jede Abfrage filtert nach dem Konto; fremd und nicht vorhanden ergeben
  dieselbe `404` und das Ereignis `DRAFT_NOT_ACCESSIBLE` ohne Werte.
- **Aufbewahrung wie das Mandat**: Entwürfe werden in derselben Transaktion gelöscht, in der ihr
  Mandat reduziert, eingeschränkt, gelöscht oder als Fehlanlage oder nach Widerspruch gelöscht
  wird. „Mandat archiviert“ und „Objekt gelöscht“ werden beim Lesen abgeleitet; dann lässt sich
  der Entwurf nur verwerfen. Kein Löschen nach Frist (Jochen 2026-12-18, 2026-12-23).
- **Kein gespeicherter Stand**: Entwürfe ändern kein Mandat und erscheinen weder im
  Änderungsprotokoll noch in Versionen, Dokumenten oder Exporten.
- **Rückkehr ins Formular**: Bei der Anmeldung stellt der Server fest, ob die vorige Sitzung ohne
  Abmelden endete (`lastLogoutAt` am Konto); `AuthState.previousSessionExpired`. Dann öffnet das
  Frontend das Formular des neuesten offenen Entwurfs seit der vorigen Anmeldung. Auf dem Gerät
  wird dafür nichts gespeichert; in der Adresse steht nur `?entwurf=<id>`.
- **Warnung**: `AuthState.sessionEndsAt` nennt die harte Grenze; 2 Minuten vor dem früheren Ende
  zeigt das Frontend eine Warnung, bei Inaktivität mit „Sitzung verlängern“, vor der harten Grenze
  ohne und mit sofortiger Sicherung aller offenen Formulare.

## Alternativen

- Verschlüsselter Entwurf in IndexedDB mit Schlüssel vom Server: nur im selben Browser, durch
  `Clear-Site-Data` gelöscht, zusätzlicher Abgleich nötig (Issue #64, verworfen).
- Datenschlüssel des Mandats für den Entwurf: gilt nicht für neue Mandate und koppelt die
  Schlüsselpflege an die Entwürfe.
- Typisierte Eingaben wie beim Speichern: halbe Eingaben (halbe IBAN, „12,“) wären nicht
  darstellbar.
- Eigenes Modul `draft`: bräuchte Ports und Ereignisse für Zugriff und jede Aufbewahrungsstufe.

## Folgen

- Neue Sammlung mit Rechten für App, Aufbewahrung und Wartung (`deploy/mongodb/*-role.js`).
- Sicherungen enthalten Entwürfe wie Mandate, bis sie ablaufen (001 R20).
- Das spätere Löschen von Konten muss die Entwürfe des Kontos mit löschen (FR-012).
- Die Auskunft für Mitglieder (#85) muss Entwürfe einbeziehen.
