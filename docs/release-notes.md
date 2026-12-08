# Release-Hinweise

Hinweise für Betrieb und Verantwortliche zu Änderungen, die beim Einspielen einer neuen Version
Handlungen verlangen oder sichtbare Folgen haben. Je Feature ein Abschnitt, neueste zuerst.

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
  aus. Erst einschalten, wenn der Export an die Finanzbehörde in Betrieb ist (Spec FR-010a).

### Sichtbare Änderungen

- Administratoren: neuer Eintrag „Aufbewahrung“ mit Löschsperren, Freigabe und Bestätigung nach
  einer Wiederherstellung; ein Hinweispunkt zeigt, wenn eine Aktion aussteht.
- Vertrauenspersonen: ab dem 1.1. des vierten Jahres nach Vertragsende fehlen bei archivierten
  Mandaten Kontaktdaten, Bemerkungen, „Mitglied seit“, „optierend“ und die Aushändigung der
  Unterlagen, mit einem Hinweis. Ab dem 1.1. des elften Jahres sind die Mandate gelöscht.
  Während einer Wiederherstellung sind Mandate vorübergehend nicht verfügbar.
- Datenschutzhinweise: die Ergänzung zur Speicherdauer ist vor dem Produktivbetrieb
  freizugeben (production-readiness P-16, Spec FR-021).
