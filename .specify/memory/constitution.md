<!--
Sync Impact Report
- Version change: 1.0.0 → 1.1.0
  Bump rationale: MINOR. Three principles added, one principle sharpened from generic
  boundaries to a modulith, guidance on documentation and security materially expanded.
  No principle removed; code compliant with 1.1.0 also satisfies every 1.0.0 rule.
- Modified principles (old → new):
  - (new) → I. Security-First (NON-NEGOTIABLE)
  - (new) → II. Validate Every User Input (NON-NEGOTIABLE)
  - IV. Clear Boundaries & Small Units → III. Modulith Architecture
    (input-validation bullet moved to II)
  - I. Readable, Intention-Revealing Code → IV. Readable, Intention-Revealing Code
    (comment rule reconciled with V)
  - (new) → V. Complete Documentation (absorbs documentation bullet from old V)
  - II. Test-First Development → VI. Test-First Development (unchanged content)
  - III. Layered Test Coverage → VII. Layered Test Coverage (+ security and module tests)
  - V. Simplicity & Sustainable Maintenance → VIII. Simplicity & Sustainable Maintenance
    (documentation bullet moved to V)
- Renamed sections: Quality Standards → Quality & Security Standards (+ SAST, dependency
  and secret scanning, documentation lint gates)
- Added sections: none besides the principles above
- Removed sections: none
- Templates: not modified by this command (they read the constitution at runtime)
- Deferred TODOs: none. Concrete tooling (doc linter, SAST, dependency scanner,
  architecture-test library) is intentionally generic until the stack is chosen in the
  first plan.md.
-->

# VERA Next Constitution

## Core Principles

### I. Security-First (NON-NEGOTIABLE)

vera-next is a security-first application. When security conflicts with convenience,
speed of delivery or another principle, security wins unless a documented, approved risk
acceptance exists.

- Every feature plan MUST contain a threat model (assets, trust boundaries, threats,
  mitigations); security requirements MUST be part of the spec, not added afterwards.
- Access MUST be deny-by-default: every endpoint, command and event handler MUST enforce
  authentication and authorization explicitly; least privilege applies to users, services
  and credentials.
- Development MUST follow the OWASP Top 10 and OWASP ASVS as the baseline for controls.
- Sensitive data MUST be encrypted in transit and at rest, and MUST NOT appear in logs,
  error messages, URLs or client-visible stack traces.
- Systems MUST fail securely: errors deny access, leak no internals and are logged.
  Security-relevant events (logins, permission changes, rejected input, access denials)
  MUST be written to an audit log.
- Secrets MUST NOT be committed; they are supplied via environment or a secret store.
- Known vulnerabilities rated high or critical in code or dependencies MUST block release.

**Rationale**: Security cannot be retrofitted. Making it a default and a gate, not an
afterthought, keeps the attack surface small and defects cheap to fix.

### II. Validate Every User Input (NON-NEGOTIABLE)

All input that crosses a trust boundary (user input, API requests, files, headers,
cookies, messages from external systems) is untrusted until validated.

- Every input MUST be validated server-side against an explicit schema: type, length,
  range, format, encoding and allowed values. Client-side validation is UX only and never
  replaces server-side checks.
- Validation MUST use allowlists; invalid input MUST be rejected with a clear,
  non-revealing error, not silently "fixed" and processed.
- Validation MUST happen at the module's API boundary, before any business logic runs;
  domain logic MAY assume validated, typed values.
- Output MUST be encoded for its context (HTML, JS, SQL, shell, logs). Database access
  MUST use parameterized queries or a safe query builder; string-concatenated queries are
  forbidden.
- File uploads MUST be checked for size, type (by content, not only extension) and
  stored outside executable paths.
- Every validation rule MUST have tests, including negative and malicious cases
  (boundary values, injection payloads, oversized and malformed input).

**Rationale**: Unvalidated input is the root cause of the most common and most severe
vulnerability classes (injection, XSS, deserialization, path traversal).

### III. Modulith Architecture

vera-next is a single deployable unit composed of strictly separated business modules.

- Each module MUST represent one business capability with a documented responsibility.
- Modules MUST communicate only through their published API (interfaces, DTOs) or
  domain events. Access to another module's internal packages, classes or persistence
  is forbidden.
- Each module MUST own its data; modules MUST NOT read or write another module's tables
  or storage directly.
- Dependencies between modules MUST be acyclic and declared explicitly. A shared kernel
  MAY exist only for truly cross-cutting, stable concepts and MUST stay minimal.
- Module boundaries MUST be verified by automated architecture tests in CI; a boundary
  violation fails the build.
- Within a module, side effects (I/O, persistence, external calls) MUST sit behind
  interfaces so domain logic stays testable in isolation.
- Each module MUST be testable on its own and designed so it could be extracted into a
  separate service without rewriting its domain logic.

**Rationale**: A modulith gives the operational simplicity of one deployment with the
change isolation of services, as long as boundaries are enforced rather than hoped for.

### IV. Readable, Intention-Revealing Code

Code is written for the next reader first and the compiler second.

- Names MUST reveal intent; abbreviations, type-encoding prefixes and unexplained magic
  values are not allowed. Constants MUST be named.
- Each function MUST do one thing at one level of abstraction. Functions longer than
  ~40 lines or with more than 3 positional parameters MUST be justified in review or split.
- Inline comments MUST explain *why*, never restate *what* the code does; the contract
  belongs in the documentation comment required by Principle V. Commented-out code and
  TODOs without an issue reference MUST NOT be merged.
- Errors MUST be handled explicitly at the boundary where they can be acted on; failures
  MUST NOT be silently swallowed.
- Formatting and linting MUST be automated and enforced in CI; style is not debated in
  review.

**Rationale**: Most of a codebase's cost is reading and changing it. Consistent, explicit
code lowers that cost and makes defects visible.

### V. Complete Documentation

The code MUST be fully documented.

- Every module, package, type, function and method, public or not, MUST have a
  documentation comment in the language's standard format describing purpose,
  parameters, return value, thrown errors and side effects.
- Security-relevant code MUST additionally document its assumptions, the validation it
  relies on and the authorization it enforces.
- Every module MUST have a module document (README or equivalent) stating its
  responsibility, public API, published and consumed events, owned data and
  dependencies.
- Architecture and security decisions MUST be recorded as decision records (ADR).
- Documentation MUST be updated in the same change that alters the documented behavior.
  Missing documentation comments MUST fail the CI build via a documentation linter.

**Rationale**: Complete documentation makes contracts and security assumptions
reviewable, shortens onboarding and keeps knowledge in the repository instead of in
people's heads.

### VI. Test-First Development (NON-NEGOTIABLE)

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

### VII. Layered Test Coverage

- Unit tests MUST cover domain logic in isolation and run fast (whole unit suite in
  minutes, not tens of minutes).
- Module tests MUST verify each module through its published API with other modules
  mocked or stubbed; architecture tests MUST verify module boundaries (Principle III).
- Integration or contract tests MUST cover persistence, external services, domain events
  and data formats shared between modules.
- Security tests MUST cover authentication, authorization (including access-denied
  paths) and input validation (Principle II) for every endpoint.
- Each user-facing scenario in a spec MUST map to at least one automated acceptance or
  end-to-end test.
- Coverage of changed lines SHOULD be at least 80%; dropping overall coverage MUST be
  justified in the PR. Tests MUST assert behavior through public interfaces, not just
  execute lines.

**Rationale**: Each layer catches a different class of defect; together they let the
team change internals freely while protecting contracts, security and user outcomes.

### VIII. Simplicity & Sustainable Maintenance

- Build the simplest solution that meets the current spec (YAGNI). Speculative
  abstractions, configuration options and generality MUST NOT be added without a
  concrete second use case.
- Duplication MAY be tolerated until a third occurrence; then it MUST be extracted.
- New third-party dependencies MUST be justified (need, maintenance status, license,
  known vulnerabilities, size) in the plan or PR.
- Known technical debt MUST be recorded as an issue with context; it MUST NOT live only
  in code comments.

**Rationale**: Every line and dependency is a long-term maintenance liability and a
potential attack surface. Keeping the system small keeps it changeable and secure.

## Quality & Security Standards

- The CI build MUST pass formatter, linter, static/type checks, documentation lint,
  architecture tests and the full automated test suite before merge. Warnings are
  treated as errors for new code.
- CI MUST run static application security testing (SAST), dependency vulnerability
  scanning and secret scanning; high or critical findings block merge.
- Type checking (where the language supports it) MUST run in strict mode; escape hatches
  (untyped values, unchecked casts) MUST be justified inline.
- Performance or resource constraints stated in a spec MUST be backed by an automated
  check or benchmark.
- Configuration MUST be supplied via environment or dedicated config files excluded from
  version control; secure settings MUST be the default.

## Development Workflow & Quality Gates

- Work follows the Spec Kit flow: specify → plan → tasks → implement. Every plan MUST
  include a Constitution Check confirming compliance with Principles I–VIII (including
  the threat model and the affected modules) or recording justified deviations in its
  Complexity Tracking section.
- Changes MUST be small and focused; one PR addresses one concern. Large changes MUST be
  split into independently reviewable steps.
- Every change MUST be reviewed by at least one person other than the author (or, for a
  solo maintainer, by a recorded self-review against this constitution). Changes to
  authentication, authorization, cryptography or input validation MUST get an explicit
  security review.
- Reviewers MUST verify: input is validated, authorization is enforced, module boundaries
  are respected, tests were added first and cover the change, documentation is complete,
  no unjustified complexity or dependencies were added.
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
  Deviations MUST be explicitly justified and recorded; unjustified deviations block
  merge. Deviations from Principles I and II additionally require a documented risk
  acceptance.
- The constitution SHOULD be reviewed for relevance at least once per major release.

**Version**: 1.1.0 | **Ratified**: 2026-11-27 | **Last Amended**: 2026-11-27
