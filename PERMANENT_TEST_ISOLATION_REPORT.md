# Permanent Test Isolation Report

**Project:** NEC College Department Services Management System  
**Scope:** Permanent test isolation preventing Maven test runs from reaching production MongoDB Atlas (`collegeservices_db`) or dispatching external emails, WebPush, or FCM notifications.

---

## 1. Implemented Isolation Controls

1. **Dedicated `isolated-test` Spring Profile:**
   - Added `backend/src/main/resources/application-isolated-test.properties` and `backend/src/test/resources/application-isolated-test.properties`.
   - Configures `spring.data.mongodb.uri=mongodb://127.0.0.1:27017/collegeservices_test` (local MongoDB only) and sets `app.mail.enabled=false`, `app.mail.provider=disabled`, `app.push.enabled=false`, `app.fcm.enabled=false`, and blank Apps Script / VAPID / Firebase credentials.
2. **Default Maven Surefire Activation (`backend/pom.xml`):**
   - Configured `maven-surefire-plugin` with `<spring.profiles.active>isolated-test</spring.profiles.active>` so unrestricted `mvn test` automatically activates `isolated-test`.
3. **Startup URI & Database Guards (`MongoAtlasConfigurationValidator.java`):**
   - Preserved production validation (`validateMongoUri`) unchanged for default/production runs.
   - Added `validateIsolatedTestUri` when `isolated-test` is active: rejects `mongodb+srv://`, rejects `mongodb.net`, rejects non-local hosts, rejects `/collegeservices_db`, and requires `/collegeservices_test`.
4. **Communication Provider Guards (`EmailService.java`, `PushService.java`, `FcmService.java`):**
   - In `isolated-test` mode (or when `app.*.enabled=false`), `EmailService` forces `mailEnabled=false` and `dynamicMailSender=null`, `PushService` skips `webPushClient` initialization, and `FcmService` skips Firebase initialization.
5. **Atlas-Only Connectivity Test Guard (`AtlasReadOnlyConnectivityTest.java`):**
   - Added JUnit `Assumptions.assumeFalse` when `isolated-test` is active so the Atlas-only smoke check skips safely under `mvn test` without touching Atlas.

---

## 2. Runtime Verification Results (`task-305`)

Executed `mvn test "-Dtest=MongoAtlasConfigurationValidatorTest,AtlasAuthenticationEndpointVerificationTest,AtlasReadOnlyConnectivityTest"` without `-Dspring.profiles.active` (defaulting automatically via Surefire):

- **Active Profile:** `"isolated-test"`
- **MongoDB Connection:** `127.0.0.1:27017` (`STANDALONE`, `collegeservices_test`) — zero Atlas connections.
- **Validator Unit Tests (`MongoAtlasConfigurationValidatorTest`):** `9` run, `0` failures, `0` errors (verified `isolated-test` rejects `mongodb+srv://...` and `/collegeservices_db`, accepts `/collegeservices_test`, and production mode rules remain intact).
- **Endpoint Verification (`AtlasAuthenticationEndpointVerificationTest`):** `2` run, `0` failures, `0` errors against local `collegeservices_test`.
- **Atlas-Only Smoke Check (`AtlasReadOnlyConnectivityTest`):** `1` skipped via `Assumptions.assumeFalse` in `isolated-test` mode.
- **Communication Providers Logged:**
  - `EmailService initialized in ISOLATED / DISABLED mode (external SMTP & Apps Script delivery disabled).`
  - `WebPush Service: Disabled in isolated-test / non-push mode.`
  - `FCM Service: Disabled in isolated-test / non-FCM mode.`
