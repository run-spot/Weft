# Benchmarking and evidence collection

The benchmark answers a different question from the checklist: not "what must exist" but "what do apps
in this market actually do, and what should we copy or refuse". It is the cheapest way to find the
sections that a statute does not mention and the anti-patterns nobody writes down.

Read this after Step 1, before writing the register, because a benchmark finding often reveals an
obligation the checklist row did not make obvious (a competitor's help page shows a cancellation path
that the act requires and the app had no section for).

## The set: eight apps, four slots

| Slot | How many | Why it is in the set |
| --- | --- | --- |
| Direct competitors | 2 | Same job for the same user; their section order is the market's default |
| Adjacent products | 2 | A different job with the same mechanic (a booking flow, a subscription card, a permission) |
| Category leaders | 2 | The pattern the user has already seen elsewhere; useful for expectation |
| Anti-patterns | 2 | Shipped products with the defect you must not copy (buried cancel, drip price, consent bundled) |

Rules for choosing:

- **Not all leaders.** Leaders are survivor-biased: their section order is a result, not a cause. The
  anti-pattern slot is what lets the brief recommend a removal.
- **At least one app that is not a Korean category leader.** A foreign or a small product shows which
  conventions are legal floors and which are local habit.
- **Choose apps whose flows you can actually see.** A competitor behind a business-registration wall is
  a poor benchmark slot; record `not_observable` and pick another.

## Route 1 — Store listing (screenshots, description, update date)

What it gives: the app's own crops of its main screens, its category, its rating, its last update, and
its declared permissions and data-safety summary.

How to read it:

- Open `play.google.com/store/apps/details?id=<package>&hl=ko&gl=KR` with a Korean `Accept-Language`
  header, so the screenshots are the Korean ones.
- Take the screenshot image URLs from the page's `alt="screenshot n/m"` attributes and open the
  originals (the `=w1080` variant), not the thumbnails.
- Count **unique** frames, not files: apps republish the same screen many times across device sizes
  and campaigns.
- Record the listing's `updated on` date: a screenshot set older than the current major release may
  show a flow that no longer exists.

What it cannot establish:

- Only success states. No pre-login, no empty, loading, error, or onboarding screen, and the bottom
  bar is usually cropped above the system bar.
- No interaction: a sheet that opens on tap is invisible.
- Nothing about copy the app does not choose to show.

So: **a missing element is `unverified_in_store_screenshots`, never a negative finding.** The screen
skill made this exact distinction from its own pass — 84 Korean store screenshots across 10 apps showed
no bottom fixed full-width CTA bar and no modal filter sheet, and both were recorded as gaps in the
evidence rather than as patterns that do not exist in Korea.

## Route 2 — Reviews

What it gives: the failure modes users actually hit, in their own words, with a version and a date
attached. The best single source for the escape-hatch requirement (what happens when a payment fails,
a permission is refused, a delivery is late).

How to read it:

- Sort by **newest**, and filter to the current major version, so the complaint is about the shipped
  product.
- Read the one- and two-star reviews first and cluster them into themes; a theme is a hypothesis, and
  the count is its weight, not its proof.
- Quote with the app version and the review date in the evidence log: "10 reviews between 2026-10 and
  2026-12 on version 5.x report the cancel button disappearing after the trial ends".
- Use five-star reviews for the vocabulary users use about the job ("I just want to know when it
  arrives"), not for validation of the design.

What it cannot establish:

- Whether a reported behaviour is a bug, a policy, or a deliberate dark pattern.
- Whether it affects many users: review volume tracks rating prompts, not usage.
- Anything about a screen you cannot see: a review is `E6`, a hypothesis that opens a question.

## Route 3 — The competitor's own documents

What it gives: the legal face of the product — terms, privacy policy, help centre, refund and
cancellation policy, notice board, and the store page's subscription terms. This is where a competitor
has already done the reading you are about to do, and where their compliance defects are visible.

Read for these five things in this order:

1. **The cancellation path.** Find the exact route they publish (settings → subscription → cancel, or a
   web form, or a phone number). A path that exists only as a phone number is a finding, and in Korea a
   likely defect.
2. **The price display.** Whether the first price screen shows the total, what is excluded, and how the
   recurring charge is written.
3. **The consent copy.** Whether required and optional items are separated, whether optional ones start
   checked, and whether the policy is reachable before agreeing.
4. **The account-deletion route.** Whether it is in-app or a web form, and what the policy says about
   retention after deletion.
5. **The dispute path.** A phone and an email, or only a chatbot.

Absence is a finding. A competitor with no published cancellation route has told you something about
the market, and nothing about what is allowed. Their shipped behaviour is `E4`: it shows what a product
does, not what the instrument requires.

## Route 4 — UI archives

An archive of shipped screens (for Korea, uibowl is the one the screen skill already uses) gives three
things a store listing cannot:

- **Pattern counts per category**, which separate a convention from one app's taste.
- **Screens the product does not advertise**, because the archive captures many screens per service.
- **History**: a date selector shows how a screen changed, so a pattern's direction can be read rather
  than guessed.

Treat an archive entry as `E5`: a curator's reading of a shipped screen. Counts change daily and a
free tier shows only the latest few screens per filter, so cite the count with the date you saw it.

## Route 5 — Regulator and industry guidance

When a checklist row is `moving`, the regulator's own explanation is often clearer than the article: a
ministry press release that explains a new duty, a model contract, a handbook, a Q&A. It is `E2`, and
it usually names the article it interprets — quote both.

The sources that carried the most weight for the Korean rows are listed in
[sources.md](sources.md); start there before searching again, and add what you read.

## Capture protocol

Every claim that will appear in the brief keeps its raw source, so a later reader can check the claim
without redoing the research.

```
raw/YYYY-MM-DD/
  index.md                       # one row per capture: url, grade, read at, establishes, limit
  store/<app-slug>/              # listing text, screenshot images as downloaded
  terms/<app-slug>/              # the pages read, saved as text or PDF
  reviews/<app-slug>/            # the cluster notes with version and date range
  archive/<service>/             # the archive pages opened
  law/<instrument>-<article>.txt # the article text, with the enforcement line copied
```

Rules:

- **Copy the enforcement line with the article.** An article without its date is not evidence.
- **Never paraphrase a statute into the register without the article number beside it.**
- **Keep the original file for anything you describe.** If it is an image, keep the image; if it is a
  price, keep the screenshot that shows it.
- **Record what you could not see.** `not_observable` on a login wall is a legitimate entry and stops
  the next reader from trying again.
- **The index is the log.** If a claim is not in `index.md`, it does not go into the brief.

## Time boxes

A per-domain pass, one working session:

| Minutes | Work |
| --- | --- |
| 10 | Frame the six fields; pick the tuple; list the checklist rows to read |
| 20 | Read the `E1` articles for the tuple, copy the enforcement lines |
| 20 | Two direct competitors: store screenshots and the terms/help pages |
| 15 | Reviews cluster for one competitor; note the escape-hatch complaints |
| 10 | Archive pass for the section shapes you are unsure about |
| 15 | Fill the register and the section map; write the unverified list |

If the box runs out, the brief says which row was not read. That sentence is worth more than a
confident guess.

## Biases and traps

- **Region.** The Korean store listing differs from the global one in screenshots and price copy. Always
  `hl=ko&gl=KR`, and say so in the log.
- **Currency and units.** A won amount with a space and one without appear in the same market; record
  what you saw, and let the design spec decide the convention.
- **Survivorship.** A removed or failed app never appears in a benchmark set. The anti-pattern slot
  partially compensates.
- **Recency.** A screenshot from last year may show a flow that has since changed; the listing's update
  date is the boundary.
- **Rating.** A 4.8 rating is a marketing outcome, not a design quality measure.
- **Compliance by example.** "The leader does it" is not a defence; where a leader diverges from the
  instrument, the divergence is the finding.
- **Single curator.** An archive description is one person's reading of a screen; two claims from the
  same page are not independent.

## The output: the benchmark table

Six columns, one row per app, in the brief:

| App | Slot | What we took | What we rejected | Why | Grade |
| --- | --- | --- | --- | --- | --- |
| example: a subscription commerce leader | direct | the subscription card placement above the fold in settings | the trial-to-paid reminder that fires only by push | their reminder arrives after the charge; the act wants consent before it | `E4` + `E1` |
| example: a mapping app | adjacent | permission requested at the map, not at launch | a full-screen pre-permission wall | the wall explains nothing the OS dialog does not | `E5` |

A row with nothing in "rejected" means the app was not read critically enough to be in the set.
