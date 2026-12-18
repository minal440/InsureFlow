-- InsureFlow database schema (works with H2 and PostgreSQL)

CREATE TABLE IF NOT EXISTS customer (
    id            VARCHAR(20)  PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    date_of_birth DATE         NOT NULL
);

CREATE TABLE IF NOT EXISTS policy (
    policy_number  VARCHAR(20)   PRIMARY KEY,
    customer_id    VARCHAR(20)   NOT NULL REFERENCES customer(id),
    policy_type    VARCHAR(10)   NOT NULL,          -- AUTO or HOME
    status         VARCHAR(12)   NOT NULL,
    start_date     DATE          NOT NULL,
    term_months    INT           NOT NULL,
    coverage_limit DECIMAL(14,2) NOT NULL,
    deductible     DECIMAL(14,2) NOT NULL,
    annual_premium DECIMAL(14,2) NOT NULL,
    insured_value  DECIMAL(14,2) NOT NULL,          -- vehicle or property value
    building_age   INT,                             -- HOME only
    flood_zone     BOOLEAN                          -- HOME only
);

CREATE TABLE IF NOT EXISTS claim (
    claim_number    VARCHAR(20)   PRIMARY KEY,
    policy_number   VARCHAR(20)   NOT NULL REFERENCES policy(policy_number),
    loss_date       DATE          NOT NULL,
    claimed_amount  DECIMAL(14,2) NOT NULL,
    approved_amount DECIMAL(14,2) NOT NULL DEFAULT 0,
    status          VARCHAR(15)   NOT NULL,
    description     VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS invoice (
    invoice_number VARCHAR(30)   PRIMARY KEY,
    policy_number  VARCHAR(20)   NOT NULL REFERENCES policy(policy_number),
    installment_no INT           NOT NULL,
    amount         DECIMAL(14,2) NOT NULL,
    due_date       DATE          NOT NULL,
    status         VARCHAR(10)   NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_claim_policy   ON claim(policy_number);
CREATE INDEX IF NOT EXISTS idx_invoice_policy ON invoice(policy_number);
