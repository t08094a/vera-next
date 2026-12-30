# Sicherheitsprüfung 047: Prüfcode als QR-Code

**Stand**: 2026-12-29, nach der Umsetzung (tasks.md T021). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-P1 bis T-P14),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-P1 | Gefälschter oder veränderter Schein gilt als echt | HMAC-SHA-256 mit 128 Bit über Mandatsnummer, Version, Summe, Anzahl, „gültig ab“ und Abschluss; neu berechnet aus der gespeicherten Version, Vergleich in gleichbleibender Zeit | `CheckCodesTest.tampered`, `CertificateCheckIT.notGenuine`, `.changedInDatabase` | erfüllt |
| T-P2 | Schlüssel gelangt in Repository, Log oder Fehler | nur aus der Umgebung, mindestens 256 Bit, Fehler nennt nur die Variable, ohne Schlüssel kein Start; Tests mit erfundenen Werten | `CheckCodesTest.keys`, `StartupSafetyTest`, gitleaks | erfüllt |
| T-P3 | Echter QR-Code auf einem anderen Schein | Eckdaten mit Aufforderung zum Vergleich | `CheckPage.test.tsx`, `us67` | gemindert durch den Vergleich (spec.md, Assumptions) |
| T-P4 | Unbefugter prüft oder liest Eckdaten über den Link | beide Faktoren und Rolle in Filterkette und `OfficeMembers`; andere Konten lösen keinen Abruf aus | `AuthorizationMatrixIT`, `CertificateCheckIT.otherRoles`, `CheckPage.test.tsx`, `us67` | erfüllt |
| T-P5 | Antwort verrät, welche Mandate es gibt | gleiche Antwort und gleiche Zählung für unbekannt, falsch, gelöscht und eingeschränkt | `CertificateCheckIT.notGenuine`, `.unavailable` | erfüllt, siehe unten zur Antwortzeit |
| T-P6 | Raten von Codes | 128 Bit; nach 20 nicht passenden Codes in 10 Minuten wird keiner mehr angesehen, auch bei gleichzeitigen Anfragen | `CertificateCheckIT.brake`, `UsageLimiterIT` | erfüllt |
| T-P7 | Prüfdaten in Logs, Adressen, Verlauf oder Browser-Speicher | Fragment, `POST`, sofort aus der Adresse entfernt, nur im Arbeitsspeicher, `toString` ohne Inhalt | `checkLink.test.ts`, `MarkerValueLeakIT.checkMarkersNowhere`, `us67` | erfüllt |
| T-P8 | Fremder QR-Code führt auf eine andere Seite oder schleust Code ein | nur das Ende nach festem Muster zählt; nichts wird geöffnet, angezeigt oder übertragen | `checkCode.test.ts`, `CheckPage.test.tsx` | erfüllt |
| T-P9 | Kamera läuft unbemerkt, fremde Seite nutzt sie | Start nur auf Klick, Ende bei Treffer, Abbruch und Verlassen; `camera=(self)`, Einbetten verboten; Bilder bleiben im Browser | `CameraScanner.test.tsx`, `WebHardeningIT.allowsCameraForOwnPagesOnly` | erfüllt |
| T-P10 | Prüfung ohne Nachweis | Ereignis vor der Antwort, sonst 503 | `CertificateCheckIT.notRecorded` | erfüllt |
| T-P11 | Alter Prüfcode wird gefälscht | gemeinsame Bremse, Hinweis bei jedem Ergebnis | `LegacyCheckIT.check`, `CheckPage.test.tsx` | Restrisiko R-37 |
| T-P12 | Hohe Anzahl von Positionen lähmt den Server | höchstens 10.000 Durchläufe, 300 Prüfungen je 10 Minuten | `LegacyCheckIT.invalid` | erfüllt |
| T-P13 | Schwachstelle in einer neuen Abhängigkeit | ZXing `core` 3.5.4 und `qr` 0.7.2, beide ohne eigene Abhängigkeiten, feste Version mit Prüfsumme | verification-metadata, package-lock, OSV-Scan in der CI | erfüllt |
| T-P14 | Schlüsselwechsel entwertet echte Ausdrucke | frühere Schlüssel prüfen weiter; Sicherung getrennt von der Datenbank | `CheckCodesTest.previousKeys`, docs/operations | erfüllt |

## Weitere Punkte

- **Restrisiko R-37** (altes Verfahren) steht in docs/risk-acceptance.md. Jochen hat es am 2026-12-30 mit Auflage akzeptiert.
- **Antwortzeit**: Ein Code zu einem vorhandenen Mandat dauert etwas länger als einer zu einem unbekannten, weil VERA die Version
  entschlüsselt. Daraus lässt sich höchstens schließen, dass es eine Mandatsnummer gibt. Prüfen darf nur die Geschäftsstelle, die diese
  Mandate in den Meldungen ohnehin sieht; deshalb ohne eigene Maßnahme.
- **Der Schlüssel kann fälschen**: Wer ihn kennt, bildet gültige Codes, allerdings nur für Versionen, die es mit genau diesen Eckdaten gibt. Ein
  erfundener Versicherungsschein fällt trotzdem auf, weil VERA mit der gespeicherten Version vergleicht.
- **Neue Umgebungsvariablen**: `VERA_CHECK_CODE_KEY` (Pflicht), `VERA_CHECK_CODE_PREVIOUS_KEYS`, `VERA_LEGACY_CHECK_SECRET`. Keine neuen
  ausgehenden Verbindungen, keine neuen Rechte in der Datenbank.
- **Geänderte Sicherheitseinstellung**: Seiten dürfen die eigene Kamera anfragen. Die Content-Security-Policy ist unverändert.
