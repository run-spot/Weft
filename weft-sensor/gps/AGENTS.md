# `:weft-sensor:gps` Library

## Role

`weft-gps` provides a provider-neutral Kotlin `Flow` of OS location updates through `GpsPlugin`
across Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`).
Android uses `LocationManager`, Apple uses Core Location, Web uses `navigator.geolocation`, and
Desktop reports `LOCATION_UNAVAILABLE`. The artifact has no vendor SDK dependency.

## Entry points

- `Gps.kt` exposes the location `Flow` and the `GpsPlugin` contract, `GpsDistance.kt` computes haversine distances, and `GpsPlatform` is the platform boundary.
- `GpsPlatform.android.kt` (`LocationManager`) and `GpsPlatform.ios.kt` (Core Location) implement the mobile streaming adapters.
- `jvmMain` (`GpsPlatform.jvm.kt`) fails collection with `GpsFailureReason.LOCATION_UNAVAILABLE`, and `wasmJsMain` (`GpsPlatform.wasmJs.kt`) watches `navigator.geolocation` with a 250 ms polling loop and client-side distance filtering.
- `koin/` registers the contribution that installs `Gps`.

## Dependencies

- Depends on: `:weft-core` and Kotlin coroutines; it has no vendor SDK dependency.
- Depended on by: apps that read location; features reach it through the app composition root.
- Hierarchy: this leaf sits under [the repository guide](../../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** KMP Android, iOS, Desktop JVM 17, and `wasmJs` targets (`weft.kmp-library` plus `weft.kmp-desktop`) and Maven coordinates are configured; full POM validation pending.
- **M1 — Public contract:** location model, configuration, typed failures, and Weft plugin registration are present.
- **M2 — Platform adapters:** Android, iOS, Desktop JVM (`LOCATION_UNAVAILABLE`), and Web (`wasmJs` `navigator.geolocation`) implementations are present; runtime, permission, lifecycle, and device/browser validation pending.
- **M3 — Release candidate:** pending Android/iOS consumer builds, device testing, background execution review, and published-consumer validation.

## Rules

- Keep `Context`, `Location`, `CLLocationManager`, and other platform types out of `commonMain`.
- The Android app initializes the adapter with `initializeWeftGps(applicationContext)` before collecting.
- The app declares location permissions and requests them; the library only checks authorization and reports typed failures.
- Desktop JVM must fail collection with `GpsFailureReason.LOCATION_UNAVAILABLE` rather than emitting fake coordinates; Web location requires a secure context (`https` or `localhost`) and clears its browser `watchPosition` session on flow cancellation.
- Collection starts native updates and cancellation removes the listener.
- Do not claim raw GNSS-only data, exact sampling intervals, or background tracking guarantees.
- Do not upload or persist location data in this capability library.
- Expose `Gps` through a Koin `WeftContribution`; keep direct `Weft { install(Gps) }` available.
- Do not stage a Maven Central release before M3 and consumer validation.

## Verification

- `./gradlew :weft-sensor:gps:compileKotlinJvm :weft-sensor:gps:compileKotlinWasmJs :weft-sensor:gps:jvmTest`
- `./gradlew :weft-sensor:gps:check`
- `./gradlew :weft-sensor:gps:checkPomFileForKotlinMultiplatformPublication`

See [`docs/architecture/sensors.md`](../../docs/architecture/sensors.md) for integration and
permission setup.
