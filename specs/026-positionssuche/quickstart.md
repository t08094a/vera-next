# Quickstart: Suche nach Versicherungspositionen prüfen

## Automatisch

```bash
./gradlew -p backend check              # SearchTextTest, PositionMatcherTest, HitStateTest, PositionSearchIT, …
./gradlew -p backend performanceTest --tests '*PositionSearchPerformanceTest'   # SC-002
cd frontend && npm run check            # Suchfeld, Trefferliste, Sprung, Bezeichnungen
npx playwright test e2e/us45-positionssuche.spec.ts
```

`performanceTest` gehört nicht zu `check`; in der CI läuft er nachts.

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests, ein Konto einer Vertrauensperson mit vollständigen
Einstellungen.

**Vorbereitung**: Mandat A („Huber“) mit einem Kfz „Vario 724“, Hersteller „Fendt“, Fahrzeugart
„Traktor / Zugmaschine“, Kennzeichen „NEA-AB 123“, und einem Anhänger. Version 1 abschließen. Mandat B
(„Maier“) mit einem Kfz „Traktor alt“ und einer Gruppe „Maschinenhalle“.

1. **Alle Mandate:** Auf „Meine Mandate“ nach „nea ab123“ suchen. Genau ein Treffer in Mandat A mit
   der Fundstelle „Kennzeichen“.
2. **Eingrenzen:** „huber traktor“ findet nur den Traktor in A, „traktor“ beide, „huber“ allein nichts.
3. **Sprung:** Nach „traktor“ suchen und den Treffer in A öffnen: Die Position ist sichtbar und
   gekennzeichnet, die Liste bleibt offen. Den Treffer in B anklicken: VERA wechselt zu Mandat B.
4. **Im Mandat:** In Mandat A nach „traktor“ suchen: Es erscheint nur der Traktor aus A. Mandat
   verlassen: Die Liste ist weg.
5. **Entwurf:** In A den Versicherungsschein aktualisieren, den Anhänger entfernen und einen Pflug
   anlegen. Auf „Meine Mandate“ nach „anhänger“ suchen: „in der offenen Version entfernt“, der Treffer
   öffnet Version 1. „pflug“: „Entwurf – noch nicht abgeschlossen“. Im Entwurf selbst findet „anhänger“
   nichts und weist auf „auch frühere Versionen“ hin.
6. **Frühere Versionen:** Version 2 mit „gültig ab“ heute abschließen. „anhänger“ findet auf „Meine
   Mandate“ nichts; mit „auch frühere Versionen“ erscheint „nicht mehr versichert, zuletzt in Version 1“.
7. **Künftig gültig:** Version 3 mit „gültig ab“ in einem Monat abschließen und darin den Pflug
   entfernen: „pflug“ zeigt „entfällt ab …“.
8. **Gekündigt und archiviert:** Mandat B kündigen: Seine Treffer tragen „gekündigt zum …“. Ein archiviertes Mandat erscheint nur mit „auch archivierte Mandate“.
9. **Fremdes Konto:** Mit einem zweiten Konto dieselben Begriffe suchen: kein Treffer.
10. **Keine Spuren:** Adresszeile, Verlauf und Speicher des Browsers enthalten keinen Begriff. Nach dem
    Neuladen ist die Liste leer. In den Sicherheitsereignissen steht `POSITION_SEARCHED` ohne Begriff.
11. **Schmales Fenster und Tastatur:** Bei 400 Pixeln Breite verdeckt die Liste die Position nicht;
    Suchen, Treffer wählen und Schließen gehen ohne Maus.

Erwartete Texte: [contracts/ui.md](contracts/ui.md), Kennzeichnungen:
[data-model.md](data-model.md#kennzeichnung).
