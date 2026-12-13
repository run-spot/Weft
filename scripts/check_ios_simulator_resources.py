#!/usr/bin/env python3
"""Keep the Xcode-less iOS simulator demo bundle shipping Compose Multiplatform resources.

Montage loads its Pretendard fonts and vector icons through Compose Resources from
`<App>.app/compose-resources/composeResources/...`. Standard Xcode builds populate that directory
through Compose Multiplatform's `syncComposeResourcesForIos` task, whereas `demo/iosApp` assembles
`WeftDemo.app` directly from a Kotlin/Native `binaries.executable` inside `syncIosSimulatorApp`.

Without `libs.plugins.compose.multiplatform` and copying `iosSimulatorArm64AggregateResources` into
`compose-resources/`, the simulator app compiles and signs cleanly but crashes on first composition
with `org.jetbrains.compose.resources.MissingResourceException`.

Run directly, or through `./scripts/verify.sh`.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
IOS_APP_BUILD = ROOT / "demo" / "iosApp" / "build.gradle.kts"


def fail(message: str) -> None:
    print(f"FAIL {message}")
    sys.exit(1)


def main() -> None:
    if not IOS_APP_BUILD.is_file():
        fail(f"missing {IOS_APP_BUILD.relative_to(ROOT)}")
    text = IOS_APP_BUILD.read_text(encoding="utf-8")

    plugins_match = re.search(r"plugins\s*\{(?P<body>[^}]*)\}", text)
    if not plugins_match:
        fail("demo/iosApp/build.gradle.kts has no plugins block")
    plugins_body = plugins_match.group("body")
    if (
        "libs.plugins.compose.multiplatform" not in plugins_body
        and 'id("org.jetbrains.compose")' not in plugins_body
    ):
        fail(
            "demo/iosApp/build.gradle.kts must apply libs.plugins.compose.multiplatform so "
            "iosSimulatorArm64AggregateResources collects Compose Resources (such as Montage fonts)"
        )

    sync_match = re.search(
        r'val\s+syncIosSimulatorApp\s*=\s*tasks\.register<Sync>\("syncIosSimulatorApp"\)\s*\{(?P<body>.*?)\n\}',
        text,
        re.DOTALL,
    )
    if not sync_match:
        fail("demo/iosApp/build.gradle.kts has no syncIosSimulatorApp Sync task")
    sync_body = sync_match.group("body")

    if "iosSimulatorArm64AggregateResources" not in sync_body:
        fail(
            "syncIosSimulatorApp must wire iosSimulatorArm64AggregateResources into the simulator "
            "bundle; otherwise Montage throws MissingResourceException on first composition"
        )
    if 'into("compose-resources")' not in sync_body:
        fail(
            'syncIosSimulatorApp must copy aggregated Compose Resources into("compose-resources") '
            "inside the .app bundle"
        )

    print("OK demo/iosApp bundles Compose Resources into WeftDemo.app/compose-resources")


if __name__ == "__main__":
    main()
