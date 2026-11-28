# ADR 0001: Das Änderungsprotokoll ist ein geschützter Fachdatenbestand

**Status**: Angenommen (Entscheidung des Auftraggebers, 2026-11-27)

## Kontext

Die Spezifikation 001 verlangt, jede Anlage, Änderung und Archivierung eines Mandats mit den
geänderten Werten zu protokollieren. Constitution I verbietet sensible Daten in Logs.

## Entscheidung

Das Änderungsprotokoll gilt nicht als Log im Sinne von Constitution I, sondern als
Fachdatenbestand. Es speichert alte und neue Werte vollständig, mit diesen Auflagen:

- gleiche anwendungsseitige Verschlüsselung wie die Mandate,
- für die Anwendung nur Einfügen und Lesen (Datenbankrolle),
- keine Oberfläche und keine API, auch nicht für Administratoren,
- strikt getrennt von technischen Logs und Sicherheitsereignissen, die keine sensiblen Werte
  enthalten.

## Folgen

- Änderungen sind lückenlos nachvollziehbar.
- Sensible Daten liegen zusätzlich in historischer Form vor und werden nie gelöscht.
  Aufbewahrungsfristen und Löschansprüche nach DSGVO sind vor dem Produktivbetrieb zu klären.
- Eine spätere Auswertung braucht ein eigenes Feature mit eigener Berechtigung.
- Verworfen: maskierte Werte (nur teilweise nachvollziehbar); nur Feldnamen (widerspricht der
  Anforderung).
