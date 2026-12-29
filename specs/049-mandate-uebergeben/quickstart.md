# Quickstart: Mandate übergeben prüfen

## Automatisch

```bash
./gradlew -p backend test --tests '*transfer*' --tests '*office*' --tests '*AuthorizationMatrix*' --tests '*ModuleStructure*' --tests '*DatabaseRole*' --tests '*UsageLimiter*'
cd frontend && npx vitest run src/features/transfers src/features/office src/features/mandates src/app
npx playwright test us69-mandate-uebergeben --trace off   # laufende Anwendung, Konten e2e.152 bis e2e.155 und e2eadmin.37
```

## Von Hand

1. Als Vertrauensperson A drei Mandate anlegen und abschließen, zu einem vierten einen Entwurf anfangen und nicht speichern.
2. „Übergaben“, „Mandate übergeben“: Das vierte ist gesperrt mit „offener Entwurf“. Zwei wählen, Person B und Grund wählen, erneut anmelden,
   anbieten. Die Mandate bleiben in der Liste von A.
3. Als B: Der Hinweis steht über der Mandatsliste. Das Angebot zeigt nur Nummern. Annehmen: Beide Mandate stehen in der Liste, samt Versionen und
   Dokumenten.
4. Als A die alte Adresse eines Mandats öffnen: „Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.“
5. Als Geschäftsführer unter „Meldungen“: genau eine Meldung „Übergabe“ mit beiden Nummern.
6. Ein Angebot ablehnen, eines zurückziehen: Die Mandate lassen sich neu anbieten.
7. Als Administrator Konto A sperren, unter „Übergaben bei Ausfall“ A wählen: Es stehen keine Namen da. Als Geschäftsführer stehen sie da.
   Ein Mandat an B anbieten, B nimmt an.
8. Ein weiteres anbieten, Konto A entsperren, als B annehmen: VERA weist es ab.

Regeln: [data-model.md](data-model.md), Schnittstelle: [contracts/api.md](contracts/api.md).
