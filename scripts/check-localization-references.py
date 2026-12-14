#!/usr/bin/env python3
"""Validate the bounded localization reference and terminology layer."""

import json
import sys
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
TARGETS = {"de", "es-419", "es-ES", "pt-BR", "fr", "fil", "it"}
CATEGORIES = {"faith", "health", "privacy", "safety"}


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def main():
    errors = []
    sources = load(ROOT / "localization/references/sources.json").get("sources", [])
    glossary = load(ROOT / "localization/glossary/seed.json")
    ids = set()
    covered = {locale: set() for locale in TARGETS}
    for source in sources:
        sid = source.get("id")
        if not sid or sid in ids:
            errors.append(f"duplicate/blank source id: {sid}")
        ids.add(sid)
        for field in ("name", "url", "licenseUrl", "license", "ingestion"):
            if not str(source.get(field, "")).strip():
                errors.append(f"{sid}: missing {field}")
        if not isinstance(source.get("allowedUse"), bool):
            errors.append(f"{sid}: allowedUse must be explicit boolean")
        for field in ("url", "licenseUrl"):
            value = str(source.get(field, ""))
            if not (urlparse(value).scheme in {"http", "https"} or (ROOT / value).is_file()):
                errors.append(f"{sid}: invalid or missing {field}: {value}")
        for locale in source.get("locales", []):
            if locale not in TARGETS:
                errors.append(f"{sid}: unexpected locale {locale}")
            else:
                covered[locale].update(source.get("use", []))
        if source.get("license") in {"unknown", "unclear", ""} and source.get("allowedUse"):
            errors.append(f"{sid}: unclear license cannot be approved")
    for locale in TARGETS:
        if not covered[locale]:
            errors.append(f"{locale}: no reference coverage")

    if set(glossary.get("targetLocales", [])) != TARGETS:
        errors.append("glossary target locales differ from required seven")
    if set(glossary.get("categories", [])) != CATEGORIES:
        errors.append("glossary must contain exactly faith/health/privacy/safety categories")
    if set(glossary.get("fallbackRules", {})) != TARGETS:
        errors.append("every locale needs an explicit fallback rule")
    term_ids = set()
    term_categories = set()
    for term in glossary.get("terms", []):
        tid = term.get("id")
        if not tid or tid in term_ids:
            errors.append(f"duplicate/blank term id: {tid}")
        term_ids.add(tid)
        term_categories.add(term.get("category"))
        if not all(str(term.get(k, "")).strip() for k in ("source", "definition")):
            errors.append(f"{tid}: missing source or definition")
        if not term.get("constraints"):
            errors.append(f"{tid}: missing safety/usage constraint")
    if term_categories != CATEGORIES:
        errors.append(f"term category coverage mismatch: {sorted(term_categories)}")
    # Every pipeline locale must resolve every canonical ID. Exact equality is
    # intentional: glossary_qa uses these values for substring enforcement.
    locale_terms = {}
    for locale in TARGETS:
        path = ROOT / f"localization/glossary/{locale}.json"
        if not path.is_file():
            errors.append(f"{locale}: missing explicit glossary file")
            continue
        resolved = load(path)
        if resolved.get("locale") != locale:
            errors.append(f"{locale}: glossary locale identity mismatch")
        terms = resolved.get("terms", {})
        if not isinstance(terms, dict):
            errors.append(f"{locale}: terms must be an object")
            continue
        missing = term_ids - set(terms)
        extra = set(terms) - term_ids
        blank = {tid for tid in term_ids if not isinstance(terms.get(tid), str) or not terms.get(tid, "").strip()}
        if missing:
            errors.append(f"{locale}: missing glossary IDs {sorted(missing)}")
        if extra:
            errors.append(f"{locale}: unexpected glossary IDs {sorted(extra)}")
        if blank:
            errors.append(f"{locale}: blank glossary IDs {sorted(blank)}")
        locale_terms[locale] = terms
    # Regional files must not accidentally be aliases of one another.
    if locale_terms.get("es-419") == locale_terms.get("es-ES"):
        errors.append("es-419 and es-ES glossaries must contain reviewed regional distinctions")
    if errors:
        print("Localization reference audit failed:", file=sys.stderr)
        for error in errors:
            print(f"  - {error}", file=sys.stderr)
        return 1
    print(f"Localization references valid: {len(sources)} bounded sources, {len(term_ids)} seed terms, 7 locales, 4 categories")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
