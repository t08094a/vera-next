# Sicherung und Wiederherstellung

**Gilt für**: FR-041, SC-014 · **Grundlage**: research R16 · **Verantwortlich**: Betrieb

## Sicherung

- **Datenbank**: mindestens täglich verschlüsselte Sicherung durch MongoDB Atlas (Cloud
  Backup mit kontinuierlicher Sicherung) oder gleichwertig beim Eigenbetrieb. Höchstens
  24 Stunden Datenverlust; Aufbewahrung der Sicherungen nach docs/data-retention.md, mindestens
  35 Tage.
- **Schlüsselsatz** (`VERA_ENCRYPTION_KEYSET`): getrennt von der Datenbank im Secret-Dienst und
  als zweite Kopie offline (z. B. versiegelter Umschlag im Tresor der Geschäftsstelle). Nach
  jedem Schlüsselwechsel beide Kopien erneuern. Ohne Schlüsselsatz sind die Mandate in jeder
  Sicherung unlesbar (Risikoakzeptanz R-10).
- **Konfiguration**: Umgebungsvariablen und Rollen-Skripte (deploy/mongodb) liegen im
  Repository bzw. im Secret-Dienst.

Mandatsinhalte und Protokollwerte sind in der Sicherung anwendungsseitig verschlüsselt
(ADR 0005). Gelöschte Mandate bleiben in älteren Sicherungen lesbar, bis diese ablaufen.

## Wiederherstellung

1. Ziel festlegen (Zeitpunkt, Instanz); Anwendung anhalten.
2. Datenbank aus der Sicherung in eine **neue** Datenbank derselben Instanz wiederherstellen.
3. Rollen `veraApp` und `veraMaintenance` mit `app-role.js` und `maintenance-role.js` anlegen
   (deploy/mongodb/README.md); Zertifikate zuordnen.
4. Schlüsselsatz aus der getrennten Kopie in den Secret-Dienst einspielen.
5. Anwendung auf die wiederhergestellte Datenbank zeigen lassen und starten; `sessions --all`
   ausführen (docs/operations/maintenance.md), damit keine alten Sitzungen weiterlaufen.
6. Prüfen: Anmeldung, Mandatsliste, Öffnen eines Mandats, letzter Eintrag im
   Änderungsprotokoll; Zeitpunkt des letzten wiederhergestellten Vorgangs festhalten.

## Halbjährliche Probe

Mindestens halbjährlich in einer getrennten Umgebung mit der **offline verwahrten**
Schlüsselkopie. Protokoll mit Datum, Beteiligten, Sicherungszeitpunkt, erreichtem Datenstand
(Datenverlust höchstens 24 Stunden, SC-014), Dauer, Abweichungen und Unterschrift.

| Datum | Sicherung vom | Datenverlust | Dauer | Ergebnis | Unterschrift |
|-------|---------------|--------------|-------|----------|--------------|
| | | | | | |
