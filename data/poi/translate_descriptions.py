#!/usr/bin/env python3
"""Translate unique English POI descriptions into a Chinese cache."""
from __future__ import annotations
import argparse, json, re, time, urllib.parse, urllib.request
from pathlib import Path

CJK = re.compile(r"[\u4e00-\u9fff]")
CJK_SPACE = re.compile(r"(?<=[\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff])")

def translate_batch(lines: list[str]) -> list[str]:
    joined = "\n".join(lines)
    url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=zh-CN&dt=t&q=" + urllib.parse.quote(joined)
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        data = json.loads(r.read().decode("utf-8"))
    result = "".join(seg[0] for seg in data[0]).split("\n")
    if len(result) != len(lines):
        result = []
        for line in lines:
            one = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=zh-CN&dt=t&q=" + urllib.parse.quote(line)
            req = urllib.request.Request(one, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=30) as r:
                data = json.loads(r.read().decode("utf-8"))
            result.append("".join(seg[0] for seg in data[0]))
            time.sleep(0.15)
    return result

def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("pois", type=Path)
    ap.add_argument("output", type=Path)
    args = ap.parse_args()
    pois = json.loads(args.pois.read_text(encoding="utf-8")).get("pois", [])
    unique = sorted({p.get("description") for p in pois if p.get("description") and not CJK.search(p["description"])})
    existing = {}
    if args.output.is_file():
        existing = json.loads(args.output.read_text(encoding="utf-8"))
    pending = [text for text in unique if text not in existing]
    for start in range(0, len(pending), 40):
        batch = pending[start:start + 40]
        for attempt in range(5):
            try:
                translated = translate_batch(batch)
                break
            except Exception as error:
                print("retry", start, error, flush=True)
                time.sleep(5 * (attempt + 1))
        else:
            raise RuntimeError("description translation failed")
        for source, zh in zip(batch, translated):
            existing[source] = CJK_SPACE.sub("", zh.strip())
        args.output.write_text(json.dumps(existing, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"translated {min(start + len(batch), len(pending))}/{len(pending)}", flush=True)
        time.sleep(0.25)
    print(f"wrote {len(existing)} descriptions to {args.output}")

if __name__ == "__main__":
    main()
