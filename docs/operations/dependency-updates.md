# Abhängigkeiten aktualisieren (Dependabot)

Dependabot schlägt Updates der Abhängigkeiten als Pull Requests vor (Issue #66, Konfiguration
`.github/dependabot.yml`). Versionen bleiben fest gepinnt; ein Mensch prüft und merged jeden PR.

## Was Dependabot aktualisiert

| Bereich | Verzeichnis | Gruppen |
|---|---|---|
| Backend (Gradle, `backend/gradle/libs.versions.toml`) | `/backend` | `spring`, `test`, `build-tools`, `other` (Minor und Patch) |
| Frontend (npm, `frontend/package.json` und `package-lock.json`) | `/frontend` | `react-vite`, `test`, `lint-types`, `other` (Minor und Patch) |
| GitHub Actions (Commit-Hashes in `.github/workflows`) | `/` | alle in einem PR |
| Basis-Images im `Dockerfile` (Digests) | `/` | je Image |
| MongoDB-Image in `compose.yaml` (Digest) | `/` | – |

- **Zeitplan:** wöchentlich montags 05:00 Uhr (Europe/Berlin), Label `dependencies`,
  Commit-Präfix „Abhängigkeiten“.
- **Wartezeit:** Neue Versionen werden erst nach einigen Tagen vorgeschlagen (Patch 3, Minor 7,
  Major 30 Tage), damit kompromittierte oder zurückgezogene Versionen vorher auffallen.
  Sicherheitsupdates kommen sofort.
- **Majors nur von Hand:** Node.js (`node`, `@types/node`), Java (`eclipse-temurin`) und MongoDB
  (`mongo`) wechseln die Hauptversion nur bewusst, zusammen mit `.nvmrc`, `engines`, Toolchain und
  ADRs. Ebenso TypeScript: Version 7 setzt voraus, dass `openapi-typescript` und
  `typescript-eslint` sie unterstützen.
- **MongoDB nur Patches:** Für `mongo` kommen nur Patches der eingesetzten Release-Linie (8.0).
  Minor-Releases ab 8.1 werden nur kurz gepflegt; der lokale Stack folgt dem Produktivcluster.
- **webauthn4j folgt Spring Security:** `webauthn4j-test` muss zur Version von `webauthn4j-core`
  passen, die Spring Security mitbringt. Dependabot schlägt webauthn4j deshalb nicht vor; die
  Version wird mit Spring-Boot-Updates von Hand angeglichen.

Nicht abgedeckt und weiter von Hand zu pflegen:

- Gradle-Wrapper (`gradle/wrapper/gradle-wrapper.properties` mit `distributionSha256Sum`): Er liegt
  im Wurzelverzeichnis ohne Build-Datei.
- Werkzeug-Images, die `ci.yml` per `docker run` mit Digest startet (z. B. Semgrep).
- Versionen in `build.gradle.kts`, die keine Abhängigkeiten sind (`toolVersion` von Checkstyle und
  JaCoCo, google-java-format für Spotless).

## Gradle-PRs: Prüfsummen nachziehen

Das Backend prüft jede Abhängigkeit gegen `backend/gradle/verification-metadata.xml`. Dependabot
schreibt diese Datei nicht. Ein Gradle-PR scheitert deshalb in beiden Jobs „Backend check“ mit
„Dependency verification failed“, bis die neuen Prüfsummen eingetragen sind.

1. Branch des PRs auschecken: `gh pr checkout <Nummer>`.
2. Prüfsummen erzeugen:
   `./gradlew -p backend --write-verification-metadata sha256 check cyclonedxBom`.
3. Änderung an `verification-metadata.xml` lesen:
   - Neu sein dürfen nur die aktualisierten Bibliotheken und deren neue transitive Abhängigkeiten.
   - Bei direkt aktualisierten Bibliotheken die Prüfsumme des JARs mit der `.sha256`- oder
     `.sha1`-Datei auf Maven Central vergleichen.
4. Committen und pushen. Die CI läuft dann erneut.
5. Ist eine Bibliothek mit Version in einer ADR genannt (z. B. PDFBox in ADR 0016), bleibt die ADR
   als Stand der Entscheidung unverändert; die neue Version gehört in `docs/release-notes.md`.

Veraltete Einträge bleiben stehen; sie schaden nicht. Zum Aufräumen die Datei beiseitelegen, mit
`--dry-run` neu erzeugen und vergleichen (Gradle-Handbuch „Cleaning up the verification metadata
file“).

## pdf.js: kürzere Fristen und Prüfdateien

`pdfjs-dist` verarbeitet fremde Dateien auf der Seite von VERA (032 FR-028, ADR 0031). Deshalb gilt:

- **Fristen** für Lücken, die sich über eine angezeigte Datei ausnutzen lassen, ab Erscheinen der Korrektur: kritisch 3 Tage,
  hoch 7 Tage. Bis dahin blockiert die Lücke jedes andere Release.
- **Noch keine Korrektur?** Innerhalb derselben Frist ab Bekanntwerden erscheint ein Release ohne Vorschau für Schreiben. Dazu an den
  Schreiben die Schaltfläche der Vorschau durch das Herunterladen ersetzen. Versicherungsschein, Probedokument und Fotos
  stammen von VERA und dürfen die Vorschau behalten.
- **Bei jeder neuen Version** müssen die Prüfdateien aus `frontend/e2e/support/previewFiles.ts` erneut bestehen: heile Dateien ohne
  Hinweis, defekte mit Hinweis. `npm run check:pdfjs` meldet, wenn dem Paket Schriften oder Dekoder fehlen.
- **Lizenzen** der mitgelieferten Schriften und Dekoder mit der Tabelle in ADR 0031 vergleichen.

## CI für Dependabot-PRs

- **Backend, Frontend, E2E, SAST:** laufen ohne Secrets. Ohne Docker-Hub-Secrets lädt die CI
  Images anonym.
- **Images:** Die CI fragt zuerst den Zwischenspeicher von Google für Docker Hub (`mirror.gcr.io`,
  `.github/scripts/docker-mirror.sh`). Diese Abrufe zählen nicht zum Kontingent des Docker-Kontos.
  Fehlt dort ein Image, lädt Docker es von Docker Hub. Die Digests im Repository gelten in beiden
  Fällen; ein anderer Inhalt wird abgelehnt.
- **SonarQube Cloud:** Das Ruleset „Sonar“ verlangt die Prüfung „SonarCloud Code Analysis“ für
  jeden Merge. Dependabot-Läufe lesen Secrets nur aus dem eigenen Speicher der Dependabot-Secrets.
  Deshalb muss `SONAR_TOKEN` zusätzlich unter *Settings → Secrets and variables → Dependabot*
  hinterlegt sein. Fehlt es, scheitert die Sonar-Analyse und der PR lässt sich nicht mergen.
  - Der Sonar-Job installiert die Frontend-Pakete mit `--ignore-scripts`, sodass kein Skript einer
    neuen Paketversion das Token zu sehen bekommt.
- **Docker Hub (optional):** `DOCKERHUB_USERNAME` und `DOCKERHUB_TOKEN` ebenfalls als
  Dependabot-Secrets hinterlegen, wenn anonyme Abrufe am Limit scheitern.
