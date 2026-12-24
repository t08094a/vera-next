# Data Model: Eingaben als Entwurf auf dem Server sichern (025)

## Sammlung `mandate_drafts` (Modul `mandate`)

Ein Dokument je Konto und Formularziel (spec FR-003, research R4).

| Feld | Typ | Regel |
|------|-----|-------|
| `_id` | String (22 Zeichen, 128 Bit Zufall, Base64url wie Mandats-IDs) | vom Server beim ersten Sichern vergeben |
| `accountId` | String | Konto, das den Entwurf angelegt hat; nur dieses darf ihn sehen (FR-016) |
| `form` | Enum `DraftForm` | `MANDATE_CREATE`, `MANDATE_EDIT`, `BUILDING`, `POSITION`, `POSITION_GROUP` (FR-001) |
| `mandateId` | String oder `null` | bestehendes Mandat; `null` nur bei `MANDATE_CREATE` |
| `objectId` | String oder `null` | Gebäude, Position oder Positionsgruppe; `null` bei neuem Objekt und bei `MANDATE_*` |
| `targetKey` | String | `form` + `/` + (`mandateId` oder `new`) + `/` + (`objectId` oder `new` oder `-`); eindeutig mit `accountId` |
| `baseVersion` | long oder `null` | `version` des Mandats bei der ersten Sicherung seit dem letzten `SAVED`; bleibt bis zum nächsten `SAVED` unverändert, damit abweichende Felder bei jedem Fortsetzen markiert bleiben; `null` bei `MANDATE_CREATE` (FR-008) |
| `state` | Enum | `OPEN` oder `SAVED` (FR-007, research R4) |
| `dataKey` | WrappedDataKey | eigener Datenschlüssel, mit dem Schlüssel der Organisation verschlüsselt (research R2) |
| `values` | byte[] | verschlüsselte Formularwerte, Kontext `("mandate_drafts", _id)`; Klartext höchstens 32 KB |
| `label` | byte[] oder `null` | nur bei `MANDATE_CREATE`: verschlüsselter Name aus den Werten für „Meine Entwürfe“ |
| `createdAt` | Instant | erstes Sichern |
| `savedAt` | Instant | letztes Sichern; Sortierung „neueste zuerst“ |
| `boundAt` | Instant oder `null` | Zeitpunkt, zu dem ein Entwurf für ein neues Objekt nach dem Speichern an das angelegte Mandat bzw. Objekt gebunden wurde (FR-003) |

**Indizes**:

- eindeutig (`accountId`, `targetKey`)
- (`accountId`, `savedAt` absteigend) für die Liste
- (`mandateId`) für das Löschen mit dem Mandat

**Grenzen** (fest, FR-010):

- höchstens 500 Dokumente je `accountId`
- höchstens 32 KB Klartext je Entwurf
- höchstens 1.200 Sicherungen je Stunde und Konto (`UsageKind.DRAFT_SAVE`)

**Rechte der Datenbankrollen**:

| Rolle | Rechte | Zweck |
|---|---|---|
| App | `find`, `insert`, `update`, `remove` | Sichern, Lesen und Löschen der Entwürfe |
| Aufbewahrung | `find`, `remove` | Löschen der Entwürfe mit dem Mandat (FR-011) |
| Wartung | `find`, `update` | neu verschlüsseln bei der Schlüsselpflege (research R2) |

## Formularwerte (Klartext vor dem Verschlüsseln)

Flaches Objekt `{ "<feld>": "<text>" | true | false }` mit höchstens 80 Feldern. Verschachtelte Werte stehen als Pfad mit
Punkt im Schlüssel (`sums.buildings`). Erlaubte Felder und Höchstlängen legt `DraftForm` fest; die
Grundlage ist dieselbe Höchstlänge wie beim Speichern, ohne Angabe 40 Zeichen (research R3).

| Formular | Felder (Frontend-Werte) |
|---|---|
| `MANDATE_CREATE`, `MANDATE_EDIT` | `name`, `phone`, `mobile`, `email`, `street`, `houseNumber`, `postalCode`, `city`, `directDebit` (bool), `accountHolder`, `iban`, `validFrom`, `memberSince`, `documentsHandedOverOn`, `publicNote`, `internalNote`, `vatDeductible`, `commercialOperation` (bool), `sums.<Summe>` je Summe |
| `BUILDING` | `name` (nur der Name des Gebäudes; bei so kurzer Eingabe trotzdem Entwurf nach FR-001) |
| `POSITION` | Felder von `PositionForm` (`Values`), einschließlich Fahrzeug, Maschine, Ernte und Einzelstück |
| `POSITION_GROUP` | `insuredSum`, `kind`, `name`, `sortOrder`, `buildingId` |

Fachliche Regeln gelten nicht. Steuerzeichen sind verboten, außer Zeilenumbrüchen in
`publicNote`, `internalNote` und `description`.

## Abgeleiteter Zustand (beim Lesen, research R4)

| Zustand | Bedingung | Fortsetzen |
|---|---|---|
| `MANDATE_ARCHIVED` | Mandat archiviert | nein, nur verwerfen |
| `OBJECT_DELETED` | `objectId` gesetzt und das Objekt fehlt im Inhalt des Mandats | nein, nur verwerfen |
| `SAVED` | gespeicherter Zustand `SAVED` | ja |
| `OPEN` | sonst | ja |

Dazu der Hinweis `mandateChanged`, wenn die `version` des Mandats größer als `baseVersion` ist
(FR-008).

## Lebenszyklus

```text
(kein Entwurf) --erste Sicherung--> OPEN --Formular gespeichert (POST saved)--> SAVED (neues Objekt: an Mandat/Objekt gebunden, targetKey neu)
OPEN/SAVED --weitere Sicherung--> OPEN
OPEN/SAVED --Löschen durch das Konto--> (gelöscht)
jeder Zustand --Mandat reduziert, eingeschränkt, gelöscht, irrtümlich gelöscht--> (gelöscht, gleiche Transaktion)
Mandat archiviert --> abgeleitet MANDATE_ARCHIVED; wieder aktiv --> vorheriger Zustand
Objekt gelöscht --> abgeleitet OBJECT_DELETED
```

Kein automatisches Löschen nach Frist oder beim Speichern (FR-009). Das Löschen von Konten gibt
es heute nicht (FR-012). Das Feature, das es einführt, löscht alle Dokumente mit dieser
`accountId`.

## Konto (Modul `identity`, ergänzt)

| Feld | Typ | Regel |
|------|-----|-------|
| `lastLogoutAt` | Instant oder `null` | Zeitpunkt des letzten ausdrücklichen Abmeldens (research R5) |

## Sitzung (Modul `identity`, ergänzt)

| Attribut | Typ | Regel |
|---|---|---|
| `vera.login.previousExpired` | boolean | bei der Anmeldung gesetzt: vorige Anmeldung vorhanden und danach keine Abmeldung (research R5) |

## Nutzungsgrenze und Ereignisse

- `UsageKind.DRAFT_SAVE`: 1.200 je Stunde und Konto, fest.
- `SecurityEventType.DRAFT_NOT_ACCESSIBLE`: Details nur `draftId` (bzw. `targetKey` ohne Werte), kein Inhalt.
- Kein Eintrag im Änderungsprotokoll, kein Export (FR-017).
