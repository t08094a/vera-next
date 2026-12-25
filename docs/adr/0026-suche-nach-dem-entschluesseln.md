# ADR 0026: Suche nach Versicherungspositionen nach dem Entschlüsseln

**Status**: Angenommen (2026-12-24, mit der Umsetzung von Feature 026-positionssuche; Grundlage
research R1 bis R9, Issue #57).

## Kontext

Vertrauenspersonen sollen Positionen in ihren Mandaten finden, z. B. über ein Kennzeichen, ohne das
Mandat zu kennen. Mandatsinhalte und Versionen liegen je Mandat verschlüsselt (001 R20, 020 FR-021);
die Datenbank kann darin nicht suchen (ADR 0002, ADR 0005). Eine Vertrauensperson kann bis zu 1.000
Mandate betreuen (001 SC-004). Eine falsche Auskunft „ist versichert“ kann im Schadenfall Geld kosten.

## Entscheidung

- **Kein Suchindex**: Der Server liest die eigenen Mandate in Gruppen zu 10, lädt und entschlüsselt
  Versionen nur für das Mandat, das an der Reihe ist, und vergleicht im Speicher. Es entstehen keine zusätzlichen Mandatsdaten; gespeichert werden nur Zähler
  und Ereignis.
- **Suchbereich nach Ort** (Jochen 2026-12-24): in der Mandatsübersicht alle eigenen Mandate, im
  geöffneten Mandat nur dieses; frühere Versionen und archivierte Mandate auf Wunsch.
- **Vergleich**: normalisierte Texte mit `contains`, keine regulären Ausdrücke. Jedes Wort muss
  vorkommen, mindestens eines in der Position selbst; Name, Gruppe und Gebäude grenzen nur ein.
- **Kennzeichnung auf dem Server**: Jeder Treffer trägt genau eine Angabe, wie er vom heute gültigen
  Stand abweicht (`HitState`, Tabelle im Datenmodell, ein Test je Zeile). Auch bei künftig gültiger
  Version oder offenem Entwurf fehlt kein heute versicherter Gegenstand.
- **`POST` mit Rumpf**: Der Suchbegriff steht nie in Adresse, Protokoll, Ereignis oder Fehlermeldung.
- **Protokoll**: eigene Ereignisart `POSITION_SEARCHED` mit den Mandaten der ausgegebenen Treffer,
  geschrieben vor der Antwort (ADR 0007).
- **Feste Schutzgrenzen**: 2 bis 100 Zeichen, 200 Treffer, 60 Suchen je 10 Minuten, 15 Sekunden je
  Suche. Eine abgebrochene Suche oder ein nicht lesbares Mandat macht das Ergebnis sichtbar
  unvollständig, nie zur Fehlanzeige.
- **Interne Bemerkungen** werden durchsucht, ihr Text verlässt den Server aber nicht (Jochen
  2026-12-24): Die Trefferliste bleibt neben Mandaten anderer Mitglieder offen.
- **Treffer nur im Speicher der Seite**: Neuladen, Abmelden und Sitzungsende leeren sie.

## Folgen

- Gemessen mit 1.000 Mandaten zu je 50 Positionen und je 5 Versionen (`PositionSearchPerformanceTest`,
  Entwicklungsrechner): 95 % der Suchen unter 1 s, mit allen Versionen unter 3 s. Die Grenzen
  aus SC-002 (3 s und 10 s) prüft der nächtliche Lauf.
- Der Aufwand wächst mit der Größe des Bestands. Eine Suche der Geschäftsstelle über alle Mandate
  (#91) braucht eine eigene Entscheidung.
- Eine übernommene Sitzung kann gezielt suchen (Risikoakzeptanz R-23).

## Verworfen

- **Blinder Index** (HMAC je Wort oder Wortteil): müsste bei jeder Änderung, Kürzung, Löschung und
  Schlüsselpflege nachgeführt werden und verriete Häufigkeiten.
- **Klartextindex**: verstößt gegen 001 SC-012.
- **Zwischenspeicher entschlüsselter Mandate**: Klartext länger als nötig im Speicher.
- **`GET` mit Parametern**: Begriff in Zugriffsprotokollen und Verlauf.
- **Mehrere Threads**: in der Messung langsamer und unnötig.

## Nachtrag 029: Filter der Positionsliste im Browser

Der Filter über den Positionen eines geöffneten Mandats (specs/029-positionsliste-filtern) vergleicht
im Browser: Die Seite hat alle Positionen schon, so verlässt der Begriff den Browser nicht, und es
braucht weder Endpunkt noch Protokoll noch Nutzungsgrenze.

- **Zwei Fassungen derselben Regeln**: `SearchText` und `PositionMatcher` auf dem Server,
  `searchText.ts` und `positionMatch.ts` im Frontend. Die gemeinsamen Prüffälle in
  `backend/src/test/resources/mandate/search-cases.json` laufen gegen beide (`SearchCasesTest`,
  `positionMatch.test.ts`); weicht eine Seite ab, schlägt ihr Test fehl.
- **Folge**: Eine neue durchsuchte Angabe gehört in beide Vergleiche und in die Prüffälle.
- **Verworfen**: Filtern über den Server (Verzögerung, Protokoll je Eingabe, Begriff verlässt den
  Browser) und eine einfachere Regel im Browser (Suche und Filter fänden Verschiedenes).
