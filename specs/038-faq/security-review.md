# Sicherheitsprüfung 038: Häufige Fragen

**Stand**: 2026-12-28, nach der Umsetzung (tasks.md T016). Prüfmaßstab: Threat Model in
[plan.md](plan.md#threat-model) (T-F1 bis T-F7), [checklists/security.md](checklists/security.md), OWASP ASVS
5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-F1 | Ein Text führt Code aus oder lockt auf eine fremde Seite | `FaqPage` gibt Thema, Frage und Antwort nur als Text aus; keine Auszeichnung, keine Links; Content-Security-Policy unverändert | `FaqPage.test.tsx` („Antworten als Text“), E2E `us58` (Antwort mit `<b>`, keine Verstöße gegen die Policy) | erfüllt |
| T-F2 | Unbefugte ändern oder lesen die Fragen | Lesen nur mit der Rolle Vertrauensperson, `/api/admin/**` nur Administratoren, beides mit zwei Faktoren | `AuthorizationMatrixIT` (`getFaq`, `getAdminFaq`, `changeFaq`), `FaqIT.roles` | erfüllt |
| T-F3 | Ein übernommenes Administratorkonto verbreitet falsche Anweisungen | erneute Anmeldung vor jeder Änderung; Verlauf mit altem und neuem Text; Sicherheitsereignis; alles in einer Transaktion | `FaqIT.refusals`, `.changeHistory`, `.allOrNothing` | erfüllt |
| T-F4 | Übergroße oder präparierte Eingaben | `FaqValidation`: Länge je Feld, 50 Einträge, 20.000 Zeichen zusammen, keine Steuer-, Format- und Richtungszeichen; 64 KB je Anfrage; unbekannte Felder 400 | `FaqValidationTest`, `FaqIT.refusals`, `.largest` | erfüllt |
| T-F5 | Zwei Administratoren überschreiben sich | gelesene Version, sonst `STALE_VERSION` (409); die Seite lädt den aktuellen Stand | `FaqIT.refusals`, `FaqAdminPage.test.tsx` („Versionskonflikt“) | erfüllt |
| T-F6 | Texte in Logs, Ereignissen, Adressen oder Browser-Speicher | Fehler nennen Feld und Code; das Ereignis nennt nur die Art `FAQ`; kein Entwurf | `FaqIT.noTextOutside`, E2E `us49` (Browser-Speicher bleibt auf beiden Seiten leer) | erfüllt |
| T-F7 | Namen oder Mandatsdaten in einem Text für alle Vertrauenspersonen | Hinweis am Anfang der Verwaltungsseite | `FaqAdminPage.test.tsx` („weist auf die Leser … hin“) | erfüllt |

## Weitere Punkte

- **Restrisiko**: Falsche oder personenbezogene Inhalte erkennt VERA nicht. Sie lassen sich sofort ändern; der alte Text
  bleibt bis zu 731 Tage im Verlauf, sichtbar nur für Administratoren (plan.md, `docs/data-retention.md`).
- **Mitgelieferte Texte**: `FaqDefaultsTest` stellt sicher, dass sie die Prüfung bestehen, keine einstellbaren Werte nennen
  und bei der Umsatzsteuer an Steuerberaterinnen und Steuerberater verweisen.
- **Keine neuen Abhängigkeiten, Sammlungen, Umgebungsvariablen oder Datenbankrechte.**
