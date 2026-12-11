#!/usr/bin/env python3
"""Keep the demo pinned to one published release, and to the one the CHANGELOG says shipped.

`demo/` is a separate build that consumes the published libraries from Maven Central instead of this
checkout, so its pins are the only place that says *which* release a consumer actually gets. Two
drifts have already happened because nothing read them:

- PR #129's demo cards called `WeftNavMotion`, the `motion` argument and `barLeavesWithScene`, which
  are 0.10.0 candidates, while the demo pinned 0.9.0. No job compiled the demo, so `main` went green
  with a demo that cannot compile against the release it names.
- The pins were left at `0.9.0` after `0.9.1` shipped, so «the demo exercises the release» was no
  longer true until a person noticed.

This check reads what the build files say and fails when the answer is not one release:

1. every `run.thespot.weft:<module>:<version>` coordinate in `demo/` names the same version;
2. `weft-bom` is pinned to the root `gradle.properties` `BOM_VERSION_NAME`, so the platform and the
   coordinates cannot disagree;
3. the demo's `versionName` is that same version, so the APK a tester installs is labelled with the
   release it exercises;
4. the pinned version is not older than the newest released `## [x.y.z]` entry in `CHANGELOG.md`.

A commit that bumps the pins ahead of a release passes: `[Unreleased]` is empty at that point, so the
newest released entry is still the previous version. Whether that version is *served* yet is a
different question — that is what the `demo` job in `verify.yml` answers, and it stays red for the
12 to 16 minutes between a publish workflow finishing and Maven Central answering (`0.9.0` was
served at +11m39s). Run `--check-published` to ask repo1 directly.

Run directly, or through `./scripts/verify.sh`.
"""

from __future__ import annotations

import os
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEMO = ROOT / "demo"
PROPERTIES = ROOT / "gradle.properties"
CHANGELOG = ROOT / "CHANGELOG.md"

# Both the coordinate and the platform BOM are published under this group.
GROUP = "run.thespot.weft"
BOM = "weft-bom"

# The demo consumes 19 distinct modules across 14 build files (39 coordinates on 0.9.1). A floor
# below that catches a rename or a regex that stopped matching anything, without pinning an exact
# count that a new demo module would have to edit here as well.
MIN_MODULES = 18
MIN_COORDINATES = 35

COORDINATE = re.compile(rf"{re.escape(GROUP)}:([a-z0-9-]+):([0-9A-Za-z.\-]+)")


def fail(message: str) -> None:
    print(f"FAIL {message}")
    sys.exit(1)


def semver(version: str) -> tuple[int, int, int]:
    parts = version.split(".")
    if len(parts) != 3 or not all(part.isdigit() for part in parts):
        fail(f"'{version}' is not a semantic version (expected major.minor.patch)")
    return int(parts[0]), int(parts[1]), int(parts[2])


# Gradle output, the Kotlin/Wasm toolchain's npm store and crash dumps are not inputs; walking them
# makes the check take minutes on a built tree instead of a second.
SKIP = {"build", ".gradle", "kotlin-js-store", "node_modules", ".kotlin"}


def build_files() -> list[Path]:
    files: list[Path] = []
    for current, directories, names in os.walk(DEMO):
        directories[:] = [name for name in directories if name not in SKIP]
        for name in names:
            if Path(name).suffix in {".kts", ".toml"}:
                files.append(Path(current) / name)
    files.sort()
    if not files:
        fail("demo/ has no Gradle build files; the pins cannot be read")
    return files


def coordinates(files: list[Path]) -> dict[str, dict[str, str]]:
    """module -> {version -> [where]} over every demo build file."""
    found: dict[str, dict[str, str]] = {}
    for path in files:
        for module, version in COORDINATE.findall(path.read_text(encoding="utf-8")):
            where = str(path.relative_to(ROOT))
            found.setdefault(module, {}).setdefault(version, where)
    if not found:
        fail(
            f"no {GROUP}:<module>:<version> coordinate found under demo/; the demo is supposed to "
            "consume the published libraries, not this checkout"
        )
    return found


def properties() -> dict[str, str]:
    values: dict[str, str] = {}
    for line in PROPERTIES.read_text(encoding="utf-8").splitlines():
        if line.startswith("#") or "=" not in line:
            continue
        key, _, value = line.partition("=")
        values[key.strip()] = value.strip()
    return values


def newest_released() -> tuple[str, str]:
    """The newest `## [x.y.z]` heading and its BOM, i.e. the release the CHANGELOG says shipped."""
    for line in CHANGELOG.read_text(encoding="utf-8").splitlines():
        match = re.match(r"^## \[(\d+\.\d+\.\d+)\](?:.*?`weft-bom:([0-9.]+)`)?", line)
        if match:
            return match.group(1), match.group(2) or ""
    fail("CHANGELOG.md has no released `## [x.y.z]` heading")


def check_published(version: str, modules: list[str], bom: str) -> None:
    base = "https://repo1.maven.org/maven2/run/thespot/weft"
    targets = [
        f"{base}/{module}/{version}/{module}-{version}.pom" for module in modules
    ] + [f"{base}/{BOM}/{bom}/{BOM}-{bom}.pom"]
    for url in targets:
        try:
            with urllib.request.urlopen(url, timeout=30) as response:  # noqa: S310 - fixed host
                status = response.status
        except urllib.error.HTTPError as error:
            status = error.code
        except OSError as error:
            fail(f"{url} could not be read: {error}")
        if status != 200:
            fail(f"{url} answered {status}; the demo pins a release Maven Central does not serve")
    print(f"OK {len(targets)} pinned artifacts are served by Maven Central for {version}")


def main() -> None:
    args = sys.argv[1:]
    unknown = [arg for arg in args if arg != "--check-published"]
    if unknown:
        fail(f"unknown argument(s): {' '.join(unknown)}")

    found = coordinates(build_files())

    if BOM not in found:
        fail(f"demo/ does not pin {GROUP}:{BOM}; the platform has to match the coordinates")
    bom_versions = found.pop(BOM)
    if len(bom_versions) != 1:
        fail(
            f"{GROUP}:{BOM} is pinned to more than one version: "
            + ", ".join(sorted(bom_versions))
        )
    bom = next(iter(bom_versions))

    versions = {version for pins in found.values() for version in pins}
    if len(versions) != 1:
        detail = "; ".join(
            f"{module} -> {', '.join(sorted(pins))}" for module, pins in sorted(found.items())
        )
        fail(f"demo/ pins more than one release: {detail}")
    version = next(iter(versions))
    pinned = semver(version)

    modules = sorted(found)
    count = sum(len(re.findall(COORDINATE, path.read_text(encoding='utf-8'))) for path in build_files())
    if len(modules) < MIN_MODULES or count < MIN_COORDINATES:
        fail(
            f"demo/ names only {len(modules)} modules in {count} coordinates; {MIN_MODULES} modules "
            f"in at least {MIN_COORDINATES} are expected, so the pins may have been dropped "
            "rather than moved"
        )

    values = properties()
    expected_bom = values.get("BOM_VERSION_NAME", "")
    if not expected_bom:
        fail("gradle.properties has no BOM_VERSION_NAME")
    if bom != expected_bom:
        fail(
            f"demo/ pins {GROUP}:{BOM}:{bom} but gradle.properties BOM_VERSION_NAME is "
            f"{expected_bom}; the demo would build against a different platform than this release"
        )

    android_app = (DEMO / "androidApp" / "build.gradle.kts").read_text(encoding="utf-8")
    names = re.findall(r"versionName\s*=\s*\"([^\"]+)\"", android_app)
    if names != [version]:
        fail(
            f"demo/androidApp versionName is {names or 'missing'}; it has to be \"{version}\", the "
            "release the demo's coordinates exercise"
        )

    released, released_bom = newest_released()
    if pinned < semver(released):
        fail(
            f"demo/ pins {version} but CHANGELOG.md records {released} as released; the demo would "
            f"keep exercising {version} after {released} shipped"
        )

    summary = (
        f"OK demo pinned to {version} — {len(modules)} modules in {count} coordinates, "
        f"{GROUP}:{BOM}:{bom} (gradle.properties agrees), versionName {version}"
    )
    if semver(version) > semver(released):
        summary += f", ahead of the released {released} (CHANGELOG has no entry yet)"
    else:
        summary += f", newest CHANGELOG release {released}"
    print(summary)

    if "--check-published" in args:
        check_published(version, modules, bom)


if __name__ == "__main__":
    main()
