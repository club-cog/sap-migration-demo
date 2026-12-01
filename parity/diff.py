"""Compare the Python and Java parity outputs; exit 1 on any difference.

Usage: python parity/diff.py [--python parity/out/python] [--java parity/out/java]
"""

import argparse
import json
import os
import sys
from pathlib import Path

PARITY_DIR = Path(__file__).resolve().parent
MAX_DIFFS_PER_CASE = 20


def json_diff(left, right, path="$"):
    """Type-strict structural comparison (so True != 1 and "1" != 1)."""
    if type(left) is not type(right):
        return [f"{path}: python={json.dumps(left)} java={json.dumps(right)}"]
    if isinstance(left, dict):
        diffs = []
        for key in sorted(left.keys() | right.keys()):
            if key not in right:
                diffs.append(f"{path}.{key}: only in python")
            elif key not in left:
                diffs.append(f"{path}.{key}: only in java")
            else:
                diffs.extend(json_diff(left[key], right[key], f"{path}.{key}"))
        return diffs
    if isinstance(left, list):
        diffs = []
        if len(left) != len(right):
            diffs.append(f"{path}: length python={len(left)} java={len(right)}")
        for i, (a, b) in enumerate(zip(left, right)):
            diffs.extend(json_diff(a, b, f"{path}[{i}]"))
        return diffs
    if left != right:
        return [f"{path}: python={json.dumps(left)} java={json.dumps(right)}"]
    return []


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cases", type=Path, default=PARITY_DIR / "cases")
    parser.add_argument("--python", type=Path, default=PARITY_DIR / "out" / "python")
    parser.add_argument("--java", type=Path, default=PARITY_DIR / "out" / "java")
    args = parser.parse_args()

    rows = []
    failures = 0
    for case_file in sorted(args.cases.glob("*.json")):
        suite = json.loads(case_file.read_text())
        obj = suite["object"]
        case_ids = [case["id"] for case in suite["cases"]]
        diffing = 0
        for case_id in case_ids:
            outputs = {}
            for side, root in (("python", args.python), ("java", args.java)):
                path = root / obj / f"{case_id}.json"
                outputs[side] = json.loads(path.read_text()) if path.exists() else None
            if None in outputs.values():
                missing = [side for side, out in outputs.items() if out is None]
                diffs = [f"missing output from {', '.join(missing)}"]
            else:
                diffs = json_diff(outputs["python"], outputs["java"])
            if diffs:
                diffing += 1
                print(f"DIFF {obj}/{case_id}")
                for line in diffs[:MAX_DIFFS_PER_CASE]:
                    print(f"  {line}")
                if len(diffs) > MAX_DIFFS_PER_CASE:
                    print(f"  ... {len(diffs) - MAX_DIFFS_PER_CASE} more")
        for side, root in (("python", args.python), ("java", args.java)):
            extra = {p.stem for p in (root / obj).glob("*.json")} - set(case_ids)
            for case_id in sorted(extra):
                print(f"STALE {side} output {obj}/{case_id}.json has no case")
                diffing += 1
        rows.append((obj, len(case_ids), diffing))
        failures += diffing

    total = sum(count for _, count, _ in rows)
    lines = ["| Object | Cases | Diffs |", "|---|---:|---:|"]
    lines += [f"| {obj} | {count} | {diffs} |" for obj, count, diffs in rows]
    lines.append(f"| **Total** | **{total}** | **{failures}** |")
    print("\n".join(lines))

    if total == 0:
        print("No parity cases found")
        failures = 1
    print("PARITY OK: zero diffs" if failures == 0 else f"PARITY FAILED: {failures} differing case(s)")

    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as fh:
            fh.write("## Python vs Java parity\n\n" + "\n".join(lines) + "\n")
    return 0 if failures == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
