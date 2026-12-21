# Kotlin design examples

Illustrative fragments use the same rule IDs as the software design instructions. Preserve existing external contracts when moving code.

| Rule | Avoid | Prefer |
| --- | --- | --- |
| M1 | Parsing JSON inside a training decision | Parse in the HTTP adapter and pass an Intake to the use case |
| M2 | Three nested checks for member, screening and plan | Guard against missing eligibility first |
| M3 | `store.append(id, approve(load(id)))` | Name the loaded assessment and the approved review before saving |
| M4 | Nested inline if expressions selecting a session | A named query with a short exhaustive when |
| M5 | Repeated `week <= 52` checks | `week <= LAST_PLAN_WEEK` |
| M6 | A history getter that creates a draft | Separate history retrieval from draft creation |
| M7 | Performing a provider lookup before choosing a local draft | Look up the provider in the AI path if existing failure semantics allow |
| M8 | `fun getId() = member.id` | `member.id` |
| C1 | `!isNotApproved` | `isApproved` |
| C2 | Repeating a conjunction of goal and plan checks | `eligibleForAnnualCredit()` |
| C3 | `decide(change, true)` | `accept(change)` |
| C4 | `record(test: HubTest?)` | `test?.let(::record)` |
| C5 | An unexplained exception in the middle of the use case | `selection.requireUnchanged(phase)` |
| C6 | Two branches saving the same type with different fees | Choose the fee and save once |
| S1 | Updating two accumulators inside a map | Compute the two independent totals separately |
| S2 | Adding IDs to a mutable output parameter | `machines.map(Machine::id)` |
| S3 | Filtering inside a loop that also sends notifications | `members.filter(Member::eligible).forEach(::notifyMember)` |
| S4 | One lambda that filters, maps and saves | Split predicates, conversions and effects |
| S5 | `optional.get()` | Convert at the boundary with `orElse(null)` and handle absence explicitly |
| S6 | `phases.any { it.exercises.any { it.sets > limit } }` | `phases.any { phase -> phase.exceeds(limit) }` |
| S7 | Returning a live JPA stream to a controller | Materialize the requested values inside the transaction |
| S8 | Passing a repository callback into a domain predicate | Load eligibility facts in the service and supply domain values |
| T1 | Passing name, side and result through every helper | Group the values in a FlexibilityTest |
| T2 | A controller computing energy from grams | A derived property on Macros |
| T3 | Repeating the same conversion at every call site | A named factory on the target domain value |
| T4 | Saving the current member in a singleton field | Pass the member as a parameter |
| T5 | Extending a repository to reuse lookup code | Inject a repository into the application service |
| T6 | A subclass hierarchy for two fixed actions | An exhaustive when over ADD and REMOVE |
| T7 | An interface and factory for each DTO | A data class with a clear purpose |
| T8 | Traversing a plan's internal lists in every caller | Ask the phase which stations it uses |
| T9 | Repeating uniqueness and membership checks over raw IDs | Give the trainer selection ownership of those rules |
| T10 | A phase consulting the database to check a machine | Pass the active catalogue obtained by the service |

## Review a move

```kotlin
// Avoid applying a change as a side effect of checking it.
fun canRecommend(id: String) = selected.remove(id)

// Prefer a pure decision with an explicit action.
fun allows(change: MachineSuggestion): Boolean = when (change.action) {
    MachineAction.ADD -> change.machine !in selected
    MachineAction.REMOVE -> change.machine in selected
}
```

Preserve list ordering where it matters. Set equality is appropriate for membership, while session, dose and duplicate validation remain independent rules.
