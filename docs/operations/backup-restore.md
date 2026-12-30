# Sicherung und Wiederherstellung

**Gilt für**: FR-041, SC-014; 004 FR-015, FR-016, SC-006 · **Grundlage**: research R16; 004 research R12, R17 · **Verantwortlich**: Betrieb

## Sicherung

- **Datenbank**: mindestens täglich verschlüsselte Sicherung durch MongoDB Atlas (Cloud
  Backup mit kontinuierlicher Sicherung) oder gleichwertig beim Eigenbetrieb. Höchstens
  24 Stunden Datenverlust. Sicherungen werden **mindestens und höchstens 35 Tage** aufbewahrt
  (004 FR-015): gelöschte Daten verschwinden so spätestens nach 35 Tagen auch aus den
  Sicherungen. Die Aufbewahrungsdauer der Sicherungen ist in Atlas bzw. im Sicherungswerkzeug
  fest auf 35 Tage einzustellen und bei jeder halbjährlichen Probe zu prüfen.
- **Schlüsselsatz** (`VERA_ENCRYPTION_KEYSET`): getrennt von der Datenbank im Secret-Dienst und
  als zweite Kopie offline (z. B. versiegelter Umschlag im Tresor der Geschäftsstelle). Nach
  jedem Schlüsselwechsel beide Kopien erneuern. Ohne Schlüsselsatz sind die Mandate in jeder
  Sicherung unlesbar (Risikoakzeptanz R-10).
- **Schlüssel der Prüfcodes** (`VERA_CHECK_CODE_KEY`, `VERA_CHECK_CODE_PREVIOUS_KEYS`, seit 047): ebenso als zweite Kopie offline. Ohne ihn
  startet VERA nicht, und gedruckte QR-Codes lassen sich nicht mehr prüfen (maintenance.md, „Prüfcodes“).
- **Konfiguration**: Umgebungsvariablen und Rollen-Skripte (deploy/mongodb) liegen im
  Repository bzw. im Secret-Dienst.

Mandatsinhalte und Protokollwerte sind in der Sicherung anwendungsseitig verschlüsselt
(ADR 0005). Gelöschte Mandate bleiben in älteren Sicherungen lesbar, bis diese ablaufen.

## Wiederherstellung

Eine Sicherung kann Daten enthalten, deren Löschung seit dem Sicherungszeitpunkt fällig oder
schon ausgeführt war. Deshalb gibt VERA nach einer Wiederherstellung keine Mandate aus, bis ein
Administrator die Löschsperren bestätigt und ein Löschlauf die fälligen Löschungen nachgeholt
hat (004 FR-016). Der Schritt `restored` muss **vor** dem Start der Webanwendung laufen.

1. Ziel festlegen (Zeitpunkt, Instanz); Anwendung anhalten, den täglichen Löschlauf aussetzen.
2. Datenbank aus der Sicherung in eine **neue** Datenbank derselben Instanz wiederherstellen.
3. Rollen `veraApp`, `veraMaintenance` und `veraRetention` mit `app-role.js`,
   `maintenance-role.js` und `retention-role.js` anlegen (deploy/mongodb/README.md);
   Zertifikate zuordnen.
4. Schlüsselsatz aus der getrennten Kopie in den Secret-Dienst einspielen.
5. **Vor dem Start der Webanwendung** `RetentionApplication restored` mit der Verbindung der
   Rolle `veraRetention` ausführen (docs/operations/maintenance.md). Die Ausgabe nennt den
   vermerkten Zeitpunkt; `RetentionApplication status` zeigt danach „Wiederherstellung: läuft
   seit …, Löschsperren bestätigt: nein“.
6. Webanwendung auf die wiederhergestellte Datenbank zeigen lassen und starten; `sessions --all`
   ausführen (docs/operations/maintenance.md), damit keine alten Sitzungen weiterlaufen.
   Vertrauenspersonen erhalten bei Mandaten die Meldung, dass sie wegen Wartungsarbeiten
   vorübergehend nicht verfügbar sind; Anmeldung und Verwaltung funktionieren.
7. Ein Administrator gleicht unter „Verwaltung → Aufbewahrung“ die Löschsperren mit der Liste
   der vom Verantwortlichen angewiesenen Sperren ab, setzt fehlende neu (vor allem solche, die
   nach dem Sicherungszeitpunkt gesetzt worden waren) und bestätigt mit „Löschsperren sind
   aktuell“ (erneute Anmeldung).
8. Löschlauf von Hand starten (`RetentionApplication run`) oder den nächtlichen abwarten und
   den täglichen Lauf wieder einschalten. Freigaben nach dem Sicherungszeitpunkt sind verloren:
   Sind mehr als 100 Mandate fällig, wartet der Lauf auf eine neue Freigabe in der Verwaltung.
   Erst wenn keine fällige, nicht gesperrte Löschung mehr aussteht, gibt VERA die Mandate wieder
   aus (Ereignis `RETENTION_RESTORE_COMPLETED`, `status`: „Wiederherstellung: keine“).
9. Prüfen: Anmeldung, Mandatsliste, Öffnen eines Mandats, letzter Eintrag im
   Änderungsprotokoll; Zeitpunkt des letzten wiederhergestellten Vorgangs festhalten.
10. Vertrauenspersonen benachrichtigen: Mandate, die nach dem Sicherungszeitpunkt angelegt oder
    geändert wurden, sind verloren und müssen neu erfasst werden; ihre Mandatsnummern können
    erneut vergeben werden. Fehlanlagen und Widersprüche, die nach dem Sicherungszeitpunkt
    gelöscht wurden, sind wieder vorhanden und müssen erneut gelöscht werden.

### Prüfliste

| Schritt | Erledigt |
|---------|----------|
| Täglicher Löschlauf ausgesetzt | ☐ |
| `RetentionApplication restored` **vor** dem Start der Webanwendung ausgeführt | ☐ |
| `status` zeigt „Wiederherstellung: läuft seit …“ | ☐ |
| Löschsperren mit der Liste des Verantwortlichen abgeglichen, fehlende neu gesetzt | ☐ |
| Löschsperren in der Verwaltung bestätigt | ☐ |
| Löschlauf ausgeführt, ggf. Freigabe erteilt; `status` zeigt „Wiederherstellung: keine“ | ☐ |
| Täglicher Löschlauf wieder eingeschaltet | ☐ |
| Vertrauenspersonen über verlorene Mandate und erneut vergebbare Nummern informiert | ☐ |

Wird `restored` vergessen, löscht der nächste Lauf fällige Daten trotzdem, weil sich die
Fälligkeit aus den Daten ergibt; gefährdet sind dann Löschsperren, die nach dem
Sicherungszeitpunkt gesetzt worden waren. Deshalb ist die Prüfliste Teil des Protokolls.

## Halbjährliche Probe

Mindestens halbjährlich in einer getrennten Umgebung mit der **offline verwahrten**
Schlüsselkopie. Protokoll mit Datum, Beteiligten, Sicherungszeitpunkt, erreichtem Datenstand
(Datenverlust höchstens 24 Stunden, SC-014), Dauer, Abweichungen und Unterschrift.

| Datum | Sicherung vom | Datenverlust | Dauer | Ergebnis | Unterschrift |
|-------|---------------|--------------|-------|----------|--------------|
| | | | | | |
