# InsureFlow

A small insurance core system in **Core Java 17**, modelled on the three parts of a P&C insurance platform such as Guidewire InsuranceSuite:

| Module | Like Guidewire... | What it does |
|---|---|---|
| `PolicyService` | PolicyCenter | Quote, issue, cancel and expire Auto and Home policies |
| `BillingService` | BillingCenter | Split the premium into 1/2/4/12 instalments, take payments, find overdue invoices |
| `ClaimService` | ClaimCenter | First notice of loss, review, approve with deductible and coverage-limit rules, pay |

Data is stored either in memory or in a SQL database (H2) through plain **JDBC**.

## Run it

```bash
mvn test                 # 31 JUnit 5 tests
mvn -q compile exec:java # demo run
```

Every push runs the build and tests on GitHub Actions (`.github/workflows/ci.yml`).

## Design

```
App (demo)
 └─ services: PolicyService, BillingService, ClaimService   <- business rules
     └─ PolicyRepository (interface)                         <- storage contract
         ├─ InMemoryPolicyRepository                         <- fast, for unit tests
         └─ JdbcPolicyRepository  ->  schema.sql (H2/SQL)    <- real database
```

### OOP concepts used

- **Abstraction:** `Policy` is abstract. It defines the premium formula `base × risk factor` once, in a `final` method that subclasses cannot override.
- **Inheritance and polymorphism:** `AutoPolicy` and `HomePolicy` each supply their own `basePremium()` and `riskFactor()`. Services price any policy without knowing its type.
- **Encapsulation:** status fields can only change through methods such as `activate()`, `cancel()` and `moveTo()`, which check that the move is allowed.
- **Interfaces and dependency injection:** services depend on `PolicyRepository`, not on a concrete class, so the in-memory and JDBC versions can be swapped freely.
- **Enums as state machines:** `ClaimStatus.canMoveTo()` encodes the claim workflow
  `OPEN → UNDER_REVIEW → APPROVED → PAID` (or `REJECTED`).
- **Custom exception hierarchy:** `InsureFlowException` with `ValidationException`, `InvalidStateException` and `NotFoundException`.
- **Money:** `BigDecimal` everywhere, never `double`. Instalment rounding leftovers go on the last invoice, so the instalments always add up to the premium exactly.

### Business rules

- **Auto premium:** 3% of the vehicle value; ×1.5 if the driver is under 25, ×1.3 if 70+. The driver must be 18+.
- **Home premium:** 0.5% of the property value; +20% if the building is over 30 years old; +40% if it is in a flood zone.
- **Claims:**
  - A claim is auto-rejected if the policy wasn't in force on the loss date.
  - Payout = claimed amount − deductible, capped at the coverage limit still unused on that policy.
- **Cancellation:** cancelling a policy cancels its unpaid invoices.

### SQL

- `schema.sql` creates the `customer`, `policy`, `claim` and `invoice` tables with foreign keys and indexes.
- `reports.sql` holds the reporting queries:
  - **Loss ratio by policy type:** claims are totalled per policy in a subquery *before* the join. A plain join would count a policy's premium once for every claim, which is checked by a unit test.
  - **Overdue invoices** with customer details (`JOIN`).
  - **Policies with above-average claim totals** (`GROUP BY … HAVING` with a subquery).

All JDBC access uses `PreparedStatement`, which prevents SQL injection.

## Tests (JUnit 5)

| Class | Tests | What it covers |
|---|---|---|
| `PolicyTest` | 11 | Premium rules, validation and lifecycle |
| `BillingServiceTest` | 8 | Instalments, rounding, payments, overdue invoices, cancellation |
| `ClaimServiceTest` | 9 | Full workflow, deductible, limit caps, invalid transitions, bad inputs |
| `JdbcPolicyRepositoryTest` | 3 | Same flows against a real H2 SQL database, plus the loss-ratio report |
