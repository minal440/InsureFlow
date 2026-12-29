# InsureFlow

A small insurance core system in **Core Java 17**, modelled on the three parts of a P&C insurance platform such as Guidewire InsuranceSuite, with an **Oracle PL/SQL** layer and a **UI and API test automation** suite.

| Part | Folder | Tech | Tests |
|---|---|---|---|
| Core system (policy, billing, claims) | `src/` | Java 17, JDBC, H2/SQL, Maven | 35 JUnit 5 |
| Oracle database layer | [`plsql/`](plsql/README.md) | Oracle PL/SQL: procedures, triggers, cursors | 18 PL/SQL |
| Test automation | [`qa-automation/`](qa-automation/README.md) | Selenium WebDriver, REST Assured, TestNG | 36 UI and API |

**89 automated tests in total**, run by three GitHub Actions workflows on every push.

## Modules

| Module | Like Guidewire... | What it does |
|---|---|---|
| PolicyService | PolicyCenter | Auto, Home and Travel policies |
| BillingService | BillingCenter | Split the premium into 1/2/4/12 instalments, take payments, find overdue invoices |
| ClaimService | ClaimCenter | First notice of loss, review, approve with deductible and coverage-limit rules, pay |

Data is stored either in memory or in a SQL database (H2) through plain JDBC.

## Run it

```bash
mvn test                  # 35 JUnit 5 tests
mvn -q compile exec:java  # demo run
```

The other two parts have their own instructions in `plsql/README.md` and `qa-automation/README.md`.

| Workflow | Runs |
|---|---|
| `ci.yml` | Java build and JUnit tests |
| `plsql.yml` | PL/SQL build and tests on Oracle Database 23ai Free |
| `qa-automation.yml` | Smoke, then the full Selenium and REST Assured regression suite |

## Design

```
App (demo)
 └─ services: PolicyService, BillingService, ClaimService   <- business rules
     └─ PolicyRepository (interface)                         <- storage contract
         ├─ InMemoryPolicyRepository                         <- fast, for unit tests
         └─ JdbcPolicyRepository  ->  schema.sql (H2/SQL)    <- real database
```

### OOP concepts used

- **Abstraction:** `Policy` is abstract. It defines the premium formula base × risk factor once, in a final method that subclasses cannot override.
- **Inheritance and polymorphism:** `AutoPolicy`, `HomePolicy` and `TravelPolicy` each supply their own `basePremium()` and `riskFactor()`. Services price any policy without knowing its type, so the Travel type was added without changing any service.
- **Encapsulation:** status fields can only change through methods such as `activate()`, `cancel()` and `moveTo()`, which check that the move is allowed.
- **Interfaces and dependency injection:** services depend on `PolicyRepository`, not on a concrete class, so the in-memory and JDBC versions can be swapped freely.
- **Enums as state machines:** `ClaimStatus.canMoveTo()` encodes the claim workflow OPEN → UNDER_REVIEW → APPROVED → PAID (or REJECTED).
- **Custom exception hierarchy:** `InsureFlowException` with `ValidationException`, `InvalidStateException` and `NotFoundException`.
- **Money:** `BigDecimal` everywhere, never `double`. Instalment rounding leftovers go on the last invoice, so the instalments always add up to the premium exactly.

## Business rules

- **Auto premium:** 3% of the vehicle value; ×1.5 if the driver is under 25, ×1.3 if 70+. The driver must be 18+.
- **Home premium:** 0.5% of the property value; +20% if the building is over 30 years old; +40% if it is in a flood zone.
- **Claims:**
  - A claim is auto-rejected if the policy wasn't in force on the loss date.
  - Payout = claimed amount − deductible, capped at the coverage limit still unused on that policy.
- **Cancellation:** cancelling a policy cancels its unpaid invoices.

## SQL

`schema.sql` creates the customer, policy, claim and invoice tables with foreign keys and indexes.

`reports.sql` holds the reporting queries:

- **Loss ratio by policy type:** claims are totalled per policy in a subquery before the join. A plain join would count a policy's premium once for every claim; a unit test checks this.
- **Overdue invoices with customer details** (JOIN).
- **Policies with above-average claim totals** (GROUP BY … HAVING with a subquery).

All JDBC access uses `PreparedStatement`, which prevents SQL injection.

## Oracle PL/SQL layer (`plsql/`)

The billing and claims rules, implemented in Oracle:

- **Stored procedures** in package `insureflow_pkg`: issue a policy with its first invoice in one transaction, record payments with row locking, run the monthly billing, mark overdue invoices.
- **Triggers:** an audit log of every policy status change, and a check that rejects claims above the coverage limit or on a lapsed policy.
- **Cursors:** an explicit cursor for the billing run; `FOR UPDATE` with `WHERE CURRENT OF` for overdue marking.
- **Custom exceptions:** ORA-20001 to ORA-20006, one per business error.

Details: [`plsql/README.md`](plsql/README.md)

## Test automation (`qa-automation/`)

A Java framework that tests a small InsureFlow web portal:

- **Selenium WebDriver** UI tests using the Page Object Model and explicit waits only.
- **REST Assured** API tests for auth, CRUD and negative validation.
- **TestNG** smoke and regression suites, with DataProviders.
- Test data reset before every test, and a screenshot saved on every failure.

Details: [`qa-automation/README.md`](qa-automation/README.md)

## Tests

| Class or suite | Tests | What it covers |
|---|---|---|
| PolicyTest | 11 | Premium rules, validation and lifecycle |
| TravelPolicyTest | 4 | Travel premium rules (written test-first) |
| BillingServiceTest | 8 | Instalments, rounding, payments, overdue invoices, cancellation |
| ClaimServiceTest | 9 | Full workflow, deductible, limit caps, invalid transitions, bad inputs |
| JdbcPolicyRepositoryTest | 3 | Same flows against a real H2 SQL database, plus the loss-ratio report |
| PL/SQL suite | 18 | Procedures, triggers, cursors and the loss ratio on Oracle Database |
| QA automation | 36 | 16 Selenium UI tests and 20 REST Assured API tests |

## How it was built

In Agile sprints: user stories as GitHub Issues, a Kanban board, a feature branch and reviewed pull requests (see the Travel policy PR #4).
