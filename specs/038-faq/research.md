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

- **Decision**: Verboten sind Steuerzeichen (außer Zeilenumbruch in der Antwort) und Formatzeichen der Unicode-Klasse `Cf`,
  wie bei den festen Texten des Versicherungsscheins (021). Alle übrigen Zeichen sind erlaubt, auch `<` und `>`.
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

| Thema | Aussage | Beleg |
|-------|---------|-------|
| Umsatzsteuer | optierend, pauschalierend, netto und brutto, Häusliches Inventar immer brutto, Umstellen mit Vorschau, zurück ohne Umrechnung | Spec 008, 010 FR-030, 012 |
| Erntewerte | Berechnung je Art, Betrag nur vom Server, Aufrundung auf volle 50 € | Spec 014 |
| Referenzwerte | Destatis und LfL, nur Orientierung, keine Übernahme | Spec 014 |
| Aufräumarbeiten | Hinweis außerhalb des Prüfbereichs, Speichern möglich | Spec 013 |
| Versionen | erste Version, Aushändigung, spätere Versionen, Stammdaten, Zurücksetzen, Verwerfen | Spec 020, 033 |
| Sitzung | 15 Minuten, 8 Stunden, Hinweis 2 Minuten vorher | Spec 001, 025 |
| Entwürfe | Sicherung in Mandatsformularen, „Meine Entwürfe“ | Spec 025 |

Die Zeiten der Sitzung sind technische Schutzgrenzen und keine Einstellungen; die Antworten dürfen sie nennen (FR-013).

Eine eigene ADR ist nicht nötig: Die Entscheidungen folgen bestehenden Mustern (008, 021, 033) und stehen hier. Die reservierte
Nummer 0035 bleibt frei.
