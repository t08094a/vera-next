# Sicherheitsprüfung 041: Anlagen zum Antrag

**Stand**: 2026-12-28, nach der Umsetzung (tasks.md T024). Prüfmaßstab: Threat Model in
[plan.md](plan.md#threat-model) (T-A1 bis T-A12), [checklists/security.md](checklists/security.md), OWASP ASVS
5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-A1 | Anlage zu einem fremden Mandat | `VersionOutputs` liest zuerst über `MandateService.readOwn`; Einzugsermächtigung, Text und Gläubigerdaten erst danach; fremd und unbekannt 404 | `VersionAnnexesIT`, `ForeignMandateAccessIT`, E2E `us61` | erfüllt |
| T-A2 | Unbefugte lesen oder veröffentlichen Texte | `/api/admin/**` nur Administratoren mit beiden Faktoren; `Administrator.require` im Dienst | `AuthorizationMatrixIT` (5 Vorgänge), `AnnexTextsIT` | erfüllt |
| T-A3 | Übernommenes Administratorkonto verbreitet falsche Texte | erneute Anmeldung, Ereignis mit Person, 50 je Tag; Zahlungsempfänger nur aus dem Beitragseinzug | `AnnexTextsIT`, `UsageLimiterIT`, `SepaMandateIT` | erfüllt, Restrisiko unten |
| T-A4 | Fassung nachträglich ändern oder löschen | keine Funktion dafür; `annex_texts` in der Rolle nur lesen und einfügen | `DatabaseRoleIT` | erfüllt |
| T-A5 | Aktive Inhalte oder unlesbare Seiten | `AnnexMarkup` kennt vier Formen, alles andere ist Text; nur druckbare Zeichen; keine Verweise, Aktionen oder Dateien im PDF | `AnnexTextValidationTest`, `AnnexMarkupTest`, `AnnexDocumentTest` | erfüllt |
| T-A6 | Angaben des Mandats wirken als Auszeichnung | Angaben stehen in eigenen Feldern und gehen nie durch `AnnexMarkup` | `AnnexDocumentTest` | erfüllt |
| T-A7 | Falsche Fassung im Nachweis | Fassung aus `closedAt` der Version, jede Seite nennt sie | `VersionAnnexesIT` | erfüllt |
| T-A8 | SEPA-Formular ohne Einzugsermächtigung oder mit alter IBAN | heutiger Inhalt des Mandats; im Profil entfällt es, allein 409 | `SepaMandateIT`, E2E `us61` | erfüllt |
| T-A9 | Kein oder mehrfacher Lesezugriff | ein `readOwn` je Ausgabe, auch bei mehreren Dokumenten | `VersionAnnexesIT` | erfüllt |
| T-A10 | Riesige Texte oder Ausgaben | 20.000 Zeichen, 1.000 Zeilen, 64 KB je Anfrage, 20 Exemplare je Profil, Grenze der Lesezugriffe | `AnnexTextValidationTest`, `AuthorizationMatrixIT` (überlange Werte), `SepaMandateIT` (größte Texte) | erfüllt |
| T-A11 | Texte, Namen oder IBAN in Logs, Adressen, Ereignissen, Browser-Speicher | Ereignis nur mit Art und Nummer; `no-store`; `toString` der Datenklassen ohne Inhalt; kein Entwurf | `AnnexTextsIT`, `VersionAnnexesIT`, E2E `us49` | erfüllt |
| T-A12 | Zwei Administratoren überschreiben sich | gelesene Fassung und eindeutiger Schlüssel, sonst `STALE_VERSION`; die Eingabe bleibt im Feld | `AnnexTextsIT`, `AnnexesPage.test.tsx` | erfüllt |

## Weitere Punkte

- **Restrisiko**: Ein Administrator kann einen falschen Text veröffentlichen; er gilt sofort, ohne zweite Person. Ereignis und
  Fassungen machen es nachvollziehbar. Das entspricht 021 und 038 und braucht keinen Eintrag im Risikoregister.
- **Probedokumente** haben keine eigene Grenze. Nur Administratoren können sie anfordern, die Texte sind begrenzt, nichts wird
  gespeichert.
- **Personenbezug**: Ein Name in einem Text bliebe in der Fassung, weil VERA nichts löscht. Die Seite weist darauf hin; entfernen
  kann ihn nur der Betrieb mit eigenem Datenbankzugang.
- **Heruntergeladene Anlagen** enthalten Name, Anschrift und beim SEPA-Lastschriftmandat die IBAN. Wie beim Versicherungsschein
  löscht sie die Person selbst.
- **Keine neuen Abhängigkeiten und Umgebungsvariablen.** Neu ist das Recht auf `annex_texts`.
