# Compose Preview Enforcement Design

**Date:** 2026-12-02

## Goal

Make a Compose preview part of the definition of done for every concrete UI `@Composable` function in a Weft-scanned source tree, and make the rule enforceable offline by the Weft Gradle verification plugin.

## Context

The Weft app-builder skill currently requires Compose Multiplatform UI and visible UI validation, but it does not explicitly require a preview for each UI composable. The published `run.thespot.weft.verify` plugin verifies capability wiring, credentials, secrets, dependencies, and health checks; it does not inspect Compose preview coverage.

A compiler or runtime-based solution would make `check` depend on a platform or SDK environment and would not be appropriate for the existing offline verifier. The plugin therefore extends its structural Kotlin scanner and reports only source locations and actionable guidance.

## Scope and policy

- Scan the same Kotlin source set already used by `verifyWeftPlugins`; the existing defaults continue to exclude `build`, generated code, and test source sets.
- Treat every concrete function declaration annotated with `@Composable` as preview-required by default. This deliberately fails closed: source scanning cannot reliably infer whether a composable renders UI from its body without a Kotlin compiler frontend.
- A composable function with a body or expression body is concrete. Abstract, `expect`, declaration-only, and composable function-type values are not preview targets.
- A preview is valid when a function is annotated with both `@Preview` and `@Composable`, or when a `@Preview @Composable` function directly calls the target composable. The annotation matcher accepts qualified annotations whose simple name is `Preview`, so AndroidX and Compose Multiplatform preview imports work without hard-coding an import.
- A target with parameters should normally be covered by a `*Preview` wrapper that supplies deterministic fake state, fake Weft capabilities, and sample data. The wrapper may live in another scanned Kotlin source file.
- Non-UI helpers, abstract/provider contracts, and platform/SDK adapters that cannot render in a preview use the standard Kotlin suppression `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` at function or file level. The suppression is an explicit, reviewable exception; it is not a global opt-out. The skill and error message require a reason next to the suppression.
- The check remains offline and runs through `verifyWeftPlugins`, which is already wired into `check`.

## Source analysis model

Extend the existing source model with:

- concrete composable declarations: function name, source location, and whether the preview suppression applies;
- preview declarations: function name, source location, and the simple function names directly invoked by its body;
- missing preview findings: the target declaration and a stable reason for reporting.

The structural parser will:

1. Find Kotlin function declarations and their preceding annotations/modifiers.
2. Recognize `@Composable`, `@Preview` (including qualified forms), and the exact Weft suppression name.
3. Determine whether a function has a body/expression body without attempting type resolution.
4. Read the matching function body and collect direct call names for preview-to-target coverage.
5. Ignore annotations on composable function-type parameters and non-function declarations.

The analyzer will join declarations across scanned files. A target is covered by its own preview annotation or by any scanned preview function that directly invokes its name. Ambiguous or indirect composition remains intentionally conservative; the documented suppression is the escape hatch for SDK/adapter boundaries.

## Gradle plugin behavior

`WeftPluginsVerifyTask` will include preview findings in the existing offline validity result and failure report. No new network task is introduced and no Compose runtime is loaded.

Failure output will include:

- the number of missing previews;
- each composable name and `file:line`;
- a wrapper example using `@Preview @Composable`;
- the exact suppression name and a reminder to document why the target is not previewable.

The successful log will include the number of composables and previews analyzed. Existing plugin checks and secret-redaction guarantees remain unchanged.

## Skill and documentation changes

Update the packaged `weft-app-builder` skill to make preview coverage part of implementation and review:

- add the preview rule to the required UI baseline;
- require deterministic preview data and fake runtime/capabilities, never production credentials or network calls;
- require a wrapper for parameterized screens/components;
- require the suppression with a reason for non-previewable infrastructure;
- add preview coverage to the completion/review checklist and validation commands.

Update `:weft-gradle-plugin/AGENTS.md` and the repository README's plugin section so consumers see the rule, suppression, and offline verification behavior.

## Testing strategy

Add analyzer tests before implementation for:

1. a composable with a direct `@Preview` wrapper passes;
2. a composable with no preview fails and reports its location;
3. a parameterized target covered by a cross-file wrapper passes;
4. a target annotated with `@Preview` itself passes;
5. a function without a body and a composable function-type value are ignored;
6. function-level and file-level Weft suppressions pass;
7. `@Preview` on a non-composable function does not count;
8. comments and string literals containing `@Composable` or `@Preview` do not create findings.

Run the existing Gradle plugin tests, plugin validation, repository harness verification, and the full Gradle verification task. The final PR must show the new tests failing before the implementation and passing afterward.

## Alternatives considered

1. **Require an explicit UI annotation.** This has fewer false positives but allows an unannotated UI composable to silently skip preview coverage; it weakens the requested default.
2. **Infer UI from calls in the function body.** This avoids suppressions but is brittle for custom composables, function references, wrappers, and platform adapters; it will miss exactly the code the policy is meant to protect.
3. **Require every concrete composable and allow narrow documented suppression.** This is the selected design because it is fail-closed, compiler-independent, and reviewable.

## Acceptance criteria

- `verifyWeftPlugins` fails offline when a concrete unsuppressed `@Composable` lacks preview coverage.
- A direct or cross-file `@Preview @Composable` wrapper with fake data passes.
- Suppressions are narrow, explicit, and visible in the report guidance.
- Existing capability, credential, secret, dependency, and health-check behavior remains green.
- The skill, plugin guide, and README describe the same rule.
