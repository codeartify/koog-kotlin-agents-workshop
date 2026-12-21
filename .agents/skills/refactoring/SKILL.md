---
name: refactoring
description: Refactor existing Kotlin code in small, verified passes. Use to improve method composition, move behaviour to its owner or reveal hidden domain concepts while preserving observable behaviour.
---

# Refactoring Kotlin

Adapted from Codeartify's [refactoring workflow](https://github.com/codeartify/ai-assisted-clean-code-workshop-java/tree/e80e6ec6ea1b2dc4ecdff87c694cd8b1cb9c292d/.agents/skills/refactoring). Read [.github/instructions/software-design.instructions.md](../../../.github/instructions/software-design.instructions.md), [Kotlin examples](references/examples.md) and [fitness examples](references/fitness-examples.md) before the first pass.

## Establish scope

1. Identify the requested public operations and the private steps they use. Check callers, published DTOs, JSON defaults, persisted records, event replay and the order of reads and writes. Leave unrelated features alone.
2. Use [non-brittle-tests](../non-brittle-tests/SKILL.md) for every test change. Characterize uncovered outcomes at the nearest public boundary first. Keep characterization and production changes separable. A bug fix needs a failing regression test before changing behaviour.
3. Run focused tests to establish the baseline. Use the repository's Maven wrapper and Angular scripts. For more than three public operations, track composition, moves, concepts and tests per operation under `docs/playbooks/plans/YYYY-MM-DD-refactoring-<feature>.md`. Track smaller scopes in the session.

## Repeat the pass

1. **Compose.** Read each operation from the caller's perspective. Separate orchestration from decisions, guard early and extract steps at the same level of abstraction (M1–M8).
2. **Simplify.** Name conditions, separate optional work from required work and pull shared steps out of branches (C1–C6). Keep conditional reads conditional. Prefer Kotlin collection operations and nullable values to nested scope functions (S1–S8).
3. **Move before naming.** For every touched expression and lambda, ask which object owns the data. Search the whole module for existing collection types and conversions before adding another. Move queries onto the owner and construction onto the target. Keep I/O, time and transaction boundaries in the application layer (T1–T10).
4. **Find missing concepts.** Look for repeated parameter groups, conversions and validation decisions. Introduce a named type where it owns a meaningful invariant. Keep Kotlin data class copies, equality, Jackson names and old JSON compatible. Never move a Spring annotation to a method that bypasses its proxy.
5. **Verify.** Run focused tests after the pass, inspect the diff and use the [review checklist](references/review-checklist.md). If a change skips observable I/O or changes a failure, undo it or handle it separately as an explicit behaviour change.

Repeat after a change. Stop when a complete pass finds no further justified improvement in scope. Run the broader suite. Report tested behaviours, exceptions, remaining risks and commands actually executed. Preserve failing tests and diagnose the cause before changing expectations.
