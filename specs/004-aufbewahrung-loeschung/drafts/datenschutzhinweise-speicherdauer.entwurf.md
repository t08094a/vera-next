<!--
  ENTWURF – NICHT FREIGEGEBEN. Nicht ausliefern.
  Ergänzung der Tabelle „Speicherdauer“ der Datenschutzhinweise zum Benutzerkonto in VERA
  (spec 004 FR-021, research R18; docs/operations/production-readiness.md P-16). Erstellt
  2026-12-08 aus spec 004, data-model und docs/data-retention.md. Die übrigen Abschnitte der
  Hinweise aus 002 und 003 bleiben unverändert; neue Datenarten kommen nicht hinzu. Stellen mit
  [ZU KLÄREN: …] entscheidet der Verantwortliche, bei Bedarf mit dem Datenschutzbeauftragten.
  Die Fristen selbst stehen unter dem Vorbehalt der Vorabprüfung P-12. Erst nach Freigabe die
  Zeilen unten in die Tabelle „Speicherdauer“ der freigegebenen Hinweise übernehmen und das
  Verzeichnis der Verarbeitungstätigkeiten anpassen.
-->

# Ergänzung der Speicherdauer (Aufbewahrung und Löschung)

## Neue Zeilen der Tabelle „Speicherdauer“

„X“ ist im Text als „das Jahr, in dem der Vertrag endet“ auszuschreiben.

| Daten | Dauer |
|-------|-------|
| Mandate, die Sie erfasst haben: Kontaktdaten des Versicherungsnehmers, Bemerkungen, „Mitglied seit“ und das Datum der Aushändigung der Unterlagen | bis zum Ende des dritten Kalenderjahres nach dem Jahr, in dem der Vertrag endet; danach automatisch gelöscht, auch aus dem Änderungsprotokoll |
| Mandate, die Sie erfasst haben: übrige Angaben (Name und Anschrift des Versicherungsnehmers, Bankverbindung, Versicherungssummen und „optierend“, das angibt, ob sie netto oder brutto gelten, Daten des Vertrags und seiner Beendigung) und das Änderungsprotokoll | bis zum Ende des zehnten Kalenderjahres nach dem Jahr, in dem der Vertrag endet, wegen gesetzlicher Aufbewahrungspflichten (§ 147 AO, § 257 HGB); danach automatisch gelöscht. Es bleibt nur die Mandatsnummer, damit sie nicht erneut vergeben wird |
| Einschränkung der Verarbeitung | ab dem vierten Kalenderjahr nach Vertragsende werden Mandate für Vertrauenspersonen ausgeblendet und nur noch für die gesetzlichen Pflichten (z. B. Auskunft an die Finanzbehörde) aufbewahrt [ZU KLÄREN: erst aufnehmen, wenn der Export in Betrieb ist und die Einschränkung eingeschaltet wird (004 FR-010a)] |
| Als Fehlanlage gelöschte oder widersprochene Mandate | Inhalte sofort; der Hinweis auf die Löschung im Änderungsprotokoll (ohne Inhalte) bis zum Ende des dritten Kalenderjahres nach der Löschung |
| Löschnachweise (Mandatsnummer, Art und Zeitpunkt der Löschung, ohne Inhalte und ohne Ihre Person) | bis zum Ende des dritten Kalenderjahres nach der Löschung |
| Protokollierte Lesezugriffe auf Mandate und Mandatslisten sowie alle übrigen Sicherheitsereignisse zu Ihrem Konto | 2 Jahre (ersetzt die Zeile „Sicherheitsereignisse zu Ihrem Konto“, soweit dort nichts Kürzeres gilt) |
| Sicherungen der Datenbank | höchstens 35 Tage; gelöschte Daten verschwinden spätestens dann auch aus den Sicherungen |

## Ergänzender Absatz unter der Tabelle

Besteht ein Hinderungsgrund, etwa eine Außenprüfung durch die Finanzbehörde oder ein
Rechtsstreit, kann die Löschung einzelner oder aller Mandate ausgesetzt werden, bis der Grund
entfällt (Art. 17 Abs. 3 Buchst. b und e DSGVO). Über Löschungen und Einschränkungen benachrichtigt
VERA nicht eigens.

[ZU KLÄREN: Ob ein Löschverlangen des Versicherungsnehmers nach Art. 17 DSGVO vor dem vierten
Kalenderjahr nach Vertragsende für nicht pflichtige Angaben gesondert zu behandeln ist (spec
004, Annahmen; P-12).]

[ZU KLÄREN: Die Versicherungsnehmer sind nicht Leser dieser Hinweise. Ob die allgemeine
Datenschutzerklärung des Vereins für Versicherungsnehmer um dieselben Fristen ergänzt werden
muss, entscheidet der Verantwortliche.]
