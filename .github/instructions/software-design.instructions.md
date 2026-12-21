---
applyTo: "**/*.kt"
---

# Kotlin software design

Adapted from the [Codeartify software design instructions](https://github.com/codeartify/ai-assisted-clean-code-workshop-java/blob/e80e6ec6ea1b2dc4ecdff87c694cd8b1cb9c292d/.github/instructions/software-design.instructions.md). Use the [Kotlin examples](../../.agents/skills/refactoring/references/examples.md). Apply to touched code. Protect public behaviour with tests first.

When rules compete, move behaviour to the data first (T2, T8–T10), name the calculations and conditions that remain (M3, C1, C2), then simplify the shape. Keep a justified exception where a rewrite would alter observable behaviour. Avoid speculative abstractions.

## Methods

- **M1** Compose one level of abstraction per function. Separate business steps, object construction and I/O. Use intention-revealing names.
- **M2** Keep nesting to two levels. Prefer guard clauses.
- **M3** Give each calculation its own name near first use. A property or self-explanatory query can be an argument. Name conversions, nested computations and reads. Preserve short-circuit evaluation.
- **M4** Use a short expression for a simple choice. Extract complex branches to a named query.
- **M5** Name meaningful limits, rates and units. Keep ordinary loop bounds and display text local.
- **M6** Separate queries from commands. Reading a property must not trigger a write.
- **M7** Compute in the narrowest scope. Preserve existing lookup order, fallbacks and failures when moving effects.
- **M8** Inline forwarding functions unless they express a business operation, protect a port or own a real interception boundary. A private or self-invoked function cannot start a proxy transaction.

## Conditions

- **C1** Prefer affirmative domain predicates. Avoid double negatives.
- **C2** Name compound decisions for the business question they answer.
- **C3** Replace boolean control parameters with explicit operations or enums. Keep boolean facts in wire contracts.
- **C4** Let the caller decide whether optional work runs. Pass the non-null value to the required step.
- **C5** Give checks that throw names describing the invariant. Preserve error type, response status and validation aggregation.
- **C6** Branch only on what changes. Execute shared construction and effects once.

## Collections and nullability

- **S1** Compute one result per pipeline. Explain a combined traversal when another pass would repeat expensive work.
- **S2** Prefer map, flatMap, filter and buildList to mutating a caller-owned accumulator.
- **S3** Filter and transform before the final effect. Preserve ordering where effects or failures are observable.
- **S4** Give each pipeline step a single intention. Extract multi-step lambda bodies.
- **S5** Use nullable Kotlin return types and early returns for absent values. Convert Java Optional at the adapter. Distinguish absent measurements from zero.
- **S6** Name lambda parameters when their meaning would otherwise be unclear. Avoid nested implicit it references.
- **S7** Finish lazy pipelines inside the owning operation. Avoid leaking Sequence, Java streams or JPA-backed collections across service boundaries.
- **S8** Keep generic callbacks inside library operations. Give actual domain policies and ports explicit names and types. Domain objects accept data.

## Types and responsibilities

- **T1** Give repeated parameter groups a domain name. Use immutable data classes for values and value classes only with verified mapping and equality.
- **T2** Place decisions with the data they use. Keep use cases responsible for coordinating effects.
- **T3** Put shared creation rules on the target, usually in a companion factory. Keep transport and persistence conversions in adapters. Search for existing conversions first.
- **T4** Pass per-request state explicitly. Avoid temporary mutable fields on singleton services.
- **T5** Prefer composition for reuse. Reserve inheritance for true substitutability.
- **T6** Prefer an exhaustive when for a small closed set. Introduce polymorphism when it simplifies repeated decisions.
- **T7** Add an interface for an actual boundary or alternative. Avoid a parallel hierarchy for every class.
- **T8** Ask the nearest owned object for a decision. Keep foreign DTO traversal local to its mapper.
- **T9** Search for a first-class collection before adding a new domain query. Give groups with shared rules an owner. Preserve collection shape in JSON, database snapshots and events.
- **T10** Keep domain objects free of repositories, clocks, validators, network calls and Spring services. Pass the observed facts into the decision. Preserve transaction, cancellation, event order and idempotency semantics.
