# Backend Test Execution Safety Audit

## Executive Summary & Classification

**Classification:** **UNSAFE** — *Evidence of production database access/writes and external email dispatch.*

A read-only audit of `backend/target/surefire-reports/` and the Maven execution logs (`task-168.log` for `mvn test "-Dtest=!CollegeServicesApplicationTests,!AtlasVerificationTest"`, and `task-141.log` for the preceding `mvn test`) shows that the 438-test execution reported in `SEMINAR_INSPECTION_POST_FIX_REGRESSION_REPORT.md` was **not** isolated to unit tests:

1. **Production MongoDB Atlas (`collegeservices_db`) was accessed and modified:** Four `@SpringBootTest` integration test classes were not excluded by `-Dtest` and ran under the `default` Spring profile, connecting to the live Atlas cluster (`*.tzw0cfl.mongodb.net:27017`). Two of them (`ElectricalIssueLifecycleEndToEndAuditTest` and `ResourceManagementIntegrationVerificationTest`) performed write/save/delete operations on `users`, `electrical_issue_requests`, and `email_deduplication_claims`.
2. **External SMTP emails were dispatched:** During `ElectricalIssueLifecycleEndToEndAuditTest`, `EmailService` (configured with `LOCAL` provider, `smtp.gmail.com:587`) sent real SMTP messages (`[SMTP_ACCEPTED]`) for `ECE-ELEC-0004` to `ao@nrtec.in` and `audit_tech_1@test.nec.edu`.
3. **Push notifications were disabled:** Both WebPush (`VAPID private key is not configured`) and FCM (`No Firebase credentials provided`) were disabled during startup, so no push notifications were sent.

---

## 1. Comparison with Known Integration Tests (`@SpringBootTest`)

All 7 `@SpringBootTest` classes in `backend/src/test/java` were audited:

| Test Class | Execution Status in `task-168` (`438` tests) | Atlas / External Service Behavior |
|---|---|---|
| `AtlasVerificationTest` | **Excluded** via `!AtlasVerificationTest` (also `@Disabled` / skipped in `task-141`) | Not executed in `task-168`. |
| `CollegeServicesApplicationTests` | **Excluded** via `!CollegeServicesApplicationTests` (ran in `task-141`: 39 tests, 1 failure, 28 errors) | Not executed in `task-168`. |
| `SingleRealEmailSmokeTest` | **Skipped** (`1` test, `@Disabled`) | Not executed. |
| `AtlasAuthenticationEndpointVerificationTest` | **Executed** (`2` tests, `0` failures, `0` errors) | Connected to live Atlas `collegeservices_db` (read-only health & invalid-login checks via `MockMvc`). |
| `AtlasReadOnlyConnectivityTest` | **Executed** (`1` test, `0` failures, `0` errors) | Connected to live Atlas `collegeservices_db` (read-only check of `spring.data.mongodb.uri` starting with `mongodb+srv://`, database name, and collection names). |
| `ElectricalIssueLifecycleEndToEndAuditTest` | **Executed** (`4` tests, `0` failures, `0` errors) | **Connected to live Atlas `collegeservices_db` with writes:** created/saved test `User` records, created/reassigned/cancelled `ElectricalIssueRequest` records (`ECE-ELEC-0004`, `TEST-ELEC-AO-01`), wrote `email_deduplication_claims`, deleted created test IDs in `@AfterEach`, and **dispatched real SMTP emails** via `EmailService`. |
| `ResourceManagementIntegrationVerificationTest` | **Executed** (`11` tests, `0` failures, `0` errors) | **Connected to live Atlas `collegeservices_db` with writes:** called `userRepository.save(u)` for 6 test users (`ao_user`, `creator_user`, `mod_user`, `super_ao_user`, `ao_seminar_admin`, `creator_seminar_user`) and executed `MockMvc` requests against Atlas-backed repositories. |

*(Note: All remaining 38 executed test classes — 419 tests — are pure Mockito/MockMvc unit tests without `@SpringBootTest`.)*

---

## 2. Actual Connection & Side-Effect Evidence (`task-168.log`)

- **Active Spring Profile:** `default` (`No active profile set, falling back to 1 default profile: "default"`).
- **MongoDB Connection String / `MONGODB_URI`:** `spring.data.mongodb.uri` (`mongodb+srv://...`, credentials redacted) was loaded in the `default` profile and validated by `MongoAtlasConfigurationValidator` (`MongoDB Atlas connection configuration verified successfully (Atlas-only architecture, database: collegeservices_db)`). `AtlasReadOnlyConnectivityTest` explicitly asserted `configuredUri.startsWith("mongodb+srv://")` and `dbName == "collegeservices_db"`.
- **Atlas Cluster Connectivity:** `org.mongodb.driver.cluster` logged discovered Atlas shard servers (`ac-c1vogye-shard-00-*.tzw0cfl.mongodb.net:27017`).
- **Repository Writes:**
  - `EmailDeduplicationService` logged `Acquired new email claim for key=ECE-ELEC-0004:GENERAL_NOTIFICATION:...` and `Marked claim ... as COMPLETED`.
  - `ElectricalIssueService` logged `Electrical issue request created: ECE-ELEC-0004 with status UNASSIGNED`.
  - `ResourceManagementIntegrationVerificationTest` executed `saveOrUpdateUser(...)` via `UserRepository.save(...)`.
- **Email Sending:**
  - `EmailService` initialized with `Active provider: LOCAL`, `SMTP active: host=smtp.gmail.com:587, sender=collegeservice2026@gmail.com`.
  - Logged `[SMTP_ACCEPTED]` for `ao@nrtec.in` (Subject: `[NEC Services] Unassigned Electrical Issue (HIGH) (ECE-ELEC-0004)`) and `audit_tech_1@test.nec.edu` (Subject: `[NEC Services] Electrical Issue Reported (ECE-ELEC-0004)`).
- **Push Notifications:**
  - `PushService`: `WebPush Service: VAPID private key is not configured. Web push notifications disabled.`
  - `FcmService`: `FCM Service: No Firebase credentials provided. FCM push notifications disabled.`

---

## 3. Exact List of All 438 Executed Tests (Grouped by Test Class)

Derived directly from the 43 Surefire XML reports in `backend/target/surefire-reports/` generated during `task-168` (`2026-12-05T16:09:51` – `16:12:00` IST). Excluded classes (`AtlasVerificationTest`, `CollegeServicesApplicationTests`) are omitted from this 438-test list.

Total classes: 43, Total tests: 438, Skipped: 1

#### com.nec.collegeservices.ElectricalIssueLifecycleEndToEndAuditTest (4 tests, 0 failures, 0 errors, 0 skipped, 17.892s)
- testAOAdminAdministrativeGovernance
- testSecurityIsolationForTechnician
- testCreatorRoleDeniedAccess
- testCompleteLifecycleWorkflow

#### com.nec.collegeservices.ResourceManagementIntegrationVerificationTest (11 tests, 0 failures, 0 errors, 0 skipped, 32.157s)
- testMultiRoleAOAdminAndCreatorHasAccess
- testAccommodationRoomLifecycle
- testModuleAdminAndDeptUserDenied
- testStationeryItemLifecycle
- testAOAdminHasAccess
- testMultiRoleAOAdminAndSeminarAdminHasAccess
- testMultiRoleCreatorAndSeminarAdminWithoutAOAdminIsDenied
- testCreatorAloneIsDenied
- testSafeDeleteReferencedHallBlocked
- testSeminarHallLifecycle
- testTransportVehicleLifecycle

#### com.nec.collegeservices.config.AtlasAuthenticationEndpointVerificationTest (2 tests, 0 failures, 0 errors, 0 skipped, 36.644s)
- testAuthEndpoint_invalidCredentialsRejected
- testHealthEndpoint

#### com.nec.collegeservices.config.AtlasReadOnlyConnectivityTest (1 tests, 0 failures, 0 errors, 0 skipped, 13.934s)
- testAtlasReadOnlyConnectivity

#### com.nec.collegeservices.config.MongoAtlasConfigurationValidatorTest (6 tests, 0 failures, 0 errors, 0 skipped, 0.042s)
- testMissingUri_fails
- testValidAtlasUri_succeeds
- testWrongDatabaseName_fails
- testBlankUri_fails
- testLocalhostUri_fails
- testLoopbackIpUri_fails

#### com.nec.collegeservices.controller.AdminEmailTestControllerTest (12 tests, 0 failures, 0 errors, 0 skipped, 8.197s)
- unauthenticatedRequest_isRejectedWith401
- conclusiveFailureBeforeDispatch_doesNotBlockCorrectedAttemptOnNewInstance
- electricianUser_isRejectedWith403
- departmentUser_isRejectedWith403
- existingEmailLogClaim_blocksDispatchWith409
- providerFailure_preservesClaim_doesNotResetGuard
- timeoutException_preservesClaim_doesNotResetGuard
- duplicateDispatch_isRejectedWith409
- ambiguousTimeout_followedByNewInstanceRestart_remainsPermanentlyBlocked
- aoAdmin_dispatchesTestAttachment_success
- disabledFeatureFlag_isRejectedWith403
- arbitraryRecipient_isRejectedWith400

#### com.nec.collegeservices.controller.AdminUserValidationTest (10 tests, 0 failures, 0 errors, 0 skipped, 0.62s)
- testUpdateUserDTO_validCoEmail_passes
- testAdminUserService_rejectsInvalidEmail
- testUpdateUserDTO_nullEmail_passesValidation
- testUpdateUserDTO_truncatedTld_fails
- testUpdateUserDTO_invalidFormat_fails
- testAdminUserService_preservesEmailWhenOmitted
- testUpdateUserDTO_emptyString_passesValidation
- testUpdateUserDTO_validInstitutionalEmail_passes
- testAdminUserService_normalizesAndUpdatesValidEmail
- testUpdateUserDTO_quotedEmail_fails

#### com.nec.collegeservices.controller.ElectricalIssueControllerTest (9 tests, 0 failures, 0 errors, 0 skipped, 0.33s)
- testCancelRequest_Returns200
- testCreateRequest_Returns201
- testReassignRequest_Returns200
- testGetAllRequests_Returns200
- testAcceptRequest_Returns200
- testReopenRequest_Returns200
- testCompleteRequest_Returns200
- testGetAssignedRequests_Returns200
- testGetMyRequests_Returns200

#### com.nec.collegeservices.controller.HealthControllerTest (3 tests, 0 failures, 0 errors, 0 skipped, 3.03s)
- getHealth_returns200WithoutAuth
- protectedEndpoints_remainProtectedWithoutAuth
- headHealth_returns200WithoutAuth

#### com.nec.collegeservices.controller.PushControllerFcmTest (3 tests, 0 failures, 0 errors, 0 skipped, 0.274s)
- testRegisterDeviceToken_UnauthenticatedRejection
- testRegisterDeviceToken_UsesAuthenticatedPrincipal
- testUnregisterDeviceToken_UsesAuthenticatedPrincipal

#### com.nec.collegeservices.controller.ResourceControllersTest (5 tests, 0 failures, 0 errors, 0 skipped, 1.055s)
- testTransportControllerCRUD
- testAccommodationControllerCRUD
- testSeminarControllerCRUD
- testSeminarControllerActiveHalls
- testStationeryControllerCRUD

#### com.nec.collegeservices.controller.SeminarHallConditionControllerTest (5 tests, 0 failures, 0 errors, 0 skipped, 2.374s)
- testCoordinatorUpdateCondition_AssignedHall_Success
- testLegacyStatusRoute_Success
- testDepartmentUser_UpdateCondition_Forbidden
- testUnauthenticated_UpdateCondition_Unauthorized
- testCoordinatorUpdateCondition_UnassignedHall_Forbidden

#### com.nec.collegeservices.controller.TestFixtureConditionalRegistrationTest (7 tests, 0 failures, 0 errors, 0 skipped, 0.401s)
- testFixtureController_falseProperty_notRegistered
- testNonAdminInvocation_denied
- testNormalControllers_remainAvailable
- testPreAuthorizeAnnotations_enforcedOnEndpoints
- testAdminInvocation_succeeds
- testFixtureController_absentProperty_notRegistered
- testFixtureController_trueProperty_registered

#### com.nec.collegeservices.model.ElectricalIssueModelAndPersistenceTest (5 tests, 0 failures, 0 errors, 0 skipped, 1.006s)
- testRequestIdServiceIntegration
- testStatusAndPriorityValidation
- testModelInitializationAndDefaults
- testRepositoryQuerySignatures
- testStatusHistoryTimeline

#### com.nec.collegeservices.security.CorsSecurityHardeningTest (10 tests, 0 failures, 0 errors, 0 skipped, 0.037s)
- testProductionCorsSource_rejectsArbitraryOrigin
- testUnrelatedOrigin_remainsRejected
- testProductionCorsSource_acceptsApprovedOrigins
- testLocalCorsSource_acceptsLocalDev
- testCorsPolicyIntegrity
- testExactRenderFrontendOrigin_isAccepted
- testProductionOrigins_strictAllowlist
- testLocalDevelopmentOrigins
- testProductionCorsSource_rejectsLocalOrigin
- testCustomOriginsExtendBaseOrigins

#### com.nec.collegeservices.security.JwtSecretEnforcementTest (11 tests, 0 failures, 0 errors, 0 skipped, 0.543s)
- testLocalDevelopmentWithDefaultSecret_succeeds
- testLocalDevelopmentWithBlankSecret_fallsBackToDefault
- testInitLifecycle_succeedsWhenProductionHasStrongSecret
- testDefaultRepositorySecretInProduction_failsStartup
- testValidProductionSecret_succeeds
- testMissingSecretInProduction_failsStartup
- testInsecurePlaceholderInProduction_failsStartup
- testInitLifecycle_failsWhenProductionHasDefaultSecret
- testBlankSecretInProduction_failsStartup
- testShortSecretInProduction_failsStartup
- testProductionEnvironmentTriggers

#### com.nec.collegeservices.service.AdminSelfApprovalTest (12 tests, 0 failures, 0 errors, 0 skipped, 1.725s)
- testAOAdminCanApproveOwnSeminarBooking
- testSeminarNonAdminCannotApproveOwnBooking
- testAccommodationAdminCanApproveOwnRequest
- testSeminarAdminCanApproveOwnBooking
- testMealAdminCanApproveOwnRequest
- testStationeryAdminCanApproveOwnRequest
- testAccommodationNonAdminCannotSelfApprove
- testTransportAdminCanApproveOwnRequest
- testMealNonAdminCannotSelfApprove
- testStationeryNonAdminCannotSelfApprove
- testSeminarApprovalConflictPreventionStillWorks
- testTransportNonAdminCannotSelfApprove

#### com.nec.collegeservices.service.AdminUserDepartmentValidationTest (10 tests, 0 failures, 0 errors, 0 skipped, 0.229s)
- testCreateUserWithITDepartment
- testUpdateUnassignedUserKeepsNullDepartment
- testGeneratorOperatorAllowsNoDepartment
- testUpdateDepartmentUserToEmptyThrows
- testCreateUserWithCSDSDepartment
- testElectricianAllowsNoDepartment
- testDepartmentHODRejectsNoneDepartment
- testFilterByUnassigned
- testDepartmentUserRequiresDepartment
- testSeminarTechnicianAllowsNoDepartment

#### com.nec.collegeservices.service.AoAdminNotificationIsolationTest (11 tests, 0 failures, 0 errors, 0 skipped, 0.291s)
- testCallSite4_WardenAccommodationApproval
- testCallSite3_SingleAccommodation
- testDefenseInDepth_OperationalWithoutUserId
- testCallSite1_DualAccommodation
- testDefenseInDepth_ExecutiveNotification
- testCallSite7_ReopenedElectricalIssue
- testCallSite5_UnassignedElectricalIssue
- testCallSite8_NewSeminarHallRequest
- testDepartmentHodIsolation
- testCallSite6_CompletedElectricalIssue
- testCallSite2_RecurringAccommodation

#### com.nec.collegeservices.service.CoordinatorAndInspectionRemediationTest (3 tests, 0 failures, 0 errors, 0 skipped, 0.391s)
- testBidirectionalCoordinatorResolutionFallback
- testPostEventInspectionStampsTechnician
- testEmailServiceSkipsInspectionReportGenericEmail

#### com.nec.collegeservices.service.DepartmentEmailNotificationTest (6 tests, 0 failures, 0 errors, 0 skipped, 0.338s)
- testHodRecipientResolutionForDepartmentApprovalEvent
- testSmtpFailureRecordsFailedAndDoesNotThrow
- testInactiveHodIsExcludedFromResolution
- testMultipleRecipientsWithoutDuplicatesAndExcludesTo
- testSmtpSuccessRecordsSmtpAcceptedAndMessageId
- testElectricianAndGeneratorOperatorDoNotReceiveGlobalOrHodCc

#### com.nec.collegeservices.service.DynamicResourceManagementTest (19 tests, 0 failures, 0 errors, 0 skipped, 0.378s)
- testDeleteSeminarHallWithoutBookingsSucceeds
- testCreatorCannotManageAccommodationRooms
- testDynamicHallLookup
- testDeleteVehicleReferencedFails
- testCreateSeminarHallByUnauthorizedRolesThrows403
- testStationeryItemAuthorization
- testCreatorCannotManageVehicles
- testCreatorCannotManageSeminarHalls
- testCreatorCannotManageStationeryItems
- testTransportDuplicateRegistration
- testCreateSeminarHallDuplicateValidation
- testTransportVehicleAuthorization
- testAccommodationActiveRoomsFilter
- testStationeryDuplicateValidation
- testDeleteStationeryItemReferencedFails
- testDeleteSeminarHallReferencedFails
- testCreateSeminarHallByAOAdmin
- testDeleteAccommodationRoomReferencedFails
- testAccommodationRoomAuthorization

#### com.nec.collegeservices.service.ElectricalIssueServiceTest (15 tests, 0 failures, 0 errors, 0 skipped, 0.162s)
- testCreateRequest_MultipleElectricians_Unassigned
- testCreateRequest_SingleElectrician_AutoAssigned
- testRejectionFlow
- testCreateRequest_UnauthorizedRole_AccessDenied
- testElectricianRequestIsolation
- testTechnicianRequestIsolation
- testNormalLifecycleFlow
- testCreateRequest_ValidationFailures
- testNotificationFailureResilience
- testInvalidTransitions
- testReopenFlow
- testCreateRequest_ZeroElectricians_Unassigned
- testAdminReassignAndCancel
- testCreateRequest_ConflictRequestId
- testAdminOverrideStatus

#### com.nec.collegeservices.service.EmailDeduplicationServiceTest (14 tests, 0 failures, 0 errors, 0 skipped, 0.529s)
- testAtomicAcquisitionSuccess
- testCompleteClaim_StaleOwnerRejected
- testReleaseClaim_Success
- testReleaseClaim_StaleOwnerRejected
- testCompleteClaim_Success
- testCollisionWithAmbiguousClaim
- testConcurrentExpiredLeaseRecovery_SecondWorkerLoses
- testDatabaseFailure_FailsClosed
- testCollisionWithCompletedClaim
- testCollisionWithActiveLiveClaim
- testValidateOwnership
- testExpiredLeaseRecovery_Success
- testMarkAmbiguous_Success
- testTtlIndexInitialization

#### com.nec.collegeservices.service.EmailRecipientValidatorTest (50 tests, 0 failures, 0 errors, 0 skipped, 0.281s)
- testValidateAndNormalizeSecondaryListNullSafe
- testNormalizeEmail
- testValidateAndNormalizeSecondaryList
- testQuoteCharactersRejected(String)[1]
- testQuoteCharactersRejected(String)[2]
- testQuoteCharactersRejected(String)[3]
- testQuoteCharactersRejected(String)[4]
- testQuoteCharactersRejected(String)[5]
- testQuoteCharactersRejected(String)[6]
- testQuoteCharactersRejected(String)[7]
- testQuoteCharactersRejected(String)[8]
- testQuoteCharactersRejected(String)[9]
- testQuoteCharactersRejected(String)[10]
- testQuoteCharactersRejected(String)[11]
- testQuoteCharactersRejected(String)[12]
- testQuoteCharactersRejected(String)[13]
- testQuoteCharactersRejected(String)[14]
- testInvalidRecipients(String)[1]
- testInvalidRecipients(String)[2]
- testInvalidRecipients(String)[3]
- testInvalidRecipients(String)[4]
- testInvalidRecipients(String)[5]
- testInvalidRecipients(String)[6]
- testInvalidRecipients(String)[7]
- testInvalidRecipients(String)[8]
- testInvalidRecipients(String)[9]
- testInvalidRecipients(String)[10]
- testInvalidRecipients(String)[11]
- testInvalidRecipients(String)[12]
- testInvalidRecipients(String)[13]
- testInvalidRecipients(String)[14]
- testInvalidRecipients(String)[15]
- testNullRecipient
- testValidateSecondaryRecipientsCategorization
- testValidRecipients(String)[1]
- testValidRecipients(String)[2]
- testValidRecipients(String)[3]
- testValidRecipients(String)[4]
- testValidRecipients(String)[5]
- testValidRecipients(String)[6]
- testValidRecipients(String)[7]
- testValidRecipients(String)[8]
- testValidRecipients(String)[9]
- testValidRecipients(String)[10]
- testValidRecipients(String)[11]
- testValidRecipients(String)[12]
- testValidRecipients(String)[13]
- testValidRecipients(String)[14]
- testValidRecipients(String)[15]
- testValidateAndNormalizePrimary

#### com.nec.collegeservices.service.EmailServiceDeduplicationIntegrationTest (10 tests, 0 failures, 0 errors, 0 skipped, 0.909s)
- testSendSingleEmail_BlocksDuplicateAmbiguous
- testSendEmailWithAttachment_AcquiresAndCompletesClaimOnSuccess
- testSendSingleEmail_MarksAmbiguousOnTimeout
- testSendEmailWithAttachment_MarksAmbiguousOnTimeout
- testSendSingleEmail_AcquiresAndCompletesClaimOnSuccess
- testSendSingleEmail_BlocksDuplicateCompleted
- testSmtpCompatibility_CompletesClaimOnSmtpSend
- testSendEmailWithAttachment_AbortsWhenOwnershipLost
- testSendSingleEmail_FailsClosedOnDatabaseError
- testSendEmailWithAttachment_ReleasesClaimOnPreDispatchFailure

#### com.nec.collegeservices.service.EmailServiceReliabilityTest (9 tests, 0 failures, 0 errors, 0 skipped, 0.36s)
- testSameEmailInToAndCcIsNotDuplicated
- testExplicitTestRecipientValidation
- testLocalAddressesAttemptSmtpDispatch
- testNecEduInRecipientsContinueThroughSmtpDispatch
- testNrtecInRecipientsContinueThroughSmtpDispatch
- testMissingTestRecipientIsRejected
- testCreatorAndAoAdminSameLogicalEventDeduplicatedToOnePerRecipient
- testEmailFailureDoesNotInterruptBusinessTransactions
- testOperatorNotificationsRemainIsolated

#### com.nec.collegeservices.service.EmailServiceTest (16 tests, 0 failures, 0 errors, 0 skipped, 0.453s)
- testAppsScriptTimeoutHandling
- testMissingCredentialsSimulatedSafely
- testAppsScriptAuthorizationFailure
- testPasswordResetLinkUsesConfiguredFrontendUrlAndNeverLocalhost
- testSmtpFailureHandlingAndSanitization
- testPasswordResetEmailPrivacyZeroCc
- testLocalSmtpProviderSelectionAndDelivery
- testSendTestEmailViaSmtp
- testSeminarHallSpecificCcRoutingOnly
- testAppsScriptSuccessfulRelayResponse
- testPortalUrlDestinationPageRoutingForAllModules
- testGeneratedEmailLinksUseConfiguredFrontendUrlAndNeverLocalhost
- testNonSeminarServicesZeroCc
- testLocalDevelopmentFallbackPreservedWhenUnconfigured
- testSendTestEmailViaAppsScript
- testSeminarHallWithoutCcSendsZeroCc

#### com.nec.collegeservices.service.FcmServiceTest (6 tests, 0 failures, 0 errors, 0 skipped, 0.626s)
- testHandleBatchFailures_PrunesUnregisteredTokens
- testRecipientFiltering_ActiveAndMatchingUsersOnly
- testMissingCredentials_GracefulDegradation
- testRegisterDeviceToken_AccountSwitchReassignsOwnership
- testUnregisterDeviceToken
- testRegisterDeviceToken_OwnershipAndUpsert

#### com.nec.collegeservices.service.GlobalEmailRecipientResolutionTest (10 tests, 0 failures, 0 errors, 0 skipped, 0.066s)
- test4_mealsAdminNotificationReachesOnlyIntendedMealsAdmins
- test7_adminDepartmentMatchingDoesNotBroadcastToEveryCollegeUser
- test1_seminarAdminNotificationReachesOnlyActualSeminarAdmin
- test10_existingAuthenticationAndAuthorizationTestsRemainUnaffected
- test6_userWithMultipleRolesReceivesNotificationIfExplicitlyHoldsRole
- test5_departmentHodNotificationReachesOnlyExplicitlyTargetedDeptHods
- test3_stationeryAdminNotificationReachesOnlyIntendedStationeryAdmins
- test8_departmentSpecificNotificationsDoNotReachOtherDepartments
- test2_transportAdminNotificationDoesNotReachUnrelatedAoAdminOrCreator
- test9_generalAnnouncementsTargetingAllDepartmentsContinueToWork

#### com.nec.collegeservices.service.IndependentPostRemediationVerificationTest (12 tests, 0 failures, 0 errors, 0 skipped, 0.467s)
- testAccommodationNotification
- testBookingRejectionCoordinatorRouting
- testSmtpAttachmentPathWithJavaMailSender
- testAppsScriptAttachmentSimulationGracefulFallback
- testInspectionReportDistributionExactlyOneEmailWithAttachment
- testBookingCancellationCoordinatorRouting
- testTransportNotification
- testNewBookingCoordinatorRoutingAndIsolation
- testElectricalIssueNotificationAndIsolation
- testBookingApprovalCoordinatorRouting
- testHtmlSuppressionSelectivity
- testBookingRescheduleVenueChangeCoordinatorRouting

#### com.nec.collegeservices.service.ModuleNotificationRoutingTest (12 tests, 0 failures, 0 errors, 0 skipped, 0.163s)
- testTransportApproval_NotifiesRequesterAndDriver
- testTransportSubmission_NotifiesRequesterAndAdmin_NoDuplicateAo
- testSeminarSubmission_NotifiesRequesterAndCoordinatorAndAdmin
- testSeminarApproval_NotifiesRequesterCoordinatorAndDeptHod
- testAccommodationSubmission_NotifiesRequesterAndAoAdmin
- testElectricalCreation_NotifiesReporterAndElectrician
- testAccommodationForwarding_NotifiesOnlySelectedHostelWarden
- testStationerySubmission_NotifiesRequesterAndAdmin_NoDuplicateAo
- testElectricalReassignment_NotifiesBothElectriciansAndReporter
- testElectricalReopen_NotifiesElectricianAndAoAdmin
- testMealsApproval_NotifiesRequesterAndCateringIncharge
- testMealsSubmission_NotifiesRequesterAndAdmin_NoDuplicateAo

#### com.nec.collegeservices.service.Phase4SecurityRemediationTest (13 tests, 0 failures, 0 errors, 0 skipped, 0.711s)
- testAccommodationControllerAnnotationsIncludeHostelAdmins
- testReportService_DeptHodRetainsDeptScope
- testSeminarBookedSlots_CoordinatorHallIsolation
- testCrossHostelRescheduleTargetCheck
- testReportServiceIsolation_HostelOnlyAdmin
- testReportServiceIsolation_ServiceAdmins
- testCrossHostelCancelAndRescheduleIsolation
- testSendTestEmail_AuthorizedAndUnauthorized
- testSeminarCoordinatorCannotSelfApprove
- testUserIsAssignedToHostel_GuestHouseDeniedToWardens
- testGuestHouseBookingCreationAllowed
- testSeminarInspection_HallAliasNormalization
- testPushUnsubscribeOwnership

#### com.nec.collegeservices.service.ProjectWideEmailRemediationTest (20 tests, 0 failures, 0 errors, 0 skipped, 0.316s)
- test13_DepartmentNormalization_OtherCodesUnaffected
- test7_GirlsHostelRouting_Intact
- test16_TransportUnifiedCancellation_NoDuplicateAo
- test17_AoAdminIsolation_Preserved
- test14_MissingRecipients_WritesSkippedLog
- test10_CanteenCancellation_SingleAoAdminNotification
- test20_AmbiguousStatus_Preserved
- test1_SeminarBooking_NoRedundantSeminarAdmin
- test8_GuestHouseRouting_ToAoNeverGirlsHostel
- test9_CanteenApprovalFallback_ToAo
- test5_AccommodationReschedule_ReachesAo
- test15_LoggingFailure_NoAccidentalDispatch
- test18_CoordinatorLookup_BusinessIdentifier
- test6_BoysHostelRouting_Intact
- test19_EmailLogConstant_Exists
- test11_DriverDispatchFallback_ToAo
- test4_AccommodationCancellation_ReachesAo
- test2_SeminarCancellation_ReachesAo
- test12_DepartmentNormalization_MechanicalToME
- test3_SeminarReschedule_ReachesAo

#### com.nec.collegeservices.service.RecipientValidationEmailServiceTest (9 tests, 0 failures, 0 errors, 0 skipped, 0.086s)
- testSendSingleEmail_normalizesAndFiltersCcs
- testSendEmailWithAttachment_rejectsTruncatedConsumer
- testSendEmailWithAttachment_filtersInvalidAndDuplicateSecondaryRecipients
- testSendSingleEmail_rejectsQuotedPrimaryRecipient
- testSendTestEmail_rejectsQuotes
- testSendSingleEmail_rejectsInvalidRecipient
- testSendEmailWithAttachment_rejectsInvalidRecipient
- testSendEmailWithAttachment_rejectsQuotedPrimaryRecipient
- testSendEmailWithAttachment_acceptsValidCoDomain

#### com.nec.collegeservices.service.RenderAppsScriptPdfAttachmentTest (14 tests, 0 failures, 0 errors, 0 skipped, 0.177s)
- test8_invalidRecipientRequests
- test1_validPdfDispatchThroughAppsScript
- test11_duplicateInspectionReportSuppression
- test6_oversizedAttachments
- test3_localSmtpAttachmentRegression
- test9_http200WithUnsuccessfulResponseBody
- test12_multipleRecipientsAndCcBcc
- test5_invalidBase64RelayError
- test14_missingOrMalformedRelayResponses
- test2_existingHtmlOnlyEmailBackwardCompatibility
- test10_relayTimeoutAndIdempotency
- test4_invalidPdfContent
- test7_unauthorizedRelayRequests
- test13_partialRecipientFailure

#### com.nec.collegeservices.service.ReportServiceMultiFilterTest (11 tests, 0 failures, 0 errors, 0 skipped, 0.139s)
- testSeminarHallResourceFilter
- testExportConsistency
- testSingleSelection
- testUserPermissionsExposesAllServices
- testMultiSelectionSimultaneously
- testAoAdminAccommodationPendingWorkflow
- testDepartmentUserIsolation
- testHostelAdminCannotSeeAoPendingRequests
- testAllSelected
- testClearedSelectionTreatedAsUnfiltered
- testNoMatchingRecords

#### com.nec.collegeservices.service.SeminarBookingTimingAndDeadlineTest (14 tests, 0 failures, 0 errors, 0 skipped, 0.106s)
- testSameDayBookingDeadlines
- testRescheduleToSameDayAfterDeadlineRejected
- testRescheduleToFutureDateAccepted
- testSameDayForenoonBeforeDeadlineAccepted
- testSameDayAfternoonAfterDeadlineRejected
- testCheckBulkAvailabilityReportsCutoffReason
- testCoordinatorApprovalAfterDeadlineSucceeds
- testFutureBookingAcceptedAtAnyTime
- testSameDayForenoonAfterDeadlineRejected
- testGetAvailabilityMarksPassedSlots
- testSameDayFullDayAfterDeadlineRejected
- testSlotTimes
- testSameDayRejectionMessages
- testSameDayAfternoonBeforeDeadlineAccepted

#### com.nec.collegeservices.service.SeminarCoordinatorHallConditionTest (8 tests, 0 failures, 0 errors, 0 skipped, 0.044s)
- testCoordinatorModifiesAssignedHallCondition
- testModifyOnlyStatusPreservesActive
- testDepartmentUserCannotModifyConditionThrows403
- testInvalidStatusThrowsBadRequestException
- testModifyOnlyActivePreservesStatus
- testNonExistentHallThrowsNotFound
- testCoordinatorCannotModifyUnassignedHallThrows403
- testAdminsCanModifyHallCondition

#### com.nec.collegeservices.service.SeminarCoordinatorNotificationLookupTest (6 tests, 0 failures, 0 errors, 0 skipped, 0.244s)
- testCoordinatorResolvedViaUserAssignedHalls
- testMissingHallHandledSafely
- testReschedulingBehaviorUnchanged
- testApproveCancellationNotifiesCoordinatorUsingBusinessKey
- testApproveBookingNotifiesCoordinatorUsingBusinessKey
- testRejectBookingNotifiesCoordinatorUsingBusinessKey

#### com.nec.collegeservices.service.SeminarInspectionServiceTest (10 tests, 0 failures, 0 errors, 0 skipped, 0.097s)
- testPostEventBlockedBeforeEventConclusionTime
- testPostEventBlockedIfPreEventNotCompleted
- testCreateInspectionsForSingleDateBooking
- testPreEventValidationFailsWithoutRemarksForDefect
- testGenerateReportPdfBlockedIfIncomplete
- testSubmitPreEventInspectionSuccess
- testDuplicatePreventionOnApproval
- testHandleBookingCancellation
- testSubmitPostEventInspectionSuccessAndAutomatedDistribution
- testCreateInspectionsForMultiDateBooking

#### com.nec.collegeservices.service.SeminarNotificationLifecycleTest (13 tests, 0 failures, 0 errors, 0 skipped, 0.129s)
- testPendingAndRejectedBookingsDoNotNotifyGeneratorOperator
- testElectricianNotifiedOnCancellation
- testActiveElectricianNotifiedOnApproval
- testGeneratorOperatorNotifiedOnReschedule
- testAssignedActiveTechniciansReceiveRescheduleNotification
- testAssignedActiveTechnicianReceivesCancellationNotification
- testRecurringMultiDayAffectedDatesAccurate
- testUnassignedOrInactiveTechniciansNotNotified
- testGeneratorOperatorNotifiedOnCancellation
- testActiveGeneratorOperatorNotifiedOnApproval
- testDuplicateNotificationsPreventedForMultiHallTechnician
- testPendingAndRejectedBookingsDoNotNotifyElectrician
- testElectricianNotifiedOnReschedule

#### com.nec.collegeservices.service.SingleRealEmailSmokeTest (1 tests, 0 failures, 0 errors, 1 skipped, 0.0s)
- executeSingleEmailSmokeTest *(SKIPPED)*

