# Research: Häufige Fragen (FAQ) in VERA

Grundlage: Issue #67 mit den Entscheidungen von Jochen vom 2026-12-27, Stand PR #175 (033): `OrganisationService`,
`LegacyImportSettingService`, `HandoverRulesPage.tsx`, `useRuleSetting.ts`, `RequestSizeLimitFilter`.

## R1 Wo die Fragen liegen

- **Decision**: Modul `organisation`, Dokument `_id: "faq"` in der Sammlung `organisation`.
- **Rationale**: Das Modul hält alle Einstellungen, die Administratoren pflegen, mit erneuter Anmeldung, Version, Verlauf und
  Ereignis. Die Datenbankrolle braucht keine neuen Rechte, die Rolle in Atlas bleibt also, wie sie ist.
- **Alternatives considered**: Eigenes Modul `faq` mit eigener Sammlung: Es müsste Anmeldung, Verlauf und Ereignis nachbauen
  oder dafür `organisation` öffnen, und die Atlas-Rolle müsste vor dem Einspielen geändert werden. Lohnt sich erst, wenn die
  FAQ eigene Fachlogik bekommt, etwa zusammen mit #68.

## R2 Ganze Liste oder einzelne Einträge speichern

- **Decision**: `PUT` ersetzt die ganze Liste, mit der gelesenen Version. Der Verlauf hält nur die betroffenen Einträge fest:
  vorher die Einträge, die es so nicht mehr gibt, nachher die, die es so noch nicht gab; sind nur Stellen getauscht, die
  Reihenfolge der Fragen.
- **Rationale**: Reihenfolge, Entfernen und Ändern sind damit eine Aktion und ein Verlaufseintrag. `replaceSetting` erledigt
  Transaktion und Versionskonflikt schon. Der volle alte und neue Text in jedem Eintrag wäre im Verlauf nicht lesbar.
- **Alternatives considered**: Ein Endpunkt je Eintrag: eigene IDs, eigene Reihenfolge und mehrere Konfliktfälle ohne Nutzen
  bei höchstens 50 Einträgen.

## R3 Mitgelieferte Fragen

- **Decision**: `backend/src/main/resources/organisation/faq.json`, beim Start gelesen und mit denselben Regeln geprüft wie
  eine Eingabe. Sie gelten mit Version 0, bis ein Administrator speichert. Danach gilt nur noch die gespeicherte Liste.
- **Rationale**: Dasselbe Muster wie bei Umsatzsteuersätzen und Aushändigung. Lange Texte sind als Ressource besser zu prüfen
  als im Java-Code. Ein Fehler darin fällt im Test auf, nicht erst beim Lesen.
- **Alternatives considered**: Beim Start in die Datenbank schreiben: Dann ließe sich nicht mehr unterscheiden, ob jemand die
  Texte geändert hat, und bessere Texte einer neuen Version kämen nie an.

## R4 Reiner Text

- **Decision**: Antworten sind Text mit Zeilenumbrüchen, dargestellt mit dem Baustein `preserve-lines`.
- **Rationale**: Kein Weg für Skripte oder Links (T-F1), kein Editor, keine neue Abhängigkeit. Absätze und Aufzählungen mit
  „–“ am Zeilenanfang bleiben lesbar.
- **Alternatives considered**: Markdown mit Bereinigung: neue Abhängigkeit und Angriffsfläche ohne belegten Bedarf.

## R5 Grenzen

- **Decision**: 50 Einträge, Thema 60, Frage 200, Antwort 3000 Zeichen, zusammen 20.000. Gezählt werden
  UTF-16-Einheiten, wie Java und JavaScript es tun. Kein `maxLength`, weil der Browser eingefügten Text sonst ohne Hinweis abschneidet.
- **Rationale**: Auch wenn jedes Zeichen drei Byte braucht („€“, „–“), bleibt die Anfrage unter der bestehenden Grenze von
  64 KB; der Filter muss nicht geändert werden. Die mitgelieferten Fragen brauchen weniger als die Hälfte.
- **Alternatives considered**: Die Grenze für diesen Endpunkt anheben: mehr Angriffsfläche ohne Bedarf.

## R6 Zeichen

- **Decision**: Verboten sind Steuerzeichen (`Cc`, außer Zeilenumbruch in der Antwort), Formatzeichen (`Cf`, darunter die
  Zeichen für die Schreibrichtung), Zeilen- und Absatztrenner (`Zl`, `Zp`) und unvollständige Zeichen (`Cs`), ähnlich wie bei den
  festen Texten des Versicherungsscheins (021). Alle übrigen Zeichen sind erlaubt, auch `<` und `>`.
- **Rationale**: Unsichtbare Zeichen und Schreibrichtungswechsel können Text verfälschen. `<` und `>` sind bei Ausgabe als
  Text harmlos und in Erklärungen üblich.

## R7 Oberfläche

- **Decision**: Lesen mit `details`/`summary` je Frage unter einer Überschrift je Thema. Pflege mit einem `details` je
  Eintrag, darin Thema, Frage und Antwort sowie „Nach oben“, „Nach unten“ und „Entfernen“. Nach dem Verschieben steht der
  Fokus auf dem Eintrag, dessen Beschriftung seine neue Stelle nennt.
- **Rationale**: `details` ist ohne Skript bedienbar und schon gestaltet. Zugeklappte Einträge halten die Liste übersichtlich;
  Einträge mit Fehler öffnen sich.
- **Alternatives considered**: Ziehen und Ablegen wie bei Räumen (016): zusätzlich zur Tastaturbedienung nötig, ohne Gewinn
  bei kurzen Listen.

## R8 Belege der mitgelieferten Antworten (SC-004)

Jede Antwort ist einzeln mit den Anforderungen verglichen (Stand 2026-12-28). Bezeichnungen der Oberfläche prüft der Vergleich
mit den Seiten selbst.

| Nr. | Frage | Beleg |
|-----|-------|-------|
| 1 | optierend, pauschalierend | 008 FR-001, FR-002 und die Erklärung am Feld |
| 2 | netto, brutto | 008 FR-003, FR-006; 018 FR-001; Folgen: Erklärung am Feld (008 FR-002) |
| 3 | auf „optierend“ umstellen | 008 FR-004, FR-006, FR-007, FR-009; 010 FR-030 und Research (je Stück, volle 50 €) |
| 4 | „Optierend“ zurücknehmen | 008 FR-011, ohne Häusliches Inventar |
| 5 | Nebenversicherung | Satzung § 33 Nr. 3 (Mindestsumme) und Nr. 4 (Abzug); § 77 VVG (Mitteilung an jeden Versicherer). Die Satzung erklärt den Begriff nicht; die Erklärung folgt dem üblichen Gebrauch im Versicherungsrecht. Die Mindestsumme bleibt ungenannt, weil sie eine fachliche Grenze ist (Stand 2026-12-29) |
| 6 | Betrag eines Erntewerts | 014 FR-002, FR-003, FR-005 |
| 7 | Referenzwerte | 014 FR-014, FR-020 und Research (Nettopreise) |
| 8 | volle 50 € | 014 FR-010, FR-011; 010 FR-030 |
| 9 | Hinweis zu den Aufräumarbeiten | 014 FR-007 (Anteil an Summe 1 einschließlich der Aufräumarbeiten), FR-012 |
| 10 | erste Version | 020 FR-002, FR-018; 033 FR-006, FR-013; 001 FR-017 (Versicherungsschein und Satzung); Export 020 FR-015 |
| 11 | abgeschlossenen Schein ändern | 020 FR-002, FR-006, FR-011, FR-012 |
| 12 | ohne neue Version ändern | 020 FR-003, FR-004 (Ausnahme „gültig ab“); 033 FR-005, FR-009 (Aushändigung) |
| 13 | Beginn einer Version | 020 FR-005, FR-019 |
| 14 | Änderungen zurücknehmen | 020 FR-004, FR-010, FR-017 |
| 15 | Ende der Sitzung | 001 FR-004; 025 FR-013 |
| 16 | nicht gespeicherte Eingaben | 025 FR-001, FR-002, FR-005, FR-017 |
| 17 | meine Entwürfe | 025 FR-006, FR-009, FR-011 |

Die Zeiten der Sitzung sind technische Schutzgrenzen und keine Einstellungen; die Antworten dürfen sie nennen (FR-013).

Eine eigene ADR ist nicht nötig: Die Entscheidungen folgen bestehenden Mustern (008, 021, 033) und stehen hier. Die reservierte
Nummer 0035 bleibt frei.
