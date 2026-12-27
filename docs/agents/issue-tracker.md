# Issue tracker: GitHub

Issues liegen in GitHub Issues, Specs als Spec-Kit-Dateien in `specs/<NNN>-<name>/`.
Alle Zugriffe laufen über `gh`; das Repo erkennt `gh` im Klon selbst.

Das Repo ist öffentlich: keine Mandatsdaten, Zugangsdaten oder echten Namen in Issues,
Kommentare oder Anhänge.

## Conventions

- **Create an issue**: `gh issue create --title "..." --body "..."`, mehrzeilig per Heredoc.
- **Read an issue**: `gh issue view <n> --json number,title,body,labels,comments`
- **List issues**: `gh issue list --state open --json number,title,body,labels,comments`,
  bei Bedarf mit `--label` und `--state`.
- **Comment**: `gh issue comment <n> --body "..."`
- **Labels**: `gh issue edit <n> --add-label "..."` / `--remove-label "..."`
- **Close**: `gh issue close <n> --comment "..."`
- **Datenbank-ID** (nicht die `#`-Nummer): `gh api repos/{owner}/{repo}/issues/<n> --jq .id`
- **Sub-issue**: `gh api --method POST repos/{owner}/{repo}/issues/<parent>/sub_issues -F sub_issue_id=<Datenbank-ID des Kindes>`
  (ab `gh` 2.94 auch `gh issue create --parent <parent>`)
- **Blocking**: `gh api --method POST repos/{owner}/{repo}/issues/<child>/dependencies/blocked_by -F issue_id=<Datenbank-ID des Blockers>`.
  Falls nicht verfügbar: Zeile `Blocked by: #<n>` oben im Issue.

## Pull requests as a triage surface

**PRs as a request surface: no.** _(Auf `yes` setzen, wenn externe PRs wie Anfragen
behandelt werden sollen; `/triage` liest diesen Schalter.)_

Issues und PRs teilen sich einen Nummernkreis: `#42` erst mit `gh pr view 42` prüfen,
sonst `gh issue view 42`.

## When a skill says "publish to the issue tracker"

- **Ticket**: GitHub-Issue anlegen.
- **Spec**: als `specs/<NNN>-<name>/spec.md` mit der nächsten freien Nummer ablegen. Dazu ein
  Issue mit Ziel, Akzeptanzkriterien und Verweis auf die Datei anlegen; Labels trägt das Issue.
  Gibt es schon ein Issue zum Thema, dieses ergänzen statt ein zweites anzulegen.

## When a skill says "fetch the relevant ticket"

Wie unter **Read an issue**. Verweist das Issue auf eine Spec, diese mitlesen.

## Wayfinding operations

Für `/wayfinder`. Die **Map** ist ein Issue, ihre Tickets sind Unter-Issues.

- **Map**: Issue mit Label `wayfinder:map`; enthält Notes / Decisions-so-far / Fog.
- **Child ticket**: Unter-Issue der Map mit Label `wayfinder:<type>`
  (`research`/`prototype`/`grilling`/`task`).
- **Blocking**: wie oben. Frei ist ein Ticket, wenn alle Blocker geschlossen sind.
- **Frontier query**: offene Unter-Issues ohne offenen Blocker
  (`issue_dependencies_summary.blocked_by` = 0) und ohne Zuständigen; das erste in
  Map-Reihenfolge gewinnt.
- **Claim**: `gh issue edit <n> --add-assignee @me`, immer als erster Schreibzugriff.
- **Resolve**: Antwort kommentieren, Issue schließen, Kurzfassung mit Link in
  Decisions-so-far der Map eintragen.
