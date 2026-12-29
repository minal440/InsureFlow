# InsureFlow: Oracle PL/SQL layer (`plsql/`)

The InsureFlow business rules for policies, billing and claims, implemented in **Oracle PL/SQL**:
stored procedures, triggers, cursors and custom exceptions, with **18 automated tests**.
GitHub Actions builds everything on **Oracle Database 23ai Free** and runs the tests on every push.

## What's inside

| File | Contents |
|---|---|
| `01_schema.sql` | Tables for policies, invoices, payments, claims and the audit log, with keys, CHECK constraints, identity columns and indexes |
| `02_insureflow_pkg.sql` | Package `insureflow_pkg` with the procedures and a function (below) |
| `03_triggers.sql` | Audit trigger and claim-validation trigger |
| `tests/` | Test helpers and 18 tests |
| `run_all.sql` | Rebuilds everything from scratch, checks it compiled, runs the tests, and stops at the first failure |

### Procedures and functions (`insureflow_pkg`)

| Name | What it does | PL/SQL features |
|---|---|---|
| `issue_policy` | Creates a policy and its first monthly invoice as one unit of work | Input validation, sequence, `SAVEPOINT` / rollback on error, `OUT` parameter |
| `record_payment` | Pays an invoice in full | Row lock with `SELECT ... FOR UPDATE`, `NO_DATA_FOUND` handling |
| `change_status` | Lapses, cancels or reactivates a policy | `SQL%ROWCOUNT` check; the audit trigger records the change |
| `run_monthly_billing` | Bills every active policy for a month; safe to re-run | **Explicit cursor** with a parameter (`OPEN` / `FETCH` / `%NOTFOUND` / `CLOSE`), `DUP_VAL_ON_INDEX` |
| `mark_overdue` | Marks unpaid invoices past their due date as OVERDUE | **Cursor FOR loop** with `FOR UPDATE` and `WHERE CURRENT OF` |
| `loss_ratio` | Approved claims ÷ premiums paid for a policy type | Each total aggregated on its own, so many payments and many claims never multiply each other |

### Triggers

| Trigger | Rule |
|---|---|
| `trg_policy_status_audit` | `AFTER UPDATE` row trigger: logs old status, new status, user and time, but only when the status really changes (`WHEN` clause) |
| `trg_claim_validate` | `BEFORE INSERT OR UPDATE` row trigger: rejects a claim on a policy that is not ACTIVE, or above the coverage limit |

### Error codes

| Code | Meaning |
|---|---|
| ORA-20001 | Policy not found |
| ORA-20002 | Invalid input |
| ORA-20003 | Claim exceeds the coverage limit |
| ORA-20004 | Invalid payment (already paid, or the wrong amount) |
| ORA-20005 | Policy is not ACTIVE |
| ORA-20006 | Invoice not found |

## Tests (18)

- Policies: valid issue, first invoice, invalid type (and nothing stored), zero premium, blank holder
- Billing: payment, double payment, wrong amount, unknown invoice, monthly billing run (active policies only, safe to re-run), overdue marking
- Audit trigger: status change logged, unchanged status ignored, unknown policy rejected
- Claim trigger: within coverage, above coverage, lapsed policy
- Reporting: loss ratio stays correct when a policy has several payments and several claims

## Run it

**In CI:** automatic on every push that changes `plsql/` (see the Actions tab).

**Locally:** with any Oracle Database 12c+ (for example Oracle Database Free, or your college's server):

```
cd plsql
sqlplus your_user/your_password@//localhost:1521/FREEPDB1 @run_all.sql
```

Expected last line: `ALL 18 PL/SQL TESTS PASSED`. The run rebuilds the InsureFlow tables, so use a schema meant for it.
