# Research: Organisation

**Stand**: 2026-12-09 · **Spec**: [spec.md](spec.md) · Grundlage: ADR 0004, 0006, 0008, 0009

Ausgangslage im Code (Stand `main` dfeeee7):

- Keine Funktion liest Angaben der Organisation. Der Titel „VERA next“ steht fest in
  `frontend/index.html` und `frontend/src/app/Layout.tsx`.
- `identity/internal/PasswordPolicy` lädt die Kontextwörter aus
  `identity/context-words.txt`; Umlaute stehen dort in beiden Schreibweisen
  („brandfälle“, „brandfaelle“).
- `InvitationService.create` erzeugt Einladungscodes ohne Vorbedingung. Die Ersteinrichtung
  läuft über `SetupCodes` und `InitialSetupService` (002 US5).
- `SecurityEvent` erlaubt nur feste Detailschlüssel mit Werten aus Konstanten oder Zahlen, nie
  freien Text. Freie Werte können damit nicht in Sicherheitsereignisse gelangen.
- `RecentReauthentication` (identity, veröffentlicht mit 004) prüft die erneute Anmeldung
  innerhalb von 5 Minuten.
- Zugriffsregeln für alle Pfade stehen in `identity/internal/SecurityConfiguration`; Seiten ohne
  Anmeldung sind ausdrücklich freigegeben (`/api/auth/session`, `/api/registration/**`,
  `/api/reset/**`).

## R1 Eigenes Modul `organisation`

**Decision**: Neues Modul `organisation` mit eigener Sammlung `organisation` (ein Dokument) und
`organisation_history`. Es darf `shared`, `audit` und `identity` nutzen.

**Rationale**: Die Organisation ist eine eigene Fachlichkeit mit eigenen Daten (Verfassung III).
`identity` wäre fachlich falsch, `shared` darf keine Daten besitzen.

**Alternatives considered**: Felder in `identity` (vermischt Konten und Stammdaten);
Konfiguration über Umgebungsvariablen (widerspricht 001 und der bestätigten Annahme, dass ein
Administrator die Organisation anlegt; FR-017).

## R2 Abhängigkeitsrichtung: `identity` definiert Ports, `organisation` setzt sie um

**Decision**: `identity` veröffentlicht zwei schmale Schnittstellen und kennt `organisation`
nicht:

- `InvitationPrerequisite` mit `boolean organisationPresent()`, geprüft in
  `InvitationService.create`;
- `ContextWordSource` mit `Set<String> contextWords()`, von `PasswordPolicy` zusätzlich zur
  Datei gelesen.

`organisation` setzt beide um und nutzt `RecentReauthentication` und `AuthenticatedUser` aus
`identity`/`shared`. Fehlt eine Umsetzung (Modultest von `identity`), gilt die Organisation als
vorhanden und die Liste als leer. Das ist nur in Tests möglich; in der Anwendung prüft ein
Architekturtest, dass beide Beans aus `organisation` kommen.

**Rationale**: `organisation` braucht `identity` für Rolle und erneute Anmeldung; umgekehrt
braucht `identity` nur zwei Antworten. Mit Ports bleibt der Graph azyklisch.

**Alternatives considered**: Ereignisse (`OrganisationCreated`) mit Kopie in `identity`
(zweite Datenhaltung, Reihenfolgeprobleme beim Start); Interfaces in `shared` (vergrößert den
Shared Kernel ohne Not).

## R3 Ein Dokument mit fester ID und Versionsfeld

**Decision**: Sammlung `organisation` mit genau einem Dokument `_id: "organisation"`. Anlage per
`insert` (Duplikat → 409 `ORGANISATION_EXISTS`), Änderung per `updateOne` mit Bedingung auf
`version` (abweichend → 409 `STALE_VERSION`). Der Client sendet die gelesene Version mit.

**Rationale**: Die feste ID erzwingt FR-001 in der Datenbank, nicht nur im Code; das
Versionsfeld erfüllt FR-012 ohne Sperren.

## R4 Alte und neue Werte im eigenen Änderungsverlauf, nicht im Sicherheitsereignis

**Decision**: Anlage und Änderung schreiben in **einer Transaktion**
- das Dokument `organisation`,
- einen Eintrag in `organisation_history` (Benutzer, Zeitpunkt, je Feld alter und neuer Wert,
  `expiresAt` = Zeitpunkt + 731 Tage, TTL-Index),
- ein Sicherheitsereignis `ORGANISATION_CREATED` bzw. `ORGANISATION_CHANGED` mit Detail
  `kind` = geänderte Felder als Konstante (`NAME`, `SHORT_NAME`, `ACCESS_CONTACT`, mehrere mit
  `_` verbunden, z. B. `NAME_SHORT_NAME`) und `subjectIds` = ID des Verlaufseintrags.

Schlägt einer der drei Schreibvorgänge fehl, wird nichts gespeichert (FR-013). Die Spec ist in
FR-013 entsprechend präzisiert.

**Rationale**: `SecurityEvent` lässt bewusst keinen freien Text zu (Schutz vor Lecks). Der
Kontakt kann personenbezogen sein. Ein eigener Verlauf hält die Werte so lange wie die
Ereignisse (004: 2 Jahre) und ist nur für Administratoren lesbar.

**Alternatives considered**: freien Text in `SecurityEvent` zulassen (öffnet das Muster für alle
Module); `ChangeLog` aus `audit` (ist für verschlüsselte Mandatsänderungen gebaut und an
Datenschlüssel je Mandat gebunden).

## R5 Eingabeprüfung

**Decision**: Prüfung an der Modulgrenze, bevor Fachlogik läuft (Verfassung II):

| Feld | Regel |
|------|-------|
| `name` | 3–150 Zeichen nach NFC; Unicode-Buchstaben, -Ziffern, Leerzeichen und `. , - & ( ) / ' "` ; keine doppelten Leerzeichen; nicht mit Leerzeichen beginnend oder endend |
| `shortName` | 2–30 Zeichen; wie `name` |
| `accessContact.label` | 2–80 Zeichen; wie `name` |
| `accessContact.email` | höchstens 254 Zeichen, `lokal@domain` mit ASCII-Lokalteil `[A-Za-z0-9._%+-]{1,64}` und Domain aus Labels `[A-Za-z0-9-]{1,63}` mit Punkt; keine IP-Literale |
| `accessContact.phone` | `+?[0-9 ()/-]{5,30}`, mindestens 5 Ziffern |
| `accessContact` | `label` Pflicht und mindestens eins aus `email`, `phone` |
| `version` | ganze Zahl ≥ 0, nur bei Änderung |

Zeichen der Unicode-Kategorien `Cc`, `Cf` (u. a. Richtungssteuerzeichen), `Co`, `Cs` und
Zeilenumbrüche sind ausgeschlossen. Unbekannte Felder → 400. Fehler je Feld als Code ohne
Eingabewert (wie 001).

**Rationale**: Richtungssteuerzeichen könnten einen falschen Namen vortäuschen (Spoofing); die
Liste der Satzzeichen deckt Vereinsnamen ab („Versicherungsverein a. G.“, „Brand- & Sturm“).

## R6 Öffentliche Angaben

**Decision**: `GET /api/organisation` ohne Anmeldung liefert nur `name`, `shortName` und
`accessContact` (FR-009) oder `204` ohne Organisation. `Cache-Control: no-cache`, damit FR-014
gilt. Jeder Aufruf liest das eine Dokument per ID; ein Zwischenspeicher im Prozess entfällt, weil
er bei mehreren Instanzen veraltete Angaben zeigen würde (Umsetzung 2026-12-09). Die Verwaltungsansicht `GET /api/admin/organisation` liefert zusätzlich `version`,
`createdAt`, `lastChangedAt`, `lastChangedBy`. Der Verlauf ist über
`GET /api/admin/organisation/history` für Administratoren lesbar.

**Rationale**: Der Kontakt soll gerade Personen ohne Zugang helfen (Klärung FR-005). Benutzer-
kennungen von Administratoren sind nicht öffentlich.

**Alternatives considered**: Angaben in `/api/auth/session` (vermischt Module; die Antwort ist
an die Sitzung gebunden).

## R7 Kontextwörter aus dem Namen

**Decision**: `ContextWordSource` liefert: Kurzname als Ganzes und jedes Wort aus Name und
Kurzname mit mindestens 4 Zeichen, kleingeschrieben, ohne Füllwörter aus
`organisation/filler-words.txt` (`eine`, `einer`, `eines`, `für`/`fuer`, `gegen`, `über`/`ueber`,
`unter`, `oder`, `sowie`; kürzere Wörter wie `und` oder `der` fallen schon wegen der Länge weg).
Jedes Wort mit Umlaut oder ß wird zusätzlich umgeschrieben (`ä→ae`, `ö→oe`, `ü→ue`, `ß→ss`).
Die Wörter werden bei jeder Passwortprüfung aus der Datenbank berechnet (ein Zugriff per ID), so
gilt eine Änderung sofort, auch bei mehreren Instanzen (Umsetzung 2026-12-09; ursprünglich war ein
Zwischenspeicher vorgesehen).

**Rationale**: Gleiche Regel wie die Datei (Teilwortsuche, ohne Groß/Klein). Füllwörter würden
viele Passwörter unnötig sperren. Ob Rechtsformwörter wie „Versicherungsverein“ oder
„Gegenseitigkeit“ zählen, entscheidet die Liste; Vorschlag: sie zählen (nicht in der
Füllwortliste), weil sie für Angreifer naheliegend sind.

## R8 Sperre der Einladungscodes

**Decision**: `InvitationService.create` fragt vor jeder anderen Prüfung
`InvitationPrerequisite.organisationPresent()`; ohne Organisation → 409
`ORGANISATION_MISSING`, kein Code, kein Zähler, Sicherheitsereignis `ACCESS_DENIED` mit
`reason = ORGANISATION_MISSING`. Einrichtungscodes (`SetupCodes`) bleiben unberührt.

**Rationale**: Die Prüfung im Dienst gilt für Oberfläche und Schnittstelle gleich (Szenario
1.2).

## R9 Entwicklung, Test und Produktion

**Decision**: Der Quellsatz `localDev` legt beim Start mit Profil `local` eine Organisation
„Versicherungsverein für Brandfälle Buchheim (Test)“ an, falls keine vorhanden ist (FR-017).
Produktion hat keinen Konfigurationsweg; `StartupSafetyChecks` bleibt unverändert, weil der
Quellsatz `localDev` nicht im Produktionsartefakt ist. Bestehende Instanzen ohne Organisation:
Einladungscodes sind bis zur Anlage gesperrt (Spec, Edge Cases); die Release-Notizen nennen den
Schritt.

## R10 Oberfläche

**Decision**:
- `Layout` lädt `/api/organisation` einmal je Seitenaufruf und setzt Kopfzeile und
  `document.title` („VERA next – Kurzname“). Ohne Organisation bleibt „VERA next“.
- Anmeldeseite, Kontoanlage und Zurücksetzen zeigen Name und Kontakt unter der Überschrift.
- Neue Seite `features/admin/OrganisationPage` (Anlage und Änderung in einem Formular);
  `AdminNav` zeigt sie zuerst und markiert sie, solange die Organisation fehlt.
  `InvitationsPage` zeigt bei `ORGANISATION_MISSING` einen Hinweis mit Link.
- Ausgabe nur als Text über React (kein `dangerouslySetInnerHTML`); E-Mail als `mailto:` nur
  nach erneuter Prüfung auf dem Muster aus R5, Telefon als `tel:` nur aus Ziffern und `+`.

## R11 Neue Ereignistypen und Rechte

**Decision**: `SecurityEventType` bekommt `ORGANISATION_CREATED` und `ORGANISATION_CHANGED`.
`deploy/mongodb/app-role.js` bekommt `organisation` (`find`, `insert`, `update`) und
`organisation_history` (`find`, `insert`, `createIndex`); kein `remove`. TTL entfernt Einträge
des Verlaufs nach 731 Tagen.

## Offene Punkte

- Umfang der Angaben: geklärt 2026-12-09 (Name, Kurzname, Kontakt für Zugangsfragen).
- Füllwortliste (R7): ob Rechtsformwörter zählen.
