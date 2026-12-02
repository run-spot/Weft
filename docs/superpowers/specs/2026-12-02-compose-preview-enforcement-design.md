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
- Recognized annotation identities are exactly `androidx.compose.runtime.Composable`, `androidx.compose.ui.tooling.preview.Preview`, and the legacy `org.jetbrains.compose.ui.tooling.preview.Preview`. The resolver handles fully qualified names, direct imports and import aliases, plus source-declared typealias chains that resolve to those identities. It does not infer external library aliases; the skill therefore requires canonical imports.
- A preview covers a target when the target itself has both recognized annotations, or when a scanned `@Preview @Composable` function directly calls it by an unqualified name. The scanner accepts that call only when the simple function name is unique across scanned declarations and resolves through same-package visibility or a direct explicit import. Qualified calls, wildcard-only cross-package calls, overloads, and other ambiguous names are uncovered rather than guessed.
- A target with parameters should normally be covered by a `*Preview` wrapper that supplies deterministic fake state, fake Weft capabilities, and sample data. The wrapper may live in another scanned Kotlin source file.
- Non-UI helpers, abstract/provider contracts, and platform/SDK adapters that cannot render in a preview use the standard Kotlin suppression `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` on that function only. It counts only with a non-empty `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` comment on the immediately preceding line; blank lines, intervening comments, file-level suppression, and class-level suppression do not exempt functions.
- The source scanner verifies structural annotation/call coverage, not preview execution or preview data safety. Deterministic fake data, fake Weft state, and no credentials, network, clock, or device-dependent behavior are authoring/review requirements; `verifyWeftPlugins` does not prove those properties.
- The check remains offline and runs through `verifyWeftPlugins`, which is already wired into `check`.

## Source analysis model

Extend the existing source model with package/import/typealias declarations and:

- all structurally discovered functions: function name, package, owner path, source location, concrete/body status, function-level suppression status, annotations, and direct call sites;
- source imports, source typealiases, and local declared types needed to resolve annotation identities and direct calls;
- missing preview findings: the target declaration and a stable reason for reporting.

The structural parser will:

1. Find Kotlin function declarations and their preceding annotations/modifiers, tracking package and containing owner scopes.
2. Resolve `@Composable`, `@Preview` (including supported aliases), and the exact Weft suppression marker without accepting file-level opt-outs.
3. Determine whether a function has a body/expression body without attempting Kotlin compiler/type resolution; ignore declaration-only, abstract, and `expect` declarations.
4. Read each body and collect direct call sites while excluding nested local declarations, qualified calls, annotations, and non-call syntax.
5. Ignore annotations on composable function-type parameters and non-function declarations.

The analyzer will join declarations across scanned files. A target is covered by its own recognized preview annotation or by a scanned preview function that directly invokes its unique name through supported visibility. Ambiguous or indirect composition remains intentionally conservative; the documented suppression is the escape hatch for SDK/adapter boundaries.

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

1. a composable with a direct `@Preview @Composable` wrapper passes;
2. a composable with no preview fails and reports its location;
3. a parameterized target covered by a cross-file wrapper passes;
4. a target annotated with both `@Preview` and `@Composable` itself passes;
5. a function without a body and a composable function-type value are ignored;
6. a non-empty adjacent function suppression passes; reasonless, empty, non-adjacent, file-level, and class-level suppressions do not;
7. imported source typealias chains resolve across packages to the canonical Compose identities;
8. same-name overloads, same-name functions in different owners/packages, and ambiguous imports cannot falsely establish preview coverage;
9. `@Composable` on a function-type parameter is not a function annotation, and `@Preview` on a non-composable function does not count;
10. the Gradle task reports a missing preview, reports coverage counts on success, and does not call a configured health-check endpoint;
11. comments and string literals containing `@Composable` or `@Preview` do not create findings.

Run the existing Gradle plugin tests, plugin validation, repository harness verification, and the full Gradle verification task. The final PR must show the new tests failing before the implementation and passing afterward.

## Alternatives considered

1. **Require an explicit UI annotation.** This has fewer false positives but allows an unannotated UI composable to silently skip preview coverage; it weakens the requested default.
2. **Infer UI from calls in the function body.** This avoids suppressions but is brittle for custom composables, function references, wrappers, and platform adapters; it will miss exactly the code the policy is meant to protect.
3. **Require every concrete composable and allow narrow documented suppression.** This is the selected design because it is fail-closed, compiler-independent, and reviewable.

## Acceptance criteria

- `verifyWeftPlugins` fails offline when a concrete unsuppressed `@Composable` lacks preview coverage.
- A direct or cross-file `@Preview @Composable` wrapper with a unique supported direct call passes. Fake-data and offline authoring constraints are reviewed separately and are not guaranteed by the structural scanner.
- Suppressions are narrow, explicit, and visible in the report guidance.
- Ambiguous function names, overloads, and owners cannot be mistaken for preview coverage.
- Existing capability, credential, secret, dependency, and health-check behavior remains green.
- The skill, plugin guide, and README describe the same rule.
