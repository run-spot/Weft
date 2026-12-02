# Compose Preview Enforcement Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every concrete unsuppressed `@Composable` in scanned Weft source require direct `@Preview` coverage, and teach the Weft app-builder skill to create and review those previews.

**Architecture:** Extend the existing compiler-independent Kotlin structural scanner rather than introducing a Compose runtime or compiler dependency. The parser emits composable and preview declarations, the analyzer joins coverage across files, and the existing offline `verifyWeftPlugins` task reports missing coverage alongside plugin wiring and secret findings. Use a narrow Kotlin `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` escape hatch for non-previewable infrastructure.

**Tech Stack:** Kotlin/JVM Gradle plugin, Kotlin structural source scanner, Kotlin test, Gradle TestKit-style plugin tests, Markdown skill/docs, existing `./gradlew` and `./scripts/verify.sh` harness.

---

## File map

- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftModel.kt` to represent concrete composables, preview declarations, and missing-preview findings.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftSourceParser.kt` to parse function annotations, concrete function bodies, direct preview calls, and exact suppressions.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzer.kt` to aggregate declarations across files and compute coverage.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftReport.kt` to render stable, actionable preview failures.
- Modify `weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/WeftPluginsVerifyTask.kt` to include preview counts in successful task output and the existing validity gate.
- Modify `weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzerTest.kt` with red/green coverage and parser edge-case tests.
- Modify `plugins/weft-app-builder/skills/weft-app-builder/SKILL.md` with mandatory preview creation, fake data/runtime rules, suppression guidance, and completion checks.
- Modify `weft-gradle-plugin/AGENTS.md` and `README.md` to document the same offline policy and suppression.
- Preserve the committed design at `docs/superpowers/specs/2026-12-02-compose-preview-enforcement-design.md`.

## Chunk 1: Red tests and source model contract

### Task 1: Add failing analyzer tests

**Files:**
- Modify: `weft-gradle-plugin/src/test/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzerTest.kt`

- [ ] **Step 1: Add the minimal missing-preview test**

Add a test with one concrete function:

```kotlin
@Test
fun failsWhenComposableHasNoPreview() {
    val analysis = analyze(
        "src/commonMain/kotlin/Screen.kt" to """
            @Composable
            fun Screen() {
                Text("Hello")
            }
        """.trimIndent(),
    )

    assertFalse(analysis.isValid)
    assertEquals("Screen", analysis.missingPreviews.single().name)
    assertEquals("src/commonMain/kotlin/Screen.kt:2", analysis.missingPreviews.single().location.toString())
}
```

Use the repository's existing `analyze(...)` helper and assertions. Do not change production code first.

- [ ] **Step 2: Run the focused test and verify the expected RED failure**

Run:

```bash
./gradlew :weft-gradle-plugin:test --tests 'run.thespot.weft.gradle.analysis.WeftPluginAnalyzerTest.failsWhenComposableHasNoPreview'
```

Expected: compilation/test failure because `missingPreviews` and the parser model do not exist yet. If the test passes or fails for an unrelated syntax reason, correct the test before implementation.

- [ ] **Step 3: Add the remaining behavior-first tests**

Add tests for:

- a `@Preview @Composable` wrapper that directly calls a parameterized target;
- a target annotated directly with `@Preview`;
- a wrapper in another scanned source file;
- function-level and file-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")`;
- declaration-only/abstract/`expect` composables being ignored;
- a `@Composable` function-type value not becoming a target;
- `@Preview` without `@Composable` not counting;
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

Represent a composable declaration with its simple name, `SourceLocation`, concrete/body status, and suppression state. Represent a preview declaration with its name, `SourceLocation`, `@Composable` status, and direct call names. Represent a missing target as the composable declaration. Add default-empty fields to `ParsedFile` so existing parser behavior remains source-compatible.

- [ ] **Step 2: Implement structural function discovery**

Use the existing sanitized source and bracket helpers to find function declarations and their matching parameter/body spans. Recognize `@Composable`, `@Preview` (simple or qualified), and exact suppression annotations in the declaration prefix. Treat block-bodied and expression-bodied functions as concrete; ignore declaration-only, `abstract`, and `expect` functions. Do not treat `@Composable` appearing in a function-type parameter or string/comment as a function annotation.

- [ ] **Step 3: Implement direct preview call extraction**

For each `@Preview @Composable` declaration, scan only its body for identifier calls. Keep names rather than attempting type resolution; cross-file matching happens in the analyzer. A target that carries `@Preview` itself is covered without a body call.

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

Aggregate all parsed composables and previews. A concrete target is missing when it is not suppressed, is not directly annotated with `@Preview`, and no composable preview declaration directly calls its name. Include `missingPreviews` in `WeftAnalysis.isValid`. Preserve all existing missing-plugin, credential, secret, and health-check behavior.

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

- [ ] **Step 4: Run the focused tests and existing plugin tests**

```bash
./gradlew :weft-gradle-plugin:test --tests 'run.thespot.weft.gradle.analysis.WeftPluginAnalyzerTest'
./gradlew :weft-gradle-plugin:test
```

Expected: all tests pass with zero failures.

- [ ] **Step 5: Commit the analyzer/task slice**

```bash
git add weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftPluginAnalyzer.kt \
  weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/analysis/WeftReport.kt \
  weft-gradle-plugin/src/main/kotlin/run/thespot/weft/gradle/WeftPluginsVerifyTask.kt
git commit -m "feat(plugin): enforce Compose preview coverage"
```

### Task 4: Update skill and repository guidance

**Files:**
- Modify: `plugins/weft-app-builder/skills/weft-app-builder/SKILL.md`
- Modify: `weft-gradle-plugin/AGENTS.md`
- Modify: `README.md`

- [ ] **Step 1: Add the implementation rule to the app-builder skill**

State that every concrete UI composable gets a direct `@Preview` or a `*Preview` wrapper, parameterized previews use deterministic sample data/fake Weft runtime, and preview code never uses network calls or production credentials. State that non-previewable infrastructure requires the exact suppression plus a reason.

- [ ] **Step 2: Add review and completion checks**

Require the skill to inspect preview coverage during review and run `./gradlew verifyWeftPlugins`/the module `check` before claiming completion. Keep the existing full Android/iOS validation requirements unchanged.

- [ ] **Step 3: Document plugin behavior**

Update the plugin guide and README to describe the offline scanner, direct/cross-file wrapper coverage, ignored source sets, suppression, and actionable failure output. Keep repository content in English.

- [ ] **Step 4: Run repository documentation verification**

```bash
./scripts/verify.sh
```

Expected: profile, skill frontmatter, Markdown links, and harness checks pass.

- [ ] **Step 5: Commit docs**

```bash
git add plugins/weft-app-builder/skills/weft-app-builder/SKILL.md \
  weft-gradle-plugin/AGENTS.md README.md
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

- [ ] **Step 2: Request an independent code review**

Give the reviewer the base SHA `origin/main`, current `HEAD`, the approved spec path, and the acceptance criteria. Fix all critical/important findings before publication.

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

- [ ] **Step 3: Merge only after CI is green**

Inspect the final PR head, mark ready if it was created as draft, and merge with the repository's normal method. Verify the remote PR state is `MERGED` and that the merged commit contains the expected feature head.

- [ ] **Step 4: Clean up only the feature worktree**

Remove `.worktrees/compose-preview-required` after the remote merge is verified. Preserve the original `/Users/easternkite/.openclaw/workspace/main/weft` worktree and its two uncommitted workflow changes.
