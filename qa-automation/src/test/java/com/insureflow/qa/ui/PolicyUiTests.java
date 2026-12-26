package com.insureflow.qa.ui;

import com.insureflow.qa.base.BaseUiTest;
import com.insureflow.qa.pages.PoliciesPage;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class PolicyUiTests extends BaseUiTest {

    private PoliciesPage signIn() {
        return openLoginPage().loginAs(USERNAME, PASSWORD);
    }

    @Test(groups = {"smoke", "regression"}, description = "A valid new policy is created and listed")
    public void createdPolicyAppearsInTable() {
        PoliciesPage page = signIn().createPolicy("Kiran Rao", "HEALTH", "15000");

        assertEquals(page.successMessage(), "Created policy P1004");
        page.waitForRowCount(4);
        assertTrue(page.visibleHolders().contains("Kiran Rao"));
    }

    @DataProvider(name = "invalidPolicies")
    public Object[][] invalidPolicies() {
        return new Object[][]{
                {"", "MOTOR", "1000", "holder is required"},
                {"Kiran Rao", "", "1000", "type must be MOTOR, HEALTH or TRAVEL"},
                {"Kiran Rao", "HEALTH", "-50", "premium must be a number greater than 0"},
                {"Kiran Rao", "HEALTH", "abc", "premium must be a number greater than 0"},
        };
    }

    @Test(groups = "regression", dataProvider = "invalidPolicies",
            description = "Invalid input shows the validation error and creates nothing")
    public void invalidPolicyShowsValidationError(String holder, String type, String premium, String expected) {
        PoliciesPage page = signIn().createPolicy(holder, type, premium);

        assertEquals(page.formErrors(), List.of(expected));
        assertEquals(page.rowCount(), 3, "no policy was added");
    }

    @Test(groups = "regression", description = "Search filters the table by holder name, case-insensitively")
    public void searchFiltersByHolder() {
        PoliciesPage page = signIn().search("neha");

        page.waitForRowCount(1);
        assertEquals(page.visibleIds(), List.of("P1003"));
        assertFalse(page.emptyMessageShown());
    }

    @Test(groups = "regression", description = "A search with no match shows the empty-state message")
    public void searchWithNoMatchShowsEmptyMessage() {
        PoliciesPage page = signIn().search("zzz-no-such-holder");

        page.waitForRowCount(0);
        assertTrue(page.emptyMessageShown());
    }

    @Test(groups = "regression", description = "Deleting a policy removes it from the table")
    public void deletePolicyRemovesRow() {
        PoliciesPage page = signIn().deletePolicy("P1002");

        assertEquals(page.visibleIds(), List.of("P1001", "P1003"));
    }

    @Test(groups = "regression", description = "A policy created in the UI is stored correctly in the API")
    public void uiCreateIsVisibleThroughApi() {
        signIn().createPolicy("Kiran Rao", "TRAVEL", "2999.50");

        given().auth().oauth2(loginAndGetToken())
                .get("/api/policies/P1004")
                .then().statusCode(200)
                .body("holder", equalTo("Kiran Rao"))
                .body("type", equalTo("TRAVEL"))
                .body("premium", equalTo(2999.50))
                .body("status", equalTo("ACTIVE"));
    }
}
