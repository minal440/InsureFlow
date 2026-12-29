-- Minimal test helpers: reset data, assert, check an expected error code, count passes.
CREATE OR REPLACE PACKAGE test_util AS
    g_passed PLS_INTEGER := 0;

    PROCEDURE reset_data;
    PROCEDURE assert_true (p_condition IN BOOLEAN, p_message IN VARCHAR2);
    PROCEDURE expect_error (p_expected IN PLS_INTEGER, p_actual IN PLS_INTEGER, p_message IN VARCHAR2);
    PROCEDURE pass (p_test_name IN VARCHAR2);
END test_util;
/

CREATE OR REPLACE PACKAGE BODY test_util AS

    PROCEDURE reset_data IS
    BEGIN
        DELETE FROM payments;
        DELETE FROM invoices;
        DELETE FROM claims;
        DELETE FROM audit_log;
        DELETE FROM policies;
    END reset_data;

    PROCEDURE assert_true (p_condition IN BOOLEAN, p_message IN VARCHAR2) IS
    BEGIN
        IF p_condition IS NULL OR NOT p_condition THEN
            RAISE_APPLICATION_ERROR(-20999, 'ASSERTION FAILED: ' || p_message);
        END IF;
    END assert_true;

    PROCEDURE expect_error (p_expected IN PLS_INTEGER, p_actual IN PLS_INTEGER, p_message IN VARCHAR2) IS
    BEGIN
        IF p_actual <> p_expected THEN
            RAISE_APPLICATION_ERROR(-20999,
                'ASSERTION FAILED: expected error ' || p_expected || ' but got ' || p_actual || ': ' || p_message);
        END IF;
    END expect_error;

    PROCEDURE pass (p_test_name IN VARCHAR2) IS
    BEGIN
        g_passed := g_passed + 1;
        DBMS_OUTPUT.PUT_LINE('PASS  ' || p_test_name);
    END pass;

END test_util;
/
