# ADR 0037: Wechsel des Versicherungsnehmers im Mandatsinhalt

**Status**: Angenommen (2026-12-28, mit Feature 042-versicherungsnehmer-wechsel; Grundlage research R1 bis R7, Issue #83).

## Kontext

Name und Versicherungsumfang gehören zur Version, Anschrift und Bankverbindung nicht (ADR 0020). Beim Wechsel des
Versicherungsnehmers müssen aber alle Angaben zur Person zusammen wechseln, erst mit dem Abschluss der Version, und der Einzug muss
für jedes Jahr wissen, wer zahlt.

## Entscheidung

- **Der Wechsel ist ein Eintrag im verschlüsselten Mandatsinhalt** mit den letzten Angaben des bisherigen Versicherungsnehmers. Keine
  neue Sammlung, keine eigene Löschfrist.
- **Eine Stelle leitet den Stand ab** (`PolicyholderChanges`): wessen Angaben zu einer Version gehören und wer ein Wirtschaftsjahr
  zahlt. Der Einzug bekommt ein Objekt je Zahler.
- **Die Art der Version bleibt aus den Summen abgeleitet**; der Wechsel ist ein zusätzlicher Hinweis.
- **Die SEPA-Mandatsreferenz bleibt die Mandatsnummer** (Entscheidung Jochen), das Unterschriftsdatum ist das des Zahlers.
- **Zwei Kündigungsarten für den Erwerber**, keine mehr für den Todesfall.

## Folgen

- Wer aus dem aktuellen Inhalt einen früheren Stand zusammensetzt, ruft zuerst `asOfVersion` auf.
- Zwei Zahler nacheinander teilen sich eine Referenz. Verlangt eine Bank verschiedene, ändert sich nur `CollectionCalculator`.
- Die SEPA-Formulare (#72) drucken die Mandatsnummer als Referenz.

## Verworfen

- **Neues Mandat mit Verweis auf das alte**: verliert Nummer und Historie.
- **Eigene Sammlung für Versicherungsnehmer**: zweite Löschregel, neue Rechte, kein Nutzen bei einem Wechsel in Jahrzehnten.
