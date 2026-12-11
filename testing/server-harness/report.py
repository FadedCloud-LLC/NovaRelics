#!/usr/bin/env python3
"""Prints the real-server results (docs/audit/test-results/real-server/*/summary.json) as a Markdown table."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RESULTS = ROOT / "docs" / "audit" / "test-results" / "real-server"
COLUMNS = [
    ("enable", "Enable"),
    ("bundled-relics", "Relics"),
    ("reload-with-new-relics", "Reload"),
    ("NR-015 skull texture", "NR-015"),
    ("NR-023 server-provided SQLite", "NR-023"),
    ("NR-007 keep-item on death", "NR-007"),
    ("NR-006 anvil full repair", "NR-006"),
    ("log free of linkage errors and NovaRelics exceptions", "Log"),
    ("clean shutdown", "Stop"),
]


def key(target: str):
    platform, version = target.split("-", 1)
    return platform, [int(x) for x in version.split(".")]


def main() -> None:
    rows = []
    for f in RESULTS.glob("*/summary.json"):
        rows.append(json.loads(f.read_text(encoding="utf-8")))
    rows.sort(key=lambda r: key(r["target"]))
    head = ["Server", "Build", "Java", "Result"] + [c[1] for c in COLUMNS]
    print("| " + " | ".join(head) + " |")
    print("|" + "---|" * len(head))
    for r in rows:
        by = {s["name"]: s["status"] for s in r.get("scenarios", [])}
        cells = [r["target"].replace("-", " ", 1), r.get("serverJar", "").replace(".jar", ""),
                 str(r.get("java", "")), f"**{r['status']}**"]
        cells += [{"PASS": "pass", "FAIL": "**FAIL**", "SKIPPED": "skipped"}.get(by.get(n, ""), "-") for n, _ in COLUMNS]
        print("| " + " | ".join(cells) + " |")
    passed = sum(1 for r in rows if r["status"] == "PASS")
    print(f"\n{passed} of {len(rows)} servers passed.")


if __name__ == "__main__":
    main()
