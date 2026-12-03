#!/usr/bin/env python3
"""Unit tests for the Weft project harness CLI and dependency allowlist."""

from __future__ import annotations

import contextlib
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPTS_DIR = Path(__file__).resolve().parent
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

import weft  # noqa: E402


class DependencyPolicyTests(unittest.TestCase):
    def setUp(self) -> None:
        self.policy = json.loads(weft.DEPENDENCY_POLICY_PATH.read_text(encoding="utf-8"))

    def test_repository_policy_schema_is_valid(self) -> None:
        self.assertEqual(weft.verify_dependency_policy(), [])

    def test_approved_coordinates_match(self) -> None:
        approved = [
            ("run.thespot.weft", "weft-map"),
            ("run.thespot.weft", "weft-bom"),
            ("run.thespot.montage", "montage-kmp"),
            ("io.ktor", "ktor-client-core"),
            ("io.ktor", "ktor-serialization-kotlinx-json"),
            ("de.jensklingenberg.ktorfit", "ktorfit-lib"),
            ("org.jetbrains.kotlin", "kotlin-stdlib"),
            ("org.jetbrains.kotlinx", "kotlinx-coroutines-core"),
            ("org.jetbrains.compose.runtime", "runtime"),
            ("org.jetbrains.compose.ui", "ui"),
            ("org.jetbrains.androidx.lifecycle", "lifecycle-viewmodel-compose"),
            ("org.jetbrains.androidx.lifecycle", "lifecycle-runtime-compose"),
            ("androidx.compose.ui", "ui"),
            ("androidx.compose.material3", "material3"),
            ("androidx.activity", "activity-compose"),
            ("androidx.lifecycle", "lifecycle-runtime-ktx"),
            ("androidx.savedstate", "savedstate-ktx"),
            ("androidx.core", "core-ktx"),
        ]
        for group, artifact in approved:
            with self.subTest(coordinate=f"{group}:{artifact}"):
                self.assertTrue(weft.coordinate_is_approved(group, artifact, self.policy))

    def test_unapproved_coordinates_are_rejected(self) -> None:
        rejected = [
            ("run.thespot.weft", "other-lib"),
            ("run.thespot.montage", "montage-other"),
            ("io.ktor", "ktor-server-core"),
            ("io.github.jan-tennert.supabase", "auth-kt"),
            ("com.squareup.okhttp3", "okhttp"),
            ("org.jetbrains.compose.", "ui"),
            ("org.jetbrains.compose", "ui"),
            ("androidx.compose.", "ui"),
            ("org.jetbrains.androidx.lifecycle", "other-artifact"),
        ]
        for group, artifact in rejected:
            with self.subTest(coordinate=f"{group}:{artifact}"):
                self.assertFalse(weft.coordinate_is_approved(group, artifact, self.policy))


class ScaffoldAndProjectVerifyTests(unittest.TestCase):
    def setUp(self) -> None:
        self.profiles = weft.load_profiles()

    def test_all_profiles_scaffold_and_verify(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            for profile_id, profile in self.profiles.items():
                with self.subTest(profile=profile_id):
                    output = Path(tmp) / profile_id
                    with contextlib.redirect_stdout(io.StringIO()):
                        weft.scaffold(profile, f"sample-{profile_id}", output)
                    self.assertEqual(weft.verify_project(output, self.profiles), [])

    def test_project_dependency_check_handles_compose_catalog_and_server_exemption(self) -> None:
        profile = self.profiles["cmp-spring-service"]
        with tempfile.TemporaryDirectory() as tmp:
            project = Path(tmp) / "app"
            with contextlib.redirect_stdout(io.StringIO()):
                weft.scaffold(profile, "sample-app", project)

            (project / "gradle").mkdir(parents=True, exist_ok=True)
            (project / "gradle" / "libs.versions.toml").write_text(
                "\n".join(
                    [
                        "[libraries]",
                        'compose-ui = { module = "org.jetbrains.compose.ui:ui", version = "1.10.0" }',
                        'lifecycle-vm = { module = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose", version = "2.9.0" }',
                        'androidx-material3 = { module = "androidx.compose.material3:material3", version = "1.4.0" }',
                        'weft-bom = { module = "run.thespot.weft:weft-bom", version = "1.0.0" }',
                    ]
                )
                + "\n",
                encoding="utf-8",
            )
            (project / "composeApp" / "build.gradle.kts").write_text(
                "\n".join(
                    [
                        "dependencies {",
                        "    implementation(platform(libs.weft.bom))",
                        '    implementation("run.thespot.weft:weft-login")',
                        "    implementation(libs.compose.ui)",
                        "    implementation(libs.lifecycle.vm)",
                        "    implementation(libs.androidx.material3)",
                        "}",
                    ]
                )
                + "\n",
                encoding="utf-8",
            )
            # Server modules may depend on Spring artifacts outside the app allowlist.
            (project / "serverApp" / "build.gradle.kts").write_text(
                'dependencies {\n    implementation("org.springframework.boot:spring-boot-starter-web:3.4.0")\n}\n',
                encoding="utf-8",
            )
            self.assertEqual(weft.verify_project(project, self.profiles), [])

            # Adding an unapproved direct dependency to an app module must fail.
            (project / "shared" / "core" / "build.gradle.kts").write_text(
                'dependencies {\n    implementation("io.github.jan-tennert.supabase:auth-kt:3.0.0")\n}\n',
                encoding="utf-8",
            )
            errors = weft.verify_project(project, self.profiles)
            self.assertEqual(len(errors), 1)
            self.assertIn("unapproved dependency", errors[0])


if __name__ == "__main__":
    unittest.main()
