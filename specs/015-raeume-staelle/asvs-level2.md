# ASVS 5.0 Stufe 2: Räume, Ställe und Gruppen

| Anforderung | Umsetzung | Nachweis |
|---|---|---|
| V2.2 Eingaben am Server geprüft | Art nach Positivliste je Summe, Bezeichnung (Länge, Zeichen, Eindeutigkeit), Sortierreihenfolge, höchstens 50 Gruppen; Schema `additionalProperties: false` | `PositionGroupValidatorTest` |
| V2.3 Geschäftslogik nicht im Client umgehbar | Zugehörigkeit Position ↔ Gruppe derselben Summe am Server; Löschen nur mit Bestätigung, Positionen bleiben | `MandatePositionGroupsIT` |
| V8.2 Autorisierung je Funktion | nur die zuständige Vertrauensperson, wie Positionen (`changeContent`) | `AuthorizationMatrixIT`, `MandatePositionGroupsIT` |
| V14.2 Schutz personenbezogener Daten | Bezeichnungen nur im verschlüsselten Inhalt; Export und Aufbewahrung wie Positionstitel | `MandatePositionGroupsIT`, `MandateExportIT` |
| V15.4 Nebenläufigkeit | Version des Mandats bei jeder Änderung (409 bei veralteter Version) | `MandatePositionGroupsIT` |
| V16.3 Protokoll | Änderungsprotokoll mit `groups.<id>.*` und `positions.<id>.groupId` | `MandatePositionGroupsIT` |
