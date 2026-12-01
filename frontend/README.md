# Frontend von VERA next

React 19, TypeScript 5.9 und Vite 8; Node 26 (`nvm use 26`). Die Oberfläche wird mit dem
Backend ausgeliefert und spricht nur mit dem eigenen Ursprung (contracts/ui.md).

## Aufbau

| Ordner                  | Inhalt                                                                                                                          |
| ----------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| `src/app`               | Routen je Anmeldeschritt, Sitzung mit Inaktivitätsüberwachung, Seitenrahmen, Neuladen bei Rückkehr aus dem Zwischenspeicher     |
| `src/features/auth`     | Anmeldung, zweiter Faktor, Erstanmeldung, Passkeys (WebAuthn), Zugang verwalten                                                 |
| `src/features/mandates` | Liste, Ansicht, Anlage- und Bearbeitungsformular, Dialoge für Kündigung, Ausschluss, Löschung und Widerspruch                   |
| `src/shared`            | API-Client (CSRF-Token, Problemantworten, 401 → Anmeldeseite), deutsche Formate für Beträge, IBAN und Datum, Bestätigungsdialog |
| `e2e`                   | Playwright-Tests je User Story und zum Datenschutz im Browser                                                                   |

`src/shared/api/schema.d.ts` wird aus `specs/001-mandatsverwaltung/contracts/openapi.yaml`
erzeugt (`npm run generate:api`, Prüfung `npm run check:api`).

## Regeln

- Keine Mandatsdaten, Passwörter oder Codes in Browser-Speicher, URLs oder Konsole; kein
  Service Worker; keine externen Skripte, Schriften oder Analysedienste.
- Mandatsformulare mit `autocomplete="off"`; Anmeldefelder für Passwortmanager.
- Prüfungen im Browser dienen nur der Bedienung; maßgeblich ist der Server.
- Jede Funktion und Komponente hat einen Doku-Kommentar (ESLint mit jsdoc).

## Befehle

```bash
npm ci                # Abhängigkeiten (ohne Installationsskripte, .npmrc)
npm run dev           # Entwicklung auf :5173 mit dem Backend auf :8080
npm run check         # Format, Lint, Typen, Doku-Lint, Unit-Tests mit Abdeckung
npm run e2e           # Playwright gegen die laufende Anwendung (quickstart.md)
```
