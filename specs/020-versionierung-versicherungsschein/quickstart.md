# Quickstart: Versionierung prüfen

Voraussetzungen wie [019 quickstart](../019-einzelstuecke-abschreibung/quickstart.md); für E2E den
lokalen Stack frisch anlegen (Konten bis `e2e.93`).

1. Backend: `cd backend && ../gradlew test --tests '*VersionChangesTest' --tests '*MandateVersionsIT'`,
   danach `../gradlew check`.
2. Frontend: `cd frontend && npm run check`. E2E: `npx playwright test e2e/us39-versionierung.spec.ts`,
   danach die ganze Suite.
3. Manuell: Mandat anlegen → „Version 1 in Bearbeitung“; Positionen erfassen; „Version
   abschließen“: Vorschau zeigt alle Positionen als neu; abschließen → Positionen nur lesbar.
4. Anschrift ändern → keine neue Version; „Versionen → V1 ansehen“ zeigt die alte Anschrift.
5. „Versicherungsschein aktualisieren“ → V2 offen; eine Position ändern und zurückändern, eine
   anlegen und löschen, eine ändern → Vorschau nennt nur die letzte; „Zurücksetzen“ an ihr →
   „Abschließen“ gesperrt (keine Änderung); erneut ändern, abschließen mit „gültig ab“ heute.
6. Beispiel aus #54 nachspielen (V1–V3) → Historie wie im Issue.
7. V3 öffnen und verwerfen → Stand von V2, keine neue Version.
8. „gültig ab“ gestern bzw. in 13 Monaten → Feldfehler; Einstellung auf 24 Monate → 13 Monate geht.
9. Beitragsliste und Export: Mandat mit offener V1 fehlt; nach Abschluss erscheint es mit dem
   Stand der abgeschlossenen Version, auch während V2 offen ist.
10. Manuell (SC-005): eine Aktualisierung mit einer geänderten Position in unter 3 Minuten bis zum
    Abschluss.
11. V2 mit „gültig ab“ in einem Monat abschließen → Mandatsseite „gilt ab …“; Beitragsliste heute
    mit dem Stand von V1.
