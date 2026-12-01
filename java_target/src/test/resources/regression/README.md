# Regression cases

Recorded input/output cases for the three migrated objects, run by
`src/test/java/.../regression/RegressionCasesTest.java` as part of `./mvnw verify`
(`make regression` runs only these). The expected outputs were recorded from the Python
reference implementation, which the Java services matched with zero diffs before it was removed.

| Path | Role |
|---|---|
| `cases/<object>.json` | Cases for one object (`object`, `cases[].id`, `cases[].input`) |
| `expected/<object>/<case_id>.json` | Normalised expected output per case |
| `config.json` | Pinned "today" (fixed `Clock` at 12:00 UTC) |

After an intentional behaviour change, rewrite the expected files with
`./mvnw test -Dtest=RegressionCasesTest -Dregression.update=true` and review the diff.

## What each object runs

| Object | Java |
|---|---|
| `inventory_report` | `InventoryReportService.generateInventoryReport(rows, filters)` |
| `vendor_lookup` | `VendorLookupService.lookupVendor(request, vendor, purchase_orders)`; `VendorNotFoundException` is recorded as `{"error": {"type": "vendor_not_found", "message": ...}}` |
| `order_sync` | `OrderSyncService.parseIdocToOrder` per message, then `processOrderBatch` |

## Normalisation rules

Only legitimately non-deterministic values are normalised; anything else must match exactly,
including JSON types (`1` is not `1.0`, `"1"` is not `1`).

| Rule | Reason |
|---|---|
| "today" is pinned to `config.json` `today` | Stale-receipt age and the default `date_from` (today - 365) depend on the run date |
| `generated_at` becomes `<generated_at>` if it is a timezone-aware ISO-8601 timestamp | Wall-clock time of the run |
| `order_number` becomes `<order_number:10 digits>` if it is exactly 10 digits | Simulated VBELN is random; only the format is checked |
| `BigDecimal` is written as a plain string without trailing zeros (`10.50` → `"10.5"`) | Decimals compare by value, not scale |

A value that fails its format check is left unchanged, so the comparison reports it.
