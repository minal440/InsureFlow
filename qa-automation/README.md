# InsureFlow QA Automation (`qa-automation/`)

A test automation framework in **Java** for an insurance policy portal, covering the **web UI** (Selenium WebDriver) and the **REST API** (REST Assured). It runs on **TestNG**, builds with **Maven** and runs in **GitHub Actions** on every push.

This module sits inside the InsureFlow repo, next to the core Java services and their JUnit tests. It has its own Maven build and its own workflow (`.github/workflows/qa-automation.yml`), so the main build is unaffected. The portal under test is part of this module, so the suite is self-contained: no shared test environment and no flaky third-party demo site.

## Tech stack

| Area | Tools |
|---|---|
| Language and build | Java 17, Maven |
| UI automation | Selenium WebDriver 4, Page Object Model, explicit waits, headless Chrome |
| API automation | REST Assured 5, Hamcrest matchers |
| Test framework | TestNG: groups (smoke / regression), DataProviders, suite XML |
| CI/CD | GitHub Actions: smoke stage, full regression, report and screenshot artifacts |

## What is tested (36 test cases)

**UI: 16 cases** (`src/test/java/.../ui`)
- Login: valid sign-in, 4 invalid or empty credential cases (DataProvider), the protected page redirects when signed out, sign-out ends the session
- Policies: create a policy, 4 validation-error cases (DataProvider), search by holder, empty-search state, delete, and a **cross-layer check** (a policy created in the UI is verified through the API)

**API: 20 cases** (`src/test/java/.../api`)
- Auth: token issued; 3 rejected logins; 2 unauthorised-access cases (no token, unknown token)
- Policies: list, response contract and response time, create → 201 + `Location`, **7 negative validation cases** (blank, missing and too-long holder; invalid type; zero, string and over-limit premium) each confirming nothing was stored, malformed JSON → 400, unknown ID → 404, delete → 204 then 404, reset restores seed data

## Framework design

```
src/main/java/com/insureflow/portal/   application under test (JDK HttpServer, web UI + REST API)
src/test/java/com/insureflow/qa/
  base/   BaseTest (starts the portal on a free port), BaseUiTest, DriverFactory
  pages/  LoginPage, PoliciesPage (Page Object Model)
  ui/     LoginUiTests, PolicyUiTests
  api/    AuthApiTests, PolicyApiTests
src/test/resources/   testng.xml (full suite), smoke.xml (smoke group only)
```

- **Page Object Model:** tests call page methods (`loginAs`, `createPolicy`) and never touch locators, so a UI change is fixed in one place.
- **Explicit waits only:** no `Thread.sleep` and no implicit waits. The pages wait for real conditions, such as the table being filled from the API.
- **Test data management:** every test resets the portal to the same three seed policies, so tests are independent and can run in any order.
- **Failure evidence:** a failed UI test saves a screenshot to `target/screenshots/`, and CI uploads it with the TestNG reports.
- **Thread-safe drivers:** `ThreadLocal<WebDriver>` keeps one browser per thread, ready for parallel runs.

## Run it

Requires Java 17+, Maven and Google Chrome (Selenium Manager downloads the matching driver). Run from this folder:

```bash
cd qa-automation
```

```bash
mvn test                                         # full suite, headless
mvn test -Dsuite=src/test/resources/smoke.xml    # smoke tests only
mvn test -Dheadless=false                        # watch the browser
mvn compile exec:java                            # explore the portal at http://localhost:8080 (agent / Agent@123)
```

Reports: `target/surefire-reports/index.html`
