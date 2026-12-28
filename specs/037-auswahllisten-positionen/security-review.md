# Sicherheitsprüfung 037: Auswahllisten für Versicherungspositionen

**Stand**: 2026-12-28, nach der Umsetzung (tasks.md T029). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-V1 bis T-V8),
OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-V1 | Unbefugte ändern den Katalog | `/api/admin/**` nur Administratoren mit beiden Faktoren; `TemplateAdministration` prüft die Rolle erneut | `AuthorizationMatrixIT`, `TemplateAdministrationIT`, us57 (403 für eine Vertrauensperson) | erfüllt |
| T-V2 | Skript oder Steuerzeichen im Titel | dieselbe Prüfung wie bei Positionstiteln: Länge, keine Steuerzeichen; Ausgabe nur als Text über React, kein HTML | `PositionTemplateRulesTest`, `PositionTemplatePicker.test.tsx` | erfüllt |
| T-V3 | Vorlage hebt Regeln für Positionen aus | Die Vorlage füllt nur das Formular; der Server prüft jede Position wie bisher | `PositionTemplateIT` | erfüllt |
| T-V4 | Erfundene Vorlage oder geänderte Herkunft | Format und Vorhandensein beim Anlegen geprüft; beim Ändern bleibt die gespeicherte, eine andere wird abgewiesen | `PositionTemplateIT` | erfüllt |
| T-V5 | Übernommene Administratorsitzung verfälscht den Katalog | Verlauf mit altem und neuem Wert, Ereignis, 500 Änderungen je Tag, Zurückziehen statt Löschen, Datenbankrolle ohne Löschrecht | `TemplateAdministrationIT`, `UsageLimiterIT`, `DatabaseRoleIT` | erfüllt, Restrisiko siehe unten |
| T-V6 | Name eines Mitglieds im Katalog | Hinweis auf der Seite und am Titelfeld; Titel änderbar; Verlauf endet nach 731 Tagen | `PositionTemplatesPage.test.tsx` | erfüllt |
| T-V7 | Titel oder Vorlagen-ID in Logs, Adressen oder Browser-Speicher | Fehler nennen nur Feld und Code, das Ereignis nur Aktion und Anzahl; Suche nur im Browser, Katalog nur im Arbeitsspeicher der Seite | `TemplateAdministrationIT`, `PositionTemplatePicker.test.tsx` (nur ein Aufruf trotz Suche) | erfüllt |
| T-V8 | Zwei Administratoren überschreiben sich oder legen Doppel an | Version je Vorlage, eindeutiger Index auf Summe, Gruppe und Titel | `TemplateAdministrationIT` (auch gleichzeitig) | erfüllt |

## Weitere Punkte

- **Mengen**: höchstens 2.000 Vorlagen, 200 Zeichen je Titel, Größe des Rumpfs wie bei allen Aufrufen begrenzt. Die Suche
  vergleicht nur mit `includes`; ein Begriff kann keinen Ausdruck auslösen.
- **Transaktion**: Vorlage, Verlauf und Ereignis entstehen gemeinsam. Lässt sich das Ereignis nicht schreiben, bleibt der
  Katalog unverändert.
- **Neue Abhängigkeiten**: keine. Content-Security-Policy, Sitzung und Anmeldung sind unverändert.
- **Restrisiko**: Die Pflege verlangt bewusst keine erneute Anmeldung (ADR 0034). Wer eine angemeldete Administratorsitzung
  übernimmt, kann Vorschläge für neue Positionen verfälschen, aber keine bestehende Position und keinen Betrag. Der Verlauf
  zeigt jede Änderung.
