#!/usr/bin/env python3
"""Audit or append iOS literal translation keys to the shared release inventory.

HolySteps uses ``tr(...)`` and ``T(...)`` for user-facing Swift strings;
``D(...)`` only renders text that has already been translated.  This extractor understands ordinary Swift string escapes and
interpolation, converting interpolated expressions to the ``{0}``, ``{1}``
templates consumed by both apps' I18n tables.  New keys are appended instead
of sorting the inventory so already-reviewed batches remain stable.
"""
from __future__ import annotations

import argparse
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
REQUIRED = ROOT / "app/src/test/resources/i18n-required.txt"
DEFAULT_IOS_SOURCES = ROOT.parent / "HolySteps-ios" / "Sources"
CALL = re.compile(r"\b(?:tr|T)\s*\(")


def _skip_interpolation(source: str, start: int) -> int:
    """Return the index after a balanced Swift ``(...)`` interpolation."""
    depth = 1
    i = start
    quote: str | None = None
    while i < len(source) and depth:
        ch = source[i]
        if quote:
            if ch == "\\":
                i += 2
                continue
            if ch == quote:
                quote = None
            i += 1
            continue
        if ch in ('"', "'"):
            quote = ch
        elif ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
        i += 1
    return i if depth == 0 else start


def _escape(source: str, i: int) -> tuple[str, int]:
    if i + 1 >= len(source):
        return "\\", i + 1
    ch = source[i + 1]
    simple = {"n": "\n", "r": "\r", "t": "\t", '"': '"', "'": "'", "\\": "\\", "0": "\0"}
    if ch in simple:
        return simple[ch], i + 2
    if ch == "u" and i + 2 < len(source) and source[i + 2] == "{":
        end = source.find("}", i + 3)
        if end != -1:
            try:
                return chr(int(source[i + 3:end], 16)), end + 1
            except ValueError:
                pass
    # Keep unknown Swift escapes visible rather than silently changing a key.
    return "\\" + ch, i + 2


def _string_argument(source: str, start: int) -> tuple[str, int] | None:
    i = start
    while i < len(source) and source[i].isspace():
        i += 1
    if i >= len(source) or source[i] != '"':
        return None
    # Translation calls use normal literals. Triple-quoted prose is deliberately
    # rejected until a real call site needs it, avoiding an ambiguous partial parse.
    if source.startswith('"""', i):
        return None
    i += 1
    pieces: list[str] = []
    placeholder = 0
    while i < len(source):
        ch = source[i]
        if ch == '"':
            return "".join(pieces), i + 1
        if ch == "\\" and i + 1 < len(source) and source[i + 1] == "(":
            end = _skip_interpolation(source, i + 2)
            if end == i + 2:
                return None
            pieces.append(f"{{{placeholder}}}")
            placeholder += 1
            i = end
            continue
        if ch == "\\":
            decoded, i = _escape(source, i)
            pieces.append(decoded)
            continue
        pieces.append(ch)
        i += 1
    return None


def swift_keys(source: str) -> set[str]:
    keys: set[str] = set()
    for match in CALL.finditer(source):
        parsed = _string_argument(source, match.end())
        if parsed and parsed[0].strip():
            keys.add(parsed[0])
    return keys


def source_keys(directory: Path) -> set[str]:
    keys: set[str] = set()
    for path in sorted(directory.rglob("*.swift")):
        keys.update(swift_keys(path.read_text("utf-8")))
    return keys


def inventory_keys() -> list[str]:
    return [
        line.replace("\\n", "\n").replace("\\u0020", " ")
        for line in REQUIRED.read_text("utf-8").splitlines() if line
    ]


def encoded_line(key: str) -> str:
    if "\r" in key:
        raise ValueError(f"carriage return is not supported in an inventory key: {key!r}")
    trailing_spaces = len(key) - len(key.rstrip(" "))
    return key.replace("\n", "\\n").rstrip(" ") + "\\u0020" * trailing_spaces


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--ios-sources", type=Path, default=DEFAULT_IOS_SOURCES)
    parser.add_argument("--apply", action="store_true", help="append missing keys to the shared inventory")
    args = parser.parse_args()
    if not args.ios_sources.is_dir():
        raise SystemExit(f"iOS Sources directory not found: {args.ios_sources}")
    found = source_keys(args.ios_sources)
    current = set(inventory_keys())
    missing = sorted(found - current, key=lambda value: (value.casefold(), value))
    print(f"iOS literal translation keys: {len(found)}; missing from shared inventory: {len(missing)}")
    if not missing:
        return 0
    if not args.apply:
        for key in missing[:20]:
            print(f"  {key!r}")
        if len(missing) > 20:
            print(f"  ... and {len(missing) - 20} more")
        return 1
    with REQUIRED.open("a", encoding="utf-8") as output:
        if REQUIRED.stat().st_size and not REQUIRED.read_bytes().endswith(b"\n"):
            output.write("\n")
        output.write("\n".join(encoded_line(key) for key in missing) + "\n")
    print(f"appended {len(missing)} iOS keys without reordering existing review batches")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
