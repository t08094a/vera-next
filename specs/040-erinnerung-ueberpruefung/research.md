# Research: Erinnerung an die Überprüfung der Versicherungssummen

## R1 Fälligkeit berechnen statt speichern

- **Decision**: Fälligkeiten werden bei jedem Abruf berechnet. Ohne Zeitplan und ohne gespeicherte Hinweise.
- **Rationale**: Frist, Preise und Versionen ändern sich unabhängig voneinander. Ein gespeicherter Hinweis könnte veralten und
  müsste gelöscht werden. Der Tag des Abschlusses (`closedAt`) und der Tag des Zurückstellens sind unverschlüsselt lesbar, der
  Grund „Frist“ braucht also kein Entschlüsseln.
- **Alternatives considered**: täglicher Lauf mit eigener Sammlung (neue Rechte, neue Löschfristen, kein Gewinn); Abfrage mit
  Aggregation über beide Sammlungen (schwerer zu prüfen, bei höchstens einigen hundert Mandaten je Person ohne Nutzen).

## R2 Beginn der Frist

- **Decision**: Späterer Tag aus Abschluss der letzten Version und letztem Zurückstellen, als Kalendertag in Europe/Berlin.
  Fällig ab `Tag.plusYears(n)`; `plusYears` macht aus dem 29.02. den 28.02. `n` ist nach einem Abschluss `years`, nach einem
  Zurückstellen `yearsAfterReview` (Entscheidung Jochen, 2026-12-28).
- **Rationale**: Eine Regel für beide Wege, eine Überprüfung nachzuweisen. Nur die Länge
  der Frist hängt davon ab, welcher Tag zählt.
- **Alternatives considered**: „gültig ab“ der Version (kann in der Zukunft liegen und sagt nicht, wann geprüft wurde).

## R3 Tag am Mandat, Vermerk im Änderungsprotokoll

- **Decision**: Neues Feld `sumsReviewedOn` am Mandat (unverschlüsselt, wie `documentsHandedOverOn`). Vorgang `SUMS_REVIEWED`
  mit `sumsReviewedOn` (alt, neu) und `sumsReviewNote` (Vermerk, mit dem Schlüssel des Mandats verschlüsselt). Gespeichert über
  den vorhandenen Weg für Änderungen (`replaceIfCurrent`, `TransactionRetries`).
- **Rationale**: Wie 039. Den Tag nur aus dem Änderungsprotokoll zu lesen, hieße, für jede Liste das Protokoll abzufragen; das
  Protokoll ist Nachweis, nicht Zustand. Jeder Konstruktor von `MandateDocument` verlangt das Feld, damit keine Stelle es beim
  Kopieren verliert (T-U4).
- **Alternatives considered**: Vermerk zusätzlich am Mandat (mehr personenbezogene Daten ohne Bedarf); eigene Sammlung (neue
  Rechte in Atlas).

## R4 Vergleich der Preise

- **Decision**: `reference` veröffentlicht `GrainPrices.issues()`: alle übernommenen Ausgaben mit Monat, Tag der Übernahme und
  Preisen der vier Getreidearten. `mandate` vergleicht die am Tag der letzten Überprüfung neueste übernommene Ausgabe mit der
  jetzt neuesten. Faktor „Getreide“: Mittelwert der Verhältnisse je Art, nur Arten in beiden Ausgaben. Faktor
  „Futterzukauf“: Futtergerste. Abweichung: Summe aus `Betrag × (Faktor − 1)` geteilt durch Versicherungssumme 1, auf sechs
  Stellen gerundet, dann mit der Schwelle verglichen.
- **Rationale**: Ein Mandat speichert die Getreideart nicht; ein Mittelwert der Verhältnisse gewichtet teure und billige Arten
  gleich. Das Runden auf sechs Stellen verhindert, dass genau 20 % an der letzten Stelle scheitern. Das Verhältnis statt des
  eingetragenen Preises, weil Mandate netto oder brutto rechnen und eigene Preise haben dürfen.
- **Alternatives considered**: eingetragenen Preis mit dem Referenzpreis vergleichen (meldet jede bewusst abweichende Angabe);
  Erträge einbeziehen (VERA speichert nur den neuesten Stand, 014); Erntevorräte und Sonderkulturen einbeziehen (keine Preise).

## R5 Nur entschlüsseln, was nötig ist

- **Decision**: Der Inhalt der letzten Version wird nur entschlüsselt, wenn einer der beiden Faktoren die Schwelle überhaupt
  erreicht: Die Abweichung der ganzen Summe kann nicht größer sein als die größte Abweichung eines Faktors. Ohne offene Version
  ist der Inhalt des Mandats die letzte Version (020), sonst wird deren Momentaufnahme gelesen.
- **Rationale**: Die Zahl auf „Meine Mandate“ wird bei jedem Öffnen abgerufen und kommt so meist ohne Entschlüsseln aus.
- **Alternatives considered**: `totalSum`-Felder der Version auswerten (enthalten nicht den Erntewert).

## R6 Schnitt der Klassen

- **Decision**: `ReviewCandidates` in `mandate/internal` ist wie `ListedMandates` die einzige Klasse mit Datenbank und
  Schlüssel. Regel und Rechnung (`DueCheck`, `HarvestDeviation`) und der Dienst liegen in `mandate/internal/review`. Die Beans
  gibt es nur in der Webanwendung (`@ConditionalOnWebApplication`), weil die Preise nur dort bereitstehen.
- **Rationale**: Rechnung ohne Datenbank testbar; keine Berührung mit `MandateVersions`, Kündigung und Dokumenten (#72, #83).

## R7 Einstellung

- **Decision**: Dokument `review_rules` in `organisation` mit Einträgen „ab Tag“, Aufbau wie `handover_rules` (033): Jahre nach einer
  Version und Jahre nach dem Zurückstellen je 1 bis 10, Abweichung 5 bis 100 %. Startwerte 5 Jahre,
  1 Jahr und 20 %. Es zählt der Eintrag, der heute gilt.
- **Rationale**: Gleiche Bedienung, gleiche Prüfung, kein neues Recht in Atlas. Auch die Ruhe von einem Jahr ist eine
  fachliche Frist und steht deshalb nicht im Code. Die Grenzen sind technische Grenzen gegen
  Vertipper: Unter 5 % meldete fast jede Preisausgabe jedes Mandat.
- **Alternatives considered**: Frist, die am Tag der Version galt (eine kürzere Frist wirkte dann erst Jahre später).

## R8 Protokoll und Grenzen

- **Decision**: Liste als `MANDATE_LIST_READ` mit den Kennungen der Seite und `scope` = `REVIEW_DUE`; Hinweis als
  `MANDATE_READ` über `MandateService.readOwn`. Die Zahl wird nicht protokolliert, zählt aber zur Grenze der Liste.
- **Rationale**: Kein neuer Ereignistyp, keine Änderung am Datenbankschema der Ereignisse. Die Zahl nennt kein Mandat; ein
  Eintrag bei jedem Öffnen von „Meine Mandate“ verdeckte die echten Lesezugriffe.

## R9 Architekturentscheidung

- **Decision**: ADR 0035 hält fest, dass `reference` Preise veröffentlicht und `mandate` davon abhängt.
- **Rationale**: 014 legte ausdrücklich fest, dass nichts veröffentlicht wird. Werte aus der fremden Quelle gelangen weiterhin nie
  in ein Mandat (014 FR-014, FR-020); sie lösen nur einen Hinweis aus.
- **Alternatives considered**: Vergleich im Frontend (Liste bräuchte alle Erntewerte im Browser, der Server könnte die Fälligkeit
  beim Zurückstellen nicht prüfen); umgekehrte Abhängigkeit über einen Port in `mandate` (`reference` kennt sonst keine Mandate).
