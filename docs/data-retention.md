# Prüfung: Wann müssen archivierte Mandate gelöscht werden?

**Stand**: 2026-11-28 · **Rechtsraum**: Deutschland (angenommen) · **Verantwortlich**: Geschäftsführer

Dies ist eine technische Vorprüfung, **keine Rechtsberatung**. Vor dem Produktivbetrieb ist sie
durch Datenschutzbeauftragte oder eine Anwaltskanzlei zu bestätigen.

## Ergebnis

1. Die DSGVO nennt **keine feste Frist**. Personenbezogene Daten dürfen nur so lange
   identifizierbar gespeichert werden, wie es für den Zweck erforderlich ist (Art. 5 Abs. 1
   Buchst. e). Danach sind sie unverzüglich zu löschen (Art. 17 Abs. 1 Buchst. a).
2. Die Löschpflicht ruht, soweit eine gesetzliche Aufbewahrungspflicht besteht (Art. 17 Abs. 3
   Buchst. b) oder die Daten für Rechtsansprüche gebraucht werden (Buchst. e).
3. Längste regelmäßige Frist ist **10 Jahre**. Sie beginnt **nicht mit der Archivierung**,
   sondern mit dem Schluss des Kalenderjahres, in dem der letzte aufbewahrungspflichtige
   Eintrag oder Beleg entstanden ist.
4. Faustformel: Ist **X** das Jahr dieses letzten Eintrags, endet die Frist am 31.12. des
   Jahres X+10; zu löschen ist ab dem 1.1. des Jahres **X+11**. Beispiel: Archivierung und
   letzter Beleg 2030 → Löschung ab 1.1.2041.
5. Die 10 Jahre gelten **nicht pauschal für das ganze Mandat**, sondern nur für die
   aufbewahrungspflichtigen Unterlagen und Angaben.

## Fristen

| Unterlagen | Dauer | Grundlage |
|------------|-------|-----------|
| Bücher, Aufzeichnungen, Inventare, Abschlüsse | 10 Jahre | § 257 Abs. 4 HGB, § 147 Abs. 3 AO |
| Buchungsbelege bei Versicherern unter Aufsicht nach § 1 Abs. 1 VAG | 10 Jahre (sonst 8) | § 257 Abs. 4 Satz 2 HGB; Art. 97 § 19a Abs. 3 EGAO |
| Handelsbriefe | 6 Jahre | § 257 Abs. 4 HGB, § 147 Abs. 3 AO |
| Regelmäßige Verjährung (Anhalt für Ansprüche) | 3 Jahre ab Jahresende, mit Kenntnisregel | §§ 195, 199 Abs. 1 BGB |

Verlängerungen: Die steuerliche Frist läuft nicht ab, solange die Festsetzungsfrist offen ist,
etwa während einer Außenprüfung (§ 147 Abs. 3 Satz 5, § 171 Abs. 4 AO). Ansprüche können
länger bestehen (§ 199 Abs. 2 bis 4 BGB; Hemmung nach § 15 VVG). Eine Aufbewahrung deswegen
braucht einen Grund im Einzelfall oder eine begründete Regel.

## Zuordnung zu den Mandatsfeldern

Eigene Einschätzung, zu bestätigen.

| Angaben | Aufbewahrung | Begründung |
|---------|--------------|------------|
| Name und Anschrift des Versicherungsnehmers, Versicherungssummen, Mandatsnummer (sofern sie die Versicherungsscheinnummer ist) | 10 Jahre | Pflichtinhalt der Aufzeichnungen zur Feuerschutzsteuer (§ 9 Abs. 1 FeuerschStG), damit Aufzeichnungen nach § 147 Abs. 1 Nr. 1 AO |
| Bankverbindung | 10 Jahre, soweit Teil von Buchungsbelegen | das Stammdatenfeld allein ist kein Beleg |
| Vertrauensperson, Kontaktdaten, Bemerkungen, Mitglied seit, optierend | keine Pflicht erkennbar | löschen, sobald nicht mehr erforderlich; als Anhalt spätestens nach Ablauf der regelmäßigen Verjährung (Jahr X+4), falls nichts anderes begründet ist |

Daten, die nur noch wegen Aufbewahrungspflichten vorliegen, sind in der Verarbeitung
einzuschränken. So verlangen es auch die Verhaltensregeln der Versicherungswirtschaft
(Art. 24b, Stand 29.06.2018; gelten nur für beigetretene Unternehmen), die außerdem eine
Prüfung auf Löschbedarf **mindestens jährlich** vorsehen.

## Zu klären

| Nr. | Frage | Wirkung |
|-----|-------|---------|
| D1 | Ist VERA das führende System für diese Aufzeichnungen oder hält es nur eine Kopie? | Bei einer Kopie rechtfertigen die Fristen die Speicherung in VERA nicht; dann früher löschen. Ist VERA führend, braucht die Finanzbehörde maschinellen Zugriff (§ 147 Abs. 6 AO), den die Spec nicht vorsieht |
| D2 | Bedeutet Archivierung das Ende des Versicherungsverhältnisses? Gibt es danach noch Belege (z. B. Schadenfälle)? | bestimmt das Jahr X, das VERA derzeit nicht erfasst |
| D3 | Unterliegt die Organisation der Aufsicht nach § 1 Abs. 1 VAG, oder ist sie nach § 5 VAG freigestellt? | 8 oder 10 Jahre für Buchungsbelege |
| D4 | Gibt es satzungsmäßige oder vertragliche Aufbewahrungsfristen? | Einschränkung statt Löschung möglich (§ 35 Abs. 3 BDSG) |
| D5 | Welche Fristen gelten für Änderungsprotokoll, Sicherheitsereignisse, Lesezugriffe und Sicherungen? | alle enthalten personenbezogene Daten; nicht Teil dieser Prüfung |

## Widersprüche zur Spec

- FR-029 („keine Möglichkeit, Mandate zu löschen“) und die Vorgabe „Mandate werden nie
  gelöscht“ lassen keine Löschung nach Fristablauf zu.
- Archivierte Mandate bleiben für den Obmann vollständig einsehbar (FR-028). Das passt nicht
  zur Einschränkung der Verarbeitung, sobald nur noch die Aufbewahrungspflicht besteht.
- Der Schlüssel muss mindestens so lange verfügbar bleiben wie die Daten (vgl. R-10).

## Quellen

Abgerufen am 2026-11-28.

- HGB [§ 257](https://www.gesetze-im-internet.de/hgb/__257.html), [§ 341](https://www.gesetze-im-internet.de/hgb/__341.html); [Art. 95 EGHGB](https://www.gesetze-im-internet.de/hgbeg/art_95.html)
- AO [§ 147](https://www.gesetze-im-internet.de/ao_1977/__147.html), [§ 171](https://www.gesetze-im-internet.de/ao_1977/__171.html); [Art. 97 § 19a EGAO](https://www.gesetze-im-internet.de/aoeg_1977/art_97__19a.html)
- [§ 9 FeuerschStG](https://www.gesetze-im-internet.de/feuerschstg_1979/__9.html)
- BGB [§ 195](https://www.gesetze-im-internet.de/bgb/__195.html), [§ 199](https://www.gesetze-im-internet.de/bgb/__199.html); [§ 15 VVG](https://www.gesetze-im-internet.de/vvg_2008/__15.html); [§ 35 BDSG](https://www.gesetze-im-internet.de/bdsg_2018/__35.html)
- VAG [§ 1](https://www.gesetze-im-internet.de/vag_2016/__1.html), [§ 5](https://www.gesetze-im-internet.de/vag_2016/__5.html)
- DSGVO [Art. 5](https://dsgvo-gesetz.de/art-5-dsgvo/), [Art. 17](https://dsgvo-gesetz.de/art-17-dsgvo/) (nichtamtliche Wiedergabe)
- [GDV-Verhaltensregeln, Stand 29.06.2018](https://www.gdv.de/resource/blob/90408/c391b1dd04b41448fdb99918ce6d03bf/download-code-of-conduct-data.pdf); ob eine neuere Fassung besteht, wurde nicht geprüft
