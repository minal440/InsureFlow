package com.insureflow.repository;

import com.insureflow.exception.InsureFlowException;
import com.insureflow.model.AutoPolicy;
import com.insureflow.model.Claim;
import com.insureflow.model.ClaimStatus;
import com.insureflow.model.Customer;
import com.insureflow.model.HomePolicy;
import com.insureflow.model.Invoice;
import com.insureflow.model.Policy;
import com.insureflow.model.PolicyStatus;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SQL storage using plain JDBC and PreparedStatements (safe from SQL injection).
 * Uses H2 MERGE syntax for "insert or update".
 */
public class JdbcPolicyRepository implements PolicyRepository {
    private final Connection conn;

    public JdbcPolicyRepository(Connection conn) {
        this.conn = conn;
    }

    /** Creates the tables from schema.sql. */
    public void initSchema() {
        try (InputStream in = getClass().getResourceAsStream("/schema.sql");
             Statement st = conn.createStatement()) {
            if (in == null) throw new InsureFlowException("schema.sql not found");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            for (String stmt : sql.split(";")) {
                String clean = stmt.lines().filter(l -> !l.trim().startsWith("--"))
                        .reduce("", (a, b) -> a + "\n" + b).trim();
                if (!clean.isEmpty()) st.execute(clean);
            }
        } catch (IOException | SQLException e) {
            throw new InsureFlowException("Could not create schema: " + e.getMessage());
        }
    }

    // ---------- Policies ----------

    @Override
    public void savePolicy(Policy p) {
        String customerSql = "MERGE INTO customer (id, name, date_of_birth) KEY (id) VALUES (?, ?, ?)";
        String policySql = "MERGE INTO policy (policy_number, customer_id, policy_type, status, start_date,"
                + " term_months, coverage_limit, deductible, annual_premium, insured_value, building_age,"
                + " flood_zone) KEY (policy_number) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement c = conn.prepareStatement(customerSql);
             PreparedStatement ps = conn.prepareStatement(policySql)) {
            Customer h = p.getHolder();
            c.setString(1, h.getId());
            c.setString(2, h.getName());
            c.setDate(3, Date.valueOf(h.getDateOfBirth()));
            c.executeUpdate();

            ps.setString(1, p.getPolicyNumber());
            ps.setString(2, h.getId());
            ps.setString(3, p.getType().name());
            ps.setString(4, p.getStatus().name());
            ps.setDate(5, Date.valueOf(p.getStartDate()));
            ps.setInt(6, Period.between(p.getStartDate(), p.getEndDate()).getYears() * 12
                    + Period.between(p.getStartDate(), p.getEndDate()).getMonths());
            ps.setBigDecimal(7, p.getCoverageLimit());
            ps.setBigDecimal(8, p.getDeductible());
            ps.setBigDecimal(9, p.calculatePremium());
            if (p instanceof AutoPolicy a) {
                ps.setBigDecimal(10, a.getVehicleValue());
                ps.setNull(11, java.sql.Types.INTEGER);
                ps.setNull(12, java.sql.Types.BOOLEAN);
            } else if (p instanceof HomePolicy hp) {
                ps.setBigDecimal(10, hp.getPropertyValue());
                ps.setInt(11, hp.getBuildingAgeYears());
                ps.setBoolean(12, hp.isFloodZone());
            }
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new InsureFlowException("Could not save policy: " + e.getMessage());
        }
    }

    @Override
    public Optional<Policy> findPolicy(String policyNumber) {
        List<Policy> found = queryPolicies("p.policy_number = ?", policyNumber);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public List<Policy> findPoliciesByCustomer(String customerId) {
        return queryPolicies("p.customer_id = ?", customerId);
    }

    private List<Policy> queryPolicies(String where, String param) {
        String sql = "SELECT p.*, c.name, c.date_of_birth FROM policy p"
                + " JOIN customer c ON c.id = p.customer_id WHERE " + where + " ORDER BY p.policy_number";
        List<Policy> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapPolicy(rs));
            }
        } catch (SQLException e) {
            throw new InsureFlowException("Could not load policies: " + e.getMessage());
        }
        return result;
    }

    private Policy mapPolicy(ResultSet rs) throws SQLException {
        Customer holder = new Customer(rs.getString("customer_id"), rs.getString("name"),
                rs.getDate("date_of_birth").toLocalDate());
        String number = rs.getString("policy_number");
        var start = rs.getDate("start_date").toLocalDate();
        int term = rs.getInt("term_months");
        BigDecimal limit = rs.getBigDecimal("coverage_limit");
        BigDecimal deductible = rs.getBigDecimal("deductible");
        BigDecimal value = rs.getBigDecimal("insured_value");
        Policy p = switch (rs.getString("policy_type")) {
            case "AUTO" -> new AutoPolicy(number, holder, start, term, limit, deductible, value);
            case "HOME" -> new HomePolicy(number, holder, start, term, limit, deductible, value,
                    rs.getInt("building_age"), rs.getBoolean("flood_zone"));
            default -> throw new InsureFlowException("Unknown policy type");
        };
        p.restoreStatus(PolicyStatus.valueOf(rs.getString("status")));
        return p;
    }

    // ---------- Claims ----------

    @Override
    public void saveClaim(Claim c) {
        String sql = "MERGE INTO claim (claim_number, policy_number, loss_date, claimed_amount,"
                + " approved_amount, status, description) KEY (claim_number) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getClaimNumber());
            ps.setString(2, c.getPolicyNumber());
            ps.setDate(3, Date.valueOf(c.getLossDate()));
            ps.setBigDecimal(4, c.getClaimedAmount());
            ps.setBigDecimal(5, c.getApprovedAmount());
            ps.setString(6, c.getStatus().name());
            ps.setString(7, c.getDescription());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new InsureFlowException("Could not save claim: " + e.getMessage());
        }
    }

    @Override
    public Optional<Claim> findClaim(String claimNumber) {
        List<Claim> found = queryClaims("claim_number = ?", claimNumber);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public List<Claim> findClaimsByPolicy(String policyNumber) {
        return queryClaims("policy_number = ?", policyNumber);
    }

    private List<Claim> queryClaims(String where, String param) {
        String sql = "SELECT * FROM claim WHERE " + where + " ORDER BY claim_number";
        List<Claim> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Claim c = new Claim(rs.getString("claim_number"), rs.getString("policy_number"),
                            rs.getDate("loss_date").toLocalDate(), rs.getBigDecimal("claimed_amount"),
                            rs.getString("description"));
                    c.restore(ClaimStatus.valueOf(rs.getString("status")), rs.getBigDecimal("approved_amount"));
                    result.add(c);
                }
            }
        } catch (SQLException e) {
            throw new InsureFlowException("Could not load claims: " + e.getMessage());
        }
        return result;
    }

    // ---------- Invoices ----------

    @Override
    public void saveInvoice(Invoice i) {
        String sql = "MERGE INTO invoice (invoice_number, policy_number, installment_no, amount, due_date,"
                + " status) KEY (invoice_number) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, i.getInvoiceNumber());
            ps.setString(2, i.getPolicyNumber());
            ps.setInt(3, i.getInstallmentNo());
            ps.setBigDecimal(4, i.getAmount());
            ps.setDate(5, Date.valueOf(i.getDueDate()));
            ps.setString(6, i.getStatus().name());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new InsureFlowException("Could not save invoice: " + e.getMessage());
        }
    }

    @Override
    public List<Invoice> findInvoicesByPolicy(String policyNumber) {
        String sql = "SELECT * FROM invoice WHERE policy_number = ? ORDER BY installment_no";
        List<Invoice> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, policyNumber);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Invoice inv = new Invoice(rs.getString("invoice_number"), rs.getString("policy_number"),
                            rs.getInt("installment_no"), rs.getBigDecimal("amount"),
                            rs.getDate("due_date").toLocalDate());
                    String status = rs.getString("status");
                    if ("PAID".equals(status)) inv.pay(inv.getAmount());
                    else if ("CANCELLED".equals(status)) inv.cancel();
                    result.add(inv);
                }
            }
        } catch (SQLException e) {
            throw new InsureFlowException("Could not load invoices: " + e.getMessage());
        }
        return result;
    }

    // ---------- Reporting ----------

    /** Loss ratio (%) by policy type: approved claim payouts / premium. */
    public Map<String, BigDecimal> lossRatioByPolicyType() {
        // Claims are summed per policy first; joining raw claims would count a
        // policy's premium once per claim and understate the loss ratio.
        String sql = "SELECT p.policy_type,"
                + " ROUND(COALESCE(SUM(c.paid), 0) * 100.0 / SUM(p.annual_premium), 1) AS ratio"
                + " FROM policy p LEFT JOIN (SELECT policy_number, SUM(approved_amount) AS paid FROM claim"
                + " WHERE status IN ('APPROVED', 'PAID') GROUP BY policy_number) c"
                + " ON c.policy_number = p.policy_number GROUP BY p.policy_type ORDER BY p.policy_type";
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.put(rs.getString(1), rs.getBigDecimal(2));
        } catch (SQLException e) {
            throw new InsureFlowException("Report failed: " + e.getMessage());
        }
        return result;
    }
}
