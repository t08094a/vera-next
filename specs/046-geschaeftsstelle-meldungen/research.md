# Research: Meldungen an die Geschäftsstelle

## R1 Wie eine Meldung entsteht

**Entscheidung**: `mandate` veröffentlicht `VersionClosed`, `TerminationChanged` und `MandateRemoved` mit
`ApplicationEventPublisher` innerhalb der Transaktion, die die Änderung speichert. `office` hört synchron zu (`@EventListener`) und
schreibt in derselben Transaktion.

**Begründung**: Version und Meldung gibt es zusammen oder gar nicht (FR-005 bis FR-007). Wiederholt `TransactionRetries` nach einem
Schreibkonflikt, entsteht das Ereignis neu, die erste Meldung ist mit zurückgerollt. `mandate` hängt nicht von `office` ab.

**Verworfen**: Ereignis nach dem Commit (Meldung kann verloren gehen); Meldungen allein aus `mandate_versions` ableiten (Kündigung und
Löschung fehlen, der Bearbeitungsstand braucht trotzdem eine Sammlung); Aufruf von `office` aus `mandate` (Kreis).

## R2 Was eine Meldung speichert

**Entscheidung**: Kennung des Mandats, Nummer der Version, Art, Zeitpunkt, Stand mit Person und Zeitpunkt. Keine Namen und Summen.

**Begründung**: Mandatsinhalte bleiben verschlüsselt an einer Stelle. Kürzen, Einschränken und Löschen nach 004 wirken ohne Zutun von
`office`; der getrennte Löschlauf braucht keine Rechte auf die neue Sammlung.

**Folge**: Jede Zeile der Liste entschlüsselt den Schnappschuss ihrer Version. Bei 50 Zeilen je Seite ist das in SC-005 enthalten.

## R3 Lese-Schnittstelle von `mandate`

**Entscheidung**: `ReportedMandates` liefert `ReportedVersion` mit festen Feldern (FR-009, FR-010) und das PDF der ersten Seite. Sie
gibt nichts zu gelöschten und eingeschränkten Mandaten heraus. Den Lesezugriff protokolliert `office` vor der Ausgabe.

**Begründung**: Feste Felder statt `MandateContent` machen es unmöglich, versehentlich Positionen oder Bemerkungen auszugeben. Name
und Summen kommen aus dem Schnappschuss der Version, nicht aus dem heutigen Stand; nach einem Wechsel (042) stimmt so der Name.

**Verworfen**: `MandateVersions.get` öffnen (prüft die Zuständigkeit der Vertrauensperson und liefert den ganzen Inhalt).

## R4 Versicherungsschein ohne Inhalt

**Entscheidung**: Das gespeicherte PDF wird nach der Prüfung der Prüfsumme mit `OutputComposer` auf `OutputDocument.CERTIFICATE`
beschränkt. Nichts wird neu erzeugt oder gespeichert.

**Begründung**: derselbe Weg wie bei den Profilen (ADR 0033); die Seite ist genau die abgeschlossene. OpenPDF übernimmt nur Objekte der
kopierten Seite; ein Test sucht im Ergebnis nach Text des Inhalts.

## R5 Rollen

**Entscheidung**: `AccountRole.OFFICE_MANAGER` („Geschäftsführer“) und `AccountRole.OFFICE_CLERK` („Schreibkraft“). Lesen verlangt eine
von beiden, Ändern `OFFICE_MANAGER`. Beide stehen nicht in `SELF_GRANTABLE`; die vorhandene Prüfung in der Transaktion weist die
Vergabe an sich selbst ab (`OWN_ACCOUNT`-Regel aus 002).

**Begründung**: Jochens Antworten; keine neue Regel im Code. Mit „Administrator“ verbunden sieht ein Konto Versicherungsscheine, aber nur,
wenn ein zweiter Administrator zustimmt.

**Verworfen**: eine Rolle mit Merkmal „darf erledigen“ (zweites Rechtesystem neben den Rollen).

## R6 Bearbeitungsstand

**Entscheidung**: Öffnet ein Geschäftsführer eine Meldung, wird `NEW` bedingt zu `SEEN`; die Schreibkraft ändert nichts. „Erledigt“
setzt nur `SEEN` auf `DONE`, „Wieder öffnen“ `DONE` auf `SEEN`, jeweils als bedingte Änderung. Ist die Meldung schon erledigt,
antwortet der Server mit dem gespeicherten Stand. Ist sie `NEW`, etwa durch eine Antwort, weist er mit 409 `NOTICE_UNREAD` ab.

**Begründung**: Die erste Person zählt, ohne dass eine zweite einen Fehler sieht. Eine Antwort, die nach dem Öffnen eintrifft, kann nicht
ungelesen untergehen. Dass Öffnen den Stand ändert, gehört zum Protokollieren des Lesens und wiederholt sich nicht.

**Nachweis**: Jede Änderung steht als `OFFICE_NOTICE_CHANGED` in den Sicherheitsereignissen, die Meldung nennt nur die erste Person, die
sie gesehen, und die letzte, die sie erledigt hat.

## R7 Löschen

**Entscheidung**: Bei `MandateRemoved` entfernt `office` alle Meldungen des Mandats und legt eine `MANDATE_REMOVED` mit der
Mandatsnummer an, falls es welche gab. Erledigte Meldungen enden 731 Tage nach dem Erledigen durch einen TTL-Index; Wiederöffnen hebt
die Frist auf.

**Begründung**: Die Geschäftsstelle hat den Schein vielleicht schon abgelegt und muss vom Wegfall wissen. Die Nummer ist belegt und
nennt keine Person.

## R8 Änderungen der Kündigung

**Entscheidung**: `MandateService.storeTerminations` vergleicht Art, Eingang und Ende vorher und nachher. Entsteht oder ändert sich
eine Kündigung, heißt die Meldung `TERMINATED`, fällt sie weg, `TERMINATION_LIFTED`. Ein nur abgelegtes Schreiben meldet nichts.

**Begründung**: eine Stelle für Kündigung, Ausschluss, Rücknahme und „irrtümlich erfasst“. Die Meldung verweist auf die letzte
abgeschlossene Version, die gilt; ohne eine gibt es nichts zu melden. Eine mit der Kündigung aufgehobene Version über 0,00 € (045) zählt
dabei nicht. Ihre eigene Meldung bleibt und nennt beim Öffnen die Aufhebung, weil sie den Stand am Mandat (`liftedVersions`) liest.

## R9 Grenzen

**Entscheidung**: `OFFICE_READ` 600 je 10 Minuten (Liste, Zahl, Meldung, Versicherungsschein), `OFFICE_CHANGE` 500 je Tag,
`QUERY_ANSWER` 100 je Tag für die Vertrauensperson. Alle sind technische Schutzgrenzen und bleiben fest.

**Begründung**: Das Menü liest die Zahl bei jedem Seitenwechsel; 600 reichen für zügiges Arbeiten.

## R10 Rückfragen

**Entscheidung**: Eigene Sammlung `mandate_queries` im Modul `mandate`, Text und Antwort verschlüsselt mit dem Schlüssel des Mandats und an
die Kennung der Rückfrage gebunden, wie die Schreiben (030). `office` schreibt und liest über `OfficeQueries`, die Vertrauensperson
über `/api/mandates/{id}/queries`. Eine Antwort veröffentlicht `QueryAnswered`; `office` setzt die Meldung in derselben Transaktion
auf `NEW`.

**Begründung**: Freitext zu einem Mandat ist Mandatsinhalt. In `mandate` wirken Zuständigkeit, Kürzung, Löschung und Schlüsselwechsel
an der vorhandenen Stelle. `office` speichert weiterhin keine Inhalte (R2).

**Folge**: Bei der Kürzung nach 004 werden Rückfragen gelöscht, weil es für sie keine Aufbewahrungspflicht gibt. Der Löschlauf braucht
dafür Rechte auf die Sammlung.

**Verworfen**: Text in `office_notices` mit eigenem Schlüssel (zweiter Weg für Löschlauf und Schlüsselwechsel); Rückfrage als Feld im
Mandat (jede würde die Version des Mandats erhöhen und offene Formulare der Vertrauensperson abweisen).

## R11 Hinweis an die Vertrauensperson

**Entscheidung**: Ein Hinweis über der Mandatsliste nennt die Mandate mit offener Rückfrage und verweist auf sie, wie der Hinweis aus
040. Kein eigener Menüpunkt.

**Begründung**: Die Liste ist ihre Startseite; ein Menüpunkt für einen seltenen Fall würde das Menü verbreitern.

## R12 Ende einer Rückfrage

**Entscheidung**: Erledigen schließt eine offene Rückfrage (`CLOSED`) und setzt allen der Meldung dasselbe Ablaufdatum wie der Meldung;
Wiederöffnen hebt das Ablaufdatum auf, öffnet die geschlossene Rückfrage aber nicht.

**Begründung**: Kein Zurückziehen als eigene Aktion; wer noch eine Antwort braucht, fragt neu.
