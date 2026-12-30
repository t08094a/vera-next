# Quickstart: Prüfcode als QR-Code prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*CheckCode*' --tests '*CertificateCheck*' --tests '*LegacyCheck*' --tests '*InsuranceDocument*' --tests '*AuthorizationMatrix*' --tests '*StartupSafety*'
cd frontend && npx vitest run src/features/office src/features/check src/app
npx playwright test us67-pruefcode --trace off   # laufende Anwendung, Konten e2e.148, e2e.149, e2eadmin.35
```

## Von Hand

1. `./gradlew -p backend generateLocalSecrets` ergänzt `VERA_CHECK_CODE_KEY` in `.env`. Für alte Codes ein erfundenes
   `VERA_LEGACY_CHECK_SECRET` setzen.
2. Als Vertrauensperson eine Version abschließen und den Versicherungsschein drucken: QR-Code auf jeder Seite.
3. Als Geschäftsstelle „Prüfen“ öffnen, „Mit Kamera scannen“, Ausdruck davor halten: Die Eckdaten erscheinen, die Kamera geht aus.
4. Mit dem Handscanner fünf Ausdrucke nacheinander scannen, ohne die Maus zu berühren.
5. Ein Zeichen der Signatur ändern und in das Feld eingeben: „Nicht bestätigt“, keine Angaben.
6. Abmelden, den QR-Code mit dem Smartphone scannen, anmelden: Das Ergebnis erscheint. Als Vertrauensperson: nur der Hinweis.
7. Ausdruck kopieren, in Schwarzweiß einscannen, erneut prüfen.

## Nach dem Einspielen (Betreiber)

Einen alten Ausdruck mit dem echten Geheimnis prüfen. Das Geheimnis steht nur im Secret-Dienst.

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md), Texte: [contracts/ui.md](contracts/ui.md).
