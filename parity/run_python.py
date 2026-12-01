"""Run the parity cases against python_target and write normalised JSON.

Usage: python parity/run_python.py [--out parity/out/python]
Writes <out>/<object>/<case_id>.json for every case in parity/cases/*.json.
"""

import argparse
import json
import logging
import re
import sys
from contextlib import ExitStack
from datetime import date, datetime
from decimal import Decimal
from enum import Enum
from pathlib import Path
from unittest import mock

from pydantic import BaseModel

PARITY_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(PARITY_DIR.parent))

from python_target.inventory_report import service as inventory_service  # noqa: E402
from python_target.inventory_report.models import InventoryFilters  # noqa: E402
from python_target.order_sync import service as order_sync_service  # noqa: E402
from python_target.order_sync.models import InboundOrderMessage  # noqa: E402
from python_target.vendor_lookup import service as vendor_service  # noqa: E402
from python_target.vendor_lookup.models import VendorLookupRequest  # noqa: E402

ORDER_NUMBER = re.compile(r"^[0-9]{10}$")
GENERATED_AT_PLACEHOLDER = "<generated_at>"
ORDER_NUMBER_PLACEHOLDER = "<order_number:10 digits>"


def canonical_decimal(value: Decimal) -> str:
    """Decimals compare by value: plain notation, no trailing zeros, no negative zero."""
    if not value.is_finite():
        return str(value)
    text = format(value, "f")
    if "." in text:
        text = text.rstrip("0").rstrip(".")
    return "0" if text in ("", "-0") else text


def normalise(value, key=None):
    if isinstance(value, BaseModel):
        value = value.model_dump(mode="python")
    if isinstance(value, dict):
        return {k: normalise(v, k) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [normalise(v) for v in value]
    if isinstance(value, Enum):
        return value.value
    if isinstance(value, Decimal):
        return canonical_decimal(value)
    if isinstance(value, datetime):
        if key == "generated_at" and value.tzinfo is not None:
            return GENERATED_AT_PLACEHOLDER
        return value.isoformat()
    if isinstance(value, date):
        return value.isoformat()
    if key == "order_number" and isinstance(value, str) and ORDER_NUMBER.match(value):
        return ORDER_NUMBER_PLACEHOLDER
    return value


def run_inventory_report(case_input: dict):
    filters = InventoryFilters(**case_input["filters"])
    return inventory_service.generate_inventory_report(case_input["rows"], filters)


def run_vendor_lookup(case_input: dict):
    request = VendorLookupRequest(**case_input["request"])
    try:
        response = vendor_service.lookup_vendor(
            request, case_input["vendor"], case_input["purchase_orders"]
        )
    except vendor_service.VendorNotFoundError as exc:
        return {"error": {"type": "vendor_not_found", "message": str(exc)}}
    return {"response": response}


def run_order_sync(case_input: dict):
    messages = [
        InboundOrderMessage(
            message_id=m["message_id"],
            sender_system=m.get("sender_system"),
            order=order_sync_service.parse_idoc_to_order(m["segments"]),
        )
        for m in case_input["messages"]
    ]
    return {"messages": messages, "batch": order_sync_service.process_order_batch(messages)}


RUNNERS = {
    "inventory_report": run_inventory_report,
    "vendor_lookup": run_vendor_lookup,
    "order_sync": run_order_sync,
}


def pinned_date_class(today: date) -> type:
    class PinnedDate(date):
        @classmethod
        def today(cls):
            return today

    return PinnedDate


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cases", type=Path, default=PARITY_DIR / "cases")
    parser.add_argument("--config", type=Path, default=PARITY_DIR / "config.json")
    parser.add_argument("--out", type=Path, default=PARITY_DIR / "out" / "python")
    args = parser.parse_args()

    logging.getLogger(order_sync_service.__name__).setLevel(logging.ERROR)

    today = date.fromisoformat(json.loads(args.config.read_text())["today"])
    pinned = pinned_date_class(today)

    total = 0
    with ExitStack() as stack:
        # "today" (date.today()) is pinned in every service that reads it.
        for module in (inventory_service, vendor_service):
            stack.enter_context(mock.patch.object(module, "date", pinned))

        for case_file in sorted(args.cases.glob("*.json")):
            suite = json.loads(case_file.read_text())
            obj = suite["object"]
            out_dir = args.out / obj
            out_dir.mkdir(parents=True, exist_ok=True)
            for case in suite["cases"]:
                result = normalise(RUNNERS[obj](case["input"]))
                (out_dir / f"{case['id']}.json").write_text(
                    json.dumps(result, indent=2, sort_keys=True) + "\n"
                )
            print(f"{obj}: {len(suite['cases'])} cases")
            total += len(suite["cases"])
    print(f"python: {total} cases written to {args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
