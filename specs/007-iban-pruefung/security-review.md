# Sicherheitsprüfung 007 – IBAN-Prüfung und Bankanzeige

**Stand**: 2026-12-09 · **Anlass**: Constitution I: geänderte Eingabeprüfung, neuer Endpunkt
(`GET /api/bank-directory`), neue ausgehende Verbindung zu `www.bundesbank.de`, Verarbeitung
einer Fremddatei · **Grundlage**: [plan.md §Threat Model](plan.md), [asvs-level2.md](asvs-level2.md)
· **Durchgeführt**: vom Assistenten bei der Umsetzung (tasks.md T048); Bestätigung durch einen
menschlichen Prüfer steht aus.

## Vorgehen

Für jede Bedrohung des Threat Models wurde der Code der Maßnahme gelesen und geprüft, ob der
nachweisende Test sie tatsächlich erzwingt. Die echte Datei und die echte Download-Seite der
Bundesbank (abgerufen am 2026-12-09) wurden gegen Parser und Seitenleser geprüft.

## Ergebnis je Bedrohung

| # | Bedrohung | Umsetzung (geprüft im Code) | Nachweis | Bewertung |
|---|---|---|---|---|
| T-B1 | IBAN oder Bankleitzahl gehen an Dritte | Ermittlung im Browser aus dem ganzen Verzeichnis; der Abruf sendet nur `GET` mit `User-Agent: VERA`, ohne Cookies, Parameter oder Kennung; HTTP-Clients nur in `banking.internal.download` und der Passwortprüfung | E2E `us28` (alle Anfragen aufgezeichnet), `BoundedDownloadTest.fetchesPlainly`, `ModuleStructureTest.httpClientsOnlyInTheBankDirectoryDownload` | erfüllt |
| T-B2 | Bankleitzahl in URL oder Zugriffsprotokoll | kein Endpunkt mit Bankleitzahl; `lookupBank` rein lokal | E2E `us28` (keine Anfrage enthält IBAN oder Bankleitzahl), `BankDirectoryEndpointIT` | erfüllt |
| T-B3 | Umgehung der Prüfung | `MandateInputValidator` prüft jede Speicherung mit `IbanRules.sepa()` | `MandateIbanIT` (422 je Code über die Schnittstelle), E2E `us27` (manipulierte Anfrage) | erfüllt |
| T-B4 | Formular und Server weichen ab | eine Tabelle, erzeugte Frontend-Regeln, `check:iban` in `npm run check` (CI), gemeinsame Fälle | `ibanRules.test.ts` liest `cases.json` des Backends | erfüllt |
| T-B5 | Manipulierte oder fehlerhafte Datei | nur Ursprung `https://www.bundesbank.de` (Seite und Datei), Pfad `/resource/blob/…/blz-*-txt-data.txt`; feste Satzlänge, Merkmal, Positivliste der Zeichen; Plausibilität; ganze Datei verworfen bei einem Fehler; Ereignis mit Grund; Anzeige nur als Text | `BankDirectoryParserTest`, `PlausibilityTest`, `BankDirectoryUpdateTest`, `ShippedBankDirectoryTest`; Hinweis an Administratoren (FR-017): `DirectoryChangesTest`, `BankDirectoryNoticeIT`, `BankDirectoryNotice.test.tsx` | erfüllt; R-20 abgemildert |
| T-B6 | XSS über Bankname oder Ort | Positivliste ohne `<`, `>`, `"`, `;`, `=`, `\`, Steuerzeichen; React gibt Text aus; gespeicherte Fassungen werden beim Lesen erneut geprüft | `BankDirectoryParserTest.rejectsBadName`, `BankDirectoryVersionsIT.keepsTwoAndSkipsDamaged`, `BankInfo.test.tsx` | erfüllt |
| T-B7 | Unberechtigte lesen das Verzeichnis | `/api/**` verlangt in der Filterkette die Rolle Vertrauensperson mit beiden Faktoren | `AuthorizationMatrixIT` (`getBankDirectory`) | erfüllt |
| T-B8 | Veraltetes Verzeichnis | täglicher Abruf, Wechsel ab erstem Gültigkeitstag ohne Neustart, Warnung `BANK_DIRECTORY_EXPIRED` | `BankDirectoryActivationTest.switchesOnFirstDay`, `BankDirectoryExpiryTest` | erfüllt |
| T-B9 | IBAN in Antworten oder Logs | Fehler nur mit Feld und Code; Parser-Meldungen nur mit Zeilennummer | `IbanValueLeakIT` (Antwort, Kopfzeilen, Ereignisse, technisches Log) | erfüllt |
| T-B10 | Last durch das Verzeichnis | Antwort einmal je Fassung erzeugt und zwischengespeichert, gzip, `ETag` mit 304; echte Fassung: 298 KB JSON, 59 KB komprimiert | `BankDirectoryEndpointIT` (gzip, 304) | erfüllt |
| T-B11 | SSRF | Ursprungsvergleich (Schema, Host, Port, ohne `user@`) für Konfiguration, Links und jede Anfrage; `Redirect.NEVER`; falsche Konfiguration verhindert den Start | `BundesbankPageTest.rejectsForeignLinks`, `BoundedDownloadTest.refusesForeignOrigin`, `refusesRedirect`, `BankDirectoryUpdateTest.refusesForeignPageUrl` | erfüllt |
| T-B12 | Große oder langsame Antworten | Abbruch beim Überschreiten der Größe (auch ohne `Content-Length`), Gesamtzeit je Abruf, keine ZIP-Verarbeitung | `BoundedDownloadTest.refusesTooLarge`, `refusesSlowAndFailing` | erfüllt |
| T-B13 | Doppelte Übernahme durch mehrere Instanzen | `_id` = SHA-256; doppeltes Einfügen liefert `false` ohne Ereignis; Rolle ohne `update` | `BankDirectoryVersionsIT.storesOnce`, `BankDirectoryUpdateTest.storesOnlyOnce`, `DatabaseRoleIT` | erfüllt |
| T-B14 | Dauerhaft unbemerkter Fehlschlag | Ereignis `BANK_DIRECTORY_REJECTED` je Lauf, Warnung bei Ablauf, Handlungsanleitung in maintenance.md | `BankDirectoryUpdateTest.reportsUnreachable`, `BankDirectoryExpiryTest` | erfüllt |

## Bei der Prüfung und Umsetzung gefundene Lücken (behoben)

1. **Ungültige Daten im Linktext.** `LocalDate.parse` las „31.02.2026“ nachsichtig als 28.02.
   Der Seitenleser nutzt jetzt `ResolverStyle.STRICT`; `BundesbankPageTest.rejectsMissingValidity`.
2. **Zu enge Zeichenliste.** Die erste Positivliste hätte echte Namen abweisen können; sie wurde an
   der echten Datei (3.506 Hauptsätze) geprüft und um unkritische Satzzeichen erweitert, bleibt
   aber ohne Markup- und Formelzeichen (`ShippedBankDirectoryTest`).
3. **Angekündigte Fassungen.** Die Seite kann neben der aktuellen eine künftige Fassung
   verlinken. Der Seitenleser nimmt bis zu drei Textdateien, der Abruf übernimmt jede, die nach
   der jüngsten bekannten beginnt; nur so gilt eine im Voraus veröffentlichte Fassung ab ihrem
   ersten Tag (SC-005).

## Offene Punkte

- R-20 (nicht signierte Datei): abgemildert (Jochen, 2026-12-10) durch den Hinweis an alle
  Administratoren bei geänderten Angaben bekannter Bankleitzahlen und bei Ablehnungen (FR-017).
  Rest: eine gefälschte Fassung, die nur neue Bankleitzahlen enthält, löst keinen Hinweis aus; der
  Hinweis erreicht Administratoren erst beim nächsten Besuch der Verwaltung.
- Die ausgelieferte Datei muss mit jedem Release ersetzt werden (maintenance.md).
