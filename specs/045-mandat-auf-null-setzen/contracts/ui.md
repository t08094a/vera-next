# UI-Delta 045

- **Abschnitt „Kündigung“**: Schaltfläche „Auf 0,00 € setzen …“, wenn das Mandat aktiv ist, der Vertrag noch läuft, die Gesamtsumme über
  0,00 € liegt und keine 0-€-Version gilt. Bei offener Version stattdessen: „Zum Setzen auf 0,00 € zuerst die offene Version abschließen oder
  verwerfen.“ Danach der Eintrag „Auf 0,00 € gesetzt: ab TT.MM.JJJJ (Version n)“.
- **Dialog „Mandat auf 0,00 € setzen“**: Mandatsnummer, Name; „Gültig ab“ (vorbelegt mit dem frühesten Tag, Grenzen vom Server); Folgen:
  - „Ab dem TT.MM.JJJJ besteht kein Versicherungsschutz mehr.“ (hervorgehoben)
  - „Alle Positionen und Einzelwerte werden aus dem Mandat entfernt. Nimmt das Mitglied die Kündigung zurück, sind sie wieder da.“
  - „Der Versicherungsschein über 0,00 € ist auszudrucken und vom Mitglied zu unterschreiben.“
  - bis zum Stichtag: „Für {Jahr} ist kein Beitrag fällig (Stichtag TT.MM.JJJJ).“
  - danach: „Der Beitrag für {Jahr} ist trotzdem fällig: Die Version gilt erst nach dem Stichtag TT.MM.JJJJ.“
  - Schaltflächen „Abbrechen“ und „Auf 0,00 € setzen“. Fehler stehen im Dialog.
- **Versicherungsschein (Versionsleiste)**: „Auf 0,00 € gesetzt. Ab dem TT.MM.JJJJ besteht kein Versicherungsschutz mehr.“ Liegt der Tag in
  der Zukunft, bleibt der Hinweis, dass bis dahin die vorige Version gilt. „Versicherungsschein aktualisieren“ und „Versicherungsnehmer
  wechseln“ entfallen; Hinweis „Änderungen sind erst nach einer Rücknahme der Kündigung möglich.“
- **Kündigung zurücknehmen, Kündigung irrtümlich erfasst**: zusätzlich „Version n (0,00 €) wird aufgehoben. Version m gilt wieder ab
  TT.MM.JJJJ, mit allen Positionen. Der volle Beitrag ist wieder fällig.“
- **Rücknahme irrtümlich erfasst**: „Version n (0,00 €) gilt wieder ab TT.MM.JJJJ. Ab dann besteht kein Versicherungsschutz.“ oder „Version n
  bleibt aufgehoben, weil es schon eine spätere Version gibt. Das Mandat lässt sich erneut auf 0,00 € setzen.“
- **Versionen**: aufgehobene mit „aufgehoben am TT.MM.JJJJ (Rücknahme der Kündigung)“ oder „(Kündigung irrtümlich erfasst)“; auch auf der Seite der
  Version. Bezeichnung als Text, nicht nur als Farbe.
- **Versicherungsschein (PDF)**: Seite 1 „Ab dem TT.MM.JJJJ besteht kein Versicherungsschutz mehr.“
