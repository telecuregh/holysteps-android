#!/usr/bin/env python3
"""Replace two obsolete US-only crisis keys without discarding localization QA.

The application copy now uses worldwide emergency guidance. These two old
English lookup keys survived in the frozen localization inventory after their
runtime source changed. This one-time migration translates their replacements
with the same local Marian generator as the main pipeline, and carries review
evidence only for batches whose exact source/translation pairs are unchanged.
Changed batches must still pass the independent M2M100 review before the packs
can be certified again.
"""
from __future__ import annotations

import argparse
import json
import time

import i18n_pipeline as pipeline


OLD_TO_NEW = {
    "God uses people to help heal people. And if the pain ever gets so heavy that you think about ending your life, please reach out right now. Here in the United States, you can call or text nine, eight, eight, any time, day or night. Someone will answer. So here's a little practice for this week. When you feel the storm rising inside you, the racing heart, the heavy chest, the thoughts spinning... stop for a moment.":
        "God uses people to help heal people. And if the pain ever gets so heavy that you think about ending your life, please reach out right now. Call your local emergency number, or reach out to a crisis line where you live, any time, day or night. Someone will answer. So here's a little practice for this week. When you feel the storm rising inside you, the racing heart, the heavy chest, the thoughts spinning... stop for a moment.",
    "Take a short walk. Call one person. Read one psalm. You don't have to climb the whole mountain today. You just have to take the next step. And listen... if the pain ever gets so heavy that you start thinking about ending your life, please don't sit under that juniper tree alone. Reach out to someone you trust, right now. Here in the United States, you can call or text nine, eight, eight, any time, day or night, and talk to someone who will listen.":
        "Take a short walk. Call one person. Read one psalm. You don't have to climb the whole mountain today. You just have to take the next step. And listen... if the pain ever gets so heavy that you start thinking about ending your life, please don't sit under that juniper tree alone. Reach out to someone you trust, right now. Call your local emergency number, or reach out to a crisis line where you live, any time, day or night, and talk to someone who will listen.",
}
LOCALES = ("de", "es-419", "es-ES", "it")
BATCH_SIZE = 80


def review_items(keys: list[str], pack: dict[str, str]) -> list[tuple[str, str]]:
    frozen = keys[:pipeline.REVIEW_V1_KEY_COUNT]
    frozen_set = set(frozen)
    first = sorted(
        ((key, value) for key, value in pack.items() if key in frozen_set),
        key=lambda item: (len(item[0]), item[0]),
    )
    later = sorted(
        ((key, value) for key, value in pack.items() if key not in frozen_set),
        key=lambda item: (len(item[0]), item[0]),
    )
    return first + later


def batches(items: list[tuple[str, str]]) -> list[list[tuple[str, str]]]:
    return [items[index:index + BATCH_SIZE] for index in range(0, len(items), BATCH_SIZE)]


def encoded_line(key: str) -> str:
    trailing = len(key) - len(key.rstrip(" "))
    return key.replace("\n", "\\n").rstrip(" ") + "\\u0020" * trailing


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()

    old_keys = pipeline.required()
    missing = set(OLD_TO_NEW) - set(old_keys)
    already = set(OLD_TO_NEW.values()) & set(old_keys)
    if missing or already:
        raise SystemExit(f"inventory is not in the expected pre-migration state: missing={len(missing)}, already={len(already)}")
    new_keys = [OLD_TO_NEW.get(key, key) for key in old_keys]
    prefix_hash = pipeline.sha(json.dumps(
        new_keys[:pipeline.REVIEW_V1_KEY_COUNT], ensure_ascii=False, separators=(",", ":")
    ).encode())
    if not args.apply:
        print(f"would re-key {len(OLD_TO_NEW)} strings in {len(LOCALES)} locales")
        print(f"new REVIEW_V1_KEYS_SHA256={prefix_hash}")
        return 0

    migrated: dict[str, tuple[dict[str, str], list[dict], set[int], str, str]] = {}
    for locale in LOCALES:
        _, pack_path, _, evidence_path = pipeline.paths(locale)
        old_pack = pipeline.load_json(pack_path, {})
        if set(OLD_TO_NEW) - set(old_pack):
            raise SystemExit(f"{locale}: obsolete keys are missing from the certified work pack")
        old_hash = pipeline.sha(pack_path.read_bytes())
        evidence = [json.loads(line) for line in evidence_path.read_text("utf-8").splitlines() if line]
        current_reviews = [
            item for item in evidence
            if pipeline.valid_review_evidence(item, old_hash, BATCH_SIZE)
        ]
        expected = (len(old_pack) + BATCH_SIZE - 1) // BATCH_SIZE
        if {item["batch"] for item in current_reviews} != set(range(expected)):
            raise SystemExit(f"{locale}: current certified review evidence is incomplete")

        generator = pipeline.MarianProvider(locale)
        generated = generator.translate(list(OLD_TO_NEW.values()))
        errors = pipeline.validate_map(locale, generated)
        if errors:
            raise SystemExit(f"{locale}: generated replacement failed validation: {errors[0]}")
        new_pack = {key: value for key, value in old_pack.items() if key not in OLD_TO_NEW}
        new_pack.update(generated)
        if len(new_pack) != len(old_pack):
            raise SystemExit(f"{locale}: re-key changed pack cardinality")

        old_batches = batches(review_items(old_keys, old_pack))
        new_batches = batches(review_items(new_keys, new_pack))
        changed = {
            index for index, (before, after) in enumerate(zip(old_batches, new_batches))
            if before != after
        }
        new_text = json.dumps(new_pack, ensure_ascii=False, indent=2, sort_keys=True) + "\n"
        new_hash = pipeline.sha(new_text.encode())
        migrated[locale] = (new_pack, evidence, changed, old_hash, new_hash)

    pipeline.atomic(pipeline.REQUIRED, "\n".join(encoded_line(key) for key in new_keys) + "\n")
    for locale, (new_pack, evidence, changed, old_hash, new_hash) in migrated.items():
        _, pack_path, _, evidence_path = pipeline.paths(locale)
        pipeline.atomic(pack_path, json.dumps(new_pack, ensure_ascii=False, indent=2, sort_keys=True) + "\n")
        rebased = pipeline.rebase_unchanged_reviews(evidence, old_hash, new_hash, changed, BATCH_SIZE)
        record = {
            "schema": pipeline.SCHEMA,
            "kind": "emergency_copy_rekey",
            "provider": "marian",
            "locale": locale,
            "old_pack_sha256": old_hash,
            "pack_sha256": new_hash,
            "changedBatches": sorted(changed),
            "replacements": len(OLD_TO_NEW),
            "at": int(time.time()),
        }
        pipeline.rewrite_review_evidence(evidence_path, evidence, rebased, [record])
        print(f"{locale}: re-keyed; independent review required for batches {sorted(changed)}")
    print(f"new REVIEW_V1_KEYS_SHA256={prefix_hash}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
