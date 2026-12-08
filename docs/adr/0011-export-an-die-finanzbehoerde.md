# ADR 0011: Export an die Finanzbehörde

**Status**: Angenommen (Feature 005-export-finanzbehoerde; Grundlage research R1–R14)

## Kontext

Bei einer Außenprüfung kann die Finanzbehörde die aufbewahrungspflichtigen Mandatsdaten
maschinell auswertbar verlangen (§ 147 Abs. 6 AO). Für einen Systemwechsel braucht der Verein
außerdem alle noch vorhandenen Daten. Bisher sieht nur die zuständige Vertrauensperson ein
Mandat, Administratoren sehen keine Mandatsinhalte (001, 003 FR-003). Ein Export bündelt die Daten
aller Mandate in einer Datei, die das System verlässt.

## Entscheidung

- **Eigene Rolle „Export“** (`AccountRole.EXPORT`): nur sie darf Exporte erzeugen und abrufen; die
  Rolle Administrator allein genügt nicht. Administratoren vergeben die Rolle über die bestehende
  Rollenverwaltung, am eigenen Konto ausnahmsweise nur diese Rolle (research R5).
- **Hintergrundauftrag in der Webanwendung**, neues Modul `export`. Kein eigener Prozess und keine
  neue Datenbankrolle, weil der Export nur liest (R1, R13).
- **Datenminimierung an der Quelle**: `mandate` liefert über `MandateExport` nur die Felder der
  gewählten Art (pflichtige bzw. alle vorhandenen) samt Verlauf; `export` entschlüsselt nie selbst
  (R6).
- **Format**: ZIP-Archiv mit `export.json`, `schema.json` (JSON Schema) und `LIESMICH.txt` (R3).
- **Verschlüsselung**: AES-256 nach WinZip-AES mit zip4j; das Passwort (24 Zeichen, 120 Bit)
  erzeugt VERA und zeigt es genau einmal an; es wird nie gespeichert oder protokolliert (R4).
- **Ablage außerhalb der Datenbank** in einem Verzeichnis, das nicht gesichert wird; höchstens
  24 Stunden, beliebig oft abrufbar durch die auslösende Person; ein Neustart der Anwendung
  beendet alle Exporte (R2, R9).
- **Begrenzung**: ein Export gleichzeitig in der Instanz, 10 je Person und Tag; während einer
  Wiederherstellung kein Export (R9).
- **Vollexport** standardmäßig aus (`vera.export.full-enabled`), Freigabe durch den Betreiber auf
  Anweisung des Verantwortlichen; Zweck „Systemwechsel“ ist zu bestätigen (R12).

## Neue Abhängigkeit

`net.lingala.zip4j:zip4j` 2.11.6 (Februar 2026), Apache-2.0, reine Java-Bibliothek ohne weitere
Laufzeitabhängigkeiten. Bei der Aufnahme (2026-12-08) meldet OSV keine bekannten Schwachstellen.
JDK und Apache Commons Compress schreiben keine verschlüsselten ZIP-Archive; eine eigene
Umsetzung von WinZip-AES wäre selbstgebaute Kryptografie. Die Erzeugung steckt hinter
`EncryptedArchive` und ist austauschbar, falls zip4j nicht mehr gepflegt wird (die Abstände
zwischen den Versionen sind groß).

Nur im Test: `com.networknt:json-schema-validator` 3.0.9 (Apache-2.0, Jackson 3) für den
Vertragstest von `export.json` gegen `schema.json`.

## Folgen

- Ein Konto mit der Rolle „Export“ kann alle Mandatsdaten abziehen; ein Administrator kann sich die
  Rolle selbst geben. Kontrolle über Sicherheitsereignisse und Kontenübersicht, kein
  Vier-Augen-Prinzip (Restrisiko R-18).
- Die Plattform braucht ein nicht gesichertes Verzeichnis für Exporte, bei mehreren Instanzen
  gemeinsam (production-readiness P-21).
- Ob die Behörde JSON annimmt, bestätigt die Steuerberatung (P-12).
- Mit dem Export gilt die Bedingung von 004 FR-010a als erfüllt; das Einschalten der
  Einschränkung bleibt Entscheidung des Betreibers.

## Verworfen

Export für Administratoren (hebt 003 FR-003 auf), Befehl im Wartungswerkzeug (Spec verlangt die
Oberfläche), Ablage in MongoDB/GridFS (stünde bis zu 35 Tage in Sicherungen), Erzeugung bei jedem
Download (anderer Stand, Passwort müsste gespeichert werden), ZipCrypto (gebrochen), 7z-Format
(keine gepflegte Java-Bibliothek zum Schreiben mit AES), vom Benutzer gewähltes Passwort.
