# Contract: Oberfläche

## Menü

„Prüfen“ nach „Meldungen“ für „Geschäftsführer“ und „Schreibkraft“.

## „Versicherungsschein prüfen“ (`/pruefung`)

- „QR-Code“: Hinweis „Scannen Sie den QR-Code oben rechts auf dem Ausdruck mit einem Handscanner oder mit der Kamera.“, Feld „Inhalt des
  QR-Codes“ mit dem Cursor, „Prüfen“ (auch Eingabetaste), „Mit Kamera scannen“
- Kamera: Bild mit „Halten Sie den QR-Code vor die Kamera.“ und „Abbrechen“; nach einem Treffer verschwindet das Bild,
  nach einem fremden QR-Code steht „kein Prüfcode“ da, und die Kamera läuft weiter
- Ergebnis darüber, für Hilfsmittel angekündigt; ein neues ersetzt das alte, beim Start einer Prüfung verschwindet es
- „Prüfcode aus dem Altsystem“: „Gesamtsumme in Euro“ (`417.000` und `417000` gelten), „Anzahl der Positionen“, „Prüfcode“ (Leerzeichen
  gelten nicht), „Alten Prüfcode prüfen“; Hinweis „Anzahl und Prüfcode stehen in der Fußzeile des alten Ausdrucks, die Gesamtsumme auf
  Seite 1.“

| Fall | Text |
|------|------|
| echt | „Echt: VERA hat diesen Versicherungsschein ausgestellt.“, darunter Mandatsnummer, Versicherungsnehmer, Gesamtsumme, Anzahl der Positionen, Version, gültig ab, abgeschlossen am, dann „Bitte vergleichen Sie diese Angaben mit dem Ausdruck. Der QR-Code allein sagt nichts über den übrigen Text.“ |
| neuere Version | „Dieser Ausdruck ist nicht mehr aktuell. Inzwischen gilt Version 3.“ |
| aufgehoben | „Diese Version ist am TT.MM.JJJJ aufgehoben worden und gilt nicht mehr.“ |
| gekündigt | „Das Mandat ist gekündigt. Der Vertrag endet am TT.MM.JJJJ.“, bei vergangenem Tag „endete“ |
| nicht echt | „Nicht bestätigt: Zu diesem QR-Code gibt es in VERA keinen passenden Versicherungsschein. Er kann gefälscht sein, oder das Mandat ist inzwischen gelöscht.“ |
| kein Prüfcode | „Das ist kein Prüfcode von VERA. Bitte scannen Sie den QR-Code oben rechts auf dem Versicherungsschein.“ |
| alt, passt | „Prüfcode passt (altes Verfahren).“, dann „Er bestätigt nur Gesamtsumme und Anzahl der Positionen, nicht Mandatsnummer, Name und Datum. Er ist leichter zu fälschen als der QR-Code.“ |
| alt, passt nicht | „Prüfcode passt nicht (altes Verfahren). Bitte prüfen Sie Ihre Eingaben.“ |
| `LEGACY_CHECK_UNAVAILABLE` | „Prüfcodes aus dem Altsystem können hier nicht geprüft werden. Bitte wenden Sie sich an den Betreiber.“ |
| `CHECK_NOT_POSSIBLE` | „Dieser Versicherungsschein lässt sich derzeit nicht prüfen. Bitte versuchen Sie es später erneut.“ |
| 429 | „Zu viele Prüfungen. Bitte versuchen Sie es in 10 Minuten erneut.“ |
| Kamera verweigert | „Der Zugriff auf die Kamera ist nicht erlaubt. Bitte erlauben Sie ihn im Browser oder nutzen Sie das Eingabefeld.“ |
| keine Kamera | „Es ist keine Kamera verfügbar. Bitte nutzen Sie das Eingabefeld.“ |
| ohne Rolle | „Prüfcodes prüft nur die Geschäftsstelle.“, sonst nichts und kein Abruf |

## Eingaben und Fortschritt

Die Meldungen am Feld im Formular für alte Prüfcodes:

- „Bitte die Gesamtsumme in ganzen Euro angeben, zum Beispiel 417.000.“
- „Bitte die Anzahl der Positionen angeben, zum Beispiel 37.“
- „Bitte die 20 Zeichen des Prüfcodes angeben: Ziffern und die Buchstaben A bis F.“

Während einer Prüfung steht „Wird geprüft …“ an der Stelle des Ergebnisses. Bei jedem anderen Fehler:
„Die Prüfung hat nicht geklappt. Bitte versuchen Sie es erneut.“

## Anmeldung

Wartet eine Prüfung: „Melden Sie sich als Geschäftsstelle an, um den Versicherungsschein zu prüfen.“ Nach der Anmeldung öffnet sich
`/pruefung` und prüft.

## Versicherungsschein

QR-Code oben rechts, 22 mm breit, auf jeder Seite von „Versicherungsschein“ und „Inhalt“; das Probedokument zeigt einen ungültigen.
