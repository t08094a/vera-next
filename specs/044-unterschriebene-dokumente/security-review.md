# Sicherheitsprüfung 044: Unterschriebene Dokumente am Mandat

**Stand**: 2026-12-29, nach der Umsetzung und den Befunden des Code-Reviews (tasks.md T029, T033 bis T035). Prüfmaßstab: Threat Model in
[plan.md](plan.md) (T-U1 bis T-U12), [checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-U1 | Fremdes Dokument lesen, ablegen oder entfernen | `SignedDocuments` sucht zuerst das eigene Mandat; jede Abfrage in `SignedDocumentStore` nennt Mandat und Kennung (128 Zufallsbits); fremd und unbekannt gleich 404 | `SignedDocumentsIT.foreign`, `ForeignMandateAccessIT` | erfüllt |
| T-U2 | Administrator oder Konto mit nur einem Faktor greift zu | Filterkette; Dienst prüft die Person über `MandateService` erneut | `AuthorizationMatrixIT` | erfüllt |
| T-U3 | Präparierte Datei greift Server oder Betrachter an | `UploadedFileCheck` für Schreiben und Dokumente gemeinsam: Inhalt, Passwort, Skripte, Anhänge, Umfang beim Entpacken; Bilder neu geschrieben; höchstens zwei Prüfungen zugleich | `UploadedFileCheckTest`, `SignedDocumentsIT.rejectedFiles` | erfüllt; Restrisiko R-26 unverändert |
| T-U4 | Datei wird als Seite von VERA ausgeführt | nur als Anhang mit erkanntem Format und `nosniff`; Vorschau nur als Bild (ADR 0031) | `SignedDocumentsIT.life`, us64 | erfüllt; Restrisiko R-28 unverändert |
| T-U5 | Große oder viele Dateien überlasten Speicher und Datenbank | 10 MB am Pfad vor dem Lesen begrenzt; 100 Vorgänge je Tag; 200 Dokumente und zusammen 200 MB je Mandat | `RequestSizeLimitFilterTest`, `UsageLimiterIT`, `SignedDocumentsIT.limits`, `SignedDocumentKeyChangePerformanceTest` | erfüllt; Gesamtgrenze nach dem Review ergänzt |
| T-U6 | Multipart als Weg an JSON-Prüfung oder Größe vorbei | `RestrictedMultipartResolver`: nur `POST` auf diesem Pfad und beim Import; Teile bleiben im Speicher; unbekannte Felder abgewiesen | `RestrictedMultipartResolverTest`, `SignedDocumentsIT.rejectedDetails` | erfüllt |
| T-U7 | Datei ohne Mandat oder mit altem Schlüssel bleibt zurück | jede Änderung liest das Mandat in der Transaktion neu und belegt es (`claimForDocuments`); der Verlierer wiederholt | `SignedDocumentsIT.concurrentDeletion`, `.concurrentStorage`, `.concurrentChange`, `.nothingRemains`, `SignedDocumentKeyMaintenanceIT.concurrentKeyChange` | erfüllt |
| T-U8 | Abruf ohne Eintrag im Zugriffsprotokoll | Eintrag vor der Ausgabe von Liste und Datei, sonst 503 | `SignedDocumentsIT.nothingWithoutReadEvent` | erfüllt |
| T-U9 | Nachweis wird nachträglich entfernt | nach der Archivierung nur Nachgereichtes 24 Stunden lang; Entfernen im Änderungsprotokoll; Abweisung als Sicherheitsereignis, auch wenn erst die Transaktion die Archivierung bemerkt | `SignedDocumentsIT.archived`, `.archivedMeanwhile`, `SignedDocumentRulesTest` | Restrisiko R-34 (Entfernen vor der Archivierung), akzeptiert am 2026-12-29 (Jochen) mit der Auflage, das Original auf Papier aufzubewahren |
| T-U10 | Bezeichnung oder Dateiname in Logs, Adressen, Protokollen oder Export | Bezeichnung nur im Körper und verschlüsselt; Dateiname weder gesendet noch gelesen; Protokoll nennt Art, Version, Kennung; `toString` ohne Werte | `MarkerValueLeakIT`, `ExportContentIT`, `SignedDocumentStoreIT`, `signedDocumentsApi.test.ts` | erfüllt |
| T-U11 | Dokumente bleiben länger als erlaubt | Kürzung nach Art ab X+4, Löschung ab X+11 und mit dem Mandat | `SignedDocumentRetentionIT`, `SignedDocumentsIT.deletion` | erfüllt |
| T-U12 | Schnittstelle für #78 umgeht Rechte oder Protokoll | `SignedCertificates` gibt nur Versicherungsscheine zu nicht eingeschränkten Mandaten heraus; Recht und Protokoll liegen beim Aufrufer und stehen im Vertrag; bis #78 ohne Aufrufer | `SignedDocumentsIT.publishedCertificates` | erfüllt; #78 muss R-26, R-28 und ADR 0031 neu bewerten |

## Weitere Punkte

- **Datenbankrechte**: `veraApp` darf in `signed_documents` lesen, anlegen, ändern und löschen, `veraRetention` nur lesen und löschen
  (`DatabaseRoleIT`). Die Rollen müssen vor dem Einspielen geändert sein.
- **Browser**: weder Dokument noch Bezeichnung im Browser-Speicher (us64).
- **Keine neuen Abhängigkeiten oder Umgebungsvariablen.**
