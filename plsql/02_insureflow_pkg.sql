-- Business logic for policies and billing, kept in one package.
-- Procedures never COMMIT: the caller owns the transaction, and a failed call
-- rolls back its own work to a savepoint so nothing is half-written.

CREATE OR REPLACE PACKAGE insureflow_pkg AS

    -- Application error codes (shown to callers as ORA-2000x)
    c_policy_not_found   CONSTANT PLS_INTEGER := -20001;
    c_invalid_input      CONSTANT PLS_INTEGER := -20002;
    c_claim_over_limit   CONSTANT PLS_INTEGER := -20003;
    c_invalid_payment    CONSTANT PLS_INTEGER := -20004;
    c_policy_not_active  CONSTANT PLS_INTEGER := -20005;
    c_invoice_not_found  CONSTANT PLS_INTEGER := -20006;

    -- Creates a policy and its first monthly invoice in one unit of work.
    PROCEDURE issue_policy (
        p_holder      IN  policies.holder%TYPE,
        p_type        IN  policies.policy_type%TYPE,
        p_premium     IN  policies.annual_premium%TYPE,
        p_coverage    IN  policies.coverage_limit%TYPE,
        p_start_date  IN  policies.start_date%TYPE,
        p_policy_id   OUT policies.policy_id%TYPE
    );

    -- Pays an invoice in full. Rejects unknown, already-paid or wrong-amount payments.
    PROCEDURE record_payment (
        p_invoice_id  IN invoices.invoice_id%TYPE,
        p_amount      IN payments.amount%TYPE
    );

    -- Changes a policy's status; the audit trigger records the change.
    PROCEDURE change_status (
        p_policy_id   IN policies.policy_id%TYPE,
        p_new_status  IN policies.status%TYPE
    );

    -- Monthly billing run (explicit cursor): one invoice per active policy for the month.
    -- Safe to re-run: existing invoices are skipped.
    PROCEDURE run_monthly_billing (
        p_month       IN  DATE,
        p_created     OUT PLS_INTEGER
    );

    -- Marks unpaid invoices past their due date as OVERDUE (cursor FOR UPDATE / WHERE CURRENT OF).
    PROCEDURE mark_overdue (
        p_as_of       IN  DATE,
        p_marked      OUT PLS_INTEGER
    );

    -- Approved claims / premiums paid for a policy type. Each total is aggregated
    -- on its own before combining, so one table's rows never multiply the other's.
    FUNCTION loss_ratio (
        p_type        IN policies.policy_type%TYPE
    ) RETURN NUMBER;

END insureflow_pkg;
/

CREATE OR REPLACE PACKAGE BODY insureflow_pkg AS

    FUNCTION monthly_amount (p_premium IN NUMBER) RETURN NUMBER IS
    BEGIN
        RETURN ROUND(p_premium / 12, 2);
    END monthly_amount;

    PROCEDURE issue_policy (
        p_holder      IN  policies.holder%TYPE,
        p_type        IN  policies.policy_type%TYPE,
        p_premium     IN  policies.annual_premium%TYPE,
        p_coverage    IN  policies.coverage_limit%TYPE,
        p_start_date  IN  policies.start_date%TYPE,
        p_policy_id   OUT policies.policy_id%TYPE
    ) IS
        v_month   DATE;
        v_amount  invoices.amount%TYPE;
    BEGIN
        IF p_holder IS NULL OR TRIM(p_holder) IS NULL THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'holder is required');
        END IF;
        IF p_type IS NULL OR p_type NOT IN ('MOTOR', 'HEALTH', 'TRAVEL') THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'type must be MOTOR, HEALTH or TRAVEL');
        END IF;
        IF p_premium IS NULL OR p_premium <= 0 THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'premium must be greater than 0');
        END IF;
        IF p_coverage IS NULL OR p_coverage <= 0 THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'coverage must be greater than 0');
        END IF;
        IF p_start_date IS NULL THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'start date is required');
        END IF;

        SAVEPOINT before_issue;

        p_policy_id := 'P' || policy_seq.NEXTVAL;
        v_month := TRUNC(p_start_date, 'MM');
        v_amount := monthly_amount(p_premium);   -- private functions cannot be called inside SQL

        INSERT INTO policies (policy_id, holder, policy_type, annual_premium, coverage_limit, start_date)
        VALUES (p_policy_id, TRIM(p_holder), p_type, p_premium, p_coverage, p_start_date);

        INSERT INTO invoices (policy_id, billing_month, amount, due_date)
        VALUES (p_policy_id, v_month, v_amount, v_month + 14);
    EXCEPTION
        WHEN OTHERS THEN
            IF SQLCODE <> c_invalid_input THEN
                ROLLBACK TO before_issue;
            END IF;
            RAISE;
    END issue_policy;

    PROCEDURE record_payment (
        p_invoice_id  IN invoices.invoice_id%TYPE,
        p_amount      IN payments.amount%TYPE
    ) IS
        v_amount  invoices.amount%TYPE;
        v_status  invoices.status%TYPE;
    BEGIN
        BEGIN
            -- lock the invoice so two payments cannot be recorded at the same time
            SELECT amount, status
              INTO v_amount, v_status
              FROM invoices
             WHERE invoice_id = p_invoice_id
               FOR UPDATE;
        EXCEPTION
            WHEN NO_DATA_FOUND THEN
                RAISE_APPLICATION_ERROR(c_invoice_not_found, 'invoice ' || p_invoice_id || ' not found');
        END;

        IF v_status = 'PAID' THEN
            RAISE_APPLICATION_ERROR(c_invalid_payment, 'invoice ' || p_invoice_id || ' is already paid');
        END IF;
        IF p_amount IS NULL OR p_amount <> v_amount THEN
            RAISE_APPLICATION_ERROR(c_invalid_payment,
                'payment must equal the invoice amount of ' || TO_CHAR(v_amount, 'FM999999990.00'));
        END IF;

        INSERT INTO payments (invoice_id, amount) VALUES (p_invoice_id, p_amount);
        UPDATE invoices SET status = 'PAID' WHERE invoice_id = p_invoice_id;
    END record_payment;

    PROCEDURE change_status (
        p_policy_id   IN policies.policy_id%TYPE,
        p_new_status  IN policies.status%TYPE
    ) IS
    BEGIN
        IF p_new_status IS NULL OR p_new_status NOT IN ('ACTIVE', 'LAPSED', 'CANCELLED') THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'status must be ACTIVE, LAPSED or CANCELLED');
        END IF;

        UPDATE policies SET status = p_new_status WHERE policy_id = p_policy_id;

        IF SQL%ROWCOUNT = 0 THEN
            RAISE_APPLICATION_ERROR(c_policy_not_found, 'policy ' || p_policy_id || ' not found');
        END IF;
    END change_status;

    PROCEDURE run_monthly_billing (
        p_month       IN  DATE,
        p_created     OUT PLS_INTEGER
    ) IS
        CURSOR c_active (cp_month DATE) IS
            SELECT policy_id, annual_premium
              FROM policies
             WHERE status = 'ACTIVE'
               AND start_date <= LAST_DAY(cp_month)
             ORDER BY policy_id;

        v_policy  c_active%ROWTYPE;
        v_month   DATE;
        v_amount  invoices.amount%TYPE;
    BEGIN
        IF p_month IS NULL THEN
            RAISE_APPLICATION_ERROR(c_invalid_input, 'billing month is required');
        END IF;

        v_month   := TRUNC(p_month, 'MM');
        p_created := 0;

        OPEN c_active(v_month);
        LOOP
            FETCH c_active INTO v_policy;
            EXIT WHEN c_active%NOTFOUND;

            v_amount := monthly_amount(v_policy.annual_premium);
            BEGIN
                INSERT INTO invoices (policy_id, billing_month, amount, due_date)
                VALUES (v_policy.policy_id, v_month, v_amount, v_month + 14);
                p_created := p_created + 1;
            EXCEPTION
                WHEN DUP_VAL_ON_INDEX THEN
                    NULL; -- already billed for this month
            END;
        END LOOP;
        CLOSE c_active;
    EXCEPTION
        WHEN OTHERS THEN
            IF c_active%ISOPEN THEN
                CLOSE c_active;
            END IF;
            RAISE;
    END run_monthly_billing;

    PROCEDURE mark_overdue (
        p_as_of       IN  DATE,
        p_marked      OUT PLS_INTEGER
    ) IS
        CURSOR c_due IS
            SELECT invoice_id
              FROM invoices
             WHERE status = 'DUE'
               AND due_date < p_as_of
               FOR UPDATE OF status;
    BEGIN
        p_marked := 0;
        FOR r IN c_due LOOP
            UPDATE invoices SET status = 'OVERDUE' WHERE CURRENT OF c_due;
            p_marked := p_marked + 1;
        END LOOP;
    END mark_overdue;

    FUNCTION loss_ratio (
        p_type        IN policies.policy_type%TYPE
    ) RETURN NUMBER IS
        v_premiums  NUMBER;
        v_claims    NUMBER;
    BEGIN
        SELECT NVL(SUM(pay.amount), 0)
          INTO v_premiums
          FROM payments pay
          JOIN invoices i ON i.invoice_id = pay.invoice_id
          JOIN policies p ON p.policy_id  = i.policy_id
         WHERE p.policy_type = p_type;

        SELECT NVL(SUM(c.amount), 0)
          INTO v_claims
          FROM claims c
          JOIN policies p ON p.policy_id = c.policy_id
         WHERE p.policy_type = p_type
           AND c.status = 'APPROVED';

        IF v_premiums = 0 THEN
            RETURN NULL;
        END IF;
        RETURN ROUND(v_claims / v_premiums, 4);
    END loss_ratio;

END insureflow_pkg;
/
