# Research: Angaben der Vertrauensperson (023)

Grundlage: [spec.md](spec.md), Stand nach `/speckit-clarify` am 2026-12-23.

## R1 Neues Modul `trustedperson`

**Decision**: Die Angaben gehören einem neuen Modul `trustedperson` (Paket
`de.vera.next.trustedperson`). Erlaubte Abhängigkeiten: `shared`, `audit`, `protection`,
`identity`, `banking`. Veröffentlicht:

- `TrustedPersonContact`: für `mandate`; `contact(UserId)` (Name, Telefon, Mobil, E-Mail) und
  `complete(UserId)`.
- `TrustedPersonDetailsCompleted`: Ereignis, wenn Name und Telefon erstmals vollständig
  gespeichert sind.
- `TrustedPersonKeyMaintenance`: für das Wartungswerkzeug.

`identity` bekommt den Port `AccountContactSource` (Name und Telefon je Konto für die
Kontenübersicht). `trustedperson` setzt ihn um, so wie `organisation` heute `ContextWordSource`
umsetzt. `mandate` darf zusätzlich `trustedperson` nutzen.

**Rationale**: `identity` ist Anmeldung und Zugang. Kontaktdaten und Bankverbindung sind eine
andere fachliche Fähigkeit mit eigenen Schutzregeln (Constitution III). Der umgekehrte Port
vermeidet einen Zyklus zwischen `identity` und `trustedperson`. Spätere Einstellungen der
Vertrauensperson, etwa die Profile aus #71, passen in dasselbe Modul.

**Alternatives considered**:

- In `identity` am Konto: würde Anmeldedaten und personenbezogene Stammdaten vermischen, und die
  Kontosammlung hat eigene Datenbankrollen.
- In `mandate`: Die Angaben gehören nicht zu einem Mandat, und `identity` könnte sie für die
  Kontenübersicht nicht lesen.

## R2 Ablage verschlüsselt mit eigenem Datenschlüssel

**Decision**: Die Sammlung `trusted_person_details` enthält ein Dokument je Konto (`_id` =
Konto-ID). Alle Angaben liegen als ein Chiffretext vor, verschlüsselt mit einem eigenen
Datenschlüssel je Konto über `DataProtector`; der Kontext ist `TRUSTED_PERSON_DETAILS` und die
Konto-ID. Im Klartext stehen nur `version`, `complete` (Name und Telefon vorhanden), `dataKey` und
`updatedAt`.

**Rationale**: Die Angaben sind personenbezogen, die Bankverbindung ist besonders schutzwürdig.
Die Mandatsinhalte sind genauso geschützt (001 FR-030, ADR 0005). `complete` im Klartext dient
der Kontenübersicht und dem Hinweis in der Oberfläche; das Feld verrät nichts außer der
Vollständigkeit. Für die Sperre genügt es nicht (R5).

**Alternatives considered**:

- Nur die IBAN verschlüsseln: Telefon, E-Mail und Anschrift wären dann im Klartext, anders als
  dieselben Felder im Mandat.
- Den Schlüssel des Organisationsschlüssels direkt nehmen: Die Schlüsselpflege ist pro
  Datenschlüssel gebaut (KeyMaintenance), ein eigener Schlüssel je Konto passt dazu.

## R3 Verlauf im Änderungsprotokoll

**Decision**: Jede Änderung schreibt in derselben Transaktion einen `ChangeRecord` mit
`subjectType` `TRUSTED_PERSON` und `subjectId` = Konto-ID. Die Werte werden mit dem
Datenschlüssel des Kontos verschlüsselt. Die IBAN steht dort nur gekürzt (`DE…1234`), der
Kontoinhaber im Klartext des Protokolls, also verschlüsselt. Die Vertrauensperson liest ihren
Verlauf über `ChangeLogExport.entries`; dessen Nutzung wird auf `trustedperson` erweitert.
`TrustedPersonKeyMaintenance` verschlüsselt Angaben und Protokollwerte bei der Schlüsselpflege
neu (`ChangeLogMaintenance.reencryptValues`). `MaintenanceOperations` ruft sie nach den Mandaten
auf.

**Rationale**: Es gibt ein Änderungsprotokoll für alle fachlichen Änderungen (001 FR-033 bis
FR-036). Es ist nur einfügbar (R9 aus 001) und verschlüsselt die Werte. Ohne Protokolleintrag
gibt es keine Änderung.

**Alternatives considered**: Eine eigene Verlaufssammlung wie beim Briefkopf (006). Die Werte des
Briefkopfs sind öffentlich, die der Vertrauensperson nicht; eine eigene Sammlung bräuchte
Verschlüsselung, Rollen und Schlüsselpflege ein zweites Mal.

## R4 Angaben im Versicherungsschein

**Decision**: `DocumentInput.trustedPerson` wird von der Benutzerkennung (String) zu einem Record
`TrustedPersonLine(name, phone, mobile, email)`. `VersionDocuments.input` holt ihn beim Abschluss
über `TrustedPersonContact.contact(owner)`. Gespeichert wird nichts zusätzlich: Das PDF wird beim
Abschluss erzeugt und unveränderlich mit der Version gespeichert (021 FR-002, FR-015). Damit sind
die Angaben zum Abschluss festgehalten (FR-003).

`InsuranceDocument.fields` zeigt in Zeile 1 Name und Telefon. Darunter folgt eine Zeile nur mit
den gefüllten Feldern: „E-Mail Vertrauensperson“ über die ersten drei Spalten und „Mobil
Vertrauensperson“ unter dem Telefon der Vertrauensperson. Ist nur ein Feld gefüllt, reicht es über
alle vier Spalten. Sind beide leer, entfällt die Zeile.

**Nachtrag bei der Umsetzung (Jochen 2026-12-23, Option B):** Seite 1 hatte mit den längsten
Eingaben keine Reserve; schon eine zusätzliche Zeile nur mit Mobil schob die Unterschriften auf
Seite 2. Gemessen: Mobil und E-Mail in der Zelle des Telefons hätten die E-Mail auf 50 Zeichen
begrenzt (Option A, abgelehnt). Umgesetzt ist die eigene Zeile mit engerem Feldblock:
Zeilenabstand der Felder und ihrer Beschriftungen 1,15 statt 1,5 der Schriftgröße, Innenabstand
2 statt 3 Punkt, Schrift weiter 9 Punkt. 1,2 reichte nicht; 1,15 ist die mildeste geprüfte
Verdichtung. Der Test „längste Eingaben“ aus 021 wird erweitert: Name mit 200 Zeichen,
Telefon und Mobil mit je 30, E-Mail mit 254 Zeichen, zusammen mit den längsten Angaben des
Mandats. Seite 1 bleibt eine Seite.

**Rationale**: Das Feldraster aus 021 hat vier Spalten. Eine E-Mail mit 254 Zeichen braucht
Breite, damit sie in höchstens zwei Zeilen passt. Ein zusätzliches Schnappschussfeld in der
Version wäre doppelt, denn das gespeicherte PDF ist das Vertragsdokument.

**Alternatives considered**: Mobil und E-Mail in die Zelle „Telefon Vertrauensperson“ setzen.
Das ist bei langen Adressen unleserlich und ändert die Beschriftung aus 021.

## R5 Sperre und nachträgliche Dokumente

**Decision**: `MandateService.create` und `VersionDocuments.create` prüfen nach dem Briefkopf
`TrustedPersonContact.complete(owner)` und lehnen mit `409 TRUSTED_PERSON_INCOMPLETE` ab.
`complete` liefert nur dann `true`, wenn das Feld `complete` gesetzt ist **und** sich der Inhalt
entschlüsseln lässt. Ein Entschlüsselungsfehler zählt als unvollständig und erzeugt das
Ereignis `TRUSTED_PERSON_DETAILS_UNREADABLE` (spec FR-011; Analyse I1). Das kostet eine
Entschlüsselung je Anlage oder Abschluss.
`SETTINGS_INCOMPLETE` bleibt dem Briefkopf vorbehalten. Ist der Briefkopf unvollständig, kommt
zuerst `SETTINGS_INCOMPLETE`. Die Oberfläche kennt die Vollständigkeit der eigenen Angaben aus
R8 und nennt dann beides (FR-007).

Die nachträgliche Erzeugung aus 021 FR-015a (`VersionBootstrap.createMissingDocuments`) wartet
je Mandat, solange die Angaben der zuständigen Vertrauensperson unvollständig sind. Sie läuft
erneut beim Start und nach `TrustedPersonDetailsCompleted`, so wie heute nach
`LetterheadCompleted`.

**Rationale**: Die Sperre gilt je Vertrauensperson und muss serverseitig sein (FR-007). Ein
eigener Code macht die Meldung eindeutig. Ein gespeichertes Dokument ändert sich nie, deshalb
entsteht es erst mit vollständigen Angaben; sonst bliebe „Telefon Vertrauensperson“ dauerhaft
leer.

**Planungskorrektur** (siehe spec.md, Clarifications „Beim Planen“): Ein nachträglich erzeugtes
Dokument einer Version vor 021 zeigt die Angaben zum Zeitpunkt der Erzeugung. Die Version selbst
hält keine Angaben der Vertrauensperson fest. Dokumente, die bereits gespeichert sind, bleiben
unverändert.

## R6 Name und Telefon für Administratoren

**Decision**: `AccountOverviewService` ergänzt jede Zeile der Kontenübersicht um `contactName`
und `contactPhone` aus `AccountContactSource.contacts(Set<UserId>)`; fehlen sie, steht
`null`, und die Oberfläche zeigt „nicht gepflegt“. Die übrigen Angaben verlassen das Modul
`trustedperson` nie Richtung `identity`. Die Pflege-Endpunkte haben keinen Pfadparameter für ein
Konto.

**Planungskorrektur**: Die Seite „Freigaben“ zeigt Konten, die noch auf ihre Freigabe warten.
Diese haben noch keine Rolle Vertrauensperson und deshalb auch keine Angaben. Name und Telefon
stehen daher nur in der Kontenübersicht, in der die freigeschalteten Konten mit Sperre und
Zurücksetzen stehen.

**Rationale**: Mit Name und Telefon kann der Administrator die Person bei Sperre oder Rücksetzcode
erreichen (Jochen 2026-12-23). Er braucht nicht mehr als das.

## R7 Erneute Anmeldung und Sicherheitsereignis bei der Bankverbindung

**Decision**: `PUT /api/trusted-person/details` vergleicht die Bankverbindung mit der
gespeicherten. Ändert sie sich oder fällt sie weg, verlangt der Endpunkt
`RecentReauthentication.bothFactorsWithin5Minutes`, sonst `403 REAUTHENTICATION_REQUIRED`.
Danach schreibt er das Sicherheitsereignis `TRUSTED_PERSON_BANK_ACCOUNT_CHANGED` mit Detail
`action` (`CHANGED`, `REMOVED`, `ADDED`), ohne IBAN und ohne Kontoinhaber. Das Hinzufügen
verlangt ebenfalls eine erneute Anmeldung, denn auch damit wird ein Zahlungsziel festgelegt
(Jochen 2026-12-23, Checkliste CHK008). Als Änderung zählt jede Änderung von Kontoinhaber oder
IBAN. Eine Benachrichtigung gibt es nicht; die Person sieht die Änderung im Verlauf (FR-006).

**Rationale**: Die Einhebegebühr wird an diese IBAN überwiesen (#88). Wer eine offene Sitzung
übernimmt, soll sie nicht umleiten können. Die Regel ist dieselbe wie beim Briefkopf und bei der
Bankverbindung des Mandats.

## R8 Oberfläche

**Decision**: Die neue Seite `/einstellungen` („Einstellungen“) ist nur für die Rolle
Vertrauensperson und steht im Menü neben „Meine Mandate“. Sie hat zwei Abschnitte, „Meine
Angaben“ (Formular) und „Verlauf“. `TrustedPersonContext` lädt nach der Anmeldung die eigenen
Angaben, wenn die Rolle passt, und stellt `complete` und `refresh` bereit. `Layout` zeigt
darüber den Hinweis (FR-012), wie den Hinweis zur Kontosperre. `MandateCreatePage` und
„Version abschließen“ zeigen den Hinweis vor dem Absenden und behandeln
`TRUSTED_PERSON_INCOMPLETE`. `AccountsPage` zeigt die Spalten „Name“ und „Telefon“.

**Rationale**: Das ist der kleinste Eingriff in bestehende Seiten. Der Hinweis verschwindet nach
dem Speichern über `refresh`, ohne neue Anmeldung.

## R9 Eingabeprüfung

**Decision**: Die eigene Klasse `TrustedPersonDetailsValidation` prüft nach denselben Regeln wie
das Mandat (001 data-model.md, Feldregeln), mit `IbanRules` aus `banking` (007). Sie ist nach dem
Muster von `LetterheadValidation` gebaut: Feldfehler statt Korrektur, Steuerzeichen und
Zeilenumbrüche verboten, Leerzeichen am Rand entfernt, leer gilt als fehlend. Die Anschrift wird
nur vollständig angenommen, die Bankverbindung nur mit Kontoinhaber und IBAN zusammen.

**Rationale**: `trustedperson` darf `mandate` nicht nutzen (Zyklus). Die Regeln sind klein, und
jedes Modul prüft an seiner Grenze (Constitution II).

## R10 Testdaten und bestehende Tests

**Decision**:

- **Lokale Testdaten:** `LocalTrustedPersonSeeder` im Source-Set `localDev` legt für alle
  vorgegebenen und zusätzlichen Testkonten der Rolle Vertrauensperson Name („Test <Kennung>“) und
  Telefon an. Ausgenommen ist `e2e.95`, ein neues Konto ohne Angaben für den E2E-Test dieses
  Features. `VERA_SEED_EXTRA_ACCOUNTS` und CI werden auf `e2e.01` bis `e2e.95` erweitert.
- **Integrationstests:** Sie bekommen einen Testhelfer, der für Vertrauenspersonen Angaben
  anlegt, so wie heute den Briefkopf.

**Rationale**: Ohne Angaben wäre jede Mandatsanlage in E2E- und Integrationstests gesperrt.

**Risiko**: Das betrifft viele bestehende Tests. Der Testhelfer muss vor dem ersten Test laufen,
der Mandate anlegt, sonst schlagen die Tests mit `TRUSTED_PERSON_INCOMPLETE` fehl.

## R11 Auskunft nach Art. 15 DSGVO

**Decision**: Die Seite „Einstellungen“ zeigt der Vertrauensperson alle gespeicherten Angaben und
ihren vollständigen Verlauf. Das erfüllt die Auskunft über diese Daten in der Oberfläche. Eine
eigene Auskunftsfunktion gibt es in VERA nicht; die Auskunft für Mitglieder ist #85.

**Planungskorrektur**: FR-011 verweist deshalb auf die Seite. Eine eigene Auskunftsfunktion
gehört nicht zu diesem Feature.
