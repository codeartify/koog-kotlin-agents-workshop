# Transformation plans

Run `docker compose up --build` and open [the staff console](http://localhost:4200). Choose **Transformation plans** and an adult fixture customer. The database is the workshop's fitness-management PostgreSQL service. Existing exercise branches are unchanged.

**Synthetic data only.** This workshop has no staff authentication or customer-level access controls. Keep it on an isolated development machine. Before handling real health records, add access control, audit and retention policies, secure transport and storage, an approved provider agreement, consent management and professional review of the coaching rules. The checkbox is a trainer acknowledgement only.

## Demo

1. Enter a goal, experience, medical history, nutrition, recovery, trainer-estimated maintenance energy and walking observations. Use “none” for a negative history. Record a weight manually or choose a visit from the German seca TableView CSV. The browser reads the file locally. Only the selected date, weight, skeletal muscle, fat mass and visceral fat are copied. Record waist separately.
2. Add maximum strength readings and any mandatory stations. Choose the commitment, desired extra coaching and running interest. Confirm screening. No video is captured.
3. Create a local template or enable Koog. For Koog, set AI_KOOG_GOOGLE_ENABLED=true and GOOGLE_API_KEY in the workshop .env file and recreate the backend. Opting in sends the intake including notes, the preceding saved measurement if available, the template and tool results to Google. No customer name or ID is added to the prompt. Free text can identify people.
4. Adjust phases, exercises, review weeks, meals, recovery and offers. To change the intake or broaden eligible offers, regenerate the draft. Approval creates a new snapshot. Download the PDF for manual distribution. Check all free text for suitability and privacy. The PDF includes the goal and coaching copy, omitting raw medical and trainer fields and commercial recommendations. No email, purchase, credit posting or membership mutation takes place.
5. Open saved reviews to compare figures. **New check-in** carries over intake and strength station IDs but clears measurements, gait and screening. Record a new date and remeasure.

## Rules and provenance

- PostgreSQL tables are initialised by transformation.sql after Hibernate. Seed inserts preserve changes. Update transformation_item in PostgreSQL to confirm the illustrative station inventory and fees. Switch active off to withdraw a row. Older snapshots are revalidated on export against current data. Archive delivered PDFs separately if you need exact historical copies.
- The offer tool limits choices by declared commitment and interest. A 12-month conversion credits the assessment toward the annual fee and includes one flexible 30-minute review. Extra review prices are pending. The one-to-one running price follows the contract. No enrolment fees, deposits or instalments are calculated.
- The local template is a workflow aid. The Koog run has read-only tools, a 15-iteration cap and a 95-second deadline. Handbook lookup ranks active transformation_guide passages by keyword overlap. Replace the sample passages with approved internal guidance. The contracts inform commercial data only. Tool results are checked for required calls, and structured IDs and bounds are checked again before save and export. Prose is untrusted and requires trainer review.
- Sources in the UI and PDF are general reading for strength, energy balance, protein and sleep. They do not substantiate every generated sentence. The example starting adjustments of -10% for fat loss, -5% for recomposition and +5% for muscle gain, the 30% fat allocation, progression, tracking and review timing are editable workshop assumptions. Daily energy is recalculated from gram targets. The numeric limits are input checks, not medical screening. Use professional judgement.

## Tests

Run `./mvnw -pl fitness_management_system -am -Ddocker.compose.skip=true -Dtest=TransformationTest,MembershipProposalValidatorTest -Dsurefire.failIfNoSpecifiedTests=false test`. For the optional PostgreSQL test set PLAN_TEST_DATABASE to a JDBC URL for a **disposable empty database** with credentials. The test creates tables and sample records. In staff_console, run `npm ci`, `node --test tests/*.mjs` with Node 24 and `npm run build`.
