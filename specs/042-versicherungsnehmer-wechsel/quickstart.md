# Quickstart: Wechsel des Versicherungsnehmers

Voraussetzungen und Start wie in specs/001-mandatsverwaltung/quickstart.md.

1. Mandat mit Position, Foto, „Mitglied seit“ und Konto anlegen, Version 1 abschließen.
2. „Versicherungsnehmer wechseln“: Hofübergabe, Übergang gestern, neue Person mit anderem Konto speichern. Version 2 ist in Bearbeitung,
   Nummer, „Mitglied seit“, Position und Foto sind da.
3. Beitragseinzug (Rolle „Lastschrift“): Der bisherige zahlt noch.
4. „Wechsel zurücknehmen“: alle alten Angaben stehen wieder da. Wechsel erneut erfassen.
5. Version 2 ohne Datum der Aushändigung abschließen: abgewiesen; mit Datum: gelungen. Das PDF nennt den Wechsel, Version 1 zeigt den
   bisherigen. Kein Widerspruch mehr.
6. Beitragseinzug: Der neue zahlt, Referenz bleibt die Mandatsnummer, Unterschrift ist der Tag des Abschlusses.
7. Kündigung „durch den Erwerber, sofort“ mit Eingang heute. Beitragseinzug mit Bezugstag am Jahresende: Der bisherige zahlt.

Automatisch: `./gradlew -p backend check`, `cd frontend && npm run check`, E2E us62.
