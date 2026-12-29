# Research: Wechsel des Versicherungsnehmers

Grundlage: Issue #83, Stand `main` 2026-12-28 (`7f7376a`): `MandateContent.withCertificateOf`, `MandateVersions`,
`ContributionMandatesService`, `MandateTerminations`, `HandoverCorrections`, `RetentionFields`, `ExportFormat`.

## R1 Wo der Wechsel gespeichert wird

- **Decision**: Liste `policyholderChanges` im verschlüsselten `MandateContent`. Jeder Eintrag trägt die Nummer seiner Version und
  unter `previous` Name, Kontakt, Anschrift, Einzugsermächtigung und Konto des bisherigen, wie sie beim ersten Speichern waren.
- **Rationale**: Anschrift und Konto ändern sich ohne Version; der letzte Schnappschuss kann also veraltet sein, der Eintrag nicht.
  Verschlüsselung, Protokoll, Kürzung, Schlüsselwechsel und Löschung gelten ohne eigenen Code. Grund und Todestag stehen nie im
  Klartext.
- **Alternatives considered**: Eigene Sammlung: neue Rechte und eine zweite Löschregel. Nur Schnappschüsse nutzen: falsches Konto,
  wenn es sich nach dem Abschluss geändert hat.

## R2 Wessen Angaben zu einer Version gehören

- **Decision**: `MandateContent.asOfVersion(n)`: Gibt es Wechsel mit einer Version nach n, gelten die Angaben unter `previous` des
  frühesten davon; diese und spätere Einträge entfallen. `effective`, `latestState` und `discard` rufen das vor
  `withCertificateOf` auf.
- **Rationale**: `withCertificateOf` nimmt sonst Anschrift und Konto des neuen und den Namen des bisherigen. Ein offener Wechsel hat
  immer eine Nummer nach der letzten abgeschlossenen Version und fällt damit von selbst heraus.

## R3 Wer zahlt

- **Decision**: `PolicyholderChanges.payer(content, open, yearEnd, termination)` geht die Einträge der Reihe nach durch. Beim
  ersten, der noch offen ist, dessen Übergang nach `yearEnd` liegt oder der als letzter durch eine Kündigung des Erwerbers beendet
  ist, zahlt `previous`; sonst der heutige. Das Ergebnis `Payer` enthält Name, Anschrift, Konto und die Versionen, aus denen `MandateVersions.payerState` Name und
  Unterschriftsdatum nimmt.
- **Rationale**: Ein Objekt für alle Angaben schließt Mischungen aus (SC-003). Die Summen kommen weiter aus den Versionen (027).
- **Schnittstelle**: `ContributionMandates.forEachRunning` bekommt statt Bezugstag und Stichtag ein `CollectionPeriod` mit
  Bezugstag, Stichtag, erstem und letztem Tag des Wirtschaftsjahres.
- **Ende vor dem Bezugstag** (FR-015): Die Abfrage nimmt zusätzlich Mandate mit Kündigung des Erwerbers und Ende ab dem ersten Tag des
  Jahres; ihr Bezugstag ist dann das Vertragsende.

## R4 Mandatsreferenz und Unterschrift

- **Decision**: Die Referenz bleibt für jeden Versicherungsnehmer die Mandatsnummer (Jochen, 2026-12-28). Unterschriftsdatum ist für den
  ersten „gültig ab“ (009), danach der Tag, an dem die
  Version mit dem Wechsel abgeschlossen wurde.
- **Rationale**: Der neue Zahler erteilt ein eigenes SEPA-Lastschriftmandat mit eigenem Datum. „Gültig ab“ der Version kann in der
  Zukunft liegen, der Abschluss nicht. Eine Referenz für das ganze Mandat bleibt einfach zu finden.
- **Alternatives considered**: Referenz mit Zusatz (`10001-2`), weil Referenz und Gläubiger-ID zusammen ein SEPA-Lastschriftmandat
  kennzeichnen: empfohlen, von Jochen nicht gewählt. Tag der Aushändigung: ließe sich nachträglich berichtigen, ein schon benutztes
  Unterschriftsdatum darf sich nicht ändern.

## R5 Kündigungsarten

- **Decision**: `ACQUIRER_IMMEDIATE` und `ACQUIRER_YEAR_END` statt `DEATH`. Die Frist berechnet `AcquirerTerminations` aus dem letzten
  Wechsel und `organisation.AcquirerTerminationRules`; `TerminationRules` bleibt ohne Datenbank und bekommt den erlaubten Zeitraum.
- **Rationale**: Zwei Arten brauchen kein weiteres Feld in Datenbank, Schnittstelle, Protokoll und Export.
- **Bestand**: Gespeichertes `DEATH` wird beim Lesen zu `ORDINARY`; `endsOn` ist gespeichert und bleibt. Kein Echtbetrieb, deshalb
  keine Migration. Ohne diese Zeile wäre ein solches Testmandat unlesbar und hielte den ganzen Einzug an.

## R6 Hinweis an der Version

- **Decision**: `VersionChanges` ergänzt `values` um `policyholderChange.reason`, `.effectiveOn` und `.knownOn`, wenn der Entwurf einen
  Wechsel hat, den die Basis nicht hat. `VersionKind` bleibt aus den Summen abgeleitet. Der Hinweis folgt aus dem Eintrag `reason`.
- **Rationale**: Zusammenfassung, leere Version, Kürzung und Export arbeiten schon mit `values`. Eine eigene Art würde Erhöhung oder
  Reduzierung verdecken und stünde im Klartext in der Datenbank.

## R7 Aushändigung

- **Decision**: Das Datum steht am Eintrag des Wechsels; `documentsHandedOverOn` am Mandat bleibt die erste Aushändigung. Regel und
  Berichtigung sind dieselben, mit `versionNumber` als Auswahl (ohne Angabe 1).
- **Rationale**: Die Widerspruchsfrist hängt weiter nur am ersten Datum und endet mit dem Wechsel.

## R8 Oberfläche

- **Decision**: eigene Seite `/mandate/:id/wechsel` statt eines Dialogs, mit den Feldern des Mandatsformulars; keine Entwürfe.
- **Rationale**: Bis zu 15 Felder sind auf dem Handy in einem Dialog nicht bedienbar. Entwürfe (025) bräuchten ein neues Formularziel.
