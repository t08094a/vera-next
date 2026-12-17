# UI-Vertrag 013

## Hinweise am Feld (Formular und Detailseite)

Als Text unter dem Feld (`role="note"`), nicht nur farbig. Prozent mit einer Nachkommastelle,
Beträge in deutscher Schreibweise.

| Feld | Bedingung | Text |
|---|---|---|
| 5. Vorsorgeversicherung | > 20 % | „Über 20 %: Die Vorsorge beträgt 23,8 % der Gesamtsumme.“ |
| 6. Feuerwehrkosten | < 5.000 € | „In der Regel mindestens 5.000 €.“ |
| 7. Aufräumungs- und Rettungskosten | < 7,5 % | „In der Regel zwischen 7,5 % und 15,0 % (Höchstanteil); aktuell 5,2 % der Gesamtsumme.“ |
| 7. Aufräumungs- und Rettungskosten | gedeckelt (Formular) | „Gedeckelt auf 15,0 % der Gesamtsumme: Höchstbetrag 150.000,00 € eingesetzt.“ |
| 7. Aufräumungs- und Rettungskosten | über Höchstbetrag (Detailseite) | „Über dem Höchstbetrag von 150.000,00 € (15,0 %); beim nächsten Bearbeiten wird er eingesetzt.“ |
| 7. (Formular) | Anteil nicht geladen | „Höchstanteil der Aufräumungskosten nicht geladen; der Server prüft beim Speichern.“ |

Serverfehler `ABOVE_LIMIT`: „Höher als der erlaubte Höchstbetrag der Aufräumungs- und
Rettungskosten.“

## Vorsorge-Vorschlag (Formular)

Knopf „Vorsorge vorschlagen“ neben Feld 5; zeigt daneben „Vorschlag: 150.900,00 € (Gesamtsumme
1.001.000,00 €)“ und „Übernehmen“. Übernehmen setzt nur das Feld. Inaktiv, wenn die übrigen
Summen 0 € sind.

## Verwaltungsseite „Prüfgrenzen“ (`/verwaltung/pruefgrenzen`)

- Link „Prüfgrenzen“ in der Verwaltungsnavigation.
- Feste Grenzen als Text (Vorsorge 20 %, Feuerwehr 5.000 €, Aufräumung mindestens 7,5 %).
- Feld „Höchstanteil Aufräumungs- und Rettungskosten (%)“, Eingabe mit Komma oder Punkt,
  Hilfetext „1 bis 50, eine Nachkommastelle“; Knopf „Speichern“; letzte Änderung mit Name
  und Zeitpunkt.
- Fehler: `INVALID_FORMAT`/`OUT_OF_RANGE` am Feld, `STALE_VERSION` „Inzwischen geändert, bitte neu laden“,
  `REAUTHENTICATION_REQUIRED` wie auf der Seite „Umsatzsteuersätze“.
- Seite „Organisation“ zeigt im Verlauf „Höchstanteil Aufräumungskosten: vorher 15 %, nachher 12 %“.
