# Sicherheitsprüfung 043: Informationsblatt im EU-Layout

**Stand**: 2026-12-29, nach der Umsetzung (tasks.md T022). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-S1 bis T-S7),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-S1 | Unbefugte ändern Blatt oder Zulassungsnummer | `/api/admin/**` nur Administratoren mit beiden Faktoren; Rolle im Dienst erneut geprüft | `AuthorizationMatrixIT`, `ProductSheetIT`, `LicenceNumberIT` | erfüllt |
| T-S2 | Übernommenes Administratorkonto verbreitet falsche Angaben | erneute Anmeldung, Ereignis mit Person, alte Fassungen bleiben, Verlauf der Nummer | `ProductSheetIT`, `LicenceNumberIT` | erfüllt, Restrisiko wie 041 |
| T-S3 | Aktive Inhalte, Links oder unlesbare Zeichen im PDF | abschließende Auszeichnung, nur druckbare Zeichen, Positivliste der Nummer; das PDF hat keine Verweise, Aktionen oder Dateien | `ProductSheetValidationTest`, `SheetDocumentTest`, `LicenceNumberIT` | erfüllt |
| T-S4 | Riesige oder verschachtelte Eingaben überlasten den Satz | Grenzen je Feld und zusammen, 64 KB je Anfrage, höchstens drei Seiten; gesetzt wird erst nach Rolle und Anmeldung | `ProductSheetValidationTest`, `ProductSheetIT` | erfüllt |
| T-S5 | SVG der Zeichen oder des Logos lädt fremde Inhalte | Zeichen gehören zum Programm, das Logo ist beim Hochladen geprüft (022), JSVG mit `DENY_EXTERNAL` | `SheetDocumentTest` | erfüllt |
| T-S6 | Textfassung und Blatt vermischt, alte Fassungen verändert | genau eines von beiden, Prüfung nach Art; `annex_texts` in der Rolle nur lesen und einfügen | `ProductSheetIT`, `VersionAnnexesIT`, `DatabaseRoleIT` | erfüllt |
| T-S7 | Texte oder Nummer in Logs und Ereignissen | Ereignis nennt nur Art und Nummer der Fassung oder die Art der Änderung; `toString` ohne Inhalt | `ProductSheetIT`, `LicenceNumberIT` | erfüllt |

## Weitere Punkte

- **Restrisiko** wie 041 und 021: Ein Administrator kann falsche Angaben veröffentlichen, sie gelten sofort. Ereignis, Fassungen und
  Verlauf machen es nachvollziehbar. Kein neuer Eintrag im Risikoregister.
- **Probedokumente** dürfen mehr als drei Seiten haben, damit man sieht, was zu kürzen ist. Die Zeichengrenzen begrenzen sie.
- **Keine Vereinstexte im Repository** (FR-015): Tests und E2E nutzen erfundene Texte. Der Entwurf des Vereins wurde nur örtlich
  gesetzt und angesehen.
- **Keine neuen Abhängigkeiten, Umgebungsvariablen oder Datenbankrechte.** Die Umrisse der Zeichen stehen unter Apache-2.0
  (`annex/icons/README.md`).
