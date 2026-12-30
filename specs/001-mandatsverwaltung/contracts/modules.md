# Modulverträge

Basispaket `de.vera.next`. Jedes Modul veröffentlicht nur die Typen in seinem Wurzelpaket;
alles unter `internal` ist privat. `ApplicationModules.verify()` prüft das in der CI.

## Abhängigkeiten (azyklisch)

| Modul | darf nutzen | Verantwortung | eigene Daten |
|-------|-------------|---------------|--------------|
| `shared` | – | kleine, stabile Grundtypen | – |
| `protection` | `shared` | Ver- und Entschlüsselung | Schlüsselsatz (Konfiguration) |
| `audit` | `shared`, `protection` | Änderungsprotokoll, Sicherheitsereignisse | `change_log`, `security_events` |
| `identity` | `shared`, `audit` | Konten, Anmeldung, Passkeys, Sitzungen, Zugriffsregeln | `accounts`, `passkeys`, `login_throttles`, `known_devices`, `sessions` |
| `mandate` | `shared`, `protection`, `audit` | Mandate | `mandates`, `sequences` |
| `web` | `shared`, `audit` | Fehlerantworten, Sicherheitsheader, Korrelations-ID, Mengenbegrenzung | `usage_limits` |
| `office` | `shared`, `audit`, `identity`, `mandate`, `trustedperson` | Meldungen an die Geschäftsstelle und ihr Bearbeitungsstand (046) | `office_notices` |
| `question` | `shared`, `protection`, `audit`, `identity`, `trustedperson`, `mandate` | Fragen an die Geschäftsstelle und ihre Antworten (050) | `office_questions` |
| `monitoring` | `shared` | Messwerte für den Betrieb am eigenen Anschluss (035) | – |
| `maintenance` | `shared`, `identity`, `mandate`, `audit`, `trustedperson`, `question` | Wartungswerkzeug des Betreibers ohne Web-Server (FR-046, FR-055) | – |

`mandate` und `identity` kennen sich nicht. Beide nutzen den Principal-Typ aus `shared`.

## `shared`

- `UserId`
- `AuthenticatedUser { UserId id(); }`
- `Authorities`: Konstanten für Rolle `TRUSTED_PERSON` (Vertrauensperson) und die Anmeldefaktoren
- Fachliche Ausnahmen: `ResourceNotAccessibleException`, `StateConflictException(code)` bzw.
  `StateConflictException(code, mandateId)` (z. B. `ALREADY_CREATED`),
  `ValidationFailedException(errors)` (→ 422)

## `protection`

```text
DataProtector
  WrappedDataKey newDataKey()          // je Mandat, mit dem Schlüssel der Organisation verschlüsselt (R20)
  byte[] encrypt(byte[] plaintext, WrappedDataKey key, ProtectionContext context)
  byte[] decrypt(byte[] ciphertext, WrappedDataKey key, ProtectionContext context)   // Fehler bei falschem Kontext
ProtectionContext(String dataType, String documentId)
```

## `audit`

```text
ChangeLog
  void record(ChangeRecord record)   // nur innerhalb einer laufenden Transaktion (MANDATORY)
ChangeRecord(ChangeActor actor,          // Benutzer oder SYSTEM
             String subjectType, String subjectId, ChangeAction action,   // subjectId = Mandats-ID (Base64url)
             List<FieldChange> changes, WrappedDataKey valueKey,
             Map<String, String> details, Instant occurredAt)   // details nur bei OBJECTED
FieldChange(String field, String oldValue, String newValue)       // toString() ohne Werte; bei DELETED/OBJECTED ohne Werte

ChangeLogMaintenance                 // nur Wartungswerkzeug, Rolle veraMaintenance (FR-046)
  int reencryptValues(String subjectId, WrappedDataKey from, WrappedDataKey to)   // MANDATORY, mit Gleichheitsprüfung

SecurityEventLog
  void record(SecurityEvent event)   // eigene Schreiboperation, übersteht Rollbacks;
                                     // wirft SecurityEventNotRecordedException
```

- Schlägt `record` im Änderungsprotokoll fehl, wird die fachliche Transaktion verworfen.
- Kann eine erfolgreiche Anmeldung nicht protokolliert werden, wird sie verweigert. Abweisungen
  bleiben bestehen; der Ausfall erscheint im technischen Log.
- `mandate` meldet Lesezugriffe (`MANDATE_LIST_READ`, `MANDATE_READ`, seit 026 `POSITION_SEARCHED`) über `SecurityEventLog`,
  bevor Daten ausgegeben werden; schlägt das fehl, endet die Anfrage mit einem Fehler.

## `identity`

```text
AccountProvisioning
  UserId provision(String username, char[] startPassword, Instant setupDeadline)   // ≤ 7 Tage

SessionTermination                                   // Betreiberwartung (FR-055)
  int terminateFor(String username)                  // beendet alle Sitzungen des Kontos, vergisst ihre Geräte
  int terminateAll()                                 // beendet alle Sitzungen, vergisst alle Geräte
```

`AccountProvisioning` dient nur dem Testdaten-Aufbau (Quellsatz `localDev`, nicht im
Produktivartefakt) und Tests. `SessionTermination` nutzt das Wartungswerkzeug des Betreibers.
Für beides gibt es bewusst keinen HTTP-Endpunkt.

Zugriffsregel: `/api/auth/**`, `/api/account/**`, `/webauthn/**` und `/login/webauthn` gemäß [openapi.yaml](openapi.yaml); jede andere `/api/**`-Anfrage
verlangt Rolle `TRUSTED_PERSON` **und** beide Faktoren; alles nicht ausdrücklich Erlaubte wird
verweigert. `mandate` prüft Rolle und Zuständigkeit zusätzlich selbst am Service.

## `web`

```text
UsageLimiter                                       // FR-056
  void consume(UserId user, UsageKind kind)        // wirft bei überschrittener Grenze
  void requireAvailable(UserId user, UsageKind kind) // prüft ohne zu zählen; wirft an der Grenze
```

Anlage, Änderung, Kündigung, Ausschluss, Rücknahme, Löschung und Widerspruch rufen `consume` innerhalb ihrer Transaktion auf; speichert
nichts, zählt nichts. Die Anlage ruft vorher `requireAvailable` auf, damit eine abgewiesene Anlage keine
Mandatsnummer verbraucht (research R8). Die Schnittstelle liegt in `shared`, die Umsetzung in `web`.

## `mandate`

```text
MandateKeyMaintenance                // nur Wartungswerkzeug (FR-046)
  Report reencryptAll()              // neuer Datenschlüssel je Mandat, Inhalt und Protokollwerte neu verschlüsselt
```

Sonst keine Java-API für andere Module; fachlicher Zugang nur über HTTP. Jeder Datenzugriff filtert nach
`ownerId` des angemeldeten Benutzers. Gelöscht werden nur Fehlanlagen und widersprochene Mandate durch
Entfernen von Inhalt und Mandatsschlüssel (FR-066 bis FR-068, R20). Ein
zeitgesteuerter Lauf im Modul speichert fällige Archivierungen (FR-065).

## Ereignisse

Keine Domain-Ereignisse in diesem Feature.

## `maintenance`

Eigener Einstiegspunkt `MaintenanceApplication` ohne Web-Server und ohne Archivierungslauf, mit
der Datenbankrolle `veraMaintenance` (`deploy/mongodb/maintenance-role.js`; erbt die Rechte der
Anwendung und darf zusätzlich `change_log` ändern). Befehle: `sessions --user NAME`,
`sessions --all`, `reencrypt`. Jede Durchführung wird als Sicherheitsereignis ohne Benutzer
protokolliert (`SESSIONS_TERMINATED`, `KEY_MAINTENANCE_PERFORMED`). Der Befehlsläufer existiert
nur, wenn ein Befehl gesetzt ist, also nie in der Webanwendung.

## Ergänzung Feature 002

Die Abhängigkeiten zwischen Modulen bleiben unverändert. Die Erweiterungen von `shared`,
`audit`, `identity` und `maintenance` beschreibt
[002 contracts/modules.md](../../002-kontofreigabe/contracts/modules.md): Rollenmenge
`AccountRole`, `SetupCodes`, Ereignisse mit Details und Ablauf, Wartungsbefehle `setup-code` und
`admin grant|revoke`. Die Zugriffsregel oben gilt jetzt je Rolle: `/api/admin/**` verlangt
`ADMINISTRATOR`, übrige fachliche `/api/**` verlangen `TRUSTED_PERSON`.

## Ergänzung Feature 003

Die Abhängigkeiten zwischen Modulen bleiben unverändert; es entsteht kein neues Modul. Die
Erweiterungen beschreibt [003 contracts/modules.md](../../003-kontoverwaltung/contracts/modules.md):
`UsageKind.ACCOUNT_LOCK` und `RESET_CODE_CREATE` in `shared`, neue Ereignistypen in `audit`,
`AccountAdministration` (`lock`, `unlock`, `createResetCode`) in `identity` für die
Wartungsbefehle `lock`, `unlock` und `reset-code`. Zusätzliche Architekturregeln: die Pakete
`identity.internal.administration` und `identity.internal.reset` nutzen keine Typen aus
`mandate`; die Kontenübersicht enthält keine Faktoren und keine Mandatsangaben; `maintenance`
nutzt nur veröffentlichte Schnittstellen von `identity`; Produktionscode legt keine Konten mit
Startpasswort an (`ModuleStructureTest`).

## Ergänzung Feature 004

Neues Modul `retention` (nutzt `shared`, `audit`, `identity`, `mandate`); `mandate` und
`audit` kennen es nicht. Neue veröffentlichte Schnittstellen: `MandateRetention`,
`DueMandate`, `DueRule` in `mandate` (nur für `retention`), `ChangeLogRetention` in `audit`
(nur für `mandate`), `RecentReauthentication` in `identity`. Den Filter, der
`/api/mandates/**` während einer Wiederherstellung mit 503 beantwortet, registriert
`retention`. Der Löschlauf ist ein eigener Prozess `RetentionApplication` mit der Rolle
`veraRetention`. Einzelheiten:
[004 contracts/modules.md](../../004-aufbewahrung-loeschung/contracts/modules.md).

## Ergänzung Feature 005

Neues Modul `export` (nutzt `shared`, `audit`, `identity`, `mandate`); `mandate`, `audit` und
`identity` kennen es nicht. Neue veröffentlichte Schnittstellen: `MandateExport`, `ExportScope`,
`ExportKind`, `ExportedMandate`, `ExportedChange` in `mandate` (nur für `export`),
`ChangeLogExport` mit `ChangeLogEntryValues` in `audit` (nur für `mandate`), `AccountDirectory`
mit `DirectoryAccount` und die Rolle `AccountRole.EXPORT` in `identity`, `UsageKind.EXPORT` in
`shared`. `/api/exports/**` verlangt die Rolle `EXPORT`; der `RestoreFilter` aus `retention`
sperrt diese Pfade während einer Wiederherstellung. zip4j nutzt nur `export`
(`ModuleStructureTest`). Einzelheiten:
[005 contracts/modules.md](../../005-export-finanzbehoerde/contracts/modules.md).

## Ergänzung Feature 006

Neues Modul `organisation` (nutzt `shared`, `audit`, `identity`); `identity` kennt es nicht.
`identity` veröffentlicht die Ports `InvitationPrerequisite` (Einladungscodes erst mit
Organisation) und `ContextWordSource` (Wörter der Organisation für die Passwortregel);
`organisation` setzt beide um und veröffentlicht `OrganisationDirectory`, `PublicOrganisation`
und `AccessContact`. Neue Ereignistypen `ORGANISATION_CREATED`, `ORGANISATION_CHANGED` in
`audit`. `GET /api/organisation` ist ohne Anmeldung erreichbar, `/api/admin/organisation/**` nur
für Administratoren. Einzelheiten:
[006 contracts/modules.md](../../006-organisation/contracts/modules.md).

## Ergänzung Feature 007

Neues Modul `banking` (nutzt `shared`, `audit`); `mandate` nutzt zusätzlich `banking`.
`banking` veröffentlicht `IbanRules`, `IbanViolation`, `BankDirectory` und `Bank`; `mandate`
prüft die IBAN damit und nennt die Bank im Antwortfeld `bank`. Neue Ereignistypen
`BANK_DIRECTORY_UPDATED`, `BANK_DIRECTORY_REJECTED` in `audit`. `GET /api/bank-directory` nur
für Vertrauenspersonen; `/api/admin/bank-directory/notices/**` (Hinweis zu R-20) nur für
Administratoren. Einzelheiten:
[007 contracts/modules.md](../../007-iban-pruefung/contracts/modules.md).

## Ergänzung Feature 010

`mandate` nutzt zusätzlich `organisation`, und zwar nur die veröffentlichte Schnittstelle
`TodayVatRates`: Beim Wechsel auf optierend prüft `mandate` damit den Satz, mit dem die
Positionsbeträge umgerechnet werden (010 FR-030). `organisation` hängt nicht von `mandate` ab.

## Ergänzung Feature 027

`mandate` veröffentlicht für das Modul `contribution`:

- `ContributionMandates.forEachRunning(referenceDate, cutoff, sink)`: laufende Mandate an einem Tag, mit
  der Gesamtsumme am Bezugstag und, wenn gewünscht, am Stichtag; auch inzwischen archivierte.
- `ContributionCutoffs.between(first, last)`: Stichtage der Wirtschaftsjahre für den Hinweis beim
  Abschluss einer Version. `contribution` implementiert die Schnittstelle, `mandate` nutzt sie; ohne
  Implementierung gibt es keine Stichtage. Die Abhängigkeit bleibt `contribution` → `mandate`.

Einzelheiten: [027 contracts/api.md](../../027-beitragsregel-stichtag/contracts/api.md).

## Ergänzung Feature 030

Keine neue Abhängigkeit zwischen Modulen. `audit` kennt zusätzlich die Vorgangsarten
`TERMINATION_RECORDED_IN_ERROR`, `REVOCATION_RECORDED_IN_ERROR`, `LETTER_STORED`, `LETTER_REPLACED` und
`LETTER_REMOVED`, `shared` die Nutzungsart `LETTER_CHANGE` (100 je Kalendertag). Die Sammlung
`mandate_letters` gehört dem Modul `mandate`; `retention` löscht sie nur über dessen Schnittstelle.

## Ergänzung Feature 037

Neues Modul `catalog` (nutzt `shared`, `audit`, `mandate`); `mandate` kennt es nicht. `mandate`
veröffentlicht dafür:

- `TemplateRules`, `TemplateProperties` und `LegacyTemplate`: Prüfung einer Vorlage nach den Regeln für
  Positionen, Reihenfolge und mitgelieferte Liste des Altsystems.
- `PositionTemplates` (Port): vorhandene Vorlagen, IDs zu Artikelnummern des Altsystems und heutige Titel.
  `catalog` implementiert die Schnittstelle, `mandate` nutzt sie; ohne Implementierung gibt es keine
  Vorlagen.

Neuer Ereignistyp `POSITION_TEMPLATES_CHANGED` in `audit`, neue Nutzungsart `TEMPLATE_CHANGE` in `shared`.
`GET /api/position-templates` nur für Vertrauenspersonen, `/api/admin/position-templates/**` nur für
Administratoren. Einzelheiten: [037 contracts/api.md](../../037-auswahllisten-positionen/contracts/api.md).

## Ergänzung Feature 040

`mandate` nutzt zusätzlich `reference` (ADR 0035). `reference` veröffentlicht dafür `GrainPrices` mit `GrainPriceIssue` und
`Grain`, nur lesend; `reference` kennt `mandate` nicht. `organisation` veröffentlicht `SumReviewRules` mit `SumReviewRule`.
`audit` kennt zusätzlich die Vorgangsart `SUMS_REVIEWED`. Einzelheiten:
[040 contracts/api.md](../../040-erinnerung-ueberpruefung/contracts/api.md).

## Ergänzung Feature 041

Neues Modul `annex` (nutzt `shared`, `audit`, `identity`, `organisation`); es kennt weder `mandate` noch `contribution`. Es
veröffentlicht:

- `Annexes`: erzeugt eine Anlage mit der Fassung zu einem Zeitpunkt oder das SEPA-Lastschriftmandat von heute. Genutzt von
  `mandate`, das vorher das Recht am Mandat prüft.
- `AnnexCreditor` (Port): Name und Gläubiger-ID des Zahlungsempfängers. `contribution` implementiert die Schnittstelle, `annex` nutzt
  sie; ohne Implementierung fehlt der Zahlungsempfänger.

Neue Abhängigkeiten: `mandate` → `annex`, `contribution` → `annex`. Neuer Ereignistyp `ANNEX_TEXT_PUBLISHED` in `audit`, neue
Nutzungsart `ANNEX_TEXT_PUBLISH` in `shared`. `/api/admin/annexes/**` nur für Administratoren. Einzelheiten:
[041 contracts/api.md](../../041-anlagen-antrag/contracts/api.md).

## Ergänzung Feature 044

Keine neue Abhängigkeit zwischen Modulen. `mandate` veröffentlicht `SignedCertificates`: Angaben und Inhalt der unterschriebenen
Versicherungsscheine einer Version, für #78. Die Schnittstelle prüft weder Person noch Rolle und schreibt kein Protokoll; das muss der
Aufrufer vorher tun. `audit` kennt zusätzlich die Vorgangsarten `SIGNED_DOCUMENT_STORED` und `SIGNED_DOCUMENT_REMOVED`, `shared` die
Nutzungsart `SIGNED_DOCUMENT_CHANGE` (100 je Kalendertag). Die Sammlung `signed_documents` gehört dem Modul `mandate`; `retention` löscht
sie nur über dessen Schnittstelle. Einzelheiten: [044 contracts/api.md](../../044-unterschriebene-dokumente/contracts/api.md).

## Ergänzung Feature 046

Neues Modul `office` (nutzt `shared`, `audit`, `identity`, `mandate`, `trustedperson`); es veröffentlicht nichts, und `mandate` kennt es
nicht. `mandate` veröffentlicht dafür:

- Ereignisse `VersionClosed`, `TerminationChanged`, `MandateRemoved` und `QueryAnswered`, synchron in der Transaktion der Änderung.
- `ReportedMandates`: Angaben einer abgeschlossenen Version ohne Positionen und die Seite „Versicherungsschein“.
- `OfficeQueries`: Rückfragen der Geschäftsstelle. Die Sammlung `mandate_queries` gehört `mandate`.

`identity` kennt zusätzlich die Rollen `OFFICE_MANAGER` und `OFFICE_CLERK`. Neue Ereignistypen `OFFICE_*` in `audit`, neue
Nutzungsarten `OFFICE_READ`, `OFFICE_CHANGE` und `QUERY_ANSWER` in `shared`. `/api/office/**` nur für diese Rollen, ändernd nur
`OFFICE_MANAGER`. Einzelheiten: [046 contracts/api.md](../../046-geschaeftsstelle-meldungen/contracts/api.md).

## Ergänzung Feature 048

`mandate` veröffentlicht für `catalog` das Ereignis `PositionProposed` (synchron in der Transaktion der Änderung) und `FreePositions`:
Positionen ohne eigene Vorlage aus allen laufenden Mandaten mit festen Feldern. Rolle und Protokoll sind Sache des Aufrufers. Der Port
`PositionTemplates` nennt zusätzlich zugeordnete Vorlagen und offene Vorschläge. `catalog` nutzt zusätzlich `identity` und `trustedperson` für die Namen der
Vertrauenspersonen. Die Sammlungen `position_template_proposals` und `position_assignments` gehören `catalog`.

Neuer Ereignistyp `OTHER_POSITIONS_READ` in `audit`, neue Nutzungsarten `TEMPLATE_PROPOSAL` (50 je Kalendertag) und
`OTHER_POSITIONS_READ` (60 je 10 Minuten) in `shared`. `/api/position-proposals/**` nur für Vertrauenspersonen,
`/api/office/position-proposals/**` und `/api/office/other-positions/**` nur für `OFFICE_MANAGER` und `ADMINISTRATOR`. Einzelheiten:
[048 contracts/api.md](../../048-sonstige-positionen/contracts/api.md).

## Ergänzung Feature 049

Keine neue Abhängigkeit zwischen Modulen. Die Zuständigkeit ändert nur `mandate` selbst; keine Schnittstelle bietet das anderen Modulen an.

- `mandate` veröffentlicht das Ereignis `MandatesTransferred` (mit `TransferReason`), synchron in der Transaktion der Annahme. `office` macht
  daraus eine Meldung `TRANSFERRED`. Die Sammlung `mandate_transfers` gehört `mandate`.
- `identity.AccountDirectory` nennt zusätzlich `availableTrustedPersons`, `lockedAccounts` und `locked`.
- `audit` kennt zusätzlich die Vorgangsart `TRANSFERRED` und die Ereignistypen `MANDATE_TRANSFERS_READ` und `MANDATE_TRANSFER_CHANGED`, `shared` die
  Nutzungsarten `TRANSFER_CHANGE` (50 je Kalendertag) und `TRANSFER_READ` (300 je 10 Minuten).

`/api/mandates/transfers/**` nur für Vertrauenspersonen, `/api/absence-transfers/**` nur für `OFFICE_MANAGER` und `ADMINISTRATOR`. Einzelheiten:
[049 contracts/api.md](../../049-mandate-uebergeben/contracts/api.md).

## Ergänzung Feature 050

Neues Modul `question` (nutzt `shared`, `protection`, `audit`, `identity`, `trustedperson`, `mandate`). Es liest `ReportedMandates` und hört auf
`MandateRemoved`; `mandate` kennt es nicht. Es veröffentlicht `QuestionKeyMaintenance` für `maintenance`. Die Sammlung `office_questions` gehört `question`.

`shared` bekommt `RandomIds`, `TextCharacters`, `LoggedIn` und `RequestOrigin` sowie die Nutzungsarten `QUESTION_ASK` (20 je Kalendertag), `QUESTION_REPLY` (100 je
Kalendertag) und `QUESTION_READ` (300 je 10 Minuten), `audit` die Ereignistypen `QUESTIONS_READ` und `QUESTION_CHANGED`.

`/api/questions/**` nur für Vertrauenspersonen, `/api/office/questions/**` für `OFFICE_MANAGER` und `OFFICE_CLERK`, auch ändernd. Einzelheiten:
[050 contracts/api.md](../../050-fragen-geschaeftsstelle/contracts/api.md).
