# Quickstart: Entwürfe und Sitzungsende prüfen

## Automatisch

```bash
./gradlew -p backend check     # DraftFormTest, DraftServiceIT, DraftRetentionIT, AuthStateIT, …
cd frontend && npm run check   # useDraft, DraftOffer, DraftsPage, SessionExpiryWarning, …
npx playwright test e2e/us44-entwuerfe.spec.ts
```

Die E2E-Tests verkürzen die Zeiten nicht in der Anwendung. Die Warnung prüfen sie mit der Uhr des
Browsers (`page.clock`). Das Sitzungsende simulieren sie, indem sie die Sitzung über „Sitzungen
beenden“ eines zweiten Tabs beenden; das Ende nach 8 Stunden deckt wie in US1 ein Integrationstest
mit verstellbarer Uhr ab (`SessionLifetimeIT`).

## Von Hand (lokaler Stack wie für die E2E-Tests, [Wartung](../../docs/operations/maintenance.md))

1. Als Vertrauensperson ein Mandat öffnen, „Bearbeiten“, Telefon und Bemerkung ändern, nicht
   speichern. Nach etwa 2 Sekunden zeigt das Formular „Entwurf gesichert um …“.
2. Ein privates Fenster öffnen und mit demselben Konto anmelden; die erste Sitzung endet nicht
   durch Abmelden. VERA öffnet das Formular „Mandat bearbeiten“ mit „Entwurf fortsetzen“.
   Fortsetzen: Telefon und Bemerkung stehen wieder da.
3. Eine Position ändern (Betrag), nicht speichern. In einem zweiten Tab die Reihenfolge der
   Positionen per Ziehen ändern. Im ersten Tab neu laden, „Meine Entwürfe“ → „Fortsetzen“: Das
   Formular meldet die Änderung und markiert die Reihenfolge mit dem gespeicherten Wert.
4. Eine Position ändern, ohne zu speichern, und den Dialog über „Abbrechen“ verlassen. Der Hinweis
   „Eingaben als Entwurf gesichert“ erscheint, und „Meine Entwürfe“ zeigt den Entwurf.
5. 13 Minuten nichts tun. Die Warnung „Ihre Sitzung endet in 1:59 Minuten“ erscheint. „Sitzung
   verlängern“ schließt sie.
6. Abmelden: Die Bestätigung nennt die Zahl der Entwürfe. Danach zeigen die Entwicklerwerkzeuge des
   Browsers keinen Speicher der Seite (Local Storage, Session Storage, IndexedDB, Cache).
7. Mit einem zweiten Konto `GET /api/drafts/<id>` des ersten Kontos aufrufen: `404`, und unter
   „Sicherheitsereignisse“ steht `DRAFT_NOT_ACCESSIBLE`.
8. Das Mandat irrtümlich angelegt löschen: Der Entwurf ist aus „Meine Entwürfe“ verschwunden.

## Erwartete Daten

In `mandate_drafts` stehen nur verschlüsselte Werte. Der Test `MarkerValueLeakIT` sucht
Markerwerte aus Entwürfen in allen Sammlungen und Logs.
