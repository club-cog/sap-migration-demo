# SAP Legacy Migration Demo

> **Devin AI** migrating custom ABAP objects to a Java 21 / Spring Boot backend and a React frontend.
> All company names, data, and identifiers in this demo are fictional.

---

## What This Demo Shows

A mid-size retailer ("Acme Retail Corp") has **hundreds of custom SAP objects** accumulated over 15+ years. This demo walks through three representative migrations — the same patterns Devin executes at scale across an entire custom object inventory.

Each example includes:
1. The **original ABAP source code** (realistic, production-style)
2. The **migrated Java service** (Spring Boot 3 on Java 21, typed records, REST controller)
3. The **React page** that replaces the SAP GUI screen (ALV grid, RFC lookup, IDoc monitor)
4. **Unit, regression and end-to-end tests** proving functional equivalence
5. **Inline migration comments** mapping Java back to ABAP for traceability

---

## Demo Structure

```
sap-migration-demo/
├── README.md                           ← You are here
├── migration-playbook.md               ← Reusable ABAP → Java/React migration playbook
├── pre-migration-checklist.md          ← Prerequisites to confirm before migrating an object
├── Makefile                            ← make dev / make test / make e2e / make regression
├── scripts/dev.sh                      ← Starts backend + frontend for `make dev`
├── .github/workflows/ci.yml            ← CI: Java build, React build, Playwright e2e
│
├── abap_source/                        ← Original ABAP programs
│   ├── z_inventory_report.abap         ← Custom ALV inventory report
│   ├── z_rfc_vendor_lookup.abap        ← RFC function module
│   └── z_idoc_order_sync.abap          ← IDoc processing function
│
├── api/
│   └── openapi.yaml                    ← REST contract shared by backend and frontend
│
├── java_target/                        ← Migrated Spring Boot backend (Maven wrapper)
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/acmeretail/sapmigration/
│       │   ├── inventoryreport/        ← model/ (records from ABAP TYPEs), service/ (FORMs), web/ (controller)
│       │   ├── vendorlookup/           ← model/, service/, web/ (controller + @RestControllerAdvice)
│       │   ├── ordersync/              ← model/, service/, web/ (controllers + @RestControllerAdvice)
│       │   ├── repository/             ← DemoDataRepository (stands in for the SAP table SELECTs)
│       │   └── web/HealthController.java
│       ├── main/resources/demo-data/   ← JSON fixtures served by the demo repository
│       └── test/                       ← JUnit 5 service/controller tests + recorded regression cases
│
└── react_frontend/                     ← Vite + React 18 + TypeScript + MUI
    ├── src/
    │   ├── pages/InventoryPage.tsx     ← /inventory  (replaces the ALV report)
    │   ├── pages/VendorsPage.tsx       ← /vendors    (replaces the RFC caller)
    │   ├── pages/OrdersPage.tsx        ← /orders     (replaces IDoc processing/monitoring)
    │   ├── api/                        ← Typed client generated from api/openapi.yaml
    │   └── components/                 ← Shared layout, query states
    └── e2e/                            ← Playwright tests against the real Java backend
```

---

## The Three Migrations

### 1. Inventory Report — ALV Report → Spring REST endpoint + React grid

| | ABAP (Before) | Java service (After) | React page (After) |
|---|---|---|---|
| **Source** | `Z_INVENTORY_REPORT` | `inventoryreport/service/InventoryReportService.java` | `pages/InventoryPage.tsx` (`/inventory`) |
| **Pattern** | Selection screen → SELECT → calculate → ALV grid | Query params → repository → compute → JSON (`GET /api/inventory-report`) | Filter panel → summary cards → MUI Data Grid |
| **Tables** | MARA, MAKT, MARC, MARD, MSEG, MKPF | `DemoDataRepository.findAllInventoryRows()` | — |
| **Key logic** | Traffic-light stock status (red/yellow/green) based on reorder point thresholds and stale receipt detection | Identical thresholds, `StockStatus` enum, same ALV sort (status, then plant) | Status cell colours and filters match the ALV traffic lights |
| **Lines** | ~280 ABAP | ~575 Java (models, service, controller) | ~400 TypeScript |

**What Devin did**: Translated the selection screen to `InventoryFilters` (a Java record bound from query parameters), replicated the traffic-light calculation with identical thresholds (stock ≤ 0 → red, stock < reorder → red, stock < 1.5× reorder → yellow, else green; stale receipts downgrade green to yellow), and replaced the ALV grid with a JSON response plus a React page whose grid, filters and summary cards mirror the original report — including an aggregated summary the original report didn't have.

### 2. Vendor Lookup — RFC Function Module → REST controller + React lookup page

| | ABAP (Before) | Java service (After) | React page (After) |
|---|---|---|---|
| **Source** | `Z_RFC_VENDOR_LOOKUP` | `vendorlookup/service/VendorLookupService.java` | `pages/VendorsPage.tsx` (`/vendors`) |
| **Pattern** | RFC import/export → SELECT → aggregate → return | Request record → repository → compute → JSON (`POST /api/vendors/lookup`) | Lookup form → vendor detail card → PO history table |
| **Tables** | LFA1, LFB1, ADR6, EKKO, EKPO | `DemoDataRepository.findVendor()` / `findPurchaseOrdersByVendor()` | — |
| **Key logic** | Vendor master + PO history with date filtering, quantity limiting, and value aggregation | Same logic, same sort order; `RAISE` → exceptions mapped by `@RestControllerAdvice` (404/403) | 403/404 shown inline with the backend's `return_message` |
| **Lines** | ~165 ABAP | ~495 Java | ~220 TypeScript |

**What Devin did**: Mapped the RFC IMPORTING/EXPORTING interface to `VendorLookupRequest`/`VendorLookupResponse` records with Bean Validation, converted AUTHORITY-CHECK to `CompanyCodeAuthorityCheck` throwing `AuthorizationException`, turned `RAISE vendor_not_found` into `VendorNotFoundException`, preserved the PO date filtering and `UP TO n ROWS` limit as a descending date sort + `subList`, and kept the same aggregate calculation (total PO value, open PO count).

### 3. Order Sync — IDoc Processing → validated records + REST endpoints + React order page

| | ABAP (Before) | Java service (After) | React page (After) |
|---|---|---|---|
| **Source** | `Z_IDOC_ORDER_SYNC` | `ordersync/service/OrderSyncService.java` | `pages/OrdersPage.tsx` (`/orders`) |
| **Pattern** | IDoc segments → parse → validate → BAPI call → status | JSON segments/messages → records → validate → gateway call → result (`POST /api/idocs/parse`, `POST /api/orders/sync`) | Segment parser tab + batch sync tab with per-order results |
| **Tables** | EDIDC, EDIDD, VBAK/VBAP (via BAPI) | `OrderCreationGateway` (simulated target system) | — |
| **Key logic** | Segment-by-segment IDoc parsing (E1EDK01, E1EDK03, E1EDKA1, E1EDP01, E1EDP19), BAPI mapping, commit/rollback | Same parsing and validation rules; status 51/53 → `OrderStatus` FAILED/CREATED | Shows created/failed counts and validation errors per order |
| **Lines** | ~385 ABAP | ~795 Java | ~420 TypeScript |

**What Devin did**: Replaced IDoc segment parsing (`CASE lv_segment / WHEN 'E1EDK01'`) with `OrderSyncService.parseIdocToOrder` producing typed `OrderHeader`/`OrderItem` records, translated the BAPI_SALESORDER_CREATEFROMDAT2 parameter mapping to an `OrderCreationGateway` interface, preserved the same validation rules (missing sold-to → error, no items → error), and mapped IDoc status records (51=error, 53=success) to `OrderSyncResult` objects returned by the batch endpoint and rendered by the React page.

---

## How to Run

From the repo root. Needs **JDK 21** and **Node 20+** (with npm). The Maven wrapper downloads Maven
on first use; `make` installs the frontend dependencies (`npm ci`) when needed.

```bash
make dev    # Java backend on :8080 + Vite dev server on :5173 (proxies /api); Ctrl-C stops both
make test   # Java ./mvnw verify, then React lint + test + build
```

With `make dev` running, open http://localhost:5173 (`/inventory`, `/vendors`, `/orders`), or call
the API directly, e.g. `curl http://localhost:8080/api/health` → `{"status":"UP"}`.

Other targets:

```bash
make backend      # Java backend only, on :8080
make regression   # Recorded regression cases only (also part of make test)
make e2e          # Playwright against the real backend and the built frontend
```

`make e2e` needs Playwright's Chromium once: `cd react_frontend && npx playwright install chromium`
(or point `PLAYWRIGHT_CHROMIUM_EXECUTABLE` at an existing Chrome/Chromium binary).
CI (`.github/workflows/ci.yml`) runs the Java build, the React build and the Playwright e2e suite on
every push.

### What the tests cover

`make test` runs:
- **Java (JUnit 5)**: service tests for every ABAP FORM (stock status thresholds and stale receipts,
  status filtering, vendor lookup with PO date filtering and limits, vendor-not-found and authority
  errors, all five IDoc segment types, every order validation rule, single and batch processing),
  controller tests for each endpoint, and the recorded regression cases in
  `java_target/src/test/resources/regression` (see its README)
- **React (Vitest + React Testing Library)**: page, component and API client tests, plus lint and a
  type-checked production build

### Java backend (`java_target/`)

Spring Boot 3 on Java 21, built with the committed Maven wrapper. One package per migrated object
(`inventoryreport`, `vendorlookup`, `ordersync`), each with `model/`, `service/` and `web/`.

```bash
cd java_target
./mvnw verify                 # build + tests
./mvnw spring-boot:run        # GET http://localhost:8080/api/health -> {"status":"UP"}
```

### React frontend (`react_frontend/`)

Vite + React 18 + TypeScript (strict), ESLint, Vitest + React Testing Library. The dev server
proxies `/api` to the Java backend on `localhost:8080`, so start the backend first.

```bash
cd react_frontend
npm ci
npm run lint && npm test && npm run build
npm run dev                   # http://localhost:5173 → /inventory, /vendors, /orders
npm run generate:api          # regenerate src/api/schema.d.ts after editing api/openapi.yaml
```

MUI for components, React Router for `/inventory`, `/vendors` and `/orders` under a shared layout
(`src/components/Layout.tsx`), and TanStack Query for data fetching. `src/api/client.ts` is a typed
fetch wrapper over the types generated from `api/openapi.yaml`; non-2xx responses throw `ApiError`
with the backend's `return_message`, which `ErrorState` in `src/components/QueryStates.tsx` displays.
CI fails if the generated types are out of date.

---

## The Migration Playbook

See [`migration-playbook.md`](migration-playbook.md) for the reusable playbook that drives these migrations, and [`pre-migration-checklist.md`](pre-migration-checklist.md) for what to confirm before starting. The playbook includes:

- **Pre-migration checklist** — what to gather before starting
- **Step-by-step migration process** — analyze → design → model → implement → build the UI → test → validate
- **Pattern templates** — ALV Report → Spring REST + React grid, RFC → REST controller, IDoc → validated records + endpoint
- **ABAP → Java translation reference** — internal tables, SELECT/JOIN, error handling
- **Quality checklist** — definition of "done" for each migrated object

This playbook is what Devin executes at scale. Define it once, run it across hundreds of objects in parallel.

---

## Key Takeaways for Prospects

### What Devin handles (the 80%)
- Translating ABAP business logic to Java, TypeScript, C#, or other modern stacks
- Creating typed data models from ABAP structure definitions
- Rebuilding SAP GUI screens (ALV grids, selection screens) as web pages
- Writing functional equivalence tests for every migrated object
- Mapping SAP interfaces (RFC, IDoc, BAPI) to modern equivalents (REST, events)
- Executing the same pattern across hundreds of objects in parallel

### What consultants handle (the 20%)
- Defining the target architecture
- Creating migration patterns/playbooks
- Migrating SAP configuration (IMG, pricing, workflows)
- Reviewing complex business logic that requires domain expertise
- Integration testing against SAP sandbox environments

### The economics
- SAP consultants: $200–300/hour for repetitive translation work
- Devin: parallelizes that translation across the full object inventory
- Typical efficiency gain: **6–12× over manual engineering**

---

## Presenter Notes

**Opening** (2 min): "Your SAP system has hundreds of custom objects — Z-programs, RFCs, IDocs. Each one needs to be migrated. That's a huge amount of repetitive translation work. Here's how Devin handles it."

**Walkthrough** (6 min): Run `make dev` beforehand. For each of the three objects, walk ABAP → Java → UI:
- **ABAP**: open the file in `abap_source/` — the TYPE definitions, FORMs, and selection screen / RFC interface / IDoc segments
- **Java**: open the matching package in `java_target/` — ABAP TYPEs → Java records (type safety preserved), FORMs → service methods (same thresholds, same flow), `RAISE` → exceptions handled by `@RestControllerAdvice`, and the inline comments tracing back to the ABAP
- **UI**: open the page at http://localhost:5173 — `/inventory` (the ALV grid with traffic lights), `/vendors` (try vendor `0000001000`, then an unknown number for the 404), `/orders` (parse the sample IDoc, then sync the sample batch)
- **Tests**: show `make test` and the regression cases — proving functional equivalence

**Scale story** (2 min): "These three objects took Devin about 15 minutes each. Your SAP system might have 500 of these. Devin runs them in parallel. Instead of a team of 10 consultants working for 6 months, you get the bulk translation done in weeks."

**Honest limitations** (1 min): "Devin doesn't replace your SAP consultants — it handles the translation labor so they can focus on the 20% that actually needs domain expertise: architecture decisions, configuration migration, and complex business process design."
