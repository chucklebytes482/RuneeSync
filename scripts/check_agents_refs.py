#!/usr/bin/env python3
"""Pastikan setiap path yang dirujuk di AGENTS.md benar-benar ada di repo.

Path dikenali dari teks dalam backtick yang mengandung '/' dan tidak berisi spasi
atau URL. Path dicari relatif terhadap root repo. Gagal (exit 1) bila ada yang hilang.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
AGENTS = os.path.join(ROOT, "AGENTS.md")
BACKTICK = re.compile(r"`([^`\n]+)`")


def referenced_paths(text):
    for match in BACKTICK.finditer(text):
        token = match.group(1).strip()
        if "/" not in token or " " in token or "://" in token:
            continue
        yield token.rstrip("/")


def main():
    if not os.path.isfile(AGENTS):
        print("::error::AGENTS.md tidak ditemukan", file=sys.stderr)
        return 1
    with open(AGENTS, encoding="utf-8") as f:
        text = f.read()

    paths = sorted(set(referenced_paths(text)))
    missing = [p for p in paths if not os.path.exists(os.path.join(ROOT, p))]

    for p in paths:
        status = "MISSING" if p in missing else "ok"
        print(f"{status:8} {p}")
    if missing:
        for p in missing:
            print(f"::error file=AGENTS.md::Path dirujuk di AGENTS.md tetapi tidak ada: {p}")
        return 1
    print(f"Semua {len(paths)} path di AGENTS.md ada.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
