# Implementation Plan: Mandate aus dem Altsystem übernehmen

**Branch**: `024-altsystem-import` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md) |
**Issue**: [#76](https://github.com/t08094a/vera-next/issues/76)

**Input**: Feature specification from `/specs/024-altsystem-import/spec.md`

## Summary

Vertrauenspersonen laden ein ZIP-Paket oder einzelne `*.vera`-Dateien des Altsystems hoch, sehen
je Datei eine Vorschau und übernehmen die gewählten Mandate mit offener Version 1. Der Server
entschlüsselt mit dem Verfahren des Altsystems (AES-128, OFB je Seite; research R1) und liest die
SQLite-Datenbank mit einem eigenen, nur lesenden Leser ganz im Speicher (R2). ZIP-Pakete werden mit
festen Grenzen gegen ZIP-Bomben und Pfadangriffe gelesen (R3). Eine Abbildungstabelle ordnet die
Artikel-IDs Summen, Gruppen und Positionsarten zu (R4); was VERA next anders erfasst, wird zur
Prüfung gekennzeichnet. Vorschau und Übernahme sind zustandslos, die Datei wird zweimal gesendet
(R5). Ein Administrator schaltet den Import in den Einstellungen ein; ohne Schlüssel im Betrieb
bleibt er aus (R6).

## Technical Context

**Language/Version**: unverändert: Java 25 (Spring Boot 4.2, Spring Modulith 2.2), TypeScript 5.9

**Primary Dependencies**: keine neuen; JCE (`AES/ECB/NoPadding` als Baustein des OFB-Stroms),
`java.util.zip`, eigener SQLite-Leser; Multipart von Spring Web

**Storage**: keine neue Sammlung für Inhalte; Einstellung `organisation/legacy_import`
([data-model.md](data-model.md)); Mandate, Versionen und Protokoll wie bisher

**Security Standard**: OWASP ASVS 5.0 Stufe 2. Berührt sind:

- V5: Datei-Upload, Größe, Typ am Inhalt, ZIP-Bomben, Pfadangriffe, keine Ablage im Klartext.
- V8: nur Rolle Vertrauensperson; Mandat gehört der importierenden Person.
- V2: Eingabeprüfung aller übernommenen Felder wie beim Anlegen.
- V13/V14: Schlüssel nur in der Konfiguration, nie in Logs.
- V16: Protokoll und Sicherheitsereignisse ohne Inhalte.

**Testing**:

- **JUnit:**
  - `LegacyFileDecryptorTest`: Testvektoren aus einer künstlichen Datei, falscher Schlüssel, falsche Länge.
  - `SqliteReaderTest`: Tabellen, Überlaufseiten, manipulierte Seitenzeiger, Zyklen, zu tiefe Bäume.
  - `LegacyPackageReaderTest`: ZIP-Bombe, Pfadangriff, zu viele Einträge, Verhältnis, Nicht-ZIP.
  - `LegacyArticleMappingTest`: jede Zeile der Tabelle, `#n`, unbekannte Artikel, Attribute.
  - `LegacyMandateMapperTest`: Name, Anschrift mit Hausnummer, IBAN, „netto“, Notizen, „gültig ab“, Summen 5 bis 7.
- **Integration:**
  - `LegacyImportIT`: Vorschau ohne Speichern, Übernahme, Ersetzen und Überspringen, fremde Nummer, ohne Ausdruck mit Datum, Sperren aus 021/023, Nutzungsgrenze, Ein/Aus, Ereignisse, keine Inhalte in Log und Datenbank außerhalb der Mandate.
  - `LegacyImportSettingIT`.
  - `AuthorizationMatrixIT`, `HttpSurfaceIT`, `RequestSizeLimitFilterTest`.
- **Vitest:** `LegacyImportPage`, `LegacyImportSection`, Hinweis an Positionen.
- **Playwright:** `us43-altsystem-uebernahme.spec.ts`.

**Target Platform**: wie 001

**Project Type**: Webanwendung. Betroffen sind:

- `mandate` (Import, Abbildung, Leser, Kennzeichnung)
- `organisation` (Einstellung, Port)
- `audit`, `shared`, `web` (Aktion, Ereignisse, Nutzungsgrenze, Größengrenze)
- im Frontend `features/mandates` und `features/admin`

**Performance Goals**: Paket mit 100 Dateien: Vorschau und Übernahme je unter 60 Sekunden (SC-001)

**Constraints**:

- Klartext nur im Speicher, eine Datei nach der anderen.
- Feste Schutzgrenzen (R3).
- Schlüssel nur über `VERA_LEGACY_IMPORT_KEY`.
- Keine echten Dateien im Repository.

**Scale/Scope**:

- Endpunkte: 5 neue, 1 geänderter Antworttyp; OpenAPI 1.27.0.
- 1 Einstellung, 1 neue Protokollaktion, 2 Ereignistypen, 1 Nutzungsgrenze.
- Abbildungstabelle mit rund 450 Artikeln.
- ADR 0024.

Keine offenen NEEDS CLARIFICATION. Die Spec ist geklärt (acht Antworten von Jochen). Erntewerte
werden als berechnete Erntewerte übernommen, da das Altsystem Fläche, Ertrag und Preis speichert
(Hinweis Jochen, research R4). Einzelstücke beginnen die Abschreibung am 1.1. des Folgejahres von
„gültig ab“; ohne gültige Mandatsnummer fragt die Vorschau nach einer zugewiesenen Nummer, sonst
vergibt VERA eine neue (Jochen 2026-12-23, research R4, R7).

## Threat Model

| # | Bedrohung | Maßnahme | Nachweis |
|---|-----------|----------|----------|
| T-A1 | ZIP-Bombe oder riesige Datei erschöpft Speicher | Anfragegröße 25 MB, je Datei 2 MB, Gesamtentpackung 200 MB, Verhältnis 100, 500 Einträge; Zählen beim Lesen | `LegacyPackageReaderTest` |
| T-A2 | Pfadangriff (`../`, absolute Pfade) | nichts wird auf die Festplatte geschrieben; solche Einträge abgelehnt | `LegacyPackageReaderTest` |
| T-A3 | Manipulierte SQLite-Datei (Zyklen, falsche Längen) bringt den Leser in Endlosschleife oder Speicherüberlauf | Grenzen für Seiten, Tiefe, Zeilen, Längen; jede Seite höchstens einmal | `SqliteReaderTest` |
| T-A4 | Entschlüsselte Mitgliederdaten landen auf Platte oder im Log | nur Speicher; keine temporären Dateien; Logs nur mit Zählern und Gründen | `LegacyImportIT` (Markerwerte) |
| T-A5 | Schlüssel des Altsystems wird offengelegt | nur Umgebung, Byte-Array, kein `toString`, nicht in Fehlern; nur „vorhanden“ für die Einstellung | `LegacyFileDecryptorTest`, `MarkerValueLeakIT` |
| T-A6 | Übernahme überschreibt ein Mandat einer anderen Vertrauensperson | Nummer einer anderen Person → `NUMBER_TAKEN`, ohne Angaben; Ersetzen nur eigenes Mandat ohne Abschluss | `LegacyImportIT` |
| T-A7 | Eine Vertrauensperson übernimmt Dateien aus dem Bestand einer anderen (kein Abgleich, Jochen) | bewusst zugelassen; jede Übernahme protokolliert mit Benutzer, Ereignis mit Zahlen; Restrisiko in `docs/risk-acceptance.md` | `LegacyImportIT`; FR-011 |
| T-A8 | Ungültige Daten umgehen die Prüfungen des Mandats | dieselben Validatoren wie beim Anlegen; Positionen wie beim Hinzufügen | `LegacyImportIT` |
| T-A9 | Import bleibt nach der Umstellung offen | Schalter, Voreinstellung aus, nur mit Schlüssel; Verlauf und Ereignis | `LegacyImportSettingIT` |
| T-A10 | Viele Importe belasten den Server | `LEGACY_IMPORT` 30 je Stunde, fest | `LegacyImportIT` |
| T-A11 | Verwechslung von Vorschau und Übernahme (andere Datei) | Einträge über SHA-256 der verschlüsselten Datei; erneute Prüfung | `LegacyImportIT` |

## Constitution Check

| Prinzip | Umsetzung | Vor P0 | Nach P1 |
|---------|-----------|--------|---------|
| I Security-First | Bedrohungsmodell T-A1 bis T-A11; Klartext nur im Speicher; Schlüssel nur in der Konfiguration | ✅ | ✅ |
| II Eingabeprüfung | Paket, Datei, Datenbankformat und jedes übernommene Feld geprüft; Angriffsdateien als Tests | ✅ | ✅ |
| III Modulith | Import in `mandate`; Einstellung in `organisation` über Port; keine neuen Modulabhängigkeiten | ✅ | ✅ |
| IV Lesbarkeit | getrennte Bausteine: Paket, Entschlüsselung, SQLite-Leser, Abbildung, Anlage | ✅ | ✅ |
| V Dokumentation | ADR 0024, OpenAPI 1.27.0, Module-README, Release-Hinweise (Schlüssel, Schalter), Betriebsdoku (Schlüssel setzen und nach der Umstellung entfernen), Sicherheitsinventar, Aufbewahrung, Risikoakzeptanz T-A7 (FR-016) | ✅ | ✅ |
| VI Test-First | Leser und Grenzen mit Angriffsdateien zuerst, dann Abbildung, dann Anlage, dann UI | ✅ | ✅ |
| VII Testschichten | Unit, Integration, Komponenten, E2E | ✅ | ✅ |
| VIII Einfachheit | keine Zwischenablage; kleine eigene Leser statt neuer Bibliothek (begründet in R2) | ✅ | ✅ |

**Ergebnis**: bestanden.

## Project Structure

```text
specs/024-altsystem-import/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── contracts/api.md, contracts/ui.md
└── checklists/requirements.md

backend/src/main/java/de/vera/next/mandate/internal/legacy/
├── LegacyPackageReader.java      # ZIP und einzelne Datei, Grenzen
├── LegacyFileDecryptor.java      # AES-128, OFB je Seite
├── SqliteReader.java             # nur lesend, im Speicher
├── LegacyFile.java, LegacyArticleMapping.java, LegacyMandateMapper.java
├── LegacyImportService.java      # Vorschau, Übernahme, Ersetzen
└── web/LegacyImportController.java
backend/src/main/resources/mandate/legacy-articles.csv
backend/src/main/java/de/vera/next/organisation/LegacyImportSetting.java (+ internal)
backend/src/test/resources/legacy/ generate.py, künstliche Dateien, Angriffsdateien
frontend/src/features/mandates/LegacyImportPage.tsx, legacyImportApi.ts
frontend/src/features/admin/LegacyImportSection.tsx
frontend/e2e/us43-altsystem-uebernahme.spec.ts
docs/adr/0024-uebernahme-aus-dem-altsystem.md
```

## Umsetzungsreihenfolge und Risiken

1. Testdateien und Generator; Entschlüsselung, SQLite-Leser und Paketleser mit Angriffsdateien.
2. Abbildungstabelle und Mapper; lokale Prüfung gegen eine echte Sicherung (nur Zahlen).
3. Einstellung und Port; Vorschau; Übernahme mit Ersetzen; Nummernzähler; Protokoll und Ereignisse.
4. Frontend, E2E, Doku.

Risiken:

- **Abbildung unvollständig**: Der Katalog hat keine Gruppennamen; sie stammen aus dem Quellcode.
  Die lokale Prüfung gegen echte Sicherungen deckt Lücken auf; nicht zuordenbare Artikel werden nach
  FR-008 gekennzeichnet übernommen.
- **SQLite-Leser**: Eigenes Parsen ist fehleranfällig; deshalb Tests gegen Dateien, die mit dem
  echten SQLite erzeugt wurden (Generator), und Angriffsdateien.
- **Speicher**: Grenzen und sequenzielle Verarbeitung; Lasttest mit 100 Dateien.
- **Zwei Anfragen mit derselben Datei**: Bei Paketen bis 25 MB unkritisch; die Oberfläche sendet die
  gewählte Datei erneut.

## Complexity Tracking

Eigener SQLite-Leser statt Bibliothek (research R2): Die übliche Bibliothek braucht eine Datei oder
eine native Komponente; beides widerspricht FR-004 bzw. der Lieferkettenvorsicht.
