# ADR 0003: Anmeldung mit Passwort und Passkey, Maßstab ASVS Stufe 2

**Status**: Angenommen (Entscheidung des Auftraggebers, 2026-11-28)

## Kontext

Verlangt sind zwei Faktoren. Ein erster Entwurf nutzte TOTP; Stufe 3 von OWASP ASVS 5.0 hätte
unter anderem Hardware-Sicherheitsmodule und Speicherverschlüsselung verlangt und das
einfache Hosting erschwert.

## Entscheidung

- Maßstab ist ASVS 5.0 Stufe 2.
- Erster Faktor Passwort (mindestens 15 Zeichen), zweiter Faktor Passkey nach FIDO2,
  ersatzweise Ersatzcode.
- Synchronisierte Passkeys und Sicherheitsschlüssel sind zulässig.
- Ansteigende Wartezeiten statt Kontosperre.

## Folgen

- Der zweite Faktor ist phishing-resistent; Ersatzcodes sind es nicht.
- Jede Vertrauensperson braucht ein passkey-fähiges Gerät.
- Passkeys sind an den Hostnamen der Instanz gebunden.
- Eigene MongoDB-Speicherung für Passkeys nötig.
- Verworfen: TOTP; Passkey ohne Passwort; ASVS Stufe 3.

## Ergänzung (Feature 002)

Kontoanlage mit Einladungscode, Freigabe durch Administratoren, Rollenmenge und Ersteinrichtung:
[ADR 0008](0008-kontoanlage-mit-einladungscode-und-freigabe.md). Anmeldung, zweiter Faktor und
Wartezeiten gelten unverändert für alle Konten.

## Ergänzung (Feature 003)

Sperren, Entsperren und Zurücksetzen von Konten: [ADR 0009](0009-sperren-und-zuruecksetzen-von-konten.md).
Ein verlorener Zugang wird mit Benutzerkennung und Rücksetzcode neu eingerichtet; das
Zurücksetzen mit Startpasswort entfällt. Die Bereitstellung mit Startpasswort und die Status
`PENDING_PASSWORD` und `PENDING_MFA` bleiben nur für erfundene Testkonten der lokalen Entwicklung
und für Tests.
