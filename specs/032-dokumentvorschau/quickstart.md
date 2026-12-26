# Quickstart: Vorschau prüfen

## Automatisch

```bash
./gradlew -p backend check
cd frontend && npm run check
npx playwright test e2e/us40-versicherungsschein-dokument.spec.ts e2e/us41-organisation-logo.spec.ts \
  e2e/us48-kuendigungsschreiben.spec.ts e2e/us52-*.spec.ts e2e/us53-*.spec.ts e2e/us54-*.spec.ts
```

Erwartet: alles grün, 0 CSP-Verstöße, 0 fremde Anfragen.

## Von Hand

Voraussetzung: lokaler Stack wie für die E2E-Tests, ein Mandat mit abgeschlossener Version und vielen Positionen, ein Foto, je ein
Schreiben als PDF und als Bild. Nur erfundene Daten verwenden. Bezeichnungen und Meldungen: [contracts/ui.md](contracts/ui.md).

1. **Ansehen (US1):** „Versicherungsschein ansehen“ in Versionsleiste, Versionsliste und auf der Seite der Version. Scrollen, blättern,
   Seite 5 eingeben, dann 0 und 999: Hinweis, Seite bleibt. Auf 400 % ist die Schrift scharf. Schließen: Fokus und Leseposition
   wie vorher, kein Eintrag bei den Downloads des Browsers.
2. **Ungespeicherte Eingaben:** Mandat bearbeiten, Vorschau öffnen und schließen. Die Eingaben stehen noch da.
3. **Schmal:** Fenster unter 64 rem oder Handy: eine Seite, zwei Finger zoomen, Handy drehen: Seite bleibt.
4. **Drucken (US2):** auf Seite 3 mit 200 % und gedreht drucken. Der Ausdruck enthält alle Seiten ungedreht in normaler Größe. Blatt mit
   dem Ausdruck der heruntergeladenen Datei übereinanderlegen: höchstens 0,5 mm Abweichung.
5. **Herunterladen:** aus der Vorschau und direkt; beide Dateien sind gleich (`cmp`).
6. **Schreiben (US3):** PDF und Bild öffnen, ein quer gescanntes drehen, danach neu öffnen: wieder wie gespeichert. Direkter
   Download daneben öffnet keine Vorschau.
7. **Foto (US4):** kleines Foto antippen, vergrößern, schließen: gleiche Stelle im Mandat, kein neuer Tab.
8. **Probedokument (US5):** Briefkopf ändern, ohne zu speichern, ansehen; mit ungültigen Angaben erscheinen Fehler und kein Dialog.
9. **Lesezugriffe:** Schein öffnen, in der Vorschau drucken und herunterladen: genau ein `MANDATE_READ` in `security_events` für das Öffnen. Das Öffnen
   der Mandatsseite selbst steht getrennt davon.
10. **Sitzung:** Vorschau offen lassen, bis die Warnung kommt: Sie ist sichtbar und bedienbar. Nach dem Ende ist das Dokument weg, auch
    über „Zurück“ im Browser.
11. **Störung:** Netz trennen und öffnen: Meldung wie beim Download, „Erneut versuchen“ klappt nach dem Verbinden.
12. **Älterer Browser** (z. B. Safari 17): Hinweis mit „Herunterladen“, der Rest von VERA funktioniert.
13. **Geräte:** Schritte 1, 3, 4 und 6 auf iPhone, Android, Safari am Mac und Firefox; Zeiten nach SC-002 auf einem Handy.
14. **Screenreader:** Seitenansage, Text des Versicherungsscheins, Hinweis beim Schreiben.
