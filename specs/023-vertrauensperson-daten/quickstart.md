# Quickstart: Angaben der Vertrauensperson prüfen

## Voraussetzungen

Lokaler Stack wie in `docs/` beschrieben, mit Testkonten `e2e.01` bis `e2e.95`.
`e2e.95` hat keine Angaben (research R10).

## Automatisch

```bash
cd backend && ./gradlew check          # TrustedPersonDetailsIT, InsuranceDocumentTest, AuthorizationMatrixIT, …
cd frontend && npm run check           # SettingsPage, Layout, AccountsPage
npx playwright test e2e/us42-vertrauensperson-angaben.spec.ts
```

## Von Hand

1. Als `e2e.95` anmelden. Oben steht der Hinweis, und „Neues Mandat“ ist gesperrt (FR-007,
   FR-012).
2. Unter „Einstellungen“ Name und Telefon eintragen. Der Hinweis verschwindet ohne neue Anmeldung.
3. Eine IBAN mit falscher Prüfziffer eintragen: Es erscheint ein Feldfehler und nichts wird
   gespeichert. Eine gültige IBAN verlangt die erneute Anmeldung (FR-006).
4. Ein Mandat anlegen und die Version abschließen. Seite 1 des Dokuments zeigt Name und Telefon,
   mit Mobil und E-Mail eine Zeile darunter (FR-003).
5. Das Telefon ändern. Das Dokument der alten Version ist unverändert (gleiche Prüfsumme), eine
   neue Version zeigt das neue Telefon (FR-008).
6. Als Administrator unter „Konten und Rollen“ prüfen: Name und Telefon sind zu sehen, die übrigen
   Angaben nicht (FR-005).
7. Der Verlauf in den Einstellungen zeigt alle Änderungen, die IBAN nur gekürzt (FR-009).
