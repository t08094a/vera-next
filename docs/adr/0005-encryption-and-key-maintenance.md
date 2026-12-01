# ADR 0005: Verschlüsselung und Schlüsselwartung

**Status**: Angenommen (umgesetzt mit 001-mandatsverwaltung; Grundlage research R7, R20)

## Kontext

Mandate enthalten personenbezogene Daten und Bankverbindungen (spec.md, Sicherheit). Sie sollen
auch für Datenbankbetreiber und in Sicherungen unlesbar sein (FR-030, SC-012). Je Organisation
gibt es eine Instanz mit eigenem Schlüssel; Schlüssel je Vertrauensperson sind nicht gewollt
(FR-040). Die Löschung als Fehlanlage oder nach Widerspruch muss auch die Werte im
Änderungsprotokoll unlesbar machen, ohne Protokolleinträge zu ändern (FR-067, R9).

## Entscheidung

- **Verfahren**: Google Tink 1.24, AES-256-GCM (`TinkConfig2026`). Zusatzdaten binden jeden
  Chiffretext an Datentyp und Dokument-ID (`ProtectionContext`): ein Chiffretext lässt sich
  nicht in ein anderes Mandat oder einen anderen Protokolleintrag verschieben.
- **Zwei Stufen**: Der Schlüsselsatz der Organisation (Umgebung `VERA_ENCRYPTION_KEYSET` bzw.
  Secret-Dienst) verschlüsselt je Mandat einen eigenen Datenschlüssel (`mandates.dataKey`). Mit
  dem Datenschlüssel sind der gesamte Inhalt (`mandates.content`) und die Werte aller
  Protokolleinträge des Mandats (`change_log.changes`) verschlüsselt.
- **Löschen**: Inhalt und Datenschlüssel werden in derselben Transaktion entfernt, in der der
  Protokolleintrag entsteht. Ohne Datenschlüssel sind alle Werte des Mandats unlesbar; die
  Einträge bleiben unverändert (R19, R20).
- **Wechsel**: Ein neuer Primärschlüssel im Schlüsselsatz wird für neue Datenschlüssel genutzt;
  frühere Schlüssel bleiben nur zum Lesen (FR-040). Ohne Schlüsselsatz startet die Anwendung
  nicht.
- **Kompromittierter Schlüssel** (FR-046): Wartungswerkzeug `MaintenanceApplication reencrypt`
  mit eigener Datenbankrolle `veraMaintenance`. Ablauf und Befehle:
  [docs/operations/maintenance.md](../operations/maintenance.md).

## Folgen

- Keine Suche oder Sortierung nach Inhalten in der Datenbank; die Liste sortiert nach
  Mandatsnummer, Inhalte werden je Seite entschlüsselt.
- Wer Laufzeit und Schlüsselsatz verwaltet, kann alle Mandate der Organisation lesen
  (Risikoakzeptanz R-04). Geht der Schlüsselsatz verloren, sind alle Mandate unlesbar (R-10):
  getrennte Sicherung und Probe der Wiederherstellung einschließlich Schlüssel (FR-041).
- Kontodaten und Sicherheitsereignisse sind nur auf Speicherebene verschlüsselt (R-05).

## Nachweise

`StoredDataEncryptionIT` (kein Klartext in Datenbank, fremder Schlüsselsatz und falscher
Datenschlüssel lesen nichts), `ErroneousDeletionIT`, `ObjectionIT` (Werte nach Löschung
unlesbar), `MaintenanceIT.reencrypts` (neue Datenschlüssel, gleiche Inhalte und
Protokollwerte), `DataProtectorTest`.

## Verworfen

Schlüssel je Vertrauensperson (nicht gewollt), MongoDB Queryable Encryption/CSFLE (native
Bibliothek, teils an Atlas gebunden), eigene JCA-Verschlüsselung, nur Speicherverschlüsselung,
Ändern von Protokolleinträgen beim Löschen.
