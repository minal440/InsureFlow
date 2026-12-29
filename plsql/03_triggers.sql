-- Audit trail: every real status change on a policy is recorded, whoever makes it
-- (the package, a script or a manual UPDATE).
CREATE OR REPLACE TRIGGER trg_policy_status_audit
    AFTER UPDATE OF status ON policies
    FOR EACH ROW
    WHEN (OLD.status <> NEW.status)
BEGIN
    INSERT INTO audit_log (policy_id, old_status, new_status, changed_by)
    VALUES (:NEW.policy_id, :OLD.status, :NEW.status, SYS_CONTEXT('USERENV', 'SESSION_USER'));
END;
/

-- Claim validation: a claim must be on an ACTIVE policy and within its coverage limit.
-- Reads only POLICIES, so there is no mutating-table problem on CLAIMS.
CREATE OR REPLACE TRIGGER trg_claim_validate
    BEFORE INSERT OR UPDATE OF amount ON claims
    FOR EACH ROW
DECLARE
    v_coverage  policies.coverage_limit%TYPE;
    v_status    policies.status%TYPE;
BEGIN
    BEGIN
        SELECT coverage_limit, status
          INTO v_coverage, v_status
          FROM policies
         WHERE policy_id = :NEW.policy_id;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(-20001, 'policy ' || :NEW.policy_id || ' not found');
    END;

    IF v_status <> 'ACTIVE' THEN
        RAISE_APPLICATION_ERROR(-20005,
            'claims can only be filed on ACTIVE policies; ' || :NEW.policy_id || ' is ' || v_status);
    END IF;

    IF :NEW.amount > v_coverage THEN
        RAISE_APPLICATION_ERROR(-20003,
            'claim of ' || :NEW.amount || ' exceeds the coverage limit of ' || v_coverage);
    END IF;
END;
/
