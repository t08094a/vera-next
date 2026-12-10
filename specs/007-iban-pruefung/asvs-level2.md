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
| V15 Sichere Programmierung: Herkunft von Fremddaten | Bundesbank-Datei ohne Signatur | Feldregeln, Plausibilität, Ablehnung mit Ereignis, Hinweis an Administratoren (FR-017), Restrisiko R-20 abgemildert (R4, R12) |
| V16 Protokollierung ohne sensible Daten | neue Fehlercodes, Ablaufwarnung | keine IBAN, keine Bankleitzahl in Antworten und Logs (FR-011) |
| V16 Protokollierung sicherheitsrelevanter Vorgänge | Übernahme und Ablehnung einer Fassung ändern angezeigte Daten | Ereignisse `BANK_DIRECTORY_UPDATED`/`_REJECTED` (FR-015) |

## B. Zuordnung (Nachweise nach der Umsetzung)

Stand 2026-12-09, alle Tests grün.

| Kapitel | Anforderungen 007 | Nachweis |
|---------|-------------------|----------|
| V2 | FR-001 bis FR-005 | `IbanRulesTest`, `CountryRuleTableTest`, `ibanRules.test.ts` (gemeinsame Fälle aus `cases.json`), `MandateIbanIT` (422 je Code, ohne Wert), `MandateForm.test.tsx`, E2E `us27` |
| V1, V3 | FR-006, FR-007 | `BankDirectoryParserTest` (`<script>`, Steuerzeichen, `;`, `=`, `"`, falsche BIC, doppelte Bankleitzahl, kurze Zeile), `ShippedBankDirectoryTest`, `BankInfo.test.tsx` (Name mit `<b>` als Text) |
| V8 | FR-012 | `AuthorizationMatrixIT` (`getBankDirectory` nur Vertrauensperson mit beiden Faktoren; andere Rollen und ohne Anmeldung abgewiesen), `BankDirectoryEndpointIT` |
| V14 | FR-008, FR-010, FR-012 | E2E `us28` (Netzwerkaufzeichnung: nur `GET /api/bank-directory`, keine IBAN oder Bankleitzahl, kein fremder Host), `bankDirectoryApi.test.ts` (ein Laden je Sitzung), `ModuleStructureTest` (HTTP-Client nur im Abruf und in der Passwortprüfung), `MandateIbanIT` (Bank nicht im gespeicherten Mandat) |
| V12, V15 | FR-013, FR-014, FR-016 | `BoundedDownloadTest` (fremder Ursprung, Weiterleitung, Größe, Zeit, `User-Agent: VERA`, keine Cookies), `BundesbankPageTest` (fremder Host, `http:`, `user@`, IP, Port, Pfad außerhalb `/resource/blob/`, `..`, Abfrageteil, ungültige Gültigkeit), `PlausibilityTest`, `BankDirectoryUpdateTest` (lokaler Testserver), `BankDirectoryActivationTest` (fehlerhafte ausgelieferte Fassung → kein Start) |
| V15 | FR-009 | `BankDirectoryExpiryTest`, `BankDirectoryActivationTest` (Wechsel ab erstem Gültigkeitstag ohne Neustart) |
| V16 | FR-011, FR-015 | `IbanValueLeakIT` (Antwort, Kopfzeilen, Ereignisse, Log), `BankDirectoryUpdateTest` (Ereignisse ohne Inhalte, mit Grund), `SecurityEventLogIT` (Typen) |
| V8 (Datenbank) | FR-015 | `DatabaseRoleIT` (`bank_directory_versions`: einfügen und entfernen ja, ändern nein) |
