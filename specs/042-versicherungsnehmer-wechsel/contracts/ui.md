# UI-Delta 042

- **Mandatsseite**: „Versicherungsnehmer wechseln“ bei aktiven Mandaten mit abgeschlossener Version 1; bei offenem Wechsel „Wechsel
  ändern“ und „Wechsel zurücknehmen …“ (mit Nachfrage). Abschnitt „Wechsel des Versicherungsnehmers“ mit jedem Wechsel: Grund, Übergang,
  Kenntnis, bisheriger Versicherungsnehmer, Version, Aushändigung mit „Aushändigung berichtigen“, bei Hofübergabe „Kündigung durch den
  Erwerber möglich bis …“.
- **Seite `/mandate/:id/wechsel`**: Grund (Auswahl ohne Vorbelegung), „Übergang am“, bei Hofübergabe „Erwerber wusste davon seit“
  (optional), dann Versicherungsnehmer, Adresse, Einzugsermächtigung, Bankverbindung; alles leer, beim Ändern eines offenen Wechsels
  dessen Angaben. Hinweise: Das bisherige
  SEPA-Lastschriftmandat gilt nicht weiter; Erbengemeinschaft ins Feld Firma. Vor dem Verlassen mit Eingaben fragt die Seite nach.
- **Version abschließen**: Bei einem Wechsel zusätzlich „Unterlagen ausgehändigt am“ und der Hinweis „Wechsel des
  Versicherungsnehmers“. **Version verwerfen**: Die Nachfrage nennt, dass der Wechsel mit verworfen wird.
- **Kündigung**: Arten „regulär“, bei Hofübergabe innerhalb der Frist dazu „außerordentlich durch den Erwerber, mit sofortiger Wirkung“
  und „…, zum Ende des Jahres“. Nachfrage: Den vollen Jahresbeitrag zahlt der bisherige Versicherungsnehmer.
  Danach „Einzugsermächtigung widerrufen“ für dessen Ermächtigung.
- **Verwaltung → „Sonderkündigung“** (`/verwaltung/sonderkuendigung`): Frist in Monaten mit „gilt ab“, wie „Aushändigung“.
- **Versicherungsschein**: hinter der Art des Vertrages „, Wechsel des Versicherungsnehmers“.
