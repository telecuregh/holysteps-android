#!/usr/bin/env python3
"""
Publish the pregnancy tracker's week-by-week baby pictures.

Usage:  python3 tools/publish_baby_art.py <source folder> <holysteps-voice/baby-art>

The source folder has one subfolder per skin tone: light/, medium/ and dark/. In each, weekNN.png is the front
view (angle 000) and weekNN_AAA.png a turning view (AAA = 000, 045, 090, 135, 180, 225, 270, 315).
PNG, JPG or WebP. Each picture keeps its shape, is resized to 640 pixels wide, saved as WebP named by
its content hash, and listed in index.json, which the
app reads from https://holysteps.org/baby-art/index.json. Old files are left in place so
phones still holding the previous index keep working; they stop being used once the new index loads.
Needs Pillow (pip install pillow).
"""
import hashlib, io, json, re, sys, time
from pathlib import Path
from PIL import Image

NAME = re.compile(r"^week(0?[4-9]|[1-3][0-9]|40)(?:_(000|045|090|135|180|225|270|315))?\.(png|jpe?g|webp)$", re.I)
WIDTH = 640
TONES = ("light", "medium", "dark")

def main(src: Path, out: Path) -> int:
    out.mkdir(parents=True, exist_ok=True)
    tones = {}
    for tone in TONES:
        d = src / tone
        if d.is_dir():
            tones[tone] = publish_tone(d, out, tone)
    if not tones:
        print("No light/, medium/ or dark/ folder found in", src); return 1
    index = {"version": time.strftime("%Y%m%d%H%M%S", time.gmtime()), "tones": tones}
    tmp = out / "index.json.tmp"
    tmp.write_text(json.dumps(index, indent=1))
    tmp.replace(out / "index.json")
    return 0

def publish_tone(src: Path, out: Path, tone: str) -> dict:
    weeks: dict[str, list] = {}
    skipped = []
    for f in sorted(src.iterdir()):
        m = NAME.match(f.name)
        if not m:
            if f.is_file(): skipped.append(f.name)
            continue
        week, angle = int(m.group(1)), int(m.group(2) or 0)
        with Image.open(f) as im:
            im = im.convert("RGB")
            w, h = im.size
            if w > WIDTH:
                im = im.resize((WIDTH, round(h * WIDTH / w)), Image.LANCZOS)
            buf = io.BytesIO()
            im.save(buf, "WEBP", quality=82, method=6)
        data = buf.getvalue()
        sha = hashlib.sha256(data).hexdigest()
        name = f"week{week:02d}_{tone}_{angle:03d}.{sha[:12]}.webp"
        (out / name).write_bytes(data)
        frames = weeks.setdefault(str(week), [])
        if any(x["angle"] == angle for x in frames):
            print(f"! {tone}: duplicate angle {angle:03d} for week {week}: {f.name} ignored"); continue
        frames.append({"angle": angle, "file": name, "bytes": len(data), "sha256": sha})
    for v in weeks.values(): v.sort(key=lambda x: x["angle"])
    missing = [w for w in range(4, 41) if str(w) not in weeks]
    print(f"{tone}: {sum(len(v) for v in weeks.values())} pictures for {len(weeks)} weeks.")
    if missing: print(f"{tone}: weeks with no picture yet (shown as coming soon):", ", ".join(map(str, missing)))
    partial = [w for w, v in weeks.items() if 1 < len(v) < 8]
    if partial: print(f"{tone}: weeks with only some angles:", ", ".join(partial))
    if skipped: print(f"{tone}: skipped (name not recognised):", ", ".join(skipped))
    return dict(sorted(weeks.items(), key=lambda kv: int(kv[0])))

if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__); sys.exit(2)
    sys.exit(main(Path(sys.argv[1]), Path(sys.argv[2])))
