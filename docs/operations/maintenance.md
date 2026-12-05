# Wartungsverfahren des Betreibers

**Gilt für**: Beenden von Sitzungen (FR-055), Neuverschlüsselung nach kompromittiertem
Schlüssel (FR-046), Ersteinrichtung und Notweg für die Rolle Administrator (002 FR-023, FR-026) · **Werkzeug**: `de.vera.next.maintenance.MaintenanceApplication`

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
| `setup-code` | Einrichtungscode für den ersten Administrator (002 FR-026): nur solange kein Administrator existiert, 24 Stunden gültig, macht frühere ungültig; der Wert steht nur in der Ausgabe des Werkzeugs, nie im Log | `SETUP_CODE_CREATED` |
| `admin grant --user BENUTZERKENNUNG` | Notweg: einem freigeschalteten Konto die Rolle Administrator geben (002 FR-023) | `ROLE_GRANTED` |
| `admin revoke --user BENUTZERKENNUNG` | Notweg: die Rolle Administrator entziehen; ein Administrator bleibt. Hat das Konto keine andere Rolle, erhält es die Rolle Vertrauensperson | `ROLE_REVOKED` (und ggf. `ROLE_GRANTED`) |
| `lock --user BENUTZERKENNUNG --note VERMERK [--confirm-last-administrator]` | sperrt ein freigeschaltetes Konto (003 FR-014): Sitzungen enden, bekannte Geräte werden vergessen, Faktoren, Rollen und Mandate bleiben. Vermerk 1 bis 200 Zeichen aus Buchstaben, Ziffern, Leerzeichen und `.,-/()`, ohne Angaben aus Mandaten; in Anführungszeichen übergeben. Ohne Tagesgrenze. Den letzten handlungsfähigen Administrator nur mit `--confirm-last-administrator`; sonst Abbruch mit Grund und Exit-Code 1 | `ACCOUNT_LOCKED` mit Akteur `OPERATOR`, ohne Vermerk |
| `reset-code --user BENUTZERKENNUNG` | erzeugt einen Rücksetzcode für ein freigeschaltetes Konto (003 FR-014), auch für den einzigen Administrator, wenn niemand mehr Zugang hat. Ein offener Code des Kontos wird ersetzt, Sitzungen enden, bekannte Geräte werden vergessen; Faktoren bleiben bis zum Abschluss. Der Wert steht nur in der Ausgabe des Werkzeugs (24 Stunden gültig), nie im Log; ihn mit der Benutzerkennung persönlich oder telefonisch übergeben, nicht per E-Mail. Ohne Tagesgrenze; bei 20 offenen Rücksetzcodes Abbruch mit Exit-Code 1 | `RESET_CODE_CREATED` mit Akteur `OPERATOR`, ohne Wert |
| `unlock --user BENUTZERKENNUNG` | hebt die Sperre eines Kontos auf (003 FR-009, FR-014): Vermerk und handelnder Administrator werden gelöscht, der Sperrzeitraum bleibt als letzter gespeichert, die Person sieht bei der nächsten vollständigen Anmeldung einmalig einen Hinweis. Das Konto kehrt in den Zustand vor der Sperre zurück (freigeschaltet oder Zurücksetzen ausstehend, ein gültiger Rücksetzcode bleibt verwendbar); bekannte Geräte werden nicht wiederhergestellt. Nicht gesperrtes oder unbekanntes Konto: Abbruch mit Exit-Code 1 | `ACCOUNT_UNLOCKED` mit Akteur `OPERATOR` |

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
Start ohne Web-Server, Sperren, Entsperren und Rücksetzcodes durch den Betreiber), `MaintenanceCommandTest`. Übung mit Testdaten vor dem Produktivbetrieb
(plan.md, T18).

## Ersteinrichtung einer neuen Instanz (002 US5)

1. Instanz bereitstellen; `VERA_INVITATION_KEY` (mindestens 256 Bit) im Secret-Dienst ablegen.
2. Wartungswerkzeug mit `setup-code` ausführen. Der Code erscheint einmal auf der Konsole.
3. Code auf sicherem Weg (persönlich oder telefonisch) an die Person übergeben, die die Anwendung
   verwalten soll; Eintrag ins Betriebsbuch ohne den Code.
4. Die Person legt unter `/konto-anlegen` ihr Konto an und ist danach Administrator.
5. Bald einen zweiten Administrator ernennen (`/verwaltung/konten`).

Läuft der Code ab, `setup-code` erneut ausführen; der alte wird dabei ungültig. Sobald ein
Administrator existiert, verweigert das Werkzeug neue Einrichtungscodes.
