# The research brief: template and worked examples

The brief is the deliverable. It is written in the user's language (Korean when the user is Korean),
in the eight sections below, in this order, so two ideas can be compared line by line.

Keep it short. The length follows the decisions in it, not the research behind it: a brief of three
pages with an evidence log does more work than a ten-page memo nobody finishes.

## The template

```markdown
# <app name> — research brief (<date read>)

## 1. Frame
One line: <who> finishes <what>, when.
| Field | Answer |
| Artifact | … |
| Money | … |
| Data | … |
| Device surfaces | … |
| Other people | … |
| Youngest plausible user | … |

## 2. Domain tuple and instruments
Tuple: <product model> × <money flow> × <regulated data> × <regulated activity> × <age band>
| Instrument | Article(s) | Enforcement date read | Applies because |
| … | … | … | … |

## 3. Obligation register
| id | trigger | obligation | instrument | grade | forces on screen | volatility | read_on | status |
| … |

## 4. Section map
Flow: entry → gate → decision → commitment → result → state/record → settings/help
| # | Section | Family | Obligations | What appears | Escape hatch | Status |
| … |

## 5. Evidence log
| # | Source | Grade | Read on | Establishes | Limit |
| … |

## 6. Benchmark
| App | Slot | What we took | What we rejected | Why | Grade |
| … |

## 7. Unverified
| # | Question | What would settle it | Blocks which section |
| … |

## 8. Out of scope this round
| Item | Why |
| … |
```

## Worked example — a subscription vitamin commerce app

Reading date 2026-12-09. The user's idea: a monthly vitamin box, chosen by a short questionnaire,
delivered, cancellable.

### 1. Frame

One line: an adult who wants a vitamin routine finishes choosing a box and receiving it monthly without
thinking about it again.

| Field | Answer |
| --- | --- |
| Artifact | A subscription and a monthly delivery, plus a receipt trail |
| Money | Recurring charge to the user, one-off refunds, delivery fees |
| Data | Delivery address, phone, payment method, the questionnaire answers (health-adjacent) |
| Device surfaces | Notifications (delivery, charge), camera (optional: pill bottle photo), no location |
| Other people | The fulfilment partner that packs and ships |
| Youngest plausible user | 18; the questionnaire must not be marketed to adolescents |

### 2. Domain tuple and instruments

Tuple: goods sold in app × recurring charge × health-adjacent answers × delivery × adults.

| Instrument | Article(s) | Enforcement date read | Applies because |
| --- | --- | --- | --- |
| Act on Consumer Protection in Electronic Commerce | Art. 10, 12, 13(2), 13(6), 17, 18, 21, 21-2 | in force 2026-07-21; dark-pattern amendment in force 2025-02-14 | The app sells goods and charges on a schedule |
| Personal Information Protection Act | Art. 15, 22, 23, 30 | in force 2026-09-11 (Act No. 21445) | Address, phone, and health-adjacent answers are personal data; health data is sensitive |
| Google Play / App Store policy | account deletion; payments; data safety | read 2026-12-09 | The app ships through stores and creates accounts |
| Act on Fair Labeling and Advertising | — | read 2026-12-09 | The questionnaire result will be marketed as a benefit |
| KWCAG 2.2 / KS X 3253 | — | read 2026-12-09 | Accessibility floor for every section |

### 3. Obligation register (extract)

| id | trigger | obligation | instrument | grade | forces on screen | volatility | read_on | status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `COMMERCE-01` | Sells goods | Publish the operator's identity and contact | E-commerce Act Art. 10 | `E1` | business name, representative, address, phone, email, registration number in settings and checkout | `settled` | 2026-12-09 | `in_scope` |
| `COMMERCE-03` | Sells goods | Show the mandatory total on the first price screen, with any excluded item and its reason | Art. 21-2(1)1 | `E1`+`E2` | item price + delivery + total; fee breakdown available | `moving` | 2026-12-09 | `in_scope` |
| `COMMERCE-05` | Goods delivered | Give the contract terms in a keepable form before the order | Art. 13(2) | `E1` | order review block; terms copy kept in the receipt | `settled` | 2026-12-09 | `in_scope` |
| `COMMERCE-09` | Goods sold | Allow withdrawal within seven days of receipt, in-app | Art. 17(1), Art. 5(4) | `E1` | withdrawal action in the order detail, with period and conditions | `settled` | 2026-12-09 | `in_scope` |
| `COMMERCE-11` | Refund issued | Refund within three business days of the return | Art. 18(2) | `E1` | refund status with an expected date | `settled` | 2026-12-09 | `in_scope` |
| `COMMERCE-07` | Recurring charge may change | Obtain consent within 30 days before an increase or a free-to-paid conversion, and state the cancellation conditions | Art. 13(6); Enforcement Decree Art. 20-2 | `E1`+`E2` | pre-charge notice with both amounts and a consent action | `moving` | 2026-12-09 | `in_scope` |
| `COMMERCE-13` | Subscription exists | Make cancellation possible by the same electronic means as the subscription | Art. 5(4), Art. 21 | `E1` | cancel entry in the subscription card, no support detour | `settled` | 2026-12-09 | `in_scope` |
| `PRIVACY-02` | Health-adjacent answers collected | Obtain separate consent for sensitive information, or do not collect it | PIPA Art. 23 | `E1` | a separable consent before the questionnaire, with a reason | `settled` | 2026-12-09 | `in_scope` |
| `PRIVACY-05` | Marketing messages | Optional consent, unchecked, reversible, never blocking | PIPA Art. 22(1), 22(5) | `E1` | one toggle in the consent step and in settings | `settled` | 2026-12-09 | `in_scope` |
| `PRIVACY-08` | Account exists | Provide in-app account deletion and a web resource; delete, not deactivate | Google Play account-deletion policy; App Store 5.1.1(v) | `E3` | account section, confirmation, retained-data note | `churning` | 2026-12-09 | `in_scope` |
| `AD-02` | Benefit claim | No outcome claim the product cannot support | Act on Fair Labeling and Advertising | `E1` | questionnaire result copy and marketing surface | `settled` | 2026-12-09 | `in_scope` |

### 4. Section map

| # | Section | Family | Obligations | What appears | Escape hatch | Status |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Terms and required consent | `GATE` | required terms, privacy | each document openable, one agree action | exit with a clear reason | `in_scope` |
| 2 | Optional consent | `CONSENT` | `PRIVACY-05` | marketing toggle, unchecked | decline and continue | `in_scope` |
| 3 | Health questionnaire | `DISCLOSE` + `CONSENT` | `PRIVACY-02` | purpose, sensitivity note, consent before the first question | skip the questionnaire and pick manually | `in_scope` |
| 4 | Box recommendation | `DISCLOSE` | `AD-02` | what is in the box, what it does and does not do | edit contents | `in_scope` |
| 5 | Price and plan | `DISCLOSE` | `COMMERCE-03` | monthly amount, delivery, total, fee breakdown | breakdown sheet | `in_scope` |
| 6 | Address | `DISCLOSE` | delivery | address entry and edit before commitment | — | `in_scope` |
| 7 | Payment review | `COMMIT` | mis-tap prevention | amount, method, confirm | back, edit | `in_scope` |
| 8 | Order result and receipt | `RECORD` | `COMMERCE-05` | order number, terms copy, delivery window | share or export | `in_scope` |
| 9 | Order detail | `CANCEL` + `STATUS` | `COMMERCE-09`, `COMMERCE-11` | withdrawal action, refund status | dispute path | `in_scope` |
| 10 | Subscription card | `DISCLOSE` + `CANCEL` | `COMMERCE-13` | next charge date and amount, cancel | pause | `in_scope` |
| 11 | Pre-charge notice | `DISCLOSE` | `COMMERCE-07` | old and new amount, consent action | cancel | `in_scope` |
| 12 | Account and data | `CANCEL` + `RECORD` | `PRIVACY-08`, retention | delete account, what is retained, export | export first | `in_scope` |
| 13 | Help and dispute | `HELP` | business contact | phone, email, hours, escalation | — | `in_scope` |

Orphan check: every register row appears above. Decoration check: the recommendation screen carries
`AD-02`; if the copy is generic, it is retention work, not an obligation, and the brief says so.

### 5. Evidence log (extract)

| # | Source | Grade | Read on | Establishes | Limit |
| --- | --- | --- | --- | --- | --- |
| 1 | E-commerce Act, Art. 13(6) at `law.go.kr` | `E1` | 2026-12-09 | Consent to an increase within 30 days, plus cancellation notice | The article does not say what the screen looks like |
| 2 | FTC release on the dark-pattern enforcement decree, 2025-02-10 | `E2` | 2026-12-09 | The 30-day window, the six dark-pattern types, the penalty ladder (KRW 1M/2M/5M fines; 3/6/12-month suspension) | A press release, not the text |
| 3 | Google Play account-deletion help, `support.google.com` | `E3` | 2026-12-09 | In-app path plus a web resource; deletion, not deactivation | Google's policy, not Korean law |
| 4 | A leading Korean subscription commerce app's help centre | `E4` | 2026-12-09 | Their published cancellation route and refund wording | Their product, not a standard |
| 5 | 120 recent one-star reviews of that app, versions 5.x | `E6` | 2026-12-09 | "cancel button disappeared after the trial" is the dominant complaint theme | A hypothesis about our flow, not a finding about theirs |

### 6. Benchmark

| App | Slot | What we took | What we rejected | Why | Grade |
| --- | --- | --- | --- | --- | --- |
| subscription-commerce leader | direct | subscription card above the fold in the account area | trial reminder delivered by push on the charge day | a reminder after the charge is not consent before it | `E4`+`E1` |
| meal-kit subscription | direct | the pause option next to cancel | cancellation completed only by a call | the in-app route is the obligation | `E4`+`E1` |
| a global supplement subscription | adjacent | a plain "what is in the box" line | a health-outcome claim on the box page | the claim is not supportable and is an advertising risk | `E4`+`E2` |
| a large marketplace | anti-pattern | nothing | delivery fee revealed at the payment step | drip pricing, in force against since 2025-02-14 | `E5`+`E1` |

### 7. Unverified

| # | Question | What would settle it | Blocks which section |
| --- | --- | --- | --- |
| 1 | Whether the questionnaire answers count as sensitive health data or only as lifestyle data | A counsel read of PIPA Art. 23 against the actual questions | 3 (questionnaire consent) |
| 2 | Whether the fulfilment partner is a processor or a separate seller | Their contract, plus the FTC processor guidance | 5 (price and plan), 13 (help) |
| 3 | Whether the store requires the subscription to be a store purchase | The store's payments policy read against the actual product | 10, 11 |

### 8. Out of scope this round

| Item | Why |
| --- | --- |
| Minor users | The product is adult-only; the age gate exists, the minor path does not |
| International delivery | Customs and food-import rules are a separate research pass |
| Reviews and ratings | No UGC surface in this build |

## Three short worked domains

Each of these shows what the research *changes*, which is the point of the brief.

### Location-based booking (a same-day massage booking app)

Tuple: service booking × payment × location × third-party provider × adults.

Register rows that decide the build:

- `LOCATION-02` — location requested at the map, with a manual district fallback; withdrawal in
  settings (`E1`, Location Act Art. 15(1), 19, 24).
- `LOCATION-01` — whether the operator must report as a location-based service business depends on
  whether location leaves the device; the answer changes the launch checklist, not the screen (`E1`,
  Art. 9(1)).
- `COMMERCE-09` — the booking is a service; the cancellation window and any fee must be stated before
  the commitment, not in the terms (`E1`, E-commerce Act Art. 13(2), 17).

Sections forced that the idea did not mention: a location-off state, a provider identity card, a
cancellation-fee confirmation, and a dispute path. Sections removed: a full-screen permission wall and
a "nearby" feed before permission (the fallback covers it).

### Paid random items (a collection game with a gacha box)

Tuple: game × in-app purchase × no personal data beyond the account × random items × minors possible.

Register rows:

- `GAME-01` — item type, percentage per outcome, limited count or period, and advance notice of change,
  at the purchase screen; a searchable text table on the website (`E1`, Game Industry Promotion Act
  Art. 33(2); Enforcement Decree Art. 19-2 and Annex 3-2, in force 2024-03-22).
- `GAME-04` — age rating and the current juvenile late-night regime, read rather than recalled, because
  it has changed more than once.
- `PAY-02` — the purchase goes through the store, with the probability disclosure outside the store's
  sheet.

Sections forced: a probability disclosure block, a purchase confirmation that repeats the odds, an age
gate. Section removed: a probability page reachable only from the terms.

### Health measurement (a step and heart-rate app)

Tuple: wellness measurement × subscription × sensitive data × device sensors × adults.

Register rows:

- `HEALTH-02` — whether the product is a digital health-support device under the second phase in force
  2026-01-24 (PPG heart rate and oxygen saturation, BIA body composition, step count are the first
  designated categories); reporting and performance certification are voluntary, and false or
  exaggerated advertising attracts distribution measures (`E1`+`E2`).
- `HEALTH-03` — the result screen states what was measured and its limit, and is not shaped like a
  diagnosis.
- `PRIVACY-02` — health data consent is separate (`E1`, PIPA Art. 23).

Sections forced: a measurement-limit block beside the number, a consent step before the first
measurement, a claim review of every marketing surface. Section removed: a "health score" that implies a
clinical judgement.

## Length guide

| Section | Usual length |
| --- | --- |
| 1 Frame | 6 table rows |
| 2 Tuple and instruments | 3–6 rows |
| 3 Register | 8–20 rows; more means the domain was split |
| 4 Section map | 6–15 rows |
| 5 Evidence log | one row per source actually read |
| 6 Benchmark | 4–8 rows, each with a rejection |
| 7 Unverified | 1–5 rows, each with a way to settle it |
| 8 Out of scope | 3–6 rows |

If the register passes 20 rows, split the app into two builds; the first one does not need all of them.
