<!--
Sync Impact Report
- Version change: (unversioned template) → 1.0.0
- Modified principles (placeholder → new title):
  - [PRINCIPLE_1_NAME] → I. Readable, Intention-Revealing Code
  - [PRINCIPLE_2_NAME] → II. Test-First Development (NON-NEGOTIABLE)
  - [PRINCIPLE_3_NAME] → III. Layered Test Coverage
  - [PRINCIPLE_4_NAME] → IV. Clear Boundaries & Small Units
  - [PRINCIPLE_5_NAME] → V. Simplicity & Sustainable Maintenance
- Added sections: Quality Standards (was [SECTION_2_NAME]),
  Development Workflow & Quality Gates (was [SECTION_3_NAME]), Governance rules
- Removed sections: none
- Templates: not modified by this command (they read the constitution at runtime)
- Deferred TODOs: none. Ratification date set to today (first adoption, initial commit
  2026-11-27). Stack-specific tooling (formatter, linter, test runner, coverage tool) is
  intentionally left generic because the repository has no source code yet; name the
  concrete tools in the first plan.md.
-->

# VERA Next Constitution

## Core Principles

### I. Readable, Intention-Revealing Code

Code is written for the next reader first and the compiler second.

- Names MUST reveal intent; abbreviations, type-encoding prefixes and unexplained magic
  values are not allowed. Constants MUST be named.
- Each function MUST do one thing at one level of abstraction. Functions longer than
  ~40 lines or with more than 3 positional parameters MUST be justified in review or split.
- Comments MUST explain *why*, never restate *what*. Commented-out code and stale TODOs
  without an owner or issue reference MUST NOT be merged.
- Errors MUST be handled explicitly at the boundary where they can be acted on; failures
  MUST NOT be silently swallowed.
- Formatting and linting MUST be automated and enforced in CI; style is not debated in
  review.

**Rationale**: Most of a codebase's cost is reading and changing it. Consistent, explicit
code lowers that cost and makes defects visible.

### II. Test-First Development (NON-NEGOTIABLE)

- Every behavior change MUST start with a failing test that expresses the requirement
  (Red), followed by the minimal implementation to pass it (Green), then refactoring with
  the tests green (Refactor).
- Every bug fix MUST include a regression test that fails without the fix.
- Tests MUST be deterministic: no reliance on wall-clock time, network, random seeds or
  test order unless explicitly controlled.
- A change MUST NOT be merged while any test is failing, skipped without a linked issue,
  or marked flaky without an owner.

**Rationale**: Tests written first pin down the requirement before the design hardens,
and they are the safety net that makes later refactoring cheap.

### III. Layered Test Coverage

- Unit tests MUST cover domain logic in isolation and run fast (whole unit suite in
  minutes, not tens of minutes).
- Integration or contract tests MUST cover every boundary: public module APIs,
  persistence, external services, and data formats shared between components.
- Each user-facing scenario in a spec MUST map to at least one automated acceptance or
  end-to-end test.
- Coverage of changed lines SHOULD be at least 80%; dropping overall coverage MUST be
  justified in the PR. Coverage is a signal, not a goal: tests MUST assert behavior, not
  just execute lines.
- Tests MUST test behavior through public interfaces, not private implementation details.

**Rationale**: Each layer catches a different class of defect; together they let the
team change internals freely while protecting contracts and user outcomes.

### IV. Clear Boundaries & Small Units

- Modules MUST have a single, documented responsibility and expose an explicit public
  API; consumers MUST NOT import a module's internals.
- Dependencies MUST point in one direction (outer layers depend on inner domain logic,
  never the reverse). Circular dependencies MUST NOT be introduced.
- Side effects (I/O, persistence, external calls) MUST be isolated behind interfaces so
  domain logic stays testable without them.
- Inputs crossing a trust or system boundary MUST be validated at that boundary.

**Rationale**: Explicit boundaries localize change, keep blast radius small and make
each unit independently testable and replaceable.

### V. Simplicity & Sustainable Maintenance

- Build the simplest solution that meets the current spec (YAGNI). Speculative
  abstractions, configuration options and generality MUST NOT be added without a
  concrete second use case.
- Duplication MAY be tolerated until a third occurrence; then it MUST be extracted.
- New third-party dependencies MUST be justified (need, maintenance status, license,
  size) in the plan or PR.
- Known technical debt MUST be recorded as an issue with context; it MUST NOT live only
  in code comments.
- Public APIs and architecture decisions MUST be documented where they live (README,
  module docs or a decision record) and updated in the same change that alters them.

**Rationale**: Every line and dependency is a long-term maintenance liability. Keeping
the system small and documented keeps it changeable.

## Quality Standards

- The build MUST pass formatter, linter, static/type checks and the full automated test
  suite in CI before merge. Warnings are treated as errors for new code.
- Type checking (where the language supports it) MUST run in strict mode; escape hatches
  (untyped values, unchecked casts) MUST be justified inline.
- Performance or resource constraints stated in a spec MUST be backed by an automated
  check or benchmark.
- Secrets MUST NOT be committed; configuration MUST be supplied via environment or
  dedicated config files excluded from version control.

## Development Workflow & Quality Gates

- Work follows the Spec Kit flow: specify → plan → tasks → implement. Every plan MUST
  include a Constitution Check that confirms compliance with Principles I–V or records
  justified deviations in its Complexity Tracking section.
- Changes MUST be small and focused; one PR addresses one concern. Large changes MUST be
  split into independently reviewable steps.
- Every change MUST be reviewed by at least one person other than the author (or, for a
  solo maintainer, by a recorded self-review against this constitution).
- Reviewers MUST verify: tests were added first and cover the change, boundaries are
  respected, no unjustified complexity or dependencies were added, docs are updated.
- The main branch MUST always be releasable.

## Governance

- This constitution supersedes conflicting practices, guides and habits. Where a runtime
  guidance file (e.g. `CLAUDE.md`) conflicts with it, the constitution wins.
- Amendments are made via a PR that updates this file, states the rationale, includes a
  Sync Impact Report, and describes any migration needed for existing code or templates.
- Versioning follows semantic versioning:
  - MAJOR: removal or backward-incompatible redefinition of a principle or gate.
  - MINOR: a new principle or section, or materially expanded guidance.
  - PATCH: clarifications, wording or typo fixes without semantic change.
- Compliance is checked in every plan (Constitution Check) and every code review.
  Deviations MUST be explicitly justified and recorded; unjustified deviations block merge.
- The constitution SHOULD be reviewed for relevance at least once per major release.

**Version**: 1.0.0 | **Ratified**: 2026-11-27 | **Last Amended**: 2026-11-27
