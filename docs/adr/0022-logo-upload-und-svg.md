# ADR 0022: Logos der Organisation – Upload von PNG und SVG, SVG im PDF mit JSVG

**Status**: Angenommen (2026-12-22, mit der Umsetzung von Feature 022-organisation-logo; Grundlage
research R1 bis R9, Issue #105).

## Kontext

Administratoren pflegen ein Logo für die Programmoberfläche und eines für den Versicherungsschein
(021). Erlaubt sind PNG und SVG (Jochen 2026-12-22). SVG ist ein XML-Format, das Skripte,
Ereignis-Attribute, eingebettetes HTML und Verweise auf externe Inhalte enthalten kann; das
Programm-Logo sieht jeder Benutzer, auch ohne Anmeldung. Das Logo des Versicherungsscheins steht in
jedem unterschriebenen Dokument und muss dort scharf und unverändert erscheinen.

## Entscheidung

- **Prüfung am Inhalt, Ablehnen statt Bereinigen**: PNG an der Signatur, Abmessungen vor dem
  Einlesen, dann ohne Zusatzdaten neu geschrieben; SVG wird mit StAX ohne Dokumenttyp und Entitäten
  vollständig gelesen und gegen eine Positivliste geprüft (Zeichenelemente, Gruppen, Definitionen,
  Symbole mit internen Verweisen, Verläufe, Muster, Masken, Beschneidungen, Stil ohne externe
  Verweise, eingebettete PNG nach PNG-Prüfung, Metadaten und Daten von Inkscape/Sodipodi). Text
  wird abgelehnt (Schriftzüge in Pfade umwandeln, Jochen). Was nicht passt, wird mit Grund
  abgelehnt, nichts wird stillschweigend verändert.
- **Feste Schutzgrenzen** (Jochen): 16 bis 5.000 Bildpunkte je Seite, höchstens 2.000.000 Byte je
  Anfrage, 60 Prüfungen/Probedokumente/Speicherungen je Stunde und Konto. Die Höchstgröße selbst
  (0,1 bis 2,0 MB, Vorgabe 1 MB) ist in den Einstellungen pflegbar.
- **Prüfen – Probedokument – Speichern**: Eine ausgewählte Datei wird geprüft und als Vorschau
  gezeigt, das Probedokument zeigt sie, gespeichert wird erst mit „Speichern“ (erneute Anmeldung,
  Version, Verlauf mit Typ, Größe und Prüfsumme, Sicherheitsereignis). Der Server prüft beim
  Speichern erneut.
- **Ablage** in der Sammlung `organisation` (`logo_program`, `logo_certificate`, `logo_settings`),
  unverschlüsselt (keine personenbezogenen Daten).
- **Auslieferung nur als Bild**: `GET /api/organisation/logo` ohne Anmeldung, Typ des geprüften
  Formats, `nosniff`, `inline`, `no-cache` mit ETag, CSP der API `default-src 'none'; sandbox`. Die
  Oberfläche bindet Logos nur per `<img>` ein (ein SVG in `<img>` führt keine Skripte aus); die
  Vorschau nutzt eine `data:`-Adresse.
- **SVG im PDF mit JSVG 2.2.0** (MIT, ohne Skript-Engine, `DENY_EXTERNAL`), gezeichnet über
  `PdfGraphics2D` von OpenPDF als Form – Vektor, keine eingebettete Datei. Das Logo steht links
  neben dem Vereinsnamen in höchstens 40 × 25 mm; daneben werden die Zeilen des Kopfes enger gesetzt
  (1,2-fach statt 1,5-fach, Jochen); ohne Logo bleibt der Kopf wie in 021.
- **Rückfall beim Abschluss**: Kann ein gespeichertes Logo nicht gezeichnet werden, passt der Kopf
  nur ohne Logo oder wäre das Dokument mit Logo größer als 5 MB, entsteht es ohne Logo
  (`certificate_logo_skipped` mit Grund im Log), der Abschluss gelingt (Jochen). Beim Prüfen wird
  ein Logo abgelehnt, mit dem das Probedokument größer als 4 MB wird.
- **Nach dem Code-Review**: Auch in Metadaten und Editor-Daten sind SVG-/HTML-Elemente, Skripte und
  Ereignis-Attribute verboten; Stilangaben ohne Rückstrich; höchstens ein eingebettetes Bild. Die
  öffentlichen Angaben und die Revalidierung lesen nur die Prüfsumme, das Bild erst ohne passendes
  ETag.

## Alternativen

- Apache Batik: groß, Skript- und Netzfunktionen müssen abgeschaltet werden, mehrere CVEs.
- SVG rastern und als PNG einbetten: unscharf im Druck.
- SVG bereinigen (Sanitizer): verändert das Logo unbemerkt, Fehler im Sanitizer öffnen XSS.
- Hochladen speichert sofort: ein ungeprüftes Logo könnte in ein unterschriebenes Dokument geraten.

## Folgen

- Neue Abhängigkeit `com.github.weisj:jsvg` mit Prüfsummen und OSV-Prüfung.
- Logos aus Grafikprogrammen mit Text müssen vor dem Hochladen in Pfade umgewandelt werden.
- Gespeicherte Dokumente ändern sich durch neue oder entfernte Logos nicht (021).
