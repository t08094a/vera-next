# Sicherheitsprüfung 045: Gekündigtes Mandat vorzeitig auf 0,00 € setzen

**Stand**: 2026-12-29, nach der Umsetzung (tasks.md T026). Prüfmaßstab: Threat Model in [plan.md](plan.md) (T-N1 bis T-N8),
[checklists/security.md](checklists/security.md), OWASP ASVS 5.0 Stufe 2.

| # | Bedrohung | Umsetzung | Nachweis | Ergebnis |
|---|-----------|-----------|----------|----------|
| T-N1 | Setzen fremder Mandate, Erraten von Kennungen | Suche nur in eigenen Mandaten, sonst 404 wie bei unbekannter Kennung; nur Vertrauenspersonen | `ForeignMandateAccessIT`, `AuthorizationMatrixIT` | erfüllt |
| T-N2 | Schnittstelle umgeht die Regeln | `ZeroVersions` prüft Kündigung, offene Version, Summe, Vertragsende und den Tag beim Speichern erneut; ungültige Eingaben ganz abgewiesen | `ZeroVersionIT.conflicts`, `.limitsOfValidFrom`, `.notBeforePreviousVersion`, `.malformed`, `.acquirer`, `.archived` | erfüllt |
| T-N3 | Beitrag entfällt zu Unrecht | nur wenn die Version am Bezugstag die 0-€-Version der geltenden Kündigung ist und die Summe am Stichtag 0,00 € ist oder fehlt | `ContributionZeroVersionIT.cutoff` (28.02., 29.02., 01.03.), `.yearOfTermination`, `.withoutStateAtCutoff`, `.reducedByHand` | erfüllt |
| T-N4 | Aufgehobene Version zählt an einer Stelle weiter | `MandateVersionStore` nimmt das Mandat und lässt aufgehobene weg | `MandateVersionStoreIT.liftedVersions`, `ZeroVersionRevocationIT.nextVersion`, `.search`, `.review`, `.export`, `ContributionZeroVersionIT.revocation` | erfüllt |
| T-N5 | Positionen oder Fotos gehen verloren | Wiederherstellung aus der unveränderlichen vorigen Version; der Aufräumlauf schont ihre Fotos | `ZeroVersionRevocationIT.revocationRestores`, `.photosStay`, `.terminationInError` | erfüllt |
| T-N6 | Mitglied verliert Schutz ohne sein Wissen | Hinweis im Dialog und auf der Mandatsseite, Satz auf Seite 1 des Versicherungsscheins, Eintrag mit Benutzer und Zeitpunkt; die Unterschrift prüft VERA bis #59 nicht (Annahme der Spezifikation) | `ZeroVersionDialog.test.tsx`, `InsuranceDocumentTest.endOfCover`, `ZeroVersionIT.document` | erfüllt |
| T-N7 | Halb gespeicherter Schritt, zwei Fenster | eine Transaktion auf der gelesenen Version des Mandats | `ZeroVersionIT.twoWindows`, `.limitOfTheDay` | erfüllt |
| T-N8 | Mandatsdaten in Logs, Adressen, Browser-Speicher | Tag und Nummer nur im Rumpf; `toString` ohne Werte; kein Entwurf | `MarkerValueLeakIT.zeroVersionMarkersNowhere`, us65 (Browser-Speicher) | erfüllt |

## Weitere Punkte

- **Schutz vor Missbrauch**: Setzen, Rücknahme und Berichtigung zählen je einmal zu den Änderungen des Tages (`ZeroVersionIT.limitOfTheDay`).
- **Nachweis**: Die 0-€-Version bleibt nach der Aufhebung unverändert mit ihrem Dokument abrufbar (`ZeroVersionRevocationIT.liftedVersionStaysReadable`).
- **Klartextfelder**: `zeroVersion` und `liftedVersions` enthalten Nummer, Zeitpunkt und Grund, keine Angaben zum Mitglied.
- **Keine neuen Abhängigkeiten, Sammlungen oder Datenbankrechte**, kein neues Restrisiko; die Nummer R-35 bleibt frei.
- **SC-001**: Mit 100 Positionen dauert das Setzen im Browser vom Öffnen des Dialogs bis zur Anzeige 0,3 s (2026-12-29, lokal gemessen).
