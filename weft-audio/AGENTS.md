# `:weft-audio` Namespace

## Role

`:weft-audio` is a Gradle namespace with no publication artifact. Each audio capability lives in
its own nested KMP leaf so consumers install only the audio engine they need. The provider-neutral
contract lives in `:weft-core`'s `run.thespot.weft.core.audio` package, and exactly one audio engine
may be installed per runtime.

## Rules

- Keep this namespace free of a build file, sources, and publication metadata.
- Keep platform players in the leaf's `androidMain`, `iosMain`, `jvmMain`, or `wasmJsMain` source set.
- Keep platform framework types out of common audio contracts.
- Add each leaf to root verification, release publication, the BOM, and the capability registry.
- Follow [the repository guide](../AGENTS.md) for shared module and verification rules.

## Verification

- Do not run `:weft-audio:check` or publish the namespace project.
- Verify the leaf with `./gradlew :weft-audio:system:check`.
