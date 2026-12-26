package com.insureflow.qa.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/** Page Object for the sign-in page. Tests talk to pages, never to raw locators. */
public class LoginPage {

    private static final By USERNAME = By.id("username");
    private static final By PASSWORD = By.id("password");
    private static final By SUBMIT = By.id("login-button");
    private static final By ERROR = By.id("login-error");

    private final WebDriver driver;
    private final WebDriverWait wait;

    public LoginPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    public LoginPage open(String baseUrl) {
        driver.get(baseUrl + "/login.html");
        return waitUntilLoaded();
    }

    public LoginPage waitUntilLoaded() {
        wait.until(ExpectedConditions.elementToBeClickable(SUBMIT));
        return this;
    }

    public PoliciesPage loginAs(String username, String password) {
        submit(username, password);
        return new PoliciesPage(driver).waitUntilLoaded();
    }

    /** Submits credentials that should be rejected and returns the error shown. */
    public String loginExpectingError(String username, String password) {
        submit(username, password);
        return wait.until(ExpectedConditions.visibilityOfElementLocated(ERROR)).getText();
    }

    public boolean isDisplayed() {
        return driver.getCurrentUrl().endsWith("/login.html")
                && !driver.findElements(SUBMIT).isEmpty();
    }

    private void submit(String username, String password) {
        type(USERNAME, username);
        type(PASSWORD, password);
        driver.findElement(SUBMIT).click();
    }

    private void type(By locator, String text) {
        WebElement field = driver.findElement(locator);
        field.clear();
        field.sendKeys(text);
    }
}
