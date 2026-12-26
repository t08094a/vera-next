# Leerer Gradle-Cache für lokale Image-Builds

`compose.yaml` übergibt diesen Ordner als `gradle-seed` an den Docker-Build, wenn
`VERA_GRADLE_SEED` nicht gesetzt ist. Er enthält absichtlich keinen Ordner `caches/`: Der Build
lädt die Abhängigkeiten dann wie bisher selbst. Die CI setzt `VERA_GRADLE_SEED` auf die
Abhängigkeiten, die sie vorher auf dem Runner geladen hat (`.github/scripts/gradle-seed.sh`),
damit der Image-Build sie nicht erneut von Maven Central holt (429 Too Many Requests). Dazu kommt
der Gradle-Build-Cache des Runners, damit der Image-Build dieselben Quellen nicht noch einmal
kompiliert.
