# Wartungsverfahren des Betreibers

**Gilt für**: Beenden von Sitzungen (FR-055) und Neuverschlüsselung nach kompromittiertem
Schlüssel (FR-046) · **Werkzeug**: `de.vera.next.maintenance.MaintenanceApplication`

Das Werkzeug ist Teil des Produktivartefakts, startet ohne Web-Server und ohne
Archivierungslauf, führt einen Befehl aus und endet. Es zeigt nie Mandatsinhalte an. Jede
Durchführung wird als Sicherheitsereignis ohne Benutzer protokolliert.

## Voraussetzungen

- Datenbankbenutzer `vera_maintenance` mit Rolle `veraMaintenance` und eigenem Zertifikat
  (deploy/mongodb/README.md). Er wird nur für dieses Verfahren genutzt.
- Dieselbe Konfiguration wie die Anwendung (`VERA_ENCRYPTION_KEYSET`, `VERA_PUBLIC_ORIGIN`),
  dazu `VERA_MAINTENANCE_MONGODB_URI` mit der Verbindung des Wartungsbenutzers.
- Durchführung durch zwei benannte Personen (Vier-Augen-Prinzip), Eintrag ins Betriebsbuch mit
  Anlass, Zeitpunkt, Befehl und Ausgabe.

## Aufruf

```bash
export VERA_MAINTENANCE_MONGODB_URI='mongodb+srv://…/vera?authMechanism=MONGODB-X509&tls=true'
java -cp vera-next.jar \
  -Dloader.main=de.vera.next.maintenance.MaintenanceApplication \
  org.springframework.boot.loader.launch.PropertiesLauncher <Befehl>
```

| Befehl | Wirkung | Ereignis |
|--------|---------|----------|
| `sessions --user BENUTZERKENNUNG` | beendet alle Sitzungen des Kontos, vergisst ihre bekannten Geräte | `SESSIONS_TERMINATED` |
| `sessions --all` | beendet alle Sitzungen aller Konten, vergisst alle bekannten Geräte | `SESSIONS_TERMINATED` |
| `reencrypt` | neuer Datenschlüssel je Mandat; Inhalt und Werte des Änderungsprotokolls neu verschlüsselt und auf Gleichheit geprüft | `KEY_MAINTENANCE_PERFORMED` |

Exit-Code 0 nach Erfolg, 1 bei einem Fehler, 2 bei falschem Aufruf.

## Ablauf bei kompromittiertem Schlüssel

1. Vorfall nach dem Notfallplan melden; Wartungsfenster festlegen, Anwendung anhalten oder auf
   nur lesend schalten.
2. Aktuelle Sicherung der Datenbank und des Schlüsselsatzes prüfen (backup-restore.md).
3. Im Schlüsselsatz einen **neuen Primärschlüssel** anlegen (Tinkey `add-key` und
   `promote-key`); den kompromittierten Schlüssel vorerst behalten, damit alte Daten lesbar
   bleiben. Neuen Schlüsselsatz im Secret-Dienst hinterlegen.
4. `sessions --all` ausführen.
5. `reencrypt` ausführen. Meldet die Ausgabe übersprungene Mandate (gleichzeitig geändert),
   `reencrypt` wiederholen, bis keines mehr übersprungen wird.
6. Den kompromittierten Schlüssel aus dem Schlüsselsatz entfernen (`disable-key`, später
   `destroy-key`), Schlüsselsatz neu hinterlegen, Anwendung starten.
7. Stichprobe: einige Mandate öffnen; Ereignis `KEY_MAINTENANCE_PERFORMED` prüfen.
8. Sicherungen, die mit dem alten Schlüssel lesbar sind, nach Frist löschen oder getrennt
   verwahren; Entscheidung dokumentieren.

## Grenzen

- Gelöschte Mandate haben keinen Datenschlüssel mehr und werden übersprungen.
- Ältere Sicherungen bleiben mit dem alten Schlüssel lesbar, bis sie ablaufen.
- Kontodaten und Sicherheitsereignisse sind nur auf Speicherebene verschlüsselt; bei Verdacht auf
  Zugriff auf die Datenbank zusätzlich alle Passwörter zurücksetzen (Feature Kontoverwaltung).

## Nachweise

`MaintenanceIT` (Sitzungen eines und aller Konten, Neuverschlüsselung mit Gleichheitsprüfung,
Start ohne Web-Server), `MaintenanceCommandTest`. Übung mit Testdaten vor dem Produktivbetrieb
(plan.md, T18).
