# Research: Logo der Organisation

## R1 SVG im PDF mit JSVG

- **Decision**: Ein SVG-Logo wird mit JSVG 2.2.0 (`com.github.weisj:jsvg`, MIT) gelesen und über
  `PdfGraphics2D` aus OpenPDF (schon vorhanden, 021 R1) in ein `PdfTemplate` gezeichnet. So steht
  es als Vektorzeichnung im PDF, nicht als eingebettete Datei und nicht gerastert (FR-010). JSVG
  lädt mit `LoaderContext.externalResourcePolicy(ResourcePolicy.DENY_EXTERNAL)`: keine Dateien,
  keine Netzadressen, nur eingebettete `data:`-Bilder; ein `SVGLoader` je Aufruf (nicht
  threadsicher).
- **Rationale**: JSVG ist klein, ohne Skript-Engine und ohne Netzzugriff in der Voreinstellung,
  aktiv gepflegt (Release 2.2.0, Sep. 2026), und zeichnet in jedes `Graphics2D`.
- **Alternatives considered**: Apache Batik (groß, Skript- und Netzfunktionen müssen eigens
  abgeschaltet werden, mehrere CVEs in der Vergangenheit); SVG rastern und als PNG einbetten
  (unscharf im Druck); SVG ablehnen (widerspricht der Entscheidung PNG und SVG).
- **Folgen**: neue Abhängigkeit mit Prüfsummen in `backend/gradle/verification-metadata.xml` und
  OSV-Prüfung wie 021.

## R2 Prüfung eines SVG: Positivliste statt Bereinigung (FR-003)

- **Decision**: `SvgLogoCheck` liest das SVG mit StAX (`SUPPORT_DTD=false`,
  `IS_SUPPORTING_EXTERNAL_ENTITIES=false`, Kodierung UTF-8) vollständig, bevor JSVG es sieht, und
  lehnt ab bei:
  - Dokumenttyp oder Entitäten (`FORBIDDEN_CONTENT`);
  - Wurzel nicht `svg` im SVG-Namensraum oder komprimiertem SVG (`UNSUPPORTED_TYPE`);
  - Elementen außerhalb der Positivliste: erlaubt `svg g defs symbol use path rect circle ellipse
    line polyline polygon linearGradient radialGradient stop pattern mask clipPath title desc
    style image`, dazu `metadata` mit beliebigem, nicht ausgewertetem Inhalt und Elemente der
    Editor-Namensräume von Inkscape/Sodipodi, die Browser und JSVG ignorieren
    (`FORBIDDEN_CONTENT`);
  - `text`, `tspan`, `textPath` (`TEXT_NOT_ALLOWED`, Jochen 2026-12-22);
  - `script`, `foreignObject`, `animate*`, `set`, `iframe`, `a` und jedem Element in anderen
    Namensräumen außerhalb von `metadata` (`FORBIDDEN_CONTENT`);
  - Attributen `on*`, `href`/`xlink:href` außer `#id` (bei `image` nur
    `data:image/png;base64,…`, das wie ein PNG-Logo geprüft wird), `style`-Werten oder
    `<style>`-Inhalten mit `url(` außer `url(#id)`, `@import`, `expression(` oder
    `javascript:` (`FORBIDDEN_CONTENT`).
  Nach dem Code-Review zusätzlich: In `metadata` und Editor-Daten sind SVG-/HTML-Elemente,
  `script` und `on*` verboten; Stilangaben mit Rückstrich (CSS-Maskierung) werden abgelehnt;
  höchstens ein eingebettetes Bild je SVG.
  Danach muss JSVG das Dokument laden und in ein kleines Bild zeichnen können, sonst `UNREADABLE`.
- **Rationale**: Bereinigen verändert das Logo unbemerkt und ist fehleranfällig; die
  Positivliste erklärt jede Ablehnung. Editor-Daten von Inkscape wären sonst die häufigste
  Ablehnung, sind aber wirkungslos.
- **Alternatives considered**: OWASP-HTML-Sanitizer oder DOMPurify im Browser (bereinigen statt
  ablehnen; im Browser umgehbar).

## R3 PNG: neu schreiben (FR-002, FR-006)

- **Decision**: Erkennung an der Signatur, Abmessungen vor dem Einlesen aus dem Kopf (wie
  `PhotoProcessing`, 010 R4), 16 bis 5.000 Bildpunkte je Seite (fest, Jochen 2026-12-22), dann
  einlesen und als PNG ohne Zusatzblöcke mit Transparenz neu schreiben. Gespeichert und
  ausgeliefert wird nur das neu geschriebene Bild; die Prüfsumme gilt für dieses.
- **Rationale**: entfernt eingebettete Daten, Textblöcke und Fehlformen; gleiches Vorgehen wie bei
  Fotos.

## R4 Abmessungen eines SVG (FR-006)

- **Decision**: Breite und Höhe in Bildpunkten (ohne Einheit oder `px`), sonst der
  Ansichtsbereich (`viewBox`); beide Seiten 16 bis 5.000. Prozent oder andere Einheiten ohne
  `viewBox` gelten als nicht lesbar.

## R5 Ablauf Prüfen – Probedokument – Speichern (FR-001, FR-004, FR-005)

- **Decision**:
  - `POST /api/admin/organisation/logos/{usage}/check` nimmt die rohe Datei (`image/png` oder
    `image/svg+xml`, wie der Foto-Upload ohne `multipart`, 010 R5), prüft alles einschließlich
    Passung in den Kopf (nur Verwendung `certificate`) und antwortet mit Typ, Abmessungen und Größe;
    gespeichert wird nichts.
  - Das Probedokument (`POST /api/admin/organisation/letterhead/sample`, 021) nimmt zusätzlich ein
    optionales Feld `certificateLogo` (Typ und Inhalt in Base64), prüft es wie `check` und zeigt
    es; ohne das Feld zeigt es das gespeicherte Logo.
  - `PUT /api/admin/organisation/logos/{usage}` speichert nach erneuter Prüfung, mit erneuter
    Anmeldung und Version; `DELETE` entfernt.
  - Die Vorschau im Browser zeigt die ausgewählte Datei erst nach erfolgreicher Prüfung, als
    `data:`-Adresse in einem `<img>` (CSP erlaubt `img-src 'self' data:`; ein SVG in `<img>` führt
    nie Skripte aus).
- **Rationale**: kein Zwischenspeicher auf dem Server; die Prüfung wiederholt sich beim
  Speichern, der Server vertraut keiner früheren Antwort.
- **Alternatives considered**: ausgewählte Datei serverseitig vorläufig ablegen (Zustand,
  Aufräumen); Hochladen speichert sofort (von Jochen verworfen).

## R6 Ablage (Key Entities)

- **Decision**: In der Sammlung `organisation` je Verwendung ein Dokument
  `_id: "logo_program"` bzw. `_id: "logo_certificate"` mit Typ, Inhalt (Binärdaten, höchstens
  2 MB), Abmessungen, Größe, SHA-256, `version` und letzter Änderung. Entfernen leert Typ und
  Inhalt und erhöht die Version, damit der Schutz vor gleichzeitiger Änderung auch danach greift;
  vor dem ersten Hochladen gilt Version 0 ohne Dokument. Die Höchstgröße steht im Dokument
  `_id: "logo_settings"` (`maxBytes`, `version`, letzte Änderung; vorher 1 MB mit Version 0, wie
  `sum_limits`). Unverschlüsselt: keine personenbezogenen Daten.
- **Rationale**: eigene Daten des Moduls `organisation`; das Hauptdokument `organisation` bleibt
  klein, weil es bei jeder Anfrage ohne Anmeldung gelesen wird.

## R7 Auslieferung (FR-007, FR-011)

- **Decision**: `GET /api/organisation/logo` (ohne Anmeldung) liefert das Programm-Logo mit
  `Content-Type` `image/png` bzw. `image/svg+xml`, `X-Content-Type-Options: nosniff`,
  `Content-Disposition: inline; filename="logo.png|svg"`, `Cache-Control: no-cache` und `ETag`
  (SHA-256). Als API-Antwort gilt die vorhandene CSP `default-src 'none'; sandbox`: Auch direkt im
  Browser geöffnet führt ein SVG nichts aus. `GET /api/organisation` meldet `programLogo` mit
  Prüfsumme; die Oberfläche lädt `…/logo?v=<Prüfsumme>` in einem `<img>` (nie inline als Markup,
  nie `<object>`/`<iframe>`). Das Logo für den Versicherungsschein ist nur für Administratoren
  abrufbar (`GET /api/admin/organisation/logos/certificate`).

## R8 Größengrenzen der Anfrage

- **Decision**: `RequestSizeLimitFilter` erlaubt für `check` und `PUT` der Logos 2 MB (Obergrenze
  des Bereichs der Höchstgröße, FR-008) und für das Probedokument 3 MB (Base64); die
  eingestellte Höchstgröße prüft danach der Dienst (`TOO_LARGE` mit der Grenze). Nutzungsgrenze
  `LOGO_UPLOAD` (60 Prüfungen, Probedokumente mit Datei und Speicherungen je Stunde und Konto, fest, FR-012) über den
  `UsageLimiter`, wie `PHOTO_UPLOAD`.

## R9 Logo im Kopf des Versicherungsscheins (FR-004)

- **Decision**: `InsuranceDocument` zeichnet das Logo links oben im Kopf in eine Fläche von
  höchstens 25 × 40 mm (Jochen 2026-12-22), proportional eingepasst; die Textspalte des Kopfes
  beginnt um die Breite des eingepassten Logos plus 4 mm Abstand weiter rechts. Die vorhandene
  Prüfung `LetterheadTooLongException(HEADER)` gilt unverändert mit der schmaleren Spalte.
  `CertificateLayout.sample` und die Erzeugung beim Abschluss erhalten das Logo als neues
  Argument; der Abschluss liest das dann gespeicherte Logo (FR-010).
  Scheitert das Zeichnen beim Abschluss, entsteht das Dokument ohne Logo und ein Log-Eintrag
  `certificate_logo_skipped` ohne Inhalte (FR-010, Jochen 2026-12-22).
- **Rationale**: Kopf und Logo hängen nur von Organisationsdaten ab; die Prüfung beim Speichern
  gilt für jedes Dokument (wie 021 FR-020).
