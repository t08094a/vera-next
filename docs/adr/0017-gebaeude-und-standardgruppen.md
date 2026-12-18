# ADR 0017: Gebäude, Standardgruppen, Normalisierung beim Lesen und Drag & Drop

**Status**: Angenommen (2026-12-18, mit der Umsetzung von Feature 016-hausrat-standardgruppen;
Grundlage research R1–R13).

## Kontext

Das Altsystem legt bei jedem Mandat im Häuslichen Inventar zwei feste Rubriken an. Jochen will
sie in VERA next als Standardgruppen, dazu frei hinzufügbare Räume und Gebäude; jedes Gebäude hat
eigene Standardgruppen, ein einzelnes Gebäude wird nicht angezeigt, Gebäude und Räume werden per
Drag & Drop geordnet. Es gibt tausende gespeicherte Mandate ohne diese Struktur. Die CSP lautet
`style-src 'self'` ohne Nonce.

## Entscheidung

- **Speicherort**: `buildings` (geordnete Liste) und die Gruppen bleiben im verschlüsselten
  `MandateContent`; ein Raum verweist per `buildingId` auf sein Gebäude, eine Position nur auf
  ihre Gruppe. Keine neue Sammlung, keine Änderung an der Datenbankrolle.
- **Standardgruppen als gespeicherte Gruppen** mit den Arten `HOUSEHOLD_MISC` und
  `HOUSEHOLD_NON_OWNER`; nur der Server legt sie an, mit fester Bezeichnung und einer ID, die aus
  Gebäude-ID und Art abgeleitet ist (SHA-256, erste 16 Bytes als Base64url).
- **Keine Migration, Normalisierung beim Lesen** (`HouseholdStructure`, im kompakten Konstruktor
  von `MandateContent`): fehlt jedes Gebäude, entsteht „Wohnhaus“ mit fester ID
  `AAAAAAAAAAAAAAAAAAAAAA`; fehlende Standardgruppen werden mit der abgeleiteten ID ergänzt; Räume
  ohne Gebäude kommen ins erste Gebäude, in ihrer bisherigen Reihenfolge; Positionen unter 4 ohne
  Gruppe in „Sonstiges häusliches Inventar“ des ersten Gebäudes. Alter und neuer Inhalt werden
  gleich normalisiert, daher keine Scheineinträge im Änderungsprotokoll.
- **Reihenfolge ohne Zahlenfeld**: Reihenfolge der Listen; ein Endpunkt
  `PUT …/household-order` nimmt die vollständige Gliederung (alle Gebäude, je Gebäude alle Räume)
  und prüft, dass genau die eigenen IDs genannt sind.
- **Drag & Drop mit Pragmatic Drag and Drop** (`@atlaskit/pragmatic-drag-and-drop` 4.0.1,
  `-hitbox` 3.0.0, Apache-2.0): nutzt das Drag & Drop des Browsers und fügt keine Stile ein; die
  Einfügestelle zeigt ein Attribut mit einer Regel aus `print.css`. Daneben „Nach oben“ und „Nach
  unten“ als Bedienung ohne Ziehen (WCAG 2.5.7).

## Folgen

- Jedes Lesen eines Mandats läuft durch die Normalisierung; sie ist idempotent und durch
  `MandateContentNormalizationTest` mit Inhalten vor 010, aus 010 und aus 015 abgesichert.
- Der Export enthält bei jedem Mandat `gebaeude` und `gruppen`; die Formatversion bleibt 1.
- Unter anderen Summen bleibt alles wie in 015 (Sortierreihenfolge, „ohne Gruppe“).

## Verworfene Alternativen

Einmalige Migration beim Start (viele Schreibvorgänge, Version und Protokoll jedes Mandats ändern
sich); Standardgruppen nur in der Anzeige (zweite Art der Zuordnung neben `groupId`);
Sortierreihenfolge als Zahl (Jochen will Drag & Drop); dnd-kit und @hello-pangea/dnd (fügen
`<style>`-Elemente ein, bräuchten eine CSP-Nonce oder `'unsafe-inline'`); eigener Code mit Pointer
Events (mehr Code, Browser-Eigenheiten selbst zu lösen).
