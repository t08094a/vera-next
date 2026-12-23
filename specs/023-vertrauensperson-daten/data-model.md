# Data Model: Angaben der Vertrauensperson (023)

## Sammlung `trusted_person_details` (Modul `trustedperson`)

Ein Dokument je Konto mit der Rolle Vertrauensperson. Es entsteht beim ersten Speichern. Ohne
Dokument gelten die Angaben als leer und unvollständig.

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | String | Konto-ID (`UserId`) |
| `version` | long | beginnt bei 0, steigt mit jedem Speichern; Grundlage für `STALE_VERSION` (FR-010) |
| `complete` | boolean | `true`, wenn Name und Telefon gespeichert sind (FR-002, FR-007) |
| `dataKey` | `WrappedDataKey` | eigener Datenschlüssel des Kontos (research R2) |
| `content` | binary | `TrustedPersonDetails` als JSON, verschlüsselt mit `dataKey`; Kontext `TRUSTED_PERSON_DETAILS` + `_id` |
| `updatedAt` | Instant | Zeitpunkt der letzten Änderung |

Index: nur `_id`. Datenbankrolle der Anwendung: Lesen, Einfügen, Ändern; kein Löschen, denn das
Löschen von Konten ist nicht Teil dieses Features.

## `TrustedPersonDetails` (Inhalt, entschlüsselt)

Für alle Texte gilt: Leerzeichen am Rand werden entfernt, und leer gilt als fehlend. Erlaubt sind
Buchstaben, Ziffern, Satzzeichen, Symbole und Leerzeichen nach Unicode. Steuerzeichen und
Zeilenumbrüche sind verboten. Bei einem Fehler gibt es einen Feldfehler und keine Korrektur
(FR-004).

| Feld | Pflicht | Regel (wie 001 data-model.md) |
|------|---------|-------------------------------|
| `name` | ja | ≤ 200 |
| `phone` | ja | ≤ 30; `[0-9 +\-/()]` |
| `mobile` | nein | ≤ 30; `[0-9 +\-/()]` |
| `email` | nein | gültiges Format, ≤ 254 |
| `address` | nein | ganz oder gar nicht: `street` ≤ 200, `houseNumber` ≤ 20, `postalCode` genau 5 Ziffern, `city` ≤ 200 |
| `bankAccount` | nein | ganz oder gar nicht: `accountHolder` ≤ 200, `iban` Großbuchstaben ohne Leerzeichen nach `IbanRules` (007) |

Fehlercodes je Feld: `REQUIRED`, `TOO_LONG`, `INVALID_CHARACTERS`, `INVALID_FORMAT`,
`INCOMPLETE` (Anschrift oder Bankverbindung nur teilweise), `INVALID_IBAN`.

## Änderungsprotokoll (Modul `audit`, Sammlung `change_log`)

| Feld | Wert |
|------|------|
| `subjectType` | `TRUSTED_PERSON` (neu) |
| `subjectId` | Konto-ID |
| `action` | `CREATED` beim ersten Speichern, sonst `UPDATED` |
| `changes` | je geändertem Feld `FieldChange(field, old, new)`; Felder `name`, `phone`, `mobile`, `email`, `address`, `bankAccount.accountHolder`, `bankAccount.iban` |
| Werte | verschlüsselt mit `dataKey` des Kontos; `bankAccount.iban` nur gekürzt (Länderkennung + `…` + letzte 4 Stellen) |

## Sicherheitsereignisse (Modul `audit`)

| Typ | Wann | Details |
|-----|------|---------|
| `TRUSTED_PERSON_BANK_ACCOUNT_CHANGED` (neu) | Bankverbindung hinzugefügt, geändert oder entfernt (FR-006) | `action`: `ADDED`, `CHANGED` oder `REMOVED`; keine IBAN, kein Kontoinhaber |
| `TRUSTED_PERSON_DETAILS_UNREADABLE` (neu) | gespeicherte Angaben lassen sich nicht entschlüsseln (FR-011) | keine Inhalte |
| `ACCESS_DENIED` (vorhanden) | fremde Rolle ruft die Pflege auf (FR-005) | wie bisher |

## Nutzungsgrenze (Modul `shared`/`web`)

`UsageKind.TRUSTED_PERSON_DETAILS_SAVE`: höchstens 60 Speichervorgänge je Stunde und Konto, im
Stundenfenster wie `LOGO_UPLOAD` (022). Die Grenze ist fest, keine Einstellung (FR-010).

## Aufbewahrung

Angaben und Verlauf bleiben, solange das Konto besteht (FR-011). Neue Zeilen in
`docs/data-retention.md` und `docs/operations/security-inventory.md`.

## Ereignis `TrustedPersonDetailsCompleted` (veröffentlicht)

Es enthält `UserId accountId` und wird nach dem Commit veröffentlicht, wenn `complete` von
`false` (oder fehlendem Dokument) auf `true` wechselt. `VersionBootstrap` hört darauf (research
R5).

## Kontenübersicht (Modul `identity`)

`ManagedAccountView` bekommt zusätzlich `contactName` und `contactPhone`, beide `@Nullable`. Sie
kommen aus `AccountContactSource`, einem neuen Port in `identity`, den `trustedperson` umsetzt
(research R6).

## Versicherungsschein (Modul `mandate`)

`DocumentInput.trustedPerson` wird zu `TrustedPersonLine(name, phone, @Nullable mobile,
@Nullable email)` (research R4). Gespeichert wird nur das PDF der Version, wie in 021.

## Zustände

Für die Sperre zählt `complete` zusammen mit einem lesbaren Inhalt: Lässt sich `content` nicht
entschlüsseln, gilt die Vertrauensperson als unvollständig (spec FR-011, research R5). Es gibt
keine weiteren Zustände: Ein gesperrtes oder
zurückgesetztes Konto behält seine Angaben (Randfall in spec.md).
