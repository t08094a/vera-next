# Research: Warnung nach Umstellung des Wirtschaftsjahres

## R1: Überschneidung bestimmen

- **Entscheidung**: Ein Wirtschaftsjahr hat immer zwölf Monate. Zwei Jahre überschneiden sich genau dann, wenn
  das frühere nach dem Beginn des Vorjahres und spätestens am letzten Tag des gewählten Jahres beginnt. Die
  Datenbank sucht nach diesem Bereich von `fiscalYearStart`.
- **Begründung**: Erster Tag und Länge reichen, also genügt das vorhandene Feld auch bei alten Einträgen. Das
  ISO-Datum sortiert als Text richtig, und der vorhandene Index passt. Der 29.02. ist als Beginn
  ausgeschlossen, darum gibt es keinen Sonderfall im Schaltjahr.
- **Verworfen**: letzten Tag zusätzlich speichern (Umstellung alter Einträge nötig); alle Einträge laden und in
  Java filtern (kein Vorteil).

## R2: Wo die Überschneidung zählt

- **Entscheidung**: Nur in Vorschau und Erzeugung. Die Tabelle „Erzeugte Dateien“ und die Rückfrage beim Ändern
  der Einstellungen suchen weiter nach dem genauen ersten Tag.
- **Begründung**: Die Tabelle nennt ein Jahr in der Überschrift; eine Datei für 2026 stünde sonst unter 2025/26
  und 2026/27. 027 FR-023 fragt nach Dateien des bisherigen Jahres, dafür ist der genaue Tag richtig. Der
  Schutz vor doppeltem Einzug hängt nicht daran: Wer danach eine Datei erzeugt, muss jede Überschneidung
  bestätigen (FR-001, FR-002).
- **Verworfen**: eine gemeinsame Abfrage für alle Stellen.

## R3: Text statt neuer Angabe in der Schnittstelle

- **Entscheidung**: Ein Text für beide Fälle. Der Code `REPEAT_NOT_CONFIRMED` und die Angaben je Datei bleiben.
- **Begründung**: Der Eintrag nennt Zeitpunkt, Person und Stand; damit ist die Datei erkennbar. Zwei
  Beschreibungen in `openapi.yaml` nennen noch „dasselbe Wirtschaftsjahr“. Sie werden mit #163 angepasst, damit
  nicht zwei Branches zugleich die Schnittstelle ändern.
- **Verworfen**: Wirtschaftsjahr je Datei ausgeben (Änderung der Schnittstelle für einen seltenen Fall).
