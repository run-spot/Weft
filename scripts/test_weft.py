"""Regression checks for the repository verification script."""

from pathlib import Path
from tempfile import TemporaryDirectory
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
