"""Preflight two complete sets of split APKs for the same HolySteps ARM64 device.

Run with --tools PATH_TO_ANDROID_BUILD_TOOLS --old old/*.apk --new new/*.apk.
Use either two Play-signed sets or two test sets with the same disposable key.
Flags signing changes for manual review, including legitimate key rotation.
Never accesses a device or signs or installs packages. Follow with a device update.
"""
import argparse
from pathlib import Path
import re
import subprocess


def require(condition, message):
    if not condition:
        raise SystemExit("STOP: " + message)


def inspect_set(tools, files):
    base = None
    signers = None
    code = None
    splits = set()
    for path in files:
        def run(tool, *args):
            return subprocess.check_output([tools / tool, *args, path], text=True)

        manifest = run("aapt2", "dump", "badging")
        attrs = dict(re.findall(r"(\w+)='([^']*)'", manifest.splitlines()[0]))
        require(attrs.get("name") == "com.holysteps.app", f"Wrong application ID in {path.name}")
        version = int(attrs["versionCode"])
        require(code in (None, version), "Mixed version codes in a set")
        code = version
        split = attrs.get("split", "base")
        require(split not in splits, "Duplicate split " + split)
        splits.add(split)
        if split == "base":
            minimum = re.search(r"^(?:minSdkVersion|sdkVersion):'(\d+)'", manifest, re.M)
            require(minimum and attrs.get("versionName"), "Missing minimum SDK or display version")
            base = (attrs["versionName"], int(minimum[1]))
        output = run("apksigner", "verify", "--print-certs")
        ids = frozenset(re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", output, re.M))
        require(ids and (signers is None or signers == ids), "Missing or mixed signing identities")
        signers = ids
        run("zipalign", "-c", "-P", "16", "4")
    require(base and "config.arm64_v8a" in splits, "Expected the base and ARM64 packages")
    print(f"{code} ({base[0]}), minimum API {base[1]}, verified: {', '.join(sorted(splits))}")
    return code, base[0], base[1], signers, splits


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tools", type=Path, required=True)
    for key in ("--old", "--new"):
        parser.add_argument(key, type=Path, nargs="+", required=True)
    args = parser.parse_args()
    old = inspect_set(args.tools, args.old)
    new = inspect_set(args.tools, args.new)
    require(new[0] > old[0], "The new version code must be higher")
    require(new[1] != old[1], "Version labels would be indistinguishable in support")
    require(new[2] <= old[2], "A higher minimum SDK could leave existing devices behind")
    require(new[3] == old[3], "Signing identity changed. Check Play key lineage and distribution channel")
    require(new[4] == old[4], "Split set changed. Check bundle targeting for the same device")
    print("PASS: package, signing identity, version, minimum SDK, split names and 16 KiB ZIP alignment")


if __name__ == "__main__":
    main()
