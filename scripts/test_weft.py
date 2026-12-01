"""Regression checks for the repository verification script."""

from pathlib import Path
from tempfile import TemporaryDirectory
from copy import deepcopy
import unittest
from unittest.mock import patch

import weft


class GeneratedPathTests(unittest.TestCase):
    def test_only_paths_inside_repo_generated_dirs_are_excluded(self) -> None:
        repo_root = Path("/workspace/build/project")

        with patch.object(weft, "ROOT", repo_root):
            self.assertFalse(weft.is_generated_path(repo_root / "README.md"))
            self.assertTrue(weft.is_generated_path(repo_root / "build" / "generated.md"))
            self.assertTrue(weft.is_generated_path(repo_root / ".gradle" / "cache.md"))
            self.assertTrue(weft.is_generated_path(repo_root / "checkouts" / "vendor" / "README.md"))
            self.assertTrue(
                weft.is_generated_path(repo_root / ".swiftpm-locks" / "default" / "swiftPMCheckout" / "artifacts" / "sdk" / "NOTICE.md")
            )
            self.assertFalse(weft.is_generated_path(Path("/external/build/README.md")))


class RequiredAppStackTests(unittest.TestCase):
    def test_profiles_map_the_required_stack_and_include_build_logic(self) -> None:
        profiles = weft.load_profiles()
        for profile in profiles.values():
            module_paths = {module["path"]: module for module in profile["modules"]}
            self.assertEqual(
                set(profile["standardModules"]),
                {"network", "presentation", "compositionRoot", "buildLogic"},
            )
            self.assertEqual(
                module_paths[profile["standardModules"]["buildLogic"]]["kind"],
                "gradle-build-logic",
            )

    def test_structural_scaffold_records_the_required_stack(self) -> None:
        profiles = weft.load_profiles()
        profile = profiles["cmp-supabase"]
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profile, "sample-app", project)
            self.assertEqual(weft.verify_project(project, profiles), [])
            self.assertTrue((project / "build-logic" / "src" / "main" / "kotlin").is_dir())

    def test_profiles_use_top_level_core_and_feature_namespaces(self) -> None:
        for profile in weft.load_profiles().values():
            for module in profile["modules"]:
                if module["kind"] == "kmp-library":
                    self.assertTrue(module["path"].startswith("core/"), module["path"])
                if module["kind"] == "kmp-feature":
                    self.assertTrue(module["path"].startswith("feature/"), module["path"])
                self.assertFalse(module["path"].startswith("shared/"), module["path"])

    def test_client_only_profiles_scaffold_without_backend_modules(self) -> None:
        profiles = weft.load_profiles()
        for profile_id in ("cmp-client-only", "kmp-core-client-only"):
            with self.subTest(profile=profile_id), TemporaryDirectory() as directory:
                project = Path(directory) / "sample-app"
                weft.scaffold(profiles[profile_id], "sample-app", project)
                self.assertEqual(weft.verify_project(project, profiles), [])
                manifest = (project / "WEFT.md").read_text(encoding="utf-8")
                self.assertIn("backend: none", manifest)
                self.assertIn("module_layout: top-level-core-feature", manifest)
                for backend_path in ("serverApp", "server", "supabase"):
                    self.assertFalse((project / backend_path).exists(), backend_path)
                for client_path in ("core/network", "feature/home", "build-logic"):
                    self.assertTrue((project / client_path).is_dir(), client_path)

    def test_backend_none_rejects_server_modules(self) -> None:
        profile = deepcopy(weft.load_profiles()["cmp-client-only"])
        profile["modules"].extend(
            [
                {
                    "path": "serverApp",
                    "kind": "spring-boot-application",
                    "responsibility": "Server entry point.",
                    "sourceSets": ["main"],
                },
                {
                    "path": "supabase",
                    "kind": "supabase-project",
                    "responsibility": "Supabase project boundary.",
                    "sourceSets": [],
                },
            ]
        )
        with self.assertRaisesRegex(weft.WeftError, "client-only"):
            weft.validate_profile("sample", profile)

    def test_layout_verifier_rejects_shared_wrapper(self) -> None:
        profile = weft.load_profiles()["cmp-client-only"]

        def errors_for(included_project: str) -> list[str]:
            with TemporaryDirectory() as directory:
                project = Path(directory)
                (project / "settings.gradle.kts").write_text(
                    f'includeBuild("build-logic")\ninclude("{included_project}")\n',
                    encoding="utf-8",
                )
                (project / "build.gradle.kts").write_text("", encoding="utf-8")
                return weft.verify_gradle_structure(project, profile)

        wrapper_errors = errors_for(":shared:core")
        self.assertTrue(any("shared/" in error for error in wrapper_errors), wrapper_errors)
        top_level_errors = errors_for(":core:network")
        self.assertFalse(any("not a shared/ wrapper" in error for error in top_level_errors), top_level_errors)

    def test_profile_matrix_covers_three_backend_paths(self) -> None:
        profiles = weft.load_profiles()
        matrix = {(profile["uiSharing"], profile["backend"]) for profile in profiles.values()}
        expected = {
            (ui_sharing, backend)
            for ui_sharing in ("kotlin-platform", "compose")
            for backend in ("spring-boot", "supabase", "none")
        }
        self.assertTrue(expected <= matrix)

    def test_gradle_app_missing_required_stack_is_blocked(self) -> None:
        profiles = weft.load_profiles()
        profile = profiles["cmp-supabase"]
        with TemporaryDirectory() as directory:
            project = Path(directory)
            network_module = project / profile["standardModules"]["network"]
            network_module.mkdir(parents=True)
            (network_module / "build.gradle.kts").write_text(
                'dependencies { implementation("io.ktor:ktor-client-core:3.0.0") }\n',
                encoding="utf-8",
            )
            errors = weft.verify_project_dependencies(project, profile)
            self.assertTrue(
                any("missing required Weft app dependency" in error for error in errors),
                errors,
            )

    def test_plugin_aliases_resolve_from_the_default_version_catalog(self) -> None:
        with TemporaryDirectory() as directory:
            project = Path(directory)
            catalog = project / "gradle" / "libs.versions.toml"
            catalog.parent.mkdir()
            catalog.write_text(
                '[plugins]\nktorfit = { id = "de.jensklingenberg.ktorfit", version = "2.7.5" }\n',
                encoding="utf-8",
            )
            self.assertEqual(
                weft.load_catalog_plugin_ids(project),
                {"ktorfit": "de.jensklingenberg.ktorfit"},
            )


class CodexPluginTests(unittest.TestCase):
    def test_portable_plugin_and_local_marketplace_are_consistent(self) -> None:
        self.assertEqual(weft.verify_codex_plugin(), [])


if __name__ == "__main__":
    unittest.main()
