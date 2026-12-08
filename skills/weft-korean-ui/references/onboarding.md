# First-run gates: consent, skip conditions, and permission timing

SKILL.md Step 5 states the three declarations every first-run step carries. This file is the detail
behind them: the evaluation order, the token vocabulary, the per-step defaults, the platform
permission matrix, the coachmark rules, and the edge cases that make a Korean first run fail.

**Evidence note.** The 2026-12-08 store-screenshot pass (10 Korean apps, 84 screenshots) cannot show
onboarding: store screenshots are marketing crops of success states and the pass found no pre-login
or onboarding screen (`unverified_in_store_screenshots`). So nothing below is claimed from that pass.
The rules come from the platforms' own permission documents and from Korean privacy law, and the
market conventions are marked as conventions, not measured facts.

## 1. The gate model

A first-run flow is an ordered list of steps. Each step is evaluated once per launch, in one place,
before the step's route is pushed:

```
for step in flow:                      # declared order, not screen order
    if any(skip_conds(step)):          # OR: a satisfied skip wins
        record(step, Skipped, reason); continue
    if all(required_conds(step)):      # AND: everything must hold
        record(step, Required); push(step.route); return
    record(step, NotRequired)
home()
```

Four properties of that loop matter more than the tokens:

1. **`skip_conds` is checked before `required_conds`.** Otherwise a deep link that carries
   `entry_deep_link(any)` still walks the tour and the user never reaches the thing they tapped.
2. **The decision is data.** Persist `{step_id, required_conds_hash, skip_conds_hash, decided_at,
   app_version}` per step. A step re-runs only when its declared conditions change or a recorded
   input changes (`consent_version_stale`), never because the app restarted. `shared_preferences`
   on Android and `NSUserDefaults` on iOS are enough; the record is not a credential.
3. **A step is a route.** Back goes to the previous step; the root of the flow is not a screen the
   user can pop out of, and the flow does not clear the back stack in a way that makes back exit the
   app from the middle of it.
4. **Guest mode is a gate result, not a screen.** If the product allows using it without an account,
   `optional_login` is `required_conds: []`, `skip_conds: [returning_user, entry_deep_link(any)]`, and
   the login screen is reachable from the places that need it — a mandatory login wall on the first
   launch is how a Korean utility app loses the user before the value appears.

## 2. Token vocabulary

Use these tokens verbatim in a prescription; they are the vocabulary the gate test and the review
checklist look for.

| Token | Evaluation | Notes |
| --- | --- | --- |
| `first_run` | no `completed_first_run` record for this install | set at the end of the flow, not at launch |
| `returning_user` | the record exists | the default skip for every welcome step |
| `consent_version_stale(v)` | recorded consent is missing or `< v` | `v` is the published consent document version, not the app version |
| `optional_consent_undecided` | an optional purpose has no recorded decision | never a reason to block the flow |
| `profile_missing(fields)` | any named field is empty | keep the set small (a nickname, not a full profile) |
| `permission_unrequested(p)` | the platform reports "not determined" | iOS `.notDetermined`; Android "never asked" |
| `permission_granted(p)` | granted, including provisional/temporary | iOS provisional notification authorization counts |
| `permission_permanently_denied(p)` | Android "don't ask again" or iOS denied | not a repeat request: route to app settings |
| `entry_deep_link(target)` | the launch came from a link | `target` may be `any` |
| `entry_restored` | the install was restored from a backup | a restored consent record still needs checking |
| `blocking_update_below(v)` | installed build below the floor | the only step that may block outside the flow |

Permission names are the platform's: `POST_NOTIFICATIONS`, `ACCESS_FINE_LOCATION`,
`ACCESS_COARSE_LOCATION`, `CAMERA`, `RECORD_AUDIO`, `contacts`, `photos`, `tracking`. Prefix a
platform-specific token (`android.POST_NOTIFICATIONS`) only when the two platforms genuinely differ
in the gate, and say why in the step's note.

## 3. Step defaults

| Step | `required_conds` | `skip_conds` | `JIT_perm_coachmark_timing` |
| --- | --- | --- | --- |
| Legal consent | `[consent_version_stale(current)]` | `[]` (never skippable) | — |
| Welcome / tour / what's new | `[first_run]` | `[returning_user, entry_deep_link(any), entry_restored]` | — |
| Optional profile (nickname, birthday) | `[first_run, profile_missing([...])]` | `[returning_user, entry_deep_link(any)]` | — |
| Identity verification | `[first_run, profile_missing([member_id])]` | `[elsewhere decided]` | — |
| Notification opt-in | `[first_run, permission_unrequested(POST_NOTIFICATIONS)]` | `[permission_granted(POST_NOTIFICATIONS), entry_deep_link(any)]` | `on_first_action` |
| Location | `[permission_unrequested(ACCESS_COARSE_LOCATION)]` on the screen that uses it | `[permission_granted(...), entry_deep_link(any)]` | `before_first_use` |
| Camera / microphone | `[permission_unrequested(CAMERA)]` on the capture screen | `[permission_granted(...)]` | `on_first_action` |
| Contacts (invite) | `[permission_unrequested(contacts)]` behind an explicit invite action | `[permission_granted(...)]` | `after_denial_once` |
| Tracking (iOS ATT) | `[permission_unrequested(tracking)]` | `[permission_granted(...), permission_permanently_denied(...)]` | `never` |
| Forced update | `[blocking_update_below(floor)]` | `[]` | — |

Conventions that hold across those rows:

- **Notification opt-in is a step, not a launch reflex.** Asking on the splash converts one refusal
  into a permanent "no" on both platforms; asking after the first meaningful action (an order, a
  message, a saved item) is where the value is visible.
- **Location is asked at the map or the nearest-thing list, never earlier**, so the dialog arrives
  with the reason on screen. On Android request coarse first when coarse is enough.
- **Photos are not a permission request.** The Android photo picker (`PickVisualMedia`, which
  `weft-media` uses) and the iOS `PHPickerViewController` return a selection without the photo
  library permission; do not add a permission step for picking. Camera capture still needs `CAMERA`
  on Android when the app declares it, and `NSCameraUsageDescription` on iOS.
- **Identity verification is its own full-screen step** in a Korean membership product. It is not a
  permission; it is an SDK hand-off, and its failure path returns to the step with a reason, not to
  the home.

## 4. Coachmark rules

`JIT_perm_coachmark_timing` decides *when the app's own sentence* appears, not when the OS dialog
appears (the dialog is the request itself).

| Value | Use when | Behaviour |
| --- | --- | --- |
| `before_first_use` | the feature's value is not obvious from the screen (location on a map, camera in a scan flow) | coachmark on entry to the screen; the OS dialog after the user accepts |
| `on_first_action` | the user has just tapped the action that needs the permission | coachmark after the tap, before the dialog |
| `after_denial_once` | one refusal is likely and a second ask is justified | no coachmark on the first ask; re-ask once with the reason |
| `never` | the OS dialog is self-explanatory, or the platform shows its own pre-prompt (iOS ATT) | request directly, or not at all |

Rules:

1. **One permission per coachmark, one sentence, the app's own voice.** Name the feature and the
   benefit ("Show chargers near you. Your location is used only while the app is open."), offer a
   real "Not now", and never block the screen behind it.
2. **Never imitate the system dialog.** A card that copies the OS dialog's title, body, and button
   order is a deceptive-UI risk under the stores' policies and trains users to dismiss both.
3. **A permanently denied permission never shows a coachmark again.** The action opens the app's
   settings screen (Android `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`, iOS
   `UIApplication.openSettingsURLString`) with a caption saying what to turn on.
4. **The coachmark does not pre-grant anything.** No toggles that claim to grant, no "allow all".
5. **Accessibility:** the coachmark is a dialog or sheet with a heading, so a screen reader
   announces it as a unit; focus moves into it and returns to the action on dismiss.

## 5. Legal consent (Korea)

This part is obligation, not convention. `PIPA` is the Personal Information Protection Act.

- **Separate consent per processing purpose.** Article 22(1) requires each consent item to be
  distinguished and clearly presented, with separate consent for collection/use, third-party
  provision, outsourcing, and marketing (Article 22(1) items 1, 2, 3, 7).
- **Required and optional items are separated, and optional starts unchecked.** The enforcement
  decree Article 17 and the standard guideline Article 13 require the split, an unchosen default,
  and a clear visual distinction for optional items.
- **Declining an optional consent must not block the service.** Article 22(5) (and Article 16(3) for
  collection beyond the minimum) prohibits refusing the service for declining optional consent or
  marketing.
- **Notice before consent.** Article 15(2): purpose, items, retention period, and the right to refuse
  with the consequence of refusing. A re-notice and a fresh consent are required when any of those
  changes, which is what `consent_version_stale(v)` tracks.
- **A consent screen is one screen with a required block and an optional block**, an "agree to all"
  that only fills the checkboxes (it must not submit on its own), links to the full documents, and a
  decline path that still reaches the home where the service allows it. An optional consent asked
  again later belongs in settings, not in the first run.

## 6. Edge cases

| Case | Behaviour |
| --- | --- |
| App update with new terms | only the legal-consent step re-runs; every other step keeps its record |
| Restore from backup (`entry_restored`) | skip welcome and profile, re-check consent version, re-check permissions against the platform |
| Deep-link entry | legal consent only, then the target; never the tour |
| Permanently denied | skip the request, keep the feature disabled with a settings link |
| Guest use allowed | login is optional everywhere; screens that need an account open it as a route |
| Two accounts on one install | gate records are per install, not per account; consent is per install |
| Offline first run | the flow must complete offline except identity verification; do not block the home behind a network call |
| Flow interrupted (killed mid-step) | the record is written per completed step, so the flow resumes at the unfinished step |

## 7. Screen shape and the Weft mapping

```
splash (no permission, no consent)
  → [legal consent]        WeftScaffold + scrolling column, required block, optional block, [Agree]
  → [optional profile]     one field per screen or one screen with a field group
  → [tour]                 optional, skippable, at most 3 cards — content, not a gate
  → home
permission coachmark        attached to the action, not to a step
```

In Weft today: each step is a `WeftScaffold` route; the progress line is `WeftText(Caption)`; the
primary action is `WeftButton`; the coachmark is `WeftBottomSheet` with a primary and a dismiss
action; a step's failure is `WeftStateView` on `0.5.0` and a composed `WeftText` + `WeftButton`
before it. There is no onboarding/pager component and no identity-verification contract — name
`WeftOnboardingPager` and `WeftIdentityVerification` as gaps rather than embedding a third-party
pager or SDK inside a composable.

## 8. Validation checklist

- [ ] Every step declares `required_conds`, `skip_conds`, and (if it requests a permission)
      `JIT_perm_coachmark_timing`.
- [ ] `skip_conds` is evaluated before `required_conds` in the implementation, not after.
- [ ] No permission request happens on the splash, at sign-in, or before the feature is on screen.
- [ ] Legal consent separates required and optional, starts optional unchecked, and has a decline
      path; "agree to all" does not submit by itself.
- [ ] At most three steps before the home; only the legal consent may be mandatory.
- [ ] A deep link lands on its target after legal consent only.
- [ ] The decision record is versioned, and an update re-runs only the steps whose conditions changed.
- [ ] A permanently denied permission routes to settings instead of asking again.

## 9. Sources

| Claim | Source | Kind |
| --- | --- | --- |
| Separate consent per purpose; optional consent must not block the service | Personal Information Protection Act Articles 22(1), 22(5), 16(3) (law.go.kr) | official |
| Notice items and re-notice on change | Personal Information Protection Act Article 15(2) | official |
| Required/optional split and unchecked default | Enforcement decree Article 17, standard guideline Article 13 (privacy.go.kr) | official |
| Request runtime permissions in context, handle denial and "don't ask again" | Android developer documentation, permissions | official |
| Photo picker returns a selection without library permission | Android `PickVisualMedia`, iOS `PHPickerViewController` documentation | official |
| Ask for authorization when the feature needs it; system pre-prompt for tracking | Apple Human Interface Guidelines, User Notifications / Privacy | official |
| Coachmark must not imitate system UI | Google Play and App Store deceptive-UI policies (paraphrased) | official (policy intent) |
| Korean apps put consent first and ask notifications after the first action | market convention observed in discussions and vendor UX guidelines, not measured here | community-derived |
