# Sicherheitsprüfung: Erntewert-Berechnung

**Feature**: 014-erntewert-berechnung · **Stand**: 2026-12-17 · **Grundlage**: Threat Model in
[plan.md](plan.md)

| # | Bedrohung | Umsetzung | Nachweis | Status |
|---|-----------|-----------|----------|--------|
| T-E1 | Manipulierter Betrag im Browser | Server rechnet den Betrag berechneter Fruchtarten selbst; `amount` der Anfrage wird dort ignoriert | `MandateHarvestIT` | erledigt |
| T-E2 | Falsche Beträge durch Rundung | `BigDecimal` bzw. `BigInt` in Cent, eine Rundung auf Cent, 50-€-Aufrundung nur bei optierend | `HarvestCalculationTest`, `PositionVatConversionTest`, `harvest.test.ts` | erledigt; Vergleich mit dem Altsystem (SC-001, T039) offen |
| T-E3 | Ungültige Eingaben je Fruchtart | Positivliste der Felder je Fruchtart, Format und Bereich, unbekannte Felder 400 | `HarvestValidationTest` | erledigt |
| T-E4 | Falsche Art unter Summe 1 oder Erntewert unter anderer Summe | 422 `KIND_NOT_ALLOWED` | `MandateHarvestIT` | erledigt |
| T-E5 | Bösartiges PDF | ≤ 5 MB, Kopf `%PDF-`, ≤ 10 Seiten, Speicher 32 MB nur im Hauptspeicher, nur Text; Abruf mit 60 s Zeitlimit; jeder Parserfehler wird Ablehnung `NOT_PDF`; PDFBox 3.0.8 (ADR 0016) mit Abhängigkeitsprüfung in CI | `PriceTelegramTest` | erledigt; Rest: kein eigenes Zeitlimit für das Auslesen selbst (läuft im geplanten Job, nicht in Anfragen) |
| T-E6 | Gefälschte oder veränderte Quelle | nur HTTPS zu festen Origins, keine Weiterleitungen, Pfad-Positivliste, Ausgabemonat aus Link und PDF müssen passen, Plausibilität je Zeile, ganze Ausgabe ablehnen, Werte nur Anzeige, Ereignis `REFERENCE_VALUES_REJECTED` | `LfLOverviewPageTest`, `PriceTelegramTest`, `ReferenceUpdateIT` | erledigt |
| T-E7 | Abfluss des GENESIS-Tokens | nur Umgebungsvariable `VERA_GENESIS_TOKEN`, nur im Header `username`, `toString` von Client und Einstellungen ohne Token, Fehler nur mit Klassenname im Log | `GenesisYieldsTest`, `ReferenceUpdateIT` | erledigt |
| T-E8 | Unbefugte Änderung der Spanne | wie 013: Administrator, erneute Anmeldung, Version, Verlauf `HARVEST_CLEARANCE_RANGE`, Ereignis | `SumLimitsIT`, `AuthorizationMatrixIT` | erledigt |
| T-E9 | Ausspähen des Abrufstands | Status und Verlauf nur für Administratoren; Vertrauenspersonen sehen nur den aktuellen Stand ohne Quelle-URL und Prüfsumme | `ReferenceValuesEndpointIT`, `AuthorizationMatrixIT` | erledigt |
| T-E10 | Nutzung der LfL-Daten ohne Einwilligung | Preisabruf standardmäßig aus, Quellenangabe mit Datenbasis | R-21, `docs/operations/maintenance.md` | offen bis zur Einwilligung der LfL |
| T-E11 | XSS über Fremdtexte | aus den Quellen werden nur Zahlen, Monat und Woche übernommen, keine Texte; Anzeige über React | `PriceTelegramTest`, `ReferenceValuesEndpointIT` | erledigt |

Neue Sammlungen `reference_yields`, `reference_price_issues`, `reference_status` ohne
Personendaten (Rolle `veraApp`: find, insert, update; `DatabaseRoleIT`). Ausgehende Verbindungen
neu zu `genesis.destatis.de` und `www.lfl.bayern.de`, beide nur bei eingeschaltetem Abruf.

## SC-001: Vergleich mit dem Altsystem (T039)

Am 2026-12-17 auf dem Rechner „buero“ nachgerechnet (nur gelesen, entschlüsselte Kopie danach
gelöscht): Sicherung vom 2026-11-22 mit 50 Mandaten, davon 10 mit berechneten Erntewerten,
18 Zeilen (Getreide 9, Futter 5, Stroh 2, Silomais 1, Hackfrüchte 1). Fläche × Ertrag × Preis
bzw. Menge × Preis, auf Cent gerundet: **18 von 18 stimmen centgenau** mit dem gespeicherten
Altwert überein. Alle Eingaben der Sicherung sind ganze Zahlen; Rundungsfälle mit Nachkommastellen
deckt nur `HarvestCalculationTest` ab.
