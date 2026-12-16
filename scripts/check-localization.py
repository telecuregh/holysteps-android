#!/usr/bin/env python3
"""Strict production-localization inventory for HolySteps.

This deliberately fails for every advertised locale until all required UI,
platform, web/legal, email, store, audio and safety surfaces are present and
carry reproducible AI-specialist QA evidence. It never generates or guesses
translations.
"""

from __future__ import annotations

import json
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORKSPACE = ROOT.parent
CFG = json.loads((ROOT / "localization-targets.json").read_text(encoding="utf-8"))
TARGETS = CFG["targetLocales"]
ERRORS: dict[str, list[str]] = defaultdict(list)


def err(locale: str, message: str) -> None:
    ERRORS[locale].append(message)


def load_json(path: Path, locale: str, label: str):
    if not path.is_file():
        err(locale, f"missing {label}: {path}")
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:
        err(locale, f"invalid {label}: {path} ({exc})")
        return None


def inventory_lines() -> list[str]:
    path = ROOT / CFG["androidStringInventory"]
    return [line.replace("\\n", "\n") for line in path.read_text(encoding="utf-8").splitlines() if line]


def check_android_pack(locale: str, required: list[str], manifest: dict) -> tuple[int, int, int]:
    path = ROOT / CFG["androidPackDirectory"] / f"{locale}.json"
    pack = load_json(path, locale, "Android UI translation pack")
    if not isinstance(pack, dict):
        return 0, len(required), 0
    missing = [text for text in required if text not in pack]
    blank = [text for text in required if text in pack and not str(pack[text]).strip()]
    # Positional {0} and format specifiers (%,d, %.1f) keep their count; named {name}/{place} must all be kept.
    positional = re.compile(r"\{\d+\}|%(?:\d+\$)?[-#+0,(]*\d*(?:\.\d+)?[sdfeEgGxXc@](?![A-Za-z])")
    named = re.compile(r"\{[A-Za-z_][A-Za-z0-9_]*\}")
    def signature(value: str):
        return sorted(positional.findall(value)), sorted(set(named.findall(value)))
    bad_placeholders = [
        text for text in required
        if text in pack and signature(text) != signature(str(pack[text]))
    ]
    # Source-identical text is treated as an English fallback unless AI-specialist evidence has
    # explicitly approved that exact string (brand names and true cognates are
    # legitimate, but must not create a broad loophole).
    approved_identical = set(
        manifest.get("locales", {}).get(locale, {}).get("sourceIdenticalAllowlist", [])
        if isinstance(manifest, dict) else []
    )
    unchanged = [
        text for text in required
        if text in pack and str(pack[text]).strip() == text.strip() and text not in approved_identical
    ]
    if missing:
        err(locale, f"Android UI pack missing {len(missing)}/{len(required)} required strings")
    if blank:
        err(locale, f"Android UI pack has {len(blank)} blank translations")
    if bad_placeholders:
        err(locale, f"Android UI pack has {len(bad_placeholders)} placeholder mismatches")
    if unchanged:
        err(locale, f"Android UI pack has {len(unchanged)} unreviewed source-identical strings (possible English fallback)")
    return len(pack), len(missing), len(blank) + len(bad_placeholders) + len(unchanged)


def check_android_resources(locale: str) -> None:
    qualifier = locale.replace("-", "-r", 1) if "-" in locale else locale
    directory = ROOT / "app/src/main/res" / f"values-{qualifier}"
    for name in CFG["requiredAndroidResources"]:
        if not (directory / name).is_file():
            err(locale, f"missing Android resource values-{qualifier}/{name}")


def check_web(locale: str) -> None:
    directory = WORKSPACE / "HolySteps-admin/public-site/locales" / locale
    for name in CFG["requiredWebDocuments"]:
        path = directory / name
        if not path.is_file():
            err(locale, f"missing localized web/legal document: {path}")


def check_content_signoff(locale: str, manifest: dict) -> None:
    domains = manifest.get("locales", {}).get(locale, {}) if isinstance(manifest, dict) else {}
    for domain in CFG["requiredContentDomains"]:
        record = domains.get(domain)
        if not isinstance(record, dict) or record.get("status") != "complete":
            err(locale, f"content domain not complete: {domain}")
            continue
        specialist = record.get("specialist", {})
        if not isinstance(specialist, dict) or specialist.get("type") != "ai" or not all(
            str(specialist.get(k, "")).strip() for k in ("model", "runId", "completedAt")
        ):
            err(locale, f"content domain lacks AI specialist provenance: {domain}")
        coverage = record.get("coverage", {})
        if not isinstance(coverage, dict) or coverage.get("expected", 0) <= 0 or coverage.get("translated") != coverage.get("expected") or coverage.get("missing") != 0:
            err(locale, f"content domain lacks complete measured coverage: {domain}")
        placeholders = record.get("placeholders", {})
        if not isinstance(placeholders, dict) or placeholders.get("checked", 0) <= 0 or placeholders.get("mismatches") != 0:
            err(locale, f"content domain lacks clean placeholder QA: {domain}")
        terminology = record.get("terminology", {})
        glossary_file = terminology.get("glossaryFile", "") if isinstance(terminology, dict) else ""
        if not isinstance(terminology, dict) or terminology.get("checked", 0) <= 0 or terminology.get("violations") != 0 \
                or not glossary_file or not (ROOT / glossary_file).is_file():
            err(locale, f"content domain lacks clean terminology QA: {domain}")
        semantic = record.get("semanticQa", {})
        if not isinstance(semantic, dict) or semantic.get("method") not in ("back-translation", "bidirectional-semantic") \
                or semantic.get("sampleSize", 0) <= 0 or semantic.get("failures") != 0 \
                or not isinstance(semantic.get("minimumScore"), (int, float)) \
                or semantic.get("achievedMinimum", -1) < semantic.get("minimumScore", 1):
            err(locale, f"content domain lacks passing semantic/back-translation QA: {domain}")
        evidence = record.get("evidenceFiles")
        if not isinstance(evidence, list) or not evidence:
            err(locale, f"content domain has no machine-readable QA evidence: {domain}")
        else:
            for item in evidence:
                path = ROOT / str(item)
                if not path.is_file():
                    err(locale, f"content domain references missing QA evidence: {item}")
        files = record.get("files")
        if not isinstance(files, list) or not files:
            err(locale, f"content domain has no file inventory: {domain}")
            continue
        for item in files:
            path = ROOT / str(item)
            if not path.exists():
                path = WORKSPACE / str(item)
            if not path.is_file():
                err(locale, f"content domain references missing file: {item}")


def main() -> int:
    required = inventory_lines()
    content_manifest = load_json(ROOT / CFG["contentManifest"], "global", "content sign-off manifest") or {}
    print(f"HolySteps localization inventory: {len(required)} Android source strings; {len(TARGETS)} target locales")
    print("locale\tpack_keys\tmissing_ui\tinvalid_ui\terrors")
    for locale in TARGETS:
        keys, missing, invalid = check_android_pack(locale, required, content_manifest)
        check_android_resources(locale)
        check_web(locale)
        check_content_signoff(locale, content_manifest)
        print(f"{locale}\t{keys}\t{missing}\t{invalid}\t{len(ERRORS[locale])}")

    if ERRORS:
        print("\nProduction localization is incomplete:", file=sys.stderr)
        for locale in TARGETS + ["global"]:
            for message in ERRORS.get(locale, []):
                print(f"  [{locale}] {message}", file=sys.stderr)
        return 1
    print("\nAll target locales have complete production coverage and passing AI-specialist QA evidence.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
