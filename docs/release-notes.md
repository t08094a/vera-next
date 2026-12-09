# Release-Hinweise

Hinweise für Betrieb und Verantwortliche zu Änderungen, die beim Einspielen einer neuen Version
Handlungen verlangen oder sichtbare Folgen haben. Je Feature ein Abschnitt, neueste zuerst.

## Feature 006 – Organisation

**Grundlage**: specs/006-organisation, ADR 0012

### Vor dem Einspielen

- Datenbankrolle `veraApp` neu einspielen (`deploy/mongodb/app-role.js`): Rechte auf die neuen
  Sammlungen `organisation` und `organisation_reviews` (ohne Entfernen) und `organisation_history`
  (nur anhängen).

### Nach dem Einspielen

- **Organisation anlegen**: Ein Administrator öffnet „Verwaltung“ → „Organisation“, meldet sich
  erneut an und trägt Name, Kurzname und einen Kontakt für Fragen zum Zugang ein (Bezeichnung
  und E-Mail-Adresse oder Telefonnummer). Bis dahin lassen sich **keine Einladungscodes**
  erzeugen (Meldung „Zuerst die Organisation anlegen“). Einrichtungscode und Ersteinrichtung
  bleiben möglich.
- Der Kontakt ist öffentlich sichtbar (Anmeldeseite, Kontoanlage, Zurücksetzen). Bitte eine
  Funktionsbezeichnung und -adresse wählen, keine private Adresse.

### Sichtbare Änderungen

- Kopfzeile und Fenstertitel zeigen „VERA next – Kurzname“.
- Anmeldeseite, „Konto mit Einladungscode anlegen“ und „Zugang zurücksetzen“ zeigen den Namen
  der Organisation und den Kasten „Fragen zum Zugang“.
- Neue Seite „Organisation“ in der Verwaltung, erster Eintrag; mit Hinweispunkt, solange die
  Organisation fehlt. Sie zeigt „zuletzt geändert am … von …“ und den Änderungsverlauf.
- Die Wörter aus Name und Kurzname zählen als Kontextwörter der Passwortregel; die festen
  Organisationswörter wurden aus `identity/context-words.txt` entfernt. Bestehende Passwörter
  bleiben gültig, die Regel gilt beim nächsten Festlegen.

### Restrisiko

- R-19 (übernommenes Administratorkonto ändert den Kontakt) ist abgemildert: Nach jeder Änderung
  sehen alle anderen Administratoren in der Verwaltung einen Hinweis, bis sie die Prüfung mit
  „Angaben geprüft“ bestätigen (docs/risk-acceptance.md).

## Feature 005 – Export an die Finanzbehörde

**Grundlage**: specs/005-export-finanzbehoerde, ADR 0011

### Vor dem Einspielen

- Datenbankrolle `veraApp` neu einspielen (`deploy/mongodb/app-role.js`): Rechte auf die neue
  Sammlung `exports` (ohne Entfernen).
- Exportverzeichnis bereitstellen (`VERA_EXPORT_DIRECTORY`), das in keiner Sicherung landet,
  z. B. `tmpfs` oder `emptyDir` (docs/operations/maintenance.md, production-readiness P-21).
  Bei mehreren Instanzen muss es gemeinsam sein; sonst nur eine Instanz betreiben, denn der Start
  jeder Instanz beendet alle Exporte.

### Einstellungen

- `vera.export.full-enabled` (`VERA_EXPORT_FULL_ENABLED`) ist aus. Den Vollexport nur für einen
  Systemwechsel auf Anweisung des Verantwortlichen einschalten.
- `vera.retention.restriction-enabled` aus Feature 004 kann jetzt eingeschaltet werden: der
  Export macht eingeschränkte Mandate weiter zugänglich (004 FR-010a).

### Sichtbare Änderungen

- Neue Rolle „Export“. Administratoren vergeben sie unter „Konten und Rollen“, auch sich selbst;
  am eigenen Konto ist nur diese Rolle änderbar.
- Neue Seite „Export“: verschlüsselte ZIP-Datei (AES-256, z. B. mit 7-Zip zu öffnen), Passwort
  wird nur einmal angezeigt, Download 24 Stunden lang.
- Ein Neustart der Anwendung beendet alle Exporte; bereitliegende Dateien sind neu zu erzeugen.

## Feature 004 – Aufbewahrung und Löschung

**Grundlage**: specs/004-aufbewahrung-loeschung, ADR 0010

### Einmalige Wirkung beim ersten Start

- **Alte Sicherheitsereignisse verschwinden.** Beim ersten Start legt die Anwendung einen
  TTL-Index auf `security_events.occurredAt` mit 731 Tagen an. MongoDB entfernt daraufhin
  einmalig alle Sicherheitsereignisse und Lesezugriffe, die älter als 731 Tage sind, innerhalb
  etwa einer Minute. Das ist gewollt (Spec FR-013). Wer diese Einträge noch braucht, etwa für
  eine laufende Untersuchung, sichert sie vor dem Einspielen gesondert.
- **Der erste Löschlauf löscht nichts.** Er zählt die fälligen Mandate und wartet auf die
  Freigabe eines Administrators unter „Verwaltung → Aufbewahrung“ (Spec FR-005a). Vorher die
  bestehenden Hinderungsgründe als Löschsperren setzen.

### Vor dem Einspielen

- Rolle `veraRetention` und Benutzer `vera_retention` mit eigenem Zertifikat anlegen
  (`deploy/mongodb/retention-role.js`, deploy/mongodb/README.md). Die Webanwendung bekommt
  diese Zugangsdaten nie.
- Täglichen Zeitplaner einrichten: `RetentionApplication run` um 02:30 Uhr Europe/Berlin mit
  `VERA_RETENTION_MONGODB_URI` (docs/operations/maintenance.md, production-readiness P-19).
- Aufbewahrung der Sicherungen auf mindestens und höchstens 35 Tage einstellen
  (docs/operations/backup-restore.md, production-readiness P-20).
- Wiederherstellungsverfahren mit der neuen Prüfliste und dem Schritt `restored` übernehmen
  (docs/operations/backup-restore.md).

### Einstellungen

- `vera.retention.restriction-enabled` (`VERA_RETENTION_RESTRICTION_ENABLED`) ist standardmäßig
  aus. Erst einschalten, wenn der Export an die Finanzbehörde in Betrieb ist (Spec FR-010a; mit
  Feature 005 erfüllt).

### Sichtbare Änderungen

- Administratoren: neuer Eintrag „Aufbewahrung“ mit Löschsperren, Freigabe und Bestätigung nach
  einer Wiederherstellung; ein Hinweispunkt zeigt, wenn eine Aktion aussteht.
- Vertrauenspersonen: ab dem 1.1. des vierten Jahres nach Vertragsende fehlen bei archivierten
  Mandaten Kontaktdaten, Bemerkungen, „Mitglied seit“, „optierend“ und die Aushändigung der
  Unterlagen, mit einem Hinweis. Ab dem 1.1. des elften Jahres sind die Mandate gelöscht.
  Während einer Wiederherstellung sind Mandate vorübergehend nicht verfügbar.
- Datenschutzhinweise: die Ergänzung zur Speicherdauer ist vor dem Produktivbetrieb
  freizugeben (production-readiness P-16, Spec FR-021).
