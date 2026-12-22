# Transformation plans

Run `docker compose up --build` and open [the staff console](http://localhost:4200). Select an adult customer. Customers are registered through the [identity service](README.md#1-create-a-customer-in-identity) and synchronised to the fitness-management PostgreSQL database via Kafka.

**Synthetic data only.** This deployment has no staff authentication or customer-level access controls. Keep it on an isolated development machine. Before handling real health records, add access control, audit and retention policies, secure transport and storage, an approved provider agreement, consent management and professional review of the coaching rules. The database records the trainer’s statement of consent. It cannot establish who made the statement or whether the customer understood it.

## Tablet installation

Serve the production frontend at the root of a dedicated HTTPS origin trusted by the tablet. Route both the frontend and `/api/` through the same origin. The included nginx container expects TLS termination upstream. The development server disables the service worker.

Open the site online. Tap the download icon in the header for installation instructions in the selected language. On iPad use Safari’s Share menu and Add to Home Screen, enabling Open as Web App if offered. In Android Chrome use Add to Home screen and Install. Launch FitnessLab from its icon and open it online once before testing airplane mode.

The service worker preloads only public interface assets. The offline screen waits for the device to reconnect. Leaving the app open keeps the current form in memory, but closing, reloading or OS eviction can lose unsaved work. Check the outcome of any interrupted save before retrying. No background sync is performed. Downloaded PDFs remain separate files on the device.

## Language

The staff console starts in Swiss Standard German (`de-CH`). Choose English in the header to switch both assistants. Only the language preference is stored in browser local storage. Angular uses bundled ngx-translate dictionaries and sends the selected language in `Accept-Language`. Unsupported or missing language preferences default to Swiss Standard German.

New recommendations use the selected language. Switching languages closes the sharing preview. Approval is bound to the language of the coaching brief. The planning and membership agents receive explicit output-language instructions. A local language detector rejects responses that fail the language check. This is a heuristic, especially for short phrases. Check the wording before approval.

An existing draft or saved review retains its original wording. To create a translated replacement, return to intake and generate a new draft. PDFs use the stored language. Legacy reviews without a language retain English. Customer input, custom catalogue entries, product names, technical identifiers, source links and JSON field names are preserved.

## Trainer workflow

1. Enter a goal, experience, medical history, nutrition, recovery, trainer-estimated maintenance energy and walking observations. Use “none” for a negative history. Record a weight manually or choose a visit from the German seca TableView CSV. The browser reads the file locally. Only the selected date, weight, skeletal muscle, fat mass and visceral fat are copied. Record waist separately.
2. Record EGYM Hub flexibility manually, using the test name, side and displayed result with units. Record EGYM maximum strength independently. Select fle-xx and EGYM machines for the programme. A test never selects a machine. Use the fixed section shortcuts or the Next buttons to move between panels. Choose the commitment, desired extra coaching and running interest. Confirm screening. No video is captured.
3. Choose **Create local draft** to keep the assessment inside the application. For cloud planning select optional coaching topics and choose **Preview AI sharing**. Review the brief and possible tool responses with the customer. Proceed only with their explicit agreement for this one draft. Backing out clears the checkbox. If permission is refused, choose the local option.
4. Review each suggested addition or removal and its explanation. Accepting a change applies it to all phases. Additions receive editable starting sets and reps in session A. Skipping or keeping a machine leaves the plan unchanged. The server rejects AI responses that silently change selected equipment. Empty drafts are allowed, but every phase needs an exercise before saving. Adjust phases, exercises, review weeks, meals, recovery and offers. To change the intake or broaden eligible offers, regenerate the draft. Approval creates a new snapshot. Download the PDF for manual distribution. Check all free text for suitability and privacy. The PDF includes the goal and coaching copy, omitting raw medical and trainer fields and commercial recommendations. No email, purchase, credit posting or membership mutation takes place.
5. Open saved reviews to compare figures. **New check-in** carries over intake, test names and strength station IDs but clears results, gait and screening. Record a new date and remeasure.

## Optional supplements

Open **Optional supplements** after drafting. Ask whether the customer wants to discuss products. Check the specific label, suitability and any existing use. Unresolved concerns should be referred to a qualified healthcare professional. A trainer confirmation does not provide medical clearance.

- The gym server evaluates these choices locally for both types of draft. Supplement screening, choices and product listings are excluded from the model brief and planning tools. The model is instructed to leave this advice to the trainer. Review its free text before approval.
- Creatine MicronPure is offered for a confirmed goal involving repeated short, high-intensity efforts. Real Whey requires suitable dairy intake and a known food protein estimate below the plan target. The gap describes protein, not grams of powder. Food remains an option. No dosage is prescribed.
- Neither item is preselected. Selected items stay in the trainer review unless the trainer separately includes them in the PDF. The PDF discloses the commercial relationship and omits prices. Re-screen at each check-in. Changing the protein target or screening clears prior choices.
- Verify the local stock and labels against the [Prozis creatine](https://prozis.com/ch/fr/prozis/creatine-micronpure-300-g) and [Prozis whey](https://www.prozis.com/ch/de/prozis/100-real-whey-protein-400-g) listings. Update `chf` or set `active=false` on the corresponding `transformation_item` rows. New products need an explicit eligibility rule. Retiring a selected product blocks re-export with that product until the trainer revises the selection.
- Ingredient evidence is summarised by the [NIH Office of Dietary Supplements](https://ods.od.nih.gov/factsheets/ExerciseAndAthleticPerformance-HealthProfessional/). This does not establish brand superiority.

## Cloud privacy boundary

Both assistants default to off. After provider review, configure `GOOGLE_API_KEY`, `AI_KOOG_GOOGLE_ENABLED=true` and `APP_PLANNING_CLOUD_APPROVED=true` on the server and recreate the backend. Keep `APP_MEMBERSHIP_CLOUD_APPROVED=false` unless the separate membership assistant has been reviewed. Its free-text conversations and member tools are outside this privacy filter. The Compose development stack publishes ports on loopback only.

- The browser submits the intake to the gym server for validation. The model receives a structured goal, days per week, selected station IDs, commitment, support, running preference and optional coaching topics. The model also receives generic instructions, tool schemas, its previous messages and tool results within this run. Review all active equipment, offers and guide content for confidential information before enabling cloud use. The preview lists the full set of possible tool results.
- The planner cannot see customer identifiers, age, exact dates, free text, test results or earlier readings. It cannot adapt to an injury described in notes. Check suitability, movement, measurements and progression locally. The server calculates the macro targets after generation. Treat the brief as potentially identifiable.
- PostgreSQL binds a random single-use token to the customer, disclosure digest, notice version and ten-minute expiry. Changed choices or reference data invalidate approval. A successful conditional update records the trainer attestation before the provider call. This records permission, not successful delivery. A failed attempt needs a new preview. Pending expired rows are purged on subsequent previews. Attested rows remain until customer deletion or administrative cleanup. Review retention before deployment. Increment the notice version when the disclosure purpose, recipient or terms change.
- Refusal before sending requires no external request. Leaving a preview clears browser permission. Unused tokens expire on the server. No future plan inherits permission. The application cannot retract previously transmitted data from a provider.
- Transformation responses request no caching. The supplied nginx configuration suppresses API access logs. Check proxy, exception, database, model tracing and infrastructure logs separately. Do not enable prompt logging. Set up authenticated trainer identity, permissions per customer, secure transport, backup protection, a deletion workflow and a retention schedule before real use. Confirm provider contracts, international transfers and applicable legal requirements with your privacy adviser.

## Rules and provenance

- PostgreSQL tables are initialised by transformation.sql after Hibernate. Seed inserts preserve changes. Update transformation_item in PostgreSQL to confirm the illustrative station inventory and fees. Switch active off to withdraw a row. Older snapshots are revalidated on export against current data. Archive delivered PDFs separately if you need exact historical copies.
- The offer tool limits choices by declared commitment and interest. A 12-month conversion credits the assessment toward the annual fee and includes one flexible 30-minute review. Extra review prices are pending. The one-to-one running price follows the contract. No enrolment fees, deposits or instalments are calculated.
- The local template is a workflow aid. The Koog run has read-only tools, a 15-iteration cap and a 95-second deadline. Handbook lookup ranks active transformation_guide passages by keyword overlap. Replace the sample passages with approved internal guidance. The contracts inform commercial data only. Tool results are checked for required calls, and structured IDs and bounds are checked again before save and export. Prose is untrusted and requires trainer review.
- Sources in the UI and PDF are general reading for strength, energy balance, protein and sleep. They do not substantiate every generated sentence. The example starting adjustments of -10% for fat loss, -5% for recomposition and +5% for muscle gain, the 30% fat allocation, progression, tracking and review timing are editable initial assumptions. Daily energy is recalculated from gram targets. The numeric limits are input checks, not medical screening. Use professional judgement.

## Tests

With Java 25 and Docker running, execute `./mvnw -B -ntp -Ddocker.compose.skip=true clean verify` from the repository root. The Spring HTTP tests use a temporary PostgreSQL 16 instance through Testcontainers. Without Docker, set `PLAN_TEST_DATABASE` to a JDBC URL with credentials for an **empty, disposable PostgreSQL database**. Schema and test data remain there after the run.

From `staff_console` with Node 24, run the following commands.

```sh
npm ci
npm run test:csv
npm test
npm run build
npx playwright install --with-deps chromium
npm run test:e2e
```

The last command builds an isolated Compose stack on localhost ports 14200 and 18081 and removes it on exit. For repeated browser runs, start it once with `docker compose -f ../compose.e2e.yml up --build -d`, run `npm run e2e` after the catalogue is available and finish with `docker compose -f ../compose.e2e.yml down -v`. Each scenario registers a unique member. The tests use the local planner and supply a fixed machine suggestion in the trainer decision scenario. No provider key or customer files are needed.
