# Sicherheitsprüfung 021: Versicherungsschein als DIN-A4-Dokument

**Stand**: 2026-12-22, nach der Umsetzung (tasks.md T031). Prüfmaßstab: Threat Model in
[plan.md](plan.md) (T-D1 bis T-D10), [checklists/security.md](checklists/security.md), OWASP ASVS
5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-D1 | Dokument eines fremden Mandats abrufen | Abruf über `MandateService.readOwn` (Besitzprüfung, 404); eingeschränkte Mandate liefern nichts | `VersionDocumentIT.accessRules`, `AuthorizationMatrixIT` | erfüllt |
| T-D2 | Interne Bemerkung oder fremde Daten im Dokument | Dokument nur aus Schnappschuss, Briefkopf, Benutzerkennung, Bank, Grenze; interne Bemerkung wird nie gelesen | `InsuranceDocumentTest` (firstPage, contents) | erfüllt |
| T-D3 | PDF im Browser- oder Proxy-Cache | `Cache-Control: no-store`, Anhang mit Dateiname ohne Namen des Mitglieds | `VersionDocumentIT.storedAtClosing`, `MarkerValueLeakIT` | erfüllt |
| T-D4 | Manipulierter Briefkopf, aktive Inhalte | Längen-, Steuer- und Formatzeichenprüfung, IBAN wie 007; PDF ohne OpenAction, Formulare, eingebettete Dateien | `LetterheadIT.fieldErrors`, `InsuranceDocumentTest.firstPage` | erfüllt |
| T-D5 | Viele Abrufe | Lesegrenze `MANDATE_READ`; Dokument wird gespeichert, nicht je Abruf erzeugt | `VersionDocumentIT` (Abruf < 1 s) | erfüllt |
| T-D6 | Gespeichertes PDF geändert oder vertauscht | verschlüsselt, gebunden an Mandat und Nummer; Rolle der Anwendung ohne `update` | `DatabaseRoleIT`, `VersionDocumentIT.damaged` | erfüllt |
| T-D7 | Neue Abhängigkeit mit Schwachstellen | nur `com.github.librepdf:openpdf` 4.0.1, keine Pflichtabhängigkeiten; Prüfsumme mit Maven Central abgeglichen; OSV-Scan in der CI | `verification-metadata.xml`, CI | erfüllt |
| T-D8 | PDF mit Angaben ohne Aufbewahrungspflicht nach X+4 | Vertragsdokument bis X+11 (Jochen), Löschung mit dem Mandat und nach Wiederherstellung | `ReduceIT.reducesVersions`, `EraseIT`, `MandateVersionsIT` | erfüllt |
| T-D9 | Beschädigtes PDF ausgeliefert | SHA-256-Vergleich vor Auslieferung; sonst 409 `DOCUMENT_DAMAGED` und `DOCUMENT_INTEGRITY_FAILED` | `VersionDocumentIT.damaged` | erfüllt |
| T-D10 | Abschluss ohne Dokument | Erzeugung vor der Transaktion, Speicherung in ihr; Fehler oder > 5 MB → 409 `DOCUMENT_FAILED`, Version bleibt offen | `VersionDocumentFailureIT` | erfüllt |

## Weitere Punkte

- **Schlüsselpflege**: verschlüsselt die Dokumente mit (`MaintenanceIT.reencrypts`).
- **Startschritt**: erzeugt fehlende Dokumente einmalig, Fehler werden protokolliert und beim
  nächsten Start wiederholt (`VersionBootstrapIT`).
- **Logs**: Fehler bei der Erzeugung nennen nur Mandat, Version und Fehlerklasse.
- **Nach dem Code-Review**: Download per `fetch` mit Meldung bei `DOCUMENT_DAMAGED`
  (`DocumentDownload.test.tsx`); Startschritt speichert nur, wenn der Datenschlüssel des Mandats
  unverändert ist (Transaktion mit Bedingung, Schreibkonflikt mit der Schlüsselpflege), liest nur
  Schlüssel per Stream und erzeugt nichts für gekürzte Versionen (`VersionBootstrapIT`).
- **Probedokument** (`POST /api/admin/organisation/letterhead/sample`): nur Administratoren
  (`AuthorizationMatrixIT`, `LetterheadIT`), erfundene Daten, nichts gespeichert, `no-store`.
- **Sperre ohne Briefkopf**: kein Mandat und kein Abschluss mit unvollständigem Briefkopf
  (`VersionDocumentIT.letterheadIncomplete`); ein zu langer Briefkopf wird beim Speichern
  abgelehnt (`LetterheadIT.tooLongForDocument`).

## Restrisiken

- Zeichen außerhalb von WinAnsi erscheinen als „?“ (research R2); eine eingebettete Schrift kommt
  bei Bedarf mit PDF/A.
- Die Benutzerkennung der Vertrauensperson steht bis #74 im Dokument; mit #74 der Name.
