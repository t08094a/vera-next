# Specification Quality Checklist: Optierende Mandate

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-12-10
**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] No implementation details (languages, frameworks, APIs)
- [x] Focused on user value and business needs
- [x] Written for non-technical stakeholders
- [x] All mandatory sections completed

## Requirement Completeness

- [x] No [NEEDS CLARIFICATION] markers remain
- [x] Requirements are testable and unambiguous
- [x] Success criteria are measurable
- [x] Success criteria are technology-agnostic (no implementation details)
- [x] All acceptance scenarios are defined
- [x] Edge cases are identified
- [x] Scope is clearly bounded
- [x] Dependencies and assumptions identified

## Feature Readiness

- [x] All functional requirements have clear acceptance criteria
- [x] User scenarios cover primary flows
- [x] Feature meets measurable outcomes defined in Success Criteria
- [x] No implementation details leak into specification

## Notes

- 2026-12-10: „Optierend“ = bestehendes Feld `vatDeductible` (001 FR-017), kein neues Feld.
- 2026-12-10: Satz von Jochen entschieden: nach geltendem Recht, heute 19 %, Anwender wird über
  die möglichen Sätze informiert und wählt; Häusliches Inventar nie umgerechnet (FR-005, FR-006).
- FR-009 nennt „Druckdialog des Browsers“ als Weg zum PDF; das ist die fachliche Vorgabe „auch
  PDF“ ohne Server-Datei (FR-010), keine Technikwahl.
