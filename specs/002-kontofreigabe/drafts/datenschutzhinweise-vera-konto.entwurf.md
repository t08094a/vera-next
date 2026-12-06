<!--
  ENTWURF – NICHT FREIGEGEBEN. Nicht ausliefern.
  Ergänzung zu den Datenschutzhinweise (Stand 05.2018) für die Kontoanlage in VERA
  (spec 002 FR-025). Erstellt 2026-12-01 aus spec 001/002, data-model und research.
  Stellen mit [ZU KLÄREN: …] entscheidet der Verantwortliche, bei Bedarf mit dem
  Datenschutzbeauftragten. Erst nach Freigabe oberhalb des allgemeinen Textes in
  frontend/src/features/registration/privacyNotice.md einfügen (P-16).
-->

# Hinweise zum Benutzerkonto in VERA

Diese Hinweise ergänzen unsere allgemeinen Datenschutzhinweise (unten) für das Benutzerkonto,
das Sie als Vertrauensperson oder Administrator in der Anwendung VERA anlegen. Für
Verantwortlichen, Datenschutzbeauftragten, Ihre Rechte und Ihr Widerspruchsrecht gilt der
allgemeine Text.

## Zweck und Rechtsgrundlage

Wir verarbeiten die unten genannten Daten, um Ihnen einen gesicherten Zugang zu VERA
einzurichten und zu betreiben, damit Sie die Ihnen zugeordneten Versicherungsmandate verwalten
können, und um die Anwendung vor Missbrauch zu schützen (z. B. Abwehr automatisierter
Kontoanlagen, Nachvollziehbarkeit sicherheitsrelevanter Vorgänge).

Rechtsgrundlage ist [ZU KLÄREN: Art. 6 Abs. 1b DSGVO (Tätigkeit als Vertrauensperson für den
Verein) oder Art. 6 Abs. 1f DSGVO] für die Einrichtung und Nutzung des Kontos sowie
Art. 6 Abs. 1f DSGVO (berechtigtes Interesse an der Sicherheit der Anwendung) für
Sicherheitsprotokolle, Quelladressen und Schutz vor Missbrauch.

## Welche Daten wir verarbeiten

- **Einladungscode**: Den Code übergibt Ihnen der Administrator. Wir speichern ihn nicht im
  Klartext, sondern nur in einer Form, aus der er sich nicht zurückgewinnen lässt.
- **Vermerk des Administrators**: Bei der Erzeugung des Codes notiert der Administrator einen
  kurzen Hinweis auf Sie (z. B. Name oder Bezirk). Er ist nur für Administratoren sichtbar und
  wird gelöscht, sobald über Ihr Konto entschieden ist.
- **Benutzerkennung**: Sie wird vom System zufällig vergeben und enthält keinen Bezug zu Ihrem
  Namen.
- **Passwort**: Wir speichern es nur als nicht umkehrbaren Prüfwert. Zur Prüfung, ob ein
  Passwort aus bekannten Datenlecks stammt, senden wir die ersten fünf Zeichen eines
  Prüfwerts an den Dienst „Pwned Passwords“; Ihr Passwort, Ihre Benutzerkennung und Ihre
  Quelladresse werden dabei nicht übermittelt. [ZU KLÄREN: Hinweis auf Drittland
  (Anbieter mit Sitz außerhalb des EWR) aufnehmen?]
- **Passkey**: Gespeichert werden der öffentliche Schlüssel, ein Name, technische Merkmale und
  Zeitpunkte der Nutzung. Biometrische Daten verlassen Ihr Gerät nicht und werden von uns
  nicht verarbeitet.
- **Ersatzcodes**: nur als nicht umkehrbare Prüfwerte.
- **Sitzungen und Geräte**: Sitzungskennung, Zeitpunkte, Kennung Ihres Browsers (z. B. Typ und
  Version), Quelladresse (IP-Adresse) und eine zufällige Kennung für bekannte Geräte.
- **Sicherheitsereignisse**: z. B. Anmeldungen, Fehlversuche, Kontoanlage, Freigabe,
  Ablehnung, Rollenänderungen, jeweils mit Zeitpunkt, Benutzerkennung (sofern bekannt) und
  Quelladresse – nie mit Passwörtern oder Codes.
- **Kontostatus**: Rollen (Vertrauensperson, Administrator), Zeitpunkte von Anlage, Freigabe
  oder Ablehnung und der freigebende Administrator.
- **Sperre** (Ergänzung 003): Sperrt ein Administrator Ihr Konto, speichern wir den Zeitpunkt,
  den handelnden Administrator und einen kurzen Vermerk zum Grund, der nur Administratoren
  angezeigt wird und keine Angaben aus Mandaten enthält. Nach dem Entsperren bleiben nur der
  letzte Sperrzeitraum und der Zeitpunkt der letzten Neueinrichtung Ihres Zugangs; beides sehen
  Sie selbst auf der Seite „Zugang verwalten“.

## Cookies

VERA setzt nur technisch notwendige Cookies: Sitzung, Schutz vor gefälschten Anfragen (CSRF),
Kennung bekannter Geräte (bis 180 Tage nach der letzten Anmeldung) und während der
Kontoanlage eine zufällige Kennung zur Begrenzung von Fehlversuchen (24 Stunden). Sie dienen
nicht der Analyse oder Werbung.

## Empfänger

Innerhalb des Vereins sehen Administratoren Ihre Benutzerkennung, Rollen, Zeitpunkte von
Anlage und Entscheidung sowie den Vermerk; Zugangsdaten sehen sie nicht. Der Betrieb der
Anwendung erfolgt durch [ZU KLÄREN: Betreiber bzw. Cloud-Anbieter, Sitz und
Auftragsverarbeitungsvertrag].

## Speicherdauer

| Daten | Dauer |
|-------|-------|
| Angaben einer abgebrochenen oder nicht rechtzeitig abgeschlossenen Kontoanlage | höchstens 60 Minuten bzw. wenige Minuten nach Sitzungsende |
| Nicht freigeschaltetes Konto | wird nach 30 Tagen automatisch abgelehnt |
| Abgelehntes Konto | Zugangsdaten sofort gelöscht, übrige Angaben nach 1 Monat; danach bleibt nur die gesperrte Benutzerkennung ohne weitere Angaben |
| Sicherheitsereignisse zu Versuchen der Kontoanlage ohne Bezug zu einem Konto, einschließlich Quelladresse | 1 Monat |
| Sicherheitsereignisse zu Ihrem Konto | 2 Jahre |
| Zähler für Wartezeiten nach Fehlversuchen | höchstens 24 Stunden nach dem letzten Versuch |
| Bekannte Geräte | 180 Tage nach der letzten erfolgreichen Anmeldung |
| Verwendete, widerrufene oder abgelaufene Einladungscodes (ohne Code und Vermerk) | 2 Jahre |
| Vermerk und handelnder Administrator einer Sperre (Ergänzung 003) | bis zum Entsperren |
| Letzter Sperrzeitraum und Zeitpunkt der letzten Neueinrichtung (Ergänzung 003) | bis zum nächsten Entsperren bzw. zur nächsten Neueinrichtung |
| Freigeschaltetes Konto | für die Dauer Ihrer Tätigkeit [ZU KLÄREN: Löschung nach Ende der Tätigkeit; Regelung in einem eigenen Feature] |

## Pflicht zur Bereitstellung

Ohne Einladungscode, Passwort und Passkey kann kein Konto angelegt werden. Eine Pflicht, ein
Konto anzulegen, besteht nicht [ZU KLÄREN: zutreffend für Vertrauenspersonen?].

## Automatisierte Entscheidungen

Die automatische Ablehnung nach 30 Tagen ohne Freigabe und die Wartezeiten nach Fehlversuchen
sind technische Schutzmaßnahmen und keine Entscheidungen im Sinne von Artikel 22 DSGVO
[ZU KLÄREN: Bewertung durch Datenschutzbeauftragten].
