# Mapping research onto screen sections

This is the file that turns obligations into a screen plan. It is the step the user was asking for
when they said the research has to come first, because the research is what makes the layout a
decision instead of a taste.

## What a section is

A **section** is a named slot that owns exactly one decision or one set of obligations. It is drawn on
one screen and it can be reasoned about on its own:

- a step in a flow (`SECTION-GATE-02 age check`),
- a block on a screen (`SECTION-PRICE-01 total and renewal terms`),
- a bar that persists (`SECTION-STATE-03 offline`),
- a sheet that opens from a control (`SECTION-CANCEL-01 cancel confirmation`),
- an entry in settings (`SECTION-ACCOUNT-02 deletion`).

It is **not** a component: "a bottom sheet" is how `weft-korean-ui` draws a section, not what the
section is. It is **not** a route: the navigation frame decides whether a section is a page or a layer.
And it is **not** a feature: "the profile feature" is several sections if it carries a photo, a name,
and a deletion.

Every section has:

| Field | Content |
| --- | --- |
| `id` | `SECTION-<FAMILY>-NN` |
| `name` | What the user would call it |
| `owner screen` | The screen it lives on |
| `obligations` | The register ids it pays |
| `what appears` | The copy, number, or control the obligation requires |
| `escape hatch` | What the user can do instead, or what happens when the condition fails |
| `status` | `in_scope`, `deferred`, `out_of_scope` |

## The section families

Ten families cover the Korean consumer apps the checklist produces. A family is a shape, not a
component; the prescription chooses the component for it.

| Family | Shape | Owns |
| --- | --- | --- |
| `GATE` | A step the user cannot pass without an answer | Age, identity, legal consent, forced update |
| `CONSENT` | A separable choice, revisitable later | Optional marketing, analytics, third-party sharing, location beyond the core purpose |
| `DISCLOSE` | A block that states a fact before a decision | Total price, fees, renewal terms, probability, measurement limit, ad label |
| `COMMIT` | The action that spends money or starts an obligation | Pay, subscribe, order, book, request a trip |
| `CANCEL` | The route out of an obligation | Withdraw an order, cancel a subscription, delete an account |
| `STATE` | A condition that persists until it changes | Pending, failed, offline, restricted, "minimum not reached" |
| `STATUS` | Progress of something already committed | Delivery, refund, review, moderation, trip |
| `IDENTITY` | Who the other party is | Driver, seller, clinic, host, business operator |
| `RECORD` | What happened, provable later | Receipt, order history, statement, trip log, export |
| `HELP` | A reachable human and a dispute path | Contact, FAQ, complaint, escalation |

Accessibility, empty states, and error copy are not families: they are properties every section must
have, and they are checked on each row rather than mapped as a section.

## The mapping matrix

For each obligation class, the default section, where it sits, what it must carry, and the anti-pattern
it is usually shipped as.

| Obligation class | Default section | Sits | Must carry | Escape hatch | Common anti-pattern |
| --- | --- | --- | --- | --- | --- |
| Age eligibility / guardian consent | `GATE` before the first account | Before any collection and before the first paid action | The age question, the guardian step where required, and a readable explanation | Exit to a limited mode that collects nothing | Age asked after the account exists, or only in settings |
| Required legal consent | `GATE` legal-consent step | Before collection; before the home on a first run | Required items separated, each policy openable, one explicit agree action | Refusing ends the flow with a clear reason (required consent may block) | "Agree to all" as one checkbox; policy behind a dead link |
| Optional consent | `CONSENT`, plus a settings revisit | Same step or later, never bundled | Unchecked default, a per-item toggle, no service penalty | Decline and continue; re-ask only on a version change | Pre-checked; declining disables the app |
| Data collection disclosure | `DISCLOSE` + JIT coachmark | At the feature that needs the data, not at launch | Purpose, item, retention, and the app's own sentence before the OS dialog | Manual entry, or the feature marked unavailable | A wall of text at first launch nobody reads |
| Total price and fees | `DISCLOSE` price block | On the first screen where a price appears and again at `COMMIT` | The total, any excluded item and its reason, and the per-period amount for a subscription | A breakdown view, not a different total | Drip pricing; a "from" price; fees revealed at payment |
| Recurring charge terms | `DISCLOSE` subscription card + pre-charge notice | On the subscription screen and before each charge that changes | Next charge date and amount, how to cancel, and the new amount before an increase | Cancel from the same card | Renewal in the terms only; reminder after the charge |
| Withdrawal / refund right | `CANCEL` in the order detail | Reachable from the order and from help | The period, the conditions, and a working in-app route | A dispute route when the period has passed | Cancel by phone only; a hidden form; a chatbot loop |
| Subscription cancellation | `CANCEL` manage section | In the account area and linked from the subscription card | The current period's end, the effect on access, and the confirmation | Pause or downgrade where the product offers it | Retention interstitial between the tap and the cancel |
| Account deletion | `CANCEL` account section + web resource | In settings, findable without search | What is deleted, what is retained and why, and a completion confirmation | Export before deletion | Deactivate-only; email request; a link that 404s |
| Location permission | `CONSENT` at the feature | At the map or the "near me" action | The purpose in one sentence, then the OS dialog, plus a manual fallback | Manual area or district entry | Permission at launch, before any feature is visible |
| Camera, photos, contacts, notifications | `CONSENT` at the feature | At first use of that feature | The reason and the result of granting | Manual entry, file picker, in-app inbox | Prompt at launch; a fake system dialog |
| Random item probability | `DISCLOSE` at the purchase screen | On the purchase, view, or use screen | Item type, percentage per outcome, limited count or period, advance notice of change | A link to the full searchable table | Probability only on the website; an image instead of text |
| Health claim / measurement limit | `DISCLOSE` at the result and the claim | Beside the number and on the marketing surface | What was measured, the device's limit, and that it is not a diagnosis | A note on when to see a clinician | A diagnosis-shaped result with a footnote |
| Driver / seller / operator identity | `IDENTITY` in the trip or order card | Before the commitment completes | Name, plate or business identity, and a safety or contact path | Report and block, with a state | Identity only in the receipt |
| Ad or paid placement | `DISCLOSE` label on the surface | On the unit itself | A visible label and the relationship that paid for it | A way to hide or report | An ad drawn as an organic row |
| Delivery / refund / moderation status | `STATUS` in the record | In the order or content detail | The current state, the next state, and when it will change | A help path for a stalled state | A spinner that never resolves; a status only by push |
| Records and receipts | `RECORD` history | From the account and the confirmation | Order, payment, withdrawal, and the terms in force at the time | Export or share | A receipt that exists only in an email |
| Reachable support and disputes | `HELP` | In settings and in every dead end | Phone, email, hours, and the escalation step | A ticket with a visible state | A chatbot with no exit |

## The order rule

The flow spine is:

**entry → gate → decision → commitment → result → state/record → settings/help**

An obligation must be paid **at or before the moment it protects**. The five places this is usually
broken:

1. **Consent after collection.** The coachmark appears when the user taps "near me", not after the
   first location fix has already been sent.
2. **Total after commitment.** The delivery fee appears on the payment screen, after the user has
   decided. The first price screen must carry the total or name the exclusion and the reason.
3. **Renewal after the charge.** The "your plan renewed" notice that arrives on the charge date is not
   consent to the increase; the consent step belongs 30 days before it.
4. **Cancellation behind support.** The cancel route that exists only as a phone number is reachable in
   a legal sense and not in a user's sense; the screen section is the route.
5. **Deletion behind a form.** The in-app entry and the web resource are two surfaces of one
   obligation; one of them missing is the whole obligation missing.

## Density: one new obligation per section

A section that carries a price, a consent, and a policy link is three sections sharing a layout, and
each one will be under-designed. Split by decision first, then group by screen:

- The price block states the number.
- The consent line takes the choice.
- The policy link opens the text.

That is one screen with three sections, not one section with three duties. The difference shows up in
review: a section with one obligation can be checked by one test.

## Mandatory and optional never share a control

The required/optional split is a property of the `GATE` and `CONSENT` families, and it is the most
common defect in Korean onboarding:

- Required items: each opens its document, a single agree action covers them.
- Optional items: separate, unchecked by default, each with its own toggle, and refusing them leaves
  the service fully usable.
- "Agree to all" may exist as a convenience **only** if it still leaves the optional items separately
  visible and individually reversible, and the required set is not hidden behind it.

## The coverage table

The map's checkable form. One row per `in_scope` obligation; a section with no obligation is a
separate line at the end with its reason.

| Obligation | Section | Screen | What appears | Escape hatch | Status |
| --- | --- | --- | --- | --- | --- |
| `COMMERCE-03` total on first price screen | `SECTION-DISCLOSE-01` | product detail | item price + delivery + total, excluded item and reason | fee breakdown sheet | `in_scope` |
| `COMMERCE-07` renewal consent 30 days before | `SECTION-DISCLOSE-02` | pre-charge notice | old and new amount, consent action, cancel path | cancel | `in_scope` |
| `COMMERCE-09` withdrawal in 7 days | `SECTION-CANCEL-01` | order detail | period, conditions, withdrawal action | dispute path | `in_scope` |
| `PRIVACY-04` optional marketing consent | `SECTION-CONSENT-02` | consent step | three toggles, all off | decline and continue | `in_scope` |
| `PRIVACY-06` under-14 guardian consent | `SECTION-GATE-01` | age gate | guardian step | exit with no collection | `deferred` — no minor path this round, gate still shows |
| — retention | `SECTION-RECORD-03` | receipt | retention period note | export | `in_scope` (product choice) |

## The two checks

**Orphan check.** Walk the register; every `in_scope` row must appear in the coverage table. A row with
no section is a build blocker: add the section, or change the status with a reason. "Handled in code"
is not a status.

**Decoration check.** Walk the sections; every section must name an obligation, a retention decision,
or a state requirement. A section with none is a candidate to cut — and cutting it is the cheapest
quality win a research pass produces, because unowned sections are where the layout grows without a
reason.

## Worked map: a subscription commerce app

The tuple: goods sold in app × recurring charge × delivery address × no location × adults only. Eleven
sections, in flow order:

| # | Section | Family | Obligations | Note |
| --- | --- | --- | --- | --- |
| 1 | Age and terms | `GATE` | PIPA age, required consent | One step, required consent only |
| 2 | Optional consent | `CONSENT` | marketing, analytics | Unchecked, reversible in settings |
| 3 | Product detail price block | `DISCLOSE` | total, delivery fee, per-period price | Total on the first screen with a price |
| 4 | Option sheet | `DISCLOSE` + choice | paid options unselected | No pre-selected paid option |
| 5 | Delivery address | `DISCLOSE` | address entry, change before commit | Editable until the order is placed |
| 6 | Payment review | `COMMIT` | mis-tap prevention, payment method | Confirm the amount before charging |
| 7 | Order result | `STATUS` + `RECORD` | order number, receipt, cancellation window | The withdrawal period starts here |
| 8 | Order detail | `CANCEL` + `STATUS` | withdrawal, refund status | Reachable from history and from help |
| 9 | Subscription card | `DISCLOSE` + `CANCEL` | next charge, amount, cancel | Above the fold in the account area |
| 10 | Pre-charge notice | `DISCLOSE` | new amount and consent, 30 days before | Only when the amount changes |
| 11 | Help and dispute | `HELP` | phone, email, dispute route | Linked from every dead end |

That map is what the screen prescription receives. The prescription then decides that the entry is a
feed or a hub, that the option sheet is a bottom sheet, that the pre-charge notice is a dialog, and
which `Weft*` component draws each row — decisions this file deliberately does not make.

## Handoff notes

When the map is done, give the prescription these four things and nothing more:

1. The section list in flow order, with families and obligations.
2. The obligations that are `deferred` or `out_of_scope`, with the reason.
3. The escape hatches, because they become screens the archive never shows.
4. The mandatory/optional split, because it becomes the first-run gate conditions.

Anything else belongs in the evidence log, where it can be checked without being mistaken for a design
instruction.
