# ADR 0002: Technologie-Stack

**Status**: Angenommen (Vorgabe des Auftraggebers, 2026-11-27)

## Kontext

Erster Plan des Projekts. Die Anwendung soll einfach lokal testbar und bei verschiedenen
Cloud-Anbietern betreibbar sein.

## Entscheidung

- Backend: Java mit Spring Boot als Modulith
- Frontend: React mit TypeScript, vom Backend unter derselben Herkunft ausgeliefert
- Datenbank: MongoDB (Replica Set), online MongoDB Atlas
- Auslieferung: ein Container-Image, eine Instanz je Organisation

Versionen und Begründungen: `specs/001-mandatsverwaltung/research.md`.

## Folgen

- Zwei Werkzeugketten (Gradle und npm), beide mit Qualitäts- und Sicherheitsprüfungen.
- Transaktionen verlangen auch lokal ein Replica Set.
- Anwendungsseitige Verschlüsselung schränkt datenbankseitiges Suchen und Sortieren ein.
- Andere MongoDB-kompatible Dienste als Atlas sind nicht zugesichert.
