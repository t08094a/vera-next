# Sicherheitsprüfung: Räume, Ställe und Gruppen

**Feature**: 015-raeume-staelle · **Stand**: 2026-12-17 · **Grundlage**: Threat Model in
[plan.md](plan.md)

| # | Bedrohung | Umsetzung | Nachweis | Status |
|---|-----------|-----------|----------|--------|
| T-G1 | Zugriff auf Gruppen fremder Mandate | alle Änderungen über `MandateService.changeContent` (zuständige Vertrauensperson, Status, Version); fremdes Mandat 404, veraltete Version 409 | `MandatePositionGroupsIT`, `AuthorizationMatrixIT` | erledigt |
| T-G2 | Ungewolltes Löschen von Positionen mit einer Gruppe | Gruppe mit Positionen nur nach ausdrücklicher Bestätigung (`group`/`CONFIRMATION_REQUIRED`, Hinweis auf das Mitlöschen); Gruppe und Positionen in einer Änderung mit Version, Summe neu, Fotos danach gelöscht, Änderungsprotokoll | `MandatePositionGroupsIT` | erledigt |
| T-G3 | Zuordnung zu einer Gruppe anderer Summe oder unbekannter ID | Server prüft beim Anlegen und Ändern einer Position, dass die Gruppe existiert und zur Summe gehört (`groupId`/`GROUP_NOT_IN_SUM`); `MandateContent.withGroups` lehnt ungültige Zuordnungen ab | `MandatePositionGroupsIT` | erledigt |
| T-G4 | Missbrauch durch viele oder lange Gruppen | höchstens 50 Gruppen (`groups`/`TOO_MANY`), Bezeichnung 1–100 Zeichen, eindeutig je Summe, Sortierreihenfolge 0–9999, unbekannte Felder 400 | `PositionGroupValidatorTest`, `MandatePositionGroupsIT` | erledigt |
| T-G5 | XSS über die Bezeichnung | Textprüfung wie beim Titel (`INVALID_CHARACTERS`), Anzeige nur über React | `PositionGroupValidatorTest` | erledigt |
| T-G6 | Klartext außerhalb der Verschlüsselung | Gruppen nur im verschlüsselten Inhalt; Änderungsprotokoll und Aufbewahrung wie Positionstitel; `toString` ohne Werte | `PositionGroupTest`, `RetentionFieldsTest`, `MandatePositionGroupsIT` | erledigt |

Keine neue Sammlung, keine neue Abhängigkeit, keine ausgehende Verbindung. Die Arten einer Gruppe
sind eine feste Liste; die Summe einer Gruppe lässt sich nicht ändern (`insuredSum`/`IMMUTABLE`).

## SC-001: Abgleich mit dem Altsystem (T028)

Am 2026-12-17 auf „buero“ gelesen (Xojo-Quellen, Vorlagen, Sicherung mit 50 Mandaten; entschlüsselte
Kopie danach gelöscht). Raumarten des Altsystems: Wohnzimmer, Schlafzimmer, Küche, Esszimmer,
Kinderzimmer, Jugendzimmer, Fremdenzimmer, Büro, Näh- und Bügelzimmer, Diele/Flur, Bad, sonstiger
Raum; Ställe: Rinder, Schweine, sonstiger Stall. Jugendzimmer, Fremdenzimmer sowie Näh- und
Bügelzimmer (37 Gruppen, 151 Positionen) wurden daraufhin ergänzt; Büro entspricht
„Arbeitszimmer/Büro“. Keller, Dachboden und Garage kennt das Altsystem nicht; sie bleiben als
Angebot. Die festen Rubriken „Sonstiges Haushalt“ und „Nicht Hauseigentümer oder gewerblich“
entsprechen „ohne Raum“ bzw. einer freien Gruppe. Höchstens 7 gleiche Gruppen je Mandat, die
Grenze von 50 Gruppen reicht.
