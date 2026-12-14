#!/usr/bin/env python3
"""Resume every HolySteps locale until quota pauses the current run."""

from __future__ import annotations

import json
import os
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PIPELINE = ROOT / "tools/i18n_pipeline.py"
WORK = ROOT / "build/i18n-work"
LOCALES = ("de", "es-419", "es-ES", "pt-BR", "fr", "fil", "it")
GENERATION_BATCH = 32
REVIEW_BATCH = 80
GENERATION_PROVIDER = os.environ.get("I18N_GENERATION_PROVIDER", "marian")
REVIEW_PROVIDER = os.environ.get("I18N_REVIEW_PROVIDER", "m2m100")
GENERATION_BATCHES_PER_RUN = int(os.environ.get("I18N_GENERATION_BATCHES_PER_RUN", "100"))


class QuotaPause(Exception):
    pass


def run_stage(*args: str) -> None:
    command = [sys.executable, str(PIPELINE), *args]
    completed = subprocess.run(command, cwd=ROOT, text=True, stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, check=False)
    if completed.stdout:
        print(completed.stdout, end="", flush=True)
    if completed.returncode == 0:
        return
    output = completed.stdout or ""
    final_line = output.strip().splitlines()[-1] if output.strip() else ""
    if "paused safely" in final_line or final_line.endswith("HTTP 429"):
        raise QuotaPause(output.strip().splitlines()[-1] if output.strip() else "provider quota paused")
    raise RuntimeError(f"Localization stage failed: {' '.join(args)}")


def certificate_is_current(locale: str) -> bool:
    pack = WORK / locale / f"{locale}.json"
    certificate = WORK / locale / "certificate.json"
    if not pack.exists() or not certificate.exists():
        return False
    try:
        cert = json.loads(certificate.read_text("utf-8"))
        import hashlib
        return cert.get("pack_sha256") == hashlib.sha256(pack.read_bytes()).hexdigest()
    except (OSError, ValueError):
        return False


def generation_is_complete(locale: str) -> bool:
    state = WORK / locale / "state.json"
    try:
        data = json.loads(state.read_text("utf-8"))
        return data.get("remaining") == 0 and data.get("status") == "generated"
    except (OSError, ValueError):
        return False


def main() -> int:
    # Generation is local and quota-free, so advance every locale before the
    # independent local review stage.
    for locale in LOCALES:
        if certificate_is_current(locale):
            print(f"{locale}: already certified", flush=True)
            continue
        try:
            run_stage("generate", locale, "--batch-size", str(GENERATION_BATCH),
                      "--limit", str(GENERATION_BATCHES_PER_RUN), "--delay", "0",
                      "--provider", GENERATION_PROVIDER)
            if not generation_is_complete(locale):
                print(f"{locale}: generation checkpoint saved; continuing on the next scheduled run", flush=True)
        except QuotaPause as pause:
            print(f"Generation provider paused while processing {locale}: {pause}", flush=True)

    # Independent semantic QA is local M2M100 by default, a different model family from Marian generation.
    for locale in LOCALES:
        if certificate_is_current(locale) or not generation_is_complete(locale):
            continue
        try:
            run_stage("validate", locale)
            run_stage("review", locale, "--batch-size", str(REVIEW_BATCH), "--delay", "3",
                      "--review-provider", REVIEW_PROVIDER)
            run_stage("certify", locale, "--batch-size", str(REVIEW_BATCH))
        except QuotaPause as pause:
            print(f"Daily provider allowance reached while processing {locale}: {pause}", flush=True)
            return 0
    if all(certificate_is_current(locale) for locale in LOCALES):
        print("All HolySteps locale packs are certified.", flush=True)
    else:
        print("Localization checkpoints advanced; unfinished locales remain safely blocked from release.", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
