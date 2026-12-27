# VERA next

Mandatsverwaltung für Vertrauenspersonen: Modulith (`backend`, Java) mit React-Oberfläche (`frontend`).

Verbindlich ist `.specify/memory/constitution.md`; bei Widerspruch gilt sie. Vor Codeänderungen lesen.

## Regeln

- Test zuerst; jeder Bugfix bekommt einen Regressionstest.
- Module nur über ihre veröffentlichte API oder Ereignisse ansprechen. Vor Änderungen das
  README des Moduls lesen (`backend/src/main/java/de/vera/next/<modul>/README.md`) und mitpflegen.
- Jeder Typ und jede Funktion hat einen Doku-Kommentar.
- Eingaben immer serverseitig prüfen; keine Mandatsdaten in Logs, URLs oder Browser-Speicher.
- Fachliche Grenzwerte, Sätze und Fristen gehören mit Gültigkeitsdatum in die Einstellungen,
  nie fest in den Code. Technische Schutzgrenzen bleiben fest.
- `frontend/src/shared/api/schema.d.ts` nie von Hand ändern, sondern `npm run generate:api`.

## Prüfen

- Backend: `./gradlew -p backend check`
- Frontend: `cd frontend && npm run check` (Node 26)
- Abdeckung neuer Zeilen (mind. 80 %): `.github/scripts/new-coverage.py`

## Nachschlagen

- Entscheidungen: `docs/adr`
- Betrieb: `docs/operations`
- Gestaltung der Oberfläche: `frontend/design.md`
- Features: `specs/`

## Agent skills

### Issue tracker

GitHub Issues über `gh`; Specs liegen in `specs/`. Siehe `docs/agents/issue-tracker.md`.

### Triage labels

Die fünf Standard-Labels. Siehe `docs/agents/triage-labels.md`.

### Domain docs

Single-context: `GLOSSARY.md` und `docs/adr/`. Siehe `docs/agents/domain.md`.
