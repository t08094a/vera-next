# Data Model: Logo der Organisation

Alle Daten gehören dem Modul `organisation`, Sammlung `organisation` (006), unverschlüsselt (keine
personenbezogenen Daten, research R6).

## Logo (`_id: "logo_program"` bzw. `"logo_certificate"`)

| Feld | Typ | Regel |
|---|---|---|
| `_id` | Text | `logo_program` (Programmoberfläche) oder `logo_certificate` (Versicherungsschein) |
| `type` | `PNG` \| `SVG` \| fehlt | fehlt nach dem Entfernen |
| `content` | Binärdaten \| fehlt | PNG neu geschrieben (R3), SVG unverändert nach Prüfung (R2); höchstens `maxBytes` beim Speichern |
| `width`, `height` | Zahl | 16 bis 5.000 (FR-006; bei SVG aus Breite/Höhe oder `viewBox`) |
| `bytes` | Zahl | Größe von `content` |
| `sha256` | Text (64 Hex) | Prüfsumme von `content`; `ETag` und Verlauf |
| `version` | Zahl | +1 bei jedem Speichern und Entfernen; ohne Dokument 0 |
| `changedAt`, `changedBy` | Zeitpunkt, Konto-ID | letzte Änderung |

Zustände: kein Dokument (Version 0) → Logo gespeichert → ersetzt (Version +1) → entfernt (`type`,
`content` leer, Version +1) → erneut gespeichert.

## Logo-Einstellungen (`_id: "logo_settings"`)

| Feld | Typ | Regel |
|---|---|---|
| `maxBytes` | Zahl | 100.000 bis 2.000.000 in Schritten von 100.000 (0,1 bis 2,0 MB, Dezimal-MB); Vorgabe 1.000.000 ohne Dokument (Version 0) (FR-008) |
| `version`, `changedAt`, `changedBy` | | wie `sum_limits` |

## Verlauf (`organisation_history`, 006)

Neue Felder: `PROGRAM_LOGO`, `CERTIFICATE_LOGO` (alter und neuer Wert als `PNG, 34 KB, sha256:ab12…`
bzw. leer, nie das Bild) und `LOGO_MAX_BYTES` (Zahl). Sicherheitsereignis `ORGANISATION_CHANGED` mit
den Feldgruppen, ohne Werte.

## Veröffentlicht

- `OrganisationLogo` (neu, Port): `certificate()` → `Optional<LogoImage>` für `mandate`
  (Erzeugung beim Abschluss).
- `LogoImage` (Record): `type`, `content` (Kopie), `width`, `height`, `sha256`; `toString` ohne
  Inhalt.
- `CertificateLayout.sample(name, letterhead, @Nullable LogoImage logo)` (021, erweitert).
- `GET /api/organisation` (Antwort `PublicOrganisation`): neu `programLogo` (`sha256` oder fehlt); der Java-Typ `PublicOrganisation` bleibt unverändert, der Controller ergänzt das Feld.
