# Research: Beitragsregel mit Stichtag für Reduzierungen (027)

## R1 – Bezugstag statt Wirtschaftsjahr in der Anfrage

**Entscheidung**: Vorschau und Datei bekommen `referenceDate` statt `fiscalYear`. Der Server leitet das
Wirtschaftsjahr mit `FiscalYear.containing(Beginn, Bezugstag)` ab. Zulässig ist der erste Tag des vorigen
Wirtschaftsjahres bis heute (Europe/Berlin). Die Seite sendet auch bei „Heute“ das Datum mit, das sie
vom Server bekommen hat.

**Begründung**: Nur ein Wert bestimmt Jahr, Prämiensatz, Stichtag und Stand; Jahr und Tag können sich
nicht widersprechen. Weil das Datum mitgeschickt wird, enthält die Datei auch über Mitternacht genau den
Stand der Vorschau. Fälligkeitstag und Formatversion prüft der Server weiter gegen den echten
Erzeugungstag.

**Verworfen**: `fiscalYear` und `referenceDate` zusammen (widersprüchliche Eingaben möglich). Ein
Schalter „TODAY“ in der Anfrage (Vorschau und Datei könnten verschiedene Tage meinen).

## R2 – Laufende Mandate an einem zurückliegenden Tag

**Entscheidung**: `ContributionMandates.forEachRunning` liest Mandate mit gespeichertem Status `ACTIVE`
oder `ARCHIVED`, ohne die Kennzeichen `restrictedAt` und `reducedAt`, deren `termination.endsOn` fehlt
oder am oder nach dem Bezugstag liegt. Der wirksame Status (`EffectiveStatus`) entscheidet nicht mehr.
Danach muss wie bisher eine abgeschlossene Version am Bezugstag gelten.

**Begründung**: Zum 31.12. gekündigte Mandate sind ab 01.01. archiviert (001 FR-065), liefen am 31.12.
aber noch. `status` und `termination.endsOn` stehen lesbar im Dokument und haben schon einen gemeinsamen
Index (`MandateIndexes`); Daten werden als `yyyy-MM-dd` gespeichert und lassen sich vergleichen. Mit
Bezugstag heute ändert sich nur ein Randfall: Ein heute wirksam ausgeschlossenes Mandat zählt noch, wie
es 009 für ein Vertragsende am Erzeugungstag vorsieht.

**Datenschutz**: 004 FR-002 bewahrt Bankverbindung, „gültig ab“ und Beendigung für den Einzug auf.
Einschränkung und Kürzung greifen frühestens ab X+4; im zulässigen Zeitraum kommen sie nicht vor und
werden trotzdem ausgeschlossen.

**Verworfen**: Stand vom 31.12. im Dezember speichern (zusätzliche Kopie von Mandatsdaten, 009 FR-020).

## R3 – Stand am Bezugstag und am Stichtag

**Entscheidung**: `MandateVersions` ermittelt beide Stände in einem Durchgang: abgeschlossene Versionen
einmal laden, je Tag die letzte mit „gültig ab“ am oder vor dem Tag wählen (reine Funktion
`ApplyingVersion.on`), Gesamtsumme aus dem entschlüsselten Schnappschuss. Gilt an beiden Tagen dieselbe
Version, wird nur einmal entschlüsselt. `RunningMandate` bekommt `sumAtCutoff` (oder `null`) und
`archived`. Das Maximum bildet das Modul `contribution` (`ContributionBasis`), denn es ist eine
Beitragsregel.

**Begründung**: Die Gesamtsumme steht zwar auch unverschlüsselt an der Version, ist dort aber nicht gegen
Veränderung in der Datenbank geschützt. Der Schnappschuss ist an Mandat und Versionsnummer gebunden (020
FR-021); für Geldbeträge zählt der geschützte Wert.

**Leistung**: 026 hat 5.000 Versionen in 1,8 s geladen und entschlüsselt (026 research R1). Hier sind es
höchstens zwei je Mandat. SC-005 (10 s) prüft `ContributionPreviewPerformanceTest`; bis dahin ist das
eine Annahme.

## R4 – Stichtag speichern und im Wirtschaftsjahr finden

**Entscheidung**: `ReductionCutoff(month, day oder null, DatedPeriod, note)`; `day = null` heißt „letzter
Tag des Monats“. Ein fester Tag muss in jedem Jahr existieren, sonst Feldfehler. `dateIn(FiscalYear)`
nimmt Tag und Monat im Kalenderjahr des Beginns und, falls das vor dem Beginn liegt, im Folgejahr.
Gespeichert wird im bestehenden Dokument `contribution_settings`; fehlt das Feld (bestehende
Installation), gilt die Voreinstellung: letzter Tag im Februar ab 01.01.2000 ohne Ende. Das ist der
früheste zulässige Tag der Einstellungen.

**Begründung**: Gleiches Muster wie Prämiensätze (Zeitraum, der den ersten Tag des Jahres enthält), damit
frühere Jahre ihren Stichtag behalten. Kein Umstellen gespeicherter Daten nötig.

**Verworfen**: Nur Tag und Monat ohne Zeitraum (eine Satzungsänderung würde rückwirkend auf das Vorjahr
wirken). 28.02. als fester Wert (falsch im Schaltjahr).

## R5 – Hinweis beim Abschluss ohne Kreis zwischen Modulen

**Entscheidung**: `mandate` veröffentlicht die Schnittstelle `ContributionCutoffs`; `contribution`
implementiert sie. Neuer lesender Endpunkt `GET
/api/mandates/{mandateId}/versions/open/contribution-floors` liefert je Wirtschaftsjahr, in das „gültig
ab“ fallen kann, Zeitraum, Stichtag und Stand am Stichtag. Der Dialog ruft ihn einmal beim Öffnen auf
und vergleicht beim Ändern des Datums selbst.

**Begründung**: `contribution` hängt von `mandate` ab; umgekehrt entstünde ein Kreis. Das Muster gibt es
schon (`identity.AccountContactSource`, implementiert in `trustedperson`). Ein Aufruf statt einem je
Datumsänderung hält das Lesezugriffsprotokoll (ADR 0007) klein, und der Hinweis reagiert sofort. Schlägt
der Aufruf fehl, bleibt der Dialog ohne Hinweis benutzbar (FR-014).

**Verworfen**: Stichtag nach `organisation` verschieben (gehört zu den Beitragseinstellungen, FR-006).
Angaben in jede Mandatsantwort (unnötig bei jedem Lesen).

## R6 – Liste der abweichenden Mandate und Druck

**Entscheidung**: Die Vorschau enthält `raised` mit Mandatsnummer, Name, beiden Summen, Beitrag und Art
der Zahlung. Die bestehende Liste bekommt `contributionBasis`. Es gibt je Liste einen Druckknopf; im
Dokument steht immer nur das Druckblatt der gewählten Liste.

**Begründung**: `print.css` druckt jedes vorhandene Druckblatt. Lägen beide im Dokument, kämen immer
beide Listen aus dem Drucker. Die Namen von Mandaten mit Lastschrift sind für die Rolle „Lastschrift“
nicht neu: Sie stehen in der Datei, die sie herunterlädt.

## R7 – Nachweis je Erzeugung

**Entscheidung**: `contribution_runs` speichert zusätzlich `referenceDate`, `cutoffDate`, `raisedCount`
und `archivedCount`. Das Sicherheitsereignis bekommt dieselben Angaben mit vier neuen erlaubten
Schlüsseln (Datum als `yyyyMMdd`, sonst Zahlen). Frühere Einträge ohne diese Felder zeigt die Seite mit
„Tag der Erzeugung“ als Bezugstag, denn so wurde damals gerechnet.

**Begründung**: Der Betrag lässt sich nur mit Bezugstag und Stichtag nachvollziehen. `contribution_runs`
hat keine Schemaprüfung und bleibt nur anfügbar; Datenbankrollen ändern sich nicht.

## R8 – Fehlerfälle

| Fall | Antwort |
|---|---|
| Bezugstag fehlt oder ist kein Datum | 422, Feld `referenceDate`, `REQUIRED` bzw. `INVALID` |
| Bezugstag außerhalb des Zeitraums | 422, Feld `referenceDate`, `OUT_OF_RANGE`; Ereignis über den abgewiesenen Versuch |
| kein Stichtag für das Wirtschaftsjahr | 409 `NO_REDUCTION_CUTOFF`, wie `NO_PREMIUM_RATE` |
| Ergebnis weicht von der Vorschau ab (FR-021) | 409 `PREVIEW_OUTDATED`; die Datei-Anfrage bringt Anzahl und Summen der Vorschau mit |
| Stichtag eines Jahres mit Datei geändert, ohne Bestätigung (FR-023) | 409 `CUTOFF_CHANGE_NOT_CONFIRMED` |
| Wiederherstellung läuft | 503 `RESTORE_IN_PROGRESS`; `RestoreFilter` deckt `/api/contribution` und `/api/mandates` schon ab |
| ein Mandat lässt sich nicht lesen | Abbruch ohne Datei, wie bisher (FR-022); ein unvollständiger Einzug wäre falsch |

## R9 – Tests mit Datum

**Entscheidung**: Alle Datumsregeln prüfen Unit- und Integrationstests mit `TestClock`. Der E2E-Test
`us31` wird erweitert statt verdoppelt, weil die Beitragseinstellungen für alle Tests gemeinsam gelten.
Was dort vom echten Datum abhängt (Reduzierung nach Ende Februar), berechnet der Test aus dem heutigen
Tag, damit er auch im Januar und Februar stimmt.

## Beobachtung ohne Änderung an der Regel

009 FR-004 und der Server erlauben 50 Prämiensätze, die Seite nur 20 (`MAX_RATES` in
`ContributionSettingsPage.tsx`). Weil Stichtage dieselbe Grenze bekommen, wird die Seite dabei für beide
auf 50 berichtigt.
