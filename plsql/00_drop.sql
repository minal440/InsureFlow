-- Drops every InsureFlow object so the scripts can be re-run from a clean state.
-- Objects that do not exist yet are skipped.
DECLARE
    PROCEDURE drop_if_exists(p_ddl IN VARCHAR2) IS
    BEGIN
        EXECUTE IMMEDIATE p_ddl;
    EXCEPTION
        WHEN OTHERS THEN
            -- ORA-00942 table, ORA-02289 sequence, ORA-04043 package/procedure, ORA-04080 trigger
            IF SQLCODE NOT IN (-942, -2289, -4043, -4080) THEN
                RAISE;
            END IF;
    END drop_if_exists;
BEGIN
    drop_if_exists('DROP PACKAGE test_util');
    drop_if_exists('DROP PACKAGE insureflow_pkg');
    drop_if_exists('DROP TABLE payments  CASCADE CONSTRAINTS PURGE');
    drop_if_exists('DROP TABLE invoices  CASCADE CONSTRAINTS PURGE');
    drop_if_exists('DROP TABLE claims    CASCADE CONSTRAINTS PURGE');
    drop_if_exists('DROP TABLE audit_log CASCADE CONSTRAINTS PURGE');
    drop_if_exists('DROP TABLE policies  CASCADE CONSTRAINTS PURGE');
    drop_if_exists('DROP SEQUENCE policy_seq');
END;
/
