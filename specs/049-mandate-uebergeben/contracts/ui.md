# Contract: Oberfläche

## Mandatsliste (`/mandate`)

- Über der Liste, wenn Angebote warten: „Ihnen wird die Übergabe von Mandaten angeboten.“ (bei mehreren „Es warten 2 Übergaben auf Ihre
  Entscheidung.“) mit Verweis „Übergaben ansehen“. Lässt sich die Zahl nicht laden: „Ob Ihnen Mandate angeboten werden, konnte nicht geladen werden.“
- Neben „Neues Mandat“ der Verweis „Übergaben“.
- Am Mandat (`/mandate/:id`) der Verweis „Mandat übergeben“; er wählt dieses Mandat im Formular vor. Die Kennung steht im Zustand der
  Navigation, nicht in der Adresse.

## „Übergaben“ (`/mandate/uebergaben`)

- Hauptaktion „Mandate übergeben“ führt zum Formular
- „An mich“: je offenem Angebot ein Kasten mit Absender, Grund, Zeitpunkt, Anzahl und Mandatsnummern, „Annehmen“ und „Ablehnen“. Beides
  fragt nach. Annehmen: „Sie sind danach für diese Mandate zuständig und sehen alle Angaben.“
- „Von mir“: je offenem Angebot Empfänger, Grund, Zeitpunkt, Nummern und „Zurückziehen“
- „Abgeschlossen“: Tabelle mit Zeitpunkt, „von“, „an“, Grund, Stand, Nummern und den nicht übergegangenen mit Grund
- Angebot durch die Geschäftsstelle oder Verwaltung: „angeboten durch die Geschäftsstelle oder Verwaltung, weil das Konto
  gesperrt ist“

| Fall | Text |
|------|------|
| keine Übergaben | „Es gibt keine Übergaben.“ |
| angenommen | „Sie sind jetzt für 3 Mandate zuständig.“ |
| teilweise | dazu „Nicht übergegangen: 10042 (offene Version).“ |
| abgelehnt | „Die Übergabe ist abgelehnt.“ |
| zurückgezogen | „Die Übergabe ist zurückgezogen.“ |
| `TRANSFER_CLOSED` | „Über diese Übergabe ist inzwischen entschieden.“ und neu laden |
| `NOTHING_TRANSFERABLE` | „Keines der Mandate kann zurzeit übergehen. Die bisherige Vertrauensperson muss zuerst offene Versionen und offene Entwürfe klären.“ |
| `PERSON_NOT_LOCKED` | „Das Konto der bisherigen Vertrauensperson ist nicht mehr gesperrt. Sie muss die Mandate selbst übergeben.“ |

## Formular (`/mandate/uebergaben/neu`)

1. „Mandate“: Tabelle mit Kontrollkästchen, Nummer, Versicherungsnehmer, Status; „Alle wählen“, „Auswahl aufheben“, „3 von 12 gewählt“.
   Zeilen mit Hinderungsgrund sind gesperrt und nennen ihn mit Verweis auf das Mandat. „2 Mandate können noch nicht übergeben werden.“
   Mehr als 1.000 gewählt: „Bitte höchstens 1.000 Mandate auf einmal übergeben.“
2. „Neue Vertrauensperson“: Auswahl mit Name und Telefon
3. „Grund“: Auswahl
4. Hinweis: „Mit dem Mandat gehen alle Angaben über, auch interne Bemerkungen, Schreiben und Dokumente. Nach der Annahme haben Sie keinen
   Zugriff mehr.“
5. Erneute Anmeldung wie beim Beitragseinzug, dann „Übergabe anbieten“; danach zurück zu „Übergaben“ mit „Die Übergabe ist angeboten. Bis zur
   Annahme bleiben Sie zuständig.“

Ohne mögliche Empfänger: „Es gibt keine andere Vertrauensperson, die Mandate übernehmen kann.“ statt des Formulars. Ohne Mandate: „Sie haben keine
Mandate.“

## „Mandate bei Ausfall übergeben“ (`/geschaeftsstelle/uebergaben`, `/verwaltung/uebergaben`)

- Menü: Geschäftsführer „Übergaben bei Ausfall“ neben „Meldungen“; Administrator „Übergaben bei Ausfall“ in der Navigation der Verwaltung
- Erklärung: „Ist eine Vertrauensperson verstorben oder kann sie nicht mehr handeln, sperrt ein Administrator ihr Konto. Danach lassen sich ihre
  Mandate hier übergeben.“
- Auswahl der gesperrten Person mit Zahl ihrer Mandate, danach dasselbe Formular. Offene Versionen und Entwürfe sind Hinweise: „offene Version
  geht mit über“, „offener Entwurf wird gelöscht“. Gesperrt sind nur Mandate in einem offenen Angebot.
- Administrator ohne die Rolle „Geschäftsführer“: keine Spalte „Versicherungsnehmer“
- Liste der Übergaben mit Stand und „Zurückziehen“
- Niemand gesperrt: „Zurzeit gibt es kein gesperrtes Konto mit Mandaten.“

## Meldung „Übergabe“ (`/geschaeftsstelle`)

Liste: Art „Übergabe“, unter „Mandat“ die Anzahl („3 Mandate“), unter „Vertrauensperson“ die neue. Meldung: bisherige und neue Vertrauensperson, Grund,
Nummern; keine Rückfrage, kein Versicherungsschein.
