package com.insureflow.qa.base;

import com.insureflow.portal.PortalServer;
import io.restassured.RestAssured;
import io.restassured.config.JsonConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.path.json.config.JsonPathConfig;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

import static io.restassured.RestAssured.given;

/**
 * Starts the portal once per suite on a free port, so the suite needs no external
 * environment and never collides with something already running on 8080.
 */
public abstract class BaseTest {

    public static final String USERNAME = "agent";
    public static final String PASSWORD = "Agent@123";

    private static PortalServer server;
    protected static String baseUrl;

    @BeforeSuite(alwaysRun = true)
    public void startPortal() throws Exception {
        if (server != null) {
            return;
        }
        server = new PortalServer(0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.port();
        RestAssured.baseURI = baseUrl;
        RestAssured.config = RestAssuredConfig.config().jsonConfig(
                JsonConfig.jsonConfig().numberReturnType(JsonPathConfig.NumberReturnType.DOUBLE));
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    @AfterSuite(alwaysRun = true)
    public void stopPortal() {
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    /** Test data management: every test starts from the same three seed policies. */
    protected static void resetTestData() {
        given().post("/api/test/reset").then().statusCode(204);
    }

    protected static String loginAndGetToken() {
        return given()
                .contentType("application/json")
                .body("{\"username\":\"" + USERNAME + "\",\"password\":\"" + PASSWORD + "\"}")
                .post("/api/auth/login")
                .then().statusCode(200)
                .extract().path("token");
    }
}
