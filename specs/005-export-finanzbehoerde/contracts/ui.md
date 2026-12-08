# UI-Vertrag (React) – Ergänzung zu 001 bis 004

Ergänzt die UI-Verträge aus 001 bis 004. Deren Regeln zu erneuter Anmeldung, Fehlermeldungen
und Barrierefreiheit gelten unverändert.

## Routen

| Route | Inhalt | Anmeldeschritt | Rolle |
|-------|--------|----------------|-------|
| `/export` | Export anfordern, Passwort einmal anzeigen, eigene Exporte der letzten 24 Stunden herunterladen | `AUTHENTICATED` | `EXPORT` |

Navigation: Konten mit der Rolle `EXPORT` sehen den Eintrag „Export“. Startseite nach der
Anmeldung: `/mandate` bei Vertrauensperson, sonst `/verwaltung/…` bei Administrator, sonst
`/export` (Konto nur mit `EXPORT`).

## Seite „Export“

1. **Art**: Auswahl „Export für die Finanzbehörde“ (Standard) oder „Vollexport für einen
   Systemwechsel“. Die zweite Möglichkeit erscheint nur, wenn der Betreiber den Vollexport
   freigegeben hat (`GET /api/exports/options`, FR-025).
2. **Umfang** (nur beim Export für die Finanzbehörde): „Alle Mandate“ (Standard), „Mandate einer
   Vertrauensperson“ mit Auswahlliste der Benutzerkennungen, „Zeitraum“ mit Feldern „von“ und
   „bis“ (Datum). Hinweis zum Zeitraum: „Enthalten sind alle Mandate, die an mindestens einem Tag
   des Zeitraums gültig waren.“
3. **Vollexport**: Text „Der Vollexport enthält alle Angaben aller Mandate einschließlich
   Kontaktdaten und Bemerkungen. Er darf nur für den Wechsel in ein anderes System verwendet
   werden.“ und Kontrollkästchen „Ich verwende den Vollexport nur für den Systemwechsel.“
   (Pflicht, FR-024).
4. **Erneute Anmeldung** wie 003, dann Schaltfläche „Export erzeugen“.
5. **Passwort** nach dem Erzeugen, in einem eigenen Bereich mit `role="alert"`:
   „Passwort für die Exportdatei: XXXX XXXX XXXX XXXX XXXX XXXX. Es wird nur jetzt angezeigt.
   Notieren Sie es und übergeben Sie es getrennt von der Datei.“ Anzeige in Vierergruppen, die
   Schaltfläche „Kopieren“ kopiert ohne Leerzeichen. Das Passwort steht nur im Zustand der Seite,
   nie in URL, Verlauf, `localStorage` oder `sessionStorage`; beim Verlassen der Seite ist es weg.
   Schaltfläche „Passwort notiert“ blendet es aus.
6. **Eigene Exporte** (letzte 24 Stunden): Tabelle mit Art, Umfang, „erzeugt am“, Status
   („wird erzeugt …“, „bereit bis …“, „fehlgeschlagen“), Zahl der Mandate, Prüfwert (SHA-256,
   gekürzt mit vollständigem Wert im `title`) und Schaltfläche „Herunterladen“. Status wird alle
   5 Sekunden abgefragt, solange ein Export läuft.
7. **Hinweis zum Öffnen**: „Die Datei ist mit AES-256 verschlüsselt. Öffnen Sie sie z. B. mit
   7-Zip und dem Passwort. Der Windows-Explorer kann sie nicht öffnen.“

Meldungen:
- `EXPORT_RUNNING`: „Es wird bereits ein Export erzeugt. Bitte warten Sie, bis er fertig ist.“
- `USAGE_LIMIT_EXCEEDED`: „Heute wurden bereits 10 Exporte erzeugt. Weitere sind ab morgen
  möglich.“
- `PURPOSE_NOT_CONFIRMED`: „Bitte bestätigen Sie den Zweck des Vollexports.“
- `FULL_EXPORT_DISABLED`: „Der Vollexport ist nicht freigegeben.“
- `RESTORE_IN_PROGRESS`: „Exporte sind wegen Wartungsarbeiten vorübergehend nicht möglich.“
- Status `FAILED`: „Der Export ist fehlgeschlagen. Bitte erzeugen Sie ihn neu.“
- `NOT_FOUND` beim Download: „Dieser Export ist nicht mehr verfügbar. Bitte erzeugen Sie ihn
  neu.“

## Seite „Konten und Rollen“ (Änderung)

- Rolle „Export“ als dritte Rolle in Anzeige und Auswahl (FR-018, FR-019).
- Am eigenen Konto ist nur „Export“ änderbar; die übrigen Rollen sind dort deaktiviert, mit
  Hinweis „Eigene Rollen außer Export kann nur ein anderer Administrator ändern.“
- Rückfrage beim Vergeben von „Export“: „Mit der Rolle Export kann {Benutzerkennung} alle
  Mandatsdaten exportieren. Vergeben?“
