# ADR 0040: 0-€-Version an der Kündigung, Aufhebung als eigener Eintrag

**Status**: Angenommen (2026-12-29, mit Feature 045-mandat-auf-null-setzen; Grundlage research R1 bis R8, Issue #94).

## Kontext

Ein gekündigtes Mandat soll sich vorzeitig auf 0,00 € setzen lassen, ohne Beitrag, wenn das bis zum Stichtag geschieht. Nimmt das
Mitglied die Kündigung zurück, gilt rückwirkend die letzte Version mit allen Positionen. Abgeschlossene Versionen darf die Anwendung nicht
ändern (ADR 0020).

## Entscheidung

- **Ein Schritt statt einer offenen Version**: `ZeroVersions` schließt sofort eine Version ohne Positionen ab. Sie bleibt eine „Reduzierung“.
- **Die Nummer steht an der Kündigung** (`Termination.zeroVersion`). Ein Mandat steht genau dann auf 0,00 €, wenn die geltende Kündigung
  eine hat.
- **Die Aufhebung ist ein Eintrag am Mandat** (`liftedVersions`: Nummer, Zeitpunkt, Grund); die Version selbst ändert sich nicht.
- **Geltende Versionen liefert nur `MandateVersionStore` mit dem Mandat als Argument**; so lässt sich das Weglassen aufgehobener nicht
  vergessen.
- **Kein Beitrag** nur für ein Mandat, dessen Version am Bezugstag die 0-€-Version ist und dessen Summe am Stichtag 0,00 € ist oder fehlt.
  Es fehlt dann in Datei und Liste. Das gilt auch bei einer Kündigung des Erwerbers (Entscheidung Jochen, 2026-12-29).

## Folgen

- Keine neue Sammlung, keine Migration, keine neuen Rechte der Datenbankrolle.
- Wer Versionen für einen Stichtag oder als „letzte“ liest, übergibt das Mandat. Alle Versionen lesen nur Übersicht, einzelne Version,
  Dokument, Export, Kürzung, Schlüsselwechsel und Löschung.
- Der Aufräumlauf für Fotos schont die Fotos der vorigen Version, solange das Mandat auf 0,00 € gesetzt ist.
- Ein von Hand auf 0,00 € reduziertes Mandat steht weiter auf der Liste (009 FR-016).

## Verworfen

- **Eigene Versionsart**: stünde neben der aus den Summen abgeleiteten Art.
- **Aufhebung in der Version speichern**: widerspricht der Unveränderlichkeit.
- **Neue Version mit dem alten Inhalt**: gälte erst ab heute statt rückwirkend.
