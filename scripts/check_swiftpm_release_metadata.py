#!/usr/bin/env python3
"""Release gate for published `swiftpm-metadata.json` package references.

The Kotlin Gradle plugin builds each published `-swiftpm-metadata.json` from the module's
`swiftPMDependencies` DSL. A `localSwiftPackage(...)` declaration records the build machine's
absolute path (the 0.5.1 release published
`/Users/runner/work/Weft/Weft/weft-billing/iosInterop/WeftBillingKit`), and a remote Maven consumer
cannot resolve that path. A module that ships its own checked-in Swift package therefore declares
`https://github.com/run-spot/Weft.git` at its release tag whenever `VERSION_NAME` is not a
SNAPSHOT, the same switch `:weft-live` and `:weft-designsystem:montage` use, and the root
`Package.swift` catalog has to export the product at that tag.

Rules:

1. A module build file that declares `localSwiftPackage(` must also declare the remote
   `run-spot/Weft` package and read `VERSION_NAME`, so a release build cannot publish a local path.
2. Every `product("X", ...)` of a `run-spot/Weft` package must exist as a library product in the
   root `Package.swift` catalog.
3. Every target path in the root catalog must exist in the tree, so the tag can resolve the package.

A module that must publish a local package on purpose carries
`WEFT_ALLOW_LOCAL_SWIFT_PACKAGE: <reason>` in its build file.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ROOT_MANIFEST = ROOT / "Package.swift"
SKIP_DIRECTORIES = {"demo", "build-logic", "build", ".gradle", ".git", "plugins"}
WEFT_PACKAGE_URL = "run-spot/Weft.git"
ALLOW_MARKER_RE = re.compile(r"WEFT_ALLOW_LOCAL_SWIFT_PACKAGE\s*:\s*(?![-\s>]*$)\S+")
LOCAL_PACKAGE_RE = re.compile(r"\blocalSwiftPackage\s*\(")
REMOTE_PACKAGE_RE = re.compile(r"\bswiftPackage\s*\(")
PRODUCT_RE = re.compile(r'product\(\s*"([^"]+)"')
LIBRARY_RE = re.compile(r'\.library\(\s*name\s*:\s*"([^"]+)"')
TARGET_PATH_RE = re.compile(r'\.target\(\s*name\s*:\s*"[^"]+"\s*,\s*path\s*:\s*"([^"]+)"', re.S)


def call_arguments(source: str, opening: int) -> str:
    """Return the text between the parentheses that open at `opening`."""
    depth = 0
    for index in range(opening, len(source)):
        character = source[index]
        if character == "(":
            depth += 1
        elif character == ")":
            depth -= 1
            if depth == 0:
                return source[opening + 1 : index]
    return source[opening + 1 :]


def swiftpm_block(source: str) -> str | None:
    marker = source.find("swiftPMDependencies")
    if marker < 0:
        return None
    opening = source.find("{", marker)
    if opening < 0:
        return None
    depth = 0
    for index in range(opening, len(source)):
        character = source[index]
        if character == "{":
            depth += 1
        elif character == "}":
            depth -= 1
            if depth == 0:
                return source[opening + 1 : index]
    return source[opening + 1 :]


def remote_package_arguments(block: str) -> list[str]:
    arguments: list[str] = []
    for match in REMOTE_PACKAGE_RE.finditer(block):
        call = call_arguments(block, match.end() - 1)
        if WEFT_PACKAGE_URL in call:
            arguments.append(call)
    return arguments


def module_build_files() -> list[Path]:
    files = []
    for path in ROOT.rglob("build.gradle.kts"):
        relative = path.relative_to(ROOT)
        if SKIP_DIRECTORIES.intersection(relative.parts[:-1]):
            continue
        files.append(path)
    return sorted(files)


def check_module(path: Path, catalog_products: set[str]) -> list[str]:
    failures: list[str] = []
    source = path.read_text(encoding="utf-8")
    block = swiftpm_block(source)
    if block is None:
        return failures
    relative = path.relative_to(ROOT)
    remote = remote_package_arguments(block)
    if LOCAL_PACKAGE_RE.search(block) and not ALLOW_MARKER_RE.search(source):
        if not remote:
            failures.append(
                f"{relative}: declares localSwiftPackage() without a remote "
                f"{WEFT_PACKAGE_URL} package, so the published swiftpm-metadata.json pins a "
                "build-machine path."
            )
        elif "VERSION_NAME" not in source:
            failures.append(
                f"{relative}: declares remote {WEFT_PACKAGE_URL} without reading VERSION_NAME, so "
                "the release tag cannot be selected."
            )
    for call in remote:
        for product in PRODUCT_RE.findall(call):
            if product not in catalog_products:
                failures.append(
                    f'{relative}: product "{product}" is missing from the root Package.swift '
                    "catalog, so a consumer cannot resolve it at the release tag."
                )
    return failures


def check_catalog() -> tuple[set[str], list[str]]:
    if not ROOT_MANIFEST.is_file():
        return set(), ["Package.swift: the root catalog is missing."]
    manifest = ROOT_MANIFEST.read_text(encoding="utf-8")
    failures: list[str] = []
    for path in TARGET_PATH_RE.findall(manifest):
        if not (ROOT / path).exists():
            failures.append(f"Package.swift: target path {path} does not exist in the tree.")
    return set(LIBRARY_RE.findall(manifest)), failures


def main() -> int:
    products, failures = check_catalog()
    for path in module_build_files():
        failures.extend(check_module(path, products))
    if failures:
        print("SwiftPM release metadata check failed:")
        for failure in failures:
            print(f"  - {failure}")
        return 1
    print(f"SwiftPM release metadata check passed ({len(products)} catalog products).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
