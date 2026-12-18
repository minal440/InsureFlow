-- Example reporting queries (JOIN, GROUP BY, aggregates, subquery)

-- 1. Loss ratio by policy type: total approved claims vs total premium
-- Claims are summed per policy first (subquery), so a policy with several
-- claims does not have its premium counted more than once.
SELECT p.policy_type,
       COUNT(*)                                         AS policies,
       SUM(p.annual_premium)                            AS total_premium,
       COALESCE(SUM(c.paid), 0)                         AS total_paid_claims,
       ROUND(COALESCE(SUM(c.paid), 0) * 100.0
             / SUM(p.annual_premium), 1)                AS loss_ratio_pct
FROM policy p
LEFT JOIN (SELECT policy_number, SUM(approved_amount) AS paid
           FROM claim
           WHERE status IN ('APPROVED', 'PAID')
           GROUP BY policy_number) c
       ON c.policy_number = p.policy_number
GROUP BY p.policy_type;

-- 2. Customers with overdue invoices
SELECT cu.name, i.policy_number, i.installment_no, i.amount, i.due_date
FROM invoice i
JOIN policy p    ON p.policy_number = i.policy_number
JOIN customer cu ON cu.id = p.customer_id
WHERE i.status = 'DUE' AND i.due_date < CURRENT_DATE
ORDER BY i.due_date;

-- 3. Policies with more claims than the average
SELECT policy_number, COUNT(*) AS claim_count
FROM claim
GROUP BY policy_number
HAVING COUNT(*) > (SELECT AVG(cnt) FROM (SELECT COUNT(*) AS cnt FROM claim GROUP BY policy_number) t);
