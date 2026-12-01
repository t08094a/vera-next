# MongoDB für VERA next

**Grundlage**: research R8, R9, R14; ADR 0006 · **Version**: MongoDB 8.0 als Replica Set
(Transaktionen)

## Rollen

| Rolle | Benutzer | Rechte | Zweck |
|-------|----------|--------|-------|
| `veraApp` | `vera_app` | `mandates`, `accounts`, `sequences`: find, insert, update · `change_log`, `security_events`: find, insert · `passkeys`, `login_throttles`, `known_devices`, `usage_limits`, `sessions`: find, insert, update, remove · überall createCollection, createIndex, listIndexes; listCollections | Anwendung |
| `veraMaintenance` | `vera_maintenance` | erbt `veraApp`, dazu `change_log`: find, update | Wartungswerkzeug (docs/operations/maintenance.md) |

Die Anwendung kann damit weder Mandate oder Konten entfernen noch Protokolle ändern oder
löschen, auch nicht durch einen Programmfehler. Das Wartungswerkzeug darf nur die Werte des
Änderungsprotokolls neu verschlüsselt zurückschreiben.

## Lokal (compose, Tests)

`entrypoint.sh` erzeugt die Schlüsseldatei des Replica Sets, `init-replica-set.js` startet es
und lädt `app-role.js` und `maintenance-role.js`. Die Benutzer erhalten Passwörter aus
`MONGO_APP_PASSWORD` und `MONGO_MAINTENANCE_PASSWORD` (`.env`, nicht versioniert); ohne
`MONGO_MAINTENANCE_PASSWORD` entsteht kein Wartungsbenutzer.

## MongoDB Atlas (Produktivbetrieb)

1. Cluster mit Speicherverschlüsselung, TLS 1.2+, täglicher Sicherung (docs/operations/
   backup-restore.md) und IP-Zugriffsliste nur für die Plattform der Anwendung.
2. **Custom Roles** in *Database Access* nach der Tabelle oben anlegen: `veraApp` mit den
   Aktionen je Collection der Datenbank `vera`; `veraMaintenance` erbt `veraApp` und erhält
   zusätzlich `find` und `update` auf `vera.change_log`. Alternativ `app-role.js` und
   `maintenance-role.js` mit `mongosh` als Administrator ausführen (ohne Passwortvariablen).
3. Benutzer `vera_app` und `vera_maintenance` mit **X.509-Authentifizierung** (von Atlas
   verwaltete Zertifikate oder eigene CA) anlegen, je mit genau ihrer Rolle; keine Passwörter
   (FR-058). Das Zertifikat des Wartungsbenutzers bleibt außerhalb der Laufzeitumgebung der
   Anwendung und wird nur im Wartungsfenster genutzt.
4. Verbindung der Anwendung: `mongodb+srv://…/vera?authMechanism=MONGODB-X509&tls=true`;
   die Anwendung startet ohne TLS oder mit Passwort nicht (`StartupSafetyChecks`).
5. Zugriffe der Atlas-Administratoren protokollieren und regelmäßig prüfen
   (Risikoakzeptanz R-03).
