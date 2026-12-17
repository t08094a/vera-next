# ASVS 5.0 Stufe 2: Prüfgrenzen der Einzelwerte

| Anforderung | Umsetzung | Nachweis |
|---|---|---|
| V2.2 Eingaben am Server geprüft | Anteil nach Positivliste und Bereich; Deckel der Aufräumungskosten am Server | `ClearanceLimitValidationTest`, `MandateClearanceLimitIT` |
| V2.3 Geschäftslogik nicht im Client umgehbar | Server rechnet den Höchstbetrag selbst | `MandateClearanceLimitIT` |
| V8.2 Autorisierung je Funktion | Änderung nur Administrator, Lesen nur Vertrauensperson/Administrator | `AuthorizationMatrixIT` |
| V8.3 sensible Verwaltungsfunktion mit erneuter Anmeldung | erneute Anmeldung ≤ 5 min | `SumLimitsIT` |
| V16.2/V16.3 Protokoll von Änderungen | Verlauf mit altem/neuem Wert, Sicherheitsereignis | `SumLimitsIT` |
| V15.4 Nebenläufigkeit | Version, `STALE_VERSION` | `SumLimitsIT` |
