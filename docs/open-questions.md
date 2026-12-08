# Open questions

Resolve these before public project operations or a real library release.

## Project operations

- Should Weft skills target Codex only, or should we validate compatibility with other Agent Skills hosts?

## Templates

- Should the first buildable template share all UI with CMP or use Kotlin platform-specific UI over a shared KMP core?
- Which minimum iOS, Android SDK, and Xcode versions match the intended users?
- Which Kotlin/KSP/Ktorfit, Koin Compiler Plugin, design-system (Montage, Compose Material 3, MIUIX), Compose, Gradle, and AGP tuple passes Android and iOS CI for the required app stack?
- For the first Spring auth template, should Weft host Spring Authorization Server or document an external PKCE-capable OIDC issuer as the default?
- Should client/server contracts come from shared KMP source, generated OpenAPI, or a separate contract module?
- Which Supabase authentication and data-access capabilities should `weft-login` cover first without adding a direct Supabase SDK dependency to apps?

## Bridge library

- Who owns ongoing Central Portal access, signing-key rotation, and release credential maintenance?
- Which iOS Swift SDK and Android SDK should the first pilot connect?
- Should compatibility with an Android API preserve behavior only, or also naming and call shape?
- Which Android minSdk and iOS deployment target should the first released artifacts support?
- How should the SwiftPM package repository and XCFramework hosting be managed?
- Which SDK pair should the first SwiftPM import pilot support, and what Objective-C-visible façade does its Swift API require?
- Which KGP version should a SwiftPM-backed bridge use? The reviewed SwiftPM guide is Alpha and names KGP 2.5.0, and the KMP/AGP 9+ bridge baseline now pins KGP 2.5.0 as well. What remains open is whether the SwiftPM import itself works on that tuple and whether exporting a KMP module that uses it as a Swift package works.

## Version policy

- Should only officially compatible tuples be marked stable while unverified versions remain candidates?
- Who owns the compatibility matrix and how often should it be reviewed?
