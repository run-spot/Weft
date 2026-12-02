# Compose Preview Enforcement Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every concrete unsuppressed `@Composable` in scanned Weft source require direct `@Preview` coverage, and teach the Weft app-builder skill to create and review those previews.

**Architecture:** Extend the existing compiler-independent Kotlin structural scanner rather than introducing a Compose runtime or compiler dependency. The parser emits composable and preview declarations, the analyzer joins coverage across files, and the existing offline `verifyWeftPlugins` task reports missing coverage alongside plugin wiring and secret findings. Use a narrow Kotlin `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` escape hatch for non-previewable infrastructure.

**Tech Stack:** Kotlin/JVM Gradle plugin, Kotlin structural source scanner, Kotlin test, Gradle `ProjectBuilder` task tests, Markdown skill/docs, existing `./gradlew` and `./scripts/verify.sh` harness.

---

## File map

- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftModel.kt` to represent package/import/typealias metadata, functions, owners, call sites, and preview findings.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftSourceParser.kt` to parse function annotations, package/import/typealias metadata, concrete function bodies, owner paths, direct calls, and exact function-only suppressions.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzer.kt` to resolve canonical Compose identities and aggregate declarations conservatively across files.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftReport.kt` to render stable, actionable preview failures.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/WeftPluginsVerifyTask.kt` to include preview counts in successful task output and the existing validity gate.
- Modify `weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzerTest.kt` with behavior-first coverage, annotation-resolution and ownership/ambiguity cases.
- Modify `weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/analysis/WeftSourceParserTest.kt` with parser range, function-type, call-site, suppression, and owner-boundary cases.
- Modify `weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/WeftGradlePluginTest.kt` with task failure/success/offline integration cases.
- Modify `plugins/weft-app-builder/skills/weft-app-builder/SKILL.md` with mandatory preview creation, fake data/runtime rules, suppression guidance, and completion checks.
- Modify `weft-gradle-plugin/AGENTS.md`, `README.md`, `docs/harness.md`, Weft app skills, the required-stack reference, and scaffold validation guidance to document the same offline policy and suppression.
- Keep the design and implementation plan synchronized with review findings and the actual scanner guarantees.

## Chunk 1: Red tests and source model contract

### Task 1: Add failing analyzer tests

**Files:**
- Modify: `weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzerTest.kt`

- [ ] **Step 1: Add the minimal missing-preview test**

Add a test with one concrete function. Start with the behavior assertion so RED is a real failed expectation, not a compile error:

```kotlin
@Test
fun failsWhenComposableHasNoPreview() {
    val analysis = analyze(
        "src/commonMain/kotlin/Screen.kt" to """
            import androidx.compose.runtime.Composable

            @Composable
            fun Screen() {
                Text("Hello")
            }
        """.trimIndent(),
    )

    assertFalse(analysis.isValid)
    assertTrue(WeftReport.offline(analysis).contains("Screen"))
    assertTrue(WeftReport.offline(analysis).contains("src/commonMain/kotlin/Screen.kt:4"))
}
```

Use the repository's existing `analyze(...)` helper and assertions. Do not change production code first.

- [ ] **Step 2: Run the focused test and verify the expected RED failure**

Run:

```bash
./gradlew :weft-gradle-plugin:test --tests 'run.thespot.weft.gradle.analysis.WeftPluginAnalyzerTest.failsWhenComposableHasNoPreview'
```

Expected: the assertion that analysis is invalid fails because the current verifier does not yet enforce Compose preview coverage. A compile or fixture failure is not an acceptable RED result.

- [ ] **Step 3: Add the remaining behavior-first tests**

Add tests for:

- a `@Preview @Composable` wrapper that directly calls a parameterized target;
- a target annotated directly with both `@Preview` and `@Composable`;
- a wrapper in another scanned source file;
- a function-level suppression with a non-empty adjacent reason, and negative tests for empty/missing/non-adjacent reasons and file-level suppression;
- declaration-only/abstract/`expect` composables being ignored;
- `@Composable` on a function-type parameter or value not becoming a target;
- `@Preview` without `@Composable` not counting;
- canonical annotations resolving through direct imports, import aliases, and same-/cross-package source typealias chains;
- same-name functions in different owners/packages, overloads, qualified calls, wildcard-only imports, and ambiguous imports not creating false coverage;
- unresolved source typealiases producing actionable unsupported-alias guidance, while resolvable non-Compose aliases are ignored;
- comments and string literals not creating annotations or calls;
- a preview failure report containing the target location, wrapper example, and suppression name without changing existing report sections.

- [ ] **Step 4: Commit the red tests**

```bash
git add weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzerTest.kt
git commit -m "test(plugin): define Compose preview coverage"
```

### Task 2: Add the source model and parser implementation

**Files:**
- Modify: `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftModel.kt`
- Modify: `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftSourceParser.kt`

- [ ] **Step 1: Add model types and `ParsedFile` fields**

Add default-empty `ParsedFile` metadata for package name, direct imports, source typealiases, and declared class/interface types. Represent all functions with simple name, package, owner path, source location, concrete/body status, valid function-only suppression state, annotations, and direct call sites. Represent missing targets and unsupported source annotation aliases explicitly.

- [ ] **Step 2: Implement structural function discovery**

Use the existing sanitized source and bracket helpers to find function declarations and their matching parameter/body spans. Record package/import/typealias metadata and containing owner paths. Resolve only the canonical Compose identities (`androidx.compose.runtime.Composable`, AndroidX Preview, and legacy JetBrains Preview), through fully qualified names, direct imports/import aliases, or source typealias chains in scanned sources. Treat block-bodied and expression-bodied functions as concrete; ignore declaration-only, `abstract`, and `expect` functions. Do not treat `@Composable` on a function-type parameter/value or in a string/comment as a function annotation.

- [ ] **Step 3: Implement direct preview call extraction**

For each resolved `@Preview @Composable` declaration, scan only its body for direct call sites and retain qualification/location metadata. Do not let nested local declarations, qualified calls, annotation arguments, or type syntax count as direct calls. A target with both recognized annotations is covered without a body call.

- [ ] **Step 4: Run the focused analyzer tests and confirm GREEN for parser/model cases**

```bash
./gradlew :weft-gradle-plugin:test --tests 'run.thespot.weft.gradle.analysis.WeftPluginAnalyzerTest'
```

Expected: all preview tests and the pre-existing analyzer tests pass. Fix production code, not assertions, for failures.

- [ ] **Step 5: Commit the parser/model slice**

```bash
git add weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftModel.kt \
  weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftSourceParser.kt
git commit -m "feat(plugin): parse Compose preview declarations"
```

## Chunk 2: Analysis, reporting, and Gradle wiring

### Task 3: Compute preview coverage and report failures

**Files:**
- Modify: `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzer.kt`
- Modify: `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftReport.kt`
- Modify: `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/WeftPluginsVerifyTask.kt`

- [ ] **Step 1: Add analyzer coverage logic**

Aggregate all parsed functions and resolve annotation identities using each file's imports/package and the scanned source typealias graph. A concrete target is missing when it lacks a valid function-only suppression, does not itself carry both recognized annotations, and no scanned composable preview directly calls it by a unique simple name. Resolve same-package calls or direct explicit cross-package imports only; treat duplicate names, overloads, conflicting imports, qualified calls, and wildcard-only cross-package references as uncovered. Include missing previews and unsupported unresolved source annotation aliases in `WeftAnalysis.isValid`. Preserve all existing missing-plugin, credential, secret, and health-check behavior.

- [ ] **Step 2: Render a dedicated preview section**

Add a report section with one line per missing target:

```text
Weft Compose preview verification failed: N composable(s) have no preview.
- `Screen` at src/commonMain/kotlin/Screen.kt:2 has no @Preview coverage.
  Add @Preview @Composable fun ScreenPreview() { Screen(...) }, or suppress with
  @Suppress("WEFT_MISSING_COMPOSE_PREVIEW") and document why this code is not previewable.
```

Do not include source contents, credentials, or unrelated function bodies. Keep report section ordering deterministic.

- [ ] **Step 3: Update task output**

Include the number of composables and preview declarations analyzed in the successful `verifyWeftPlugins` lifecycle message. The task must continue to be offline and must fail through the existing `GradleException(WeftReport.offline(...))` path.

- [ ] **Step 4: Add task-level behavior tests**

Use `WeftGradlePluginTest` with `ProjectBuilder` to verify that the task fails with actionable preview guidance, succeeds for a deterministic sample preview and formats the coverage counts in its success summary, and never calls the configured health-check endpoint. The structural scanner does not prove data is fake or that preview code is network-free; review those authoring rules separately.

- [ ] **Step 5: Run the focused tests and existing plugin tests**

```bash
./gradlew :weft-gradle-plugin:test --tests 'run.thespot.weft.gradle.analysis.WeftPluginAnalyzerTest'
./gradlew :weft-gradle-plugin:test
```

Expected: all tests pass with zero failures.

- [ ] **Step 6: Commit the analyzer/task slice**

```bash
git add weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzer.kt \
  weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftReport.kt \
  weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/WeftPluginsVerifyTask.kt
git commit -m "feat(plugin): enforce Compose preview coverage"
```

### Task 4: Update skill and repository guidance

**Files:**
- Modify: `plugins/weft-app-builder/skills/weft-app-builder/SKILL.md`
- Modify: `plugins/weft-app-builder/skills/weft-app-builder/references/required-stack.md`
- Modify: `skills/weft-architect/SKILL.md`, `skills/weft-review/SKILL.md`, and `skills/weft-scaffold/SKILL.md`
- Modify: `weft-gradle-plugin/AGENTS.md`
- Modify: `README.md`
- Modify: `docs/harness.md` and `scripts/weft.py` scaffold policy guidance

- [ ] **Step 1: Add the implementation rule to the app-builder skill**

State that every concrete UI composable gets a direct `@Preview` or a `*Preview` wrapper, parameterized previews use deterministic sample data/fake Weft runtime, and preview code never uses network calls or production credentials. State that non-previewable infrastructure requires the exact suppression plus a reason.

- [ ] **Step 2: Add review and completion checks**

Require the skill to inspect preview coverage during review and run `./gradlew verifyWeftPlugins`/the module `check` before claiming completion. Keep the existing full Android/iOS validation requirements unchanged.

- [ ] **Step 3: Document plugin behavior**

Update the plugin guide, harness, README, and app-builder references to describe the offline scanner, supported annotation identities, ambiguity-safe direct/cross-file wrapper coverage, ignored source sets, function-only reasoned suppression, and actionable failure output. Say explicitly that deterministic fake data/network-free preview behavior is an authoring/review rule, not a static-analysis guarantee. Keep repository content in English.

- [ ] **Step 4: Run repository documentation verification**

```bash
./scripts/verify.sh
```

Expected: profile, skill frontmatter, Markdown links, and harness checks pass.

- [ ] **Step 5: Commit docs**

```bash
git add plugins/weft-app-builder/skills/weft-app-builder/SKILL.md \
  plugins/weft-app-builder/skills/weft-app-builder/references/required-stack.md \
  skills/weft-architect/SKILL.md skills/weft-review/SKILL.md skills/weft-scaffold/SKILL.md \
  weft-gradle-plugin/AGENTS.md README.md docs/harness.md scripts/weft.py
git commit -m "docs: require Compose previews in Weft apps"
```

## Chunk 3: Review and full verification

### Task 5: Review the complete change

- [ ] **Step 1: Inspect the complete diff and history**

```bash
git status --short --branch
git diff origin/main...HEAD --stat
git diff origin/main...HEAD --check
git log --oneline --decorate origin/main..HEAD
```

Confirm that only the approved spec, plan, plugin, tests, skill, and documentation changed.

- [ ] **Step 2: Review against the accepted spec and feedback**

Review the change against the accepted spec, including unique-name/owner-aware coverage, canonical annotation identity resolution, function-only reasoned suppression, parser boundary cases, task-level behavior, and existing offline/security behavior. Fix all critical/important findings before publication; do not treat deterministic-data guidance as something the scanner verifies.

- [ ] **Step 3: Run the complete verification set**

```bash
./gradlew :weft-gradle-plugin:test
./gradlew :weft-gradle-plugin:validatePlugins
./gradlew :weft-gradle-plugin:check
./scripts/verify.sh
./gradlew verify
```

Expected: every command exits 0. If an environment-specific Apple or publication check is unavailable, report the exact command and blocker rather than claiming full verification.

- [ ] **Step 4: Commit any review fixes and verify again**

Run `git diff --check` and the affected test command after every fix. Do not amend unrelated existing commits.

### Task 6: Publish, wait for CI, and merge

- [ ] **Step 1: Push the feature branch and open a PR**

Use the repository's managed GitHub publisher with the worktree path, title `feat: require Compose previews in Weft verification`, and a body that links the design/plan and lists local validation. Do not publish the unrelated dirty local-main workflow edits.

- [ ] **Step 2: Verify the PR head and checks**

Inspect the returned PR URL, head branch, head commit, state, and required checks. If CI fails, patch the feature branch, push, and re-run the affected checks.

- [ ] **Step 3: Merge only after all required gates are satisfied**

Inspect the final PR head and applicable branch-protection rules, required checks, and review approvals. Mark ready if it was created as draft. Merge only with verified maintainer authorization and after all required gates pass; green CI alone is not sufficient. Verify the remote PR state is `MERGED` and that the merged commit contains the expected feature head.

- [ ] **Step 4: Preserve worktrees unless cleanup is explicitly authorized**

Do not remove worktrees as an incidental part of merging. Preserve the original `/Users/easternkite/.openclaw/workspace/main/weft` worktree and its unrelated uncommitted workflow changes; only remove the feature worktree after explicit cleanup authorization and confirming it is clean and merged.
