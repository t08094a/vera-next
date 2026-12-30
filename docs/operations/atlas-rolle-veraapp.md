# Datenbankrolle `veraApp` in MongoDB Atlas aktualisieren

**Anlass**: Features 006 (Organisation), 007 (IBAN-Prüfung, mit Hinweis zu R-20) und 009 (SEPA-Beitragseinzug) 010 (Versicherungspositionen mit Fotos) 014 (Referenzwerte für Erntewerte), 036 (Druck- und PDF-Profile), 037 (Positionsvorlagen), 041 (Anlagen zum Antrag), 044 (unterschriebene Dokumente), 046 (Meldungen an die Geschäftsstelle), 048 (Vorschläge und Zuordnungen von Positionen), 049 (Mandate übergeben) und 050 (Fragen an die Geschäftsstelle) brauchen Rechte auf neue
Sammlungen (docs/release-notes.md). **Grundlage**: `deploy/mongodb/app-role.js`.

> **Wichtig**: In Atlas lässt sich `app-role.js` **nicht** mit `mongosh` einspielen. Atlas
> unterstützt `createRole`/`updateRole` nicht und setzt Rollenänderungen an sich selbst vorbei
> zurück. Rollen ändert man nur über die Atlas-Weboberfläche, die Atlas CLI
> (`atlas customDbRoles update`) oder die Atlas Administration API. Diese Anleitung nutzt die
> Weboberfläche; sie funktioniert auch im Handy-Browser (Ansicht „Desktop-Website“ hilft).

**Reihenfolge**: Rolle zuerst ändern, dann die neue Version von VERA ausrollen. Fehlen die
Rechte auf `bank_directory_notices`, `contribution_history`, `mandate_photos`, `position_templates` oder `signed_documents`, scheitert schon das Anlegen der
Indizes beim Start.

Benötigt: Atlas-Zugang als *Organization Owner*, *Project Owner* oder *Project Database Access
Admin*. Kein Neustart von VERA nötig; die Rolle wirkt sofort (Free/Flex: bis 30 Sekunden).

## Was neu ist

Jede Zeile bekommt zusätzlich immer `createCollection`, `createIndex`, `listIndexes`.

| Sammlung (`vera.…`) | Aktionen | Feature |
|---------------------|----------|---------|
| `organisation` | find, insert, update | 006 |
| `organisation_reviews` | find, insert, update | 006 |
| `organisation_history` | find, insert | 006 |
| `bank_directory_versions` | find, insert, **remove** | 007 |
| `bank_directory_notices` | find, insert, update | 007 (R-20) |
| `bank_directory_reviews` | find, insert, update | 007 (R-20) |
| `contribution_settings` | find, insert, update | 009 |
| `contribution_reviews` | find, insert, update | 009 |
| `contribution_history` | find, insert | 009 |
| `contribution_runs` | find, insert | 009 |
| `mandate_photos` | find, insert, update, **remove** | 010 |
| `mandate_letters` | find, insert, update, **remove** | 030 |
| `trusted_person_output_profiles` | find, insert, update | 036 |
| `reference_yields` | find, insert, update | 014 |
| `reference_price_issues` | find, insert, update | 014 |
| `reference_status` | find, insert, update | 014 |
| `position_templates` | find, insert, update | 037 |
| `position_template_history` | find, insert | 037 |
| `annex_texts` | find, insert | 041 |
| `signed_documents` | find, insert, update, **remove** | 044 |
| `office_notices` | find, insert, update, **remove** | 046 |
| `mandate_queries` | find, insert, update, **remove** | 046 |
| `position_template_proposals` | find, insert, update, **remove** | 048 |
| `position_assignments` | find, insert, update, **remove** | 048 |
| `mandate_transfers` | find, insert, update | 049 |
| `office_questions` | find, insert, update, **remove** | 050 |

`veraMaintenance` erbt `veraApp` und bekommt die neuen Rechte automatisch mit.

## Schritte

1. <https://cloud.mongodb.com> öffnen, oben Organisation und Projekt von VERA wählen.
2. Seitenleiste → **Security** → **Database & Network Access** → Reiter **Custom Roles**.
3. Bei `veraApp` auf **Edit** tippen.
4. Erst prüfen, ob die älteren Sammlungen vollständig sind (Tabelle „Sollzustand“ unten). Fehlt
   dort etwas, genauso ergänzen wie unten.
5. **Zeile A** – *Add an action or role*:
   - *Action or Role*: unter **Collection Actions** `find`, `insert`, `update`,
     `createCollection`, `createIndex`, `listIndexes` auswählen
   - *Database*: `vera` · *Collection*: `organisation`
   - *Add a database or collection* → *Database* `vera`, *Collection* `organisation_reviews`
   - ebenso für `bank_directory_notices`, `bank_directory_reviews`, `contribution_settings`,
     `contribution_reviews`, `trusted_person_output_profiles`, `position_templates` und `mandate_transfers`
6. **Zeile B** – *Add an action or role*:
   - Aktionen `find`, `insert`, `createCollection`, `createIndex`, `listIndexes`
   - *Database* `vera` · *Collection* `organisation_history`
   - ebenso für `contribution_history`, `contribution_runs`, `position_template_history` und `annex_texts`
7. **Zeile C** – *Add an action or role*:
   - Aktionen `find`, `insert`, `remove`, `createCollection`, `createIndex`, `listIndexes`
   - *Database* `vera` · *Collection* `bank_directory_versions`
8. **Zeile D** – *Add an action or role*:
   - Aktionen `find`, `insert`, `update`, `remove`, `createCollection`, `createIndex`,
     `listIndexes`
   - *Database* `vera` · *Collection* `mandate_photos`
   - ebenso für `mandate_letters`, `signed_documents`, `office_notices`, `mandate_queries`,
     `position_template_proposals`, `position_assignments` und `office_questions`
   - Hinweis: die Rolle `veraRetention` (Löschlauf) braucht zusätzlich `find`, `remove` auf
     `mandate_photos`, `mandate_letters`, `signed_documents` und `mandate_queries`; sie wird genauso unter *Custom Roles* geändert.
9. Nichts auf *Apply to any database/collection* stellen; kein `remove` bei Zeile A oder B.
10. **Update Custom Role** tippen.

## Erfolg prüfen

1. **Rolle**: Reiter *Custom Roles* zeigt bei `veraApp` die vier neuen Zeilen (Zeile A mit acht, Zeile B mit fünf Sammlungen) mit genau den
   Aktionen oben. Im Projekt unter **Activity Feed** steht die Änderung der Rolle mit
   Zeitpunkt und Bearbeiter (für den Nachweis).
2. **Benutzer**: Reiter *Database Users* → `vera_app` hat weiterhin nur `veraApp@vera`.
3. **Organisation (006)**: In VERA als Administrator „Verwaltung“ → „Organisation“ öffnen,
   Organisation anlegen bzw. speichern. Klappt das ohne Fehlermeldung, sind die Rechte da.
   Danach in Atlas *Data Explorer* → `vera`: `organisation` und `organisation_history` haben
   je mindestens einen Eintrag.
4. **Bankleitzahlen (007)**: Spätestens nach dem nächsten Abruf (täglich 05:30 Uhr) zeigt der
   Data Explorer die Sammlung `bank_directory_versions`, und `security_events` enthält
   `BANK_DIRECTORY_UPDATED`. Ein `BANK_DIRECTORY_REJECTED` mit `UNREACHABLE` betrifft das Netz,
   nicht die Rolle (docs/operations/maintenance.md). Im Mandatsformular erscheinen zu einer
   deutschen IBAN Bankname, Ort und BIC.
5. **Hinweis zu R-20 (007)**: VERA legt beim Start die Indizes von `bank_directory_notices` an;
   nach einem Start der neuen Version zeigt der Data Explorer diese Sammlung (anfangs leer).
   `bank_directory_reviews` entsteht erst, wenn ein Administrator einen Hinweis bestätigt.
6. **Beitragseinzug (009)**: VERA legt beim Start die Indizes von `contribution_history` und
   `contribution_runs` an. Fehlen die Rechte, startet VERA nicht. Nach dem Speichern der
   Beitragseinstellungen („Verwaltung“ → „Beitragseinzug“) zeigt der Data Explorer
   `contribution_settings` und `contribution_history`.
7. **Positionen (010)**: VERA legt beim Start den Index von `mandate_photos` an; fehlen die
   Rechte, startet VERA nicht. Nach dem ersten Foto an einer Position zeigt der Data Explorer
   die Sammlung mit einem Dokument (Bild verschlüsselt, nicht lesbar).
8. **Schreiben (030)**: VERA legt beim Start den Index von `mandate_letters` an; fehlen die
   Rechte, startet VERA nicht. Nach dem ersten Kündigungsschreiben zeigt der Data Explorer die
   Sammlung mit einem Dokument (Inhalt verschlüsselt, ohne Dateinamen).
9. **Positionsvorlagen (037)**: VERA legt beim Start die Indizes von `position_templates` und
   `position_template_history` an; fehlen die Rechte, startet VERA nicht. Nach der ersten Vorlage
   („Verwaltung“ → „Positionsvorlagen“) haben beide Sammlungen einen Eintrag.
10. **Anlagen zum Antrag (041)**: „Verwaltung“ → „Anlagen zum Antrag“ öffnet sich ohne Fehler; fehlt das
   Leserecht, meldet die Seite, dass die Aktion nicht möglich war. Nach der ersten Veröffentlichung hat
   `annex_texts` einen Eintrag. VERA startet auch ohne das Recht.
11. **Unterschriebene Dokumente (044)**: VERA legt beim Start den Index von `signed_documents` an; fehlen die
   Rechte, startet VERA nicht. Nach dem ersten abgelegten Dokument zeigt der Data Explorer die Sammlung mit
   einem Eintrag (Inhalt und Bezeichnung verschlüsselt, ohne Dateinamen).
12. **Meldungen an die Geschäftsstelle (046)**: VERA legt beim Start die Indizes von `office_notices` und
   `mandate_queries` an; fehlen die Rechte, startet VERA nicht. Nach dem nächsten Abschluss einer Version hat
   `office_notices` einen Eintrag ohne Namen und Summen.
13. **„Sonstige“ Positionen (048)**: VERA legt beim Start die Indizes von `position_template_proposals` und
   `position_assignments` an; fehlen die Rechte, startet VERA nicht. Nach dem ersten Vorschlag hat
   `position_template_proposals` einen Eintrag ohne Betrag.
14. **Mandate übergeben (049)**: VERA legt beim Start die Indizes von `mandate_transfers` an; fehlen die Rechte, startet VERA
   nicht. Nach dem ersten Angebot hat die Sammlung einen Eintrag ohne Namen.
15. **Fragen an die Geschäftsstelle (050)**: VERA legt beim Start die Indizes von `office_questions` an; fehlen die Rechte, startet VERA
   nicht. Nach der ersten Frage hat die Sammlung einen Eintrag mit verschlüsseltem Betreff und Text.
16. **Fehlerbild bei fehlenden Rechten**: Im Betriebsprotokoll von VERA stehen dann Meldungen
   `not authorized on vera to execute command` mit der betroffenen Sammlung. Dann die Zeile
   für diese Sammlung in Schritt 5–8 prüfen.

## Sollzustand der ganzen Rolle

Alle Zeilen auf Datenbank `vera`, jeweils plus `createCollection`, `createIndex`,
`listIndexes`; zusätzlich eine Zeile `listCollections` auf Datenbank `vera` (ohne Sammlung,
unter **Database Actions and Roles**).

| Aktionen | Sammlungen |
|----------|------------|
| find, insert | `change_log`, `security_events`, `organisation_history`, `contribution_history`, `contribution_runs`, `position_template_history`, `annex_texts` |
| find, insert, update | `mandates`, `accounts`, `sequences`, `invitations`, `invitation_counter`, `invitation_attempts`, `deletion_holds`, `retention_state`, `exports`, `organisation`, `organisation_reviews`, `bank_directory_notices`, `bank_directory_reviews`, `contribution_settings`, `contribution_reviews`, `reference_yields`, `reference_price_issues`, `reference_status`, `trusted_person_output_profiles`, `position_templates`, `mandate_transfers` |
| find, insert, update, remove | `passkeys`, `login_throttles`, `known_devices`, `usage_limits`, `sessions`, `mandate_photos`, `mandate_letters`, `signed_documents`, `office_notices`, `mandate_queries`, `position_template_proposals`, `position_assignments`, `office_questions` |
| find, update | `retention_approvals` |
| find | `retention_runs` |
| find, insert, remove | `bank_directory_versions` |
