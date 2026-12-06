# Function Index — Waqar Institute ERP Secure

Generated from the tracked source tree on 2026-12-05T12:32Z. Every entry is a declaration found by static grep, with its source line. Signatures are declaration heads, not full bodies.

## Android app, security SDK, gateway (Kotlin)

### app/src/main/java/com/example/MainActivity.kt
```
73:class MainActivity : ComponentActivity()
77:    private fun extractVerifyUri(targetIntent: Intent?): Uri?
86:    override fun onCreate(savedInstanceState: Bundle?)
156:    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean
166:    override fun onNewIntent(intent: Intent)
172:    override fun onResume()
182:    override fun onDestroy()
191:    override fun onWindowFocusChanged(hasFocus: Boolean)
198:fun WaqarInstituteApp(
417:private fun TamperSecurityLockdownScreen(
476:private fun ForceUpdateLockdownScreen(
559:private fun RevokedDeviceLockdownScreen(
616:private fun CertificateVerificationDeepLinkDialog(
```

### app/src/main/java/com/example/WaqarInstituteApplication.kt
```
18:class WaqarInstituteApplication : Application()
20:    override fun attachBaseContext(base: Context?)
28:    override fun onCreate()
```

### app/src/main/java/com/example/ai/AiResponseCacheDatabase.kt
```
39:data class CachedAiResponseEntity(
52:interface AiResponseCacheDao
54:    suspend fun getCachedResponseByHash(promptHash: String): CachedAiResponseEntity?
57:    suspend fun getRecentEntriesByFeature(featureType: String, limit: Int = 40): List<CachedAiResponseEntity>
60:    fun observeRecentCachedResponses(limit: Int = 50): Flow<List<CachedAiResponseEntity>>
63:    suspend fun upsertCachedResponse(entry: CachedAiResponseEntity)
66:    suspend fun incrementHitCount(promptHash: String, nowMillis: Long = System.currentTimeMillis())
69:    suspend fun countCachedResponses(): Int
77:abstract class AiResponseCacheDatabase : RoomDatabase()
78:    abstract fun aiCacheDao(): AiResponseCacheDao
84:        fun getDatabase(context: Context): AiResponseCacheDatabase
128:object AiLocalCacheRepository
145:    fun attachContext(context: Context)
151:    fun tokenizeCanonicalPrompt(rawPrompt: String): Set<String>
167:    fun canonicalizePrompt(
181:    fun computeCanonicalPromptHash(
192:    fun computeSharedCacheSha256(
198:    private fun sha256Hex(input: String): String
207:    fun computeTokenJaccardSimilarity(tokensA: Set<String>, tokensB: Set<String>): Double
218:    fun computeTokenCosineSimilarity(tokensA: Set<String>, tokensB: Set<String>): Double
228:    fun computePromptSimilarity(promptA: String, promptB: String): Double
237:    fun getInstantL1CacheHit(
269:    private fun resolveContext(context: Context?): Context?
280:    suspend fun getCachedResponse(
334:    suspend fun getSharedFirestoreCacheHit(
414:    private fun indexInL1(
431:    suspend fun putCachedResponse(
497:    internal fun clearL1ForTests()
```

### app/src/main/java/com/example/ai/GeminiInstituteService.kt
```
40:class GeminiInstituteService(
85:        internal fun clearMemoryCacheForTests()
111:    suspend fun askInstituteTutor(
129:    suspend fun generateContextualResponse(prompt: String): String = askInstituteTutor(prompt)
131:    private fun lookupSubMillisecondL1(featureType: String, languageCode: String, prompt: String): String?
138:    private fun buildOfflineZeroCrashFallback(userPrompt: String): String
154:    fun streamTutorResponse(
382:    suspend fun analyzeMultimodalDoubt(
```

### app/src/main/java/com/example/ai/OpenAiCloudFunctionSseClient.kt
```
38:object OpenAiCloudFunctionSseClient
46:    class GroqAndCloudflareExhaustedException(
51:    class ProxySecurityViolationException(
58:    class ProxyRateLimitException(
63:    class CloudFunctionNotDeployedException(
67:    class IncompleteSseResponseException(
82:    sealed class SseFrame
83:        data class Delta(val text: String, val model: String? = null) : SseFrame()
84:        data class FallbackEligible(val reason: String, val message: String) : SseFrame()
85:        object Done : SseFrame()
86:        data class Error(val message: String) : SseFrame()
87:        object Ignored : SseFrame()
96:    fun parseSseDataLine(rawLine: String): SseFrame
137:    fun isExhaustionFallbackPayload(json: JSONObject): Boolean
144:    private suspend fun fetchAppCheckTokenSafe(): String?
152:    private suspend fun fetchIdTokenSafe(): String?
164:    fun streamFromCloudFunctionProxy(
```

### app/src/main/java/com/example/attendance/AntiProxyAttendanceManager.kt
```
34:data class RollingQrAttendanceToken(
46:sealed class GeofenceVerificationResult
47:    data class VerifiedInsideCampus(
53:    data class BlockedMockLocation(val message: String) : GeofenceVerificationResult()
54:    data class BlockedOutsideGeofence(
60:    data class LocationUnavailable(val message: String) : GeofenceVerificationResult()
63:object AntiProxyAttendanceManager
76:    fun configureServerProvisionedQrSigningKey(context: Context, key: ByteArray): Boolean
89:    fun setAttendanceScreenCaptureShield(activity: Activity?, enabled: Boolean)
102:    fun observeRollingQrCode(
161:    fun verifyScannedQrPayload(
218:    suspend fun verifyStudentCampusGeofence(
276:    fun isLocationMocked(location: Location): Boolean
284:    private fun generateRandomNonceHex(): String
290:    private fun openQrPrefs(context: Context) =
295:    private fun computeHmacSha256(context: Context, data: String): String
309:    fun generateQrBitmap(payload: String, sizePx: Int = 360): Bitmap =
315:    private fun renderDeterministicQrBitmap(payload: String, sizePx: Int): Bitmap? = runCatching
```

### app/src/main/java/com/example/attendance/CameraXQrScannerDialog.kt
```
71:fun CameraXQrScannerDialog(
```

### app/src/main/java/com/example/auth/Argon2CredentialHasher.kt
```
21:object Argon2CredentialHasher
37:    private fun cacheVerificationResult(key: String, matched: Boolean)
45:    data class Argon2Digest(
50:    data class Pbkdf2HexDigest(
56:    fun generateSaltBytes(): ByteArray =
59:    fun generateHexSalt32(): String =
62:    fun hashPasswordPbkdf2WebParity(
90:    private fun charArrayToUtf8(chars: CharArray): ByteArray
98:    private fun computeCacheKey(passwordChars: CharArray, storedEncodedHash: String): String
111:    fun hashPasswordArgon2id(
142:    fun verifyPasswordConstantTime(
246:    fun isArgon2idFormat(storedHash: String): Boolean =
249:    fun clearCacheForTests()
```

### app/src/main/java/com/example/auth/FirebaseAuthServiceProvider.kt
```
53:private class FirstRunAdminSetupRequiredException(val suggestedUsername: String) :
56:sealed class AuthPortalResult
57:    data class Success(
62:    data class AdminSetupRequired(val suggestedUsername: String) : AuthPortalResult()
64:    data class Failure(val message: String) : AuthPortalResult()
80:class FirebaseAuthServiceProvider(
94:        fun normalizeUsername(raw: String): String =
101:        fun validateAdminSetupUsername(raw: String): String?
115:        fun toPortalAuthEmail(cleanUsername: String): String =
118:        fun derivePortalAuthSecret(cleanPassword: String): String
129:        fun generateSaltHex(): String
135:        fun hashPasswordPbkdf2(passwordChars: CharArray, saltHex: String): String
146:        fun constantTimeEquals(expectedHex: String, actualHex: String): Boolean
152:        fun verifyPasswordConstantTime(
178:    private sealed class CustomTokenExchangeOutcome
179:        data class Authenticated(val session: AuthenticatedPortalSession) : CustomTokenExchangeOutcome()
180:        data class SetupRequired(val suggestedUsername: String) : CustomTokenExchangeOutcome()
181:        data class Rejected(val message: String) : CustomTokenExchangeOutcome()
182:        data class Unavailable(
189:    private sealed class FirstRunServerSetupOutcome
190:        data class Authenticated(
194:        data class AlreadyExists(val message: String) : FirstRunServerSetupOutcome()
195:        data class Unavailable(
202:    private fun isDeviceNetworkConnected(ctx: Context?): Boolean
213:    private fun isKnownAdminCandidate(ctx: Context?, cleanUsername: String): Boolean
228:    private fun cacheVerifiedLocalCredential(
278:    private fun finalizeAuthenticatedSession(
314:    private fun resolveRuntimeSigningCertSha256(ctx: Context?): String
347:    private fun isTrueNetworkTransportException(throwable: Throwable): Boolean
369:    private suspend fun exchangePortalCredentialsForCustomToken(
527:    private suspend fun performServerFirstRunAdminSetup(
683:    private fun getOrCreateSecondaryProvisioningAuth(): FirebaseAuth?
701:    private suspend fun signInWithSparkPlanFirebaseAuth(
848:    data class AuthenticatedPortalSession(
861:    suspend fun attemptSilentGoogleSignIn(activityContext: Context? = context): FirebaseUser?
870:    suspend fun authenticateFirebaseWithGoogle(activityContext: Context): Result<FirebaseUser> =
877:    suspend fun ensureMasterAdminCredentialsSeeded(): Result<Unit> = runCatching
912:    suspend fun signInToPortalWithCredentials(
1010:    private suspend fun syncFirstRunAdminToFirebaseAsync(
1073:    suspend fun completeFirstRunAdminSetup(
1191:    private fun verifyStoredCredentialHashes(
1221:    private suspend fun verifyOfflineCachedPortalLogin(
1337:    suspend fun signInToPortalWithCredentials(
1804:    private fun adminRotationEndpoint(): String
1821:    suspend fun rotateAdminPortalCredentialsServer(
1880:            fun buildRotationRequest(targetUrl: String, includeAction: Boolean): Request
2026:    suspend fun updateAdminOwnCredentials(
2168:    suspend fun provisionOrUpdateCredential(
2193:    suspend fun provisionOrUpdateCloudCredential(
2290:    fun signOut(activityContext: Context? = context)
2299:    private suspend fun logSecurityAuditEvent(
2326:    private fun sealSessionInKeystore(activityContext: Context, session: AuthenticatedPortalSession)
```

### app/src/main/java/com/example/auth/GoogleCredentialSignInHelper.kt
```
24:object GoogleCredentialSignInHelper
30:    fun resolveServerClientId(context: Context): String
43:    private tailrec fun Context.findActivity(): Activity? = when (this)
49:    suspend fun signInInteractive(
87:    suspend fun signInSilentlyIfAuthorized(
122:    suspend fun clearCredentials(
```

### app/src/main/java/com/example/auth/PortalAuthRepository.kt
```
38:class PortalAuthRepository(
42:    sealed class CredentialLookupResult
43:        data class Found(val credential: PortalCredential) : CredentialLookupResult()
44:        data object ConfirmedMissing : CredentialLookupResult()
45:        data class NetworkUnavailable(val reason: String? = null) : CredentialLookupResult()
52:        fun create(context: Context, instituteRepository: InstituteRepository): PortalAuthRepository
57:        fun buildRoleFlags(role: PortalRole, extraRoles: List<PortalRole> = emptyList()): RoleFlags
70:    data class RoleFlags(
78:    private fun isRobolectricRuntime(): Boolean =
86:    suspend fun getDocumentServerAndCache(
107:    suspend fun getQueryServerAndCache(
142:    suspend fun fetchPortalCredentialCrossDeviceWithStatus(
221:    suspend fun fetchPortalCredentialCrossDevice(rawUsername: String): PortalCredential? =
231:    suspend fun hasAnyAdminCredential(context: Context? = null): Boolean
277:    suspend fun fetchUserProfileCrossDevice(uidOrUsername: String): UserProfile? = withContext(Dispatchers.IO)
299:    suspend fun fetchGuardianByUsernameOrPhone(rawUsername: String): GuardianLink? = withContext(Dispatchers.IO)
313:    fun observePortalCredentialRealtime(username: String): Flow<PortalCredential?> = callbackFlow
334:    suspend fun provisionCredentialWithRoleFlags(
368:    fun hasProvisionedAccessForRole(
383:    suspend fun bindAuthenticatedPortalSession(
414:    private fun normalizeCredentialFlags(cred: PortalCredential): PortalCredential
```

### app/src/main/java/com/example/biometric/ExamFaceAuthViewModel.kt
```
20:sealed class FaceVerificationGateStatus
21:    data object Idle : FaceVerificationGateStatus()
22:    data object ScanningFace : FaceVerificationGateStatus()
23:    data class VerifiedMatch(val similarityPercent: Int) : FaceVerificationGateStatus()
24:    data class BlockedMismatch(val errorMessage: String) : FaceVerificationGateStatus()
27:class ExamFaceAuthViewModel : ViewModel()
32:    fun verifyStudentFaceForExam(
69:    fun resetGate()
```

### app/src/main/java/com/example/biometric/StudentFaceEnrollmentManager.kt
```
28:data class EnrolledFaceTemplate(
37:object StudentFaceEnrollmentManager
49:    private fun openSecurePrefs(context: Context): android.content.SharedPreferences?
55:    private fun hasMandatoryLandmarks(face: Face): Boolean
67:    suspend fun enrollFaceFromPhotoDataUri(
77:    suspend fun enrollFaceFromBitmap(
115:    suspend fun verifyLiveSelfieAgainstStudent(
191:    fun computeCosineSimilarity(a: FloatArray, b: FloatArray): Float
205:    private fun extractNormalizedGeometryVector(face: Face): FloatArray
212:        fun relX(type: Int, neutralOffset: Float): Float
217:        fun relY(type: Int, neutralOffset: Float): Float
261:    private fun saveTemplateToVault(context: Context, template: EnrolledFaceTemplate)
270:    fun loadTemplateFromVault(context: Context, studentId: String): EnrolledFaceTemplate?
287:    fun decodeDataUriToBitmap(dataUri: String): Bitmap? = runCatching
```

### app/src/main/java/com/example/data/firestore/FirestoreErrorHandler.kt
```
9:enum class OperationType
13:data class FirestoreErrorInfo(
19:    data class AuthInfo(
28:    data class ProviderInfo(
35:    fun toJsonString(): String
53:class FirestoreOperationException(message: String, cause: Throwable) : Exception(message, cause)
55:fun handleFirestoreError(
88:fun Throwable.isPermissionDenied(): Boolean
```

### app/src/main/java/com/example/data/firestore/InstituteRepository.kt
```
19:class InstituteRepository(
23:    fun firestoreDb(): FirebaseFirestore = db
41:        fun resolveFirestoreDatabaseId(context: Context): String
54:        fun getConfiguredFirestore(context: Context? = null): FirebaseFirestore
71:        fun create(context: Context): InstituteRepository
99:        private fun openSecureVaultPrefs(context: Context): android.content.SharedPreferences =
102:        fun cacheCredentialLocally(credential: PortalCredential)
144:        fun removeCachedCredentialLocally(username: String)
156:        private fun parsePortalCredentialFromJson(key: String, obj: org.json.JSONObject): PortalCredential
187:        fun getCachedCredentialLocally(username: String): PortalCredential?
236:        private fun loadLocalVaultFromPrefs(context: Context)
266:        fun isOfflineOrNetworkError(throwable: Throwable): Boolean
301:    suspend fun saveUserProfile(profile: UserProfile)
312:    suspend fun getUserProfile(uid: String): UserProfile?
336:    suspend fun reserveUsername(alias: UsernameAlias)
347:    suspend fun saveDeviceSession(session: DeviceSession)
356:    suspend fun saveBoundPortalSession(
391:    suspend fun revokeDeviceSession(session: DeviceSession)
403:    fun observeSessions(uid: String): Flow<List<DeviceSession>> = callbackFlow
418:    suspend fun getPortalCredential(username: String): PortalCredential?
457:    suspend fun savePortalCredential(credential: PortalCredential)
461:    suspend fun savePortalCredentialWithConfirmation(
496:    suspend fun deletePortalCredential(username: String)
514:    fun observePortalCredentials(): Flow<List<PortalCredential>> =
521:    fun observeStudents(): Flow<List<StudentRecord>> = observeCollection("students", StudentRecord::class.java)
523:    suspend fun saveStudent(student: StudentRecord)
532:    suspend fun saveStudentWithConfirmation(
549:    suspend fun deleteStudent(studentId: String)
559:    suspend fun findMatchingStudentForLogin(rawUsername: String): StudentRecord?
562:        fun matches(s: StudentRecord): Boolean
605:    suspend fun fetchStudentsPage(
621:    suspend fun findMatchingStaffForLogin(rawUsername: String): StaffMember?
624:        fun matches(st: StaffMember): Boolean
661:    suspend fun findMatchingGuardianForLogin(rawUsername: String): GuardianLink?
664:        fun matches(g: GuardianLink): Boolean
699:    fun observeEnquiries(): Flow<List<AdmissionEnquiry>> = observeCollection("enquiries", AdmissionEnquiry::class.java)
701:    suspend fun saveEnquiry(enquiry: AdmissionEnquiry)
710:    suspend fun deleteEnquiry(enquiryId: String)
723:    fun observeCourses(): Flow<List<CourseRecord>> = observeCollection("courses", CourseRecord::class.java)
725:    suspend fun saveCourse(course: CourseRecord)
734:    suspend fun deleteCourse(courseId: String)
747:    fun observeBatches(): Flow<List<BatchRecord>> = observeCollection("batches", BatchRecord::class.java)
749:    suspend fun saveBatch(batch: BatchRecord)
758:    suspend fun deleteBatch(batchId: String)
771:    fun observeAttendance(): Flow<List<AttendanceRecord>> = observeCollection("attendance", AttendanceRecord::class.java)
773:    suspend fun saveAttendance(record: AttendanceRecord)
786:    fun observeFees(): Flow<List<FeeInvoice>> = observeCollection("fees", FeeInvoice::class.java)
788:    suspend fun saveFeeInvoice(invoice: FeeInvoice)
797:    suspend fun deleteFeeInvoice(feeId: String)
810:    fun observeLedger(): Flow<List<LedgerEntry>> = observeCollection("ledger", LedgerEntry::class.java)
812:    suspend fun saveLedgerEntry(entry: LedgerEntry)
821:    suspend fun deleteLedgerEntry(entryId: String)
834:    fun observeExams(): Flow<List<ExamRecord>> = observeCollection("exams", ExamRecord::class.java)
835:    fun observeExamResults(): Flow<List<ExamResult>> = observeCollection("examResults", ExamResult::class.java)
837:    suspend fun saveExam(exam: ExamRecord)
846:    suspend fun saveExamResult(result: ExamResult)
858:    suspend fun saveExamAnswerKey(
886:    fun observeMaterials(): Flow<List<StudyMaterial>> = observeCollection("materials", StudyMaterial::class.java)
888:    suspend fun saveMaterial(material: StudyMaterial)
897:    suspend fun deleteMaterial(materialId: String)
910:    fun observeCertificates(): Flow<List<CertificateRecord>> = observeCollection("certificates", CertificateRecord::class.java)
912:    suspend fun saveCertificate(cert: CertificateRecord)
925:    fun observeStaff(): Flow<List<StaffMember>> = observeCollection("staff", StaffMember::class.java)
926:    fun observePayroll(): Flow<List<PayrollEntry>> = observeCollection("payroll", PayrollEntry::class.java)
928:    suspend fun saveStaff(member: StaffMember)
937:    suspend fun saveStaffWithConfirmation(
954:    suspend fun savePayroll(entry: PayrollEntry)
969:    fun observeGuardians(): Flow<List<GuardianLink>> = observeCollection("guardians", GuardianLink::class.java)
971:    suspend fun saveGuardian(guardian: GuardianLink)
980:    suspend fun saveGuardianWithConfirmation(
1001:    fun observeAnnouncements(): Flow<List<AnnouncementItem>> = observeCollection("announcements", AnnouncementItem::class.java)
1003:    suspend fun saveAnnouncement(item: AnnouncementItem)
1016:    fun observeLiveClasses(): Flow<List<LiveClassSession>> = observeCollection("liveClasses", LiveClassSession::class.java)
1018:    suspend fun saveLiveClass(session: LiveClassSession)
1031:    fun observeAiLogs(): Flow<List<AiInteractionLog>> = observeCollection("aiLogs", AiInteractionLog::class.java)
1033:    suspend fun saveAiLog(log: AiInteractionLog)
1046:    fun observeAssets(): Flow<List<InventoryAsset>> = observeCollection("assets", InventoryAsset::class.java)
1048:    suspend fun saveAsset(asset: InventoryAsset)
1061:    fun observeTickets(): Flow<List<SupportTicket>> = observeCollection("tickets", SupportTicket::class.java)
1063:    suspend fun saveTicket(ticket: SupportTicket)
1076:    fun observeAuditLogs(): Flow<List<SecurityAuditLog>> = observeCollection("auditLogs", SecurityAuditLog::class.java)
1078:    suspend fun logAuditEvent(log: SecurityAuditLog)
1087:    fun observeBackupsAndConfigs(): Flow<List<InstituteBackupOrConfig>> =
1090:    suspend fun saveBackupOrConfig(record: InstituteBackupOrConfig)
1103:    fun observeFeesLedger(): Flow<List<FeesLedgerRecord>> =
1106:    suspend fun saveFeesLedgerRecord(record: FeesLedgerRecord)
1115:    fun observeTeacherAttendance(): Flow<List<TeacherAttendanceRecord>> =
1118:    suspend fun recordTeacherFaceBiometricAttendance(record: TeacherAttendanceRecord)
1127:    fun observeStaffPayroll(): Flow<List<StaffPayrollRecord>> =
1130:    suspend fun saveStaffPayroll(record: StaffPayrollRecord)
1139:    fun observeImmutableLedger(): Flow<List<ImmutableLedgerRecord>> =
1142:    suspend fun appendImmutableLedgerRecord(record: ImmutableLedgerRecord)
1151:    private fun <T> observeCollection(
```

### app/src/main/java/com/example/data/local/InstituteLocalDatabase.kt
```
31:data class QueuedAttendanceEntity(
54:data class CachedTimetableSlotEntity(
78:data class CachedStudentEntity(
98:interface OfflineInstituteDao
100:    fun observeQueuedAttendance(): Flow<List<QueuedAttendanceEntity>>
103:    suspend fun getUnsyncedAttendance(): List<QueuedAttendanceEntity>
106:    suspend fun upsertQueuedAttendance(item: QueuedAttendanceEntity)
109:    suspend fun markAttendanceSynced(id: String)
112:    suspend fun clearSyncedAttendance()
115:    fun observeCachedTimetable(): Flow<List<CachedTimetableSlotEntity>>
118:    suspend fun upsertTimetableSlots(slots: List<CachedTimetableSlotEntity>)
121:    suspend fun upsertCachedStudents(students: List<CachedStudentEntity>)
124:    suspend fun countCachedStudents(): Int
134:    suspend fun queryCachedStudentsPage(search: String, limit: Int, offset: Int): List<CachedStudentEntity>
143:    fun pagingStudents(search: String): PagingSource<Int, CachedStudentEntity>
155:abstract class InstituteLocalDatabase : RoomDatabase()
156:    abstract fun offlineDao(): OfflineInstituteDao
174:            override fun migrate(db: SupportSQLiteDatabase)
206:            override fun migrate(db: SupportSQLiteDatabase)
220:        fun warmUpAsync(context: Context)
227:        fun getDatabase(context: Context): InstituteLocalDatabase
```

### app/src/main/java/com/example/data/local/PreferencesManager.kt
```
17:enum class UiTier(val label: String, val description: String)
24:data class AppPreferences(
39:class PreferencesManager(private val context: Context)
72:    fun resolveEffectiveUiTier(prefs: AppPreferences): UiTier
102:    suspend fun setDarkTheme(enabled: Boolean)
106:    suspend fun setLanguageCode(lang: String)
110:    suspend fun setUiTierOverride(tier: String)
114:    suspend fun setReduceMotion(reduce: Boolean)
118:    suspend fun setBiometricLock(enabled: Boolean)
122:    suspend fun setFlagSecure(enabled: Boolean)
126:    suspend fun setSelectedPortalRole(roleKey: String)
130:    suspend fun updateInstituteBranding(
```

### app/src/main/java/com/example/data/model/InstituteModels.kt
```
6:enum class PortalRole(val key: String, val label: String, val hindiLabel: String)
13:        fun fromKey(key: String): PortalRole =
18:data class UserProfile(
38:    fun effectivePortalRoles(): List<String>
49:    fun supportsRole(targetRole: PortalRole): Boolean =
57:    fun toMap(): Map<String, Any>
83:data class UsernameAlias(
90:    fun toMap(): Map<String, Any> = mapOf(
99:data class DeviceSession(
110:    fun toMap(): Map<String, Any>
126:data class PortalCredential(
144:    fun effectivePortalRoles(): List<String>
155:    fun supportsRole(targetRole: PortalRole): Boolean =
163:    fun toMap(): Map<String, Any>
187:data class StudentRecord(
210:    fun toMap(): Map<String, Any> = mapOf(
233:data class AdmissionEnquiry(
247:    fun toMap(): Map<String, Any> = mapOf(
263:data class CourseRecord(
276:    fun toMap(): Map<String, Any> = mapOf(
291:data class BatchRecord(
313:    fun toMap(): Map<String, Any> = mapOf(
337:data class AttendanceRecord(
351:    fun toMap(): Map<String, Any> = mapOf(
367:data class FeeInvoice(
387:    fun toMap(): Map<String, Any> = mapOf(
407:data class LedgerEntry(
422:    fun toMap(): Map<String, Any> = mapOf(
439:data class ExamRecord(
464:    fun toMap(): Map<String, Any> = mapOf(
488:data class ExamResult(
508:    fun toMap(): Map<String, Any>
541:data class StudyMaterial(
554:    fun toMap(): Map<String, Any> = mapOf(
569:data class CertificateRecord(
583:    fun toMap(): Map<String, Any> = mapOf(
599:data class StaffMember(
615:    fun toMap(): Map<String, Any> = mapOf(
633:data class PayrollEntry(
647:    fun toMap(): Map<String, Any> = mapOf(
663:data class GuardianLink(
682:    fun toMap(): Map<String, Any>
706:data class AnnouncementItem(
717:    fun toMap(): Map<String, Any> = mapOf(
730:data class LiveClassSession(
744:    fun toMap(): Map<String, Any> = mapOf(
760:data class AiInteractionLog(
772:    fun toMap(): Map<String, Any> = mapOf(
786:data class InventoryAsset(
798:    fun toMap(): Map<String, Any> = mapOf(
812:data class SupportTicket(
826:    fun toMap(): Map<String, Any> = mapOf(
842:data class SecurityAuditLog(
853:    fun toMap(): Map<String, Any> = mapOf(
866:data class InstituteBackupOrConfig(
876:    fun toMap(): Map<String, Any> = mapOf(
888:data class FeesLedgerRecord(
903:    fun toMap(): Map<String, Any> = mapOf(
920:data class TeacherAttendanceRecord(
935:    fun toMap(): Map<String, Any> = mapOf(
952:data class StaffPayrollRecord(
968:    fun toMap(): Map<String, Any> = mapOf(
986:data class ImmutableLedgerRecord(
999:    fun toMap(): Map<String, Any> = mapOf(
```

### app/src/main/java/com/example/exam/ActiveExamAntiCheatGuard.kt
```
18:object ActiveExamAntiCheatGuard
24:    fun registerActiveExamSession(studentId: String, questions: List<ExamQuestionItem>)
37:    fun clearActiveExamSession(studentId: String)
47:    fun isAnyStudentExamActive(): Boolean = studentExamActive.get()
49:    fun isStudentExamActive(userId: String): Boolean
59:    fun shouldBlockAiCheatingQuery(userId: String, promptText: String): Boolean
76:    private fun normalizeText(raw: String): String
90:    private fun tokenizeQuestion(raw: String): Set<String>
```

### app/src/main/java/com/example/exam/AdminExamSchedulerViewModel.kt
```
19:data class AdminExamScheduleState(
27:class AdminExamSchedulerViewModel(
34:    fun scheduleTimedExam(
79:    fun scheduleSmart24hBatchExam(
```

### app/src/main/java/com/example/exam/ExamRepository.kt
```
37:data class SanitizedExamQuestion(
45:fun ExamQuestionItem.toSanitized(): SanitizedExamQuestion = SanitizedExamQuestion(
53:data class ServerExamSessionInfo(
63:data class ExamGradingSubmissionRequest(
74:data class ExamGradingOutcome(
90:interface ExamGradingGateway
91:    suspend fun gradeSubmission(request: ExamGradingSubmissionRequest): ExamGradingOutcome
94:private data class SealedSessionKeyEntry(
108:private object SealedAnswerKeyVault
113:    private fun sessionKey(examId: String, studentId: String): String =
116:    private fun resolvePepperString(): String =
119:    private fun computeAnswerHmacTag(
142:    fun computeStudentPaperWatermark(examId: String, studentId: String): String
155:    fun storeSealedKeys(examId: String, studentId: String, questions: List<ExamQuestionItem>)
173:    fun evaluateAndScrub(
256:    fun purge(examId: String, studentId: String)
265:class FirebaseCloudExamGradingGateway(
280:    override suspend fun gradeSubmission(request: ExamGradingSubmissionRequest): ExamGradingOutcome
299:    private suspend fun tryGradeRemotely(request: ExamGradingSubmissionRequest): ExamGradingOutcome? =
372:    private fun computeWatermarkForRemote(examId: String, studentId: String): String =
385:class ExamRepository(
412:    private fun safeAnswerCachePrefs(): android.content.SharedPreferences?
422:    suspend fun startAuthoritativeExamSession(
493:    fun generateShuffledExamPaper(
507:    fun generateShuffledPaperForExam(
528:    fun prepareSanitizedPaperForExam(
549:    fun computeStudentPaperWatermark(examId: String, studentId: String): String =
552:    fun purgeAnswerKeys(examId: String, studentId: String)
560:    fun cacheAnswerLocally(examId: String, studentId: String, questionId: String, selectedOption: Int)
566:    fun getCachedAnswers(examId: String, studentId: String, questionIds: List<String>): Map<String, Int>
578:    fun clearCachedAnswers(examId: String, studentId: String, questionIds: List<String>)
587:    suspend fun scheduleOnlineExam(
636:    suspend fun saveMasterMcqBankAndAnswerKeyVault(
656:    suspend fun submitStudentExamResult(
737:    suspend fun submitSanitizedExamResult(
813:    data class BatchLeaderboardEntry(
821:    data class MissedQuestionStat(
829:    data class BatchExamAnalyticsReport(
842:        fun computeBatchLeaderboardAndWrongQuestionStats(
925:    private fun enqueueOfflineResultSync(result: ExamResult)
955:class ExamSubmissionSyncWorker(
960:    override suspend fun doWork(): Result
```

### app/src/main/java/com/example/exam/ExamViewModel.kt
```
34:data class ActiveProctoredExamState(
56:class ExamViewModel(
67:    fun beginProctoredExamSession(
161:    fun selectOption(questionId: String, optionIndex: Int)
172:    fun navigateToQuestion(index: Int)
185:    fun onAppBackgroundedOrSwitched(ownerUid: String)
209:    fun onWindowFocusOrMultiWindowChanged(hasFocus: Boolean, isMultiWindow: Boolean, ownerUid: String)
236:    fun submitExamNow(
286:    fun releaseExamSecurityShield(activity: Activity?)
304:        fun engageAndroidKioskLockTaskMode(activity: Activity?): Boolean
324:        fun disengageAndroidKioskLockTaskMode(activity: Activity?)
```

### app/src/main/java/com/example/exam/PdfMcqBankParser.kt
```
33:object PdfMcqBankParser
35:    data class ParsedExamBankResult(
42:    data class CustomExamBankPayload(
49:    suspend fun extractMcqsFromDocumentUri(
127:    fun suggestPerStudentCount(totalPoolSize: Int): Int
139:    fun extractTextFromPdfBytes(pdfBytes: ByteArray): String
183:    private fun inflateZlibSafe(input: ByteArray): ByteArray?
202:    private fun extractPdfTextOperators(stream: String): String
207:        fun readLiteralString(startIdx: Int): Pair<String, Int>
275:    fun parseSerialMcqText(rawText: String, defaultCategory: String = "General"): List<ExamQuestionItem>
313:        data class MutableDraft(
408:    private suspend fun extractMcqsFromScannedPdfViaVision(
487:    fun serializeCustomExamBankJson(
494:        fun buildJsonForSlice(slice: List<ExamQuestionItem>): String
527:    fun parseCustomExamBank(questionsJson: String, courseName: String): CustomExamBankPayload
573:    private fun optionLetterToIndex(raw: String): Int?
```

### app/src/main/java/com/example/exam/QuestionBank.kt
```
21:data class ExamQuestionItem(
31:object QuestionBank
42:    fun selectAndShuffleQuestionsForStudent(
96:    fun selectUniqueQuestionsForStudent(
138:    private fun build156InstituteQuestions(): List<ExamQuestionItem>
141:        fun addQ(cat: String, q: String, a: String, b: String, c: String, d: String, correct: Int, exp: String)
```

### app/src/main/java/com/example/exam/StudentExamPortalViewModel.kt
```
23:data class StudentExamGatewayState(
36:class StudentExamPortalViewModel : ViewModel()
48:    fun attachExamSchedule(exam: ExamRecord, onAutoUnlock: () -> Unit = {})
89:    fun startActiveExamClock(durationMinutes: Int, onTimeExpiredAutoSubmit: () -> Unit)
96:    fun startActiveExamClockSeconds(durationSeconds: Int, onTimeExpiredAutoSubmit: () -> Unit)
125:    fun bindServerExamSession(
164:    fun buildPerStudentShuffledPaper(
178:    fun gradeShuffledExamSubmission(
191:    fun stopTimers()
196:    private fun resolveExamStartEpochMs(exam: ExamRecord): Long
203:    private fun parseExamStartEpochMs(dateIso: String): Long
216:    override fun onCleared()
```

### app/src/main/java/com/example/exam/TamperProofExamClock.kt
```
24:object TamperProofExamClock
53:    suspend fun syncServerTimeOffsetAsync(): Boolean = withContext(Dispatchers.IO)
83:    fun persistExamHardDeadline(context: android.content.Context, examId: String, hardDeadlineAtMs: Long)
93:    fun readPersistedExamHardDeadline(context: android.content.Context, examId: String): Long
101:    internal fun anchorServerEpoch(
110:    internal fun resetAnchorForTests()
120:    fun currentTrustedEpochMs(
136:    fun computeTrustedEpochMs(
148:    fun detectManualClockJump(
160:    fun elapsedDeadlineAfterDurationMinutes(
172:    fun elapsedDeadlineAfterDurationSeconds(
183:    fun parse24HourScheduleEpochMs(dateIso: String, startTime24h: String = ""): Long
204:    fun anchorAuthoritativeServerDeadline(
220:    fun isServerDeadlineExpired(
229:    fun computeRemainingSeconds(
237:    fun formatMmSs(totalSeconds: Int): String
242:    fun formatHhMmSs(totalSeconds: Long): String
250:    private fun parseHttpDateHeader(raw: String?): Long?
```

### app/src/main/java/com/example/media/AgoraLiveClassManager.kt
```
62:object AgoraLiveClassManager
67:    fun resolvedAgoraAppId(): String =
72:    fun resolvedAgoraToken(): String? =
77:    fun isConfigured(): Boolean = resolvedAgoraAppId().isNotEmpty()
79:    fun createEngineSafely(
109:fun AgoraLiveVideoClassroomRoom(
146:            override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int)
155:            override fun onUserJoined(uid: Int, elapsed: Int)
165:            override fun onUserOffline(uid: Int, reason: Int)
177:            override fun onError(err: Int)
188:    fun startOrJoinChannel()
256:    fun leaveRoom()
```

### app/src/main/java/com/example/media/ExoPlayerLectureManager.kt
```
39:object ExoPlayerLectureManager
48:    fun saveOfflineStudyAssignmentPdf(
135:    private fun enqueueOfflineMaterialSyncWorker(context: Context, filePath: String, title: String)
147:class OfflineMaterialCacheWorker(
151:    override suspend fun doWork(): Result
159:fun ExoPlayerHdLecturePlayer(
```

### app/src/main/java/com/example/media/SecureWindowController.kt
```
31:enum class ScreenCapturePolicy
37:object SecureWindowController
45:    fun setPortalEnforcedLock(locked: Boolean)
49:    fun applyPolicy(activity: Activity?, policy: ScreenCapturePolicy)
72:    fun applyStrictConfidentialLock(
91:    fun tailrecFindActivity(context: Context): Activity? = when (context)
99:fun BindScreenCapturePolicy(policy: ScreenCapturePolicy)
```

### app/src/main/java/com/example/network/CertificatePinnedHttpClient.kt
```
18:object CertificatePinnedHttpClient
20:    fun buildPinnedOkHttpClient(context: Context? = null): OkHttpClient
```

### app/src/main/java/com/example/ota/OtaDynamicManager.kt
```
17:data class OtaDynamicConfig(
31:object OtaDynamicManager
50:    suspend fun initializeAndFetchOtaConfig(): OtaDynamicConfig
89:    fun createPinnedOtaClient(context: android.content.Context): okhttp3.OkHttpClient
```

### app/src/main/java/com/example/security/AdminEncryptedCredentialStore.kt
```
23:object AdminEncryptedCredentialStore
34:    class AdminCredentialStoreCommitException(message: String) : RuntimeException(message)
36:    sealed class AdminVerifyResult
37:        data class Verified(
42:        data class PasswordMismatch(
46:        data class UsernameNotMatched(
51:        data object NotConfigured : AdminVerifyResult()
54:    private fun openVaultPrefs(context: Context): SharedPreferences =
57:    fun normalizeAdminUsername(raw: String): String =
60:    fun sha256Hex(raw: String): String
69:    fun sha256Hex(rawBytes: ByteArray): String
78:    fun sha256HexChars(passwordChars: CharArray): String
90:    fun ensureInitialized(context: Context)
101:    fun isAdminConfigured(context: Context): Boolean
109:    fun getActiveAdminUsername(context: Context): String
117:    fun isCustomizedByAdmin(context: Context): Boolean
122:    fun getPreviousAdminUsername(context: Context): String?
130:    fun completeFirstRunAdminSetup(
146:    fun verifyAdminCredentialsInstant(
189:    fun saveUpdatedAdminCredentials(
226:    fun purgeAdminCredentialsOnRevocation(context: Context): Boolean
240:    internal fun resetToDefaultForTest(context: Context)
```

### app/src/main/java/com/example/security/AntiOverlayShield.kt
```
27:data class OverlaySecurityPosture(
39:object AntiOverlayShield
44:    fun applyWindowOverlayShield(activity: Activity?, enabled: Boolean = true)
49:    fun applyWindowOverlayShield(window: Window?, enabled: Boolean = true)
71:    fun isTouchEventObscured(event: MotionEvent?): Boolean
86:    fun inspectDisplayAndOverlayPosture(context: Context): OverlaySecurityPosture
126:    fun observeSecondaryDisplays(
133:            override fun onDisplayAdded(displayId: Int)
144:            override fun onDisplayRemoved(displayId: Int) = Unit
146:            override fun onDisplayChanged(displayId: Int)
```

### app/src/main/java/com/example/security/AppCheckHelper.kt
```
30:fun ensureFirebaseInitialized(context: Context)
58:enum class AppCheckDistributionStrategy
63:fun resolveReleaseAppCheckStrategy(customTokenOrMode: String? = null): AppCheckDistributionStrategy
75:private fun instantiateDebugAppCheckProviderFactoryOrNull(): AppCheckProviderFactory?
91:fun configureAppCheck(context: Context, intent: Intent?)
135:data class DeviceSecurityPosture(
151:object SecurityPostureManager
152:    fun evaluate(context: Context, flagSecureActive: Boolean): DeviceSecurityPosture
184:    fun applyFlagSecure(activity: Activity?, enabled: Boolean)
196:    fun isBatterySaverActive(context: Context): Boolean
```

### app/src/main/java/com/example/security/EnterpriseInputUploadValidator.kt
```
16:object EnterpriseInputUploadValidator
44:    data class UploadValidationResult(
54:    fun validateAndSanitizeFileName(rawFileName: String): UploadValidationResult
120:    fun validateImageMagicBytes(data: ByteArray): UploadValidationResult
130:    fun detectImageTypeFromMagic(data: ByteArray): String?
146:    fun validatePhotoOrAttachmentUri(rawUri: String): UploadValidationResult
238:    private fun decodeBase64Strict(payload: String): ByteArray?
260:    private fun checkImageFormatBounds(data: ByteArray): UploadValidationResult
290:    private fun readInt32BigEndian(data: ByteArray, offset: Int): Int =
296:    private fun readInt32LittleEndian(data: ByteArray, offset: Int): Int =
306:    fun sanitizeCsvCell(raw: String): String
320:    fun sanitizeGeneralText(raw: String, maxLength: Int = 2000): String =
325:    fun validateUpiVpa(vpa: String): Boolean =
328:    fun validateUpiAmountPaise(amountPaise: Long, maxPaise: Long = 1_000_000_000L): Boolean =
```

### app/src/main/java/com/example/security/EnterpriseRateLimiter.kt
```
22:object EnterpriseRateLimiter
33:    enum class RateLimitScope(val code: String, val displayLabel: String)
42:    data class BucketState(
47:        fun serialize(): String = "$count|$windowStartEpochMs|$blockedUntilEpochMs"
50:            fun deserialize(raw: String?): BucketState?
62:    data class RateLimitDecision(
78:    private fun lockFor(bucketKey: String): Any
85:    fun normalizeIdentityKey(raw: String): String =
88:    fun buildBucketKey(scope: RateLimitScope, identityKey: String): String =
95:    fun getMonotonicTimeMs(): Long
100:    private fun resolveEffectiveLimit(scope: RateLimitScope, bucketKey: String): Int =
119:    fun checkAndConsume(
207:    fun inspectStatus(
254:    fun clearMemoryCacheSimulateRestart()
261:    fun resetAllForTests(context: Context? = null)
274:    private fun resolveEncryptedPrefs(context: Context?): SharedPreferences?
281:    private fun loadBucketState(prefs: SharedPreferences?, bucketKey: String): BucketState?
293:    private fun saveBucketState(prefs: SharedPreferences?, bucketKey: String, state: BucketState)
```

### app/src/main/java/com/example/security/EnterpriseSecuritySuite.kt
```
54:data class RaspAuditReport(
81:object EnterpriseRaspGuard
94:    private external fun evaluateNativeRaspFlags(): Int
96:    fun auditDeviceSecurity(context: Context): RaspAuditReport = inspectDeviceIntegrity(context)
98:    fun detectEmulatorMarkers(
147:    fun inspectDeviceIntegrity(context: Context): RaspAuditReport
192:    fun enforceStartupIntegrity(
205:    private fun evaluateJvmRaspFallbackFlags(): Int
228:    private fun checkProcTracerPid(): Boolean = runCatching
244:    private fun scanProcMapsForHooks(): Boolean = runCatching
266:object CertificatePinningClient
276:    fun buildCertificatePinner(): CertificatePinner = CertificatePinner.Builder()
284:    fun createPinnedOkHttpClient(context: Context): OkHttpClient
330:object HardwareKeystoreVault
342:        private fun notifyChange(key: String)
346:        override fun getAll(): MutableMap<String, *> = HashMap(robolectricPrefsStore)
348:        override fun getString(key: String?, defValue: String?): String? =
351:        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>?
357:        override fun getInt(key: String?, defValue: Int): Int =
360:        override fun getLong(key: String?, defValue: Long): Long =
363:        override fun getFloat(key: String?, defValue: Float): Float =
366:        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
369:        override fun contains(key: String?): Boolean = robolectricPrefsStore.containsKey(key as String)
371:        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor
372:            override fun putString(key: String?, value: String?): SharedPreferences.Editor
376:            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor
380:            override fun putInt(key: String?, value: Int): SharedPreferences.Editor
384:            override fun putLong(key: String?, value: Long): SharedPreferences.Editor
388:            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor
392:            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor
396:            override fun remove(key: String?): SharedPreferences.Editor
400:            override fun clear(): SharedPreferences.Editor
406:            override fun commit(): Boolean = true
407:            override fun apply() = Unit
410:        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?)
414:        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?)
445:    fun isStrongBoxSupported(context: Context): Boolean = hasStrongBox(context)
447:    private fun hasStrongBox(context: Context): Boolean =
451:    private fun deriveWrappingAesKey(context: Context, salt: ByteArray): SecretKeySpec
464:    private fun getOrCreatePersistedSoftwareAesKey(context: Context): SecretKey
510:    private fun getOrCreateHardwareAesKey(context: Context): SecretKey?
553:    fun encryptWithHardwareKey(context: Context, plaintext: ByteArray): String
572:    fun decryptWithHardwareKey(context: Context, encodedPayload: String): ByteArray
576:        fun decryptWithKey(key: SecretKey, payload: String): ByteArray
617:    fun openSoftwareAesGcmPreferences(
626:        fun hashKeyTag(plainKey: String): String
633:        fun sealValue(keyTag: String, plainValue: String): String
645:        fun unsealValue(keyTag: String, sealed: String): String?
663:            private fun getTypedEnvelope(key: String?): org.json.JSONObject?
671:            override fun getAll(): MutableMap<String, *>
699:            override fun getString(key: String?, defValue: String?): String?
704:            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>?
713:            override fun getInt(key: String?, defValue: Int): Int
718:            override fun getLong(key: String?, defValue: Long): Long
723:            override fun getFloat(key: String?, defValue: Float): Float
728:            override fun getBoolean(key: String?, defValue: Boolean): Boolean
733:            override fun contains(key: String?): Boolean = getTypedEnvelope(key) != null
735:            override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor
739:                private fun putTyped(key: String?, type: String, value: Any?)
752:                override fun putString(key: String?, value: String?) = apply { putTyped(key, "s", value) }
753:                override fun putStringSet(key: String?, values: MutableSet<String>?) = apply
756:                override fun putInt(key: String?, value: Int) = apply { putTyped(key, "i", value) }
757:                override fun putLong(key: String?, value: Long) = apply { putTyped(key, "l", value) }
758:                override fun putFloat(key: String?, value: Float) = apply { putTyped(key, "f", value.toDouble()) }
759:                override fun putBoolean(key: String?, value: Boolean) = apply { putTyped(key, "b", value) }
760:                override fun remove(key: String?) = apply { if (key != null) pendingPuts[key] = null }
761:                override fun clear() = apply { clearAll = true; pendingPuts.clear() }
763:                private fun applyPending(sync: Boolean): Boolean
784:                override fun commit(): Boolean = applyPending(sync = true)
785:                override fun apply() { applyPending(sync = false) }
788:            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?)
792:            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?)
798:    fun openEncryptedPreferences(context: Context): SharedPreferences
804:        fun createEncrypted(): SharedPreferences
857:    fun getOrCreateSqlCipherPassphrase(context: Context): ByteArray
870:    fun saveHardwareSessionToken(context: Context, sessionTokenJson: String)
877:    fun readHardwareSessionToken(context: Context): String?
885:    fun clearHardwareSessionToken(context: Context)
896:class MemoryScrubberLifecycleObserver(
905:        fun registerSensitiveChars(buffer: CharArray)
909:        fun registerSensitiveBytes(buffer: ByteArray)
913:        fun scrubAllRegisteredBuffersNow()
925:    override fun onStop(owner: LifecycleOwner)
946:object StringShield
957:    private external fun unshieldNative(encodedBytes: ByteArray, keyMask: Int): String
959:    private fun opaqueTrue(seed: Int): Boolean
964:    fun shield(plain: String, keyMask: Int = 0x5A): ByteArray
974:    fun unshield(encodedBytes: ByteArray, keyMask: Int = 0x5A): String
982:    private fun unshieldJvm(encodedBytes: ByteArray, keyMask: Int): String
997:    fun unshieldToChars(encodedBytes: ByteArray, keyMask: Int = 0x5A): CharArray
1010:object BaselineProfileOptimization
1011:    fun installAsync(context: Context)
```

### app/src/main/java/com/example/security/NativeSecurityBridge.kt
```
18:object NativeSecurityBridge
30:    external fun verifyEnvironmentIntegrity(context: Context): Boolean
34:    external fun deriveKeyMaterial(): ByteArray
36:    fun isEnvironmentIntact(context: Context): Boolean
48:    fun getHardwareDerivedKeyMask(): ByteArray
```

### app/src/main/java/com/example/security/PreExamSecurityGate.kt
```
24:data class PreExamSanitizationReport(
53:object PreExamSecurityGate
58:    fun sanitizeAndAuditExamEnvironment(context: Context): PreExamSanitizationReport
128:    fun scrubSystemClipboard(context: Context): Boolean = runCatching
140:    private fun isUsbDebuggingActive(context: Context): Boolean = runCatching
144:    private fun isDeveloperOptionsActive(context: Context): Boolean = runCatching
148:    private fun isVpnTunnelActive(context: Context): Boolean = runCatching
156:    private fun detectConnectedBluetoothAudioOutputs(context: Context): List<String> = runCatching
```

### app/src/main/java/com/example/security/RaspAndRootShieldManager.kt
```
27:object RaspAndRootShieldManager : ThreatListener.ThreatDetected
39:    enum class RaspInitState { NOT_INITIALIZED, INITIALIZED, FAILED }
61:    fun clearForTestsIfAny()
71:    fun isRaspProtectionActive(): Boolean =
75:    fun isFailSecure(): Boolean = !isRaspProtectionActive()
77:    fun initializeShield(context: Context, expectedCertBase64Hash: String)
148:    private fun markRaspInitialized()
154:    private fun markRaspInitFailed(reason: String)
161:    override fun onRootDetected()
165:    override fun onDebuggerDetected()
169:    override fun onEmulatorDetected()
173:    override fun onTamperDetected()
177:    override fun onUntrustedInstallationSourceDetected()
185:    fun isOfficialDirectApkSigned(context: Context?, expectedCertSha256: String): Boolean
193:    override fun onHookDetected()
197:    override fun onDeviceBindingDetected()
201:    override fun onObfuscationIssuesDetected()
205:    override fun onMalwareDetected(apps: MutableList<SuspiciousAppInfo>?)
209:    override fun onScreenshotDetected()
213:    override fun onScreenRecordingDetected()
217:    fun onMultiInstanceDetected()
```

### app/src/main/java/com/example/security/Rfc6238TotpValidator.kt
```
19:object Rfc6238TotpValidator
25:    enum class MacAlgorithm(val macName: String)
45:    private data class LockoutState(val failures: Int, val lockedUntilMs: Long)
51:    fun generateBase32Secret(byteLength: Int = 20): String
72:    fun verifyCode(
150:    fun generateCurrentCode(
165:    private fun generateHotp(secret: ByteArray, counter: Long, digits: Int, algorithm: MacAlgorithm): String
181:    private fun sha256Hex(data: ByteArray): String
187:    fun clearReplayCacheForTests(context: Context? = null)
203:    private fun pruneExpiredReplay(cutoffEpochMs: Long)
211:    private fun serializeReplay(map: Map<String, Long>): String =
214:    private fun parseReplay(raw: String?): Map<String, Long>
227:    private fun replayPrefs(context: Context): android.content.SharedPreferences =
231:    private fun loadPersistedReplay(context: Context): Map<String, Long> = runCatching
236:    private fun savePersistedReplay(context: Context)
244:    private fun loadPersistedLockout(context: Context): Map<String, LockoutState> = runCatching
258:    private fun savePersistedLockout(context: Context)
269:    private fun decodeBase32(input: String): ByteArray
```

### app/src/main/java/com/example/security/SecureWindowController.kt
```
12:object SecureWindowController
13:    enum class ScreenCapturePolicy { LOCKED_SENSITIVE, UNLOCKED_NORMAL }
15:    fun applyPolicy(
```

### app/src/main/java/com/example/security/SessionFingerprintManager.kt
```
28:data class BoundSessionEnvelope(
40:object SessionFingerprintManager
69:    fun computeDeviceHardwareFingerprint(context: Context): String
90:    fun captureCurrentDeviceFingerprint(context: Context): String =
97:    fun issueBoundSessionEnvelope(
137:    fun verifySessionEnvelope(
203:    fun revokeSession(nonceOrUid: String) = revokeSessionInternal(context = null, nonceOrUid = nonceOrUid)
206:    fun revokeSession(context: Context, nonceOrUid: String) = revokeSessionInternal(context, nonceOrUid)
209:    private fun revokeSessionInternal(context: Context?, nonceOrUid: String)
216:    fun clearReplayCacheForTests(context: Context? = null)
236:    private fun rememberContext(context: Context)
247:    private fun loadPersistentStateLocked(appCtx: Context)
256:    private fun persistConsumedNoncesLocked()
266:    private fun persistRevokedTokensLocked()
277:    private fun consumeNonce(nonce: String, nowEpochMs: Long): Boolean
288:    private fun pruneConsumedNoncesLocked(nowEpochMs: Long)
296:    private fun serializeMap(map: Map<String, Long>): String =
299:    private fun parseMap(raw: String?): Map<String, Long>
312:    private fun getOrCreateSigningKey(context: Context): SecretKey
352:    fun computeEnvelopeHmac(
```

### app/src/main/java/com/example/security/StudentRegistrationNumberClient.kt
```
12:object StudentRegistrationNumberClient
15:    suspend fun allocate(context: Context): String
```

### app/src/main/java/com/example/security/TinkMaterialVault.kt
```
27:object TinkMaterialVault
46:    private fun isRobolectric(): Boolean =
49:    private fun getEngine(context: Context): StreamingAead
90:    fun getOrCreateAead(context: Context? = null): Aead
151:    fun encryptBytes(
162:    fun decryptBytes(
170:    fun encryptMaterialToDisk(
182:    fun openDecryptedMaterialStream(
191:    fun encryptBytesToVaultFile(
202:    fun decryptVaultFileToBytes(
215:    class TinkVaultUnavailableException(
```

### app/src/main/java/com/example/ui/auth/NeonWaveLoginScreen.kt
```
44:private tailrec fun Context.findActivity(): Activity? = when (this)
51:fun NeonWaveLoginScreen(
733:fun TotpMfaChallengeDialog(
```

### app/src/main/java/com/example/ui/designsystem/DesignTokens.kt
```
36:data class RolePalette(
47:object WciColors
273:    fun paletteForRole(role: PortalRole): RolePalette = when (role)
280:    fun paletteForKey(roleKey: String): RolePalette =
283:    fun paletteForRoute(routeId: String, fallbackRole: PortalRole): RolePalette = when (routeId)
294:object WciRadius
303:object WciSpacing
313:object WciMotion
317:    fun <T> bouncySpring() = spring<T>(
322:    fun <T> snappySpring() = spring<T>(
327:    fun <T> gentleSpring() = spring<T>(
332:    fun <T> fastTween(durationMs: Int = 220) = tween<T>(
```

### app/src/main/java/com/example/ui/designsystem/Materials.kt
```
96:fun GlassCard(
319:fun LiquidPill(
450:fun ClayActionTile(
587:fun Modifier.neonBorder(
606:fun ShimmerButton(
739:fun NeonWaveBackground(
893:fun CountUpInt(
919:fun formatInrPaise(amountPaise: Long): String
927:fun MoneyTicker(
957:fun SparklineCanvas(
1003:fun DonutProgressRing(
1065:fun HoldToConfirmButton(
1130:fun wciOutlinedTextFieldColors(
1148:fun EmptyStateCard(
1210:fun QrMatrixBadge(
```

### app/src/main/java/com/example/ui/modules/AcademicsAndFinanceModules.kt
```
46:fun CoursesAndBatchesModuleScreen(
326:fun AttendanceModuleScreen(
1019:        fun runCampusGeofenceVerification()
1324:fun FinanceAndPayrollModuleScreen(
```

### app/src/main/java/com/example/ui/modules/DashboardAndPeopleModules.kt
```
55:private fun isStrongProvisioningPassword(value: String): Boolean
65:private fun encodePhotoUriToCompactDataUri(context: Context, uri: Uri): String
89:private fun resolveAttachedDocumentMeta(context: Context, uri: Uri): String
107:fun StudentAvatarThumbnail(
168:fun AdminDashboardModule(
1147:fun StudentsModuleScreen(
1463:private fun EnrollStudentDialog(
1735:private fun Student360DetailDialog(
1943:fun AdmissionsCrmModuleScreen(
2100:fun StaffAndGuardiansModuleScreen(
```

### app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt
```
70:private object NoOpExamTextToolbar : TextToolbar
72:    override fun showMenu(
81:    override fun hide() = Unit
84:private data class DraftCustomMcq(
93:private fun parseCustomExamQuestions(questionsJson: String, courseName: String): List<ExamQuestionItem>
97:private enum class ExamWindowStatus { UPCOMING, LIVE, ENDED, UNSCHEDULED }
99:private data class ExamScheduleEvaluation(
106:private fun evaluateExamScheduleWindow(
144:private fun hasStudentAlreadyAttemptedExam(
166:fun ExamsMaterialsCertificatesModuleScreen(
2538:fun InboxAndLiveClassesModuleScreen(
2871:fun AiHubModuleScreen(
```

### app/src/main/java/com/example/ui/modules/ReportsInventorySupportSecuritySettingsModules.kt
```
46:fun ReportsInventorySupportModuleScreen(
361:fun SecurityBackupSettingsModuleScreen(
```

### app/src/main/java/com/example/ui/portal/PortalShellScreen.kt
```
53:data class ModuleDestination(
63:object PortalModuleDestination
109:fun allowedDrawerDestinationsForRole(role: PortalRole): List<ModuleDestination>
197:private fun bottomTabsForRole(role: PortalRole): List<ModuleDestination> = when (role)
229:fun PortalShellScreen(
281:private fun PortalShellBody(
1044:private fun WciTopBar(
1238:private fun WciNavigationRail(
1301:private fun WciBottomBar(
```

### app/src/main/java/com/example/ui/security/RequireAccess.kt
```
15:object RequireAccessPolicy
17:    fun evaluateAccess(
56:fun RequireAccess(
```

### app/src/main/java/com/example/ui/theme/Theme.kt
```
112:fun WaqarInstituteTheme(
168:fun MyApplicationTheme(
```

### app/src/main/java/com/example/util/DocumentExportHelper.kt
```
26:object DocumentExportHelper
28:    fun exportAndShareFeeReceiptPdf(
89:    fun exportAndShareCertificatePdf(
131:    fun exportAndShareOfficialAutoFilledCertificatePdf(
150:    private fun exportOfficialTemplatePdf(
243:    fun exportAndShareMarkSheetPdf(
295:    fun exportAndSharePayslipPdf(
337:    private fun sanitizeCsvField(raw: String, quoteAlways: Boolean = false): String
352:    fun exportAndShareStudentsCsv(context: Context, students: List<StudentRecord>)
378:    fun exportAndShareTextOrJson(
393:    private fun drawHeader(canvas: Canvas, instituteName: String, subtitle: String)
410:    private fun drawFooter(canvas: Canvas, footerText: String)
419:    private fun saveAndShareFile(
```

### app/src/main/java/com/example/viewmodel/InstituteViewModel.kt
```
46:enum class ProvisioningStatus
54:data class InstituteUiState(
103:class InstituteViewModel(
112:    private fun isStrongProvisioningPassword(value: String): Boolean
163:    private fun computeAuthLockoutDurationMs(failures: Int): Long
248:    private fun currentActorUid(): String? =
251:    private fun ensureActiveSessionOrSignOut(): Boolean
270:    fun updateStudentPagingSearch(query: String)
274:    fun refreshRaspSecurityAudit(context: Context)
283:    private fun normKey(raw: String): String = TeacherScopeMatcher.normKey(raw)
285:    private fun slugKey(raw: String): String = TeacherScopeMatcher.slugKey(raw)
296:    private fun recomputeRoleScopedData()
363:        fun matchesStudent(student: StudentRecord): Boolean
622:    fun authenticateWithPortalCredentials(
781:    fun refreshAdminConfiguredState()
791:    fun dismissFirstRunAdminSetup()
795:    fun completeFirstRunAdminSetup(
872:    fun updateAdminCredentials(
915:    fun rotateAdminPortalCredentials(
973:    fun provisionRoleCredential(
1043:    fun deleteRoleCredential(username: String)
1054:    fun onAuthenticatedUser(
1171:    private fun cancelRealtimeStreams()
1177:    private fun startRealtimeStreamsIfNeeded(uid: String)
1401:    fun postMessage(msg: String?)
1405:    fun switchPortalRole(role: PortalRole)
1420:    fun verifyTotpMfa(code: String): Boolean
1456:    fun toggleMfaEnrollment(enabled: Boolean)
1472:    fun unlockBiometricGate()
1476:    fun lockBiometricGate()
1480:    fun revokeSession(session: DeviceSession)
1490:    fun signOut(reasonMessage: String? = null)
1573:    fun addOrUpdateStudent(
1789:    fun deleteStudent(student: StudentRecord)
1806:    fun linkStudentAadhaar(studentId: String, rawAadhaar: String): Boolean
1852:    fun saveEnquiry(
1893:    fun convertEnquiryToStudent(enquiry: AdmissionEnquiry, totalFeeInr: Long, batchName: String)
1922:    fun saveCourse(
1957:    fun saveBatch(
2008:    fun assignBatchAdminTeacher(batch: BatchRecord, teacherName: String)
2043:    fun assignBatchAdminTeacher(batchId: String, teacher: StaffMember)
2074:    fun getStudentCountForBatch(
2085:    fun markBatchAttendanceInBulk(
2132:    fun markAttendance(
2194:    fun syncOfflineAttendanceQueue()
2229:    fun createFeeInvoiceAndReceipt(
2287:    fun updateFeeInvoice(
2326:    fun recordVerifiedPendingUpiTransaction(record: UpiTransactionRecord)
2341:    fun adminApproveUpiTransaction(
2506:    fun adminRejectUpiTransaction(txn: UpiTransactionRecord, reason: String = "UTR not found in bank statement")
2544:    fun adminReconcileMerchantAlertText(rawAlertText: String)
2567:    fun configureStudentAutoEmiAndMonthlyFee(
2661:    fun triggerMonthlyEmiDeductionNotice(ledger: StudentFeesLedgerRecord)
2699:    fun addLedgerEntry(
2740:    fun createExam(
2822:    fun recordExamResult(
2885:    fun saveStudyMaterial(
2923:    fun issueCertificate(
3004:    fun saveStaffMember(
3138:    fun runStaffPayroll(
3174:    fun saveGuardianLink(
3269:    fun publishAnnouncement(
3299:    fun scheduleLiveClass(
3336:    fun askAiAssistant(featureType: String, promptText: String)
3383:    fun analyzeImageWithAi(bitmap: Bitmap, question: String)
3421:    fun saveInventoryAsset(
3453:    fun submitSupportTicket(
3485:    fun resolveTicket(ticket: SupportTicket, resolutionNotes: String)
3500:    fun createCloudBackupSnapshot(title: String): String
3536:    fun exportEncryptedWciBackup(context: Context, passphrase: String)
3616:    fun restoreEncryptedWciBackup(encryptedBytes: ByteArray, passphrase: String)
3712:    fun setDarkTheme(dark: Boolean) = viewModelScope.launch { prefsManager.setDarkTheme(dark) }
3713:    fun setLanguage(lang: String) = viewModelScope.launch
3717:    fun setUiTierOverride(tier: String) = viewModelScope.launch { prefsManager.setUiTierOverride(tier) }
3718:    fun setReduceMotion(reduce: Boolean) = viewModelScope.launch { prefsManager.setReduceMotion(reduce) }
3719:    fun setBiometricLockEnabled(enabled: Boolean) = viewModelScope.launch { prefsManager.setBiometricLock(enabled) }
3720:    fun setFlagSecureEnabled(enabled: Boolean) = viewModelScope.launch { prefsManager.setFlagSecure(enabled) }
3722:    fun saveInstituteBranding(
3752:    fun recordAudit(
3793:    fun reportSecurityIncidentAndNotifyAdmin(
3819:    fun suspendStudentAccountForSecurityViolation(targetId: String)
3851:    private fun todayIso(): String =
3854:    class Factory(private val context: Context) : ViewModelProvider.Factory
3856:        override fun <T : ViewModel> create(modelClass: Class<T>): T
3869:internal object TeacherScopeMatcher
3870:    fun normKey(raw: String): String =
3873:    fun slugKey(raw: String): String =
3876:    fun filterBatchesForTeacher(
3896:    fun filterStudentsForTeacher(
```

### app/src/main/java/com/waqar/institute/academic/AcademicProSuiteEngine.kt
```
33:object AcademicProSuiteEngine
41:    data class ParsedStudentQr(
50:    sealed class DualFactorAttendanceResult
51:        data class Verified(
57:        data class Rejected(val reason: String) : DualFactorAttendanceResult()
60:    fun generateSignedStudentQrPayload(student: StudentRecord): String
70:    fun parseAndVerifyStudentQrPayload(rawQr: String): ParsedStudentQr?
94:    fun verifyQrAndFaceDualFactorAttendance(
148:    suspend fun verifyDualQrAndFaceBiometric(
173:    enum class LabPcStatus(val label: String)
179:    data class LabWorkstation(
192:    data class SyllabusTopicMilestone(
210:    fun resetDefaultLabAndSyllabusIfEmpty()
253:    fun getAllWorkstations(): List<LabWorkstation>
258:    fun assignStudentToWorkstation(
286:    fun setWorkstationMaintenanceStatus(
324:    fun getSyllabusTopics(courseFilter: String = ""): List<SyllabusTopicMilestone>
331:    fun toggleSyllabusTopicCompletion(
348:    fun addCustomSyllabusTopic(
367:    fun computeCourseCompletionPercent(courseName: String): Int
378:    data class GeneratedPdfArtifact(
392:    data class LabSeatAllocation(
401:    fun autoAllotExamLabPcSeats(
428:    fun generateStudentIdCardPdf(
534:    fun generateExamAdmitCardPdf(
663:    private fun ensureValidPdfOnDisk(
689:    private fun drawDeterministicQrMatrixOnCanvas(
711:    data class TypingPassage(
719:    data class TypingTestEvaluation(
757:    fun evaluateTypingPerformance(
```

### app/src/main/java/com/waqar/institute/academic/AcademicProSuiteScreen.kt
```
88:fun AcademicProSuiteScreen(
197:private fun QrAndFaceDualScannerTab(
388:private fun LabPcAllotmentAndSyllabusTab(
623:private fun PdfIdAndAdmitCardStudioTab(
875:private fun TypingSpeedArenaTab(
1037:private fun MetricPill(label: String, value: String, color: Color)
1051:private fun BrahmastraProPlusAndBiometricTab(
1119:private fun SecurityRuleBadge(title: String, detail: String, passed: Boolean)
```

### app/src/main/java/com/waqar/institute/admin/AdminPdfQuestionBankService.kt
```
31:object AdminPdfQuestionBankService
33:    data class NormalizedQuestionSchema(
43:    data class NormalizedFirestoreExamSchema(
67:        fun toFirestoreDocumentMap(): Map<String, Any> = linkedMapOf(
88:        fun toExamRecord(): ExamRecord = ExamRecord(
110:    suspend fun parseUploadedPdfToFirestoreSchema(
157:    fun parsePdfBytesToFirestoreSchema(
210:    fun transformQuestionsToFirestoreSchema(
305:    suspend fun parseAndPublishPdfQuestionBankToFirestore(
339:    private fun currentDateIso(): String
```

### app/src/main/java/com/waqar/institute/ai/AiRateLimiterManager.kt
```
47:object AiRateLimiterManager
78:    private data class StudentQuotaState(
84:    private data class StudentLockState(
125:    sealed class GuardrailCheckResult
126:        data object Allowed : GuardrailCheckResult()
127:        data class RateLimited(val waitSeconds: Long, val message: String) : GuardrailCheckResult()
128:        data class BlockedByAcademicGuardrail(val message: String) : GuardrailCheckResult()
129:        data class SecurityWarningStrikeOne(val message: String) : GuardrailCheckResult()
130:        data class LockedOut24Hours(val remainingMinutes: Long, val message: String) : GuardrailCheckResult()
133:    fun attachContext(context: Context)
139:    private fun resolveContext(context: Context? = null): Context?
150:    private fun monotonicNowMs(overrideElapsedMs: Long?): Long
155:    private fun epochNowMs(overrideEpochMs: Long?): Long = overrideEpochMs ?: System.currentTimeMillis()
157:    private fun normalizePromptForInspection(raw: String): String
162:    fun isSecurityAttackPrompt(promptText: String): Boolean
168:    fun isCasualChitChatOrOffTopic(promptText: String): Boolean
175:    private fun loadLockState(userKey: String, context: Context?): StudentLockState
191:    private fun persistLockState(userKey: String, state: StudentLockState, context: Context?)
203:    private fun loadQuotaState(userKey: String, context: Context?): StudentQuotaState
219:    private fun persistQuotaState(userKey: String, state: StudentQuotaState, context: Context?)
237:    fun evaluatePreCacheGuardrails(
309:    fun recordSecurityViolationStrike(
366:    fun mirrorServerSecurityLock(
397:    fun checkAndConsumeLiveQuota(
451:    fun evaluateRequest(
465:    fun tryConsumeLastResortGeminiQuota(nowElapsedMs: Long? = null): Boolean
492:    suspend fun unlockStudentAiTutorByAdmin(
527:    suspend fun syncServerLockState(context: Context?, studentUid: String, role: PortalRole)
546:    private fun dispatchSecurityAlertAsync(
575:    fun recordTokensConsumed(userId: String, role: PortalRole, tokens: Int)
581:    fun getRemainingDailyLiveQueries(userId: String, role: PortalRole, context: Context? = null): Int
595:    fun getRemainingHourlyQueries(userId: String, role: PortalRole): Int =
598:    fun buildInstituteGuardrailSystemPrompt(role: String, languageCode: String, featureType: String): String
613:    internal fun resetAllForTests(context: Context? = null)
```

### app/src/main/java/com/waqar/institute/biometric/AdminFaceConversionAndGateManager.kt
```
100:object AdminFaceConversionAndGateManager
111:    data class AuthorizedAdminFaceProfile(
123:    sealed class AdminFaceMatchOutcome
124:        data class Matched(
130:        data class Mismatch(
135:        data class Error(
145:    fun isAdminVerifiedForCurrentSession(adminKey: String): Boolean
152:    fun recordSuccessfulAdminVerification(adminKey: String)
157:    fun clearAdminLoginSessionVerification()
165:    fun generateSecureOneTimeAdminPassword(): String
194:    fun isStrongAdminPassword(password: String): Boolean
208:    fun loadBundledMasterAdminBitmap(context: Context): Bitmap? = null
213:    fun encodeBitmapToCompactDataUri(bitmap: Bitmap, maxDimensionPx: Int = 320, quality: Int = 78): String
235:    fun extractDeterministic128DVisualSignature(bitmap: Bitmap): FloatArray
299:    private fun l2NormalizeVector(vec: FloatArray): FloatArray
317:    suspend fun extractAdminBiometricVectorsFromBitmap(
361:    suspend fun enrollAdminFaceBitmapToVault(
394:    suspend fun ensureMasterAdminPhotoEnrolled(context: Context): AuthorizedAdminFaceProfile? =
405:    private suspend fun syncAdminFaceProfileToFirestore(
436:    suspend fun fetchAllAuthorizedAdminFaces(context: Context): List<AuthorizedAdminFaceProfile> =
507:    suspend fun enrollConvertedAdminToFirebase(
588:    suspend fun provisionBranchAdminCredentialsOnly(
649:    suspend fun verifyLiveBitmapAgainstAdminVault(
702:    suspend fun verifyLiveFaceObjectAgainstAdminVault(
744:    private fun saveAdminProfileToLocalVault(context: Context, profile: AuthorizedAdminFaceProfile)
772:    private fun loadLocalAdminVault(context: Context): List<AuthorizedAdminFaceProfile>
816:fun AdminBiometricGateOverlay(
833:fun AdminConversionModuleScreen(
```

### app/src/main/java/com/waqar/institute/biometric/BiometricScreenSpoofDetector.kt
```
15:object BiometricScreenSpoofDetector
19:    data class SpoofAuditResult(
27:    fun isMobileFaceNetAssetBundled(context: Context?): Boolean
35:    fun analyzeFrameForScreenOrPrintSpoof(
```

### app/src/main/java/com/waqar/institute/biometric/FaceBiometricVerificationEngine.kt
```
38:object FaceBiometricVerificationEngine
49:    sealed class BiometricMatchResult
50:        data class Verified(
58:        data class SpoofOrLivenessFailed(val reason: String) : BiometricMatchResult()
60:        data class Mismatch(val cosineSimilarity: Float, val message: String) : BiometricMatchResult()
62:        data class Error(val errorMessage: String) : BiometricMatchResult()
65:    sealed class EnrollmentLookupResult
66:        data class Found(val embedding: FloatArray, val sourceKey: String) : EnrollmentLookupResult()
67:        object Missing : EnrollmentLookupResult()
68:        data class Corrupted(val reason: String) : EnrollmentLookupResult()
69:        data class Unavailable(val reason: String) : EnrollmentLookupResult()
81:    private external fun nativeComputeCosineSimilarity(liveVec: FloatArray, enrolledVec: FloatArray): Float
84:    private external fun nativeNormalizeEmbedding(rawVec: FloatArray): FloatArray
89:    fun computeCosineSimilaritySafe(vecA: FloatArray, vecB: FloatArray): Float
114:    private fun openSecureVaultPrefs(context: android.content.Context): android.content.SharedPreferences?
126:    suspend fun enrollTeacherProfilePhoto(
210:    fun getEnrolledTeacherPhotoUri(
249:    fun getLocalEnrolledEmbedding(
295:    suspend fun verifyTeacherWithEnrolledProfilePhoto(
305:    fun isInvalidTeacherUid(teacherUid: String): Boolean
310:    fun isValidEmbeddingVector(vec: FloatArray): Boolean
320:    private fun buildCandidateKeys(teacherUid: String, teacherName: String): List<String>
334:    fun decodeDataUriToBitmap(dataUri: String): Bitmap?
343:    fun hasMinimumCoreLandmarks(face: Face): Boolean
351:    suspend fun resolveEnrolledEmbeddingResult(
460:    fun evaluateLiveVectorAgainstEnrollment(
510:    suspend fun verifyTeacherLiveFace(
611:    suspend fun verifyTeacherLiveFaceWithFaceObject(
654:    suspend fun enrollTeacherFirstTimeLiveBlinkEmbedding(
740:    suspend fun enrollOrVerifyTeacherLiveBlinkWithFaceObject(
803:    fun isNeuralModelAssetAvailable(context: android.content.Context?): Boolean
812:    private fun loadModelMappedBuffer(context: android.content.Context): MappedByteBuffer?
822:    private fun getOrCreateNeuralInterpreter(context: android.content.Context?): Interpreter?
842:    fun extractNeuralMobileFaceNetEmbedding(
880:    fun loadStudentBitmapFromUri(context: android.content.Context, photoUri: String): Bitmap?
897:    suspend fun extractEmbeddingFromBitmapSuspend(
915:    fun alignAndCropFace112x112(source: Bitmap, face: Face): Bitmap
960:    fun extractUnified128DFaceIdentityEmbedding(sourceBitmap: Bitmap, face: Face): FloatArray
1074:    fun extract128DFacialEmbedding(face: Face, context: android.content.Context? = null): FloatArray
```

### app/src/main/java/com/waqar/institute/biometric/FaceLivenessManager.kt
```
30:object FaceLivenessManager
40:    fun nextRandomizedHeadTurnDirection(): String =
43:    data class FrameTelemetry(
54:    sealed class LivenessSequenceVerdict
55:        data class Passed(
65:        data class Failed(
87:    suspend fun evaluateBitmapFrameSeries(
165:    fun evaluateFrameTelemetrySeries(
288:    fun extract128DEmbeddingFromMlKitFace(face: Face, imageWidth: Int, imageHeight: Int): FloatArray
322:    fun l2Normalize(vec: FloatArray): FloatArray
```

### app/src/main/java/com/waqar/institute/biometric/HardwareBiometricAttestor.kt
```
21:object HardwareBiometricAttestor
25:    enum class LivenessChallenge(val label: String, val instruction: String)
32:    data class FrontCameraHardwareStatus(
38:    data class BiometricAttestationReceipt(
48:    fun nextRandomChallenge(): LivenessChallenge
57:    fun verifyPhysicalFrontCameraPresent(context: Context): FrontCameraHardwareStatus
109:    fun evaluateChallengeSatisfied(
139:    fun evaluateChallengeSatisfied(
149:    fun verifyFrameAgainstScreenSpoof(
158:    fun issueKeystoreAttestedPassReceipt(
210:    data class BiometricActionSignature(
219:    private fun getOrCreateBiometricActionSignatureObject(): java.security.Signature?
263:    fun signPayloadWithFallbackKeystore(
321:    fun signCriticalAdminActionWithCryptoObject(
360:                    override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult)
384:                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence)
427:                        override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult)
451:                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence)
```

### app/src/main/java/com/waqar/institute/biometric/MultiStageBiometricCoordinator.kt
```
16:object MultiStageBiometricCoordinator
30:    sealed class TeacherMultiAngleLivenessResult
31:        data class Verified(
38:        data class Rejected(val reason: String) : TeacherMultiAngleLivenessResult()
47:    fun evaluateTeacherBlinkAndHeadTurnLiveness(
96:    sealed class ExamProctoringVerdict
97:        data class VerifiedPresence(
102:        data class CandidateMissing(
108:        data class MultipleFacesDetected(
115:        data class IdentityMismatch(
122:        data class VerificationRejected(
135:    fun auditExamProctoringFrame(
182:    fun getExamProctoringStrikeCount(studentId: String): Int =
189:    enum class CriticalAdminAction(val label: String)
196:    fun isAdminStepUpVerifiedWithinWindow(nowEpochMs: Long = System.currentTimeMillis()): Boolean
201:    fun recordAdminStepUpFaceVerification(nowEpochMs: Long = System.currentTimeMillis())
209:    suspend fun verifyAdminStepUpWithLiveBitmap(
223:    fun clearStateForTests()
```

### app/src/main/java/com/waqar/institute/biometric/TeacherAttendanceSyncManager.kt
```
29:object TeacherAttendanceSyncManager
31:    private fun currentIsoDate(): String =
34:    private fun currentReadableTime(): String =
37:    sealed class TeacherAttendanceSyncResult
38:        data class Synced(val docId: String) : TeacherAttendanceSyncResult()
39:        data class QueuedOffline(val docId: String, val reason: String) : TeacherAttendanceSyncResult()
40:        data class Failed(val reason: String) : TeacherAttendanceSyncResult()
43:    private suspend fun loadVerifiedSessionProfile(context: Context): UserProfile?
58:    suspend fun markTeacherPresentOnBiometricPass(
180:    suspend fun evaluateDailyCutoffAndAutoMarkAbsent(
```

### app/src/main/java/com/waqar/institute/biometric/TeacherBiometricGateManager.kt
```
98:object TeacherBiometricGateManager
107:    private fun readVerifiedTimestampMs(context: Context, cleanId: String): Long
125:    private fun normalizeTeacherGateId(teacherUid: String): String?
134:    fun isTeacherVerifiedForCurrentLogin(teacherUid: String): Boolean
139:    fun recordSuccessfulLoginVerification(context: Context, teacherUid: String, cosineScore: Float)
145:    fun clearLoginVerificationOnAuthChange(teacherUid: String? = null)
153:    fun isTeacherVerifiedWithin24Hours(context: Context, teacherUid: String): Boolean
161:    fun getRemainingGateValidityMinutes(context: Context, teacherUid: String): Long
169:    fun recordSuccessful24HourVerification(context: Context, teacherUid: String, cosineScore: Float)
197:enum class BiometricScanState
229:fun TeacherBiometricGateOverlay(
933:internal fun ScannerOverlay(
1130:internal fun CameraCircle(
1184:internal fun GradientBackground(content: @Composable BoxScope.() -> Unit)
1211:private fun DrawScope.glow(color: Color, center: Offset, radius: Float)
1224:internal fun processLiveFrame(
```

### app/src/main/java/com/waqar/institute/biometric/TeacherGpsGeofenceVerifier.kt
```
35:object TeacherGpsGeofenceVerifier
62:    sealed class GeofenceVerificationResult
63:        data class InsidePremises(
69:        data class OutsidePremises(
76:        data class MockLocationRejected(
82:        data class LocationUnavailable(
92:    fun isMockLocation(location: Location): Boolean
107:    fun calculateDistanceFromInstituteMeters(
126:    fun evaluateLocation(location: Location?): GeofenceVerificationResult
206:    fun hasFineOrCoarseLocationPermission(context: Context): Boolean
223:    suspend fun verifyTeacherLocationBeforeBiometric(
```

### app/src/main/java/com/waqar/institute/cache/PortalStateCacheManager.kt
```
30:data class PortalDashboardSnapshot(
40:object PortalStateCacheManager
44:    private data class VerifiedSession(val uid: String, val role: PortalRole)
64:    fun bindVerifiedSession(profile: UserProfile?, role: PortalRole)
80:    private fun isBound(uid: String, role: PortalRole): Boolean
87:    private fun sessionKey(uid: String, role: PortalRole): String = "${uid.trim()}|${role.key}"
89:    fun getSnapshotForRole(uid: String, role: PortalRole): PortalDashboardSnapshot
97:    fun updateRoleSnapshot(
136:    fun cacheScopedData(
152:    fun getCachedStudents(uid: String, role: PortalRole): List<StudentRecord>? =
154:    fun getCachedBatches(uid: String, role: PortalRole): List<BatchRecord>? =
156:    fun getCachedCourses(uid: String, role: PortalRole): List<CourseRecord>? =
158:    fun getCachedFees(uid: String, role: PortalRole): List<FeeInvoice>? =
164:    fun clearCache()
```

### app/src/main/java/com/waqar/institute/certificate/CertificateGeneratorViewModel.kt
```
55:data class AutoFilledCertificateModel(
90:class CertificateGeneratorViewModel : ViewModel()
95:        fun buildAutoFilledCertificate(
271:fun WaqarOfficialDynamicCertificateCard(
```

### app/src/main/java/com/waqar/institute/certificate/CertificateQrGenerator.kt
```
21:object CertificateQrGenerator
29:    fun buildVerificationUrl(
64:    fun buildCompactScannableUrl(
84:    fun generateScannableQrBitmap(
117:    fun generateScannableQrMatrix(content: String): Array<BooleanArray>
125:    fun computeCanonicalVerificationHash(
145:    private fun sha256ShortHex(input: String): String
154:    private data class QrVersionSpec(
188:    private fun encodeIso18004QrMatrix(text: String): Array<BooleanArray>
209:    private fun buildDataCodewords(payload: ByteArray, spec: QrVersionSpec): IntArray
211:        fun appendBits(value: Int, numBits: Int)
251:    private fun interleaveWithReedSolomon(dataCodewords: IntArray, spec: QrVersionSpec): IntArray
308:    private fun gfMul(a: Int, b: Int): Int
313:    private fun buildGeneratorPolynomial(degree: Int): IntArray
327:    private fun computeReedSolomonEc(data: IntArray, ecLen: Int): IntArray
343:    private fun constructAndMaskModuleMatrix(codewords: IntArray, spec: QrVersionSpec): Array<BooleanArray>
348:        fun setFunctionModule(r: Int, c: Int, dark: Boolean)
355:        fun drawFinderPattern(topRow: Int, leftCol: Int)
458:    private fun drawFormatBits(modules: Array<BooleanArray>, dim: Int, eclBits: Int, maskPattern: Int)
466:        fun bitAt(idx: Int): Boolean = ((bits ushr idx) and 1) != 0
```

### app/src/main/java/com/waqar/institute/communication/WhatsAppInstituteAlertHelper.kt
```
11:object WhatsAppInstituteAlertHelper
16:    fun sendWhatsAppMessage(context: Context, rawPhone: String, message: String): Boolean
32:    fun sendExamResultAlert(
47:    fun sendFeeOrAutoEmiAlert(
59:    fun sendAbsentAlert(
```

### app/src/main/java/com/waqar/institute/consensus/ZkpAndCrdtConsensusEngine.kt
```
16:object ZkpAndCrdtConsensusEngine
30:    data class SchnorrZkProof(
41:    fun generateSchnorrZeroKnowledgeProof(secretWitness: String, contextChallenge: String): SchnorrZkProof
70:    fun verifySchnorrZeroKnowledgeProof(proof: SchnorrZkProof, contextChallenge: String): Boolean = runCatching
96:    fun incrementVectorClock(nodeDeviceId: String): Map<String, Long>
101:    fun mergeVectorClocks(local: Map<String, Long>, remote: Map<String, Long>): Map<String, Long>
```

### app/src/main/java/com/waqar/institute/data/network/CertificatePinningClient.kt
```
24:object CertificatePinningClient
44:    fun buildCertificatePinner(): CertificatePinner =
51:    fun validateDynamicEndpointUrl(url: String): Boolean
64:    fun computeSpkiSha256Pin(certificate: X509Certificate): String
70:    fun createPinnedOkHttpClient(context: Context): OkHttpClient
88:    private class SpkiPeerVerificationInterceptor : Interceptor
89:        override fun intercept(chain: Interceptor.Chain): Response
```

### app/src/main/java/com/waqar/institute/data/repository/OfflineFirstRepository.kt
```
30:class OfflineFirstRepository(
38:    fun observeQueuedOfflineAttendance(): Flow<List<QueuedAttendanceEntity>> =
41:    fun observeCachedTimetableSlots(): Flow<List<CachedTimetableSlotEntity>> =
44:    fun pagedCachedStudents(searchQuery: String, pageSize: Int = 40): Flow<PagingData<CachedStudentEntity>>
60:    fun computeIdempotencyId(prefix: String, vararg parts: String): String
67:    suspend fun cacheStudentsLocally(students: List<StudentRecord>) = withContext(ioDispatcher)
92:    suspend fun cacheTimetableSlotsLocally(batches: List<BatchRecord>) = withContext(ioDispatcher)
115:    suspend fun recordIdempotentAttendance(
177:    suspend fun flushUnsyncedOfflineQueue(): Int = withContext(ioDispatcher)
```

### app/src/main/java/com/waqar/institute/data/sync/IdempotentSyncManager.kt
```
18:data class IdempotentMutationOperation(
34:object IdempotentSyncManager
42:    fun generateIdempotencyToken(
56:    fun canonicalPayloadDigest(payload: Map<String, Any?>): String
65:    fun enqueueIdempotentMutation(
102:    suspend fun flushPendingMutations(
146:    private fun loadQueue(prefs: android.content.SharedPreferences): List<IdempotentMutationOperation>
167:    private fun persistQueue(
188:    private fun encodeValue(value: Any?): Any = when (value)
214:    private fun decodeValue(value: Any?): Any? = when (value)
237:    internal fun pendingMutationCountForTests(context: Context): Int
242:    internal fun clearPendingMutationsForTests(context: Context)
```

### app/src/main/java/com/waqar/institute/database/InstituteDatabaseModule.kt
```
22:object InstituteDatabaseModule
44:    fun configureOptimizedFirestoreCache(firestore: FirebaseFirestore)
```

### app/src/main/java/com/waqar/institute/exam/ChatGptBulkMcqFileParser.kt
```
6:data class MasterMcqQuestion(
13:data class StudentSafeMcqQuestion(
20:data class ShuffledOptionItem(
37:object ChatGptBulkMcqFileParser
39:    fun parseBulkQuestionsAndAnswers(rawContent: String): List<MasterMcqQuestion>
102:        fun flushIfComplete()
170:    fun extractAnswerKeyMap(questions: List<MasterMcqQuestion>): Map<String, Int> =
176:    fun stripAnswerKeysForStudent(questions: List<MasterMcqQuestion>): List<StudentSafeMcqQuestion> =
198:    private fun parseCsvRow(line: String): List<String>
216:    private fun parseAnswerLetterOrIndex(raw: String, opts: List<String>): Int
```

### app/src/main/java/com/waqar/institute/exam/PerStudentExamShuffleEngine.kt
```
8:data class ExactExamGradingSummary(
29:object PerStudentExamShuffleEngine
33:    private fun deriveStudentExamSeed(examId: String, studentId: String): Long
40:    fun clearStudentExamSeed(examId: String, studentId: String)
48:    fun buildStudentShuffledPaper(
78:    fun gradeSubmissionWithExactPercentage(
```

### app/src/main/java/com/waqar/institute/ipc/ZeroCopyIpcRingManager.kt
```
8:object ZeroCopyIpcRingManager
19:    private external fun nativePublishZeroCopyFrame(frameBytes: ByteArray): Long
21:    fun publishPortalEventZeroCopy(portalTag: String, eventSummary: String): Long
```

### app/src/main/java/com/waqar/institute/ledger/ImmutableEventSourcedLedger.kt
```
16:object ImmutableEventSourcedLedger
18:    data class LedgerEventEntry(
36:    fun appendImmutableEvent(
89:    fun verifyMerkleChainIntegrity(): Boolean
119:    fun verifyExternalMerkleChain(entries: List<LedgerEventEntry>): Boolean
141:    fun latestMerkleRootHex(): String = headHash.take(16)
```

### app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt
```
18:object AppDrawer
97:    fun isSupportedForRole(role: PortalRole): Boolean = role in supportedRoles
```

### app/src/main/java/com/waqar/institute/performance/Smooth120HzOptimizer.kt
```
20:object Smooth120HzOptimizer
24:    data class SmoothnessDiagnostics(
32:    fun initializeHighRefreshPipeline(context: Context): SmoothnessDiagnostics
69:    fun shouldProcessCameraFrameAtTargetFps(
```

### app/src/main/java/com/waqar/institute/sandbox/MicroVmExamSandboxManager.kt
```
8:object MicroVmExamSandboxManager
23:    sealed class ActivationResult
24:        object Activated : ActivationResult()
25:        data class Failed(val reason: String) : ActivationResult()
29:    private external fun nativeEnterMicroVmExamSandbox(): Boolean
31:    fun activateIsolatedExamMicroVm(): Boolean
38:    fun activateIsolatedExamMicroVmResult(): ActivationResult
50:    fun runSandboxedIntegrityCheck(payload: ByteArray, rollingSeed: Long): Boolean
```

### app/src/main/java/com/waqar/institute/security/AntiHookManager.kt
```
16:object AntiHookManager
29:    data class HookInspectionReport(
37:    private external fun nativeScanFridaAndHooks(): Int
39:    fun runComprehensiveHookScan(): HookInspectionReport
69:    private fun scanProcSelfMapsForHooks(): String?
99:    private fun detectXposedOrFridaInStackTrace(): Boolean
112:    private fun isLocalFridaPortListening(): Boolean
```

### app/src/main/java/com/waqar/institute/security/AppSelfHealingManager.kt
```
14:object AppSelfHealingManager
27:    data class KernelIntegrityStatus(
34:    private external fun nativeStartKernelIntegrityDaemon()
35:    private external fun nativeVerifyExecutableSegmentCrc32(): Long
36:    private external fun nativeDetectDbiTimingAnomaly(): Boolean
41:    fun isNativeLibraryLoaded(): Boolean = nativeLoaded
43:    fun initializeSelfHealingDaemon(context: Context): KernelIntegrityStatus
51:    fun verifyRuntimeIntegrity(): KernelIntegrityStatus
```

### app/src/main/java/com/waqar/institute/security/BinaryVirtualizationBridge.kt
```
18:object BinaryVirtualizationBridge
25:    external fun executeVirtualizedCheck(payload: ByteArray, rollingSeed: Long): Boolean
27:    fun verifyCriticalPayloadInVm(
40:    fun verifySessionBinding(userId: String, portalRole: String, tokenNonce: String): Boolean
```

### app/src/main/java/com/waqar/institute/security/BrahmastraUnifiedWiringOrchestrator.kt
```
56:object BrahmastraUnifiedWiringOrchestrator : SensorEventListener
58:    data class UnifiedShieldStatus(
100:    fun bootstrapAll26BrahmastraModules(context: Context): UnifiedShieldStatus
223:    override fun onSensorChanged(event: SensorEvent?)
250:    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
259:    fun inspectGlobalActivityTouch(ev: MotionEvent): Boolean
334:    fun verifyBiometricFrameWithRealShield(
375:    fun verifyBiometricFrameWithQuantumAndLiveness(
414:    fun verifyPortalRouteAndAction(
445:    private fun resolveDefaultRouteAllowedRoles(routeId: String): Set<String>
460:    fun scanCodeSafetyBeforeExecution(sourceCode: String): CodingSandboxCage.AstScanReport
464:    suspend fun <T> executeSandboxedCodeBlock(
480:    fun guardFeeLedgerBatch(
489:    fun guardFeeLedgerBatch(feeAmountsPaise: List<Long>): Long
522:    fun embedForensicExportWatermark(rawText: String, actorUid: String): String
```

### app/src/main/java/com/waqar/institute/security/BytecodeMutator.kt
```
12:object BytecodeMutator
23:    private external fun nativeVerifyInstructionPointerFlow(): Boolean
24:    private external fun nativePolymorphicTransform(inputBytes: ByteArray, epochSalt: Int): ByteArray
26:    fun verifyExecutionFlowAndMutate(context: Context, payload: ByteArray, epochSalt: Int): ByteArray
41:    fun isInstructionPointerFlowHealthy(): Boolean
49:    private fun verifyJvmInstructionFlow(): Boolean
59:    private fun polymorphicTransformJvm(input: ByteArray, epochSalt: Int): ByteArray
```

### app/src/main/java/com/waqar/institute/security/DeviceRevocationGuard.kt
```
32:object DeviceRevocationGuard
36:    sealed class DeviceLockdownState
37:        data object Allowed : DeviceLockdownState()
39:        data class ForceUpdateRequired(
45:        data class DeviceRevoked(
56:        data class RevocationUnverified(
62:    data class RevokedDeviceEntry(
76:    fun isForceUpdateRequired(
84:    fun evaluateRevocationDocument(
111:    private fun readPersistedRevocation(context: Context): DeviceLockdownState.DeviceRevoked?
124:    private fun persistRevocation(context: Context, state: DeviceLockdownState.DeviceRevoked)
140:    suspend fun evaluateStartupAndResume(context: Context): DeviceLockdownState = withContext(Dispatchers.IO)
254:    private sealed class RevocationLookup
255:        data class Revoked(
260:        data object NotRevoked : RevocationLookup()
261:        data class Unavailable(val reason: String) : RevocationLookup()
267:    suspend fun revokeDevice(
303:    suspend fun unrevokeDevice(
338:    suspend fun fetchRevokedDevices(): List<RevokedDeviceEntry> = withContext(Dispatchers.IO)
357:    internal fun resetForTests()
```

### app/src/main/java/com/waqar/institute/security/Ed25519DocumentSigner.kt
```
18:object Ed25519DocumentSigner
28:    private fun deriveInstituteKeyPair(
45:    fun buildCanonicalPayload(vararg fields: Pair<String, String>): String =
54:    fun getOrProvisionInstituteSigningSeed(context: Context?): ByteArray
84:    fun signDocumentCanonicalPayload(canonicalPayload: String, masterSeed: ByteArray): String
93:    fun signDocumentWithInstituteKey(context: Context?, canonicalPayload: String): String
102:    fun verifyDocumentSignature(
122:    fun verifyDocumentWithInstituteKey(
```

### app/src/main/java/com/waqar/institute/security/EnterpriseCoreSecuritySuite.kt
```
41:object EnterpriseCoreSecuritySuite
61:    fun bindContext(context: Context)
69:    data class ZeroKnowledgeCipherEnvelope(
76:    fun encryptZeroKnowledgePayload(
112:    fun decryptZeroKnowledgePayload(
143:    fun getOrCreateStrongBoxBiometricKey(requireUserAuthentication: Boolean = true): SecretKey
178:    fun initBiometricGcmEncryptionCipher(requireUserAuthentication: Boolean = false): Cipher
194:    fun verifyActiveBlinkAndHeadTurnSeries(
207:    data class EphemeralEncryptedShard(
216:    fun shardConfidentialPayload(
253:    fun reassembleConfidentialShards(
285:    fun enqueueApkDownloadViaManager(
307:    fun buildFileProviderInstallIntent(context: Context, apkFile: File): Intent
319:    fun verifyDownloadedDirectApkUpdate(
333:    fun buildFileProviderInstallIntentForVerifiedDirectApkUpdate(
350:    data class RaspZeroizationReport(
356:    fun inspectRaspAndZeroizeOnIntrusion(
394:    fun zeroizeMemory(bytes: ByteArray?, chars: CharArray? = null, directBuffer: ByteBuffer? = null)
408:    fun buildWhatsAppBroadcastIntent(
425:    fun buildTelegramBroadcastIntent(
446:    fun deriveSqlCipher256BitPassphrase(context: Context): ByteArray
463:    fun migrateLegacySqlCipherDatabaseIfNeeded(context: Context, dbFile: File): Boolean
474:    private fun getOrCreateZeroKnowledgeKey(): SecretKey
498:    private fun resolveCsprngFallbackAesKey(prefKey: String, isBiometric: Boolean): SecretKey
520:    private fun sha256Bytes(text: String): ByteArray =
523:    private fun sha256Hex(bytes: ByteArray): String =
```

### app/src/main/java/com/waqar/institute/security/EnterpriseRaspShield.kt
```
14:object EnterpriseRaspShield
25:    private external fun nativeVerifyMemoryIntegrity(): Boolean
26:    private external fun nativeComputeRuntimeSignatureMask(seedNonce: Long): Int
28:    data class RaspTamperVerdict(
39:    fun evaluateAndEnforceTamperTrap(context: Context): RaspTamperVerdict
114:    private fun evaluateJvmProcIntegrity(): Boolean = runCatching
145:    private fun computeJvmRuntimeMask(seedNonce: Long): Int
156:    fun triggerSelfDestructKeyWipe(context: Context)
```

### app/src/main/java/com/waqar/institute/security/ExamDisplayAndKioskShield.kt
```
18:object ExamDisplayAndKioskShield
22:    fun hasExternalOrVirtualDisplay(context: Context): Boolean
29:    fun isMultiWindowOrPipActive(activity: Activity): Boolean
43:    fun engageExamKioskAndDisplayWatchdog(
61:            override fun onDisplayAdded(displayId: Int)
68:            override fun onDisplayRemoved(displayId: Int) = Unit
70:            override fun onDisplayChanged(displayId: Int)
80:    fun releaseExamKioskAndDisplayWatchdog(activity: Activity)
```

### app/src/main/java/com/waqar/institute/security/HardwareDpopRequestSigner.kt
```
44:object HardwareDpopRequestSigner
56:    data class DpopProofResult(
64:    private fun isRobolectric(): Boolean =
68:    private fun getOrCreateKeyPair(): Pair<PrivateKey, PublicKey>?
97:    private fun generateAndroidKeystoreEcKeyPair(useStrongBox: Boolean): Pair<PrivateKey, PublicKey>?
116:    fun getPublicKeySpkiBase64(): String?
123:    fun sha256Hex(rawBody: String): String
129:    fun resolveDeviceFingerprint(context: Context?): String
139:    fun signRequest(
188:    fun attachDpopHeaders(
215:    suspend fun registerDevicePublicKeyInFirestore(
252:    fun verifyProofLocally(
```

### app/src/main/java/com/waqar/institute/security/InstituteEncryptedBackupManager.kt
```
23:object InstituteEncryptedBackupManager
32:    fun encryptFullBackupPayload(jsonPayload: String, passphraseChars: CharArray): ByteArray
56:    fun encryptFullBackupPayload(jsonPayload: String, passphrase: String): ByteArray
61:    fun decryptFullBackupPayload(encryptedBytes: ByteArray, passphraseChars: CharArray): String
102:    fun decryptFullBackupPayload(encryptedBytes: ByteArray, passphrase: String): String
107:    fun exportEncryptedBackupFile(
144:    fun parseBackupSummary(decryptedJson: String): JSONObject = JSONObject(decryptedJson)
146:    private fun deriveAes256Key(passphraseChars: CharArray, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): ByteArray
```

### app/src/main/java/com/waqar/institute/security/MahaBrahmastraProPlusEngine.kt
```
33:object MahaBrahmastraProPlusEngine
56:    fun bindContext(context: Context)
100:    data class MemoryIntegrityReport(
107:    private fun allowTestOverrides(): Boolean =
116:    fun auditNativeExecutableMemorySegments(
168:    data class ScreenOverlayAndRemoteAuditReport(
180:    fun auditOverlayScreenShareAndAccessibility(
225:    data class SignedActionEnvelope(
236:    private fun hydrateRule8StateFromPrefs(context: Context?)
269:    private fun persistRule8StateToPrefs(actorId: String?, actorCounter: Long?, nowEpochMs: Long)
294:    fun issueSignedActionEnvelope(
327:    fun verifyAndConsumeActionEnvelope(
375:    data class CanaryAuditResult(
381:    private fun generateRandomCanaryTrapValue(): String
387:    fun initializeCanaryHoneypotVault(context: Context?)
406:    fun simulateCanaryTamperForTest(context: Context?, key: String, tamperedValue: String)
416:    fun verifyCanaryIntactOrAlert(context: Context?): CanaryAuditResult
458:    fun computeRecordRowMac(
467:    fun verifyRecordRowMac(
481:    fun resetStateForTests(context: Context? = null)
500:    internal fun clearMemoryOnlyForRestartTest()
507:    private fun sha256Hex(input: String): String =
513:    private fun resolveCsprngHmacFallbackBytes(): ByteArray
528:    private fun computeKeystoreHmacHex(data: String): String
```

### app/src/main/java/com/waqar/institute/security/MemoryScrubberManager.kt
```
16:object MemoryScrubberManager
22:    fun registerSensitiveBuffer(buffer: ByteArray)
27:    fun registerSensitiveChars(chars: CharArray)
35:    fun scrubByteArray(buffer: ByteArray?)
45:    fun scrubCharArray(chars: CharArray?)
58:    fun scrubByteBuffer(byteBuffer: ByteBuffer?)
72:    fun obfuscateToByteArray(plainText: String, seedMask: Int = 0x5A3C96E1): ByteArray
87:    fun deobfuscateToCharArray(encoded: ByteArray, seedMask: Int = 0x5A3C96E1): CharArray
101:    fun scrubAllRegisteredBuffers()
```

### app/src/main/java/com/waqar/institute/security/NativeSecurityBridge.kt
```
32:object NativeSecurityBridge
74:    fun isNativeLibraryLoaded(): Boolean = isNativeLibraryLoaded
76:    fun isNativeTamperConfirmed(): Boolean = _nativeTamperConfirmed.value
78:    fun checkInlineFunctionHooks(): Boolean =
85:    fun verifyCodePolymorphism(): Boolean =
92:    fun initializeDefenseShield(context: Context): DefenseIntegrityStatus =
96:    external fun verifyApkIntegrity(context: Context): Boolean
99:    external fun startDebuggerWatchdog()
102:    external fun detectHypervisorAndEmulation(): Int
105:    external fun inspectInlineFunctionHooks(): Boolean
108:    external fun verifySelfHealingCodePolymorphism(): Boolean
111:    external fun setHighSecurityExamWatchdogMode(active: Boolean)
114:    external fun isRuntimeTamperDetected(): Boolean
117:    external fun verifyReleaseSigningCertPin(runtimeCertHex: String): Boolean
120:    external fun nativeArmAntiMemoryDumpVault(): Boolean
123:    external fun nativeSetUiFrameBusy(busy: Boolean)
126:    fun setUiFrameBusy(busy: Boolean)
134:    fun armAntiMemoryDumpVault(): Boolean
143:    fun armHighSecurityExamWatchdog(active: Boolean)
153:    fun pollContinuousWatchdogViolation(context: Context): String?
179:    data class DefenseIntegrityStatus(
200:    fun expectedTalsecBase64CertHash(sha256Hex: String = BuildConfig.EXPECTED_RELEASE_CERT_SHA256): String
215:    fun verifySigningCertificateSha256(
268:    fun verifyExpectedDexCrc32Pin(
293:    fun verifyNativePinnedApkIntegrity(context: Context): Boolean =
300:    fun initializeDefenseGradeSecurity(
366:    fun setNativeTamper(reason: String)
371:    fun clearNativeTamper()
377:    fun verifyApkIntegrityWithFallback(context: Context): Boolean
388:    fun isRuntimeCleanWithFallback(context: Context): Boolean
397:    private fun hasJvmProcHookIndicators(): Boolean = runCatching
430:    private fun verifyApkIntegrityJvmFallback(context: Context): Boolean
```

### app/src/main/java/com/waqar/institute/security/NetworkSecurityGuard.kt
```
21:object NetworkSecurityGuard
38:    data class NetworkAuditReport(
45:    fun auditNetworkSecurity(context: Context): NetworkAuditReport
91:    fun scanForSuspiciousUserInstalledCAs(): String?
125:    fun hasCertificateTransparencyExtension(certificate: X509Certificate): Boolean
134:    class CertificateTransparencyInterceptor(private val appContext: Context) : Interceptor
135:        override fun intercept(chain: Interceptor.Chain): Response
```

### app/src/main/java/com/waqar/institute/security/PlayIntegrityEnforcer.kt
```
15:data class PlayIntegrityAttestationReport(
33:object PlayIntegrityEnforcer
41:    private external fun nativeComputeOllvmFlattenedDigest(payload: String, salt: Long): Long
43:    fun computeOllvmProtectedDigestHex(payload: String, salt: Long = 0x5743495F32303236L): String
56:    fun configureCloudProjectNumber(projectNumber: Long)
79:    suspend fun requestHardwareIntegrityVerdict(context: Context): Boolean = withContext(Dispatchers.IO)
104:    suspend fun requestHardwareIntegrityAttestation(
```

### app/src/main/java/com/waqar/institute/security/RecentAppsBlurController.kt
```
29:object RecentAppsBlurController
31:    fun attachWindowFocusPrivacyShield(
46:    fun onWindowFocusChanged(activity: Activity, hasFocus: Boolean)
59:fun LifecyclePrivacyBlurContainer(
```

### app/src/main/java/com/waqar/institute/security/SecurityIncidentLogger.kt
```
32:object SecurityIncidentLogger
39:    private fun redactSensitiveTokens(raw: String): String
46:    private fun maskPhone(phone: String): String
52:    fun dispatchSecurityViolation(
120:    private fun inspectNetworkTransportState(context: Context): String
```

### app/src/main/java/com/waqar/institute/security/SecurityMaintenanceWorker.kt
```
20:class SecurityMaintenanceWorker(
25:    override suspend fun doWork(): Result
60:        fun schedulePeriodic(context: Context)
```

### app/src/main/java/com/waqar/institute/security/SecurityVault.kt
```
25:object SecurityVault
34:    fun getOrCreateHardwareMasterKey(context: Context): MasterKey
60:    fun openEncryptedPrefs(context: Context): SharedPreferences
79:    fun putSecureString(context: Context, key: String, value: String)
87:    fun getSecureString(context: Context, key: String, defaultValue: String? = null): String?
95:    fun removeSecureKey(context: Context, key: String)
104:    fun getOrCreateSqlCipherPassphraseBytes(context: Context): ByteArray
124:    fun getOrCreateNamedAes256KeyBytes(context: Context, keyName: String): ByteArray
144:    fun rekeyLegacySqlCipherDatabaseIfNeeded(
162:                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
163:                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
185:    fun createSqlCipherSupportFactory(context: Context): SupportOpenHelperFactory
```

### app/src/main/java/com/waqar/institute/security/SequentialTokenRelayQueue.kt
```
16:object SequentialTokenRelayQueue
27:    fun enqueue(label: String) { fifo.add(label) }
29:    suspend fun <T> run(label: String, block: suspend () -> T): T = mutex.withLock
42:    fun currentConcurrency(): Int = activeCount.get()
43:    fun maxObservedConcurrency(): Int = maxObservedConcurrency.get()
44:    fun queueDepth(): Int = fifo.size
45:    fun maxConcurrency(): Int = MAX_CONCURRENCY
47:    fun resetForTests()
```

### app/src/main/java/com/waqar/institute/security/ServerAuditHashChainClient.kt
```
33:object ServerAuditHashChainClient
42:    data class SealedAuditBlock(
52:    data class ChainVerificationReport(
76:    fun canonicalizeJsonValue(value: Any?): String
118:    fun computeChainLinkHash(
135:    fun verifyOrderedBlocks(blocks: List<SealedAuditBlock>): ChainVerificationReport
211:    suspend fun sealAuditChainEvent(
303:    suspend fun verifyServerAuditHashChain(context: Context?): ChainVerificationReport = withContext(Dispatchers.IO)
400:    private fun resolveSideloadCertSha256(context: Context?): String
425:    private fun persistVerifiedChainHead(context: Context?, seq: Long, hash: String)
439:    private fun isChainHeadRegressedOrForked(context: Context?, seq: Long, hash: String): Boolean
```

### app/src/main/java/com/waqar/institute/security/SignedDirectApkUpdateVerifier.kt
```
28:object SignedDirectApkUpdateVerifier
35:    data class SignedApkUpdateManifest(
44:    sealed class UpdateVerificationResult
45:        data class Accepted(
50:        data class Rejected(val reason: String) : UpdateVerificationResult()
53:    fun canonicalPayload(manifest: SignedApkUpdateManifest): String =
61:    fun canonicalPayload(
72:    fun sha256Hex(apkFile: File): String
77:    fun sha256Hex(input: InputStream): String
89:    fun verifySignedApkUpdate(
110:    fun verifySignedApkUpdate(
126:    private fun verifySignedApkUpdateInternal(
138:    private fun verifySignedApkUpdateInternal(
186:    fun isInstalledReleaseCertificateSha256Match(
203:    fun isLocalReleaseCertificateSha256Match(
208:    fun parseCertAllowlist(raw: String): Set<String> =
213:    fun normalizeCertSha256(raw: String?): String?
219:    fun sha256CertHex(certBytes: ByteArray): String =
222:    private fun installedSigningCertificates(context: Context, packageName: String): List<Signature>
238:    private fun parseHex32(hex: String): ByteArray? = parseHex(hex, ED25519_PUBLIC_KEY_BYTES)
240:    private fun parseHex(hex: String, expectedBytes: Int): ByteArray?
```

### app/src/main/java/com/waqar/institute/security/SkiaGpuRenderOptimizer.kt
```
14:object SkiaGpuRenderOptimizer
20:    fun enableHighRefreshRateGpuPipeline(activity: Activity)
```

### app/src/main/java/com/waqar/institute/security/StrongBoxKeymasterVault.kt
```
23:object StrongBoxKeymasterVault
30:    data class KeymasterPosture(
36:    fun evaluateKeymasterPosture(context: Context): KeymasterPosture
71:    fun isStrongBoxAvailable(context: Context): Boolean
76:    fun encryptSensitivePayload(context: Context, plaintext: ByteArray): Pair<ByteArray, ByteArray>
84:    fun decryptSensitivePayload(context: Context, iv: ByteArray, ciphertext: ByteArray): ByteArray
91:    private fun getOrCreateHardwareKey(context: Context): SecretKey
105:    private fun generateKeyInternal(useStrongBox: Boolean): SecretKey
```

### app/src/main/java/com/waqar/institute/security/TeeSecurityManager.kt
```
29:object TeeSecurityManager
49:    fun deriveHardwareBoundKey(seed: ByteArray): ByteArray
83:    external fun deriveTrustZoneBoundKeyMask(hardwareSeed: ByteArray): ByteArray
85:    data class HardwareKeyAttestation(
93:    fun hasStrongBoxHardware(context: Context): Boolean =
100:    fun getOrCreateTeeMasterKey(context: Context, requireUserAuth: Boolean = false): SecretKey
170:    fun inspectHardwareKeyAttestation(context: Context): HardwareKeyAttestation = runCatching
197:    fun encryptWithTrustZoneTee(
223:    fun decryptWithTrustZoneTee(
```

### app/src/main/java/com/waqar/institute/security/VirtualSpaceShield.kt
```
14:object VirtualSpaceShield
41:    data class VirtualSpaceVerdict(
47:    fun evaluateEnvironment(context: Context): VirtualSpaceVerdict
104:    fun scanInstalledClonerContainers(context: Context): List<String>
```

### app/src/main/java/com/waqar/institute/security/WindowSecureManager.kt
```
26:object WindowSecureManager
34:    fun isPortalProtected(
48:    fun applyPortalSecurity(
87:    fun applyDialogWindowSecurity(
115:fun BindPortalWindowSecurity(
```

### app/src/main/java/com/waqar/institute/security/ZeroHangSecurityGovernor.kt
```
37:object ZeroHangSecurityGovernor
54:    fun resetTier1ScheduleForTests()
59:    data class Tier0Report(
66:    data class Tier1Report(
76:    fun initTier0CriticalSync(
132:    fun armTier1BackgroundAsync(context: Context, scope: CoroutineScope): Job
152:    suspend fun runTier1BackgroundAsync(context: Context): Tier1Report = withContext(securityDispatcher)
192:    suspend fun runTier2OnDemand(
251:    suspend fun <T> runBoundedSecurityCheck(
261:    fun securityParallelismLimit(): Int = SECURITY_PARALLELISM_LIMIT
263:    fun isNonCriticalThrottled(): Boolean = nonCriticalThrottled
269:    fun attachFrameJankMonitor(view: View, context: Context)
277:            override fun doFrame(frameTimeNanos: Long)
```

### app/src/main/java/com/waqar/institute/security/ZeroTrustAttestationEngine.kt
```
34:object ZeroTrustAttestationEngine
41:    data class AttestationToken(
54:    private fun sha256Hex(bytes: ByteArray): String = runCatching
60:    private fun computePublicKeyFingerprint(publicKey: PublicKey): String =
63:    private fun readAttestationChainSummary(): Pair<Int, String> = runCatching
73:    private fun isKeyInsideSecureHardware(privateKey: PrivateKey): Boolean = runCatching
85:    private fun deleteKeyStoreEntrySafely()
95:    private fun getOrCreateSigningKeyPair(
136:    private fun getOrCreateSoftwareEcPair(): KeyPair
144:    private fun generateKeyStoreEcPair(
168:    private fun signPayloadWithKey(privateKey: PrivateKey, payload: ByteArray): ByteArray
179:    fun generateHardwareBoundToken(
205:    fun generateHardwareBoundToken(
258:    fun isTokenWindowValid(token: AttestationToken): Boolean
263:    fun verifyTokenSignature(token: AttestationToken): Boolean
```

### app/src/main/java/com/waqar/institute/session/ConcurrentSessionManager.kt
```
34:object ConcurrentSessionManager
43:    data class CachedDeviceSessionToken(
51:    fun resolveHardwareDeviceId(context: Context): String
63:    fun verifySubMillisecondSession(context: Context, username: String): Boolean
82:    fun bindAndEnforceSingleDeviceSession(
100:    fun bindAndEnforceSingleDeviceSession(
138:    fun clearSessionExpiredAlert()
143:    fun stopWatchingSession()
```

### app/src/main/java/com/waqar/institute/session/SessionManager.kt
```
38:object SessionManager
65:    private fun openEncryptedPrefs(context: Context): SharedPreferences
69:    fun getLocalSessionToken(context: Context): String
76:    private fun saveLocalSession(
95:    fun clearLocalSession(context: Context? = null)
111:    fun clearForceLogoutNotice()
115:    fun stopSessionWatcher()
127:    fun startEnforcingSession(
257:    fun hasValidLocalSession(context: Context?): Boolean
```

### app/src/main/java/com/waqar/institute/tally/TallyAccountingEngine.kt
```
24:object TallyAccountingEngine
27:    data class VoucherDraftLine(
35:    data class DoubleEntryValidationResult(
44:    data class GstBreakup(
56:    data class LedgerBalanceSummary(
72:    data class DayBookRow(
79:    data class TrialBalanceReport(
88:    data class ProfitAndLossReport(
98:    data class BalanceSheetReport(
109:    data class StockSummaryRow(
123:    data class GstSummaryReport(
138:    fun parseRupeesToPaise(raw: String): Long
149:    fun formatPaiseInr(paise: Long): String
158:    private fun formatIndianGrouping(value: Long): String
178:    fun validateDoubleEntry(lines: List<VoucherDraftLine>): DoubleEntryValidationResult
254:    fun computeGstSplit(
294:    fun computeLedgerBalances(
325:    fun buildDayBook(
343:    fun computeTrialBalance(balances: List<LedgerBalanceSummary>): TrialBalanceReport
357:    fun computeProfitAndLoss(
399:    fun computeBalanceSheet(
430:    fun computeStockSummary(
473:    fun computeGstSummary(vouchers: List<TallyVoucherEntity>): GstSummaryReport
518:    fun exportReportToPdfAndShare(
```

### app/src/main/java/com/waqar/institute/tally/TallyPracticeSimulatorScreen.kt
```
56:fun TallyPracticeSimulatorScreen()
223:private fun TallyFunctionKeyChip(
260:private fun GatewayOfTallyPane(
393:private fun TallyMenuBox(title: String, content: @Composable ColumnScope.() -> Unit)
420:private fun TallyMenuRow(
456:private fun CompanyManagerPane(
557:private fun CreateLedgerPane(
684:private fun CreateInventoryPane(
758:private fun VoucherEntryPane(
946:private fun DayBookPane(state: TallySimulatorUiState, vm: TallySimulatorViewModel)
992:private fun TrialBalancePane(state: TallySimulatorUiState)
1016:private fun ProfitAndLossPane(state: TallySimulatorUiState)
1040:private fun BalanceSheetPane(state: TallySimulatorUiState)
1060:private fun StockSummaryPane(state: TallySimulatorUiState)
1077:private fun GstSummaryPane(state: TallySimulatorUiState)
1094:private fun TallyReportHeader(title: String, badge: String)
1108:private fun TallySectionSubheader(text: String)
1117:private fun TallyAmountRow(label: String, leftAmount: String, rightAmount: String)
1138:private fun TallyTotalBar(label: String, left: String, right: String)
```

### app/src/main/java/com/waqar/institute/tally/TallySimulatorDatabase.kt
```
28:data class TallyCompanyEntity(
50:data class TallyGroupEntity(
71:data class TallyLedgerEntity(
97:data class TallyUnitEntity(
117:data class TallyStockItemEntity(
140:data class TallyVoucherEntity(
169:data class TallyVoucherLineEntity(
191:data class TallyInventoryLineEntity(
208:object TallyStandardMasters
209:    data class StandardGroupDef(
251:interface TallySimulatorDao
253:    fun observeCompanies(): Flow<List<TallyCompanyEntity>>
256:    suspend fun getAllCompanies(): List<TallyCompanyEntity>
259:    suspend fun insertCompany(company: TallyCompanyEntity): Long
262:    suspend fun deleteCompany(companyId: Long)
265:    fun observeGroups(companyId: Long): Flow<List<TallyGroupEntity>>
268:    suspend fun getGroups(companyId: Long): List<TallyGroupEntity>
271:    suspend fun insertGroups(groups: List<TallyGroupEntity>): List<Long>
274:    fun observeLedgers(companyId: Long): Flow<List<TallyLedgerEntity>>
277:    suspend fun getLedgers(companyId: Long): List<TallyLedgerEntity>
280:    suspend fun insertLedger(ledger: TallyLedgerEntity): Long
283:    fun observeUnits(companyId: Long): Flow<List<TallyUnitEntity>>
286:    suspend fun insertUnit(unit: TallyUnitEntity): Long
289:    fun observeStockItems(companyId: Long): Flow<List<TallyStockItemEntity>>
292:    suspend fun insertStockItem(item: TallyStockItemEntity): Long
295:    fun observeVouchers(companyId: Long): Flow<List<TallyVoucherEntity>>
298:    fun observeVoucherLines(companyId: Long): Flow<List<TallyVoucherLineEntity>>
301:    fun observeInventoryLines(companyId: Long): Flow<List<TallyInventoryLineEntity>>
304:    suspend fun insertVoucher(voucher: TallyVoucherEntity): Long
307:    suspend fun insertVoucherLines(lines: List<TallyVoucherLineEntity>)
310:    suspend fun insertInventoryLines(lines: List<TallyInventoryLineEntity>)
313:    suspend fun deleteVoucher(voucherId: Long)
316:    suspend fun createCompanyWithStandardMasters(company: TallyCompanyEntity): Long
361:    suspend fun insertVoucherWithLines(
391:abstract class TallySimulatorDatabase : RoomDatabase()
392:    abstract fun tallyDao(): TallySimulatorDao
400:        fun getInstance(context: Context): TallySimulatorDatabase
```

### app/src/main/java/com/waqar/institute/tally/TallySimulatorViewModel.kt
```
23:enum class TallyScreenMode(val title: String)
38:data class TallySimulatorUiState(
81:class TallySimulatorViewModel(
175:    private data class CompanyDataset(
185:    private data class ComputedReports(
194:    fun navigateTo(mode: TallyScreenMode)
198:    fun openVoucherMode(voucherType: String)
217:    fun clearBanner()
221:    fun selectCompany(companyId: Long)
232:    fun createCompany(
263:    fun deleteCompany(companyId: Long)
270:    fun createLedger(
303:    fun createUnit(symbol: String, formalName: String)
322:    fun createStockItem(
359:    fun saveDoubleEntryVoucher(
399:                suspend fun ensureTaxLedger(label: String): TallyLedgerEntity
522:    fun deleteVoucher(voucherId: Long)
529:    fun exportCurrentReportPdf(context: Context)
593:    class Factory(private val context: Context) : ViewModelProvider.Factory
595:        override fun <T : ViewModel> create(modelClass: Class<T>): T
```

### app/src/main/java/com/waqar/institute/terminal/CodingSandboxViewModel.kt
```
56:enum class SandboxLanguage(val label: String, val extension: String)
62:enum class PreviewViewportMode(val label: String)
67:data class SandboxAstSecurityScanResult(
73:data class CodingSandboxUiState(
189:class CodingSandboxViewModel(
203:    fun bindUserSession(
226:    private fun attachRealtimeLockoutListeners(
305:    private fun applyPermanentLockoutState()
314:    fun selectLanguage(language: SandboxLanguage)
319:    fun togglePreviewMode(mode: PreviewViewportMode)
323:    fun updateCode(newCode: String)
333:    fun clearConsole()
343:    fun executeCurrentCode(context: Context?)
441:    private fun triggerPermanentAutoBan(
536:    override fun onCleared()
542:    private fun clearFirestoreListeners()
574:        private fun buildAuditBanDocId(userId: String, username: String): String
580:        private fun openLockoutPrefs(context: Context): android.content.SharedPreferences
589:        fun isLocallyLockedOut(context: Context, userId: String, username: String): Boolean
597:        fun markLocalLockout(context: Context, userId: String, username: String)
612:        fun inspectCodeForExploits(
645:        fun prepareJailedSandboxDirectory(sandboxDir: File?)
653:        fun wipeJailedSandboxDirectory(sandboxDir: File?)
668:        fun resolveJailedFile(sandboxDir: File, relativeName: String): File
686:        fun executeWithHardWatchdog(
714:        fun checkMemoryPressureBeforeRun(): Long
724:        private fun assertMemoryWithinCap(baselineBytes: Long)
739:        fun evaluatePythonOfflineSandboxed(
754:            fun appendOut(line: String)
761:            fun guardTick()
774:            fun formatPyValue(v: Any?): String = when (v)
786:            fun evalExpr(rawExpr: String): Any?
912:            fun evalCondition(condExpr: String): Boolean
925:            fun countIndent(line: String): Int = line.takeWhile { it == ' ' || it == '	' }.length
927:            fun collectIndentedBlock(startIdx: Int, parentIndent: Int): Pair<List<String>, Int>
945:            fun executeLines(lines: List<String>)
1047:                        data class CondBranch(val condition: String?, val body: List<String>)
1145:        fun evaluateJavaScriptOfflineSandboxed(
1159:            fun guardTick()
1180:            fun formatJsVal(v: Any?): String = when (v)
1186:            fun evalJsExpr(rawExpr: String): Any?
1285:            fun executeJsBlock(blockLines: List<String>)
1402:        fun sanitizeOfflineHtmlDocument(rawHtml: String): String
1415:        private fun splitTopLevelArgs(input: String): List<String>
1453:        private fun findTopLevelOperator(expr: String, op: String): Int
```

### app/src/main/java/com/waqar/institute/ui/legal/TermsAndConditionsScreen.kt
```
25:private data class SecurityPolicyClause(
89:fun TermsAndConditionsScreen()
```

### app/src/main/java/com/waqar/institute/ui/state/ReactiveUdfStateFlowManager.kt
```
19:data class EnterprisePortalUdfState(
29:sealed interface EnterprisePortalIntent
30:    data class SwitchPortalRole(val role: PortalRole) : EnterprisePortalIntent
31:    data class NavigateToRoute(val routeId: String) : EnterprisePortalIntent
32:    data class UpdatePendingMutations(val count: Int) : EnterprisePortalIntent
33:    data class MarkBackgroundSyncCompleted(val timestampMs: Long) : EnterprisePortalIntent
34:    data class UpdateIntegrityVerdict(val verdict: String) : EnterprisePortalIntent
37:sealed interface EnterprisePortalSideEffect
38:    data class ShowToastBanner(val message: String) : EnterprisePortalSideEffect
39:    data class ForceSessionReauth(val reason: String) : EnterprisePortalSideEffect
48:object ReactiveUdfStateFlowManager
58:    fun dispatch(intent: EnterprisePortalIntent)
62:    fun emitSideEffect(effect: EnterprisePortalSideEffect)
68:    private fun reduce(
```

### app/src/main/java/com/waqar/institute/ui/termux/CodingSandboxScreen.kt
```
83:fun CodingSandboxScreen(
497:private fun OfflineSandboxedHtmlWebView(
524:                    override fun shouldOverrideUrlLoading(
532:                    override fun shouldInterceptRequest(
```

### app/src/main/java/com/waqar/institute/ui/viewmodel/AdminAuditTrailViewModel.kt
```
17:data class AdminAuditTrailUiState(
37:class AdminAuditTrailViewModel(
44:    fun setModuleFilter(module: String)
51:    fun setSearchQuery(query: String)
58:    fun syncAuditLogs(logs: List<SecurityAuditLog>)
67:    fun recordImmutableAdminAudit(
120:    fun refreshFromFirestore()
159:    fun verifyServerAuditHashChain(context: android.content.Context?)
178:    private fun applyFilter(
```

### app/src/main/java/com/waqar/institute/universal/WaqarUniversalAppBootstrapper.kt
```
26:class WaqarUniversalAppBootstrapper : Application()
30:    override fun attachBaseContext(base: Context?)
38:    override fun onCreate()
```

### app/src/main/java/com/waqar/institute/updater/GitHubOtaUpdater.kt
```
26:object GitHubOtaUpdater
33:    data class GitHubReleaseInfo(
44:    data class OtaSecurityVerificationResult(
73:    suspend fun checkForUpdate(
103:    fun parseReleaseJsonIfNewer(
152:    fun isTrustedGitHubHttpsUrl(url: String): Boolean
167:    fun verifyApkSignatureAndAntiDowngrade(
257:    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean
272:    fun normalizeVersionString(raw: String): String
280:    private fun parseVersionParts(raw: String): List<Int>
295:    suspend fun downloadAndInstallReleaseApkInApp(
372:    fun launchOfficialReleaseUpdate(context: Context, releaseInfo: GitHubReleaseInfo): Boolean
```

### app/src/main/java/com/waqar/institute/updater/UpdateDialog.kt
```
49:fun UpdateDialog(
```

### app/src/main/java/com/waqar/institute/upi/UpiAndAutoEmiPortalScreen.kt
```
55:fun UpiAndAutoEmiVaultScreen(
79:fun UpiAndAutoEmiEmbeddedSection(
272:private fun SecurityLayerPill(text: String, color: Color)
289:private fun AdminUpiAndAutoEmiCommandSection(
625:private fun PendingUpiApprovalCard(
729:private fun ProcessedUpiTransactionRow(txn: UpiTransactionRecord)
776:private fun AdminStudentAutoEmiControlCard(
1019:private fun StudentAndParentUpiPaymentSection(
1356:private fun FsmStatusBanner(
1387:private fun AdminKpiMiniCard(
```

### app/src/main/java/com/waqar/institute/upi/ZeroFeeUpiPaymentEngine.kt
```
47:data class UpiTransactionRecord(
72:    fun toFirestoreMap(): Map<String, Any> = mapOf(
102:data class StudentFeesLedgerRecord(
130:    fun toFirestoreMap(): Map<String, Any> = mapOf(
157:data class InstituteAuditLogRecord(
171:    fun toFirestoreMap(): Map<String, Any> = mapOf(
190:data class WhitelistedUpiApp(
200:data class UpiCryptographicChallenge(
224:sealed class UpiPaymentFsmState
225:    data object Idle : UpiPaymentFsmState()
226:    data class Challenge(val challenge: UpiCryptographicChallenge) : UpiPaymentFsmState()
227:    data class Dispatched(
232:    data class Verifying(val challenge: UpiCryptographicChallenge) : UpiPaymentFsmState()
233:    data class PendingApproval(
237:    data class VerifiedPaid(
241:    data class Expired(
245:    data class Failed(
254:data class ParsedUpiIntentResponse(
268:object ZeroFeeUpiPaymentEngine
332:    fun resetFsmToIdle()
340:    fun markLaunchBlockedNoUpiApp(selectedPackage: String)
351:    fun computeChainedFeeRecordHash(
367:    fun verifyFeeLedgerHashChain(orderedRecords: List<UpiTransactionRecord>): Boolean
396:    fun isPackageWhitelisted(packageName: String): Boolean
404:    fun detectInstalledWhitelistedUpiApps(context: Context?): List<WhitelistedUpiApp>
428:    private fun getOrProvisionHardwareHmacSecret(context: Context?): ByteArray
461:    fun resolveHardwareDeviceFingerprint(context: Context?): String
474:    fun resolveApkSignatureSha256(context: Context?): String
510:    fun computeChallengeHmacSha256(
539:    suspend fun issueSignedPaymentChallenge(
663:    fun buildWhitelistedLaunchIntent(
704:    fun parseUpiIntentResult(data: Intent?): ParsedUpiIntentResponse
785:    suspend fun verifyIntentResultAndSubmitPending(
1036:    fun extractMerchantAlertUtrAndAmount(notificationText: String): Pair<String, Long>?
1061:    fun buildOrSyncStudentLedger(
1123:    fun computeNextBillingDateIso(billingDayOfMonth: Int): String
1137:    fun observeUpiTransactions(db: FirebaseFirestore): Flow<List<UpiTransactionRecord>> = callbackFlow
1189:    fun observeStudentFeesLedger(db: FirebaseFirestore): Flow<List<StudentFeesLedgerRecord>> = callbackFlow
1235:    fun observeInstituteAuditLogs(db: FirebaseFirestore): Flow<List<InstituteAuditLogRecord>> = callbackFlow
1271:    suspend fun logAuditEventInternal(
1307:    private fun bytesToHex(bytes: ByteArray): String
1315:    private fun hexToBytes(hex: String): ByteArray
```

### app/src/main/java/com/waqar/institute/utils/GlobalExceptionHandler.kt
```
37:data class RecoverableErrorEvent(
51:object GlobalExceptionHandler : Thread.UncaughtExceptionHandler
68:    fun install()
76:    fun reportRecoverableError(source: String, throwable: Throwable)
85:    fun clearError()
89:    override fun uncaughtException(thread: Thread, throwable: Throwable)
113:    fun GracefulFallbackBoundary(
```

### app/src/main/java/com/waqar/institute/viewmodel/AdminSecurityAlertsViewModel.kt
```
21:class AdminSecurityAlertsViewModel(
42:    fun triggerSimulatedOrLiveSecurityAuditAlert(
66:    fun runTelemetryDiagnosticDrill(
89:    fun refreshRevokedDevices()
98:    fun revokeDeviceFingerprint(
120:    fun unrevokeDeviceFingerprint(
141:    fun unlockStudentAiTutor(
```

### app/src/main/java/com/waqar/institute/viewmodel/PortalLoginViewModel.kt
```
23:data class PortalLoginSecurityState(
30:    fun isCurrentlyLockedOut(nowMillis: Long = System.currentTimeMillis()): Boolean =
33:    fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Long =
37:class PortalLoginViewModel : ViewModel()
51:    fun computeBackoffLockoutMs(failedAttempts: Int): Long
56:    fun authenticatePortalUser(
```

### app/src/main/java/com/waqar/institute/workers/InstituteBackgroundSyncWorker.kt
```
28:class InstituteBackgroundSyncWorker(
33:    override suspend fun doWork(): Result = withContext(Dispatchers.IO)
65:        fun schedulePeriodicEnterpriseSync(context: Context)
85:        fun triggerImmediateSyncNow(context: Context)
```

### app/src/main/java/internal_compose_brahmastra/CodingSandboxCage.kt
```
13:object CodingSandboxCage
35:    data class AstScanReport(
40:    sealed class CagedExecutionResult<out T>
41:        data class Success<T>(val output: T, val elapsedMs: Long) : CagedExecutionResult<T>()
42:        data class BlockedByAstScanner(val violation: String) : CagedExecutionResult<Nothing>()
43:        data class TimedOut(val timeoutLimitMs: Long) : CagedExecutionResult<Nothing>()
44:        data class ExecutionError(val message: String) : CagedExecutionResult<Nothing>()
47:    fun scanSourceCodeAst(sourceCode: String): AstScanReport
67:    suspend fun <T> executeInCoroutineCage(
```

### app/src/main/java/internal_compose_brahmastra/ComposePhantomTouchGuard.kt
```
16:object ComposePhantomTouchGuard
18:    data class TouchSecurityAudit(
31:    fun evaluateMotionEventFlagsAndGeometry(
77:    fun evaluateLiveMotionEvent(event: MotionEvent): TouchSecurityAudit
110:fun Modifier.ultraSecureTouchGuard(
```

### app/src/main/java/internal_compose_brahmastra/HomomorphicLedgerGuard.kt
```
21:class HomomorphicLedgerGuard(
40:    fun maskNonNegativeFeePaise(amountPaise: Long, blindingNonce: Long = SecureRandom().nextLong()): MaskedValue
45:    data class MaskedValue(
54:    fun maskInteger(plainValue: Long, blindingNonce: Long = 0L): MaskedValue
68:    fun unmaskInteger(masked: MaskedValue): Long
82:    fun addHomomorphically(m1: MaskedValue, m2: MaskedValue): MaskedValue
97:    fun sealMaskedBatchWithHmac(values: List<MaskedValue>, contextTag: String): String
110:    fun verifyMaskedBatchHmac(
122:    private fun resolveKeystoreHmacKey(): SecretKey
```

### app/src/main/java/internal_compose_brahmastra/InternalShieldAutoPlug.kt
```
16:object InternalShieldAutoPlug
18:    data class InternalShieldSnapshot(
29:    fun ArmInternalComposeShield(context: Context? = null): InternalShieldSnapshot
71:    fun getLedgerGuard(): HomomorphicLedgerGuard = ledgerGuard
73:    fun isArmed(): Boolean = armedFlag.get()
77:fun SecureScreenWrapper(
```

### app/src/main/java/internal_compose_brahmastra/MonotonicCausalityClock.kt
```
12:object MonotonicCausalityClock
14:    data class CausalityAuditReport(
29:    fun nowElapsedNanos(): Long
35:    fun recalibrateAnchor(
47:    fun syncServerTimestampOffset(
59:    fun isServerAnchored(): Boolean = serverAnchored
61:    fun lastServerOffsetMs(): Long = lastMeasuredServerOffsetMs
67:    fun verifyWallClockCausality(
85:    fun persistHighWaterMark(context: android.content.Context, trustedEpochMs: Long = verifyWallClockCausality().trustedEpochMs)
103:    fun hasPersistedClockRollback(context: android.content.Context, currentWallEpochMs: Long = System.currentTimeMillis()): Boolean
```

### app/src/main/java/internal_compose_brahmastra/RoleCapabilityGate.kt
```
31:object RoleCapabilityGate
47:    data class CapabilityToken(
55:    fun bindContext(context: Context)
59:    private fun isRobolectric(): Boolean =
65:    fun bindVerifiedFirebaseJwtRole(jwtRoleClaim: String?)
69:    fun clearVerifiedJwtRole()
73:    private fun isConfiguredLocalAdminEmail(email: String?): Boolean
86:    fun refreshVerifiedJwtRoleFromFirebase()
106:    private fun resolveHmacSecretKey(): SecretKey
144:    fun issueCapabilityToken(
161:    fun verifyCapabilityToken(
203:    private fun computeCapabilityMac(
218:fun CryptographicRoleGate(
```

### app/src/main/java/math_brahmastra_native/LorenzChaosCipher.kt
```
16:object LorenzChaosCipher
26:    fun bindContext(context: Context)
30:    data class LorenzSeedState(
36:    data class ChaoticCipherPacket(
41:    fun deriveSeedFromEntropy(
59:    fun generateChaoticKeystream(seed: LorenzSeedState, length: Int): ByteArray
71:        fun dx(px: Double, py: Double): Double = SIGMA * (py - px)
72:        fun dy(px: Double, py: Double, pz: Double): Double = px * (RHO - pz) - py
73:        fun dz(px: Double, py: Double, pz: Double): Double = px * py - BETA * pz
100:    fun encryptWithLorenzChaos(
125:    fun decryptWithLorenzChaos(packet: ChaoticCipherPacket): String
140:    private fun buildSeedAad(seed: LorenzSeedState): ByteArray =
144:    private inline fun rk4Step(
```

### app/src/main/java/math_brahmastra_native/MathShieldConnector.kt
```
15:object MathShieldConnector
17:    data class MathBrahmastraState(
24:    data class MathShieldSignedEnvelope(
45:    fun armMathBrahmastra(context: Context? = null): MathBrahmastraState
80:    fun ingestLiveAccelerometerBatch(samples: DoubleArray): TremorFftSentinel.TremorSpectrumReport
88:    fun isLiveTremorVerified(): Boolean = lastLiveTremorVerified
97:    fun signWithMathShield(payload: String): MathShieldSignedEnvelope
121:    fun verifySignedEnvelope(envelope: MathShieldSignedEnvelope): Boolean
143:    fun scrubSessionState()
```

### app/src/main/java/math_brahmastra_native/ShamirMemoryVault.kt
```
14:object ShamirMemoryVault
19:    data class SecretShare(
29:    fun splitSecretIntoShares(
70:    fun reconstructAndSign(
84:    fun reconstructSecretBytes(shares: List<SecretShare>): ByteArray
```

### app/src/main/java/math_brahmastra_native/SiliconPufEngine.kt
```
23:object SiliconPufEngine
28:    data class SiliconIntegrityResult(
35:    private data class KeystoreHardwareProof(
42:    private fun isRobolectric(): Boolean =
46:    private fun inspectKeyHardwareBacking(privateKey: PrivateKey): Pair<Boolean, Boolean>
62:    private fun resolveHardwareKeystoreProof(): KeystoreHardwareProof?
132:    fun verifySiliconIntegrity(sampleRounds: Int = 32): SiliconIntegrityResult
```

### app/src/main/java/math_brahmastra_native/TremorFftSentinel.kt
```
15:object TremorFftSentinel
19:    data class TremorSpectrumReport(
34:    fun ingestAccelerometerEvent(ax: Float, ay: Float, az: Float)
54:    fun ingestLiveBatch(magnitudes: DoubleArray)
67:    fun hasLiveHardwareBatch(): Boolean = synchronized(bufferLock)
71:    fun clearLiveBuffer()
83:    fun analyzeLatestLiveWindow(): TremorSpectrumReport?
99:    fun computeRadix2Fft(real: DoubleArray, imag: DoubleArray)
157:    fun analyzeMicroTremorWindow(samples: DoubleArray): TremorSpectrumReport
205:    fun isGenuineHumanHand(samples: DoubleArray): Boolean =
```

### app/src/main/java/math_brahmastra_native/ZkpSchnorrAuth.kt
```
14:object ZkpSchnorrAuth
35:    data class SchnorrZeroKnowledgeProof(
43:    fun deriveSecretScalar(seedSecret: String): BigInteger
59:    fun generateProof(
82:    fun verifyProof(
117:    fun resetReplayCacheForTests()
121:    private fun trimConsumedChallenges()
133:    private fun computeFiatShamirChallenge(
```

### app/src/main/java/quantum_physical_shield/KolmogorovTouchTopology.kt
```
16:object KolmogorovTouchTopology
18:    data class TouchKinematicSample(
27:    data class KolmogorovVerdict(
34:    fun evaluateMotionEvent(
55:    fun evaluateTouchSample(sample: TouchKinematicSample): KolmogorovVerdict
111:    private fun cubicBSpline(u: Double): Double
```

### app/src/main/java/quantum_physical_shield/PoincareHyperbolicVault.kt
```
18:object PoincareHyperbolicVault
23:    fun bindContext(context: Context)
27:    data class ComplexPoint(val re: Double, val im: Double)
28:        fun magnitude(): Double = hypot(re, im)
30:        operator fun plus(other: ComplexPoint) = ComplexPoint(re + other.re, im + other.im)
31:        operator fun minus(other: ComplexPoint) = ComplexPoint(re - other.re, im - other.im)
32:        operator fun times(other: ComplexPoint) = ComplexPoint(
36:        operator fun div(other: ComplexPoint): ComplexPoint
43:        fun conjugate() = ComplexPoint(re, -im)
46:    data class MobiusDiskKey(val w0: ComplexPoint)
52:    data class HyperbolicVaultEntry(
61:    fun applyMobiusTransform(z: ComplexPoint, key: MobiusDiskKey): ComplexPoint
68:    fun invertMobiusTransform(u: ComplexPoint, key: MobiusDiskKey): ComplexPoint
75:    private fun buildAad(keyAlias: String, mobiusKey: MobiusDiskKey): ByteArray =
79:    fun sealSecretInPoincareDisk(
111:    fun unsealSecretFromPoincareDisk(
```

### app/src/main/java/quantum_physical_shield/PrnuSensorFingerprint.kt
```
15:object PrnuSensorFingerprint
17:    data class PrnuAuditResult(
28:    fun extractFromBitmap(
62:    fun extractAndVerifyPrnu(
129:    private fun computeNormalizedCrossCorrelation(a: FloatArray, b: FloatArray): Double
```

### app/src/main/java/quantum_physical_shield/QuantumAutoPlug.kt
```
19:object QuantumAutoPlug
21:    data class QuantumShieldStatus(
32:    fun autoArmQuantumShield(context: Context? = null): QuantumShieldStatus
63:    fun getLastArmedStatus(): QuantumShieldStatus? = lastStatus
65:    fun evaluateTouchTopology(
78:    fun verifyPrnuCameraFrame(bitmap: Bitmap): PrnuSensorFingerprint.PrnuAuditResult?
83:    fun evaluateUltrasonicLiveness(context: Context?): UltrasonicSonarLiveness.StructuredLivenessOutcome
```

### app/src/main/java/quantum_physical_shield/ThermalClockDriftEngine.kt
```
16:object ThermalClockDriftEngine
18:    data class ThermalDriftProof(
28:    fun runMicroMatrixThermalCalibration(
87:    fun readHardwareThermalStatus(context: Context?): Int
101:    fun readReadableThermalZoneMaxMilliC(): Int?
120:    private fun readElapsedRealtimeNanos(): Long = runCatching
124:    private fun runMatrixMultiplyProbe(dim: Int, rounds: Int = 1): Long
```

### app/src/main/java/quantum_physical_shield/UltrasonicSonarLiveness.kt
```
28:object UltrasonicSonarLiveness
34:    enum class SonarHardwareStatus
41:    enum class StructuredLivenessOutcome
47:    data class SonarEchoVerdict(
66:    fun generateUltrasonicChirpPcm(durationSamples: Int = 480): DoubleArray
85:    fun captureAndVerifyHardwareSonar(context: Context?): SonarEchoVerdict
207:    fun evaluateHardwareSonarOutcome(context: Context?): StructuredLivenessOutcome
213:    private fun isMainThread(): Boolean =
220:    fun verifySonarOrEnforceCameraLiveness(
234:    fun verifyHardwareAudioOrDefer(
243:    fun analyzeEchoFor3DGeometry(
```

### app/src/main/java/security_brahmastra/BehavioralBiometrics.kt
```
14:class BehavioralBiometrics(
17:    data class BehavioralVector(
23:    data class BehavioralAnomalyEvent(
48:    private fun monotonicNowMs(): Long =
51:    fun recordKeyDown(timestampMs: Long = monotonicNowMs())
61:    fun recordKeyUp(timestampMs: Long = monotonicNowMs())
71:    fun recordPointerMove(x: Float, y: Float)
85:    fun lockBaselineFromCurrentSamples(): BehavioralVector
91:    fun computeCurrentVector(): BehavioralVector = synchronized(sampleLock)
102:    fun evaluateRhythmDeviation(
139:    fun getAnomalyEvents(): List<BehavioralAnomalyEvent> = synchronized(sampleLock)
143:    private fun computeShannonEntropy(distances: List<Double>): Double
162:    private fun <T> appendBounded(queue: ArrayDeque<T>, item: T, maxCapacity: Int)
```

### app/src/main/java/security_brahmastra/CanaryWatermark.kt
```
16:object CanaryWatermark
28:    private fun resolveHmacKey(): javax.crypto.SecretKey
53:    private fun computeTag16(body: String): String
65:    fun injectTextCanary(
90:    fun extractTextCanary(watermarkedText: String): String?
129:fun MountCanvasCanary(
```

### app/src/main/java/security_brahmastra/HashChainState.kt
```
13:class HashChainState(
16:    data class ChainStep(
32:    fun recordQuestionStep(
52:    fun getCurrentHeadHash(): String = headHashHex
54:    fun currentHeadHashHex(): String = headHashHex
56:    fun getRecordedSteps(): List<ChainStep> = steps.toList()
58:    fun stepCount(): Int = steps.size
61:    fun verifySelfChain(): Boolean = verifyChainProof(genesisSeedValue, steps.toList(), headHashHex)
64:    fun persistChainHead(context: android.content.Context, tag: String = "default"): Boolean
76:    fun readPersistedChainHead(context: android.content.Context, tag: String = "default"): String?
84:        fun verifyChainProof(
100:        private fun constantTimeEquals(a: String, b: String): Boolean =
103:        private fun sha256Hex(input: String): String =
```

### app/src/main/java/security_brahmastra/HoneypotSentinel.kt
```
25:object HoneypotSentinel
27:    data class IntrusionHoneypotLog(
38:    data class DecoyExamQuestion(
51:    private fun isRobolectricRuntime(): Boolean =
54:    fun bindContext(context: Context)
70:    fun triggerShadowMode(
108:    private fun flushIncidentToFirestoreIfAuthenticated(entry: IntrusionHoneypotLog)
134:    fun getDecoyExamQuestions(): List<DecoyExamQuestion> = listOf(
147:    fun buildFakeShadowSubmissionConfirmation(examId: String, studentId: String): Map<String, Any> = mapOf(
155:    fun getIntrusionHoneypotLogs(): List<IntrusionHoneypotLog> = appendOnlyHoneypotLogs.toList()
157:    fun resetForTests()
```

### app/src/main/java/security_brahmastra/PowChallenge.kt
```
11:object PowChallenge
24:    fun issueChallengeNonce(ttlMs: Long = DEFAULT_NONCE_TTL_MS): String
40:    fun isIssuedNonceValid(nonce: String): Boolean
49:    data class PowSolution(
56:        fun toHeaderValue(): String = "$nonce:$difficulty:$counterSuffix:$hashHex"
63:    fun solvePoWChallenge(
104:    fun verifyPoWHeader(
143:    fun resetReplayCacheForTests()
147:    private fun trimConsumedNonces()
160:    private fun hasLeadingZeroHexNibbles(bytes: ByteArray, nibbles: Int): Boolean
```

### app/src/main/java/security_brahmastra/SecurityBridge.kt
```
11:object SecurityBridge
13:    data class ShieldSessionContext(
21:    data class WrappedExamSubmission(
35:    fun initBrahmastraShield(
57:    fun recordAnsweredQuestionInChain(
69:    fun currentHashChainHead(): String = activeHashChain.getCurrentHeadHash()
71:    fun verifyHashChainIntegrity(): Boolean = activeHashChain.verifySelfChain()
73:    fun verifyCanaryPayload(text: String): String? = CanaryWatermark.extractTextCanary(text)
78:    fun buildExamTelemetryMetadata(): Map<String, Any>
90:    fun wrapExamSubmission(
109:    fun wrapExamSubmissionWithFreshNonce(
129:    fun getBehavioralProfiler(): BehavioralBiometrics = behavioralProfiler
```

### security-gateway/src/main/kotlin/com/institute/gateway/EnclaveClient.kt
```
17:data class SealedEnvelopeDto(
26:data class SealedRequest(
32:data class FaceVerifyRequest(
38:data class EnclaveVerifyPayload(
45:data class FaceVerifyResponse(
54:class PqcKeyring(keys: List<HybridKem.RecipientPrivate> = emptyList())
58:    fun get(kid: String): HybridKem.RecipientPrivate? = keysByKid[kid]
60:    fun hasKeys(): Boolean = keysByKid.isNotEmpty()
68:class PqcEnvelopeService(
74:    fun openVerified(
116:interface FaceTemplateRepository
117:    fun upsert(userId: String, kid: String, sealedJson: String)
118:    fun find(userId: String): Pair<String, String>?
121:class InMemoryFaceTemplateRepository : FaceTemplateRepository
124:    override fun upsert(userId: String, kid: String, sealedJson: String)
128:    override fun find(userId: String): Pair<String, String>? = store[userId]
131:class PostgresFaceTemplateRepository(private val ds: DataSource) : FaceTemplateRepository
132:    override fun upsert(userId: String, kid: String, sealedJson: String)
152:    override fun find(userId: String): Pair<String, String>?
165:interface EnclaveVerifier
166:    suspend fun verifyFace(req: FaceVerifyRequest, principal: Principal): FaceVerifyResponse
169:class EnclaveClient(
173:    override suspend fun verifyFace(req: FaceVerifyRequest, principal: Principal): FaceVerifyResponse
```

### security-gateway/src/main/kotlin/com/institute/gateway/Enroll.kt
```
26:data class ChallengeResponse(
32:data class EnrollRequest(
41:data class EnrollResponse(
47:interface ChallengeStore
48:    fun issue(ttlSec: Long = 300L): String
49:    fun consume(nonce: String): Boolean
52:class InMemoryChallengeStore(
58:    override fun issue(ttlSec: Long): String
65:    override fun consume(nonce: String): Boolean
71:interface DeviceRepository
72:    fun find(deviceId: String): EnrolledDevice?
73:    fun findByThumbprint(pubkeyJkt: String): EnrolledDevice?
74:    fun upsert(device: EnrolledDevice): EnrolledDevice
75:    fun touchLastSeen(deviceId: String, at: Instant = Instant.now())
76:    fun revoke(deviceId: String, at: Instant = Instant.now()): Boolean
77:    fun resetUserDevices(userId: String, at: Instant = Instant.now()): Int
80:class InMemoryDeviceRepository : DeviceRepository
83:    override fun find(deviceId: String): EnrolledDevice? = byId[deviceId]
85:    override fun findByThumbprint(pubkeyJkt: String): EnrolledDevice? =
88:    override fun upsert(device: EnrolledDevice): EnrolledDevice
99:    override fun touchLastSeen(deviceId: String, at: Instant)
103:    override fun revoke(deviceId: String, at: Instant): Boolean
108:    override fun resetUserDevices(userId: String, at: Instant): Int
124:class PostgresDeviceRepository(private val ds: DataSource) : DeviceRepository
125:    override fun find(deviceId: String): EnrolledDevice?
155:    override fun findByThumbprint(pubkeyJkt: String): EnrolledDevice?
184:    override fun upsert(device: EnrolledDevice): EnrolledDevice
220:    override fun touchLastSeen(deviceId: String, at: Instant)
231:    override fun revoke(deviceId: String, at: Instant): Boolean
242:    override fun resetUserDevices(userId: String, at: Instant): Int
255:data class VerifiedAttestation(
263:object AttestationVerifier
273:    fun verify(
381:    private data class RootOfTrust(
386:    private data class AttestationApplicationId(
391:    private fun extractRootOfTrust(authList: ASN1Sequence): RootOfTrust?
404:    private fun extractAttestationApplicationId(authList: ASN1Sequence): AttestationApplicationId?
437:    fun readExpectedReleaseCertSha256FromEnv(): Set<String> =
440:    private fun extractPatchLevel(authList: ASN1Sequence): Int?
```

### security-gateway/src/main/kotlin/com/institute/gateway/FgaClient.kt
```
13:data class TupleKey(
20:data class CheckReq(
26:data class CheckRes(
30:interface AuthorizationChecker
31:    suspend fun check(user: String, relation: String, obj: String): Boolean
34:class FgaClient(
41:    override suspend fun check(user: String, relation: String, obj: String): Boolean = try
```

### security-gateway/src/main/kotlin/com/institute/gateway/Gate.kt
```
30:data class GatewayTokenClaims(
37:interface GatewayJwtService
38:    fun issue(userId: String, deviceId: String, cnfJkt: String, ttlSec: Long = 600L): Pair<String, Long>
39:    fun verify(token: String): GatewayTokenClaims
42:class HmacGatewayJwtService(
53:    override fun issue(userId: String, deviceId: String, cnfJkt: String, ttlSec: Long): Pair<String, Long>
71:    override fun verify(token: String): GatewayTokenClaims
98:interface UpstreamTokenVerifier
99:    fun verifyUserId(idToken: String): String
102:class FirebaseJwksTokenVerifier(
113:    override fun verifyUserId(idToken: String): String
128:interface ReplayNonceStore
129:    fun recordIfFresh(nonce: String): Boolean
132:class InMemoryReplayNonceStore(
138:    override fun recordIfFresh(nonce: String): Boolean
145:class PostgresReplayNonceStore(private val ds: DataSource) : ReplayNonceStore
146:    override fun recordIfFresh(nonce: String): Boolean
158:class DpopVerifier(
168:    fun verify(
219:internal fun constantTimeEquals(a: String, b: String): Boolean
226:class RiskEngine
229:    fun assess(userId: String, device: EnrolledDevice, remoteIp: String): Map<String, String>
243:data class AuditEntry(
254:interface AuditLogger
255:    fun log(
267:class InMemoryAuditLogger : AuditLogger
271:    override fun log(
285:class PostgresAuditLogger(private val ds: DataSource) : AuditLogger
286:    override fun log(
320:data class GatewayRateLimitStatus(
327:interface GatewayRateLimiter
328:    fun checkAndConsume(bucketKey: String, nowMs: Long = System.currentTimeMillis()): GatewayRateLimitStatus
339:class InMemoryGatewayRateLimiter(
345:    private data class Bucket(val count: Int, val windowStartMs: Long, val blockedUntilMs: Long)
349:    override fun checkAndConsume(bucketKey: String, nowMs: Long): GatewayRateLimitStatus
384:class PostgresGatewayRateLimiter(
395:    override fun checkAndConsume(bucketKey: String, nowMs: Long): GatewayRateLimitStatus
484:class Deps(
503:suspend fun ApplicationCall.gate(d: Deps, p: Policy): Principal
```

### security-gateway/src/main/kotlin/com/institute/gateway/IntegrityVerifier.kt
```
17:data class DecodeIntegrityRequest(
22:data class RequestDetailsPayload(
28:data class AppIntegrityPayload(
37:data class DeviceIntegrityPayload(
42:data class TokenPayloadExternal(
49:data class DecodeIntegrityResponse(
53:interface PlayIntegrityDecoder
54:    suspend fun decode(integrityToken: String): TokenPayloadExternal?
57:class GooglePlayIntegrityDecoder(
67:    override suspend fun decode(integrityToken: String): TokenPayloadExternal?
87:class IntegrityVerifier(
124:    suspend fun tierFor(
198:    fun fallbackDeviceBaseline(device: EnrolledDevice): Tier = when (device.attestationLevel)
204:        fun parseExpectedReleaseCertSha256(raw: String): Set<String> =
209:        fun normalizeCertSha256(raw: String?): String?
231:enum class AttestationLevel
237:data class EnrolledDevice(
```

### security-gateway/src/main/kotlin/com/institute/gateway/Main.kt
```
37:data class ErrorResponse(val error: String, val status: Int)
40:data class SessionExchangeRequest(
46:data class SessionExchangeResponse(
53:data class AuthzCheckRequest(
59:data class AuthzCheckResponse(
64:data class ShadowStatusResponse(
72:fun Application.securityGatewayModule(deps: Deps)
321:private fun createDataSourceIfConfigured(): DataSource?
333:fun main()
```

### security-gateway/src/main/kotlin/com/institute/gateway/Policy.kt
```
5:enum class Tier
12:class Policy(
21:class Denied(val status: Int, val msg: String) : RuntimeException(msg)
23:data class Principal(
```

### security/src/main/kotlin/com/institute/security/SecurityConfig.kt
```
3:data class SecurityConfig(
```

### security/src/main/kotlin/com/institute/security/SecurityInitializer.kt
```
7:class SecurityInitializer : Initializer<SecurityKit>
8:    override fun create(context: Context): SecurityKit
28:    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
30:    private fun safeDecodeBase64(raw: String): ByteArray
```

### security/src/main/kotlin/com/institute/security/SecurityKit.kt
```
9:object SecurityKit
22:    internal fun init(ctx: Context, cfg: SecurityConfig)
27:    fun isInitialized(): Boolean = ::appContext.isInitialized && ::config.isInitialized
```

### security/src/main/kotlin/com/institute/security/authz/AuthzClient.kt
```
13:class AuthzClient(
18:    private data class Entry(val allowed: Boolean, val at: Long)
26:    suspend fun can(relation: String, obj: String): Boolean = withContext(Dispatchers.IO)
54:    fun clear() = cache.clear()
```

### security/src/main/kotlin/com/institute/security/device/DeviceKeyManager.kt
```
14:object DeviceKeyManager
17:    private fun keyStore(): KeyStore =
20:    fun hasKey(): Boolean = runCatching { keyStore().containsAlias(ALIAS) }.getOrDefault(false)
27:    fun ensureKey(attestationChallenge: ByteArray): Boolean
31:        fun buildSpec(strongBox: Boolean): KeyGenParameterSpec =
60:    fun attestationChain(): List<String> = runCatching
66:    fun publicKey(): ECPublicKey =
69:    fun sign(data: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run
75:    fun clearKey()
```

### security/src/main/kotlin/com/institute/security/device/DpopSigner.kt
```
8:object DpopSigner
12:    internal fun b64u(bytes: ByteArray): String
38:    internal fun fix32(bytes: ByteArray): ByteArray
47:    fun jwk(publicKey: ECPublicKey = DeviceKeyManager.publicKey()): JSONObject
57:    fun jwkThumbprint(publicKey: ECPublicKey = DeviceKeyManager.publicKey()): String
66:    internal fun derToRaw(der: ByteArray): ByteArray
82:    fun proof(
```

### security/src/main/kotlin/com/institute/security/device/IntegrityProvider.kt
```
9:class IntegrityProvider(
16:    suspend fun prepare()
31:    suspend fun token(requestHash: String): String
41:    suspend fun tokenOrNull(requestHash: String): String? =
45:        fun computeRequestHash(action: String, objectId: String, timestampSec: Long, nonce: String): String
```

### security/src/main/kotlin/com/institute/security/net/SecureHttp.kt
```
15:object SecureHttp
17:    fun buildPinnedClient(cfg: SecurityConfig): OkHttpClient
45:    fun build(cfg: SecurityConfig): OkHttpClient
54:class DpopInterceptor(
60:    override fun intercept(chain: Interceptor.Chain): Response
```

### security/src/main/kotlin/com/institute/security/net/SessionManager.kt
```
20:object SessionManager
40:    private fun bootstrapClient(cfg: SecurityConfig): OkHttpClient =
47:    suspend fun accessToken(): String = mutex.withLock
73:    private fun ensureEnrolled(client: OkHttpClient, base: String, upstreamIdToken: String): String
123:    private fun exchangeSession(
150:    fun clear()
156:    internal fun setCachedForTest(token: String?, deviceId: String?, expiresAtEpochMs: Long, client: OkHttpClient? = null)
```

### security/src/main/kotlin/com/institute/security/pqc/SecureEnvelope.kt
```
8:object SecureEnvelope
12:    internal fun encodeBase64(bytes: ByteArray): String
36:    fun sealFor(
52:    fun sealFor(
```

## Cloud Functions (JavaScript)

### functions/index.js
```
117:function applySecurityHeaders(res)
125:function normalizeUsername(raw)
132:function canonicalizePromptForCache(featureType, languageCode, prompt)
146:function computeCanonicalSha256(featureType, languageCode, prompt)
151:function isSecurityAttackPrompt(prompt)
157:function isCasualChitChatOrOffTopic(prompt)
166:function resolveAuthoritativeRole(decodedToken)
178:function constantTimeHexEquals(expectedHex, actualHex)
185:function constantTimeStringEquals(expectedStr, actualStr)
192:function verifyPbkdf2Hex(password, saltHex, expectedHashHex)
222:function normalizeAdminUsername(raw)
226:function derivePortalAuthSecret(cleanPassword)
233:function toPortalAuthEmail(cleanUsername)
237:async function syncFirebaseAuthPortalUser(
298:function validateAdminRotationInput(body)
308:function validateFirstRunAdminInput(body)
327:function computeAdminPasswordHashes(password, saltHex)
341:function isAdminAuthorized(decodedToken, userData)
348:function adminAlreadyProvisioned(activeAdminDocs)
352:async function findActiveAdminCredentials(db)
366:function sanitizeDocKey(raw, maxLen = 120)
373:function canonicalizeJson(value)
384:async function assertDeviceNotRevoked(db, req)
412:async function verifyAppCheckBestEffort(req, functionName)
432:function verifySideloadAppCertHeader(req)
456:function decodeBase64UrlToBuffer(b64url)
462:function validateDpopClaims(payload, method, targetPath, nowSec = Math.floor(Date.now() / 1000), bodyDigest = "")
508:async function verifyDpopProof(req, db, uid)
612:function credentialSupportsRole(credData, requestedRole)
627:async function checkAndConsumeServerRateLimit(bucketKey, maxRequests = RATE_LIMIT_MAX_REQUESTS, nowMs = Date.now())
685:function buildGroqEndpointUrl(cfGatewayUrl)
699:function buildWorkersAiEndpointUrl(cfGatewayUrl, modelId)
707:function buildUpstreamHeaders(groqKey, cfToken, useGateway)
721:function inspectGroqRateHeadersAndMarkCooldown(modelName, response)
752:async function evaluatePromptGuardServer(userPrompt, groqKey, cfGatewayUrl, cfToken)
802:async function recordSecurityStrikeAndLockIfRepeated(db, studentUid, username, reason, promptSnippet)
852:async function checkAndConsumeDailyStudentQuota(db, studentUid)
918:async function handleFirstRunAdminSetup(req, res)
1127:async function handleRotateAdminPortalCredentials(req, res)
1322:exports.setupFirstRunAdmin = onRequest(
1338:exports.issuePortalCustomToken = onRequest(
1594:exports.rotateAdminPortalCredentials = onRequest(
1621:exports.streamInstituteAiTutor = onRequest(
2015:exports.startExamSession = onRequest(
2161:function evaluateAuthoritativeExamGrading(masterAnswers, submittedAnswers, configuredTotalMarks, configuredPassingMarks)
2218:exports.gradeExamSubmission = onRequest(
2421:exports.sealAuditChainEvent = onRequest(
2552:exports.verifyAuditHashChain = onRequest(
2689:async function allocateStudentRegistrationNumber(db)
2712:exports.issueStudentRegistrationNumber = onCall(
```

## MCP orchestrator (TypeScript)

### mcp-orchestrator/src/catalog/buildCatalog.ts
```
13:function readIfExists(p: string): string
21:export function buildCatalog(opts:
42:function main(): void
```

### mcp-orchestrator/src/catalog/parseAwesomeLists.ts
```
10:export interface CatalogEntry
115:function stripEmojis(s: string): string
122:function parseEntryLine(line: string, category: string, categoryAnchor: string, source: string): CatalogEntry | null
165:function escapeRe(s: string): string
169:function wordMatch(hay: string, kw: string): boolean
173:function prefixMatch(hay: string, kw: string): boolean
177:function classifyKinds(name: string, description: string, anchor: string, category: string): CatalogKind[]
189:export function parseAwesomeMcpServers(markdown: string, source: string): CatalogEntry[]
193:export function parseAwesomeLlmApps(markdown: string, source: string): CatalogEntry[]
197:function parseMarkdownList(markdown: string, source: string): CatalogEntry[]
217:function slugify(s: string): string
224:export interface CatalogFilter
231:export function filterCatalog(entries: CatalogEntry[], filter: CatalogFilter): CatalogEntry[]
246:export function scanLlmAppsDir(
300:function defaultReadDir(p: string): string[]
303:function defaultIsDir(p: string): boolean
310:function defaultExists(p: string): boolean
```

### mcp-orchestrator/src/firstparty/projectAgents.ts
```
50:export function registerFirstPartyAgents(o: { registerAgent: (a: Agent) => void }): void
```

### mcp-orchestrator/src/orchestrator/Orchestrator.ts
```
14:export interface Agent
31:export interface ToolCall
37:export interface OrchestratorResult
48:export interface RunRequest
60:function canon(s: string): string
64:export function isAgentToolAllowed(agent: Agent, call: ToolCall): boolean
73:export function routeToAgent(task: string, agents: Agent[]): Agent
92:export class Orchestrator
```

### mcp-orchestrator/src/registry/ServerRegistry.ts
```
38:export interface NamespacedTool
49:export interface CallToolResult
59:function sanitizeId(id: string): string
63:export function namespaceTool(server: string, tool: string): string
68:export function buildScopedEnv(
82:export function resolveScopedEnv(cfg: ServerConfig, processEnv: NodeJS.ProcessEnv | Record<string, string | undefined>): Record<string, string>
99:function assertSafeCommand(command: string, args: string[]): void
110:export function defaultTransportFactory(processEnv: NodeJS.ProcessEnv | Record<string, string | undefined> = process.env): TransportFactory
127:interface Connection
134:export class ServerRegistry
```

### mcp-orchestrator/src/security/audit.ts
```
13:export interface AuditEvent
31:function canonical(v: unknown): string
35:function sortKeys(v: unknown): unknown
47:function hashEntry(prevHash: string, body: Omit<AuditEvent, "hash">): string
51:export class AuditLog
124:export function verifyChain(events: AuditEvent[]): { ok: boolean; brokenAt: number | null }
```

### mcp-orchestrator/src/security/policy.ts
```
9:export interface ToolPolicy
22:export interface ToolRequest
33:export function classifyToolRisk(tool: string): ToolRisk
46:function isReadOnly(tool: string): boolean
54:function canon(s: string): string
58:export function matchPattern(patternIn: string, keyIn: string): boolean
68:function escapeRe(s: string): string
72:function matchAny(patterns: string[] | undefined, key: string): boolean
77:export function isToolAllowed(policy: ToolPolicy, req: ToolRequest): boolean
85:function isToolAllowedInner(policy: ToolPolicy, req: ToolRequest): boolean
```

### mcp-orchestrator/src/security/secrets.ts
```
13:export class SecretError extends Error
47:export function parseDotEnv(src: string): Record<string, string>
68:export interface LoadDotEnvResult
77:export function loadDotEnv(path: string, env: NodeJS.ProcessEnv = process.env): LoadDotEnvResult
102:export function interpolateEnv(
148:function resolveVar(
162:export function redactSecrets(text: string, secrets: Iterable<string>): string
173:export function collectSecretValues(env: NodeJS.ProcessEnv | Record<string, string | undefined>): string[]
184:export function stripSecretKeys<T>(value: T): T
```

