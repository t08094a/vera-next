# Oberfläche – Ergänzung zu 001

Keine neue Route, keine neue Seite. Neu in der Verwaltung: Hinweis zum Verzeichnis (R-20, unten).

| Stelle | Änderung | Anforderung |
|--------|----------|-------------|
| Mandatsformular, Feld IBAN | Vierergruppen beim Tippen ohne Sprung des Cursors; Zustand „gültig“ unter dem Feld; Fehler mit Art beim Verlassen und beim Speichern; Meldungstexte siehe unten | FR-004, FR-005 |
| Mandatsformular, unter dem Feld IBAN | deutsche IBAN gültig: „Bankname, Ort · BIC“; Bankleitzahl unbekannt: „Bank unbekannt, bitte IBAN mit dem Mitglied abgleichen“; `aria-live="polite"` | FR-006, FR-007 |
| Mandatsformular, Einzugsermächtigung „Ja“ | lädt das Verzeichnis einmal je Sitzung; bis es da ist, keine Bankzeile; Fehler beim Laden: keine Bankzeile, Speichern bleibt möglich | FR-012 |
| Detailansicht Mandat | Bank unter der IBAN aus `Mandate.bank`, mit „Quelle: Deutsche Bundesbank“; Hinweis, wenn die gespeicherte IBAN die Regeln verletzt (research R8) | FR-006, Randfälle |
| Mandatsliste | unverändert, keine Bankangaben | 001 FR-023 |

## Meldungstexte (`fieldMessages.ts`, `bankAccount.iban`)

| Code | Text |
|------|------|
| `INVALID_CHARACTERS` | Die IBAN enthält unzulässige Zeichen. Erlaubt sind Buchstaben und Ziffern. |
| `COUNTRY_NOT_ALLOWED` | Für eine Lastschrift sind nur IBANs aus dem SEPA-Raum zulässig. |
| `INVALID_LENGTH` | IBANs aus {Land} haben {n} Zeichen, eingegeben sind {m}. |
| `INVALID_STRUCTURE` | Die IBAN ist für {Land} falsch aufgebaut. Bitte die Eingabe prüfen. |
| `INVALID_CHECKSUM` | Die Prüfziffer der IBAN stimmt nicht. Bitte die Eingabe prüfen. |

`{Land}` ist der deutsche Ländername aus `Intl.DisplayNames`, `{n}` stammt aus den Regeln,
`{m}` aus dem Feld. Die Serverantwort enthält diese Werte nicht.

## Hinweis zum Verzeichnis in der Verwaltung (FR-017, R-20)

In der Navigation der Verwaltung (`AdminNav`, auf jeder Seite der Verwaltung) ein Hinweis mit
`role="note"`, solange offene Hinweise da sind; keine Markierung an einem Menüpunkt, weil es
keine eigene Seite gibt. Fehler beim Laden: kein Hinweis, die Navigation funktioniert wie bisher.

| Art | Text |
|-----|------|
| Überschrift | Hinweis zum Bankleitzahlenverzeichnis der Bundesbank |
| `CHANGED` | Am {Datum} hat VERA eine neue Fassung (gültig ab {validFrom}) übernommen, die Angaben bekannter Banken ändert ({changedCount} Änderungen). Darunter je Änderung: „{BLZ}: {Bankname/Ort/BIC} {alt} → {neu}“; bei mehr als 20: „und {n} weitere“. |
| `REJECTED` | Am {Datum} hat VERA eine neue Fassung abgelehnt: {Grund}. Die bisherige Fassung bleibt in Gebrauch. Bei Wiederholung: „Seitdem {n}-mal, zuletzt am {Datum}.“ |
| Handlungshinweis | Erscheint Ihnen eine Änderung falsch oder häufen sich Ablehnungen, informieren Sie den Betrieb. Er kann den Abruf abschalten. |
| Schaltfläche | „Zur Kenntnis genommen“ bestätigt alle angezeigten Hinweise; danach „Danke. Der Hinweis wird bis zur nächsten auffälligen Änderung nicht mehr angezeigt.“ |

Gründe:

| Code | Text |
|------|------|
| `PAGE_CHANGED` | die Download-Seite der Bundesbank hat sich verändert |
| `TOO_LARGE` | die Datei ist zu groß |
| `INVALID_FILE` | die Datei verletzt die Feldregeln |
| `TOO_FEW_BANKS` | die Datei enthält zu wenige Banken |
| `TOO_MANY_REMOVED` | zu viele Bankleitzahlen sind weggefallen |
| `UNUSUAL_VALIDITY_START` | die Gültigkeit beginnt an einem ungewöhnlichen Tag |
| `UNUSUAL_VALIDITY_LENGTH` | die Gültigkeit ist ungewöhnlich lang oder kurz |
| `OLDER_THAN_IN_USE` | die Bundesbank bietet eine ältere Fassung an als die in Gebrauch |

Bankname, Ort und BIC erscheinen nur als Text (React escapt), nie als HTML oder Link.
