# Modulverträge – Ergänzung zu 001 bis 004

Ergänzt [001 modules.md](../../001-mandatsverwaltung/contracts/modules.md) bis
[004](../../004-aufbewahrung-loeschung/contracts/modules.md). Neu ist das Modul `export`
(research R1, R6).

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Änderung | eigene Daten (neu) |
|-------|-------------|----------|--------------------|
| `export` (neu) | `shared`, `audit`, `identity`, `mandate` | Aufträge, Erzeugung der Datei, Verschlüsselung, Download, Aufräumen | `exports`, Exportverzeichnis |
| `mandate` | `shared`, `protection`, `audit` | veröffentlicht `MandateExport`, `ExportScope`, `ExportKind`, `ExportedMandate`, `ExportedChange` | – |
| `audit` | `shared`, `protection` | veröffentlicht `ChangeLogExport` (nur für `mandate`); neue Ereignistypen | – |
| `identity` | `shared`, `audit` | `AccountRole.EXPORT`; veröffentlicht `AccountDirectory`; Ausnahme von `OWN_ACCOUNT` für `EXPORT`; Zugriffsregel `/api/exports/**` | – |
| `shared` | – | `UsageKind.EXPORT` | – |
| `retention` | unverändert | `RestoreFilter` sperrt zusätzlich `/api/exports/**` | – |

`mandate`, `audit` und `identity` kennen `export` nicht.

## `mandate`

```text
MandateExport                                   // nur Modul export
  void forEach(ExportScope scope, ExportKind kind, Consumer<ExportedMandate> sink)
ExportScope(Type type, @Nullable UserId owner, @Nullable LocalDate from, @Nullable LocalDate to)
ExportKind { TAX_AUDIT, FULL }
ExportedMandate(int mandateNumber, String status, boolean restricted, boolean reduced,
                Map<String, String> values, @Nullable UserId owner,
                List<ExportedChange> history)    // values: Feldpfade wie in mandate, dazu
                                                 // insuredSums.total und termination.*
ExportedChange(Instant occurredAt, String action, String field,
               @Nullable String oldValue, @Nullable String newValue)
```

- Liest je Mandat einmal, entschlüsselt in `mandate`, wählt Felder nach `RetentionFields`
  (`TAX_AUDIT`: nur pflichtige; `FULL`: alle vorhandenen) und filtert den Verlauf ebenso.
- `owner` nur bei `FULL`; bei `TAX_AUDIT` immer `null` (FR-004).
- Grabsteine, Fehlanlagen und widersprochene Mandate (`DELETED`) werden nie geliefert (FR-005).
- Läuft ohne Transaktion über einen Cursor in Gruppen zu 100.

## `audit`

```text
ChangeLogExport                                 // nur Modul mandate
  List<ChangeLogEntryValues> entries(String subjectId, WrappedDataKey key, Instant until)
ChangeLogEntryValues(UUID id, Instant occurredAt, ChangeAction action,
                     List<FieldChange> changes, boolean valuesRemoved)
```

## `identity`

```text
AccountDirectory                                // nur Modul export
  List<DirectoryAccount> trustedPersons()       // Rolle Vertrauensperson, auch gesperrte; ohne Faktoren
  Map<UserId, String> usernames(Set<UserId> ids)
DirectoryAccount(UserId id, String username)
```

## `export`

Veröffentlicht nichts. Intern: `ExportController` (`/api/exports/**`), `ExportService`
(Auftrag, Prüfungen, Passwort), `ExportJob` (Hintergrundthread), `ExportWriter` (JSON-Strom,
Schema, LIESMICH, Kontrollsummen), `ExportFormat` (Feldtabelle, Schema, deutsche Namen),
`EncryptedArchive` (zip4j), `ExportStore` (Verzeichnis, Teildateien), `ExportCleanup` (alle 15
Minuten, beim Start), `ExportPasswords`, `ExportEvents`.

## Architekturregeln (neu)

- Nur `export` darf `MandateExport` und `AccountDirectory` nutzen; nur `mandate` darf
  `ChangeLogExport` nutzen.
- `export` hängt nicht von `protection` ab (entschlüsselt nie selbst).
- Kein Klassenname, kein Logaufruf und keine Ausnahme in `export` enthält Werte von
  `ExportedMandate` (geprüft durch `ExportMarkerLeakIT`).
- zip4j wird nur in `export` verwendet.
