<!--
  ENTWURF – NICHT FREIGEGEBEN. Nicht ausliefern.
  Ergänzung der Datenschutzhinweise für die Seite „Zugang zurücksetzen“ (spec 003 FR-021,
  docs/operations/production-readiness.md P-16). Erstellt 2026-12-06 aus spec 003, data-model
  und research. Sie ergänzt die Hinweise zur Kontoanlage (002, allgemeiner Text und Hinweise zum
  Benutzerkonto) und wiederholt deren Angaben nicht. Stellen mit [ZU KLÄREN: …] entscheidet der
  Verantwortliche, bei Bedarf mit dem Datenschutzbeauftragten. Erst nach Freigabe den Text unten
  in frontend/src/features/reset/privacyNoticeReset.md an die Stelle des Platzhalters setzen.
-->

# Hinweise zum Zurücksetzen Ihres Zugangs

Diese Hinweise ergänzen unsere allgemeinen Datenschutzhinweise und die Hinweise zum
Benutzerkonto in VERA für den Fall, dass Sie Ihren Zugang mit einem Rücksetzcode neu
einrichten. Für Verantwortlichen, Datenschutzbeauftragten, Ihre Rechte und Ihr
Widerspruchsrecht gilt der allgemeine Text.

## Zweck und Rechtsgrundlage

Wir verarbeiten die unten genannten Daten, damit Sie nach dem Verlust Ihrer Zugangsdaten
wieder Zugang zu VERA erhalten, und um das Zurücksetzen vor Missbrauch zu schützen (z. B.
Abwehr automatisierter Rateversuche, Nachvollziehbarkeit, wer einen Rücksetzcode erzeugt hat).

Rechtsgrundlage ist [ZU KLÄREN: wie bei den Hinweisen zum Benutzerkonto, Art. 6 Abs. 1b oder 1f
DSGVO] für die Neueinrichtung sowie Art. 6 Abs. 1f DSGVO (berechtigtes Interesse an der
Sicherheit der Anwendung) für Sicherheitsereignisse, Quelladressen und Wartezeiten.

## Welche Daten wir verarbeiten

- **Benutzerkennung und Rücksetzcode**, die Sie eingeben. Den Rücksetzcode erzeugt ein
  Administrator auf Ihre Bitte und übergibt ihn Ihnen persönlich oder telefonisch. Wir
  speichern ihn nicht im Klartext, sondern nur in einer Form, aus der er sich nicht
  zurückgewinnen lässt. Er gilt 24 Stunden und nur einmal.
- **Neues Passwort, neuer Passkey und neue Ersatzcodes** wie bei der Kontoanlage (siehe
  Hinweise zum Benutzerkonto). Mit dem Abschluss werden Ihre bisherigen Passkeys und
  Ersatzcodes gelöscht.
- **Quelladresse (IP-Adresse) abgewiesener Versuche**: Wird eine Kombination aus
  Benutzerkennung und Rücksetzcode abgewiesen oder während einer Wartezeit eingegeben,
  speichern wir den Versuch mit Zeitpunkt und Quelladresse, ohne die eingegebenen Werte.
- **Sicherheitsereignisse zu Ihrem Konto**, z. B. Erzeugung, Widerruf und Einlösen des
  Rücksetzcodes und Abschluss der Neueinrichtung, jeweils mit Zeitpunkt, beteiligtem
  Administrator und Quelladresse – nie mit Passwörtern oder Codes.
- **Zeitpunkt der letzten Neueinrichtung** an Ihrem Konto. Sie sehen ihn selbst auf der Seite
  „Zugang verwalten“.

## Cookies

Beim Zurücksetzen setzt VERA nur technisch notwendige Cookies: Sitzung, Schutz vor gefälschten
Anfragen (CSRF) und eine zufällige Kennung zur Begrenzung von Fehlversuchen (24 Stunden), wie
bei der Kontoanlage.

## Empfänger

Administratoren sehen, dass für Ihr Konto ein Zurücksetzen aussteht und bis wann der
Rücksetzcode gültig ist. Ihre Zugangsdaten und den Rücksetzcode nach seiner Übergabe sehen sie
nicht. [ZU KLÄREN: Betreiber bzw. Cloud-Anbieter wie in den Hinweisen zum Benutzerkonto.]

## Speicherdauer

| Daten | Dauer |
|-------|-------|
| Angaben einer begonnenen, nicht abgeschlossenen Neueinrichtung (vorläufiges Passwort und vorläufiger Passkey) | höchstens 60 Minuten nach dem Einlösen des Codes bzw. 15 Minuten nach Ihrer letzten Eingabe |
| Abgewiesene Versuche ohne Bezug zu einem Konto, einschließlich Quelladresse | 1 Monat |
| Zähler für Wartezeiten nach Fehlversuchen | höchstens 24 Stunden nach dem letzten Versuch |
| Verwendete, widerrufene, ersetzte oder abgelaufene Rücksetzcodes (ohne den Code) | 2 Jahre |
| Sicherheitsereignisse zu Ihrem Konto | 2 Jahre |
| Zeitpunkt der letzten Neueinrichtung | bis zur nächsten Neueinrichtung bzw. solange Ihr Konto besteht |

## Pflicht zur Bereitstellung

Ohne Benutzerkennung, Rücksetzcode, neues Passwort und neuen Passkey ist eine Neueinrichtung
nicht möglich. Sie können stattdessen den Administrator bitten, den Rücksetzcode zu widerrufen;
dann gelten Ihre bisherigen Zugangsdaten wieder, sofern Sie sie noch haben.

## Automatisierte Entscheidungen

Wartezeiten nach Fehlversuchen und die Obergrenze für Versuche sind technische
Schutzmaßnahmen und keine Entscheidungen im Sinne von Artikel 22 DSGVO [ZU KLÄREN: Bewertung
durch Datenschutzbeauftragten, wie bei der Kontoanlage].

<!--
  Hinweis für die Freigabe: Sperre und Entsperren (Vermerk des Administrators, gelöscht beim
  Entsperren; letzter Sperrzeitraum am Konto) sind nicht Teil des Zurücksetzens. Sie gehören in
  die Hinweise zum Benutzerkonto (002-Entwurf, Abschnitt „Welche Daten wir verarbeiten“ und
  „Speicherdauer“). [ZU KLÄREN: dort ergänzen.]
-->
