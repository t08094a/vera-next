# UI-Vertrag (React) – Ergänzung zu 001 bis 003

Ergänzt die UI-Verträge aus 001, 002 und 003. Deren Regeln zu erneuter Anmeldung,
Fehlermeldungen und Barrierefreiheit gelten unverändert.

## Routen

| Route | Inhalt | Anmeldeschritt | Rolle |
|-------|--------|----------------|-------|
| `/verwaltung/aufbewahrung` | Löschsperren, offene Freigabe, Bestätigung nach Wiederherstellung | `AUTHENTICATED` | `ADMINISTRATOR` |

`AdminNav` erhält den Eintrag „Aufbewahrung“. Steht eine Freigabe oder eine Bestätigung nach
Wiederherstellung aus oder ist die Aufhebung einer Löschsperre angesetzt, zeigt der Eintrag einen Hinweispunkt mit Text für Screenreader
(„Aktion erforderlich“).

## Seite „Aufbewahrung“

Abschnitte in dieser Reihenfolge; ein Abschnitt erscheint nur, wenn er etwas enthält. Die Liste
der Sperren erscheint immer.

1. **Wiederherstellung** (nur bei `restore`): „Die Datenbank wurde aus einer Sicherung
   wiederhergestellt. Bis die fälligen Löschungen ausgeführt sind, können Vertrauenspersonen
   keine Mandate öffnen. Prüfen Sie die Löschsperren unten und setzen Sie fehlende neu, die nach
   dem Sicherungszeitpunkt gesetzt worden waren.“ Schaltfläche „Löschsperren sind aktuell“
   (erneute Anmeldung). Nach der Bestätigung: „Bestätigt am … von …. Der nächste Löschlauf führt
   die fälligen Löschungen aus.“
2. **Freigabe** (nur bei `approval`):
   - {Summe} ist `counts.mandates` (jedes Mandat einmal).
   - Ohne `firstRun`: „Für {Summe} Mandate ist eine Löschung fällig. Weil es mehr als 100 sind,
     wartet VERA auf Ihre Freigabe.“
   - Mit `firstRun`: „Der erste Löschlauf hat {Summe} fällige Mandate gefunden. Vor der ersten
     Löschung ist eine Freigabe nötig.“
   - Darunter die Zahlen: „Kontaktdaten, Bemerkungen und weitere nicht pflichtige Angaben
     löschen: {reduce}“, nur bei `restrict` > 0 „Für Vertrauenspersonen ausblenden (Einschränkung): {restrict}“, „Mandate vollständig löschen: {erase}“, „Reste gelöschter Fehlanlagen
     und Widersprüche entfernen: {eraseResidue}“. Keine Mandatsnummern.
   - Hinweis: „Gelöschte Daten lassen sich nicht wiederherstellen. Bestehen Hinderungsgründe
     (z. B. Außenprüfung), setzen Sie zuerst eine Löschsperre.“
   - Schaltfläche „Löschung freigeben“ (erneute Anmeldung, Rückfrage „{Summe} Mandate werden
     beim nächsten Löschlauf endgültig gelöscht. Freigeben?“). Danach: „Freigegeben am … von ….“
3. **Löschsperren**: Tabelle mit Umfang („Ganze Instanz“ bzw. „Mandat 12345“), Grund,
   Vermerk, „gesetzt am … von …“, Zustand („wirkt“ oder „Aufhebung angesetzt von …, frühestens
   wirksam am …“). Ist eine Aufhebung angesetzt, steht über der Tabelle: „Für {n} Löschsperren
   ist eine Aufhebung angesetzt. Prüfen Sie, ob sie mit dem Verantwortlichen abgestimmt ist.“ Aktionen je Zeile: „Aufheben“ (Rückfrage: „Die Sperre wirkt noch 7 Tage
   weiter. Danach werden fällige Löschungen ausgeführt. Aufheben?“), bei angesetzter Aufhebung
   „Aufhebung zurücknehmen“. Leere Liste: „Es bestehen keine Löschsperren.“
4. **Löschsperre setzen** (Formular): Auswahl „Ganze Instanz“ / „Einzelnes Mandat“, Feld
   „Mandatsnummer“ (5 Ziffern, `inputmode="numeric"`, nur bei einzelnem Mandat), Auswahl
   „Grund“ (Außenprüfung, Anspruch, sonstiger gesetzlicher Grund), Feld „Vermerk“ (Pflicht,
   höchstens 200 Zeichen, Zähler, Hinweis „Keine Namen oder Inhalte von Mandaten eintragen“).
   Erfolg für jede gültige Nummer gleich: „Löschsperre für Mandat 12345 gesetzt.“ Es gibt keine
   Aussage dazu, ob das Mandat existiert (Klärung 1). Bei `HOLD_EXISTS`: „Für diesen Umfang besteht
   bereits eine Löschsperre.“

Erneute Anmeldung: wie die Kontenübersicht in 003. Bei `REAUTHENTICATION_REQUIRED` erscheint der
Dialog zur erneuten Anmeldung, danach wird die Aktion wiederholt.

## Mandate (Vertrauensperson)

- Archiviertes Mandat mit `retentionReduced`: Hinweis über den Angaben „Kontaktdaten,
  Bemerkungen, ‚Mitglied seit‘ und die Aushändigung der Unterlagen wurden nach Ablauf der
  Aufbewahrungsfrist gelöscht.“ Die Felder fehlen und werden nicht als leer angezeigt.
  „Optierend“ bleibt im Abschnitt „Steuer“ sichtbar (018 FR-008).
- `503 RESTORE_IN_PROGRESS` in Liste oder Detail: „Die Mandate sind wegen Wartungsarbeiten
  vorübergehend nicht verfügbar. Bitte versuchen Sie es später erneut.“
