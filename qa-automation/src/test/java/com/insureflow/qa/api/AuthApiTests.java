package com.insureflow.qa.api;

import com.insureflow.qa.base.BaseTest;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;

public class AuthApiTests extends BaseTest {

    @BeforeMethod(alwaysRun = true)
    public void cleanData() {
        resetTestData();
    }

    @Test(groups = {"smoke", "regression"}, description = "Valid credentials return a bearer token")
    public void loginReturnsToken() {
        given().contentType("application/json")
                .body("{\"username\":\"agent\",\"password\":\"Agent@123\"}")
                .post("/api/auth/login")
                .then().statusCode(200)
                .body("username", equalTo("agent"))
                .body("token", matchesPattern("[0-9a-f-]{36}"));
    }

    @DataProvider(name = "badCredentials")
    public Object[][] badCredentials() {
        return new Object[][]{
                {"{\"username\":\"agent\",\"password\":\"wrong\"}"},
                {"{\"username\":\"nobody\",\"password\":\"Agent@123\"}"},
                {"{}"},
        };
    }

    @Test(groups = "regression", dataProvider = "badCredentials",
            description = "Wrong or missing credentials return 401")
    public void loginRejected(String body) {
        given().contentType("application/json").body(body)
                .post("/api/auth/login")
                .then().statusCode(401)
                .body("error", equalTo("invalid username or password"));
    }

    @DataProvider(name = "badAuth")
    public Object[][] badAuth() {
        return new Object[][]{
                {"no header", null},
                {"unknown token", "Bearer 00000000-0000-0000-0000-000000000000"},
        };
    }

    @Test(groups = "regression", dataProvider = "badAuth",
            description = "Policy endpoints reject requests without a valid token")
    public void policiesRequireValidToken(String caseName, String header) {
        RequestSpecification request = given();
        if (header != null) {
            request.header("Authorization", header);
        }
        request.get("/api/policies")
                .then().statusCode(401)
                .body("error", equalTo("missing or invalid token"));
    }
}
