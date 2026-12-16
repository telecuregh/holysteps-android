#!/usr/bin/env python3
"""Deterministic, certificate-gated localization release integration.

This does not translate or certify. It only promotes packs already certified by
i18n_pipeline.py, and updates every Android release gate in one transaction.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build/i18n-work"
ASSETS = ROOT / "app/src/main/assets/i18n"
PACKS = ASSETS / "packs.json"
I18N = ROOT / "app/src/main/kotlin/com/holysteps/app/i18n/I18n.kt"
LOCALES_XML = ROOT / "app/src/main/res/xml/locales_config.xml"
REQUIRED = ROOT / "app/src/test/resources/i18n-required.txt"
ORDER = ["en", "de", "es-419", "es-ES", "pt-BR", "fr", "fil", "it"]
CHOICES = {
    "de": ("DE", "Deutsch"),
    "es-419": ("ES_419", "Español (Latinoamérica)"),
    "es-ES": ("ES_ES", "Español (España)"),
    "pt-BR": ("PT_BR", "Português do Brasil"),
    "fr": ("FR", "Français"),
    "fil": ("FIL", "Filipino"),
    "it": ("IT", "Italiano"),
}
PH = re.compile(r"\{\d+\}")
NAMED_PH = re.compile(r"\{[A-Za-z_][A-Za-z0-9_]*\}")
FORMAT_PH = re.compile(r"%(?:\d+\$)?[-#+0,(]*\d*(?:\.\d+)?[sdfeEgGxXc@](?![A-Za-z])")
HUMAN = "human-specialist"


def placeholders(s: str):
    """Positional {0} and format specifiers keep their count; named placeholders ({name}, {place}) must all be kept
    and none invented, though a language may use a pronoun for a repeated name."""
    return sorted(PH.findall(s)), sorted(FORMAT_PH.findall(s)), sorted(set(NAMED_PH.findall(s)))


def review_kind(cert: dict) -> str:
    """'human-specialist' for packs professional localizers reviewed line by line, else machine evidence."""
    review = cert.get("review")
    if isinstance(review, dict) and review.get("method") == HUMAN:
        return HUMAN
    return "certificate-gated-local-ai"


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def required_keys() -> list[str]:
    return list(dict.fromkeys(
        x.replace("\\n", "\n").replace("\\u0020", " ")
        for x in REQUIRED.read_text("utf-8").splitlines() if x
    ))


def load(path: Path):
    return json.loads(path.read_text("utf-8"))


def certified(locale: str) -> tuple[bytes, bytes, dict]:
    directory = WORK / locale
    pack_path = directory / f"{locale}.json"
    cert_path = directory / "certificate.json"
    if not cert_path.is_file():
        raise ValueError(f"{locale}: certificate.json does not exist")
    if not pack_path.is_file():
        raise ValueError(f"{locale}: pack does not exist")
    pack_bytes, cert_bytes = pack_path.read_bytes(), cert_path.read_bytes()
    pack, cert = json.loads(pack_bytes), json.loads(cert_bytes)
    keys = required_keys()
    problems = []
    if cert.get("locale") != locale: problems.append("certificate locale mismatch")
    if cert.get("pack_sha256") != sha(pack_bytes): problems.append("pack hash differs from certificate")
    if cert.get("required_keys_sha256") != sha(REQUIRED.read_bytes()): problems.append("required inventory hash differs from certificate")
    if cert.get("strings") != len(pack): problems.append("certificate string count mismatch")
    if set(pack) != set(keys): problems.append(f"pack key set differs (expected {len(keys)}, got {len(pack)})")
    if review_kind(cert) == HUMAN:
        review = cert["review"]
        record = ROOT / str(review.get("record", ""))
        if review.get("machine_certified") is not False: problems.append("human review certificate claims machine certification")
        if not review.get("reviewers"): problems.append("human review certificate names no reviewers")
        if not record.is_file() or sha(record.read_bytes()) != review.get("record_sha256"): problems.append("human review record missing or changed since attestation")
    elif not isinstance(cert.get("review_batches"), int) or cert.get("review_batches", 0) <= 0: problems.append("no certified review batches")
    terminology = cert.get("terminology", {})
    if terminology.get("violations") != 0 or terminology.get("checked", 0) <= 0: problems.append("terminology certificate did not pass")
    for key in set(pack) & set(keys):
        value = pack[key]
        if not isinstance(value, str) or not value.strip(): problems.append(f"blank/non-string value: {key[:80]}"); break
        if placeholders(key) != placeholders(value): problems.append(f"placeholder mismatch: {key[:80]}"); break
    if problems:
        raise ValueError(f"{locale}: " + "; ".join(problems))
    return pack_bytes, cert_bytes, cert


def close_pending_review(manifest: dict, validated: dict) -> None:
    """Lines added after the last certification wait in pending_review. Once every complete pack carries a
    certificate for the current inventory (so every line was reviewed), nothing is pending any more."""
    pending = manifest.get("pending_review")
    if not pending:
        return
    inventory = sha(REQUIRED.read_bytes())
    for locale, entry in manifest["packs"].items():
        if entry.get("status") != "complete":
            continue
        if locale in validated:
            cert = validated[locale][2]
        else:
            cert_path = ASSETS / entry.get("certificate", "")
            if not cert_path.is_file():
                return
            cert = load(cert_path)
        if cert.get("required_keys_sha256") != inventory or cert.get("pack_sha256") != entry.get("asset_sha256"):
            return
    manifest["pending_review"] = {"keys": []}


def atomic(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    temp = path.with_suffix(path.suffix + ".tmp")
    temp.write_bytes(data)
    temp.replace(path)


def enum_line(locale: str) -> str:
    constant, label = CHOICES[locale]
    return f'        {constant}("{locale}", "{label}", "{locale}", assetTag = "{locale}", contentReady = true),'


def update_i18n(source: str, locales: list[str]) -> str:
    for locale in locales:
        constant = CHOICES[locale][0]
        pattern = re.compile(rf'^\s*{constant}\([^\n]*\),?$', re.MULTILINE)
        source, count = pattern.subn(enum_line(locale), source)
        if count != 1:
            raise ValueError(f"{locale}: expected exactly one {constant} enum entry, found {count}")
    return source


def locale_xml(ready: set[str]) -> bytes:
    rows = [f'    <locale android:name="{locale}" />' for locale in ORDER if locale in ready]
    text = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by tools/i18n_release.py from certified packs.json entries. -->\n<locale-config xmlns:android="http://schemas.android.com/apk/res/android">\n' + "\n".join(rows) + '\n</locale-config>\n'
    return text.encode()


def integrate(locales: list[str], apply: bool) -> None:
    unknown = set(locales) - set(CHOICES)
    if unknown: raise ValueError(f"unknown locales: {sorted(unknown)}")
    validated = {locale: certified(locale) for locale in locales}  # validate all before changing anything
    manifest = load(PACKS)
    # The inventory can grow independently of an older release manifest. Every
    # promotion must bind the manifest to the exact inventory used by the
    # certificates being promoted, otherwise verification correctly rejects it.
    manifest["required_keys_sha256"] = sha(REQUIRED.read_bytes())
    source = I18N.read_text("utf-8")
    updated_source = update_i18n(source, locales)
    for locale, (pack_bytes, cert_bytes, cert) in validated.items():
        entry = {
            "status": "complete",
            "asset": f"{locale}.json",
            "asset_sha256": sha(pack_bytes),
            "certificate": f"certificates/{locale}.json",
            "certificate_sha256": sha(cert_bytes),
            "strings": cert["strings"],
            "review": review_kind(cert),
        }
        if review_kind(cert) == HUMAN:
            entry["machine_certified"] = False
            entry["review_record"] = cert["review"]["record"]
        else:
            entry["review_batches"] = cert["review_batches"]
        manifest["packs"][locale] = entry
    ready = {"en"} | {key for key, value in manifest["packs"].items() if value.get("status") == "complete"}
    # Existing ready entries must still point to real, hash-matching assets.
    for locale in ready - {"en"}:
        entry = manifest["packs"][locale]
        data = validated[locale][0] if locale in validated else (ASSETS / entry["asset"]).read_bytes()
        if sha(data) != entry.get("asset_sha256"):
            raise ValueError(f"{locale}: ready asset hash mismatch")
    close_pending_review(manifest, validated)
    print("would integrate:" if not apply else "integrating:", ", ".join(locales))
    if not apply:
        return
    for locale, (pack_bytes, cert_bytes, _) in validated.items():
        atomic(ASSETS / f"{locale}.json", pack_bytes)
        atomic(ASSETS / "certificates" / f"{locale}.json", cert_bytes)
    atomic(PACKS, (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode())
    atomic(I18N, updated_source.encode())
    atomic(LOCALES_XML, locale_xml(ready))
    print("integrated certified locales; run the verification commands in tools/I18N-PIPELINE.md")


def audit() -> int:
    failed = False
    for locale in CHOICES:
        try:
            _, _, cert = certified(locale)
            detail = "human specialist review" if review_kind(cert) == HUMAN else f"{cert['review_batches']} review batches"
            print(f"{locale}: certificate valid ({cert['strings']} strings, {detail})")
        except Exception as exc:
            failed = True
            print(str(exc))
    return 1 if failed else 0


def verify(require_all: bool) -> int:
    manifest = load(PACKS)
    problems = []
    if manifest.get("required_keys_sha256") != sha(REQUIRED.read_bytes()):
        problems.append("packs.json required inventory hash mismatch")
    complete = {locale for locale, entry in manifest.get("packs", {}).items() if entry.get("status") in {"source", "complete"}}
    if require_all and complete != set(ORDER):
        problems.append(f"not all release locales are complete: {sorted(set(ORDER) - complete)}")
    configured = set(re.findall(r'<locale android:name="([^"]+)"', LOCALES_XML.read_text("utf-8")))
    if configured != complete:
        problems.append(f"locales_config differs from manifest: configured={sorted(configured)}, complete={sorted(complete)}")
    source = I18N.read_text("utf-8")
    for locale in ORDER[1:]:
        entry = manifest["packs"][locale]
        constant = CHOICES[locale][0]
        ready_in_code = bool(re.search(rf'^\s*{constant}\([^\n]*contentReady\s*=\s*true[^\n]*\),?$', source, re.MULTILINE))
        ready_in_manifest = entry.get("status") == "complete"
        if ready_in_code != ready_in_manifest:
            problems.append(f"{locale}: I18n gate differs from packs.json")
        if not ready_in_manifest:
            continue
        asset = ASSETS / entry.get("asset", "")
        if not asset.is_file() or sha(asset.read_bytes()) != entry.get("asset_sha256"):
            problems.append(f"{locale}: missing or hash-mismatched release asset")
        if entry.get("pending_review"):
            problems.append(f"{locale}: pack still has lines pending review")
        cert_name = entry.get("certificate")
        if cert_name:
            cert_path = ASSETS / cert_name
            if not cert_path.is_file() or sha(cert_path.read_bytes()) != entry.get("certificate_sha256"):
                problems.append(f"{locale}: missing or hash-mismatched release certificate")
            else:
                cert = load(cert_path)
                if cert.get("locale") != locale or cert.get("pack_sha256") != entry.get("asset_sha256"):
                    problems.append(f"{locale}: certificate does not describe release asset")
    if problems:
        print("release verification failed:", file=sys.stderr)
        for problem in problems: print(f"  - {problem}", file=sys.stderr)
        return 1
    print(f"release localization gates consistent: {len(complete)}/{len(ORDER)} locales complete")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="action", required=True)
    sub.add_parser("audit")
    verify_parser = sub.add_parser("verify")
    verify_parser.add_argument("--require-all", action="store_true")
    integrate_parser = sub.add_parser("integrate")
    integrate_parser.add_argument("locales", nargs="+", choices=list(CHOICES))
    integrate_parser.add_argument("--apply", action="store_true", help="write only after every requested certificate validates")
    args = parser.parse_args()
    if args.action == "audit": return audit()
    if args.action == "verify": return verify(args.require_all)
    integrate(args.locales, args.apply)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (ValueError, KeyError, FileNotFoundError, json.JSONDecodeError) as exc:
        raise SystemExit(f"release integration refused: {exc}")
