---
name: weft-product-research
description: "Research a Korean-market app's domain before its screens exist: frame the app in six fields, classify the domain tuple, read the statutes, regulator guidance, and platform policies that actually apply (electronic commerce, privacy, location, games, health, mobility), benchmark competitors through store listings, reviews, archives, and official terms at a stated evidence grade, then turn every finding into an obligation register and map each obligation onto a named screen section before weft-korean-ui chooses the structure. Use when an app idea arrives, when the user asks what the app must include or what is legally required, when a new domain or market is entered, or before a screen prescription is written."
---

# Weft Product Research

A research skill that runs **before** the screen prescription. The input is an app idea or a brief;
the output is a **research brief**: a research frame, a domain tuple, an obligation register, a
section map, an evidence log, and the list of what remains unverified. That brief is the input to
[`../weft-korean-ui/SKILL.md`](../weft-korean-ui/SKILL.md), which decides the home archetype, the
overlay, the first-run gates, and the component stack.

Read this file, then the reference the current step names. The references carry the domain tables
and the templates; this file carries the order of work and the rules that cannot be skipped.

**Copy in this file is English.** Tracked text in this repository must be English, so no example here
quotes Korean copy; a brief written for a Korean user is written in Korean, and the Korean rendering
rules live in [`../weft-korean-ui/references/korean-text-annotated-string.md`](../weft-korean-ui/references/korean-text-annotated-string.md).

## What this skill owns, and what it links

- **Project shape, backend, dependency policy** — [`../weft-architect/SKILL.md`](../weft-architect/SKILL.md).
  A research finding may change the shape (a payment obligation pushes toward a server), and it says
  so; it does not pick the profile.
- **Screen structure, home archetype, CTA, overlays, first-run gates, Korean text** —
  [`../weft-korean-ui/SKILL.md`](../weft-korean-ui/SKILL.md).
- **How a composable is written** — [`../weft-ui/SKILL.md`](../weft-ui/SKILL.md); **tokens** —
  [`../weft-design-spec/SKILL.md`](../weft-design-spec/SKILL.md).

What this skill does own, and what no other skill decides:

1. **Which instruments apply** to an app idea, read at their source on a recorded date, not recalled
   from memory (Step 1).
2. **How strong each claim is** — the evidence grade and the limit of each source (Step 2).
3. **The obligation register**: one row per testable obligation, with its instrument and article, the
   verb and object it forces on a screen, and its volatility class (Step 3).
4. **The section map**: which screen section carries which obligation, in which order, and which
   obligations are deliberately out of scope this round (Step 4).
5. **The boundary to the screen skill**: research names *what must exist and why*; the prescription
   names *where it sits and which component draws it* (Step 5).

**Standing limit.** This skill records what an instrument says and what a product must therefore do.
It does not resolve a contested legal reading and it is not legal advice. Where the reading is
genuinely contested, or the fact pattern is unusual (cross-border delivery, minors, medical claims,
lending), the brief names the question, the instrument, and the counsel step instead of picking an
answer.

## The one rule: research is aimed at a decision

Every finding in the brief must be able to change a section. If it cannot, it goes into an appendix
or is dropped, not softened into the prose. Two questions decide whether to keep researching:

- **Would this finding add, move, or remove a section?** If no, stop.
- **Is the claim load-bearing?** A cancellation right is load-bearing; a competitor's brand colour is
  not.

A domain pass is a bounded effort, not an exhaustive one: roughly one working session per domain,
split as the time boxes in
[references/benchmarking-method.md](references/benchmarking-method.md) suggest. When the budget runs
out, the brief lists what was not read rather than implying it was checked.

## Step 0 — Frame the app in six fields

Fill these six before opening any statute. Each one selects an instrument family and a section that
must exist whether or not the user asked for it.

| # | Field | Question | What it decides |
| --- | --- | --- | --- |
| 1 | Artifact | What does the user finish with — a purchase, a booking, a record, a post, a diagnosis, nothing? | Whether a receipt/history section and its retention duties exist |
| 2 | Money | Does money move, in which direction, once or repeatedly, and who holds it before settlement? | Commerce, payment, and recurring-charge obligations; whether a server is mandatory |
| 3 | Data | Which personal data is collected, which is sensitive, and at which moment? | Privacy obligations and the consent/data sections |
| 4 | Device surfaces | Which hardware or OS surfaces does it touch — location, camera, photos, contacts, notifications, Bluetooth, health? | Just-in-time permission sections and the fallback when a permission is refused |
| 5 | Other people | Who else is in the room — sellers, drivers, clinics, advertisers, other users reading a post? | Third-party disclosure, moderation, and per-notification duties |
| 6 | Youngest plausible user | Who is the youngest person who could legitimately use this? | Age gate, guardian consent, and the store's age-rating path |

Field 6 is the one teams skip and later pay for: an app that is not *for* children can still be
*used* by them, and a store listing that attracts them needs the gate before the first account, not
in settings afterwards.

## Step 1 — Classify the domain tuple, then load the obligation set

A domain is not a label; it is a tuple, and the union of obligations applies:

**(product model) × (money flow) × (regulated data) × (regulated activity) × (age band)**

| Product model | Typically pulls in | Section it forces by default |
| --- | --- | --- |
| Goods or digital content sold in app | Consumer protection, store payments policy, records | Price block, order detail, withdrawal/refund entry |
| Recurring subscription | Recurring-charge disclosure, easy cancellation | Subscription card, manage/cancel section, pre-charge notice |
| Stored value, transfer, lending, investment | Electronic finance, capital markets, AML | Limits and verification sections, statement/history, dispute path |
| Location-based service | Location information act, business reporting | JIT location permission, manual address fallback, location policy |
| Game with paid random items | Game industry act probability disclosure | Probability disclosure at the purchase screen |
| User-generated content or chat | Privacy, network act, store UGC policy | Report/block, moderation state, community settings |
| Health, wellness, or medical support | Medical devices and digital health rules, advertising rules | Claim disclaimer, data consent, measurement limitation |
| Transport or delivery marketplace | Passenger transport act or courier rules, location act | Fare estimate, driver/vehicle identity, trip record, safety path |
| Productivity or utility with accounts | Privacy, store account-deletion policy | Account section with deletion, export, and retention note |

The per-domain checklist — the instrument, the article, what it forces in the product, the default
section, and the volatility class — is
[references/domain-policy-checklist.md](references/domain-policy-checklist.md). Read the rows for
every tuple element the app hits; do not read only the row that matches the app's marketing label.

### Read the enforcement line, not just the article

Every statute page at `law.go.kr` opens with an enforcement-date line, and that line is where research
goes wrong. Three states matter:

| State | What to record | Why it matters |
| --- | --- | --- |
| `in_force` | The version and its enforcement date as read | The current default |
| `amended_later` | The article in force today *and* the amended text with its future date | A screen built on the old text has a dated expiry |
| `announced_not_effective` | The announcement and its effective date | A "we will add it later" becomes a dated backlog row, not a surprise |

The version read on a date is a fact: record `instrument + article + enforcement date + date read`.
Two worked examples of why this matters, both read 2026-12-09: the Personal Information Protection
Act in force is the partial amendment promulgated 2026-03-10 and enforced 2026-09-11, so an older
copy of the article is a stale source; the Act on Consumer Protection in Electronic Commerce in force
is the amendment promulgated 2026-01-20 and enforced 2026-07-21, on top of the dark-pattern amendment
that took effect 2025-02-14.

### Volatility class

Each register row carries one:

- **`settled`** — a long-standing rule whose reading is stable (the seven-day withdrawal period).
  Re-read yearly.
- **`moving`** — recently amended or with a scheduled phase-in (digital health product certification
  from 2026-01-24). Re-read at each release, and re-read before any release that touches the area.
- **`churning`** — platform policy, where the platform changes terms on its own schedule (store
  data-safety forms, account deletion, in-app purchase rules). Re-read at each store submission.

A `moving` or `churning` row without a `read on` date is not usable evidence and does not go into the
brief.

## Step 2 — Collect evidence at a grade

Every claim in the brief carries one grade and one source. The grades decide what the claim may be
used for:

| Grade | Source | May decide | Limit |
| --- | --- | --- | --- |
| `E1` `statute_text` | The article itself at `law.go.kr`, enforcement line included | An obligation, a period, a consent rule | Says nothing about screen order; needs a reading |
| `E2` `regulator_guidance` | A ministry or regulator's release, guideline, handbook, or model terms | How a rule is applied and what a reviewer expects | Guidance is not the statute; quote the article it interprets |
| `E3` `platform_policy` | The store's policy or review guideline page, read on the date | A gate that exists only because of the store (account deletion, data safety, payments) | Changes without notice; re-read before submission |
| `E4` `first_party_product` | A competitor's own terms, help centre, refund policy, feature page, legal notice | What a shipped product actually does | Their copy is not a legal standard, and may be non-compliant |
| `E5` `observed_screen` | A store screenshot, an archive screenshot, a recording of a flow | Layout, placement, density, disclosure shape | Marketing crops: success states only, no pre-login, no empty/error; a missing element is `unverified`, never absent |
| `E6` `community` | Store reviews, forum posts, blog posts, commentary | A hypothesis worth checking | Never decides a section alone; it opens a question |

Rules that keep the brief honest:

- **One claim, one source, one date.** "PRIVACY-03, Personal Information Protection Act Art. 22(1),
  read 2026-12-09" — not "Korean privacy law requires separate consent".
- **Never grade up.** A regulator's summary of a statute is E2 even when it sounds like the statute.
- **An E5 absence is `unverified`, never a negative.** The same discipline the screen skill applies to
  its store pass: 84 Korean store screenshots showed no app with a bottom fixed full-width CTA bar,
  and that is a gap in the evidence, not proof the pattern is unused.
- **A competitor's compliance is not a defence.** The benchmark records what is shipped; the register
  records what the instrument requires. Where they differ, the divergence is a finding.

The benchmark set, the store and review routes, the archive route, the capture protocol, and the
sampling biases are in
[references/benchmarking-method.md](references/benchmarking-method.md). Keep it to a set you can
actually read: eight apps — two direct competitors, two adjacent, two category leaders, two
anti-patterns — beats forty skimmed.

## Step 3 — Write the obligation register

The register is the deliverable's spine. One row per testable claim. A row without a source is
deleted, not softened.

| Column | Content |
| --- | --- |
| `id` | `DOMAIN-NN`, stable across revisions |
| `trigger` | The condition that makes it apply ("the app charges on a schedule") |
| `obligation` | What must be true, in one sentence |
| `instrument` | Statute or policy, with the article; or `product_choice` when no instrument applies |
| `grade` | `E1`–`E6` |
| `forces_on_screen` | Verb + object ("show the total before the CTA", "obtain consent before collection") |
| `volatility` | `settled` / `moving` / `churning` |
| `read_on` | The date the source was read |
| `status` | `in_scope`, `deferred`, or `out_of_scope` with a one-line reason |

Two rows, to show the shape:

| id | trigger | obligation | instrument | grade | forces_on_screen | volatility | read_on |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `COMMERCE-07` | The app sells a recurring product | Before an increase or a free-to-paid conversion, obtain the customer's consent within 30 days and state how to cancel it | Act on Consumer Protection in Electronic Commerce Art. 13(6); Enforcement Decree Art. 20-2 | `E1`+`E2` | show the new amount and the consent action before the charge; show the cancel path in the same section | `moving` | 2026-12-09 |
| `LOCATION-02` | The app shows nearby results | Collect personal location only after consent, state the purpose and retention, and offer withdrawal plus a temporary stop | Act on the Protection and Use of Location Information Art. 15(1), Art. 19(1), Art. 24 | `E1` | request at the feature that needs it; provide a manual area fallback; expose withdrawal in settings | `settled` | 2026-12-09 |

Register discipline:

- **`product_choice` is a legitimate instrument.** Many rows have no statute ("show the delivery
  window before payment"). Name it, so a later reader can tell a legal floor from a product opinion.
- **One row, one test.** If a tester cannot say "pass" or "fail" to the row, split it.
- **Write the duty, not the screen.** "Obtain consent before collection" is a duty; "a bottom sheet
  with two buttons" is a screen decision and belongs to Step 4.
- **Keep the failed checks.** A row whose obligation you expected and did not find in the instrument
  is worth a line: it stops the next reader from repeating the search.

## Step 4 — Map obligations to sections

A **section** is a named slot on one screen that owns exactly one decision or one set of obligations —
a step, a block, a bar, a sheet, a row action, a settings entry. It is not a component (that is
`weft-korean-ui`'s decision) and not a route (that is the navigation frame). The section map says
*where in the flow an obligation is paid*, and the order is part of the answer.

The mapping matrix — obligation class to default section, with alternatives, the escape hatch, and
the anti-pattern each row is usually shipped as — is
[references/section-architecture-mapping.md](references/section-architecture-mapping.md). Four rules
from it decide most maps:

1. **The section sits before the moment it protects.** The total before the CTA, the consent before
   the collection, the cancellation path before the charge, the disclosure before the purchase, the
   account-deletion entry before the user has to ask support. A section that arrives after the effect
   is decoration.
2. **One section, one new obligation.** A section that carries a price, a consent, and a policy link
   is three sections wearing one layout. Split by decision, then group by screen.
3. **Optional never blocks required.** The legal-consent step is separate and mandatory; every
   optional consent (marketing, analytics, third-party sharing) starts unchecked and refuses to block
   the service. A single "agree to all" checkbox is a defect, not a shortcut.
4. **Every obligation has an escape hatch.** Refusing a permission, declining an optional consent,
   reaching a region where a feature is unavailable, losing the network mid-payment: the section that
   owns the obligation also owns what happens next. A permission refusal needs a fallback the user can
   still use, or the app has made itself unusable without saying so.

Then run two checks over the map:

- **Orphan check.** An `in_scope` obligation with no section is a build blocker; either it gets a
  section or the status changes with a reason. No exceptions, no "handled in code".
- **Decoration check.** A section with no obligation is either retention work (say so, and keep it) or
  noise (cut it). This is where the anti-pattern benchmark earns its keep.

The coverage table is the map's machine-readable form: `obligation id | section id | screen | what
appears | escape hatch | status`.

## Step 5 — Hand off to `weft-korean-ui`

The research brief stops at the section boundary. The screen skill takes over at the archetype.

| Decision | Research | `weft-korean-ui` |
| --- | --- | --- |
| Which obligations exist | Owns | Consumes as fixed input |
| Where an obligation is paid, in which order | Owns the section and its position | Places the section in the navigation frame |
| Home archetype A–F | Supplies the entry decision and the obligations attached to it | Owns the choice and its reason |
| CTA, overlay, sheet vs dialog vs dialog-vs-route | Supplies the disclosure and the escape hatch | Owns the component decision |
| First-run steps and their conditions | Supplies the mandatory/optional split | Owns `required_conds`, `skip_conds`, `JIT_perm_coachmark_timing` |
| Component and token | Does not decide | `weft-ui` / `weft-design-spec` |

Three worked handoffs, to show the seam: a `DISCLOSE` amount section becomes one `WeftAnnotatedText`
sentence carrying `WeftTextRole.Amount` (never a `Row` of separate texts, and never a hand-typed
currency symbol in a composable); a coachmark that must sit over a map becomes `WeftPersistentSheet`;
a `COMMIT` action becomes `WeftButton` whose label names the outcome. The research names the section
and the number it must show; the prescription names the component and the token.

Two handoff rules:

- **Do not pre-empt the archetype.** A research finding may argue for a section; it never argues for a
  home layout. "The cancellation path must be reachable in two taps" is research; "therefore a hub
  home" is not.
- **Do not let the prescription invent an obligation.** If the prescription adds a consent screen the
  register does not have, the register was incomplete — go back to Step 1, do not patch the
  prescription.

## Step 6 — Validate before answering

- [ ] All six frame fields are filled, and field 6 (youngest plausible user) has a named answer.
- [ ] The domain is written as a tuple, and every tuple element's checklist rows were read.
- [ ] Every `E1` row carries an enforcement date and a review date (`read_on`); no claim rests on memory.
- [ ] Every `moving` or `churning` row has a re-read trigger (next release, next store submission).
- [ ] Every obligation is one testable sentence with an instrument and an article, or marked
      `product_choice`.
- [ ] Every `in_scope` obligation appears in the section map; every section names its obligations.
- [ ] The mandatory/optional consent split is explicit, and no optional consent blocks the service.
- [ ] Every permission, consent, and payment section names its escape hatch.
- [ ] The benchmark table says what was taken *and* what was rejected, with the reason.
- [ ] The unverified list is non-empty and each item names what would settle it (a page to read, a
      test to run, a question for counsel).
- [ ] The out-of-scope list is non-empty and each item has a one-line reason.

An empty "unverified" list means the research stopped early, not that the domain is settled.

## Output — the research brief

Eight sections, always in the same order, written in the user's language (Korean when the user is
Korean) so two app ideas can be compared line by line:

```
1. Frame            — the app in one line, plus the six fields
2. Domain tuple     — the tuple, and the instruments in play with enforcement dates
3. Obligation register — the table from Step 3
4. Section map      — sections in flow order, each with its obligations, escape hatch, status
5. Evidence log     — source, grade, read date, what it establishes, its limit
6. Benchmark        — app, what we took, what we rejected, why
7. Unverified       — what is not established, and what would establish it
8. Out of scope     — what this round does not build, and why
```

A filled template with a worked subscription-commerce example, the coverage table, and three short
worked domains is in
[references/research-brief-template.md](references/research-brief-template.md).

Keep the brief to the length of the decisions in it. A brief that reads like a legal memo has stopped
being useful to the person who has to build the screens.

## Sources

Per-claim URLs, the grade of each, the date read, and what each source does *not* establish:
[references/sources.md](references/sources.md). Cite the instrument and the article when a reading is
challenged; do not cite this skill file to the user as evidence.
