# Domain Docs

Single-context: ein `GLOSSARY.md` im Wurzelverzeichnis und `docs/adr/`.

## Before exploring, read these

- `GLOSSARY.md`, falls vorhanden
- die ADRs in `docs/adr/`, die den Bereich betreffen
- das README des betroffenen Moduls (`backend/src/main/java/de/vera/next/<modul>/README.md`)

Fehlt `GLOSSARY.md`, ohne Hinweis weiterarbeiten. `/domain-modeling` legt die Datei an,
sobald der erste Begriff geklärt ist.

## Use the glossary's vocabulary

Fachbegriffe in Issues, Tests und Vorschlägen so verwenden, wie `GLOSSARY.md` sie festlegt.
Fehlt ein Begriff, prüfen, ob das Projekt ihn überhaupt verwendet; echte Lücken für
`/domain-modeling` notieren.

## Flag ADR conflicts

Widerspricht ein Vorschlag einem ADR, das ausdrücklich sagen:

> _Widerspricht ADR-0018 (Summen nur aus Positionen), sollte aber neu geprüft werden, weil …_
