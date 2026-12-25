# VERA next

[![Quality gate status](https://sonarcloud.io/api/project_badges/measure?project=t08094a_vera-next&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=t08094a_vera-next)

Mandatsverwaltung für Vertrauenspersonen.

- [Frontend](frontend/README.md)
- [Architekturentscheidungen](docs/adr)
- [Betrieb](docs/operations)
- [Abhängigkeiten aktualisieren](docs/operations/dependency-updates.md)
- [Versionshinweise](docs/release-notes.md)

## Vor dem Pull Request

SonarQube Cloud verlangt 80 % Abdeckung für die *neuen* Zeilen, die lokalen Prüfungen nur für den
gesamten Code. Den Wert für die eigene Änderung vorab ausrechnen:

```sh
./gradlew -p backend check            # nach Änderungen im Backend
(cd frontend && npm run check)        # nach Änderungen im Frontend
.github/scripts/new-coverage.py       # vergleicht mit origin/main
```

Das Skript nennt die offenen Zeilen und endet unter 80 % mit einem Fehler. Regelverstöße prüft es
nicht; die zeigt erst die Analyse des Pull Requests.
