"""Regression checks for the repository verification script."""

from pathlib import Path
from tempfile import TemporaryDirectory
from copy import deepcopy
import json
import re
import subprocess
import sys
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

    def test_scaffold_defaults_to_montage_and_accepts_another_design_system(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            default_project = Path(directory) / "default-app"
            weft.scaffold(profiles["cmp-client-only"], "default-app", default_project)
            manifest = (default_project / "WEFT.md").read_text(encoding="utf-8")
            self.assertIn("design_system: montage", manifest)
            self.assertEqual(weft.verify_project(default_project, profiles), [])

            miuix_project = Path(directory) / "miuix-app"
            weft.scaffold(profiles["cmp-client-only"], "miuix-app", miuix_project, "miuix")
            miuix_manifest = (miuix_project / "WEFT.md").read_text(encoding="utf-8")
            self.assertIn("design_system: miuix", miuix_manifest)
            self.assertIn("`:weft-designsystem:miuix`", miuix_manifest)
            self.assertEqual(weft.verify_project(miuix_project, profiles), [])

            with self.assertRaises(weft.WeftError):
                weft.scaffold(
                    profiles["cmp-client-only"],
                    "other-app",
                    Path(directory) / "other-app",
                    "swiftui",
                )

    def test_project_without_a_design_system_is_rejected(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            manifest_path = project / "WEFT.md"
            manifest = manifest_path.read_text(encoding="utf-8").replace(
                "design_system: montage\n", "design_system: montage-kmp\n"
            )
            manifest_path.write_text(manifest, encoding="utf-8")
            errors = weft.verify_project(project, profiles)
            self.assertTrue(any("WEFT.md must record design_system" in e for e in errors), errors)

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

    def test_scaffold_records_the_navigation_policy(self) -> None:
        profiles = weft.load_profiles()
        profile = profiles["cmp-client-only"]
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profile, "sample-app", project)
            manifest = (project / "WEFT.md").read_text(encoding="utf-8")
            self.assertIn("navigation: nav3-koin-getall", manifest)
            self.assertEqual(weft.verify_project(project, profiles), [])

    def test_navigation_layout_requires_entry_aggregation(self) -> None:
        profiles = weft.load_profiles()
        profile = profiles["cmp-client-only"]
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profile, "sample-app", project)
            app = project / profile["standardModules"]["presentation"]
            for generated in app.rglob("*.kt"):
                generated.unlink()
            navigation = app / "Navigation.kt"
            navigation.write_text("fun App() = Unit\n", encoding="utf-8")

            errors = weft.verify_navigation_layout(project, profile)
            self.assertTrue(any("getAll<WeftNavEntry>" in error for error in errors), errors)

            navigation.write_text(
                "val entries = koin.getAll<WeftNavEntry>()\n"
                "val host = WeftNavHost(entries = entries, startRoute = HomeRoute)\n",
                encoding="utf-8",
            )
            self.assertEqual(weft.verify_navigation_layout(project, profile), [])

    def test_feature_routes_require_a_factory_entry(self) -> None:
        profiles = weft.load_profiles()
        profile = profiles["cmp-client-only"]
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profile, "sample-app", project)
            app = project / profile["standardModules"]["presentation"]
            for generated in app.rglob("*.kt"):
                generated.unlink()
            (app / "Navigation.kt").write_text(
                "val entries = koin.getAll<WeftNavEntry>()\n",
                encoding="utf-8",
            )
            feature = project / "feature" / "home"
            for generated in feature.rglob("*.kt"):
                generated.unlink()
            route = feature / "HomeRoute.kt"
            route.write_text("data object HomeRoute : NavKey\n", encoding="utf-8")

            errors = weft.verify_navigation_layout(project, profile)
            self.assertTrue(any("@Factory WeftNavEntry" in error for error in errors), errors)

            route.write_text(
                "data object HomeRoute : NavKey\n"
                "@Factory(binds = [WeftNavEntry::class])\n"
                "class HomeNavEntry : WeftNavEntry {\n"
                "    override val routes = listOf(weftNavRoute<HomeRoute>())\n"
                "    override fun install(scope: EntryProviderScope<NavKey>) = Unit\n"
                "}\n",
                encoding="utf-8",
            )
            self.assertEqual(weft.verify_navigation_layout(project, profile), [])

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

    def _project_with_dependency(self, declaration: str, catalog: str = "") -> tuple[Path, str]:
        directory = TemporaryDirectory(dir=weft.ROOT)
        self.addCleanup(directory.cleanup)
        project = Path(directory.name)
        profile = weft.load_profiles()["cmp-supabase"]
        weft.scaffold(profile, "sample-app", project)
        module = project / profile["standardModules"]["presentation"]
        module.mkdir(parents=True, exist_ok=True)
        build = module / "build.gradle.kts"
        build.write_text(f"dependencies {{ implementation({declaration}) }}\n", encoding="utf-8")
        if catalog:
            catalog_path = project / "gradle" / "libs.versions.toml"
            catalog_path.parent.mkdir(parents=True, exist_ok=True)
            catalog_path.write_text(catalog, encoding="utf-8")
        return project, profile

    def test_coil_core_and_standalone_preview(self) -> None:
        project, profile = self._project_with_dependency('"io.coil-kt.coil3:coil-core:3.3.0"')
        (project / ".gradle").mkdir()
        preview = project / "preview"
        preview.mkdir()
        (preview / "settings.gradle").touch()
        (preview / "build.gradle").write_text(
            'dependencies { implementation "run.thespot.montage:montage-kmp:0.0.13" }'
        )
        errors = weft.verify_project_dependencies(project, profile)
        self.assertFalse(any("coil-core" in e or "preview/" in e for e in errors), errors)
        with (project / "settings.gradle.kts").open("a") as settings:
            settings.write('\ninclude(":preview")\n')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("preview/build.gradle" in e for e in errors), errors)

    def test_coil_ui_is_not_approved(self) -> None:
        project, profile = self._project_with_dependency('"io.coil-kt.coil3:coil-compose:3.3.0"')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("unapproved dependency" in e and "coil-compose" in e for e in errors), errors)

    def test_androidx_material3_direct_dependency_is_forbidden(self) -> None:
        project, profile = self._project_with_dependency('"androidx.compose.material3:material3:1.3.0"')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("design-system dependency" in e and "weft-designsystem" in e for e in errors), errors)

    def test_jetbrains_material_direct_dependency_is_forbidden(self) -> None:
        project, profile = self._project_with_dependency('"org.jetbrains.compose.material:material:1.7.0"')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("design-system dependency" in e for e in errors), errors)

    def test_direct_montage_dependency_is_forbidden(self) -> None:
        project, profile = self._project_with_dependency('"run.thespot.montage:montage-kmp:0.0.12"')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("run.thespot.montage:montage-kmp" in e for e in errors), errors)

    def test_direct_miuix_dependency_is_forbidden(self) -> None:
        project, profile = self._project_with_dependency('"top.yukonga.miuix.kmp:miuix-ui:0.9.4"')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("top.yukonga.miuix.kmp:miuix-ui" in e for e in errors), errors)

    def test_material3_catalog_alias_is_forbidden(self) -> None:
        project, profile = self._project_with_dependency("libs.compose.material3", '[libraries]\ncompose-material3 = { module = "androidx.compose.material3:material3", version = "1.3.0" }\n')
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(any("design-system dependency" in e for e in errors), errors)

    def test_one_design_system_is_allowed(self) -> None:
        project, profile = self._project_with_dependency(
            '"run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT"'
        )
        errors = weft.verify_project_dependencies(project, profile)
        self.assertFalse(any("design system" in e for e in errors), errors)
        self.assertFalse(any("design-system dependency" in e for e in errors), errors)

    def test_two_design_systems_are_reported_with_locations(self) -> None:
        project, profile = self._project_with_dependency(
            '"run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT", '
            '"run.thespot.weft:weft-designsystem-material3:0.1.0-SNAPSHOT"'
        )
        errors = weft.verify_project_dependencies(project, profile)
        selection = [e for e in errors if "multiple design systems" in e]
        self.assertTrue(selection, errors)
        message = selection[0]
        self.assertIn("montage", message)
        self.assertIn("material3", message)
        self.assertIn("composeApp/build.gradle.kts:1", message)

    def test_direct_design_system_import_is_rejected(self) -> None:
        project, profile = self._project_with_dependency(
            '"run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT"'
        )
        module = project / profile["standardModules"]["presentation"]
        source = module / "src" / "commonMain" / "kotlin" / "run" / "thespot" / "app" / "Screen.kt"
        source.parent.mkdir(parents=True, exist_ok=True)
        source.write_text(
            "package run.thespot.app\n\nimport androidx.compose.material3.Text\n",
            encoding="utf-8",
        )
        errors = weft.verify_project_dependencies(project, profile)
        self.assertTrue(
            any("direct design-system import" in e and "Screen.kt:3" in e for e in errors), errors
        )

    def test_dependency_policy_requires_valid_ui_stack(self) -> None:
        original = weft.DEPENDENCY_POLICY_PATH.read_text(encoding="utf-8")
        policy = __import__("json").loads(original)
        no_design_systems = {k: v for k, v in policy.items() if k != "uiStack"}
        empty_design_systems = {**policy, "uiStack": {**policy["uiStack"], "designSystems": []}}
        no_default = {
            **policy,
            "uiStack": {
                **policy["uiStack"],
                "designSystems": [
                    {**entry, "default": False} for entry in policy["uiStack"]["designSystems"]
                ],
            },
        }
        with TemporaryDirectory() as directory:
            path = Path(directory) / "policy.json"
            for bad in (no_design_systems, empty_design_systems, no_default):
                path.write_text(__import__("json").dumps(bad), encoding="utf-8")
                with patch.object(weft, "DEPENDENCY_POLICY_PATH", path), self.assertRaises(weft.WeftError):
                    weft.load_dependency_policy()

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


class ModuleLandmarkTests(unittest.TestCase):
    def _write(self, root: Path, relative: str, text: str) -> Path:
        path = root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
        return path

    def _document(self, section_titles: tuple[str, ...] = ("Role", "Entry points", "Dependencies", "Rules", "Verification")) -> str:
        body = "This module owns the shared HTTP contracts every feature calls and nothing about UI. " \
            "It exists so the app has one request boundary, one retry policy, and one place to read for " \
            "platform HTTP engines on Android and iOS, and it stays small on purpose. "
        lines = ["# `:core:network` Library", "", body, ""]
        for title in section_titles:
            lines.extend([f"## {title}", "", "Recorded detail for this module.", ""])
        return "\n".join(lines)

    def test_complete_module_document_passes(self) -> None:
        with TemporaryDirectory() as directory:
            root = Path(directory) / "core" / "network"
            self._write(root, "AGENTS.md", self._document())
            self.assertEqual(weft.check_module_landmark(root, [":core:network", "core/network", "network"]), [])

    def test_missing_document_is_reported(self) -> None:
        with TemporaryDirectory() as directory:
            root = Path(directory) / "feature" / "home"
            root.mkdir(parents=True)
            errors = weft.check_module_landmark(root, ["feature/home"], relative="feature/home")
            self.assertEqual(len(errors), 1, errors)
            self.assertIn("feature/home/AGENTS.md does not exist", errors[0])

    def test_placeholder_document_is_rejected(self) -> None:
        with TemporaryDirectory() as directory:
            root = Path(directory) / "core" / "network"
            self._write(root, "AGENTS.md", "# `:core:network`\n\n## Role\n\nTODO\n")
            errors = weft.check_module_landmark(root, [":core:network"])
            joined = "\n".join(errors)
            self.assertIn("placeholder", joined)
            self.assertIn("entry points or public API", joined)
            self.assertIn("verification commands", joined)

    def test_title_must_name_the_module(self) -> None:
        with TemporaryDirectory() as directory:
            root = Path(directory) / "core" / "network"
            self._write(root, "AGENTS.md", self._document().replace("# `:core:network` Library", "# Shared helpers"))
            errors = weft.check_module_landmark(root, [":core:network", "core/network", "network"])
            self.assertTrue(any("does not name this module" in error for error in errors), errors)

    def test_working_parent_link_replaces_the_hierarchy_section(self) -> None:
        with TemporaryDirectory() as directory:
            project = Path(directory)
            self._write(project, "core/AGENTS.md", "# Core namespace map\n")
            module = project / "core" / "network"
            document = self._document(("Role", "Entry points", "Rules", "Verification"))
            document = document.replace(
                "Recorded detail for this module.", "Read the project map in [../AGENTS.md](../AGENTS.md) first.", 1
            )
            self._write(module, "AGENTS.md", document)
            self.assertEqual(weft.check_module_landmark(module, [":core:network", "network"]), [])

    def test_dead_parent_link_is_reported(self) -> None:
        with TemporaryDirectory() as directory:
            module = Path(directory) / "core" / "network"
            document = self._document(("Role", "Entry points", "Rules", "Verification"))
            document = document.replace(
                "Recorded detail for this module.", "Read the project map in [../AGENTS.md](../AGENTS.md) first.", 1
            )
            self._write(module, "AGENTS.md", document)
            errors = weft.check_module_landmark(module, [":core:network", "network"])
            self.assertTrue(any("do not resolve" in error for error in errors), errors)

    def test_repository_modules_declare_landmarks(self) -> None:
        self.assertEqual(weft.verify_repository_module_agents(), [])

    def test_settings_includes_resolve_to_module_directories(self) -> None:
        with TemporaryDirectory() as directory:
            root = Path(directory)
            for name in ("weft-core", "weft-map/kakaomap", "build-logic"):
                (root / name).mkdir(parents=True)
            (root / "settings.gradle.kts").write_text(
                'include(":weft-core")\ninclude(":weft-map:kakaomap")\nincludeBuild("build-logic")\n',
                encoding="utf-8",
            )
            self.assertEqual(
                weft.registered_module_directories(root),
                ["weft-core", "weft-map/kakaomap", "build-logic"],
            )

    def test_scaffold_writes_a_landmark_for_every_module(self) -> None:
        profiles = weft.load_profiles()
        profile = profiles["cmp-client-only"]
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profile, "sample-app", project)
            self.assertTrue((project / "AGENTS.md").is_file())
            root_map = (project / "AGENTS.md").read_text(encoding="utf-8")
            for module in profile["modules"]:
                module_document = project / module["path"] / "AGENTS.md"
                self.assertTrue(module_document.is_file(), module["path"])
                self.assertIn(f"`{module['path']}`", root_map)
                self.assertIn("AGENTS.md", module_document.read_text(encoding="utf-8"))
            self.assertEqual(weft.verify_project(project, profiles), [])

    def test_verify_project_rejects_a_module_without_a_landmark(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            (project / "feature" / "home" / "AGENTS.md").unlink()
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("feature/home/AGENTS.md does not exist" in error for error in errors), errors
            )


class CodexPluginTests(unittest.TestCase):
    def test_portable_plugin_and_local_marketplace_are_consistent(self) -> None:
        self.assertEqual(weft.verify_codex_plugin(), [])


class CrossClientPluginTests(unittest.TestCase):
    def test_native_manifests_use_the_same_package(self) -> None:
        self.assertEqual(weft.verify_cross_client_plugin(), [])

    def test_native_manifest_drift_and_missing_files_are_rejected(self) -> None:
        with TemporaryDirectory(dir=weft.ROOT) as directory:
            manifest = Path(directory) / "gemini-extension.json"
            with patch.object(weft, "GEMINI_EXTENSION_MANIFEST_PATH", manifest):
                self.assertTrue(any("cannot read plugin metadata" in error
                                    for error in weft.verify_cross_client_plugin()))
                data = json.loads(weft.CODEX_PLUGIN_MANIFEST_PATH.read_text())
                data["version"] = "999.0.0"
                data["skills"] = "../skills"
                manifest.write_text(json.dumps(data))
                errors = weft.verify_cross_client_plugin()
                self.assertTrue(any("version must match" in error for error in errors), errors)
                self.assertTrue(any("shared default skills" in error for error in errors), errors)

    def test_claude_marketplace_rejects_a_different_package(self) -> None:
        marketplace = json.loads(weft.CLAUDE_MARKETPLACE_PATH.read_text())
        marketplace["plugins"][0]["source"] = "./plugins/other-package"
        with TemporaryDirectory(dir=weft.ROOT) as directory:
            manifest = Path(directory) / "marketplace.json"
            manifest.write_text(json.dumps(marketplace))
            with patch.object(weft, "CLAUDE_MARKETPLACE_PATH", manifest):
                self.assertIn("Claude Code marketplace source must point to the shared plugin package",
                              weft.verify_cross_client_plugin())


class DependencyInjectionLayoutTests(unittest.TestCase):
    def _project_with_source(self, source: str) -> tuple[Path, dict]:
        temporary = TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        project = Path(temporary.name) / "sample-app"
        profiles = weft.load_profiles()
        weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
        for generated in project.rglob("DependencyInjection.kt"):
            generated.unlink()
        presentation = project / "composeApp" / "src" / "commonMain" / "kotlin" / "run" / "thespot" / "app"
        presentation.mkdir(parents=True, exist_ok=True)
        (presentation / "DependencyInjection.kt").write_text(source, encoding="utf-8")
        return project, profiles

    def test_manual_koin_dsl_is_reported(self) -> None:
        project, _ = self._project_with_source(
            "import org.koin.dsl.module\nmodule { single { TimeSource() } }\n"
        )

        errors = weft.verify_di_layout(project)

        self.assertTrue(any("Koin DSL" in error for error in errors), errors)

    def test_koin_dsl_allow_marker_requires_a_reason(self) -> None:
        allowed, _ = self._project_with_source(
            "// WEFT_ALLOW_MANUAL_KOIN_DSL: legacy\n"
            "import org.koin.dsl.module\nmodule { single { TimeSource() } }\n"
        )
        no_reason, _ = self._project_with_source(
            "// WEFT_ALLOW_MANUAL_KOIN_DSL:\n"
            "import org.koin.dsl.module\nmodule { single { TimeSource() } }\n"
        )

        self.assertEqual(weft.verify_di_layout(allowed), [])
        self.assertTrue(weft.verify_di_layout(no_reason))

    def test_manual_weft_install_is_reported(self) -> None:
        project, _ = self._project_with_source(
            "fun app() { val weft = Weft { install(Gps) } }\n"
        )

        errors = weft.verify_di_layout(project)

        self.assertTrue(any("WeftContribution" in error for error in errors), errors)

    def test_weft_install_allow_marker_silences_the_finding(self) -> None:
        project, _ = self._project_with_source(
            "// WEFT_ALLOW_MANUAL_WEFT_INSTALL: native app key comes from the session\n"
            "fun app() { val weft = Weft { install(Gps) } }\n"
        )

        self.assertEqual(weft.verify_di_layout(project), [])

    def test_annotated_graph_and_contribution_runtime_pass(self) -> None:
        project, _ = self._project_with_source(
            "@Module @ComponentScan @Configuration\n"
            "class AppWeftModule {\n"
            "    @Single fun weft(contributions: List<WeftContribution>) = Weft(contributions)\n"
            "}\n"
            "val weft = Weft(getAll<WeftContribution>())\n"
        )

        self.assertEqual(weft.verify_di_layout(project), [])

    def test_comment_and_string_literals_do_not_trigger(self) -> None:
        project, _ = self._project_with_source(
            "// module { single { } }\n"
            "@Composable fun Screen() { Text(\"install(Gps)\") }\n"
        )

        self.assertEqual(weft.verify_di_layout(project), [])

    def test_verify_project_reports_manual_wiring(self) -> None:
        project, profiles = self._project_with_source(
            "fun app() { val weft = Weft { install(Gps) } }\n"
        )

        errors = weft.verify_project(project, profiles)

        self.assertTrue(any("WeftContribution" in error for error in errors), errors)

    def test_shared_return_bindings_are_reported_across_files(self) -> None:
        project, _ = self._project_with_source(
            "val entries = koin.getAll<WeftContribution>()\n"
            "@Single fun runtime(contributions: List<WeftContribution>): Runtime = TODO()\n"
        )
        source_dir = project / "feature" / "home" / "src" / "commonMain" / "kotlin"
        source_dir.mkdir(parents=True, exist_ok=True)
        for index in range(4):
            (source_dir / f"Contribution{index}.kt").write_text(
                f"@Single\nfun contribution{index}(): WeftContribution = TODO()\n",
                encoding="utf-8",
            )
        errors = weft.verify_di_layout(project)
        shared = [error for error in errors if "unqualified WeftContribution binding" in error]
        self.assertEqual(len(shared), 4, errors)
        self.assertTrue(all(":1" in error for error in shared), shared)

    def test_distinct_concrete_return_types_bound_as_contributions_pass(self) -> None:
        project, _ = self._project_with_source(
            "val entries = koin.getAll<WeftContribution>()\n"
            "fun aggregate(contributions: List<WeftContribution>) = Unit\n"
        )
        source_dir = project / "feature" / "home" / "src" / "commonMain" / "kotlin"
        source_dir.mkdir(parents=True, exist_ok=True)
        for index in range(4):
            (source_dir / f"Contribution{index}.kt").write_text(
                f"@Single(binds = [WeftContribution::class])\n"
                f"fun contribution{index}(): Contribution{index} = TODO()\n",
                encoding="utf-8",
            )
        self.assertEqual(weft.verify_di_layout(project), [])

    def test_named_shared_binding_does_not_collide_with_unqualified_binding(self) -> None:
        project, _ = self._project_with_source(
            "@Single fun contribution(): WeftContribution = TODO()\n"
            "@Single(binds = [WeftContribution::class])\n"
            "@Named(\"gps\") fun namedContribution(): WeftContribution = TODO()\n"
        )
        self.assertFalse(
            any("unqualified WeftContribution binding" in error for error in weft.verify_di_layout(project)),
            weft.verify_di_layout(project),
        )

    def test_detached_contribution_requires_binding(self) -> None:
        project, _ = self._project_with_source(
            "@Single fun aggregate(values: List<WeftContribution>): Runtime = TODO()\n"
            "@Single fun gps(): GpsWeftContribution = TODO()\n"
        )
        errors = weft.verify_di_layout(project)
        detached = [error for error in errors if "detached from WeftContribution aggregation" in error]
        self.assertEqual(len(detached), 1, errors)
        source = next(project.rglob("DependencyInjection.kt"))
        source.write_text(
            "@Single fun aggregate(values: List<WeftContribution>): Runtime = TODO()\n"
            "@Single(binds = [WeftContribution::class])\n"
            "fun gps(): GpsWeftContribution = TODO()\n",
            encoding="utf-8",
        )
        self.assertEqual(weft.verify_di_layout(project), [])

    def test_nav_entry_class_requires_aggregation_binding(self) -> None:
        project, _ = self._project_with_source(
            "val entries = koin.getAll<WeftNavEntry>()\n"
            "@Factory(binds = [WeftNavEntry::class]) class A : WeftNavEntry\n"
        )
        self.assertEqual(weft.verify_di_layout(project), [])
        source = next(project.rglob("DependencyInjection.kt"))
        source.write_text(
            "val entries = koin.getAll<WeftNavEntry>()\n"
            "@Factory class A : WeftNavEntry\n",
            encoding="utf-8",
        )
        errors = weft.verify_di_layout(project)
        self.assertEqual(sum("detached from WeftNavEntry aggregation" in error for error in errors), 1, errors)

    def test_shared_binding_allow_marker_requires_a_reason(self) -> None:
        allowed, _ = self._project_with_source(
            "// WEFT_ALLOW_SHARED_BINDING: generated test registry\n"
            "@Single fun first(): WeftContribution = TODO()\n"
            "@Single fun second(): WeftContribution = TODO()\n"
        )
        no_reason, _ = self._project_with_source(
            "// WEFT_ALLOW_SHARED_BINDING:\n"
            "@Single fun first(): WeftContribution = TODO()\n"
            "@Single fun second(): WeftContribution = TODO()\n"
        )
        self.assertFalse(any("unqualified WeftContribution binding" in e for e in weft.verify_di_layout(allowed)))
        self.assertTrue(any("unqualified WeftContribution binding" in e for e in weft.verify_di_layout(no_reason)))

    def test_capability_lookup_requires_an_installation_and_supports_artifacts(self) -> None:
        project, _ = self._project_with_source("val gps = weft.get(GpsPlugin::class)\n")
        errors = weft.verify_capability_installations(project)
        self.assertTrue(any(":1" in error and "getOrNull<GpsPlugin>" in error for error in errors), errors)
        source = next(project.rglob("DependencyInjection.kt"))
        source.write_text("val contribution = GpsWeftContribution()\nval gps = weft.get(GpsPlugin::class)\n", encoding="utf-8")
        self.assertEqual(weft.verify_capability_installations(project), [])
        source.write_text(
            "@Module(includes = [GpsKoinModule::class])\nclass AppModule\n"
            "val gps = weft.get(GpsPlugin::class)\n",
            encoding="utf-8",
        )
        self.assertEqual(weft.verify_capability_installations(project), [])
        source.write_text("val gps = weft.getOrNull(GpsPlugin::class)\n", encoding="utf-8")
        self.assertEqual(weft.verify_capability_installations(project), [])

    def test_install_symbol_provides_its_plugin_type(self) -> None:
        project, _ = self._project_with_source(
            "// WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for install lookup analysis\n"
            "val weft = Weft { install(Gps) }\n"
            "val gps = weft.get(GpsPlugin::class)\n"
        )
        self.assertEqual(weft.verify_capability_installations(project), [])

    def test_two_design_system_artifacts_report_both_locations(self) -> None:
        project, _ = self._project_with_source(
            "val montage = MontageDesignSystemWeftContribution()\n"
            "val material = Material3DesignSystemWeftContribution()\n"
        )
        errors = weft.verify_capability_installations(project)
        finding = next((error for error in errors if "multiple design-system installations" in error), "")
        self.assertIn("DependencyInjection.kt:1", finding)
        self.assertIn("DependencyInjection.kt:2", finding)

    def test_scaffold_includes_startup_smoke_test_guidance(self) -> None:
        project, profiles = self._project_with_source("// seed\n")
        manifest = (project / "WEFT.md").read_text(encoding="utf-8")
        self.assertIn(
            "Write the startup smoke test: start the real Koin application, resolve `Weft`, and resolve every installed plugin type and `WeftNavEntry`",
            manifest,
        )
        composition_root = profiles["cmp-client-only"]["standardModules"]["compositionRoot"]
        agents = (project / composition_root / "AGENTS.md").read_text(encoding="utf-8")
        self.assertIn("distinct concrete type", agents)
        self.assertIn("binds = [WeftContribution::class]", agents)
        self.assertIn("startup smoke test", agents)


class TargetSelectionTests(unittest.TestCase):
    def test_parse_targets_normalizes_order_aliases_and_duplicates(self) -> None:
        policy = weft.load_dependency_policy()
        self.assertEqual(
            weft.parse_targets(["web", "android", "jvm", "android"], policy),
            ["android", "desktop", "wasm"],
        )
        self.assertEqual(
            weft.parse_targets("WEB, JVM android", policy),
            ["android", "desktop", "wasm"],
        )
        with self.assertRaisesRegex(weft.WeftError, "unknown target 'toaster'"):
            weft.parse_targets("android,toaster", policy)

    def test_profiles_default_to_android_and_ios(self) -> None:
        policy = weft.load_dependency_policy()
        for profile in weft.load_profiles().values():
            self.assertEqual(profile["defaultTargets"], ["android", "ios"], profile["id"])
            self.assertEqual(weft.profile_targets(profile, policy), ["android", "ios"], profile["id"])

    def test_mobile_only_scaffold_has_no_desktop_or_web_shell(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "mobile-app"
            weft.scaffold(profiles["cmp-client-only"], "mobile-app", project)
            self.assertEqual(weft.verify_project(project, profiles), [])
            self.assertFalse((project / "desktopApp").exists())
            self.assertFalse((project / "webApp").exists())
            for module in ("composeApp", "core/network", "feature/home"):
                self.assertFalse((project / module / "src" / "jvmMain").exists(), module)
                self.assertFalse((project / module / "src" / "wasmJsMain").exists(), module)
            manifest = (project / "WEFT.md").read_text(encoding="utf-8")
            self.assertIn("targets: android, ios", manifest)
            settings = (project / "settings.gradle.kts").read_text(encoding="utf-8")
            self.assertIn('include(":androidApp")', settings)
            self.assertNotIn('include(":desktopApp")', settings)
            self.assertNotIn('include(":webApp")', settings)

    def test_desktop_and_web_scaffold_writes_entrypoints(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "multi-app"
            weft.scaffold(
                profiles["cmp-client-only"],
                "multi-app",
                project,
                targets="android,desktop,wasm",
            )
            self.assertEqual(weft.verify_project(project, profiles), [])
            desktop_main = next((project / "desktopApp" / "src" / "jvmMain" / "kotlin").rglob("Main.kt"))
            self.assertIn("fun main(", desktop_main.read_text(encoding="utf-8"))
            self.assertIn(
                "mainClass",
                (project / "desktopApp" / "build.gradle.kts").read_text(encoding="utf-8"),
            )
            self.assertTrue((project / "webApp" / "src" / "wasmJsMain" / "resources" / "index.html").is_file())
            web_main = next((project / "webApp" / "src" / "wasmJsMain" / "kotlin").rglob("Main.kt"))
            self.assertIn("ComposeViewport", web_main.read_text(encoding="utf-8"))
            for module in ("composeApp", "core/network", "feature/home"):
                self.assertTrue((project / module / "src" / "jvmMain").is_dir(), module)
                self.assertTrue((project / module / "src" / "wasmJsMain").is_dir(), module)
                self.assertFalse((project / module / "src" / "iosMain").exists(), module)

    def test_android_only_scaffold_omits_ios_and_desktop(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "android-only"
            weft.scaffold(
                profiles["cmp-client-only"],
                "android-only",
                project,
                targets="android",
            )
            self.assertFalse((project / "iosApp").exists())
            self.assertFalse((project / "desktopApp").exists())
            self.assertFalse((project / "webApp").exists())
            for module in ("composeApp", "core/network", "feature/home"):
                self.assertFalse((project / module / "src" / "iosMain").exists(), module)
            self.assertEqual(weft.verify_project(project, profiles), [])

    def test_verify_rejects_missing_desktop_entrypoint(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "desktop-app"
            weft.scaffold(profiles["cmp-client-only"], "desktop-app", project, targets="desktop")
            desktop_main = next((project / "desktopApp" / "src" / "jvmMain" / "kotlin").rglob("Main.kt"))
            desktop_main.unlink()
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("desktopApp/src/jvmMain/kotlin" in e and "fun main(" in e for e in errors),
                errors,
            )

    def test_verify_rejects_missing_wasm_index_html(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "web-app"
            weft.scaffold(profiles["cmp-client-only"], "web-app", project, targets="wasm")
            (project / "webApp" / "src" / "wasmJsMain" / "resources" / "index.html").unlink()
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("webApp/src/wasmJsMain/resources/index.html" in e for e in errors),
                errors,
            )

    def test_verify_rejects_stale_android_shell_when_android_unselected(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "desktop-only"
            weft.scaffold(profiles["cmp-client-only"], "desktop-only", project, targets="desktop")
            (project / "androidApp").mkdir()
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("androidApp exists but android is not a selected target" in e for e in errors),
                errors,
            )

    def test_verify_rejects_module_without_target_convention(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "web-app"
            weft.scaffold(profiles["cmp-client-only"], "web-app", project, targets="wasm")
            compose_build = project / "composeApp" / "build.gradle.kts"
            compose_build.write_text(
                compose_build.read_text(encoding="utf-8").replace('    id("weft.target-wasm")\n', ""),
                encoding="utf-8",
            )
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any('composeApp/build.gradle.kts must apply id("weft.target-wasm")' in e for e in errors),
                errors,
            )

    def test_verify_rejects_unknown_target_line(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            manifest_path = project / "WEFT.md"
            manifest_path.write_text(
                manifest_path.read_text(encoding="utf-8").replace(
                    "targets: android, ios\n",
                    "targets: android, toaster\n",
                ),
                encoding="utf-8",
            )
            errors = weft.verify_project(project, profiles)
            self.assertTrue(any("unknown target 'toaster'" in e for e in errors), errors)

    def test_verify_requires_engine_for_each_selected_target(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "desktop-app"
            weft.scaffold(profiles["cmp-client-only"], "desktop-app", project, targets="desktop")
            network_build = project / "core" / "network" / "build.gradle.kts"
            network_build.write_text(
                network_build.read_text(encoding="utf-8").replace(
                    "implementation(libs.ktor.client.cio)\n", ""
                ),
                encoding="utf-8",
            )
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("missing required Weft app dependency" in e and "ktor-client-cio" in e for e in errors),
                errors,
            )

    def test_verify_keeps_engine_requirements_per_target(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "mobile-app"
            weft.scaffold(profiles["cmp-client-only"], "mobile-app", project, targets="android,ios")
            network_build = (project / "core" / "network" / "build.gradle.kts").read_text(encoding="utf-8")
            self.assertNotIn("ktor.client.cio", network_build)
            self.assertNotIn("ktor.client.js", network_build)
            errors = weft.verify_project(project, profiles)
            self.assertEqual(errors, [])
            self.assertFalse(any("ktor-client-cio" in e for e in errors), errors)


class CiWorkflowTests(unittest.TestCase):
    def test_scaffold_writes_a_ci_workflow_that_runs_the_three_gates(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            workflow = project / ".github" / "workflows" / "verify.yml"
            self.assertTrue(workflow.is_file())
            text = workflow.read_text(encoding="utf-8")
            for gate in ("verifyWeftPlugins", "verifyWeftDependencies", "verifyWeftAgents"):
                self.assertIn(gate, text)
            self.assertIn("./gradlew :androidApp:compileDebugKotlin", text)
            self.assertIn("pull_request:", text)
            self.assertIn("workflow_dispatch:", text)
            self.assertNotIn("\t", text)
            manifest = (project / "WEFT.md").read_text(encoding="utf-8")
            self.assertIn("ci_workflow: .github/workflows/verify.yml", manifest)
            self.assertIn("ci_compile: :androidApp:compileDebugKotlin", manifest)
            self.assertEqual(weft.verify_project(project, profiles), [])

    def test_ci_workflow_picks_the_cheapest_compile_check_for_the_targets(self) -> None:
        profiles = weft.load_profiles()
        cases = {
            "desktop": (":desktopApp:compileKotlin", (":webApp:", ":androidApp:")),
            "wasm": (":webApp:compileKotlinWasmJs", (":desktopApp:", ":androidApp:")),
            "android": (":androidApp:compileDebugKotlin", (":desktopApp:", ":webApp:")),
        }
        with TemporaryDirectory() as directory:
            for target_id, (expected, absent) in cases.items():
                project = Path(directory) / f"{target_id}-app"
                weft.scaffold(
                    profiles["cmp-client-only"],
                    f"{target_id}-app",
                    project,
                    targets=target_id,
                )
                text = (project / ".github" / "workflows" / "verify.yml").read_text(encoding="utf-8")
                self.assertIn(f"./gradlew {expected}", text, target_id)
                for other in absent:
                    self.assertNotIn(f"./gradlew {other}", text, target_id)
                self.assertIn(expected, (project / "WEFT.md").read_text(encoding="utf-8"))

    def test_multi_target_scaffold_keeps_one_compile_step(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "multi-app"
            weft.scaffold(
                profiles["cmp-client-only"],
                "multi-app",
                project,
                targets="android,desktop,wasm",
            )
            text = (project / ".github" / "workflows" / "verify.yml").read_text(encoding="utf-8")
            compile_steps = [line for line in text.splitlines() if line.strip().startswith("run: ./gradlew :")]
            self.assertEqual(len(compile_steps), 1, compile_steps)
            self.assertIn(":desktopApp:compileKotlin", compile_steps[0])

    def test_apple_only_scaffold_keeps_apple_compilation_opt_in(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "ios-app"
            weft.scaffold(profiles["cmp-client-only"], "ios-app", project, targets="ios")
            text = (project / ".github" / "workflows" / "verify.yml").read_text(encoding="utf-8")
            self.assertIn("verifyWeftPlugins verifyWeftDependencies verifyWeftAgents", text)
            self.assertNotIn("compileKotlinIos", text)
            self.assertNotIn("runs-on: macos", text)
            manifest = (project / "WEFT.md").read_text(encoding="utf-8")
            self.assertIn("ci_compile: none", manifest)
            self.assertEqual(weft.verify_project(project, profiles), [])

    def test_scaffold_copies_a_runnable_gradle_wrapper(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            gradlew = project / "gradlew"
            self.assertTrue(gradlew.is_file())
            self.assertTrue(gradlew.stat().st_mode & 0o111, "gradlew must be executable")
            properties = project / "gradle" / "wrapper" / "gradle-wrapper.properties"
            self.assertTrue(properties.is_file())
            self.assertIn("distributionUrl", properties.read_text(encoding="utf-8"))
            self.assertTrue((project / "gradle" / "wrapper" / "gradle-wrapper.jar").is_file())

    def test_verify_rejects_a_missing_ci_workflow(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            (project / ".github" / "workflows" / "verify.yml").unlink()
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("records ci_workflow" in e and "file is missing" in e for e in errors),
                errors,
            )

    def test_verify_rejects_a_ci_workflow_that_drops_a_gate(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            workflow = project / ".github" / "workflows" / "verify.yml"
            workflow.write_text(
                workflow.read_text(encoding="utf-8").replace(" verifyWeftAgents", ""),
                encoding="utf-8",
            )
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("must run verifyWeftAgents" in e for e in errors),
                errors,
            )

    def test_generated_build_logic_resolves_kotlin_dsl_dependencies(self) -> None:
        # The workflow's first Gradle call compiles build-logic, so an included build without
        # repositories fails before any gate runs.
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = Path(directory) / "sample-app"
            weft.scaffold(profiles["cmp-client-only"], "sample-app", project)
            settings = (project / "build-logic" / "settings.gradle.kts").read_text(encoding="utf-8")
            self.assertIn("dependencyResolutionManagement {", settings)
            self.assertIn("repositories {", settings)
            self.assertIn("google()", settings)
            self.assertIn("mavenCentral()", settings)

    def test_ci_workflow_shapes_the_android_sdk_step_by_target(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            with_android = Path(directory) / "mobile-app"
            weft.scaffold(profiles["cmp-client-only"], "mobile-app", with_android)
            android_text = (with_android / ".github" / "workflows" / "verify.yml").read_text(encoding="utf-8")
            self.assertIn("sdkmanager \"platforms;android-${compile_sdk:-36}\"", android_text)
            desktop_only = Path(directory) / "desktop-only"
            weft.scaffold(
                profiles["cmp-client-only"],
                "desktop-only",
                desktop_only,
                targets="desktop",
            )
            desktop_text = (desktop_only / ".github" / "workflows" / "verify.yml").read_text(
                encoding="utf-8"
            )
            self.assertNotIn("sdkmanager", desktop_text)

class WebComposeResourcesTests(unittest.TestCase):
    """A scaffolded Web app pins the Compose Resources reader and fails on drift (#138)."""

    def scaffold_web_app(self, directory: str) -> Path:
        profiles = weft.load_profiles()
        project = Path(directory) / "web-app"
        weft.scaffold(profiles["cmp-client-only"], "web-app", project, targets="wasm")
        return project

    def guard(self, project: Path) -> tuple[int, str]:
        result = subprocess.run(
            [sys.executable, str(project / weft.COMPOSE_RESOURCES_GUARD_PATH)],
            cwd=str(project),
            capture_output=True,
            text=True,
            check=False,
        )
        return result.returncode, result.stdout + result.stderr

    def test_scaffold_pins_compose_resources_to_the_compose_runtime(self) -> None:
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            catalog = (project / "gradle" / "libs.versions.toml").read_text(encoding="utf-8")
            self.assertIn(
                'compose-components-resources = { module = "org.jetbrains.compose.components:components-resources", '
                'version.ref = "compose" }',
                catalog,
            )
            compose = re.search(r'^compose = "([^"]+)"$', catalog, re.MULTILINE)
            self.assertIsNotNone(compose)
            self.assertFalse(weft_compose_is_older(compose.group(1)))
            web_build = (project / "webApp" / "build.gradle.kts").read_text(encoding="utf-8")
            self.assertIn("implementation(libs.compose.components.resources)", web_build)
            self.assertTrue((project / weft.COMPOSE_RESOURCES_GUARD_PATH).is_file())

    def test_guard_and_verification_pass_on_a_fresh_scaffold(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            code, output = self.guard(project)
            self.assertEqual(code, 0, output)
            self.assertEqual(weft.verify_project(project, profiles), [])

    def test_an_old_compose_version_fails_with_both_versions(self) -> None:
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            catalog_path = project / "gradle" / "libs.versions.toml"
            catalog_path.write_text(
                catalog_path.read_text(encoding="utf-8").replace('compose = "1.12.1"', 'compose = "1.10.1"'),
                encoding="utf-8",
            )
            code, output = self.guard(project)
            self.assertEqual(code, 1, output)
            self.assertIn("1.10.1", output)
            self.assertIn("1.12 or newer", output)

    def test_an_alias_that_stops_following_compose_fails(self) -> None:
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            catalog_path = project / "gradle" / "libs.versions.toml"
            catalog_path.write_text(
                catalog_path.read_text(encoding="utf-8").replace(
                    'components-resources", version.ref = "compose"',
                    'components-resources", version = "1.13.0"',
                ),
                encoding="utf-8",
            )
            code, output = self.guard(project)
            self.assertEqual(code, 1, output)
            self.assertIn("version.ref = \"compose\"", output)

    def test_an_explicit_older_pin_fails_naming_the_file(self) -> None:
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            build = project / "composeApp" / "build.gradle.kts"
            build.write_text(
                build.read_text(encoding="utf-8")
                + '\ndependencies {\n    implementation("org.jetbrains.compose.components:components-resources:1.10.0")\n}\n',
                encoding="utf-8",
            )
            code, output = self.guard(project)
            self.assertEqual(code, 1, output)
            self.assertIn("composeApp/build.gradle.kts", output)
            self.assertIn("components-resources:1.10.0", output)

    def test_a_web_shell_without_the_alias_fails(self) -> None:
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            build = project / "webApp" / "build.gradle.kts"
            build.write_text(
                build.read_text(encoding="utf-8").replace(
                    "            implementation(libs.compose.components.resources)\n", ""
                ),
                encoding="utf-8",
            )
            code, output = self.guard(project)
            self.assertEqual(code, 1, output)
            self.assertIn("libs.compose.components.resources", output)

    def test_verification_reports_a_missing_guard(self) -> None:
        profiles = weft.load_profiles()
        with TemporaryDirectory() as directory:
            project = self.scaffold_web_app(directory)
            (project / weft.COMPOSE_RESOURCES_GUARD_PATH).unlink()
            errors = weft.verify_project(project, profiles)
            self.assertTrue(
                any("missing Web Compose Resources guard" in error for error in errors), errors
            )


def weft_compose_is_older(version: str) -> bool:
    """True when the scaffolded catalog's Compose version predates the Web reader floor."""
    parts = tuple(int(part) for part in version.split(".")[:2])
    return parts < (1, 12)


class RepositoryLanguageTests(unittest.TestCase):
    repo_root = Path("/workspace/build/project")
    korean = "\uac12\uc740"  # a token plus its particle, written as escapes to keep this file ASCII

    def test_marker_inside_the_korean_ui_skill_is_allowed(self) -> None:
        path = self.repo_root / "skills" / "weft-korean-ui" / "references" / "particles.md"
        text = f"<!-- WEFT_ALLOW_KOREAN: particle examples are the subject -->\n{self.korean}\n"

        with patch.object(weft, "ROOT", self.repo_root):
            self.assertTrue(weft.allows_korean_example(path, text))

    def test_korean_without_a_marker_is_reported(self) -> None:
        path = self.repo_root / "skills" / "weft-korean-ui" / "SKILL.md"
        text = f"# Skill\n{self.korean}\n"

        with patch.object(weft, "ROOT", self.repo_root):
            self.assertFalse(weft.allows_korean_example(path, text))

    def test_marker_outside_the_korean_ui_skill_is_reported(self) -> None:
        path = self.repo_root / "skills" / "weft-ui" / "SKILL.md"
        text = f"<!-- WEFT_ALLOW_KOREAN: borrowed marker -->\n{self.korean}\n"

        with patch.object(weft, "ROOT", self.repo_root):
            self.assertFalse(weft.allows_korean_example(path, text))

    def test_marker_needs_a_reason(self) -> None:
        path = self.repo_root / "skills" / "weft-korean-ui" / "references" / "particles.md"
        text = f"<!-- WEFT_ALLOW_KOREAN: -->\n{self.korean}\n"

        with patch.object(weft, "ROOT", self.repo_root):
            self.assertFalse(weft.allows_korean_example(path, text))

    def test_verify_reports_korean_outside_the_exception(self) -> None:
        with TemporaryDirectory() as directory:
            repo_root = Path(directory)
            allowed = repo_root / "skills" / "weft-korean-ui" / "references" / "particles.md"
            allowed.parent.mkdir(parents=True)
            allowed.write_text(f"<!-- WEFT_ALLOW_KOREAN: particle examples -->\n{self.korean}\n", encoding="utf-8")
            plain = repo_root / "docs" / "notes.md"
            plain.parent.mkdir(parents=True)
            plain.write_text(f"{self.korean}\n", encoding="utf-8")

            with patch.object(weft, "ROOT", repo_root):
                errors = weft.verify_repository_language()

        self.assertEqual(errors, [f"repository text must be English: docs/notes.md"])


class ProductResearchSkillTests(unittest.TestCase):
    def test_skill_is_registered_and_passes_its_own_rules(self) -> None:
        self.assertIn("weft-product-research", weft.REQUIRED_SKILLS)
        errors = [error for error in weft.verify_skills() if "weft-product-research" in error]
        self.assertEqual(errors, [])

    def test_missing_research_rule_is_reported(self) -> None:
        with TemporaryDirectory() as directory:
            repo_root = Path(directory)
            skill = repo_root / "skills" / "weft-product-research" / "SKILL.md"
            skill.parent.mkdir(parents=True)
            skill.write_text(
                "---\nname: weft-product-research\ndescription: a domain research skill with no rules"
                "\n---\n\n# Skill\n",
                encoding="utf-8",
            )

            with patch.object(weft, "ROOT", repo_root):
                errors = weft.verify_skills()

        self.assertTrue(
            any("required Weft policy rule" in error and "weft-product-research" in error for error in errors),
            errors,
        )


if __name__ == "__main__":
    unittest.main()
