package com.insureflow.qa.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;

/** Page Object for the policies list and the new-policy form. */
public class PoliciesPage {

    private static final By CURRENT_USER = By.id("current-user");
    private static final By ROWS = By.cssSelector("#policy-table tbody tr");
    private static final By SEARCH = By.id("search");
    private static final By EMPTY_MESSAGE = By.id("empty-message");
    private static final By HOLDER = By.id("holder");
    private static final By TYPE = By.id("type");
    private static final By PREMIUM = By.id("premium");
    private static final By CREATE = By.id("create-button");
    private static final By FORM_ERRORS = By.cssSelector("#form-errors li");
    private static final By FORM_SUCCESS = By.id("form-success");
    private static final By LOGOUT = By.id("logout-button");

    private final WebDriver driver;
    private final WebDriverWait wait;

    public PoliciesPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    /** Loaded once the table has been filled from the API. */
    public PoliciesPage waitUntilLoaded() {
        wait.until(ExpectedConditions.urlContains("/policies.html"));
        wait.until(ExpectedConditions.presenceOfAllElementsLocatedBy(ROWS));
        return this;
    }

    public String signedInUser() {
        return driver.findElement(CURRENT_USER).getText();
    }

    public int rowCount() {
        return driver.findElements(ROWS).size();
    }

    public List<String> visibleIds() {
        return driver.findElements(ROWS).stream().map(r -> r.getDomAttribute("data-id")).toList();
    }

    public List<String> visibleHolders() {
        return driver.findElements(ROWS).stream()
                .map(r -> r.findElements(By.tagName("td")).get(1).getText()).toList();
    }

    public PoliciesPage search(String text) {
        WebElement box = driver.findElement(SEARCH);
        box.clear();
        box.sendKeys(text);
        return this;
    }

    public boolean emptyMessageShown() {
        return driver.findElement(EMPTY_MESSAGE).isDisplayed();
    }

    /** Fills and submits the form, then waits for either the success or the error message. */
    public PoliciesPage createPolicy(String holder, String type, String premium) {
        driver.findElement(HOLDER).sendKeys(holder);
        if (!type.isEmpty()) {
            new Select(driver.findElement(TYPE)).selectByValue(type);
        }
        driver.findElement(PREMIUM).sendKeys(premium);
        driver.findElement(CREATE).click();
        wait.until(ExpectedConditions.or(
                ExpectedConditions.visibilityOfElementLocated(FORM_SUCCESS),
                ExpectedConditions.visibilityOfElementLocated(FORM_ERRORS)));
        return this;
    }

    public String successMessage() {
        return driver.findElement(FORM_SUCCESS).getText();
    }

    public List<String> formErrors() {
        return driver.findElements(FORM_ERRORS).stream().map(WebElement::getText).toList();
    }

    /** Waits until the new row is rendered, since the table reloads after a create. */
    public PoliciesPage waitForRowCount(int expected) {
        wait.until(ExpectedConditions.numberOfElementsToBe(ROWS, expected));
        return this;
    }

    public PoliciesPage deletePolicy(String id) {
        By row = By.cssSelector("#policy-table tbody tr[data-id='" + id + "']");
        driver.findElement(row).findElement(By.className("delete-button")).click();
        wait.until(ExpectedConditions.invisibilityOfElementLocated(row));
        return this;
    }

    public LoginPage logout() {
        driver.findElement(LOGOUT).click();
        return new LoginPage(driver).waitUntilLoaded();
    }
}
