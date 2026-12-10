# MongoDB für VERA next

**Grundlage**: research R8, R9, R14; ADR 0006, ADR 0010 (Feature 004), ADR 0011 (Feature 005) · **Version**: MongoDB 8.0 als Replica Set
(Transaktionen)

## Rollen

| Rolle | Benutzer | Rechte | Zweck |
|-------|----------|--------|-------|
| `veraApp` | `vera_app` | `mandates`, `accounts`, `sequences`, `deletion_holds`, `retention_state`: find, insert, update · `change_log`, `security_events`: find, insert · `retention_approvals`: find, update · `retention_runs`: find · `exports` (005): find, insert, update · `passkeys`, `login_throttles`, `known_devices`, `usage_limits`, `sessions`: find, insert, update, remove · weitere Sammlungen aus 002 wie in `app-role.js` · überall createCollection, createIndex, listIndexes; listCollections | Anwendung |
| `veraMaintenance` | `vera_maintenance` | erbt `veraApp`, dazu `change_log`: find, update | Wartungswerkzeug (docs/operations/maintenance.md) |
| `veraRetention` | `vera_retention` | `mandates`: find, update · `change_log`: find, update, remove · `security_events`: find, insert · `sequences`: find · `deletion_holds`: find, update, remove · `retention_state`: find, insert, update · `retention_approvals`, `retention_observations`, `retention_runs`: find, insert, update, remove · `deletion_records`: find, insert, remove · überall createCollection, createIndex, listIndexes (für die Sammlungen von Konten und Sitzungen nur diese, ohne Lesen oder Ändern); listCollections | Löschlauf `RetentionApplication` (ADR 0010) |

Die Anwendung kann damit weder Mandate oder Konten entfernen noch Protokolle ändern oder
löschen, auch nicht durch einen Programmfehler. Das Wartungswerkzeug darf nur die Werte des
Änderungsprotokolls neu verschlüsselt zurückschreiben. Nur der getrennte Löschlauf darf
Einträge des Änderungsprotokolls, Löschnachweise und aufgehobene Löschsperren entfernen; Mandate
entfernt auch er nicht (Grabstein), Sicherheitsereignisse entfernt nur der TTL-Index.

## Lokal (compose, Tests)

`entrypoint.sh` erzeugt die Schlüsseldatei des Replica Sets, `init-replica-set.js` startet es
und lädt `app-role.js`, `maintenance-role.js` und `retention-role.js`. Die Benutzer erhalten
Passwörter aus `MONGO_APP_PASSWORD`, `MONGO_MAINTENANCE_PASSWORD` und `MONGO_RETENTION_PASSWORD`
(`.env`, nicht versioniert); ohne die beiden letzten entstehen kein Wartungs- bzw. Löschbenutzer.

## MongoDB Atlas (Produktivbetrieb)

1. Cluster mit Speicherverschlüsselung, TLS 1.2+, täglicher Sicherung (docs/operations/
   backup-restore.md) und IP-Zugriffsliste nur für die Plattform der Anwendung.
2. **Custom Roles** in *Database Access* nach der Tabelle oben anlegen: `veraApp` mit den
   Aktionen je Collection der Datenbank `vera`; `veraMaintenance` erbt `veraApp` und erhält
   zusätzlich `find` und `update` auf `vera.change_log`; `veraRetention` nach der Tabelle oben.
   Die Skripte `app-role.js`, `maintenance-role.js` und `retention-role.js` gehen in Atlas
   **nicht** mit `mongosh` (Atlas unterstützt `createRole`/`updateRole` nicht und setzt solche
   Änderungen zurück); sie sind dort nur die Vorlage. Schritt für Schritt für `veraApp`:
   docs/operations/atlas-rolle-veraapp.md.
3. Benutzer `vera_app`, `vera_maintenance` und `vera_retention` mit **X.509-Authentifizierung** (von Atlas
   verwaltete Zertifikate oder eigene CA) anlegen, je mit genau ihrer Rolle; keine Passwörter
   (FR-058). Das Zertifikat des Wartungsbenutzers bleibt außerhalb der Laufzeitumgebung der
   Anwendung und wird nur im Wartungsfenster genutzt. Das Zertifikat des Löschbenutzers liegt
   nur beim täglichen Zeitplaner des Löschlaufs (production-readiness P-19), nie bei der
   Anwendung.
4. Verbindung der Anwendung: `mongodb+srv://…/vera?authMechanism=MONGODB-X509&tls=true`;
   die Anwendung startet ohne TLS oder mit Passwort nicht (`StartupSafetyChecks`).
5. Zugriffe der Atlas-Administratoren protokollieren und regelmäßig prüfen
   (Risikoakzeptanz R-03).
