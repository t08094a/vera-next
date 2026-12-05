# ADR 0009: Sperren und Zurücksetzen von Konten

**Status**: Angenommen (Feature 003-kontoverwaltung; Grundlage research R2–R8, R14, R16)

## Kontext

Bisher konnte nur der Betreiber ein Konto unbrauchbar machen (Sitzungen beenden) und ein
verlorener Zugang ließ sich nur mit einem Startpasswort neu einrichten, das der Betreiber
kannte. Feature 003 lässt Administratoren Konten sperren, entsperren und zurücksetzen, ohne dass
sie je ein Passwort einer Vertrauensperson kennen und ohne Zugriff auf Mandatsinhalte.

## Entscheidung

- Alles liegt im Modul `identity` (neue Pakete `internal.administration`, `internal.reset`);
  kein neues Modul, keine neue Abhängigkeit. Das Wartungswerkzeug nutzt nur die veröffentlichte
  Schnittstelle `AccountAdministration`.
- Die Sperre ist ein eigenes Merkmal (`accounts.lock`) neben dem Status, kein Status. Entsperren
  stellt damit den Zustand vor der Sperre her, auch „Zurücksetzen ausstehend“. Der ungenutzte
  Status `DISABLED` entfällt; vorhandene Konten werden beim Start zu `ACTIVE` mit Sperre.
- Zurücksetzen erzeugt einen Rücksetzcode (Format und HMAC-Speicherung wie der Einladungscode,
  Sammlung `invitations` mit `kind = RESET`, an ein Konto gebunden, 24 Stunden) und setzt das
  Konto auf `RESET_PENDING`. Die alten Faktoren bleiben gespeichert, führen aber zu keiner
  Sitzung; erst der Abschluss ersetzt sie, ein Widerruf stellt sie wieder her.
- Die Neueinrichtung verlangt Benutzerkennung und Code, nutzt Wartezeiten, Obergrenze und
  Bausteine der Kontoanlage und arbeitet mit einem eigenen Faktor `FACTOR_RESET_CODE`, damit
  keine Prüfung auf `FACTOR_PASSWORD` versehentlich erfüllt wird. Das neue Passwort liegt bis
  zum Abschluss getrennt (`reset.pendingPasswordHash`), neue Passkeys tragen `pendingUntil`.
- Wer bei einem gesperrten oder zurückgesetzten Konto beide richtigen Faktoren eingibt, erfährt
  den Grund (`403 ACCOUNT_LOCKED` bzw. `RESET_PENDING`) ohne Sitzung; alle anderen erhalten die
  neutrale Antwort aus 001.
- Mindestens ein handlungsfähiger Administrator (freigeschaltet, nicht gesperrt, nicht
  `RESET_PENDING`) bleibt über den Zähler `invitation_counter/admins` in derselben Transaktion
  und eine Prüfung des Handelnden erhalten. Der Betreiber darf den letzten nur mit ausdrücklicher
  Bestätigung sperren.
- Alle Änderungen schreiben ihr Sicherheitsereignis in derselben Transaktion; ohne Ereignis kein
  Vorgang.
- Die Bereitstellung mit Startpasswort bleibt nur für erfundene Testkonten (`localDev`, Tests).

## Folgen

- Ein Administrator kann ein fremdes Konto über einen selbst eingelösten Rücksetzcode
  übernehmen; begrenzt durch erneute Anmeldung, Tagesgrenzen, Ereignisse und protokollierte
  Lesezugriffe (Risikoakzeptanz R-16, Spec FR-019).
- Die Anmeldung gesperrter Konten läuft bis zum zweiten Faktor; Anmeldeablauf und Wartezeiten aus
  001 bleiben dabei unverändert.
- Die Kontoseite zeigt den letzten Sperrzeitraum und die letzte Neueinrichtung; Vermerk und
  handelnder Administrator der Sperre werden beim Entsperren gelöscht.

## Verworfen

Status `LOCKED` mit gespeichertem Vorzustand (zwei Felder müssen zusammenpassen), Faktoren schon
beim Erzeugen des Codes löschen (kein verlustfreier Widerruf), Faktoren bis zum Abschluss gültig
lassen (Angreifer arbeitet weiter), eigene Sammlung für Rücksetzcodes (doppelte Logik), nur Code
ohne Benutzerkennung (abgefangener Code genügt), Vier-Augen-Prinzip (scheitert bei einem
Administrator, Entscheidung aus 002), Startpasswort (Administrator kennt ein Passwort).
