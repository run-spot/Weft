#!/usr/bin/env python3
"""Small, dependency-free project profile and structural scaffold harness."""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any
from urllib.parse import unquote, urlparse


ROOT = Path(__file__).resolve().parents[1]
PROFILE_DIR = ROOT / "harness" / "profiles"
REQUIRED_DOCS = [
    "docs/direction.md",
    "docs/architecture/project-shapes.md",
    "docs/architecture/module-layout.md",
    "docs/architecture/apple-interop.md",
    "docs/architecture/dependency-policy.md",
    "docs/architecture/bridge-library.md",
    "docs/architecture/backend.md",
    "docs/architecture/toolchain-policy.md",
    "docs/harness.md",
]
REQUIRED_SKILLS = [
    "weft-architect",
    "weft-ui",
    "weft-scaffold",
    "weft-apple-bridge",
    "weft-review",
]
PROJECT_NAME_RE = re.compile(r"^[a-z][a-z0-9-]{1,62}$")
MARKDOWN_LINK_RE = re.compile(r"\]\(([^)]+)\)")
HANGUL_RE = re.compile(r"[\uac00-\ud7a3]")
DEPENDENCY_POLICY_PATH = ROOT / "harness" / "dependency-policy.json"
MODULE_AGENTS_FILE = "AGENTS.md"
MODULE_LANDMARK_MIN_CHARACTERS = 200
MODULE_LANDMARK_SECTIONS = (
    ("role or responsibility", ("role", "purpose", "responsib", "owns", "overview", "what this")),
    ("entry points or public API", ("entry", "api", "surface", "layout", "structure", "source", "map")),
    (
        "dependencies or hierarchy",
        (
            "depend",
            "consum",
            "upstream",
            "provide",
            "relation",
            "parent",
            "child",
            "leaf",
            "leaves",
            "submodule",
            "neighbor",
            "hierarch",
        ),
    ),
    ("module rules", ("rule", "constraint", "invariant", "policy", "must", "guard", "limit")),
    ("verification commands", ("verif", "check", "test", "validation", "command")),
)
MODULE_AGENTS_LINK_RE = re.compile(r"(\.{1,2}/[A-Za-z0-9_./-]*AGENTS\.md)")
MODULE_HEADING_RE = re.compile(r"^#{2,6}\s+(.+)$")
MODULE_TITLE_RE = re.compile(r"^#\s+(.+)$")
MODULE_FENCE_RE = re.compile(r"^\s*(```|~~~)")
MODULE_PLACEHOLDER_LINES = {"todo", "tbd", "wip", "placeholder", "coming soon", "-"}
CODEX_PLUGIN_ROOT = ROOT / "plugins" / "weft-app-builder"
CODEX_PLUGIN_MANIFEST_PATH = CODEX_PLUGIN_ROOT / "plugin.json"
CODEX_PLUGIN_COMPAT_MANIFEST_PATH = CODEX_PLUGIN_ROOT / ".codex-plugin" / "plugin.json"
CODEX_PLUGIN_SKILL_PATH = CODEX_PLUGIN_ROOT / "skills" / "weft-app-builder" / "SKILL.md"
CODEX_MARKETPLACE_PATH = ROOT / ".agents" / "plugins" / "marketplace.json"
GROOVY_DEPENDENCY_RE = re.compile(
    r"\b(?:api|implementation|compileOnly|runtimeOnly|[A-Za-z0-9_]*(?:Api|Implementation|CompileOnly|RuntimeOnly))\s+(['\"])([^'\"]+)\1"
)
ADD_DEPENDENCY_RE = re.compile(r"\b(dependencies\s*\.\s*)?add(?:Provider|AllLater|All)?\s*\(")
COORDINATE_RE = re.compile(r"(?P<group>[A-Za-z0-9_.-]+):(?P<artifact>[A-Za-z0-9_.-]+)")
GRADLE_PROJECT_KINDS = {
    "android-application",
    "compose-multiplatform-app",
    "kmp-library",
    "kmp-feature",
    "spring-boot-application",
    "server-feature",
}
REPOSITORY_TEXT_SUFFIXES = {".md", ".json", ".yml", ".yaml", ".py", ".sh"}
GENERATED_PATH_PARTS = {".git", ".gradle", "build", "checkouts", "swiftPMCheckout"}
REQUIRED_SKILL_RULES = {
    "weft-architect": (
        "dependency-policy.md",
        "required stack plus hard allowlist",
        "Ktor Client",
        "Koin Annotations",
        "Weft design system",
        "weft-designsystem",
        "montage",
        "material3",
        "miuix",
        "defaults to Montage",
        "exactly one design system",
        "is a policy violation",
        "requireDesignSystemForComposeUi",
        "Gradle multi-project build",
        "included",
        "build-logic",
        "UIApplicationDelegate",
        "app UI, state, and business behavior in Kotlin",
        "policy blocker",
        "Kotlin/Swift ownership boundaries",
        "A backend path is required: Spring Boot, Supabase, or client-only",
        "PKCE itself does not require an application backend",
        "If the team will operate a separate server, choose Spring Boot",
        "choose client-only",
        "core/<capability>",
        "feature/<capability>",
        "Preview every UI composable",
        "verifyWeftPlugins",
        "WEFT_MISSING_COMPOSE_PREVIEW",
        "hierarchical AGENTS.md landmark",
        "verifyWeftAgents",
        "Navigation 3",
        "WeftNavEntry",
        "@Factory",
        "getAll<WeftNavEntry>()",
        "WeftNavTransitions",
        "getAll<WeftContribution>()",
        "@ComponentScan",
        "@Single",
        "Koin DSL",
        "WEFT_ALLOW_MANUAL_WEFT_INSTALL",
        "distinct concrete type",
        "binds = [WeftContribution::class]",
        "WEFT_ALLOW_SHARED_BINDING",
        "weft.get(XPlugin::class)",
        "startup smoke test",
    ),
    "weft-ui": (
        "Weft design system",
        "defaults to Montage",
        "exactly one design system",
        "WeftTheme",
        "LocalWeftTheme",
        "WeftScaffold",
        "snackbarHost",
        "WeftBottomSheet",
        "WeftDialog",
        "WeftSnackbarHost",
        "contentWindowInsets",
        "WindowInsets.safeDrawing",
        "innerPadding",
        "enableEdgeToEdge",
        "imePadding",
        "navigationBarsPadding",
        "iOS safe area",
        "Preview every UI composable",
        "verifyWeftPlugins",
        "WEFT_MISSING_COMPOSE_PREVIEW",
    ),
    "weft-scaffold": (
        "dependency-policy.md",
        "required Ktor Client/Ktorfit/Kotlin Serialization stack",
        "Weft design system",
        "weft-designsystem",
        "montage",
        "material3",
        "miuix",
        "defaults to Montage",
        "exactly one design system",
        "is a policy violation",
        "Koin Annotations composition root",
        "multi-project Gradle layout",
        "included",
        "build-logic",
        "ios_implementation: kotlin-first",
        "ask whether the team will operate a separate server",
        "do not treat PKCE itself as requiring a backend",
        "core/<capability>",
        "feature/<capability>",
        "without a shared/ wrapper",
        "Preview every UI composable",
        "verifyWeftPlugins",
        "WEFT_MISSING_COMPOSE_PREVIEW",
        "hierarchical AGENTS.md landmark",
        "verifyWeftAgents",
        "Navigation 3",
        "weft-navigation",
        "@Factory",
        "getAll<WeftNavEntry>()",
        "nav3-koin-getall",
        "getAll<WeftContribution>()",
        "@ComponentScan",
        "Koin DSL",
        "WEFT_ALLOW_MANUAL_WEFT_INSTALL",
        "distinct concrete type",
        "binds = [WeftContribution::class]",
        "WEFT_ALLOW_SHARED_BINDING",
        "WEFT_ALLOW_DETACHED_CONTRIBUTION",
        "startup smoke test",
    ),
    "weft-apple-bridge": (
        "dependency-policy.md",
        "UIApplicationDelegate",
        "Objective-C-visible",
        "run.thespot.weft:weft-*",
        "widgets/extensions",
    ),
    "weft-review": (
        "dependency-policy.md",
        "required Ktor Client/Ktorfit/Kotlin Serialization",
        "Koin Annotations/Compiler Plugin",
        "Weft design system",
        "weft-designsystem",
        "montage",
        "material3",
        "miuix",
        "defaults to Montage",
        "exactly one design system",
        "is a policy violation",
        "included",
        "build-logic",
        "unapproved or unparsed dependency",
        "blocking policy violation",
        "Kotlin owns iOS app startup",
        "Objective-C-visible SDK façade",
        "Inventory every Swift source file",
        "Every Weft app must choose Spring Boot, Supabase, or client-only",
        "OAuth 2.0 Authorization Code with PKCE",
        "core/<capability>",
        "feature/<capability>",
        "Preview every UI composable",
        "verifyWeftPlugins",
        "WEFT_MISSING_COMPOSE_PREVIEW",
        "hierarchical AGENTS.md landmark",
        "verifyWeftAgents",
        "Navigation 3",
        "WeftNavEntry",
        "@Factory",
        "getAll<WeftNavEntry>()",
        "predictive",
        "getAll<WeftContribution>()",
        "@ComponentScan",
        "Koin DSL",
        "WEFT_ALLOW_MANUAL_WEFT_INSTALL",
        "distinct concrete type",
        "WEFT_ALLOW_SHARED_BINDING",
        "weft.get(XPlugin::class)",
        "startup smoke test",
    ),
}


class WeftError(Exception):
    pass


KOIN_DSL_IMPORT_RE = re.compile(
    r"^[ \t]*import[ \t]+org\.koin\.dsl\.(?:module|singleOf|factoryOf|scopedOf|bind|binds)\b",
    re.MULTILINE,
)
KOIN_MODULE_BUILDER_RE = re.compile(r"(?<![\w.])module[ \t]*\{")
WEFT_FACTORY_RE = re.compile(r"(?<![\w.])Weft[ \t]*\{")
WEFT_INSTALL_CALL_RE = re.compile(r"\binstall[ \t]*\(")
DI_ALLOW_KOIN_DSL_RE = re.compile(r"(?://|\*)[ \t]*WEFT_ALLOW_MANUAL_KOIN_DSL[ \t]*:[ \t]*\S")
DI_ALLOW_WEFT_INSTALL_RE = re.compile(r"(?://|\*)[ \t]*WEFT_ALLOW_MANUAL_WEFT_INSTALL[ \t]*:[ \t]*\S")
# Keep this artifact registry in sync with CapabilityRegistry.kt in weft-gradle-plugin.
CAPABILITY_PLUGIN_TYPES: dict[str, str] = {
    "GpsWeftContribution": "GpsPlugin",
    "GpsKoinModule": "GpsPlugin",
    "BluetoothWeftContribution": "BluetoothPlugin",
    "BluetoothKoinModule": "BluetoothPlugin",
    "WeftLiveWeftContribution": "LiveActivityPlugin",
    "WeftLiveKoinModule": "LiveActivityPlugin",
    "KakaoMapWeftContribution": "MapPlugin",
    "KakaoMapKoinModule": "MapPlugin",
    "NaverMapWeftContribution": "MapPlugin",
    "SupabaseLoginWeftContribution": "LoginPlugin",
    "SupabaseLoginKoinModule": "LoginPlugin",
    "FirebasePushWeftContribution": "PushPlugin",
    "FirebasePushKoinModule": "PushPlugin",
    "MontageDesignSystemWeftContribution": "WeftDesignSystem",
    "MontageDesignSystemKoinModule": "WeftDesignSystem",
    "Material3DesignSystemWeftContribution": "WeftDesignSystem",
    "Material3DesignSystemKoinModule": "WeftDesignSystem",
    "MiuixDesignSystemWeftContribution": "WeftDesignSystem",
    "MiuixDesignSystemKoinModule": "WeftDesignSystem",
}
SHARED_BINDING_TYPES = ("WeftContribution", "WeftNavEntry")
DESIGN_SYSTEM_TYPE = "WeftDesignSystem"
# Plugin symbols written in `install(...)` blocks, mapped to the capability they provide.
PLUGIN_SYMBOL_TYPES: dict[str, str] = {
    "Gps": "GpsPlugin",
    "Bluetooth": "BluetoothPlugin",
    "WeftLive": "LiveActivityPlugin",
    "KakaoMap": "MapPlugin",
    "NaverMap": "MapPlugin",
    "WeftLogin": "LoginPlugin",
    "WeftPush": "PushPlugin",
    "MontageDesignSystem": DESIGN_SYSTEM_TYPE,
    "Material3DesignSystem": DESIGN_SYSTEM_TYPE,
    "MiuixDesignSystem": DESIGN_SYSTEM_TYPE,
}
DI_ALLOW_SHARED_BINDING_RE = re.compile(r"(?://|\*)[ \t]*WEFT_ALLOW_SHARED_BINDING[ \t]*:[ \t]*\S")
DI_ALLOW_DETACHED_CONTRIBUTION_RE = re.compile(r"(?://|\*)[ \t]*WEFT_ALLOW_DETACHED_CONTRIBUTION[ \t]*:[ \t]*\S")


def strip_kotlin_source(source: str) -> str:
    """Blank comments and literal bodies while preserving offsets and line breaks."""
    output = list(source)
    index = 0
    while index < len(source):
        if source.startswith("//", index):
            while index < len(source) and source[index] != "\n":
                output[index] = " "
                index += 1
        elif source.startswith("/*", index):
            depth = 0
            while index < len(source):
                if source.startswith("/*", index):
                    depth += 1
                    output[index:index + 2] = [" ", " "]
                    index += 2
                elif source.startswith("*/", index):
                    depth -= 1
                    output[index:index + 2] = [" ", " "]
                    index += 2
                    if depth == 0:
                        break
                else:
                    if source[index] != "\n":
                        output[index] = " "
                    index += 1
        elif source.startswith('"""', index):
            index += 3
            while index < len(source):
                if source.startswith('"""', index):
                    index += 3
                    break
                if source[index] != "\n":
                    output[index] = " "
                index += 1
        elif source[index] == '"':
            index += 1
            while index < len(source):
                character = source[index]
                if character == "\\" and index + 1 < len(source):
                    output[index] = " "
                    if source[index + 1] != "\n":
                        output[index + 1] = " "
                    index += 2
                    continue
                if character == '"':
                    index += 1
                    break
                if character == "\n":
                    break
                output[index] = " "
                index += 1
        elif source[index] == "'":
            index += 1
            while index < len(source):
                character = source[index]
                if character == "\\" and index + 1 < len(source):
                    output[index] = " "
                    if source[index + 1] != "\n":
                        output[index + 1] = " "
                    index += 2
                    continue
                if character == "'" or character == "\n":
                    if character == "'":
                        index += 1
                    break
                output[index] = " "
                index += 1
        else:
            index += 1
    return "".join(output)


def _balanced_end(source: str, start: int, opening: str = "(", closing: str = ")") -> int | None:
    depth = 0
    for index in range(start, len(source)):
        if source[index] == opening:
            depth += 1
        elif source[index] == closing:
            depth -= 1
            if depth == 0:
                return index
    return None


def _simple_type_names(type_text: str) -> list[str]:
    return [
        name for match in re.finditer(r"((?:[A-Za-z_]\w*\.)*[A-Za-z_]\w*)", type_text)
        if (name := match.group(1).split(".")[-1]) != "class"
    ]


def _split_kotlin_arguments(value: str) -> list[str]:
    parts: list[str] = []
    start = depth = 0
    for index, character in enumerate(value):
        if character in "<([":
            depth += 1
        elif character in ">)]":
            depth = max(0, depth - 1)
        elif character == "," and depth == 0:
            parts.append(value[start:index].strip())
            start = index + 1
    if value[start:].strip():
        parts.append(value[start:].strip())
    return parts


def koin_definitions(source: str) -> list[dict[str, Any]]:
    """Read the statically obvious annotated Koin declarations from Kotlin source."""
    clean = strip_kotlin_source(source)
    annotation_re = re.compile(r"@(?:[A-Za-z_][\w]*\.)*(Single|Factory|KoinViewModel|KoinWorker)\b")
    declarations: list[dict[str, Any]] = []
    for annotation in annotation_re.finditer(clean):
        annotation_end = annotation.end()
        args = ""
        cursor = annotation_end
        while cursor < len(clean) and clean[cursor].isspace():
            cursor += 1
        if cursor < len(clean) and clean[cursor] == "(":
            end = _balanced_end(clean, cursor)
            if end is None:
                continue
            args = clean[cursor + 1:end]
            annotation_end = end + 1
        declaration_re = re.compile(
            r"(?:(?:@[A-Za-z_][\w.]*\s*(?:\([^\n]*?\))?\s*)|"
            r"(?:(?:public|private|internal|protected|open|final|abstract|override|data|sealed|enum|value|inline|suspend|operator|infix|tailrec|external|actual|expect|lateinit|const)\s+))*"
            r"(fun|class|object)\s+(?:<[^>]*>\s*)?([A-Za-z_][\w]*)"
        )
        declaration = declaration_re.search(clean, annotation_end, min(len(clean), annotation_end + 1200))
        if not declaration:
            continue
        between = clean[annotation_end:declaration.start()]
        if re.search(r"\b(?:fun|class|object)\s+[A-Za-z_]", between):
            continue
        kind, name = declaration.groups()
        annotation_prefix = clean[max(0, declaration.start() - 300):declaration.end()]
        qualifier = "named" if re.search(r"@[\w.]*?(?:Named|Qualifier)\b", annotation_prefix) else None
        binds_match = re.search(r"\bbinds\s*=\s*\[([^]]*)\]", args)
        binds = _simple_type_names(binds_match.group(1)) if binds_match else []
        supertypes: list[str] = []
        parameters: list[str] = []
        if kind == "fun":
            open_paren = clean.find("(", declaration.end())
            if open_paren < 0:
                continue
            close_paren = _balanced_end(clean, open_paren)
            if close_paren is None:
                continue
            for parameter in _split_kotlin_arguments(clean[open_paren + 1:close_paren]):
                if ":" in parameter:
                    parameters.extend(_simple_type_names(parameter.split(":", 1)[1].split("=", 1)[0]))
            tail = clean[close_paren + 1:]
            return_match = re.match(r"\s*:\s*([^={\n]+)", tail)
            if not return_match:
                continue
            return_type = return_match.group(1).strip()
            bind_type = _simple_type_names(return_type)[0] if _simple_type_names(return_type) else ""
        else:
            bind_type = name
            header_end = clean.find("{", declaration.end())
            if header_end < 0:
                header_end = clean.find("\n", declaration.end())
            header = clean[declaration.end():header_end if header_end >= 0 else len(clean)]
            constructor_open = clean.find("(", declaration.end())
            if constructor_open >= 0 and (header_end < 0 or constructor_open < header_end):
                constructor_close = _balanced_end(clean, constructor_open)
                if constructor_close is not None:
                    header = clean[constructor_close + 1:header_end if header_end >= 0 else len(clean)]
            colon = header.find(":")
            if colon >= 0:
                supertypes = _simple_type_names(header[colon + 1:])
            if kind == "class":
                open_paren = clean.find("(", declaration.end())
                if open_paren >= 0 and (header_end < 0 or open_paren < header_end):
                    close_paren = _balanced_end(clean, open_paren)
                    if close_paren is not None:
                        for parameter in _split_kotlin_arguments(clean[open_paren + 1:close_paren]):
                            if ":" in parameter:
                                parameters.extend(_simple_type_names(parameter.split(":", 1)[1].split("=", 1)[0]))
        if not bind_type:
            continue
        declarations.append({
            "name": name,
            "bind_type": bind_type,
            "qualifier": qualifier,
            "binds": binds,
            "supertypes": supertypes,
            "parameters": parameters,
            "line": clean.count("\n", 0, annotation.start()) + 1,
        })
    return declarations


def load_dependency_policy() -> dict[str, Any]:
    try:
        policy = json.loads(DEPENDENCY_POLICY_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        raise WeftError(f"cannot read dependency policy: {error}") from error
    if not isinstance(policy, dict):
        raise WeftError("dependency policy must be a JSON object")
    ui_stack = policy.get("uiStack")
    if not isinstance(ui_stack, dict):
        raise WeftError("dependency policy must define uiStack")
    design_systems = ui_stack.get("designSystems")
    if not isinstance(design_systems, list) or not design_systems:
        raise WeftError("dependency policy uiStack.designSystems must be a non-empty list")
    default_design_systems: list[str] = []
    for entry in design_systems:
        if not isinstance(entry, dict):
            raise WeftError("each uiStack.designSystems entry must be a JSON object")
        for field in ("id", "group", "artifact", "project"):
            value = entry.get(field)
            if not isinstance(value, str) or not value.strip():
                raise WeftError(f"uiStack.designSystems entries must define a non-empty {field}")
        if not isinstance(entry.get("default"), bool):
            raise WeftError("uiStack.designSystems entries must define a boolean default")
        if entry["default"]:
            default_design_systems.append(entry["id"])
        underlying = entry.get("underlying")
        if not isinstance(underlying, list) or any(
            not isinstance(rule, dict) or ("group" in rule) == ("groupPrefix" in rule)
            or not isinstance(rule.get("group", rule.get("groupPrefix")), str)
            or not rule.get("group", rule.get("groupPrefix")).strip()
            for rule in underlying
        ):
            raise WeftError(
                "uiStack.designSystems underlying must be a list of group/groupPrefix rules"
            )
    ids = [entry["id"] for entry in design_systems]
    if len(set(ids)) != len(ids):
        raise WeftError("uiStack.designSystems ids must be unique")
    if len(default_design_systems) != 1:
        raise WeftError("exactly one uiStack.designSystems entry must set default: true")
    if ui_stack.get("defaultDesignSystem") != default_design_systems[0]:
        raise WeftError("uiStack.defaultDesignSystem must name the entry marked default")
    import_prefixes = ui_stack.get("forbiddenImportPrefixes")
    if not isinstance(import_prefixes, list) or any(
        not isinstance(prefix, str) or not prefix.strip() for prefix in import_prefixes
    ):
        raise WeftError("dependency policy uiStack.forbiddenImportPrefixes must be a list of strings")
    forbidden = ui_stack.get("forbiddenDirectDependencies")
    if not isinstance(forbidden, list) or any(
        not isinstance(rule, dict) or ("group" in rule) == ("groupPrefix" in rule)
        or not isinstance(rule.get("group", rule.get("groupPrefix")), str)
        or not rule.get("group", rule.get("groupPrefix")).strip()
        for rule in forbidden
    ):
        raise WeftError("dependency policy uiStack.forbiddenDirectDependencies must be a list of group/groupPrefix rules")
    if "rule" in ui_stack and (not isinstance(ui_stack["rule"], str) or not ui_stack["rule"].strip()):
        raise WeftError("dependency policy uiStack.rule must be a non-empty string")
    required_stack = policy.get("requiredApplicationStack")
    if not isinstance(required_stack, dict):
        raise WeftError("dependency policy must define requiredApplicationStack")
    gradle_policy = required_stack.get("gradle")
    if not isinstance(gradle_policy, dict):
        raise WeftError("dependency policy must define requiredApplicationStack.gradle")
    namespaces = gradle_policy.get("moduleNamespaces")
    if not isinstance(namespaces, dict) or not {"core", "feature"} <= namespaces.keys():
        raise WeftError("dependency policy moduleNamespaces must define core and feature")
    for role in ("core", "feature"):
        namespace = namespaces[role]
        if not isinstance(namespace, str) or not re.fullmatch(r"[A-Za-z0-9_-]+", namespace):
            raise WeftError(f"dependency policy moduleNamespaces.{role} must be a path component")
    forbidden_prefixes = gradle_policy.get("forbiddenModulePrefixes")
    if not isinstance(forbidden_prefixes, list) or any(
        not isinstance(prefix, str) or not re.fullmatch(r"[A-Za-z0-9_-]+", prefix)
        for prefix in forbidden_prefixes
    ):
        raise WeftError("dependency policy forbiddenModulePrefixes must be a list of path components")
    return policy


def validate_profile(profile_name: str, profile: dict[str, Any]) -> dict[str, Any]:
    if not isinstance(profile, dict):
        raise WeftError(f"{profile_name} must be a JSON object")
    required = {
            "schemaVersion",
            "id",
            "title",
            "description",
            "uiSharing",
            "backend",
            "standardModules",
            "modules",
    }
    missing = required - profile.keys()
    if missing:
        raise WeftError(f"{profile_name} is missing fields: {', '.join(sorted(missing))}")
    if profile["schemaVersion"] != 1:
        raise WeftError(f"{profile_name} uses unsupported schemaVersion {profile['schemaVersion']}")
    if profile["backend"] not in {"spring-boot", "supabase", "none"}:
        raise WeftError(f"{profile_name}: backend must be spring-boot, supabase, or none")
    if not isinstance(profile["id"], str) or not profile["id"].strip():
        raise WeftError(f"{profile_name} must declare a non-empty profile id")
    if not isinstance(profile["modules"], list) or not profile["modules"]:
        raise WeftError(f"{profile_name} must list one or more modules")

    dependency_policy = load_dependency_policy()
    required_stack = dependency_policy["requiredApplicationStack"]
    gradle_policy = required_stack["gradle"]
    module_namespaces = gradle_policy["moduleNamespaces"]
    forbidden_prefixes = set(gradle_policy["forbiddenModulePrefixes"])
    seen_paths: set[str] = set()
    modules_by_path: dict[str, dict[str, Any]] = {}
    for module in profile["modules"]:
        if not isinstance(module, dict) or not {"path", "kind", "responsibility", "sourceSets"} <= module.keys():
            raise WeftError(f"{profile_name} has an invalid module entry")
        if not all(isinstance(module[key], str) for key in ("path", "kind", "responsibility")):
            raise WeftError(f"{profile_name} has an invalid module entry")
        module_path = Path(module["path"])
        if module_path.is_absolute() or ".." in module_path.parts or str(module_path) in seen_paths:
            raise WeftError(f"{profile_name} has an unsafe or duplicate module path: {module['path']}")
        if not module_path.parts:
            raise WeftError(f"{profile_name} has an invalid module path: {module['path']}")
        seen_paths.add(str(module_path))
        modules_by_path[str(module_path)] = module
        if not isinstance(module["sourceSets"], list):
            raise WeftError(f"{profile_name}: {module['path']} sourceSets must be a list")
        if module_path.parts[0] in forbidden_prefixes:
            raise WeftError(
                f"{profile_name} modules must use top-level core/<capability> and feature/<capability> namespaces; "
                f"forbidden module namespace: {module_path.parts[0]}"
            )
        expected_namespace = {
            "kmp-library": module_namespaces["core"],
            "kmp-feature": module_namespaces["feature"],
        }.get(module["kind"])
        if expected_namespace is not None and module_path.parts[0] != expected_namespace:
            raise WeftError(
                f"{profile_name} modules must use top-level core/<capability> and feature/<capability> namespaces: "
                f"{module['path']}"
            )

    standard_modules = profile["standardModules"]
    required_roles = {"network", "presentation", "compositionRoot", "buildLogic"}
    if (
        not isinstance(standard_modules, dict)
        or set(standard_modules) != required_roles
        or any(not isinstance(module_path, str) for module_path in standard_modules.values())
    ):
        raise WeftError(f"{profile_name} must map the required app stack to standard modules")
    for role, module_path in standard_modules.items():
        if module_path not in modules_by_path:
            raise WeftError(f"{profile_name} standard module {role} does not exist: {module_path}")
    if modules_by_path[standard_modules["buildLogic"]]["kind"] != "gradle-build-logic":
        raise WeftError(f"{profile_name} buildLogic must point to a gradle-build-logic module")
    if modules_by_path[standard_modules["network"]]["kind"] != "kmp-library":
        raise WeftError(f"{profile_name} network must point to a kmp-library module")
    if modules_by_path[standard_modules["presentation"]]["kind"] not in {
        "compose-multiplatform-app",
        "kmp-feature",
    }:
        raise WeftError(f"{profile_name} presentation must point to a Compose app or KMP feature module")
    if modules_by_path[standard_modules["compositionRoot"]]["kind"] not in {
        "compose-multiplatform-app",
        "kmp-feature",
    }:
        raise WeftError(f"{profile_name} compositionRoot must point to a Compose app or KMP feature module")
    project_modules = [module for module in profile["modules"] if module["kind"] in GRADLE_PROJECT_KINDS]
    if len(project_modules) < 2:
        raise WeftError(f"{profile_name} must define a multi-project Gradle app")
    module_kinds = {module["kind"] for module in profile["modules"]}
    if profile["backend"] == "supabase" and "supabase-project" not in module_kinds:
        raise WeftError(f"{profile_name} must include a supabase-project module")
    if profile["backend"] == "spring-boot" and "spring-boot-application" not in module_kinds:
        raise WeftError(f"{profile_name} must include a spring-boot-application module")
    if profile["backend"] == "none" and module_kinds & {"spring-boot-application", "supabase-project"}:
        raise WeftError(f"{profile_name} client-only profiles must not declare server or Supabase modules")
    if profile["backend"] == "supabase" and "spring-boot-application" in module_kinds:
        raise WeftError(f"{profile_name} cannot combine Supabase with a Spring Boot backend")
    if profile["backend"] == "spring-boot" and "supabase-project" in module_kinds:
        raise WeftError(f"{profile_name} cannot combine Spring Boot with a Supabase backend")
    return profile


def load_profiles() -> dict[str, dict[str, Any]]:
    profiles: dict[str, dict[str, Any]] = {}
    if not PROFILE_DIR.is_dir():
        raise WeftError(f"profile directory is missing: {PROFILE_DIR}")

    for path in sorted(PROFILE_DIR.glob("*.json")):
        try:
            profile = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError) as error:
            raise WeftError(f"cannot read profile {path.name}: {error}") from error
        profile = validate_profile(path.name, profile)
        if profile["id"] in profiles:
            raise WeftError(f"duplicate profile id: {profile['id']}")
        profiles[profile["id"]] = profile

    if not profiles:
        raise WeftError("no profile manifests found")
    return profiles


def show_profiles(profiles: dict[str, dict[str, Any]]) -> None:
    for profile in profiles.values():
        print(f"{profile['id']} — {profile['title']}")
        print(f"  {profile['description']}")


def show_plan(profile: dict[str, Any]) -> None:
    print(f"# {profile['title']} ({profile['id']})")
    print()
    print(profile["description"])
    print()
    print(f"- UI sharing: {profile['uiSharing']}")
    if profile["backend"] == "none":
        print("- Backend: none (client-only; no Weft-operated backend)")
    else:
        print(f"- Backend: {profile['backend']}")
    print("- Module layout: top-level :core:<capability> and :feature:<capability> namespaces; no shared/ wrapper")
    if profile["backend"] == "none":
        print("- Authentication: OAuth 2.0 Authorization Code with PKCE against an external issuer when the app signs users in")
    else:
        print("- Authentication: OAuth 2.0 Authorization Code with PKCE")
    print("- Required stack: Ktor Client + Ktorfit + Kotlin Serialization; Koin Annotations; exactly one Weft design system (`weft-designsystem-montage` is the default, or `weft-designsystem-material3` / `weft-designsystem-miuix`)")
    print("- Navigation: Navigation 3 (nav3) with weft-navigation, feature @Factory entries, and getAll<WeftNavEntry>()")
    print("- Gradle: multi-project build with included build-logic and weft.* convention plugins")
    print("- Dependency policy: required stack plus strict direct-dependency allowlist")
    print("- iOS implementation: Kotlin-first; Swift is limited to Xcode bootstrap, widgets/extensions, and SDK façades")
    print("- Toolchain: choose an officially compatible tuple; no versions are pinned by this plan.")
    print()
    print("## Modules")
    for module in profile["modules"]:
        print(f"- `{module['path']}` ({module['kind']}): {module['responsibility']}")
    print()
    print("Stack module ownership:")
    for role, module_path in profile["standardModules"].items():
        print(f"- {role}: {module_path}")
    print()
    print("This plan records the required build architecture. The current scaffold is still structural and needs validated build files.")


MODULE_RELATIONS = {
    "gradle-build-logic": (
        "- Depends on: the Gradle, Kotlin, and version-catalog baseline only.",
        "- Depended on by: every Gradle project in this build through the `weft.*` convention plugins.",
    ),
    "android-application": (
        "- Depends on: the shared UI module (CMP profiles) and the `feature/<capability>` modules.",
        "- Depended on by: nothing; this module is a product entry point.",
    ),
    "ios-application": (
        "- Depends on: the Kotlin framework built by the shared UI module.",
        "- Depended on by: nothing; this module is a product entry point.",
    ),
    "compose-multiplatform-app": (
        "- Depends on: `core/<capability>` and `feature/<capability>` modules.",
        "- Depended on by: `androidApp` and `iosApp`.",
    ),
    "kmp-library": (
        "- Depends on: the platform and library baseline only; never on a feature module.",
        "- Depended on by: the `feature/<capability>` modules and the app shells.",
    ),
    "kmp-feature": (
        "- Depends on: `core/<capability>` modules.",
        "- Depended on by: the composition root and the app shells.",
    ),
    "spring-boot-application": (
        "- Depends on: `server/feature/<capability>` modules.",
        "- Depended on by: nothing; this module is the server entry point.",
    ),
    "server-feature": (
        "- Depends on: the server application configuration and JVM client contracts.",
        "- Depended on by: `serverApp`.",
    ),
    "supabase-project": (
        "- Depends on: nothing in the Gradle build; app modules reach it over HTTPS.",
        "- Depended on by: the app modules that sign in or call application APIs.",
    ),
}
UI_MODULE_KINDS = {"android-application", "compose-multiplatform-app", "kmp-feature"}


def module_gradle_path(module_path: str) -> str:
    return ":" + module_path.replace("/", ":")


def module_agents_template(module: dict[str, Any], composition_root: bool = False) -> str:
    """The hierarchical landmark a generated module starts with."""
    module_path = module["path"]
    gradle_path = module_gradle_path(module_path)
    parent_link = "../" * (module_path.count("/") + 1) + MODULE_AGENTS_FILE
    lines = [
        f"# `{gradle_path}` {module['kind']} module",
        "",
        f"Read the project map in [{parent_link}]({parent_link}) first; this file is the landmark for this module only.",
        "",
        "## Role",
        "",
        f"{module['responsibility']}",
        "",
        "## Entry points",
        "",
    ]
    if module["sourceSets"]:
        lines.extend(
            f"- `src/{source_set}/` — planned source set; record the files an agent should read first."
            for source_set in module["sourceSets"]
        )
    else:
        lines.append("- Record the files an agent should read first in this module.")
    lines.extend(
        [
            "- Public API: record the types and functions this module exposes to the rest of the app.",
            "",
            "## Dependencies",
            "",
            *MODULE_RELATIONS.get(
                module["kind"],
                (
                    "- Depends on: record the modules this one calls.",
                    "- Depended on by: record the modules that call this one.",
                ),
            ),
            "",
            "## Rules",
            "",
            "- Stay inside the required Weft stack and the direct-dependency allowlist in `harness/dependency-policy.json`.",
        ]
    )
    if module["kind"] in UI_MODULE_KINDS:
        lines.append(
            "- Give every concrete `@Composable` a deterministic `@Preview`; `verifyWeftPlugins` fails without it."
        )
        lines.append(
            "- Never declare two unqualified definitions of one shared type (`WeftContribution`, `WeftNavEntry`)."
        )
    if composition_root:
        lines.append(
            "- Contributions keep a distinct concrete type and `binds = [WeftContribution::class]`; this module ships the startup smoke test."
        )
    lines.extend(
        [
            "- Update this landmark when the module's role, entry points, or dependencies change.",
            "",
            "## Verification",
            "",
            f"- `./gradlew {gradle_path}:check`",
            "",
        ]
    )
    return "\n".join(lines)


def write_module(root: Path, module: dict[str, Any], composition_root: bool = False) -> None:
    module_root = root / module["path"]
    module_root.mkdir(parents=True, exist_ok=True)
    readme = [
        f"# {module['path']}",
        "",
        f"**Kind:** `{module['kind']}`",
        "",
        f"{module['responsibility']}",
        "",
    ]
    if module["kind"] == "supabase-project":
        readme.extend(
            [
                "This directory is a structural scaffold, not a deployable Supabase project. Add and validate Supabase CLI configuration, migrations, policies, and Edge Functions before deployment.",
                "",
                "Never commit access tokens, database passwords, OAuth client secrets, or Supabase secret/service-role keys. Use ignored local environment files and deployment secret storage.",
            ]
        )
    elif module["kind"] == "gradle-build-logic":
        readme.append(
            "This is the included Gradle build for shared app convention plugins. Add versioned weft.* convention plugins here and include this build from the root settings file."
        )
    else:
        readme.append(
            "This directory was generated as a structural scaffold. Add Gradle/Xcode configuration only after selecting and validating a toolchain tuple."
        )
    if module["sourceSets"]:
        readme.extend(["", "## Planned source sets", ""])
        readme.extend(f"- `{source_set}`" for source_set in module["sourceSets"])
        for source_set in module["sourceSets"]:
            (module_root / "src" / source_set).mkdir(parents=True, exist_ok=True)
    (module_root / "README.md").write_text("\n".join(readme) + "\n", encoding="utf-8")
    (module_root / MODULE_AGENTS_FILE).write_text(
        module_agents_template(module, composition_root), encoding="utf-8"
    )


def project_agents_template(name: str, profile: dict[str, Any]) -> str:
    """The root map that makes every module landmark hierarchical instead of isolated."""
    lines = [
        f"# `{name}` project map",
        "",
        f"Generated from Weft profile `{profile['id']}`. This is the root landmark: read it, then the "
        "`AGENTS.md` of the module you are changing. Each module landmark is deliberately short so an "
        "agent loads one module's map instead of the whole repository.",
        "",
        "## Role",
        "",
        f"{profile['description']}",
        "",
        "## Modules",
        "",
    ]
    for module in profile["modules"]:
        lines.append(
            f"- `{module['path']}` (`{module_gradle_path(module['path'])}`) — {module['responsibility']}"
        )
    lines.extend(
        [
            "",
            "## Entry points",
            "",
            "- WEFT.md records the selected architecture decisions and the build work still open.",
            "- Each module's own `AGENTS.md` names the files to read first there.",
            "",
            "## Dependencies",
            "",
            "- Every Gradle project applies a `weft.*` convention plugin from `build-logic`.",
            "- App shells depend on the shared UI module and the profile's `core/<capability>` and `feature/<capability>` modules.",
            "",
            "## Rules",
            "",
            "- Keep every module landmark present and current; `verifyWeftAgents` fails a build whose module document is missing or a placeholder.",
            "- Keep the required Weft stack and the direct-dependency allowlist in every module.",
            "",
            "## Verification",
            "",
            "- `python3 scripts/weft.py verify --project .` from the Weft checkout.",
            "- `./gradlew check` once the Gradle build exists.",
            "",
        ]
    )
    return "\n".join(lines)


def scaffold(
    profile: dict[str, Any],
    name: str,
    output: Path,
    design_system: str = "montage",
) -> None:
    if not PROJECT_NAME_RE.fullmatch(name):
        raise WeftError("project name must be 2–63 lowercase letters, digits, or hyphens and start with a letter")
    policy = load_dependency_policy()
    available_design_systems = design_system_ids(policy)
    if design_system not in available_design_systems:
        raise WeftError(
            "design system must be one of " + ", ".join(available_design_systems)
        )

    target = output.expanduser().resolve()
    if target == ROOT or target in ROOT.parents:
        raise WeftError("output must not overwrite or contain the Weft toolkit repository")
    if target.exists() and any(target.iterdir()):
        raise WeftError(f"output directory is not empty: {target}")

    target.mkdir(parents=True, exist_ok=True)
    composition_root_path = profile["standardModules"]["compositionRoot"]
    for module in profile["modules"]:
        write_module(target, module, module["path"] == composition_root_path)

    module_lines = [f"- `{module['path']}`: {module['responsibility']}" for module in profile["modules"]]
    if profile["backend"] == "none":
        backend_decisions = [
            "- Record device-local persistence and any external API or OIDC issuer used by the client.",
            "- Keep provider credentials and public client identifiers out of client code.",
        ]
    else:
        backend_decisions = [
            "- Record the PKCE authorization issuer, app callback URLs, verifier/token storage boundary, and API token validation owner.",
            "- Provision credentials through the selected backend's deployment secret store; never commit production secrets.",
        ]
    manifest = [
        "# Weft project manifest",
        "",
        f"project: {name}",
        f"profile: {profile['id']}",
        "generator_version: 0.2.0",
        "ui_sharing: " + profile["uiSharing"],
        "backend: " + profile["backend"],
        "module_layout: top-level-core-feature",
        "module_agents: hierarchical-per-module",
        "auth_flow: oauth2-authorization-code-pkce",
        "app_stack: weft-standard",
        "networking: ktor-client-ktorfit-kotlinx-serialization",
        f"design_system: {design_system}",
        "dependency_injection: koin-annotations",
        "navigation: nav3-koin-getall",
        "gradle_structure: multi-project-with-build-logic",
        "dependency_policy: required-stack-and-strict-allowlist",
        "ios_implementation: kotlin-first",
        "toolchain_status: undecided",
        "",
        "## Decisions to finish",
        "",
        "- Select an exact Kotlin/Gradle/AGP/Compose/Xcode tuple using the Weft toolchain policy.",
        "- Implement the required core network Ktor/Ktorfit stack, profile-owned Koin composition root, and platform HTTP engines.",
        f"- Install exactly one design system: `:weft-designsystem:{design_system}` (montage is the default when the choice is unspecified; material3 and miuix are the alternatives). Screen code uses the Weft* components and WeftTheme tokens from :weft-core.",
        "- Implement the Navigation 3 host: weft-navigation, a WeftNavEntry @Factory in every feature module, and getAll<WeftNavEntry>() in the presentation module.",
        "- Add build-logic convention plugins, apply a weft.* convention in every Gradle project, and enforce dependency verification by default.",
        "- Add build scripts and CI, then verify Android, iOS, Ktorfit generation, Koin graph checks, and Montage rendering before calling this project build-ready.",
        "- Write the startup smoke test: start the real Koin application, resolve `Weft`, and resolve every installed plugin type and `WeftNavEntry`, so a Koin registry overwrite or a detached contribution fails in CI instead of at first launch.",
        *backend_decisions,
        "- Keep app startup, UIApplicationDelegate-level behavior, app UI, and business logic in Kotlin; limit Swift app code to an Xcode bootstrap/forwarder.",
        "- Record any Swift widget/extension or Objective-C-visible SwiftPM SDK façade as a narrow platform exception.",
        "- Record platform-specific requirements and any deviations from this profile.",
        "",
        "## Modules",
        "",
        *module_lines,
    ]
    (target / "WEFT.md").write_text("\n".join(manifest) + "\n", encoding="utf-8")
    (target / MODULE_AGENTS_FILE).write_text(project_agents_template(name, profile), encoding="utf-8")
    (target / "README.md").write_text(
        f"# {name}\n\nGenerated with Weft profile `{profile['id']}`.\n\n"
        "This is a structural scaffold, not a build-ready app. It records the mandatory Weft app stack; see WEFT.md for the build and validation work still required.\n",
        encoding="utf-8",
    )
    print(f"Created structural scaffold at {target}")
    print("Next: implement the required stack and build-logic conventions, select a verified toolchain tuple, then validate Android and iOS.")


def verify_skills() -> list[str]:
    errors: list[str] = []
    for skill_name in REQUIRED_SKILLS:
        skill_file = ROOT / "skills" / skill_name / "SKILL.md"
        if not skill_file.is_file():
            errors.append(f"missing skill entrypoint: {skill_file.relative_to(ROOT)}")
            continue
        text = skill_file.read_text(encoding="utf-8")
        match = re.match(r"^---\s*\n(.*?)\n---\s*\n", text, re.DOTALL)
        if not match:
            errors.append(f"invalid YAML frontmatter: {skill_file.relative_to(ROOT)}")
            continue
        frontmatter = match.group(1)
        name_match = re.search(r"^name:\s*['\"]?([^'\"\n]+)", frontmatter, re.MULTILINE)
        description_match = re.search(r"^description:\s*['\"]?([^'\"\n]+)", frontmatter, re.MULTILINE)
        if not name_match or name_match.group(1).strip() != skill_name:
            errors.append(f"skill name does not match directory: {skill_file.relative_to(ROOT)}")
        if not description_match or "TODO" in description_match.group(1) or len(description_match.group(1).strip()) < 20:
            errors.append(f"skill description is missing or too short: {skill_file.relative_to(ROOT)}")
        if "[TODO" in text:
            errors.append(f"unfinished skill placeholder: {skill_file.relative_to(ROOT)}")
        for rule in REQUIRED_SKILL_RULES.get(skill_name, ()):
            if rule.casefold() not in text.casefold():
                errors.append(f"skill is missing required Weft policy rule '{rule}': {skill_file.relative_to(ROOT)}")
    return errors


def verify_codex_plugin() -> list[str]:
    errors: list[str] = []
    for path in (
        CODEX_PLUGIN_MANIFEST_PATH,
        CODEX_PLUGIN_COMPAT_MANIFEST_PATH,
        CODEX_PLUGIN_SKILL_PATH,
        CODEX_MARKETPLACE_PATH,
    ):
        if not path.is_file():
            errors.append(f"missing Codex plugin file: {path.relative_to(ROOT)}")
    if errors:
        return errors

    try:
        manifest = json.loads(CODEX_PLUGIN_MANIFEST_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"cannot read Codex plugin manifest: {error}"]
    if manifest.get("name") != "weft-app-builder":
        errors.append("Codex plugin manifest name must be weft-app-builder")
    if not re.fullmatch(r"\d+\.\d+\.\d+(?:-[A-Za-z0-9.-]+)?", str(manifest.get("version", ""))):
        errors.append("Codex plugin manifest must declare a semantic version")
    extensions = manifest.get("extensions")
    openai_extension = extensions.get("com.openai", {}) if isinstance(extensions, dict) else {}
    plugin_interface = openai_extension.get("interface") if isinstance(openai_extension, dict) else None
    if not isinstance(plugin_interface, dict):
        errors.append("Codex plugin manifest must declare the OpenAI plugin interface")
    else:
        if plugin_interface.get("displayName") != "Weft App Builder":
            errors.append("Codex plugin display name must be Weft App Builder")
        default_prompts = plugin_interface.get("defaultPrompt")
        if not isinstance(default_prompts, list) or not any(
            isinstance(prompt, str) and "$weft-app-builder" in prompt
            for prompt in default_prompts
        ):
            errors.append("Codex plugin default prompt must reference $weft-app-builder")
    try:
        compatibility_manifest = json.loads(
            CODEX_PLUGIN_COMPAT_MANIFEST_PATH.read_text(encoding="utf-8")
        )
    except (OSError, json.JSONDecodeError) as error:
        return [*errors, f"cannot read Codex compatibility manifest: {error}"]
    if compatibility_manifest.get("name") != manifest.get("name"):
        errors.append("Codex compatibility manifest name must match the portable manifest")
    if compatibility_manifest.get("version") != manifest.get("version"):
        errors.append("Codex compatibility manifest version must match the portable manifest")
    if compatibility_manifest.get("skills") != "./skills/":
        errors.append("Codex compatibility manifest must declare the packaged skills directory")

    plugin_skill = CODEX_PLUGIN_SKILL_PATH.read_text(encoding="utf-8")
    skill_frontmatter = re.match(r"^---\s*\n(.*?)\n---\s*\n", plugin_skill, re.DOTALL)
    if not skill_frontmatter:
        errors.append("Codex plugin skill must have YAML frontmatter")
    elif not re.search(r"^name:\s*weft-app-builder\s*$", skill_frontmatter.group(1), re.MULTILINE):
        errors.append("Codex plugin skill frontmatter must name weft-app-builder")
    else:
        if not re.search(r"^description:\s*\S.{19,}$", skill_frontmatter.group(1), re.MULTILINE):
            errors.append("Codex plugin skill must declare a descriptive frontmatter entry")

    try:
        marketplace = json.loads(CODEX_MARKETPLACE_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [*errors, f"cannot read Codex plugin marketplace: {error}"]
    if marketplace.get("name") != "weft-local":
        errors.append("Codex plugin marketplace name must be weft-local")
    entries = [
        entry for entry in marketplace.get("plugins", [])
        if isinstance(entry, dict) and entry.get("name") == "weft-app-builder"
    ]
    if len(entries) != 1:
        errors.append("Codex plugin marketplace must contain exactly one weft-app-builder entry")
        return errors
    entry = entries[0]
    source = entry.get("source")
    source_path = source.get("path") if isinstance(source, dict) and source.get("source") == "local" else None
    if not isinstance(source_path, str) or not source_path.startswith("./") or ".." in Path(source_path).parts:
        errors.append("Codex plugin marketplace must use a local path inside the repository")
    elif (ROOT / source_path.removeprefix("./")).resolve() != CODEX_PLUGIN_ROOT.resolve():
        errors.append("Codex plugin marketplace source path must point to plugins/weft-app-builder")
    entry_policy = entry.get("policy")
    if not isinstance(entry_policy, dict) or not {"installation", "authentication"} <= entry_policy.keys():
        errors.append("Codex plugin marketplace entry must declare installation and authentication policy")
    if not isinstance(entry.get("category"), str) or not entry["category"].strip():
        errors.append("Codex plugin marketplace entry must declare a category")
    return errors


def verify_toolkit(profiles: dict[str, dict[str, Any]]) -> list[str]:
    errors: list[str] = []
    for path in REQUIRED_DOCS:
        if not (ROOT / path).is_file():
            errors.append(f"missing required document: {path}")
    try:
        dependency_policy = load_dependency_policy()
    except WeftError as error:
        errors.append(str(error))
    else:
        if (
            dependency_policy.get("schemaVersion") != 4
            or dependency_policy.get("mode") != "strict-direct-dependency-allowlist"
        ):
            errors.append("dependency policy must use schemaVersion 4 and strict direct-dependency mode")
        required_stack = dependency_policy.get("requiredApplicationStack")
        if not isinstance(required_stack, dict):
            errors.append("dependency policy must define requiredApplicationStack")
        elif not {"dependencies", "plugins", "gradle"} <= required_stack.keys():
            errors.append("requiredApplicationStack must define dependencies, plugins, and Gradle structure")
    errors.extend(verify_skills())
    errors.extend(verify_codex_plugin())
    errors.extend(verify_relative_markdown_links())
    errors.extend(verify_repository_language())
    errors.extend(verify_top_level_module_layout())
    errors.extend(verify_repository_module_agents())
    required_profiles = {
        "kmp-core-supabase",
        "kmp-core-spring-service",
        "kmp-core-client-only",
        "cmp-supabase",
        "cmp-spring-service",
        "cmp-client-only",
    }
    missing_profiles = required_profiles - set(profiles)
    if missing_profiles:
        errors.append(f"missing starter profiles: {sorted(missing_profiles)}")
    expected_matrix = {
        ("kotlin-platform", "spring-boot"),
        ("kotlin-platform", "supabase"),
        ("kotlin-platform", "none"),
        ("compose", "spring-boot"),
        ("compose", "supabase"),
        ("compose", "none"),
    }
    actual_matrix = {(profile["uiSharing"], profile["backend"]) for profile in profiles.values()}
    if not expected_matrix <= actual_matrix:
        errors.append(
            "starter profiles must cover both UI-sharing modes (kotlin-platform and compose) "
            "with all three backend paths (spring-boot, supabase, and none)"
        )
    return errors


def verify_top_level_module_layout() -> list[str]:
    errors: list[str] = []
    vocabulary_paths = (
        "docs/architecture/module-layout.md",
        "docs/architecture/dependency-policy.md",
        "docs/harness.md",
        "docs/architecture/project-shapes.md",
        "docs/architecture/backend.md",
        "skills/weft-architect/SKILL.md",
        "skills/weft-scaffold/SKILL.md",
        "skills/weft-review/SKILL.md",
        "plugins/weft-app-builder/skills/weft-app-builder/SKILL.md",
        "plugins/weft-app-builder/skills/weft-app-builder/references/required-stack.md",
    )
    for relative in vocabulary_paths:
        path = ROOT / relative
        if not path.is_file():
            errors.append(f"missing module layout document: {relative}")
            continue
        content = path.read_text(encoding="utf-8")
        for vocabulary in ("core/<capability>", "feature/<capability>"):
            if vocabulary not in content:
                errors.append(f"module layout vocabulary is missing '{vocabulary}' in {relative}")

    forbidden_phrases = ("shared" + "/" + "core", "shared" + "/" + "feature")
    text_suffixes = {".md", ".json", ".py", ".yml", ".yaml"}
    for path in ROOT.rglob("*"):
        if (
            not path.is_file()
            or is_generated_path(path)
            or path.suffix.lower() not in text_suffixes
        ):
            continue
        content = path.read_text(encoding="utf-8")
        if any(phrase in content for phrase in forbidden_phrases):
            errors.append(
                f"module layout must stay at the top level: {path.relative_to(ROOT)} references a shared/ wrapper module"
            )
    return errors


def parse_module_landmark(text: str) -> tuple[str | None, list[str], str, list[str]]:
    """Splits a module landmark into its title, headings, narrative, and AGENTS.md links."""
    title: str | None = None
    headings: list[str] = []
    narrative: list[str] = []
    in_fence = False
    for line in text.splitlines():
        if MODULE_FENCE_RE.match(line):
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        trimmed = line.strip()
        if not trimmed:
            continue
        if title is None and not trimmed.startswith("##"):
            match = MODULE_TITLE_RE.match(trimmed)
            if match:
                title = match.group(1).strip()
                continue
        heading = MODULE_HEADING_RE.match(trimmed)
        if heading:
            headings.append(heading.group(1).strip())
            continue
        if trimmed.startswith("#"):
            continue
        if trimmed.lower() in MODULE_PLACEHOLDER_LINES:
            continue
        narrative.append(trimmed)
    links = sorted(set(MODULE_AGENTS_LINK_RE.findall(text)))
    return title, headings, " ".join(narrative), links


def normalize_module_name(value: str) -> str:
    return re.sub(r"[^a-z0-9]", "", value.lower())


def module_landmark_findings(
    text: str, module_names: list[str], parent_doc_exists: bool
) -> list[str]:
    """Returns why a module document cannot serve as a landmark, or nothing when it passes.

    The mirror of `ModuleLandmark.evaluate` in `:weft-gradle-plugin`, so a generated project and a
    built app reject the same document for the same reason.
    """
    title, headings, narrative, links = parse_module_landmark(text)
    findings: list[str] = []
    names = [name for name in module_names if len(normalize_module_name(name)) >= 2]
    if title is None:
        findings.append(
            "the first line is not a `# <module> ...` title, so the document does not announce which module it maps."
        )
    elif not any(normalize_module_name(name) in normalize_module_name(title) for name in names):
        options = ", ".join(f"`{name}`" for name in module_names)
        findings.append(
            f'the title "{title}" does not name this module; use one of {options} so an agent knows which module it opened.'
        )
    if len(narrative) < MODULE_LANDMARK_MIN_CHARACTERS:
        findings.append(
            f"it describes the module in {len(narrative)} character(s) outside headings and code; "
            f"a landmark needs at least {MODULE_LANDMARK_MIN_CHARACTERS}, otherwise it is a placeholder rather than a map."
        )
    if links and not parent_doc_exists:
        findings.append(
            "the relative AGENTS.md link(s) " + ", ".join(links) + " do not resolve to a file."
        )
    heading_text = "\n".join(headings).lower()
    missing = [
        label
        for label, keywords in MODULE_LANDMARK_SECTIONS
        if not any(keyword in heading_text for keyword in keywords)
        and not (label == "dependencies or hierarchy" and parent_doc_exists)
    ]
    if missing:
        findings.append(
            "no heading covers "
            + "; ".join(missing)
            + ". Add one section per landmark so the document answers what an agent needs before reading code."
        )
    return findings


def check_module_landmark(
    module_root: Path, module_names: list[str], relative: str | None = None
) -> list[str]:
    """Checks one module's `AGENTS.md` landmark and prefixes findings with its path."""
    label = relative or module_root.name
    document = module_root / MODULE_AGENTS_FILE
    if not document.is_file():
        return [
            f"{label}/{MODULE_AGENTS_FILE} does not exist. Add it with the module title, its role, "
            "entry points and public API, dependencies and hierarchy, module rules, and verification commands."
        ]
    text = document.read_text(encoding="utf-8")
    links = MODULE_AGENTS_LINK_RE.findall(text)
    parent_doc_exists = any((document.parent / link).is_file() for link in links)
    return [
        f"{label}/{MODULE_AGENTS_FILE}: {finding}"
        for finding in module_landmark_findings(text, module_names, parent_doc_exists)
    ]


def registered_module_directories(build_root: Path) -> list[str]:
    """Module directories a Gradle build registers, from its settings script."""
    settings = build_root / "settings.gradle.kts"
    if not settings.is_file():
        return []
    text = settings.read_text(encoding="utf-8")
    directories: list[str] = []
    for match in re.finditer(r"\binclude\s*\(([^)]*)\)", text, re.DOTALL):
        for quoted in re.findall(r"[\"']([^\"']+)[\"']", match.group(1)):
            path = quoted.strip().strip(":")
            if path:
                directories.append(path.replace(":", "/"))
    for match in re.finditer(r"\bincludeBuild\s*\(\s*[\"']([^\"']+)[\"']", text):
        candidate = match.group(1).strip().strip("/")
        if candidate and not candidate.startswith(".."):
            directories.append(candidate)
    unique = list(dict.fromkeys(directories))
    return [directory for directory in unique if (build_root / directory).is_dir()]


def verify_repository_module_agents() -> list[str]:
    """Every Gradle project in this repository keeps a hierarchical module landmark."""
    errors: list[str] = []
    for directory in registered_module_directories(ROOT):
        gradle_path = ":" + directory.replace("/", ":")
        names = [gradle_path, directory, directory.rsplit("/", 1)[-1]]
        errors.extend(check_module_landmark(ROOT / directory, names, relative=directory))
    return errors


def verify_project_module_agents(project: Path, project_name: str, profile: dict[str, Any]) -> list[str]:
    """Checks the generated project's root map and every module landmark below it."""
    errors: list[str] = []
    root_document = project / MODULE_AGENTS_FILE
    if not root_document.is_file():
        errors.append(
            f"missing project agent map: {MODULE_AGENTS_FILE} (the root landmark names the project and maps its modules)"
        )
    else:
        text = root_document.read_text(encoding="utf-8")
        links = MODULE_AGENTS_LINK_RE.findall(text)
        parent_doc_exists = any((root_document.parent / link).is_file() for link in links)
        for finding in module_landmark_findings(text, [project_name, project.name], parent_doc_exists):
            errors.append(f"{MODULE_AGENTS_FILE}: {finding}")
        for module in profile["modules"]:
            if f"`{module['path']}`" not in text:
                errors.append(f"{MODULE_AGENTS_FILE} must map module `{module['path']}`")
    for module in profile["modules"]:
        gradle_path = ":" + module["path"].replace("/", ":")
        names = [gradle_path, module["path"], module["path"].rsplit("/", 1)[-1]]
        errors.extend(
            check_module_landmark(project / module["path"], names, relative=module["path"])
        )
    return errors


def verify_repository_language() -> list[str]:
    errors: list[str] = []
    for path in ROOT.rglob("*"):
        if not path.is_file() or is_generated_path(path) or path.suffix.lower() not in REPOSITORY_TEXT_SUFFIXES:
            continue
        if HANGUL_RE.search(path.read_text(encoding="utf-8")):
            errors.append(f"repository text must be English: {path.relative_to(ROOT)}")
    return errors


def is_generated_path(path: Path) -> bool:
    """Exclude build outputs and external checkouts from repository source checks."""
    try:
        relative_path = path.relative_to(ROOT)
    except ValueError:
        return False
    return any(part in GENERATED_PATH_PARTS for part in relative_path.parts)


def verify_relative_markdown_links() -> list[str]:
    errors: list[str] = []
    for markdown_file in ROOT.rglob("*.md"):
        if is_generated_path(markdown_file):
            continue
        source = markdown_file.read_text(encoding="utf-8")
        for raw_link in MARKDOWN_LINK_RE.findall(source):
            link = raw_link.strip().split(maxsplit=1)[0].strip("<>")
            parsed = urlparse(link)
            if parsed.scheme or link.startswith("#"):
                continue
            relative_path = unquote(parsed.path)
            if not relative_path:
                continue
            destination = (markdown_file.parent / relative_path).resolve()
            if not destination.exists():
                relative_source = markdown_file.relative_to(ROOT)
                errors.append(f"broken Markdown link in {relative_source}: {link}")
    return errors


def verify_project(project_path: Path, profiles: dict[str, dict[str, Any]]) -> list[str]:
    errors: list[str] = []
    project = project_path.expanduser().resolve()
    manifest_path = project / "WEFT.md"
    if not manifest_path.is_file():
        return [f"missing project manifest: {manifest_path}"]
    manifest = manifest_path.read_text(encoding="utf-8")
    profile_match = re.search(r"^profile:\s*(\S+)\s*$", manifest, re.MULTILINE)
    if not profile_match or profile_match.group(1) not in profiles:
        return ["WEFT.md has a missing or unknown profile id"]
    profile = profiles[profile_match.group(1)]
    backend_match = re.search(r"^backend:\s*(\S+)\s*$", manifest, re.MULTILINE)
    if not backend_match or backend_match.group(1) != profile["backend"]:
        errors.append("WEFT.md backend must match the selected profile")
    if not re.search(r"^module_layout: top-level-core-feature$", manifest, re.MULTILINE):
        errors.append("WEFT.md must record module_layout: top-level-core-feature")
    if not re.search(r"^module_agents:\s*hierarchical-per-module\s*$", manifest, re.MULTILINE):
        errors.append("WEFT.md must record module_agents: hierarchical-per-module")
    if not re.search(r"^auth_flow:\s*oauth2-authorization-code-pkce\s*$", manifest, re.MULTILINE):
        errors.append("WEFT.md must record OAuth 2.0 Authorization Code with PKCE")
    for module in profile["modules"]:
        module_path = project / module["path"]
        if not module_path.is_dir():
            errors.append(f"missing module directory: {module['path']}")
        if not (module_path / "README.md").is_file():
            errors.append(f"missing module README: {module['path']}/README.md")
        for source_set in module["sourceSets"]:
            source_path = module_path / "src" / source_set
            if not source_path.is_dir():
                errors.append(f"missing planned source set: {module['path']}/src/{source_set}")
    if not re.search(r"^toolchain_status:\s*\S+", manifest, re.MULTILINE):
        errors.append("WEFT.md must record a toolchain status")
    required_manifest = {
        "app_stack": "weft-standard",
        "networking": "ktor-client-ktorfit-kotlinx-serialization",
        "dependency_injection": "koin-annotations",
        "navigation": "nav3-koin-getall",
        "gradle_structure": "multi-project-with-build-logic",
        "dependency_policy": "required-stack-and-strict-allowlist",
    }
    for key, value in required_manifest.items():
        if not re.search(rf"^{re.escape(key)}:\s*{re.escape(value)}\s*$", manifest, re.MULTILINE):
            errors.append(f"WEFT.md must record {key}: {value}")
    try:
        policy = json.loads(DEPENDENCY_POLICY_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"cannot load dependency allowlist: {error}"]
    selected_design_systems = design_system_ids(policy)
    manifest_design_system = re.search(r"^design_system:\s*(\S+)\s*$", manifest, re.MULTILINE)
    if not manifest_design_system or manifest_design_system.group(1) not in selected_design_systems:
        errors.append(
            "WEFT.md must record design_system: "
            + " or ".join(selected_design_systems)
            + " (one design system; montage when the choice is unspecified)"
        )
    if not re.search(r"^ios_implementation:\s*kotlin-first\s*$", manifest, re.MULTILINE):
        errors.append("WEFT.md must adopt Kotlin-first iOS app implementation")
    project_readme = project / "README.md"
    if not project_readme.is_file():
        errors.append("missing project README.md")
    elif "structural scaffold" not in project_readme.read_text(encoding="utf-8"):
        errors.append("project README must state whether this scaffold is build-ready")
    errors.extend(verify_project_dependencies(project, profile))
    errors.extend(verify_navigation_layout(project, profile))
    errors.extend(verify_di_layout(project))
    errors.extend(verify_capability_installations(project))
    errors.extend(verify_gradle_structure(project, profile))
    project_name_match = re.search(r"^project:\s*(\S+)\s*$", manifest, re.MULTILINE)
    project_name = project_name_match.group(1) if project_name_match else project.name
    errors.extend(verify_project_module_agents(project, project_name, profile))
    return errors


def normalize_catalog_alias(alias: str) -> str:
    return re.sub(r"[-_.]+", ".", alias).strip(".")


def load_catalog_coordinates(project: Path) -> dict[str, tuple[str, str]]:
    aliases: dict[str, tuple[str, str]] = {}
    catalog_path = project / "gradle" / "libs.versions.toml"
    if not catalog_path.is_file():
        return aliases

    in_libraries = False
    for line in catalog_path.read_text(encoding="utf-8").splitlines():
        section = re.match(r"^\s*\[([^]]+)\]\s*$", line)
        if section:
            in_libraries = section.group(1) == "libraries"
            continue
        if not in_libraries:
            continue

        entry = re.match(r"^\s*([A-Za-z0-9_.-]+)\s*=\s*(.+?)\s*$", line)
        if not entry:
            continue
        alias, value = entry.groups()
        module = re.search(r"\bmodule\s*=\s*['\"]([^'\"]+)['\"]", value)
        if module:
            coordinate = COORDINATE_RE.search(module.group(1))
        else:
            group = re.search(r"\bgroup\s*=\s*['\"]([^'\"]+)['\"]", value)
            artifact = re.search(r"\bname\s*=\s*['\"]([^'\"]+)['\"]", value)
            coordinate = None
            if group and artifact:
                aliases[normalize_catalog_alias(alias)] = (group.group(1), artifact.group(1))
                continue
            coordinate = COORDINATE_RE.search(value.strip("'\""))
        if coordinate:
            aliases[normalize_catalog_alias(alias)] = (
                coordinate.group("group"),
                coordinate.group("artifact"),
            )
    return aliases


def load_catalog_plugin_ids(project: Path) -> dict[str, str]:
    aliases: dict[str, str] = {}
    catalog_path = project / "gradle" / "libs.versions.toml"
    if not catalog_path.is_file():
        return aliases

    in_plugins = False
    for line in catalog_path.read_text(encoding="utf-8").splitlines():
        section = re.match(r"^\s*\[([^]]+)\]\s*$", line)
        if section:
            in_plugins = section.group(1) == "plugins"
            continue
        if not in_plugins:
            continue

        entry = re.match(r"^\s*([A-Za-z0-9_.-]+)\s*=\s*(.+?)\s*$", line)
        if not entry:
            continue
        alias, value = entry.groups()
        plugin_id = re.search(r"\bid\s*=\s*['\"]([^'\"]+)['\"]", value)
        if plugin_id:
            aliases[normalize_catalog_alias(alias)] = plugin_id.group(1)
    return aliases


def design_system_entries(policy: dict[str, Any]) -> list[dict[str, Any]]:
    entries = policy.get("uiStack", {}).get("designSystems", [])
    return entries if isinstance(entries, list) else []


def design_system_for_coordinate(
    group: str,
    artifact: str,
    policy: dict[str, Any],
) -> dict[str, Any] | None:
    for entry in design_system_entries(policy):
        if entry["group"] == group and entry["artifact"] == artifact:
            return entry
    return None


def design_system_ids(policy: dict[str, Any]) -> list[str]:
    return [entry["id"] for entry in design_system_entries(policy)]


def design_system_artifact_list(policy: dict[str, Any]) -> str:
    return ", ".join(
        f"`{entry['group']}:{entry['artifact']}`" for entry in design_system_entries(policy)
    )


def design_system_selection_error(declared: dict[str, list[str]]) -> str:
    choices = ", ".join(f"`{name}`" for name in declared)
    places = "; ".join(
        f"`{name}` at {', '.join(locations)}" for name, locations in declared.items()
    )
    return (
        f"multiple design systems declared: {choices} ({places}); an app installs exactly one "
        "design system, so keep one of montage (default), material3, or miuix"
    )


def design_system_import_error(relative: Path, line: int, statement: str) -> str:
    return (
        f"direct design-system import in {relative}:{line}: {statement.strip()}; "
        "use the Weft* components and WeftTheme tokens from :weft-core instead"
    )


def coordinate_is_forbidden(group: str, artifact: str, policy: dict[str, Any]) -> bool:
    for rule in policy.get("uiStack", {}).get("forbiddenDirectDependencies", []):
        if "group" in rule and group == rule["group"]:
            return True
        if "groupPrefix" in rule and group.startswith(rule["groupPrefix"]):
            return True
    return False


def forbidden_dependency_error(relative: Path, group: str, artifact: str) -> str:
    return (f"design-system dependency in {relative}: {group}:{artifact}; app and feature modules "
            "use the Weft* components from :weft-core and declare exactly one "
            ":weft-designsystem:* leaf, not its underlying library")


def design_system_declarations(
    source: str,
    relative: Path,
    aliases: dict[str, tuple[str, str]],
    policy: dict[str, Any],
) -> dict[str, list[str]]:
    """Design systems a build file declares, keyed by id, with `file:line` locations."""
    found: dict[str, list[str]] = {}
    projects = {entry["project"]: entry["id"] for entry in design_system_entries(policy)}

    def record(design_system_id: str, line_number: int) -> None:
        location = f"{relative}:{line_number}"
        locations = found.setdefault(design_system_id, [])
        if location not in locations:
            locations.append(location)

    for line_number, line in enumerate(source.splitlines(), start=1):
        stripped = line.strip()
        if not stripped or stripped.startswith("//") or stripped.startswith("*"):
            continue
        for coordinate in COORDINATE_RE.finditer(line):
            entry = design_system_for_coordinate(
                coordinate.group("group"), coordinate.group("artifact"), policy
            )
            if entry:
                record(entry["id"], line_number)
        for alias_match in re.finditer(r"\blibs\.([A-Za-z0-9_.-]+)", line):
            coordinate = aliases.get(normalize_catalog_alias(alias_match.group(1)))
            if coordinate is None:
                continue
            entry = design_system_for_coordinate(coordinate[0], coordinate[1], policy)
            if entry:
                record(entry["id"], line_number)
        for project_match in re.finditer(
            r"project\s*\(\s*['\"]([^'\"]+)['\"]\s*\)", line
        ):
            design_system_id = projects.get(project_match.group(1))
            if design_system_id:
                record(design_system_id, line_number)
    return found


def verify_design_system_imports(project: Path, policy: dict[str, Any]) -> list[str]:
    """Rejects an app or feature module that imports an underlying design-system library."""
    errors: list[str] = []
    prefixes = tuple(policy.get("uiStack", {}).get("forbiddenImportPrefixes", []))
    if not prefixes:
        return errors
    for source_file in project.rglob("*.kt"):
        relative = source_file.relative_to(project)
        if any(part in {"build", ".gradle", ".git"} for part in relative.parts):
            continue
        if "weft-designsystem" in relative.parts:
            continue
        try:
            source = source_file.read_text(encoding="utf-8")
        except (OSError, UnicodeDecodeError):
            continue
        for line_number, line in enumerate(source.splitlines(), start=1):
            statement = line.strip()
            if not statement.startswith("import "):
                continue
            imported = statement[len("import "):].strip()
            if imported.startswith(prefixes):
                errors.append(design_system_import_error(relative, line_number, statement))
    return errors


def coordinate_is_approved(group: str, artifact: str, policy: dict[str, Any]) -> bool:
    for rule in policy.get("allowedCoordinates", []):
        if "groupPrefix" in rule:
            group_matches = group.startswith(rule["groupPrefix"])
        else:
            group_matches = group == rule.get("group")
        if not group_matches:
            continue
        allowed_artifacts = rule.get("artifacts", [])
        artifact_prefix = rule.get("artifactPrefix")
        if artifact in allowed_artifacts or (artifact_prefix and artifact.startswith(artifact_prefix)):
            return True
    return False


def read_call_argument(source: str, open_parenthesis: int) -> str | None:
    depth = 0
    quote: str | None = None
    escaped = False
    start = open_parenthesis + 1
    for index in range(open_parenthesis, len(source)):
        character = source[index]
        if quote:
            if escaped:
                escaped = False
            elif character == "\\":
                escaped = True
            elif character == quote:
                quote = None
            continue
        if character in ("'", '"'):
            quote = character
        elif character == "(":
            depth += 1
        elif character == ")":
            depth -= 1
            if depth == 0:
                return source[start:index]
    return None


def split_top_level_arguments(arguments: str) -> list[str]:
    parts: list[str] = []
    start = 0
    depth = 0
    quote: str | None = None
    escaped = False
    for index, character in enumerate(arguments):
        if quote:
            if escaped:
                escaped = False
            elif character == "\\":
                escaped = True
            elif character == quote:
                quote = None
            continue
        if character in ("'", '"'):
            quote = character
        elif character in "([{":
            depth += 1
        elif character in ")]}":
            depth -= 1
        elif character == "," and depth == 0:
            parts.append(arguments[start:index].strip())
            start = index + 1
    trailing = arguments[start:].strip()
    if trailing:
        parts.append(trailing)
    return parts


def is_dependency_configuration(configuration: str) -> bool:
    return configuration in {"api", "implementation", "compileOnly", "runtimeOnly", "ksp"} or bool(
        re.fullmatch(r"[A-Za-z0-9_]*(?:Api|Implementation|CompileOnly|RuntimeOnly)", configuration)
    )


def is_local_project_dependency(argument: str) -> bool:
    source = argument.strip()
    call = re.match(r"([A-Za-z_][A-Za-z0-9_]*)\s*\(", source)
    if not call:
        return False
    opening_parenthesis = call.end() - 1
    contents = read_call_argument(source, opening_parenthesis)
    if contents is None:
        return False
    closing_parenthesis = opening_parenthesis + len(contents) + 1
    if source[closing_parenthesis] != ")" or source[closing_parenthesis + 1 :].strip():
        return False
    if call.group(1) == "project":
        return True
    if call.group(1) in {"platform", "enforcedPlatform", "testFixtures"}:
        return is_local_project_dependency(contents)
    return False


def verify_dependency_argument(
    argument: str,
    relative: Path,
    aliases: dict[str, tuple[str, str]],
    policy: dict[str, Any],
    declared_coordinates: set[tuple[str, str]] | None = None,
) -> list[str]:
    errors: list[str] = []
    if is_local_project_dependency(argument):
        return errors
    if re.fullmatch(r"\s*kotlin\s*\(\s*['\"]test(?:-[A-Za-z0-9_-]+)?['\"]\s*\)\s*", argument):
        return errors

    coordinates = list(COORDINATE_RE.finditer(argument))
    if coordinates:
        for coordinate in coordinates:
            group, artifact = coordinate.group("group", "artifact")
            if declared_coordinates is not None:
                declared_coordinates.add((group, artifact))
            if coordinate_is_forbidden(group, artifact, policy):
                errors.append(forbidden_dependency_error(relative, group, artifact))
            elif not coordinate_is_approved(group, artifact, policy):
                errors.append(
                    f"unapproved dependency in {relative}: {group}:{artifact}; "
                    "use an allowlisted artifact or update the Weft policy"
                )
        return errors

    alias_match = re.search(r"\blibs\.([A-Za-z0-9_.-]+)", argument)
    if alias_match:
        alias = normalize_catalog_alias(alias_match.group(1))
        coordinate = aliases.get(alias)
        if coordinate is None:
            errors.append(f"unresolved version catalog alias in {relative}: libs.{alias_match.group(1)}")
            return errors
        group, artifact = coordinate
        if declared_coordinates is not None:
            declared_coordinates.add((group, artifact))
        if coordinate_is_forbidden(group, artifact, policy):
            errors.append(forbidden_dependency_error(relative, group, artifact))
        elif not coordinate_is_approved(group, artifact, policy):
            errors.append(
                f"unapproved dependency in {relative}: {group}:{artifact} via libs.{alias_match.group(1)}; "
                "use an allowlisted artifact or update the Weft policy"
            )
        return errors

    errors.append(
        f"unsupported dependency notation in {relative}: {argument.strip()}; "
        "use a Maven coordinate, a local project dependency, kotlin(test), or a default version catalog alias"
    )
    return errors


def standard_roles_for_path(relative: Path, profile: dict[str, Any]) -> set[str]:
    roles: set[str] = set()
    for role, module_path in profile["standardModules"].items():
        if role == "buildLogic":
            continue
        module_parts = Path(module_path).parts
        if relative.parts[: len(module_parts)] == module_parts:
            roles.add(role)
    return roles


def normalized_gradle_path(value: str) -> str:
    path = value.strip().strip("'\"").replace("/", ":")
    return path if path.startswith(":") else ":" + path


def verify_gradle_structure(project: Path, profile: dict[str, Any]) -> list[str]:
    gradle_files = [*project.rglob("*.gradle.kts"), *project.rglob("*.gradle")]
    if not gradle_files:
        return []

    errors: list[str] = []
    root_settings = next(
        (
            path for path in (project / "settings.gradle.kts", project / "settings.gradle")
            if path.is_file()
        ),
        None,
    )
    if root_settings is None:
        return ["Gradle app must have a root settings.gradle.kts or settings.gradle"]
    settings_text = root_settings.read_text(encoding="utf-8")

    try:
        policy = load_dependency_policy()
        gradle_policy = policy["requiredApplicationStack"]["gradle"]
        forbidden_prefixes = gradle_policy["forbiddenModulePrefixes"]
    except (WeftError, KeyError, TypeError):
        return ["dependency policy is missing required Gradle structure settings"]

    included_build = gradle_policy["includedBuild"]
    if not re.search(
        rf'includeBuild\s*\(\s*["\']{re.escape(included_build)}["\']\s*\)',
        settings_text,
    ):
        errors.append(f"root settings must include build logic with includeBuild(\"{included_build}\")")

    included_projects: set[str] = set()
    for match in re.finditer(r"\binclude\s*\(", settings_text):
        arguments = read_call_argument(settings_text, match.end() - 1)
        if arguments is None:
            errors.append("cannot parse included Gradle project modules in root settings")
            continue
        for argument in split_top_level_arguments(arguments):
            module_match = re.fullmatch(r"\s*['\"]([^'\"]+)['\"]\s*", argument)
            if module_match:
                included_projects.add(normalized_gradle_path(module_match.group(1)))
    included_projects.update(
        normalized_gradle_path(value)
        for value in re.findall(r"\binclude\s+['\"](:[^'\"]+)['\"]", settings_text)
    )
    for match in re.finditer(r"(?m)^\s*include\s+([^\n]+)", settings_text):
        included_projects.update(
            normalized_gradle_path(value)
            for value in re.findall(r"['\"]([^'\"]+)['\"]", match.group(1))
        )

    for forbidden_prefix in forbidden_prefixes:
        forbidden_project = ":" + forbidden_prefix
        for included_project in sorted(included_projects):
            if included_project == forbidden_project or included_project.startswith(forbidden_project + ":"):
                errors.append(
                    "root settings must use top-level :core:<capability> and :feature:<capability> projects, "
                    f"not a shared/ wrapper: {included_project}"
                )

    required_project_modules = [
        module for module in profile["modules"] if module["kind"] in GRADLE_PROJECT_KINDS
    ]
    for module in required_project_modules:
        gradle_path = normalized_gradle_path(module["path"])
        if gradle_path not in included_projects:
            errors.append(f"root settings must include Gradle project {gradle_path}")

    version_catalog = project / gradle_policy["versionCatalog"]
    if not version_catalog.is_file():
        errors.append(f"missing central version catalog: {gradle_policy['versionCatalog']}")

    build_logic = project / included_build
    if not any((build_logic / name).is_file() for name in ("build.gradle.kts", "build.gradle")):
        errors.append(f"included build is missing its Gradle build file: {included_build}")
    convention_sources = list((build_logic / "src" / "main" / "kotlin").rglob("weft.*.gradle.kts"))
    if not convention_sources:
        errors.append(f"{included_build}/src/main/kotlin must define weft.* convention plugins")

    convention_plugin_re = re.compile(
        r'\bid\s*\(?\s*["\']weft\.|alias\s*\(\s*libs\.plugins\.weft(?:[.\s)]|$)'
    )
    for module in required_project_modules:
        module_root = project / module["path"]
        module_build_file = next(
            (
                path for path in (module_root / "build.gradle.kts", module_root / "build.gradle")
                if path.is_file()
            ),
            None,
        )
        if module_build_file is None:
            errors.append(f"Gradle project module is missing build.gradle.kts: {module['path']}")
            continue
        if not convention_plugin_re.search(module_build_file.read_text(encoding="utf-8")):
            errors.append(f"{module['path']} must apply a convention plugin from the weft.* namespace")

    composition_root = project / profile["standardModules"]["compositionRoot"]
    composition_sources = list(composition_root.rglob("*.kt")) if composition_root.is_dir() else []
    source_text = "\n".join(
        source.read_text(encoding="utf-8")
        for source in composition_sources
        if not any(part in GENERATED_PATH_PARTS for part in source.parts)
    )
    for annotation in ("@Configuration", "@KoinApplication"):
        if annotation not in source_text:
            errors.append(
                f"{profile['standardModules']['compositionRoot']} must declare the annotated Koin app graph ({annotation})"
            )
    return errors


def verify_navigation_layout(project: Path, profile: dict[str, Any]) -> list[str]:
    """Checks that an implemented app follows the Navigation 3 + Koin entry policy.

    Structural scaffolds have no Kotlin sources and skip this check. Once the presentation module
    has code, it must collect feature contributions with `getAll<WeftNavEntry>()`, and a feature
    module that declares `NavKey` routes must contribute a `@Factory` `WeftNavEntry`.
    """
    errors: list[str] = []
    kotlin_sources = [
        path
        for path in project.rglob("*.kt")
        if not any(part in GENERATED_PATH_PARTS for part in path.relative_to(project).parts)
    ]
    if not kotlin_sources:
        return errors

    presentation_path = profile["standardModules"]["presentation"]
    presentation = project / presentation_path
    presentation_text = "\n".join(
        path.read_text(encoding="utf-8") for path in presentation.rglob("*.kt")
    ) if presentation.is_dir() else ""
    if "WeftNavEntry" not in presentation_text or not re.search(
        r"getAll\s*<\s*WeftNavEntry\s*>\s*\(", presentation_text
    ):
        errors.append(
            f"{presentation_path} must collect feature navigation entries with "
            "`koin.getAll<WeftNavEntry>()` and render them with `WeftNavHost`"
        )

    for feature in sorted(
        Path(module["path"]) for module in profile["modules"] if module["kind"] == "kmp-feature"
    ):
        feature_sources = [
            path
            for path in (project / feature).rglob("*.kt")
            if project / feature in path.parents
            and not any(part in GENERATED_PATH_PARTS for part in path.relative_to(project).parts)
        ]
        if not feature_sources:
            continue
        text = "\n".join(path.read_text(encoding="utf-8") for path in feature_sources)
        if not re.search(r":\s*NavKey\b", text):
            continue
        if "WeftNavEntry" not in text or "@Factory" not in text:
            errors.append(
                f"{feature} declares NavKey routes but no @Factory WeftNavEntry contribution; "
                "register the feature's entries with Koin and implement WeftNavEntry"
            )
    return errors


def kotlin_block_end(source: str, open_index: int) -> int | None:
    depth = 0
    for index in range(open_index, len(source)):
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
            if depth == 0:
                return index
    return None


def di_layout_findings(source: str, relative: Path) -> list[str]:
    clean = strip_kotlin_source(source)
    errors: list[str] = []
    if not DI_ALLOW_KOIN_DSL_RE.search(source):
        match = KOIN_DSL_IMPORT_RE.search(clean) or KOIN_MODULE_BUILDER_RE.search(clean)
        if match:
            line = clean.count("\n", 0, match.start()) + 1
            errors.append(
                f"{relative}:{line} builds the graph with the Koin DSL; declare "
                "`@Module @ComponentScan @Configuration` classes with `@Single`/`@Factory` "
                "definitions instead and let the Koin Compiler Plugin assemble them"
            )
    if not DI_ALLOW_WEFT_INSTALL_RE.search(source):
        for match in WEFT_FACTORY_RE.finditer(clean):
            end = kotlin_block_end(clean, match.end() - 1)
            if end is None:
                continue
            if WEFT_INSTALL_CALL_RE.search(clean[match.end():end]):
                line = clean.count("\n", 0, match.start()) + 1
                errors.append(
                    f"{relative}:{line} creates the Weft runtime with a manual install block; "
                    "build it from capability contributions with "
                    "`Weft(getAll<WeftContribution>())`, or "
                    "`@Single fun weft(contributions: List<WeftContribution>)`"
                )
                break
    return errors


def shared_binding_findings(sources: list[tuple[Path, str]]) -> list[str]:
    groups: dict[str, list[tuple[Path, dict[str, Any]]]] = {name: [] for name in SHARED_BINDING_TYPES}
    for relative, source in sources:
        if DI_ALLOW_SHARED_BINDING_RE.search(source):
            continue
        for definition in koin_definitions(source):
            if definition["bind_type"] in groups and definition["qualifier"] is None:
                groups[definition["bind_type"]].append((relative, definition))
    findings: list[str] = []
    for bind_type, definitions in groups.items():
        if len(definitions) < 2:
            continue
        locations = [f"{path}:{definition['line']}" for path, definition in definitions]
        collision_list = ", ".join(locations)
        for location in locations:
            findings.append(
                f"{location} declares an unqualified {bind_type} binding that collides with {collision_list}; "
                "use a distinct concrete type plus `binds = [WeftContribution::class]`, one merged "
                "`@Module(includes = [...])`, or `@Named`"
            )
    return findings


def detached_contribution_findings(sources: list[tuple[Path, str]]) -> list[str]:
    aggregate_types: set[str] = set()
    cleaned_sources = [(relative, source, strip_kotlin_source(source)) for relative, source in sources]
    for _, _, clean in cleaned_sources:
        for match in re.finditer(r"\bgetAll\s*<\s*(WeftContribution|WeftNavEntry)\s*>", clean):
            aggregate_types.add(match.group(1))
        for definition in koin_definitions(clean):
            if "List" in definition["parameters"] or "Iterable" in definition["parameters"]:
                aggregate_types.update(name for name in SHARED_BINDING_TYPES if name in definition["parameters"])
    if not aggregate_types:
        return []
    findings: list[str] = []
    for relative, source, _ in cleaned_sources:
        if DI_ALLOW_DETACHED_CONTRIBUTION_RE.search(source):
            continue
        for definition in koin_definitions(source):
            bind_type = definition["bind_type"]
            for aggregate_type in sorted(aggregate_types):
                if aggregate_type == "WeftContribution":
                    provides = (
                        bind_type == aggregate_type
                        or aggregate_type in definition["binds"]
                        or aggregate_type in definition["supertypes"]
                        or bind_type.endswith("WeftContribution")
                    )
                else:
                    provides = (
                        bind_type == aggregate_type
                        or aggregate_type in definition["binds"]
                        or aggregate_type in definition["supertypes"]
                    )
                if provides and bind_type != aggregate_type and aggregate_type not in definition["binds"]:
                    findings.append(
                        f"{relative}:{definition['line']} defines {bind_type}, which is detached from "
                        f"{aggregate_type} aggregation; add `binds = [{aggregate_type}::class]`"
                    )
                    break
    return findings


def _kotlin_sources(project: Path) -> list[tuple[Path, str]]:
    sources: list[tuple[Path, str]] = []
    for source in sorted(project.rglob("*.kt")):
        relative = source.relative_to(project)
        if any(part in GENERATED_PATH_PARTS for part in relative.parts):
            continue
        sources.append((relative, source.read_text(encoding="utf-8")))
    return sources


def verify_di_layout(project: Path) -> list[str]:
    """Checks that an implemented app wires Koin Annotations and a contribution-built runtime."""
    errors: list[str] = []
    sources = _kotlin_sources(project)
    errors.extend(
        finding
        for relative, source in sources
        for finding in di_layout_findings(source, relative)
    )
    errors.extend(shared_binding_findings(sources))
    errors.extend(detached_contribution_findings(sources))
    return errors


def verify_capability_installations(project: Path) -> list[str]:
    """Checks plugin installations against capability artifacts and class-literal lookups.

    A published contribution or Koin module counts as installing its plugin type, so an app that
    aggregates contributions does not need a manual ``install(...)`` for every capability. A
    required ``weft.get(X::class)`` with no installation fails, and two design-system
    installations fail before the runtime rejects them with ``DuplicateWeftPluginException``.
    """
    sources = _kotlin_sources(project)
    installed: dict[str, list[str]] = {}
    design_system_sites: list[str] = []
    seen_design_artifacts: set[str] = set()

    for relative, source in sources:
        clean = strip_kotlin_source(source)
        import_lines = {
            index for index, line in enumerate(clean.splitlines(), start=1)
            if re.match(r"\s*import\b", line)
        }

        def line_of(offset: int) -> int:
            return clean.count("\n", 0, offset) + 1

        for match in re.finditer(r"\binstall\s*\(([^)]*)\)", clean):
            identifier = re.match(r"\s*(?:[A-Za-z_]\w*\.)*([A-Za-z_]\w*)", match.group(1))
            if identifier is None:
                continue
            symbol = identifier.group(1)
            plugin_type = PLUGIN_SYMBOL_TYPES.get(symbol) or CAPABILITY_PLUGIN_TYPES.get(symbol)
            if plugin_type is None:
                continue
            location = f"{relative}:{line_of(match.start())}"
            installed.setdefault(plugin_type, []).append(location)
            if plugin_type == DESIGN_SYSTEM_TYPE:
                design_system_sites.append(location)

        for artifact, plugin_type in CAPABILITY_PLUGIN_TYPES.items():
            for match in re.finditer(rf"\b{re.escape(artifact)}\b", clean):
                if line_of(match.start()) in import_lines:
                    continue
                location = f"{relative}:{line_of(match.start())}"
                installed.setdefault(plugin_type, []).append(location)
                if plugin_type == DESIGN_SYSTEM_TYPE and artifact not in seen_design_artifacts:
                    seen_design_artifacts.add(artifact)
                    design_system_sites.append(location)

    errors: list[str] = []
    for relative, source in sources:
        clean = strip_kotlin_source(source)
        for match in re.finditer(
            r"(?:\bweft|\bLocalWeft\s*\.\s*current(?:\s*\.\s*[A-Za-z_]\w*)*)"
            r"\s*\.\s*get\s*\(\s*([A-Za-z_]\w*)\s*::\s*class\s*\)",
            clean,
        ):
            plugin_type = match.group(1)
            if plugin_type not in installed:
                line = clean.count("\n", 0, match.start()) + 1
                errors.append(
                    f"{relative}:{line} looks up uninstalled {plugin_type}; install a plugin or a "
                    f"capability contribution that provides it, or use "
                    f"`getOrNull<{plugin_type}>()` when the capability is optional"
                )
    if len(design_system_sites) > 1:
        errors.append(
            "multiple design-system installations: " + ", ".join(dict.fromkeys(design_system_sites))
        )
    return errors


def verify_project_dependencies(project: Path, profile: dict[str, Any]) -> list[str]:
    errors: list[str] = []
    gradle_files = [*project.rglob("*.gradle.kts"), *project.rglob("*.gradle")]
    if not gradle_files:
        return errors
    try:
        policy = json.loads(DEPENDENCY_POLICY_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"cannot load dependency allowlist: {error}"]
    if policy.get("schemaVersion") != 4 or policy.get("mode") != "strict-direct-dependency-allowlist":
        return ["dependency allowlist has an unsupported schema or mode"]

    aliases = load_catalog_coordinates(project)
    declared_by_role: dict[str, set[tuple[str, str]]] = {
        role: set() for role in profile["standardModules"] if role != "buildLogic"
    }
    server_kinds = set(policy.get("serverModuleKinds", []))
    server_roots = [
        Path(module["path"]).parts
        for module in profile["modules"]
        if module.get("kind") in server_kinds
    ]
    configurations = re.compile(
        r"\b(?:api|implementation|compileOnly|runtimeOnly|ksp|[A-Za-z0-9_]*(?:Api|Implementation|CompileOnly|RuntimeOnly))\s*\("
    )
    design_systems: dict[str, list[str]] = {}

    for build_file in gradle_files:
        relative = build_file.relative_to(project)
        if any(relative.parts[: len(server_root)] == server_root for server_root in server_roots):
            continue
        source = build_file.read_text(encoding="utf-8")
        declared_in_file: set[tuple[str, str]] = set()
        module_roles = standard_roles_for_path(relative, profile)
        is_build_logic = any(part in {"build-logic", "buildSrc"} for part in relative.parts)

        for design_system_id, locations in design_system_declarations(
            source, relative, aliases, policy
        ).items():
            design_systems.setdefault(design_system_id, []).extend(locations)

        if is_build_logic:
            # Build-logic's own implementation dependencies are not app libraries. Still inspect
            # explicit additions to app configurations so convention plugins cannot hide them.
            for match in ADD_DEPENDENCY_RE.finditer(source):
                arguments = read_call_argument(source, match.end() - 1)
                if arguments is None:
                    errors.append(f"cannot parse build-logic dependency addition in {relative}")
                    continue
                parts = split_top_level_arguments(arguments)
                if len(parts) < 2:
                    continue
                configuration = re.fullmatch(r"['\"]([^'\"]+)['\"]", parts[0])
                if configuration and is_dependency_configuration(configuration.group(1)):
                    errors.extend(verify_dependency_argument(parts[1], relative, aliases, policy))
                elif match.group(1) or COORDINATE_RE.search(parts[1]) or "libs." in parts[1]:
                    errors.append(f"unsupported build-logic dependency configuration in {relative}: {parts[0]}")
            continue

        for match in configurations.finditer(source):
            argument = read_call_argument(source, match.end() - 1)
            if argument is None:
                errors.append(f"cannot parse dependency declaration in {relative}")
                continue
            errors.extend(
                verify_dependency_argument(argument, relative, aliases, policy, declared_in_file)
            )

        for match in GROOVY_DEPENDENCY_RE.finditer(source):
            coordinate = COORDINATE_RE.search(match.group(2))
            if not coordinate:
                errors.append(f"unsupported dependency notation in {relative}: {match.group(2)}")
                continue
            group, artifact = coordinate.group("group", "artifact")
            declared_in_file.add((group, artifact))
            if coordinate_is_forbidden(group, artifact, policy):
                errors.append(forbidden_dependency_error(relative, group, artifact))
            elif not coordinate_is_approved(group, artifact, policy):
                errors.append(
                    f"unapproved dependency in {relative}: {group}:{artifact}; "
                    "use an allowlisted artifact or update the Weft policy"
                )

        for match in ADD_DEPENDENCY_RE.finditer(source):
            arguments = read_call_argument(source, match.end() - 1)
            if arguments is None:
                errors.append(f"cannot parse dependency addition in {relative}")
                continue
            parts = split_top_level_arguments(arguments)
            if len(parts) < 2:
                if match.group(1):
                    errors.append(f"cannot parse dependencies.add(...) declaration in {relative}")
                continue
            configuration = re.fullmatch(r"['\"]([^'\"]+)['\"]", parts[0])
            if configuration:
                if not is_dependency_configuration(configuration.group(1)):
                    continue
            elif match.group(1) or COORDINATE_RE.search(parts[1]) or "libs." in parts[1]:
                errors.append(f"unsupported dependency configuration in {relative}: {parts[0]}")
                continue
            else:
                continue
            errors.extend(
                verify_dependency_argument(parts[1], relative, aliases, policy, declared_in_file)
            )

        for role in module_roles:
            declared_by_role[role].update(declared_in_file)

    required_stack = policy.get("requiredApplicationStack")
    if not isinstance(required_stack, dict):
        errors.append("dependency policy is missing requiredApplicationStack")
        return errors
    if len(design_systems) > 1:
        errors.append(design_system_selection_error(design_systems))
    for dependency in required_stack.get("dependencies", []):
        role = dependency["role"]
        if dependency.get("anyDesignSystem"):
            matches = any(
                found_group == entry["group"] and found_artifact == entry["artifact"]
                for entry in design_system_entries(policy)
                for found_group, found_artifact in declared_by_role.get(role, set())
            )
            if not matches:
                module_path = profile["standardModules"].get(role, role)
                errors.append(
                    f"missing required Weft app dependency in {module_path}: exactly one of "
                    f"{design_system_artifact_list(policy)}"
                )
            continue
        group = dependency["group"]
        artifact = dependency.get("artifact")
        artifact_prefix = dependency.get("artifactPrefix")
        matches = any(
            found_group == group
            and (
                found_artifact == artifact
                if artifact is not None
                else found_artifact.startswith(artifact_prefix or "")
            )
            for found_group, found_artifact in declared_by_role.get(role, set())
        )
        if not matches:
            expected = artifact if artifact is not None else f"{artifact_prefix}*"
            module_path = profile["standardModules"].get(role, role)
            errors.append(
                f"missing required Weft app dependency in {module_path}: {group}:{expected}"
            )

    plugin_aliases = load_catalog_plugin_ids(project)
    for plugin in required_stack.get("plugins", []):
        role = plugin["role"]
        plugin_id = plugin["id"]
        module_path = project / profile["standardModules"][role]
        module_build_files = [
            path for path in [module_path / "build.gradle.kts", module_path / "build.gradle"]
            if path.is_file()
        ]
        logic_path = project / profile["standardModules"]["buildLogic"]
        logic_sources = [
            path for path in logic_path.rglob("*.gradle.kts")
            if path.is_file() and "src" in path.parts
        ] if logic_path.is_dir() else []
        plugin_sources = module_build_files + logic_sources
        plugin_is_applied = False
        for path in plugin_sources:
            source = path.read_text(encoding="utf-8")
            if re.search(rf'id\s*\(\s*["\']{re.escape(plugin_id)}["\']\s*\)', source):
                plugin_is_applied = True
                break
            for alias_match in re.finditer(
                r"\balias\s*\(\s*libs\.plugins\.([A-Za-z0-9_.-]+)\s*\)",
                source,
            ):
                alias = normalize_catalog_alias(alias_match.group(1))
                if plugin_aliases.get(alias) == plugin_id:
                    plugin_is_applied = True
                    break
            if plugin_is_applied:
                break
        if not plugin_is_applied:
            errors.append(
                f"missing required Gradle plugin {plugin_id} in {module_path.relative_to(project)} or its build-logic convention"
            )

    errors.extend(verify_design_system_imports(project, policy))
    return errors


def main() -> int:
    parser = argparse.ArgumentParser(prog="weft", description="Plan and scaffold KMP/CMP project shapes.")
    subparsers = parser.add_subparsers(dest="command", required=True)
    subparsers.add_parser("profiles", help="list available architecture profiles")

    plan_parser = subparsers.add_parser("plan", help="print a profile plan without writing files")
    plan_parser.add_argument("--profile", required=True)

    scaffold_parser = subparsers.add_parser("scaffold", help="create a structural project scaffold")
    scaffold_parser.add_argument("--profile", required=True)
    scaffold_parser.add_argument("--name", required=True)
    scaffold_parser.add_argument("--output", required=True, type=Path)
    scaffold_parser.add_argument(
        "--design-system",
        default="montage",
        choices=["montage", "material3", "miuix"],
        help="the single Weft design system the app installs (default: montage)",
    )

    verify_parser = subparsers.add_parser("verify", help="validate Weft or a generated project")
    verify_parser.add_argument("--project", type=Path)

    args = parser.parse_args()
    try:
        profiles = load_profiles()
        if args.command == "profiles":
            show_profiles(profiles)
        elif args.command == "plan":
            if args.profile not in profiles:
                raise WeftError(f"unknown profile: {args.profile}")
            show_plan(profiles[args.profile])
        elif args.command == "scaffold":
            if args.profile not in profiles:
                raise WeftError(f"unknown profile: {args.profile}")
            scaffold(profiles[args.profile], args.name, args.output, args.design_system)
        elif args.command == "verify":
            errors = verify_toolkit(profiles)
            if args.project:
                errors.extend(verify_project(args.project, profiles))
            if errors:
                print("Weft verification failed:", file=sys.stderr)
                for error in errors:
                    print(f"- {error}", file=sys.stderr)
                return 1
            print("Weft verification passed")
    except WeftError as error:
        print(f"weft: {error}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
