# Data Model: Ansprechendes, einheitliches Erscheinungsbild (031)

Es wird nichts gespeichert und nichts zusätzlich übertragen. Festgelegt sind Gestaltungswerte und der Zustand
offener Dialoge und Formulare.

## Gestaltungswerte

Einzige Quelle ist `frontend/src/styles/app.css` (`@theme`). `frontend/design.md` erklärt den Einsatz.

### Farben

| Token | Wert | Zweck |
|---|---|---|
| `page` | `#f7f8fb` | Seitenhintergrund |
| `surface` | `#ffffff` | Formulare, Tabellen, Dialoge, Kopfzeile |
| `ink` | `#1c2333` | Text |
| `muted` | `#525b70` | ergänzende Hinweise, gesperrte Elemente |
| `line` | `#d5d9e3` | Trennlinien ohne Bedeutung |
| `control` | `#767f94` | Rand von Feldern und Nebenaktionen |
| `accent` | `#0909e2` | Hauptaktion, Link, aktuelle Navigation, Fokus |
| `accent-strong` | `#0707a8` | Hauptaktion unter dem Zeiger |
| `accent-soft` | `#ececfd` | Fläche der aktuellen Navigation und von Hinweisen, Zeile unter dem Zeiger |
| `mark` | `#ffe94a` | Marke „!“, gesuchte Position |
| `mark-soft` | `#fff8d1` | Fläche von Warnungen |
| `danger`, `danger-soft` | `#b3141d`, `#fdecec` | Fehler, endgültige Aktion |
| `success`, `success-soft` | `#17663a`, `#e8f5ec` | Erfolg |

### Geprüfte Farbpaare

`check:styles` rechnet sie nach. Mindestens 4,5:1 für Text, 3:1 für Ränder und Fokus (FR-013).

| Vordergrund | Hintergrund | Kontrast |
|---|---|---|
| `ink` | `page`, `surface` | 14,8 und 15,7 |
| `muted` | `page`, `surface`, `accent-soft` | 6,4, 6,8 und 5,8 |
| `accent` | `page`, `surface`, `accent-soft`, `danger-soft` | 9,2, 9,8, 8,4 und 8,6 |
| `surface` | `accent-strong` | 13,1 |
| `control` (Rand) | `page`, `surface`, `accent-soft` | 3,8, 4,0 und 3,4 |
| `danger` | `surface`, `danger-soft` | 6,9 und 6,1 |
| `success` | `surface`, `success-soft` | 7,0 und 6,2 |
| `ink` | `mark`, `mark-soft` | 12,7 und 14,7 |
| `ink` | `accent-soft`, `danger-soft`, `success-soft` | 13,4, 13,8 und 14,0 |

`mark` auf `surface` erreicht nur 1,2 und ist deshalb nie Schrift, Rand oder Zeichen (FR-002).

### Schrift, Abstände, Breiten

| Wert | Festlegung |
|---|---|
| Grundschrift | 1 rem (16 Bildpunkte), Zeilenhöhe 1,5; Systemschrift |
| Hinweise, Statusmarken | 0,875 rem (14 Bildpunkte) |
| Überschriften | h1 1,75 rem, h2 1,375 rem, h3 1,125 rem |
| Abstand zwischen Feldern | 1,25 rem |
| Zellen in Tabellen und Positionslisten | 0,375 rem senkrecht, 0,75 rem waagrecht, unter 40 rem Breite 0,375 rem |
| Höhe von Feldern und Schaltflächen | mindestens 2,5 rem |
| breit | ab 64 rem: Seitennavigation, Formular neben dem Mandat, Mandatsliste ohne Scrollbereich |
| sehr breit | ab 90 rem: Trefferliste, Mandat und Formular nebeneinander |

## Ebenen

Von unten nach oben: Seite, haftende Kopfzeilen und Spalten, Trefferliste (026), Formular neben dem Mandat,
Rückfrage mit abgedunkelter Seite, Sitzungswarnung.

## Zustand der Sperre

| Zustand | Seite dahinter | Fokus |
|---|---|---|
| nichts offen | bedienbar | frei |
| Formular offen, breit | lesbar und scrollbar, Bedienelemente außer „Abmelden“ gesperrt | Formular, Lesebereich des Mandats, „Abmelden“ |
| Formular offen, schmal | verdeckt, alle Bedienelemente gesperrt, auch „Abmelden“ | Formular |
| Rückfrage offen | `inert` | nur Rückfrage |
| Sitzungswarnung | wie ohne Warnung | springt einmal zur Warnung |

Übergänge:

| Ereignis | Wirkung |
|---|---|
| Rückfrage über offenem Formular, z. B. „Eingaben verwerfen“ | Rückfrage sperrt auch das Formular; danach gilt wieder der Zustand des Formulars |
| Schließen | Sperre endet, dann kehrt der Fokus zurück (research R7) |
| Fenster wird schmaler oder breiter | nur die Anordnung wechselt; Eingaben und Fokus bleiben |
| Dialog oder Formular verschwindet unerwartet, z. B. nach einem Fehler | seine Sperre endet (FR-024) |
| „Abmelden“ bei offenem Formular | Rückfrage über dem Formular; „Abbrechen“ führt zurück ins Formular |
| Abmelden oder Sitzungsende | volle Navigation zur Anmeldung; Dialog, Formular und Mandat verschwinden (FR-025) |
| Seite wird verlassen | alle Sperren enden |
