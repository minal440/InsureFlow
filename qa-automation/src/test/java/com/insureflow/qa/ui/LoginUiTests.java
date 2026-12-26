package com.insureflow.qa.ui;

import com.insureflow.qa.base.BaseUiTest;
import com.insureflow.qa.pages.LoginPage;
import com.insureflow.qa.pages.PoliciesPage;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.time.Duration;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class LoginUiTests extends BaseUiTest {

    @Test(groups = {"smoke", "regression"}, description = "Valid credentials open the policies page")
    public void validLoginOpensPolicies() {
        PoliciesPage policies = openLoginPage().loginAs(USERNAME, PASSWORD);

        assertEquals(policies.signedInUser(), USERNAME);
        assertEquals(policies.rowCount(), 3, "seed policies shown");
    }

    @DataProvider(name = "invalidLogins")
    public Object[][] invalidLogins() {
        return new Object[][]{
                {USERNAME, "wrong-password", "Invalid username or password"},
                {"unknown", PASSWORD, "Invalid username or password"},
                {"", PASSWORD, "Enter your username and password"},
                {USERNAME, "", "Enter your username and password"},
        };
    }

    @Test(groups = "regression", dataProvider = "invalidLogins",
            description = "Wrong or missing credentials show an error and stay on the login page")
    public void invalidLoginShowsError(String username, String password, String expectedError) {
        LoginPage login = openLoginPage();

        assertEquals(login.loginExpectingError(username, password), expectedError);
        assertTrue(login.isDisplayed(), "still on the login page");
    }

    @Test(groups = "regression", description = "The policies page cannot be opened without signing in")
    public void policiesPageRequiresLogin() {
        driver.get(baseUrl + "/policies.html");

        new WebDriverWait(driver, Duration.ofSeconds(5))
                .until(ExpectedConditions.urlContains("/login.html"));
        assertTrue(new LoginPage(driver).waitUntilLoaded().isDisplayed());
    }

    @Test(groups = "regression", description = "Signing out returns to login and blocks the policies page")
    public void logoutEndsSession() {
        LoginPage login = openLoginPage().loginAs(USERNAME, PASSWORD).logout();
        assertTrue(login.isDisplayed());

        driver.get(baseUrl + "/policies.html");
        new WebDriverWait(driver, Duration.ofSeconds(5))
                .until(ExpectedConditions.urlContains("/login.html"));
    }
}
