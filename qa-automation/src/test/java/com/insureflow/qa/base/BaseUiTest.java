package com.insureflow.qa.base;

import com.insureflow.qa.pages.LoginPage;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Fresh data and a fresh browser for every UI test; a screenshot is saved for every failure. */
public abstract class BaseUiTest extends BaseTest {

    protected WebDriver driver;

    @BeforeMethod(alwaysRun = true)
    public void setUpBrowser() {
        resetTestData();
        driver = DriverFactory.start();
    }

    @AfterMethod(alwaysRun = true)
    public void tearDownBrowser(ITestResult result) {
        try {
            if (result.getStatus() == ITestResult.FAILURE && driver != null) {
                saveScreenshot(result);
            }
        } finally {
            DriverFactory.quit();
        }
    }

    protected LoginPage openLoginPage() {
        return new LoginPage(driver).open(baseUrl);
    }

    private void saveScreenshot(ITestResult result) {
        try {
            Path dir = Path.of("target", "screenshots");
            Files.createDirectories(dir);
            String name = result.getTestClass().getRealClass().getSimpleName() + "_"
                    + result.getMethod().getMethodName() + "_" + System.currentTimeMillis() + ".png";
            Path src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE).toPath();
            Files.copy(src, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("Screenshot saved: " + dir.resolve(name));
        } catch (IOException | RuntimeException e) {
            System.out.println("Could not save screenshot: " + e.getMessage());
        }
    }
}
