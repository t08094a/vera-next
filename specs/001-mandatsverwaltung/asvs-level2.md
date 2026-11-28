# Abgleich mit OWASP ASVS 5.0, Stufe 2

**Stand**: 2026-11-28 · **Quelle**: offizielle Anforderungsliste ASVS 5.0.0 (englische CSV) ·
**Maßstab**: FR-048, SC-015

**Umfang**: Stufen 1 und 2 umfassen 253 Anforderungen; 52 davon liegen in den hier nicht
zutreffenden Kapiteln V5, V9, V10 und V17. Die übrigen wurden **auf dem Papier** mit Spec und
Plan verglichen. Das ist **kein Nachweis**: Den liefert erst die Umsetzung mit Tests und
Dokumenten (SC-015).

## A. Beim Abgleich gefundene Verstöße des Entwurfs (jetzt eingearbeitet)

| ASVS | Stufe | Befund | Lösung |
|------|-------|--------|--------|
| 6.2.2, 6.2.3 | 1 | kein Passwortwechsel | FR-049, US6 |
| 6.1.1 | 1 | feste Sperre erlaubte böswilliges Aussperren | FR-003 |
| 6.2.8 | 1 | Passwort wurde vor dem Hashen normalisiert | R4, FR-006 |
| 7.2.3 | 1 | voreingestellte Sitzungs-ID (UUID) unter 128 Bit | R3, FR-057 |
| 11.5.1 | 2 | Mandats-ID und CSRF-Token als UUID; Ersatzcodes 80 Bit | FR-014, FR-057, R17 |
| 13.2.1 | 2 | Datenbankzugang mit unveränderlichem Passwort | FR-058 |
| 15.2.3 | 2 | Testkonten und lokale Sperrliste im Produktivartefakt | FR-059 |
| 2.4.1 | 2 | keine Mengenbegrenzung; ein Konto hätte den Nummernraum füllen können | FR-056 |
| 6.1.2, 6.2.11 | 2 | keine kontextbezogene Wortliste | FR-054 |
| 7.4.3, 7.5.1, 7.5.2 | 2 | keine Sitzungsübersicht, keine erneute Anmeldung vor Änderungen | FR-050 bis FR-052 |
| 7.4.5 | 2 | Betreiber konnte Sitzungen nicht beenden | FR-055 |
| 3.3.3 | 2 | CSRF-Cookie ohne `__Host-` | R17 |
| 16.4.3 | 2 | Protokolle nicht an getrenntes System | FR-061 |
| 11.1, 13.1.1, 14.1, 15.1, 16.1.1 | 1–2 | geforderte Dokumente fehlten | FR-060 |

## B. Nachweise, die der Betrieb liefern muss

| ASVS | Vorgabe |
|------|---------|
| 3.4.1, 3.5.4 | HSTS mit Subdomains; eigener Hostname je Instanz |
| 4.1.2, 4.1.3, 4.2.1, 15.3.4 | Weiterleitung nur für Seiten; vertrauenswürdige Proxy-Header; Schutz gegen Request Smuggling |
| 12.1, 12.2, 12.3 | TLS 1.2/1.3 mit empfohlenen Verfahren, öffentliche Zertifikate, geprüfte Zertifikate zu allen Diensten |
| 13.2.4, 13.2.5 | ausgehende Verbindungen nur zu Datenbank und Passwortprüfdienst |
| 13.3.1, 13.3.2 | Secret-Dienst mit minimalen Rechten (kein Hardware-Modul nötig) |
| 16.2.2, 16.4.2, 16.4.3 | synchronisierte Zeit; geschützte, getrennt gespeicherte Protokolle |

## C. Nicht zutreffend

V5 (keine Uploads in diesem Feature), V9, V10, V17; 6.6 (keine Out-of-Band-Verfahren), 6.8
(kein externer Identitätsdienst), 4.3 (kein GraphQL), 4.4 (keine WebSockets) sowie die
Injektionsarten in V1 für nicht verwendete Techniken (z. B. LDAP, XPath, LaTeX, E-Mail).
Die Einzelbegründungen gehören in den Nachweis.

## D. Auslegungen, die der Geschäftsführer mitträgt

Inhaltlich bestätigt am 2026-11-28.

- 6.4.1 verlangt eine „kurze“ Gültigkeit des Startpassworts; festgelegt sind 7 Tage.
- 11.4.1: SHA-1 wird nur verwendet, weil der Passwortprüfdienst es vorgibt.
- 7.1.2: Die Zahl gleichzeitiger Sitzungen ist unbegrenzt (dokumentiert, sichtbar, beendbar).

## Entscheidungen zu den früheren Punkten F1–F7

| Nr. | Ergebnis |
|-----|----------|
| F1 | Passkey nach FIDO2 (bei Stufe 2 nicht vorgeschrieben, freiwillig) |
| F2 | in 001 aufgenommen |
| F3 | ansteigende Wartezeiten |
| F4 | entfällt: Hardware-Modul erst ab Stufe 3; Secret-Dienst genügt |
| F5 | entfällt: Speicherverschlüsselung und ECH erst Stufe 3 |
| F6 | keine Maskierung der IBAN (erst Stufe 3) |
| F7 | Hinweis nach der Anmeldung aufgenommen (freiwillig); Kontextregeln erst Stufe 3 |
