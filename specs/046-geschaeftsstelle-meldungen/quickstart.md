# Quickstart: Meldungen an die Geschäftsstelle prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*office*' --tests '*RoleManagement*' --tests '*AuthorizationMatrix*' --tests '*ModuleStructure*' --tests '*DatabaseRole*'
cd frontend && npx vitest run src/features/office src/features/admin src/app
npx playwright test us66-geschaeftsstelle --trace off   # laufende Anwendung, Konten e2e.146, e2e.147, e2eadmin.33, e2eadmin.34
```

## Von Hand

1. Als Administrator „Konten und Rollen“: Einem Konto die Rolle „Geschäftsführer“, einem anderen „Schreibkraft“ geben. Am eigenen
   Konto sind sie nicht wählbar.
2. Als Vertrauensperson Version 1 eines Mandats abschließen, danach Version 2 mit höherer Summe.
3. Als Geschäftsführer anmelden: „Meldungen (2)“ steht im Menü. Beide öffnen; Summen, Anzahl der Positionen und
   Versicherungsschein prüfen. Die Vorschau hat genau eine Seite.
4. Eine Meldung erledigen, unter „Erledigt“ wiederfinden, wieder öffnen. Als Schreibkraft dieselbe Meldung lesen: Es gibt keine
   Aktionen.
5. Eine Rückfrage schreiben, als Vertrauensperson über die Mandatsliste beantworten, die Antwort als Geschäftsführer lesen.
6. Als Vertrauensperson eine Kündigung erfassen und zurücknehmen: zwei weitere Meldungen.
7. Ein anderes gemeldetes Mandat als Fehlanlage löschen: Nur „Mandat gelöscht“ mit der Nummer bleibt.
8. Die Rolle entziehen: Der nächste Aufruf führt aus dem Bereich hinaus.

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
