# Function Index — Waqar Institute ERP Secure

Generated from the tracked source tree on 2026-12-07T07:48Z. Every entry is a declaration found by static grep, with its source line. Signatures are declaration heads, not full bodies.

## Android app, security SDK, gateway (Kotlin)

### app/src/main/java/com/example/MainActivity.kt
```
73:class MainActivity : ComponentActivity() {
77:private fun extractVerifyUri(targetIntent: Intent?): Uri? {
90:override fun onCreate(savedInstanceState: Bundle?) {
162:override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
172:override fun onNewIntent(intent: Intent) {
178:override fun onResume() {
192:override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean) {
199:override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
206:override fun onDestroy() {
215:override fun onWindowFocusChanged(hasFocus: Boolean) {
222:fun WaqarInstituteApp(
441:private fun TamperSecurityLockdownScreen(
500:private fun ForceUpdateLockdownScreen(
587:private fun RevokedDeviceLockdownScreen(
647:private fun CertificateVerificationDeepLinkDialog(
804:private fun sanitizeCertificateId(raw: String): String {
```

### app/src/main/java/com/example/WaqarInstituteApplication.kt
```
18:class WaqarInstituteApplication : Application() {
20:override fun attachBaseContext(base: Context?) {
28:override fun onCreate() {
```

### app/src/main/java/com/example/ai/AiResponseCacheDatabase.kt
```
39:data class CachedAiResponseEntity(
52:interface AiResponseCacheDao {
54:suspend fun getCachedResponseByHash(promptHash: String): CachedAiResponseEntity?
57:suspend fun getRecentEntriesByFeature(featureType: String, limit: Int = 40): List<CachedAiResponseEntity>
60:fun observeRecentCachedResponses(limit: Int = 50): Flow<List<CachedAiResponseEntity>>
63:suspend fun upsertCachedResponse(entry: CachedAiResponseEntity)
66:suspend fun incrementHitCount(promptHash: String, nowMillis: Long = System.currentTimeMillis())
69:suspend fun countCachedResponses(): Int
77:abstract class AiResponseCacheDatabase : RoomDatabase() {
78:abstract fun aiCacheDao(): AiResponseCacheDao
84:fun getDatabase(context: Context): AiResponseCacheDatabase {
128:object AiLocalCacheRepository {
145:fun attachContext(context: Context) {
151:fun tokenizeCanonicalPrompt(rawPrompt: String): Set<String> {
167:fun canonicalizePrompt(
181:fun computeCanonicalPromptHash(
192:fun computeSharedCacheSha256(
198:private fun sha256Hex(input: String): String {
207:fun computeTokenJaccardSimilarity(tokensA: Set<String>, tokensB: Set<String>): Double {
218:fun computeTokenCosineSimilarity(tokensA: Set<String>, tokensB: Set<String>): Double {
228:fun computePromptSimilarity(promptA: String, promptB: String): Double {
237:fun getInstantL1CacheHit(
269:private fun resolveContext(context: Context?): Context? {
280:suspend fun getCachedResponse(
334:suspend fun getSharedFirestoreCacheHit(
414:private fun indexInL1(
431:suspend fun putCachedResponse(
498:fun clearMemoryCache() {
503:internal fun clearL1ForTests() {
```

### app/src/main/java/com/example/ai/GeminiInstituteService.kt
```
40:class GeminiInstituteService(
88:internal fun clearMemoryCacheForTests() {
114:suspend fun askInstituteTutor(
132:suspend fun generateContextualResponse(prompt: String): String = askInstituteTutor(prompt)
134:private fun lookupSubMillisecondL1(featureType: String, languageCode: String, prompt: String): String? {
141:private fun buildOfflineZeroCrashFallback(userPrompt: String): String {
157:fun streamTutorResponse(
385:suspend fun analyzeMultimodalDoubt(
```

### app/src/main/java/com/example/ai/OpenAiCloudFunctionSseClient.kt
```
38:object OpenAiCloudFunctionSseClient {
46:class GroqAndCloudflareExhaustedException(
51:class ProxySecurityViolationException(
58:class ProxyRateLimitException(
63:class CloudFunctionNotDeployedException(
67:class IncompleteSseResponseException(
89:private class SizeCappedInputStream(
95:override fun read(): Int {
104:override fun read(b: ByteArray, off: Int, len: Int): Int {
113:override fun close() = delegate.close()
116:sealed class SseFrame {
117:data class Delta(val text: String, val model: String? = null) : SseFrame()
118:data class FallbackEligible(val reason: String, val message: String) : SseFrame()
119:object Done : SseFrame()
120:data class Error(val message: String) : SseFrame()
121:object Ignored : SseFrame()
130:fun parseSseDataLine(rawLine: String): SseFrame {
171:fun isExhaustionFallbackPayload(json: JSONObject): Boolean {
178:private suspend fun fetchAppCheckTokenSafe(): String? {
186:private suspend fun fetchIdTokenSafe(): String? {
198:fun streamFromCloudFunctionProxy(
```

### app/src/main/java/com/example/attendance/AntiProxyAttendanceManager.kt
```
34:data class RollingQrAttendanceToken(
46:sealed class GeofenceVerificationResult {
47:data class VerifiedInsideCampus(
53:data class BlockedMockLocation(val message: String) : GeofenceVerificationResult()
54:data class BlockedOutsideGeofence(
60:data class LocationUnavailable(val message: String) : GeofenceVerificationResult()
63:object AntiProxyAttendanceManager {
76:fun configureServerProvisionedQrSigningKey(context: Context, key: ByteArray): Boolean {
89:fun setAttendanceScreenCaptureShield(activity: Activity?, enabled: Boolean) {
102:fun observeRollingQrCode(
162:fun verifyScannedQrPayload(
228:suspend fun verifyStudentCampusGeofence(
301:fun isLocationMocked(location: Location): Boolean {
309:private fun generateRandomNonceHex(): String {
315:private fun openQrPrefs(context: Context) =
320:private fun computeHmacSha256(context: Context, data: String): String {
334:fun generateQrBitmap(payload: String, sizePx: Int = 360): Bitmap =
340:private fun renderDeterministicQrBitmap(payload: String, sizePx: Int): Bitmap? = runCatching {
```

### app/src/main/java/com/example/attendance/CameraXQrScannerDialog.kt
```
71:fun CameraXQrScannerDialog(
```

### app/src/main/java/com/example/auth/Argon2CredentialHasher.kt
```
21:object Argon2CredentialHasher {
39:private data class CachedVerification(val matched: Boolean, val cachedAtMs: Long)
42:private fun cacheVerificationResult(key: String, matched: Boolean) {
49:private fun readCachedVerification(key: String): Boolean? {
59:data class Argon2Digest(
64:data class Pbkdf2HexDigest(
70:fun generateSaltBytes(): ByteArray =
73:fun generateHexSalt32(): String =
76:fun hashPasswordPbkdf2WebParity(
104:private fun charArrayToUtf8(chars: CharArray): ByteArray {
112:private fun computeCacheKey(passwordChars: CharArray, storedEncodedHash: String): String {
126:fun hashPasswordArgon2id(
157:fun verifyPasswordConstantTime(
261:fun isArgon2idFormat(storedHash: String): Boolean =
264:fun clearCacheForTests() {
```

### app/src/main/java/com/example/auth/FirebaseAuthServiceProvider.kt
```
53:private class FirstRunAdminSetupRequiredException(val suggestedUsername: String) :
56:sealed class AuthPortalResult {
57:data class Success(
62:data class AdminSetupRequired(val suggestedUsername: String) : AuthPortalResult()
64:data class Failure(val message: String) : AuthPortalResult()
80:class FirebaseAuthServiceProvider(
94:fun normalizeUsername(raw: String): String =
101:fun validateAdminSetupUsername(raw: String): String? {
115:fun toPortalAuthEmail(cleanUsername: String): String =
118:fun derivePortalAuthSecret(cleanPassword: String): String {
129:fun generateSaltHex(): String {
135:fun hashPasswordPbkdf2(passwordChars: CharArray, saltHex: String): String {
146:fun constantTimeEquals(expectedHex: String, actualHex: String): Boolean {
152:fun verifyPasswordConstantTime(
178:private sealed class CustomTokenExchangeOutcome {
179:data class Authenticated(val session: AuthenticatedPortalSession) : CustomTokenExchangeOutcome()
180:data class SetupRequired(val suggestedUsername: String) : CustomTokenExchangeOutcome()
181:data class Rejected(val message: String) : CustomTokenExchangeOutcome()
182:data class Unavailable(
189:private sealed class FirstRunServerSetupOutcome {
190:data class Authenticated(
194:data class AlreadyExists(val message: String) : FirstRunServerSetupOutcome()
195:data class Unavailable(
202:private fun isDeviceNetworkConnected(ctx: Context?): Boolean {
213:private fun isKnownAdminCandidate(ctx: Context?, cleanUsername: String): Boolean {
228:private fun cacheVerifiedLocalCredential(
278:private fun finalizeAuthenticatedSession(
314:private fun resolveRuntimeSigningCertSha256(ctx: Context?): String {
347:private fun isTrueNetworkTransportException(throwable: Throwable): Boolean {
369:private suspend fun exchangePortalCredentialsForCustomToken(
527:private suspend fun performServerFirstRunAdminSetup(
683:private fun getOrCreateSecondaryProvisioningAuth(): FirebaseAuth? {
701:private suspend fun signInWithSparkPlanFirebaseAuth(
848:data class AuthenticatedPortalSession(
861:suspend fun attemptSilentGoogleSignIn(activityContext: Context? = context): FirebaseUser? {
870:suspend fun authenticateFirebaseWithGoogle(activityContext: Context): Result<FirebaseUser> =
877:suspend fun ensureMasterAdminCredentialsSeeded(): Result<Unit> = runCatching {
912:suspend fun signInToPortalWithCredentials(
1010:private suspend fun syncFirstRunAdminToFirebaseAsync(
1073:suspend fun completeFirstRunAdminSetup(
1191:private fun verifyStoredCredentialHashes(
1221:private suspend fun verifyOfflineCachedPortalLogin(
1337:suspend fun signInToPortalWithCredentials(
1804:private fun adminRotationEndpoint(): String {
1821:suspend fun rotateAdminPortalCredentialsServer(
1880:fun buildRotationRequest(targetUrl: String, includeAction: Boolean): Request {
2026:suspend fun updateAdminOwnCredentials(
2171:suspend fun provisionOrUpdateCredential(
2196:suspend fun provisionOrUpdateCloudCredential(
2293:fun signOut(activityContext: Context? = context) {
2302:private suspend fun logSecurityAuditEvent(
2329:private fun sealSessionInKeystore(activityContext: Context, session: AuthenticatedPortalSession) {
```

### app/src/main/java/com/example/auth/GoogleCredentialSignInHelper.kt
```
24:object GoogleCredentialSignInHelper {
30:fun resolveServerClientId(context: Context): String {
43:private tailrec fun Context.findActivity(): Activity? = when (this) {
49:suspend fun signInInteractive(
88:suspend fun signInSilentlyIfAuthorized(
123:suspend fun clearCredentials(
```

### app/src/main/java/com/example/auth/PortalAuthRepository.kt
```
38:class PortalAuthRepository(
42:sealed class CredentialLookupResult {
43:data class Found(val credential: PortalCredential) : CredentialLookupResult()
44:data object ConfirmedMissing : CredentialLookupResult()
45:data class NetworkUnavailable(val reason: String? = null) : CredentialLookupResult()
52:fun create(context: Context, instituteRepository: InstituteRepository): PortalAuthRepository {
57:fun buildRoleFlags(role: PortalRole, extraRoles: List<PortalRole> = emptyList()): RoleFlags {
70:data class RoleFlags(
78:private fun isRobolectricRuntime(): Boolean =
86:suspend fun getDocumentServerAndCache(
107:suspend fun getQueryServerAndCache(
142:suspend fun fetchPortalCredentialCrossDeviceWithStatus(
221:suspend fun fetchPortalCredentialCrossDevice(rawUsername: String): PortalCredential? =
231:suspend fun hasAnyAdminCredential(context: Context? = null): Boolean {
277:suspend fun fetchUserProfileCrossDevice(uidOrUsername: String): UserProfile? = withContext(Dispatchers.IO) {
299:suspend fun fetchGuardianByUsernameOrPhone(rawUsername: String): GuardianLink? = withContext(Dispatchers.IO) {
313:fun observePortalCredentialRealtime(username: String): Flow<PortalCredential?> = callbackFlow {
334:suspend fun provisionCredentialWithRoleFlags(
368:fun hasProvisionedAccessForRole(
383:suspend fun bindAuthenticatedPortalSession(
414:private fun normalizeCredentialFlags(cred: PortalCredential): PortalCredential {
```

### app/src/main/java/com/example/biometric/ExamFaceAuthViewModel.kt
```
23:data class ExamBiometricPassToken(
30:fun isValidFor(
43:sealed class FaceVerificationGateStatus {
44:data object Idle : FaceVerificationGateStatus()
45:data object ScanningFace : FaceVerificationGateStatus()
46:data class VerifiedMatch(val similarityPercent: Int) : FaceVerificationGateStatus()
47:data class BlockedMismatch(val errorMessage: String) : FaceVerificationGateStatus()
50:class ExamFaceAuthViewModel : ViewModel() {
68:fun clearPassToken() {
75:fun verifyStudentFaceForExam(
121:fun verifyStudentFaceForExam(
205:private fun failGate(message: String) {
```

### app/src/main/java/com/example/biometric/StudentFaceEnrollmentManager.kt
```
28:data class EnrolledFaceTemplate(
37:object StudentFaceEnrollmentManager {
54:private fun openSecurePrefs(context: Context): android.content.SharedPreferences? {
60:private fun hasMandatoryLandmarks(face: Face): Boolean {
72:suspend fun enrollFaceFromPhotoDataUri(
82:suspend fun enrollFaceFromBitmap(
120:suspend fun verifyLiveSelfieAgainstStudent(
196:fun computeCosineSimilarity(a: FloatArray, b: FloatArray): Float {
210:private fun extractNormalizedGeometryVector(face: Face): FloatArray {
217:fun relX(type: Int, neutralOffset: Float): Float {
222:fun relY(type: Int, neutralOffset: Float): Float {
266:private fun saveTemplateToVault(context: Context, template: EnrolledFaceTemplate) {
275:fun loadTemplateFromVault(context: Context, studentId: String): EnrolledFaceTemplate? {
292:fun decodeDataUriToBitmap(dataUri: String): Bitmap? = runCatching {
315:data class AuthoritativeFaceTemplate(
330:suspend fun enrollAdminStudentProfilePhoto(
419:suspend fun fetchAuthoritativeTemplateForStudent(
441:private fun parseAuthoritativeTemplate(
467:private fun cacheAuthoritativeTemplateLocally(context: Context, template: AuthoritativeFaceTemplate) {
483:private fun readCachedAuthoritativeTemplate(context: Context, studentId: String): AuthoritativeFaceTemplate? {
```

### app/src/main/java/com/example/data/firestore/FirestoreErrorHandler.kt
```
9:enum class OperationType {
13:data class FirestoreErrorInfo(
19:data class AuthInfo(
28:data class ProviderInfo(
35:fun toJsonString(): String {
53:class FirestoreOperationException(
60:fun handleFirestoreError(
98:fun Throwable.isPermissionDenied(): Boolean {
```

### app/src/main/java/com/example/data/firestore/InstituteRepository.kt
```
21:class InstituteRepository(
25:fun firestoreDb(): FirebaseFirestore = db
43:fun resolveFirestoreDatabaseId(context: Context): String {
56:fun getConfiguredFirestore(context: Context? = null): FirebaseFirestore {
73:fun create(context: Context): InstituteRepository {
101:private fun openSecureVaultPrefs(context: Context): android.content.SharedPreferences =
104:fun cacheCredentialLocally(credential: PortalCredential) {
146:fun removeCachedCredentialLocally(username: String) {
158:private fun parsePortalCredentialFromJson(key: String, obj: org.json.JSONObject): PortalCredential {
189:fun getCachedCredentialLocally(username: String): PortalCredential? {
238:private fun loadLocalVaultFromPrefs(context: Context) {
268:fun isOfflineOrNetworkError(throwable: Throwable): Boolean {
300:private fun deltaCursorPrefs(context: Context): android.content.SharedPreferences =
304:fun readStudentDeltaCursor(context: Context, actorUid: String): Long =
309:fun persistStudentDeltaCursor(context: Context, actorUid: String, cursorMs: Long) {
317:fun clearDeltaSyncCursors(context: Context) {
334:suspend fun syncStudentsDeltaSince(
400:suspend fun saveUserProfile(profile: UserProfile) {
412:suspend fun getMfaSecret(uid: String): String? {
425:suspend fun saveMfaSecret(uid: String, secret: String) {
443:suspend fun getUserProfile(uid: String): UserProfile? {
467:suspend fun reserveUsername(alias: UsernameAlias) {
478:suspend fun saveDeviceSession(session: DeviceSession) {
487:suspend fun saveBoundPortalSession(
522:suspend fun revokeDeviceSession(session: DeviceSession) {
534:fun observeSessions(uid: String): Flow<List<DeviceSession>> = callbackFlow {
549:suspend fun getPortalCredential(username: String): PortalCredential? {
588:suspend fun savePortalCredential(credential: PortalCredential) {
592:suspend fun savePortalCredentialWithConfirmation(
627:suspend fun deletePortalCredential(username: String) {
645:fun observePortalCredentials(): Flow<List<PortalCredential>> =
652:fun observeStudents(): Flow<List<StudentRecord>> = observeCollection("students", StudentRecord::class.java)
654:suspend fun saveStudent(student: StudentRecord) {
663:suspend fun saveStudentWithConfirmation(
684:suspend fun deleteStudent(studentId: String) {
694:suspend fun findMatchingStudentForLogin(rawUsername: String): StudentRecord? {
697:fun matches(s: StudentRecord): Boolean {
740:suspend fun fetchStudentsPage(
756:suspend fun findMatchingStaffForLogin(rawUsername: String): StaffMember? {
759:fun matches(st: StaffMember): Boolean {
796:suspend fun findMatchingGuardianForLogin(rawUsername: String): GuardianLink? {
799:fun matches(g: GuardianLink): Boolean {
834:fun observeEnquiries(): Flow<List<AdmissionEnquiry>> = observeCollection("enquiries", AdmissionEnquiry::class.java)
836:suspend fun saveEnquiry(enquiry: AdmissionEnquiry) {
845:suspend fun deleteEnquiry(enquiryId: String) {
858:fun observeCourses(): Flow<List<CourseRecord>> = observeCollection("courses", CourseRecord::class.java)
860:suspend fun saveCourse(course: CourseRecord) {
869:suspend fun deleteCourse(courseId: String) {
882:fun observeBatches(): Flow<List<BatchRecord>> = observeCollection("batches", BatchRecord::class.java)
884:suspend fun saveBatch(batch: BatchRecord) {
893:suspend fun deleteBatch(batchId: String) {
906:fun observeAttendance(): Flow<List<AttendanceRecord>> = observeCollection("attendance", AttendanceRecord::class.java)
908:suspend fun saveAttendance(record: AttendanceRecord) {
921:fun observeFees(): Flow<List<FeeInvoice>> = observeCollection("fees", FeeInvoice::class.java)
923:suspend fun saveFeeInvoice(invoice: FeeInvoice) {
932:suspend fun deleteFeeInvoice(feeId: String) {
945:fun observeLedger(): Flow<List<LedgerEntry>> = observeCollection("ledger", LedgerEntry::class.java)
947:suspend fun saveLedgerEntry(entry: LedgerEntry) {
956:suspend fun deleteLedgerEntry(entryId: String) {
969:fun observeExams(): Flow<List<ExamRecord>> = kotlinx.coroutines.flow.combine(
986:fun observeExamResults(): Flow<List<ExamResult>> = observeCollection("examResults", ExamResult::class.java)
988:suspend fun saveExam(exam: ExamRecord) {
1015:suspend fun getExamPaper(examId: String): String? {
1025:suspend fun saveExamResult(result: ExamResult) {
1037:suspend fun saveExamAnswerKey(
1068:fun observeMaterials(): Flow<List<StudyMaterial>> = observeCollection("materials", StudyMaterial::class.java)
1070:suspend fun saveMaterial(material: StudyMaterial) {
1079:suspend fun deleteMaterial(materialId: String) {
1092:fun observeCertificates(): Flow<List<CertificateRecord>> = observeCollection("certificates", CertificateRecord::class.java)
1094:suspend fun saveCertificate(cert: CertificateRecord) {
1107:fun observeStaff(): Flow<List<StaffMember>> = observeCollection("staff", StaffMember::class.java)
1108:fun observePayroll(): Flow<List<PayrollEntry>> = observeCollection("payroll", PayrollEntry::class.java)
1110:suspend fun saveStaff(member: StaffMember) {
1119:suspend fun saveStaffWithConfirmation(
1140:suspend fun savePayroll(entry: PayrollEntry) {
1155:fun observeGuardians(): Flow<List<GuardianLink>> = observeCollection("guardians", GuardianLink::class.java)
1157:suspend fun saveGuardian(guardian: GuardianLink) {
1166:suspend fun saveGuardianWithConfirmation(
1191:fun observeAnnouncements(): Flow<List<AnnouncementItem>> = observeCollection("announcements", AnnouncementItem::class.java)
1193:suspend fun saveAnnouncement(item: AnnouncementItem) {
1206:fun observeLiveClasses(): Flow<List<LiveClassSession>> = observeCollection("liveClasses", LiveClassSession::class.java)
1208:suspend fun saveLiveClass(session: LiveClassSession) {
1221:fun observeAiLogs(): Flow<List<AiInteractionLog>> = observeCollection("aiLogs", AiInteractionLog::class.java)
1223:suspend fun saveAiLog(log: AiInteractionLog) {
1236:fun observeAssets(): Flow<List<InventoryAsset>> = observeCollection("assets", InventoryAsset::class.java)
1238:suspend fun saveAsset(asset: InventoryAsset) {
1251:fun observeTickets(): Flow<List<SupportTicket>> = observeCollection("tickets", SupportTicket::class.java)
1253:suspend fun saveTicket(ticket: SupportTicket) {
1266:fun observeAuditLogs(): Flow<List<SecurityAuditLog>> = observeCollection("auditLogs", SecurityAuditLog::class.java)
1268:suspend fun logAuditEvent(log: SecurityAuditLog) {
1277:fun observeBackupsAndConfigs(): Flow<List<InstituteBackupOrConfig>> =
1280:suspend fun saveBackupOrConfig(record: InstituteBackupOrConfig) {
1293:fun observeFeesLedger(): Flow<List<FeesLedgerRecord>> =
1296:suspend fun saveFeesLedgerRecord(record: FeesLedgerRecord) {
1305:fun observeTeacherAttendance(): Flow<List<TeacherAttendanceRecord>> =
1308:suspend fun recordTeacherFaceBiometricAttendance(record: TeacherAttendanceRecord) {
1317:fun observeStaffPayroll(): Flow<List<StaffPayrollRecord>> =
1320:suspend fun saveStaffPayroll(record: StaffPayrollRecord) {
1329:fun observeImmutableLedger(): Flow<List<ImmutableLedgerRecord>> =
1332:suspend fun appendImmutableLedgerRecord(record: ImmutableLedgerRecord) {
1341:private fun <T> observeCollection(
```

### app/src/main/java/com/example/data/local/InstituteLocalDatabase.kt
```
32:data class QueuedAttendanceEntity(
55:data class CachedTimetableSlotEntity(
79:data class CachedStudentEntity(
106:data class CachedStudentFtsEntity(
115:interface OfflineInstituteDao {
117:fun observeQueuedAttendance(): Flow<List<QueuedAttendanceEntity>>
120:suspend fun getUnsyncedAttendance(): List<QueuedAttendanceEntity>
123:suspend fun upsertQueuedAttendance(item: QueuedAttendanceEntity)
126:suspend fun markAttendanceSynced(id: String)
129:suspend fun clearSyncedAttendance()
132:fun observeCachedTimetable(): Flow<List<CachedTimetableSlotEntity>>
135:suspend fun upsertTimetableSlots(slots: List<CachedTimetableSlotEntity>)
138:suspend fun upsertCachedStudents(students: List<CachedStudentEntity>)
141:suspend fun countCachedStudents(): Int
151:suspend fun queryCachedStudentsPage(search: String, limit: Int, offset: Int): List<CachedStudentEntity>
160:fun pagingStudents(search: String): PagingSource<Int, CachedStudentEntity>
174:fun searchStudentsFtsPaging(ftsQuery: String): PagingSource<Int, CachedStudentEntity>
185:suspend fun searchStudentsFtsLimited(ftsQuery: String, limit: Int = 50): List<CachedStudentEntity>
198:abstract class InstituteLocalDatabase : RoomDatabase() {
199:abstract fun offlineDao(): OfflineInstituteDao
217:override fun migrate(db: SupportSQLiteDatabase) {
249:override fun migrate(db: SupportSQLiteDatabase) {
282:override fun onOpen(db: SupportSQLiteDatabase) {
299:override fun migrate(db: SupportSQLiteDatabase) {
318:fun sanitizeFtsQuery(raw: String): String {
333:fun warmUpAsync(context: Context) {
340:fun getDatabase(context: Context): InstituteLocalDatabase {
```

### app/src/main/java/com/example/data/local/PreferencesManager.kt
```
17:enum class UiTier(val label: String, val description: String) {
24:data class AppPreferences(
39:class PreferencesManager(private val context: Context) {
73:fun resolveEffectiveUiTier(prefs: AppPreferences): UiTier {
116:suspend fun setDarkTheme(enabled: Boolean) {
120:suspend fun setLanguageCode(lang: String) {
124:suspend fun setUiTierOverride(tier: String) {
128:suspend fun setReduceMotion(reduce: Boolean) {
132:suspend fun setBiometricLock(enabled: Boolean) {
136:suspend fun setFlagSecure(enabled: Boolean) {
140:suspend fun setSelectedPortalRole(roleKey: String) {
144:suspend fun updateInstituteBranding(
```

### app/src/main/java/com/example/data/model/InstituteModels.kt
```
6:enum class PortalRole(val key: String, val label: String, val hindiLabel: String) {
13:fun fromKey(key: String): PortalRole =
18:data class UserProfile(
38:fun effectivePortalRoles(): List<String> {
49:fun supportsRole(targetRole: PortalRole): Boolean =
57:fun toMap(): Map<String, Any> {
84:data class UsernameAlias(
91:fun toMap(): Map<String, Any> = mapOf(
100:data class DeviceSession(
111:fun toMap(): Map<String, Any> {
127:data class PortalCredential(
145:fun effectivePortalRoles(): List<String> {
156:fun supportsRole(targetRole: PortalRole): Boolean =
164:fun toMap(): Map<String, Any> {
188:data class StudentRecord(
211:fun toMap(): Map<String, Any> = mapOf(
234:data class AdmissionEnquiry(
248:fun toMap(): Map<String, Any> = mapOf(
264:data class CourseRecord(
277:fun toMap(): Map<String, Any> = mapOf(
292:data class BatchRecord(
314:fun toMap(): Map<String, Any> = mapOf(
338:data class AttendanceRecord(
352:fun toMap(): Map<String, Any> = mapOf(
368:data class FeeInvoice(
388:fun toMap(): Map<String, Any> = mapOf(
408:data class LedgerEntry(
423:fun toMap(): Map<String, Any> = mapOf(
440:data class ExamRecord(
467:fun toMap(): Map<String, Any> = mapOf(
497:data class ExamPaperRecord(
505:data class ExamResult(
531:fun toMap(): Map<String, Any> {
569:data class StudyMaterial(
582:fun toMap(): Map<String, Any> = mapOf(
597:data class CertificateRecord(
611:fun toMap(): Map<String, Any> = mapOf(
627:data class StaffMember(
643:fun toMap(): Map<String, Any> = mapOf(
661:data class PayrollEntry(
675:fun toMap(): Map<String, Any> = mapOf(
691:data class GuardianLink(
710:fun toMap(): Map<String, Any> {
734:data class AnnouncementItem(
745:fun toMap(): Map<String, Any> = mapOf(
758:data class LiveClassSession(
772:fun toMap(): Map<String, Any> = mapOf(
788:data class AiInteractionLog(
800:fun toMap(): Map<String, Any> = mapOf(
814:data class InventoryAsset(
826:fun toMap(): Map<String, Any> = mapOf(
840:data class SupportTicket(
854:fun toMap(): Map<String, Any> = mapOf(
870:data class SecurityAuditLog(
881:fun toMap(): Map<String, Any> = mapOf(
894:data class InstituteBackupOrConfig(
904:fun toMap(): Map<String, Any> = mapOf(
916:data class FeesLedgerRecord(
931:fun toMap(): Map<String, Any> = mapOf(
948:data class TeacherAttendanceRecord(
963:fun toMap(): Map<String, Any> = mapOf(
980:data class StaffPayrollRecord(
996:fun toMap(): Map<String, Any> = mapOf(
1014:data class ImmutableLedgerRecord(
1027:fun toMap(): Map<String, Any> = mapOf(
```

### app/src/main/java/com/example/exam/ActiveExamAntiCheatGuard.kt
```
18:object ActiveExamAntiCheatGuard {
24:fun registerActiveExamSession(studentId: String, questions: List<ExamQuestionItem>) {
37:fun clearActiveExamSession(studentId: String) {
47:fun isAnyStudentExamActive(): Boolean = studentExamActive.get()
49:fun isStudentExamActive(userId: String): Boolean {
59:fun shouldBlockAiCheatingQuery(userId: String, promptText: String): Boolean {
76:private fun normalizeText(raw: String): String {
90:private fun tokenizeQuestion(raw: String): Set<String> {
```

### app/src/main/java/com/example/exam/AdminExamSchedulerViewModel.kt
```
20:data class AdminExamScheduleState(
28:class AdminExamSchedulerViewModel(
39:fun scheduleExactIstExam(
102:fun scheduleExamFromMcqBank(
196:fun scheduleTimedExam(
241:fun scheduleSmart24hBatchExam(
```

### app/src/main/java/com/example/exam/ExamRepository.kt
```
37:data class SanitizedExamQuestion(
45:fun ExamQuestionItem.toSanitized(): SanitizedExamQuestion = SanitizedExamQuestion(
53:data class ServerExamSessionInfo(
65:data class ExamGradingSubmissionRequest(
76:data class ExamGradingOutcome(
94:interface ExamGradingGateway {
95:suspend fun gradeSubmission(request: ExamGradingSubmissionRequest): ExamGradingOutcome
98:private data class SealedSessionKeyEntry(
112:private object SealedAnswerKeyVault {
117:private fun sessionKey(examId: String, studentId: String): String =
130:private fun resolvePepperString(): String {
137:private fun computeAnswerHmacTag(
160:fun computeStudentPaperWatermark(examId: String, studentId: String): String {
173:fun storeSealedKeys(examId: String, studentId: String, questions: List<ExamQuestionItem>) {
191:fun evaluateAndScrub(
274:fun purge(examId: String, studentId: String) {
283:class FirebaseCloudExamGradingGateway(
298:override suspend fun gradeSubmission(request: ExamGradingSubmissionRequest): ExamGradingOutcome {
317:private suspend fun tryGradeRemotely(request: ExamGradingSubmissionRequest): ExamGradingOutcome? =
399:private fun computeWatermarkForRemote(examId: String, studentId: String): String =
412:class ExamRepository(
439:private fun safeAnswerCachePrefs(): android.content.SharedPreferences? {
450:suspend fun startAuthoritativeExamSession(
526:fun generateShuffledExamPaper(
540:fun generateShuffledPaperForExam(
561:fun prepareSanitizedPaperForExam(
582:fun computeStudentPaperWatermark(examId: String, studentId: String): String =
585:fun purgeAnswerKeys(examId: String, studentId: String) {
593:fun cacheAnswerLocally(examId: String, studentId: String, questionId: String, selectedOption: Int) {
599:fun getCachedAnswers(examId: String, studentId: String, questionIds: List<String>): Map<String, Int> {
611:fun clearCachedAnswers(examId: String, studentId: String, questionIds: List<String>) {
620:suspend fun scheduleOnlineExam(
674:suspend fun saveExam(exam: ExamRecord) {
682:suspend fun saveMasterMcqBankAndAnswerKeyVault(
706:suspend fun submitSanitizedExamResult(
786:data class BatchLeaderboardEntry(
794:data class MissedQuestionStat(
802:data class BatchExamAnalyticsReport(
815:fun computeBatchLeaderboardAndWrongQuestionStats(
899:class ExamSubmissionSyncWorker(
904:override suspend fun doWork(): Result {
```

### app/src/main/java/com/example/exam/ExamViewModel.kt
```
34:data class ActiveProctoredExamState(
56:class ExamViewModel(
79:fun beginProctoredExamSession(
265:fun selectOption(questionId: String, optionIndex: Int) {
276:fun navigateToQuestion(index: Int) {
290:private fun startRandomizedProctoringScheduler() {
304:private fun observePlatformViolations() {
323:fun recordViolationStrike(reason: String, strikeWeight: Int = 1, ownerUid: String) {
349:fun auditProctoringFrame(faceCount: Int, cosine: Float?, ownerUid: String) {
371:private fun logExamViolation(reason: String, strikes: Int) {
394:fun onAppBackgroundedOrSwitched(ownerUid: String) {
403:fun onWindowFocusOrMultiWindowChanged(hasFocus: Boolean, isMultiWindow: Boolean, ownerUid: String) {
432:fun submitExamNow(
486:fun releaseExamSecurityShield(activity: Activity?) {
504:fun engageAndroidKioskLockTaskMode(activity: Activity?): Boolean {
524:fun disengageAndroidKioskLockTaskMode(activity: Activity?) {
```

### app/src/main/java/com/example/exam/ExamViolationRelay.kt
```
12:object ExamViolationRelay {
17:fun report(reason: String) {
```

### app/src/main/java/com/example/exam/PdfMcqBankParser.kt
```
33:object PdfMcqBankParser {
35:data class ParsedExamBankResult(
42:data class CustomExamBankPayload(
52:suspend fun extractMcqsFromDocumentUri(
136:fun suggestPerStudentCount(totalPoolSize: Int): Int {
148:private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray? {
165:fun extractTextFromPdfBytes(pdfBytes: ByteArray): String {
216:private fun inflateZlibSafe(
244:private fun extractPdfTextOperators(stream: String): String {
249:fun readLiteralString(startIdx: Int): Pair<String, Int> {
317:fun parseSerialMcqText(rawText: String, defaultCategory: String = "General"): List<ExamQuestionItem> {
355:data class MutableDraft(
450:private suspend fun extractMcqsFromScannedPdfViaVision(
534:fun serializeCustomExamBankJson(
541:fun buildJsonForSlice(slice: List<ExamQuestionItem>): String {
574:fun parseCustomExamBank(questionsJson: String, courseName: String): CustomExamBankPayload {
620:private fun optionLetterToIndex(raw: String): Int? {
```

### app/src/main/java/com/example/exam/QuestionBank.kt
```
21:data class ExamQuestionItem(
31:object QuestionBank {
42:fun selectAndShuffleQuestionsForStudent(
106:fun selectUniqueQuestionsForStudent(
148:private fun build156InstituteQuestions(): List<ExamQuestionItem> {
151:fun addQ(cat: String, q: String, a: String, b: String, c: String, d: String, correct: Int, exp: String) {
```

### app/src/main/java/com/example/exam/StudentExamPortalViewModel.kt
```
23:data class StudentExamGatewayState(
37:class StudentExamPortalViewModel : ViewModel() {
49:fun attachExamSchedule(exam: ExamRecord, onAutoUnlock: () -> Unit = {}) {
92:fun startActiveExamClock(durationMinutes: Int, onTimeExpiredAutoSubmit: () -> Unit) {
99:fun startActiveExamClockSeconds(durationSeconds: Int, onTimeExpiredAutoSubmit: () -> Unit) {
128:fun bindServerExamSession(
167:fun buildPerStudentShuffledPaper(
181:fun gradeShuffledExamSubmission(
194:fun stopTimers() {
199:private fun resolveExamStartEpochMs(exam: ExamRecord): Long {
206:private fun parseExamStartEpochMs(dateIso: String): Long {
219:override fun onCleared() {
```

### app/src/main/java/com/example/exam/TamperProofExamClock.kt
```
24:object TamperProofExamClock {
52:suspend fun syncServerTimeOffsetAsync(): Boolean = withContext(Dispatchers.IO) {
82:fun persistExamHardDeadline(context: android.content.Context, examId: String, hardDeadlineAtMs: Long) {
92:fun readPersistedExamHardDeadline(context: android.content.Context, examId: String): Long {
100:internal fun anchorServerEpoch(
109:internal fun resetAnchorForTests() {
119:fun currentTrustedEpochMs(
135:fun computeTrustedEpochMs(
147:fun detectManualClockJump(
159:fun elapsedDeadlineAfterDurationMinutes(
171:fun elapsedDeadlineAfterDurationSeconds(
182:fun parse24HourScheduleEpochMs(dateIso: String, startTime24h: String = ""): Long {
206:fun istDateTimeToEpochMs(year: Int, month1To12: Int, day: Int, hour24: Int, minute: Int): Long {
222:fun formatIstInput(year: Int, month1To12: Int, day: Int, hour24: Int, minute: Int): String =
226:fun formatIstDisplay(epochMs: Long): String {
235:fun formatCountdownDdHhMmSs(remainingMs: Long): String {
249:fun evaluateExamWindow(trustedNowMs: Long, startEpochMs: Long, endEpochMs: Long): ExamWindowState {
260:fun anchorAuthoritativeServerDeadline(
276:fun isServerDeadlineExpired(
285:fun computeRemainingSeconds(
293:fun formatMmSs(totalSeconds: Int): String {
298:fun formatHhMmSs(totalSeconds: Long): String {
306:private fun parseHttpDateHeader(raw: String?): Long? {
317:enum class ExamWindowState { UPCOMING, LIVE, ENDED }
```

### app/src/main/java/com/example/media/AgoraLiveClassManager.kt
```
62:object AgoraLiveClassManager {
67:fun resolvedAgoraAppId(): String =
72:fun resolvedAgoraToken(): String? =
77:fun isConfigured(): Boolean = resolvedAgoraAppId().isNotEmpty()
79:fun createEngineSafely(
109:fun AgoraLiveVideoClassroomRoom(
145:object : IRtcEngineEventHandler() {
146:override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
155:override fun onUserJoined(uid: Int, elapsed: Int) {
165:override fun onUserOffline(uid: Int, reason: Int) {
177:override fun onError(err: Int) {
188:fun startOrJoinChannel() {
256:fun leaveRoom() {
```

### app/src/main/java/com/example/media/ExoPlayerLectureManager.kt
```
39:object ExoPlayerLectureManager {
48:fun saveOfflineStudyAssignmentPdf(
143:private fun enqueueOfflineMaterialSyncWorker(context: Context, filePath: String, title: String) {
155:class OfflineMaterialCacheWorker(
159:override suspend fun doWork(): Result {
167:fun ExoPlayerHdLecturePlayer(
```

### app/src/main/java/com/example/media/SecureWindowController.kt
```
31:enum class ScreenCapturePolicy {
37:object SecureWindowController {
45:fun setPortalEnforcedLock(locked: Boolean) {
49:fun applyPolicy(activity: Activity?, policy: ScreenCapturePolicy) {
72:fun applyStrictConfidentialLock(
91:fun tailrecFindActivity(context: Context): Activity? = when (context) {
99:fun BindScreenCapturePolicy(policy: ScreenCapturePolicy) {
```

### app/src/main/java/com/example/network/CertificatePinnedHttpClient.kt
```
18:object CertificatePinnedHttpClient {
20:fun buildPinnedOkHttpClient(context: Context? = null): OkHttpClient {
```

### app/src/main/java/com/example/ota/OtaDynamicManager.kt
```
17:data class OtaDynamicConfig(
31:object OtaDynamicManager {
50:suspend fun initializeAndFetchOtaConfig(): OtaDynamicConfig {
89:fun createPinnedOtaClient(context: android.content.Context): okhttp3.OkHttpClient {
```

### app/src/main/java/com/example/security/AdminEncryptedCredentialStore.kt
```
23:object AdminEncryptedCredentialStore {
41:private fun invalidateCredentialCache() {
47:class AdminCredentialStoreCommitException(message: String) : RuntimeException(message)
49:sealed class AdminVerifyResult {
50:data class Verified(
55:data class PasswordMismatch(
59:data class UsernameNotMatched(
64:data object NotConfigured : AdminVerifyResult()
67:private fun openVaultPrefs(context: Context): SharedPreferences =
70:fun normalizeAdminUsername(raw: String): String =
73:fun sha256Hex(raw: String): String {
82:fun sha256Hex(rawBytes: ByteArray): String {
91:fun sha256HexChars(passwordChars: CharArray): String {
103:fun ensureInitialized(context: Context) {
116:fun isAdminConfigured(context: Context): Boolean {
128:fun getActiveAdminUsername(context: Context): String {
139:fun isCustomizedByAdmin(context: Context): Boolean {
144:fun getPreviousAdminUsername(context: Context): String? {
152:fun completeFirstRunAdminSetup(
168:fun verifyAdminCredentialsInstant(
211:fun saveUpdatedAdminCredentials(
251:fun purgeAdminCredentialsOnRevocation(context: Context): Boolean {
266:internal fun resetToDefaultForTest(context: Context) {
```

### app/src/main/java/com/example/security/AntiOverlayShield.kt
```
27:data class OverlaySecurityPosture(
39:object AntiOverlayShield {
44:fun applyWindowOverlayShield(activity: Activity?, enabled: Boolean = true) {
49:fun applyWindowOverlayShield(window: Window?, enabled: Boolean = true) {
71:fun isTouchEventObscured(event: MotionEvent?): Boolean {
86:fun inspectDisplayAndOverlayPosture(context: Context): OverlaySecurityPosture {
126:fun observeSecondaryDisplays(
133:override fun onDisplayAdded(displayId: Int) {
144:override fun onDisplayRemoved(displayId: Int) = Unit
146:override fun onDisplayChanged(displayId: Int) {
```

### app/src/main/java/com/example/security/AppCheckHelper.kt
```
30:fun ensureFirebaseInitialized(context: Context) {
62:enum class AppCheckDistributionStrategy {
67:fun resolveReleaseAppCheckStrategy(customTokenOrMode: String? = null): AppCheckDistributionStrategy {
79:private fun instantiateDebugAppCheckProviderFactoryOrNull(): AppCheckProviderFactory? {
95:fun configureAppCheck(context: Context, intent: Intent?) {
139:data class DeviceSecurityPosture(
155:object SecurityPostureManager {
156:fun evaluate(context: Context, flagSecureActive: Boolean): DeviceSecurityPosture {
188:fun applyFlagSecure(activity: Activity?, enabled: Boolean) {
200:fun isBatterySaverActive(context: Context): Boolean {
```

### app/src/main/java/com/example/security/EnterpriseInputUploadValidator.kt
```
16:object EnterpriseInputUploadValidator {
44:data class UploadValidationResult(
54:fun validateAndSanitizeFileName(rawFileName: String): UploadValidationResult {
120:fun validateImageMagicBytes(data: ByteArray): UploadValidationResult {
130:fun detectImageTypeFromMagic(data: ByteArray): String? {
146:fun validatePhotoOrAttachmentUri(rawUri: String): UploadValidationResult {
238:private fun decodeBase64Strict(payload: String): ByteArray? {
260:private fun checkImageFormatBounds(data: ByteArray): UploadValidationResult {
290:private fun readInt32BigEndian(data: ByteArray, offset: Int): Int =
296:private fun readInt32LittleEndian(data: ByteArray, offset: Int): Int =
306:fun sanitizeCsvCell(raw: String): String {
320:fun sanitizeGeneralText(raw: String, maxLength: Int = 2000): String =
325:fun validateUpiVpa(vpa: String): Boolean =
328:fun validateUpiAmountPaise(amountPaise: Long, maxPaise: Long = 1_000_000_000L): Boolean =
```

### app/src/main/java/com/example/security/EnterpriseRateLimiter.kt
```
22:object EnterpriseRateLimiter {
33:enum class RateLimitScope(val code: String, val displayLabel: String) {
42:data class BucketState(
47:fun serialize(): String = "$count|$windowStartEpochMs|$blockedUntilEpochMs"
50:fun deserialize(raw: String?): BucketState? {
62:data class RateLimitDecision(
82:private fun lockFor(bucketKey: String): Any =
85:fun normalizeIdentityKey(raw: String): String =
88:fun buildBucketKey(scope: RateLimitScope, identityKey: String): String =
95:fun getMonotonicTimeMs(): Long {
100:private fun resolveEffectiveLimit(scope: RateLimitScope, bucketKey: String): Int =
119:fun checkAndConsume(
207:fun inspectStatus(
254:fun clearMemoryCacheSimulateRestart() {
261:fun resetAllForTests(context: Context? = null) {
274:private fun resolveEncryptedPrefs(context: Context?): SharedPreferences? {
281:private fun loadBucketState(prefs: SharedPreferences?, bucketKey: String): BucketState? {
293:private fun saveBucketState(prefs: SharedPreferences?, bucketKey: String, state: BucketState) {
```

### app/src/main/java/com/example/security/EnterpriseSecuritySuite.kt
```
54:data class RaspAuditReport(
81:object EnterpriseRaspGuard {
94:private external fun evaluateNativeRaspFlags(): Int
96:fun auditDeviceSecurity(context: Context): RaspAuditReport = inspectDeviceIntegrity(context)
98:fun detectEmulatorMarkers(
147:fun inspectDeviceIntegrity(context: Context): RaspAuditReport {
192:fun enforceStartupIntegrity(
205:private fun evaluateJvmRaspFallbackFlags(): Int {
228:private fun checkProcTracerPid(): Boolean = runCatching {
244:private fun scanProcMapsForHooks(): Boolean = runCatching {
266:object CertificatePinningClient {
276:fun buildCertificatePinner(): CertificatePinner = CertificatePinner.Builder()
284:fun createPinnedOkHttpClient(context: Context): OkHttpClient {
330:object HardwareKeystoreVault {
342:private fun notifyChange(key: String) {
346:override fun getAll(): MutableMap<String, *> = HashMap(robolectricPrefsStore)
348:override fun getString(key: String?, defValue: String?): String? =
351:override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
357:override fun getInt(key: String?, defValue: Int): Int =
360:override fun getLong(key: String?, defValue: Long): Long =
363:override fun getFloat(key: String?, defValue: Float): Float =
366:override fun getBoolean(key: String?, defValue: Boolean): Boolean =
369:override fun contains(key: String?): Boolean = robolectricPrefsStore.containsKey(key as String)
371:override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
372:override fun putString(key: String?, value: String?): SharedPreferences.Editor {
376:override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
380:override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
384:override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
388:override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
392:override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
396:override fun remove(key: String?): SharedPreferences.Editor {
400:override fun clear(): SharedPreferences.Editor {
406:override fun commit(): Boolean = true
407:override fun apply() = Unit
410:override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
414:override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
445:fun isStrongBoxSupported(context: Context): Boolean = hasStrongBox(context)
447:private fun hasStrongBox(context: Context): Boolean =
451:private fun deriveWrappingAesKey(context: Context, salt: ByteArray): SecretKeySpec {
464:private fun getOrCreatePersistedSoftwareAesKey(context: Context): SecretKey {
510:private fun getOrCreateHardwareAesKey(context: Context): SecretKey? {
553:fun encryptWithHardwareKey(context: Context, plaintext: ByteArray): String {
572:fun decryptWithHardwareKey(context: Context, encodedPayload: String): ByteArray {
576:fun decryptWithKey(key: SecretKey, payload: String): ByteArray {
617:fun openSoftwareAesGcmPreferences(
626:fun hashKeyTag(plainKey: String): String {
633:fun sealValue(keyTag: String, plainValue: String): String {
645:fun unsealValue(keyTag: String, sealed: String): String? {
663:private fun getTypedEnvelope(key: String?): org.json.JSONObject? {
671:override fun getAll(): MutableMap<String, *> {
699:override fun getString(key: String?, defValue: String?): String? {
704:override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
713:override fun getInt(key: String?, defValue: Int): Int {
718:override fun getLong(key: String?, defValue: Long): Long {
723:override fun getFloat(key: String?, defValue: Float): Float {
728:override fun getBoolean(key: String?, defValue: Boolean): Boolean {
733:override fun contains(key: String?): Boolean = getTypedEnvelope(key) != null
735:override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
739:private fun putTyped(key: String?, type: String, value: Any?) {
752:override fun putString(key: String?, value: String?) = apply { putTyped(key, "s", value) }
753:override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
756:override fun putInt(key: String?, value: Int) = apply { putTyped(key, "i", value) }
757:override fun putLong(key: String?, value: Long) = apply { putTyped(key, "l", value) }
758:override fun putFloat(key: String?, value: Float) = apply { putTyped(key, "f", value.toDouble()) }
759:override fun putBoolean(key: String?, value: Boolean) = apply { putTyped(key, "b", value) }
760:override fun remove(key: String?) = apply { if (key != null) pendingPuts[key] = null }
761:override fun clear() = apply { clearAll = true; pendingPuts.clear() }
763:private fun applyPending(sync: Boolean): Boolean {
784:override fun commit(): Boolean = applyPending(sync = true)
785:override fun apply() { applyPending(sync = false) }
788:override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
792:override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
798:fun openEncryptedPreferences(context: Context): SharedPreferences {
804:fun createEncrypted(): SharedPreferences {
857:fun getOrCreateSqlCipherPassphrase(context: Context): ByteArray {
870:fun saveHardwareSessionToken(context: Context, sessionTokenJson: String) {
877:fun readHardwareSessionToken(context: Context): String? {
885:fun clearHardwareSessionToken(context: Context) {
896:class MemoryScrubberLifecycleObserver(
905:fun registerSensitiveChars(buffer: CharArray) {
909:fun registerSensitiveBytes(buffer: ByteArray) {
913:fun scrubAllRegisteredBuffersNow() {
925:override fun onStop(owner: LifecycleOwner) {
946:object StringShield {
957:private external fun unshieldNative(encodedBytes: ByteArray, keyMask: Int): String
959:private fun opaqueTrue(seed: Int): Boolean {
964:fun shield(plain: String, keyMask: Int = 0x5A): ByteArray {
974:fun unshield(encodedBytes: ByteArray, keyMask: Int = 0x5A): String {
982:private fun unshieldJvm(encodedBytes: ByteArray, keyMask: Int): String {
997:fun unshieldToChars(encodedBytes: ByteArray, keyMask: Int = 0x5A): CharArray {
1014:object BaselineProfileOptimization {
1015:fun installAsync(context: Context) {
```

### app/src/main/java/com/example/security/NativeSecurityBridge.kt
```
18:object NativeSecurityBridge {
30:external fun verifyEnvironmentIntegrity(context: Context): Boolean
34:external fun deriveKeyMaterial(): ByteArray
36:fun isEnvironmentIntact(context: Context): Boolean {
48:fun getHardwareDerivedKeyMask(): ByteArray {
```

### app/src/main/java/com/example/security/PreExamSecurityGate.kt
```
24:data class PreExamSanitizationReport(
53:object PreExamSecurityGate {
58:fun sanitizeAndAuditExamEnvironment(context: Context): PreExamSanitizationReport {
128:fun scrubSystemClipboard(context: Context): Boolean = runCatching {
140:private fun isUsbDebuggingActive(context: Context): Boolean = runCatching {
144:private fun isDeveloperOptionsActive(context: Context): Boolean = runCatching {
148:private fun isVpnTunnelActive(context: Context): Boolean = runCatching {
156:private fun detectConnectedBluetoothAudioOutputs(context: Context): List<String> = runCatching {
```

### app/src/main/java/com/example/security/QrAttendanceClient.kt
```
13:object QrAttendanceClient {
16:data class MarkOutcome(
22:suspend fun mark(
```

### app/src/main/java/com/example/security/RaspAndRootShieldManager.kt
```
27:object RaspAndRootShieldManager : ThreatListener.ThreatDetected {
39:enum class RaspInitState { NOT_INITIALIZED, INITIALIZED, FAILED }
61:fun clearForTestsIfAny() {
71:fun isRaspProtectionActive(): Boolean =
75:fun isFailSecure(): Boolean = !isRaspProtectionActive()
77:fun initializeShield(context: Context, expectedCertBase64Hash: String) {
148:private fun markRaspInitialized() {
154:private fun markRaspInitFailed(reason: String) {
161:override fun onRootDetected() {
165:override fun onDebuggerDetected() {
169:override fun onEmulatorDetected() {
173:override fun onTamperDetected() {
177:override fun onUntrustedInstallationSourceDetected() {
185:fun isOfficialDirectApkSigned(context: Context?, expectedCertSha256: String): Boolean {
193:override fun onHookDetected() {
197:override fun onDeviceBindingDetected() {
201:override fun onObfuscationIssuesDetected() {
205:override fun onMalwareDetected(apps: MutableList<SuspiciousAppInfo>?) {
209:override fun onScreenshotDetected() {
213:override fun onScreenRecordingDetected() {
217:fun onMultiInstanceDetected() {
```

### app/src/main/java/com/example/security/Rfc6238TotpValidator.kt
```
19:object Rfc6238TotpValidator {
25:enum class MacAlgorithm(val macName: String) {
47:fun isKnownPlaceholderSecret(secret: String): Boolean =
49:private data class LockoutState(val failures: Int, val lockedUntilMs: Long)
55:fun generateBase32Secret(byteLength: Int = 20): String {
76:fun verifyCode(
154:fun generateCurrentCode(
169:private fun generateHotp(secret: ByteArray, counter: Long, digits: Int, algorithm: MacAlgorithm): String {
185:private fun sha256Hex(data: ByteArray): String {
191:fun clearReplayCacheForTests(context: Context? = null) {
207:private fun pruneExpiredReplay(cutoffEpochMs: Long) {
215:private fun serializeReplay(map: Map<String, Long>): String =
218:private fun parseReplay(raw: String?): Map<String, Long> {
231:private fun replayPrefs(context: Context): android.content.SharedPreferences =
235:private fun loadPersistedReplay(context: Context): Map<String, Long> = runCatching {
240:private fun savePersistedReplay(context: Context) {
248:private fun loadPersistedLockout(context: Context): Map<String, LockoutState> = runCatching {
262:private fun savePersistedLockout(context: Context) {
273:private fun decodeBase32(input: String): ByteArray {
```

### app/src/main/java/com/example/security/SecureWindowController.kt
```
12:object SecureWindowController {
13:enum class ScreenCapturePolicy { LOCKED_SENSITIVE, UNLOCKED_NORMAL }
15:fun applyPolicy(
```

### app/src/main/java/com/example/security/SessionFingerprintManager.kt
```
28:data class BoundSessionEnvelope(
40:object SessionFingerprintManager {
69:fun computeDeviceHardwareFingerprint(context: Context): String {
90:fun captureCurrentDeviceFingerprint(context: Context): String =
97:fun issueBoundSessionEnvelope(
137:fun verifySessionEnvelope(
203:fun revokeSession(nonceOrUid: String) = revokeSessionInternal(context = null, nonceOrUid = nonceOrUid)
206:fun revokeSession(context: Context, nonceOrUid: String) = revokeSessionInternal(context, nonceOrUid)
209:private fun revokeSessionInternal(context: Context?, nonceOrUid: String) {
216:fun clearReplayCacheForTests(context: Context? = null) {
236:private fun rememberContext(context: Context) {
247:private fun loadPersistentStateLocked(appCtx: Context) {
256:private fun persistConsumedNoncesLocked() {
266:private fun persistRevokedTokensLocked() {
277:private fun consumeNonce(nonce: String, nowEpochMs: Long): Boolean {
288:private fun pruneConsumedNoncesLocked(nowEpochMs: Long) {
296:private fun serializeMap(map: Map<String, Long>): String =
299:private fun parseMap(raw: String?): Map<String, Long> {
312:private fun getOrCreateSigningKey(context: Context): SecretKey {
352:fun computeEnvelopeHmac(
```

### app/src/main/java/com/example/security/StudentRegistrationNumberClient.kt
```
12:object StudentRegistrationNumberClient {
15:suspend fun allocate(context: Context): String {
```

### app/src/main/java/com/example/security/TinkMaterialVault.kt
```
27:object TinkMaterialVault {
46:private fun isRobolectric(): Boolean =
49:private fun getEngine(context: Context): StreamingAead {
90:fun getOrCreateAead(context: Context? = null): Aead {
151:fun encryptBytes(
162:fun decryptBytes(
170:fun encryptMaterialToDisk(
182:fun openDecryptedMaterialStream(
191:fun encryptBytesToVaultFile(
202:fun decryptVaultFileToBytes(
215:class TinkVaultUnavailableException(
```

### app/src/main/java/com/example/ui/auth/NeonWaveLoginScreen.kt
```
44:private tailrec fun Context.findActivity(): Activity? = when (this) {
51:fun NeonWaveLoginScreen(
729:fun TotpMfaChallengeDialog(
```

### app/src/main/java/com/example/ui/designsystem/DesignTokens.kt
```
36:data class RolePalette(
47:object WciColors {
273:fun paletteForRole(role: PortalRole): RolePalette = when (role) {
280:fun paletteForKey(roleKey: String): RolePalette =
283:fun paletteForRoute(routeId: String, fallbackRole: PortalRole): RolePalette = when (routeId) {
294:object WciRadius {
303:object WciSpacing {
313:object WciMotion {
317:fun <T> bouncySpring() = spring<T>(
322:fun <T> snappySpring() = spring<T>(
327:fun <T> gentleSpring() = spring<T>(
332:fun <T> fastTween(durationMs: Int = 220) = tween<T>(
349:fun <T> List<T>.toStableImmutableList(): kotlinx.collections.immutable.ImmutableList<T> =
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
919:fun formatInrPaise(amountPaise: Long): String {
927:fun MoneyTicker(
960:fun SparklineCanvas(
1008:fun DonutProgressRing(
1072:fun HoldToConfirmButton(
1137:fun wciOutlinedTextFieldColors(
1155:fun EmptyStateCard(
1217:fun QrMatrixBadge(
```

### app/src/main/java/com/example/ui/modules/AcademicsAndFinanceModules.kt
```
46:fun CoursesAndBatchesModuleScreen(
326:fun AttendanceModuleScreen(
1038:fun runCampusGeofenceVerification() {
1355:fun FinanceAndPayrollModuleScreen(
```

### app/src/main/java/com/example/ui/modules/DashboardAndPeopleModules.kt
```
55:private fun isStrongProvisioningPassword(value: String): Boolean {
65:private fun encodePhotoUriToCompactDataUri(context: Context, uri: Uri): String {
89:private fun resolveAttachedDocumentMeta(context: Context, uri: Uri): String {
107:fun StudentAvatarThumbnail(
168:fun AdminDashboardModule(
1160:fun StudentsModuleScreen(
1476:private fun EnrollStudentDialog(
1748:private fun Student360DetailDialog(
1956:fun AdmissionsCrmModuleScreen(
2113:fun StaffAndGuardiansModuleScreen(
```

### app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt
```
70:private object NoOpExamTextToolbar : TextToolbar {
72:override fun showMenu(
81:override fun hide() = Unit
84:private data class DraftCustomMcq(
93:private fun parseCustomExamQuestions(questionsJson: String, courseName: String): List<ExamQuestionItem> {
97:private enum class ExamWindowStatus { UPCOMING, LIVE, ENDED, UNSCHEDULED }
99:private data class ExamScheduleEvaluation(
106:private fun evaluateExamScheduleWindow(
144:private fun hasStudentAlreadyAttemptedExam(
166:fun ExamsMaterialsCertificatesModuleScreen(
2733:fun InboxAndLiveClassesModuleScreen(
3066:fun AiHubModuleScreen(
3314:private fun IstExamLiveCountdown(
```

### app/src/main/java/com/example/ui/modules/ReportsInventorySupportSecuritySettingsModules.kt
```
46:fun ReportsInventorySupportModuleScreen(
361:fun SecurityBackupSettingsModuleScreen(
```

### app/src/main/java/com/example/ui/portal/PortalShellScreen.kt
```
53:data class ModuleDestination(
63:object PortalModuleDestination {
127:fun allowedDrawerDestinationsForRole(role: PortalRole): List<ModuleDestination> {
225:private fun bottomTabsForRole(role: PortalRole): List<ModuleDestination> = when (role) {
257:fun PortalShellScreen(
309:private fun PortalShellBody(
1126:private fun WciTopBar(
1320:private fun WciNavigationRail(
1383:private fun WciBottomBar(
```

### app/src/main/java/com/example/ui/security/RequireAccess.kt
```
15:object RequireAccessPolicy {
17:fun evaluateAccess(
56:fun RequireAccess(
```

### app/src/main/java/com/example/ui/theme/Theme.kt
```
112:fun WaqarInstituteTheme(
168:fun MyApplicationTheme(
```

### app/src/main/java/com/example/util/DocumentExportHelper.kt
```
26:object DocumentExportHelper {
28:fun exportAndShareFeeReceiptPdf(
101:fun exportAndShareCertificatePdf(
143:fun exportAndShareOfficialAutoFilledCertificatePdf(
162:private fun exportOfficialTemplatePdf(
258:fun exportAndShareMarkSheetPdf(
322:fun exportAndSharePayslipPdf(
367:private fun sanitizeCsvField(raw: String, quoteAlways: Boolean = false): String {
386:fun exportAndShareStudentsCsv(context: Context, students: List<StudentRecord>) {
412:fun exportAndShareTextOrJson(
431:fun exportAndShareTranscriptPdf(
472:private fun drawHeader(canvas: Canvas, instituteName: String, subtitle: String) {        val bannerPaint = Paint().apply { color = Color.rgb(16, 20, 48) }
488:private fun drawFooter(canvas: Canvas, footerText: String) {
497:private fun saveAndShareFile(
```

### app/src/main/java/com/example/viewmodel/InstituteViewModel.kt
```
49:enum class ProvisioningStatus {
57:data class InstituteUiState(
106:class InstituteViewModel(
115:private fun isStrongProvisioningPassword(value: String): Boolean {
125:private fun safeInrToPaise(inr: Long): Long = inr.coerceIn(0L, MAX_INR_INPUT) * 100L
188:private fun computeAuthLockoutDurationMs(failures: Int): Long {
280:private fun currentActorUid(): String? =
283:private fun ensureActiveSessionOrSignOut(): Boolean {
314:private fun verifySealedSessionEnvelope(context: Context): Boolean {
366:private fun requireAdminRole(actionLabel: String): Boolean {
374:fun updateStudentPagingSearch(query: String) {
378:fun refreshRaspSecurityAudit(context: Context) {
387:private fun normKey(raw: String): String = TeacherScopeMatcher.normKey(raw)
389:private fun slugKey(raw: String): String = TeacherScopeMatcher.slugKey(raw)
400:private fun recomputeRoleScopedData() {
467:fun matchesStudent(student: StudentRecord): Boolean {
726:fun authenticateWithPortalCredentials(
891:fun refreshAdminConfiguredState() {
901:fun dismissFirstRunAdminSetup() {
905:fun completeFirstRunAdminSetup(
982:fun updateAdminCredentials(
1025:fun rotateAdminPortalCredentials(
1083:fun provisionRoleCredential(
1157:fun provisionStudentsFromCsv(
1188:fun deleteRoleCredential(username: String) {
1200:fun onAuthenticatedUser(
1329:private fun cancelRealtimeStreams() {
1335:private fun startRealtimeStreamsIfNeeded(uid: String) {
1559:fun postMessage(msg: String?) {
1563:fun switchPortalRole(role: PortalRole) {
1588:private suspend fun hydrateMfaGateForProfile(profile: UserProfile): Boolean {
1619:fun verifyTotpMfa(code: String): Boolean {
1659:fun toggleMfaEnrollment(enabled: Boolean) {
1680:fun unlockBiometricGate() {
1684:fun lockBiometricGate() {
1688:fun revokeSession(session: DeviceSession) {
1698:fun signOut(reasonMessage: String? = null) {
1799:fun addOrUpdateStudent(
2019:fun deleteStudent(student: StudentRecord) {
2037:fun linkStudentAadhaar(studentId: String, rawAadhaar: String): Boolean {
2085:fun saveEnquiry(
2126:fun convertEnquiryToStudent(enquiry: AdmissionEnquiry, totalFeeInr: Long, batchName: String) {
2155:fun saveCourse(
2190:fun saveBatch(
2241:fun assignBatchAdminTeacher(batch: BatchRecord, teacherName: String) {
2276:fun assignBatchAdminTeacher(batchId: String, teacher: StaffMember) {
2307:fun getStudentCountForBatch(
2318:fun markBatchAttendanceInBulk(
2365:fun markAttendance(
2431:fun markQrAttendanceViaServer(
2454:fun syncOfflineAttendanceQueue() {
2489:fun createFeeInvoiceAndReceipt(
2548:fun updateFeeInvoice(
2587:fun recordVerifiedPendingUpiTransaction(record: UpiTransactionRecord) {
2602:fun adminApproveUpiTransaction(
2768:fun adminRejectUpiTransaction(txn: UpiTransactionRecord, reason: String = "UTR not found in bank statement") {
2807:fun adminReconcileMerchantAlertText(rawAlertText: String) {
2832:fun configureStudentAutoEmiAndMonthlyFee(
2927:fun triggerMonthlyEmiDeductionNotice(ledger: StudentFeesLedgerRecord) {
2966:fun addLedgerEntry(
3008:fun createExam(
3096:fun recordExamResult(
3159:fun saveStudyMaterial(
3197:fun issueCertificate(
3279:fun saveStaffMember(
3413:fun runStaffPayroll(
3450:fun saveGuardianLink(
3545:fun publishAnnouncement(
3575:fun scheduleLiveClass(
3612:fun askAiAssistant(featureType: String, promptText: String) {
3659:fun analyzeImageWithAi(bitmap: Bitmap, question: String) {
3697:fun saveInventoryAsset(
3729:fun submitSupportTicket(
3761:fun resolveTicket(ticket: SupportTicket, resolutionNotes: String) {
3776:fun createCloudBackupSnapshot(title: String): String {
3814:fun exportEncryptedWciBackup(context: Context, passphrase: String) {
3895:fun restoreEncryptedWciBackup(encryptedBytes: ByteArray, passphrase: String) {
3993:fun setDarkTheme(dark: Boolean) = viewModelScope.launch { prefsManager.setDarkTheme(dark) }
3994:fun setLanguage(lang: String) = viewModelScope.launch {
3998:fun setUiTierOverride(tier: String) = viewModelScope.launch { prefsManager.setUiTierOverride(tier) }
3999:fun setReduceMotion(reduce: Boolean) = viewModelScope.launch { prefsManager.setReduceMotion(reduce) }
4000:fun setBiometricLockEnabled(enabled: Boolean) = viewModelScope.launch { prefsManager.setBiometricLock(enabled) }
4001:fun setFlagSecureEnabled(enabled: Boolean) = viewModelScope.launch { prefsManager.setFlagSecure(enabled) }
4003:fun saveInstituteBranding(
4033:fun recordAudit(
4074:fun reportSecurityIncidentAndNotifyAdmin(
4100:fun suspendStudentAccountForSecurityViolation(targetId: String) {
4133:private fun todayIso(): String =
4136:class Factory(private val context: Context) : ViewModelProvider.Factory {
4138:override fun <T : ViewModel> create(modelClass: Class<T>): T {
4151:internal object TeacherScopeMatcher {
4152:fun normKey(raw: String): String =
4155:fun slugKey(raw: String): String =
4158:fun filterBatchesForTeacher(
4178:fun filterStudentsForTeacher(
```

### app/src/main/java/com/waqar/institute/academic/AcademicProSuiteEngine.kt
```
33:object AcademicProSuiteEngine {
41:data class ParsedStudentQr(
50:sealed class DualFactorAttendanceResult {
51:data class Verified(
57:data class Rejected(val reason: String) : DualFactorAttendanceResult()
60:fun generateSignedStudentQrPayload(student: StudentRecord): String {
70:fun parseAndVerifyStudentQrPayload(rawQr: String): ParsedStudentQr? {
97:fun verifyQrAndFaceDualFactorAttendance(
151:suspend fun verifyDualQrAndFaceBiometric(
176:enum class LabPcStatus(val label: String) {
182:data class LabWorkstation(
195:data class SyllabusTopicMilestone(
213:fun resetDefaultLabAndSyllabusIfEmpty() {
255:fun getAllWorkstations(): List<LabWorkstation> {
260:fun assignStudentToWorkstation(
288:fun setWorkstationMaintenanceStatus(
326:fun getSyllabusTopics(courseFilter: String = ""): List<SyllabusTopicMilestone> {
333:fun toggleSyllabusTopicCompletion(
350:fun addCustomSyllabusTopic(
369:fun computeCourseCompletionPercent(courseName: String): Int {
380:data class GeneratedPdfArtifact(
394:data class LabSeatAllocation(
403:fun autoAllotExamLabPcSeats(
430:fun generateStudentIdCardPdf(
536:fun generateExamAdmitCardPdf(
665:private fun ensureValidPdfOnDisk(
692:private fun drawDeterministicQrMatrixOnCanvas(
714:data class TypingPassage(
722:data class TypingTestEvaluation(
760:fun evaluateTypingPerformance(
```

### app/src/main/java/com/waqar/institute/academic/AcademicProSuiteScreen.kt
```
88:fun AcademicProSuiteScreen(
197:private fun QrAndFaceDualScannerTab(
388:private fun LabPcAllotmentAndSyllabusTab(
623:private fun PdfIdAndAdmitCardStudioTab(
875:private fun TypingSpeedArenaTab(
1037:private fun MetricPill(label: String, value: String, color: Color) {
1051:private fun BrahmastraProPlusAndBiometricTab(
1119:private fun SecurityRuleBadge(title: String, detail: String, passed: Boolean?) {
```

### app/src/main/java/com/waqar/institute/admin/AdminPdfQuestionBankService.kt
```
31:object AdminPdfQuestionBankService {
33:data class NormalizedQuestionSchema(
43:data class NormalizedFirestoreExamSchema(
67:fun toFirestoreDocumentMap(): Map<String, Any> = linkedMapOf(
88:fun toExamRecord(): ExamRecord = ExamRecord(
110:suspend fun parseUploadedPdfToFirestoreSchema(
157:fun parsePdfBytesToFirestoreSchema(
210:fun transformQuestionsToFirestoreSchema(
305:suspend fun parseAndPublishPdfQuestionBankToFirestore(
339:private fun currentDateIso(): String {
```

### app/src/main/java/com/waqar/institute/admin/BulkStudentCsvProvisioner.kt
```
20:data class BulkProvisionResult(
27:fun summaryMessage(): String =
44:object BulkStudentCsvProvisioner {
55:suspend fun provision(
80:fun cell(row: List<String>, column: String): String {
97:suspend fun commitBatch() {
206:private fun sanitize(raw: String, maxLength: Int): String =
210:internal fun validateProvisioningAuthorization(adminAuthorized: Boolean, actorUid: String) {
219:internal suspend fun allocateUniqueUsername(
241:internal class CsvRowReader(
249:private fun readRaw(): Int {
263:private fun read(): Int {
272:private fun peek(): Int {
277:fun nextRow(): List<String>? {
```

### app/src/main/java/com/waqar/institute/ai/AiRateLimiterManager.kt
```
47:object AiRateLimiterManager {
79:private data class StudentQuotaState(
86:private data class StudentLockState(
127:sealed class GuardrailCheckResult {
128:data object Allowed : GuardrailCheckResult()
129:data class RateLimited(val waitSeconds: Long, val message: String) : GuardrailCheckResult()
130:data class BlockedByAcademicGuardrail(val message: String) : GuardrailCheckResult()
131:data class SecurityWarningStrikeOne(val message: String) : GuardrailCheckResult()
132:data class LockedOut24Hours(val remainingMinutes: Long, val message: String) : GuardrailCheckResult()
135:fun attachContext(context: Context) {
141:private fun resolveContext(context: Context? = null): Context? {
152:private fun monotonicNowMs(overrideElapsedMs: Long?): Long {
157:private fun epochNowMs(overrideEpochMs: Long?): Long = overrideEpochMs ?: System.currentTimeMillis()
159:private fun normalizePromptForInspection(raw: String): String {
164:fun isSecurityAttackPrompt(promptText: String): Boolean {
170:fun isCasualChitChatOrOffTopic(promptText: String): Boolean {
177:private fun loadLockState(userKey: String, context: Context?): StudentLockState {
194:private fun persistLockState(userKey: String, state: StudentLockState, context: Context?) {
206:private fun loadQuotaState(userKey: String, context: Context?): StudentQuotaState {
223:private fun persistQuotaState(userKey: String, state: StudentQuotaState, context: Context?) {
242:fun evaluatePreCacheGuardrails(
314:fun recordSecurityViolationStrike(
371:fun mirrorServerSecurityLock(
402:fun checkAndConsumeLiveQuota(
464:fun evaluateRequest(
478:fun tryConsumeLastResortGeminiQuota(nowElapsedMs: Long? = null): Boolean {
505:suspend fun unlockStudentAiTutorByAdmin(
558:suspend fun syncServerLockState(context: Context?, studentUid: String, role: PortalRole) {
577:private fun dispatchSecurityAlertAsync(
606:fun recordTokensConsumed(userId: String, role: PortalRole, tokens: Int) {
612:fun getRemainingDailyLiveQueries(userId: String, role: PortalRole, context: Context? = null): Int {
626:fun getRemainingHourlyQueries(userId: String, role: PortalRole): Int =
629:fun buildInstituteGuardrailSystemPrompt(role: String, languageCode: String, featureType: String): String {
644:internal fun resetAllForTests(context: Context? = null) {
```

### app/src/main/java/com/waqar/institute/biometric/AdminFaceConversionAndGateManager.kt
```
100:object AdminFaceConversionAndGateManager {
111:data class AuthorizedAdminFaceProfile(
123:sealed class AdminFaceMatchOutcome {
124:data class Matched(
130:data class Mismatch(
135:data class Error(
145:fun isAdminVerifiedForCurrentSession(adminKey: String): Boolean {
152:fun recordSuccessfulAdminVerification(adminKey: String) {
157:fun clearAdminLoginSessionVerification() {
165:fun generateSecureOneTimeAdminPassword(): String {
194:fun isStrongAdminPassword(password: String): Boolean {
208:fun loadBundledMasterAdminBitmap(context: Context): Bitmap? = null
215:private suspend fun requireAdminAuthority(context: Context) {
235:fun encodeBitmapToCompactDataUri(bitmap: Bitmap, maxDimensionPx: Int = 320, quality: Int = 78): String {
257:fun extractDeterministic128DVisualSignature(bitmap: Bitmap): FloatArray {
321:private fun l2NormalizeVector(vec: FloatArray): FloatArray {
339:suspend fun extractAdminBiometricVectorsFromBitmap(
383:suspend fun enrollAdminFaceBitmapToVault(
416:suspend fun ensureMasterAdminPhotoEnrolled(context: Context): AuthorizedAdminFaceProfile? =
427:private suspend fun syncAdminFaceProfileToFirestore(
458:suspend fun fetchAllAuthorizedAdminFaces(context: Context): List<AuthorizedAdminFaceProfile> =
529:suspend fun enrollConvertedAdminToFirebase(
611:suspend fun provisionBranchAdminCredentialsOnly(
673:suspend fun verifyLiveBitmapAgainstAdminVault(
726:suspend fun verifyLiveFaceObjectAgainstAdminVault(
768:private fun saveAdminProfileToLocalVault(context: Context, profile: AuthorizedAdminFaceProfile) {
796:private fun loadLocalAdminVault(context: Context): List<AuthorizedAdminFaceProfile> {
840:fun AdminBiometricGateOverlay(
857:fun AdminConversionModuleScreen(
```

### app/src/main/java/com/waqar/institute/biometric/BiometricScreenSpoofDetector.kt
```
15:object BiometricScreenSpoofDetector {
19:data class SpoofAuditResult(
27:fun isMobileFaceNetAssetBundled(context: Context?): Boolean {
35:fun analyzeFrameForScreenOrPrintSpoof(
```

### app/src/main/java/com/waqar/institute/biometric/FaceBiometricVerificationEngine.kt
```
38:object FaceBiometricVerificationEngine {
52:sealed class BiometricMatchResult {
53:data class Verified(
61:data class SpoofOrLivenessFailed(val reason: String) : BiometricMatchResult()
63:data class Mismatch(val cosineSimilarity: Float, val message: String) : BiometricMatchResult()
65:data class Error(val errorMessage: String) : BiometricMatchResult()
68:sealed class EnrollmentLookupResult {
69:data class Found(val embedding: FloatArray, val sourceKey: String) : EnrollmentLookupResult()
70:object Missing : EnrollmentLookupResult()
71:data class Corrupted(val reason: String) : EnrollmentLookupResult()
72:data class Unavailable(val reason: String) : EnrollmentLookupResult()
84:private external fun nativeComputeCosineSimilarity(liveVec: FloatArray, enrolledVec: FloatArray): Float
87:private external fun nativeNormalizeEmbedding(rawVec: FloatArray): FloatArray
92:fun computeCosineSimilaritySafe(vecA: FloatArray, vecB: FloatArray): Float {
117:private fun openSecureVaultPrefs(context: android.content.Context): android.content.SharedPreferences? {
129:suspend fun enrollTeacherProfilePhoto(
228:fun getEnrolledTeacherPhotoUri(
267:fun getLocalEnrolledEmbedding(
313:suspend fun verifyTeacherWithEnrolledProfilePhoto(
323:fun isInvalidTeacherUid(teacherUid: String): Boolean {
328:fun isValidEmbeddingVector(vec: FloatArray): Boolean {
338:private fun buildCandidateKeys(teacherUid: String, teacherName: String): List<String> {
352:fun decodeDataUriToBitmap(dataUri: String): Bitmap? {
371:fun hasMinimumCoreLandmarks(face: Face): Boolean {
379:suspend fun resolveEnrolledEmbeddingResult(
499:fun evaluateLiveVectorAgainstEnrollment(
549:suspend fun verifyTeacherLiveFace(
650:suspend fun verifyTeacherLiveFaceWithFaceObject(
693:suspend fun enrollTeacherFirstTimeLiveBlinkEmbedding(
790:suspend fun enrollOrVerifyTeacherLiveBlinkWithFaceObject(
853:fun isNeuralModelAssetAvailable(context: android.content.Context?): Boolean {
862:private fun loadModelMappedBuffer(context: android.content.Context): MappedByteBuffer? {
872:private fun getOrCreateNeuralInterpreter(context: android.content.Context?): Interpreter? {
892:fun extractNeuralMobileFaceNetEmbedding(
930:fun loadStudentBitmapFromUri(context: android.content.Context, photoUri: String): Bitmap? {
947:suspend fun extractEmbeddingFromBitmapSuspend(
965:fun alignAndCropFace112x112(source: Bitmap, face: Face): Bitmap {
1010:fun extractUnified128DFaceIdentityEmbedding(sourceBitmap: Bitmap, face: Face): FloatArray {
1124:fun extract128DFacialEmbedding(face: Face, context: android.content.Context? = null): FloatArray {
```

### app/src/main/java/com/waqar/institute/biometric/FaceLivenessManager.kt
```
30:object FaceLivenessManager {
40:fun nextRandomizedHeadTurnDirection(): String =
43:data class FrameTelemetry(
54:sealed class LivenessSequenceVerdict {
55:data class Passed(
65:data class Failed(
87:suspend fun evaluateBitmapFrameSeries(
165:fun evaluateFrameTelemetrySeries(
293:fun extract128DEmbeddingFromMlKitFace(face: Face, imageWidth: Int, imageHeight: Int): FloatArray {
327:fun l2Normalize(vec: FloatArray): FloatArray {
```

### app/src/main/java/com/waqar/institute/biometric/HardwareBiometricAttestor.kt
```
21:object HardwareBiometricAttestor {
25:enum class LivenessChallenge(val label: String, val instruction: String) {
32:data class FrontCameraHardwareStatus(
38:data class BiometricAttestationReceipt(
48:fun nextRandomChallenge(): LivenessChallenge {
57:fun verifyPhysicalFrontCameraPresent(context: Context): FrontCameraHardwareStatus {
109:fun evaluateChallengeSatisfied(
139:fun evaluateChallengeSatisfied(
149:fun verifyFrameAgainstScreenSpoof(
158:fun issueKeystoreAttestedPassReceipt(
217:data class BiometricActionSignature(
226:private fun getOrCreateBiometricActionSignatureObject(): java.security.Signature? {
270:fun signPayloadWithFallbackKeystore(
328:fun signCriticalAdminActionWithCryptoObject(
366:object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
367:override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
391:override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
433:object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
434:override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
458:override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
```

### app/src/main/java/com/waqar/institute/biometric/MultiStageBiometricCoordinator.kt
```
19:object MultiStageBiometricCoordinator {
33:sealed class TeacherMultiAngleLivenessResult {
34:data class Verified(
41:data class Rejected(val reason: String) : TeacherMultiAngleLivenessResult()
50:fun evaluateTeacherBlinkAndHeadTurnLiveness(
99:sealed class ExamProctoringVerdict {
100:data class VerifiedPresence(
105:data class CandidateMissing(
111:data class MultipleFacesDetected(
118:data class IdentityMismatch(
125:data class VerificationRejected(
138:fun auditExamProctoringFrame(
185:fun getExamProctoringStrikeCount(studentId: String): Int =
192:enum class CriticalAdminAction(val label: String) {
199:fun isAdminStepUpVerifiedWithinWindow(
206:fun recordAdminStepUpFaceVerification(
216:suspend fun verifyAdminStepUpWithLiveBitmap(
230:fun clearStateForTests() {
239:suspend fun detectFaceCountAndEmbedding(bitmap: Bitmap): Pair<Int, FloatArray?> =
```

### app/src/main/java/com/waqar/institute/biometric/TeacherAttendanceSyncManager.kt
```
29:object TeacherAttendanceSyncManager {
33:private fun currentIsoDate(): String =
36:private fun currentReadableTime(): String =
39:sealed class TeacherAttendanceSyncResult {
40:data class Synced(val docId: String) : TeacherAttendanceSyncResult()
41:data class QueuedOffline(val docId: String, val reason: String) : TeacherAttendanceSyncResult()
42:data class Failed(val reason: String) : TeacherAttendanceSyncResult()
45:private suspend fun loadVerifiedSessionProfile(context: Context, allowCache: Boolean = false): UserProfile? {
70:suspend fun markTeacherPresentOnBiometricPass(
201:suspend fun evaluateDailyCutoffAndAutoMarkAbsent(
```

### app/src/main/java/com/waqar/institute/biometric/TeacherBiometricGateManager.kt
```
98:object TeacherBiometricGateManager {
107:private fun readVerifiedTimestampMs(context: Context, cleanId: String): Long {
125:private fun normalizeTeacherGateId(teacherUid: String): String? {
134:fun isTeacherVerifiedForCurrentLogin(teacherUid: String): Boolean {
139:fun recordSuccessfulLoginVerification(context: Context, teacherUid: String, cosineScore: Float) {
145:fun clearLoginVerificationOnAuthChange(teacherUid: String? = null) {
153:fun isTeacherVerifiedWithin24Hours(context: Context, teacherUid: String): Boolean {
161:fun getRemainingGateValidityMinutes(context: Context, teacherUid: String): Long {
169:fun recordSuccessful24HourVerification(context: Context, teacherUid: String, cosineScore: Float) {
197:enum class BiometricScanState {
229:fun TeacherBiometricGateOverlay(
933:internal fun ScannerOverlay(
1130:internal fun CameraCircle(
1184:internal fun GradientBackground(content: @Composable BoxScope.() -> Unit) {
1211:private fun DrawScope.glow(color: Color, center: Offset, radius: Float) {
1224:internal fun processLiveFrame(
```

### app/src/main/java/com/waqar/institute/biometric/TeacherGpsGeofenceVerifier.kt
```
35:object TeacherGpsGeofenceVerifier {
62:sealed class GeofenceVerificationResult {
63:data class InsidePremises(
69:data class OutsidePremises(
76:data class MockLocationRejected(
82:data class LocationUnavailable(
92:fun isMockLocation(location: Location): Boolean {
107:fun calculateDistanceFromInstituteMeters(
126:fun evaluateLocation(location: Location?): GeofenceVerificationResult {
206:fun hasFineOrCoarseLocationPermission(context: Context): Boolean {
223:suspend fun verifyTeacherLocationBeforeBiometric(
```

### app/src/main/java/com/waqar/institute/cache/PortalStateCacheManager.kt
```
30:data class PortalDashboardSnapshot(
40:object PortalStateCacheManager {
44:private data class VerifiedSession(val uid: String, val role: PortalRole)
64:fun bindVerifiedSession(profile: UserProfile?, role: PortalRole) {
80:private fun isBound(uid: String, role: PortalRole): Boolean {
87:private fun sessionKey(uid: String, role: PortalRole): String = "${uid.trim()}|${role.key}"
89:fun getSnapshotForRole(uid: String, role: PortalRole): PortalDashboardSnapshot {
97:fun updateRoleSnapshot(
136:fun cacheScopedData(
152:fun getCachedStudents(uid: String, role: PortalRole): List<StudentRecord>? =
154:fun getCachedBatches(uid: String, role: PortalRole): List<BatchRecord>? =
156:fun getCachedCourses(uid: String, role: PortalRole): List<CourseRecord>? =
158:fun getCachedFees(uid: String, role: PortalRole): List<FeeInvoice>? =
164:fun clearCache() {
```

### app/src/main/java/com/waqar/institute/certificate/CertificateGeneratorViewModel.kt
```
55:data class AutoFilledCertificateModel(
90:class CertificateGeneratorViewModel : ViewModel() {
95:fun buildAutoFilledCertificate(
271:fun WaqarOfficialDynamicCertificateCard(
```

### app/src/main/java/com/waqar/institute/certificate/CertificateQrGenerator.kt
```
21:object CertificateQrGenerator {
29:fun buildVerificationUrl(
64:fun buildCompactScannableUrl(
84:fun generateScannableQrBitmap(
117:fun generateScannableQrMatrix(content: String): Array<BooleanArray> {
125:fun computeCanonicalVerificationHash(
145:private fun sha256ShortHex(input: String): String {
154:private data class QrVersionSpec(
188:private fun encodeIso18004QrMatrix(text: String): Array<BooleanArray> {
209:private fun buildDataCodewords(payload: ByteArray, spec: QrVersionSpec): IntArray {
211:fun appendBits(value: Int, numBits: Int) {
251:private fun interleaveWithReedSolomon(dataCodewords: IntArray, spec: QrVersionSpec): IntArray {
308:private fun gfMul(a: Int, b: Int): Int {
313:private fun buildGeneratorPolynomial(degree: Int): IntArray {
327:private fun computeReedSolomonEc(data: IntArray, ecLen: Int): IntArray {
343:private fun constructAndMaskModuleMatrix(codewords: IntArray, spec: QrVersionSpec): Array<BooleanArray> {
348:fun setFunctionModule(r: Int, c: Int, dark: Boolean) {
355:fun drawFinderPattern(topRow: Int, leftCol: Int) {
458:private fun drawFormatBits(modules: Array<BooleanArray>, dim: Int, eclBits: Int, maskPattern: Int) {
466:fun bitAt(idx: Int): Boolean = ((bits ushr idx) and 1) != 0
```

### app/src/main/java/com/waqar/institute/communication/WhatsAppInstituteAlertHelper.kt
```
10:object WhatsAppInstituteAlertHelper {
15:fun sendWhatsAppMessage(context: Context, rawPhone: String, message: String): Boolean {
32:fun sendExamResultAlert(
47:fun sendFeeOrAutoEmiAlert(
59:fun sendAbsentAlert(
```

### app/src/main/java/com/waqar/institute/consensus/ZkpAndCrdtConsensusEngine.kt
```
16:object ZkpAndCrdtConsensusEngine {
30:data class SchnorrZkProof(
41:fun generateSchnorrZeroKnowledgeProof(secretWitness: String, contextChallenge: String): SchnorrZkProof {
70:fun verifySchnorrZeroKnowledgeProof(proof: SchnorrZkProof, contextChallenge: String): Boolean = runCatching {
96:fun incrementVectorClock(nodeDeviceId: String): Map<String, Long> {
101:fun mergeVectorClocks(local: Map<String, Long>, remote: Map<String, Long>): Map<String, Long> {
```

### app/src/main/java/com/waqar/institute/data/network/CertificatePinningClient.kt
```
24:object CertificatePinningClient {
47:fun buildCertificatePinner(): CertificatePinner =
54:fun validateDynamicEndpointUrl(url: String): Boolean {
67:fun computeSpkiSha256Pin(certificate: X509Certificate): String {
73:fun createPinnedOkHttpClient(context: Context): OkHttpClient {
91:private class SpkiPeerVerificationInterceptor : Interceptor {
92:override fun intercept(chain: Interceptor.Chain): Response {
```

### app/src/main/java/com/waqar/institute/data/repository/OfflineFirstRepository.kt
```
31:class OfflineFirstRepository(
43:fun observeQueuedOfflineAttendance(): Flow<List<QueuedAttendanceEntity>> =
46:fun observeCachedTimetableSlots(): Flow<List<CachedTimetableSlotEntity>> =
49:fun pagedCachedStudents(searchQuery: String, pageSize: Int = 40): Flow<PagingData<CachedStudentEntity>> {
65:fun computeIdempotencyId(prefix: String, vararg parts: String): String {
72:suspend fun cacheStudentsLocally(students: List<StudentRecord>) = withContext(ioDispatcher) {
97:suspend fun cacheTimetableSlotsLocally(batches: List<BatchRecord>) = withContext(ioDispatcher) {
120:suspend fun recordIdempotentAttendance(
185:suspend fun flushUnsyncedOfflineQueue(): Int = withContext(ioDispatcher) {
```

### app/src/main/java/com/waqar/institute/data/sync/IdempotentSyncManager.kt
```
18:data class IdempotentMutationOperation(
36:object IdempotentSyncManager {
44:fun generateIdempotencyToken(
58:fun canonicalPayloadDigest(payload: Map<String, Any?>): String {
67:fun enqueueIdempotentMutation(
108:suspend fun flushPendingMutations(
161:private fun loadQueue(prefs: android.content.SharedPreferences): List<IdempotentMutationOperation> {
183:private fun persistQueue(
205:private fun encodeValue(value: Any?): Any = when (value) {
231:private fun decodeValue(value: Any?): Any? = when (value) {
254:internal fun pendingMutationCountForTests(context: Context): Int {
259:internal fun clearPendingMutationsForTests(context: Context) {
```

### app/src/main/java/com/waqar/institute/database/InstituteDatabaseModule.kt
```
22:object InstituteDatabaseModule {
44:fun configureOptimizedFirestoreCache(firestore: FirebaseFirestore) {
```

### app/src/main/java/com/waqar/institute/enterprise/AdminEnterpriseModels.kt
```
16:data class DuplicateStudentGroup(
24:data class DocumentExpiryAlert(
34:data class AdminExitClearanceCheck(
46:data class TeacherWorkloadRow(
56:data class TeacherExitClearanceCheck(
67:data class ParentAdminRecord(
84:fun toMap(): Map<String, Any> = mapOf(
102:fun fromMap(id: String, map: Map<String, Any?>): ParentAdminRecord = ParentAdminRecord(
123:data class ParentServiceRecord(
134:fun toMap(): Map<String, Any> = mapOf(
146:fun fromMap(id: String, map: Map<String, Any?>): ParentServiceRecord = ParentServiceRecord(
161:data class InstitutionalAdminRecord(
171:fun toMap(): Map<String, Any> = mapOf(
182:fun fromMap(id: String, map: Map<String, Any?>): InstitutionalAdminRecord = InstitutionalAdminRecord(
196:data class InstitutionalVerificationSummary(
213:object AdminEnterpriseCalculators {
218:private fun istDateFormatter(): SimpleDateFormat =
225:fun computeProfileCompletionPercent(summary: StudentOverviewSummary): Int {
230:fun missingProfileFields(summary: StudentOverviewSummary): List<String> = buildList {
245:fun detectDuplicateStudents(students: List<StudentRecord>): List<DuplicateStudentGroup> {
301:fun computeExpiringDocuments(
330:fun evaluateExitClearance(        student: StudentRecord,
361:private fun teacherIdentityKeys(teacher: StaffMember): Set<String> = buildSet {
371:fun computeInstituteTeacherWorkloads(
400:fun computeExpiringTeacherDocuments(
428:fun evaluateTeacherExitClearance(
460:fun computeInstitutionalVerificationSummary(
```

### app/src/main/java/com/waqar/institute/enterprise/AdminEnterpriseRepository.kt
```
19:class AdminEnterpriseRepository(
28:suspend fun loadDocuments(): List<StudentDocumentRecord> =
31:suspend fun loadServiceRecords(): List<StudentServiceRecord> =
34:suspend fun loadAcademicRecords(): List<StudentAcademicRecord> =
37:suspend fun loadInfoRecords(): List<StudentInfoRecord> =
40:suspend fun loadTeacherProfileRecords(): List<TeacherProfileRecord> =
43:suspend fun loadTeacherAcademicOps(): List<TeacherAcademicOpRecord> =
46:suspend fun loadTeacherClassroomOps(): List<TeacherClassroomOpRecord> =
49:suspend fun loadTeacherWorkflowOps(): List<TeacherWorkflowOpRecord> =
52:suspend fun loadTeacherPerformanceRecords(): List<TeacherPerformanceRecord> =
55:suspend fun loadParentAdminRecords(): List<ParentAdminRecord> =
58:suspend fun loadParentServiceRecords(): List<ParentServiceRecord> =
61:suspend fun loadInstitutionalAdminRecords(): List<InstitutionalAdminRecord> =
64:private suspend fun <T> queryAll(collection: String, mapper: (DocumentSnapshot) -> T): List<T> {
85:suspend fun upsertDocument(record: StudentDocumentRecord): Result<Unit> = writeGuarded(COLLECTION_DOCUMENTS) {
90:suspend fun updateDocumentStatus(documentId: String, status: String, remarks: String): Result<Unit> =
103:suspend fun upsertServiceRecord(record: StudentServiceRecord): Result<Unit> = writeGuarded(COLLECTION_SERVICES) {
108:suspend fun updateServiceStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
121:suspend fun upsertInfoRecord(record: StudentInfoRecord): Result<Unit> = writeGuarded(COLLECTION_INFO) {
126:suspend fun updateAcademicVerification(recordId: String, verificationStatus: String): Result<Unit> =
135:suspend fun upsertTeacherProfileRecord(record: TeacherProfileRecord): Result<Unit> =
142:suspend fun upsertTeacherPerformanceRecord(record: TeacherPerformanceRecord): Result<Unit> =
149:suspend fun updateTeacherAcademicStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
158:suspend fun updateTeacherClassroomStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
167:suspend fun updateTeacherWorkflowStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
176:suspend fun upsertParentAdminRecord(record: ParentAdminRecord): Result<Unit> =
183:suspend fun upsertParentServiceRecord(record: ParentServiceRecord): Result<Unit> =
190:suspend fun updateParentServiceStatus(recordId: String, status: String, adminRemarks: String): Result<Unit> =
199:suspend fun upsertInstitutionalAdminRecord(record: InstitutionalAdminRecord): Result<Unit> =
205:private fun requireUid(): String =
213:suspend fun resolveStudentPortalUid(studentRecordId: String): String {
228:private suspend fun writeGuarded(collection: String, block: suspend () -> Unit): Result<Unit> =
251:fun newRecordId(prefix: String): String =
```

### app/src/main/java/com/waqar/institute/enterprise/AdminEnterpriseViewModel.kt
```
18:data class AdminEnterpriseUiState(
43:class AdminEnterpriseViewModel : ViewModel() {
56:fun isAdmin(role: PortalRole): Boolean = role == PortalRole.ADMIN
58:fun requireAdmin(role: PortalRole) {
62:fun bind(uid: String, role: PortalRole) {
71:fun loadAll() {
111:fun postStatus(message: String) {
115:private fun sanitize(raw: String, maxLength: Int): String =
118:private fun runAdminWrite(label: String, block: suspend () -> Result<Unit>) {
138:fun saveDocument(studentId: String, documentType: String, documentNumber: String, issueIso: String, expiryIso: String, remarks: String) {
157:fun verifyDocument(documentId: String, verified: Boolean, remarks: String) {
167:fun renewIdCard(studentId: String, issueIso: String, expiryIso: String) {
186:fun approveProfileChange(recordId: String, approve: Boolean, remarks: String) =
189:fun applyInfoCorrection(studentId: String, fieldName: String, correctedValue: String, remarks: String) {
206:fun approveIdReissue(recordId: String, approve: Boolean, remarks: String) =
209:fun recordEmergencyContact(studentId: String, contactName: String, contactPhone: String, relation: String) {
230:fun createServiceRequest(serviceType: String, studentId: String, studentName: String) {
246:fun updateServiceRequest(recordId: String, status: String, remarks: String) {
262:fun verifyEligibility(studentId: String, eligible: Boolean, reasons: List<String>) {
279:fun recordCourseCompletion(studentId: String, completionPercent: Int) {
297:fun managePendingRequirement(studentId: String, title: String, resolved: Boolean) {
314:fun verifyAcademicRecord(recordId: String, verified: Boolean) {
320:fun approveDataCorrection(recordId: String, approve: Boolean, remarks: String) =
323:fun verifyAchievement(studentId: String, title: String, description: String, isRecognition: Boolean) {
341:fun approveExitClearance(studentId: String, approved: Boolean, remarks: String) {
362:fun saveTeacherProfileRecord(
395:fun approveTeacherWorkflowRecord(recordId: String, approve: Boolean, remarks: String) {
405:fun saveTeacherExitClearance(teacherUid: String, teacherName: String, cleared: Boolean, remarks: String) {
429:fun decideTeacherAcademicRecord(recordId: String, approve: Boolean, remarks: String, verified: Boolean = false) {
440:fun decideTeacherClassroomRecord(recordId: String, status: String, remarks: String) {
458:fun saveParentAdminRecord(
503:fun createParentServiceRecord(parentUid: String, parentName: String, studentId: String, serviceType: String) {
523:fun updateParentServiceStatus(recordId: String, status: String, remarks: String) {
539:fun updateTeacherWorkflowDecision(recordId: String, status: String, remarks: String) {
551:fun publishAcademicCalendarEvent(
573:fun publishInstitutionalCircular(title: String, description: String, audience: String = "STAFF") {
588:fun clearAll() {
594:override fun onCleared() {
604:internal fun registerInstance(vm: AdminEnterpriseViewModel) {
608:internal fun unregisterInstance(vm: AdminEnterpriseViewModel) {
613:fun clearAll() {
```

### app/src/main/java/com/waqar/institute/enterprise/EnterprisePortalCalculators.kt
```
19:object EnterprisePortalCalculators {
31:private fun dateIso(value: Date?): String =
34:fun safePercent(numerator: Double, denominator: Double): Int {
41:fun safeAverage(values: List<Double>): Double {
48:fun maskAadhaar(raw: String): String {
58:fun computeOverviewSummary(
103:fun computeSubjectProgress(records: List<StudentAcademicRecord>): Map<String, Int> {
114:fun computeSyllabusCoverage(records: List<StudentAcademicRecord>): Int {
121:fun tierForScore(scorePercent: Int): String = when {
129:fun computeSkillMatrix(
157:fun detectAcademicGaps(records: List<StudentAcademicRecord>): List<AcademicGapItem> {
193:fun computePerformanceSummary(
217:fun computeEligibility(
238:fun computeAttendancePercent(records: List<AttendanceRecord>): Int {
250:fun computeCourseCompletion(
271:fun buildAcademicTimeline(
```

### app/src/main/java/com/waqar/institute/enterprise/EnterprisePortalModels.kt
```
11:data class StudentDocumentRecord(
23:fun toMap(): Map<String, Any> = mapOf(
36:fun fromMap(id: String, map: Map<String, Any?>): StudentDocumentRecord = StudentDocumentRecord(
52:data class StudentAcademicRecord(
76:fun toMap(): Map<String, Any> = mapOf(
94:fun fromMap(id: String, map: Map<String, Any?>): StudentAcademicRecord = StudentAcademicRecord(
115:data class StudentServiceRecord(
125:fun toMap(): Map<String, Any> = mapOf(
136:fun fromMap(id: String, map: Map<String, Any?>): StudentServiceRecord = StudentServiceRecord(
150:data class StudentInfoRecord(
163:fun toMap(): Map<String, Any> = mapOf(
177:fun fromMap(id: String, map: Map<String, Any?>): StudentInfoRecord = StudentInfoRecord(
194:data class AcademicCalendarEvent(
204:fun toMap(): Map<String, Any> = mapOf(
215:fun fromMap(id: String, map: Map<String, Any?>): AcademicCalendarEvent = AcademicCalendarEvent(
233:data class StudentOverviewSummary(
255:data class SkillCompetencyItem(
262:data class AcademicGapItem(
270:data class AcademicPerformanceSummary(
280:data class AcademicEligibilitySummary(
289:data class AcademicTimelineEntry(
```

### app/src/main/java/com/waqar/institute/enterprise/EnterprisePortalRepository.kt
```
21:class EnterprisePortalRepository(
30:suspend fun loadOwnedDocuments(uid: String): List<StudentDocumentRecord> =
33:suspend fun loadOwnedAcademicRecords(uid: String): List<StudentAcademicRecord> =
36:suspend fun loadOwnedServiceRecords(uid: String): List<StudentServiceRecord> =
39:suspend fun loadOwnedInfoRecords(uid: String): List<StudentInfoRecord> =
43:suspend fun loadAcademicCalendar(): List<AcademicCalendarEvent> {
61:private suspend fun <T> queryOwned(
89:suspend fun upsertStudentDocument(record: StudentDocumentRecord): Result<Unit> =
94:suspend fun upsertAcademicRecord(record: StudentAcademicRecord): Result<Unit> =
99:suspend fun upsertServiceRecord(record: StudentServiceRecord): Result<Unit> =
104:suspend fun upsertInfoRecord(record: StudentInfoRecord): Result<Unit> =
109:suspend fun upsertCalendarEvent(event: AcademicCalendarEvent): Result<Unit> =
114:private suspend fun writeGuarded(collection: String, documentId: String, block: suspend () -> Unit): Result<Unit> =
```

### app/src/main/java/com/waqar/institute/enterprise/EnterprisePortalViewModel.kt
```
17:data class EnterprisePortalUiState(
36:class EnterprisePortalViewModel : ViewModel() {
49:fun bind(uid: String, role: PortalRole) {
60:fun loadAll() {
87:fun clearAll() {
93:override fun onCleared() {
103:internal fun registerInstance(vm: EnterprisePortalViewModel) {
107:internal fun unregisterInstance(vm: EnterprisePortalViewModel) {
115:fun clearAll() {
```

### app/src/main/java/com/waqar/institute/enterprise/TeacherEnterpriseModels.kt
```
13:data class TeacherProfileRecord(
26:fun toMap(): Map<String, Any> = mapOf(
40:fun fromMap(id: String, map: Map<String, Any?>): TeacherProfileRecord = TeacherProfileRecord(
57:data class TeacherAcademicOpRecord(
76:fun toMap(): Map<String, Any> = mapOf(
96:fun fromMap(id: String, map: Map<String, Any?>): TeacherAcademicOpRecord = TeacherAcademicOpRecord(
119:data class TeacherClassroomOpRecord(
141:fun toMap(): Map<String, Any> = mapOf(
164:fun fromMap(id: String, map: Map<String, Any?>): TeacherClassroomOpRecord = TeacherClassroomOpRecord(
194:data class TeacherProfileSummary(
205:data class ChapterTeachingProgressItem(
214:data class TeacherWorkflowOpRecord(
232:fun toMap(): Map<String, Any> = mapOf(
251:fun fromMap(id: String, map: Map<String, Any?>): TeacherWorkflowOpRecord = TeacherWorkflowOpRecord(
273:data class TeacherPerformanceRecord(
284:fun toMap(): Map<String, Any> = mapOf(
296:fun fromMap(id: String, map: Map<String, Any?>): TeacherPerformanceRecord = TeacherPerformanceRecord(
311:data class TeacherWorkloadSummary(
322:object TeacherEnterpriseCalculators {
324:fun computeProfileCompletion(staff: StaffMember?, profile: UserProfile?): Int {
339:fun computeProfileSummary(records: List<TeacherProfileRecord>): TeacherProfileSummary {
378:fun computeChapterProgress(
413:fun computeOwnWorkload(
```

### app/src/main/java/com/waqar/institute/enterprise/TeacherEnterpriseRepository.kt
```
20:class TeacherEnterpriseRepository(
29:suspend fun loadOwnProfileRecords(uid: String): List<TeacherProfileRecord> =
32:suspend fun loadOwnAcademicOps(uid: String): List<TeacherAcademicOpRecord> =
35:suspend fun loadOwnClassroomOps(uid: String): List<TeacherClassroomOpRecord> =
38:suspend fun loadOwnWorkflowOps(uid: String): List<TeacherWorkflowOpRecord> =
41:suspend fun loadOwnPerformanceRecords(uid: String): List<TeacherPerformanceRecord> =
44:private suspend fun <T> queryOwned(
71:suspend fun createAcademicOp(record: TeacherAcademicOpRecord): Result<String> = writeGuarded {
86:suspend fun createClassroomOp(record: TeacherClassroomOpRecord): Result<String> = writeGuarded {
100:suspend fun createWorkflowOp(record: TeacherWorkflowOpRecord): Result<String> = writeGuarded {
118:suspend fun submitPracticalEvaluation(
129:suspend fun submitVivaEvaluation(
139:private suspend fun writeStudentEvaluation(
175:private suspend fun resolveStudentPortalUid(studentRecordId: String): String {
189:private fun requireUid(): String =
193:private suspend fun <T> writeGuarded(block: suspend () -> T): Result<T> = runCatching { block() }
209:fun forcedAcademicStatus(opType: String): String = when (opType.uppercase()) {
219:fun forcedClassroomStatus(opType: String): String = when (opType.uppercase()) {
228:fun forcedWorkflowStatus(opType: String): String = when (opType.uppercase()) {
237:private fun newId(prefix: String): String =
240:private fun todayIso(): String =
243:private fun sanitize(raw: String, maxLength: Int): String =
248:data class StudentRecordRef(
```

### app/src/main/java/com/waqar/institute/enterprise/TeacherEnterpriseViewModel.kt
```
17:data class TeacherEnterpriseUiState(
37:class TeacherEnterpriseViewModel : ViewModel() {
50:fun isTeacherOrAdmin(role: PortalRole): Boolean =
53:fun requireTeacherOrAdmin(role: PortalRole) {
57:fun bind(uid: String, role: PortalRole) {
66:fun loadAll() {
92:fun postStatus(message: String) {
100:fun submitLessonPlan(batchId: String, batchName: String, subject: String, topic: String, dateIso: String, notes: String) =
103:fun logTeachingCoverage(batchId: String, batchName: String, subject: String, chapterName: String, hours: String, dateIso: String) {
112:fun submitSubjectCompletion(batchId: String, batchName: String, subject: String, notes: String) =
115:fun submitInternalModeration(batchId: String, batchName: String, subject: String, notes: String) =
118:fun logRemedialFollowUp(batchId: String, batchName: String, studentId: String, studentName: String, notes: String) =
121:fun logIntervention(batchId: String, batchName: String, studentId: String, studentName: String, notes: String) =
124:fun submitSyllabusVerification(batchId: String, batchName: String, subject: String, notes: String) =
127:private fun submitAcademicOp(
178:fun submitPracticalEvaluation(
188:fun submitVivaEvaluation(
198:private fun submitStudentEvaluation(
245:fun requestClassroomBooking(room: String, dateIso: String, timeSlot: String, purpose: String) =
256:fun requestLabBooking(labName: String, pcCount: String, dateIso: String, timeSlot: String) {
273:fun logEquipmentIssue(itemName: String, quantity: String, batchName: String, dateIso: String) {
290:fun logEquipmentReturn(itemName: String, quantity: String, conditionNotes: String) {
307:fun requestMaintenance(room: String, issueDescription: String, priority: String) =
318:private fun submitClassroomOp(base: TeacherClassroomOpRecord) {
346:fun logClassroomIncident(room: String, batchName: String, severity: String, description: String) =
358:fun logStudentConduct(
381:fun submitInventoryCheck(room: String, itemsChecked: String, discrepancies: String) =
391:fun logLabUtilization(labName: String, batchName: String, pcsUsed: String, durationMins: String) {
410:fun requestTeachingResource(resourceName: String, purpose: String) =
424:fun submitWorkRequest(title: String, description: String, priority: String = "MEDIUM") =
427:fun submitAdminTaskUpdate(taskTitle: String, progressNote: String) =
430:fun escalateTask(taskTitle: String, reason: String) =
433:fun submitDepartmentHandover(title: String, checklistNotes: String) =
436:fun requestSubstitution(dateIso: String, batchName: String, proposedSubstitute: String, reason: String) =
446:fun reportCalendarConflict(title: String, description: String, dateIso: String) =
449:fun logMeetingMinutes(title: String, minutes: String) =
452:fun acknowledgeCircular(circularTitle: String, note: String) =
455:fun raiseInternalHelpdesk(title: String, description: String, priority: String = "MEDIUM") =
458:fun raiseGrievance(title: String, description: String) =
461:fun logPdRecord(title: String, description: String) =
464:private fun submitWorkflowOp(
504:fun computeWorkload(assignedBatchCount: Int): TeacherWorkloadSummary =
511:fun clearAll() {
517:override fun onCleared() {
527:internal fun registerInstance(vm: TeacherEnterpriseViewModel) {
531:internal fun unregisterInstance(vm: TeacherEnterpriseViewModel) {
536:fun clearAll() {
541:private fun todayIso(): String =
```

### app/src/main/java/com/waqar/institute/enterprise/ui/AdminEnterpriseModulesPart1.kt
```
65:private data class AFieldSpec(val key: String, val label: String, val optional: Boolean = false)
68:private fun AHubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
81:private fun AFunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
106:private fun ARow(label: String, value: String) {
115:private fun AHint(text: String) {
120:private fun AChip(label: String, color: Color = WciColors.Info) {
131:private fun AFormDialog(
170:private fun ARemarkDialog(
203:private fun AStudentSelector(students: List<com.example.data.model.StudentRecord>, selected: com.example.data.model.StudentRecord?, onSelect: (com.example.data.model.StudentRecord) -> Unit) {
216:private fun AProgress(label: String, percent: Int) {
231:private fun serviceStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
238:private fun adminHasPassedExam(state: InstituteUiState, studentId: String, studentName: String): Boolean =
249:fun AdminStudentProfileRecordsHub(state: InstituteUiState, viewModel: InstituteViewModel, modifier: Modifier = Modifier) {
443:private fun DocumentRows(documents: List<com.waqar.institute.enterprise.StudentDocumentRecord>, adminVm: AdminEnterpriseViewModel, showActions: Boolean) {
479:private fun ServiceRows(records: List<StudentServiceRecord>, adminVm: AdminEnterpriseViewModel) {
523:fun AdminStudentRequestsApprovalsHub(state: InstituteUiState, modifier: Modifier = Modifier) {
568:fun AdminStudentAcademicAdminHub(state: InstituteUiState, modifier: Modifier = Modifier) {
```

### app/src/main/java/com/waqar/institute/enterprise/ui/AdminEnterpriseModulesPart2.kt
```
59:private data class A2FieldSpec(val key: String, val label: String, val optional: Boolean = false)
61:private data class ADecisionRequest(
69:private fun A2HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
82:private fun A2FunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
107:private fun A2Row(label: String, value: String) {
116:private fun A2Hint(text: String) {
121:private fun A2Chip(label: String, color: Color = WciColors.Info) {
132:private fun A2Progress(label: String, percent: Int) {
148:private fun A2TeacherSelector(staff: List<StaffMember>, selected: StaffMember?, onSelect: (StaffMember) -> Unit) {
161:private fun A2FormDialog(
200:private fun ADecisionDialog(request: ADecisionRequest, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
232:fun AdminTeacherAdminHub(state: InstituteUiState, modifier: Modifier = Modifier) {
433:private fun TeacherProfileRows(records: List<com.waqar.institute.enterprise.TeacherProfileRecord>, adminVm: AdminEnterpriseViewModel) {
464:fun AdminAcademicClassroomControlHub(state: InstituteUiState, modifier: Modifier = Modifier) {
473:fun academicOf(type: String) = portal.teacherAcademicOps.filter { it.opType.equals(type, true) }
474:fun classroomOf(vararg types: String) = portal.teacherClassroomOps.filter { op -> types.any { op.opType.equals(it, true) } }
602:private fun AcademicRows(
631:private fun StudentAcademicRows(
```

### app/src/main/java/com/waqar/institute/enterprise/ui/AdminEnterpriseModulesPart3.kt
```
63:private data class A3FieldSpec(val key: String, val label: String, val optional: Boolean = false)
66:private fun A3HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
79:private fun A3FunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
104:private fun A3Row(label: String, value: String) {
113:private fun A3Hint(text: String) {
118:private fun A3Chip(label: String, color: Color = WciColors.Info) {
129:private fun A3Progress(label: String, percent: Int) {
145:private fun A3FormDialog(
183:private fun parentStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
190:private fun ParentRecordRows(records: List<ParentAdminRecord>, type: String, adminVm: AdminEnterpriseViewModel) {
216:private fun ParentServiceRows(records: List<ParentServiceRecord>, type: String, adminVm: AdminEnterpriseViewModel, decision: (ParentServiceRecord, String) -> Unit) {
237:fun AdminParentGuardianHub(state: InstituteUiState, viewModel: InstituteViewModel, modifier: Modifier = Modifier) {
441:private fun AccessPermissionDialog(onDismiss: () -> Unit, onSubmit: (String, String, Boolean, Boolean, Boolean, Boolean) -> Unit) {
477:private fun PermissionCheck(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
502:fun AdminParentRequestsCommHub(state: InstituteUiState, modifier: Modifier = Modifier) {
557:fun AdminInstitutionalAdminHub(state: InstituteUiState, modifier: Modifier = Modifier) {
745:private fun WorkflowRows(
```

### app/src/main/java/com/waqar/institute/enterprise/ui/StudentReadOnlyEnterpriseScreens.kt
```
61:private fun shortDate(value: Date?): String =
64:private fun serviceStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
71:private fun documentStatusColor(status: String): Color = when (status.uppercase(Locale.US)) {
78:private fun HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
91:private fun FunctionCard(
126:private fun InfoRow(label: String, value: String) {
142:private fun StatusChip(label: String, color: Color = WciColors.Info) {
153:private fun Hint(text: String) {
158:private fun PercentBar(label: String, percent: Int) {
176:private fun documentStatusList(documents: List<StudentDocumentRecord>) =
179:private fun academicOf(records: List<StudentAcademicRecord>, type: String) =
182:private fun infoOf(records: List<StudentInfoRecord>, type: String) =
190:fun StudentAcademicOverviewHub(state: InstituteUiState, modifier: Modifier = Modifier) {
344:fun StudentAcademicRecordsHub(state: InstituteUiState, modifier: Modifier = Modifier) {
475:fun StudentAcademicPerformanceHub(state: InstituteUiState, modifier: Modifier = Modifier) {
636:fun StudentServicesViewOnlyHub(state: InstituteUiState, modifier: Modifier = Modifier) {
682:fun StudentInformationHub(state: InstituteUiState, modifier: Modifier = Modifier) {
807:private fun inr(paise: Long): String = "\u20B9${paise / 100L}"
```

### app/src/main/java/com/waqar/institute/enterprise/ui/TeacherEnterpriseModulesPart1.kt
```
66:private fun teacherTodayIso(): String =
69:private fun teacherShortDate(value: Date?): String =
73:private fun TeacherHubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
86:private fun TeacherFunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
111:private fun TeacherInfoRow(label: String, value: String) {
123:private fun TeacherStatusChip(label: String, color: Color = WciColors.Info) {
134:private fun TeacherHint(text: String) {
139:private fun TeacherProgress(label: String, percent: Int) {
155:private fun TeacherBatchSelector(batches: List<BatchRecord>, selected: BatchRecord?, onSelect: (BatchRecord) -> Unit) {
175:private fun TeacherStudentSelector(students: List<StudentRecord>, selected: StudentRecord?, onSelect: (StudentRecord) -> Unit) {
194:private data class TeacherFieldSpec(val key: String, val label: String, val numeric: Boolean = false, val optional: Boolean = false)
197:private fun TeacherOpFormDialog(
254:fun TeacherProfessionalProfileHub(state: InstituteUiState, modifier: Modifier = Modifier) {
273:fun recordsOf(type: String): List<TeacherProfileRecord> =
377:private fun ProfileRecordList(records: List<TeacherProfileRecord>, emptyText: String) {
409:fun TeacherAcademicManagementHub(state: InstituteUiState, modifier: Modifier = Modifier) {
631:private fun OpHistory(records: List<com.waqar.institute.enterprise.TeacherAcademicOpRecord>, emptyText: String) {
660:fun TeacherClassroomLabPart1Hub(state: InstituteUiState, modifier: Modifier = Modifier) {
672:fun opsOf(type: String) = portal.classroomOps.filter { it.opType.equals(type, true) }
864:private fun ClassroomHistory(records: List<com.waqar.institute.enterprise.TeacherClassroomOpRecord>) {
```

### app/src/main/java/com/waqar/institute/enterprise/ui/TeacherEnterpriseModulesPart2.kt
```
57:private data class T2FieldSpec(val key: String, val label: String, val optional: Boolean = false)
60:private fun T2HubHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
73:private fun T2FunctionCard(number: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
98:private fun T2Row(label: String, value: String) {
110:private fun T2Hint(text: String) {
115:private fun T2Chip(label: String, color: Color = WciColors.Info) {
126:private fun T2FormDialog(
170:private fun WorkflowHistory(records: List<TeacherWorkflowOpRecord>, emptyText: String) {
198:private fun PerformanceList(records: List<TeacherPerformanceRecord>, emptyText: String) {
223:fun TeacherWorkflowHub(state: InstituteUiState, modifier: Modifier = Modifier) {
232:fun opsOf(type: String): List<TeacherWorkflowOpRecord> =
371:fun TeacherPerformanceDevHub(state: InstituteUiState, modifier: Modifier = Modifier) {
380:fun perfOf(type: String): List<TeacherPerformanceRecord> =
```

### app/src/main/java/com/waqar/institute/exam/ChatGptBulkMcqFileParser.kt
```
6:data class MasterMcqQuestion(
13:data class StudentSafeMcqQuestion(
20:data class ShuffledOptionItem(
37:object ChatGptBulkMcqFileParser {
39:fun parseBulkQuestionsAndAnswers(rawContent: String): List<MasterMcqQuestion> {
102:fun flushIfComplete() {
170:fun extractAnswerKeyMap(questions: List<MasterMcqQuestion>): Map<String, Int> =
176:fun stripAnswerKeysForStudent(questions: List<MasterMcqQuestion>): List<StudentSafeMcqQuestion> =
198:private fun parseCsvRow(line: String): List<String> {
216:private fun parseAnswerLetterOrIndex(raw: String, opts: List<String>): Int {
```

### app/src/main/java/com/waqar/institute/exam/ExcelMcqBankParser.kt
```
11:data class ParsedExcelMcq(
17:data class ExcelMcqParseResult(
35:object ExcelMcqBankParser {
44:fun parse(input: InputStream, fileName: String = ""): ExcelMcqParseResult {
64:private fun parseCsvInput(input: InputStream): ExcelMcqParseResult {
71:internal fun parseCsvRows(text: String): List<List<String>> {
107:private fun parseXlsx(input: InputStream): ExcelMcqParseResult {
136:private fun readEntryBounded(zip: ZipInputStream, maxBytes: Long): ByteArray {
151:private fun XmlPullParser.localName(): String = name?.substringAfter(':') ?: ""
153:private fun newSafeParser(xml: String): XmlPullParser {
163:internal fun parseSharedStrings(xml: String): List<String> {
185:internal fun parseWorksheetRows(xml: String, sharedStrings: List<String>): List<List<String>> {
235:private fun columnIndex(cellRef: String?): Int {
254:internal fun parseRows(rows: List<List<String>>): ExcelMcqParseResult {
313:private fun looksLikeHeader(row: List<String>): Boolean {
318:private fun stripOptionPrefix(raw: String): String =
322:internal fun parseAnswerIndex(raw: String, options: List<String>): Int {
343:private class BoundedInputStream(
349:override fun read(): Int {
358:override fun read(b: ByteArray, off: Int, len: Int): Int {
367:override fun close() = delegate.close()
```

### app/src/main/java/com/waqar/institute/exam/PerStudentExamShuffleEngine.kt
```
8:data class ExactExamGradingSummary(
29:object PerStudentExamShuffleEngine {
33:private fun deriveStudentExamSeed(examId: String, studentId: String): Long {
40:fun clearStudentExamSeed(examId: String, studentId: String) {
48:fun buildStudentShuffledPaper(
78:fun gradeSubmissionWithExactPercentage(
```

### app/src/main/java/com/waqar/institute/ipc/ZeroCopyIpcRingManager.kt
```
8:object ZeroCopyIpcRingManager {
19:private external fun nativePublishZeroCopyFrame(frameBytes: ByteArray): Long
23:fun publishPortalEventZeroCopy(portalTag: String, eventSummary: String): Long {
```

### app/src/main/java/com/waqar/institute/ledger/ImmutableEventSourcedLedger.kt
```
16:object ImmutableEventSourcedLedger {
18:data class LedgerEventEntry(
36:fun appendImmutableEvent(
94:fun verifyMerkleChainIntegrity(): Boolean {
124:fun verifyExternalMerkleChain(entries: List<LedgerEventEntry>): Boolean {
146:fun latestMerkleRootHex(): String = headHash.take(16)
```

### app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt
```
27:object AppDrawer {
310:fun isSupportedForRole(role: PortalRole): Boolean = role in supportedRoles
```

### app/src/main/java/com/waqar/institute/performance/Smooth120HzOptimizer.kt
```
20:object Smooth120HzOptimizer {
24:data class SmoothnessDiagnostics(
32:fun initializeHighRefreshPipeline(context: Context): SmoothnessDiagnostics {
69:fun shouldProcessCameraFrameAtTargetFps(
```

### app/src/main/java/com/waqar/institute/sandbox/MicroVmExamSandboxManager.kt
```
8:object MicroVmExamSandboxManager {
23:sealed class ActivationResult {
24:object Activated : ActivationResult()
25:data class Failed(val reason: String) : ActivationResult()
29:private external fun nativeEnterMicroVmExamSandbox(): Boolean
31:fun activateIsolatedExamMicroVm(): Boolean {
38:fun activateIsolatedExamMicroVmResult(): ActivationResult {
50:fun runSandboxedIntegrityCheck(payload: ByteArray, rollingSeed: Long): Boolean {
```

### app/src/main/java/com/waqar/institute/security/AntiHookManager.kt
```
16:object AntiHookManager {
29:data class HookInspectionReport(
37:private external fun nativeScanFridaAndHooks(): Int
39:fun runComprehensiveHookScan(): HookInspectionReport {
69:private fun scanProcSelfMapsForHooks(): String? {
99:private fun detectXposedOrFridaInStackTrace(): Boolean {
112:private fun isLocalFridaPortListening(): Boolean {
```

### app/src/main/java/com/waqar/institute/security/AppSelfHealingManager.kt
```
14:object AppSelfHealingManager {
27:data class KernelIntegrityStatus(
34:private external fun nativeStartKernelIntegrityDaemon()
35:private external fun nativeVerifyExecutableSegmentCrc32(): Long
36:private external fun nativeDetectDbiTimingAnomaly(): Boolean
41:fun isNativeLibraryLoaded(): Boolean = nativeLoaded
43:fun initializeSelfHealingDaemon(context: Context): KernelIntegrityStatus {
51:fun verifyRuntimeIntegrity(): KernelIntegrityStatus {
```

### app/src/main/java/com/waqar/institute/security/BinaryVirtualizationBridge.kt
```
18:object BinaryVirtualizationBridge {
25:external fun executeVirtualizedCheck(payload: ByteArray, rollingSeed: Long): Boolean
27:fun verifyCriticalPayloadInVm(
40:fun verifySessionBinding(userId: String, portalRole: String, tokenNonce: String): Boolean {
```

### app/src/main/java/com/waqar/institute/security/BrahmastraUnifiedWiringOrchestrator.kt
```
56:object BrahmastraUnifiedWiringOrchestrator : SensorEventListener {
58:data class UnifiedShieldStatus(
100:fun bootstrapAll26BrahmastraModules(context: Context): UnifiedShieldStatus {
223:override fun onSensorChanged(event: SensorEvent?) {
250:override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
259:fun inspectGlobalActivityTouch(ev: MotionEvent): Boolean {
334:fun verifyBiometricFrameWithRealShield(
375:fun verifyBiometricFrameWithQuantumAndLiveness(
414:fun verifyPortalRouteAndAction(
457:private fun resolveDefaultRouteAllowedRoles(routeId: String): Set<String> {
482:fun scanCodeSafetyBeforeExecution(sourceCode: String): CodingSandboxCage.AstScanReport {
486:suspend fun <T> executeSandboxedCodeBlock(
502:fun guardFeeLedgerBatch(
511:fun guardFeeLedgerBatch(feeAmountsPaise: List<Long>): Long {
544:fun embedForensicExportWatermark(rawText: String, actorUid: String): String {
```

### app/src/main/java/com/waqar/institute/security/BytecodeMutator.kt
```
12:object BytecodeMutator {
23:private external fun nativeVerifyInstructionPointerFlow(): Boolean
24:private external fun nativePolymorphicTransform(inputBytes: ByteArray, epochSalt: Int): ByteArray
26:fun verifyExecutionFlowAndMutate(context: Context, payload: ByteArray, epochSalt: Int): ByteArray {
41:fun isInstructionPointerFlowHealthy(): Boolean {
49:private fun verifyJvmInstructionFlow(): Boolean {
59:private fun polymorphicTransformJvm(input: ByteArray, epochSalt: Int): ByteArray {
```

### app/src/main/java/com/waqar/institute/security/DeviceRevocationGuard.kt
```
32:object DeviceRevocationGuard {
36:sealed class DeviceLockdownState {
37:data object Allowed : DeviceLockdownState()
39:data class ForceUpdateRequired(
45:data class DeviceRevoked(
56:data class RevocationUnverified(
62:data class RevokedDeviceEntry(
76:fun isForceUpdateRequired(
84:fun evaluateRevocationDocument(
111:private fun readPersistedRevocation(context: Context): DeviceLockdownState.DeviceRevoked? {
124:private fun persistRevocation(context: Context, state: DeviceLockdownState.DeviceRevoked) {
140:private fun purgeLocalSecretsOnRevocation(context: Context) {
160:suspend fun evaluateStartupAndResume(context: Context): DeviceLockdownState = withContext(Dispatchers.IO) {
276:private sealed class RevocationLookup {
277:data class Revoked(
282:data object NotRevoked : RevocationLookup()
283:data class Unavailable(val reason: String) : RevocationLookup()
289:suspend fun revokeDevice(
325:suspend fun unrevokeDevice(
360:suspend fun fetchRevokedDevices(): List<RevokedDeviceEntry> = withContext(Dispatchers.IO) {
379:internal fun resetForTests() {
```

### app/src/main/java/com/waqar/institute/security/Ed25519DocumentSigner.kt
```
18:object Ed25519DocumentSigner {
28:private fun deriveInstituteKeyPair(
45:fun buildCanonicalPayload(vararg fields: Pair<String, String>): String =
54:fun getOrProvisionInstituteSigningSeed(context: Context?): ByteArray {
84:fun signDocumentCanonicalPayload(canonicalPayload: String, masterSeed: ByteArray): String {
93:fun signDocumentWithInstituteKey(context: Context?, canonicalPayload: String): String {
102:fun verifyDocumentSignature(
122:fun verifyDocumentWithInstituteKey(
```

### app/src/main/java/com/waqar/institute/security/EnterpriseCoreSecuritySuite.kt
```
41:object EnterpriseCoreSecuritySuite {
61:fun bindContext(context: Context) {
69:data class ZeroKnowledgeCipherEnvelope(
76:fun encryptZeroKnowledgePayload(
112:fun decryptZeroKnowledgePayload(
143:fun getOrCreateStrongBoxBiometricKey(requireUserAuthentication: Boolean = true): SecretKey {
178:fun initBiometricGcmEncryptionCipher(requireUserAuthentication: Boolean = false): Cipher {
194:fun verifyActiveBlinkAndHeadTurnSeries(
207:data class EphemeralEncryptedShard(
216:fun shardConfidentialPayload(
253:fun reassembleConfidentialShards(
285:fun enqueueApkDownloadViaManager(
307:fun buildFileProviderInstallIntent(context: Context, apkFile: File): Intent {
326:fun verifyDownloadedDirectApkUpdate(
340:fun buildFileProviderInstallIntentForVerifiedDirectApkUpdate(
367:data class RaspZeroizationReport(
373:fun inspectRaspAndZeroizeOnIntrusion(
411:fun zeroizeMemory(bytes: ByteArray?, chars: CharArray? = null, directBuffer: ByteBuffer? = null) {
425:fun buildWhatsAppBroadcastIntent(
442:fun buildTelegramBroadcastIntent(
463:fun deriveSqlCipher256BitPassphrase(context: Context): ByteArray {
480:fun migrateLegacySqlCipherDatabaseIfNeeded(context: Context, dbFile: File): Boolean {
491:private fun getOrCreateZeroKnowledgeKey(): SecretKey {
515:private fun resolveCsprngFallbackAesKey(prefKey: String, isBiometric: Boolean): SecretKey {
537:private fun sha256Bytes(text: String): ByteArray =
540:private fun sha256Hex(bytes: ByteArray): String =
```

### app/src/main/java/com/waqar/institute/security/EnterpriseRaspShield.kt
```
14:object EnterpriseRaspShield {
25:private external fun nativeVerifyMemoryIntegrity(): Boolean
26:private external fun nativeComputeRuntimeSignatureMask(seedNonce: Long): Int
28:data class RaspTamperVerdict(
39:fun evaluateAndEnforceTamperTrap(context: Context): RaspTamperVerdict {
114:private fun evaluateJvmProcIntegrity(): Boolean = runCatching {
145:private fun computeJvmRuntimeMask(seedNonce: Long): Int {
156:fun triggerSelfDestructKeyWipe(context: Context) {
```

### app/src/main/java/com/waqar/institute/security/ExamDisplayAndKioskShield.kt
```
18:object ExamDisplayAndKioskShield {
22:fun hasExternalOrVirtualDisplay(context: Context): Boolean {
29:fun isMultiWindowOrPipActive(activity: Activity): Boolean {
43:fun engageExamKioskAndDisplayWatchdog(
61:override fun onDisplayAdded(displayId: Int) {
68:override fun onDisplayRemoved(displayId: Int) = Unit
70:override fun onDisplayChanged(displayId: Int) {
80:fun releaseExamKioskAndDisplayWatchdog(activity: Activity) {
```

### app/src/main/java/com/waqar/institute/security/HardwareDpopRequestSigner.kt
```
44:object HardwareDpopRequestSigner {
56:data class DpopProofResult(
64:private fun isRobolectric(): Boolean =
68:private fun getOrCreateKeyPair(): Pair<PrivateKey, PublicKey>? {
97:private fun generateAndroidKeystoreEcKeyPair(useStrongBox: Boolean): Pair<PrivateKey, PublicKey>? {
116:fun getPublicKeySpkiBase64(): String? {
123:fun sha256Hex(rawBody: String): String {
129:fun resolveDeviceFingerprint(context: Context?): String {
139:fun signRequest(
188:fun attachDpopHeaders(
215:suspend fun registerDevicePublicKeyInFirestore(
252:fun verifyProofLocally(
```

### app/src/main/java/com/waqar/institute/security/InstituteEncryptedBackupManager.kt
```
23:object InstituteEncryptedBackupManager {
33:fun encryptFullBackupPayload(jsonPayload: String, passphraseChars: CharArray): ByteArray {
57:fun encryptFullBackupPayload(jsonPayload: String, passphrase: String): ByteArray {
62:fun decryptFullBackupPayload(encryptedBytes: ByteArray, passphraseChars: CharArray): String {
104:fun decryptFullBackupPayload(encryptedBytes: ByteArray, passphrase: String): String {
109:fun exportEncryptedBackupFile(
146:fun parseBackupSummary(decryptedJson: String): JSONObject = JSONObject(decryptedJson)
148:private fun deriveAes256Key(passphraseChars: CharArray, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): ByteArray {
```

### app/src/main/java/com/waqar/institute/security/MahaBrahmastraProPlusEngine.kt
```
33:object MahaBrahmastraProPlusEngine {
56:fun bindContext(context: Context) {
100:data class MemoryIntegrityReport(
107:private fun allowTestOverrides(): Boolean =
116:fun auditNativeExecutableMemorySegments(
168:data class ScreenOverlayAndRemoteAuditReport(
180:fun auditOverlayScreenShareAndAccessibility(
225:data class SignedActionEnvelope(
236:private fun hydrateRule8StateFromPrefs(context: Context?) {
269:private fun persistRule8StateToPrefs(actorId: String?, actorCounter: Long?, nowEpochMs: Long) {
294:fun issueSignedActionEnvelope(
327:fun verifyAndConsumeActionEnvelope(
375:data class CanaryAuditResult(
381:private fun generateRandomCanaryTrapValue(): String {
387:fun initializeCanaryHoneypotVault(context: Context?) {
406:fun simulateCanaryTamperForTest(context: Context?, key: String, tamperedValue: String) {
416:fun verifyCanaryIntactOrAlert(context: Context?): CanaryAuditResult {
458:fun computeRecordRowMac(
467:fun verifyRecordRowMac(
481:fun resetStateForTests(context: Context? = null) {
500:internal fun clearMemoryOnlyForRestartTest() {
507:private fun sha256Hex(input: String): String =
513:private fun resolveCsprngHmacFallbackBytes(): ByteArray {
528:private fun computeKeystoreHmacHex(data: String): String {
```

### app/src/main/java/com/waqar/institute/security/MemoryScrubberManager.kt
```
16:object MemoryScrubberManager {
22:fun registerSensitiveBuffer(buffer: ByteArray) {
27:fun registerSensitiveChars(chars: CharArray) {
35:fun scrubByteArray(buffer: ByteArray?) {
45:fun scrubCharArray(chars: CharArray?) {
58:fun scrubByteBuffer(byteBuffer: ByteBuffer?) {
72:fun obfuscateToByteArray(plainText: String, seedMask: Int = 0x5A3C96E1): ByteArray {
87:fun deobfuscateToCharArray(encoded: ByteArray, seedMask: Int = 0x5A3C96E1): CharArray {
107:fun scrubAllRegisteredBuffers() {
```

### app/src/main/java/com/waqar/institute/security/NativeSecurityBridge.kt
```
32:object NativeSecurityBridge {
74:fun isNativeLibraryLoaded(): Boolean = isNativeLibraryLoaded
76:fun isNativeTamperConfirmed(): Boolean = _nativeTamperConfirmed.value
78:fun checkInlineFunctionHooks(): Boolean =
85:fun verifyCodePolymorphism(): Boolean =
92:fun initializeDefenseShield(context: Context): DefenseIntegrityStatus =
96:external fun verifyApkIntegrity(context: Context): Boolean
99:external fun startDebuggerWatchdog()
102:external fun detectHypervisorAndEmulation(): Int
105:external fun inspectInlineFunctionHooks(): Boolean
108:external fun verifySelfHealingCodePolymorphism(): Boolean
111:external fun setHighSecurityExamWatchdogMode(active: Boolean)
114:external fun isRuntimeTamperDetected(): Boolean
117:external fun verifyReleaseSigningCertPin(runtimeCertHex: String): Boolean
120:external fun nativeArmAntiMemoryDumpVault(): Boolean
123:external fun nativeSetUiFrameBusy(busy: Boolean)
126:fun setUiFrameBusy(busy: Boolean) {
134:fun armAntiMemoryDumpVault(): Boolean {
143:fun armHighSecurityExamWatchdog(active: Boolean) {
153:fun pollContinuousWatchdogViolation(context: Context): String? {
179:data class DefenseIntegrityStatus(
200:fun expectedTalsecBase64CertHash(sha256Hex: String = BuildConfig.EXPECTED_RELEASE_CERT_SHA256): String {
216:fun verifySigningCertificateSha256(
269:fun verifyExpectedDexCrc32Pin(
294:fun verifyNativePinnedApkIntegrity(context: Context): Boolean =
301:fun initializeDefenseGradeSecurity(
367:fun setNativeTamper(reason: String) {
372:fun clearNativeTamper() {
378:fun verifyApkIntegrityWithFallback(context: Context): Boolean {
389:fun isRuntimeCleanWithFallback(context: Context): Boolean {
398:private fun hasJvmProcHookIndicators(): Boolean = runCatching {
431:private fun verifyApkIntegrityJvmFallback(context: Context): Boolean {
```

### app/src/main/java/com/waqar/institute/security/NetworkSecurityGuard.kt
```
21:object NetworkSecurityGuard {
38:data class NetworkAuditReport(
45:fun auditNetworkSecurity(context: Context): NetworkAuditReport {
91:fun scanForSuspiciousUserInstalledCAs(): String? {
125:fun hasCertificateTransparencyExtension(certificate: X509Certificate): Boolean {
134:class CertificateTransparencyInterceptor(private val appContext: Context) : Interceptor {
135:override fun intercept(chain: Interceptor.Chain): Response {
```

### app/src/main/java/com/waqar/institute/security/PlayIntegrityEnforcer.kt
```
15:data class PlayIntegrityAttestationReport(
33:object PlayIntegrityEnforcer {
41:private external fun nativeComputeOllvmFlattenedDigest(payload: String, salt: Long): Long
43:fun computeOllvmProtectedDigestHex(payload: String, salt: Long = 0x5743495F32303236L): String {
56:fun configureCloudProjectNumber(projectNumber: Long) {
79:suspend fun requestHardwareIntegrityVerdict(context: Context): Boolean = withContext(Dispatchers.IO) {
104:suspend fun requestHardwareIntegrityAttestation(
```

### app/src/main/java/com/waqar/institute/security/RecentAppsBlurController.kt
```
29:object RecentAppsBlurController {
31:fun attachWindowFocusPrivacyShield(
46:fun onWindowFocusChanged(activity: Activity, hasFocus: Boolean) {
59:fun LifecyclePrivacyBlurContainer(
```

### app/src/main/java/com/waqar/institute/security/SecurityIncidentLogger.kt
```
32:object SecurityIncidentLogger {
39:private fun redactSensitiveTokens(raw: String): String {
52:private fun maskPhone(phone: String): String {
58:fun dispatchSecurityViolation(
126:private fun inspectNetworkTransportState(context: Context): String {
```

### app/src/main/java/com/waqar/institute/security/SecurityMaintenanceWorker.kt
```
20:class SecurityMaintenanceWorker(
25:override suspend fun doWork(): Result {
60:fun schedulePeriodic(context: Context) {
```

### app/src/main/java/com/waqar/institute/security/SecurityVault.kt
```
25:object SecurityVault {
34:fun getOrCreateHardwareMasterKey(context: Context): MasterKey {
60:fun openEncryptedPrefs(context: Context): SharedPreferences {
79:fun putSecureString(context: Context, key: String, value: String) {
87:fun getSecureString(context: Context, key: String, defaultValue: String? = null): String? {
95:fun removeSecureKey(context: Context, key: String) {
104:fun getOrCreateSqlCipherPassphraseBytes(context: Context): ByteArray {
124:fun getOrCreateNamedAes256KeyBytes(context: Context, keyName: String): ByteArray {
144:fun rekeyLegacySqlCipherDatabaseIfNeeded(
162:override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
163:override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
185:fun createSqlCipherSupportFactory(context: Context): SupportOpenHelperFactory {
```

### app/src/main/java/com/waqar/institute/security/SequentialTokenRelayQueue.kt
```
16:object SequentialTokenRelayQueue {
27:fun enqueue(label: String) { fifo.add(label) }
29:suspend fun <T> run(label: String, block: suspend () -> T): T = mutex.withLock {
42:fun currentConcurrency(): Int = activeCount.get()
43:fun maxObservedConcurrency(): Int = maxObservedConcurrency.get()
44:fun queueDepth(): Int = fifo.size
45:fun maxConcurrency(): Int = MAX_CONCURRENCY
47:fun resetForTests() {
```

### app/src/main/java/com/waqar/institute/security/ServerAuditHashChainClient.kt
```
33:object ServerAuditHashChainClient {
45:data class SealedAuditBlock(
55:data class ChainVerificationReport(
79:fun canonicalizeJsonValue(value: Any?): String {
129:fun computeChainLinkHash(
146:fun verifyOrderedBlocks(blocks: List<SealedAuditBlock>): ChainVerificationReport {
222:suspend fun sealAuditChainEvent(
314:suspend fun verifyServerAuditHashChain(context: Context?): ChainVerificationReport = withContext(Dispatchers.IO) {
411:private fun resolveSideloadCertSha256(context: Context?): String {
436:private fun persistVerifiedChainHead(context: Context?, seq: Long, hash: String) {
450:private fun isChainHeadRegressedOrForked(context: Context?, seq: Long, hash: String): Boolean {
```

### app/src/main/java/com/waqar/institute/security/SignedDirectApkUpdateVerifier.kt
```
28:object SignedDirectApkUpdateVerifier {
35:data class SignedApkUpdateManifest(
44:sealed class UpdateVerificationResult {
45:data class Accepted(
50:data class Rejected(val reason: String) : UpdateVerificationResult()
53:fun canonicalPayload(manifest: SignedApkUpdateManifest): String =
61:fun canonicalPayload(
72:fun sha256Hex(apkFile: File): String {
77:fun sha256Hex(input: InputStream): String {
89:fun verifySignedApkUpdate(
110:fun verifySignedApkUpdate(
126:private fun verifySignedApkUpdateInternal(
138:private fun verifySignedApkUpdateInternal(
186:fun isInstalledReleaseCertificateSha256Match(
203:fun isLocalReleaseCertificateSha256Match(
208:fun parseCertAllowlist(raw: String): Set<String> =
213:fun normalizeCertSha256(raw: String?): String? {
219:fun sha256CertHex(certBytes: ByteArray): String =
222:private fun installedSigningCertificates(context: Context, packageName: String): List<Signature> {
238:private fun parseHex32(hex: String): ByteArray? = parseHex(hex, ED25519_PUBLIC_KEY_BYTES)
240:private fun parseHex(hex: String, expectedBytes: Int): ByteArray? {
```

### app/src/main/java/com/waqar/institute/security/SkiaGpuRenderOptimizer.kt
```
14:object SkiaGpuRenderOptimizer {
20:fun enableHighRefreshRateGpuPipeline(activity: Activity) {
```

### app/src/main/java/com/waqar/institute/security/StrongBoxKeymasterVault.kt
```
23:object StrongBoxKeymasterVault {
30:data class KeymasterPosture(
36:fun evaluateKeymasterPosture(context: Context): KeymasterPosture {
71:fun isStrongBoxAvailable(context: Context): Boolean {
76:fun encryptSensitivePayload(context: Context, plaintext: ByteArray): Pair<ByteArray, ByteArray> {
84:fun decryptSensitivePayload(context: Context, iv: ByteArray, ciphertext: ByteArray): ByteArray {
91:private fun getOrCreateHardwareKey(context: Context): SecretKey {
105:private fun generateKeyInternal(useStrongBox: Boolean): SecretKey {
```

### app/src/main/java/com/waqar/institute/security/TeeSecurityManager.kt
```
29:object TeeSecurityManager {
49:fun deriveHardwareBoundKey(seed: ByteArray): ByteArray {
83:external fun deriveTrustZoneBoundKeyMask(hardwareSeed: ByteArray): ByteArray
85:data class HardwareKeyAttestation(
93:fun hasStrongBoxHardware(context: Context): Boolean =
100:fun getOrCreateTeeMasterKey(context: Context, requireUserAuth: Boolean = false): SecretKey {
170:fun inspectHardwareKeyAttestation(context: Context): HardwareKeyAttestation = runCatching {
203:fun encryptWithTrustZoneTee(
229:fun decryptWithTrustZoneTee(
```

### app/src/main/java/com/waqar/institute/security/VirtualSpaceShield.kt
```
14:object VirtualSpaceShield {
41:data class VirtualSpaceVerdict(
47:fun evaluateEnvironment(context: Context): VirtualSpaceVerdict {
104:fun scanInstalledClonerContainers(context: Context): List<String> {
```

### app/src/main/java/com/waqar/institute/security/WindowSecureManager.kt
```
26:object WindowSecureManager {
34:fun isPortalProtected(
48:fun applyPortalSecurity(
87:fun applyDialogWindowSecurity(
115:fun BindPortalWindowSecurity(
```

### app/src/main/java/com/waqar/institute/security/ZeroHangSecurityGovernor.kt
```
36:object ZeroHangSecurityGovernor {
53:fun resetTier1ScheduleForTests() {
58:data class Tier0Report(
65:data class Tier1Report(
75:fun initTier0CriticalSync(
131:fun armTier1BackgroundAsync(context: Context, scope: CoroutineScope): Job {
151:suspend fun runTier1BackgroundAsync(context: Context): Tier1Report = withContext(securityDispatcher) {
191:suspend fun runTier2OnDemand(
253:suspend fun <T> runBoundedSecurityCheck(
263:fun securityParallelismLimit(): Int = SECURITY_PARALLELISM_LIMIT
265:fun isNonCriticalThrottled(): Boolean = nonCriticalThrottled
271:fun attachFrameJankMonitor(view: View, context: Context) {
279:override fun doFrame(frameTimeNanos: Long) {
```

### app/src/main/java/com/waqar/institute/security/ZeroTrustAttestationEngine.kt
```
34:object ZeroTrustAttestationEngine {
41:data class AttestationToken(
54:private fun sha256Hex(bytes: ByteArray): String = runCatching {
60:private fun computePublicKeyFingerprint(publicKey: PublicKey): String =
63:private fun readAttestationChainSummary(): Pair<Int, String> = runCatching {
73:private fun isKeyInsideSecureHardware(privateKey: PrivateKey): Boolean = runCatching {
85:private fun deleteKeyStoreEntrySafely() {
95:private fun getOrCreateSigningKeyPair(
136:private fun getOrCreateSoftwareEcPair(): KeyPair {
144:private fun generateKeyStoreEcPair(
168:private fun signPayloadWithKey(privateKey: PrivateKey, payload: ByteArray): ByteArray {
179:fun generateHardwareBoundToken(
205:fun generateHardwareBoundToken(
258:fun isTokenWindowValid(token: AttestationToken): Boolean {
263:fun verifyTokenSignature(token: AttestationToken): Boolean {
```

### app/src/main/java/com/waqar/institute/session/ConcurrentSessionManager.kt
```
34:object ConcurrentSessionManager {
43:data class CachedDeviceSessionToken(
51:fun resolveHardwareDeviceId(context: Context): String {
63:fun verifySubMillisecondSession(context: Context, username: String): Boolean {
85:fun bindAndEnforceSingleDeviceSession(
103:fun bindAndEnforceSingleDeviceSession(
141:fun clearSessionExpiredAlert() {
146:fun stopWatchingSession() {
```

### app/src/main/java/com/waqar/institute/session/SessionManager.kt
```
38:object SessionManager {
65:private fun openEncryptedPrefs(context: Context): SharedPreferences {
69:fun getLocalSessionToken(context: Context): String {
76:private fun saveLocalSession(
98:fun getLocalSessionDeviceId(context: Context): String =
103:fun clearLocalSession(context: Context? = null) {
119:fun clearForceLogoutNotice() {
123:fun stopSessionWatcher() {
135:fun startEnforcingSession(
265:fun hasValidLocalSession(context: Context?): Boolean {
```

### app/src/main/java/com/waqar/institute/tally/TallyAccountingEngine.kt
```
24:object TallyAccountingEngine {
30:data class VoucherDraftLine(
38:data class DoubleEntryValidationResult(
47:data class GstBreakup(
59:data class LedgerBalanceSummary(
75:data class DayBookRow(
82:data class TrialBalanceReport(
91:data class ProfitAndLossReport(
101:data class BalanceSheetReport(
112:data class StockSummaryRow(
126:data class GstSummaryReport(
143:fun parseRupeesToPaise(raw: String): Long {
174:fun formatPaiseInr(paise: Long): String {
183:private fun formatIndianGrouping(value: Long): String {
203:fun validateDoubleEntry(lines: List<VoucherDraftLine>): DoubleEntryValidationResult {
297:fun computeGstSplit(
337:fun computeLedgerBalances(
368:fun buildDayBook(
386:fun computeTrialBalance(balances: List<LedgerBalanceSummary>): TrialBalanceReport {
400:fun computeProfitAndLoss(
442:fun computeBalanceSheet(
473:fun computeStockSummary(
516:fun computeGstSummary(vouchers: List<TallyVoucherEntity>): GstSummaryReport {
561:fun exportReportToPdfAndShare(
```

### app/src/main/java/com/waqar/institute/tally/TallyPracticeSimulatorScreen.kt
```
56:fun TallyPracticeSimulatorScreen() {
223:private fun TallyFunctionKeyChip(
260:private fun GatewayOfTallyPane(
393:private fun TallyMenuBox(title: String, content: @Composable ColumnScope.() -> Unit) {
420:private fun TallyMenuRow(
456:private fun CompanyManagerPane(
557:private fun CreateLedgerPane(
684:private fun CreateInventoryPane(
758:private fun VoucherEntryPane(
946:private fun DayBookPane(state: TallySimulatorUiState, vm: TallySimulatorViewModel) {
992:private fun TrialBalancePane(state: TallySimulatorUiState) {
1016:private fun ProfitAndLossPane(state: TallySimulatorUiState) {
1040:private fun BalanceSheetPane(state: TallySimulatorUiState) {
1060:private fun StockSummaryPane(state: TallySimulatorUiState) {
1077:private fun GstSummaryPane(state: TallySimulatorUiState) {
1094:private fun TallyReportHeader(title: String, badge: String) {
1108:private fun TallySectionSubheader(text: String) {
1117:private fun TallyAmountRow(label: String, leftAmount: String, rightAmount: String) {
1138:private fun TallyTotalBar(label: String, left: String, right: String) {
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
208:object TallyStandardMasters {
209:data class StandardGroupDef(
251:interface TallySimulatorDao {
253:fun observeCompanies(): Flow<List<TallyCompanyEntity>>
256:suspend fun getAllCompanies(): List<TallyCompanyEntity>
259:suspend fun insertCompany(company: TallyCompanyEntity): Long
262:suspend fun deleteCompany(companyId: Long)
265:fun observeGroups(companyId: Long): Flow<List<TallyGroupEntity>>
268:suspend fun getGroups(companyId: Long): List<TallyGroupEntity>
271:suspend fun insertGroups(groups: List<TallyGroupEntity>): List<Long>
274:fun observeLedgers(companyId: Long): Flow<List<TallyLedgerEntity>>
277:suspend fun getLedgers(companyId: Long): List<TallyLedgerEntity>
280:suspend fun insertLedger(ledger: TallyLedgerEntity): Long
283:fun observeUnits(companyId: Long): Flow<List<TallyUnitEntity>>
286:suspend fun insertUnit(unit: TallyUnitEntity): Long
289:fun observeStockItems(companyId: Long): Flow<List<TallyStockItemEntity>>
292:suspend fun insertStockItem(item: TallyStockItemEntity): Long
295:fun observeVouchers(companyId: Long): Flow<List<TallyVoucherEntity>>
298:fun observeVoucherLines(companyId: Long): Flow<List<TallyVoucherLineEntity>>
301:fun observeInventoryLines(companyId: Long): Flow<List<TallyInventoryLineEntity>>
304:suspend fun insertVoucher(voucher: TallyVoucherEntity): Long
307:suspend fun insertVoucherLines(lines: List<TallyVoucherLineEntity>)
310:suspend fun insertInventoryLines(lines: List<TallyInventoryLineEntity>)
313:suspend fun deleteVoucher(voucherId: Long)
316:suspend fun createCompanyWithStandardMasters(company: TallyCompanyEntity): Long {
361:suspend fun insertVoucherWithLines(
391:abstract class TallySimulatorDatabase : RoomDatabase() {
392:abstract fun tallyDao(): TallySimulatorDao
400:fun getInstance(context: Context): TallySimulatorDatabase {
```

### app/src/main/java/com/waqar/institute/tally/TallySimulatorViewModel.kt
```
23:enum class TallyScreenMode(val title: String) {
38:data class TallySimulatorUiState(
81:class TallySimulatorViewModel(
175:private data class CompanyDataset(
185:private data class ComputedReports(
194:fun navigateTo(mode: TallyScreenMode) {
198:fun openVoucherMode(voucherType: String) {
217:fun clearBanner() {
221:fun selectCompany(companyId: Long) {
232:fun createCompany(
263:fun deleteCompany(companyId: Long) {
270:fun createLedger(
303:fun createUnit(symbol: String, formalName: String) {
322:fun createStockItem(
359:fun saveDoubleEntryVoucher(
399:suspend fun ensureTaxLedger(label: String): TallyLedgerEntity {
522:fun deleteVoucher(voucherId: Long) {
529:fun exportCurrentReportPdf(context: Context) {
593:class Factory(private val context: Context) : ViewModelProvider.Factory {
595:override fun <T : ViewModel> create(modelClass: Class<T>): T {
```

### app/src/main/java/com/waqar/institute/terminal/CodingSandboxViewModel.kt
```
56:enum class SandboxLanguage(val label: String, val extension: String) {
62:enum class PreviewViewportMode(val label: String) {
67:data class SandboxAstSecurityScanResult(
73:data class CodingSandboxUiState(
189:class CodingSandboxViewModel(
203:fun bindUserSession(
226:private fun attachRealtimeLockoutListeners(
305:private fun applyPermanentLockoutState() {
314:fun selectLanguage(language: SandboxLanguage) {
319:fun togglePreviewMode(mode: PreviewViewportMode) {
323:fun updateCode(newCode: String) {
333:fun clearConsole() {
343:fun executeCurrentCode(context: Context?) {
448:private fun triggerPermanentAutoBan(
543:override fun onCleared() {
549:private fun clearFirestoreListeners() {
582:private fun buildAuditBanDocId(userId: String, username: String): String {
588:private fun openLockoutPrefs(context: Context): android.content.SharedPreferences {
597:fun isLocallyLockedOut(context: Context, userId: String, username: String): Boolean {
605:fun markLocalLockout(context: Context, userId: String, username: String) {
620:fun inspectCodeForExploits(
653:fun prepareJailedSandboxDirectory(sandboxDir: File?) {
661:fun wipeJailedSandboxDirectory(sandboxDir: File?) {
676:fun resolveJailedFile(sandboxDir: File, relativeName: String): File {
694:fun executeWithHardWatchdog(
722:fun checkMemoryPressureBeforeRun(): Long {
732:private fun assertMemoryWithinCap(baselineBytes: Long) {
747:fun evaluatePythonOfflineSandboxed(
762:fun appendOut(line: String) {
769:fun guardTick() {
782:fun formatPyValue(v: Any?): String = when (v) {
794:fun evalExpr(rawExpr: String): Any? {
920:fun evalCondition(condExpr: String): Boolean {
933:fun countIndent(line: String): Int = line.takeWhile { it == ' ' || it == '\t' }.length
935:fun collectIndentedBlock(startIdx: Int, parentIndent: Int): Pair<List<String>, Int> {
953:fun executeLines(lines: List<String>) {
1055:data class CondBranch(val condition: String?, val body: List<String>)
1153:fun evaluateJavaScriptOfflineSandboxed(
1167:fun guardTick() {
1188:fun formatJsVal(v: Any?): String = when (v) {
1194:fun evalJsExpr(rawExpr: String): Any? {
1293:fun executeJsBlock(blockLines: List<String>) {
1414:fun sanitizeOfflineHtmlDocument(rawHtml: String): String {
1427:private fun splitTopLevelArgs(input: String): List<String> {
1465:private fun findTopLevelOperator(expr: String, op: String): Int {
```

### app/src/main/java/com/waqar/institute/ui/legal/TermsAndConditionsScreen.kt
```
25:private data class SecurityPolicyClause(
89:fun TermsAndConditionsScreen() {
```

### app/src/main/java/com/waqar/institute/ui/state/ReactiveUdfStateFlowManager.kt
```
19:data class EnterprisePortalUdfState(
29:sealed interface EnterprisePortalIntent {
30:data class SwitchPortalRole(val role: PortalRole) : EnterprisePortalIntent
31:data class NavigateToRoute(val routeId: String) : EnterprisePortalIntent
32:data class UpdatePendingMutations(val count: Int) : EnterprisePortalIntent
33:data class MarkBackgroundSyncCompleted(val timestampMs: Long) : EnterprisePortalIntent
34:data class UpdateIntegrityVerdict(val verdict: String) : EnterprisePortalIntent
37:sealed interface EnterprisePortalSideEffect {
38:data class ShowToastBanner(val message: String) : EnterprisePortalSideEffect
39:data class ForceSessionReauth(val reason: String) : EnterprisePortalSideEffect
48:object ReactiveUdfStateFlowManager {
58:fun dispatch(intent: EnterprisePortalIntent) {
63:fun resetState() {
67:fun emitSideEffect(effect: EnterprisePortalSideEffect) {
73:private fun reduce(
```

### app/src/main/java/com/waqar/institute/ui/termux/CodingSandboxScreen.kt
```
83:fun CodingSandboxScreen(
497:private fun OfflineSandboxedHtmlWebView(
538:override fun shouldOverrideUrlLoading(
546:override fun shouldInterceptRequest(
```

### app/src/main/java/com/waqar/institute/ui/viewmodel/AdminAuditTrailViewModel.kt
```
17:data class AdminAuditTrailUiState(
37:class AdminAuditTrailViewModel(
44:fun setModuleFilter(module: String) {
51:fun setSearchQuery(query: String) {
58:fun syncAuditLogs(logs: List<SecurityAuditLog>) {
67:fun recordImmutableAdminAudit(
120:fun refreshFromFirestore() {
159:fun verifyServerAuditHashChain(context: android.content.Context?) {
178:private fun applyFilter(
```

### app/src/main/java/com/waqar/institute/universal/WaqarUniversalAppBootstrapper.kt
```
26:class WaqarUniversalAppBootstrapper : Application() {
30:override fun attachBaseContext(base: Context?) {
40:override fun onCreate() {
```

### app/src/main/java/com/waqar/institute/updater/GitHubOtaUpdater.kt
```
28:object GitHubOtaUpdater {
38:data class GitHubReleaseInfo(
49:data class OtaSecurityVerificationResult(
62:private fun githubCtInterceptor() = com.appmattus.certificatetransparency.certificateTransparencyInterceptor {
75:private fun hostAllowlistInterceptor(): Interceptor = Interceptor { chain ->
100:suspend fun checkForUpdate(
130:fun parseReleaseJsonIfNewer(
179:fun isTrustedGitHubHttpsUrl(url: String): Boolean {
194:fun verifyApkSignatureAndAntiDowngrade(
316:fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
331:fun normalizeVersionString(raw: String): String {
339:private fun parseVersionParts(raw: String): List<Int> {
354:suspend fun downloadAndInstallReleaseApkInApp(
459:fun launchOfficialReleaseUpdate(context: Context, releaseInfo: GitHubReleaseInfo): Boolean {
```

### app/src/main/java/com/waqar/institute/updater/UpdateDialog.kt
```
49:fun UpdateDialog(
```

### app/src/main/java/com/waqar/institute/upi/UpiAndAutoEmiPortalScreen.kt
```
55:fun UpiAndAutoEmiVaultScreen(
79:fun UpiAndAutoEmiEmbeddedSection(
272:private fun SecurityLayerPill(text: String, color: Color) {
289:private fun AdminUpiAndAutoEmiCommandSection(
625:private fun PendingUpiApprovalCard(
729:private fun ProcessedUpiTransactionRow(txn: UpiTransactionRecord) {
776:private fun AdminStudentAutoEmiControlCard(
1019:private fun StudentAndParentUpiPaymentSection(
1356:private fun FsmStatusBanner(
1387:private fun AdminKpiMiniCard(
```

### app/src/main/java/com/waqar/institute/upi/ZeroFeeUpiPaymentEngine.kt
```
47:data class UpiTransactionRecord(
72:fun toFirestoreMap(): Map<String, Any> = mapOf(
102:data class StudentFeesLedgerRecord(
130:fun toFirestoreMap(): Map<String, Any> = mapOf(
157:data class InstituteAuditLogRecord(
171:fun toFirestoreMap(): Map<String, Any> = mapOf(
190:data class WhitelistedUpiApp(
200:data class UpiCryptographicChallenge(
224:sealed class UpiPaymentFsmState {
225:data object Idle : UpiPaymentFsmState()
226:data class Challenge(val challenge: UpiCryptographicChallenge) : UpiPaymentFsmState()
227:data class Dispatched(
232:data class Verifying(val challenge: UpiCryptographicChallenge) : UpiPaymentFsmState()
233:data class PendingApproval(
237:data class VerifiedPaid(
241:data class Expired(
245:data class Failed(
254:data class ParsedUpiIntentResponse(
268:object ZeroFeeUpiPaymentEngine {
332:fun resetFsmToIdle() {
340:fun markLaunchBlockedNoUpiApp(selectedPackage: String) {
351:fun computeChainedFeeRecordHash(
367:fun verifyFeeLedgerHashChain(orderedRecords: List<UpiTransactionRecord>): Boolean {
396:fun isPackageWhitelisted(packageName: String): Boolean {
404:fun detectInstalledWhitelistedUpiApps(context: Context?): List<WhitelistedUpiApp> {
428:private fun getOrProvisionHardwareHmacSecret(context: Context?): ByteArray {
461:fun resolveHardwareDeviceFingerprint(context: Context?): String {
474:fun resolveApkSignatureSha256(context: Context?): String {
510:fun computeChallengeHmacSha256(
539:suspend fun issueSignedPaymentChallenge(
663:fun buildWhitelistedLaunchIntent(
704:fun parseUpiIntentResult(data: Intent?): ParsedUpiIntentResponse {
785:suspend fun verifyIntentResultAndSubmitPending(
1045:fun extractMerchantAlertUtrAndAmount(notificationText: String): Pair<String, Long>? {
1070:fun buildOrSyncStudentLedger(
1132:fun computeNextBillingDateIso(billingDayOfMonth: Int): String {
1146:fun observeUpiTransactions(db: FirebaseFirestore): Flow<List<UpiTransactionRecord>> = callbackFlow {
1201:fun observeStudentFeesLedger(db: FirebaseFirestore): Flow<List<StudentFeesLedgerRecord>> = callbackFlow {
1247:fun observeInstituteAuditLogs(db: FirebaseFirestore): Flow<List<InstituteAuditLogRecord>> = callbackFlow {
1283:suspend fun logAuditEventInternal(
1319:private fun bytesToHex(bytes: ByteArray): String {
1327:private fun hexToBytes(hex: String): ByteArray {
```

### app/src/main/java/com/waqar/institute/utils/GlobalExceptionHandler.kt
```
37:data class RecoverableErrorEvent(
51:object GlobalExceptionHandler : Thread.UncaughtExceptionHandler {
62:private fun redactSensitive(raw: String?): String {
83:fun install() {
91:fun reportRecoverableError(source: String, throwable: Throwable) {
101:fun clearError() {
105:override fun uncaughtException(thread: Thread, throwable: Throwable) {
136:fun GracefulFallbackBoundary(
```

### app/src/main/java/com/waqar/institute/viewmodel/AdminSecurityAlertsViewModel.kt
```
21:class AdminSecurityAlertsViewModel(
42:fun triggerSimulatedOrLiveSecurityAuditAlert(
66:fun runTelemetryDiagnosticDrill(
89:fun refreshRevokedDevices() {
98:fun revokeDeviceFingerprint(
120:fun unrevokeDeviceFingerprint(
141:fun unlockStudentAiTutor(
```

### app/src/main/java/com/waqar/institute/viewmodel/PortalLoginViewModel.kt
```
23:data class PortalLoginSecurityState(
30:fun isCurrentlyLockedOut(nowMillis: Long = System.currentTimeMillis()): Boolean =
33:fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Long =
37:class PortalLoginViewModel : ViewModel() {
51:fun computeBackoffLockoutMs(failedAttempts: Int): Long {
56:fun authenticatePortalUser(
```

### app/src/main/java/com/waqar/institute/workers/InstituteBackgroundSyncWorker.kt
```
28:class InstituteBackgroundSyncWorker(
33:override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
77:fun schedulePeriodicEnterpriseSync(context: Context) {
97:fun triggerImmediateSyncNow(context: Context) {
```

### app/src/main/java/internal_compose_brahmastra/CodingSandboxCage.kt
```
13:object CodingSandboxCage {
35:data class AstScanReport(
40:sealed class CagedExecutionResult<out T> {
41:data class Success<T>(val output: T, val elapsedMs: Long) : CagedExecutionResult<T>()
42:data class BlockedByAstScanner(val violation: String) : CagedExecutionResult<Nothing>()
43:data class TimedOut(val timeoutLimitMs: Long) : CagedExecutionResult<Nothing>()
44:data class ExecutionError(val message: String) : CagedExecutionResult<Nothing>()
47:fun scanSourceCodeAst(sourceCode: String): AstScanReport {
67:suspend fun <T> executeInCoroutineCage(
```

### app/src/main/java/internal_compose_brahmastra/ComposePhantomTouchGuard.kt
```
16:object ComposePhantomTouchGuard {
18:data class TouchSecurityAudit(
31:fun evaluateMotionEventFlagsAndGeometry(
77:fun evaluateLiveMotionEvent(event: MotionEvent): TouchSecurityAudit {
110:fun Modifier.ultraSecureTouchGuard(
```

### app/src/main/java/internal_compose_brahmastra/HomomorphicLedgerGuard.kt
```
21:class HomomorphicLedgerGuard(
40:fun maskNonNegativeFeePaise(amountPaise: Long, blindingNonce: Long = SecureRandom().nextLong()): MaskedValue {
45:data class MaskedValue(
54:fun maskInteger(plainValue: Long, blindingNonce: Long = 0L): MaskedValue {
68:fun unmaskInteger(masked: MaskedValue): Long {
82:fun addHomomorphically(m1: MaskedValue, m2: MaskedValue): MaskedValue {
97:fun sealMaskedBatchWithHmac(values: List<MaskedValue>, contextTag: String): String {
110:fun verifyMaskedBatchHmac(
122:private fun resolveKeystoreHmacKey(): SecretKey {
```

### app/src/main/java/internal_compose_brahmastra/InternalShieldAutoPlug.kt
```
16:object InternalShieldAutoPlug {
18:data class InternalShieldSnapshot(
29:fun ArmInternalComposeShield(context: Context? = null): InternalShieldSnapshot {
75:fun getLedgerGuard(): HomomorphicLedgerGuard = ledgerGuard
77:fun isArmed(): Boolean = armedFlag.get()
81:fun SecureScreenWrapper(
```

### app/src/main/java/internal_compose_brahmastra/MonotonicCausalityClock.kt
```
12:object MonotonicCausalityClock {
14:data class CausalityAuditReport(
29:fun nowElapsedNanos(): Long {
35:fun recalibrateAnchor(
47:fun syncServerTimestampOffset(
59:fun isServerAnchored(): Boolean = serverAnchored
61:fun lastServerOffsetMs(): Long = lastMeasuredServerOffsetMs
67:fun verifyWallClockCausality(
85:fun persistHighWaterMark(context: android.content.Context, trustedEpochMs: Long = verifyWallClockCausality().trustedEpochMs) {
103:fun hasPersistedClockRollback(context: android.content.Context, currentWallEpochMs: Long = System.currentTimeMillis()): Boolean {
```

### app/src/main/java/internal_compose_brahmastra/RoleCapabilityGate.kt
```
31:object RoleCapabilityGate {
47:data class CapabilityToken(
55:fun bindContext(context: Context) {
59:private fun isRobolectric(): Boolean =
65:fun bindVerifiedFirebaseJwtRole(jwtRoleClaim: String?) {
69:fun clearVerifiedJwtRole() {
73:private fun isConfiguredLocalAdminEmail(email: String?): Boolean {
86:fun refreshVerifiedJwtRoleFromFirebase() {
106:private fun resolveHmacSecretKey(): SecretKey {
144:fun issueCapabilityToken(
161:fun verifyCapabilityToken(
203:private fun computeCapabilityMac(
218:fun CryptographicRoleGate(
```

### app/src/main/java/math_brahmastra_native/LorenzChaosCipher.kt
```
16:object LorenzChaosCipher {
26:fun bindContext(context: Context) {
30:data class LorenzSeedState(
36:data class ChaoticCipherPacket(
41:fun deriveSeedFromEntropy(
59:fun generateChaoticKeystream(seed: LorenzSeedState, length: Int): ByteArray {
71:fun dx(px: Double, py: Double): Double = SIGMA * (py - px)
72:fun dy(px: Double, py: Double, pz: Double): Double = px * (RHO - pz) - py
73:fun dz(px: Double, py: Double, pz: Double): Double = px * py - BETA * pz
100:fun encryptWithLorenzChaos(
125:fun decryptWithLorenzChaos(packet: ChaoticCipherPacket): String {
140:private fun buildSeedAad(seed: LorenzSeedState): ByteArray =
144:private inline fun rk4Step(
```

### app/src/main/java/math_brahmastra_native/MathShieldConnector.kt
```
15:object MathShieldConnector {
17:data class MathBrahmastraState(
24:data class MathShieldSignedEnvelope(
45:fun armMathBrahmastra(context: Context? = null): MathBrahmastraState {
80:fun ingestLiveAccelerometerBatch(samples: DoubleArray): TremorFftSentinel.TremorSpectrumReport {
88:fun isLiveTremorVerified(): Boolean = lastLiveTremorVerified
97:fun signWithMathShield(payload: String): MathShieldSignedEnvelope {
121:fun verifySignedEnvelope(envelope: MathShieldSignedEnvelope): Boolean {
156:fun scrubSessionState() {
```

### app/src/main/java/math_brahmastra_native/ShamirMemoryVault.kt
```
14:object ShamirMemoryVault {
19:data class SecretShare(
29:fun splitSecretIntoShares(
70:fun reconstructAndSign(
84:fun reconstructSecretBytes(shares: List<SecretShare>): ByteArray {
```

### app/src/main/java/math_brahmastra_native/SiliconPufEngine.kt
```
23:object SiliconPufEngine {
28:data class SiliconIntegrityResult(
35:private data class KeystoreHardwareProof(
42:private fun isRobolectric(): Boolean =
46:private fun inspectKeyHardwareBacking(privateKey: PrivateKey): Pair<Boolean, Boolean> {
62:private fun resolveHardwareKeystoreProof(): KeystoreHardwareProof? {
132:fun verifySiliconIntegrity(sampleRounds: Int = 32): SiliconIntegrityResult {
```

### app/src/main/java/math_brahmastra_native/TremorFftSentinel.kt
```
15:object TremorFftSentinel {
19:data class TremorSpectrumReport(
34:fun ingestAccelerometerEvent(ax: Float, ay: Float, az: Float) {
54:fun ingestLiveBatch(magnitudes: DoubleArray) {
67:fun hasLiveHardwareBatch(): Boolean = synchronized(bufferLock) {
71:fun clearLiveBuffer() {
83:fun analyzeLatestLiveWindow(): TremorSpectrumReport? {
99:fun computeRadix2Fft(real: DoubleArray, imag: DoubleArray) {
157:fun analyzeMicroTremorWindow(samples: DoubleArray): TremorSpectrumReport {
205:fun isGenuineHumanHand(samples: DoubleArray): Boolean =
```

### app/src/main/java/math_brahmastra_native/ZkpSchnorrAuth.kt
```
14:object ZkpSchnorrAuth {
35:data class SchnorrZeroKnowledgeProof(
43:fun deriveSecretScalar(seedSecret: String): BigInteger {
59:fun generateProof(
82:fun verifyProof(
117:fun resetReplayCacheForTests() {
121:private fun trimConsumedChallenges() {
133:private fun computeFiatShamirChallenge(
```

### app/src/main/java/quantum_physical_shield/KolmogorovTouchTopology.kt
```
16:object KolmogorovTouchTopology {
18:data class TouchKinematicSample(
27:data class KolmogorovVerdict(
34:fun evaluateMotionEvent(
55:fun evaluateTouchSample(sample: TouchKinematicSample): KolmogorovVerdict {
111:private fun cubicBSpline(u: Double): Double {
```

### app/src/main/java/quantum_physical_shield/PoincareHyperbolicVault.kt
```
18:object PoincareHyperbolicVault {
23:fun bindContext(context: Context) {
27:data class ComplexPoint(val re: Double, val im: Double) {
28:fun magnitude(): Double = hypot(re, im)
30:operator fun plus(other: ComplexPoint) = ComplexPoint(re + other.re, im + other.im)
31:operator fun minus(other: ComplexPoint) = ComplexPoint(re - other.re, im - other.im)
32:operator fun times(other: ComplexPoint) = ComplexPoint(
36:operator fun div(other: ComplexPoint): ComplexPoint {
43:fun conjugate() = ComplexPoint(re, -im)
46:data class MobiusDiskKey(val w0: ComplexPoint) {
52:data class HyperbolicVaultEntry(
61:fun applyMobiusTransform(z: ComplexPoint, key: MobiusDiskKey): ComplexPoint {
68:fun invertMobiusTransform(u: ComplexPoint, key: MobiusDiskKey): ComplexPoint {
75:private fun buildAad(keyAlias: String, mobiusKey: MobiusDiskKey): ByteArray =
79:fun sealSecretInPoincareDisk(
111:fun unsealSecretFromPoincareDisk(
```

### app/src/main/java/quantum_physical_shield/PrnuSensorFingerprint.kt
```
15:object PrnuSensorFingerprint {
17:data class PrnuAuditResult(
28:fun extractFromBitmap(
62:fun extractAndVerifyPrnu(
129:private fun computeNormalizedCrossCorrelation(a: FloatArray, b: FloatArray): Double {
```

### app/src/main/java/quantum_physical_shield/QuantumAutoPlug.kt
```
19:object QuantumAutoPlug {
21:data class QuantumShieldStatus(
32:fun autoArmQuantumShield(context: Context? = null): QuantumShieldStatus {
68:fun getLastArmedStatus(): QuantumShieldStatus? = lastStatus
70:fun evaluateTouchTopology(
83:fun verifyPrnuCameraFrame(bitmap: Bitmap): PrnuSensorFingerprint.PrnuAuditResult? {
88:fun evaluateUltrasonicLiveness(context: Context?): UltrasonicSonarLiveness.StructuredLivenessOutcome {
```

### app/src/main/java/quantum_physical_shield/ThermalClockDriftEngine.kt
```
16:object ThermalClockDriftEngine {
18:data class ThermalDriftProof(
28:fun runMicroMatrixThermalCalibration(
87:fun readHardwareThermalStatus(context: Context?): Int {
101:fun readReadableThermalZoneMaxMilliC(): Int? {
120:private fun readElapsedRealtimeNanos(): Long = runCatching {
124:private fun runMatrixMultiplyProbe(dim: Int, rounds: Int = 1): Long {
```

### app/src/main/java/quantum_physical_shield/UltrasonicSonarLiveness.kt
```
28:object UltrasonicSonarLiveness {
34:enum class SonarHardwareStatus {
41:enum class StructuredLivenessOutcome {
47:data class SonarEchoVerdict(
66:fun generateUltrasonicChirpPcm(durationSamples: Int = 480): DoubleArray {
85:fun captureAndVerifyHardwareSonar(context: Context?): SonarEchoVerdict {
214:fun evaluateHardwareSonarOutcome(context: Context?): StructuredLivenessOutcome {
220:private fun isMainThread(): Boolean =
227:fun verifySonarOrEnforceCameraLiveness(
241:fun verifyHardwareAudioOrDefer(
250:fun analyzeEchoFor3DGeometry(
```

### app/src/main/java/security_brahmastra/BehavioralBiometrics.kt
```
14:class BehavioralBiometrics(
17:data class BehavioralVector(
23:data class BehavioralAnomalyEvent(
48:private fun monotonicNowMs(): Long =
51:fun recordKeyDown(timestampMs: Long = monotonicNowMs()) {
61:fun recordKeyUp(timestampMs: Long = monotonicNowMs()) {
71:fun recordPointerMove(x: Float, y: Float) {
85:fun lockBaselineFromCurrentSamples(): BehavioralVector {
91:fun computeCurrentVector(): BehavioralVector = synchronized(sampleLock) {
102:fun evaluateRhythmDeviation(
139:fun getAnomalyEvents(): List<BehavioralAnomalyEvent> = synchronized(sampleLock) {
143:private fun computeShannonEntropy(distances: List<Double>): Double {
162:private fun <T> appendBounded(queue: ArrayDeque<T>, item: T, maxCapacity: Int) {
```

### app/src/main/java/security_brahmastra/CanaryWatermark.kt
```
16:object CanaryWatermark {
28:private fun resolveHmacKey(): javax.crypto.SecretKey {
53:private fun computeTag16(body: String): String {
65:fun injectTextCanary(
90:fun extractTextCanary(watermarkedText: String): String? {
131:fun MountCanvasCanary(
```

### app/src/main/java/security_brahmastra/HashChainState.kt
```
13:class HashChainState(
16:data class ChainStep(
32:fun recordQuestionStep(
52:fun getCurrentHeadHash(): String = headHashHex
54:fun currentHeadHashHex(): String = headHashHex
56:fun getRecordedSteps(): List<ChainStep> = steps.toList()
58:fun stepCount(): Int = steps.size
61:fun verifySelfChain(): Boolean = verifyChainProof(genesisSeedValue, steps.toList(), headHashHex)
64:fun persistChainHead(context: android.content.Context, tag: String = "default"): Boolean {
75:fun readPersistedChainHead(context: android.content.Context, tag: String = "default"): String? {
83:fun verifyChainProof(
99:private fun constantTimeEquals(a: String, b: String): Boolean =
102:private fun sha256Hex(input: String): String =
```

### app/src/main/java/security_brahmastra/HoneypotSentinel.kt
```
25:object HoneypotSentinel {
27:data class IntrusionHoneypotLog(
38:data class DecoyExamQuestion(
51:private fun isRobolectricRuntime(): Boolean =
54:fun bindContext(context: Context) {
70:fun triggerShadowMode(
108:private fun flushIncidentToFirestoreIfAuthenticated(entry: IntrusionHoneypotLog) {
134:fun getDecoyExamQuestions(): List<DecoyExamQuestion> = listOf(
147:fun buildFakeShadowSubmissionConfirmation(examId: String, studentId: String): Map<String, Any> = mapOf(
155:fun getIntrusionHoneypotLogs(): List<IntrusionHoneypotLog> = appendOnlyHoneypotLogs.toList()
157:fun resetForTests() {
```

### app/src/main/java/security_brahmastra/PowChallenge.kt
```
11:object PowChallenge {
24:fun issueChallengeNonce(ttlMs: Long = DEFAULT_NONCE_TTL_MS): String {
40:fun isIssuedNonceValid(nonce: String): Boolean {
49:data class PowSolution(
56:fun toHeaderValue(): String = "$nonce:$difficulty:$counterSuffix:$hashHex"
63:fun solvePoWChallenge(
104:fun verifyPoWHeader(
143:fun resetReplayCacheForTests() {
147:private fun trimConsumedNonces() {
160:private fun hasLeadingZeroHexNibbles(bytes: ByteArray, nibbles: Int): Boolean {
```

### app/src/main/java/security_brahmastra/SecurityBridge.kt
```
11:object SecurityBridge {
13:data class ShieldSessionContext(
21:data class WrappedExamSubmission(
35:fun initBrahmastraShield(
57:fun recordAnsweredQuestionInChain(
69:fun currentHashChainHead(): String = activeHashChain.getCurrentHeadHash()
71:fun verifyHashChainIntegrity(): Boolean = activeHashChain.verifySelfChain()
73:fun verifyCanaryPayload(text: String): String? = CanaryWatermark.extractTextCanary(text)
78:fun buildExamTelemetryMetadata(): Map<String, Any> {
90:fun wrapExamSubmission(
109:fun wrapExamSubmissionWithFreshNonce(
129:fun getBehavioralProfiler(): BehavioralBiometrics = behavioralProfiler
```

### security-gateway/src/main/kotlin/com/institute/gateway/EnclaveClient.kt
```
17:data class SealedEnvelopeDto(
26:data class SealedRequest(
32:data class FaceVerifyRequest(
38:data class EnclaveVerifyPayload(
45:data class FaceVerifyResponse(
54:class PqcKeyring(keys: List<HybridKem.RecipientPrivate> = emptyList()) {
58:fun get(kid: String): HybridKem.RecipientPrivate? = keysByKid[kid]
60:fun hasKeys(): Boolean = keysByKid.isNotEmpty()
68:class PqcEnvelopeService(
74:fun openVerified(
116:interface FaceTemplateRepository {
117:fun upsert(userId: String, kid: String, sealedJson: String)
118:fun find(userId: String): Pair<String, String>?
121:class InMemoryFaceTemplateRepository : FaceTemplateRepository {
124:override fun upsert(userId: String, kid: String, sealedJson: String) {
128:override fun find(userId: String): Pair<String, String>? = store[userId]
131:class PostgresFaceTemplateRepository(private val ds: DataSource) : FaceTemplateRepository {
132:override fun upsert(userId: String, kid: String, sealedJson: String) {
152:override fun find(userId: String): Pair<String, String>? {
165:interface EnclaveVerifier {
166:suspend fun verifyFace(req: FaceVerifyRequest, principal: Principal): FaceVerifyResponse
169:class EnclaveClient(
173:override suspend fun verifyFace(req: FaceVerifyRequest, principal: Principal): FaceVerifyResponse {
```

### security-gateway/src/main/kotlin/com/institute/gateway/Enroll.kt
```
26:data class ChallengeResponse(
32:data class EnrollRequest(
41:data class EnrollResponse(
47:interface ChallengeStore {
48:fun issue(ttlSec: Long = 300L): String
49:fun consume(nonce: String): Boolean
52:class InMemoryChallengeStore(
58:override fun issue(ttlSec: Long): String {
65:override fun consume(nonce: String): Boolean {
71:interface DeviceRepository {
72:fun find(deviceId: String): EnrolledDevice?
73:fun findByThumbprint(pubkeyJkt: String): EnrolledDevice?
74:fun upsert(device: EnrolledDevice): EnrolledDevice
75:fun touchLastSeen(deviceId: String, at: Instant = Instant.now())
76:fun revoke(deviceId: String, at: Instant = Instant.now()): Boolean
77:fun resetUserDevices(userId: String, at: Instant = Instant.now()): Int
80:class InMemoryDeviceRepository : DeviceRepository {
83:override fun find(deviceId: String): EnrolledDevice? = byId[deviceId]
85:override fun findByThumbprint(pubkeyJkt: String): EnrolledDevice? =
88:override fun upsert(device: EnrolledDevice): EnrolledDevice {
99:override fun touchLastSeen(deviceId: String, at: Instant) {
103:override fun revoke(deviceId: String, at: Instant): Boolean {
108:override fun resetUserDevices(userId: String, at: Instant): Int {
124:class PostgresDeviceRepository(private val ds: DataSource) : DeviceRepository {
125:override fun find(deviceId: String): EnrolledDevice? {
155:override fun findByThumbprint(pubkeyJkt: String): EnrolledDevice? {
184:override fun upsert(device: EnrolledDevice): EnrolledDevice {
220:override fun touchLastSeen(deviceId: String, at: Instant) {
231:override fun revoke(deviceId: String, at: Instant): Boolean {
242:override fun resetUserDevices(userId: String, at: Instant): Int {
255:data class VerifiedAttestation(
263:object AttestationVerifier {
273:fun verify(
398:private data class RootOfTrust(
403:private data class AttestationApplicationId(
408:private fun extractRootOfTrust(authList: ASN1Sequence): RootOfTrust? {
421:private fun extractAttestationApplicationId(authList: ASN1Sequence): AttestationApplicationId? {
454:fun readExpectedReleaseCertSha256FromEnv(): Set<String> =
457:private fun extractPatchLevel(authList: ASN1Sequence): Int? {
```

### security-gateway/src/main/kotlin/com/institute/gateway/FgaClient.kt
```
13:data class TupleKey(
20:data class CheckReq(
26:data class CheckRes(
30:interface AuthorizationChecker {
31:suspend fun check(user: String, relation: String, obj: String): Boolean
34:class FgaClient(
41:override suspend fun check(user: String, relation: String, obj: String): Boolean = try {
```

### security-gateway/src/main/kotlin/com/institute/gateway/Gate.kt
```
30:data class GatewayTokenClaims(
37:interface GatewayJwtService {
38:fun issue(userId: String, deviceId: String, cnfJkt: String, ttlSec: Long = 600L): Pair<String, Long>
39:fun verify(token: String): GatewayTokenClaims
42:class HmacGatewayJwtService(
53:override fun issue(userId: String, deviceId: String, cnfJkt: String, ttlSec: Long): Pair<String, Long> {
71:override fun verify(token: String): GatewayTokenClaims {
98:interface UpstreamTokenVerifier {
99:fun verifyUserId(idToken: String): String
102:class FirebaseJwksTokenVerifier(
113:override fun verifyUserId(idToken: String): String {
128:interface ReplayNonceStore {
129:fun recordIfFresh(nonce: String): Boolean
132:class InMemoryReplayNonceStore(
138:override fun recordIfFresh(nonce: String): Boolean {
145:class PostgresReplayNonceStore(private val ds: DataSource) : ReplayNonceStore {
146:override fun recordIfFresh(nonce: String): Boolean {
158:class DpopVerifier(
168:fun verify(
219:internal fun constantTimeEquals(a: String, b: String): Boolean {
226:class RiskEngine {
229:fun assess(userId: String, device: EnrolledDevice, remoteIp: String): Map<String, String> {
243:data class AuditEntry(
254:interface AuditLogger {
255:fun log(
267:class InMemoryAuditLogger : AuditLogger {
271:override fun log(
285:class PostgresAuditLogger(private val ds: DataSource) : AuditLogger {
286:override fun log(
320:data class GatewayRateLimitStatus(
327:interface GatewayRateLimiter {
328:fun checkAndConsume(bucketKey: String, nowMs: Long = System.currentTimeMillis()): GatewayRateLimitStatus
339:class InMemoryGatewayRateLimiter(
345:private data class Bucket(val count: Int, val windowStartMs: Long, val blockedUntilMs: Long)
351:private fun lockFor(bucketKey: String): Any =
354:override fun checkAndConsume(bucketKey: String, nowMs: Long): GatewayRateLimitStatus {
389:class PostgresGatewayRateLimiter(
400:override fun checkAndConsume(bucketKey: String, nowMs: Long): GatewayRateLimitStatus {
489:class Deps(
508:suspend fun ApplicationCall.gate(d: Deps, p: Policy): Principal {
```

### security-gateway/src/main/kotlin/com/institute/gateway/IntegrityVerifier.kt
```
17:data class DecodeIntegrityRequest(
22:data class RequestDetailsPayload(
28:data class AppIntegrityPayload(
37:data class DeviceIntegrityPayload(
42:data class TokenPayloadExternal(
49:data class DecodeIntegrityResponse(
53:interface PlayIntegrityDecoder {
54:suspend fun decode(integrityToken: String): TokenPayloadExternal?
57:class GooglePlayIntegrityDecoder(
67:override suspend fun decode(integrityToken: String): TokenPayloadExternal? {
87:class IntegrityVerifier(
124:suspend fun tierFor(
198:fun fallbackDeviceBaseline(device: EnrolledDevice): Tier = when (device.attestationLevel) {
204:fun parseExpectedReleaseCertSha256(raw: String): Set<String> =
209:fun normalizeCertSha256(raw: String?): String? {
231:enum class AttestationLevel {
237:data class EnrolledDevice(
```

### security-gateway/src/main/kotlin/com/institute/gateway/Main.kt
```
40:data class ErrorResponse(val error: String, val status: Int)
43:data class SessionExchangeRequest(
49:data class SessionExchangeResponse(
56:data class AuthzCheckRequest(
62:data class AuthzCheckResponse(
67:data class ShadowStatusResponse(
75:fun Application.securityGatewayModule(deps: Deps) {
340:private fun createDataSourceIfConfigured(): DataSource? {
352:fun main() {
```

### security-gateway/src/main/kotlin/com/institute/gateway/Policy.kt
```
5:enum class Tier {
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
7:class SecurityInitializer : Initializer<SecurityKit> {
8:override fun create(context: Context): SecurityKit {
28:override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
30:private fun safeDecodeBase64(raw: String): ByteArray {
```

### security/src/main/kotlin/com/institute/security/SecurityKit.kt
```
9:object SecurityKit {
22:internal fun init(ctx: Context, cfg: SecurityConfig) {
27:fun isInitialized(): Boolean = ::appContext.isInitialized && ::config.isInitialized
```

### security/src/main/kotlin/com/institute/security/authz/AuthzClient.kt
```
13:class AuthzClient(
18:private data class Entry(val allowed: Boolean, val at: Long)
26:suspend fun can(relation: String, obj: String): Boolean = withContext(Dispatchers.IO) {
59:fun clear() = cache.clear()
```

### security/src/main/kotlin/com/institute/security/device/DeviceKeyManager.kt
```
14:object DeviceKeyManager {
17:private fun keyStore(): KeyStore =
20:fun hasKey(): Boolean = runCatching { keyStore().containsAlias(ALIAS) }.getOrDefault(false)
27:fun ensureKey(attestationChallenge: ByteArray): Boolean {
31:fun buildSpec(strongBox: Boolean): KeyGenParameterSpec =
60:fun attestationChain(): List<String> = runCatching {
66:fun publicKey(): ECPublicKey =
69:fun sign(data: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run {
75:fun clearKey() {
```

### security/src/main/kotlin/com/institute/security/device/DpopSigner.kt
```
8:object DpopSigner {
12:internal fun b64u(bytes: ByteArray): String {
38:internal fun fix32(bytes: ByteArray): ByteArray {
47:fun jwk(publicKey: ECPublicKey = DeviceKeyManager.publicKey()): JSONObject {
57:fun jwkThumbprint(publicKey: ECPublicKey = DeviceKeyManager.publicKey()): String {
66:internal fun derToRaw(der: ByteArray): ByteArray {
84:fun proof(
```

### security/src/main/kotlin/com/institute/security/device/IntegrityProvider.kt
```
9:class IntegrityProvider(
16:suspend fun prepare() {
31:suspend fun token(requestHash: String): String {
41:suspend fun tokenOrNull(requestHash: String): String? =
45:fun computeRequestHash(action: String, objectId: String, timestampSec: Long, nonce: String): String {
```

### security/src/main/kotlin/com/institute/security/net/SecureHttp.kt
```
15:object SecureHttp {
17:fun buildPinnedClient(cfg: SecurityConfig): OkHttpClient {
45:fun build(cfg: SecurityConfig): OkHttpClient {
54:class DpopInterceptor(
60:override fun intercept(chain: Interceptor.Chain): Response {
```

### security/src/main/kotlin/com/institute/security/net/SessionManager.kt
```
20:object SessionManager {
40:private fun bootstrapClient(cfg: SecurityConfig): OkHttpClient =
47:suspend fun accessToken(): String = mutex.withLock {
73:private fun ensureEnrolled(client: OkHttpClient, base: String, upstreamIdToken: String): String {
123:private fun exchangeSession(
150:fun clear() {
156:internal fun setCachedForTest(token: String?, deviceId: String?, expiresAtEpochMs: Long, client: OkHttpClient? = null) {
```

### security/src/main/kotlin/com/institute/security/pqc/SecureEnvelope.kt
```
8:object SecureEnvelope {
12:internal fun encodeBase64(bytes: ByteArray): String {
36:fun sealFor(
59:fun sealFor(
```

### shared-crypto/src/main/kotlin/com/institute/crypto/HybridKem.kt
```
26:object HybridKem {
30:class RecipientPublic(
36:class RecipientPrivate(
42:class Sealed(
51:fun generateRecipient(kid: String): Pair<RecipientPublic, RecipientPrivate> {
74:fun seal(plain: ByteArray, aad: ByteArray, to: RecipientPublic): Sealed {
105:fun open(s: Sealed, aad: ByteArray, me: RecipientPrivate): ByteArray {
128:private fun derive(
147:private fun gcm(
```

## Cloud Functions (JavaScript)

### functions/index.js
```
53:function computeResultReleaseAtMs(submittedAtMs) {
123:function applySecurityHeaders(res) {
131:function normalizeUsername(raw) {
138:function canonicalizePromptForCache(featureType, languageCode, prompt) {
152:function computeCanonicalSha256(featureType, languageCode, prompt) {
157:function isSecurityAttackPrompt(prompt) {
163:function isCasualChitChatOrOffTopic(prompt) {
172:function resolveAuthoritativeRole(decodedToken) {
184:function constantTimeHexEquals(expectedHex, actualHex) {
191:function constantTimeStringEquals(expectedStr, actualStr) {
198:function verifyPbkdf2Hex(password, saltHex, expectedHashHex) {
228:function normalizeAdminUsername(raw) {
232:function derivePortalAuthSecret(cleanPassword) {
239:function toPortalAuthEmail(cleanUsername) {
243:async function syncFirebaseAuthPortalUser({
312:function validateAdminRotationInput(body) {
322:function validateFirstRunAdminInput(body) {
341:function computeAdminPasswordHashes(password, saltHex) {
355:function isAdminAuthorized(decodedToken, userData) {
362:function adminAlreadyProvisioned(activeAdminDocs) {
366:async function findActiveAdminCredentials(db) {
380:function sanitizeDocKey(raw, maxLen = 120) {
387:function canonicalizeJson(value) {
398:async function assertDeviceNotRevoked(db, req) {
428:function rejectIfDeviceCheckUnavailable(revCheck, res) {
442:async function verifyAppCheckBestEffort(req, functionName) {
462:function verifySideloadAppCertHeader(req) {
486:function decodeBase64UrlToBuffer(b64url) {
492:function validateDpopClaims(payload, method, targetPath, nowSec = Math.floor(Date.now() / 1000), bodyDigest = "", requestHost = "") {
544:async function verifyDpopProof(req, db, uid) {
670:function credentialSupportsRole(credData, requestedRole) {
685:async function checkAndConsumeServerRateLimit(bucketKey, maxRequests = RATE_LIMIT_MAX_REQUESTS, nowMs = Date.now()) {
762:function buildGroqEndpointUrl(cfGatewayUrl) {
776:function buildWorkersAiEndpointUrl(cfGatewayUrl, modelId) {
784:function buildUpstreamHeaders(groqKey, cfToken, useGateway) {
798:function inspectGroqRateHeadersAndMarkCooldown(modelName, response) {
829:async function evaluatePromptGuardServer(userPrompt, groqKey, cfGatewayUrl, cfToken) {
879:async function recordSecurityStrikeAndLockIfRepeated(db, studentUid, username, reason, promptSnippet) {
929:async function checkAndConsumeDailyStudentQuota(db, studentUid) {
995:async function handleFirstRunAdminSetup(req, res) {
1206:async function handleRotateAdminPortalCredentials(req, res) {
1403:exports.setupFirstRunAdmin = onRequest(
1419:exports.issuePortalCustomToken = onRequest(
1677:exports.rotateAdminPortalCredentials = onRequest(
1704:exports.streamInstituteAiTutor = onRequest(
2108:function stripCorrectOptionIndex(paperJson) {
2138:exports.startExamSession = onRequest(
2353:function haversineMeters(lat1, lon1, lat2, lon2) {
2367:function verifyAttendanceQrPayload(qrPayload, key, nowMs = Date.now()) {
2402:exports.markQrAttendance = onCall(
2507:function evaluateAuthoritativeExamGrading(masterAnswers, submittedAnswers, configuredTotalMarks, configuredPassingMarks) {
2578:exports.gradeExamSubmission = onRequest(
2788:exports.sealAuditChainEvent = onRequest(
2921:exports.verifyAuditHashChain = onRequest(
3060:async function allocateStudentRegistrationNumber(db) {
3083:exports.issueStudentRegistrationNumber = onCall(
```

## MCP orchestrator (TypeScript)

### mcp-orchestrator/src/catalog/buildCatalog.ts
```
13:function readIfExists(p: string): string {
21:export function buildCatalog(opts: {
42:function main(): void {
```

### mcp-orchestrator/src/catalog/parseAwesomeLists.ts
```
8:export type CatalogKind = "cybersecurity" | "utility";
10:export interface CatalogEntry {
29:export const UTILITY_CATEGORY_ANCHORS = [
115:function stripEmojis(s: string): string {
122:function parseEntryLine(line: string, category: string, categoryAnchor: string, source: string): CatalogEntry | null {
165:function escapeRe(s: string): string {
169:function wordMatch(hay: string, kw: string): boolean {
173:function prefixMatch(hay: string, kw: string): boolean {
177:function classifyKinds(name: string, description: string, anchor: string, category: string): CatalogKind[] {
189:export function parseAwesomeMcpServers(markdown: string, source: string): CatalogEntry[] {
193:export function parseAwesomeLlmApps(markdown: string, source: string): CatalogEntry[] {
197:function parseMarkdownList(markdown: string, source: string): CatalogEntry[] {
217:function slugify(s: string): string {
224:export interface CatalogFilter {
231:export function filterCatalog(entries: CatalogEntry[], filter: CatalogFilter): CatalogEntry[] {
246:export function scanLlmAppsDir(
300:function defaultReadDir(p: string): string[] {
303:function defaultIsDir(p: string): boolean {
310:function defaultExists(p: string): boolean {
```

### mcp-orchestrator/src/firstparty/projectAgents.ts
```
8:export const WCI_ANDROID_PT_AGENT: Agent = {
27:export const WCI_SECURITY_GATEWAY_AGENT: Agent = {
38:export const WCI_UTILITY_AGENT: Agent = {
50:export function registerFirstPartyAgents(o: { registerAgent: (a: Agent) => void }): void {
```

### mcp-orchestrator/src/index.ts
```
24:function configDir(): string {
28:function auditPath(): string {
35:function loadPolicy(): ToolPolicy {
66:export function policyStatus(): { policyFile: string | null; policyOk: boolean } {
70:function loadCatalog(): CatalogEntry[] {
80:async function buildRuntime() {
119:async function main(): Promise<void> {
```

### mcp-orchestrator/src/orchestrator/Orchestrator.ts
```
12:export type AgentKind = "cybersecurity" | "utility" | "first-party" | "mcp-backed";
14:export interface Agent {
31:export interface ToolCall {
37:export interface OrchestratorResult {
48:export interface RunRequest {
58:export type Dispatcher = (agent: Agent, call: ToolCall) => Promise<{ ok: boolean; content?: unknown; error?: string }>;
60:function canon(s: string): string {
64:export function isAgentToolAllowed(agent: Agent, call: ToolCall): boolean {
73:export function routeToAgent(task: string, agents: Agent[]): Agent {
92:export class Orchestrator {
```

### mcp-orchestrator/src/registry/ServerRegistry.ts
```
22:export const ServerConfigSchema = z.object({
36:export type ServerConfig = z.infer<typeof ServerConfigSchema>;
38:export interface NamespacedTool {
49:export interface CallToolResult {
56:export type TransportFactory = (cfg: ServerConfig) => Promise<Transport> | Transport;
57:export type AuditSink = (e: AuditEventInput) => Promise<unknown> | unknown;
59:function sanitizeId(id: string): string {
63:export function namespaceTool(server: string, tool: string): string {
68:export function buildScopedEnv(
82:export function resolveScopedEnv(cfg: ServerConfig, processEnv: NodeJS.ProcessEnv | Record<string, string | undefined>): Record<string, string> {
99:function assertSafeCommand(command: string, args: string[]): void {
110:export function defaultTransportFactory(processEnv: NodeJS.ProcessEnv | Record<string, string | undefined> = process.env): TransportFactory {
127:interface Connection {
134:export class ServerRegistry {
```

### mcp-orchestrator/src/security/audit.ts
```
13:export interface AuditEvent {
27:export type AuditEventInput = Omit<AuditEvent, "seq" | "ts" | "prevHash" | "hash"> & Record<string, unknown>;
31:function canonical(v: unknown): string {
35:function sortKeys(v: unknown): unknown {
47:function hashEntry(prevHash: string, body: Omit<AuditEvent, "hash">): string {
51:export class AuditLog {
127:function safeEqual(a: string, b: string): boolean {
134:export function verifyChain(
```

### mcp-orchestrator/src/security/policy.ts
```
7:export type ToolRisk = "low" | "medium" | "high" | "critical";
9:export interface ToolPolicy {
22:export interface ToolRequest {
33:export function classifyToolRisk(tool: string): ToolRisk {
46:function isReadOnly(tool: string): boolean {
54:function canon(s: string): string {
59:export function matchPattern(patternIn: string, keyIn: string): boolean {
69:function escapeRe(s: string): string {
73:function matchAny(patterns: string[] | undefined, key: string): boolean {
78:export function isToolAllowed(policy: ToolPolicy, req: ToolRequest): boolean {
86:function isToolAllowedInner(policy: ToolPolicy, req: ToolRequest): boolean {
116:export const DEFAULT_POLICY: ToolPolicy = {
```

### mcp-orchestrator/src/security/secrets.ts
```
13:export class SecretError extends Error {
21:export const SECRET_NAME_RE = /(KEY|TOKEN|SECRET|PASSWORD|PASSWD|CREDENTIAL|PRIVATE|PEPPER|APIKEY|API_KEY|AUTH|SESSION)/i;
24:export const SAFE_BASE_ENV_KEYS = [
47:export function parseDotEnv(src: string): Record<string, string> {
68:export interface LoadDotEnvResult {
77:export function loadDotEnv(path: string, env: NodeJS.ProcessEnv = process.env): LoadDotEnvResult {
102:export function interpolateEnv(
148:function resolveVar(
162:export function redactSecrets(text: string, secrets: Iterable<string>): string {
173:export function collectSecretValues(env: NodeJS.ProcessEnv | Record<string, string | undefined>): string[] {
184:export function stripSecretKeys<T>(value: T): T {
188:function stripSecretKeysInner(value: unknown, seen: WeakSet<object>): unknown {
```

### mcp-orchestrator/src/server.ts
```
13:export interface ServerDeps {
27:function text(payload: unknown) {
31:function ok(payload: unknown) {
35:function fail(error: string, extra?: unknown) {
39:export function createServer(deps: ServerDeps): McpServer {
```

## Native C++20 (JNI exports & core functions)

### app/src/main/cpp/FridaShieldDetector.cpp
```
34:bool scanMapsForFridaOrXposed(int& outFlags) noexcept {
71:bool scanTaskThreadsForFridaLoop(int& outFlags) noexcept {
99:bool scanProcNetTcpForPort(const char* procNetPath) noexcept {
127:bool probeFridaLocalhostPort() noexcept {
134:Java_com_waqar_institute_security_AntiHookManager_nativeScanFridaAndHooks
```

### app/src/main/cpp/KernelIntegrityDaemon.cpp
```
30:uint32_t computeCrc32Bytes(const uint8_t* data, size_t length) noexcept {
43:uint32_t flattenedSecurityKernelBlock(uint32_t inputSeed) noexcept {
79:uint32_t measureCurrentCodeSegmentCrc32() noexcept {
86:bool containsCaseInsensitive(const char* haystack, size_t len, const char* needle) noexcept {
102:static inline long raw_sys_read_eintr(int fd, void* buf, size_t count) noexcept {
110:bool detectRawSyscallTracerPid() noexcept {
144:void wciKernelMicroChunkPace() noexcept {
149:void wciKernelBackgroundScheduling() noexcept {
170:bool detectRawSyscallInjectedMaps() noexcept {
212:bool detectDbiInstructionTimingSpike() noexcept {
236:void startBackgroundIntegrityDaemon() noexcept {
262:Java_com_waqar_institute_security_AppSelfHealingManager_nativeStartKernelIntegrityDaemon
269:Java_com_waqar_institute_security_AppSelfHealingManager_nativeVerifyExecutableSegmentCrc32
288:Java_com_waqar_institute_security_AppSelfHealingManager_nativeDetectDbiTimingAnomaly
```

### app/src/main/cpp/MicroVmExamSandboxEngine.cpp
```
11:Java_com_waqar_institute_sandbox_MicroVmExamSandboxManager_nativeEnterMicroVmExamSandbox
```

### app/src/main/cpp/MobileFaceNetCosineMatcher.cpp
```
9:static inline void zeroizeFloatVec(std::vector<float>& v) noexcept {
19:void normalizeL2Vector(float* vec, size_t len) noexcept {
36:float computeCosineSimilarity128D(const float* vecA, const float* vecB, size_t len) noexcept {
64:Java_com_waqar_institute_biometric_FaceBiometricVerificationEngine_nativeComputeCosineSimilarity
96:Java_com_waqar_institute_biometric_FaceBiometricVerificationEngine_nativeNormalizeEmbedding
```

### app/src/main/cpp/NativeMemoryVaultGuard.cpp
```
23:Java_com_waqar_institute_security_NativeSecurityBridge_nativeArmAntiMemoryDumpVault
```

### app/src/main/cpp/OllvmControlFlowEngine.cpp
```
80:Java_com_waqar_institute_security_PlayIntegrityEnforcer_nativeComputeOllvmFlattenedDigest
```

### app/src/main/cpp/PolymorphicShieldEngine.cpp
```
57:Java_com_waqar_institute_security_BytecodeMutator_nativeVerifyInstructionPointerFlow
66:Java_com_waqar_institute_security_BytecodeMutator_nativePolymorphicTransform
```

### app/src/main/cpp/TamperTrapDaemon.cpp
```
105:Java_com_waqar_institute_security_EnterpriseRaspShield_nativeVerifyMemoryIntegrity
114:Java_com_waqar_institute_security_EnterpriseRaspShield_nativeComputeRuntimeSignatureMask
```

### app/src/main/cpp/VmBytecodeInterpreter.cpp
```
23:constexpr uint64_t splitMix64(uint64_t x) noexcept {
30:void secureZeroMemory(void* ptr, size_t len) noexcept {
39:bool isTracerAttachedInVm() noexcept {
76:constexpr uint32_t sha256RotR(uint32_t x, uint32_t n) noexcept { return (x >> n) | (x << (32 - n)); }
96:void sha256Transform(Sha256Ctx& ctx, const uint8_t* data) noexcept {
123:void sha256Init(Sha256Ctx& ctx) noexcept {
129:void sha256Update(Sha256Ctx& ctx, const uint8_t* data, size_t len) noexcept {
140:void sha256Final(Sha256Ctx& ctx, uint8_t out[32]) noexcept {
155:void sha256Once(const uint8_t* data, size_t len, uint8_t out[32]) noexcept {
159:void hmacSha256(const uint8_t* key, size_t keyLen, const uint8_t* msg, size_t msgLen, uint8_t out[32]) noexcept {
171:bool constantTimeEqual32(const uint8_t* a, const uint8_t* b) noexcept {
308:Java_com_waqar_institute_security_BinaryVirtualizationBridge_executeVirtualizedCheck
```

### app/src/main/cpp/ZeroCopyIpcRingEngine.cpp
```
25:SharedZeroCopyRingBuffer* getOrMapZeroCopyRing() noexcept {
56:Java_com_waqar_institute_ipc_ZeroCopyIpcRingManager_nativePublishZeroCopyFrame
```

### app/src/main/cpp/native-security.cpp
```
75:static inline void secureZeroMemory(void* ptr, size_t len) noexcept {
112:void wciSetUiFrameBusyInternal(bool busy) noexcept {
117:void wciMicroChunkPace() noexcept {
123:void wciApplyBackgroundNativeScheduling() noexcept {
141:void wciPinBackgroundScannerToEfficiencyCore() noexcept {
156:static bool scanKernelMapsAndTracerForHooks(bool checkExtendedTokens = true) noexcept {
211:int evaluateRaspStateMachine() noexcept {
279:void sha256Transform(Sha256Context& ctx, const uint8_t data[64]) noexcept {
331:void sha256Init(Sha256Context& ctx) noexcept {
344:void sha256Update(Sha256Context& ctx, const uint8_t* data, size_t len) noexcept {
366:void sha256Final(Sha256Context& ctx, uint8_t outHash[32]) noexcept {
394:int detectHypervisorAndEmulationFlags() noexcept {
473:bool scanThreadsForFridaAndZygisk() noexcept {
507:bool inspectInlineHooksAndTrampolines() noexcept {
518:static bool bufferContainsBytes(const uint8_t* haystack, size_t haystackLen, const char* needle, size_t needleLen) noexcept {
530:bool verifyApkDexAndSignatureDigest(const char* apkPath, bool isDebuggableBuild) noexcept {
672:uint64_t computeCodeSegmentChecksum() noexcept {
683:bool verifyInRamTextSegmentChecksum() noexcept {
693:bool verifyAndMutatePolymorphicState() noexcept {
708:static void* antiTamperWatchdogLoop(void*) noexcept {
727:void startPtraceDebuggerWatchdogThread() noexcept {
745:static bool verifyPinnedSigningMetadata(JNIEnv* env, jobject context) noexcept {
783:static bool verifyApkWithContext(JNIEnv* env, jobject context) noexcept {
855:static jboolean JNICALL native_verifyEnvironment(JNIEnv* env, jobject /* thizOrCls */, jobject context) {
863:static jbyteArray JNICALL native_deriveKeyMaterial(JNIEnv* env, jobject /* thizOrCls */) {
873:static void JNICALL native_startDebuggerWatchdog(JNIEnv* /* env */, jobject /* thiz */) {
877:static jint JNICALL native_detectHypervisorAndEmulation(JNIEnv* /* env */, jobject /* thiz */) {
881:static jboolean JNICALL native_inspectInlineFunctionHooks(JNIEnv* /* env */, jobject /* thiz */) {
889:static jboolean JNICALL native_verifySelfHealingCodePolymorphism(JNIEnv* /* env */, jobject /* thiz */) {
893:static jint JNICALL native_evaluateNativeRaspFlags(JNIEnv* /* env */, jobject /* thiz */) {
897:static jbyteArray JNICALL native_deriveTrustZoneBoundKeyMask(JNIEnv* env, jobject /* thiz */, jbyteArray hardwareSeed) {
908:static void JNICALL native_setUiFrameBusy(JNIEnv* /* env */, jobject /* thiz */, jboolean busy) {
912:static void JNICALL native_setHighSecurityExamWatchdogMode(JNIEnv* /* env */, jobject /* thiz */, jboolean active) {
921:static jint JNICALL native_scanFridaAndHooks(JNIEnv* /* env */, jobject /* thiz */) {
938:std::string normalizeHexLower(const char* raw) noexcept {
953:bool constantTimeHexEquals(const std::string& a, const std::string& b) noexcept {
964:static jboolean JNICALL native_verifyReleaseSigningCertPin(JNIEnv* env, jobject /* thiz */, jstring runtimeCertHexStr) {
981:static jstring JNICALL native_unshieldNative(JNIEnv* env, jobject /* thiz */, jbyteArray encodedBytes, jint keyMask) {
1051:static jboolean JNICALL native_verifyMemoryIntegrity(JNIEnv* /* env */, jobject /* thiz */) {
1058:static jint JNICALL native_computeRuntimeSignatureMask(JNIEnv* /* env */, jobject /* thiz */, jlong seedNonce) {
1068:static jboolean JNICALL native_isRuntimeTamperDetected(JNIEnv* /* env */, jobject /* thiz */) {
1090:RegisterNatives verifyEnvironmentIntegrity (Landroid/content/Context;)Z
1091:RegisterNatives deriveKeyMaterial ()[B
1105:RegisterNatives verifyApkIntegrity (Landroid/content/Context;)Z
1106:RegisterNatives startDebuggerWatchdog ()V
1107:RegisterNatives detectHypervisorAndEmulation ()I
1108:RegisterNatives inspectInlineFunctionHooks ()Z
1109:RegisterNatives verifySelfHealingCodePolymorphism ()Z
1110:RegisterNatives setHighSecurityExamWatchdogMode (Z)V
1111:RegisterNatives isRuntimeTamperDetected ()Z
1112:RegisterNatives verifyReleaseSigningCertPin (Ljava/lang/String;)Z
1113:RegisterNatives nativeSetUiFrameBusy (Z)V
1125:RegisterNatives evaluateNativeRaspFlags ()I
1137:RegisterNatives deriveTrustZoneBoundKeyMask ([B)[B
1149:RegisterNatives unshieldNative ([BI)Ljava/lang/String;
1161:RegisterNatives nativeScanFridaAndHooks ()I
1173:RegisterNatives nativeVerifyMemoryIntegrity ()Z
1174:RegisterNatives nativeComputeRuntimeSignatureMask (J)I
```

