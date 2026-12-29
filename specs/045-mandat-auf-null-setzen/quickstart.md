# Quickstart: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

Voraussetzungen und Start wie in specs/001-mandatsverwaltung/quickstart.md.

1. Mandat mit zwei Positionen, Foto und Einzelwert anlegen, Version 1 abschließen. Im Abschnitt „Kündigung“ gibt es nichts zu setzen.
2. Kündigen, dann „Auf 0,00 € setzen …“. Der Dialog nennt Schutz, Positionen, Unterschrift und je nach Tag, ob der Beitrag entfällt.
3. Bestätigen: Version 2, Reduzierung, 0,00 €, keine Positionen. Das PDF nennt das Ende des Schutzes, Version 1 ist unverändert abrufbar.
4. „Versicherungsschein aktualisieren“ und „Versicherungsnehmer wechseln“ fehlen.
5. Beitragseinzug (Rolle „Lastschrift“) für ein Jahr, dessen Stichtag nach „gültig ab“ liegt: Das Mandat steht weder in der Vorschau noch auf der
   Liste. Für ein Jahr mit früherem Stichtag zahlt es voll.
6. Kündigung zurücknehmen: Positionen, Foto und Einzelwert sind wieder da, Version 2 steht als „aufgehoben“ in der Übersicht, der Einzug nennt
   wieder den vollen Beitrag.
7. „Rücknahme irrtümlich erfasst“: Version 2 gilt wieder.

Automatisch: `./gradlew -p backend check`, `cd frontend && npm run check`, E2E us65.
