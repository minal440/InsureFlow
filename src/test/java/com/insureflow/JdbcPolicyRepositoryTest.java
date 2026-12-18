package com.insureflow;

import com.insureflow.model.Claim;
import com.insureflow.model.Policy;
import com.insureflow.model.PolicyStatus;
import com.insureflow.repository.JdbcPolicyRepository;
import com.insureflow.service.BillingService;
import com.insureflow.service.ClaimService;
import com.insureflow.service.PolicyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the same business flow against a real SQL database (H2, in memory). */
class JdbcPolicyRepositoryTest {
    private Connection conn;
    private JdbcPolicyRepository repo;
    private PolicyService policies;
    private BillingService billing;
    private ClaimService claims;

    @BeforeEach
    void setUp() throws Exception {
        conn = DriverManager.getConnection("jdbc:h2:mem:insureflow_" + System.nanoTime());
        repo = new JdbcPolicyRepository(conn);
        repo.initSchema();
        billing = new BillingService(repo);
        policies = new PolicyService(repo, billing);
        claims = new ClaimService(repo);
    }

    @AfterEach
    void tearDown() throws Exception {
        conn.close();
    }

    @Test
    void policySurvivesRoundTripThroughSql() {
        policies.issue(TestData.home("H1", 35, true), 12);
        Policy loaded = repo.findPolicy("H1").orElseThrow();
        assertEquals(PolicyStatus.ACTIVE, loaded.getStatus());
        assertEquals(new BigDecimal("48000.00"), loaded.calculatePremium());
        assertEquals(12, repo.findInvoicesByPolicy("H1").size());
    }

    @Test
    void claimStatusAndPayoutArePersisted() {
        policies.issue(TestData.auto("A1", 30), 4);
        Claim c = claims.fileClaim("A1", LocalDate.now().minusDays(2), new BigDecimal("42000"), "bumper");
        claims.startReview(c.getClaimNumber());
        claims.approve(c.getClaimNumber());
        Claim loaded = repo.findClaim(c.getClaimNumber()).orElseThrow();
        assertEquals("APPROVED", loaded.getStatus().name());
        assertEquals(0, new BigDecimal("37000").compareTo(loaded.getApprovedAmount()));
    }

    @Test
    void lossRatioReportCountsEachPremiumOnce() {
        policies.issue(TestData.auto("A2", 30), 1);              // premium 24,000
        for (String amount : new String[]{"17000", "11000"}) {    // payouts 12,000 + 6,000
            Claim c = claims.fileClaim("A2", LocalDate.now().minusDays(1), new BigDecimal(amount), "x");
            claims.startReview(c.getClaimNumber());
            claims.approve(c.getClaimNumber());
        }
        Map<String, BigDecimal> report = repo.lossRatioByPolicyType();
        // 18,000 / 24,000 = 75.0%. A naive JOIN would double the premium and give 37.5%.
        assertEquals(0, new BigDecimal("75.0").compareTo(report.get("AUTO")));
        assertTrue(report.containsKey("AUTO"));
    }
}
