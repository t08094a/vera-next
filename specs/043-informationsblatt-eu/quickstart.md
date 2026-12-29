# Quickstart: Informationsblatt im EU-Layout prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*Annex*' --tests '*Sheet*' --tests '*Licence*' --tests '*VersionAnnexes*'
cd frontend && npx vitest run src/features/admin
npx playwright test us63-informationsblatt --trace off   # laufende Anwendung, Konten e2e.140 und e2eadmin.32
```

## Von Hand

1. Als Administrator „Verwaltung → Anlagen zum Antrag → Produktinformationsblatt“: die 14 Felder aus dem Entwurf des Vereins
   ausfüllen, „Probedokument ansehen“. Erwartet: zwei Seiten im EU-Layout.
2. Ausdruck in Schwarz-Weiß: Häkchen, X und Ausrufezeichen sind zu unterscheiden.
3. „Verwaltung → Organisation“: Zulassungsnummer eintragen, Probedokument erneut ansehen, Nummer steht im Kopf; danach entfernen.
4. Veröffentlichen, als Vertrauensperson eine Version abschließen und „Produktinformationsblatt“ einzeln ausgeben.
5. Empfangsbestätigung ausgeben: Sie nennt „Informationsblatt zu Versicherungsprodukten“ mit Fassung.

Regeln und Grenzen: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
