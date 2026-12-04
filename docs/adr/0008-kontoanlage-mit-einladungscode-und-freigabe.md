# ADR 0008: Kontoanlage mit Einladungscode und Freigabe

**Status**: Angenommen (Feature 002-kontofreigabe; Grundlage research R1–R6, R15–R17)

## Kontext

Konten von Vertrauenspersonen entstanden bisher nur außerhalb der Anwendung mit Startpasswort.
Feature 002 lässt Vertrauenspersonen ihr Konto selbst anlegen, erschwert Massenanlagen durch
Bots und verlangt eine Freigabe durch einen Administrator, bevor das Konto Mandate bearbeiten
darf. Der erste Administrator einer neuen Instanz ist der Erste, der sich anmeldet; die
Übernahme einer frisch bereitgestellten Instanz muss dabei ausgeschlossen sein.

## Entscheidung

- Alles liegt im Modul `identity` (Pakete `internal.invitation`, `internal.registration`); kein
  neues Modul, keine neue Abhängigkeit.
- Einladungs- und Einrichtungscodes: 12 Zeichen aus 31 (rund 59 Bit), nur als HMAC-SHA-256 mit
  einem eigenen Schlüssel `VERA_INVITATION_KEY` gespeichert, der getrennt von der Datenbank
  liegt. Ohne Schlüssel startet die Anwendung nicht.
- Kontoanlage als eigener Anmeldeweg mit den Schritten `REGISTRATION_PASSWORD`,
  `REGISTRATION_PASSKEY`; während der Einrichtung ein vorläufiger Datensatz `REGISTERING`, den
  ein TTL-Index entfernt; Abschluss und Verbrauch des Codes in einer Transaktion.
- Neue Konten warten im Status `PENDING_APPROVAL` (Anmeldeschritt `AWAITING_APPROVAL`) ohne
  Zugriff auf Mandate; Freigabe und Ablehnung wirken mit der nächsten Anfrage.
- Rollen als Menge (`TRUSTED_PERSON`, `ADMINISTRATOR`); die Admin-Rolle gewährt keinen Zugriff
  auf Mandatsinhalte. Ersteinrichtung mit Einrichtungscode, den nur das Wartungswerkzeug auf der
  Konsole des Betreibers ausgibt; weitere Administratoren ernennen Administratoren.
- Missbrauchsschutz: Wartezeit je Browser plus Obergrenze von 100 falschen Codes je Stunde für
  die Instanz; während der Bremse keine Einzelereignisse, Meldung ab 10.000 Abweisungen.
- Erneute Anmeldung vor allem, was Zugang schafft (Code erzeugen, freischalten, Rollen ändern).

## Folgen

- Die Freigabe stützt sich auf die Rückfrage des Administrators; kein Vier-Augen-Prinzip
  (Risikoakzeptanz R-13, R-15). Ein verteilter Angriff kann die Kontoanlage bis zum Ende der
  Stunde sperren (R-14).
- Ein weiteres Geheimnis im Secret-Dienst; ohne es sind offene Codes wertlos, aber keine Daten
  verloren.
- Die Rollenmenge ersetzt das Feld `role` aus 001 (Migration beim Start).

## Verworfen

Kontoanlage ohne Code (Bots), Code an Person gebunden (zusätzliche Personendaten), einfacher Hash
der Codes (offline erratbar), Ausgabe des Einrichtungscodes im Anwendungslog (Geheimnis in Logs),
Zustand der Kontoanlage nur in der Sitzung (eigene Passkey-Speicherung nötig), eigenes Modul.
