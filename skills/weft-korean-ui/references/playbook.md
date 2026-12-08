# Playbook: app idea → screen and component stack

Use this after [home-architecture.md](home-architecture.md) chose an archetype. The output is the
ten-section prescription from SKILL.md Step 8. This file holds the procedure, the template, and seven
worked prescriptions to copy the shape from.

Prescriptions are written in the user's language in real use; the ones below are English so they can
live in this repository. Korean wording, particles, and units follow
[korean-text-annotated-string.md](korean-text-annotated-string.md).

## A. The first ten minutes with a new idea

1. **Write the one-line definition in the user's words**: who finishes what, and when. If it takes
   two sentences, the idea is two apps (or one app and a settings screen).
2. **Name the entry decision** (question 1). If the answer is "look around", the archetype is C or
   B; if it is "check", E; if it is "ask something", F.
3. **Count the jobs per session.** 1 → single surface; 2–5 → tabs; 6+ → hub with groups. Write the
   tab names as nouns the user would say, not as feature names.
4. **Decide where the secondary information lives**: behind a route (detail), behind a sheet (choice
   inside the current screen), or as a state bar (a condition that persists).
5. **Name the artifact** the session leaves (an order, a record, a card, a message). It decides the
   history screen and the share path.
6. **List the Korean mechanics** that force extra steps: identity verification, bank account or card
   registration, address search, notification consent, business registration details, electronic
   signature. Each one is a screen or a third-party hand-off, and each needs a reason line before it
   happens.
7. **Choose what is not built.** At least three items: usually sign-up/login (start with a
   device-local demo), payment (mock the sheet), notifications (in-app only), localisation.
8. **Only then** open the component matrices.

## B. The prescription template

```markdown
### 1. One-line definition
An app where <who> finishes <what> <when>.

### 2. Entry decision
The single decision the user makes at launch: <…>
The information it needs: <on screen / a list / a map / a conversation / past records>

### 3. Home archetype
<A–F> — because: <one sentence>. The alternative was <another archetype>, not chosen because <why>.

### 4. Navigation
Tabs (≤5): <names>. Root: <screen>. Back: <history|hierarchy policy>. Deep-link landing: <…>.

### 5. Screen inventory
| Screen | Purpose | Primary action | Scroll owner |
|---|---|---|---|
| Home | … | … | LazyColumn |
| … | | | |

### 6. First-run gates
| Step | required_conds | skip_conds | JIT_perm_coachmark_timing |
|---|---|---|---|
| Legal consent | consent_version_stale("<version>") | — | — |
| <optional step> | first_run, <field/condition> | returning_user, entry_deep_link(any) | — |
| <permission step> | first_run, permission_unrequested(<perm>) | permission_granted(<perm>), entry_deep_link(any) | on_first_action |

### 7. Component stack
| Screen | Weft components | Tokens | Notes (gap / policy change) |
|---|---|---|---|
| Home | WeftScaffold + LazyColumn(item = WeftCard) | spacing.lg, shapes.medium | … |

### 8. Text and number rules
Amount: one token, number bold, unit muted, tnum. Particle: from the rendered unit. Links:
LinkAnnotation.Clickable. Price direction: up red / down blue + sign.

### 9. States
Empty: <copy + action> / Loading: <skeleton target> / Error: <retry placement> / Offline: <state bar>.

### 10. Not building
<3 or more items>
```

## C. Worked prescriptions

### C1. Spending log ("where the card money went, in three seconds")

1. **Definition**: a salaried worker classifies spending right after a payment and at month end, and
   checks what is left to spend this month.
2. **Entry decision**: "how much is left this month / which category was this payment".
3. **Home**: **E (dashboard)** plus A for the quick-capture job. Because the reason to return is
   checking a state, and capture must finish in one tap from a notification or widget. Not C (feed) —
   there is no content to browse, only my own state.
4. **Navigation**: Home / History / Reports / Settings (4 tabs). Back is hierarchy. Deep link:
   receipt notification → that transaction's detail.
5. **Screens**: Home (remaining amount hero + this week's trend + last 5 items), History (period and
   category filters, date headers), Transaction detail (amount, merchant, category edit sheet),
   Reports (category table + bars), Quick capture (amount keypad).
6. **Stack**: Home = `WeftScaffold` + `LazyColumn` (`WeftCard` hero, `WeftText(caption)` trend, rows)
   + `WeftTextRole.Amount` (proposed) for amounts. Filters = chip row + inline period dropdown in the
   list header (composition), with `WeftBottomSheet` only for the category editor. Category edit =
   sheet; delete = `WeftDialog` + snackbar undo.
7. **Text**: `-12,340` with the sign and a negative colour, `+3.2%` month over month, particle chosen
   from the rendered unit (won vs count), no category links. The amount's `contentDescription` is
   "12,340 spent".
8. **States**: empty = "No records this month" + [Add the first payment]; loading = 3-row skeleton;
   error = retry inside the card; offline = top state bar + save locally and sync later.
9. **Not building**: bank integration (manual entry), multi-currency, family sharing, budget alerts.

### C2. Salon booking ("a place that can cut my hair at 6 today")

1. **Definition**: on the way home, a user checks today's open slots at nearby salons and books in
   under 30 seconds.
2. **Entry decision**: "which place can take me now, and when" — map and time are the decision.
3. **Home**: **D (map + persistent sheet)**. Because distance and time are both decision variables,
   and a list alone cannot show travel time. Not B (hub) — there is one job.
4. **Navigation**: Home (map) / My bookings / Regulars / My (4). Back: map → sheet state returns.
   Deep link: notification → booking detail.
5. **Screens**: Map + sheet (collapsed: chosen store summary, price, [Book]; half: 3 nearby stores;
   expanded: time slots), Store detail (photos, price, review summary), Time selection sheet,
   Booking confirmation (terms link + payment), Booking complete (add to calendar), My bookings
   (upcoming/past).
6. **Stack**: map is full-bleed (own module), sheet is the proposed `WeftPersistentSheet` or a
   temporary composition. Time slots = chip grid (composition); confirmation = `WeftDialog`
   (cancel/book 3:7); payment = full-screen route.
7. **Text**: `18:00`, `35,000` won, `1.2km`, particle chosen from the store noun's final consonant,
   deposit split into "amount charged" and "pay at the store" lines. Times are tabular.
8. **States**: empty (no stores nearby) = keep the map, sheet says "Try a wider radius" + [Widen to
   3km]; loading = 3-row skeleton inside the sheet; error = retry in the sheet header; offline = map
   cache + booking unavailable notice.
9. **Not building**: real-time chat, review writing, coupon issuing, an owner app.

### C3. Study / memorisation ("ten minutes a day, review before the exam")

1. **Definition**: a student spends ten minutes a day on only today's review cards and checks
   progress.
2. **Entry decision**: "what do I review today" → the system decides; the user only starts.
3. **Home**: **A (single-CTA)**. Because the decision is already made and only execution is left. Not
   E — doing comes before checking (progress appears on the completion screen).
4. **Navigation**: Home / Decks / Stats / Settings (4). Back is hierarchy. Deep link: notification →
   start today's session.
5. **Screens**: Home (today's card count + [Start 10 minutes]), Session (card → reveal answer → three
   rating buttons), Session complete (accuracy, streak, [Remind me tomorrow]), Deck list/detail, Stats
   (streak calendar, accuracy).
6. **Stack**: Home = `WeftScaffold` + large `WeftText(Headline)` + `WeftButton(fillMaxWidth)`.
   Session = full-screen route (`✕`); card flip with foundation `graphicsLayer`. Rating = not three
   equal buttons: one primary plus two secondary stacked vertically. Complete = a variant of the
   proposed `WeftStateView`.
7. **Text**: "12 cards left", "82% correct", "3-day streak" — number plus unit, particle from the
   counter noun. Accuracy is tabular. Mixed script inside a card is one `AnnotatedString` with a body
   style and an annotation style.
8. **States**: empty = "Create a deck first" + [Create a deck]; loading = a single-card skeleton (not
   a full-screen one); error = keep the session resume point; offline = all local, sync silently.
9. **Not building**: accounts/cloud, friend rankings, AI card generation, paid subscription.

### C4. Neighbourhood community ("share things with neighbours on my street")

1. **Definition**: residents of the same neighbourhood give away things they no longer use, and
   people who need them take them.
2. **Entry decision**: "is anything new up right now" — browsing and discovery.
3. **Home**: **C (feed)**. Because the value is content and the intent is open. Post detail is a
   route; chat is a route. Not D — the exchange works without a map (neighbourhood verification is
   enough).
4. **Navigation**: Home (feed) / Search / Chat / Sharing / My (5). Back is history (feed → detail →
   detail). Deep link: chat notification → that chat room.
5. **Screens**: Feed (2-column cards, status badge, neighbourhood filter chips), Detail (photo
   gallery, status, [Chat]), Compose (full screen, multi-select photos), Chat list/room, Sharing
   management (posted/received), Neighbourhood verification.
6. **Stack**: Feed = `LazyVerticalGrid` + `WeftCard`; status badge = `WeftSurface(pill)` composition;
   detail CTA = fixed `bottomBar` + `WeftButton`; compose = full screen `✕`, photos via `weft-media`
   (the module already exists).
7. **Text**: a "given away" badge, "3 hours ago", "1.2km", "3 chats" — particle from the counter noun.
   There is no price, so the amount rules are empty; instead fix the status word colours
   (success/neutral) in `DESIGN.md`.
8. **States**: empty = "Make the first share in your neighbourhood" + [Write a post]; loading = 2-column
   card skeleton; error = retry bar at the top of the feed; offline = hold the draft with a "waiting
   to send" badge.
9. **Not building**: payment/delivery, real-name verification, comments, automated reporting.

### C5. AI travel planner ("three days in Osaka, what now")

1. **Definition**: a traveller gives dates, budget and taste, receives a draft itinerary, and refines
   it day by day.
2. **Entry decision**: "what should I ask" → the conversation is the home.
3. **Home**: **F (assistant)**. Because the request is open and the answer is generated. E (itinerary
   dashboard) is a result screen, not a home — once an itinerary exists, it rises to a "upcoming trip"
   card at the top of the home.
4. **Navigation**: Home (conversation) / My trips / Saved places / My (4). Back: no history inside the
   conversation (scroll), trip detail is hierarchy. Deep link: shared link → trip detail (read-only).
5. **Screens**: Conversation (3 suggestion chips + composer), Itinerary draft (cards per day, drag to
   reorder), Place detail (map + opening hours + save), Trip list/detail, Share sheet.
6. **Stack**: Conversation = `LazyColumn(reverseLayout = true)` + bubble composition (`WeftSurface` +
   `WeftText`) + `bottomBar` composer (`WeftTextField` + `WeftButton`); the streaming skeleton uses the
   AI tone; itinerary card = `WeftCard` + drag (`Modifier.pointerInput`); confirming the generated
   plan = card + `WeftDialog`.
7. **Text**: "3 days, 2 nights", "budget 600,000", "12 min walk" — number plus unit, particle from the
   counter noun. AI answers carry source links (`LinkAnnotation.Url`) and a "verify before booking"
   caption. While streaming, watch the cost of rebuilding the `AnnotatedString` (append per
   paragraph).
8. **States**: empty = three example questions (chips); loading = AI skeleton + stage copy ("building
   the itinerary"); error = retry in the answer's place + "your conversation is saved"; offline =
   composer disabled + notice.
9. **Not building**: real-time flight/hotel booking, payment, multilingual answers, offline maps.

### C6. Parking / charging mobility ("chargers that are free right now")

1. **Definition**: an EV driver finds chargers available now and completes arrival, charging and
   payment.
2. **Entry decision**: "where is a free charger right now" — location plus live status.
3. **Home**: **D**. Because the map and live status are the whole decision. Not B — the options are
   places, not a list.
4. **Navigation**: Map / Favourites / Charging history / My (4). Back: return to the map. Deep link:
   charge-complete notification → receipt.
5. **Screens**: Map + sheet (collapsed: nearest charger, available/unavailable, price, [Directions];
   expanded: filters for fast/slow, connector, price), Charger detail (unit list, status, tariff),
   Start charging (full screen, payment method), Charging (state bar over the map + time left),
   Receipt.
6. **Stack**: full-bleed map + persistent sheet (proposed/composed); filters = chips and an inline
   dropdown in the sheet header, with `WeftBottomSheet` only if the control set outgrows one row;
   start charging = full-screen route; charging = `WeftScaffold(bottomBar =
   state bar)` + notification.
7. **Text**: "fast 50kW", "₩320/kWh", "12 min left", "3 of 6 available" — fix the unit, rate and
   fraction rules in `DESIGN.md`, all tabular. The time left updates every second, so it needs a
   fixed-width slot or tnum.
8. **States**: empty (nothing nearby) = "No chargers within 5km" + [Widen to 10km]; loading = sheet
   skeleton (map stays); error = staleness as a caption ("information is 3 minutes old"); offline =
   last known state + refresh time.
9. **Not building**: membership payment integration (test card), roaming, reservations, an operator
   portal.

### C7. Store membership with identity verification ("the stamp card lives in the app")

1. **Definition**: a regular of one small shop signs up, gets a member number, and collects stamps
   without carrying a paper card.
2. **Entry decision**: "how many stamps do I have / show the member number" — a state check with one
   action at the counter.
3. **Home**: **E (dashboard)**, one card. Because the job is checking a number quickly, in front of a
   cashier. Not A — nothing is entered at launch; not B — there is one job.
4. **Navigation**: no tabs. Home → stamp history → receipt detail. Deep link: a stamp-added
   notification opens the stamp card. Landing passes the gates in section 6 below.
5. **Screens**: First run (legal consent → identity verification → optional profile: nickname,
   birthday → home), Home (stamp count, member number, [Show number]), History, Settings (marketing
   toggle, permissions).
6. **First-run gates**: consent = `required_conds: [consent_version_stale("2026-12")]`,
   `skip_conds: []`; identity = `required_conds: [first_run, profile_missing([member_id])]`,
   `skip_conds: [returning_user, entry_restored]`; notification = `required_conds: [first_run,
   permission_unrequested(POST_NOTIFICATIONS)]`, `skip_conds: [permission_granted(POST_NOTIFICATIONS),
   entry_deep_link(any)]`, `JIT_perm_coachmark_timing: on_first_action` (the coachmark appears when the
   user first taps [Show number], not at launch).
7. **Stack**: every first-run step is a `WeftScaffold` route with a one-line progress caption;
   identity verification is a full-screen route that hosts the verification SDK (a gap: no
   `WeftIdentityVerification` contract, so the SDK stays behind an app interface); home = `WeftCard`
   with a tnum member number and, on `0.5.0`, `WeftChip` for the month filter in history (on an
   earlier release compose the chip from `WeftSurface` + `WeftText`); the coachmark is a
   `WeftBottomSheet` with [Allow] and [Not now].
8. **Text**: stamp count as one token (number + counter with its particle), member number tabular and
   selectable, "12 stamps" / "3 more to a free drink" in one sentence.
9. **States**: empty (no stamps yet) = "Collect the first stamp at the counter" + [Show number];
   loading = skeleton card; error = `WeftStateView` with retry; offline = last known count + time.
10. **Not building**: coupons, gift cards, store locator, franchise admin.

## D. Domain-specific traps

| Domain | Trap | Guard |
| --- | --- | --- |
| Finance | Home carries products, benefits and events, so the main action disappears | A or B with one hero job; Toss's failed experiment is the evidence |
| Commerce | Cart state announced with a snackbar | State bar (`bottomBar`); snackbar only for events |
| Mobility | A modal sheet over the map hides the map | Non-modal sheet, collapsed by default |
| Booking | A new screen pushed per step (date → time → party → payment) | Sheet for parameters, route only for the final commit |
| Community | The first feed viewport is all notices and banners | Content in the first viewport |
| AI | Only a spinner while the answer streams | Structural skeleton + first tokens early |
| Record | A dashboard that is a wall of widgets | One hero metric per screen |
| Utility | Settings exposed on the home | Settings behind an entry; home is the tool |
| Onboarding | Consent and permissions asked together on the splash, so the user refuses once and never sees the dialog again | One step per gate with `skip_conds`; permission at first use with `JIT_perm_coachmark_timing`; legal consent separate and mandatory |
