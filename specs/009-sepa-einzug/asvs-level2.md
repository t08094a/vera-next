# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 009

**Stand**: 2026-12-11 · **Grundlage**: die asvs-level2.md aus 001 bis 008 · **Maßstab**:
001-FR-048

**Umfang**: Rolle `DIRECT_DEBIT`, Endpunkte unter `/api/contribution` (Übersicht, Vorschau,
Datei, Prüfung der Gläubigerdaten) und `/api/admin/contribution` (Einstellungen, Verlauf,
Prüfung), vier neue Sammlungen, zwei Seiten im Frontend.

| ASVS-Bereich | Befund | Lösung | Nachweis |
|--------------|--------|--------|----------|
| V8 Autorisierung: geringste Rechte | Datei enthält Namen, IBANs, Beträge aller Mandate | eigene Rolle `DIRECT_DEBIT`, je Endpunkt serverseitig; Administrator allein genügt nicht; die Rolle öffnet keine Mandate | `AuthorizationMatrixIT`, `RoleManagementIT` (009) |
| V6/V7 Authentisierung: erneute Anmeldung | Erzeugung und Änderung der Gläubigerdaten sind folgenreich | erneute Anmeldung ≤ 5 min mit beiden Faktoren vor Datei und vor dem Speichern der Einstellungen | `ContributionIT` (403 `REAUTHENTICATION_REQUIRED`) |
| V8 Geschäftslogik: vier Augen | Umlenken der Beiträge auf ein fremdes Konto | geänderte Gläubiger-ID oder IBAN sperrt die Erzeugung, bis eine andere Person bestätigt (R7) | `ContributionIT` „Vier Augen …“, E2E `us31` |
| V8 Geschäftslogik: Wiederholung | doppelter Einzug | Warnung mit früheren Dateien, eigene Bestätigung `confirmRepeat` | `ContributionIT`, `ContributionPage.test.tsx` |
| V2 Validierung: Positivliste | Gläubigerdaten, Prämiensätze, Verwendungszweck, Gültigkeiten | Gläubiger-ID mit Prüfziffer, IBAN-Prüfung aus `banking`, BIC-Muster, Texte im SEPA-Zeichensatz, Tage streng im Bereich 2000–2199, keine Überschneidung, Anzahl begrenzt; unbekannte Felder 400 | `ContributionSettingsValidationTest`, `CreditorIdTest`, `ContributionIT` |
| V1 Kodierung: XML | Namen in der Datei | StAX schreibt maskiert; Namen auf SEPA-Zeichensatz umgeschrieben; Ergebnis gegen das XSD geprüft | `SepaTextTest`, `Pain008WriterTest`, `ContributionIT` (XSD) |
| V14 Datenschutz: keine Speicherung | Datei auf dem Server oder in Sicherungen | Datei nur als Antwort, `Cache-Control: no-store`; gespeichert werden nur Kennzahlen und SHA-256 (drei Jahre) | `ContributionIT` |
| V14 Datenschutz: Datenminimierung | Anzeige der Gläubiger-IBAN | Rolle Lastschrift sieht die IBAN nur maskiert (letzte vier Stellen); Vorschau ohne IBANs der Mandate | `ContributionIT` |
| V16 Protokollierung | wer hat wann was erzeugt oder geändert | Ereignisse `CONTRIBUTION_*`, `CREDITOR_CHANGE_CONFIRMED` nur mit Zahlen und Konstanten; Verlauf mit maskierter IBAN | `ContributionIT`, `SecurityEventLogIT` |
| V8 Nebenläufigkeit | gleichzeitige Änderungen | Version, `STALE_VERSION` 409; Prüfung an `creditorVersion` gebunden | `ContributionIT` |
| V13 Konfiguration: Datenbankrechte | neue Sammlungen | `veraApp` ohne `remove`; Verlauf und Läufe nur anhängen | `DatabaseRoleIT` (009) |
| V3 Web-Frontend: CSRF | POST mit Dateiantwort | CSRF-Token auch beim Download | `AuthorizationMatrixIT` (CSRF), `client.ts` |
