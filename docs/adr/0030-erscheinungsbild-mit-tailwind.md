# ADR 0030: Erscheinungsbild mit Tailwind CSS

**Status**: Angenommen (2026-12-26, Vorgabe von Jochen; Grundlage research R1 bis R9 in
`specs/031-erscheinungsbild`, Issue #146).

## Kontext

VERA zeigt bisher fast überall die Vorgaben des Browsers. Feature 031 gibt allen Seiten ein einheitliches
Erscheinungsbild, ohne Abläufe, Texte und Rechte zu ändern. Fest stehen dabei:

- Die Content-Security-Policy mit `style-src 'self'` bleibt unverändert, also keine Inline-Styles und keine
  fremden Server (031 FR-018).
- Ausdrucke aus dem Browser bleiben in Inhalt, Reihenfolge und Aufteilung gleich (031 FR-017).
- WCAG 2.2 AA gilt für alle Seiten (031 SC-002).

## Entscheidung

- **Tailwind CSS 4 zur Bauzeit** (`tailwindcss`, `@tailwindcss/vite`): Das Ergebnis ist eine gewöhnliche CSS-Datei,
  die VERA selbst ausliefert. Im Browser läuft kein zusätzlicher Code.
- **Eigene Werte statt der mitgelieferten Palette**: `--color-*: initial` löscht Tailwinds Farben. Übrig bleiben die
  Werte von VERA; Klassen mit anderen Farbnamen erzeugen kein CSS.
- **Regeln nur am Bildschirm**: Alle neuen Regeln sind mit dem Medium `screen` eingebunden. Im Druck gelten weiter
  die Vorgaben des Browsers und die vorhandenen Druckregeln. `npm run check:styles` prüft das am gebauten CSS.
- **Zwei Arten der Sperre**, je nachdem, ob die Seite lesbar bleiben soll:
  - Rückfragen und kurze Dialoge (`Modal`) setzen den Rest der Seite auf `inert`. Der Dialog bleibt an seiner Stelle
    im Dokument, damit sich die Druckreihenfolge nicht ändert.
  - Formulare neben dem Mandat (`SidePanel`) sperren nur die Bedienung, mit `<fieldset disabled>` und Links ohne Ziel.
    Das Mandat bleibt lesbar, auch für Screenreader.
  - Beide verhindern nur Bedienfehler. Ob eine Aktion erlaubt ist, entscheidet weiter allein der Server.
- **Barrieren automatisch prüfen** mit `@axe-core/playwright` in den E2E-Tests.

## Neue Abhängigkeiten

Alle drei dienen nur der Entwicklung. Versionen sind fest, Installationsskripte abgeschaltet.

| Paket | Zweck | Lizenz |
|---|---|---|
| `tailwindcss` | erzeugt das CSS | MIT |
| `@tailwindcss/vite` | bindet Tailwind in den Build ein | MIT |
| `@axe-core/playwright` | prüft Barrieren in den E2E-Tests | MPL-2.0 |

Dependabot aktualisiert `tailwindcss` und `@tailwindcss/*` gemeinsam, weil ihre Versionen gleich sein müssen.

## Folgen

- **Älteste Browser** sind Chrome 111, Safari 16.4 und Firefox 128. Ältere zeigen die Gestaltung unvollständig, VERA
  bleibt dort bedienbar (031 FR-026). Keine
  Vertrauensperson nutzt einen älteren (Jochen, 2026-12-26).
- Ohne `inert` (vor Chrome 102, Safari 15.5, Firefox 112) bleibt die Seite hinter einem Dialog bedienbar wie bisher.
- Klassen mit `print:` wirken nicht; Druckregeln stehen weiter in `print.css` und den Dateien der Bereiche.
- Neue Links und Bedienelemente auf der Mandatsseite müssen in die Sperre einbezogen werden. Die Regel steht in
  `frontend/design.md`, ein E2E-Test sucht bei offenem Formular nach vergessenen Elementen.

## Verworfen

- **Eigenes CSS ohne Tailwind**: weniger Abhängigkeiten, aber Abstände, Größen und Zustände müssten selbst festgelegt
  und einheitlich gehalten werden. Von Jochen abgelehnt.
- **shadcn/ui**: Radix Select und Scroll Area fügen Inline-Styles ein, die ohne Nonce an der CSP scheitern.
- **`<dialog>` mit `showModal()`**: macht alles außerhalb unbedienbar, auch die Warnung vor dem Sitzungsende.
- **Dialoge per Portal nach `body` verschieben**: ändert die Druckreihenfolge bei offenem Dialog.
- **`inert` auch neben Formularen**: verbirgt das Mandat vor Screenreadern.
