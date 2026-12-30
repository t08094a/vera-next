# ADR 0044: Mandate an eine andere Vertrauensperson übergeben

**Status**: Vorgeschlagen (Grundlage research R1 bis R13 in `specs/049-mandate-uebergeben`). Ergänzt ADR 0007, ADR 0031 und ADR 0041.

## Kontext

Bisher gehörte ein Mandat für immer der Vertrauensperson, die es angelegt hat. Zieht ein Mitglied um, hört eine Vertrauensperson auf oder
fällt sie aus, blieb das Mandat bei ihr oder war nicht mehr erreichbar. Jochen hat am 2026-12-29 entschieden: Die neue Person nimmt erst an,
die Mandatsnummer bleibt, und bei einem gesperrten Konto übergeben Geschäftsführer oder Administrator.

## Entscheidung

- **Die Zuständigkeit bleibt ein Feld**: Die Annahme setzt `ownerId` um. Jeder Zugriff filtert schon danach, also wechseln mit einem Feld
  alle Rechte an Versionen, Dokumenten, Fotos, Schreiben und Rückfragen. Der Datenschlüssel hängt am Mandat; nichts wird neu verschlüsselt.
- **Angebot und Annahme**: Ein Angebot liegt in `mandate_transfers` und nennt Mandate nur mit Kennung und Nummer. Es gibt keinen Zugriff.
  Ein eindeutiger Teilindex lässt je Mandat nur ein offenes Angebot zu.
- **Eine Transaktion**: Zuständigkeit, Löschen der Entwürfe, Einträge im Änderungsprotokoll, Stand der Übergabe, Meldung und
  Sicherheitsereignis gibt es nur zusammen. Was nicht mehr übergehen kann, bleibt zurück und steht mit Grund an der Übergabe.
- **Ausfall**: Nur bei einem gesperrten Konto bieten „Geschäftsführer“ oder „Administrator“ an, über den eigenen Pfad
  `/api/absence-transfers`. Die Sperre gilt beim Anbieten und bei der Annahme. Für den Administrator entschlüsselt der Server keinen Namen.
  Sich selbst wählt niemand.
- **Kein anderes Modul ändert die Zuständigkeit.** `mandate` veröffentlicht dafür nichts, nur das Ereignis `MandatesTransferred`.
- **Eine Meldung je Übergabe**, nicht je Mandat.

## Verworfen

- Übergabe ohne Annahme: Eine falsche Auswahl gäbe sofort Mitgliedsdaten weiter.
- Eigene Sammlung der Zuständigkeiten: zweite Wahrheit neben `ownerId`.
- Kopie des Mandats mit neuer Nummer: Die Referenz des SEPA-Mandats und die Historie wären geteilt.
- Ablauf offener Angebote: Ein Angebot öffnet nichts; Frist und Lauf schützten nichts.
- Freitext als Grund: Er lüde zu Angaben über Personen ein, die dann unverschlüsselt im Angebot stünden.
- Schreibrecht der Geschäftsstelle auf Mandate: öffnet mehr, als die Übergabe braucht.

## Folgen

- Dateien öffnen jetzt auch Vertrauenspersonen, die sie nicht hochgeladen haben (R-26, R-28, ADR 0031 neu bewertet).
- Ein Administrator kann allein ein Konto sperren und dessen Mandate anbieten (R-39).
- Ein ausgestellter Versicherungsschein nennt weiter die Person, die ihn abgeschlossen hat.
- Speichert die bisherige Person genau während der Annahme einen Entwurf, kann er übrig bleiben, bis das Mandat gekürzt oder gelöscht wird. Er
  lässt sich nicht mehr übernehmen (research R5).
- 1.000 Mandate gehen in unter zehn Sekunden über (`TransferLoadIT`).
- Neue Rechte der Datenbankrolle `veraApp`: `mandate_transfers` (docs/operations/atlas-rolle-veraapp.md).
