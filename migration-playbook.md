# SAP ABAP → Java/React Migration Playbook

> **Purpose**: Reusable playbook for Devin to migrate custom ABAP objects to Java 21 / Spring Boot
> services with React frontends. Designed for batch execution across hundreds of custom objects.

---

## Scope

This playbook covers migration of **code-based** SAP customizations:

| Source (SAP)                | Target (Java backend + React frontend)                       | Pattern     |
|-----------------------------|--------------------------------------------------------------|-------------|
| Custom ALV reports (Z*)     | Spring REST endpoint + React page with a data grid           | Report      |
| RFC function modules        | Spring `@RestController` endpoint (+ React page if user-facing) | Interface |
| IDoc processing functions   | Validated Java records + REST endpoint (or queue consumer)   | Interface   |
| Custom BAdI implementations | Spring service / strategy bean                               | Enhancement |
| SAPscript / Smart Forms     | PDF generation service (e.g. OpenPDF, JasperReports)         | Report      |

**Out of scope** (requires SAP functional consultants):
- IMG configuration / customizing
- Pricing procedures
- Output determination
- Workflow rules
- Authorization role design

---

## Pre-Migration Checklist

Before starting migration of any ABAP object (details in [pre-migration-checklist.md](pre-migration-checklist.md)):

- [ ] Source ABAP code is exported and accessible
- [ ] Business owner has confirmed the object is still in use
- [ ] Target architecture is defined (Java 21 / Spring Boot service, React page, REST contract, database, deployment)
- [ ] Data dictionary dependencies are mapped (which SAP tables are read/written)
- [ ] Test data is available (sample inputs and expected outputs)
- [ ] Acceptance criteria defined (functional equivalence tests)

---

## Migration Steps

### Step 1: Analyze the ABAP Source

Read the ABAP program and identify:

1. **Input parameters**: Selection screen fields, function module imports, IDoc segments
2. **Data sources**: SAP tables accessed (MARA, EKKO, VBAK, etc.) and their joins
3. **Business logic**: Calculations, validations, status determinations, conditional flows
4. **Output format**: ALV grid, RFC exports, IDoc status, file output
5. **Dependencies**: Called function modules, BAPIs, includes, macros
6. **Error handling**: SY-SUBRC checks, exception handling, message types

Document these in a structured format before writing any Java or React code.

### Step 2: Design the Java/React Target

Map each ABAP component to its Java (and, for user-facing screens, React) equivalent, and write the
endpoint into the REST contract (`api/openapi.yaml`) first:

| ABAP Concept            | Java / React Equivalent                                         |
|-------------------------|-----------------------------------------------------------------|
| Selection screen        | `@RequestParam` / `@RequestBody` record; React filter form      |
| TYPE definition         | Java `record` (Jackson snake_case, Bean Validation annotations) |
| INTERNAL TABLE          | `List<Record>`                                                  |
| FIELD-SYMBOL            | Loop variable / stream element                                  |
| SELECT ... INTO TABLE   | Repository method (Spring Data JPA / JDBC)                      |
| AUTHORITY-CHECK         | Authorization component / Spring Security (JWT claims)          |
| SY-SUBRC check          | `Optional` / exception                                          |
| MESSAGE TYPE 'E'        | Domain exception → `@RestControllerAdvice` → HTTP 4xx body      |
| RAISE exception         | `throw new VendorNotFoundException(...)`                        |
| ALV display             | JSON response + React data grid (MUI Data Grid)                 |
| RFC interface           | `@RestController` endpoint                                      |
| IDoc processing         | REST endpoint or message queue consumer over validated records  |
| BAPI call               | Gateway interface to the target system                          |
| sy-datum                | Injected `java.time.Clock`                                      |
| COMMIT WORK             | `@Transactional` commit                                         |
| ROLLBACK WORK           | Exception inside `@Transactional` → rollback                    |

### Step 3: Create Data Models

For each ABAP TYPE definition or structure, create a Java record:

```java
/**
 * Single inventory line item — maps to ABAP ty_inventory structure.
 *
 * @param materialNumber material number (MATNR)
 * @param description    material description (MAKTX)
 * @param availableStock unrestricted stock (LABST)
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InventoryItem(
        String materialNumber,
        String description,
        BigDecimal availableStock,
        StockStatus stockStatus,
        LocalDate lastReceiptDate) {
}
```

**Rules**:
- One record per ABAP structure/table type, in the object's `model/` package
- Javadoc `@param` tags map each component to its SAP field name
- Use `BigDecimal` for quantities/amounts, `LocalDate` for DATS, enums for fixed value sets
- Validate inputs with Bean Validation (`@NotNull`, `@Min`, `@Max`) on request records
- Reference the source ABAP type name in the Javadoc
- Generate the TypeScript types for the frontend from `api/openapi.yaml` (`npm run generate:api`)

### Step 4: Implement Business Logic

Translate ABAP FORMs/methods to methods on a Spring `@Service`:

- Each ABAP `FORM` or method → one Java method
- Preserve the same name (converted to camelCase, e.g. `calculate_stock_status` → `calculateStockStatus`)
- Add comments mapping to ABAP logic for traceability
- Keep the same control flow structure where possible
- Inject a `Clock` instead of reading the current date, so date logic is testable

**Critical**: Do NOT "improve" the business logic during migration.
The goal is **functional equivalence**, not optimization.
Optimizations come in a separate phase after migration is validated.

### Step 5: Expose the Endpoint and Build the UI

- Add a `@RestController` in the object's `web/` package that matches the OpenAPI contract
- Map the object's exceptions to HTTP status codes and an error body with a `@RestControllerAdvice`
- Build the React page for user-facing objects: the selection screen becomes a form or filter panel,
  the ALV grid becomes a data grid, and backend error messages are shown inline

### Step 6: Write Equivalence Tests

For each migrated method, write JUnit 5 tests that verify:

1. **Happy path**: Same input → same output as ABAP
2. **Edge cases**: Empty tables, zero values, null/initial fields
3. **Boundary conditions**: Threshold values (e.g., stock = reorder point exactly)
4. **Error cases**: Invalid input → same error behavior as ABAP

Add `@WebMvcTest` controller tests for each endpoint, recorded input/output regression cases for the
object, React Testing Library tests for the page, and a Playwright test for the main user flow.

Test naming convention:
```java
@Test
@DisplayName("ABAP: stock < reorder point → red")
void calculateStockStatus_belowReorderPoint_isRed() { ... }
```

### Step 7: Validate and Review

- [ ] All tests pass (`make test`, `make e2e`)
- [ ] Every ABAP FORM/method has a corresponding Java method
- [ ] Every ABAP TYPE has a corresponding Java record
- [ ] Business logic matches 1:1 (no accidental "improvements")
- [ ] Error handling covers all ABAP SY-SUBRC / MESSAGE / RAISE paths
- [ ] Comments reference original ABAP code for traceability

---

## Migration Patterns by Object Type

### Pattern A: ALV Report → Spring REST + React Grid

```
ABAP Flow:                      Java / React Flow:
─────────────                   ──────────────────
Selection Screen  ─────────►    React filter panel → GET query params
    │                               │  (@RequestParam → filters record)
    ▼                               ▼
SELECT from DB    ─────────►    Repository / JPA query
    │                               │
    ▼                               ▼
LOOP + Calculate  ─────────►    Service method over List<Record> (streams)
    │                               │
    ▼                               ▼
Filter + Sort     ─────────►    stream().filter() + Comparator
    │                               │
    ▼                               ▼
ALV Display       ─────────►    JSON response → React data grid + summary cards
```

### Pattern B: RFC Function → REST Controller

```
ABAP Flow:                      Java Flow:
─────────────                   ──────────
IMPORTING params  ─────────►    @RequestBody record (Bean Validation)
    │                               │
    ▼                               ▼
AUTHORITY-CHECK   ─────────►    Authorization component / Spring Security
    │                               │
    ▼                               ▼
SELECT data       ─────────►    Repository query
    │                               │
    ▼                               ▼
Process + calc    ─────────►    @Service method
    │                               │
    ▼                               ▼
EXPORTING params  ─────────►    Response record → JSON body
    │                               │
    ▼                               ▼
RAISE exception   ─────────►    Domain exception → @RestControllerAdvice → 4xx
```

### Pattern C: IDoc Processing → Validated Records + Endpoint

```
ABAP Flow:                      Java Flow:
─────────────                   ──────────
IDoc Control rec  ─────────►    Message envelope record (ID, type, sender)
    │                               │
    ▼                               ▼
Parse segments    ─────────►    JSON → typed records
(E1EDK01, etc.)                 (@Valid header, partner and item records)
    │                               │
    ▼                               ▼
Validate data     ─────────►    validateOrder() service method
    │                               │
    ▼                               ▼
Map to BAPI       ─────────►    Map to target system payload
    │                               │
    ▼                               ▼
BAPI call         ─────────►    Gateway interface call
    │                               │
    ▼                               ▼
COMMIT/ROLLBACK   ─────────►    @Transactional commit/rollback
    │                               │
    ▼                               ▼
IDoc status       ─────────►    Result record returned by POST endpoint
                                (React page shows per-order results)
```

---

## Common ABAP → Java Translations

### Internal Table Operations → `List<Record>` and Streams

```abap
" ABAP
LOOP AT lt_data INTO ls_data WHERE status = 'A'.
  ls_data-amount = ls_data-quantity * ls_data-price.
  MODIFY lt_data FROM ls_data.
ENDLOOP.
```

```java
// Java: records are immutable, so map to a new list instead of MODIFY
List<LineItem> updated = data.stream()
        .map(item -> "A".equals(item.status())
                ? item.withAmount(item.quantity().multiply(item.price()))
                : item)
        .toList();
```

### SELECT with JOIN → Repository / JPA

```abap
" ABAP
SELECT a~matnr b~maktx a~mtart
  INTO TABLE lt_materials
  FROM mara AS a
  INNER JOIN makt AS b ON b~matnr = a~matnr AND b~spras = sy-langu
  WHERE a~mtart IN s_mtart.
```

```java
// Java (Spring Data JPA)
public record MaterialRow(String number, String description, String type) {}

public interface MaterialRepository extends JpaRepository<Material, String> {

    @Query("""
            select new com.acmeretail.MaterialRow(m.number, t.description, m.type)
            from Material m
            join MaterialText t on t.material = m.number and t.language = :language
            where m.type in :types
            """)
    List<MaterialRow> findMaterials(@Param("language") String language,
                                    @Param("types") Collection<String> types);
}
```

### Error Handling: SY-SUBRC / RAISE → Exceptions + `@ControllerAdvice`

```abap
" ABAP
SELECT SINGLE * FROM lfa1 INTO ls_lfa1 WHERE lifnr = iv_lifnr.
IF sy-subrc <> 0.
  RAISE vendor_not_found.
ENDIF.
```

```java
// Java: service throws a domain exception ...
Vendor vendor = vendorRepository.findById(vendorNumber)
        .orElseThrow(() -> new VendorNotFoundException(vendorNumber));

// ... and a controller advice maps it to an HTTP status and error body
@RestControllerAdvice(assignableTypes = VendorLookupController.class)
public class VendorLookupExceptionHandler {

    @ExceptionHandler(VendorNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse vendorNotFound(VendorNotFoundException e) {
        return new ErrorResponse(1, e.getMessage());
    }
}
```

BAPI calls with commit/rollback:

```abap
" ABAP
CALL FUNCTION 'BAPI_SALESORDER_CREATEFROMDAT2'
  EXPORTING ...
  IMPORTING salesdocument = lv_vbeln
  TABLES return = lt_return.

LOOP AT lt_return INTO ls_ret WHERE type CA 'EA'.
  lv_has_error = abap_true.
ENDLOOP.

IF lv_has_error = abap_true.
  CALL FUNCTION 'BAPI_TRANSACTION_ROLLBACK'.
ELSE.
  CALL FUNCTION 'BAPI_TRANSACTION_COMMIT' EXPORTING wait = 'X'.
ENDIF.
```

```java
// Java: OrderCreationException thrown inside the transaction rolls it back
@Transactional(rollbackFor = OrderCreationException.class)
public String createOrder(OrderHeader order) throws OrderCreationException {
    return gateway.createSalesOrder(order);
}

// Caller turns the outcome into the IDoc status equivalent (53 = created, 51 = failed)
try {
    String orderNumber = orderService.createOrder(order);
    return OrderSyncResult.created(order, orderNumber);
} catch (OrderCreationException e) {
    return OrderSyncResult.failed(order, List.of(e.getMessage()));
}
```

---

## Quality Checklist

Before marking any migrated object as complete:

- [ ] All tests pass: JUnit (`./mvnw verify`), React lint + Vitest + build, Playwright e2e
- [ ] Code follows project style (Java records, constructor injection, Javadoc; strict TypeScript, ESLint clean)
- [ ] No ABAP-isms in Java (e.g., SY-SUBRC-style return codes, INITIAL checks, global state)
- [ ] Request records validate input (Bean Validation) and the OpenAPI contract matches the controller
- [ ] Generated frontend API types are up to date with `api/openapi.yaml`
- [ ] Error responses are clear and actionable, and the React page shows them
- [ ] Logging captures key business events
- [ ] Migration comments reference original ABAP line/form names
- [ ] No hardcoded values that should be configurable (`application.properties`)
- [ ] Performance is acceptable for expected data volumes
