# Python-vs-Java parity harness

Proves the Java services (`java_target/`) return what the Python services (`python_target/`)
return for the same inputs, before the Python code is removed.

| File | Role |
|---|---|
| `cases/*.json` | Shared cases, one file per migrated object (`object`, `cases[].id`, `cases[].input`) |
| `config.json` | Pinned "today" used by both sides |
| `run_python.py` | Calls the `python_target` service functions directly; writes `out/python/<object>/<case_id>.json` |
| `java_target/src/test/java/.../parity/ParityHarnessTest.java` | JUnit parameterised test calling the Java services; writes `out/java/<object>/<case_id>.json` (default `java_target/target/parity/java`, override with `-Dparity.out`) |
| `diff.py` | Type-strict comparison of both trees; exits 1 on any difference, missing or stale output |

Run locally with `make parity PYTHON=python3.12`; CI runs it as the `Python vs Java parity` job.

## What each object runs

| Object | Python | Java |
|---|---|---|
| `inventory_report` | `generate_inventory_report(rows, InventoryFilters(**filters))` | `InventoryReportService.generateInventoryReport` |
| `vendor_lookup` | `lookup_vendor(VendorLookupRequest(**request), vendor, purchase_orders)` | `VendorLookupService.lookupVendor` |
| `order_sync` | `parse_idoc_to_order` per message, then `process_order_batch` | `OrderSyncService.parseIdocToOrder` / `processOrderBatch` |

`VendorNotFoundError` / `VendorNotFoundException` are recorded as
`{"error": {"type": "vendor_not_found", "message": ...}}`.

## Normalisation rules

Only legitimately non-deterministic values are normalised; anything else must match exactly.

| Rule | Reason |
|---|---|
| "today" is pinned to `config.json` `today` (Python: `date` patched in the inventory and vendor services; Java: fixed `Clock` at 12:00 UTC) | Stale-receipt age and the default `date_from` (today - 365) depend on the run date |
| `generated_at` becomes `<generated_at>` if it is a timezone-aware ISO-8601 timestamp | Wall-clock time of the run |
| `order_number` becomes `<order_number:10 digits>` if it is exactly 10 digits | Simulated VBELN is random on both sides; only the format is comparable |
| Decimals are written as plain strings without trailing zeros (`10.50` and `10.5` both become `"10.5"`) | Decimals compare by value, not string form (Pydantic dumps `Decimal`, Jackson `BigDecimal` scale differs) |

A value that fails its format check is left unchanged, so the diff reports it.
Strings that embed decimals (e.g. `quantity must be positive (got 0.000)`) are compared as strings.
