# Sicherheitsprüfung: Einzelstücke über 50.000 € mit jährlicher Abschreibung

**Feature**: 019-einzelstuecke-abschreibung · **Stand**: 2026-12-21 · **Grundlage**: Threat Model
in [plan.md](plan.md), Konstitution I und II · Selbstprüfung des Autors (Solo-Maintainer)

| # | Bedrohung | Umsetzung | Nachweis | Status |
|---|-----------|-----------|----------|--------|
| T-A1 | Einzelstück-Angaben per API, wo sie nicht gelten | `PositionValidator.singleItem`: nur Totes Inventar, nur über der heute gültigen Wertgrenze (sonst `NOT_ALLOWED`), dort Pflicht (`REQUIRED`); in 2c Anzahl 1 (`SINGLE_ITEM_QUANTITY`) und Datum ein 1. Januar (`NOT_JANUARY_FIRST`, `DATE_RANGE`); Zusatzfelder nur bei „Allgemein“; Formate wie 010/011; Feldfehler, nie still korrigiert; zusätzlich Invarianten in `Position` und `SingleItemDetails` | `SingleItemValidationTest` (12), `SingleItemDetailsTest`, `MandateSingleItemIT` | erledigt |
| T-A2 | Regeln von Nicht-Administratoren geändert | `/api/admin/organisation/single-item-rules` nur Rolle ADMINISTRATOR; erneute Anmeldung ≤ 5 min; Version (`STALE_VERSION`); Lesepfad nur für Vertrauenspersonen | `SingleItemRulesIT` (403/401/409), `AuthorizationMatrixIT` | erledigt |
| T-A3 | Regeländerung verschiebt laufende Pläne | Fassung zum Datum der ersten Abschreibung (`SingleItemRules.validOn`), fest je Plan | `MandateSingleItemIT` („Spätere Fassung …“), `SingleItemRulesPeriodTest` | erledigt |
| T-A4 | Rundungs- oder Gleitkommafehler | `BigDecimal`, HALF_UP auf Cent je Abschreibung, Kappung exakt; Frontend vergleicht Beträge in Cent (`BigInt`) | `DepreciationPlanTest` (Beispiele 1 und 2, 7,5 %, 100 %), `singleItem.test.ts` | erledigt |
| T-A5 | Anzeige und Plan widersprechen sich | eine Rechenstelle im Server (`MandateDepreciation`), Frontend zeigt nur an | `MandateSingleItemIT`, `DepreciationPlan.test.tsx`, `MandateDetailPage.test.tsx` | erledigt |
| T-A6 | Abschreibung verändert Versicherungsschein, Beitrag oder Protokoll | Plan nur in der Antwort; kein Stichtagslauf; Summen und Gesamtsumme aus gespeicherten Werten | `MandateSingleItemIT` (Stichtag ohne Protokolleintrag und ohne neue Version, Gesamtsumme unverändert), `ContributionIT` | erledigt |
| T-A7 | Ungültige oder sich überschneidende Regelzeiträume | `SingleItemRulesValidation`: Bereiche, Formate, Untergrenze ≤ Wertgrenze, ab 01.01.1900, ohne Lücke und Überschneidung, nur der letzte offen, höchstens 50 | `SingleItemRulesValidationTest`, `SingleItemRulesIT` | erledigt |
| T-A8 | Werte in Logs oder Ereignissen | Ereignis `ORGANISATION_CHANGED` nur mit Feldgruppe `SINGLE_ITEM_RULES` und Verlaufs-ID; `toString()` von `SingleItemDetails`, `SingleItemInput`, `SingleItemOutput` geschwärzt; Feldfehler ohne Werte | `SingleItemRulesIT` (Ereignis ohne Werte), `SingleItemDetailsTest` | erledigt |

Datenschutz: Die neuen Angaben beschreiben Gegenstände des Betriebs; sie werden wie die Summen bis
X+10 aufbewahrt (`RetentionFields`, `MandateRetentionService`, `docs/data-retention.md`) und mit
dem Mandat verschlüsselt gespeichert. Keine neue Abhängigkeit, keine neue Vertrauensgrenze außer
der veröffentlichten Schnittstelle `organisation.SingleItemRules`.

Restrisiko: Die Bedingungen gibt die Vertrauensperson an; VERA kann sie nicht gegen äußere
Quellen prüfen.
