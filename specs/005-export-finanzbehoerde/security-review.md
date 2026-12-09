# Sicherheitsprüfung 005 – Export an die Finanzbehörde

**Stand**: 2026-12-09 · **Anlass**: Constitution I, neue Rolle `EXPORT`, neue Zugriffsregel
`/api/exports/**`, neuer Weg zum Abzug aller Mandatsdaten in einer Datei · **Grundlage**:
[plan.md §Threat Model](plan.md), [checklists/security.md](checklists/security.md),
[asvs-level2.md](asvs-level2.md) · **Durchgeführt**: vom Assistenten bei der Umsetzung (tasks.md
T069); Bestätigung durch einen menschlichen Prüfer steht aus.

## Vorgehen

Für jede Bedrohung aus dem Threat Model wurde der Code der Maßnahme gelesen. Beim nachweisenden
Test wurde geprüft, ob er die Maßnahme tatsächlich erzwingt, nicht nur, ob er grün ist. Die 40
Punkte der Checkliste (alle vom Prüfer als erfüllt markiert) wurden gegen die Umsetzung
gehalten. Gefundene Lücken wurden behoben und mit einem Test belegt.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|-----------|-----------------------------|----------|-----------|
| T-E1 | Vertrauensperson oder Administrator ohne Rolle exportiert | `SecurityConfiguration`: `/api/exports` und `/api/exports/**` nur `ROLE_EXPORT` mit beiden Faktoren, vor der allgemeinen Regel für `/api/**`; Rollen werden je Anfrage aus dem Konto gelesen | `AuthorizationMatrixIT` (sechs Export-Operationen für alle Schritte und Rollen), `ExportRoleRevocationIT` (Entzug und Sperre wirken mit der nächsten Anfrage) | erfüllt |
| T-E2 | Übernommenes Konto mit Rolle „Export“ zieht alle Daten ab | erneute Anmeldung (`RecentReauthentication`) vor jedem Auftrag; 10 je Person und Tag (`UsageKind.EXPORT`); `EXPORT_CREATED` und `EXPORT_DOWNLOADED` mit Person; Rolle in der Kontenübersicht sichtbar | `ExportRequestIT.needsRenewedLogin`, `ExportRequestIT.dailyLimit`, `ExportEventsIT` | erfüllt; Restrisiko R-18 (docs/risk-acceptance.md) |
| T-E3 | Administrator gibt sich selbst die Rolle und exportiert | `RoleManagementService`: eigenes Konto nur, wenn sich ausschließlich `EXPORT` ändert; erneute Anmeldung; `ROLE_GRANTED` und später `EXPORT_CREATED` mit derselben Person; Abweisungen als `ROLE_CHANGE_REJECTED` | `RoleManagementIT.exportRole`, `RoleManagementIT.ownAccountOnlyExport` | erfüllt; Teil von R-18 |
| T-E4 | Datei auf dem Transportweg oder Datenträger abgefangen | `EncryptedArchive`: jeder Eintrag AES-256 (WinZip-AES, AE-2); Passwort 24 Zeichen aus 32 (≈ 120 Bit) über `SecureRandom`; das Passwort wird nach dem Schreiben im Speicher überschrieben | `EncryptedArchiveTest` (ohne bzw. mit falschem Passwort nicht lesbar), `ExportPasswordsTest`, `ExportContentIT` | erfüllt; getrennte Übergabe des Passworts ist organisatorisch (LIESMICH, Hinweistext) |
| T-E5 | Datei bleibt liegen oder gerät in Sicherungen | Datei nur im Exportverzeichnis, nie in MongoDB; `expiresAt` 24 h, Download prüft die Zeit selbst; `ExportCleanup.expire` alle 15 Minuten, `endAll` beim Start; Zwischendatei des Verlaufs mit Schlüssel nur im Speicher verschlüsselt und nach dem Export gelöscht | `ExportCleanupIT.expiry`, `ExportCleanupIT.restart`, `ExportAccessIT.sameAnswer` (nach 24 h 404) | erfüllt nach Behebung (siehe unten); `tmpfs`/`emptyDir` ist organisatorisch (maintenance.md, P-21) |
| T-E6 | Passwort in Log, Ereignis, Cache oder Browser-Speicher | Passwort nur in der Antwort von `POST /api/exports` mit `Cache-Control: no-store`; `ExportJob.Order` und `ExportService.Accepted` verbergen es in `toString`; im Browser nur im Zustand der Seite | `ExportMarkerLeakIT.nowhere` (Log, Ereignisse, `exports`, Antworten, Header), `ExportRequestIT.accepted`, `ExportPage.test.tsx` (kein `localStorage`/`sessionStorage`/URL) | erfüllt |
| T-E7 | Andere Person lädt einen fremden Export | `ExportService.own` sucht nach ID **und** `requestedBy`; fremd, unbekannt, abgelaufen und formal ungültig gleich `404 NOT_FOUND`; Liste nur eigene | `ExportAccessIT.sameAnswer` (zweite Person mit Rolle „Export“) | erfüllt |
| T-E8 | Export enthält zu viel | Feldwahl in `mandate` (`RetentionFields`, nur pflichtige bei `TAX_AUDIT`), `owner` nur bei `FULL`; Status `DELETED` (Grabstein, Fehlanlage, Widerspruch) wird nicht gelesen; Verlauf ebenso gefiltert; `export` sieht keine Schlüssel | `MandateExportIT`, `ExportContentIT`, `FullExportIT.content` (keine Konto- oder Rollendaten), `ModuleStructureTest.exportInterfacesHaveOneUser` | erfüllt |
| T-E9 | Last oder Missbrauch durch viele Exporte | eindeutiger Teilindex auf `status = RUNNING` plus Vorprüfung; ein Thread; 10 je Tag; Pause nach je 100 Mandaten; Speicher unabhängig von der Zahl der Mandate (Datenstrom, Verlauf in verschlüsselter Zwischendatei) | `ExportRequestIT.oneRunning`, `ExportRequestIT.dailyLimit`, `ExportPerformanceTest` | erfüllt |
| T-E10 | Pfadmanipulation beim Download | ID wird als UUID gelesen und mit der kanonischen Form verglichen; `ExportStore` bildet Pfade nur aus der UUID; Download liefert nur `<UUID>.zip` | `ExportAccessIT.sameAnswer` (`1-1-1-1-1`, `%2e%2e`, `kein-export`) | erfüllt |
| T-E11 | CSRF auf Export oder Rollenänderung | CSRF-Token und `SameSite=Strict` wie 001 | `ExportCsrfIT`, `AccountManagementCsrfIT` | erfüllt |
| T-E12 | Export während einer Wiederherstellung enthält fällige Daten | `RestoreFilter` beantwortet alle Pfade unter `/api/exports` (dekodiert verglichen) mit 503; der Neustart vor der Wiederherstellung beendet alle Exporte | `RestoreIT.exportsBlocked` | erfüllt |
| T-E13 | Teildatei nach Abbruch abrufbar | Schreiben in `<UUID>.part`, Umbenennen erst nach Abschluss; bei Fehler Löschen aller Dateien und `FAILED`; beim Neustart `RUNNING` → `FAILED` | `ExportFailureIT.decryptionFails`, `ExportCleanupIT.restart` | erfüllt |

## Bei der Prüfung gefundene Lücken (behoben)

1. **Aufräumen beim Start löschte jede Datei des Exportverzeichnisses.** `ExportStore.deleteAll`
   entfernte alle regulären Dateien. Zeigt `VERA_EXPORT_DIRECTORY` versehentlich auf ein
   gemeinsam genutztes Verzeichnis (z. B. `/tmp`), hätte jeder Start fremde Dateien gelöscht.
   Jetzt werden nur Dateien gelöscht, deren Name aus einer UUID und `.zip`, `.part` oder
   `.history` besteht. Nachweis: `ExportCleanupIT.restart` (eine fremde Datei bleibt).
2. **Rechte eines vorhandenen Verzeichnisses wurden geändert.** `ExportStore` setzte das
   Exportverzeichnis immer auf `rwx------`, auch wenn es schon bestand. Jetzt nur, wenn die
   Anwendung es selbst anlegt; ein vom Betreiber bereitgestelltes Verzeichnis (z. B. `tmpfs`)
   behält seine Rechte.

## Checkliste

Die 40 Punkte von [checklists/security.md](checklists/security.md) wurden gegen die Umsetzung
gehalten. Abweichungen gegenüber dem Plan, die die Sicherheit nicht schwächen:

- `kontrollsummen` steht am Ende von `export.json`, weil die Summen erst nach dem letzten
  Mandat feststehen; JSON kennt keine Reihenfolge der Felder.
- Steuerzeichen in Namen weist bereits die Mandatsprüfung (001) ab; sie können nicht im Export
  stehen.
- Der Controller liegt im Paket `export.internal` (alles paketprivat), nicht in einem Unterpaket.

## Restrisiken

- R-18: Ein Konto mit der Rolle „Export“ kann alle Mandatsdaten abziehen, ein Administrator kann
  sich die Rolle selbst geben; kein Vier-Augen-Prinzip (Klärung 2026-12-08). Kontrolle über
  Ereignisse und die Kontenübersicht.
- Ob die Finanzbehörde JSON annimmt, ist nicht bestätigt (P-12).
- Bei mehreren Instanzen muss das Exportverzeichnis gemeinsam sein oder der Export an eine
  Instanz gebunden werden (P-21); sonst liefert eine andere Instanz 404.
