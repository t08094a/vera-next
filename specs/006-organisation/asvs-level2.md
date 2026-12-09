# Abgleich mit OWASP ASVS 5.0, Stufe 2 – Ergänzung für 006

**Stand**: 2026-12-09 · **Grundlage**: die asvs-level2.md aus 001 bis 005 · **Maßstab**:
001-FR-048

**Umfang**: Nur die Kapitel, die 006 berührt. Die Kapitel sind beim Entwurf zugeordnet; die
einzelnen Nummern sind bei der Umsetzung wie in 003 (Abschnitt C) gegen ASVS 5.0.0
nachzuprüfen. Den Nachweis liefern die genannten Tests.

## A. Befunde des Entwurfs (eingearbeitet)

| ASVS-Bereich | Befund | Lösung |
|--------------|--------|--------|
| V1 Kodierung und Bereinigung: kontextgerechte Ausgabe | Angaben erscheinen auf Seiten ohne Anmeldung und in `mailto:`/`tel:` | Ausgabe nur als Text, Links nach erneuter Prüfung (FR-010, research R10) |
| V2 Validierung und Geschäftslogik: Positivliste, Grenzen | freie Texte mit Unicode | Positivliste, NFC, Ausschluss unsichtbarer und Steuerzeichen (FR-006, FR-007, R5) |
| V2 Geschäftslogik: Reihenfolge der Schritte | Einladungen vor Anlage der Organisation | Sperre im Dienst (FR-004, R8) |
| V2 Nebenläufigkeit | gleichzeitige Änderung, doppelte Anlage | feste `_id`, Versionsbedingung (FR-001, FR-012, R3) |
| V3 Web-Frontend-Sicherheit | gespeichertes XSS über Stammdaten | React-Textausgabe, CSP aus 001, Tests mit bösartigen Eingaben |
| V7 Sitzungen: erneute Anmeldung vor sensiblen Änderungen | Kontakt ist Ziel für Phishing | erneute Anmeldung innerhalb 5 Minuten (FR-011) |
| V8 Autorisierung auf Funktionsebene | neue Verwaltungsendpunkte | `/api/admin/**` nur `ADMINISTRATOR`, Prüfung im Dienst (FR-002) |
| V8 Datenminimierung öffentlicher Antworten | Verwaltungsangaben könnten öffentlich werden | eigene öffentliche Antwortklasse (FR-009, R6) |
| V16 Protokollierung: sicherheitsrelevante Änderungen ohne sensible Daten | Werte des Kontakts sind personenbezogen | Ereignis nur mit Feldgruppen, Werte im Verlauf mit TTL (FR-013, FR-016, R4) |

## B. Zuordnung (Nachweise nach der Umsetzung, Stand 2026-12-09)

Die geplanten Testklassen wurden in `OrganisationIT` zusammengefasst (gemeinsamer Aufbau der
Instanz mit Administrator); die Zuordnung nennt die Methoden.

| Kapitel | Anforderungen 006 | Nachweis (umgesetzt) |
|---------|-------------------|----------------------|
| V1, V3 | FR-008, FR-010, SC-004 | `OrganisationInputTest.refusesDangerousCharacters`, `refusesBidirectionalControls`; `OrganisationText.test.tsx` (Ausgabe als Text, `mailto:`/`tel:` nur nach Prüfung); E2E `us26` (Name mit `„“&()` wörtlich auf der Anmeldeseite) |
| V2 | FR-001, FR-004, FR-006, FR-007, FR-012 | `OrganisationInputTest` (Längen, Leerzeichen, Kontakt, Version, alle Fehler ohne Werte); `OrganisationIT.validation` (422, unbekannte Felder 400, nichts gespeichert), `invitationsNeedTheOrganisation`, `createsOnce`, `staleVersion` (auch vier gleichzeitige Änderungen); E2E `us12` (006 US1) |
| V7 | FR-011 | `OrganisationIT.needsRenewedLogin` |
| V8 | FR-002, FR-009 | `AuthorizationMatrixIT` (fünf Operationen, CSRF), `OrganisationIT.onlyAdministrators`, `publicDetails`; E2E `us25` |
| V16 | FR-013, FR-016 | `OrganisationIT.changesWithHistory` (Verlauf mit Werten, Ereignis nur mit Feldgruppen, keine Werte im Log), `unchangedChange`; `DatabaseRoleIT.applicationOnOrganisation` (nur anhängen); TTL-Index in `OrganisationIndexes` |
| V6 Authentifizierung: Kontextwörter | FR-015 (001 FR-054) | `ContextWordsTest`, `PasswordPolicyTest.rejectsWordsOfTheOrganisation`, `OrganisationIT.organisationWordsInPasswords` |
| Architektur | R2, T-O11 | `OrganisationModuleTest.dependencies`, `OrganisationIT.portsComeFromOrganisation`, `ModuleStructureTest` |
