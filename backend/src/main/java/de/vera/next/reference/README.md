# Modul `reference` (Referenzwerte, 014 US3)

VERA holt Orientierungswerte für die Erntewerte selbst ab und zeigt sie im Positionsformular an.
Die Werte werden nie in ein Mandat übernommen (FR-014, FR-020).

- **Erträge** (dt/ha) aus Destatis GENESIS-Online, Tabelle `41241-0001`, mit persönlichem Token
  aus `VERA_GENESIS_TOKEN` (nie im Repository, nie im Log); Schalter
  `VERA_REFERENCE_YIELDS_DOWNLOAD`. Lizenz: Datenlizenz Deutschland – Namensnennung – 2.0.
- **Preise** (€/dt netto) aus dem monatlichen LfL-Preistelegramm (PDF, nur Text, PDFBox mit
  Grenzen, ADR 0016); Schalter `VERA_REFERENCE_PRICES_DOWNLOAD`, standardmäßig aus, bis die
  schriftliche Einwilligung der LfL vorliegt (R-21).
- Zeitplan: täglich 06:15 Europe/Berlin an den Tagen 3 bis 10 eines Monats (research R9).
- Sammlungen: `reference_yields` (Stand je Kultur), `reference_price_issues` (Verlauf je
  Ausgabe), `reference_status` (letzter Versuch, Ergebnis, letzte Ablehnung je Quelle).
- Endpunkte: `GET /api/reference-values` (Vertrauenspersonen), `GET /api/admin/reference-values`
  (Administratoren, mit Status und Verlauf).
- Abhängigkeiten: `shared` (u. a. `DownloadMonitor`: Ergebnis jedes Abrufs, 035), `audit` (Sicherheitsereignisse `REFERENCE_VALUES_ADOPTED`,
  `REFERENCE_VALUES_REJECTED`).
- Veröffentlicht: `GrainPrices` mit den übernommenen Ausgaben (Monat, Tag der Übernahme, Preise für
  B-Weizen, Braugerste, Futtergerste und Körnermais). `mandate` vergleicht damit, ob ein Erntewert zu
  überprüfen ist (040, ADR 0035). Nur in der Webanwendung vorhanden; ohne Abruf ist die Liste leer.
