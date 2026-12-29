# Research: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

Grundlage: Issue #94, Stand `main` 2026-12-29 (`8f995a6`): `MandateVersions`, `MandateTerminations`, `ContributionMandatesService`,
`MandateVersionStore`, `SearchMandates`, `ReviewCandidates`, `OrphanPhotoCleanup`, ADR 0020.

## R1 Wie die 0-€-Version entsteht

- **Decision**: ein Schritt über `MandateService.versionStep`, der sofort eine abgeschlossene Version mit der nächsten Nummer einfügt und deren
  Nummer als `zeroVersion` an der geltenden Kündigung speichert. Inhalt: aktueller Inhalt ohne Positionen, alle neun Summen 0.
- **Rationale**: Eine offene 0-€-Version ließe sich bearbeiten; dann wäre sie keine mehr. Transaktion, Tageszähler, Protokoll und Dokument
  gelten wie beim Abschluss. An der Kündigung hängt die Nummer, weil die Version nur mit ihr gilt.
- **Ausschluss danach**: Die neue Kündigung `NON_PAYMENT` übernimmt `zeroVersion`. So gilt immer: Das Mandat steht genau dann auf 0,00 €, wenn
  die geltende Kündigung eine `zeroVersion` hat.
- **Alternatives considered**: eigene Versionsart `ZERO`: verdeckt „Reduzierung“ und stünde neben der aus Summen abgeleiteten Art. Erkennen an
  Summe 0: trifft auch von Hand geleerte Mandate, die weiter auf der Liste stehen (009 FR-016).

## R2 Wie eine Version aufgehoben wird

- **Decision**: Liste `liftedVersions` am Mandat mit Nummer, Zeitpunkt und Grund. Die Version bleibt unverändert.
- **Rationale**: Die Anwendungsrolle darf Versionen nicht ändern (ADR 0020). Das Mandat wird ohnehin in derselben Transaktion geschrieben; keine
  neue Sammlung, keine neuen Rechte in Atlas. Die Klartextfelder verraten nur, was `status` und `pastTerminations` schon verraten.
- **Alternatives considered**: aus `pastTerminations` ableiten: scheitert bei „irrtümlich erfasst“, weil die Kündigung dann verschwindet.
  Neue Version mit dem alten Inhalt: gälte erst ab heute, das Issue verlangt rückwirkend ab dem alten „gültig ab“.

## R3 Wer nur geltende Versionen lesen darf

- **Decision**: `MandateVersionStore` bekommt für `latest`, `heads` und `lastClosings` das Mandat statt der Kennung und lässt aufgehobene weg;
  `MandateVersions` liest die Versionen für Stichtage nur über eine Methode, die aufgehobene weglässt. Alle Versionen lesen nur Übersicht,
  einzelne Version, Dokument, Export, Kürzung, Schlüsselwechsel und Löschung.
- **Rationale**: Ohne die Kennung allein kann ein Leser das Filtern nicht vergessen; der Compiler findet jeden Aufruf.
- **Nächste Nummer**: höchste Nummer aller Versionen plus 1, auch der aufgehobenen (eindeutiger Index).
- **Suche in einer aufgehobenen Version**: Sie hat keine Positionen, also keine Treffer.

## R4 Beitrag

- **Decision**: `ContributionMandatesService` gibt ein Mandat nicht weiter, wenn die Version am Bezugstag die `zeroVersion` ist und die Summe am
  Stichtag 0 ist oder fehlt. Liegt am Stichtag eine Summe über 0, bleibt alles wie bisher (027 FR-002).
- **Rationale**: Damit fehlt es in Datei, Vorschau und Liste zugleich, ohne Änderung am Modul `contribution`. Ein von Hand auf 0 reduziertes
  Mandat bleibt auf der Liste (009 FR-016).
- **Fehlt die Summe am Stichtag** (Vertrag begann erst danach), zählt nach 027 FR-003 nur der Bezugstag, also 0.
- **Kündigung des Erwerbers**: keine Sonderregel (Jochen, 2026-12-29; FR-012).

## R5 Wiederherstellen

- **Decision**: Rücknahme und „irrtümlich erfasst“ nehmen den Schnappschuss der letzten geltenden Version vor der 0-€-Version, setzen ihn mit
  `withCertificateOf` in den aktuellen Inhalt ein und übernehmen dessen Gesamtsummen. Fotos, die es nicht mehr gibt, entfallen wie beim
  Verwerfen. `changeTerminations` speichert Kündigungen, Inhalt und Aufhebung in einer Transaktion.
- **Rationale**: derselbe Weg wie „Version verwerfen“ (020 FR-017); Stammdaten bleiben. Weil bis dahin keine Version und kein Wechsel begonnen
  werden kann, ist die vorige Version eindeutig.
- **Rücknahme irrtümlich erfasst**: Ist keine Version offen und die aufgehobene die höchste, entfällt der Eintrag und der Inhalt der 0-€-Version
  steht wieder am Mandat. Sonst lebt die Kündigung ohne `zeroVersion` wieder auf.

## R6 Fotos

- **Decision**: Beim Setzen wird kein Foto gelöscht. `OrphanPhotoCleanup` zählt bei einem auf 0 gesetzten Mandat die Fotos der letzten geltenden
  Version davor als verwendet.
- **Rationale**: ohne diese Regel wären sie in der nächsten Nacht weg. Kürzung und Löschung (004) entfernen sie wie bisher.

## R7 Frist und Hinweise

- **Decision**: `GET …/zero-version` liefert frühesten und spätesten Tag und die Summen an den Stichtagen (027 FR-013). Der Dialog leitet daraus
  den Hinweis ab, der Server entscheidet beim Speichern erneut.
- **Rationale**: Ohne Stichtag (Einstellung nicht lesbar) gibt es keinen Hinweis, das Setzen geht trotzdem (027 FR-014).

## R8 Versicherungsschein

- **Decision**: Seite 1 trägt bei einer 0-€-Version den Satz „Ab dem TT.MM.JJJJ besteht kein Versicherungsschutz mehr.“ Die Art bleibt
  „Reduzierung“. Der Satz folgt aus Art und Summe (`DocumentInput.endsCover`), steht also auch auf einem von Hand auf 0,00 € reduzierten
  Schein, und teilt sich die Zeile mit „Alle Werte gerundet auf ganze Euro“.
- **Rationale**: Das Mitglied unterschreibt diese Seite. Das Dokument wird wie immer vor der Transaktion erzeugt und mit ihr gespeichert.
