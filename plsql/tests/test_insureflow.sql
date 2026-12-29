-- InsureFlow PL/SQL tests. Each block resets the data, runs one scenario and asserts the result.
-- Any failure raises an error, and run_all.sql stops with a non-zero exit code.

PROMPT
PROMPT == Policies ==

-- 1
DECLARE
    v_id     policies.policy_id%TYPE;
    v_status policies.status%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Asha Patil', 'MOTOR', 12000, 500000, DATE '2026-01-10', v_id);

    SELECT status INTO v_status FROM policies WHERE policy_id = v_id;
    test_util.assert_true(v_id LIKE 'P%', 'policy id starts with P, got ' || v_id);
    test_util.assert_true(v_status = 'ACTIVE', 'new policy is ACTIVE, got ' || v_status);
    test_util.pass('issue_policy creates an ACTIVE policy');
END;
/

-- 2
DECLARE
    v_id      policies.policy_id%TYPE;
    v_amount  invoices.amount%TYPE;
    v_month   invoices.billing_month%TYPE;
    v_due     invoices.due_date%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Asha Patil', 'MOTOR', 12000, 500000, DATE '2026-01-10', v_id);

    SELECT amount, billing_month, due_date INTO v_amount, v_month, v_due
      FROM invoices WHERE policy_id = v_id;
    test_util.assert_true(v_amount = 1000, 'first invoice is premium / 12, got ' || v_amount);
    test_util.assert_true(v_month = DATE '2026-01-01', 'billed for the start month');
    test_util.assert_true(v_due = DATE '2026-01-15', 'due 14 days after the month starts');
    test_util.pass('issue_policy creates the first monthly invoice');
END;
/

-- 3
DECLARE
    v_id policies.policy_id%TYPE;
    v_n  PLS_INTEGER;
BEGIN
    test_util.reset_data;
    BEGIN
        insureflow_pkg.issue_policy('Rahul Mehta', 'LIFE', 12000, 500000, DATE '2026-01-10', v_id);
        test_util.assert_true(FALSE, 'expected an invalid-type error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_invalid_input, SQLCODE, SQLERRM);
    END;
    SELECT COUNT(*) INTO v_n FROM policies;
    test_util.assert_true(v_n = 0, 'nothing stored after a rejected policy');
    test_util.pass('issue_policy rejects an invalid type and stores nothing');
END;
/

-- 4
DECLARE
    v_id policies.policy_id%TYPE;
BEGIN
    test_util.reset_data;
    BEGIN
        insureflow_pkg.issue_policy('Rahul Mehta', 'HEALTH', 0, 500000, DATE '2026-01-10', v_id);
        test_util.assert_true(FALSE, 'expected an invalid-premium error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_invalid_input, SQLCODE, SQLERRM);
    END;
    test_util.pass('issue_policy rejects a zero premium');
END;
/

-- 5
DECLARE
    v_id policies.policy_id%TYPE;
BEGIN
    test_util.reset_data;
    BEGIN
        insureflow_pkg.issue_policy('   ', 'HEALTH', 12000, 500000, DATE '2026-01-10', v_id);
        test_util.assert_true(FALSE, 'expected a missing-holder error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_invalid_input, SQLCODE, SQLERRM);
    END;
    test_util.pass('issue_policy rejects a blank holder');
END;
/

PROMPT
PROMPT == Billing ==

-- 6
DECLARE
    v_id       policies.policy_id%TYPE;
    v_invoice  invoices.invoice_id%TYPE;
    v_status   invoices.status%TYPE;
    v_n        PLS_INTEGER;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Neha Joshi', 'TRAVEL', 2400, 100000, DATE '2026-01-05', v_id);
    SELECT invoice_id INTO v_invoice FROM invoices WHERE policy_id = v_id;

    insureflow_pkg.record_payment(v_invoice, 200);

    SELECT status INTO v_status FROM invoices WHERE invoice_id = v_invoice;
    SELECT COUNT(*) INTO v_n FROM payments WHERE invoice_id = v_invoice AND amount = 200;
    test_util.assert_true(v_status = 'PAID', 'invoice is PAID, got ' || v_status);
    test_util.assert_true(v_n = 1, 'one payment recorded');
    test_util.pass('record_payment pays the invoice');
END;
/

-- 7
DECLARE
    v_id       policies.policy_id%TYPE;
    v_invoice  invoices.invoice_id%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Neha Joshi', 'TRAVEL', 2400, 100000, DATE '2026-01-05', v_id);
    SELECT invoice_id INTO v_invoice FROM invoices WHERE policy_id = v_id;
    insureflow_pkg.record_payment(v_invoice, 200);
    BEGIN
        insureflow_pkg.record_payment(v_invoice, 200);
        test_util.assert_true(FALSE, 'expected an already-paid error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_invalid_payment, SQLCODE, SQLERRM);
    END;
    test_util.pass('record_payment rejects paying twice');
END;
/

-- 8
DECLARE
    v_id       policies.policy_id%TYPE;
    v_invoice  invoices.invoice_id%TYPE;
    v_status   invoices.status%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Neha Joshi', 'TRAVEL', 2400, 100000, DATE '2026-01-05', v_id);
    SELECT invoice_id INTO v_invoice FROM invoices WHERE policy_id = v_id;
    BEGIN
        insureflow_pkg.record_payment(v_invoice, 150);
        test_util.assert_true(FALSE, 'expected a wrong-amount error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_invalid_payment, SQLCODE, SQLERRM);
    END;
    SELECT status INTO v_status FROM invoices WHERE invoice_id = v_invoice;
    test_util.assert_true(v_status = 'DUE', 'invoice still DUE after a rejected payment');
    test_util.pass('record_payment rejects the wrong amount');
END;
/

-- 9
BEGIN
    test_util.reset_data;
    BEGIN
        insureflow_pkg.record_payment(-1, 100);
        test_util.assert_true(FALSE, 'expected an invoice-not-found error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_invoice_not_found, SQLCODE, SQLERRM);
    END;
    test_util.pass('record_payment rejects an unknown invoice');
END;
/

-- 10
DECLARE
    v_a   policies.policy_id%TYPE;
    v_b   policies.policy_id%TYPE;
    v_c   policies.policy_id%TYPE;
    v_d   policies.policy_id%TYPE;
    v_new PLS_INTEGER;
    v_n   PLS_INTEGER;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Asha Patil',  'MOTOR',  12000, 500000, DATE '2026-01-10', v_a);
    insureflow_pkg.issue_policy('Rahul Mehta', 'HEALTH', 18000, 500000, DATE '2026-01-20', v_b);
    insureflow_pkg.issue_policy('Neha Joshi',  'TRAVEL',  2400, 100000, DATE '2026-01-05', v_c);
    insureflow_pkg.issue_policy('Kiran Rao',   'MOTOR',   6000, 300000, DATE '2026-03-01', v_d);
    insureflow_pkg.change_status(v_c, 'LAPSED');

    insureflow_pkg.run_monthly_billing(DATE '2026-02-01', v_new);
    test_util.assert_true(v_new = 2, 'bills the 2 active policies that have started, got ' || v_new);

    SELECT COUNT(*) INTO v_n FROM invoices WHERE billing_month = DATE '2026-02-01' AND policy_id IN (v_c, v_d);
    test_util.assert_true(v_n = 0, 'lapsed and not-yet-started policies are not billed');

    insureflow_pkg.run_monthly_billing(DATE '2026-02-15', v_new);
    test_util.assert_true(v_new = 0, 're-running the same month creates nothing, got ' || v_new);
    test_util.pass('run_monthly_billing bills active policies once per month');
END;
/

-- 11
DECLARE
    v_a        policies.policy_id%TYPE;
    v_b        policies.policy_id%TYPE;
    v_invoice  invoices.invoice_id%TYPE;
    v_marked   PLS_INTEGER;
    v_status   invoices.status%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Asha Patil',  'MOTOR',  12000, 500000, DATE '2026-01-10', v_a);
    insureflow_pkg.issue_policy('Rahul Mehta', 'HEALTH', 18000, 500000, DATE '2026-01-20', v_b);
    SELECT invoice_id INTO v_invoice FROM invoices WHERE policy_id = v_b;
    insureflow_pkg.record_payment(v_invoice, 1500);

    insureflow_pkg.mark_overdue(DATE '2026-01-20', v_marked);

    test_util.assert_true(v_marked = 1, 'only the unpaid invoice is marked, got ' || v_marked);
    SELECT status INTO v_status FROM invoices WHERE policy_id = v_a;
    test_util.assert_true(v_status = 'OVERDUE', 'unpaid invoice is OVERDUE, got ' || v_status);
    SELECT status INTO v_status FROM invoices WHERE policy_id = v_b;
    test_util.assert_true(v_status = 'PAID', 'paid invoice stays PAID, got ' || v_status);
    test_util.pass('mark_overdue marks only unpaid invoices past their due date');
END;
/

PROMPT
PROMPT == Audit trigger ==

-- 12
DECLARE
    v_id   policies.policy_id%TYPE;
    v_old  audit_log.old_status%TYPE;
    v_new  audit_log.new_status%TYPE;
    v_by   audit_log.changed_by%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Asha Patil', 'MOTOR', 12000, 500000, DATE '2026-01-10', v_id);
    insureflow_pkg.change_status(v_id, 'LAPSED');

    SELECT old_status, new_status, changed_by INTO v_old, v_new, v_by
      FROM audit_log WHERE policy_id = v_id;
    test_util.assert_true(v_old = 'ACTIVE' AND v_new = 'LAPSED', 'audit shows ACTIVE -> LAPSED');
    test_util.assert_true(v_by IS NOT NULL, 'audit records who made the change');
    test_util.pass('audit trigger records a status change');
END;
/

-- 13
DECLARE
    v_id policies.policy_id%TYPE;
    v_n  PLS_INTEGER;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Asha Patil', 'MOTOR', 12000, 500000, DATE '2026-01-10', v_id);
    UPDATE policies SET status = 'ACTIVE' WHERE policy_id = v_id;   -- same value, direct UPDATE

    SELECT COUNT(*) INTO v_n FROM audit_log WHERE policy_id = v_id;
    test_util.assert_true(v_n = 0, 'no audit row when the status does not change, got ' || v_n);
    test_util.pass('audit trigger ignores updates that do not change the status');
END;
/

-- 14
BEGIN
    test_util.reset_data;
    BEGIN
        insureflow_pkg.change_status('P0000', 'LAPSED');
        test_util.assert_true(FALSE, 'expected a policy-not-found error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_policy_not_found, SQLCODE, SQLERRM);
    END;
    test_util.pass('change_status rejects an unknown policy');
END;
/

PROMPT
PROMPT == Claim validation trigger ==

-- 15
DECLARE
    v_id policies.policy_id%TYPE;
    v_n  PLS_INTEGER;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Rahul Mehta', 'HEALTH', 18000, 500000, DATE '2026-01-20', v_id);
    INSERT INTO claims (policy_id, amount) VALUES (v_id, 500000);   -- exactly at the limit

    SELECT COUNT(*) INTO v_n FROM claims WHERE policy_id = v_id AND status = 'OPEN';
    test_util.assert_true(v_n = 1, 'a claim at the coverage limit is accepted');
    test_util.pass('claim trigger accepts a claim within coverage');
END;
/

-- 16
DECLARE
    v_id policies.policy_id%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Rahul Mehta', 'HEALTH', 18000, 500000, DATE '2026-01-20', v_id);
    BEGIN
        INSERT INTO claims (policy_id, amount) VALUES (v_id, 500000.01);
        test_util.assert_true(FALSE, 'expected a coverage-limit error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_claim_over_limit, SQLCODE, SQLERRM);
    END;
    test_util.pass('claim trigger rejects a claim above coverage');
END;
/

-- 17
DECLARE
    v_id policies.policy_id%TYPE;
BEGIN
    test_util.reset_data;
    insureflow_pkg.issue_policy('Neha Joshi', 'TRAVEL', 2400, 100000, DATE '2026-01-05', v_id);
    insureflow_pkg.change_status(v_id, 'LAPSED');
    BEGIN
        INSERT INTO claims (policy_id, amount) VALUES (v_id, 1000);
        test_util.assert_true(FALSE, 'expected a policy-not-active error');
    EXCEPTION
        WHEN OTHERS THEN
            test_util.expect_error(insureflow_pkg.c_policy_not_active, SQLCODE, SQLERRM);
    END;
    test_util.pass('claim trigger rejects a claim on a lapsed policy');
END;
/

PROMPT
PROMPT == Reporting ==

-- 18
DECLARE
    v_health   policies.policy_id%TYPE;
    v_motor    policies.policy_id%TYPE;
    v_new      PLS_INTEGER;
    v_ratio    NUMBER;
BEGIN
    test_util.reset_data;
    -- HEALTH: two paid invoices of 1000 (premiums 2000) and three approved claims (100 + 200 + 200 = 500)
    insureflow_pkg.issue_policy('Rahul Mehta', 'HEALTH', 12000, 500000, DATE '2026-01-01', v_health);
    insureflow_pkg.run_monthly_billing(DATE '2026-02-01', v_new);
    FOR inv IN (SELECT invoice_id, amount FROM invoices WHERE policy_id = v_health) LOOP
        insureflow_pkg.record_payment(inv.invoice_id, inv.amount);
    END LOOP;
    INSERT INTO claims (policy_id, amount, status) VALUES (v_health, 100, 'APPROVED');
    INSERT INTO claims (policy_id, amount, status) VALUES (v_health, 200, 'APPROVED');
    INSERT INTO claims (policy_id, amount, status) VALUES (v_health, 200, 'APPROVED');
    INSERT INTO claims (policy_id, amount, status) VALUES (v_health, 900, 'REJECTED');
    -- MOTOR data must not leak into the HEALTH ratio
    insureflow_pkg.issue_policy('Asha Patil', 'MOTOR', 2400, 100000, DATE '2026-03-01', v_motor);
    INSERT INTO claims (policy_id, amount, status) VALUES (v_motor, 999, 'APPROVED');

    v_ratio := insureflow_pkg.loss_ratio('HEALTH');

    -- A naive join of payments x claims would give (500 * 2) / (2000 * 3) = 0.1667
    test_util.assert_true(v_ratio = 0.25, 'HEALTH loss ratio is 500 / 2000 = 0.25, got ' || v_ratio);
    test_util.assert_true(insureflow_pkg.loss_ratio('TRAVEL') IS NULL, 'no premiums gives NULL, not a divide-by-zero');
    test_util.pass('loss_ratio does not double-count when a policy has many payments and claims');
END;
/

PROMPT
-- Summary: fail if any test did not run
BEGIN
    test_util.assert_true(test_util.g_passed = 18,
        'expected 18 passing tests, got ' || test_util.g_passed);
    DBMS_OUTPUT.PUT_LINE('ALL ' || test_util.g_passed || ' PL/SQL TESTS PASSED');
END;
/
