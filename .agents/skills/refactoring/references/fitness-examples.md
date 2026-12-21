# FitnessLab examples

## Equipment ownership

A measured maximum is evidence. The trainer selects equipment independently of measurements.

```kotlin
// Avoid deriving permission from an observation.
val selected = intake.selected + intake.reading.strength.map { it.machine }

// Prefer preserving the selection while collecting advice separately.
val selected = intake.selected
val advice = proposal.suggestions
```

An AI removal suggestion must leave every phase intact until the trainer acts. Validate the whole proposal against the catalogue and the selection. Check saved edits independently because the browser can submit a different plan.

## Time and history

Supply the assessment date to the decision. Resolve the local business day at the application boundary. A missing reading stays missing. Never borrow a result from a prior visit. When changing a stored data class, test deserialization of older JSON with the previous fields absent.

## Spring and persistence

Keep an approval write behind the public use case. Verify the operation through HTTP and reload the history for both the owner and another customer. For generated PDFs, inspect extracted customer text, privacy exclusions and download headers. Binary equality and line coordinates are incidental.
