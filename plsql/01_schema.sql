-- InsureFlow schema for Oracle Database: policies, billing (invoices + payments), claims and an audit trail.
-- Constraints enforce the simple rules; triggers and the package enforce the business rules.

CREATE SEQUENCE policy_seq START WITH 1001 INCREMENT BY 1 NOCACHE;

CREATE TABLE policies (
    policy_id       VARCHAR2(10)  PRIMARY KEY,
    holder          VARCHAR2(60)  NOT NULL,
    policy_type     VARCHAR2(10)  NOT NULL
                    CONSTRAINT chk_policy_type CHECK (policy_type IN ('MOTOR', 'HEALTH', 'TRAVEL')),
    annual_premium  NUMBER(12, 2) NOT NULL CONSTRAINT chk_premium_pos CHECK (annual_premium > 0),
    coverage_limit  NUMBER(14, 2) NOT NULL CONSTRAINT chk_coverage_pos CHECK (coverage_limit > 0),
    status          VARCHAR2(10)  DEFAULT 'ACTIVE' NOT NULL
                    CONSTRAINT chk_policy_status CHECK (status IN ('ACTIVE', 'LAPSED', 'CANCELLED')),
    start_date      DATE          NOT NULL
);

CREATE TABLE invoices (
    invoice_id      NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    policy_id       VARCHAR2(10)  NOT NULL CONSTRAINT fk_invoice_policy REFERENCES policies (policy_id),
    billing_month   DATE          NOT NULL,
    amount          NUMBER(12, 2) NOT NULL CONSTRAINT chk_invoice_amount CHECK (amount > 0),
    status          VARCHAR2(10)  DEFAULT 'DUE' NOT NULL
                    CONSTRAINT chk_invoice_status CHECK (status IN ('DUE', 'PAID', 'OVERDUE')),
    due_date        DATE          NOT NULL,
    -- one invoice per policy per month, which makes the billing run safe to re-run
    CONSTRAINT uq_invoice_month UNIQUE (policy_id, billing_month)
);

CREATE TABLE payments (
    payment_id      NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id      NUMBER        NOT NULL CONSTRAINT fk_payment_invoice REFERENCES invoices (invoice_id),
    amount          NUMBER(12, 2) NOT NULL CONSTRAINT chk_payment_amount CHECK (amount > 0),
    paid_on         DATE          DEFAULT SYSDATE NOT NULL
);

CREATE TABLE claims (
    claim_id        NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    policy_id       VARCHAR2(10)  NOT NULL CONSTRAINT fk_claim_policy REFERENCES policies (policy_id),
    amount          NUMBER(14, 2) NOT NULL CONSTRAINT chk_claim_amount CHECK (amount > 0),
    status          VARCHAR2(10)  DEFAULT 'OPEN' NOT NULL
                    CONSTRAINT chk_claim_status CHECK (status IN ('OPEN', 'APPROVED', 'REJECTED')),
    filed_on        DATE          DEFAULT SYSDATE NOT NULL
);

CREATE TABLE audit_log (
    audit_id        NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    policy_id       VARCHAR2(10)  NOT NULL,
    old_status      VARCHAR2(10),
    new_status      VARCHAR2(10),
    changed_by      VARCHAR2(128) NOT NULL,
    changed_at      TIMESTAMP     DEFAULT SYSTIMESTAMP NOT NULL
);

CREATE INDEX ix_invoices_status_due ON invoices (status, due_date);
CREATE INDEX ix_claims_policy ON claims (policy_id);
