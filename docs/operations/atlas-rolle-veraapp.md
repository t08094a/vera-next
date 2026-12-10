# Datenbankrolle `veraApp` in MongoDB Atlas aktualisieren

**Anlass**: Features 006 (Organisation) und 007 (IBAN-Prüfung) brauchen Rechte auf neue
Sammlungen (docs/release-notes.md). **Grundlage**: `deploy/mongodb/app-role.js`.

> **Wichtig**: In Atlas lässt sich `app-role.js` **nicht** mit `mongosh` einspielen. Atlas
> unterstützt `createRole`/`updateRole` nicht und setzt Rollenänderungen an sich selbst vorbei
> zurück. Rollen ändert man nur über die Atlas-Weboberfläche, die Atlas CLI
> (`atlas customDbRoles update`) oder die Atlas Administration API. Diese Anleitung nutzt die
> Weboberfläche; sie funktioniert auch im Handy-Browser (Ansicht „Desktop-Website“ hilft).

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
6. **Zeile B** – *Add an action or role*:
   - Aktionen `find`, `insert`, `createCollection`, `createIndex`, `listIndexes`
   - *Database* `vera` · *Collection* `organisation_history`
7. **Zeile C** – *Add an action or role*:
   - Aktionen `find`, `insert`, `remove`, `createCollection`, `createIndex`, `listIndexes`
   - *Database* `vera` · *Collection* `bank_directory_versions`
8. Nichts auf *Apply to any database/collection* stellen; kein `remove` bei Zeile A oder B.
9. **Update Custom Role** tippen.

## Erfolg prüfen

1. **Rolle**: Reiter *Custom Roles* zeigt bei `veraApp` die drei neuen Zeilen mit genau den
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
5. **Fehlerbild bei fehlenden Rechten**: Im Betriebsprotokoll von VERA stehen dann Meldungen
   `not authorized on vera to execute command` mit der betroffenen Sammlung. Dann die Zeile
   für diese Sammlung in Schritt 5–7 prüfen.

## Sollzustand der ganzen Rolle

Alle Zeilen auf Datenbank `vera`, jeweils plus `createCollection`, `createIndex`,
`listIndexes`; zusätzlich eine Zeile `listCollections` auf Datenbank `vera` (ohne Sammlung,
unter **Database Actions and Roles**).

| Aktionen | Sammlungen |
|----------|------------|
| find, insert | `change_log`, `security_events`, `organisation_history` |
| find, insert, update | `mandates`, `accounts`, `sequences`, `invitations`, `invitation_counter`, `invitation_attempts`, `deletion_holds`, `retention_state`, `exports`, `organisation`, `organisation_reviews` |
| find, insert, update, remove | `passkeys`, `login_throttles`, `known_devices`, `usage_limits`, `sessions` |
| find, update | `retention_approvals` |
| find | `retention_runs` |
| find, insert, remove | `bank_directory_versions` |
