# Research: Versionierung des Versicherungsscheins

## R1 Arbeitsstand im Mandat, abgeschlossene Versionen als Schnappschüsse

- **Decision**: Der verschlüsselte Inhalt des Mandats (`MandateContent`) bleibt der Arbeitsstand:
  bei offener Version der Entwurf, sonst gleich dem Stand der letzten abgeschlossenen Version plus
  aktuellen Stammdaten. Jede abgeschlossene Version wird als Schnappschuss des ganzen Inhalts
  (Versicherungsschein und Stammdaten zum Abschluss) mit Zusammenfassung in einer eigenen
  Sammlung `mandate_versions` gespeichert, verschlüsselt mit dem Datenschlüssel des Mandats. Die
  offene Version steht nur als Metadaten am Mandatsdokument (`openVersion`: Nummer, Beginn).
- **Rationale**: Die bestehenden Wege für Positionen, Gruppen, Räume, Gebäude und das
  Mandatsformular bleiben, sie bekommen nur eine Sperre (R3). Der Stand zu Beginn einer Version
  ist immer der letzte Schnappschuss; Netto-Vergleich, Zurücksetzen und Verwerfen lesen ihn.
- **Alternatives considered**: Entwurf getrennt vom Mandatsinhalt speichern (abgelehnt: jeder
  Weg müsste zwischen Entwurf und Inhalt unterscheiden); Versionen im Mandatsdokument (abgelehnt:
  Größe bei 200 Positionen × Versionen, und die Datenbankrolle könnte Unveränderlichkeit nicht
  erzwingen).

## R2 Unveränderlichkeit in der Datenbank

- **Decision**: Die Rolle der Anwendung darf in `mandate_versions` einfügen, lesen und löschen,
  aber nie ändern (deploy/mongodb/app-role.js); gelöscht wird nur auf dem Weg von Fehlanlage und
  Widerspruch (001 FR-067, FR-068; 020 FR-014). Ändern (Kürzung) und löschen (X+11) darf die Rolle
  des Löschprozesses (004). Verwerfen und Zurücksetzen berühren `mandate_versions` nicht. Eine
  Aufhebung (#94) wird später als eigener Eintrag gespeichert, nicht als Änderung (FR-006).
- **Rationale**: FR-006 und SC-002 werden auch bei einem Fehler in der Anwendung eingehalten
  (Konstitution I, Verteidigung in der Tiefe): Inhalt, Stammdaten-Stand und Zusammenfassung einer
  abgeschlossenen Version kann die Anwendung nicht verändern, nur mit dem Mandat löschen.

## R3 Sperre außerhalb einer offenen Version

- **Decision**: `MandateService.changeContent` (alle Wege für Positionen, Gruppen, Räume,
  Gebäude, Reihenfolge im Häuslichen Inventar, Fotos) verlangt `openVersion`; sonst `409
  VERSION_NOT_OPEN`. `PUT /api/mandates/{id}` teilt die Eingabe: Stammdaten werden immer
  übernommen; Felder des Versicherungsscheins (Name, öffentliche Bemerkung, Einzelwerte 5 bis 7,
  optierend, gewerblich) müssen ohne offene Version unverändert sein, sonst Feldfehler
  `VERSION_NOT_OPEN`. Archivierte Mandate bleiben wie bisher unveränderlich.
- **Rationale**: FR-003, FR-004; eine Stelle für alle Inhaltswege; keine stille Korrektur. Das
  „gültig ab“ des Mandats ist nur bei offener Version 1 änderbar (sonst `VERSION_NOT_OPEN` am Feld),
  weil es zum „gültig ab“ von Version 1 wird.

## R4 Netto-Vergleich und Zusammenfassung

- **Decision**: `VersionChanges.between(base, draft)` vergleicht zwei Inhalte: Positionen,
  Gruppen, Räume und Gebäude über ihre ID; je Position die Feldwerte aus `Position.putValues`
  (also dieselben Felder wie im Änderungsprotokoll, ohne Foto-ID und Sortierreihenfolge) mit alt
  und neu, die Gruppe als Name; Gruppen, Räume und Gebäude neu, umbenannt, entfernt; dazu
  Einzelwerte 5 bis 7, optierend, gewerblich, Name, öffentliche Bemerkung und Gesamtsumme. Basis
  ist der letzte Schnappschuss (bei V1 ein leerer Versicherungsschein). Was dazwischen geschah,
  zählt nicht (FR-007). Vorschau und gespeicherte Zusammenfassung nutzen dieselbe Funktion.
- **Rationale**: Netto per Definition, eine Rechenstelle, testbar mit dem Beispiel aus #54.

## R5 Historie

- **Decision**: Die Historie je Position, Gruppe, Raum und Gebäude wird aus den gespeicherten
  Zusammenfassungen aller abgeschlossenen Versionen abgeleitet (hinzugekommen, geändert bzw.
  umbenannt, entfernt; Version und Abschlussdatum). Bezeichnung entfernter Positionen aus der
  Zusammenfassung ihrer Entfernung.
- **Rationale**: Keine zweite Quelle; Zusammenfassungen sind unveränderlich (R2).

## R6 Wirksamer Stand für Beitrag, Export und Auswertungen (FR-018)

- **Decision**: `MandateService.effective(mandate, stichtag)` liefert den wirksamen Inhalt:
  Versicherungsschein aus dem Schnappschuss mit dem höchsten `validFrom` ≤ Stichtag
  (Europe/Berlin), Stammdaten aus dem aktuellen Inhalt; ohne solche Version keinen. Stichtag:
  Beitrag Tag der Erzeugung, Export Tag des Exports, Abschreibung heute. Beitragseinzug (`ContributionMandatesService`), Export (`MandateExportService`)
  und die Abschreibungswerte heute (`MandateDepreciation`) lesen nur ihn; Mandate ohne geltende
  Version (auch ohne abgeschlossene Version 1) fehlen in Beitragseinzug und Export für diesen
  Stichtag. Die Mandatsseite zeigt eine künftige abgeschlossene Version als „gilt ab …“.
- **Rationale**: FR-018; der Entwurf verändert nichts nach außen.

## R7 Abschluss, Verwerfen, Zurücksetzen

- **Decision**: Abschluss (`POST …/versions/open/close` mit Version des Mandats und „gültig ab“):
  prüft „gültig ab“ (FR-005, FR-019) und dass es Änderungen gibt (V1 immer), schreibt in einer
  Transaktion den Schnappschuss mit Zusammenfassung, Art, Gesamtsummen, entfernt `openVersion`,
  erhöht die Version des Mandats und protokolliert `VERSION_CLOSED`. Verwerfen (nur ab V2):
  ersetzt den Versicherungsschein im Inhalt durch den des letzten Schnappschusses, behält die
  Stammdaten, entfernt `openVersion`, protokolliert `VERSION_DISCARDED`. Zurücksetzen einer
  Position, Gruppe, eines Raums oder Gebäudes: übernimmt das Element aus dem letzten Schnappschuss
  (oder entfernt es, wenn es dort fehlt; Positionen einer entfernten Gruppe kommen mit ihr zurück),
  protokolliert `VERSION_ITEM_RESET`. Öffnen protokolliert `VERSION_OPENED`.
- **Rationale**: FR-010, FR-017; alle Schritte über `changeContent` bzw. dieselbe Versionsprüfung
  (`STALE_VERSION`).

## R8 Version 1 und Bestand

- **Decision**: Die Anlage setzt `openVersion` = 1. Beim Abschluss von V1 gilt „gültig ab“ des
  Mandats (kein eigenes Feld). Ein einmaliger, wiederholbarer Schritt beim Start
  (`VersionBootstrap`, `ApplicationReadyEvent`) legt für Mandate ohne Versionen und ohne
  `openVersion` eine abgeschlossene V1 aus dem aktuellen Inhalt an (Abschluss = Anlage). Seeder für
  E2E schließen V1 ab, wo Beitrag oder Export es brauchen.
- **Rationale**: Spec-Annahme „vorhandene Mandate erhalten V1“; keine Migration per Hand.

## R9 Aufbewahrung, Löschung, Export

- **Decision**: Kürzung (004, X+4): jeder Schnappschuss wird wie der Inhalt gekürzt
  (`withoutNotMandatory`), Einträge der Zusammenfassung zu nicht pflichtigen Feldern (öffentliche
  Bemerkung, Beschreibungen, Bemerkungen der Positionen) werden entfernt. Löschung (X+11, Fehlanlage,
  Widerspruch): Versionen des Mandats werden mitgelöscht. Export (005): je Mandat die
  abgeschlossenen Versionen mit Nummer, „gültig ab“, Abschluss, Art, Gesamtsumme neu und alt und
  der Zusammenfassung (beim Export für die Finanzbehörde nur Einträge aufbewahrungspflichtiger
  Felder); der Inhalt des Exports bleibt der wirksame Stand (R6). Exportversion bleibt 1 (nur neue Felder).
- **Rationale**: FR-014, FR-015. Vollexport: Mandate ohne abgeschlossene Version 1 mit ihrem
  Entwurf, gekennzeichnet (`entwurf: true`).

## R13 Sicherheit der Versionen (FR-021, FR-022)

- **Decision**: Schnappschuss und Zusammenfassung werden mit dem Datenschlüssel des Mandats
  verschlüsselt, mit `mandateId` und Versionsnummer als zugeordnete Daten (AEAD), wie der
  Mandatsinhalt mit seiner ID. Lesen einer Version, Zusammenfassung oder Historie schreibt einen
  Lesezugriff (ADR 0007); Öffnen, Abschließen, Verwerfen und Zurücksetzen zählen zur Änderungsgrenze
  (`UsageLimiter`, `MANDATE_CHANGE`). `toString()` von Version, Zusammenfassung und Antworten ist
  geschwärzt.
- **Rationale**: Bindung verhindert vertauschte Schnappschüsse; Lesezugriffe und Grenzen wie beim
  Mandat.

## R10 Einstellung „gültig ab“ in der Zukunft

- **Decision**: Höchstzahl Monate in die Zukunft (1 bis 36, Voreinstellung 12) als weiterer Wert
  des Dokuments `sum_limits` im Modul `organisation`, Seite „Prüfgrenzen“, Verlaufsfeld
  `VERSION_VALID_FROM_MONTHS`; veröffentlicht als `VersionRules.validFromMaxMonths()`.
- **Rationale**: FR-019; Memory-Regel „Grenzwerte in den Einstellungen“; bestehendes Muster.

## R11 Einzelstücke (019)

- **Decision**: „Erste Abschreibung zum“ wird im Formular mit dem 01.01. nach „gültig ab“ der
  offenen Version vorbelegt, solange das Datum noch nicht feststeht, mit dem 01.01. nach heute;
  bei V1 nach „gültig ab“ des Mandats (wie bisher).
- **Rationale**: Edge Case der Spec; die feste Bindung an „gültig ab“ einer Version kommt, wenn
  #70 das Abschreibungsdokument braucht.

## R12 Tests und Lieferung in Schritten

- **Decision**: Reihenfolge: Datenmodell und Sperre (US1, US2) → Zusammenfassung und Historie
  (US5, US3) → Zurücksetzen (US4). Backend: `VersionChangesTest` (Beispiel aus #54, Netto),
  `MandateVersionsIT` (Öffnen, Sperre, Abschluss, Verwerfen, Zurücksetzen, Unveränderlichkeit,
  Stammdaten-Stand), `DatabaseRoleIT` (kein Update/Delete in `mandate_versions`),
  `ContributionIT`/`MandateExportIT` (nur abgeschlossene Versionen), `ReduceIT`, `EraseIT`.
  Frontend: Versionsleiste, Abschluss-Dialog mit Vorschau, Versionsliste mit Historie,
  Zurücksetzen. E2E `us39-versionierung.spec.ts` (Konto `e2e.93`). Test-Helfer schließen V1 dort
  ab, wo Beitrag oder Export geprüft werden.
