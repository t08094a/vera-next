# Wartungsverfahren des Betreibers

**Gilt für**: Beenden von Sitzungen (FR-055), Neuverschlüsselung nach kompromittiertem
Schlüssel (FR-046), Ersteinrichtung und Notweg für die Rolle Administrator (002 FR-023, FR-026) · **Werkzeug**: `de.vera.next.maintenance.MaintenanceApplication`

Das Werkzeug ist Teil des Produktivartefakts, startet ohne Web-Server und ohne
Archivierungslauf, führt einen Befehl aus und endet. Es zeigt nie Mandatsinhalte an. Jede
Durchführung wird als Sicherheitsereignis ohne Benutzer protokolliert.

## Voraussetzungen

- Datenbankbenutzer `vera_maintenance` mit Rolle `veraMaintenance` und eigenem Zertifikat
  (deploy/mongodb/README.md). Er wird nur für dieses Verfahren genutzt.
- Dieselbe Konfiguration wie die Anwendung (`VERA_ENCRYPTION_KEYSET`, `VERA_PUBLIC_ORIGIN`,
  seit 047 auch `VERA_CHECK_CODE_KEY`),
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
| `reencrypt` | neuer Datenschlüssel je Mandat, je Vertrauensperson (seit 023), je Entwurf (seit 025) und je Frage an die Geschäftsstelle (seit 050); Inhalt, Angaben, Entwürfe, Fragen und Werte des Änderungsprotokolls neu verschlüsselt und auf Gleichheit geprüft | `KEY_MAINTENANCE_PERFORMED` |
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
5. `reencrypt` ausführen. Meldet die Ausgabe übersprungene Mandate, Entwürfe oder Fragen (gleichzeitig geändert),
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

1. Instanz bereitstellen; `VERA_INVITATION_KEY` und `VERA_CHECK_CODE_KEY` (je ein eigener Schlüssel, mindestens 256 Bit) im
   Secret-Dienst ablegen.
2. Wartungswerkzeug mit `setup-code` ausführen. Der Code erscheint einmal auf der Konsole.
3. Code auf sicherem Weg (persönlich oder telefonisch) an die Person übergeben, die die Anwendung
   verwalten soll; Eintrag ins Betriebsbuch ohne den Code.
4. Die Person legt unter `/konto-anlegen` ihr Konto an und ist danach Administrator.
5. Bald einen zweiten Administrator ernennen (`/verwaltung/konten`).

Läuft der Code ab, `setup-code` erneut ausführen; der alte wird dabei ungültig. Sobald ein
Administrator existiert, verweigert das Werkzeug neue Einrichtungscodes.

## Löschlauf (Feature 004)

**Gilt für**: 004 FR-005, FR-005a, FR-009, FR-010a, FR-016 · **Werkzeug**:
`de.vera.next.retention.RetentionApplication`

Der Löschlauf ist ein eigener Prozess aus demselben Produktivartefakt, ohne Web-Server. Er
verbindet sich nur mit der Rolle `veraRetention` (deploy/mongodb/retention-role.js); die
Webanwendung kennt diese Zugangsdaten nie. Ohne `VERA_RETENTION_MONGODB_URI` startet er nicht
(Exit-Code 2). Löschsperren setzen und Löschläufe freigeben geht nur in der Oberfläche
(„Verwaltung → Aufbewahrung“), nicht mit diesem Werkzeug.

### Voraussetzungen

- Datenbankbenutzer `vera_retention` mit Rolle `veraRetention` und eigenem Zertifikat
  (deploy/mongodb/README.md), nur für den Löschlauf.
- Dieselbe Konfiguration wie die Anwendung (`VERA_ENCRYPTION_KEYSET`, seit 047 auch
  `VERA_CHECK_CODE_KEY`), dazu
  `VERA_RETENTION_MONGODB_URI` mit der Verbindung des Benutzers `vera_retention`.

### Aufruf

```bash
export VERA_RETENTION_MONGODB_URI='mongodb+srv://…/vera?authMechanism=MONGODB-X509&tls=true'
java -cp vera-next.jar \
  -Dloader.main=de.vera.next.retention.RetentionApplication \
  org.springframework.boot.loader.launch.PropertiesLauncher <Befehl>
```

| Befehl | Wirkung | Ereignis |
|--------|---------|----------|
| `run` | führt die fälligen Regeln einmal aus: nicht pflichtige Angaben löschen (1.1. X+4), Einschränkung (nur mit Schalter, siehe unten), vollständige Löschung (1.1. X+11), Reste von Fehlanlagen und Widersprüchen, abgelaufene Löschnachweise, wirksame Aufhebungen von Löschsperren. Beim ersten Lauf und bei mehr als 100 fälligen Mandaten wird nur gezählt und auf die Freigabe in der Oberfläche gewartet. Ausgabe: Ergebnis und Zahlen, ohne Mandatsnummern und Inhalte | `RETENTION_APPROVAL_REQUESTED`, `DELETION_HOLD_LIFTED`, `RETENTION_RESTRICTION_ENABLED` (einmal), `RETENTION_RESTORE_COMPLETED`, bei Fehler `RETENTION_RUN_FAILED` |
| `status` | Übersicht für den Betreiber (FR-009): letzter Lauf mit Ergebnis und Zahlen, letzter erfolgreicher Lauf, offene Freigabe mit Alter, Löschsperren (Instanzsperre ja/nein, Zahl je Grund, Alter der ältesten, angesetzte Aufhebungen), Zustand einer Wiederherstellung. Keine Mandatsnummern und keine Vermerke | – |
| `restored` | vermerkt eine Wiederherstellung aus einer Sicherung, **vor** dem Start der Webanwendung (backup-restore.md). Bis ein Administrator die Löschsperren bestätigt und ein Lauf die fälligen Löschungen nachgeholt hat, gibt die Webanwendung keine Mandate aus | `RETENTION_RESTORE_STARTED` mit Akteur `OPERATOR` |

Exit-Code 0 nach Erfolg, auch wenn der Lauf auf eine Freigabe oder Bestätigung wartet
(`WAITING_FOR_APPROVAL`, `WAITING_FOR_HOLD_CONFIRMATION`); 1 bei einem fehlgeschlagenen Lauf;
2 bei falschem Aufruf oder fehlender Verbindung. Ein abgebrochener Lauf lässt die bis dahin
ausgeführten Löschungen bestehen; der nächste setzt fort.

### Täglicher Zeitplan

`run` täglich um 02:30 Uhr Europe/Berlin starten, nie zwei Läufe gleichzeitig. Beispiele:

```cron
# crontab des Betriebsbenutzers
CRON_TZ=Europe/Berlin
30 2 * * * /opt/vera/retention-run.sh run >> /var/log/vera/retention.log 2>&1
```

```yaml
# Kubernetes
apiVersion: batch/v1
kind: CronJob
metadata:
  name: vera-retention
spec:
  schedule: "30 2 * * *"
  timeZone: Europe/Berlin
  concurrencyPolicy: Forbid
  jobTemplate:
    spec:
      backoffLimit: 0
      template:
        spec:
          restartPolicy: Never
          containers:
            - name: retention
              image: vera-next:<version>
              args: ["run"]   # Startbefehl wie unter „Aufruf“
              envFrom:
                - secretRef: { name: vera-retention }
```

Die Webanwendung prüft stündlich, ob ein Lauf ausgeblieben ist. Liegt der letzte erfolgreiche
oder wartende Lauf mehr als 36 Stunden zurück, protokolliert sie `RETENTION_RUN_MISSED`
(höchstens einmal je Tag) und schreibt eine ERROR-Zeile ins Log; im Produktivbetrieb geht beides
an das getrennte Protokollsystem (001 FR-061).

### Einstellungen

| Einstellung | Standard | Bedeutung |
|-------------|----------|-----------|
| `vera.retention.restriction-enabled` (`VERA_RETENTION_RESTRICTION_ENABLED`) | `false` | Einschränkung ab 1.1. X+4: eingeschränkte Mandate sehen Vertrauenspersonen nicht mehr (004 FR-010). Voraussetzung (FR-010a) ist seit Feature 005 erfüllt: eingeschränkte Mandate bleiben über den Export (Rolle „Export“, Seite `/export`) mit allen pflichtigen Angaben und `eingeschraenkt = true` erreichbar (005 FR-016). **Das Einschalten bleibt Entscheidung des Betreibers**; vorher sollte mindestens ein Konto die Rolle „Export“ haben. Ohne Schalter zählt der Lauf die ausstehenden Einschränkungen nur. Der erste Lauf mit Schalter protokolliert `RETENTION_RESTRICTION_ENABLED` |
| `vera.retention.pause` (`VERA_RETENTION_PAUSE`) | `PT0.2S` | Pause nach je 100 Mandaten, damit die Antwortzeiten der Anwendung stabil bleiben (research R16) |

### Nachweise

`RetentionProcessIT` (Start mit der Rolle `veraRetention`), `RetentionApplicationTest`,
`RetentionRunIT`, `ReduceIT`, `RestrictIT`, `EraseIT`, `HoldLiftRunIT`, `RestoreRunIT`,
`RetentionMarkerLeakIT`; Leistung: `./gradlew -p backend performanceTest` mit
`RetentionPerformanceTest` (004 SC-005).

## Export an die Finanzbehörde (Feature 005)

Exporte entstehen in der Webanwendung auf der Seite „Export“ (Rolle „Export“, vergeben unter
„Verwaltung → Konten und Rollen“). Der Betreiber stellt nur das Exportverzeichnis bereit und
entscheidet über den Vollexport.

### Einstellungen

| Einstellung | Standard | Bedeutung |
|-------------|----------|-----------|
| `vera.export.directory` (`VERA_EXPORT_DIRECTORY`) | `${java.io.tmpdir}/vera-exports` | Verzeichnis der verschlüsselten Exportdateien. **Nie Teil einer Sicherung** (005 FR-013): im Container `tmpfs` oder `emptyDir`. Bei mehreren Instanzen gemeinsam, sonst nur eine Instanz (production-readiness P-21): der Start jeder Instanz beendet alle Exporte. Beim Start werden alle Exportdateien gelöscht, andere Dateien bleiben; neue Dateien sind nur für die Anwendung lesbar |
| `vera.export.full-enabled` (`VERA_EXPORT_FULL_ENABLED`) | `false` | Bietet den Vollexport für einen Systemwechsel an (005 FR-025). **Nur auf Anweisung des Verantwortlichen** und nur für die Dauer des Wechsels einschalten; danach wieder aus |
| `vera.export.pause` | `PT0.05S` | Pause nach je 100 Mandaten, damit andere Nutzer nicht ausgebremst werden (research R10) |

### Verhalten

- Höchstens ein Export läuft gleichzeitig in der Instanz, höchstens 10 je Person und Tag.
- Eine Exportdatei ist 24 Stunden nach Fertigstellung abrufbar; ein Auftrag alle 15 Minuten
  löscht abgelaufene Dateien, die Einträge in `exports` entfernt MongoDB 24 Stunden später.
- **Ein Neustart beendet alle Exporte**: laufende gelten als fehlgeschlagen, bereitliegende als
  abgelaufen; sie sind neu zu erzeugen. Das deckt auch die Wiederherstellung ab. Während einer
  Wiederherstellung antworten alle Export-Endpunkte mit `503 RESTORE_IN_PROGRESS`.
- Nachvollziehbar bleibt jeder Export über die Sicherheitsereignisse `EXPORT_CREATED` (mit
  Prüfwert SHA-256), `EXPORT_DOWNLOADED`, `EXPORT_FAILED` und `EXPORT_REJECTED` (731 Tage).

### Nachweise

`ExportContentIT`, `ExportRequestIT`, `ExportAccessIT`, `ExportCleanupIT`, `ExportFailureIT`,
`ExportEventsIT`, `ExportMarkerLeakIT`, `FullExportIT`, `RestrictedExportIT`, `RestoreIT`;
Leistung: `./gradlew -p backend performanceTest` mit `ExportPerformanceTest` (005 SC-001).

## Bankleitzahlenverzeichnis (Feature 007)

VERA zeigt zu deutschen IBANs Bankname, Ort und BIC aus der Bankleitzahlendatei der Deutschen
Bundesbank. Die Bundesbank veröffentlicht vierteljährlich eine neue Fassung (gültig ab dem ersten
Montag im März, Juni, September und Dezember). VERA hält sie selbst aktuell; der Betrieb muss
nur die Netzwerkfreigabe bereitstellen und auf Ereignisse achten.

### Einstellungen

| Einstellung | Standard | Bedeutung |
|-------------|----------|-----------|
| `vera.bank-directory.download` (`VERA_BANK_DIRECTORY_DOWNLOAD`) | `true` | täglicher Abruf um 05:30 Uhr (Europe/Berlin) und nach dem Start, wenn die Fassung in Gebrauch abgelaufen ist |
| `vera.bank-directory.page-url` (`VERA_BANK_DIRECTORY_PAGE_URL`) | Download-Seite der Bundesbank | muss auf `https://www.bundesbank.de/` liegen, sonst startet VERA nicht |

Netzwerk: ausgehend HTTPS zu `www.bundesbank.de:443` (Systemeinstellungen für einen Proxy
werden genutzt).

### Verhalten

- Neue Fassungen werden nach Satzregeln und Plausibilität geprüft, in `bank_directory_versions`
  gespeichert und ab ihrem ersten Gültigkeitstag genutzt; jede Instanz prüft das stündlich.
  Aufbewahrt werden die aktuelle und die vorige Fassung.
- Sicherheitsereignisse: `BANK_DIRECTORY_UPDATED` (Anzahl, Gültigkeit, SHA-256) und
  `BANK_DIRECTORY_REJECTED` mit Grund. Die bisherige Fassung bleibt bei jeder Ablehnung in
  Gebrauch; der nächste Lauf versucht es erneut.
- Warnung `BANK_DIRECTORY_EXPIRED` im Betriebsprotokoll (beim Start und täglich 06:45 Uhr), wenn
  die Fassung in Gebrauch abgelaufen ist. VERA arbeitet weiter; neue Bankleitzahlen erscheinen
  als „Bank unbekannt“ (nur Hinweis, Speichern bleibt möglich).

### Was tun bei …

| Grund in `BANK_DIRECTORY_REJECTED` | Bedeutung | Handlung |
|------------------------------------|-----------|----------|
| `UNREACHABLE` | Seite oder Datei nicht erreichbar, Fehlerstatus, Weiterleitung, Zeitüberschreitung | Netzwerkfreigabe und Proxy prüfen; einzelne Ausfälle sind unkritisch |
| `PAGE_CHANGED` | Seite ohne passenden Link mit Gültigkeit, oder Link außerhalb `/resource/blob/` | Seite der Bundesbank ansehen; ggf. `VERA_BANK_DIRECTORY_PAGE_URL` anpassen oder Entwicklung informieren (Aufbau geändert) |
| `TOO_LARGE`, `INVALID_FILE` | Datei zu groß oder Satzaufbau verletzt | Entwicklung informieren; ggf. Formatänderung der Bundesbank |
| `TOO_FEW_BANKS`, `TOO_MANY_REMOVED`, `UNUSUAL_VALIDITY_START`, `UNUSUAL_VALIDITY_LENGTH`, `OLDER_THAN_IN_USE` | Fassung unplausibel | Fassung auf der Bundesbank-Seite prüfen; bei Verdacht auf Manipulation als Sicherheitsvorfall behandeln (R-20) |

**Hinweis an die Administratoren (R-20)**: Jede Ablehnung außer `UNREACHABLE` und jede übernommene
Fassung, die Bankname, Ort oder BIC einer bekannten Bankleitzahl ändert, erscheint in der
Verwaltung als Hinweis, bis jeder Administrator ihn bestätigt (Sammlungen
`bank_directory_notices`, 100 Tage, und `bank_directory_reviews`). Melden Administratoren eine
Änderung als falsch: Werte mit der Bankleitzahlendatei auf der Bundesbank-Seite vergleichen; bei
Abweichung `VERA_BANK_DIRECTORY_DOWNLOAD=false` setzen, die heruntergeladene Fassung aus
`bank_directory_versions` entfernen (Administrator der Datenbank) und als Sicherheitsvorfall
behandeln.

### Ausgelieferte Fassung je Release

`backend/src/main/resources/banking/blz.txt` ist die Textdatei der Bundesbank, **unverändert**
(Nutzungsbedingungen; `.gitattributes` hält die Bytes fest). Vor jedem Release die aktuelle Datei
von der Download-Seite laden, `blz.txt` ersetzen und in `blz.properties` `validFrom`,
`validUntil`, Quelle und SHA-256 eintragen; `ShippedBankDirectoryTest` prüft sie.

### Nachweise

`BankDirectoryParserTest`, `ShippedBankDirectoryTest`, `BankDirectoryActivationTest`,
`BankDirectoryExpiryTest`, `BundesbankPageTest`, `BoundedDownloadTest`, `PlausibilityTest`,
`BankDirectoryUpdateTest`, `BankDirectoryEndpointIT`, `DatabaseRoleIT`.

## Referenzwerte für Erntewerte (Feature 014)

VERA zeigt im Formular der Erntewerte amtliche Hektarerträge (Destatis, GENESIS-Online, Tabelle
41241-0001) und Erzeugerpreise des LfL-Preistelegramms als Orientierung. Die Werte werden nie in
Mandate übernommen. Beide Abrufe sind **standardmäßig aus**.

### Einstellungen

| Einstellung | Standard | Bedeutung |
|-------------|----------|-----------|
| `vera.reference.yields-download` (`VERA_REFERENCE_YIELDS_DOWNLOAD`) | `false` | monatlicher Abruf der Erträge von Destatis |
| `vera.reference.genesis-token` (`VERA_GENESIS_TOKEN`) | leer | persönlicher API-Token von GENESIS-Online; **Geheimnis**, nur als Umgebungsvariable, nie im Repository oder Log; ohne Token Status „nicht eingerichtet“ |
| `vera.reference.prices-download` (`VERA_REFERENCE_PRICES_DOWNLOAD`) | `false` | monatlicher Abruf des LfL-Preistelegramms; **erst nach schriftlicher Einwilligung der LfL einschalten** (R-21) |
| `vera.reference.page-url` (`VERA_REFERENCE_PAGE_URL`) | Übersichtsseite des Preistelegramms | muss auf `https://www.lfl.bayern.de/` liegen, sonst startet VERA nicht |

Netzwerk: ausgehend HTTPS zu `genesis.destatis.de:443` und `www.lfl.bayern.de:443`.
Datenbank: Sammlungen `reference_yields`, `reference_price_issues`, `reference_status`
(Rolle `veraApp`: find, insert, update; siehe atlas-rolle-veraapp.md).

### Verhalten

- Lauf an den Tagen 3 bis 10 jedes Monats um 06:15 Uhr (Europe/Berlin), bis die Quelle im Monat
  einmal geantwortet hat (Erträge) bzw. die Ausgabe des Vormonats übernommen ist (Preise).
- Jede Ablehnung behält die bisherigen Werte und erscheint mit Grund auf der Seite
  „Prüfgrenzen“, bis eine spätere Übernahme gelingt. Sicherheitsereignisse
  `REFERENCE_VALUES_ADOPTED` (Quelle, Anzahl, beim PDF der SHA-256) und
  `REFERENCE_VALUES_REJECTED` (Quelle, Grund).
- Liegt die letzte Preisausgabe mehr als zwei Monate zurück, hebt die Seite „Prüfgrenzen“ das
  hervor.

### Was tun bei …

| Grund | Bedeutung | Handlung |
|-------|-----------|----------|
| „Quelle nicht erreichbar“ | Netz, Fehlerstatus, Weiterleitung, Zeitüberschreitung; bei Destatis auch ein ungültiger Token (401) | Netzwerkfreigabe und Token prüfen; der nächste Tag versucht es erneut |
| `PAGE_CHANGED` | Übersichtsseite ohne passenden Link oder Tabelle mit anderen Spalten | Seite ansehen, ggf. `VERA_REFERENCE_PAGE_URL` anpassen oder Entwicklung informieren |
| `ROW_MISSING`, `NOT_PDF`, `TOO_LARGE` | Telegramm anders aufgebaut oder nicht lesbar | Entwicklung informieren |
| `IMPLAUSIBLE`, `OLDER_THAN_CURRENT` | Werte außerhalb der Bereiche oder ältere Ausgabe | Quelle prüfen; bei Verdacht auf Manipulation Abruf ausschalten |

## Übernahme aus dem Altsystem (Feature 024)

Vertrauenspersonen übernehmen ihre Mandate aus dem Altsystem VERA selbst (Seite „Übernahme aus dem
Altsystem“). Der Betrieb stellt dafür nur den Schlüssel bereit; Administratoren schalten den
Import ein und nach der Umstellung wieder aus (ADR 0024).

### Einstellungen

| Einstellung | Standard | Bedeutung |
|-------------|----------|-----------|
| `vera.legacy-import.key` (`VERA_LEGACY_IMPORT_KEY`) | leer | Schlüssel des Altsystems, genau 16 Zeichen. **Betriebsgeheimnis**: nur im Secret-Dienst, nie im Repository, in Tickets, Chats oder Logs. Leer: kein Import. Ein Schlüssel mit anderer Länge verhindert den Start. |

### Schlüssel setzen und entfernen

1. Schlüssel im Secret-Dienst als `VERA_LEGACY_IMPORT_KEY` hinterlegen und die Anwendung neu
   starten. Lokal: in `.env` eintragen (die Datei gehört nie ins Repository).
2. Ein Administrator schaltet unter „Organisation“ → „Import aus dem Altsystem“ ein (erneute
   Anmeldung; Verlauf `LEGACY_IMPORT`, Ereignis `ORGANISATION_CHANGED`). Ohne Schlüssel bleibt
   der Schalter gesperrt (`KEY_MISSING`).
3. Nach der Umstellung: Import ausschalten, `VERA_LEGACY_IMPORT_KEY` aus dem Secret-Dienst
   entfernen und neu starten. Der Schalter bleibt dann gesperrt.

### Verhalten

- Vorschau und Übernahme lesen Pakete und Dateien nur im Arbeitsspeicher; feste Grenzen: Anfrage
  25 MB, je Datei 2 MB, 500 Einträge, 200 MB entpackt, Verhältnis 100, 30 Vorschauen oder
  Übernahmen je Stunde und Konto.
- Sicherheitsereignisse `LEGACY_IMPORT_PERFORMED` (Aktion `PREVIEW` oder `IMPORT`, Zahlen der
  Dateien, übernommen, ersetzt, übersprungen, abgelehnt) und `LEGACY_IMPORT_REJECTED` (Grund des
  abgelehnten Pakets). Das technische Log nennt nur Zähler und Korrelations-ID.
- Der Zähler neuer Mandatsnummern steigt über jede übernommene Nummer. Vor der Umstellung möglichst
  keine neuen Mandate anlegen lassen.

### Prüfung einer echten Sicherung (nur lokal)

`./gradlew -p backend legacyBackupCheck -Pdir=<Verzeichnis der Sicherung>` übernimmt die Dateien
probeweise im Speicher und gibt nur Zahlen aus (Dateien, übernehmbar, abgelehnt je Grund, Hinweise
je Art, Abweichungen je Summe zum letzten Ausdruck). Verschlüsselte Dateien brauchen
`VERA_LEGACY_IMPORT_KEY` in `.env`. Ergebnisse, Dateien oder Auszüge gehören nie ins Repository.

### Nachweise

`LegacyFileDecryptorTest`, `SqliteReaderTest`, `LegacyPackageReaderTest`,
`LegacyArticleMappingTest`, `LegacyMandateMapperTest`, `LegacyImportIT`, `LegacyImportSettingIT`,
`LegacyImportLoadIT`, `MarkerValueLeakIT`, `HttpSurfaceIT`, `RequestSizeLimitFilterTest`; E2E
`us43-altsystem-uebernahme.spec.ts`. Alle Testdateien sind künstlich
(`backend/src/test/resources/legacy`, Testschlüssel nur für Tests).

## Prüfcodes der Versicherungsscheine (Feature 047)

Jeder Versicherungsschein trägt einen QR-Code, den VERA mit einem eigenen Schlüssel signiert (ADR 0042).

### Einstellungen

| Einstellung | Standard | Bedeutung |
|-------------|----------|-----------|
| `vera.check-code.key` (`VERA_CHECK_CODE_KEY`) | leer | Schlüssel der Signatur, Base64, mindestens 256 Bit. **Betriebsgeheimnis**: nur im Secret-Dienst, nie im Repository, in Tickets, Chats oder Logs. Leer oder zu kurz: kein Start, auch nicht von Wartungswerkzeug und Löschlauf. |
| `vera.check-code.previous-keys` (`VERA_CHECK_CODE_PREVIOUS_KEYS`) | leer | frühere Schlüssel, durch Komma getrennt. Sie prüfen ältere Ausdrucke und signieren nicht mehr. |
| `vera.legacy-check.secret` (`VERA_LEGACY_CHECK_SECRET`) | leer | festes Geheimnis der Prüfcodes des Altsystems, ebenfalls Betriebsgeheimnis. Leer: Alte Codes lassen sich nicht prüfen, alles andere läuft. |

Einen Schlüssel direkt im Secret-Dienst erzeugen oder auf einem Betriebsrechner mit `openssl rand -base64 32`, ohne ihn in einer Datei oder
im Verlauf der Konsole zu hinterlassen. Eine zweite Kopie offline verwahren wie den Schlüsselsatz (backup-restore.md).

### Schlüssel wechseln

1. Neuen Schlüssel erzeugen und als `VERA_CHECK_CODE_KEY` ablegen.
2. **Ohne Verdacht auf Missbrauch**: den alten Schlüssel vorn in `VERA_CHECK_CODE_PREVIOUS_KEYS` eintragen. Gedruckte Codes gelten weiter.
3. **Schlüssel bekannt geworden**: den alten Schlüssel nirgends mehr eintragen. Alle damit gedruckten Codes gelten sofort als nicht
   bestätigt, auch echte. Die Geschäftsstelle vorher informieren; sie vergleicht solche Scheine mit der Meldung der Version.
4. Neu starten und je einen Ausdruck von vorher und nachher prüfen. Eintrag ins Betriebsbuch ohne den Schlüssel.

### Verlust des Schlüssels

Mandate und Dokumente bleiben lesbar. Gedruckte QR-Codes lassen sich nicht mehr prüfen, auch bereits gespeicherte Dokumente behalten ihren
alten Code. Neuen Schlüssel ablegen; ab der nächsten Version tragen Versicherungsscheine wieder prüfbare Codes.

### Nachweise

`CheckCodesTest` (Schlüssel, frühere Schlüssel), `StartupSafetyTest`, `CertificateCheckIT`, `LegacyCheckIT`.
