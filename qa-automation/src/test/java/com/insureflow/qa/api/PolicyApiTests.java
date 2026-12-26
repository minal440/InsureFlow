package com.insureflow.qa.api;

import com.insureflow.qa.base.BaseTest;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.oneOf;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.not;

public class PolicyApiTests extends BaseTest {

    private RequestSpecification spec;

    @BeforeMethod(alwaysRun = true)
    public void cleanDataAndSignIn() {
        resetTestData();
        spec = new RequestSpecBuilder()
                .addHeader("Authorization", "Bearer " + loginAndGetToken())
                .setContentType(ContentType.JSON)
                .build();
    }

    @Test(groups = {"smoke", "regression"}, description = "The list returns the three seed policies")
    public void listReturnsSeedPolicies() {
        given().spec(spec).get("/api/policies")
                .then().statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", hasSize(3))
                .body("id", contains("P1001", "P1002", "P1003"));
    }

    @Test(groups = "regression", description = "Every policy matches the response contract")
    public void policiesMatchContract() {
        given().spec(spec).get("/api/policies")
                .then().statusCode(200)
                .time(lessThan(2000L))
                .body("$", everyItem(hasKey("id")))
                .body("$", everyItem(hasKey("holder")))
                .body("$", everyItem(hasKey("premium")))
                .body("type", everyItem(oneOf("MOTOR", "HEALTH", "TRAVEL")))
                .body("status", everyItem(equalTo("ACTIVE")));
    }

    @Test(groups = {"smoke", "regression"}, description = "Create returns 201 with a Location that resolves")
    public void createReturns201AndLocation() {
        String location = given().spec(spec)
                .body("{\"holder\":\"Kiran Rao\",\"type\":\"MOTOR\",\"premium\":8200.75}")
                .post("/api/policies")
                .then().statusCode(201)
                .body("id", equalTo("P1004"))
                .body("status", equalTo("ACTIVE"))
                .extract().header("Location");

        given().spec(spec).get(location)
                .then().statusCode(200)
                .body("holder", equalTo("Kiran Rao"))
                .body("premium", equalTo(8200.75));
    }

    @DataProvider(name = "invalidBodies")
    public Object[][] invalidBodies() {
        String longName = "A".repeat(61);
        return new Object[][]{
                {"{\"holder\":\"  \",\"type\":\"MOTOR\",\"premium\":100}", "holder is required"},
                {"{\"type\":\"MOTOR\",\"premium\":100}", "holder is required"},
                {"{\"holder\":\"" + longName + "\",\"type\":\"MOTOR\",\"premium\":100}",
                        "holder must be at most 60 characters"},
                {"{\"holder\":\"Kiran\",\"type\":\"LIFE\",\"premium\":100}", "type must be MOTOR, HEALTH or TRAVEL"},
                {"{\"holder\":\"Kiran\",\"type\":\"MOTOR\",\"premium\":0}", "premium must be a number greater than 0"},
                {"{\"holder\":\"Kiran\",\"type\":\"MOTOR\",\"premium\":\"100\"}", "premium must be a number greater than 0"},
                {"{\"holder\":\"Kiran\",\"type\":\"MOTOR\",\"premium\":10000001}", "premium must not exceed 10000000"},
        };
    }

    @Test(groups = "regression", dataProvider = "invalidBodies",
            description = "Invalid bodies return 400 with the specific validation error and store nothing")
    public void createRejectsInvalidBody(String body, String expectedError) {
        given().spec(spec).body(body)
                .post("/api/policies")
                .then().statusCode(400)
                .body("errors", hasItem(expectedError));

        given().spec(spec).get("/api/policies").then().body("$", hasSize(3));
    }

    @Test(groups = "regression", description = "Malformed JSON returns 400, not a server error")
    public void malformedJsonReturns400() {
        given().spec(spec).body("{\"holder\":")
                .post("/api/policies")
                .then().statusCode(400);
    }

    @Test(groups = "regression", description = "An unknown policy ID returns 404")
    public void unknownPolicyReturns404() {
        given().spec(spec).get("/api/policies/P9999")
                .then().statusCode(404)
                .body("error", equalTo("policy P9999 not found"));
    }

    @Test(groups = "regression", description = "A deleted policy is gone, and a second delete returns 404")
    public void deleteRemovesPolicy() {
        given().spec(spec).delete("/api/policies/P1001").then().statusCode(204);

        given().spec(spec).get("/api/policies/P1001").then().statusCode(404);
        given().spec(spec).delete("/api/policies/P1001").then().statusCode(404);
        given().spec(spec).get("/api/policies").then().body("id", not(hasItem("P1001")));
    }

    @Test(groups = "regression", description = "Reset restores the seed data (test data management)")
    public void resetRestoresSeedData() {
        given().spec(spec).delete("/api/policies/P1001").then().statusCode(204);
        resetTestData();

        given().spec(spec).get("/api/policies").then().statusCode(401); // reset also signs everyone out
        cleanDataAndSignIn();
        given().spec(spec).get("/api/policies").then().body("id", contains("P1001", "P1002", "P1003"));
    }
}
