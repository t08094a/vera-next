# ASVS 5.0 Stufe 2: Erntewert-Berechnung

| Anforderung | Umsetzung | Nachweis |
|---|---|---|
| V1.5 / V5.2 Verarbeitung nicht vertrauenswürdiger Dateien | PDF: ≤ 5 MB, `%PDF-` am Anfang, ≤ 10 Seiten, Speicherlimit, Zeitlimit, nur Text; CSV von GENESIS: ≤ 2 MB, Spalten nach Positivliste | `PriceTelegramTest`, `GenesisYieldsTest` |
| V2.2 Eingaben am Server geprüft | Erntewert-Angaben nach Positivliste je Fruchtart, Format, Bereich; Spanne nach Format und Bereich | `HarvestValidationTest`, `SumLimitsIT` |
| V2.3 Geschäftslogik nicht im Client umgehbar | Betrag rechnet der Server; Art je Summe am Server erzwungen | `MandateHarvestIT` |
| V8.2 Autorisierung je Funktion | Referenzwerte lesen: Vertrauensperson/Administrator; Status und Historie: nur Administrator; Spanne ändern: nur Administrator | `AuthorizationMatrixIT` |
| V8.3 sensible Verwaltungsfunktion mit erneuter Anmeldung | Spanne wie Höchstanteil (≤ 5 min) | `SumLimitsIT` |
| V12.3 ausgehende Verbindungen | nur HTTPS zu `genesis.destatis.de`, `www.lfl.bayern.de`, keine Weiterleitungen, Zeitlimits, Größenlimits; Ziel-URLs nur aus Positivliste (kein SSRF über die Übersichtsseite) | `LfLOverviewPageTest`, `ReferenceUpdateIT` |
| V13.3 Geheimnisse | `VERA_GENESIS_TOKEN` nur aus der Umgebung, nie protokolliert | `GenesisYieldsTest`, Review |
| V15.2 Abhängigkeiten | PDFBox feste Version, Prüfsumme in `verification-metadata.xml`, Abhängigkeitsprüfung im SAST-Job | CI |
| V16.2/V16.3 Protokoll | Sicherheitsereignisse `REFERENCE_VALUES_ADOPTED` (mit SHA-256) und `REFERENCE_VALUES_REJECTED`; Verlauf der Spanne; Änderungsprotokoll der Erntewert-Angaben | `ReferenceUpdateIT`, `MandateHarvestIT` |
| V15.4 Nebenläufigkeit | Version bei `sum_limits`; eine Ausgabe nur einmal übernommen (eindeutiger Schlüssel) | `SumLimitsIT`, `ReferenceUpdateIT` |
