# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 005

**Stand**: 2026-12-08 · **Grundlage**: die asvs-level2.md aus 001 bis 004 · **Maßstab**:
001-FR-048

**Umfang**: Nur die Kapitel, die 005 berührt. Die Nummern sind bei der Umsetzung wie in 003
(Abschnitt C) einzeln gegen ASVS 5.0.0 nachzuprüfen. Den Nachweis liefern die genannten Tests.

## A. Befunde des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V8 Autorisierung auf Funktionsebene (8.2.1), geringste Rechte | Export bündelt alle Mandatsdaten; Administratoren sollen keine Inhalte sehen | eigene Rolle `EXPORT`, Administrator allein genügt nicht (FR-001, research R5) |
| V8 Datenbezogene Autorisierung (8.2.2) | fremde Exporte abrufbar | nur die auslösende Person; fremd, unbekannt und abgelaufen antworten gleich (FR-013) |
| V7.5 erneute Anmeldung vor sensiblen Vorgängen | – | Export und Rollenvergabe nur nach erneuter Anmeldung (FR-001, FR-018) |
| V11 Kryptografie (11.3, 11.5) | Datei verlässt das System | AES-256 (WinZip-AES), Passwort 120 Bit aus `SecureRandom`, nie gespeichert (FR-012, research R4) |
| V14 Datenschutz (14.2.x) | Datenminimierung, kurze Aufbewahrung | nur pflichtige Angaben beim Export für die Finanzbehörde; Datei höchstens 24 Stunden, nicht in Sicherungen (FR-004, FR-013, research R2) |
| V14.3 Schutz sensibler Daten im Client | Passwort im Browser | nur im Zustand der Seite, `no-store`, nie in Speicher oder URL (contracts/ui.md) |
| V2 Geschäftslogik, Begrenzung (2.4) | Last und Missbrauch durch viele Exporte | einer gleichzeitig, 10 je Person und Tag (FR-015, research R9) |
| V16 Protokollierung (16.2.5, 16.3.x) | – | Ereignisse zu Erzeugung, Download, Fehlern, Abweisungen und Rollen ohne Inhalte und Passwort (FR-011) |
| V5 Dateiverarbeitung (5.3) | Pfadmanipulation beim Download | Dateiname nur aus der UUID; Pfad wird nie aus Eingaben gebildet |

## B. Zuordnung

| Kapitel | Anforderungen 005 | Nachweis (Test) |
|---------|-------------------|-----------------|
| V8.1/8.2 | FR-001, FR-002, FR-013, FR-018 | `AuthorizationMatrixIT` (sechs Export-Operationen, Rolle `EXPORT`), `ExportAccessIT.sameAnswer`, `RoleManagementIT.exportRole`, `RoleManagementIT.ownAccountOnlyExport`, `ExportRoleRevocationIT`, `ModuleStructureTest.exportInterfacesHaveOneUser` |
| V7.5 | FR-001, FR-018 | `ExportRequestIT.needsRenewedLogin`, `RoleManagementIT.ownAccountOnlyExport` (Abweisung `REAUTHENTICATION_REQUIRED`) |
| V11 | FR-012 | `EncryptedArchiveTest`, `ExportPasswordsTest`, `ExportContentIT.contentAndChecksums` (Öffnen nur mit dem Passwort) |
| V14.2 | FR-003 bis FR-006, FR-013, FR-021, FR-022 | `MandateExportIT` (Felder, Ausschlüsse, Umfang, Verlauf, Vollexport), `ExportContentIT`, `ExportCleanupIT.expiry`, `ExportCleanupIT.restart`, `FullExportIT.content` |
| V14.3 | FR-012 | `ExportPage.test.tsx` (Passwort nicht in `localStorage`, `sessionStorage`, URL), `ExportRequestIT.accepted` (`no-store`, Passwort in keiner weiteren Antwort) |
| V2.4 | FR-015 | `ExportRequestIT.oneRunning`, `ExportRequestIT.dailyLimit` |
| V16 | FR-011 | `ExportMarkerLeakIT.nowhere`, `ExportEventsIT`, `ExportFailureIT.decryptionFails`, `RoleManagementIT` (`ROLE_CHANGE_REJECTED`) |
| V5.3 | FR-013 | `ExportAccessIT.sameAnswer` (ungültige IDs wie `1-1-1-1-1`, `%2e%2e`), `ExportStore` bildet Pfade nur aus der UUID |
| V3/V4 (CSRF, Eingaben) | FR-007 | `ExportCsrfIT`, `ExportRequestIT.invalidInput`, `ExportRequestIT.unknownField` |
| V2 (Wiederherstellung) | FR-015 | `RestoreIT.exportsBlocked` |
