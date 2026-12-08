#!/usr/bin/env python3
"""Reject `js("…")` snippets that are statements instead of expressions.

Kotlin/Wasm embeds the argument of `kotlin.js.js()` into an arrow function body:

    'module.quitUnityWeb' : () => <snippet>,

so the snippet has to be an *expression*. A snippet such as

    js("if (window.__weftUnity) window.__weftUnity.quit()")

becomes `() => if (…) …()`, which is a syntax error. The compiler never sees it
(the string is opaque to K2), so it only surfaces when webpack parses the
generated `kotlin/<module>.import-object.mjs` — one call is enough to fail the
whole browser bundle of every app that links the module.

This check reads every `*.kt` file, extracts the literal arguments of `js(…)`
calls and fails when a snippet starts with a JavaScript statement keyword.
Block snippets (`js("{ … }")`) and expression snippets (`js("(function(){…})()")`,
`js("globalThis.x ? a() : b()")`) pass.

Run directly, or through `./scripts/verify.sh`.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

# Directories that never hold sources we need to inspect.
SKIP_DIRS = {".git", ".gradle", ".kotlin", "build", "node_modules", "out", ".idea"}

# Code that starts with one of these, after whitespace, is a statement.
# `import:` not included — `import("…")` is a valid expression — and neither are
# `new`, `typeof`, `await`, `void`, `delete`, `yield`, `this`, `super`, which only
# ever start expressions.
STATEMENT_KEYWORDS = frozenset(
    {
        "break",
        "catch",
        "class",
        "const",
        "continue",
        "debugger",
        "do",
        "else",
        "export",
        "finally",
        "for",
        "function",
        "if",
        "let",
        "return",
        "switch",
        "throw",
        "try",
        "var",
        "while",
        "with",
    }
)

FIRST_WORD_RE = re.compile(r"([A-Za-z_$][A-Za-z0-9_$]*)")

IDENT_CHARS = set("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_$")

ESCAPES = {
    "n": "\n",
    "t": "\t",
    "r": "\r",
    "b": "\b",
    "f": "\f",
    "0": "\0",
    '"': '"',
    "'": "'",
    "\\": "\\",
    "$": "$",
}


def iter_kt_files(root: Path):
    """Every `*.kt` file under `root`, skipping build output and caches."""
    for path in sorted(root.rglob("*.kt")):
        if any(part in SKIP_DIRS for part in path.relative_to(root).parts[:-1]):
            continue
        yield path


def skip_line_comment(text: str, i: int) -> int:
    end = text.find("\n", i)
    return len(text) if end < 0 else end


def skip_block_comment(text: str, i: int) -> int:
    """`/* … */`, which Kotlin nests."""
    depth = 0
    n = len(text)
    while i < n:
        if text.startswith("/*", i):
            depth += 1
            i += 2
        elif text.startswith("*/", i):
            depth -= 1
            i += 2
            if depth == 0:
                return i
        else:
            i += 1
    return n


def read_string_literal(text: str, i: int):
    """Read the Kotlin string literal that starts at `text[i]`.

    Returns `(value, end_index, dynamic)` where `dynamic` is True when the literal
    *begins* with an interpolation (`$x` / `${…}`) so its first token cannot be known
    statically. An interpolation further in does not matter: the leading literal text
    still decides the first token. Returns `None` when `i` is not on a string literal.
    """
    n = len(text)
    if text.startswith('"""', i):
        start = i + 3
        end = text.find('"""', start)
        if end < 0:
            return None
        # A raw string may interpolate too; `$` is not an escape there.
        body = text[start:end]
        dynamic = bool(re.match(r"\s*\$(?:[A-Za-z_{])", body))
        return body, end + 3, dynamic

    if i < n and text[i] == '"':
        i += 1
        out = []
        dynamic = False
        while i < n:
            ch = text[i]
            if ch == "\\" and i + 1 < n:
                nxt = text[i + 1]
                if nxt == "u" and i + 5 < n:
                    try:
                        out.append(chr(int(text[i + 2 : i + 6], 16)))
                    except ValueError:
                        out.append(nxt)
                    i += 6
                    continue
                out.append(ESCAPES.get(nxt, nxt))
                i += 2
                continue
            if ch == '"':
                return "".join(out), i + 1, dynamic
            if ch == "$" and i + 1 < n and (text[i + 1] in IDENT_CHARS or text[i + 1] == "{"):
                if not "".join(out).strip():
                    dynamic = True
            out.append(ch)
            i += 1
        return None  # unterminated, let the compiler complain about it

    return None


def read_js_argument(text: str, i: int):
    """Read the literal argument of a `js(` call whose `(` is at `text[i]`.

    Returns `(value, dynamic)` or `None` when the argument is not a literal we can
    read statically (a variable, a call, an unresolvable concatenation).
    """
    n = len(text)
    assert text[i] == "("
    i += 1
    while i < n and text[i].isspace():
        i += 1
    # A named argument (`js(code = "…")`) is unusual but cheap to allow.
    named = re.match(r"[A-Za-z_][A-Za-z0-9_]*\s*=\s*(?=[\"])", text[i:])
    if named:
        i += named.end()

    pieces = []
    dynamic = False
    while i < n:
        while i < n and text[i].isspace():
            i += 1
        literal = read_string_literal(text, i)
        if literal is None:
            if pieces:
                break  # e.g. `"…" + variable` — the literal part is all we know.
            return None
        value, i, piece_dynamic = literal
        if not pieces:
            # Only the first piece decides the first token; a later `$x` in a
            # concatenation cannot move the snippet's opening keyword.
            dynamic = piece_dynamic
        pieces.append(value)
        while i < n and text[i].isspace():
            i += 1
        if i < n and text[i] == "+":
            i += 1
            continue
        break

    if not pieces:
        return None
    return "".join(pieces), dynamic


def scan_source(text: str):
    """Yield `(offset, snippet, dynamic)` for every `js("…")` literal in `text`."""
    i = 0
    n = len(text)
    while i < n:
        if text.startswith("//", i):
            i = skip_line_comment(text, i)
            continue
        if text.startswith("/*", i):
            i = skip_block_comment(text, i)
            continue
        ch = text[i]
        if ch == '"':
            literal = read_string_literal(text, i)
            i = literal[1] if literal else i + 1
            continue
        if ch == "'":
            # Kotlin char literal; skip it so a quote inside cannot confuse us.
            j = i + 1
            while j < n:
                if text[j] == "\\":
                    j += 2
                    continue
                if text[j] == "'":
                    j += 1
                    break
                j += 1
            i = j
            continue
        if text.startswith("js", i) and (i == 0 or text[i - 1] not in IDENT_CHARS):
            j = i + 2
            if j < n and text[j] == "(" and (i + 2 >= n or text[j] not in IDENT_CHARS):
                argument = read_js_argument(text, j)
                if argument is not None:
                    yield i, argument[0], argument[1]
                    i = j + 1
                    continue
        i += 1


def classify(snippet: str):
    """Return the statement keyword the snippet starts with, or None."""
    stripped = snippet.lstrip()
    if not stripped or stripped.startswith(("$", "{")):
        return None
    match = FIRST_WORD_RE.match(stripped)
    if match is None:
        return None
    word = match.group(1)
    return word if word in STATEMENT_KEYWORDS else None


def check_file(path: Path, root: Path):
    text = path.read_text(encoding="utf-8", errors="replace")
    findings = []
    checked = 0
    skipped = 0
    for offset, snippet, dynamic in scan_source(text):
        if dynamic:
            skipped += 1
            continue
        checked += 1
        keyword = classify(snippet)
        if keyword is None:
            continue
        line = text.count("\n", 0, offset) + 1
        first_line = snippet.strip().splitlines()[0][:90] if snippet.strip() else ""
        findings.append((path.relative_to(root).as_posix(), line, keyword, first_line))
    return findings, checked, skipped


def main(argv: list[str]) -> int:
    root = ROOT
    if len(argv) > 1:
        root = Path(argv[1]).resolve()

    findings = []
    total_checked = 0
    total_skipped = 0
    file_count = 0
    for path in iter_kt_files(root):
        file_count += 1
        file_findings, checked, skipped = check_file(path, root)
        findings.extend(file_findings)
        total_checked += checked
        total_skipped += skipped

    for path, line, keyword, first_line in findings:
        print(f"{path}:{line}: js() snippet starts with the statement `{keyword}`", file=sys.stderr)
        print(f"    {first_line}", file=sys.stderr)

    summary = (
        f"wasmJs js() guard: {total_checked} literal snippet(s) in {file_count} Kotlin file(s), "
        f"{len(findings)} statement-shaped"
    )
    if total_skipped:
        summary += f", {total_skipped} skipped (interpolated)"
    if findings:
        print(summary, file=sys.stderr)
        print(
            "kotlin.js.js() takes an expression: wrap a statement snippet in `{ … }`, "
            "e.g. js(\"{ if (window.__weftUnity) window.__weftUnity.quit(); }\").",
            file=sys.stderr,
        )
        return 1
    print(summary)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
