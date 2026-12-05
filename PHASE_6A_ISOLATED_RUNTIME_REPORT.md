# Phase 6A: Controlled Local Isolated Runtime Report

**Project:** NEC College Department Services Management System  
**Date:** `2026-12-05`

---

## 1. Runtime Configuration & Startup Verification

- **Command:** `cd backend; mvn spring-boot:run "-Dspring-boot.run.profiles=isolated-test"`
- **Active Spring Profile:** `isolated-test`
- **Effective MongoDB Database:** `collegeservices_test` on local `127.0.0.1:27017` (`STANDALONE`, zero Atlas fallback)
- **Startup Validation (`MongoAtlasConfigurationValidator`):**  
  `Isolated test MongoDB configuration verified (local-only database: collegeservices_test).`
- **Communication Provider State:**
  - `EmailService`: `EmailService initialized in ISOLATED / DISABLED mode (external SMTP & Apps Script delivery disabled).`
  - `PushService`: `WebPush Service: Disabled in isolated-test / non-push mode.`
  - `FcmService`: `FCM Service: Disabled in isolated-test / non-FCM mode.`
- **Backend Port:** `8080` (`Tomcat started on port 8080 (http)`)
- **Frontend Origin:** `http://localhost:5173` (Vite dev server)
- **Production Database Impact:** None (`collegeservices_db` on Atlas untouched).
