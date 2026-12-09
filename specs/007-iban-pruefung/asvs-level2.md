# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 007

**Stand**: 2026-12-09 · **Grundlage**: die asvs-level2.md aus 001 bis 006 · **Maßstab**:
001-FR-048

**Umfang**: Nur die Kapitel, die 007 berührt. Die Kapitel sind beim Entwurf zugeordnet; die
einzelnen Nummern sind bei der Umsetzung wie in 003 (Abschnitt C) gegen ASVS 5.0.0
nachzuprüfen. Den Nachweis liefern die genannten Tests.

## A. Befunde des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V2 Validierung: Positivliste, Struktur je Format | IBAN bisher nur allgemeines Format und deutsche Länge | Länderliste (SEPA) und Aufbau je Land an der Modulgrenze (FR-001, FR-003, research R1) |
| V2 Validierung: Server maßgeblich | Formular prüft künftig selbst | gleiche Regeln aus einer Quelle, Server prüft jede Speicherung (FR-002, R2) |
| V1/V3 Ausgabe von Fremddaten | Bankname und Ort aus einer externen Datei erscheinen in der Oberfläche | Feldregeln beim Erstellen und beim Laden, Textausgabe, CSP (R4) |
| V8 Autorisierung | neuer Endpunkt | fällt unter `/api/**` → nur Vertrauensperson; Matrixtest |
| V14 Datenschutz: keine Weitergabe an Dritte, Datenminimierung | externe IBAN-Dienste üblich | lokale Prüfung, keine Bankleitzahl in Anfragen, BIC nicht gespeichert (FR-008, FR-010, FR-012) |
| V12 Sichere Kommunikation: ausgehende Verbindungen | neuer Abruf von der Bundesbank | nur HTTPS mit Zertifikatsprüfung der JVM, festes Präfix, keine Weiterleitungen (R12) |
| V15/V1 SSRF, Ressourcengrenzen | Adresse der Datei stammt aus fremdem Seiteninhalt | Präfixprüfung für Konfiguration und Link, Größen- und Zeitgrenzen, keine ZIP-Verarbeitung (R12) |
| V15 Sichere Programmierung: Herkunft von Fremddaten | Bundesbank-Datei ohne Signatur | Feldregeln, Plausibilität, Ablehnung mit Ereignis, Restrisiko R-20 (R4, R12) |
| V16 Protokollierung ohne sensible Daten | neue Fehlercodes, Ablaufwarnung | keine IBAN, keine Bankleitzahl in Antworten und Logs (FR-011) |
| V16 Protokollierung sicherheitsrelevanter Vorgänge | Übernahme und Ablehnung einer Fassung ändern angezeigte Daten | Ereignisse `BANK_DIRECTORY_UPDATED`/`_REJECTED` (FR-015) |

## B. Zuordnung (Nachweise nach der Umsetzung)

| Kapitel | Anforderungen 007 | Nachweis (geplant) |
|---------|-------------------|--------------------|
| V2 | FR-001 bis FR-005 | `IbanRulesTest`, `ibanRules.test.ts` (gemeinsame Fälle), `MandateIbanIT`, E2E `us27` |
| V1, V3 | FR-006 | `BankDirectoryLoaderTest` (bösartige Sätze), `BankInfo.test.tsx` |
| V8 | FR-012 | `AuthorizationMatrixIT` (`GET /api/bank-directory` für alle Rollen und ohne Anmeldung) |
| V14 | FR-008, FR-010, FR-012 | E2E `us28` (Netzwerkaufzeichnung), Architekturtest (HTTP-Client nur im Abruf), `MandateIbanIT` (bank nicht in Mandat, Änderungsprotokoll, Export) |
| V12, V15 | FR-013, FR-014, FR-016 | `BankDirectoryDownloadTest` (Präfix, Weiterleitung, Grenzen, SSRF), `BankDirectoryPlausibilityTest`, `BankDirectoryParserTest`, `BankDirectoryDownloadIT` |
| V15 | FR-009 | `BankDirectoryExpiryTest`, `BankDirectoryActivationTest` |
| V16 | FR-011, FR-015 | `IbanValueLeakIT`, `BankDirectoryDownloadIT` (Ereignisse ohne Inhalte) |
