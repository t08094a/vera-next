# ASVS 5.0 Stufe 2: Standardgruppen, Räume und Gebäude

| Anforderung | Umsetzung | Nachweis |
|---|---|---|
| V2.2 Eingaben am Server geprüft | `BuildingInput` mit Schema `additionalProperties: false`; Bezeichnung (Länge, Zeichen, Eindeutigkeit), höchstens 20 Gebäude, neue Gliederung nur als vollständige Liste der eigenen Gebäude und Räume ohne Standardgruppen (`NOT_A_PERMUTATION`); `sortOrder` unter 4 abgelehnt; `buildingId` Pflicht unter 4, sonst verboten; Standardarten in `PositionGroupInput` abgelehnt | `BuildingValidatorTest`, `PositionGroupValidatorTest` |
| V2.3 Geschäftslogik nicht im Client umgehbar | letztes Gebäude nicht löschbar; Standardgruppen nicht änderbar, löschbar oder ziehbar; Löschen mit Positionen nur mit Bestätigung; Zuordnung Position ↔ Gruppe und Raum ↔ Gebäude sowie die neue Reihenfolge am Server geprüft | `MandateBuildingsIT`, `MandatePositionGroupsIT`, `MandateHouseholdOrderIT` |
| V8.2 Autorisierung je Funktion | vier neue Endpunkte nur für die zuständige Vertrauensperson, über `changeContent` wie Gruppen | `AuthorizationMatrixIT`, `MandateBuildingsIT` |
| V8.3 Zugriff auf Objekte | Gebäude-ID nur innerhalb des eigenen Mandats aufgelöst; fremde oder unbekannte ID → 404 bzw. `UNKNOWN_BUILDING` | `MandateBuildingsIT` |
| V14.2 Schutz personenbezogener Daten | Gebäudebezeichnungen nur im verschlüsselten Inhalt; Export und Aufbewahrung wie Gruppenbezeichnungen; `toString()` ohne Werte | `MandateBuildingsIT`, `MandateExportIT`, `RetentionFieldsTest` |
| V15.4 Nebenläufigkeit | Version des Mandats bei jeder Änderung (409 bei veralteter Version) | `MandateBuildingsIT` |
| V15.2 Abhängigkeiten | neue Bibliothek `@atlaskit/pragmatic-drag-and-drop(-hitbox)` mit fester Version, Lizenz- und Schwachstellenprüfung, CI-Abhängigkeitsprüfung; fügt keine Stile ein, CSP unverändert | T028, CI |
| V16.3 Protokoll | Änderungsprotokoll mit `buildings.<id>.name|position`, `groups.<id>.position` (auch Umordnen) und `groups.<id>.buildingId`; keine Scheineinträge durch die Normalisierung alter Inhalte | `MandateBuildingsIT`, `MandateContentNormalizationTest` |
