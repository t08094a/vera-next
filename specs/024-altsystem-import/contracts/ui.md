# UI: Übernahme aus dem Altsystem

## Vertrauensperson: „Übernahme aus dem Altsystem“ (`/mandate/uebernahme`)

- Link „Aus dem Altsystem übernehmen“ auf „Meine Mandate“, nur wenn `GET /api/legacy-import/status`
  `enabled` meldet; sonst zeigt die Seite „Die Übernahme aus dem Altsystem ist derzeit nicht
  verfügbar.“
- Schritt 1: Datei wählen (`.zip` oder `.vera`), „Vorschau anzeigen“.
- Schritt 2: Tabelle je Datei: Mandatsnummer (oder „wird neu vergeben“), Name, Gesamtsumme,
  letzter Ausdruck, Positionen, Hinweise und Fehler; Auswahl je Zeile „übernehmen“,
  „überspringen“ oder „ersetzen“ nur wo zulässig; Datumsfeld „gültig ab“ bei Dateien ohne
  Ausdruck (Pflicht). Bei Dateien ohne gültige Mandatsnummer die Frage „Gibt es inzwischen eine
  zugewiesene Mandatsnummer?“ mit Eingabefeld oder der Wahl „Nein, neue Nummer vergeben“; nach
  der Eingabe prüft „Vorschau aktualisieren“ die Nummer wie eine Nummer aus der Datei. Abweichungen der Summe werden mit beiden Beträgen hervorgehoben.
  „Ausgewählte übernehmen“.
- Schritt 3: Ergebnis je Datei mit Link zum Mandat; Hinweis „Bitte prüfen Sie jedes Mandat und
  schließen Sie Version 1 ab.“
- Fehler und Hinweise am jeweiligen Eintrag (`aria-describedby`), Zusammenfassung oben mit Rolle
  `status`.

## Mandat

Positionen aus der Übernahme mit `importReview` tragen den Hinweis „Aus dem Altsystem übernommen –
bitte prüfen“, bis sie einmal gespeichert sind; zum Bestätigen ohne Änderung genügt „Bearbeiten“ und
„Speichern“.

## Administrator: Abschnitt „Import aus dem Altsystem“ (Seite „Organisation“)

Schalter an/aus mit erneuter Anmeldung, Hinweis „Im Betrieb ist kein Schlüssel hinterlegt“, wenn
`keyConfigured` falsch ist (Schalter gesperrt); letzte Änderung; Verlauf wie die übrigen
Einstellungen.
