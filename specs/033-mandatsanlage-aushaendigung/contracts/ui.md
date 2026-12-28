# Oberfläche 033

## Mandatsformular

- „Neues Mandat“: kein Abschnitt „Versicherungssummen“, kein „Unterlagen ausgehändigt am“.
- „Mandat bearbeiten“: Versicherungssummen wie bisher, ohne Hinweis „nur ein Betrag, keine Positionen“; kein
  „Unterlagen ausgehändigt am“.

## Mandatsseite

- Überschrift „Mandat 30001 – Max Mustermann“ bzw. „Mandat 30001 – Musterhof GbR“. Fenstertitel ohne Namen.
- „Unterlagen ausgehändigt am“ bleibt als Anzeige, sobald erfasst.

## Dialog „Version abschließen“, nur Version 1

- Pflichtfeld „Unterlagen ausgehändigt am“ (Datum, ohne Vorbelegung).
- Hinweis: „Nicht in der Zukunft und höchstens 20 Tage zurück. Nach dem Speichern lässt sich das Datum nur noch
  mit Begründung berichtigen.“ (20 = heute gültiger Wert, Text seit 039). Ist er nicht geladen, entfällt „und höchstens 20
  Tage zurück“.
- Fehler am Feld: „Bitte das Datum der Aushändigung eintragen.“, „Bitte ein gültiges Datum eintragen.“, „Das
  Datum darf nicht in der Zukunft und höchstens 20 Tage zurück liegen.“
- Bei einem Mandat aus dem Altsystem fehlt das Feld ohne weiteren Hinweis (FR-013).
- Ab Version 2 unverändert mit „Gültig ab“.

## Verwaltung „Aushändigung der Unterlagen“ (`/verwaltung/aushaendigung`)

Aufbau wie „Einzelstücke“ (019): Tabelle der Einträge mit „Gültig ab“ und „Höchstens Tage vor dem Abschluss“,
Zeile hinzufügen und entfernen, erster Eintrag fest ab 01.01.1900, letzte Änderung, Speichern mit erneuter
Anmeldung. Der Verlauf nennt „Aushändigung der Unterlagen“.
