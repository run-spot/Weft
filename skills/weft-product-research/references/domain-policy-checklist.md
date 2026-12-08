# Domain and policy checklist

Read the rows for every element of the domain tuple. Each row is a question that pulls the domain in,
the instrument and article that apply, what the instrument forces in the product, the section that
carries it by default, and the volatility class from SKILL.md Step 1.

Read on 2026-12-09. Every `E1` row was read at `law.go.kr` with its enforcement line; the dates are in
[references/sources.md](sources.md) of this skill. Instruments change: re-read before quoting one to a
user, and never ship a `moving` or `churning` row without a fresh read.

Names of instruments are given in English; the Korean short name in brackets is what a Korean user or
a regulator page will call it, and it is the string to search. Korean text is not reproduced here
because tracked repository text must be English.

## The always-on layer

These apply to every app regardless of domain. They are not optional and they are not a "privacy
app" feature.

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Is there a lawful basis for each collection? | Personal Information Protection Act (PIPA) Art. 15 | One basis per item: consent, contract performance, legal duty, or a listed exception | Legal-consent step; per-feature coachmark | `moving` |
| Is any consent optional? | PIPA Art. 22(1), Art. 22(5) | Consent items separated and each obtained; refusing an optional item must not refuse the service | Legal-consent step, settings | `settled` |
| Is the user under 14? | PIPA Art. 22-2 | Guardian consent, verifiable, plus child-readable notice | Age gate before the first account | `moving` |
| Is data given to a third party or a processor? | PIPA Art. 17, Art. 26 | Separate consent for third-party provision; processor list in the policy | Consent step, privacy policy | `settled` |
| Is there a privacy policy, and can it be opened from inside the app? | PIPA Art. 30; Google Play user-data policy; App Store 5.1.1 | Published policy, linked in-app and in the store listing, matching what is actually collected | Settings, consent step | `churning` |
| Can the user delete the account and its data in-app? | Google Play account-deletion policy; App Store 5.1.1(v) | In-app deletion path plus a working web resource; deletion must delete, not deactivate | Account section, plus a web page | `churning` |
| Does the store listing's data-safety form match the app? | Google Play data-safety section; App Store privacy nutrition labels | An accurate declaration per data type collected and shared | Store submission (research feeds it) | `churning` |
| Is anything sold inside the app? | Google Play Payments policy; App Store 3.1.1 | Digital goods through the store's payment system, with the exceptions the policy names | Purchase section | `churning` |
| Can a screen reader, a large font, and a low-vision user finish the core job? | KWCAG 2.2 (KS X OT0003, 2022-12-28); KS X 3253 mobile application content accessibility | Labels, reading order, contrast, touch targets, no colour-only meaning, captions | Every section (not a section of its own) | `moving` |
| Is any claim an advertisement or a paid recommendation? | Act on Fair Labeling and Advertising | No false or exaggerated claim; economic interest disclosed where content is paid | The content or ad surface itself | `settled` |

Two notes that decide real screens:

- **The privacy policy is a screen, not a PDF.** The consent step must let the user open the required
  policy before agreeing, and settings must open the current version afterwards. A policy link that
  leaves the app for an unmaintained page is a defect that the store review can also see.
- **Accessibility is not a domain row.** It rides on every section, so it never appears in the
  section map as its own section; it appears as a check on each one.

## Commerce — selling goods, digital content, or a service in the app

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Does the app take orders from consumers? | Act on Consumer Protection in Electronic Commerce (E-commerce Act) Art. 10 | Business identity on the storefront: name, representative, address, phone, email, business registration number, terms, hosting provider | Settings footer, checkout footer, store page | `settled` |
| How many transactions a year? | E-commerce Act Art. 12; FTC notice on report exemption (2022-4) | Mail-order business report unless prior-year transactions are under 50 or the seller is a simplified VAT taxpayer | Not a screen; a launch checklist item | `moving` |
| What is the user told before ordering? | E-commerce Act Art. 13(2) | Contract terms, withdrawal conditions, delivery terms, and the price breakdown in a form the user can keep | Checkout review section, order record | `settled` |
| Can the user change their mind? | E-commerce Act Art. 17(1) | Seven days from receiving the contract document or the goods | Order detail with a withdrawal entry | `settled` |
| Is the product digital content or a service that has begun? | E-commerce Act Art. 17(2)5, Art. 17(6) | Withdrawal may be excluded once provision starts, and only with the fact displayed plus a trial or sample where required | Pre-purchase notice in the price block | `settled` |
| Was the product not as described? | E-commerce Act Art. 17(3) | Three months from supply, or 30 days from knowing | Dispute section in order detail | `settled` |
| How fast is the refund? | E-commerce Act Art. 18(2); Enforcement Decree Art. 21-3 | Refund within three business days of the return, with statutory delay interest | Refund status in order detail | `settled` |
| Can the user withdraw or cancel without a phone call? | E-commerce Act Art. 5(4), Art. 21 | Where the order was placed by electronic document, the withdrawal, the cancellation, and the consent withdrawal must also be possible that way; obstructing them is prohibited | Cancel and withdrawal entries in-app | `settled` |
| Is a total price shown on the first price screen? | E-commerce Act Art. 21-2(1)1 (drip pricing), in force 2025-02-14 | The mandatory total on the first screen where a price appears, with any excluded item and its reason stated | Price block, cart, checkout | `moving` |
| Does a popup ask again to change a decision? | E-commerce Act Art. 21-2(1)5; Enforcement Decree Art. 27-2 | Repeated interference is prohibited; a "do not ask for 7 days" choice takes it out of scope | Any retention or consent popup | `moving` |
| Are options pre-selected in a way that costs money? | E-commerce Act Art. 21-2 (pre-selected option type) | Paid options start unselected | Option sheet | `moving` |
| How long are records kept? | E-commerce Act Enforcement Decree Art. 6(1) | Advertising 6 months; contract and withdrawal 5 years; payment and supply 5 years; complaints and disputes 3 years | Order history, receipt, export | `settled` |
| Is a mis-tap prevented before charging? | E-commerce Act Art. 7 | A confirmation or correction step before the amount is committed | Payment review section | `settled` |

## Recurring payment and subscription

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Does the price rise, or does a free period become paid, without a new order? | E-commerce Act Art. 13(6); Enforcement Decree Art. 20-2, in force 2025-02-14 | Consent within 30 days before the increase or conversion, with the before/after price and the cancellation conditions and method | Pre-charge notice section, subscription card | `moving` |
| Can the user see what they will be charged and when? | E-commerce Act Art. 13(2); store subscription rules | Next charge date and amount, on the subscription card and in the store's own subscription screen | Subscription card in settings | `moving` |
| Can the user cancel as easily as they subscribed? | E-commerce Act Art. 21 (cancellation obstruction); store subscription rules | In-app cancellation, no retention call required, no dark-pattern step in between | Manage section | `moving` |
| Is the subscription tied to a store purchase? | Google Play / App Store subscription policy | Cancellation may live in the store; the app must say where, link there, and show the resulting state | Manage section, restore state | `churning` |
| What happens to the purchased period after cancelling? | Product choice, constrained by the terms | Access until the paid period ends, or an immediate end with a stated refund rule — one of the two, stated | Manage section, confirmation | `product_choice` |

## Payments, stored value, transfer, lending, investment

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Does the app move the user's money to a third party? | Electronic Financial Transactions Act | Whether the operator is a payment gateway, an electronic money issuer, or outside both; registration duties follow | Business-model question for counsel, then a limit/verification section | `moving` |
| Does the app route or hold virtual assets? | Act on Reporting and Using Specified Financial Transaction Information | Whether a reporting duty applies before any screen is designed | Business-model question for counsel | `moving` |
| Does the app give investment advice or discretionary management, or score credit? | Financial Investment Services and Capital Markets Act; Act on Credit Information Use and Protection | Whether the feature is regulated activity at all | Business-model question for counsel | `moving` |
| Are there limits, verification steps, or cooling-off duties? | As the applicable act requires | Per-transaction and per-period limits, identity verification, a dispute path | Limit and verification sections, statement | `moving` |
| Is a transaction record kept? | As the applicable act requires; E-commerce Act Enforcement Decree Art. 6 | A statement the user can read, export, and rely on in a dispute | Statement/history section | `settled` |

This block is the one place where the honest answer is often "ask counsel first". The research
contribution is to name the four regulator boundaries (payments, virtual assets, investment advice,
credit information) and to say which one the idea touches; not to pick the licence.

## Location and maps

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Does personal location leave the device to the operator's system? | Act on the Protection and Use of Location Information (Location Act) Art. 9(1) | Location-based service business report; no report when location stays on the device | Launch checklist, not a screen | `moving` |
| Is location collected at all? | Location Act Art. 15(1) | Collection, use, and provision only with the person's consent, with the listed exceptions | JIT request at the feature | `settled` |
| What is stated before consent? | Location Act Art. 19(1), Art. 19(3), Art. 24 | Purpose, retention, third-party recipients and per-provision notice, withdrawal, temporary suspension with a working technical means | Location permission section, settings | `settled` |
| Is the location on a map or in a photo shown to others? | Location Act Art. 19(2), Art. 19(3) | Per-provision notice of recipient, time, and purpose | Share section | `settled` |
| Is the user under 14? | Location Act Art. 25 | Guardian consent and verification | Age gate | `settled` |
| Does the policy cover location separately? | Location Act Art. 21-2 | Purpose, retention, provision facts, destruction method in the privacy policy | Privacy policy | `settled` |
| Is there a refusal path? | Product choice + Art. 24 | A manual address or district entry when permission is refused or off | Manual area entry, "location off" state | `product_choice` |

## Games and paid random items

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Are random items sold, directly or indirectly? | Game Industry Promotion Act Art. 33(2); Enforcement Decree Art. 19-2 and Annex 3-2, in force 2024-03-22 | Item type and supply probability, in percent, at the purchase, view, or use screen; searchable text on the website; advance notice of changes | Probability disclosure at the purchase screen | `moving` |
| Which item types? | Same, Annex 3-2 | Capsule, enhancement, synthesis, complete-gacha, ceiling-type conditions, and ministry-notified types each have their own disclosure set | Disclosure table | `moving` |
| Is the item limited in count or period? | Same, Art. 19-2(1)1 | Total count or period disclosed | Disclosure table | `moving` |
| Does the game attract minors? | Game Industry Promotion Act rating rules; Juvenile Protection Act; store age ratings | Age rating, juvenile-protection measures, and the current late-night regime, which has changed more than once (read the current text) | Age gate, parent-facing settings | `moving` |
| Is an item sold through the store? | Store payment policy | Store purchase flow and receipt, with the probability disclosure outside it | Purchase section | `churning` |

## User-generated content, chat, and social

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Can a user publish something another user sees? | Network Act (information and communications network act) on illegal information; store UGC policy | Report, block, and a moderation state the reporter can see | Report/block in the content overflow, moderation notice | `moving` |
| Is there a chat or a direct message? | PIPA; store UGC policy | Retention and deletion of messages, report path, no silent read of content beyond the stated purpose | Chat settings, report sheet | `moving` |
| Is a real-name or identity gate required? | Only where a specific instrument requires it (finance, some game and age rules); the general network-act real-name verification was struck down in 2012 | Do not add a resident-registration-number gate by habit; verify the specific duty | Identity section only where the duty exists | `settled` |
| Is the content ranked or recommended? | Act on Fair Labeling and Advertising; platform policy | Disclose paid placement; do not present an ad as an organic result | The list header, the ad card | `settled` |
| Can a user be blocked or muted? | Product choice, and store safety expectations | Block, mute, and the resulting state on both sides | Row overflow, settings | `product_choice` |

## Health, wellness, and medical support

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Does the app measure or interpret a body signal? | Digital Medical Products Act; Medical Devices Act for software as a medical device | Whether the product is a medical device, a digital medical device, or a digital health-support device — three different regimes | Claim and disclaimer block, classification question for counsel | `moving` |
| Is it a digital health-support device? | Digital Medical Products Act, second phase in force 2026-01-24 | Heart rate and oxygen saturation by PPG, body composition by BIA, and step count are the first designated categories; reporting and performance certification are voluntary, and false or exaggerated advertising is subject to distribution measures | Measurement disclaimer, accuracy note | `moving` |
| Does the app advise, diagnose, or treat? | Medical Service Act; Digital Medical Products Act | Telemedicine and clinical claims are regulated activity; a wellness claim must not read as a diagnosis | Claim disclaimer, clinical boundary | `moving` |
| Is health data collected? | PIPA Art. 23 (sensitive information) | Separate consent and stronger protection for health data | Consent step, data section | `settled` |
| Is the measurement sold as a health outcome? | Act on Fair Labeling and Advertising | No outcome claim the device cannot support; state the measurement's limit | Result screen, marketing copy | `settled` |

## Mobility and delivery

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Does the app connect a passenger with a paying driver? | Passenger Transport Service Act (platform transport, platform franchise, and platform brokerage, in force since 2021-04-08) | Which of the three business types applies, the licence it needs, and the duties attached to it | Business-model question for counsel, then the request flow | `moving` |
| Is the fare known before the request? | Product choice + the applicable fare rules | An estimate or a fixed fare before the user commits | Fare estimate section before the CTA | `product_choice` |
| Is the driver or vehicle identified? | Passenger Transport Service Act duties for brokerage; Location Act | Driver and vehicle identity shown before boarding, with a safety path | Trip card, safety section | `moving` |
| Is a cancellation fee charged? | Product choice, and the terms | The fee and its trigger stated before the user cancels | Cancel confirmation | `product_choice` |
| Is a trip record kept? | Product choice + Location Act Art. 16(2) | Route and fare record, notice of provision to a third party | Trip history | `moving` |
| Does the app deliver goods rather than people? | Act on Living Logistics Services; E-commerce Act for the sale itself | Delivery status, courier disclosure, loss and damage path | Status timeline, help section | `moving` |

## Records, receipts, and disputes

| Question | Instrument | What it forces | Default section | Class |
| --- | --- | --- | --- | --- |
| Can the user prove what happened? | E-commerce Act Enforcement Decree Art. 6(1); PIPA Art. 30 | A record the user can open: order, payment, withdrawal, delivery, and the terms in force at the time | Order detail, receipt, export | `settled` |
| Is there a reachable human or channel? | E-commerce Act Art. 10 | A phone number and an email address displayed, not only a chatbot | Help section, footer | `settled` |
| Is the dispute path separate from the support path? | Product choice, with consumer dispute mediation as the escalation | A stated procedure, a response expectation, and where it goes next | Dispute section | `product_choice` |
| Is personal data in a record kept longer than needed? | PIPA Art. 21, Art. 30 | Retention period per record, destruction method, and what survives account deletion | Retention note in the policy, deletion confirmation | `settled` |

## Silent zones — what the instruments do not decide

Most of a screen is not in any statute. When no instrument speaks, the order of authority is:

1. **The store policy**, when the app ships through a store (account deletion, payments, data safety).
2. **A regulator guideline or model terms**, when one exists for the domain.
3. **The benchmark**, when a shipped product in the same market has settled the question (E4/E5).
4. **The product decision**, recorded as `product_choice` with its reason.

Rule 4 is not a failure. A brief where everything is either mandated or benchmarked is a brief that
has stopped thinking; the product choices are the part a user can actually disagree with.

## When to stop and ask for counsel

Name the question and stop — do not pick an answer — when any of these is true:

- The app may be a regulated financial business (payments, stored value, virtual assets, advice,
  credit scoring).
- The app may be a medical device or may make a clinical claim.
- The app may be a transport business rather than a marketplace.
- A minor's data or a minor's money is involved in a way the age gate cannot resolve.
- Data crosses a border, or a foreign operator has no Korean entity and the app is sold in Korea.
- A retention period, a consent item, or a licence has no clear answer in the current text.

The brief then carries the question in section 7 (unverified) with the instrument and the decision it
blocks. An unanswered legal question is a legitimate deliverable; a confident wrong answer is not.
