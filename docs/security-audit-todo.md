# Security Audit TODO — Waqar Institute ERP Secure

Goal: review every security surface with its real logic, attack it with tests, fix what breaks, re-test until green.
Rule: no unverified PASS. Every item gets evidence (file:line, test output) or stays FAIL/NOT TESTED.

## Test runtimes available
- [ ] Node: `node --test functions/test/security_adversarial.test.js`
- [ ] Node: mcp-orchestrator tests (pnpm)
- [ ] Firestore rules: firebase emulator + rules unit tests (firebase CLI + Java present)
- [ ] Kotlin: `./gradlew :security:testDebugUnitTest` / `:app:testDebugUnitTest` (Gradle cache present)
- [ ] Native C++: compile `app/src/main/cpp/tests/*` with clang++ if available
- [ ] Authz: OpenFGA model test (needs docker/openfga CLI)

## A. Firestore rules (firestore.rules, 1124 lines)
- [ ] A1 Role/admin helpers: `isBootstrappedAdminEmail`, `isAdmin`, `role()` token trust, `currentUserRole`
- [ ] A2 `users` create/update: role escalation, unknown fields, linkedEntityId tamper
- [ ] A3 `portalCredentials`: admin-only read/write, hash exposure
- [ ] A4 Marks/attendance/fees: student/teacher/parent cross-account writes
- [ ] A5 Exams/questions/answers: answer leakage, grading tamper
- [ ] A6 Tenant/collection wildcard: default-deny, list abuse, cost limits
- [ ] A7 Field validators: type/size/range/time checks, unknown keys (`hasOnly`)
- [ ] A8 Rule attack tests on emulator (student/teacher/parent/admin personas)
- [ ] A9 Fix what breaks + rerun

## B. Cloud Functions (functions/index.js, 2763 lines)
- [ ] B1 Auth: `verifyIdToken`, role resolution, admin checks on every handler
- [ ] B2 Rate limiting: transaction, fallback buckets, key collisions, fail-open
- [ ] B3 Input validation: unknown fields, length, type, injection
- [ ] B4 AI tutor: prompt injection, secret leakage, cost abuse
- [ ] B5 Exam session + grading: server-authoritative, HMAC, replay
- [ ] B6 Audit chain seal/verify: hash chain forgery, truncation
- [ ] B7 Registration number: callable envelope, uniqueness, race
- [ ] B8 Custom token issue: credential verification, user enumeration, brute force
- [ ] B9 Adversarial tests + fixes

## C. Security module (security/src/main/kotlin)
- [ ] C1 DpopSigner: nonce/replay, alg confusion, key binding
- [ ] C2 SessionManager: expiry, revocation, race, storage
- [ ] C3 SecureHttp: pinning, hostname verification, redirects, header leakage
- [ ] C4 AuthzClient: fail-closed, caching, token parse
- [ ] C5 SecureEnvelope / HybridKem (shared-crypto): KEM/KDF correctness, tamper detection, key reuse
- [ ] C6 DeviceKeyManager: StrongBox fallback, key attestation, alias collisions
- [ ] C7 IntegrityProvider: fail-open paths
- [ ] C8 Tests + fixes

## D. App security classes (app/src/main/java)
- [ ] D1 AdminEncryptedCredentialStore + Argon2CredentialHasher (defaults, salt, timing)
- [ ] D2 Rfc6238TotpValidator (window, replay, secret handling)
- [ ] D3 EnterpriseInputUploadValidator (polyglot, MIME/magic parity, zip bomb, path traversal)
- [ ] D4 TinkMaterialVault + StrongBoxKeymasterVault + SecurityVault (key storage)
- [ ] D5 SessionFingerprintManager / ConcurrentSessionManager
- [ ] D6 EnterpriseRateLimiter (client-only limits, reset bypass)
- [ ] D7 RequireAccess / PreExamSecurityGate (role gate bypass)
- [ ] D8 NetworkSecurityGuard / CertificatePinnedHttpClient / CertificatePinningClient
- [ ] D9 SignedDirectApkUpdateVerifier / GitHubOtaUpdater (downgrade, signature)
- [ ] D10 AntiOverlayShield, ExamDisplayAndKioskShield, ActiveExamAntiCheatGuard
- [ ] D11 AntiProxyAttendanceManager, TeacherGpsGeofenceVerifier
- [ ] D12 ZeroTrustAttestationEngine / PlayIntegrityEnforcer / DeviceRevocationGuard
- [ ] D13 Ed25519DocumentSigner, HardwareDpopRequestSigner, ServerAuditHashChainClient
- [ ] D14 ZkpSchnorrAuth, ShamirMemoryVault, LorenzChaosCipher (custom crypto!)
- [ ] D15 WebView/deep links/exported intent/file provider/backup rules
- [ ] D16 Native C++ security (FridaShieldDetector, NativeMemoryVaultGuard, cosine matcher, VM)
- [ ] D17 App tests + fixes

## E. MCP orchestrator (mcp-orchestrator/src)
- [ ] E1 secrets.ts redaction/leak paths
- [ ] E2 policy.ts allow/deny bypass
- [ ] E3 ServerRegistry / Orchestrator authorization
- [ ] E4 audit.ts tamper/truncation
- [ ] E5 Tests + fixes

## F. Storage rules
- [ ] F1 storage.rules deny-by-default + firebase.json block
- [ ] F2 Upload paths inventory (is Storage actually used?)
- [ ] F3 Tests/verification

## G. Authz model (authz/model.fga)
- [ ] G1 Relations, inheritance, tenant isolation
- [ ] G2 Seeded tuples least privilege
- [ ] G3 model test (if tool available)

## H. Secrets / config / CI
- [ ] H1 Secret scan tracked files + history (no value printed)
- [ ] H2 .gitignore secret patterns
- [ ] H3 .env.example / security.properties / google-services client keys
- [ ] H4 GitHub workflows: token permissions, pull_request_target, script injection
- [ ] H5 network_security_config pins correctness (could pinning break legit hosts?)
- [ ] H6 opencode.json / mcp config secrets

## I. Dependencies
- [ ] I1 functions npm audit + lockfile integrity
- [ ] I2 Gradle dependencies (libs.versions.toml) + plugins
- [ ] I3 mcp-orchestrator pnpm audit

## J. Final verification
- [ ] J1 All available test suites run (Pass/Fail/Not tested with evidence)
- [ ] J2 No regressions: existing tests still pass
- [ ] J3 Report: fixed findings + remaining risks

## Log
(append results here as items complete: PASS/FAIL with evidence)

---

# PHASE 1 COMPLETION (2026-12-06) — Exam Security, Role Isolation, Secret Audit

**Boundary:** static review + in-place hardening only. No production deploy, no live write-probes, no active Firebase attacks, no Gradle/NDK build on the 3.5 GB phone. Working tree already had uncommitted changes from another agent; they were preserved.

## Fixed

### T1 — Exam self-grading loop closed
- `firestore.rules` `/examResults`: the one-time student/parent create path and the staff update path were removed. Reads stay owner/linked-parent/staff. Writes are now Admin-only in rules (the `gradeExamSubmission` Admin SDK write bypasses rules); the Admin manual marksheet screen is the only trusted client write and is schema-validated.
- `firestore.rules` `/examMarks`: new `isValidExamMarkEntry` (`hasAll`/`hasOnly`, type/range/length checks) applied to create/update; students and parents remain read-only.
- `firestore.rules` `/examSessions`: client write narrowed from staff/admin to admin only (server functions write via Admin SDK).
- `functions/index.js`: paper JSON delivered to students is stripped of `correctOptionIndex`/`correctAnswer`/`answerKey` by `stripCorrectOptionIndex` (fail-closed to `"[]"` on malformed JSON).
- `ExamRepository.kt`: deleted the legacy client-grading `submitStudentExamResult`; `submitSanitizedExamResult` no longer persists locally when the server did not grade; `ExamSubmissionSyncWorker` no longer writes results from the device.
- `ExamViewModel.kt`: removed the client-graded submit branch; a non-server outcome now keeps the exam open, re-arms kiosk + watchdog and shows an error instead of marking the attempt submitted.

### T2 — Exam paper / questionsJson confidentiality
- `firestore.rules` `/exams`: staff-only for full documents. Non-staff may read only metadata documents that contain no `questionsJson`, are not `DRAFT` and are not `published == false`.
- `firestore.rules` `/examPapers/{examId}`: new staff-only collection for question papers (`isValidExamPaperPayload`).
- `InstituteRepository.saveExam`: writes exam metadata without `questionsJson` and the paper to `/examPapers` in one batch.
- `InstituteRepository.observeExams`: merges staff-readable papers in memory; a denied paper listener degrades to an empty list so students still receive exam metadata.
- `functions/index.js` `startExamSession`: now 404s unknown exams, enforces publication state, start/deadline time window and batch eligibility for non-staff, and returns the paper (`questionsJson`) only inside the authenticated session response.

### T3 — Role isolation
- `startExamSession` and `gradeExamSubmission` reject parent accounts (`resolveAuthoritativeRole`), so parents can only read linked results.
- Exam results/sessions reads remain owner, linked parent or staff; server grading derives `studentId` from `decoded.uid` only.

### T4 — Secret audit
- `android-pt/scripts/find-secrets.sh` on `app/src/main`: 0 critical, 0 high; 14 medium username-pattern matches and 1 low Google OAuth **public client ID** reviewed as non-secrets.
- Same scan on `functions/`, `security/`, `mcp-orchestrator/src`, rules and gradle config: 4 high false positives (a test bearer literal and DPoP JWT field names), no live secret.
- `opencode.json` Paperclip values are local-dev placeholders; `firestore-debug.log` and `opencode.json.bak` are untracked and contain no token/password patterns.
- `"WCI2026TOTP"` literal removed from `InstituteViewModel`; it is now rejected centrally by `Rfc6238TotpValidator.isKnownPlaceholderSecret` (MFA verification fails closed and enrollment regenerates the secret).

## Verification
- `node --check functions/index.js` → PASS.
- `git diff --check` → PASS.
- Brace/paren balance on every edited Kotlin/rules file → PASS (approximate check; no Kotlin compiler in this environment).
- `node --test functions/test/security_adversarial.test.js` → **FAIL (environment)**: 1 pass / 25 fail because `functions/node_modules/firebase-functions` is incomplete (`Cannot find module 'firebase-functions/v2/https'`), so `_pure` never loads. Re-run after `npm ci`.
- `firestore.test.js` updated for the closed loophole (test 11 now expects denial) but the emulator suite was NOT run here.
- Kotlin compilation, Gradle unit tests, Firebase emulator rules tests and CI are **NOT VERIFIED** in this environment.

## Deferred to Phase 2/3
- Legacy exam documents that still carry `questionsJson` must be re-saved by staff (or migrated) before students can see them again under the new rule.
- Parent/student exam metadata is not batch-scoped yet (all signed-in non-staff can list metadata).
- `/users.totpSecret` and `/teachers.faceEmbedding` are still readable by staff roles; move to admin-only/encrypted stores.
- `assertDeviceNotRevoked` and DPoP key lookup still fail open on Firestore errors.
- App Check remains best-effort on most endpoints (sideload design).
- Full gitleaks history + APK/AAB scan, Gradle dependency audit, emulator rules/load tests, custom-crypto review.

---

# PHASE 2 COMPLETION (2026-12-06) — MFA Isolation, Biometric Privacy, QR Attendance, UPI UTR

**Boundary:** static review + in-place hardening. No production deploy, no live write-probes, no emulator, no Gradle/NDK build on this phone. All Phase 1 and pre-existing uncommitted changes preserved.

## T1 — MFA TOTP seed isolation (`users.totpSecret` → `mfaSecrets/{uid}`)
- `firestore.rules`: new `/mfaSecrets/{uid}` block — `get` owner or Admin, `list` Admin only, create/update owner-only with `isValidMfaSecretDoc` (`hasAll`/`hasOnly`, `uid == request.auth.uid`, seed 0..128, timestamp window). `/users` validator no longer requires `totpSecret` and rejects any client write with a non-empty seed (legacy value must be cleared).
- `UserProfile.toMap()` no longer serializes `totpSecret`; the model field remains only for legacy reads.
- `InstituteRepository`: `getMfaSecret(uid)` / `saveMfaSecret(uid, secret)`.
- `InstituteViewModel`: in-memory-only `mfaSecretCache`, hydrated from `/mfaSecrets` and migrated from any legacy `/users.totpSecret` (then the legacy field is cleared). Verification and enrollment use the vault; enrollment leaves only `mfaEnabled` in `/users`.
- `functions/index.js`: admin rotation no longer copies `existingUserData.totpSecret` back into `/users`.

## T2 — Biometric template isolation (`teachers.faceEmbedding` → `teacherBiometricVault/{teacherId}`)
- `firestore.rules`: `/teachers` writes can no longer carry `faceEmbedding`; new `/teacherBiometricVault/{teacherId}` is readable/writable only by Admin, the owning teacher (`request.auth.uid == teacherId`) or a linked verified teacher entity (`linkedEntityId() == teacherId`), with `isValidTeacherBiometricDoc` schema validation. `list` is Admin-only.
- `FaceBiometricVerificationEngine`: enrollment and live-enrollment write the embedding to the vault instead of the directory doc; verification reads the vault first and falls back to the legacy field. Liveness checks and `MobileFaceNetCosineMatcher` are unchanged.

## T3 — QR attendance self-marking closed
- `functions/index.js`: new `markQrAttendance` (`onRequest`, asia-east1, `maxInstances: 20`) — Bearer ID token, `resolveAuthoritativeRole(decoded) == 'student'`, server rate limit, HMAC-SHA256 verification of the 15s rolling `WCI-QR|batch|window|nonce|sig` token (`ATTENDANCE_QR_HMAC_KEY`), current/previous window only, student identity from `decoded.uid` + linked student profile, batch match, optional campus geofence (haversine), and an atomic `attendance` write with deterministic per-day id (anti-replay). Direct student writes are gone.
- `firestore.rules` `/attendance`: students/parents read-only; `create, update` require `isStaffOrAdmin()` + `isValidAttendanceRecord`.
- Kotlin: new `QrAttendanceClient`; `InstituteViewModel.markQrAttendanceViaServer`; the student camera-QR path now calls the function, the staff manual path keeps direct writes.

## T4 — UPI UTR double-spend lock + enumeration
- `firestore.rules` `/used_utr_locks`: `get` limited to the claim owner/Admin; `create` for non-admin requires `existsAfter`/`getAfter` binding to the matching `upi_transactions` doc (same batch, `PENDING_APPROVAL`, same UTR/student/amount); `update` stays false.
- `firestore.rules` `/upi_transactions`: `PENDING_APPROVAL` create/update now requires the same atomically bound UTR lock; `VERIFIED_PAID` remains Admin-only; `amount_paise`, `tr_ref`, `intent_hash`, `timestamp`, `signal_nonce`, `expires_at_ms`, `payment_type` stay immutable for students.
- `ZeroFeeUpiPaymentEngine`: lock + payment are committed in one `WriteBatch`; a rejected batch now fails the FSM (`SERVER_UTR_CLAIM_REJECTED`) instead of silently claiming success.
- `registrationNumbers` reads are now Admin-only (no client flow reads them). `revoked_devices` `get` intentionally stays available to signed-in users because `DeviceRevocationGuard` must check its own fingerprint and rules cannot see the local fingerprint; writes stay Admin-only.

## T5 — Phase 1 follow-up
- `startExamSession` already prefers `/examPapers/{examId}` and falls back to a legacy `exams.questionsJson`, always stripping `correctOptionIndex` for non-staff (implemented in Phase 1, re-verified).
- `firestore.rules` `/exams` metadata reads now batch-scope: when the exam defines `batchId` and the caller's linked student profile has a `batchId`, they must match.
- `firestore.test.js` updated: student `examResults` self-grade now expects denial; UTR lock test uses one atomic batch; new test 13 covers `mfaSecrets`, biometric vault, attendance and registration-number isolation.

## Verification
- `node --check functions/index.js` → PASS.
- `git diff --check` → PASS.
- Brace/paren balance on every edited Kotlin/rules/JS file → PASS (approximate; `kotlinc` unavailable).
- `firestore.test.js` emulator suite → **NOT RUN** (heavy emulator forbidden on this device).
- Kotlin compilation, Gradle unit tests, CI → **NOT VERIFIED** in this environment.
- `functions/test/security_adversarial.test.js` still blocked by the incomplete `firebase-functions` install (Phase 3: `npm ci` + CI).

## Remaining for Phase 3
- Run `npm ci`, the Node adversarial suite, Firestore emulator rules tests, Gradle unit tests and CI; fix any red results.
- Deploy-order note: functions (`markQrAttendance`, `startExamSession` paper delivery) and rules must ship together; `ATTENDANCE_QR_HMAC_KEY` must be provisioned identically on server and teacher devices.
- Legacy `exams.questionsJson` documents need re-saving by staff; legacy `teachers.faceEmbedding` migrates on next verification; legacy `users.totpSecret` migrates on next login.
- `revoked_devices` get stays signed-in-readable by design (documented above).

---

# PHASE 3 (2026-12-06) — Fail-closed hardening, adversarial suite, crypto/native review

## Functions hardening (`functions/index.js`)
- `assertDeviceNotRevoked`: Firestore lookup error par ab **fail-closed** (503 + structured log); guard har 8 call site par laga.
- `verifyDpopProof`: device-key registry lookup error par 503; registered device with no usable SPKI → 401; anti-replay transaction pehle se fail-closed.
- Saare 500 responses ab generic code/message dete hain; raw `err.message` sirf server log mein.
- `syncFirebaseAuthPortalUser`: ab `{uid, synced}` return karta hai; failure structured `AUTH_SYNC_FAILED` log aur caller response flag.
- `markQrAttendance`: HMAC key missing ya <32 bytes → 503 (koi hardcoded default key nahi).
- Rate-limit in-memory fallback: 5000 buckets par bounded, expired entries prune + structured warning.

## Adversarial suite (`functions/test/security_adversarial.test.js`)
- `npm ci` se functions dependency tree repair hui.
- **31 tests, 31 pass, 0 fail** (QR HMAC/window/tamper, device/DPoP fail-closed, error-leak tests samet).
- `npm audit`: 10 vulnerabilities (1 critical, 8 moderate, 1 low) → non-breaking `npm audit fix` → **7 moderate remaining**; forced major upgrades nahi kiye.

## Custom crypto & native C++ review (honest risk note)
- Primary authentication/session/storage custom crypto par **nahi** tikti: Keystore EC P-256 + DPoP, server gateway JWT, Tink AES-256-GCM, Argon2id/PBKDF2, Ed25519 authoritative hain. Math Brahmastra modules advisory defense-in-depth hain (`runCatching`, auth grant nahi).
- `HybridKem` (ML-KEM-768 + X25519 + HKDF-SHA256 + AES-256-GCM): standard composition, AAD binding, key validation, finally-block zeroization. Koi real flaw nahi mila.
- `ZkpSchnorrAuth`: safe-prime subgroup checks, degenerate-value rejection, bounded replay cache. Theoretically sound; **independently audited nahi**.
- `ShamirMemoryVault`: Mersenne prime field, SecureRandom coefficients, threshold/duplicate validation. JVM `BigInteger` intermediates secure-wipe nahi ho sakte (language limitation).
- `LorenzChaosCipher`: production encryption Tink AES-256-GCM hai; Lorenz keystream explicitly non-cryptographic diagnostics. No issue.
- C++ (11 files, ~2,500 lines): memcpy bounds, JNI array access, null checks aur buffer wipes review kiye. Memcpy bounded (SHA-256 blocks, 64-byte HMAC key, 12-byte CPUID vendor), JNI `Get*Region` + length caps + zeroization, koi secret logging nahi. **Koi real memory-safety issue nahi mila** jise fix karna zaroori ho.
- Risk: native anti-tamper/obfuscation ko bypass kiya ja sakta hai; PUF/timing-jitter advisory entropy hai, real hardware PUF proof nahi.

## Final deployment checklist
1. `ATTENDANCE_QR_HMAC_KEY` (>=32 bytes, same value on server + teacher devices) provision karen; `firestore.rules` + `functions` ek saath deploy karen.
2. Legacy data migrate/re-save karen: `exams.questionsJson`, `teachers.faceEmbedding`, `users.totpSecret`.
3. App update same release mein ship karen (purane clients naye UTR/attendance rules par reject honge).
4. Emulator rules suite + chhota real-device smoke test pass hone ke baad hi sab users ke liye enable karen.

## CI verification (self-healing loop, branch `security-phase-3-hardening`)
- Run `47617449737`: **FAILED** at `:app:compileDebugKotlin` (`DocumentSnapshot.exists` property misuse in the new vault readers).
- Root-cause fix: `snap.exists()` in `InstituteRepository.getMfaSecret` / `getExamPaper`.
- Run `47617779045`: **PASSED** — Android CI (Kotlin compile, Android Lint, `:app` + `:security` unit tests, security-gateway/shared-crypto tests, debug+release APK assembly, APK verification) and Firebase Hosting deploy.

## Final Phase 1-3 completion matrix
| Area | Phase | Status |
|---|---|---|
| Exam self-grading loop | 1 | FIXED — server-only writes (Admin manual marksheet is the one validated exception) |
| Exam paper / questionsJson leak | 1 | FIXED — staff-only `examPapers`, server-delivered paper, answer key stripped, batch scoping |
| Role isolation (Admin/Teacher/Parent/Student) | 1 | FIXED — parent exam block, server-derived identity, rules ownership |
| Secret scan | 1 | DONE — no live secrets found; placeholder TOTP centralized |
| MFA TOTP isolation | 2 | FIXED — owner-only `mfaSecrets`, no seed in `/users` |
| Biometric template isolation | 2 | FIXED — `teacherBiometricVault`, admin/owner only |
| QR attendance | 2 | FIXED — server HMAC/window/batch/geofence/anti-replay; student writes denied |
| UPI UTR double-spend | 2 | FIXED — atomic lock+payment binding; enumeration tightened |
| Functions fail-closed | 3 | FIXED — DPoP/device revocation 503, sanitized errors, bounded fallback |
| Adversarial Node suite | 3 | PASS — 31/31 |
| Custom crypto / native C++ review | 3 | DONE — no critical issue; custom crypto is advisory, not authoritative |
| Android CI | 3 | GREEN on `security-phase-3-hardening` |

## Remaining operational items
- Open a PR from `security-phase-3-hardening` to `main` (main was 11 commits ahead; the branch was pushed separately to avoid rewriting remote history).
- Firestore emulator rules suite (`firestore.test.js`, incl. new Phase 2/3 tests) is not triggered on the feature branch; the committed `full-app-e2e-test.yml` workflow runs it on main/PR once merged.
- Provision `ATTENDANCE_QR_HMAC_KEY`, deploy `firestore.rules` + `functions` together, migrate legacy documents, then ship the app update.

---

# 30-PHASE PROGRAM — PHASE 1 OF 30 (2026-12-06): App entry, manifest, bootstrap, core config & build hygiene

Static-only pass on a 3.5 GB RAM Android device: **no** Gradle, kotlinc, NDK, adb or Frida was run locally.
All build/lint/unit/runtime verification is deferred to GitHub Actions in Phases 28–30.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| F1 | `app/src/main/java/com/example/MainActivity.kt` (`extractVerifyUri`) | Deep-link intent accepted **any scheme** (`http`, custom) and matched `/verify` only as a loose prefix (`/verifyevil`, `/verify/../x`). MainActivity is exported, so the manifest filter is not a runtime guarantee. | Requires `https` + exact host allowlist + path exactly `/verify` or `/verify/…`. |
| F2 | `MainActivity.kt` (`CertificateVerificationDeepLinkDialog`) | Attacker-controlled `cert_id`/`id` query param used **directly as a Firestore document ID** (path-segment steering into subcollections, no validation). | Allowlist `^[A-Za-z0-9._-]{1,128}$` via `sanitizeCertificateId`; invalid/blank IDs never reach Firestore and show an explicit status. |
| F3 | `MainActivity.kt` | Hardcoded Firestore database ID duplicated `firebase_applet_config.xml`; a config change would make the dialog query the wrong database. | Reads `R.string.firestore_database_id` (single source of truth, same value). |
| F4 | `MainActivity.kt` (`ForceUpdateLockdownScreen`, `RevokedDeviceLockdownScreen`) | Lockdown screens lacked the `BackHandler` that the tamper screen has; Back finished the activity instead of keeping the lockdown non-dismissible. | Added `BackHandler(enabled = true) { }` to both, matching the tamper screen. |
| F5 | `MainActivity.kt` OTA fallback | Fallback `waqarinstitute/waqar-institute-erp` matched neither the git remote nor `.env.example`. | Aligned fallbacks to the actual remote `ww8256972-lang/waqar-institute-erp-secure`. |
| F6 | `app/src/main/res/xml/file_paths.xml` | `<cache-path name="cache_root" path="." />` exposed the **entire cache** (sandbox, Coil cache, …) through FileProvider. | Removed. Scoped to `exports/`, `ota_apks/`, `documents/` (cache) + `documents/` (files). Every `FileProvider.getUriForFile` call site was cross-checked and lives in one of these directories (academic PDFs use `cacheDir/documents`, which previously only worked because of the whole-cache entry). |
| F7 | `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` | Partial deny-list: missing `waqar_ai_tutor_cache_encrypted.db`, `wci_tally_practice_simulator.db`, `wci_sw_sealed_vault_prefs`, `wci_hardware_security_vault_prefs`, `wci_brahmastra_sandbox_lock_prefs`, `wci_teacher_24h_biometric_gate_prefs`, `wci_admin_face_vault_prefs`, `wci_teacher_biometric_enrollment`, `wci_zero_fee_upi_hmac_vault`, legacy stores. | Deny-all for every domain in cloud backup **and** device transfer; the audited store inventory is documented in the XML comment. `allowBackup=false` remains. |
| F8 | `app/build.gradle.kts` | Hardcoded keystore password fallback `"waqar_release_pass"` when deriving the cert pin. | Removed. Signing material comes only from env or untracked `keystore.properties`; absent → cert pin resolution returns null (pin stays fail-closed). |
| F9 | `app/build.gradle.kts` | Release builds did not fail fast when signing secrets were absent. | `gradle.taskGraph.whenReady` validation fails release tasks with an explicit error listing missing values; debug builds unaffected. Warns when `EXPECTED_DEX_CRC32` is not pinned. |
| F10 | `.gitignore` | `google-services.json` and `keystore.properties` were not ignored. | Added both (plus nested google-services). Keystores, `.env*`, service accounts were already ignored. |
| F11 | `security/security.properties` + `security/src/main/kotlin/com/institute/security/pqc/SecureEnvelope.kt` | Empty PQC public keys reached `HybridKem.require(...)` with a generic message. | Documented empty = disabled; `SecureEnvelope.sealFor` now raises an explicit fail-closed configuration error. No placeholder key is ever used. |
| F12 | `app/src/main/AndroidManifest.xml` | Cleartext blocking relied only on the network security config. | Added `android:usesCleartextTraffic="false"` (matches the NSC policy). |
| F13 | `app/src/main/java/com/waqar/institute/universal/WaqarUniversalAppBootstrapper.kt` | Several `runCatching` blocks around security startup steps swallowed failures with no trace (silent). | Added `Log.w` on failure for every guarded step; resilience unchanged, failures now visible. |

## Verified real (no change)

- **Dual Application class:** the manifest declares `WaqarUniversalAppBootstrapper`; `WaqarInstituteApplication` is `@Deprecated`, referenced nowhere (checked Kotlin/XML), and contains only a **subset** of the bootstrapper's startup steps (exception handler, Firebase init, ZeroHang Tier-0, maintenance worker). No critical initialization is stranded; no double initialization at runtime.
- **Lockdown reachability:** `TamperSecurityLockdownScreen` (fatal RASP/native tamper), `ForceUpdateLockdownScreen` and `RevokedDeviceLockdownScreen` (including `RevocationUnverified` fail-closed) are all rendered from the root composable and early-return before any portal UI. Wired to `RaspAndRootShieldManager`, `NativeSecurityBridge`, `DeviceRevocationGuard`; `OtaDynamicManager` is consumed by `DeviceRevocationGuard` and the portal shell.
- **Tapjacking:** `dispatchTouchEvent` calls `BrahmastraUnifiedWiringOrchestrator.inspectGlobalActivityTouch`, which detects `FLAG_WINDOW_IS_OBSCURED` and returns `false` (touch swallowed), tracks partial obscuring, and feeds `ComposePhantomTouchGuard`/`HoneypotSentinel`. `AntiOverlayShield` is wired in the exam and UPI flows.
- **Manifest:** `allowBackup=false`, explicit `exported` on activity/provider, FileProvider `exported=false` + `grantUriPermissions=true`, UPI package queries limited to known apps.
- **PQC empty keys:** `SecurityInitializer` only stores the config (no startup crash); the first `sealFor` now fails closed explicitly.
- **OTA Ed25519 pin empty:** `SignedDirectApkUpdateVerifier` returns `Rejected("Pinned official Ed25519 public key not configured")` — fail closed.
- **Network security:** cleartext blocked globally, system trust anchors only (no user CAs), certificate transparency enabled, SPKI pins present.
- **No-secret files:** `settings.gradle.kts`, `gradle.properties`, root `build.gradle.kts`, `metadata.json`, `strings.xml`, `firebase_applet_config.xml`, `security/src/main/AndroidManifest.xml` contain only public identifiers/configuration.
- Debug App Check token preference is `BuildConfig.DEBUG`-gated only.

## Needs follow-up (not fixed in Phase 1)

- **M1 (Medium):** `EXPECTED_DEX_CRC32` defaults to empty/`AUTO_BASELINE`, so the DEX CRC integrity check is silently skipped in release builds unless the CI secret is set. Documented as optional; build now warns. Provision the pin.
- **M2 (Medium, outside Phase 1 file scope):** `EXAM_ANSWER_HMAC_PEPPER` has a public default in `.env.example` **and** `ExamRepository.FALLBACK_PEPPER` in code. Production must set a real secret; remove the code fallback in the exam phase.
- **M3 (Medium):** `DeviceRevocationGuard.lockdownState` starts as `Allowed` until async evaluation completes, so a revoked device sees the UI briefly on launch/offline. Consider a fail-closed `Checking` initial state in a later phase.
- **M4 (Low, policy):** `WindowSecureManager` clears `FLAG_SECURE` on the unauthenticated login screen (`isAuthenticated=false`), so credentials typed there are not screenshot-protected.
- **M5 (Low):** `dispatchTouchEvent` falls back to **allow** if the Brahmastra orchestrator throws. No known throwing path, but the fallback is fail-open.
- **M6 (Info):** `baseline-prof.txt` wildcard rules (`**(**)`) could not be validated locally; baseline profiles are performance-only and carry no security data.
- **M7 (Info):** No Gradle dependency verification/checksums configured in `settings.gradle.kts` (supply-chain hardening for a later phase).
- **M8 (Info):** `autoVerify` app links require `assetlinks.json` for both hosts at deployment time (not verifiable from the repo).
- **M9 (Process):** Two Paperclip reviewer subagents were dispatched, but the environment server restarted and no review result was delivered in-session. Nothing from them is claimed; all findings above are my own verified static evidence.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 19 Phase 1 files read in full before editing | PASS | file reads in session; 1,539 lines total |
| Correct branch | PASS | `git branch --show-current` → `security-phase-3-hardening` |
| No Gradle/kotlinc/NDK/adb/Frida run locally | PASS | static reading/editing only |
| Kotlin/XML/Gradle syntax and unresolved references | NOT TESTED | deferred to GitHub Actions (Phases 28–30); files manually re-read |
| Unit/instrumentation tests | NOT TESTED | deferred |
| Deep-link/runtime behavior | NOT TESTED | deferred; static taint trace only |
| Backup/device-transfer behavior | NOT TESTED | static config review only |
| Firestore emulator / rules suite | NOT TESTED | deferred |
| Static secret scan of changed files | PASS | no secret introduced; public Firebase/Agro identifiers only |
| FileProvider call-site coverage vs `file_paths.xml` | PASS | all call sites in `exports/`, `ota_apks/`, `documents/` |
| Backup exclusions vs all discovered DB/prefs names | PASS (by construction) | deny-all domains, inventory documented |

## Skills / agents / commands used

- OpenCode skills loaded: `using-superpowers` (already active), `android-pt` (+ `android-pt/SKILL.md` read), `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagents: `paperclip-security-reviewer`, `paperclip-architect` (dispatched; results lost to server restart).
- Slash commands: none invoked (the `android-pt/commands/*` prompts are for full APK scans; this was source-level static review).
- Mutation testing tooling (`mewt`/`muton`) was **not** run (needs a build/test environment); the mutation-testing lens was applied manually to guard conditions.

---

# 30-PHASE PROGRAM — PHASE 2 OF 30 (2026-12-06): Network security, certificate pinning, App Check & signed OTA pipeline

Static-only pass on a 3.5 GB RAM Android device: **no** Gradle, kotlinc, NDK, adb or Frida was run locally.
Build/lint/unit/runtime verification is deferred to GitHub Actions in Phases 28–30. Starting checkpoint: `ce73492`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P2-1 | `app/src/main/java/com/waqar/institute/updater/GitHubOtaUpdater.kt:29-30` | Stale OTA owner/repo (`ww8256972/Waqar-first-project-`) contradicted the actual repository. | Aligned defaults to `ww8256972-lang/waqar-institute-erp-secure`. |
| P2-2 | `GitHubOtaUpdater.kt:193-311` | **Fake anti-downgrade**: the install flow called `verifyApkSignatureAndAntiDowngrade(targetVersionCode = currentVersionCode + 1)` so the check always passed; the downloaded APK's own versionCode was never read. No package-name check. | Now reads the archive's real `longVersionCode` and rejects `<= installed`; rejects package mismatch (`archiveInfo.packageName != context.packageName`); rejects unreadable metadata. |
| P2-3 | `GitHubOtaUpdater.kt:355-455` | OTA download wrote directly to the final APK path (partial file on failure), had **no size cap**, and only deleted the APK on some failures. | Streams to `*.apk.part`, enforces a 300 MB cap on declared length and while streaming, atomically renames on success, and deletes partial + final APK on any failure. |
| P2-4 | `GitHubOtaUpdater.kt:69-93` | Redirects were followed by OkHttp with no host validation; only the initial URL was checked. | Added a network interceptor that re-validates **every hop** (including redirects) against the GitHub HTTPS allowlist. Network interceptors run per exchange, so an open redirect cannot reach an untrusted host. |
| P2-5 | `GitHubOtaUpdater.kt:56-67, 375-383` | The live OTA download did not use the shared pinned factory; the hardened `OtaDynamicManager.createPinnedOtaClient` chain was dead code. | Download now uses `OtaDynamicManager.createPinnedOtaClient(context)` + GitHub CT + redirect allowlist + `NetworkSecurityGuard` MITM/proxy interceptor. |
| P2-6 | `app/src/main/java/com/waqar/institute/data/network/CertificatePinningClient.kt:88-106` | `SpkiPeerVerificationInterceptor` claimed SPKI verification but only checked certificate dates. | Now calls `CertificatePinner.check(host, peerCertificates)` (real SPKI enforcement) in addition to date validation and HTTPS enforcement. Legacy divergent pin constants documented as reference-only. |
| P2-7 | `app/src/main/java/com/example/security/AppCheckHelper.kt:33-58` | Firebase initialization failures were swallowed with no telemetry. | Added `Log.w` on both initialization attempts; debug provider remains double-gated by `BuildConfig.DEBUG`. |
| P2-8 | `app/src/main/java/com/waqar/institute/updater/UpdateDialog.kt:174-178` | Success label claimed "Verified SHA-256" even when the release notes carried no SHA-256. | Label now depends on whether an expected SHA-256 was actually verified. Dialog remains non-dismissible (`dismissOnBackPress=false`, `dismissOnClickOutside=false`). |
| P2-9 | `app/src/main/java/com/waqar/institute/security/EnterpriseCoreSecuritySuite.kt:333-355` | Signed direct-APK install path did not check the APK's package identity before handing out the install intent. | Accepted updates now require `getPackageArchiveInfo(...).packageName == context.packageName`, otherwise `null`. |
| P2-10 | `app/src/main/res/xml/network_security_config.xml:14-31` | Pin ownership/rotation undocumented; `web.app` pinned in OkHttp but absent from the platform pin set. | Documented pin ownership/expiry/rotation and third-party exceptions; added `web.app` so both layers cover the same hosts. |

## Verified real (no change)

- `network_security_config.xml`: `cleartextTrafficPermitted="false"`, system trust anchors only (no `src="user"`), `<certificateTransparency enabled="true"/>`, `pin-set expiration="2028-12-31"`. The 7 SPKI values are byte-identical to the shared OkHttp pin list.
- No `TrustAll`, custom `X509TrustManager`, or permissive `HostnameVerifier` anywhere in `app/src/main` Kotlin (grep evidence); no `http://` URLs in the Phase 2 network files.
- `com.example.network.CertificatePinnedHttpClient`: MODERN_TLS + shared `CertificatePinner` + appmattus CT (`failOnError=true`), no trust override.
- `NetworkSecurityGuard`: real proxy-property, VPN-transport, `AndroidCAStore` user-CA scan (60 s cache), RFC 6962 SCT OID check, and a blocking interceptor. `auditNetworkSecurity` is wired fail-closed at login (`PortalLoginViewModel`) and in `SecurityIncidentLogger`; the interceptor is now wired into the OTA download.
- `AppCheckHelper`: `DebugAppCheckProviderFactory` can never be installed in release (triple gating: `BuildConfig.DEBUG` at `:76`, `:95`, `:111`; debug provider is `debugImplementation` only; debug token prefs written only in debug). Release always installs `PlayIntegrityAppCheckProviderFactory`.
- `OtaDynamicManager`: real Remote Config fetch with bounded/clamped values; failure falls back to defaults without crashing. `createPinnedOtaClient` is now consumed.
- `SignedDirectApkUpdateVerifier`: real BouncyCastle Ed25519, streaming SHA-256, strict `versionCode > current`, blank pinned key/signature/sha → `Rejected` (fail closed), cert allowlist parsing and installed-signer comparison are real.
- `UpdateDialog`: cannot be dismissed by back press or outside tap.
- Cross-checked OkHttp clients (`OpenAiCloudFunctionSseClient`, `FirebaseAuthServiceProvider`, `ExamRepository` ×2, `ServerAuditHashChainClient`, `TamperProofExamClock`) all install the shared `CertificatePinningClient.buildCertificatePinner()` and `MODERN_TLS`; none is a bare client.

## Needs follow-up (not fixed in Phase 2)

- **N1 (Medium):** Pin ownership cannot be re-derived offline. Re-verify all 7 SPKI pins against the live chain before `2028-12-31` and keep a backup pin from a different CA.
- **N2 (Medium):** `github.com`/`githubusercontent.com` are third-party and unpinned; transport relies on CT, and authenticity on the APK signing-certificate pin. Add pins only if GitHub publishes stable ones.
- **N3 (Low):** `NetworkSecurityGuard.auditNetworkSecurity` has a redundant `hasVpnTransport && hasSystemProxy` conjunct (equivalent to `hasSystemProxy`); VPN alone is intentionally not treated as hostile to avoid locking legitimate users.
- **N4 (Low):** CA scan and proxy audit are advisory and fail open on exceptions (`getOrNull`); the platform NSC (system anchors only) is the real boundary.
- **N5 (Info):** `hasCertificateTransparencyExtension` and `validateDynamicEndpointUrl` remain utility APIs without a production call site.
- **N6 (Medium):** `EnterpriseCoreSecuritySuite.buildFileProviderInstallIntent` keeps a `Uri.fromFile` fallback because `BrahmastraShieldSuitesTest` asserts it. Production installs use FileProvider; update the test and drop the fallback in a later phase (CI-verified).
- **N7 (Medium, operational):** App Check uses Play Integrity in release. On direct-APK sideloads Play Integrity may not recognize the app, so App Check could fail. Verify on a real sideloaded device in Phases 28–30.
- **N8 (Low, UX):** `UpdateDialog` is non-dismissible even for optional updates (no `isForceUpdate` distinction).
- **N9 (Info):** The Firebase API key is embedded (Base64) in `AppCheckHelper`; Firebase API keys are public client identifiers, not secrets.
- **N10 (Info):** Pin lists exist twice by nature (declarative NSC + Kotlin pinner); values were verified identical, but they can drift.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All Phase 2 files read in full | PASS | 1,459 lines + cross-checked callers |
| Branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `ce73492` |
| No Gradle/kotlinc/NDK/adb/Frida locally | PASS | static reading/editing + `git` + Python XML parse only |
| `network_security_config.xml` well-formed | PASS | Python `ElementTree.parse` → OK |
| Kotlin compile / unresolved references | NOT TESTED | deferred to GitHub Actions (Phases 28–30); files re-read manually |
| Unit tests (incl. `MahaBrahmastraAndInstantAdminTest`, `BrahmastraShieldSuitesTest`) | NOT TESTED | deferred |
| Runtime OTA download/install | NOT TESTED | requires device + real release; static trace only |
| Runtime pin handshake against live CA chain | NOT TESTED | offline environment; pin values unverified |
| No TrustAll / permissive HostnameVerifier | PASS | repo-wide grep returned zero matches |
| No cleartext URLs in Phase 2 network code | PASS | grep returned none |
| Debug App Check provider impossible in release | PASS | static triple gate + `debugImplementation` dependency |
| Shared pin list used by cross-checked OkHttp clients | PASS | grep shows `buildCertificatePinner()` in every listed client |
| Anti-downgrade + package match are real | PASS (static) | `GitHubOtaUpdater.kt:235-267`; runtime untested |
| APK deleted on verification/install-preparation failure | PASS (static) | `catch (t: Throwable)` deletes partial + target |

## Skills / agents / commands used

- OpenCode skills loaded: `using-superpowers` (active), `android-pt` (+ `android-pt/SKILL.md` read in Phase 1), `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagents: none returned in this phase (the environment restarted during Phase 1 and background reviews were lost; I did not claim their output).
- Slash commands: none invoked (static source review).
- Mutation testing tooling: not run; guard conditions (`versionCode`, pin match, size cap, host allowlist) reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 3 OF 30 (2026-12-06): Authentication, credentials, TOTP MFA, session binding & device revocation

Static-only pass: no Gradle/kotlinc/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `d9d8430`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P3-1 | `app/src/main/java/com/example/auth/Argon2CredentialHasher.kt:33-56` | Verification cache key was a **plain SHA-256 of the password** (fast unkeyed hash recoverable from a heap dump) and entries had **no TTL**. | Cache key is now HMAC-SHA256 with a process-local random key (`:112-124`); entries carry a timestamp with a 60 s TTL (`:49-56`). Size still bounded at 128. |
| P3-2 | `app/src/main/java/com/example/security/Rfc6238TotpValidator.kt:273-280` | Base32 decoding silently **dropped invalid characters**, so a malformed/typo'd secret was accepted as a weaker different secret. | RFC 4648 strict decode: tolerates only whitespace/dashes/padding, rejects any other character by returning an empty secret (fail closed). |
| P3-3 | `app/src/main/java/com/waqar/institute/session/SessionManager.kt:76-104` | Comment claimed the session token was saved synchronously, but `.apply()` was used (async, can be lost on process death). | `.commit()` with explicit failure logging; added `getLocalSessionDeviceId` accessor for device-binding checks. |
| P3-4 | `app/src/main/java/com/waqar/institute/session/ConcurrentSessionManager.kt:63-76` | On a cache miss (process restart) the device-binding check was skipped and returned `true`. | Falls back to the device ID persisted with the encrypted session token; mismatch → `false`. Blank (pre-login) keeps prior behavior. |
| P3-5 | `app/src/main/java/com/waqar/institute/security/DeviceRevocationGuard.kt:136-154,166-173,250-256` | `AdminEncryptedCredentialStore.purgeAdminCredentialsOnRevocation` was **never called** anywhere, and the sealed hardware session token survived revocation. | New `purgeLocalSecretsOnRevocation()` purges the Keystore Admin vault and clears the hardware session token on both persisted and fresh revocation. |
| P3-6 | `app/src/main/java/com/example/auth/GoogleCredentialSignInHelper.kt:56-57` | Interactive sign-in did not explicitly validate a non-blank server client ID. | `require(serverClientId.isNotBlank())`. Cancellation path still returns `Result.failure` without logging tokens. |
| P3-7 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt:1519` (cross-check caller) | In-memory TOTP secret (`mfaSecretCache`) survived `signOut`. | Cleared on sign-out. |
| P3-8 | `app/src/main/java/com/example/auth/FirebaseAuthServiceProvider.kt:2101-2104` | Firebase Auth password update failure was swallowed silently, leaving the old password valid while the admin believed it changed. | Now logs the failure (no behavior change, no silent success). |
| P3-9 | `app/src/main/java/com/example/security/AppCheckHelper.kt:150` | Posture verdict labelled an emulator `EMULATOR_DEV_TRUSTED`, which is misleading in a security badge. | Renamed to `EMULATOR_DETECTED` (display-only verdict). |

## Verified real (no change)

- `FirebaseAuthServiceProvider` (2,344 lines): real server-side token exchange over pinned TLS; role checks before accepting a credential (`supportsRole` on profile/credential); Admin gate requires configured local admin, verified owner email, or server-backed admin role; inactive accounts rejected; rate limiter (`EnterpriseRateLimiter.checkAndConsume`) runs before authentication for LOGIN/SIGNUP/PASSWORD_RESET; password hashes verified with Argon2id/PBKDF2 constant-time; no hardcoded default password; `isKnownAdminCandidate` only widens the Admin *candidate* set (authentication still required).
- `PortalAuthRepository`: role flags are derived from `role` + `portalRoles`; inactive credentials rejected; no client-only role creation.
- `AdminEncryptedCredentialStore`: no hardcoded default credentials (`PLACEHOLDER_ADMIN_USERNAME = ""`), Keystore-backed `EncryptedSharedPreferences`, Argon2id verification, `commit()` result checked, purge API now wired.
- `Rfc6238TotpValidator`: correct HOTP dynamic truncation, ±1 step window, per-secret 5-failure/5-minute persisted lockout, persisted replay cache, placeholder secrets rejected, secret bytes scrubbed.
- `SessionFingerprintManager`: AndroidKeystore HMAC key (encrypted-prefs fallback only for JVM tests), constant-time fingerprint + HMAC comparison, role parity, expiry/clock-skew checks, persisted nonce replay + revocation, nonce consumed only after full validation.
- `SessionManager` / `ConcurrentSessionManager`: single-device token enforcement with server-confirmed token comparison; revocation-by-admin path; force-logout event; both classes cooperate (ConcurrentSession delegates to SessionManager).
- `DeviceRevocationGuard`: real Remote Config force-update, Firestore revocation lookup, persisted revocation, and fail-closed `RevocationUnverified` on timeout/missing fingerprint.
- `PortalLoginViewModel`: `EnterpriseRateLimiter` pre-check and `NetworkSecurityGuard` MITM check run before authentication; password CharArray scrubbed in `finally`.
- `NeonWaveLoginScreen`: no prefilled/demo credentials; password field uses `PasswordVisualTransformation`; no credential logging; `TotpMfaChallengeDialog` has empty `onDismissRequest` (Back/outside cannot bypass) and its only non-verify action signs out.

## Needs follow-up (not fixed in Phase 3)

- **N1 (Medium, architectural):** passwords transits as immutable `String` (`String(passwordChars)`, JSON bodies), which cannot be scrubbed; CharArrays are scrubbed but String copies live until GC.
- **N2 (Low):** `keepSignedIn` checkbox in `NeonWaveLoginScreen` has no consumer (dead UI state).
- **N3 (Low):** `GoogleCredentialSignInHelper.clearCredentials` is never called on sign-out, so Credential Manager Google state can persist; wiring needs an Activity context and CI verification.
- **N4 (Medium):** `toggleMfaEnrollment(true)` enables MFA without confirming the user can generate a code from the new secret (lockout risk).
- **N5 (Low):** `toggleMfaEnrollment(false)` disables MFA without an explicit re-auth prompt.
- **N6 (Medium):** `PortalAuthRepository` local-first lookup has no TTL; server-side deactivation applies only after the background refresh.
- **N7 (Low):** `SessionFingerprintManager` revoked-token map is never pruned and a uid revocation blocks future sessions indefinitely.
- **N8 (Medium):** `DeviceRevocationGuard` initial state is `Allowed` until the async check completes (same as Phase 1 M3).
- **N9 (Low):** `RoleCapabilityGate.bindVerifiedFirebaseJwtRole` is called with the client-selected role in `finalizeAuthenticatedSession`; the async claim refresh is the authoritative path.
- **N10 (Medium):** Spark-plan legacy accounts use `SHA-256(password|domain)` as the Firebase Auth password (fast hash); migrate to the server-authoritative custom-token flow.
- **N11 (Info):** Firebase API key and Google OAuth web client ID are embedded public client identifiers, not secrets.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 12 Phase 3 files read in full | PASS | 5,795 lines + cross-checked ViewModel/tests |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `d9d8430` |
| No Gradle/kotlinc/adb/Frida locally | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred (`Argon2*`, `BoundSession*`, `Rfc6238*`, `AdminPersistence*`, `FirstRunAdminSetup*`, `DirectApk*`) |
| No hardcoded/demo login credentials | PASS | grep + manual review of all 12 files |
| No `return true` auth/MFA bypass | PASS | manual review; all bypass-shaped branches checked |
| No non-constant-time secret comparison | PASS | `MessageDigest.isEqual` used for hashes/HMAC/pins |
| No fail-open catch on revocation/MFA | PASS | `DeviceRevocationGuard` returns `RevocationUnverified`; MFA rejects blank secret |
| TOTP replay + lockout persistence | PASS (static) | `Rfc6238TotpValidator.kt:94-151` |
| MFA secret isolation (`mfaSecrets`) | PASS (static) | `InstituteViewModel.kt:1131-1139,1476-1495`; `users.totpSecret` cleared |
| Admin purge wired on revocation | PASS (static) | `DeviceRevocationGuard.kt:140-154` |
| No prefilled credentials in login UI | PASS | `NeonWaveLoginScreen.kt:69-70` empty initial state |
| Password masking | PASS | `PasswordVisualTransformation` (`:381`) |
| Rate limiting before auth | PASS (static) | `PortalLoginViewModel.kt:66-86`; `FirebaseAuthServiceProvider.kt:1348-1364` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: `paperclip-security-reviewer` dispatched for an independent read-only review; no result was delivered in-session, so none of its output is claimed.
- Slash commands: none.
- Mutation testing tooling: not run; guard conditions reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 4 OF 30 (2026-12-06): RBAC, portal shell, role gating, teacher scoping & state management

Static-only pass: no Gradle/kotlinc/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `b29a379`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P4-1 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt:185-198` | The DataStore preferences collector overwrote `activePortalRole` from `PreferencesManager.selectedPortalRole` even while a portal session was authenticated. A stale emission (previous user's role) could temporarily re-scope data to the old role (e.g. ADMIN scoping for a student). | The persisted role is now applied only when `userProfile == null`; the authenticated session role is authoritative. |
| P4-2 | `InstituteViewModel.kt:1528-1529` (`signOut`) | `PortalStateCacheManager` memory cache and `ReactiveUdfStateFlowManager` portal state were not cleared on sign-out (shared-device residue). | Both are cleared/reset on sign-out (cache reads were already UID-bound, so this is defense-in-depth). |
| P4-3 | `app/src/main/java/com/waqar/institute/ui/state/ReactiveUdfStateFlowManager.kt:63-65` | Singleton portal state persisted across accounts with no reset path. | Added `resetState()` (used by sign-out). `SwitchPortalRole` remains a UI-state reducer, not an authorization source. |
| P4-4 | `app/src/main/java/com/waqar/institute/utils/GlobalExceptionHandler.kt:56-68,73-81,91-99,105-113` | Crash handler logged raw throwable messages (possible tokens/PII) and attached full throwables in release. | Added credential/PII redaction (key=value patterns + JWT) and release logging of exception class + redacted message only; debug keeps the stack trace. |
| P4-5 | `app/src/main/java/com/example/data/local/PreferencesManager.kt:47` | `selectedPortalRole` trust boundary undocumented. | Documented as a UI hint only (enforced by P4-1). |

## Verified real (no change)

- `RequireAccess.kt`: `evaluateAccess` fails closed on inactive/revoked sessions, blank roles and OpenFGA denial; the composable renders `denied()` while evaluation is pending (`allowed == null`). Real policy, covered by `RequireAccessSecurityTest`.
- `RoleCapabilityGate.kt`: constant-time HMAC capability verification, known-role allowlist, JWT role parity check, and an Admin fallback requiring a verified owner/configured-admin email. It is wired into route authorization through `BrahmastraUnifiedWiringOrchestrator.verifyPortalRouteAndAction`.
- `PortalShellScreen.kt`: per-role destination allowlists; every route change (drawer, rail, bottom bar, inbox, dashboard callbacks, back) passes `routeAllowed`, which requires both the role allowlist and the Brahmastra capability check with `getOrDefault(false)` (fail closed); route state resets on role change; teacher portal is wrapped in `TeacherBiometricGateOverlay`; Payroll, Audit/Security, Backup, Staff and Admin-conversion routes are absent from Student/Parent allowlists; teacher payroll data is scoped in the ViewModel (`scopedPayroll`, `scopedFees = emptyList()`).
- `AppDrawer.kt`: pure destination metadata; `supportedRoles` is a coarse capability list and `isSupportedForRole` has no caller (documented, no security effect because the shell's allowlist is authoritative).
- `TeacherScopeMatcher` (`InstituteViewModel.kt:3922-3959`): every match is guarded by `isNotBlank()`, so a blank teacher id/name/slug can never match all batches/students; empty key sets match nothing.
- `PortalStateCacheManager.kt`: session cache is bound to both the Firebase UID and role; reads/writes return empty when the binding does not match; binding changes clear the cache.
- `PreferencesManager.kt`: no tokens, secrets or authoritative privilege flags in DataStore (theme, language, UI tier, motion, biometric/flag-secure toggles, role hint, institute branding/GST only).
- `TermsAndConditionsScreen.kt`: real 10-clause policy content, no placeholder text; read-only policy screen (no acceptance gate exists or is required by current code).

## Needs follow-up (not fixed in Phase 4)

- **N1 (Medium):** `RequireAccess` is unwired in production (only its unit test uses it). It depends on a live OpenFGA gateway, so wiring it into offline-first screens would lock users out; wire it in a later phase once the FGA model is deployed and an offline policy cache exists.
- **N2 (Low):** `AppDrawer.isSupportedForRole` is unused (the shell allowlist is authoritative).
- **N3 (Low):** `TeacherScopeMatcher` slug-based matching can collide for distinct teachers with the same normalized name (e.g. "Ravi Kumar" vs "Ravikumar"); ID-based matching is the primary path.
- **N4 (Low):** `ReactiveUdfStateFlowManager.SwitchPortalRole` performs no authorization check; it is UI state only and must never become an access decision.
- **N5 (Info):** `PortalShellScreen` grants teachers the Payroll route; the data shown is scoped in the ViewModel to their own slips, but the module UI itself relies on that scoping.
- **N6 (Info):** `TermsAndConditionsScreen` has no explicit acceptance/consent state.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All Phase 4 files read in full | PASS | 2,679 lines + TeacherScopeMatcher + ViewModel role sections |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `b29a379` |
| No Gradle/kotlinc/adb/Frida locally | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests (`RequireAccessSecurityTest`, `SecurityHardeningVerificationTest`, `BrahmastraShieldSuitesTest`) | NOT TESTED | deferred to CI |
| RBAC denies by default (null/blank role, pending evaluation) | PASS (static) | `RequireAccess.kt:26-47,83-87` |
| Every shell route passes role allowlist + capability check | PASS (static) | `PortalShellScreen.kt:297-313,567-577,681-684,722-726` |
| Privileged routes absent for Student/Parent | PASS (static) | `PortalShellScreen.kt:109-169` |
| Stale `selectedPortalRole` cannot override a live session | PASS (static) | `InstituteViewModel.kt:185-198` |
| Teacher scope blank-string traps | PASS (static) | `InstituteViewModel.kt:3929-3958` |
| Cross-account cache cleared on sign-out | PASS (static) | `InstituteViewModel.kt:1528-1529` |
| No secrets in DataStore | PASS | `PreferencesManager.kt` key inventory |
| Crash-log redaction | PASS (static) | `GlobalExceptionHandler.kt:56-68` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: `paperclip-security-reviewer` dispatched for an independent read-only review; no result was delivered in-session, so none of its output is claimed.
- Slash commands: none.
- Mutation testing tooling: not run; RBAC/scope guards reviewed manually.

## Independent Paperclip review (delivered during Phase 4; its scope was the Phase 3 commit)

The `paperclip-security-reviewer` subagent dispatched in Phase 3 finally returned a full report. Each material claim was re-checked against the source before being recorded here; none is accepted on the agent's word alone.

| Reviewer ID | Sev | Claim | My independent check | Disposition |
|---|---|---|---|---|
| F1 | High | MFA gate is bypassed after credential login | Confirmed: `FirebaseAuthServiceProvider.kt:936` hardcodes `mfaEnabled = false` in the returned profile and `InstituteViewModel.kt:709` sets `mfaChallengePending` from it; the auth-listener hydration (`:1152`) is skipped once `userProfile != null` | **NEEDS FOLLOW-UP (highest priority):** needs client gate hydration + server-side TOTP enforcement before privileged custom tokens |
| F2 | High | Admin username allowlist lets a Firebase account named `admin`/`waqar` overwrite the local Admin vault | Partially valid: authentication is still required (the derived Firebase password), so a name alone is not an escalation. The client-side role switch, hardcoded candidate names and local vault overwrite are real smells | NEEDS FOLLOW-UP |
| F3 | Medium | Local cached credential wins over the server; role flags are only OR-ed | Confirmed; same as Phase 3 N6 | NEEDS FOLLOW-UP (already tracked) |
| F4 | Medium | `SessionFingerprintManager` envelope is issued but never verified; `revokeSession` unwired | Confirmed by grep: zero call sites for `verifySessionEnvelope` and `readHardwareSessionToken` in `app/src/main` | NEEDS FOLLOW-UP (session architecture) |
| F5 | Medium | Persisted revocation is never cleared on unrevoke; revocation lookup skipped when signed out | Confirmed by code reading (`DeviceRevocationGuard.kt:111-121,166-173,194`) | NEEDS FOLLOW-UP |
| F6 | Medium | MFA disable without re-auth; rules do not constrain `mfaEnabled` | Confirmed in `InstituteViewModel.kt:1485-1504`; rules claim not re-audited in this phase | NEEDS FOLLOW-UP |
| F7 | Medium | TOTP lockout/replay state is local and resettable by clearing app data | Confirmed by design (`Rfc6238TotpValidator.kt`) | NEEDS FOLLOW-UP (server-side counter) |
| F8 | Low | Placeholder denylist has two entries; very short secrets accepted | Confirmed | NEEDS FOLLOW-UP |
| F9 | Low | Argon2id parameters are 4 MiB/t=2/p=1 while the KDoc claims 64 MiB/3/2 | Confirmed (`Argon2CredentialHasher.kt:23-25` vs `FirebaseAuthServiceProvider.kt:71`) | NEEDS FOLLOW-UP (raise to >=19 MiB, fix docs) |
| F10 | Low | Immutable `String` password copies | Confirmed; same as Phase 3 N1 | NEEDS FOLLOW-UP (already tracked) |
| F11 | Low | `RoleCapabilityGate` is fed the client-selected role; hardcoded owner emails | Confirmed; same as Phase 3 N9 | NEEDS FOLLOW-UP (already tracked) |
| F12 | Low | Hardcoded public OAuth client ID and owner identities | Confirmed; these are public identifiers, not secrets | INFO |
| F13 | Low | UI lockout is cosmetic; `keepSignedIn` is dead state | Confirmed; same as Phase 3 N2 | NEEDS FOLLOW-UP (already tracked) |
| F14 | Info | Blank bound device ID returns `true` | Confirmed; only pre-login state, documented in P3-4 | INFO |
| F15 | Info | `PortalLoginViewModel` is unused | Confirmed by grep: no references outside its own file | NEEDS FOLLOW-UP (remove or wire) |

Reviewer claims I did **not** confirm: none were rejected outright; F2 was downgraded from "any account can escalate" to "requires authentication, but client trust boundary is weak".

---

# 30-PHASE PROGRAM — PHASE 5 OF 30 (2026-12-06): Firestore rules, Storage rules, indexes, Firebase config & verify hosting

Static-only pass: no Gradle, Firebase emulator, `firebase deploy` or adb locally. Runtime rules verification is deferred to Phases 28–30 (and the emulator suite to Phase 27). Starting checkpoint: `23678e2`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P5-1 | `firestore.rules:311-321` (`isValidLedgerEntry`) | `hasOnly(allowedKeys)` did not include `vendorName`, `gstAmountPaise` or `approvedBy`, which `LedgerEntry.toMap()` always writes. **Every admin ledger/expense write would be rejected** by the rules. | Added the three keys to `allowedKeys` (no access broadening: the rule is still Admin-only and length/type validated where present). |
| P5-2 | `firebase/hosting/index.html`, `firebase/hosting/verify/index.html`, `firebase/hosting-prod/index.html`, `firebase/hosting-prod/verify/index.html` | `cert_id` from `URLSearchParams` was inserted into the Firestore REST path without validation. | Added the same allowlist as the Android app (`^[A-Za-z0-9._-]{1,128}$`) before any fetch. |
| P5-3 | `firebase/hosting-prod/verify/index.html:296-303` | The page told users the certificate was verified against a "64-byte Ed25519 Institute Digital Signature", but the browser only checks that the string looks like 128 hex chars and does a prefix comparison. | Wording now says the QR signature is **display only** and that cryptographic verification happens in the Waqar ERP app. |
| P5-4 | `firebase/hosting*/index.html`, `firebase/hosting-prod/verify/index.html` | Brand/subtitle/footer implied Ed25519 verification in the browser. | Changed to Cloud Firestore registry wording. |
| P5-5 | `firebase.json:45` | CSP lacked `object-src` and `form-action`. | Added `object-src 'none'; form-action 'self';` (inline script still requires `'unsafe-inline'`, documented below). |
| P5-6 | `firebase-blueprint.json` (`UserProfile`) | Schema declared `totpSecret` as a required user field, contradicting the MFA-seed isolation policy (`/mfaSecrets` only). | Removed the property and its `required` entry. |

## Verified real (no change)

- **`firestore.rules` (all 1,265 lines):** no `request.auth == null` shortcut; helpers fail closed on missing auth/role; `isBootstrappedAdminEmail` requires `email_verified == true` (owner email) and `email_verified + role()=='admin'` for the legacy waqar portal email; self-service `users` create/update cannot change `role`, `linkedEntityId`, `isAdmin`, `isTeacher`, `isStudent`, `isParent` or `portalRoles`; `portalCredentials` is Admin-only; `mfaSecrets` is owner-write/owner-or-admin-read; `examPapers` and `examAnswerKeys` are staff-only; students cannot write `examResults`, `attendance` or `examSessions`; UPI `used_utr_locks` and `upi_transactions` are atomically cross-bound with `existsAfter`/`getAfter` and students cannot self-verify; `feeTransactions`, `auditLogs`, `institute_audit_logs`, `immutableLedger`, `server_audit_hash_chain`, `server_audit_chain_meta`, `dpop_nonces`, `rateLimits`, `registrationCounters/Numbers` are append-only or server-only; `certificates` allows exact-document public `get` but `list` only for Admin; the global `match /{document=**} { allow read, write: if false; }` catch-all is intact.
- **Collection coverage:** every collection used by `app/src/main` and `functions/index.js` has a matching rule block (scripted name comparison).
- **Write-schema cross-check:** key sets of the app-written models (`users`, `portalCredentials`, `mfaSecrets`, `students`, `attendance`, `fees`, `exams`, `examPapers`, `examResults`, `materials`, `certificates`, `staff`, `guardians`, `announcements`, `liveClasses`, `aiLogs`, `assets`, `tickets`, `auditLogs`, `backups`, `feesLedger`, `teacherAttendance`, `staffPayroll`, `immutableLedger`, UPI transactions/locks) were compared with the validators; only the ledger mismatch above was found and fixed.
- **`storage.rules`:** strict deny-all; grep confirms the app never uses Firebase Storage (`Firebase.storage`/`StorageReference` absent), so deny-all is correct.
- **`firebase.json`:** database ID matches `firebase_applet_config.xml`; hosting serves `firebase/hosting-prod`; HSTS/preload, `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy` and the `/verify` + `/verify/**` rewrites are correct.
- **`.firebaserc`:** project ID only, no secrets.
- **`firebase/firestore.indexes.json`:** valid JSON; `InstituteRepository` has only single-field `whereEqualTo`/`orderBy` queries (automatic indexes), so no missing composite index was identified (the 12 declared indexes are currently unused by that repository).
- **`404.html` (both copies):** static, no script, no user input.
- **Hosting rendering:** every dynamic value is written with `textContent`/`createElement`; no `innerHTML`, `outerHTML` or `document.write` anywhere (grep + full read).
- **`firebase-blueprint.json`:** no secrets; only public project/collection descriptions.

## Needs follow-up (not fixed in Phase 5)

- **N1 (High, rules over-permission):** `payroll` and `staffPayroll` are readable by `isStaffOrAdmin()`, so any teacher can list every staff salary. The app's UI scopes payroll, but rules do not. Fix requires a query-based rule plus an app query filtered by the teacher's own staff ID.
- **N2 (Medium):** `teacherAttendance` create/update allows any staff member to write any teacher's record.
- **N3 (Medium):** `sessions/{id}` create does not constrain `role`, `expiresAt` or `active`; nothing server-side trusts those fields today (grep: functions never read `sessions`), but that is brittle.
- **N4 (Medium):** `certificates` public `get` allows enumeration when certificate IDs are guessable (student names are PII). It is required by `/verify`, `list` is blocked, and no rate limiting exists at the rules layer.
- **N5 (Low):** `announcements`, `notifications`, `aiLogs`, `payroll`, `teacherAttendance`, `feeInvoices`, `feeTransactions` have no schema validators (role checks only).
- **N6 (High for Phase 27): `firestore.test.js` is stale against hardened rules.** Test 2 expects a self-created `users` doc with `linkedEntityId: 'stu_101'` to succeed, while `firestore.rules:528` requires `linkedEntityId == ''` (the rule is correct: allowing it would grant cross-student reads via `matchesAuthenticatedIdentity`). Test 11 expects an unverified `waqar@portal...` token to bootstrap Admin, which `isBootstrappedAdminEmail` correctly denies. Do **not** loosen the rules; update the tests in Phase 27.
- **N7 (Phase 27 coverage gaps):** no tests for `payroll` read scoping, `teacherAttendance` writes, `sessions` role fields, `exams` student read (questionsJson/DRAFT hiding + batch filter), `examPapers` student denial, `fees` student read, `tickets` requester scoping, `guardians`, `aiLogs`, `announcements`, `feeTransactions` immutability, `certificates` admin write schema, or `students` teacher fee-field protection.
- **N8 (Low):** the verify pages do not cryptographically verify Ed25519 in the browser (no public key is shipped to hosting); the `verificationHash` vs signature prefix heuristic is advisory. CSP keeps `'unsafe-inline'` because the scripts are inline.
- **N9 (Info):** `firebase/hosting/` is not deployed (`firebase.json` serves `hosting-prod`) and still differs cosmetically from prod; both were hardened for certificate-ID validation in this phase.
- **N10 (Info):** `firebase-blueprint.json` still maps `/teachers/{id}` to the biometric entity even though rules forbid `faceEmbedding` there, and it lacks newer collections (`mfaSecrets`, `examPapers`, `teacherBiometricVault`, `device_pubkeys`, `revoked_devices`, server audit chain).
- **N11 (Info):** DEX/AI response cache and other stores are unaffected here; see Phase 1.

## Independent Paperclip review of Phase 4 (received during Phase 5)

Re-checked the material claims myself before recording them:

| Reviewer | Sev | Claim | My check | Disposition |
|---|---|---|---|---|
| F1 | Medium | `RoleCapabilityGate` proves HMAC self-consistency, not a server role, for non-admins without a bound JWT role; `issueCapabilityToken` is public | Confirmed by reading `RoleCapabilityGate.kt:144-201` | NEEDS FOLLOW-UP |
| F3 | Medium | Module content is not inline-gated; `routeAllowed` runs in effects/click handlers | Confirmed; no setter allows an unauthorized route, so this is defense-in-depth | NEEDS FOLLOW-UP |
| F4 | Medium | Route gate is tautological (caller passes its own role), clock-rollback result is ignored, and omitting `allowedRoles` allows every role for `M0*-M2*` | Confirmed at `BrahmastraUnifiedWiringOrchestrator.kt:414-454` (`allowedRoles` default empty → all roles; `causality` stored but not enforced) | NEEDS FOLLOW-UP |
| F7 | Low | `ReactiveUdfStateFlowManager` defaults to ADMIN and accepts unchecked role switch | Confirmed; `resetState()` now clears on sign-out, but the default and unchecked switch remain | NEEDS FOLLOW-UP |
| F8 | Low | In-flight cache write can repopulate after `clearCache()` | Confirmed by reading `PortalStateCacheManager.kt:97-131` | NEEDS FOLLOW-UP |
| F11 | Low | Pre-hydration window where the ADMIN shell can render from the stale role hint | Confirmed (`InstituteViewModel.kt:189-198`, `MainActivity.kt:211`); routes remain fail-closed | NEEDS FOLLOW-UP |
| F12 | Low | Substring name matching in `matchesStudent` can over-match another student | Confirmed (`InstituteViewModel.kt:382-390`) | NEEDS FOLLOW-UP |

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All Phase 5 files read in full | PASS | 4,775 lines (rules 1,265; tests 1,281; hosting 1,319; config 1,610) |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `23678e2` |
| No Gradle/Firebase emulator/deploy/adb/frida | PASS | reads, greps, `git`, Python JSON parse, `node --check` only |
| JSON syntax (`firebase.json`, `.firebaserc`, indexes, blueprint) | PASS | Python `json.load` → all OK |
| `firestore.rules` brace balance | PASS | 178 `{` vs 178 `}` |
| Inline hosting JS syntax | PASS | `node --check` on all 4 extracted scripts → OK |
| Firestore rules unit tests / emulator | NOT TESTED | deferred to Phase 27 / CI |
| Storage rules deployment behavior | NOT TESTED | deny-all static only |
| Hosting DOM XSS runtime test | NOT TESTED | static: `textContent` only, no `innerHTML` |
| Collection names vs rules | PASS | scripted comparison: no missing block |
| Write key-set vs validators | PASS (static) | one mismatch (ledger) found and fixed; type-level validation deferred |
| No secrets in Phase 5 files | PASS | only public project/database IDs |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagents: the Phase 3 and Phase 4 `paperclip-security-reviewer` reports were delivered and their material claims re-verified above; no Phase 5 reviewer result was delivered in-session.
- Slash commands: none.
- Mutation testing tooling: not run; rule predicates reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 6 OF 30 (2026-12-06): Cloud Functions backend (`functions/index.js`, `functions/package.json`)

Static-only pass: no `npm install`, emulator, deploy or Gradle locally. `node --check` and JSON validation were run (explicitly permitted). Full `node --test` is deferred to Phases 28–30. Starting checkpoint: `bbcca01`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P6-1 | `functions/index.js:2383-2505` | `markQrAttendance` was an `onRequest` handler, but its only client (`QrAttendanceClient`) uses the callable SDK, which sends `{data: …}` and expects `{result: …}`. QR attendance could never succeed. | Converted to `onCall`; identity comes from the runtime-verified `request.auth` (never the payload). All HMAC window, batch, geofence and transactional logic preserved. |
| P6-2 | `functions/index.js:2433-2436` | Attendance batch check was skipped when the student's batch was unknown (`batchId && studentBatchId && …`), so a batch-scoped QR was accepted. | Fail closed: `if (batchId && batchId !== studentBatchId) reject`. |
| P6-3 | `functions/index.js:2245-2248` | Same fail-open batch check in `startExamSession`: a student without a resolvable batch could start any batch exam. | Fail closed on batch mismatch or unknown batch. |
| P6-4 | `functions/index.js:2203-2205` | `startExamSession` initialized the authoritative duration from the **client body**, so a legacy exam with no duration gave the student up to 6 hours. | Duration comes only from the exam document (default 1800 s, clamped 10 s–6 h). |
| P6-5 | `functions/index.js:486-522,584-592` | DPoP `htu` was checked for path only, never host/origin, so a proof minted for another origin with the same path suffix would pass. | Added optional `requestHost` binding; `verifyDpopProof` passes `req.hostname`. Existing `_pure` test calls (4 args) are unaffected. |
| P6-6 | `functions/index.js:2114` | `stripCorrectOptionIndex` removed `correctOptionIndex`, `correctAnswer` and `answerKey` but not `explanation`, which can reveal the answer before the exam. | `explanation` is also stripped from student-delivered papers. |
| P6-7 | `functions/index.js:1812-1817` | A Firestore failure while reading `ai_tutor_locks` was swallowed and the AI call proceeded. | Returns HTTP 503 (fail closed) instead of proceeding. |
| P6-8 | `functions/package.json:6-8` | No test script for CI. | Added `"test": "node --test test/*.test.js"`. |

## Endpoint audit table

After the fix there are **8 `onRequest` + 2 `onCall`** exports (previously 9 + 1).

| Export | Status | Notes |
|---|---|---|
| `setupFirstRunAdmin` | **VERIFIED REAL** | Credential provisioning is inside a Firestore transaction (concurrent first-run requests serialize; second gets `ADMIN_ALREADY_EXISTS`). Existing Firebase Auth account for the email requires its Bearer ID token (hijack guard). Rate limited, device-revocation checked, generic errors. Follow-up: the `existingAuthUser` lookup is outside the transaction. |
| `issuePortalCustomToken` | **VERIFIED REAL** | Rate limits by IP and by AppCheck-id+username+IP; active check; `credentialSupportsRole`; constant-time PBKDF2 (120k/12k/65k); generic 401/403 messages; server-signed custom claims. Follow-ups: the env-gated bootstrap write is not transactional; DPoP is not verified on this pre-auth endpoint. |
| `rotateAdminPortalCredentials` | **VERIFIED REAL** | Requires verified Admin token + Admin user doc, current-password proof (constant-time), rate limit, revocation, DPoP, strong new password; Firestore update is transactional. Follow-up: `syncFirebaseAuthPortalUser` result is ignored. |
| `streamInstituteAiTutor` | **FIXED** | Mandatory Firebase ID token; authoritative role from token; rate limit; revocation; DPoP; server prompt guard + 2-strike 24h lock; study allowlist; transactional 5/day + 10s cooldown quota; model cascade; SSE error sanitized (no keys/upstream bodies). Lock lookup now fails closed. |
| `startExamSession` | **FIXED** | ID token, parent block, rate limit, revocation, DPoP; publish/window checks; answers stripped for students; single-use session nonce in a transaction. Batch and duration holes fixed. |
| `markQrAttendance` | **FIXED** | Now callable; ID token, student-only role, rate limit, 15s rolling HMAC (±1 window, constant-time), server-derived student identity, batch and optional geofence checks, transactional anti-duplicate write. |
| `gradeExamSubmission` | **VERIFIED REAL** | ID token, parent block, revocation, DPoP, rate limit; answer key read only from `examAnswerKeys`; marks config from `exams`; ignores client marks; `sessionNonce` constant-time; hard deadline + 30s grace; transaction sets `submitted` and result atomically (double-submit rejected). Notes: client-supplied `studentName`/`paperWatermark`/`hashChainHead` are stored as metadata; `rank` is 0. |
| `sealAuditChainEvent` | **VERIFIED REAL** | Admin-only, rate limited, revocation, DPoP; transactional chain append on `server_audit_chain_meta/head` + `server_audit_hash_chain/{seq}` (concurrent requests serialize, no fork). Follow-up: `biometricActionSignatureHex` is stored without verification. |
| `verifyAuditHashChain` | **VERIFIED REAL** | Admin-only, rate limited, revocation, DPoP; recomputes every hash and compares head/seq with constant-time string comparison. |
| `issueStudentRegistrationNumber` | **VERIFIED REAL** | `onCall` with strict `request.app` App Check, Admin role from the user doc, rate limit, transactional monotonic counter + reservation with collision retry. |
| `functions/package.json` | **FIXED** | Dependencies are only `firebase-admin`/`firebase-functions`; lockfile is tracked; test script added; Node 20 engine matches runtime globals used (`fetch`). |
| `functions/.gitignore` | **VERIFIED REAL** | Ignores `node_modules`, debug logs and all `.env` variants. |

## Needs follow-up (not fixed in Phase 6)

- **N1 (Medium):** `assertDeviceNotRevoked` returns "not revoked" when the device fingerprint is absent. Kept for backward compatibility with older installed clients; a future client-version gate can make it mandatory.
- **N2 (Low):** `dpop_nonces` documents are never pruned (they have `expiresAtMs` but no TTL policy/cleanup).
- **N3 (Info):** App Check is strict only for `issueStudentRegistrationNumber` (`request.app`); all `onRequest` endpoints are best-effort by documented sideload policy, and `X-WCI-App-Cert-Sha256` is advisory (client-supplied) even when `EXPECTED_CERT_SHA256` is configured.
- **N4 (Medium):** `markQrAttendance` enforces the geofence only when coordinates are supplied; omitting them marks attendance with a "geofence client-side" remark.
- **N5 (Low):** Rate-limit bucket IPs come from `req.ip`/`X-Forwarded-For`; verify the platform's trust-proxy behavior so the IP component cannot be rotated.
- **N6 (Medium):** `setupFirstRunAdmin`/`rotateAdminPortalCredentials` ignore `syncFirebaseAuthPortalUser().synced === false`, so a success response may be returned while the Firebase Auth user is missing/out of sync.
- **N7 (Low):** The env-gated bootstrap admin path in `issuePortalCustomToken` is not transactional (requires the server-side bootstrap password).
- **N8 (Medium):** `sealAuditChainEvent` stores `biometricActionSignatureHex` without verifying it.
- **N9 (Low):** `gradeExamSubmission` stores client-supplied `studentName`, `paperWatermark` and `hashChainHead` as if authoritative; `rank` is always 0.
- **N10 (Medium):** Spark-plan legacy password is `SHA-256(password|domain)` (fast hash) for Firebase Auth accounts (also recorded as Phase 3 N10).
- **N11 (Info):** The AI shared cache stores up to 1,000 chars of the first user's prompt (`promptText`), readable by Admin only per rules.
- **N12 (Phase 27 test gaps):** the adversarial suite covers only `_pure` helpers; no tests exercise `startExamSession`, `gradeExamSubmission` deadline/double-submit, the callable `markQrAttendance`, quota transactions, AI strike lockout, registration allocation, or the `setupFirstRunAdmin`/rotation handlers.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| `functions/index.js` read in full | PASS | 3,114 lines in 4 passes |
| `functions/package.json`, `.gitignore`, adversarial test read | PASS | 13 + 7 + 452 lines |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `bbcca01` |
| No npm install / emulator / deploy / Gradle / adb / frida | PASS | reads, greps, `git`, `node --check`, Python JSON only |
| JS syntax after edits | PASS | `node --check functions/index.js` → OK |
| `functions/package.json` JSON | PASS | Python `json.load` → OK |
| `node --test` unit suite | NOT TESTED | Deferred to Phases 28–30 |
| Firebase emulator integration | NOT TESTED | Deferred |
| `_pure` export contract preserved | PASS | all 20 exports still present (`:3092-3114`) |
| Constant-time secret comparisons | PASS (static) | `crypto.timingSafeEqual` in `constantTimeHexEquals`/`constantTimeStringEquals`, used for passwords, HMAC, nonce, DPoP `ath` |
| No raw `err.message` in HTTP responses | PASS (static) | all catch blocks return fixed messages; the test's source regex also enforces it |
| No API keys/secrets in source | PASS | all credentials read from `process.env`; no literal keys |
| Client/server contract parity | PASS (static) | `QrAttendanceClient` callable ↔ `onCall` fixed; other HTTP clients ↔ `onRequest` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: none returned in this phase (earlier reviewer reports were integrated in Phases 4/5 after independent verification).
- Slash commands: none.
- Mutation testing tooling: not run; auth/DPoP/rate-limit/grading guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 7 OF 30 (2026-12-06): Local databases, Room, SQLCipher, crypto vaults, encrypted backups & memory scrubbers

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `626339c`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P7-1 | `app/src/main/java/com/example/data/local/InstituteLocalDatabase.kt:233-257` | SQLCipher passphrase was zeroized only on the success path; a Room build/open failure skipped the scrub. | Passphrase scrub moved into `try/finally` around the whole SQLCipher build/open. |
| P7-2 | `InstituteLocalDatabase.kt:258-273` | Silent plaintext fallback with an ambiguous label ("SQLCipher Native Fallback"). | Logs the SQLCipher error and labels the fallback honestly: `UNENCRYPTED Room SQLite fallback (SQLCipher unavailable)`. `isSqlCipherActive=false` remains truthful. |
| P7-3 | `app/src/main/java/com/waqar/institute/security/MemoryScrubberManager.kt:87-102` | `deobfuscateToCharArray` created an immutable plaintext `String` of the secret, defeating the anti-heap-string purpose. | UTF-8 decoded through a `CharsetDecoder` into a `CharArray`; the intermediate `CharBuffer` is zeroed and the byte buffer scrubbed. |
| P7-4 | `app/src/main/java/com/waqar/institute/security/TeeSecurityManager.kt:170-197` | `inspectHardwareKeyAttestation` reported `isStrongBoxBacked = hasStrongBoxHardware(context)` (device support) instead of the actual key backing, and claimed StrongBox on failure. | Reports `KeyInfo.securityLevel == SECURITY_LEVEL_STRONGBOX` (API 31+) and `false` when unknown. |
| P7-5 | `app/src/main/java/com/waqar/institute/security/InstituteEncryptedBackupManager.kt:31,64-66` | No maximum size on restore; a crafted `.wci` file could exhaust memory. | 128 MB cap enforced before any decryption work. |
| P7-6 | `app/src/main/java/com/waqar/institute/data/repository/OfflineFirstRepository.kt:174-178,215-218` | A failed immediate attendance sync and a failed queue flush were silent. | Both are logged; records stay in the encrypted queue for retry (never dropped). |
| P7-7 | `app/src/main/java/com/example/ai/AiResponseCacheDatabase.kt:498-505` + `InstituteViewModel.kt:1530` | The in-memory L1 AI cache survived sign-out (cross-account residue on a shared device). | Added `clearMemoryCache()` and call it on sign-out; `clearL1ForTests()` delegates to it. |
| P7-8 | `app/src/main/java/com/waqar/institute/data/sync/IdempotentSyncManager.kt:18-25,77,98,123,175,196` | The persisted mutation queue had no actor binding, so a previous account's pending mutations could be flushed under the next account's session. | Added backward-compatible `actorUid`; the flush only replays mutations owned by the active UID (legacy blank entries stay eligible). |

## Verified real (no change)

- `InstituteLocalDatabase`: real SQLCipher factory from a Keystore-bound CSPRNG passphrase; migrations are static SQL without user input (no injection); `MIGRATION_1_2`/`2_3` are non-destructive and match the entity schema.
- `AiResponseCacheDatabase`: SQLCipher on device (skipped only under Robolectric), passphrase arrays zeroized in `finally`, Tink/EncryptedSharedPreferences keyset; deterministic Jaccard/Cosine math.
- `TallySimulatorDatabase`: intentionally isolated plaintext practice DB, starts empty, seeds only standard Tally groups and `Cash`/`P&L`, stores no credentials or institute records.
- `InstituteDatabaseModule`: genuinely wired (dedicated dispatcher used by the DB warm-up; Firestore cache settings applied from the bootstrapper); real bounded thread pool.
- `OfflineFirstRepository`: deterministic idempotency IDs, encrypted local queue, atomic Firestore batch, retry-safe (records removed only after commit).
- `IdempotentSyncManager`: queue stored in Keystore-backed encrypted prefs, canonical sorted-payload digest, chunked batches <= 450, commit-then-remove, explicit failure on unsupported payload types.
- `TinkMaterialVault`: real Tink `Aead`/`StreamingAead` with an AndroidKeystore master key; on real devices it fails closed instead of using an ephemeral key; the ephemeral key exists only for JVM/Robolectric tests.
- `SecurityVault`: StrongBox-preferring `MasterKey` with honest TEE fallback, `EncryptedSharedPreferences` AES256-SIV/AES256-GCM, 32-byte CSPRNG SQLCipher key, and a `PRAGMA rekey` built from hex only (no injection).
- `StrongBoxKeymasterVault`: real `KeyGenParameterSpec` with `setIsStrongBoxBacked`, random per-encryption IV, 128-bit GCM tag, and a posture label derived from `KeyInfo` (StrongBox vs TEE vs software).
- `TeeSecurityManager`: real Keystore AES-256-GCM + HMAC-SHA256, hardware-backed HMAC required for derivation, AAD-bound encryption, no plaintext fallback.
- `InstituteEncryptedBackupManager`: PBKDF2-HMAC-SHA256 (210k) + random 16-byte salt + random 12-byte IV + AES-256-GCM (128-bit tag); legacy 120k fallback only after authentication failure; key and passphrase buffers scrubbed in `finally`. The backup payload builder (`InstituteViewModel.kt:3540-3665`) contains only students/batches/courses - no MFA seeds, password hashes or tokens.
- `MemoryScrubberManager` + `MemoryScrubberLifecycleObserver`: multi-pass overwrite, registered buffers scrubbed on `onStop` and explicit logout, observer installed in `MainActivity.onCreate`.

## Needs follow-up (not fixed in Phase 7)

- **N1 (Info):** the `SupportOpenHelperFactory` copy of the SQLCipher passphrase cannot be zeroized after handoff (library API); the source array is scrubbed.
- **N2 (Medium):** if the Keystore key is invalidated, SQLCipher fails and the app silently switches to the plaintext fallback DB - the encrypted data becomes inaccessible; only a log line is emitted.
- **N3 (Medium):** `TeeSecurityManager.encryptWithTrustZoneTee` is called in `sealSessionInKeystore` but its return value is discarded, and `decryptWithTrustZoneTee` has no caller - the TEE seal is currently dead protection.
- **N4 (Medium):** the AI L2 Room cache is device-wide, not user-scoped (only L1 is cleared on sign-out); needs a uid namespace/column.
- **N5 (Medium):** the Firestore persistent cache is unlimited and unencrypted at rest (app-private SQLite); it is excluded from backup but not SQLCipher-able.
- **N6 (Low):** `HardwareKeystoreVault.decryptWithHardwareKey` keeps a legacy raw 32-byte fallback that returns the payload as plaintext.
- **N7 (Low):** `SecurityVault.rekeyLegacySqlCipherDatabaseIfNeeded` does not scrub the caller's legacy passphrase.
- **N8 (Low):** registered sensitive buffers are held by strong references until a scrub (no unregister API).
- **N9 (Info):** `TinkMaterialVault.isHardwareMasterKeyBound` can be true even when the Keystore master key is software-backed; it has no consumer.
- **N10 (Info):** `TallySimulatorDatabase` is intentionally unencrypted (isolated practice data, no PII).

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 12 Phase 7 files read in full | PASS | 2,751 lines + cross-checked `EnterpriseSecuritySuite` sections and backup producer |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `626339c` |
| No Gradle/kotlinc/NDK/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests (`LocalCryptoVaults*`, `OpenAiSseAndRoomCacheTest`, `EnterpriseAuditRemediationTest`, `StartupResilience*`, `SecurityHardening*`) | NOT TESTED | deferred to CI |
| No ECB / static IV / hardcoded key | PASS (static) | all ciphers are GCM with cipher-generated or `SecureRandom` IVs; keys come from Keystore/CSPRNG; Tink AEAD elsewhere |
| AEAD tag failure fails closed | PASS (static) | no catch returns plaintext; tag errors propagate |
| StrongBox vs TEE reporting honest | PASS after P7-4 | actual `KeyInfo.securityLevel` used; `StrongBoxKeymasterVault` already honest |
| SQLCipher passphrase zeroized | PASS for source arrays | `InstituteLocalDatabase` try/finally; `AiResponseCacheDatabase` finally (factory copy N1) |
| Backup restore size cap | PASS after P7-5 | `MAX_BACKUP_BYTES` check |
| Backup excludes MFA seeds/passwords | PASS (static) | payload builder has no credential/totp/secret keys |
| Memory scrubbers wired | PASS | `MainActivity.onCreate` observer + `onStop` scrub |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagents: no Phase 7 review was delivered in-session; earlier reviewer reports were integrated in Phases 4/5 after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; encryption/decryption/migration/fallback guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 8 OF 30 (2026-12-06): Core ERP data layer, repository, models, `InstituteViewModel` & background sync

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `4d2949d`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P8-1 | `InstituteViewModel.kt:777-795,1528-1557` | **MFA login bypass (HIGH, verified in Phase 3/4):** the credential-login result always carried `mfaEnabled=false`, so the TOTP gate never appeared and realtime streams started. | New `hydrateMfaGateForProfile()` reads the authoritative `/users/{uid}` + owner-only `/mfaSecrets/{uid}`, migrates legacy seeds, sets the challenge, and streams start only when MFA is not required. |
| P8-2 | `FirebaseAuthServiceProvider.kt:2329-2350` + `InstituteViewModel.kt:281-335,274-277,1639` | The bound session envelope was issued and stored but never verified (`verifySessionEnvelope` had zero call sites); the stored JSON also interpolated unescaped values. | Seal now stores `issuedAt/expiry/nonce/hmac/fp` via `JSONObject` (no corruption/injection); `ensureActiveSessionOrSignOut()` verifies device binding, HMAC, expiry and persisted revocation once per process and signs out on mismatch. |
| P8-3 | `InstituteViewModel.kt` 12 functions (guards at `:1130,1944,2425,2530,2693,3119,3335,3690,3728,3809,4014`) | Privileged actions whose Firestore rules are Admin-only had no role guard, so optimistic local state could report success after a server denial (`deleteStudent`, fee invoice, UPI approve/reject, payroll, certificate, backup create/export/restore, suspension, credential delete). | Added `requireAdminRole()` after `ensureActiveSessionOrSignOut()` on every listed action. |
| P8-4 | `InstituteViewModel.kt:1962-1965` (`linkStudentAadhaar`) | Aadhaar linking had no authorization guard (any session could invoke it) and relied on Firestore denial. | Requires an active session + Admin role; 12-digit validation and masked-only persistence (`XXXX-XXXX-1234`) preserved. |
| P8-5 | `InstituteRepository.kt:940-961` (`saveExamAnswerKey`) | Payload wrote `answers`/`totalQuestions` without `id`/`answersByMasterQId`, so `firestore.rules isValidExamAnswerKeyDoc` **rejected every answer-key write**. | Writes the rule-required schema (`id`, `answersByMasterQId`, `questionCount`, server `updatedAt`); the grader already reads `answersByMasterQId`. |
| P8-6 | `InstituteRepository.kt` staff/student/guardian save methods | `PERMISSION_DENIED` and other permanent errors were logged as "deferred cloud sync" (treated as offline). | Only true offline/network errors defer; everything else goes through `FirestoreErrorHandler` (surfaced to callers). |
| P8-7 | `FirestoreErrorHandler.kt:53-58,92-95` | The exception message was the full diagnostic JSON, leaking internal Firestore paths into UI banners. | User-facing message is generic; the PII-redacted JSON is logged and kept as `diagnosticJson`. |
| P8-8 | `OfflineFirstRepository.kt:185-194` | The Room offline attendance queue had no actor binding, so User A's queued records could be flushed under User B. | Flush filters by `markedByUid` for the active UID (legacy blank rows stay eligible), matching Phase 7's queue fix. |
| P8-9 | `InstituteViewModel.kt:3816` (`restoreEncryptedWciBackup`) | Restore accepted any decrypted JSON without a schema version check. | Requires `version == "WCI_BACKUP_V1"` (plus the P8-3 Admin guard). |

## Verified real (no change)

- `InstituteRepository`: `resolveFirestoreDatabaseId` reads `R.string.firestore_database_id` and its fallback equals the resource value (no drift); the local credential vault is Keystore-backed and stores only hashes/salts (no plaintext passwords); `removeCachedCredentialLocally` deletes both encrypted and legacy entries; `observe*` flows close on listener errors; `observeExams` degrades to an empty paper map for students (staff-only `/examPapers`).
- `InstituteModels`: `UserProfile.toMap()` never writes `totpSecret`; `StudentRecord`/`AttendanceRecord`/`PortalCredential` key sets match the Phase 5 rule validators.
- `StudentRegistrationNumberClient`: calls the authoritative `issueStudentRegistrationNumber` callable, validates `^\d{12}$`, and has no client-side sequential fallback.
- `InstituteBackgroundSyncWorker`: scheduled from the bootstrapper, network-constrained, exponential backoff, and bounded retries (`runAttemptCount < 4`) before `Result.failure`.
- `FirestoreErrorHandler`: the structured JSON nulls uid/email/tenant/provider identity before logging.
- `InstituteViewModel`: role-scoped recomputation, MFA-gated streams (`startRealtimeStreamsIfNeeded`), single-device binding, and sign-out scrubbing were verified across all 3,969 lines.

## Needs follow-up (not fixed in Phase 8)

- **N1 (Medium): Fix 2 (verified MFA enrollment) not applied.** The settings UI is a bare switch (`ReportsInventorySupportSecuritySettingsModules.kt:870`), outside this phase's file scope. Recommended: add a confirm-code step (`toggleMfaEnrollment(true)` provisions the seed; `confirmMfaEnrollment(code)` enables it only after a valid TOTP).
- **N2 (Medium):** offline MFA hydration depends on the cached `/users` doc and cannot read `/mfaSecrets` offline; an MFA user with no cached secret is blocked (fail closed by design).
- **N3 (Low):** the sealed envelope is verified against its own recorded role; role authorization remains with the capability gate.
- **N4 (Low):** seals written by older versions (no `issuedAt/nonce`) are skipped so upgrades do not sign users out.
- **N5 (Medium):** `adminApproveUpiTransaction` re-reads only the UPI document inside the transaction; two admins approving different transactions concurrently can lose a `paidFeePaise` update.
- **N6 (Medium):** `updateFeeInvoice`, `addLedgerEntry`, `configureStudentAutoEmiAndMonthlyFee`, `recordExamResult`, `saveStaffMember` and `triggerMonthlyEmiDeductionNotice` are also Admin-only at the rules layer but still lack the VM guard (same class as P8-3).
- **N7 (Low):** `PortalAuthRepository` local-first lookup still has no TTL (Phase 3 N6).
- **N8 (Info):** `observeCollection` caps live lists at 500 documents; paging covers larger directories separately.
- **N9 (Info):** `createCloudBackupSnapshot` returns the summary JSON before the async Firestore save completes.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All Phase 8 files read in full | PASS | `InstituteViewModel` 3,969 lines + `InstituteRepository` 1,247 + models 1,026 + handler/client/worker |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `4d2949d` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; every modified region re-read |
| Unit tests (`InstituteRepositoryRuleTest`, `AdminPersistence*`, `Remediation*`, `EnterpriseAudit*`, `SecurityHardening*`) | NOT TESTED | deferred to CI |
| MFA gate enforced before streams | PASS (static) | `InstituteViewModel.kt:790-795,1528-1557` |
| Session envelope actually verified | PASS (static) | `InstituteViewModel.kt:274-277,281-335` |
| Admin-only actions guarded | PASS (static) | 12 `requireAdminRole` call sites |
| Aadhaar never logged/persisted in full | PASS (static) | masked label only (`:1962-1999`) |
| Registration number has no fake fallback | PASS | `StudentRegistrationNumberClient.kt` |
| Worker retries bounded | PASS | `InstituteBackgroundSyncWorker.kt:46-53` |
| Answer-key payload matches rules | PASS (static) | `InstituteRepository.kt:949-961` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: none was delivered in this phase; earlier reviewer reports were integrated in Phases 4/5 after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; RBAC/MFA/session/write guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 9 OF 30 (2026-12-06): Attendance, rolling HMAC QR, CameraX scanner, geofencing & teacher attendance sync

Static-only pass: no Gradle/kotlinc/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `2090824`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P9-1 | `app/src/main/java/com/example/attendance/AntiProxyAttendanceManager.kt:255-268` | Campus geofence accepted stale or wildly inaccurate fixes (cached `lastLocation`, 1 km accuracy) against a 50 m radius. | Rejects accuracy > 100 m and fixes older than 60 s (monotonic `elapsedRealtimeNanos`) before computing distance. |
| P9-2 | `AntiProxyAttendanceManager.kt:157-184` | Scanned QR had no length bound or field-format validation before splitting/HMAC. | 16–512 char bound, batch ID allowlist `^[A-Za-z0-9._-]{1,80}$`, 64-hex signature check, KDoc corrected (client requires the current window; the server tolerates the previous one). |
| P9-3 | `app/src/main/java/com/example/attendance/CameraXQrScannerDialog.kt:214-229` | Raw ML Kit barcode text crossed into the verifier/server unbounded. | Accepts only 8–512 chars before the single-scan debounce callback. |
| P9-4 | `app/src/main/java/com/waqar/institute/biometric/TeacherAttendanceSyncManager.kt:90-98` | Biometric evidence was trusted blindly: any cosine/liveness (including 0) marked PRESENT. | Requires `cosine >= FaceBiometricVerificationEngine.COSINE_MATCH_THRESHOLD` (0.88) and finite liveness > 0. |
| P9-5 | `TeacherAttendanceSyncManager.kt:45-68,81` | The offline queue fallback was unreachable: the session profile was loaded from `Source.SERVER` only, so offline marking always failed first. | Marking allows the encrypted persistent cache when the server is unreachable; the cutoff path stays server-only. |
| P9-6 | `TeacherAttendanceSyncManager.kt:31-37,212` | Dates and the 10:30 cutoff used the device timezone. | Explicit `Asia/Kolkata` for date/time formatting and the cutoff calendar. |
| P9-7 | `app/src/main/java/com/waqar/institute/academic/AcademicProSuiteEngine.kt:70-74,60-64` | Student QR parsing had no input bound and IDs containing `|` could produce unparseable payloads. | Length cap 16–512 and `|` sanitized in all canonical fields. |
| P9-8 | `app/src/main/java/com/example/ui/modules/AcademicsAndFinanceModules.kt:994-1012` | `setAttendanceScreenCaptureShield` was never called, so the rolling QR screen was not `FLAG_SECURE` protected. | Wired with `DisposableEffect` (enable while the QR dialog is shown, clear on dispose). |
| P9-9 | `AcademicsAndFinanceModules.kt:1293-1296` | A cached `geofenceVerified` flag let student scans call the server without coordinates, silently skipping the server geofence. | Students always acquire a fresh fix; coordinates are passed only on success. |

## Verified real (no change)

- `AntiProxyAttendanceManager`: server-provisioned HMAC key from Keystore-backed encrypted prefs with **no hardcoded fallback** (throws when missing), constant-time `MessageDigest.isEqual`, persisted nonce replay store with pruning, 8-byte `SecureRandom` nonce, mock detection on API 31+ and legacy, real `FLAG_SECURE` toggle, real ZXing bitmap rendering.
- `QrAttendanceClient`: uses the callable SDK; field parity with `markQrAttendance` (`qrPayload`, `latitude`, `longitude`) is exact after Phase 6's `onCall` conversion.
- `markQrAttendanceViaServer` (`InstituteViewModel.kt`): no direct Firestore attendance write, server rejections surfaced to the user.
- `CameraXQrScannerDialog`: `imageProxy.close()` on every path (success/failure complete listener and the else branch), `PreView/ImageAnalysis` unbound on dispose, executor `shutdownNow`, single-scan `AtomicBoolean`.
- `TeacherGpsGeofenceVerifier`: real `Location.distanceBetween` geofence, mock detection (`isMock`/`isFromMockProvider`/provider name), accuracy ceiling, monotonic freshness, teleport/plausible-speed check, permission check, and real institute coordinates (not 0,0).
- `TeacherAttendanceSyncManager`: server-verified session identity bound to `linkedEntityId`, teacher role required, attendance payload matches the 12-key rule schema.

## Needs follow-up (not fixed in Phase 9)

- **N1 (High):** `configureServerProvisionedQrSigningKey` has **no caller anywhere**, and no Cloud Function distributes `ATTENDANCE_QR_HMAC_KEY`. The teacher rolling QR therefore cannot be signed (`statusMessage` says the key is not provisioned), so the dynamic QR attendance flow cannot work end-to-end. Needs a key-provisioning design (authenticated per-institute/per-batch key delivery, or server-signed rolling tokens).
- **N2 (Medium):** the `markQrAttendance` server geofence is optional (skipped when coordinates are absent). The client now always sends them for students, but the server should require them for QR attendance.
- **N3 (Medium):** `isMockLocation` is not part of the callable contract, so the server cannot detect mock GPS; a modified client can spoof coordinates.
- **N4 (Medium):** `AcademicProSuiteScreen` passes `blinkVerified = false`, so the QR+face dual-factor flow always rejects (feature disabled, fail closed).
- **N5 (Medium):** the QR HMAC key is a shared symmetric secret on every teacher device; one compromised device can forge QR codes for its window.
- **N6 (Low):** `TeacherGpsGeofenceVerifier` keeps static last-fix state across sessions/users (possible false teleport rejection).
- **N7 (Low):** the daily cutoff depends on the device clock (timezone is now fixed, clock tampering is not solved).
- **N8 (Low):** the client burns the QR nonce before the server confirms; a failed server call needs a fresh scan.
- **N9 (Info):** the client rejects the previous window while the server tolerates it, so a scan right at a window boundary can fail client-side.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All Phase 9 files read in full | PASS | 5 scope files (1,152 lines) + cross-check sections |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `2090824` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; every modified region re-read |
| Unit tests (`PdfMcq*`, `Phase4*`, `EnterpriseAuditRemediationTest`, `SecurityHardening*`) | NOT TESTED | deferred to CI; inspected contracts preserved |
| Constant-time HMAC comparison | PASS (static) | `MessageDigest.isEqual` in client and server |
| No hardcoded QR key fallback | PASS (static) | throws when the server key is missing |
| Encrypted QR prefs | PASS | `HardwareKeystoreVault.openEncryptedPreferences` |
| Mock-GPS detection (both APIs) | PASS | `isLocationMocked` / `isMockLocation` |
| Accuracy/staleness bounds | PASS after P9-1 | `AntiProxyAttendanceManager.kt:255-268` |
| Client/server payload parity | PASS (static) | `qrPayload`/`latitude`/`longitude` only |
| No direct attendance write in `markQrAttendanceViaServer` | PASS | `InstituteViewModel.kt:2234-2255` |
| `imageProxy` always closed | PASS | complete listener + else branch |
| Single-scan debounce | PASS | `AtomicBoolean.compareAndSet` |
| QR input bounds | PASS after P9-2/P9-3/P9-7 | length + format checks at all three layers |
| Server QR signing key provisioned | FAIL | no caller, no distribution endpoint (N1) |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; HMAC/replay/mock-GPS/geofence/biometric guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 10 OF 30 (2026-12-06): Biometrics, FaceNet matching, liveness, spoof detection & biometric gates

Static-only pass: no Gradle/kotlinc/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `e959af3`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P10-1 | `FaceLivenessManager.kt:202-225` | Blink liveness passed on any two static eye states in any order (open+closed), so a sequence ending closed passed. | Requires a real open → closed → open progression across ordered frames. |
| P10-2 | `HardwareBiometricAttestor.kt:127-134` | `SLIGHT_HEAD_TURN_LEFT` and `SLIGHT_HEAD_TURN_RIGHT` were identical (`yaw <= -10 || yaw >= 10`), so the randomized challenge could be satisfied by turning the wrong way. | Direction-specific checks (LEFT negative yaw, RIGHT positive yaw). |
| P10-3 | `HardwareBiometricAttestor.kt:185-195` | `issueKeystoreAttestedPassReceipt` still emitted a receipt when the Keystore seal failed (digest of raw payload, `hardwareBackedKey=false`). | Throws on real devices when sealing fails; the Robolectric test contract (headless receipt) is preserved. |
| P10-4 | `MultiStageBiometricCoordinator.kt:196-218` | Admin step-up validity used wall-clock time, so a clock rollback extended the 10-minute window. | Monotonic `SystemClock.elapsedRealtime()` defaults; existing tests pass explicit values unchanged. |
| P10-5 | `StudentFaceEnrollmentManager.kt:41-44,290-311` | `decodeDataUriToBitmap` decoded arbitrary Base64 before any bound (OOM DoS) and did not cap dimensions. | Base64 length, decoded byte and 4096 px dimension caps (magic-byte check retained). |
| P10-6 | `FaceBiometricVerificationEngine.kt:45-48,353-372` | Same unbounded decode, plus no magic-byte validation at all. | Same caps + JPEG/PNG/WebP magic-byte validation. |
| P10-7 | `AdminFaceConversionAndGateManager.kt:215-236,538,619` | `enrollConvertedAdminToFirebase` and `provisionBranchAdminCredentialsOnly` could be invoked without proving Admin authority; the first caches an Admin credential locally before a Firestore write that may be denied. | `requireAdminAuthority()` (server-signed role claim, or configured local Admin identity) at the start of both. |

## Verified real (no change)

- `FaceBiometricVerificationEngine`: the header honestly states no MobileFaceNet model is bundled (confirmed: `app/src/main/assets/` is empty); real CS-LBP/Sobel 128-D extraction and alignment; JNI method names match `MobileFaceNetCosineMatcher.cpp` (full C++ audit is Phase 20); `computeCosineSimilaritySafe` rejects wrong lengths, non-finite values and zero norms; enrollment lookup is fail-closed (`Missing`/`Corrupted`/`Unavailable` never pass verification); spoof detector wired into live verification; biometric templates are never written to plaintext prefs (throws when the encrypted vault is unavailable).
- `StudentFaceEnrollmentManager`: Keystore-backed prefs, mandatory landmarks, single-face requirement, head-pose/eye checks, 0.85 threshold, no embedding logging.
- `BiometricScreenSpoofDetector`: real 64×64 Laplacian/glare/luminance-variance analysis, fail-closed on recycled/zero-size bitmaps, honest TFLite-presence reporting.
- `FaceLivenessManager`: `SecureRandom` head-turn challenge, multi-frame minimum, single-face enforcement, monotonic challenge window, head-yaw validation, L2 normalization.
- `HardwareBiometricAttestor`: `SecureRandom` challenge selection, real Camera2 `LENS_FACING_FRONT` check, StrongBox/TEE AEAD sealing, `BiometricPrompt` CryptoObject path with an explicit `verifiedByHardwareBiometricPrompt` flag.
- `MultiStageBiometricCoordinator`: real blink/yaw/cosine thresholds, cumulative proctoring strikes, bounded step-up window.
- `TeacherBiometricGateManager`: ordered live blink, 50 m GPS geofence before the camera opens, mock-location rejection, encrypted-prefs migration, identity normalization, `FLAG_SECURE` on the gate, `imageProxy.close()` on every path.
- `AdminFaceConversionAndGateManager`: `SecureRandom` one-time password with Fisher-Yates shuffle, StrongBox-preferring vault, templates only in the Keystore vault and Admin-only `/adminFaces`, spoof detection before admin face matching, no bundled admin photo asset.

## Needs follow-up (not fixed in Phase 10)

- **N1 (Medium):** `AdminBiometricGateOverlay` is a pass-through; the "mandatory Admin face gate" described in the object KDoc is disabled by configuration (Admin access rests on password login).
- **N2 (Medium):** `TeacherBiometricGateManager`'s 24-hour persistence is write-only (`isTeacherVerifiedWithin24Hours` has no caller); the gate uses in-memory per-login state, and `recordSuccessful24HourVerification` falls back to plaintext prefs for its timestamp when encrypted prefs fail.
- **N3 (Medium):** `enrollOrVerifyTeacherLiveBlinkWithFaceObject` auto-enrolls a face when no template exists, contradicting the class doc's "never auto-enroll"; it relies on the caller having a verified teacher identity.
- **N4 (Medium):** no `mobilefacenet.tflite` is bundled, so matching is geometric only; `requiresSecondaryFactor=true` is returned, but not every caller enforces a secondary factor.
- **N5 (Medium):** `verifyLiveBitmapAgainstAdminVault` combines scores with `max()`, so a pure visual-signature match can pass the 0.85 Admin threshold.
- **N6 (Low):** `TeacherBiometricGateOverlay` has no `BackHandler`; Back exits the activity (it cannot open the portal).
- **N7 (Low):** `FaceLivenessManager` reports cosine `1.0` when no master embedding is supplied.
- **N8 (Low):** `ExamFaceAuthViewModel` does not run multi-frame liveness or screen-spoof detection (single-frame landmarks/eye-open only).
- **N9 (Low):** `StudentFaceEnrollmentManager`'s geometry fallback returns `e1` for a degenerate face.
- **N10 (Low):** `signCriticalAdminActionWithCryptoObject` falls back to a non-biometric Keystore signature on several error paths (flagged via `verifiedByHardwareBiometricPrompt=false`).
- **N11 (Info):** the head-turn sign convention vs ML Kit mirroring is unverified (no runtime).
- **N12 (Info):** biometric tests (`BiometricPart2VerificationTest`, `Phase4SecurityAdversarialTest`, `BrahmastraShieldSuitesTest`) are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All Phase 10 files read in full | PASS | 5,139 lines across 9 files |
| `mobilefacenet.tflite` presence verified | PASS | `app/src/main/assets/` empty; engine documents the fallback |
| JNI names match the C++ implementation | PASS | `nativeComputeCosineSimilarity` / `nativeNormalizeEmbedding` |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `e959af3` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred to CI |
| NaN / zero-vector / length-mismatch cosine fails closed | PASS (static) | `computeCosineSimilaritySafe`, `isValidEmbeddingVector` |
| CSPRNG challenges | PASS | `SecureRandom` in both challenge generators |
| Multi-frame liveness requires progression | PASS after P10-1 | `FaceLivenessManager.kt:202-225` |
| No plaintext biometric templates | PASS (static) | write paths throw without the encrypted vault |
| Student missing template fails closed | PASS (verify path) | `evaluateLiveVectorAgainstEnrollment` |
| Back/dismiss cannot open the gated portal | PASS | gate replaces portal content; no dialog to dismiss |
| Admin step-up immune to clock rollback | PASS after P10-4 | monotonic clock |
| Admin provisioning authorized | PASS after P10-7 | `requireAdminAuthority` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; cosine/NaN/liveness/challenge/step-up/gate guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 11 OF 30 (2026-12-06): Exams, CBT, anti-cheat, proctoring, kiosk, tamper-proof clock & answer-key vault

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `e3a2f35`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P11-1 | `app/src/main/java/com/example/exam/ExamRepository.kt:118-133` | **Phase 1 M2:** release builds fell back to the publicly committed `FALLBACK_PEPPER` when no pepper was provisioned. | Release uses a per-process CSPRNG pepper; debug/Robolectric keep the deterministic constant for tests. |
| P11-2 | `app/src/main/java/com/example/exam/PdfMcqBankParser.kt:47-49,57-69,144-160` | Uploaded documents were read fully into memory with no input cap. | 25 MB bounded read; oversized/unreadable files return an explicit warning result. |
| P11-3 | `PdfMcqBankParser.kt:191-199,216-242` | **Zlib/PDF bomb:** `inflateZlibSafe` had no decompressed-size cap, so a small stream could exhaust the heap. | 8 MB per-stream and 24 MB total decoded budgets; text accumulation also capped. |
| P11-4 | `PdfMcqBankParser.kt:450-500` | Up to 8 rendered page bitmaps (~62 MB) were never recycled after the vision call. | Bitmaps recycled in `finally`. |
| P11-5 | `app/src/main/java/com/waqar/institute/exam/ChatGptBulkMcqFileParser.kt:63-67,229-231` | An unparseable/missing answer silently became option A (`0`). | `parseAnswerLetterOrIndex` returns `-1`; all three callers already require `0..3`, so such questions are dropped instead of mis-keyed. |
| P11-6 | `app/src/main/java/com/example/exam/ExamViewModel.kt:112-129` | `PreExamSecurityGate` (root/hook, emulator, ADB, developer options, VPN, external display, accessibility, Bluetooth earpiece, clipboard) was **never wired** into the exam start; only a non-blocking root banner existed. | Gate runs before the paper is unlocked and blocks on real devices; Robolectric keeps its bridge. |
| P11-7 | `app/src/main/java/com/example/exam/QuestionBank.kt:59-70` | Shuffle seed used JVM `String.hashCode()` (predictable and collision-prone across students). | SHA-256 seed over student/exam/session (option remapping unchanged). |

## Verified real (no change)

- `ExamRepository`: `SanitizedExamQuestion` never carries `correctOptionIndex`/`explanation`; sealed answer keys live only in an ephemeral in-memory vault and are scrubbed; `safeAnswerCachePrefs` is Keystore-backed (null only under Robolectric); `startAuthoritativeExamSession` fails closed on real devices (no local authoritative fallback); request/response fields match `startExamSession`/`gradeExamSubmission`; locally graded results are never saved (`gradedByRemoteServer` required).
- `ExamViewModel`: `FLAG_SECURE`, kiosk Lock Task, external-display watchdog, multi-window auto-submit, background-strike auto-submit, server-authoritative session binding, kiosk/watchdog re-arm on failed submission, full cleanup in `releaseExamSecurityShield`.
- `StudentExamPortalViewModel`: monotonic timers, server-deadline binding, per-student shuffle wrapper.
- `TamperProofExamClock`: monotonic anchor, encrypted persisted hard deadline, pinned time-sync client, strict 24-hour parsing, `Date` header parsing.
- `ActiveExamAntiCheatGuard`: during an active exam all AI prompts are blocked (the token overlap loop is effectively superseded by the final `return true`, which is maximally strict).
- `PreExamSecurityGate`: real ADB, developer-options, VPN transport, Bluetooth audio, clipboard scrub, external display and accessibility checks (now actually wired by P11-6).
- `ExamDisplayAndKioskShield`: real `DisplayManager` listener with unregister, Lock Task engage/release.
- `MicroVmExamSandboxManager`: JNI symbol matches `MicroVmExamSandboxEngine.cpp` (`Phase 20` audits internals), 64 KB payload cap, honest failure result.
- `PerStudentExamShuffleEngine`: grading maps original option indices, so shuffling cannot cause grading errors; per-process `SecureRandom` seed.
- `AdminExamSchedulerViewModel`: real scheduling with second-level durations and answer-key vaulting.
- `AdminPdfQuestionBankSchema`: output respects `isValidExamPaper` bounds and the 19.5 KB `questionsJson` budget; `toFirestoreDocumentMap()` (answer-bearing) is referenced only by tests, while production publishing goes through `saveExam` (paper split into staff-only `/examPapers`).
- `QuestionBank`: Fisher-Yates + option shuffle correctly remaps `correctOptionIndex`.

## Needs follow-up (not fixed in Phase 11)

- **N1 (Medium):** `ExamViewModel` does not enforce a successful kiosk engage; lock-task failure is best-effort.
- **N2 (Low):** Window focus loss only warns; it does not auto-submit at a strike limit.
- **N3 (Medium):** `ActiveExamAntiCheatGuard.isStudentExamActive` returns true for any user while any exam is active (`|| activeExamStudentId.isNotEmpty()`), and the session is not cleared on sign-out.
- **N4 (Medium):** `QuestionBank.fullQuestionPool` has every correct answer as option A until shuffled; any unshuffled consumer is trivially guessable.
- **N5 (Low):** `PerStudentExamShuffleEngine` KDoc claims deterministic HMAC seeding but uses a per-process `SecureRandom` seed (paper differs after a restart; grading is unaffected).
- **N6 (Medium):** `parseSerialMcqText` still defaults a missing answer to option A (`ExamRepository.kt` sealed grading is separate; the admin must review imported banks).
- **N7 (Medium):** after a device reboot the monotonic anchor is lost; wall-clock rollback can extend the *client* timer (the server hard deadline and `gradeExamSubmission` remain authoritative).
- **N8 (Low):** time sync falls back to an unpinned `HttpURLConnection` `Date` header.
- **N9 (Info):** `ExamSubmissionSyncWorker` always returns failure by design (legacy client-graded jobs are dropped).
- **N10 (Info):** `AdminPdfQuestionBankService` has no client-side staff authorization (Firestore rules enforce it).
- **N11 (Info):** exam face-auth is single-frame (Phase 10 N8).

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 14 Phase 11 files read in full | PASS | 3,895 lines + cross-check sections |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `e3a2f35` |
| No Gradle/kotlinc/NDK/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests (`PdfMcq*`, `Phase4*`, `SecurityHardening*`, `EnterpriseAudit*`) | NOT TESTED | deferred to CI; inspected contracts preserved |
| Answer key never in sanitized UI state | PASS (static) | `SanitizedExamQuestion` has no answer fields |
| No saved client-graded result | PASS (static) | `submitSanitizedExamResult` requires `gradedByRemoteServer` |
| Server deadline authoritative | PASS (static) | `gradeExamSubmission` rejects late submissions |
| PDF/zlib bomb capped | PASS after P11-2/P11-3 | 25 MB input, 8 MB/stream, 24 MB total |
| Missing answer no longer defaults to A (bulk parser) | PASS after P11-5 | returns `-1` |
| Missing answer default in serial parser | FAIL (documented N6) | `resolvedAnswer ... ?: 0` |
| Pre-exam gate genuinely wired | PASS after P11-6 | `ExamViewModel.kt:112-129` |
| JNI parity (micro-VM) | PASS (symbol name) | `MicroVmExamSandboxEngine.cpp:11` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; deadline, strike, stripping, shuffle-remap and pre-exam guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 12 OF 30 (2026-12-06): Fees, zero-fee UPI, Auto-EMI, payroll, immutable ledger & financial crypto guards

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `4fb0b1e`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P12-1 | `app/src/main/java/com/waqar/institute/upi/ZeroFeeUpiPaymentEngine.kt:1180-1182` | `observeUpiTransactions` dropped `prev_record_hash`, `record_sha256_hash` and `chain_index`, so the SHA-256 fee hash chain could never be verified from cloud reads (`verifyFeeLedgerHashChain` silently skipped blank hashes). | The three chain fields are now parsed from Firestore docs. |
| P12-2 | `app/src/main/java/com/waqar/institute/ledger/ImmutableEventSourcedLedger.kt:65-88` | Two divergent schemas were written to `immutableLedger`; the ledger's schema could not be read by `InstituteRepository.observeImmutableLedger`/`appendImmutableLedgerRecord`. | Unified to the `ImmutableLedgerRecord` field set (`sequenceNumber`, `previousHash`, `currentHash`, `action`, `actorUid`, `payloadJson`, `timestampEpochMs`, `createdAt`) while keeping the hash-based doc ID. |
| P12-3 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` (guards at `:2766-2767`, `:2854-2855`, `:2911-2912`, `:2734-2735`) | Admin-only financial mutations lacked a role guard: Auto-EMI config, EMI billing notice, ledger entry, merchant-alert reconciliation. | `requireAdminRole(...)` added after the active-session check. |
| P12-4 | `InstituteViewModel.kt:47,125,2435-2438,2486,2781-2782,2915-2916,3355-3358` | `INR * 100` on unbounded `Long` inputs can overflow negative, corrupting paid amounts and payroll. | `safeInrToPaise()` with a ₹10 crore ceiling used for fee invoices, fee updates, payroll, ledger and Auto-EMI configuration. |

## Verified real (no change)

- `ZeroFeeUpiPaymentEngine`: the `upi://pay` URI is built with `Uri.Builder.appendQueryParameter` (no parameter injection); merchant VPA and amount are validated (`validateUpiVpa`, `validateUpiAmountPaise`); the 5-layer challenge uses a Keystore-backed HMAC secret, CSPRNG nonce, constant-time `MessageDigest.isEqual`, 120 s window, `txnRef` binding and nonce replay rejection; the UTR claim is an atomic batch bound by `firestore.rules` `existsAfter/getAfter`; RASP/overlay checks lockdown the flow; students cannot self-approve (`VERIFIED_PAID`/`verified_by_uid` are Admin-only in rules); `toFirestoreMap` satisfies the rule validator's required fields.
- `UpiAndAutoEmiPortalScreen`: the Admin command section is role-gated; Student/Parent sections render the ViewModel-scoped ledger only; no hardcoded dummy rows; approval goes through the hardware-biometric `CryptoObject` path.
- `ImmutableEventSourcedLedger`: real SHA-256 chaining, constant-time digest comparison, external chain verification.
- `HomomorphicLedgerGuard`: real affine homomorphic masking over the 2^127−1 Mersenne prime with modular inverse, homomorphic addition, HMAC batch seal and constant-time verification; wired in `BrahmastraUnifiedWiringOrchestrator` and covered by `BrahmastraShieldSuitesTest`.
- `ZkpAndCrdtConsensusEngine`: real Schnorr Fiat–Shamir proof over a 768-bit safe prime with subgroup membership checks, bounds checks and challenge recomputation; vector-clock merge is real.
- `EnterpriseInputUploadValidator`: strict Base64, magic-byte and format bounds; `validateUpiVpa` rejects URI metacharacters; `validateUpiAmountPaise` requires `> 0` and a cap.

## Needs follow-up (not fixed in Phase 12)

- **N1 (High, operational):** the merchant VPA `9235528409@ptyes` is a hardcoded constant. Confirm it belongs to the institute and move it to server-controlled configuration.
- **N2 (Medium):** `resolveApkSignatureSha256` returns `"UNAVAILABLE_SIGNATURE"` (and a hardcoded default when `context == null`) instead of failing closed; normal release builds use the configured pin.
- **N3 (Medium):** the returning-intent UTR parser accepts 6+ alphanumeric characters without a strict 12-digit NPCI check before locking (Admin 1-tap approval remains the gate).
- **N4 (Medium):** the fee hash-chain head/index are per-process and never reconciled with Firestore; `verifyFeeLedgerHashChain` only proves internal consistency.
- **N5 (Low):** `localUtrLocks`, `consumedNonces` and chain state are not cleared on sign-out (intentional for global UTR uniqueness).
- **N6 (Low):** homomorphic unmask returns a signed `Long`; sums above p/2 would misreport (bounded in practice by the fee caps).
- **N7 (Low):** `HomomorphicLedgerGuard` falls back to an in-memory software HMAC key if the Keystore key cannot be created.
- **N8 (Info):** the ZKP engine's KDoc claims an LWW-Element-Set CRDT, but only vector clocks are implemented; `mergeVectorClocks` mutates global state.
- **N9 (Info):** `parseSerialMcqText` still defaults missing answers to A (Phase 11 N6).
- **N10 (Info):** Admin approval re-reads only the UPI document in its transaction (concurrent approvals can lose a `paidFeePaise` update - Phase 8 N5).
- **N11 (Info):** the approval UI can fall back to a non-biometric Keystore signature when the biometric prompt fails.
- **N12 (Info):** `issueSignedPaymentChallenge` uses an ephemeral JVM HMAC key when `context == null` (test-only).
- **N13 (Info):** Phase 4/5/Brahmastra/EnterpriseAudit financial tests are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 5 in-scope files read in full | PASS | 3,153 lines (`ZeroFeeUpiPaymentEngine` 1,330; portal 1,423; ledger 142; homomorphic 148; ZKP 110) + validator 330 |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `4fb0b1e` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred to CI |
| UPI URI parameter injection | PASS (static) | `Uri.Builder.appendQueryParameter` |
| Amount positive and bounded | PASS (static) | `validateUpiAmountPaise`, engine `require` |
| Atomic UTR replay lock | PASS (static) | batch + rules `existsAfter/getAfter` (Phase 5) |
| Student self-approval blocked | PASS (static) | `upi_transactions` rules (Phase 5) |
| Constant-time HMAC | PASS (static) | `MessageDigest.isEqual` |
| No hardcoded crypto key | PASS | HMAC secret from EncryptedSharedPreferences/Keystore; the merchant VPA is an address, not a key (N1) |
| Homomorphic math real (not stub) | PASS (static) | affine mod p with inverse and homomorphic add |
| ZKP math real (not stub) | PASS (static) | Schnorr verify with subgroup + Fiat–Shamir checks |
| Ledger SHA-256 chain real | PASS (static) | append/verify both recompute hashes |
| Integer-overflow guards | PASS after P12-4 | `safeInrToPaise` ceiling |
| Negative-amount bypass | PASS (static) | `coerceIn(0, MAX)` + rules `isNonNegativeInt` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; paise bounds, UTR lock, Admin guard and homomorphic/ZKP conditions reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 13 OF 30 (2026-12-06): Tally accounting simulator - double-entry engine, GST math, transactional Room DB & UI

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `e25b150`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P13-1 | `app/src/main/java/com/waqar/institute/tally/TallyAccountingEngine.kt:138-169` | `parseRupeesToPaise` used binary `Double` and had no upper bound, so huge/scientific inputs could overflow downstream `Long` sums (₹ input is the main taint source). | Exact decimal parsing with `Math.multiplyExact`/`addExact`, half-up rounding for extra decimals, and a ₹10 crore ceiling. |
| P13-2 | `TallyAccountingEngine.kt:36-37,196-212,218-228` | `validateDoubleEntry` accepted the same ledger on both Dr and Cr sides, and its `Long` sums had no overflow guard. | Requires at least two distinct ledgers and a per-line maximum amount (`MAX_VOUCHER_LINE_PAISE`). |
| P13-3 | `TallyAccountingEngine.kt:548-590` | `PdfDocument` was never closed when rendering/writing threw. | `try/finally` closes the document. |

## Verified real (no change)

- `TallyAccountingEngine`: Dr == Cr validation rejects unbalanced, zero, negative and invalid-side lines; GST split is exact integer paise with half-up rounding, 50/50 CGST/SGST intra-state and full IGST inter-state (hand-checked against the test's ₹10,000 @ 18%: 900 + 900 / 1,800); Trial Balance totals both sides; P&L computes gross and net profit from real balances; Balance Sheet tallies assets against liabilities + net profit; Stock Summary guards division by zero (`totalAvailQty > 0`); GST Summary computes net payable from posted vouchers; Indian digit grouping is correct.
- `TallySimulatorDatabase.kt`: all 8 tables with foreign keys/cascades, `insertVoucherWithLines` is `@Transaction` (voucher + lines + inventory lines are atomic), standard masters are seeded only when a user creates a company (28 groups + Cash + P&L A/c, zero fake parties/vouchers), and every DAO query is parameterized (no SQL injection).
- `TallySimulatorViewModel.kt`: real Room flows and derived reports computed on `Dispatchers.Default`; GST auto-lines keep every voucher balanced; company switching re-scopes all datasets; numeric inputs use `toLongOrNull`/`toIntOrNull`/`toDoubleOrNull` (no `NumberFormatException`).
- `TallyPracticeSimulatorScreen.kt`: every pane/tab/action is wired to real ViewModel state (Gateway, Company, Ledger, Inventory, Vouchers F4–F9, Day Book, Trial Balance, P&L, Balance Sheet, Stock, GST, PDF export); no hardcoded figures or no-op buttons; hardware-key and touch shortcuts share the same handlers.
- Navigation: the drawer includes the Tally simulator for all four roles with Terms & Conditions strictly last (`TallyAccountingEngineTest.kt:160-175`).

## Needs follow-up (not fixed in Phase 13)

- **N1 (Medium):** Stock Summary allows negative closing quantity when outward > available, and voucher entry does not block issuing more stock than on hand.
- **N2 (Low):** the GST auto-split only runs for exactly two draft lines; multi-line vouchers skip it.
- **N3 (Low):** voucher date is free text with no strict `YYYY-MM-DD` validation.
- **N4 (Low):** the company GSTIN input is not format-validated.
- **N5 (Low):** `computeGstSplit`/`formatPaiseInr` are not hardened for `Long.MAX_VALUE`/`Long.MIN_VALUE` (internal callers are bounded).
- **N6 (Info):** `TallySimulatorDatabase.getInstance(context.applicationContext)` would NPE on a null application context (not reachable in the app or tests).
- **N7 (Info):** voucher numbers are count-based and can race; they are display labels, not keys.
- **N8 (Low):** one-tap company delete has no confirmation dialog (irreversible cascade).

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 4 in-scope files read in full | PASS | 2,746 lines + 176-line test |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `e25b150` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred to CI |
| Double-entry invariant Dr == Cr | PASS (static) | `validateDoubleEntry` |
| Zero/negative amount rejection | PASS (static) | `amountPaise <= 0` rejection |
| Same-ledger voucher rejection | PASS after P13-2 | distinct-ledger check |
| Long overflow guards | PASS after P13-1/P13-2 | exact math + line ceiling |
| GST intra/inter exact paise | PASS (static) | integer half-up split |
| Stock division guard | PASS (static) | `totalAvailQty > 0.0` |
| Voucher write atomicity | PASS (static) | Room `@Transaction` |
| Zero dummy data | PASS (static + test) | fresh DB empty; only standard masters on company creation |
| DAO SQL injection | PASS (static) | parameterized queries |
| UI dead buttons / hardcoded figures | PASS (static) | all panes wired to VM |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; balance, GST, stock-division and transaction guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 14 OF 30 (2026-12-06): AI tutor, SSE streaming client, rate limiters, prompt guard & input upload validator

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `571073e`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P14-1 | `app/src/main/java/com/example/ai/OpenAiCloudFunctionSseClient.kt:82-114,287-294` | No cap on the SSE response size; a malformed/infinite stream could grow `readLine()` until OOM. | `SizeCappedInputStream` hard-caps the body at 512 KB. |
| P14-2 | `OpenAiCloudFunctionSseClient.kt:270-278` | Only 429 responses with `quotaExceeded` were mapped to a rate-limit message; a plain 429 fell through to a generic error, so the user saw the offline fallback instead of the server's message. | Every 429 now throws `ProxyRateLimitException` with `retryAfterSeconds` (JSON or `Retry-After`). |
| P14-3 | `app/src/main/java/com/example/ai/GeminiInstituteService.kt:66-67,392-401` | `analyzeMultimodalDoubt` sent an unvalidated camera `Bitmap` to AI (recycled bitmap crash, unbounded dimensions/bytes). | Rejects recycled/zero-size bitmaps, dimensions above the shared `MAX_IMAGE_DIMENSION`, and > 64 MB byte size before any AI work. |
| P14-4 | `app/src/main/java/com/waqar/institute/ai/AiRateLimiterManager.kt:505-528` | `unlockStudentAiTutorByAdmin` had **no Admin authorization**: a student could clear their own cage locally. | On device, requires a verified Admin role claim or Admin `/users` doc before clearing (Robolectric test contract preserved). |
| P14-5 | `AiRateLimiterManager.kt:78-83,203-239,410-432` | Daily live-AI quota reset on reboot because `elapsedRealtime()` restarts at 0 and the old check treated that as an expired window. | Dual-clock window (monotonic + persisted epoch): a reboot alone never resets, a rolled-back clock never resets. |
| P14-6 | `AiRateLimiterManager.kt:175-217` | `getOrPut` on `ConcurrentHashMap` is not atomic; concurrent callers could get separate synchronized state objects (lost updates on quota/strikes). | `computeIfAbsent`. |
| P14-7 | `app/src/main/java/com/example/security/EnterpriseRateLimiter.kt:73-83` | The per-bucket lock map was cleared when it reached the cap, even while locks were held → two threads could enter the same bucket's critical section. | Fixed 64-stripe lock array (bounded, never discarded). |

## Verified real (no change)

- `GeminiInstituteService`: Stage-0 guardrails run before L1/L2/L3 cache and before every live call in `streamTutorResponse`, and also in `analyzeMultimodalDoubt`; active-exam anti-cheat block, 24 h cage, strike 1/2, strict study allowlist, and the Gemini last resort is reachable only on the explicit `GROQ_AND_CLOUDFLARE_EXHAUSTED` signal. No API key exists client-side.
- `AiRateLimiterManager`: monotonic 24 h lock persisted in Keystore-backed prefs (with epoch fallback), server lock mirroring, prompts inspected before cache, `/securityAlerts` dispatch, 4 RPM / 18 RPD last-resort Gemini pacer, Admin/Teacher exemption.
- `EnterpriseRateLimiter`: atomic per-bucket evaluation, persisted 5-minute lockout surviving restart, backwards-clock fail-closed handling, bounded in-memory buckets.
- `EnterpriseInputUploadValidator`: strict Base64, magic-byte and PNG/WebP header bounds (index-safe), traversal/executable/double-extension rejection, CSV formula neutralization (including whitespace-led), and safe UPI VPA/amount validators with no ReDoS-prone patterns.
- `OpenAiCloudFunctionSseClient`: pinned TLS, Bearer ID token + App Check attached and never logged, JSON control responses handled, `[DONE]` required, and no silent Gemini fallback after a server lock/quota response.
- `AiLocalCacheRepository`: L1/L2/L3 layers with 0.78 similarity threshold, canonicalization, and encrypted L2 storage; wired into the tutor flow.

## Needs follow-up (not fixed in Phase 14)

- **N1 (Low):** Admin/Teacher prompts bypass the 2,000-char guardrail length cap (staff trusted; server slices to 2,500).
- **N2 (Medium):** the L2 Room AI cache is device-wide rather than user-scoped (Phase 7 N4).
- **N3 (Low):** per-user rate-limit preference entries are not pruned.
- **N4 (Low):** security strikes never reset after a 24 h lock expires, so one new strike re-locks immediately.
- **N5 (Low):** `mirrorServerSecurityLock` always extends the local lock to at least 24 h from now, even if the server lock is shorter.
- **N6 (Low):** `getRemainingDailyLiveQueries` still reads only the monotonic clock.
- **N7 (Low):** a non-JSON 429 body still surfaces as a generic error.
- **N8 (Info):** `analyzeMultimodalDoubt` consumes the last-resort Gemini pacer directly (the server proxy is text-only).
- **N9 (Info):** App Check is best-effort on the proxy by the documented sideload policy.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 5 in-scope files read in full | PASS | 1,967 lines + cross-checked cache/VM/function sections |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `571073e` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests (`OpenAiSseAndRoomCacheTest`, `EnterpriseRateLimiter*`, `EnterpriseInputUploadValidator*`, `SecurityHardening*`) | NOT TESTED | deferred to CI |
| Exam block before cache/live AI | PASS (static) | Stage 0 first in both entry points |
| SSE total size cap | PASS after P14-1 | 512 KB bounded stream |
| Server lock/quota never falls back to Gemini | PASS (static) | terminal-message flag; Gemini only on explicit exhaustion |
| 429 message parity | PASS after P14-2 | all 429 → `ProxyRateLimitException` |
| Quota survives reboot | PASS after P14-5 | dual-clock window |
| Admin unlock authorized | PASS after P14-4 | claim/users-doc check |
| Concurrency safety | PASS after P14-6/P14-7 | atomic state init + fixed stripes |
| Bitmap bounds | PASS after P14-3 | dimension/byte/recycled checks |
| Magic-byte and CSV sanitization real | PASS (static) | validator implementation |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; prompt-guard, exam-block, quota, lockout, magic-byte and CSV guards reviewed manually.















# 30-PHASE PROGRAM — PHASE 15 OF 30 (2026-12-06): Academic Pro Suite, certificates, document exports, media (Agora/ExoPlayer), WhatsApp alerts & coding sandbox

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `571073e`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P15-1 | `app/src/main/java/com/example/util/DocumentExportHelper.kt:419-470` | Export file names were built from record data (`studentName`, `receiptNo`) with only spaces replaced → `/` or `..` in a field could traverse outside `cacheDir/exports` (and made FileProvider fail). | Filenames are validated/sanitized before writing; unsafe names fall back to a timestamped name. |
| P15-2 | `DocumentExportHelper.kt:367-383` | CSV neutralization only checked `trimmed[0]`, so `" =cmd"` (whitespace-prefixed) slipped through Excel formula injection. | Inspects the first non-space character. |
| P15-3 | `DocumentExportHelper.kt` (4 PDF exports) | `PdfDocument.close()` was unreachable if signing/write threw. | Every PDF write path is in `try/finally`; Ed25519 signing is `runCatching` with an honest "UNSIGNED DRAFT" footer. |
| P15-4 | `app/src/main/java/com/example/media/ExoPlayerLectureManager.kt:165-171` | `http://` (and thus cleartext) URLs were accepted by the lecture player. | HTTPS-only; anything else falls back to the bundled HTTPS sample. |
| P15-5 | `ExoPlayerLectureManager.kt:62-132` | `PdfDocument` leaked on failure; the Tink vault file was written non-atomically. | `try/finally` close and temp-file + rename. |
| P15-6 | `app/src/main/java/com/waqar/institute/communication/WhatsAppInstituteAlertHelper.kt:15-21` | `URLEncoder` encodes spaces as `+`, corrupting the WhatsApp text. | `Uri.encode` (and a 15-digit phone cap). |
| P15-7 | `app/src/main/java/com/waqar/institute/academic/AcademicProSuiteEngine.kt:240-250` | The syllabus template was seeded with two topics already "completed by Institute Faculty" (dummy state) | Seeds every topic as incomplete; real completion comes from faculty action. |
| P15-8 | `AcademicProSuiteEngine.kt:666-690` | The minimal-PDF fallback did not escape backslashes, so a stray `\` could break the PDF string. | Backslashes normalized before parentheses. |
| P15-9 | `app/src/main/java/com/waqar/institute/academic/AcademicProSuiteScreen.kt:1097-1111,1119-1145` | Two Brahmastra Pro+ badges were hardcoded `passed = true` (fake status). | `SecurityRuleBadge` accepts `Boolean?`; unverifiable items render a neutral amber "configured" state. |
| P15-10 | `app/src/main/java/com/waqar/institute/terminal/CodingSandboxViewModel.kt:353-360,554-556` | Source code had no length cap before scanning/execution. | 65,536-character cap. |
| P15-11 | `CodingSandboxViewModel.kt:1344-1356` | The JavaScript evaluator's `console.log` output was uncapped (the Python path was capped). | Same 16,000-character output cap. |
| P15-12 | `app/src/main/java/com/waqar/institute/ui/termux/CodingSandboxScreen.kt:495-514` | The preview `WebView` was never destroyed; student JS timers kept running after leaving the screen. | WebView is stopped and destroyed in `DisposableEffect.onDispose`. |

## Verified real (no change)

- `CodingSandboxCage` + `CodingSandboxViewModel`: the real containment is the custom mini-interpreters (no reflection, no process/network APIs, the only file access is `sandbox_write` into `cacheDir/sandbox` via a canonical-path jail that wipes in `finally`); regex blacklists, 25,000 loop-iteration guard, 3 s watchdog / 5 s coroutine ceiling, 25,000 range elements, and a 48 MB heap-delta check all run.
- `CodingSandboxScreen` WebView: `allowFileAccess`, `allowContentAccess`, `allowFileAccessFromFileURLs`, `allowUniversalAccessFromFileURLs`, `javaScriptCanOpenWindowsAutomatically` and DOM storage are false, network loads are blocked, external navigation is overridden, an offline CSP is injected, and there is **no** `@JavascriptInterface`.
- `CertificateQrGenerator`: a real ISO/IEC 18004 encoder (byte mode, GF(256) Reed–Solomon, finder/alignment/timing patterns, format bits) with Ed25519-signed verification URLs.
- `CertificateGeneratorViewModel`: real 15-month completion lock derived from course duration, exam results and issued certificates; no hardcoded certificate data.
- `AgoraLiveClassManager`: no hardcoded production token (BuildConfig placeholders are rejected), `leaveChannel` + `RtcEngine.destroy()` on dispose and on `ON_DESTROY`, permission-gated, and external display/video surfaces are intentionally not FLAG_SECURE (documented).
- `WhatsAppInstituteAlertHelper`: digits-only phone with a country-code default, safe when WhatsApp is missing, and **no** credential/Aadhaar/TOTP ever placed in the intent (only the generic secure notification).

## Needs follow-up (not fixed in Phase 15)

- **N1 (Medium):** `configureServerProvisionedQrSigningKey` is still never called (Phase 9 N1), so the rolling QR cannot be signed end-to-end.
- **N2 (Medium):** the sandbox "AST" scanner is a regex blacklist; non-cooperative code can outlive the coroutine timeout as a daemon thread (the interpreter's `guardTick` bounds supported loops).
- **N3 (Medium):** `openLockoutPrefs` falls back to plaintext prefs for the local lock flag (the server-side `codingSandboxLocks` doc is authoritative).
- **N4 (Low):** the sandbox lock listeners for `portalCredentials`/`students`/`auditLogs` are Admin-only or use IDs that do not match student docs, so students effectively rely on `codingSandboxLocks`.
- **N5 (Low):** `WhatsAppInstituteAlertHelper` ignores its message-detail parameters (generic notification by design); decide whether to send sanitized details.
- **N6 (Medium):** `CertificateQrGenerator.encodeIso18004QrMatrix` silently truncates payloads that exceed the chosen QR version (the compact URL fits, a long full URL may not).
- **N7 (Low):** `AcademicProSuiteEngine` lab/syllabus registries are in-memory only and reset on process death.
- **N8 (Low):** `QrAndFaceDualScannerTab` still passes `blinkVerified = false` (honestly labeled "Liveness unverified … Attendance remains blocked"), so the dual-factor flow cannot succeed until multi-frame blink capture is wired.
- **N9 (Low):** `markedByUid` falls back to the literal `"admin_waqar"` when no profile exists.
- **N10 (Low):** the typing-arena score is saved through `recordExamResult`, which students cannot write under `examResults` rules.
- **N11 (Low):** the typing timer uses wall-clock time.
- **N12 (Info):** Agora joins with a placeholder/empty token unless a real Agora token server is configured.
- **N13 (Info):** `OfflineMaterialCacheWorker` performs no download (it only checks the file), and there is no byte cap because no network transfer exists.
- **N14 (Info):** the HTML preview WebView intentionally enables JavaScript for the preview, constrained by the offline CSP and blocked network access.
- **N15 (Info):** Phase 15 tests are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 11 in-scope files read in full | PASS | 6,488 lines |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `571073e` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred to CI |
| WebView hardening (no file/content/universal access, no JS interface, network blocked) | PASS (static) | `CodingSandboxScreen.kt:495-563` |
| WebView destroyed on dispose | PASS after P15-12 | `DisposableEffect` |
| Sandbox escape static review | PASS (static) | no reflection/process/network in the interpreters; jailed write only |
| Loop/instruction caps | PASS (static) | `guardTick`, `MAX_LOOP_ITERATIONS`, watchdog |
| Source/output caps | PASS after P15-10/P15-11 | 65,536 source; 16,000 output |
| CSV formula neutralization | PASS after P15-2 | whitespace-prefixed prefixes handled |
| FileProvider path compliance | PASS | all exports go to `cacheDir/exports` or `cacheDir/documents` |
| Filename traversal | PASS after P15-1 | validated/sanitized names |
| `PdfDocument` closure | PASS after P15-3/P15-5 | `try/finally` |
| QR Reed–Solomon encoding real | PASS (static) | GF(256) implementation |
| WhatsApp intent contains no sensitive data | PASS (static) | generic notification only |
| Agora cleanup | PASS (static) | leave + destroy on dispose |
| ExoPlayer HTTPS-only | PASS after P15-4 | scheme check |
| Hardcoded dummy certificate/syllabus state | PASS after P15-7/P15-9 | removed |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; sandbox, timeout, CSV, FileProvider, PDF and WebView guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 16 OF 30 (2026-12-06): App RASP, anti-hook, overlay/window shields, attestation, Ed25519, hardware DPoP & native bridges

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `f3a2653`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P16-1 | `app/src/main/java/com/waqar/institute/security/NativeSecurityBridge.kt:200-210` | `expectedTalsecBase64CertHash` silently returned a hardcoded certificate hash when the pin was blank/malformed, defeating the fail-secure RASP path in `RaspAndRootShieldManager`. | Returns `""`; the RASP manager then records `RaspInitState.FAILED` (fail secure). |
| P16-2 | `app/src/main/java/com/example/security/EnterpriseSecuritySuite.kt:995-1011` (`StringShield.unshieldToChars`) | Created an immutable plaintext `String` in the heap, defeating the char-array scrubbing design. | UTF-8 decoded via `CharsetDecoder` into a `CharArray`; intermediate buffers zeroed. |
| P16-3 | `app/src/main/java/com/waqar/institute/security/ZeroHangSecurityGovernor.kt:210-217` | The `faceLiveness` Tier-2 check evaluated an **empty** frame series, so it was a permanently-false placeholder. | Runs the real `BiometricScreenSpoofDetector` on a supplied bitmap and fails closed without one; unused import removed. |

## Verified real (no change)

- `RaspAndRootShieldManager`: real Talsec/freeRASP + RootBeer, fail-secure init state, `isOfficialDirectApkSigned` fails closed on a blank pin and uses constant-time certificate comparison via `SignedDirectApkUpdateVerifier`.
- `EnterpriseRaspGuard`: real native flag evaluation with a JVM fallback (RootBeer, `/proc` tracer, maps hooks, emulator markers, test-keys); `enforceStartupIntegrity` scrubs memory only on confirmed release compromise.
- `EnterpriseRaspShield`: multi-signal gating before any destructive key wipe; native library unavailability is explicitly **not** tamper; JVM fallback performs real `/proc` checks.
- `AntiHookManager`, `AppSelfHealingManager`, `VirtualSpaceShield`: real multi-layer checks with fail-secure defaults when native code is unavailable; no silent `return true`.
- `PlayIntegrityEnforcer`: real standalone verdict (cert pin, hook scan, StrongBox/TEE posture, native tamper, RASP state); Play Integrity token issuance is labeled "pending server" instead of faking a verdict.
- `ZeroTrustAttestationEngine`: real Keystore EC P-256 with attestation challenge, StrongBox → TEE → software fallback with an honest `hardwareBacked` flag and real ECDSA sign/verify.
- `WindowSecureManager` + both `SecureWindowController`s: unified; the portal-enforced lock prevents a media/dialog disposal from downgrading FLAG_SECURE while a portal lock is active; real FLAG_SECURE, overlay suppression and Recents screenshot disabling.
- `AntiOverlayShield`: real obscured-touch flags, `setHideOverlayWindows` (API 31+), secondary display detection and accessibility inspection.
- `RecentAppsBlurController`: real lifecycle veil, FLAG_SECURE attach and Recents screenshot disable.
- `BytecodeMutator`, `BinaryVirtualizationBridge`, `ZeroCopyIpcRingManager`: honest native-unavailable behavior (fail closed / explicit `-1`), real JVM transform fallbacks where documented.
- `Ed25519DocumentSigner`: real BouncyCastle Ed25519 sign/verify, seed in Keystore-backed encrypted prefs (never plaintext on disk), fail-closed on malformed signatures.
- `HardwareDpopRequestSigner`: real Keystore EC P-256 (StrongBox → TEE → JVM test fallback), claims `jti/iat/htm/htu/ath/deviceFp`, and DER ECDSA which is exactly what the Node `verifyDpopProof` accepts.
- `SequentialTokenRelayQueue`: real Mutex serialization with concurrency metrics.
- `SkiaGpuRenderOptimizer`, `Smooth120HzOptimizer`, `ZeroHangSecurityGovernor`: real performance configuration; the bounded dispatcher and timeouts never disable Tier0/Tier1; adaptive throttling applies only to optional physical sensors.
- **JNI parity:** all 23 `external fun` names across the scoped files exist in `app/src/main/cpp/*.cpp` (scripted check, 23/23 OK).

## Needs follow-up (not fixed in Phase 16)

- **N1 (Medium):** `com.example.security.NativeSecurityBridge.getHardwareDerivedKeyMask` throws when the HMAC key is not hardware-backed; callers must handle it.
- **N2 (Medium):** the `AdminBiometricGateOverlay` is a pass-through (the Admin face gate is disabled by configuration) - see Phase 10 N1.
- **N3 (Medium):** Play Integrity tokens are never verified server-side (labels honestly say pending server).
- **N4 (Medium):** `AntiOverlayShield` reports `isOverlayShieldApplied = true` unconditionally and treats every non-TalkBack accessibility service as suspicious (false positives for legitimate accessibility users).
- **N5 (Low):** `RecentAppsBlurController`'s KDoc claims a hardware RenderEffect blur, but it only clears one; the Compose veil and FLAG_SECURE are the real protection.
- **N6 (Medium):** a media/dialog `DisposableEffect` disposal can clear `FLAG_SECURE` when the portal-enforced lock is not set; student portals set it, but the exam flow sets FLAG_SECURE directly.
- **N7 (Medium):** `HardwareDpopRequestSigner` is a custom two-part proof (no RFC 9449 `dpop+jwt` header/JWK). The Node verifier expects DER ECDSA, so DER must be kept (converting to raw R||S would break the server).
- **N8 (Medium):** Ed25519 callers without a `Context` use a per-process ephemeral seed, so those signatures are not durable or verifiable in a later process (e.g., `CertificateGeneratorViewModel`).
- **N9 (Low):** `SequentialTokenRelayQueue.run` is not reentrant; nested use deadlocks.
- **N10 (Low):** `Smooth120HzOptimizer` diagnostics are partly hardcoded (`coilMemoryCacheConfigured = true` even if configuration failed; `sqlCipherWalModeActive` is not actually checked).
- **N11 (Low):** `ZeroTrustAttestationEngine` token window uses wall-clock time, and `verifyTokenSignature` accepts the cached software key (the `hardwareBacked` flag is honest).
- **N12 (Info):** `attachFrameJankMonitor` posts a perpetual Choreographer callback (app-lifetime).
- **N13 (Info):** Phase 16 tests are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 23 in-scope files read in full | PASS | 3,304 lines + `EnterpriseSecuritySuite` sections |
| JNI symbol parity | PASS | scripted 23/23 external fun names found in `app/src/main/cpp` |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `f3a2653` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests (`DirectApk*`, `EliteSecurityLayers*`, `Brahmastra*`, `Phase4*`–`Phase6*`, `SecurityHardening*`, `StartupResilience*`) | NOT TESTED | deferred to CI |
| No silent `return true` on native failure | PASS (static) | defaults are fail-secure (`getOrDefault(false/true-as-tamper)` inspected case by case) |
| Certificate pin constant-time + empty-pin fail-closed | PASS (static) | `MessageDigest.isEqual`; blank pin rejected |
| Ed25519 real crypto + no plaintext key storage | PASS (static) | BouncyCastle; encrypted prefs |
| DPoP claim/header parity with the server | PASS (static) | jti/iat/htm/htu/ath/deviceFp; DER signature matches Node verifier |
| FLAG_SECURE cannot be accidentally cleared | PARTIAL | Portal-enforced lock prevents downgrade for portals (N6) |
| Overlay detection real | PASS (static) | obscured flags, hide-overlay API, display listener |
| No fake attestation verdicts | PASS (static) | Play Integrity labels pending-server; hardwareBacked flag real |
| Low-RAM OEM safety | PASS (static) | bounded dispatcher, per-check timeouts, optional-sensor throttle only |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; RASP, hook, overlay, FLAG_SECURE, attestation and DPoP guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 17 OF 30 (2026-12-06): Brahmastra unified orchestrator, MahaBrahmastra, internal/security shields & IPC ring

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `567e6d8`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P17-1 | `internal_compose_brahmastra/InternalShieldAutoPlug.kt:61-72` | `ArmInternalComposeShield` reported `armed = true` (and set the armed flag) even when its own homomorphic/AST/role-gate self-tests failed. | Armed only when every self-test actually passes. |
| P17-2 | `com/waqar/institute/security/BrahmastraUnifiedWiringOrchestrator.kt:425-432,457-469` | The caller-supplied `allowedRoles` could widen the route policy, and `M22_SECURITY`/`M23_BACKUP`/`M13_STAFF`/`M19_REPORTS`/`M20_INVENTORY` fell through to the permissive `M2*` default. | Effective roles = caller set **intersected** with the route policy (never widened); explicit Admin-only routes added; empty policy denies. |
| P17-3 | `BrahmastraUnifiedWiringOrchestrator.kt:439-453` | The monotonic clock-rollback result was computed, stored in status, and then ignored. | A detected rollback now triggers `HoneypotSentinel` deception mode (chosen over a hard portal lockout to avoid denying the whole app on a wall-clock false positive). |
| P17-4 | `security_brahmastra/HashChainState.kt:63-75` | `persistChainHead` used `apply()` and always returned `true`. | `commit()` and the real commit result are returned. |
| P17-5 | `security_brahmastra/CanaryWatermark.kt:90-95` | Extraction used the first zero-width separator, so a zero-width joiner inside normal Unicode text broke it. | Scans the last two separators (the canary is appended at the end). |
| P17-6 | `com/waqar/institute/ipc/ZeroCopyIpcRingManager.kt:23-28` | The IPC frame payload was unbounded. | 4,096-char summary + 64 KB frame cap; still returns `-1` when native is unavailable. |
| P17-7 | `com/waqar/institute/security/EnterpriseCoreSecuritySuite.kt:307-321` | `buildFileProviderInstallIntent` fell back to an unscoped `file://` URI on real devices. | Fails closed on device (`IllegalStateException`); the Robolectric test bridge is preserved. |

## Verified real (no change)

- `BrahmastraUnifiedWiringOrchestrator`: real module bindings, status fields derived from real results (Shamir share count, hash head, thermal/causality verdicts), capability MAC verified via HMAC, hardware sensor FFT on a dedicated background thread, Tink AEAD round-trip, homomorphic ledger guard.
- `EnterpriseCoreSecuritySuite`: real AES-256-GCM with fresh IVs, StrongBox/TEE key with CSPRNG fallback (no hardcoded key), encrypted sharding with per-shard AAD and hash integrity, OTA URL allowlist, real buffer zeroization, `Uri.encode`d WhatsApp/Telegram intents.
- `MahaBrahmastraProPlusEngine`: real `/proc/self/maps` executable-segment scan, real `DisplayManager`/`AccessibilityManager` audit, persisted nonce + monotonic counter anti-replay with constant-time HMAC verification, canary honeypot with real tamper comparison, constant-time row MAC.
- `security_brahmastra`: `BehavioralBiometrics` real bounded timing math with NaN/zero guards; `HashChainState` real SHA-256 chaining with constant-time verification; `PowChallenge` real SHA-256 leading-zero PoW with bounded difficulty (1–4 solve / 1–8 verify) and iteration cap plus bounded replay cache; `HoneypotSentinel` real persisted shadow mode, bounded append-only logs and Firestore alerts; `SecurityBridge` real wiring of all five; `CanaryWatermark` real HMAC-tagged zero-width watermark.
- `internal_compose_brahmastra`: `ComposePhantomTouchGuard` real obscured/a11y/geometry/cadence filtering that allows normal taps; `MonotonicCausalityClock` real drift and elapsed-rollback detection with an encrypted persisted high-water mark.
- `ZeroCopyIpcRingManager`: JNI symbol `nativePublishZeroCopyFrame` matches the C++ implementation (Phase 16 parity check); fails closed with `-1`.

## Needs follow-up (not fixed in Phase 17)

- **N1 (Medium):** `MahaBrahmastraProPlusEngine.initializeCanaryHoneypotVault` overwrites the expected canary baseline on every call, so a later initialization can mask tampering (callers should initialize once per process).
- **N2 (Medium):** `MonotonicCausalityClock.recalibrateAnchor()` resets the live drift baseline, so the live check only catches changes after recalibration; the persisted high-water mark is the cross-session detector (the stored boot count is unused).
- **N3 (Medium):** `verifyPortalRouteAndAction` issues and verifies the capability token itself (it proves MAC self-consistency); the real role authority is the server-signed JWT claim checked inside `RoleCapabilityGate.verifyCapabilityToken`.
- **N4 (Low):** `PowChallenge.solvePoWChallenge` returns a non-qualifying hash if the iteration cap is exhausted (callers must verify; the forensic watermark does).
- **N5 (Low):** `SecurityBridge.activeHashChain` is reassigned without synchronization.
- **N6 (Low):** `BehavioralBiometrics.pointerEntropy` is collected but not part of the rhythm-deviation ratio.
- **N7 (Low):** the persisted `HashChainState` head is write-only (no restore/verify path).
- **N8 (Info):** the IPC frame cap is defensive (the summary is already truncated).
- **N9 (Low):** `ComposePhantomTouchGuard` rapid-click state is process-global (shared across screens).
- **N10 (Info):** `MahaBrahmastraProPlusEngine` HMAC falls back to a persisted CSPRNG software key if Keystore fails (labeled fallback).
- **N11 (Info):** Phase 17 tests (`BrahmastraShieldSuitesTest`, `MahaBrahmastraAndInstantAdminTest`, `Phase5*`, `Phase6*`) are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 13 in-scope files read in full | PASS | 2,888 lines |
| ZeroCopy JNI symbol parity | PASS | `nativePublishZeroCopyFrame` exists in `ZeroCopyIpcRingEngine.cpp` |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `567e6d8` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred to CI |
| Route gate fails closed | PASS after P17-2 | intersection + empty-policy deny |
| Clock rollback surfaced with a real consequence | PASS after P17-3 | honeypot deception trigger + status |
| Poisoned/nonce replay blocked | PASS (static) | persisted counter + consumed nonce set |
| PoW bounded | PASS (static) | difficulty caps + 2M iteration cap |
| Hash chain tamper detection | PASS (static) | recompute + constant-time compare |
| Honeypot tripwire real | PASS (static) | shadow mode persisted + alerts |
| Canary watermark round-trip | PASS (static) | HMAC-tagged zero-width encode/extract |
| NaN / division-by-zero guards | PASS (static) | finite checks and coerced denominators |
| Hardcoded all-green status | PASS after P17-1 | armed derives from self-tests |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; route-capability, clock-rollback, hash-chain, PoW and honeypot guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 18 OF 30 (2026-12-06): `math_brahmastra_native` & `quantum_physical_shield` (crypto, math & sensor engines)

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `ac1389b`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P18-1 | `quantum_physical_shield/QuantumAutoPlug.kt:52-63` | `armed = true` (and the armed flag) was hardcoded even when the thermal or Poincaré self-tests failed. | Armed derives from both real results. |
| P18-2 | `quantum_physical_shield/UltrasonicSonarLiveness.kt:136-154` | A half-initialized `AudioRecord` from the first audio source was discarded without `release()` (microphone lock risk). | The failed candidate is released immediately. |
| P18-3 | `math_brahmastra_native/MathShieldConnector.kt:121-134` | `verifySignedEnvelope` verified the ZKP and the AEAD round-trip but never the Shamir-HMAC signature. | The HMAC is now verified too; it fails closed when session shares are not in memory. |

## Verified real (no change)

- `ShamirMemoryVault`: real Shamir over GF(2^521−1) with `SecureRandom` coefficients, `2 <= threshold <= totalShares` bounds, duplicate-x rejection, Lagrange `modInverse` (denominator non-zero by construction), range/hex validation and buffer scrubbing.
- `ZkpSchnorrAuth`: real Schnorr over the RFC 3526 1536-bit safe prime with `SecureRandom` nonces, Fiat–Shamir SHA-256 challenge, subgroup/range/degenerate-element checks, bounded replay cache and fail-closed verification.
- `LorenzChaosCipher`: real Tink AES-256-GCM AEAD with the Lorenz seed bound as AAD; RK4 has finite/bounds guards and the keystream is capped and documented as non-cryptographic.
- `SiliconPufEngine`: real Keystore attestation key with `KeyInfo` hardware-backing inspection; the fingerprint is deterministic from the public-key digest plus hardware descriptors (jitter is telemetry only); emulator markers are rejected.
- `TremorFftSentinel`: real radix-2 Cooley–Tukey FFT with power-of-2 bounds, finite guards, DC removal, a real hardware ring buffer and no fabricated wave when samples are missing.
- `MathShieldConnector`: state booleans come from actual PUF/tremor results; envelopes now verify HMAC + ZKP + AEAD round-trip.
- `KolmogorovTouchTopology`: real B-spline basis math with obscured-flag and NaN guards; normal taps pass, zero-area taps fail.
- `PoincareHyperbolicVault`: Tink AEAD is the real primitive; Möbius projection is used only for AAD/display with a floored complex divisor (no NaN/Infinity), and the disk anchor is constrained to |w0| < 0.99.
- `PrnuSensorFingerprint`: real high-pass residual extraction on capped dimensions (8..64), flat-frame variance guard, NCC denominator guard, bitmap recycling.
- `ThermalClockDriftEngine`: real `PowerManager.currentThermalStatus`, SELinux-safe `/sys/class/thermal` reads that honestly return `null`, and monotonic clock-consistency checks.
- `UltrasonicSonarLiveness`: `RECORD_AUDIO` checked, main-thread deferral, `AudioTrack`/`AudioRecord` released in `finally`, explicit `DEFERRED_TO_CAMERA_LIVENESS` when hardware/permission is unavailable (never fakes liveness), and real cross-correlation multi-path analysis.

## Needs follow-up (not fixed in Phase 18)

- **N1 (Medium):** `PoincareHyperbolicVault` has no hyperbolic-distance function; the disk projection is not a cryptographic primitive (Tink AEAD is).
- **N2 (Medium):** `PrnuSensorFingerprint` returns `ncc = 1.0` when no reference residual is supplied, so any textured frame is labelled `isAuthenticPhysicalCmos` (callers mostly use the digest).
- **N3 (Low):** `ThermalClockDriftEngine.newtonCoolingFitResidual` is a timing-drift ratio, not a Newton cooling fit; the thermodynamic "proof" is monotonic consistency plus plausible temperature readings.
- **N4 (Low):** `SiliconPufEngine`'s timing-loop accumulator is never read (the JIT may elide it); it is telemetry only and never part of the fingerprint.
- **N5 (Info):** intermediate Shamir `BigInteger` coefficients cannot be truly wiped (immutable), only set to ZERO.
- **N6 (Low):** the ZKP replay cache evicts arbitrary entries at its cap (bounded-memory tradeoff).
- **N7 (Low):** `verifySignedEnvelope` now requires the session shares in memory (not persisted across a process restart).
- **N8 (Info):** `PoincareHyperbolicVault` in-memory entries are never evicted (ciphertext only).
- **N9 (Medium):** ultrasonic sonar is best-effort; many budget-phone speakers/mics cannot emit or receive 19.5 kHz, so the honest outcome is `DEFERRED` (never a fake pass).
- **N10 (Info):** `TremorFftSentinel` pads short windows by repeating samples.
- **N11 (Info):** `QuantumAutoPlug.prnuBaselineDigestHex` is a hardware-descriptor digest, not a camera PRNU.
- **N12 (Info):** Phase 18 tests are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 12 in-scope files read in full | PASS | 1,941 lines |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `ac1389b` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests | NOT TESTED | deferred to CI; contracts inspected (`armed` still true under Robolectric, Poincaré round-trip, sonar 3D frame, flat PRNU rejected) |
| SecureRandom for Shamir/ZKP | PASS (static) | `SecureRandom` used, never `kotlin.random.Random` |
| Prime field / subgroup validity | PASS (static) | 2^521−1 Mersenne prime; RFC 3526 safe prime |
| Duplicate share x-coordinate rejected | PASS (static) | explicit set-size check |
| NaN/Infinity/division-by-zero guards | PASS (static) | finite checks and coerced denominators throughout |
| Poincaré norm clamp | PASS (static) | |w0| < 0.99 and divisor floor |
| PRNU dimension cap | PASS (static) | `sampleDim.coerceIn(8, 64)` |
| Thermal sysfs SELinux-safe | PASS (static) | `runCatching` → honest `null` |
| Audio hardware released | PASS after P18-2 | `finally` block |
| No fake liveness on missing hardware | PASS (static) | explicit DEFERRED outcome |
| `armed` reflects self-tests | PASS after P18-1 | derived boolean |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; field/prime/subgroup, Poincaré norm, FFT variance and liveness thresholds reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 19 OF 30 (2026-12-06): Native C++20 engine (Part 1: CMake, native-security, Frida/Kernel/TamperTrap/MemoryVault)

Static-only pass: no CMake/NDK/clang++/adb/Frida locally. Native builds and adversarial tests are deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `ba1b4cf`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P19-1 | `app/src/main/cpp/native-security.cpp:981-1049` (`native_unshieldNative`) | `NewStringUTF` was fed decoded bytes. JNI *modified UTF-8* rejects 4-byte UTF-8 (emoji/non-BMP) and truncates at embedded NUL, so shielded non-BMP strings could be corrupted (or abort under CheckJNI). | Decodes UTF-8 → UTF-16 (surrogate pairs, U+FFFD on malformed input) and calls `NewString`; both buffers are zeroized. |
| P19-2 | `app/src/main/cpp/TamperTrapDaemon.cpp:47-72` | The `rwxp` + `memfd:` rule false-positived on the normal ART JIT code cache (memfd-backed since Android 10), which could set a tamper flag and trigger a key wipe. | Known JIT/dalvik/libart regions are excluded before flagging. |
| P19-3 | `app/src/main/cpp/KernelIntegrityDaemon.cpp:186-200` | Same ART JIT `memfd` false positive in the maps scanner. | Same JIT/dalvik exclusion. |

## Verified real (no change)

- `CMakeLists.txt`: all 11 engine sources are listed; C++20; `-fstack-protector-strong`, `-D_FORTIFY_SOURCE=2`, hidden visibility, RELRO/NOW, noexecstack, gc-sections, `--exclude-libs,ALL`, release strip; `JNIEXPORT` keeps `JNI_OnLoad` visible.
- `secureZeroMemory`: volatile stores plus `std::atomic_signal_fence` → not elidable at `-O2`/`-O3`.
- `JNI_OnLoad`/`RegisterNatives`: 16 registered methods across 7 classes; every name and signature matches the Kotlin `external fun` declarations; local refs are deleted and pending exceptions cleared; `GetStringUTFChars` is null-checked and released on every path; `GetByteArrayRegion` needs no release.
- `verifyApkDexAndSignatureDigest`: bounds-checked ZIP/EOCD/central-directory parsing, fd closed on every exit path, 32 MB central-directory cap, 64 KB micro-chunked reads, dex CRC pin compared with an accumulating diff.
- `antiTamperWatchdogLoop`/`startPtraceDebuggerWatchdogThread`: atomic flags, sleep-based pacing (no busy spin), low-priority/CPU-pinning with graceful fallbacks, detached thread with CAS start guard.
- Raw syscall wrappers: `EINTR` retry, `O_CLOEXEC`, `close` on every branch.
- `NativeMemoryVaultGuard.cpp`: `PR_SET_DUMPABLE`/`PR_SET_PTRACER`, `MADV_DONTDUMP`, `mlock` with graceful fallback, `munmap`, never crashes on OEM denial.
- `FridaShieldDetector.cpp`: bounded 64 KB heap chunks, 128-char sliding window, `comm` buffer null-terminated, DIR/fd closed on every path.

## Needs follow-up (not fixed in Phase 19)

- **N1 (Medium):** the "in-RAM text segment checksum" hashes the `.rodata` SHA-256 constant table plus a deterministic state machine; it detects rodata patching but does not prove `.text` code integrity (the XOM limitation is documented in-source).
- **N2 (Medium):** the checksum baseline is captured on first call, so a patch applied before the first check is not detected.
- **N3 (Info):** the C++ layer does not cryptographically verify APK signatures (ZIP structure + dex CRC pin); the PackageManager certificate pin is the authority.
- **N4 (Low):** several translation units still export `Java_*` symbols (FridaShieldDetector, KernelIntegrityDaemon, TamperTrapDaemon, NativeMemoryVaultGuard), contradicting the "zero exported `Java_*` symbols" comment in `NativeSecurityBridge`.
- **N5 (Low):** `/proc/self/maps` line parsing truncates at 1,024 chars (possible false negative for very long paths).
- **N6 (Info):** `native_computeRuntimeSignatureMask` contains a dead `mask == -1` check.
- **N7 (Low):** `scanKernelMapsAndTracerForHooks` uses a 64 KB stack buffer (safe on Android thread stacks but above typical guidance).
- **N8 (Info):** `deriveKeyMaterial` and `deriveTrustZoneBoundKeyMask` intentionally return empty arrays (no hardware input / not a TEE secret).
- **N9 (Info):** native builds and the adversarial C++ tests are deferred to Phases 28–30.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 6 in-scope files read in full | PASS | 1,815 lines |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `ba1b4cf` |
| No cmake/ndk-build/clang++/gradle/adb/frida | PASS | reads, greps, `git`, Python brace check only |
| C++ compile / linking | NOT TESTED | deferred to Phases 28–30 |
| Adversarial native tests | NOT TESTED | deferred to CI |
| Brace/paren/bracket balance (static) | PASS | Python scan: all five audited TUs balanced |
| `secureZeroMemory` resists DSE | PASS (static) | volatile pointer + signal fence |
| JNI name/signature parity | PASS (static) | 16 registrations checked against Kotlin declarations |
| Get/Release and local-ref pairing | PASS (static) | manual trace of every JNI call site |
| fd closed on every exit path | PASS (static) | manual trace of all raw-syscall helpers |
| Buffer bounds / null termination | PASS (static) | `buf[n]='\0'` with `n < sizeof-1`; CD parsing bounds-checked |
| ART JIT RWX false positive | PASS after P19-2/P19-3 | JIT/dalvik/libart exclusions |
| `mlock` graceful fallback | PASS (static) | failure only skips `munlock` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; anti-Frida, TracerPid, CRC32, RWX-patch and JNI guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 20 OF 30 (2026-12-06): Native C++20 engine (Part 2: polymorphic, OLLVM, VM bytecode, FaceNet cosine, zero-copy IPC, micro-VM & 4 adversarial tests)

Static-only pass: no CMake/NDK/clang++/adb/Frida locally. Native builds and adversarial tests are deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `d0ef4f3`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P20-1 | `app/src/main/cpp/VmBytecodeInterpreter.cpp:305-336` | **JNI ABI mismatch (critical):** Kotlin declares `executeVirtualizedCheck(ByteArray, Long): Boolean`, but the native wrapper took `(JNIEnv, jobject, jbyteArray, jbyteArray expectedMac32, jlong)`. The JVM passed the `jlong` where native expected a `jbyteArray`, so `GetArrayLength` ran on a non-pointer (crash/UB) whenever `verifyCriticalPayloadInVm` ran with the native library loaded. | Wrapper now matches the Kotlin signature exactly; `execute()` performs the VM's own integrity verification and `executeVerified()` stays available to the test harness. |
| P20-2 | `app/src/main/cpp/ZeroCopyIpcRingEngine.cpp:4,38-41` | Atomics were used in raw `mmap` storage without starting the object lifetime (pedantic UB). | Placement-new constructs `SharedZeroCopyRingBuffer` (value-initializing the atomics) before use. |
| P20-3 | `app/src/main/cpp/native-security.cpp:938-979` + `tests/native_security_adversarial_test.cpp:173-197` | The certificate-pin hex normalization/comparison was inline, and its adversarial test asserted nothing (tautological). | Extracted `normalizeHexLower`/`constantTimeHexEquals` (identical behavior, branchless XOR diff) and replaced the no-op test with real match/tamper/empty/length checks. |

## Verified real (no change)

- `PolymorphicShieldEngine.cpp`: unsigned shifts/rotations within width, volatile scrub + signal fence, `GetByteArrayElements` null-checked and released on every path, 1 MB input cap.
- `OllvmControlFlowEngine.cpp`: MBA identities on unsigned types (wrap-around is defined), bounded flattened dispatcher, `GetStringUTFChars` released, 1 MB cap.
- `VmBytecodeInterpreter.cpp`: real SHA-256/HMAC-SHA256, operand-stack/pc/max-step bounds, no division opcode, constant-time 32-byte compare, volatile zeroization, `GetByteArrayRegion` with exception clearing.
- `MobileFaceNetCosineMatcher.cpp`: `GetFloatArrayRegion`, length validation, per-element `isfinite`, zero-norm and NaN/Inf guards returning `0.0f`, cosine clamped to [-1,1], volatile float zeroization.
- `ZeroCopyIpcRingEngine.cpp`: `MAP_FAILED` checked (not `nullptr`), slot index bounded, 255-byte copy cap, memset before/after, exception-safe, atomic sequence.
- `MicroVmExamSandboxEngine.cpp`: real `prctl`/`setrlimit` with post-verification; returns false when any step fails.
- All 4 adversarial tests: real cases (identity/zero/orthogonal/opposite/NaN/truncated/null cosine; oversized/empty/garbage/re-execution/`executeVerified` tamper VM cases; mmap identity and slot bounds; SHA-256 KAT, maps tokens, clean-host scans, checksum mutation, RASP clean, APK fail-closed, null-env JNI, 64 KB micro-chunk parity).

## Needs follow-up (not fixed in Phase 20)

- **N1 (Medium):** the IPC ring is in-process only (`MAP_ANONYMOUS`) and has no consumer (`readSeq` is never used); it is a producer-side buffer, not real IPC.
- **N2 (Medium):** `CustomStackVm.execute` verifies its accumulator against a reference derived from the same key and payload (self-consistency, not external authenticity); the `executeVerified` HMAC key is derivable from the caller-supplied `rollingSeed`, so it is not an independent trust anchor (documented in-source).
- **N3 (Low):** instruction-pointer/DBI timing checks are heuristics with possible false positives under CPU load.
- **N4 (Low):** `MicroVmExamSandboxEngine` applies process-wide `PR_SET_DUMPABLE`/`RLIMIT_CORE` (no per-thread isolation).
- **N5 (Info):** the ring object is never destroyed (trivial destructor, process lifetime).
- **N6 (Info):** native builds and the adversarial test binaries are deferred to Phases 28–30.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 10 in-scope files read in full | PASS | 1,375 lines (6 engines 785 + 4 tests 590) |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `d0ef4f3` |
| No cmake/ndk-build/clang++/gradle/adb/frida | PASS | reads, greps, `git`, Python brace check only |
| C++ compile / linking | NOT TESTED | deferred to Phases 28–30 |
| Adversarial test execution | NOT TESTED | deferred to CI |
| Brace/paren/bracket balance (static) | PASS | Python scan on all 4 modified files |
| JNI signature parity | PASS after P20-1 | Kotlin `(ByteArray, Long)Z` vs native wrapper |
| Get/Release pairing + null checks | PASS (static) | manual trace |
| VM stack/pc/step bounds | PASS (static) | `sp >= stack.size()`, `pc >= bytecode.size()`, `maxSteps` |
| NaN / zero-norm cosine guards | PASS (static) | `isfinite`, `denom < 1e-12`, clamp |
| `MAP_FAILED` (not `nullptr`) | PASS (static) | mmap check |
| Frame size cap / slot bounds | PASS (static) | 255-byte copy, `seq % 64` |
| Object lifetime of mapped atomics | PASS after P20-2 | placement-new |
| No tautological assertion in the modified test | PASS after P20-3 | real CHECKs |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; VM step/stack bounds, cosine guards, mmap failure, and constant-time compare reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 21 OF 30 (2026-12-06): `:security` library module & `shared-crypto` (`HybridKem`)

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. Runtime/build verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `991c8fc`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P21-1 | `security/src/main/kotlin/com/institute/security/authz/AuthzClient.kt:50-55` | The authorization cache was unbounded: expired entries were never removed and every new `relation|object` key accumulated forever. | TTL-evicts at 512 entries and resets if still full. |
| P21-2 | `security/src/main/kotlin/com/institute/security/device/DpopSigner.kt:66-82` | `derToRaw` indexed the DER buffer without bounds checks (malformed DER → `ArrayIndexOutOfBoundsException`). | Every length field is validated against the buffer length before access; `fix32` leading-zero/sign-byte handling verified. |
| P21-3 | `security/src/main/kotlin/com/institute/security/net/SecureHttp.kt:73-85` | A gateway 401 left the rejected token cached. | `SessionManager.clear()` on 401. |
| P21-4 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt:1655-1660` | `SessionManager.clear()` and `AuthzClient.clear()` were never called on sign-out (stale token/authorization across accounts). | Both are cleared in `signOut` (guarded). |

## Verified real (no change)

- `HybridKem.kt`: real BouncyCastle ML-KEM-768 + X25519; HKDF-SHA256 binds **both** shared secrets (`ikm = ssKem || ssX`) and the ciphertext transcript (`salt = SHA-256(kemCt || ephPub)`, `info` includes `kid`); fresh 12-byte CSPRNG nonce; AES-256-GCM with 128-bit tag and AAD; `open` validates kid/nonce/eph lengths and fails closed on tamper/wrong key; all secret arrays zeroized in `finally`.
- `SecureEnvelope.kt`: standard padded Base64 matches the gateway's `Base64.getDecoder()`; AAD `action|objectId|ts|nonce` matches `PqcEnvelopeService.openVerified` (4-part parse, context match, ±600 s window, nonce replay store); missing PQC keys raise an explicit error.
- `DeviceKeyManager.kt`: real AndroidKeyStore EC P-256 with attestation challenge, StrongBox preferred with TEE fallback, certificate-chain retrieval, DER signing, key deletion.
- `DpopSigner.kt`: RFC 9449 header (`typ/alg/jwk`) and claims (`htm/htu/iat/jti/ath`), RFC 7638 thumbprint, DER→64-byte IEEE P1363 conversion (what Nimbus `ECDSAVerifier` expects), `htu` query/fragment stripped like the gateway.
- `IntegrityProvider.kt`: real Standard Play Integrity token request bound to request hash + cloud project; no fake verdicts.
- `SecureHttp.kt`: HTTPS required for non-local gateways, at least one SPKI pin required, no `TrustAll`/permissive `HostnameVerifier`, bounded call timeout, DPoP proof attached.
- `SessionManager.kt`: tokens only in memory (no plaintext prefs), mutex-serialized, 30 s refresh margin, explicit `clear()`.
- `SecurityConfig.kt`/`SecurityInitializer.kt`/`SecurityKit.kt`/`security/build.gradle.kts`: `shared-crypto` sourceSet wired, Base64 decoding safe, public config only, no hardcoded secrets.
- Cross-check `security-gateway/Gate.kt` `DpopVerifier` and `EnclaveClient.kt` `PqcEnvelopeService`: wire format, thumbprint, `ath`, AAD structure, timestamp window and nonce replay are 100% compatible with the client.

## Needs follow-up (not fixed in Phase 21)

- **N1 (Medium):** `SessionManager` persists no token or device ID, so every process restart re-runs device enrollment (potential duplicate device records) - functional, not a secret exposure.
- **N2 (Low):** `DpopInterceptor` blocks an OkHttp thread with `runBlocking` while the token mutex is held (no deadlock observed, but it is a blocking call inside an interceptor).
- **N3 (Low):** `DeviceKeyManager.publicKey()`/`sign()` throw when the key is missing; callers must call `ensureKey` first.
- **N4 (Low):** `HybridKem` recipient key holders expose mutable `ByteArray`s (no defensive copies).
- **N5 (Low):** the gateway `htu` check is an exact string match against `publicUrl(call)`; a proxy host/scheme mismatch would reject valid proofs (deployment configuration).
- **N6 (Info):** App Check / Play Integrity tokens are requested here; server-side verdict verification lives outside this module.
- **N7 (Info):** cleartext is allowed only for localhost/emulator hosts in `SecureHttp`.
- **N8 (Info):** the `:security` module lint is non-blocking (`abortOnError = false`).
- **N9 (Info):** `HybridKemTest`/`SecurityModuleTest` execution is deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 12 in-scope files read in full | PASS | 922 lines + 4 cross-check files (950 lines) |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `991c8fc` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Unit tests (`HybridKemTest`, `SecurityModuleTest`) | NOT TESTED | deferred to CI |
| ML-KEM + X25519 both bound in HKDF | PASS (static) | `ikm = ssKem + ssX`, transcript salt |
| Fresh CSPRNG nonce / GCM tag + AAD | PASS (static) | 12-byte `rng` nonce, `GCMParameterSpec(128, …)` |
| `open` fails closed on tamper/wrong AAD/key | PASS (static) | GCM authentication + length requires |
| Secret zeroization | PASS (static) | `finally` blocks in seal/open/derive |
| Wire parity client↔gateway | PASS (static) | Base64, AAD, kid, fields |
| ES256 raw 64-byte signature | PASS (static) | `derToRaw` + `fix32`; test asserts 64 bytes |
| JWK thumbprint parity | PASS (static) | RFC 7638 canonical order on both sides |
| SecureHttp no TrustAll / pins enforced | PASS (static) | scheme + pin `require` |
| Token storage | PASS (static) | memory-only, no plaintext prefs |
| Authz fail-closed + bounded cache | PASS after P21-1 | `false` on error, 512-entry cap |
| Authz/session cleared on sign-out | PASS after P21-3/P21-4 | 401 wipe + signOut wiring |
| Integrity verdict honesty | PASS (static) | real token request, no mocked verdict |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; KEM open/seal, HKDF binding, DPoP signature format and authz fail-closed guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 22 OF 30 (2026-12-06): `security-gateway` (Ktor server, all routes, attestation, Postgres SQL & PQC enclave)

Static-only pass: no Gradle/kotlinc/Postgres/adb/Frida locally. Gateway builds and `GatewayPipelineTest` are deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `90bf565`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P22-1 | `security-gateway/src/main/kotlin/com/institute/gateway/Main.kt:80-107` | `StatusPages` only mapped `Denied`; any other exception (SQL error, malformed JSON body, NPE) escaped to Ktor's default handler. | Sanitized 400 for `BadRequestException` and a sanitized JSON 500 for `Throwable` (logged server-side only). |
| P22-2 | `Main.kt:118-124,174-180` | Pre-auth rate-limit buckets were keyed by attacker-controlled values (`idToken.takeLast(24)`, `deviceId`), trivially rotated to bypass. | Enroll keys on the client address; session exchange keeps its per-device bucket and adds a per-address bucket. |
| P22-3 | `Gate.kt:548-554` | A route declaring an OpenFGA relation but failing to resolve its object skipped authorization entirely. | Denies (`403`) when the object is unresolved. |
| P22-4 | `Gate.kt:345-357` | `InMemoryGatewayRateLimiter` kept one lock per bucket forever (unbounded memory). | Fixed 64-stripe lock array. |
| P22-5 | `Enroll.kt:285-296,329-345` | Malformed certificate chains or attestation ASN.1 threw unchecked exceptions (500). | Mapped to `Denied(400)` / `Denied(403)`. |

## Verified real (no change)

- `Main.kt`: `/health` exposes only status/enforce (no secrets, DB URLs or stack traces); Admin routes (`device revoke`, `device-reset`) require OpenFGA `admin` on `institute:main` plus `STRONG` tier, hardware attestation and forced enforcement; fee edit/sealed require `STRONG` + `can_edit`; attendance requires `DEVICE` + `can_mark_attendance` + hardware; notes require `BASIC` + `can_view_content`; `/v1/authz/check` is gated before delegating to OpenFGA.
- `Gate.kt`: HS256 with a mandatory ≥32-byte secret (shorter secrets are SHA-256 hashed), constant-time MAC verification, issuer/`exp`/`iat`/lifetime bounds; Firebase JWKS issuer/audience/expiry; RFC 9449 DPoP verifier (typ/alg, EC jwk without private material, thumbprint vs `cnf.jkt`, signature, `htm`/`htu`, ±120 s `iat`, atomic `jti` replay, constant-time `ath`); Postgres replay store uses `INSERT … ON CONFLICT DO NOTHING`; Postgres rate limiter is a `FOR UPDATE` transaction with parameterized SQL; gate fails closed on `Denied`, and shadow mode exists only when `ENFORCE=false` (default enforced, WOULD_DENY audited).
- `Enroll.kt`: single-use atomic challenge consumption; real X.509 chain signature + self-signed root checks; Google attestation root SPKI pin; TEE/StrongBox security levels; challenge equality; `verifiedBootState == VERIFIED` and device locked; `attestationApplicationId` package + release-cert SHA-256 allowlist; DPoP JWK↔leaf key binding; every JDBC call is a parameterized `PreparedStatement` inside `.use`.
- `IntegrityVerifier.kt`: strict package, signing-cert allowlist, device-recognition verdict, request-hash and freshness checks, revocation; direct-APK mode never bypasses cert/package/device checks; `fallbackDeviceBaseline` caps at `BASIC`; `STRONG` requires hardware attestation.
- `EnclaveClient.kt`: `PqcEnvelopeService` performs real AAD parsing/context match, ±600 s window, nonce replay rejection, `kid` rotation lookup and `HybridKem.open`; `verifyFace` fails closed (`match=false`) on HTTP errors or exceptions.
- `FgaClient.kt`: strict fail-closed `false` on any OpenFGA/network error or blank store/model; relation and object names match `authz/model.fga`.
- `001_security_db.sql`: primary keys, `pubkey_jkt` uniqueness, `replay_nonces` PK, JSONB/INET column types, indexes, and no plaintext password columns.
- `KeyTool.kt`: real CSPRNG `HybridKem.generateRecipient`; no hardcoded keys; private key written to a local file with an explicit shred instruction.
- `settings.gradle.kts` / `build.gradle.kts`: `shared-crypto` and `tools` source dirs wired, pinned dependencies, no secrets.

## Needs follow-up (not fixed in Phase 22)

- **N1 (Medium):** shadow mode (`ENFORCE=false`) intentionally lets WOULD_DENY requests through (audited); `ENFORCE` defaults to true.
- **N2 (Low):** `RiskEngine.lastIpByUser` is unbounded.
- **N3 (Low):** without a DB, `InMemoryChallengeStore`/`InMemoryDeviceRepository` lose state on restart (development mode).
- **N4 (Low):** `/v1/authz/check` accepts arbitrary relation/object from an authenticated client (OpenFGA is the decider).
- **N5 (Low):** the leaf curve is not explicitly checked to be P-256 (`ECPoint` equality compares coordinates only).
- **N6 (Info):** `EnclaveClient.verifyFace` trusts the enclave's match/score - the enclave is the trust boundary and no local cosine math exists here.
- **N7 (Info):** `replay_nonces` needs the scheduled cleanup noted in the SQL.
- **N8 (Info):** a missing `JWT_SIGNING_SECRET` produces a random per-process secret (no insecure default; tokens don't survive restart).
- **N9 (Low):** rate-limit rows are not pruned.
- **N10 (Info):** `GatewayPipelineTest` execution is deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 11 in-scope files read in full | PASS | 2,736 lines including cross-check test and FGA model |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `90bf565` |
| No Gradle/kotlinc/Postgres/adb/frida | PASS | reads, greps, `git` only |
| Kotlin/SQL compile | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| `GatewayPipelineTest` | NOT TESTED | deferred to CI; contracts inspected (Policy positional calls, Deps defaults, limiter math) |
| SQL injection | PASS (static) | every JDBC call is `PreparedStatement` |
| Connection/statement/result-set closing | PASS (static) | `.use` everywhere |
| Admin route authorization | PASS (static) | FGA `admin` + STRONG + attestation |
| Attestation fail-closed | PASS (static) | chain/root/challenge/boot/locked/pkg/cert |
| Integrity tier cannot be promoted from a failed verdict | PASS (static) | `tierFor`/`fallbackDeviceBaseline` |
| PQC open real and bound | PASS (static) | AAD + nonce + `HybridKem.open` |
| OpenFGA fail-closed | PASS (static) | catch → false |
| Health leaks no secrets | PASS (static) | status/enforce only |
| Error responses sanitized | PASS after P22-1 | no stack traces |
| Rate-limit keys not spoofable | PASS after P22-2 | client address buckets |
| Unresolved authz object fails closed | PASS after P22-3 | explicit deny |
| Concurrent limiter safety | PASS after P22-4 | fixed stripes |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; tier policy, FGA check, attestation, replay nonce and rate-limiter guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 23 OF 30 (2026-12-06): `authz` (OpenFGA), audit hash-chain client, security incident logger, Admin audit/alerts ViewModels & maintenance worker

Static-only pass: no Gradle/kotlinc/OpenFGA/adb/Frida locally. `bash -n` and a Python YAML parse were the only executable checks. Gradle and OpenFGA model tests are deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `27cad15`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P23-1 | `app/src/main/java/com/waqar/institute/security/SecurityIncidentLogger.kt:39-50` | Aadhaar numbers were not redacted (only Bearer tokens, JWTs and `password/totp/secret/token` pairs). | Labeled Aadhaar/UUIDAI values and 4-4-4 formatted numbers are redacted. |
| P23-2 | `app/src/main/java/com/waqar/institute/security/ServerAuditHashChainClient.kt:43,279,361` | HTTP responses were read with unbounded `body.string()`. | Both seal and verify use a 256 KB `peekBody` cap. |
| P23-3 | `ServerAuditHashChainClient.kt:83-93` | Canonical JSON rendered whole doubles as `2.0` while JavaScript `JSON.stringify` renders `2`, which could make locally verified server blocks appear tampered. | Matches JavaScript number rendering. |
| P23-4 | `authz/model.fga.yaml` | Only one student was modeled; no cross-student guardian or student-attendance denial assertions. | Added `priya` tuples and two negative test groups (4 groups total). |

## Verified real (no change)

- `authz/model.fga`: least privilege holds - `fee_record.can_edit` is `admin from institute` only; `batch.can_mark_attendance` is `teacher or admin`; `student_profile.can_edit` is admin only; guardians get view-only via `profile`; no relation grants fee-edit or attendance to students/guardians; relation names match the gateway's `FgaClient.check` calls.
- `authz/seed-tuples.sh`: `set -euo pipefail`, quoted variables, no hardcoded credentials, no production endpoints; `bash -n` passes.
- `SecurityIncidentLogger.kt`: bounded dedup map (`MAX_COOLDOWN_KEYS`), phone masking to last 4, details capped at 980 chars, and the `auditLogs` document satisfies `isValidSecurityAuditLog` (required and allowed keys, allowed severity, bounded strings). Ledger and IPC dispatch are non-blocking and independently guarded.
- `ServerAuditHashChainClient.kt`: pinned OkHttp, Firebase ID token, App Check, sideload cert header and DPoP; exact `sealAuditChainEvent`/`verifyAuditHashChain` request shapes; malformed 200 responses rejected; local chain-head regression/fork detection persisted in encrypted prefs; errors report `UNAVAILABLE`/invalid instead of success; canonicalization matches the server's sorted-key JSON.
- `AdminAuditTrailViewModel.kt` / `AdminSecurityAlertsViewModel.kt`: no hardcoded dummy alerts or audit records; flows are collected in `viewModelScope` (listeners removed on `onCleared`); privileged writes are rule-enforced (`auditLogs` read Admin-only, `revoked_devices` Admin-only, `ai_tutor_locks` Admin-only) and the AI unlock carries its own Admin authorization check (Phase 14).
- `SecurityMaintenanceWorker.kt`: performs real maintenance (server hash-chain verification, device revocation, release-cert anchor), returns `Result.retry()` instead of a fake success, is scheduled at startup by the bootstrapper, and runs every 6 h with a battery-not-low constraint.
- `firestore-debug.log`: 959 lines scanned (values never printed) - zero Bearer tokens, JWTs, private keys, API keys/passwords or Aadhaar-like values; the 30 long tokens are gRPC stack-trace class names. The file was left untouched.
- `docs/security-phase1-audit.md` / `docs/security-phase2-3-status.md`: historical snapshots; their open items (storage rules, admin bootstrap rule, `.gitignore`, PII error logs) were addressed in later phases.

## Needs follow-up (not fixed in Phase 23)

- **N1 (Medium):** the two Admin ViewModels have no client-side Admin role gate - Firestore rules are the enforcement (and the AI unlock is guarded internally).
- **N2 (Low):** the `fga tuple write` positional syntax in `seed-tuples.sh` cannot be verified without the OpenFGA CLI (deferred to CI).
- **N3 (Low):** `SecurityIncidentLogger`'s dedup check-then-set is not atomic (rare duplicate dispatch).
- **N4 (Info):** `SecurityMaintenanceWorker` uses `Result.retry()` without a terminal attempt cap; periodic work keeps rescheduling by design with WorkManager backoff.
- **N5 (Info):** `firestore-debug.log` remains on disk (never-delete rule) and is clean of secrets.
- **N6 (Info):** OpenFGA model tests (`fga model test`) are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All in-scope files read in full | PASS | authz (3), logger, client, 2 ViewModels, worker, 2 docs |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `27cad15` |
| No Gradle/kotlinc/OpenFGA/adb/frida | PASS | reads, greps, `git`, `bash -n`, Python YAML only |
| `seed-tuples.sh` syntax | PASS | `bash -n` |
| `model.fga.yaml` parses | PASS | Python YAML: 16 tuples, 4 test groups |
| Kotlin compile / OpenFGA model test / Gradle tests | NOT TESTED | deferred to Phases 28–30 |
| PII/token redaction | PASS after P23-1 | JWT/Bearer/password/TOTP/Aadhaar |
| Alert/audit schema matches rules | PASS (static) | `isValidSecurityAuditLog` fields |
| Server URL/JSON/header parity | PASS (static) | matches `sealAuditChainEvent`/`verifyAuditHashChain` |
| Admin authorization | PASS (static) | rules + guarded AI unlock (N1) |
| Listener cleanup | PASS (static) | `viewModelScope`/`callbackFlow` |
| Worker real and scheduled | PASS (static) | real checks, retry, startup scheduling |
| Log secret scan | PASS | redacted pattern scan |
| No dummy data | PASS | empty initial states |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; OpenFGA relations, PII redaction, Admin role guards and WorkManager bounds reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 24 OF 30 (2026-12-06): `mcp-orchestrator` (policy, audit chain, secret redaction, server registry) & repo tooling hygiene

Static-only pass: no `pnpm install`, `vitest`, `tsc` or Gradle locally. Python JSON validation was the only executable check. The vitest/typecheck runs are deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `c9717c6`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P24-1 | `mcp-orchestrator/src/security/policy.ts:54-57` | `canon()` preserved case, so deny globs were case-sensitive: `SERVER__EXECUTE` or `Delete_File` bypassed `*execute*` / `*delete*`. | Lowercases both pattern and key (allow + deny share the canonicalizer). |
| P24-2 | `mcp-orchestrator/src/security/audit.ts:124-161` | `verifyChain` compared hashes with `!==` (not constant-time) and could not detect a truncated log. | Uses `crypto.timingSafeEqual`; accepts an optional expected head/count anchor; `AuditLog.head()` exposes it and `orchestrator_verify_audit` passes it. |
| P24-3 | `mcp-orchestrator/src/security/secrets.ts:183-212` | `stripSecretKeys` recursed forever on circular structures (stack overflow before redaction). | Cycle-safe via path-tracked `WeakSet` with a `[Circular]` placeholder. |
| P24-4 | `mcp-orchestrator/src/server.ts:17-20,58-61` + `src/index.ts:138` | The policy-file status (loaded vs malformed → deny-all) was never surfaced to the MCP client. | Included in `orchestrator_status` through `ServerDeps.policyStatus`. |

## Verified real (no change)

- `policy.ts` + `config/policy.json`: deny-by-default (empty allowlist = nothing), explicit deny precedence (global, per-agent, `server.*`), per-agent narrowing, dangerous-tool deny, `require_approval` fails closed, malformed policy denies, regex escaping. Production policy is a curated read-only CyberChef allowlist with a deny list.
- `audit.ts`: canonical key-sorted JSON, SHA-256 chain linking, secret stripping/redaction **before** hashing, serialized append queue, `args` reduced to key names.
- `secrets.ts`: fail-closed `${VAR}` interpolation, minimal safe base env, per-server mapped env only (whole env never inherited), `SecretError` carries variable names only.
- `ServerRegistry.ts`: agent allowlist enforced, policy checked on every call, audit on allow/deny/error paths, duplicate server ids refused, `enabled` gate, pinned local entrypoints, banned shells/package-fetchers, banned auto-confirm args, `${...}` rejected in argv.
- `Orchestrator.ts` / `server.ts`: bounded `maxSteps` (1..8), single dispatch, allowance double-checked; `orchestrator_request_tool` never connects or executes and never auto-enables.
- `index.ts`: policy merge fails closed to deny-all on malformed files, a single server error is audited without taking the orchestrator down, `.env` loaded before secret collection, clean SIGINT/SIGTERM shutdown.
- `firstparty/projectAgents.ts`: least-privilege tool globs and server sets.
- `catalog/*`: pure regex-escaped parsers, depth-capped directory walk, fixed output path.
- Repo tooling: `opencode.json`, `.antigem/run.json`, `android-pt/schemas/finding.schema.json`, all `mcp-orchestrator/config/*.json`, `package.json` and `tsconfig.json` are valid JSON with zero real secret patterns.

## Needs follow-up (not fixed in Phase 24)

- **N1 (Medium):** `assertSafeCommand` is a banlist (shells, package-fetchers), not an interpreter allowlist; the command comes from a reviewed config file and no shell is spawned, so arguments are inert.
- **N2 (Medium):** `opencode.json` commits a localhost development API-key placeholder for the `127.0.0.1` Paperclip server (not a production credential); it should come from the environment.
- **N3 (Low):** `config/servers.json` references another project's `node_modules` path (operational fragility).
- **N4 (Low):** a malformed `servers.json` is silently ignored (fail-safe: no downstream servers, no audit entry for the file itself).
- **N5 (Low):** `AuditLog.init` trusts the last line's hash without verifying the chain (verification is a separate step).
- **N6 (Info):** `opencode.json` stays as-is and the untracked `.opencode/skills/` and `opencode.json.bak` are documented, not deleted (never-delete rule).
- **N7 (Info):** `vitest`/`tsc` runs are deferred to CI.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All 11 in-scope groups read in full | PASS | sources + configs + docs |
| Tests read (cross-check) | PARTIAL | policy/audit/secrets tests read; registry/orchestrator/catalog tests not read |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `c9717c6` |
| No pnpm/vitest/tsc/gradle | PASS | reads, greps, `git`, Python JSON only |
| JSON syntax (10 files) | PASS | Python `json.load` all OK |
| Secret patterns in repo configs | PASS | redacted scan: 0 hits (no values printed) |
| TypeScript compile / typecheck | NOT TESTED | deferred to Phases 28–30 |
| `vitest` suite | NOT TESTED | deferred to CI |
| Deny-by-default | PASS (static) | empty allowlist denies |
| Case-insensitive deny | PASS after P24-1 | lowercase canonicalization |
| Constant-time chain verify | PASS after P24-2 | `timingSafeEqual` |
| Truncation/rollback detection | PASS after P24-2 | optional head/count anchor |
| Circular-safe redaction | PASS after P24-3 | WeakSet guard |
| Scoped child env | PASS (static) | safe base + mapped keys only |
| Command safety | PASS (static) | no shell/package-fetch spawns (N1) |
| Agent allowlist | PASS (static) | `allowedAgentIds` |
| Policy status surfaced | PASS after P24-4 | `orchestrator_status.policy` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; deny-wins policy, redactor, audit-chain verifier and command guards reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 25 OF 30 (2026-12-06): All UI screens, modules & design system (zero dummy data, real ViewModel wiring & UI security)

Static-only pass: no Gradle/kotlinc/adb/Frida locally. Runtime/UI verification is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `e8af34d`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P25-1 | `app/src/main/java/com/example/ui/designsystem/Materials.kt:932-936` | `MoneyTicker` converted paise to `Int` rupees, wrapping negative above ~₹21.4 crore. | Coerced to the Int range before animating (display only; VM amounts stay `Long`). |
| P25-2 | `Materials.kt:965-977` | `SparklineCanvas` accepted NaN/Infinity points, poisoning every path coordinate. | Non-finite samples are filtered first. |
| P25-3 | `Materials.kt:1016-1020` | `DonutProgressRing` relied on `coerceIn`, which does not normalize NaN. | Explicit finite guard before animating. |
| P25-4 | `Materials.kt:1074-1087` | `HoldToConfirmButton` measured its 900 ms hold with wall-clock time (a clock change could confirm instantly or stall). | Monotonic `elapsedRealtime()`. |
| P25-5 | `app/src/main/java/com/example/ui/modules/DashboardAndPeopleModules.kt:560-586` | The parent fee button hardcoded `waqarinstitute@upi` (different from the validated payment engine's merchant VPA) and interpolated an integer rupee amount into a raw URI. | Uses the engine's merchant constants via `Uri.Builder` with a 2-decimal amount and a 1-paise floor. |
| P25-6 | `app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt:2885-2910` | The AI doubt photo picker decoded full-resolution images (OOM risk on a 100 MP photo before the AI service's own bounds check). | Decodes with a 1600 px target bound. |
| P25-7 | `app/src/main/java/com/example/ui/auth/NeonWaveLoginScreen.kt:69-72,397-431` | The "Keep session active" checkbox was dead state (never consumed) - misleading (Phase 3 N2). | Replaced with an accurate non-interactive "Session stays active until Sign Out" indicator. |

## Verified real (no change)

- All four module screens (`AcademicsAndFinanceModules`, `DashboardAndPeopleModules`, `ExamsMaterialsCertificatesLiveAiModules`, `ReportsInventorySupportSecuritySettingsModules`) render `InstituteUiState` and use `EmptyStateCard` when empty; no hardcoded student/batch/fee/KPI rows were found.
- Privileged actions are role-gated (Admin/Teacher checks), destructive student deletion uses `HoldToConfirmButton`, and every `onNavigateToModule` target is a real route in `PortalShellScreen`.
- All dialog actions call real `InstituteViewModel` methods; no empty `onClick = {}` or fake-success toasts were found.
- Design system math is real and guarded (`formatInrPaise`, `CountUpInt`, `DonutProgressRing`, `SparklineCanvas`, `NeonWaveBackground` AGSL guarded by API/tier/size).
- No PII rendering: Aadhaar is masked (`XXXX-XXXX-1234`), passwords use `PasswordVisualTransformation`, portal credentials show only usernames/hashes metadata.
- `DesignTokens`/`Theme`: real Material3 theme with role palettes and UiTier composition locals; no dummy data.
- NeonWave login keeps empty credential fields, masked password, and the non-dismissible TOTP dialog (Phase 3).

## Needs follow-up (not fixed in Phase 25)

- **N1 (Medium):** `QrMatrixBadge` can silently truncate very long payloads (Phase 15 N6).
- **N2 (Low):** `formatInrPaise`/`MoneyTicker` format through `Double` for display and the ticker is Int-capped (display only).
- **N3 (Medium):** the restore picker reads the whole backup file with `readBytes()` before the manager's 128 MB cap - a huge file could OOM first.
- **N4 (Low):** the enrollment form ships editable fee defaults (₹12,000 / ₹4,000) - form defaults, not fake data rows.
- **N5 (Low):** `Color.kt` template colors and the default `Typography` in `Type.kt` appear to be unused dead code.
- **N6 (Medium):** the accessibility heuristic can block legitimate accessibility users during proctored flows (Phase 16 N4).
- **N7 (Low):** the unauthenticated login screen is not FLAG_SECURE (Phase 4 N4).
- **N8 (Info):** Compose UI tests/previews are deferred to CI.
- **N9 (Info):** `QrMatrixBadge` generates its bitmap during composition (`remember`) - heavy for large payloads.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| All in-scope files read in full | PASS | 9 files, 10,777 lines (+ `NeonWaveLoginScreen` 799 read in Phase 3) |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `e8af34d` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git` only |
| Kotlin compile / unresolved references | NOT TESTED | deferred to Phases 28–30; modified regions re-read |
| Compose UI tests | NOT TESTED | deferred to CI |
| Zero dummy data | PASS (static) | all lists from `state.*`, empty states present |
| No dead buttons | PASS (static) | every action calls a VM method |
| Role-gated privileged controls | PASS (static) | Admin/Teacher checks |
| Empty-list / div-by-zero / NaN guards | PASS after P25-1..P25-3 | finite filters and coercion |
| Negative/overflow paise formatting | PASS after P25-1 | Int-range coercion |
| No plaintext password / full Aadhaar / TOTP display | PASS (static) | masked/visual transformation |
| FileProvider paths | PASS | exports to `cacheDir/exports` / `documents` |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; empty-list chart guards, role-gated buttons and confirmation flows reviewed manually.

---

# 30-PHASE PROGRAM — PHASE 26 OF 30 (2026-12-06): Dependencies, ProGuard/R8 JNI & Worker keep rules, duplicate check & fresh FUNCTION-INDEX

Static-only pass: no Gradle/npm/pnpm/kotlinc/adb/Frida locally. Python cross-checks and the index generator were the only executable steps. R8 release builds and dependency test runs are deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `5e15557`.

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P26-1 | `app/proguard-rules.pro` §4b | Eight `RegisterNatives`/JNI target classes relied only on the generic native rule: `EnterpriseRaspGuard`, `StringShield`, `TeeSecurityManager`, `AntiHookManager`, `EnterpriseRaspShield`, `BytecodeMutator`, `PlayIntegrityEnforcer`, `AppSelfHealingManager`. | Explicit `-keep class … { native <methods>; }` for each. |
| P26-2 | `app/proguard-rules.pro` §8 | WorkManager instantiates workers reflectively by class name + `(Context, WorkerParameters)`; only `SecurityMaintenanceWorker` was kept (`InstituteBackgroundSyncWorker`, `ExamSubmissionSyncWorker`, `OfflineMaterialCacheWorker` were unkept → release `NoSuchMethodException` risk). | `-keep class * extends androidx.work.ListenableWorker { public <init>(android.content.Context, androidx.work.WorkerParameters); }`. |
| P26-3 | `app/proguard-rules.pro` §9 | kotlinx.serialization relied only on the plugin's consumer rules. | Canonical `Companion` + `serializer(...)` keeps added. |
| P26-4 | `docs/FUNCTION-INDEX.md` | Stale (generated 2026-12-05, before Phases 1–25) and missing the native C++ section. | Regenerated from the current tracked tree: 2,692 declarations across 202 files (Kotlin, Cloud Functions, MCP orchestrator, native C++20). |

## Verified real (no change)

- Debug isolation: `chucker` is `debugImplementation` with `chucker-no-op` in release, `leakcanary` and `firebase-appcheck-debug` are `debugImplementation` only.
- R8 wiring: release has `isMinifyEnabled` + `isShrinkResources` with the default optimize file and `proguard-rules.pro`; R8 full mode is enabled; `:app` lint aborts on error and checks release builds; release signing fails fast when secrets are missing (Phase 1).
- Existing keeps cover Room (`RoomDatabase`/`Entity`/`Dao` + constructor), Firestore models (`com.example.data.model.**`), BouncyCastle (incl. ML-KEM-768), Tink, SQLCipher, Talsec, RootBeer, ML Kit, Agora, OkHttp/Okio, and Startup `Initializer` (generic + explicit `SecurityInitializer`).
- `proguard-dictionary.txt`: 14 non-empty entries using only valid identifier characters.
- `gradle/libs.versions.toml` parity with `:security` pins (BouncyCastle 1.79, OkHttp 4.12.0, coroutines 1.10.2, Play Integrity 1.4.0, serialization 1.7.3).
- `functions/package.json`: declared ranges match the lockfile root; installed `firebase-admin` 12.7.0 and `firebase-functions` 6.6.0 are within range.
- `mcp-orchestrator/package.json`: `zod ^3.25.76` resolves to exactly 3.25.76 in `pnpm-lock.yaml` (no drift).
- Duplicate classes across phases are intentional: `WaqarInstituteApplication` (legacy, unused) vs `WaqarUniversalAppBootstrapper` (active), `NativeSecurityBridge` ×2 (app-level vs native bridge), `SecureWindowController` ×2 (delegate), `CertificatePinningClient` ×2 (delegate).

## Needs follow-up (not fixed in Phase 26)

- **N1 (Info):** the generic `-keepclasseswithmembernames class * { native <methods>; }` already covered every JNI class; the explicit rules are defense-in-depth.
- **N2 (Low):** some keep rules reference classes that no longer exist (`MobileFaceNetCosineMatcher`, `FridaShieldDetector`, `NativeMemoryVaultGuard`); harmless but misleading.
- **N3 (Low):** duplicate version aliases in `libs.versions.toml` (`rootbeer-lib`/`scottyab-rootbeer`, `play-integrity`/`google-play-integrity`) should be consolidated.
- **N4 (Medium):** Compose BOM 2024.09.00 alongside AGP 9.1.1 and Kotlin 2.2.10 is an old BOM; upgrades need CI verification (no local Gradle).
- **N5 (Info):** the release R8 build was not executed locally (deferred to Phases 28–30).
- **N6 (Info):** FUNCTION-INDEX is a static-grep index; multiline signatures are truncated to their declaration head.
- **N7 (Low):** `android.uniquePackageNames=false` remains in `gradle.properties` (legacy setting).
- **N8 (Info):** broad keeps (`org.bouncycastle.**`, `com.google.mlkit.**`, `io.agora.**`) increase APK size but are release-safe.
- **N9 (Info):** the Kotlin index covers `app/src/main`, `:security`, `shared-crypto` and `security-gateway` sources (tests excluded).

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| In-scope files audited | PASS | 11 files; FUNCTION-INDEX audited as a generated artifact (format + coverage) and regenerated |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `5e15557` |
| No Gradle/npm/pnpm/kotlinc/adb/frida | PASS | reads, greps, `git`, Python only |
| R8 release build | NOT TESTED | deferred to Phases 28–30 |
| Kotlin compile | NOT TESTED | deferred to CI |
| JNI keep audit | PASS after fix | every class with `external fun` is explicitly kept (script) |
| Worker keep | PASS after fix | `ListenableWorker` constructor rule |
| Startup Initializer keep | PASS | generic rule + explicit |
| Debug deps never in release | PASS (static) | `debugImplementation` + release no-op |
| Version parity (Gradle/JS/TS) | PASS | pins cross-checked; zod 3.25.76 in lockfile |
| Duplicate artifacts | DOCUMENTED | two redundant alias pairs |
| Dictionary valid and non-empty | PASS | 14 entries, valid identifier chars |
| FUNCTION-INDEX freshness | PASS after fix | regenerated 2026-12-06 from the tracked tree |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; ProGuard keep rules and debug-vs-release dependency boundaries reviewed manually plus a scripted JNI keep cross-check.

---

# 30-PHASE PROGRAM — PHASE 27 OF 30 (2026-12-06): Full test-suite real-logic audit, stale-test alignment & regression hardening (pre-CI)

Static-only pass: no Gradle/emulator/vitest/tsc locally. `node --check` on the two JS test files was the only executable check. All real test execution is deferred to GitHub Actions (Phases 28–30). Starting checkpoint: `7e9eb5c`.

## Test-Suite Audit & Upgrade

| # | Suite | Status | Stale / tautological / break issue | Change |
|---|---|---|---|---|
| 1 | `firestore.test.js` | **FIXED** | Tests 2 and 11 still expected the pre-hardening behavior (`linkedEntityId` on self-create, unverified `waqar@` Admin bootstrap) | Test 2 now asserts the linked self-create is DENIED and the unlinked one succeeds; test 11 asserts unverified `waqar@` writes are DENIED and provisions via a verified Admin. `node --check` OK. |
| 2 | `functions/test/security_adversarial.test.js` | **ENHANCED** | Missing regression coverage for Phase 6 fixes | +3 tests: `stripCorrectOptionIndex` also strips `explanation`/answer aliases; `validateDpopClaims` rejects a cross-host `htu` and accepts the real host; `verifyAttendanceQrPayload` rejects a wrong signing key and a future window. `node --check` OK. |
| 3 | `app/src/test/java/**` (~35 Kotlin files) | **VERIFIED REAL** | No `assertTrue(true)`-style tautologies and no compile-time breaks against APIs changed in Phases 1–25 | Static scan + targeted API-reference grep (`Rfc6238`, `Tally`, `Brahmastra`, `OpenAiSse`, `Remediation`). `TallyAccountingEngineTest` ENHANCED with same-ledger rejection, ceiling rejection and exact/bounded rupee parsing. |
| 4 | `app/src/androidTest/java/**` (2 files) | **VERIFIED REAL** | Instrumented example + startup/scroll benchmark; no stale API references found | No change |
| 5 | `security/src/test/**` | **ENHANCED** | `derToRaw` had no malformed-DER coverage | `SecurityModuleTest` + test asserting malformed DER throws `IllegalArgumentException` and sign-padded r/s yields 64 bytes. |
| 6 | `security-gateway/src/test/**` | **ENHANCED** | No test for an OpenFGA denial on a gated route | + `enforcedMode_deniesWhenOpenFgaDenies` expecting HTTP 403. |
| 7 | `mcp-orchestrator/test/*.test.ts` (6 files) | **ENHANCED** | No coverage for Phase 24 fixes | `policy.test.ts`: uppercase `SERVER__EXECUTE`/`Delete_File` denied; `secrets.test.ts`: circular object does not throw; `audit.test.ts`: head/count anchor detects truncation. |

## Fixes applied (file:line at time of edit)

| # | File | Real issue found | Fix applied |
|---|---|---|---|
| P27-1 | `firestore.test.js` (test 2) | Self-create with `linkedEntityId` expected to succeed although rules deny it (that link grants reads of the linked record). | Asserts DENY for the linked profile and SUCCESS for the unlinked one. |
| P27-2 | `firestore.test.js` (test 11) | Unverified `waqar@` token expected to bootstrap Admin; hardened `isBootstrappedAdminEmail` denies it. | Asserts DENY for unverified `waqar@`; student provisioning now uses a verified Admin context. |
| P27-3 | `functions/test/security_adversarial.test.js` | No regression tests for the Phase 6 answer-strip, DPoP host binding or QR window/key checks. | Three focused `_pure` tests added. |
| P27-4 | `app/src/test/java/com/waqar/institute/tally/TallyAccountingEngineTest.kt` | No coverage for the Phase 13 distinct-ledger/ceiling or exact parser. | Two tests added. |
| P27-5 | `security/src/test/kotlin/com/institute/security/SecurityModuleTest.kt` | No malformed-DER coverage for the Phase 21 bounds fix. | One test added. |
| P27-6 | `security-gateway/src/test/kotlin/com/institute/gateway/GatewayPipelineTest.kt` | No FGA-deny route coverage. | One test added (403). |
| P27-7 | `mcp-orchestrator/test/{policy,secrets,audit}.test.ts` | No coverage for the Phase 24 case-insensitive deny, cycle-safe redaction or anchored chain verify. | One test per file added. |

## Needs follow-up (not fixed in Phase 27)

- **N1 (Medium):** roughly 27 Kotlin test files were not read line-by-line in this pass (API-reference grep + tautology scan were run); real execution is Phases 28–30.
- **N2 (Low):** `DocumentExportHelper.sanitizeCsvField` is private, so its whitespace-formula fix is only covered indirectly through the export functions.
- **N3 (Info):** the `AuthzClient` cache bound is private and not directly assertable.
- **N4 (Info):** the unresolved-authz-object branch is unreachable with the current `Policy` type (`objectOf` returns non-null `String`), so the FGA-deny path is the regression test.
- **N5 (Info):** `firestore.test.js` needs the Firestore emulator (not run locally).
- **N6 (Low):** tautology detection is regex-based; a human review of the remaining suites is still recommended.

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| Test files inventoried | PASS | 43 files (Kotlin/TS/Vitest + JS suites) |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `7e9eb5c` |
| No Gradle/emulator/vitest/tsc/adb/frida | PASS | reads, greps, `git`, `node --check` only |
| `firestore.test.js` syntax | PASS | `node --check` |
| `security_adversarial.test.js` syntax | PASS | `node --check` |
| Gradle/Robolectric/emulator/vitest execution | NOT TESTED | deferred to Phases 28–30 |
| Tautological tests | PASS (static) | regex scan found no `assertTrue(true)`-style assertions |
| Compile-time breaks against changed APIs | PASS (static) | targeted grep; all references compatible |
| Production rules/guards loosened | PASS (none) | only test files changed |
| Regression tests added | PASS | 10 new tests across 5 files + 2 stale rules tests corrected |

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; assertions were reviewed for whether they would fail if the guarded behavior were removed or inverted.

---

# 30-PHASE PROGRAM (RENUMBERED TO 33) — PHASE 28 OF 33 (2026-12-06): 1-lakh-student ultra-smooth storage, Room FTS4 instant search, immutable Compose UI & adaptive low-RAM performance

Program note: the remaining phases were renumbered to 33; CI/CD now occupies Phases 31–33.

Static-only pass: no Gradle/kotlinc/NDK/adb/Frida locally. All builds and tests are deferred to GitHub Actions (Phases 31–33). Starting checkpoint: `9140b17`.

## File-by-File Upgrade & Verification

| # | File | Status | Change | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `gradle/libs.versions.toml` | **ADDED** | `kotlinxCollectionsImmutable = "0.3.8"` + `kotlinx-collections-immutable` alias | Pure-Kotlin/Apache-2.0, no native `.so`; TOML parses |
| 2 | `app/build.gradle.kts` | **ADDED** | `implementation(libs.kotlinx.collections.immutable)` | Additive only; `minSdk = 24` unchanged |
| 3 | `app/src/main/java/com/example/data/local/InstituteLocalDatabase.kt` | **UPGRADED** | `@Fts4(contentEntity = CachedStudentEntity::class)` entity; version 3→4; `MIGRATION_3_4` (FTS table + triggers + `rebuild`); `FTS_SYNC_CALLBACK` re-ensures triggers on every open (fresh installs); `sanitizeFtsQuery`; `searchStudentsFtsPaging` + `searchStudentsFtsLimited` | SQLCipher factory and `MIGRATION_1_2`/`2_3` untouched; migration is additive; existing DAO methods unchanged |
| 4 | `app/src/main/java/com/example/data/local/PreferencesManager.kt` | **UPGRADED** | Adaptive tier: Android 7–9 → `REDUCED`, low-RAM or < 4 GB → `STANDARD`; explicit user override still wins | No disk I/O added; Robolectric/service null-safe |
| 5 | `app/src/main/java/com/example/ui/designsystem/DesignTokens.kt` | **ADDED** | `toStableImmutableList()` helper | No existing signature changed; adoption is incremental (N3) |
| 6 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | `PagingConfig(pageSize = 30, prefetchDistance = 10, maxSize = 150, enablePlaceholders = false)`; non-blank search routes through `sanitizeFtsQuery` + FTS paging with LIKE fallback | `pagingStudents`, `observeStudents` and all public APIs unchanged |
| 7 | `app/src/main/java/com/waqar/institute/security/ZeroHangSecurityGovernor.kt` | **VERIFIED** | Bounded 2-thread dispatcher + per-check timeouts; scroll-idle throttling applies only to optional sensors/telemetry | Tier0/Tier1 RASP, auth, MFA, session and crypto are never skipped or disabled |
| 8 | `app/src/main/java/com/waqar/institute/performance/Smooth120HzOptimizer.kt` | **VERIFIED** | Coil cache sizing and camera-analysis FPS throttling only | No security behavior touched |
| 9 | `app/proguard-rules.pro` | **UPGRADED** | Keeps for `kotlinx.collections.immutable.**` and `CachedStudentFtsEntity` | Existing rules untouched; Room FTS entity already covered by the `@Entity` rule |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| All target files read before editing | PASS | Full reads across Phases 4/7/8/15/16/18/26 |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `9140b17` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git`, Python TOML/brace checks only |
| Kotlin/Gradle compile | NOT TESTED | deferred to Phases 31–33 |
| `libs.versions.toml` parses | PASS | Python `tomllib` with the new alias |
| Brace/paren balance of modified Kotlin | PASS | static scan (DB 30/30 & 115/115, VM 812/812, Preferences 28/28, DesignTokens 12/12) |
| FTS query sanitization | PASS (static) | operators/quotes/control chars stripped, 8 terms, 64 chars, parameterized `MATCH :ftsQuery` |
| SQL/FTS injection | PASS (static) | never string-concatenated; sanitizer allow-list |
| Room migration non-destructive | PASS (static) | creates table/triggers + rebuild only; no DROP/DELETE |
| Triggers exist on fresh installs | PASS (static) | `FTS_SYNC_CALLBACK` on both builders |
| Existing SQLCipher/security logic preserved | PASS (static) | no security file changed; only additive DB/Gradle/ProGuard edits |
| Zero dummy data | PASS (static) | FTS/table contents derive only from real rows |
| Low-RAM tier guards | PASS (static) | SDK ≤ P / `isLowRamDevice` / `totalMem < 4 GB`; override wins |

## Needs follow-up (not fixed in Phase 28)

- **N1 (High for CI):** Room schema validation of the manually written FTS `CREATE VIRTUAL TABLE` text is only provable in a real build (Phases 31–33). Fallback if Room rejects it: drop `CachedStudentFtsEntity` from `@Database` and keep the raw virtual table (DAOs unchanged).
- **N2 (Low):** `INSERT OR REPLACE` does not fire the FTS DELETE trigger (recursive triggers off); orphaned postings are unreachable through the rowid JOIN, and `rebuild` compacts them.
- **N3 (Low):** the immutable-collections helper is exposed but no existing `List`-based composable signature was changed (zero regression); adoption is incremental.
- **N4 (Info):** the default simple FTS tokenizer is used (no stemming).
- **N5 (Info):** `maxSize = 150` can drop old pages during very fast scrolling (standard Paging behavior).
- **N6 (Low):** the sanitizer also removes the words OR/AND/NOT/NEAR when used as name fragments.
- **N7 (Info):** migration/DAO execution is not tested locally.
- **N8 (Info):** `registrationNumber` was mapped to the real `enrollmentNo` column (no such column exists in `CachedStudentEntity`).

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; FTS sanitization, migration safety and low-RAM tier guards reviewed manually.

---

# 30-PHASE PROGRAM (33 PHASES) — PHASE 29 OF 33 (2026-12-06): 1-lakh-student scale data layer - delta cursor sync & chunked collision-free bulk CSV provisioner

Static-only pass: no Gradle/kotlinc/adb/Frida locally. Builds/tests are deferred to GitHub Actions (Phases 31–33). Starting checkpoint: `d9b0fcf`.

## File-by-File Upgrade & Verification

| # | File | Status | Scale/security behavior | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/example/data/firestore/InstituteRepository.kt` | **UPGRADED** | `syncStudentsDeltaSince(context, actorUid, maxPages)` pages `students` by `createdAt` (`limit(50)`, `>=` cursor, bounded pages), upserts into Room (auto-updating the Phase 28 FTS4 index), and persists the cursor only after the upsert. Encrypted actor-scoped cursor (`HardwareKeystoreVault`) + `clearDeltaSyncCursors`. | Public API only extended; existing methods untouched |
| 2 | `app/src/main/java/com/waqar/institute/admin/BulkStudentCsvProvisioner.kt` | **ADDED** | Streaming RFC 4180 parser with a 20 MB / 100,000-row cap; sanitized fields; unique usernames (in-batch `HashSet` + live `usernames/{username}` check); 150-student chunks (2 ops each = 300 < 500); explicit Admin authorization; structured `BulkProvisionResult`. | New file; no existing contract changed |
| 3 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | `signOut()` clears all delta cursors; Admin-guarded `provisionStudentsFromCsv(...)` entrypoint. | No existing public signature changed |
| 4 | `app/src/main/java/com/waqar/institute/workers/InstituteBackgroundSyncWorker.kt` | **UPGRADED** | Optional bounded delta warm-up (`maxPages = 5`) only when a signed-in actor exists, wrapped so it never fails the worker. | Existing actor-scoped flush and `runAttemptCount < 4` retry cap intact |
| 5 | `firestore.rules` (`students`, `usernames`, `portalCredentials`) + `firebase/firestore.indexes.json` | **VERIFIED** | `students` read is staff/owner; `createdAt` is auto-indexed (no composite needed); `usernames` create is Admin/owner; batch payload fields match the validators (Phase 5). | No change |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| All target files read before editing | PASS | Full reads in Phases 5/7/8 and this phase |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `d9b0fcf` |
| No Gradle/kotlinc/adb/frida | PASS | reads, greps, `git`, Python balance check only |
| Kotlin compile | NOT TESTED | deferred to Phases 31–33 |
| Brace/paren balance (static) | PASS | Repository 299/299 & 940/940, ViewModel 820/820 & 2042/2042, Worker 11/11 & 41/41, new provisioner per-line depth 0 |
| CSV input caps | PASS (static) | 20 MB char counter + 100,000 rows |
| RFC 4180 quoted fields | PASS (static) | quote/comma/CRLF/`""` state machine |
| Firestore batch limit | PASS (static) | 150 students × 2 ops = 300 ops per batch |
| Username collision handling | PASS (static) | in-batch set + Firestore existence check; bounded attempts |
| Admin authorization | PASS (static) | VM `requireAdminRole` + provisioner `require(adminAuthorized)` |
| Cursor actor-scoped & cleared on sign-out | PASS (static) | per-uid encrypted keys; `clearDeltaSyncCursors` in `signOut` |
| Cursor advance ordering | PASS (static) | persisted after successful Room upsert |
| Rules/index compatibility | PASS (static) | single-field `createdAt` index; usernames Admin create |
| Zero dummy data | PASS (static) | rows derive only from the supplied CSV |
| Existing security logic preserved | PASS (static) | no security file modified |

## Needs follow-up (not fixed in Phase 29)

- **N1 (Medium):** `createdAt` is the only guaranteed timestamp, so delta sync pulls new students only; updates to existing students still arrive through the realtime observe stream.
- **N2 (Low):** same-millisecond boundary rows are re-fetched each run (`>=` cursor, idempotent); a very large same-ms bucket can starve later rows within `maxPages`, while the main stream still caches them.
- **N3 (Medium):** the Room student cache is device-wide even though the cursor is actor-scoped.
- **N4 (Low):** username existence checks are per-row reads (bounded by the row cap) and not transactional against concurrent Admins; rules still require Admin for overwrites.
- **N5 (Medium):** provisioned students cannot log in until the existing credential flow creates their Firebase Auth account; the alias uses the `cred_` placeholder uid.
- **N6 (Info):** the CSV parser is permissive about a quote in the middle of an unquoted field.
- **N7 (Info):** bulk provisioning is exposed as an Admin ViewModel action only (no Compose screen wired yet).
- **N8 (Info):** worker delta-sync errors are swallowed by design so a non-staff account cannot fail the worker.
- **N9 (Info):** execution not tested locally.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; Admin guards, batch caps, username collisions and cursor ordering reviewed manually.

---

# 30-PHASE PROGRAM (33 PHASES) — PHASE 30 OF 33 (2026-12-06): 1-lakh-scale Firestore query-limit hardening, Phases 28-30 regression tests & final pre-CI index refresh

Static-only pass: no Gradle/emulator/adb/Frida locally. `node --check`, Python rules/brace checks and the FUNCTION-INDEX generator were the only executable steps. Builds and tests run on GitHub Actions (Phases 31–33). Starting checkpoint: `f806623`.

## File-by-File Upgrade & Verification

| # | File | Status | Rule/test change | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `firestore.rules` | **FIXED** | `isBoundedListQuery(maxLimit)` helper; `allow read` split into `allow get` + capped `allow list` for `students` (500), `fees` (500), `feeInvoices` (500), `attendance` (500), `examResults` (500), `auditLogs` (500), `upi_transactions` (200), `aiLogs` (500); `usernames` list capped (500) and create is atomic create-only (`!exists(...)`). | `get` semantics unchanged; caps match every existing app query |
| 2 | `InstituteRepository.kt` | **VERIFIED** | No edit needed: every high-volume list query already passes a bounded limit (`observeCollection` 500, `fetchStudentsPage` ≤500, `findMatching*ForLogin` 250, UPI observer 200, FTS paging 30) - all ≤ the new caps. | No signature or query changed |
| 3 | `firestore.test.js` | **UPGRADED** | New test 14: unbounded and `limit(1000)` `/students` lists DENIED, `limit(50)` ALLOWED; `usernames` alias cannot be overwritten and is not readable by another student. | Existing tests 1–13 unchanged |
| 4 | `app/src/test/java/com/waqar/institute/ScaleAndFtsRegressionTest.kt` | **ADDED** | 6 JUnit4 tests: FTS sanitizer operator stripping/8-term/64-char caps/blank safety, RFC 4180 quoted commas+newlines+`""`, input cap enforcement, in-batch + Firestore username collision resolution, non-admin/blank-actor fail-closed authorization, persistent immutable list snapshot. | New test file only |
| 5 | `app/src/main/java/com/waqar/institute/admin/BulkStudentCsvProvisioner.kt` | **UPGRADED** | Extracted testable `validateProvisioningAuthorization`, `suspend allocateUniqueUsername` and `internal CsvRowReader`; behavior unchanged. | Same public `provision(...)` and `BulkProvisionResult` |
| 6 | `docs/FUNCTION-INDEX.md` | **UPGRADED** | Regenerated: 2,720 declarations across 203 files; `BulkStudentCsvProvisioner`, `syncStudentsDeltaSince`, `sanitizeFtsQuery`, `CachedStudentFtsEntity`, `toStableImmutableList` all indexed. | Generated artifact only |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| All target files read before editing | PASS | Phase 5 rules read; Phase 29 provisioner authored |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `f806623` |
| No Gradle/emulator/adb/frida | PASS | reads, greps, `git`, `node --check`, Python only |
| `firestore.rules` brace/paren balance | PASS | 178/178 braces, 1,167/1,167 parens |
| `node --check firestore.test.js` | PASS | syntax OK |
| Kotlin compile | NOT TESTED | deferred to Phases 31–33 |
| Emulator rules tests | NOT TESTED | deferred to CI |
| Query limits cannot be bypassed by omitting `limit` | PASS (static) | `request.query.limit != null` required on every capped list |
| Existing app observers compatible | PASS (static) | all list queries pass limits ≤ caps |
| `get` operations unaffected | PASS (static) | separate `allow get` clauses |
| usernames atomic create-only | PASS (static) | `!exists(...)` + Firestore create semantics |
| Regression test non-tautological | PASS (static) | assertions would fail if guards were removed |
| Existing tests not loosened | PASS | rules are stricter, tests assert the stricter behavior |

## Needs follow-up (not fixed in Phase 30)

- **N1 (Medium):** the caps bound page size, not total scraping - a staff client can still paginate repeatedly.
- **N2 (Low):** `usernames` `!exists(...)` is semantically redundant with Firestore `create` (it documents intent only).
- **N3 (Info):** `feeInvoices` has no current app list query, so its 500 cap is untested by the app.
- **N4 (Info):** `ScaleAndFtsRegressionTest` needs only JVM/Robolectric-capable classes (no Firestore instance is constructed in the tests).
- **N5 (Info):** the FUNCTION-INDEX generator is a one-shot script (not committed), so the index is a static snapshot.
- **N6 (Info):** rules/query execution is not tested locally.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase; earlier reviewer reports were integrated only after independent verification.
- Slash commands: none.
- Mutation testing tooling: not run; every new assertion was checked to fail if its guard were removed.

---

# 40-PHASE PROGRAM (RENUMBERED TO 40) — PHASE 31 OF 40 (2026-12-06): Enterprise zero-trust foundation & complete Student Portal (50 view-only functions)

Program note: the remaining phases were renumbered to 40; CI/CD now occupies Phases 38–40. Static-only pass: no Gradle/kotlinc/adb/Frida locally (builds/tests run in Phases 38–40). Starting checkpoint: `51a20ea`.

## File-by-File Table

| # | File | Status | Purpose | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/waqar/institute/enterprise/EnterprisePortalModels.kt` | **ADDED** | `@Keep` stored records (`StudentDocumentRecord`, `StudentAcademicRecord`, `StudentServiceRecord`, `StudentInfoRecord`, `AcademicCalendarEvent`) with `toMap`/`fromMap`, plus pure summary models (`StudentOverviewSummary`, `SkillCompetencyItem`, `AcademicGapItem`, `AcademicPerformanceSummary`, `AcademicEligibilitySummary`, `AcademicTimelineEntry`) | New package only |
| 2 | `.../enterprise/EnterprisePortalCalculators.kt` | **ADDED** | Pure, deterministic, NaN/div-zero-safe calculators: overview, subject progress, syllabus coverage, skill tiers, gap detection, performance summary, eligibility, attendance %, weighted completion, timeline | No existing code touched |
| 3 | `.../enterprise/EnterprisePortalRepository.kt` | **ADDED** | Read-only owner-scoped queries (`whereEqualTo("ownerUid", uid).limit(50)`) for the 5 collections + Admin/Teacher write helpers (not exposed to Student) | New file |
| 4 | `.../enterprise/EnterprisePortalViewModel.kt` | **ADDED** | `StateFlow` bound to uid + role, no write methods, instance/companion `clearAll()` (wired to sign-out) | New file |
| 5 | `.../enterprise/ui/StudentReadOnlyEnterpriseScreens.kt` | **ADDED** | 5 native Compose hubs covering functions 1–50 with `EmptyStateCard`s and zero edit/submit/delete controls | New file |
| 6 | `firestore.rules` | **UPGRADED** | Added `studentDocuments`, `studentAcademicRecords`, `studentServiceRecords`, `studentInfoRecords`, `academicCalendarEvents` with bounded lists and role-restricted writes | Additive; no existing collection changed |
| 7 | `app/src/main/java/com/example/ui/portal/PortalShellScreen.kt` | **UPGRADED** | 5 drawer destinations for the Student role and 5 route branches | Only the STUDENT allowlist was extended |
| 8 | `app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt` | **UPGRADED** | 5 route constants + destinations | Existing destinations untouched |
| 9 | `app/src/main/java/com/waqar/institute/security/BrahmastraUnifiedWiringOrchestrator.kt` | **UPGRADED** | `S0*` read-only routes recognized by the route policy | Existing Admin-only route rules unchanged |
| 10 | `app/proguard-rules.pro` | **UPGRADED** | Keep rule for `EnterprisePortalModels**` | Existing rules untouched |
| 11 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | `signOut()` calls `EnterprisePortalViewModel.clearAll()` | No signature changed |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `51a20ea` |
| No Gradle/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python balance checks only |
| Kotlin compile | NOT TESTED | Deferred to Phases 38–40 |
| Emulator rules tests | NOT TESTED | Deferred to CI |
| Kotlin per-line brace/paren balance (9 files) | PASS | depth 0 for every file |
| `firestore.rules` balance | PASS | 188/188 braces, 1,243/1,243 parens |
| Student write paths | PASS (static) | VM exposes none; repository writes are Admin/Teacher-only; rules restrict create/update/delete |
| Owner-only read scoping | PASS (static) | `whereEqualTo("ownerUid", uid)` + `limit(50)` |
| Bounded lists | PASS (static) | `isBoundedListQuery(50)` on every new list |
| Zero dummy data | PASS (static) | empty defaults + `EmptyStateCard` |
| Existing routes/collections/tests unchanged | PASS (static) | additive edits only |

## Needs follow-up

- **N1 (Medium):** the five new rule blocks are only provable in the emulator suite (Phases 38–40).
- **N2 (Low):** the repository write helpers have no unit tests yet.
- **N3 (Info):** exam results and attendance come from the existing role-scoped `InstituteUiState` rather than new queries.
- **N4 (Info):** the `S0*` route policy is read-only for all roles; the drawer exposes the hubs only in the Student portal.
- **N5 (Info):** the 50 functions share 5 hub screens with sub-cards (no per-function deep-link routes).
- **N6 (Info):** the Teacher/Admin halves of the 180-function foundation arrive in Phases 32–36.
- **N7 (Info):** execution is deferred to CI.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result was delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; read-only enforcement, ownership scoping and bounded queries reviewed manually.

---

# 40-PHASE PROGRAM (40 PHASES) — PHASE 32 OF 40 (2026-12-06): Teacher Portal Part 1 (functions 1-25) - profile, academic management & classroom/lab A

Static-only pass: no Gradle/kotlinc/adb/Frida locally (builds/tests run in Phases 38–40). Starting checkpoint: `40fd837`.

## File-by-File Table

| # | File | Status | Purpose | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `.../enterprise/TeacherEnterpriseModels.kt` | **ADDED** | `@Keep` `TeacherProfileRecord`, `TeacherAcademicOpRecord`, `TeacherClassroomOpRecord`, `TeacherProfileSummary`, `ChapterTeachingProgressItem` + pure `TeacherEnterpriseCalculators` | New file |
| 2 | `.../enterprise/TeacherEnterpriseRepository.kt` | **ADDED** | Own-teacher bounded reads (`teacherUid == uid`, `limit(50)`), forced-status writes, and `studentAcademicRecords` writes for practical/viva | New file |
| 3 | `.../enterprise/TeacherEnterpriseViewModel.kt` | **ADDED** | Teacher/Admin-gated actions for all 25 functions, assigned-student validation, no self-approval, companion `clearAll()` | New file |
| 4 | `.../enterprise/ui/TeacherEnterpriseModulesPart1.kt` | **ADDED** | `TeacherProfessionalProfileHub`, `TeacherAcademicManagementHub`, `TeacherClassroomLabPart1Hub` | New file |
| 5 | `firestore.rules` | **UPGRADED** | `teacherProfileRecords` (HR Admin-only writes), `teacherAcademicOps` and `teacherClassroomOps` (teacher create with forced status allow-list; Admin full management) | Additive blocks only |
| 6 | `app/src/main/java/com/example/ui/portal/PortalShellScreen.kt` | **UPGRADED** | 3 Teacher routes + 3 drawer destinations | TEACHER allowlist only extended |
| 7 | `app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt` | **UPGRADED** | `T01`/`T02`/`T03` constants + destinations | Existing untouched |
| 8 | `app/src/main/java/com/waqar/institute/security/BrahmastraUnifiedWiringOrchestrator.kt` | **UPGRADED** | `T0*` policy is strictly `ADMIN`/`TEACHER` | Existing route rules unchanged |
| 9 | `app/proguard-rules.pro` | **UPGRADED** | `TeacherEnterpriseModels**` keep | Existing rules untouched |
| 10 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | `signOut()` clears Teacher enterprise state | No signature changed |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `40fd837` |
| No Gradle/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python balance checks only |
| Kotlin compile | NOT TESTED | Deferred to Phases 38–40 |
| Emulator rules tests | NOT TESTED | Deferred to CI |
| Kotlin per-line brace/paren balance (8 files) | PASS | Depth 0 for every file |
| `firestore.rules` balance | PASS | 194/194 braces, 1,286/1,286 parens |
| Anti-self-approval | PASS (static) | Forced statuses in repository + rules allow-list excludes APPROVED/VERIFIED |
| Own-teacher scoping | PASS (static) | Rules + queries use `teacherUid == request.auth.uid` |
| Assigned-batch scoping | PASS (static) | UI passes role-scoped lists; VM validates `allowedStudentIds`; `TeacherScopeMatcher` scopes `state.students` |
| HR read-only for teacher | PASS (static) | `teacherProfileRecords` writes are `isAdmin()` only |
| Bounded lists | PASS (static) | `isBoundedListQuery(50)` everywhere |
| Zero dummy data / dead buttons | PASS (static) | Empty states; every button opens a real form or writes |

## Needs follow-up

- **N1 (Medium):** practical/viva records resolve the student's portal uid from `users.linkedEntityId`; if that lookup fails the record still stores `studentId` (rules allow the student to read), but the ownerUid-scoped Student list may miss it.
- **N2 (Low):** batch membership is validated client-side (from the role-scoped state); the rule enforces teacher ownership, not batch membership (no cross-document checks in Firestore rules).
- **N3 (Info):** practical/viva writes intentionally target `studentAcademicRecords` (not `teacherAcademicOps`) so the Student Portal shows them.
- **N4 (Info):** Admin creates are not constrained by the teacher status allow-list (`isAdmin()` branch).
- **N5 (Info):** profile completion is a heuristic from `StaffMember`/`UserProfile` fields.
- **N6 (Info):** teacher attendance/session history reuses the already-scoped `InstituteUiState`.
- **N7 (Info):** execution deferred to Phases 38–40.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; anti-self-approval, scoping and bounded-query guards reviewed manually.

---

# 40-PHASE PROGRAM (40 PHASES) — PHASE 33 OF 40 (2026-12-06): Teacher Portal Part 2 (functions 26-50) - classroom/lab B, workflow & performance/development

Static-only pass: no Gradle/kotlinc/adb/Frida locally (builds/tests run in Phases 38–40). Starting checkpoint: `08fd174`.

## File-by-File Table

| # | File | Status | Purpose | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `.../enterprise/TeacherEnterpriseModels.kt` | **UPGRADED** | `TeacherWorkflowOpRecord`, `TeacherPerformanceRecord`, `TeacherWorkloadSummary`, `computeOwnWorkload`; added `durationMinutes`/`studentId`/`studentName` to `TeacherClassroomOpRecord` (defaults) | Additive fields with defaults; existing constructors compile |
| 2 | `.../enterprise/TeacherEnterpriseRepository.kt` | **UPGRADED** | Reads for `teacherWorkflowOps`/`teacherPerformanceRecords`, `createWorkflowOp` with forced status, extended classroom status mapping | Existing methods unchanged |
| 3 | `.../enterprise/TeacherEnterpriseViewModel.kt` | **UPGRADED** | Actions for functions 26-40 and the PD log (44), own-workload calculator, extended state | Existing actions unchanged |
| 4 | `.../enterprise/ui/TeacherEnterpriseModulesPart1.kt` | **UPGRADED** | T03 extended with functions 26-30 (real forms, assigned-student validation) | Existing 21-25 cards unchanged |
| 5 | `.../enterprise/ui/TeacherEnterpriseModulesPart2.kt` | **ADDED** | `TeacherWorkflowHub` (31-40) and `TeacherPerformanceDevHub` (41-50) | New file |
| 6 | `firestore.rules` | **UPGRADED** | `teacherClassroomOps` initial statuses + `LOGGED`/`PENDING_VERIFICATION`; new `teacherWorkflowOps` and `teacherPerformanceRecords` blocks | Existing collections unchanged |
| 7 | `app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt` | **UPGRADED** | `T04`/`T05` constants + destinations | Existing untouched |
| 8 | `app/src/main/java/com/example/ui/portal/PortalShellScreen.kt` | **UPGRADED** | 2 Teacher routes + destinations (TEACHER allowlist only) | Existing routes unchanged |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `08fd174` |
| No Gradle/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python balance checks only |
| Kotlin compile | NOT TESTED | Deferred to Phases 38–40 |
| Emulator rules tests | NOT TESTED | Deferred to CI |
| Kotlin per-line brace/paren balance (7 files) | PASS | Depth 0 for every file |
| `firestore.rules` balance | PASS | 198/198 braces, 1,313/1,313 parens |
| Anti-self-approval | PASS (static) | Forced statuses + rule allow-lists exclude APPROVED/VERIFIED/CLEARED |
| Own-teacher scoping | PASS (static) | `teacherUid == request.auth.uid` read/write |
| Privacy isolation (#42, #48, #49) | PASS (static) | Anonymized summaries only; workload from own records |
| Bounded lists | PASS (static) | `isBoundedListQuery(50)` on all three collections |
| HR read-only (#41-43, 45-47, 50) | PASS (static) | `teacherPerformanceRecords` writes are `isAdmin()` only |
| Zero dummy data / dead buttons | PASS (static) | Empty states; every button opens a real form |

## Needs follow-up

- **N1 (Info):** student identities are never stored in `teacherPerformanceRecords` (Admin publishes aggregates), but Admin could still put a name in the free-text `summary` - operational policy, not a client control.
- **N2 (Low):** `TeacherPerformanceDevHub` shows `TRAINING` records in both #44 and #45 (verified PD list vs training history) by design.
- **N3 (Info):** `TeacherWorkloadSummary` is derived from the teacher's own scoped state and own op logs only.
- **N4 (Info):** Admin writes to `teacherPerformanceRecords` are not constrained by the teacher status allow-lists (`isAdmin()` branch).
- **N5 (Info):** execution is deferred to Phases 38–40.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; privacy isolation, anti-self-approval and scoping guards reviewed manually.

---

# 40-PHASE PROGRAM (40 PHASES) — PHASE 34 OF 40 (2026-12-06): Admin Portal Part 1 (functions 1-30) - student profile & records, requests & approvals, academic administration

Static-only pass: no Gradle/kotlinc/adb/Frida locally (builds/tests run in Phases 38–40). Starting checkpoint: `17e97d3`.

## File-by-File Table

| # | File | Status | Purpose | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `.../enterprise/AdminEnterpriseModels.kt` | **ADDED** | `DuplicateStudentGroup`, `DocumentExpiryAlert`, `AdminExitClearanceCheck` + pure `AdminEnterpriseCalculators` (duplicate detection, IST document expiry, exit clearance, profile completion) | New file |
| 2 | `.../enterprise/AdminEnterpriseRepository.kt` | **ADDED** | Bounded Admin reads/writes on the Phase 31 collections + student portal-uid resolution | New file |
| 3 | `.../enterprise/AdminEnterpriseViewModel.kt` | **ADDED** | Strict `requireAdmin` state holder, real actions for functions 1-30, `clearAll()` | New file |
| 4 | `.../enterprise/ui/AdminEnterpriseModulesPart1.kt` | **ADDED** | `AdminStudentProfileRecordsHub` (A01), `AdminStudentRequestsApprovalsHub` (A02), `AdminStudentAcademicAdminHub` (A03) | New file |
| 5 | `.../enterprise/EnterprisePortalModels.kt` | **UPGRADED** | Additive `verificationStatus` on `StudentAcademicRecord` (Admin verification #25) | Default keeps old constructors/maps valid |
| 6 | `app/src/main/java/com/example/util/DocumentExportHelper.kt` | **UPGRADED** | Generic read-only academic transcript PDF (`exportAndShareTranscriptPdf`) with `try/finally` close and sanitized file name | Additive function only |
| 7 | `app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt` | **UPGRADED** | `A01`/`A02`/`A03` constants + destinations | Existing untouched |
| 8 | `app/src/main/java/com/example/ui/portal/PortalShellScreen.kt` | **UPGRADED** | 3 Admin routes + branches | Admin allowlist already includes all destinations |
| 9 | `app/src/main/java/com/waqar/institute/security/BrahmastraUnifiedWiringOrchestrator.kt` | **UPGRADED** | `A0*` policy is strictly `ADMIN` | Existing policies unchanged |
| 10 | `app/proguard-rules.pro` | **UPGRADED** | `AdminEnterpriseModels**` keep | Existing rules untouched |
| 11 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | Sign-out clears Admin enterprise state | No signature changed |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `17e97d3` |
| No Gradle/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python balance checks only |
| Kotlin compile | NOT TESTED | Deferred to Phases 38–40 |
| Emulator rules tests | NOT TESTED | Deferred to CI |
| Kotlin per-line brace/paren balance (10 files) | PASS | Depth 0 for every file |
| Admin-only route policy | PASS (static) | `A0*` → `setOf("ADMIN")`; drawer lists A01–A03 only in the Admin portal |
| Admin-only writes | PASS (static) | `requireAdmin` in the ViewModel + `isAdmin()` rules from Phase 31 |
| Zero dummy data / dead buttons | PASS (static) | Empty states; every control opens a real form or writes |
| Live sync to Student Portal | PASS (static) | Writes target the Phase 31 collections read by the student hubs |
| Duplicate detection Admin-only | PASS (static) | Pure calculator, rendered only inside the Admin hub |
| Fee-clearance check on exit | PASS (static) | `evaluateExitClearance` blocks on fee dues/pending requirements |
| No rule weakening | PASS | `firestore.rules` untouched this phase |

## Needs follow-up

- **N1 (Medium):** Admin-created records resolve `ownerUid` from `users.linkedEntityId`; if that lookup fails the record still stores `studentId` (rules allow the student to read) but the ownerUid-scoped Student list may miss it (same as Phase 32 N1).
- **N2 (Low):** gap monitoring only sees the first 50 loaded academic records (bounded page).
- **N3 (Low):** Alumni conversion is performed by the Admin through the student status update; the clearance record itself does not change `status`.
- **N4 (Info):** Admin writes are not constrained by the teacher status allow-lists (`isAdmin()` branch).
- **N5 (Info):** the duplicate detector is a pure O(n·groups) pass and flags students that may legitimately share a name/batch.
- **N6 (Info):** execution is deferred to Phases 38–40.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; Admin RBAC, fee-clearance and duplicate-detection guards reviewed manually.

---

# 40-PHASE PROGRAM (40 PHASES) — PHASE 35 OF 40 (2026-12-07): Admin Portal Part 2 (functions 31-50) - Teacher Administration & Academic/Classroom Control

Static-only pass: no Gradle/kotlinc/adb/Frida locally (builds/tests run in Phases 38–40). Starting checkpoint: `91d34f0`.

## File-by-File Table

| # | File | Status | Purpose | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `.../enterprise/AdminEnterpriseModels.kt` | **UPGRADED** | `TeacherWorkloadRow`, `TeacherExitClearanceCheck` + `computeInstituteTeacherWorkloads`, `computeExpiringTeacherDocuments`, `evaluateTeacherExitClearance` | Additive models/calculators |
| 2 | `.../enterprise/AdminEnterpriseRepository.kt` | **UPGRADED** | Bounded reads and Admin writes for the 5 teacher collections | Existing methods unchanged |
| 3 | `.../enterprise/AdminEnterpriseViewModel.kt` | **UPGRADED** | 20 `requireAdmin`-guarded actions + 5 new state lists | Existing actions unchanged |
| 4 | `.../enterprise/ui/AdminEnterpriseModulesPart2.kt` | **ADDED** | `AdminTeacherAdminHub` (A04) and `AdminAcademicClassroomControlHub` (A05) | New file |
| 5 | `app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt` | **UPGRADED** | `A04`/`A05` constants + destinations | Existing untouched |
| 6 | `app/src/main/java/com/example/ui/portal/PortalShellScreen.kt` | **UPGRADED** | 2 Admin routes + branches | Existing routes unchanged |
| X | `BrahmastraUnifiedWiringOrchestrator.kt` | **VERIFIED** | `A0*` is already `ADMIN` only (Phase 34) | No change needed |
| X | `firestore.rules` | **VERIFIED** | `isAdmin()` already granted on all 5 teacher collections (Phases 32–33) | No change needed |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `91d34f0` |
| No Gradle/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python balance checks only |
| Kotlin compile | NOT TESTED | Deferred to Phases 38–40 |
| Emulator rules tests | NOT TESTED | Deferred to CI |
| Kotlin per-line brace/paren balance (6 files) | PASS | Depth 0 for every file |
| Admin-only route policy | PASS (static) | `A0*` → `ADMIN` only (Phase 34 policy) |
| Admin-only writes | PASS (static) | `requireAdmin` + `isAdmin()` rules |
| Zero dummy data / dead buttons | PASS (static) | Empty states; every control opens a real form or decision dialog |
| Workload aggregation Admin-only | PASS (static) | Pure calculator rendered only in the Admin hub |
| Exit clearance equipment/handover checks | PASS (static) | Unreturned quantity + pending handovers block approval |
| No rule weakening | PASS | `firestore.rules` untouched |

## Needs follow-up

- **N1 (Medium):** teacher workload maps ops to staff by identity keys (`id`, `teacherUsername`, `cred_<username>`, `employeeCode`) because the auth uid may differ from the staff document id.
- **N2 (Low):** equipment return matching is by aggregate quantity, not per-item serials.
- **N3 (Low):** teacher document expiry reads the DOCUMENT record's `endDateIso` as the expiry date.
- **N4 (Medium):** institute-wide reads are bounded to 50 documents per collection - a large institute will need pagination later.
- **N5 (Info):** Admin decisions on teacher ops are not constrained by the teacher status allow-lists (`isAdmin()` branch).
- **N6 (Info):** exit clearance is recorded in `teacherPerformanceRecords` with `CLEARED`/`HOLD`.
- **N7 (Info):** execution is deferred to Phases 38–40.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; Admin role guards, exit-clearance equipment/handover checks and workload aggregation reviewed manually.

---

# 40-PHASE PROGRAM (40 PHASES) — PHASE 36 OF 40 (2026-12-07): Admin Portal Part 3 (functions 51-80) - Parent/Guardian, Parent requests & Institutional Administration (all 180 functions complete)

Static-only pass: no Gradle/kotlinc/adb/Frida locally (builds/tests run in Phases 38–40). Starting checkpoint: `bf4bd89`.

## File-by-File Table

| # | File | Status | Purpose | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `.../enterprise/AdminEnterpriseModels.kt` | **UPGRADED** | `ParentAdminRecord`, `ParentServiceRecord`, `InstitutionalAdminRecord`, `InstitutionalVerificationSummary` + `computeInstitutionalVerificationSummary` | Additive |
| 2 | `.../enterprise/AdminEnterpriseRepository.kt` | **UPGRADED** | Bounded reads/writes for the 3 new collections (+ parent service status update) | Existing methods unchanged |
| 3 | `.../enterprise/AdminEnterpriseViewModel.kt` | **UPGRADED** | `requireAdmin` actions for 51-80, 3 new state lists, extended classroom decision statuses | Existing actions unchanged |
| 4 | `.../enterprise/ui/AdminEnterpriseModulesPart3.kt` | **ADDED** | `AdminParentGuardianHub` (A06), `AdminParentRequestsCommHub` (A07), `AdminInstitutionalAdminHub` (A08) | New file |
| 5 | `app/src/main/java/com/waqar/institute/navigation/AppDrawer.kt` | **UPGRADED** | `A06`/`A07`/`A08` constants + destinations | Existing untouched |
| 6 | `app/src/main/java/com/example/ui/portal/PortalShellScreen.kt` | **UPGRADED** | 3 Admin routes + branches | Existing routes unchanged |
| 7 | `firestore.rules` | **UPGRADED** | `parentAdminRecords`, `parentServiceRecords` (parent read-own, Admin writes), `institutionalAdminRecords` (staff circular read, Admin writes) | Additive; no existing rule changed |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `bf4bd89` |
| No Gradle/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python balance checks only |
| Kotlin compile | NOT TESTED | Deferred to Phases 38–40 |
| Emulator rules tests | NOT TESTED | Deferred to CI |
| Kotlin per-line brace/paren balance (6 files) | PASS | Depth 0 for every file |
| `firestore.rules` balance | PASS | 204/204 braces, 1,347/1,347 parens |
| Admin-only route policy | PASS (static) | `A0*` → `ADMIN` only |
| Admin-only writes | PASS (static) | `requireAdmin` + `isAdmin()` rules |
| Parent self-link / self-verify impossible | PASS (static) | Rules allow only `isAdmin()` writes on parent collections |
| Zero dummy data / dead buttons | PASS (static) | Empty states; every control acts |
| No rule weakening | PASS | New blocks are additive |

## Needs follow-up

- **N1 (Low):** #52 writes the real `GuardianLink` through `InstituteViewModel.saveGuardianLink` and additionally logs a `FAMILY_LINK` Admin record.
- **N2 (Medium):** #59 parent access history is bounded to Admin-readable audit entries (no direct parent session access from the Admin device).
- **N3 (Low):** #60 session revocation applies to sessions visible in the Admin's own scoped session list; the `SECURITY_ACTION` record is always written.
- **N4 (Low):** staff can read only `DEPARTMENT_CIRCULAR` institutional records (bounded).
- **N5 (Medium):** all Admin reads are bounded to 50 documents per collection.
- **N6 (Info):** #75 publishes `academicCalendarEvents` that signed-in users (including students) read in Phase 31 Hub 5.
- **N7 (Info):** verification counters are pure aggregates over bounded pages.
- **N8 (Info):** execution is deferred to Phases 38–40.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; Admin-only RBAC, guardian-linking security and bounded-query guards reviewed manually.

---

# 40-PHASE PROGRAM (RENUMBERED TO 42) — PHASE 37 OF 42 (2026-12-07): 180-function enterprise security audit, unit & rules regression tests, ProGuard and fresh FUNCTION-INDEX

Program note: the remaining phases were renumbered to 42; CI/CD now occupies Phases 40–42. Static-only pass: no Gradle/emulator/kotlinc/adb/Frida locally. `node --check` and the Python index generator were the only executable steps. Starting checkpoint: `ab67021`.

## Audit & Test-Coverage Table

| # | Item | Status | Coverage / change | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | 16 `com.waqar.institute.enterprise.*` files (Student, Teacher, Admin models/repos/VMs/UIs) | **VERIFIED** | Cross-audited statically: no duplicate top-level declarations (helpers are file-private), all routes wired, `signOut()` clears `EnterprisePortalViewModel` + `TeacherEnterpriseViewModel` + `AdminEnterpriseViewModel`, Student portals expose zero write paths, Teacher ops force non-final statuses, `A0*` routes are Admin-only | No file changed during the audit |
| 2 | `firestore.test.js` | **ENHANCED** | New test 15: student write denials on `studentDocuments`/`studentAcademicRecords`/`studentServiceRecords`/`studentInfoRecords`/`academicCalendarEvents` (incl. unbounded list + cross-student read), teacher HR/performance Admin-only, teacher op status allow-list/ownership/update restrictions, parent self-link/self-verify denials with Admin allows, staff circular-only reads on `institutionalAdminRecords` | Existing tests 1–14 unchanged; `node --check` PASS |
| 3 | `app/src/test/java/com/waqar/institute/Enterprise180FunctionsTest.kt` | **ADDED** | 4 test methods covering ~20 pure calculators (student, teacher, admin) incl. empty/NaN/zero-division safety, duplicate detection, expiry, both exit-clearance evaluators, workload isolation and institutional verification, plus route RBAC for `S0*`/`T0*`/`A0*` | New file only |
| 4 | `app/proguard-rules.pro` | **UPGRADED** | Broad `com.waqar.institute.enterprise.*Models**` keep in addition to the existing per-group rules and `@Keep` | Existing rules untouched |
| 5 | `docs/FUNCTION-INDEX.md` | **UPGRADED** | Regenerated: 3,097 declarations across 219 files; enterprise calculators indexed | Generated artifact only |

## Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `ab67021` |
| No Gradle/emulator/kotlinc/adb/frida | PASS | Reads, greps, `git`, `node --check`, Python only |
| Enterprise cross-file wiring | PASS (static) | Routes, drawer, orchestrator policy, sign-out clears |
| Student write isolation | PASS (static) | No write methods/rules |
| Teacher anti-self-approval | PASS (static) | Forced statuses + rules allow-lists |
| Admin-only `A01–A08` | PASS (static) | `A0*` → `ADMIN` |
| `firestore.test.js` syntax | PASS | `node --check` |
| New Kotlin test brace/paren balance | PASS | Depth 0 |
| Gradle/Robolectric/emulator execution | NOT TESTED | Deferred to Phases 40–42 |
| FUNCTION-INDEX freshness | PASS | Regenerated from the tracked tree |

## Needs follow-up

- **N1 (Info):** the enterprise rules test needs the Firestore emulator (not run locally).
- **N2 (Info):** `Enterprise180FunctionsTest` is Robolectric-capable but not executed locally.
- **N3 (Low):** the route RBAC test clears the process-wide bound JWT role for determinism.
- **N4 (Medium):** institute-wide aggregates remain bounded by 50-document pages (Phase 35 N4).
- **N5 (Info):** the audit document keeps its historical 30/33/40 numbering inside older sections; new sections use the current count.
- **N6 (Low):** the new test covers calculators and RBAC, not the Compose hubs (UI tests are CI-only).

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; every new assertion was designed to fail if its guard were removed or inverted.

---

# 40-PHASE PROGRAM (RENUMBERED TO 44) — PHASE 38 OF 44 (2026-12-07): Admin profile photo → authoritative face biometric exam lock

Program note: the remaining phases were renumbered to 44; CI/CD now occupies Phases 42–44. Static-only pass: no Gradle/emulator/kotlinc/adb/Frida locally. Starting checkpoint: `ddb4442`.

## File-by-File Implementation & Security Table

| # | File | Status | Change | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/example/biometric/StudentFaceEnrollmentManager.kt` | **UPGRADED** | `AuthoritativeFaceTemplate`; `enrollAdminStudentProfilePhoto` (single face + mandatory landmarks + 128-D L2 embedding + photo SHA-256, cloud-first Admin-only write to `studentFaceVault/{studentId}`, then encrypted local cache + legacy template); `fetchAuthoritativeTemplateForStudent` (server-first, validates 128-D finite non-zero, encrypted offline fallback). Reuses the Phase 10 bounded 4096 px decode. | Existing methods unchanged; additive fields only |
| 2 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | Admin-only auto-enrollment from the profile photo inside `addOrUpdateStudent`; failures are surfaced as a notice instead of silently passing. | No public signature changed |
| 3 | `app/src/main/java/com/example/biometric/ExamFaceAuthViewModel.kt` | **UPGRADED** | `ExamBiometricPassToken` (monotonic-clock, student+exam bound, 120 s TTL); multi-stage gate: Admin template → spoof detection → multi-frame liveness (ordered blink + direction head turn) → cosine ≥ 0.88. Legacy single-frame method preserved exactly. | `BiometricPart2VerificationTest` contract kept |
| 4 | `app/src/main/java/com/example/exam/ExamViewModel.kt` | **UPGRADED** | `beginProctoredExamSession` refuses to unlock without a valid token (explicit Admin-preview path); default parameters keep existing callers compile-safe. | No existing call signature broken |
| 5 | `app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt` | **UPGRADED** | Guided 3-frame capture (eyes open → blink → eyes open + randomized LEFT/RIGHT), pass-token-bound start effect (paper opens only after face pass), no skip button, token cleared on dispose. | Admin preview still usable; rest of the CBT flow unchanged |
| 6 | `firestore.rules` | **UPGRADED** | `studentFaceVault/{studentId}`: schema validator (128-element embedding, Admin UID, 64-char photo hash, version), `get` Admin/staff/identity-owner, `list` Admin-only bounded 50, writes Admin-only. | Additive block; no existing rule changed |
| 7 | `app/proguard-rules.pro` | **UPGRADED** | Keeps for `ExamBiometricPassToken` and `StudentFaceEnrollmentManager$AuthoritativeFaceTemplate`. | Existing rules untouched |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Target files read before edit | PASS | Full reads in Phases 8/10/11/25 |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `ddb4442` |
| No Gradle/emulator/kotlinc/adb/frida | PASS | Reads, greps, `git`, Python only |
| Kotlin compile | NOT TESTED | Deferred to Phases 42–44 |
| Kotlin brace/paren balance | PASS | 4 files depth 0; `ExamsMaterials…` residual identical to committed HEAD (nested-template checker artifact) |
| `firestore.rules` balance | PASS | 207/207 braces, 1,363/1,363 parens |
| Admin-only vault writes | PASS (static) | `allow create, update: if isAdmin()`; `delete` Admin |
| Student cannot tamper with template | PASS (static) | No student write path in rules or code |
| Fail-closed gate | PASS (static) | Missing template / spoof / liveness failure / <0.88 all block; no skip/back bypass; VM requires the token |
| Token TTL and binding | PASS (static) | `isValidFor(studentId, examId)` on `elapsedRealtime`, 120 s |
| Legacy biometric test contract | PASS (static) | Old single-frame overload unchanged |
| Zero dummy data | PASS (static) | Vault only stores real Admin-enrolled embeddings |

## Needs follow-up

- **N1 (Medium):** the biometric gate is client-side; `startExamSession` on the server remains the network authority (a modified client could skip the UI gate, though the server still enforces window/batch/nonce).
- **N2 (Low):** the pass token is in-memory only and cleared on exam exit; sign-out tears down the portal and disposes it.
- **N3 (Medium):** capture is guided manual 3-frame (not a continuous CameraX stream); per-frame spoof detection, ordered blink and head turn raise the bar, but a continuous stream is future work.
- **N4 (Low):** the encrypted offline cache may briefly outlive an Admin re-enrollment until the next online fetch.
- **N5 (Info):** template extraction uses the geometric 128-D pipeline (no `mobilefacenet.tflite` bundled - Phase 10 N4).
- **N6 (Low):** rules validate the embedding list size (128) but not element types.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; liveness, spoof, cosine-threshold and missing-template fail-closed guards reviewed manually.

---

# 40-PHASE PROGRAM (RENUMBERED TO 44) — PHASE 39 OF 44 (2026-12-07): Continuous mid-exam anti-cheat proctoring + instant zero-freeze 8-digit Admin setup/login

Static-only pass: no Gradle/emulator/kotlinc/adb/Frida locally. A Kotlin-aware lexer was the only executable check. Starting checkpoint: `eded881`.

## Part A - Exam anti-cheat

| # | File | Status | Change | Zero-regression confirmation |
|---|---|---|---|---|
| A1 | `app/src/main/java/com/example/exam/ExamViolationRelay.kt` | **ADDED** | Process-wide `SharedFlow` bridging platform violations from MainActivity to the active ExamViewModel. | New file |
| A2 | `app/src/main/java/com/example/MainActivity.kt` | **UPGRADED** | API 34+ `ScreenCaptureCallback` reports `SCREENSHOT_CAPTURE_DETECTED`; `onMultiWindowModeChanged`/`onPictureInPictureModeChanged` report violations; clipboard scrubbed on resume while a proctored exam is active. | Existing callbacks preserved |
| A3 | `app/src/main/java/com/example/exam/ExamViewModel.kt` | **UPGRADED** | Unified 2-strike ceiling (`recordViolationStrike`; critical signals weight 2 = immediate submit, never weaker), randomized 90–180 s `SecureRandom` proctoring scheduler (`proctoringCheckDue`), `auditProctoringFrame` (0 faces / >1 faces / cosine < 0.88), incident logging on IO, anti-cheat guard cleared only after authoritative submission success. | Existing public methods kept; submit behavior equal or stricter |
| A4 | `app/src/main/java/com/waqar/institute/biometric/MultiStageBiometricCoordinator.kt` | **UPGRADED** | Real ML Kit `detectFaceCountAndEmbedding(bitmap)` helper (fail-safe `(0, null)`). | Additive |
| A5 | `app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt` | **UPGRADED** | Non-dismissible random proctoring prompt -> camera capture -> face count + cosine against the Admin vault template -> strike engine. Phase 38 pass-token gate unchanged. | Existing gates preserved |

## Part B - Instant zero-freeze Admin setup/login

| # | File | Status | Change | Zero-regression confirmation |
|---|---|---|---|---|
| B1 | `app/src/main/java/com/example/security/AdminEncryptedCredentialStore.kt` | **UPGRADED** | In-memory cache for `isAdminConfigured`/`getActiveAdminUsername` (invalidated on every vault mutation, primed after a successful save) so Compose never repeats Keystore-backed reads. | Verification path unchanged |
| B2 | `AdminEncryptedCredentialStore.kt` / `FirebaseAuthServiceProvider.kt` / `InstituteViewModel.kt` / `NeonWaveLoginScreen.kt` | **VERIFIED** | Argon2id/PBKDF2 and vault I/O already run off-main on every live path (`Dispatchers.IO` in the VM, `Dispatchers.Default` inside the hasher); first-run setup commits locally then syncs to Firebase fire-and-forget; 8-digit passwords are accepted consistently (store ≥8, setup dialog ≥8, login ≥3); submit buttons are disabled while authenticating (double-tap safe). | No hardcoded Admin password; MFA hydration and constant-time verification intact |

## Evidence checklist

| Check | Result | Evidence |
|---|---|---|
| Target files read before edit | PASS | Full reads in Phases 1/3/8/10/11/25 |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `eded881` |
| No Gradle/emulator/kotlinc/adb/frida | PASS | reads, greps, `git`, Python lexer only |
| Kotlin compile | NOT TESTED | deferred to Phases 42–44 |
| Kotlin brace/paren balance | PASS | Kotlin-aware lexer: 6 files (0,0), ending in code mode |
| `firestore.rules` | PASS | untouched this phase |
| Screen capture / PiP / multi-window forwarding | PASS (static) | relay consumed by the active VM |
| 2-strike ceiling across all signals | PASS (static) | weight-2 critical signals keep immediate submit |
| Guard stays locked until submission | PASS (static) | cleared only after authoritative success |
| 8-digit first-run + re-login parity | PASS (static) | matches `FirstRunAdminSetupEightDigitTest` contract |
| No Admin password default / weak verification | PASS (static) | Argon2id constant-time, no hardcoded secret |
| Double-tap prevention / loading feedback | PASS (static) | `enabled = !isAuthenticating` with progress labels |

## Needs follow-up

- **N1 (Medium):** mid-exam proctoring captures one guided frame per random check (not a continuous CameraX stream).
- **N2 (Low):** the platform relay is process-wide; a single active exam instance consumes it in practice.
- **N3 (Info):** the screenshot callback requires `DETECT_SCREEN_CAPTURE` (already in the manifest) and only fires on API 34+.
- **N4 (Low):** the clipboard is scrubbed on resume only while the anti-cheat guard is active.
- **N5 (Info):** the 8-digit regression tests are executed only in CI.
- **N6 (Low):** the credential cache is invalidated on all internal mutations; direct external pref clears must be preceded by `resetToDefaultForTest` (tests do that).
- **N7 (Info):** program renumbered to 44.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; strike-limit, multi-face, screen-capture and Admin fast-login guards reviewed manually.

---

# 40-PHASE PROGRAM (44 PHASES) — PHASE 40 OF 44 (2026-12-07): Exact 24x7 IST exam release scheduler with server-anchored countdown and instant unlock

Static-only pass: no Gradle/emulator/kotlinc/adb/Frida locally. `node --check` and the Kotlin-aware lexer were the only executable checks. Starting checkpoint: `227b92a`.

## File-by-File Implementation & Security Table

| # | File | Status | Change | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/example/data/model/InstituteModels.kt` | **UPGRADED** | `ExamRecord.scheduledStartIsoIst` / `scheduledEndEpochMs` (defaults) serialized in `toMap()`. | Existing constructor defaults and `scheduledStartEpochMs` unchanged |
| 2 | `app/src/main/java/com/example/exam/TamperProofExamClock.kt` | **UPGRADED** | `istDateTimeToEpochMs` (IST `Calendar`, `isLenient = false`), `formatIstInput`, `formatIstDisplay`, `formatCountdownDdHhMmSs`, `ExamWindowState` + `evaluateExamWindow`; `parse24HourScheduleEpochMs` is now explicitly IST-anchored. | Existing functions preserved; monotonic anchoring untouched |
| 3 | `app/src/main/java/com/example/exam/AdminExamSchedulerViewModel.kt` | **UPGRADED** | `scheduleExactIstExam` for any year/month/day + 24h `HH:mm` IST with calendar/duration validation. | Existing scheduling methods unchanged |
| 4 | `app/src/main/java/com/example/exam/ExamRepository.kt` | **UPGRADED** | Additive `scheduledStartIsoIst` / `scheduledEndEpochMs` parameters persisted into `ExamRecord`. | Defaults keep all existing callers unchanged |
| 5 | `app/src/main/java/com/example/exam/ExamViewModel.kt` | **UPGRADED** | Server-anchored schedule lock before unlocking: `UPCOMING`/`ENDED` refuse with a clear banner (Admin preview exempt). | Biometric gate and proctoring unchanged |
| 6 | `app/src/main/java/com/example/exam/StudentExamPortalViewModel.kt` | **UPGRADED** | `countdownDdHhMmSs` state; 500 ms trusted tick flips `UPCOMING` → `LIVE` in place. | Existing fields preserved |
| 7 | `app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt` | **UPGRADED** | 1-second trusted snapshot; `IstExamLiveCountdown` in hero + each exam card ("UPCOMING EXAM • starts in DDd HH:MM:SS" / "LIVE NOW - Face Verify & Start" / "EXAM ENDED"); Admin IST release preview + invalid-date publish gate. | Existing exam UI preserved |
| 8 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.dart` (`InstituteViewModel.kt`) | **UPGRADED** | `createExam` persists the IST ISO label and the scheduled end epoch. | No signature changed |
| 9 | `functions/index.js` (`startExamSession`) | **UPGRADED** | Strict server lock: `Date.now() < scheduledStartEpochMs` → HTTP 403 `{ error, serverNowMs, scheduledStartEpochMs }`; `scheduledEndEpochMs` expiry enforced. | `_pure` exports and adversarial test contracts untouched |
| 10 | `firestore.rules` (`isValidExamPaper`) | **UPGRADED** | Adds `scheduledStartIsoIst` / `scheduledEndEpochMs` to `allowedKeys`. | No rule loosened |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Target files read before edit | PASS | Full reads across Phases 5/6/8/11/25 |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `227b92a` |
| No Gradle/emulator/kotlinc/adb/frida | PASS | reads, greps, `git`, `node --check`, Python lexer |
| Kotlin compile | NOT TESTED | deferred to Phases 42–44 |
| `node --check functions/index.js` | PASS | syntax OK |
| Kotlin-aware lexer on modified Kotlin | PASS | 7 files (0,0); `InstituteViewModel.kt` result identical to HEAD (pre-existing artifact) |
| `firestore.rules` balance | PASS | 207/207 braces, 1,363/1,363 parens |
| Server-side clock-tamper lock | PASS (static) | `Date.now()` comparison in `startExamSession` |
| Client-side schedule lock | PASS (static) | `beginProctoredExamSession` window check |
| Instant UPCOMING → LIVE transition | PASS (static) | 1 s trusted tick, no restart required |
| Invalid IST dates rejected | PASS (static) | non-lenient `Calendar` + publish-button gate |
| Existing exam fields/tests preserved | PASS | defaults only, additive keys |

## Needs follow-up

- **N1 (Info):** countdown granularity is one second (the task's "exact second").
- **N2 (Medium):** the trusted clock relies on server `Date` header sync; offline it falls back to a wall-clock anchor (Phase 11 N7) - the server lock remains the backstop.
- **N3 (Info):** the schedule lock is skipped in Admin preview by design.
- **N4 (Info):** `scheduledStartIsoIst` is informational; the epoch fields are authoritative.
- **N5 (Low):** the UI module's older `evaluateExamScheduleWindow` still exists for item status while the new countdown uses `TamperProofExamClock`.
- **N6 (Info):** staff preview access in `startExamSession` is unchanged.
- **N7 (Low):** the rules validator does not type-check the new schedule fields (allowed keys only).
- **N8 (Info):** execution is deferred to Phases 42–44.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt`, `z-audit`, `taint-trace`, `mutation-testing`.
- Paperclip subagent: no result delivered in this phase.
- Slash commands: none.
- Mutation testing tooling: not run; IST epoch conversion, clock-forward rejection and instant state transition reviewed manually.



























---


---

# 44-PHASE PROGRAM — PHASE 41 OF 44 (2026-12-07): Unlimited xlsx/csv MCQ engine, exact auto-grading, 5-minute result release, Phases 38-41 regression tests

Static-only pass: no Gradle/emulator/kotlinc/adb/Frida locally. `node --check`, BALANCED Kotlin lexer (char-literal-aware) and the FUNCTION-INDEX generator were the only executable checks. Starting checkpoint: `493bb1e`.

## File-by-File Implementation & Security Table

| # | File | Status | Change | Zero-regression confirmation |
|---|---|---|---|---|
| 1 | `app/src/main/java/com/waqar/institute/exam/ExcelMcqBankParser.kt` | **NEW** | Pure-Kotlin `.xlsx` (built-in `ZipInputStream` + `XmlPullParser`, XXE/DTD rejected, 15 MB input / 20 MB decompressed / 50k shared-string caps, namespace-prefix tolerant) and RFC 4180 `.csv`; tabular + stacked layouts; header auto-skip; answers `A-D`/`1-4`/exact-text fail-closed (invalid row rejected, never defaults to A); 2,000-MCQ safe cap, no hardcoded 50-question cap. | New file only; no existing parser touched |
| 2 | `app/src/main/java/com/example/exam/AdminExamSchedulerViewModel.kt` | **UPGRADED** | `scheduleExamFromMcqBank`: publishes any N MCQs; sanitized paper (no answer keys) via `ExamRepository.saveExam`, keys only to `examAnswerKeys`; `totalMarks = min(1000, N*marksPerQuestion)` (rules cap), `passingMarks = 40%`; 250,000-char `questionsJson` guard matching `isValidExamPaper`. | Existing scheduling methods unchanged |
| 3 | `app/src/main/java/com/example/exam/ExamRepository.kt` | **UPGRADED** | Delegating `saveExam` to the hardened split-write `InstituteRepository.saveExam` (metadata to `/exams`, paper to staff-only `/examPapers`); `ExamGradingOutcome.submittedAtMs/resultReleaseAtMs` (defaults); pending-release response parsed with zero marks leaked; local `ExamResult` carries release metadata. | Defaults keep all existing callers unchanged |
| 4 | `app/src/main/java/com/example/ui/modules/ExamsMaterialsCertificatesLiveAiModules.kt` | **UPGRADED** | "Upload Excel (.xlsx) / CSV MCQ Bank" picker (`upload_excel_mcq_button`); post-submit dialog shows "Exam Submitted - Result Auto-Grading in MM:SS", 1-second server-anchored countdown recomputed from `TamperProofExamClock.currentTrustedEpochMs()`, marksheet button disabled until `trustedNowMs >= resultReleaseAtMs`. | Existing PDF upload, biometric gate, anti-cheat UI unchanged |
| 5 | `app/src/main/java/com/example/viewmodel/InstituteViewModel.kt` | **UPGRADED** | `questionsJson.length > 250_000` publish guard in `createExam`. | No signature changed |
| 6 | `app/src/main/java/com/example/data/model/InstituteModels.kt` | **UPGRADED** | Additive `ExamResult.submittedAtMs/resultReleaseAtMs/wrongCount/unansweredCount/percentage` (defaults); `toMap()` emits them only when set. | Existing fields/defaults preserved |
| 7 | `functions/index.js` (`gradeExamSubmission`, `evaluateAuthoritativeExamGrading`) | **UPGRADED** | Exact grading for any N: `correctCount+wrongCount+unansweredCount === totalQuestions`, `marksObtained = correctCount*marksPerQuestion`, `percentage = round(correct*10000/totalQ)/100`; `submittedAtMs = Date.now()`, `resultReleaseAtMs = submittedAtMs + 300000` (`computeResultReleaseAtMs`, `_pure`-exported); response is `SUBMITTED_PENDING_RELEASE` with no marks/percentage before release; client score/flags ignored. | `_pure` exports additive only |
| 8 | `firestore.rules` (`examResults`) | **UPGRADED** | `resultReleased()` gate: non-staff may read only when `resultReleaseAtMs` absent/`0` or `request.time.toMillis() >= resultReleaseAtMs`; Admin/Staff immediate; validator `allowedKeys` gains the Phase 41 fields. | Legacy results without the field stay readable |
| 9 | `app/src/test/java/com/waqar/institute/ExamBiometricScheduleExcelTest.kt` | **NEW** | Phases 38-41 regression: synthetic `.xlsx` 50/200 tabular MCQs, invalid-answer rejection, stacked layout + header skip, quoted-comma CSV fail-closed, zip-bomb cap, XXE/DTD rejection, IST conversion/invalid-date/window/countdown math, biometric pass-token binding + 120 s TTL. | New test file only |
| 10 | `functions/test/security_adversarial.test.js` | **UPGRADED** | `_pure` exact-grading tests (50/100/200 counts sum + 2-decimal percentage, 1-of-3 = 33.33) and `computeResultReleaseAtMs` exact +300,000 ms checks. | Existing adversarial tests untouched |
| 11 | `firestore.test.js` | **UPGRADED** | Emulator rules test: student denied sealed result, Admin reads immediately, student reads after release time passes. | Existing rules tests untouched |
| 12 | `docs/FUNCTION-INDEX.md` | **REGENERATED** | Fresh index (Kotlin + Cloud Functions regenerated; TS/C++ sections preserved): 3,081 declarations; `ExcelMcqBankParser`, `scheduleExamFromMcqBank`, `computeResultReleaseAtMs` indexed. | Generated artifact only |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Target files read before edit | PASS | Full reads of parser targets, `ExamRepository`, `functions/index.js` grading region, rules validators |
| Correct branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `493bb1e` |
| No Gradle/emulator/kotlinc/adb/frida/npm install | PASS | reads, greps, `git`, `node --check`, Python lexer, index generator |
| Kotlin compile | NOT TESTED | deferred to Phases 42–44 (GitHub Actions) |
| Node/vitest unit tests | NOT TESTED | deferred; `node --check` only |
| Firestore emulator tests | NOT TESTED | deferred to Phases 42–44 |
| `node --check functions/index.js` (+ test files) | PASS | syntax OK (3 files) |
| Kotlin-aware lexer on modified Kotlin | PASS | balanced `{}`/`()`/`[]` on all 7 touched/new files (char-literal-aware pass) |
| Zero-leak paper | PASS (static) | sanitized paper built without `correctOptionIndex`; keys only via `saveMasterMcqBankAndAnswerKeyVault` |
| Zero-leak pending response | PASS (static) | `SUBMITTED_PENDING_RELEASE` carries no marks/percentage/grade |
| Exact 5-minute release | PASS (static) | `computeResultReleaseAtMs = submittedAtMs + 300000`; rules `request.time.toMillis()` gate; server-anchored client countdown |
| Existing fields/tests preserved | PASS | additive fields with defaults; `_pure` exports extended only |

## Needs follow-up

- **N1 (Info):** `totalMarks` stays capped at the rules limit of 1000; for banks above 1,000 marks-per-question units the authoritative percentage is computed from the question count.
- **N2 (Low):** `.xlsx` cells without an `r` cell reference are skipped (all mainstream writers emit them); shared/inline/numeric cells are supported.
- **N3 (Low):** list queries on `examResults` are release-gated per document; students see released results, Admin/Staff see all.
- **N4 (Info):** compile + unit/emulator execution is deferred to Phases 42–44 (GitHub Actions); nothing here was run locally.
- **N5 (Info):** tracked blockers unchanged: `mobilefacenet.tflite` absent, release secrets/certs not provisioned, rules/functions not redeployed.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt` (`SKILL.md` read; static-only review, no dynamic testing authorized/run), `paperclip` (loaded; no Paperclip wake context or agent output available in this session).
- Paperclip subagents (CEO/CTO/Developer/QA/Security): not invoked — no `PAPERCLIP_*` run context in this environment; work executed directly with the same segregation (implement → static verify).
- Slash commands: none.

---

# 44-PHASE PROGRAM — PHASE 42 OF 44 (2026-12-07): Pre-push public-repo secret audit, GitHub Actions hardening, new public repository & initial push

Static-only pass: no Gradle/NDK/emulator/adb locally. Executable checks: Python secret scan over `git ls-files`, `yaml.safe_load` on all workflows, `node --check`. Starting checkpoint: `f3de908`.

## Task 42A — Secret Scan (all 463 tracked files + full git history filenames)

| Check | Result | Evidence |
|---|---|---|
| Private keys / GitHub / AWS / OpenAI / Groq / Google API keys / JWTs in tracked files | PASS | 1 candidate only: `FirestoreEmulatorTestBase.kt:101` dummy emulator placeholder (`AIzaSyDummyTestApiKey...` pattern, non-real) |
| Tracked sensitive filenames (`.jks`, `.keystore`, `.p12`, `.pem`, `.key`, `google-services.json`, `keystore.properties`, `.env`, service-account JSON) | PASS | none tracked; none in full git history (`git rev-list --all --objects`) |
| CI fallback defaults in workflows (`waqar_release_pass`, `WCI_EXAM_BLIND_PEPPER_2026_V1`) | INFO | ephemeral per-run CI keystore passwords / dev fallbacks overridden by repo secrets; set real secrets in the new public repo before any production release |

## Task 42B — Workflow Audit & Hardening

| Workflow | Triggers | Permissions | YAML | Finding / Change |
|---|---|---|---|---|
| `android-ci.yml` | push main/develop/security-phase-* + PR main + dispatch | `contents: read` | PASS | Stale OTA fallbacks fixed (`ww8256972`→`ww8256972-lang`, repo→`waqar-institute-erp-public`) |
| `android-release.yml` | tag `v*` + dispatch | `contents: write` scoped to release job only (hosting job `read`) | PASS | Fail-closed without signing secrets (unchanged); workflow-level write removed |
| `sec-android-module.yml` | push/PR (paths) + dispatch | `contents: read` | PASS | `:security:testDebugUnitTest :security:lintDebug` |
| `sec-gateway-ci.yml` | push/PR (paths) + dispatch | `contents: read` | PASS | `security-gateway` gradle test |
| `sec-authz-model-test.yml` | push main + `security-phase-*` + PR + dispatch | `contents: read` | PASS | Added `security-phase-*` branch + `workflow_dispatch` (was main-only) |
| `deploy-openai-proxy.yml` | push main/develop (paths) + dispatch | `contents: read` | PASS | Skips cleanly when secrets absent; secrets via env only |
| `full-app-e2e-test.yml` (was untracked) | push main + `security-phase-*` + PR main + dispatch | `contents: read` | PASS | **Integrated (now tracked)**: firebase-rules job now `npm ci` + `npm test` (Node 20) before emulator `firestore.test.js`; added `native-cpp20-tests` job (host clang++ -std=c++20, Android stub headers, 4 adversarial C++ tests) and `mcp-orchestrator-ci` job (pnpm 9 frozen lockfile, typecheck, vitest) |

Taint review (manual, static): no `pull_request_target`; no PR title/body/head-ref interpolation into `run:` scripts; secrets passed via `env:` only; event interpolations limited to `github.repository_owner`/`repository.name`/`event_name` (runner-controlled enums). The `taint-trace` analyzer itself was not executed (installing its toolchain is prohibited on-device); no analyzer-proven flow is claimed.

## Task 42C — Public Repository

| Item | Value |
|---|---|
| New public repo | `ww8256972-lang/waqar-institute-erp-public` (created via `gh repo create --public`) |
| Remote | `public-origin` added; existing `origin` (`waqar-institute-erp-secure`) untouched |
| Push | `git push -u public-origin security-phase-3-hardening:main` |
| OTA defaults | `GitHubOtaUpdater.DEFAULT_GITHUB_REPO`, `MainActivity` fallback, `.env.example`, CI fallbacks → `waqar-institute-erp-public` (owner unchanged) |

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| Branch / starting checkpoint | PASS | `security-phase-3-hardening`, HEAD `f3de908` |
| No local Gradle/NDK/emulator/adb/frida | PASS | Python scans + `yaml.safe_load` + reads only |
| Secret scan (tracked + history filenames) | PASS | 463 files; 1 dummy-placeholder false positive; 0 sensitive filenames in history |
| YAML validity (7 workflows) | PASS | `yaml.safe_load` all PASS |
| Explicit minimal permissions | PASS | read everywhere; write scoped to release job only |
| Backend+Rules / Native C++ / MCP CI coverage | PASS (static) | jobs added to `full-app-e2e-test.yml`; execution deferred to GitHub Actions |
| Kotlin compile / workflow execution | NOT TESTED | runs on GitHub Actions after push (Phase 43 loop) |
| Untracked user files preserved | PASS | `opencode.json.bak`, `.opencode/skills/` untouched/unstaged |

## Needs follow-up

- **N1 (Low):** third-party actions are major-version pinned (`@v4`), not commit-SHA pinned.
- **N2 (Medium):** set real GitHub Secrets in the new public repo (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, `EXAM_ANSWER_HMAC_PEPPER`, `EXPECTED_CERT_SHA256`, Firebase SA/token) before tagging a release; CI fallbacks are dev-only.
- **N3 (Info):** `android-release.yml` stays fail-closed without signing secrets by design.
- **N4 (Info):** workflow execution results land in Phase 43.

## Skills / agents / commands used

- OpenCode skills: `using-superpowers` (active), `android-pt` (`SKILL.md` read in Phase 41; static review only here), `z-audit` (CI/supply-chain/secret static audit discipline; values never printed), `taint-trace` (manual static taint review of workflows; analyzer not executed — installs prohibited on-device).
- Paperclip skill loaded; no `PAPERCLIP_*` wake context in this session, so Paperclip subagents were not invoked (stated honestly, not simulated).
- Slash commands: none.

---

# 44-PHASE PROGRAM — PHASE 43 OF 44 (2026-12-07): Continuous self-healing CI loop Part 1 — Functions, Firestore Rules Emulator, Native C++20, security-gateway, OpenFGA & mcp-orchestrator ALL GREEN

Self-healing loop executed against `ww8256972-lang/waqar-institute-erp-public` (`public-origin`) only. No local Gradle/NDK/clang/emulator/pnpm. No rule loosened, no `continue-on-error`, no test skipped or commented out. Android `:app` job failures are Phase 44 scope.

## Part 1 CI Green Verification (commit `caf6ed1`)

| Suite | Workflow / Run ID | Job ID | Result |
|---|---|---|---|
| Cloud Functions (Node 20, `npm ci` + `npm test`, 36 adversarial tests) | Full App E2E `47777812857` | `146489191034` (shared job) | PASS |
| Firestore Rules Emulator (`firestore.test.js`, 15 tests incl. 180 enterprise collections, query caps, `studentFaceVault`, 5-min `examResults` release gate) | Full App E2E `47777812857` | `146489191034` | PASS |
| Native C++20 host adversarial tests (cosine 12/12, native_security, vault_ring, vm_bytecode) | Full App E2E `47777812857` | `146489190591` | PASS |
| MCP Orchestrator (`pnpm install --frozen-lockfile`, `typecheck`, `vitest`) | Full App E2E `47777812857` | `146489191146` | PASS |
| OpenFGA (`fga model test --tests model.fga.yaml`) | sec-authz `47777812445` | `146489189199` | PASS |
| Security Gateway (Ktor `GatewayPipelineTest`) | sec-gateway `47778001429` (dispatch on `caf6ed1`) | `146489812607` | PASS |

Run URLs: `https://github.com/ww8256972-lang/waqar-institute-erp-public/actions/runs/<run-id>`.

## Root-Cause Fixes Applied

| # | Failure (first seen) | Root cause | Fix (`file`) | Commit |
|---|---|---|---|---|
| 1 | MCP job: `packages field missing or empty` (run `47776289912`) | `pnpm-workspace.yaml` had no `packages:` field; pnpm 9 workspace root requires it | Added `packages: ['.']` (`mcp-orchestrator/pnpm-workspace.yaml`) | `48dc48f` |
| 2 | Native job compile: `static declaration of '__android_log_print' follows non-static declaration` | CI stub header defined `static inline __android_log_print`, but `native_security_adversarial_test.cpp:11` already defines its own stub in the same TU | Stub `android/log.h` is now a plain `extern "C"` declaration (test provides the definition); `__system_property_get` inline stub unchanged (`.github/workflows/full-app-e2e-test.yml`) | `48dc48f` |
| 3 | Emulator test 9: evaluation error `Property ownerUid is undefined` on `ai_shared_cache` get | Rule used direct `resource.data.ownerUid`; server-seeded shared docs have no `ownerUid` | Split `allow get` (admin, or signed-in with `ownerUid == ''` shared OR owner match) / `allow list` (admin, or owner-bound query ≤35); writes stay Admin-only (`firestore.rules`) | `48dc48f` |
| 4 | Emulator test 15 (latent, would fail after `where()` fix): teacher-ops allows denied with evaluation error | `isTeacherOrAdmin()` called at rules L1383/1392/1401 but **never defined** (real rules bug found by Paperclip Security Reviewer) | Defined `isTeacherOrAdmin() { return isTeacher(); }` — security-neutral alias (`firestore.rules:85-87`) | `48dc48f` |
| 5 | Tests 4/5: users create denied (plain false) | Test payloads stale vs hardened validator: self-create with `linkedEntityId != ''`; profile seed with non-empty legacy `totpSecret` | Test seeds aligned (`linkedEntityId: ''`, `totpSecret: ''`, kept an `assertFails` on the seeded secret for coverage) (`firestore.test.js`) | `48dc48f` |
| 6 | Test 6: teacher biometric enrollment denied | Test wrote `faceEmbedding` into `/teachers`; hardened rules forbid templates outside `/teacherBiometricVault` | Enrollment assertions moved to `/teacherBiometricVault` with the exact vault schema (`teacherId/faceEmbedding/updatedAt`); `/teachers` embedding write asserted denied (`firestore.test.js`) | `48dc48f` |
| 7 | Test 12: admin usernames list denied | Unbounded `.get()` vs anti-scraping bounded-list rule | `.limit(10)` (`firestore.test.js`) | `48dc48f` |
| 8 | Test 13: `Expected request to fail, but it succeeded` | Other-teacher wrote its OWN vault doc (owner write legitimately allowed) | Retargeted write to victim teacher doc id + `teacherId` (`firestore.test.js`) | `48dc48f` |
| 9 | Test 15: `whereEqualTo is not a function` | Java/Android SDK method name used in JS SDK test | `where('ownerUid', '==', ...)` (`firestore.test.js`) | `48dc48f` |
| 10 | Native job: `FAIL: constantTimeHexEquals(expected, normalizeHexLower(spaced))` (PASS=36 FAIL=1) | Test bug: case-flip `c - 'a' + 'A'` applied to hex DIGITS too, producing non-hex chars that normalization drops | Case-flip only for `a`-`f` (`app/src/main/cpp/tests/native_security_adversarial_test.cpp`); production `normalizeHexLower` untouched | `caf6ed1` |

Paperclip peer review (local subagents, read-only): Security Reviewer — conditional agree on `ai_shared_cache` (required get/list split, applied), agree on stub + test alignments, found fix #4. QA — agree on all fixes incl. #4 addendum; verified both proposed and applied diffs at `48dc48f`.

## Mandatory Evidence Checklist

| Check | Result | Evidence |
|---|---|---|
| No local Gradle/NDK/clang/emulator/pnpm/adb/frida | PASS | `gh` CLI + static checks only |
| Zero security weakening / zero test skipping | PASS | Rules changes are error→false robustness + defined alias; writes remain Admin-only; tests aligned to hardened design, none removed/skipped |
| Functions adversarial (36 tests) | PASS | Run `47777812857` job `146489191034` |
| Firestore emulator (15 tests) | PASS | Same job; initial run `47776289912` failed 7 tests, all root-caused above |
| Native C++20 (4 suites) | PASS | Run `47777812857` job `146489190591` |
| MCP typecheck + vitest | PASS | Run `47777812857` job `146489191146` |
| OpenFGA model tests | PASS | Run `47777812445` |
| Security Gateway tests | PASS | Run `47778001429` (dispatch on `caf6ed1`) |
| Android `:app` job | NOT TESTED (Phase 44) | Fails on `caf6ed1` run in Gradle unit-test step — Phase 44 scope, unchanged by Part 1 fixes |

## Skills / Local Paperclip Subagents / Files Used

- Skills: `using-superpowers` (active), `android-pt` (`SKILL.md` read Phase 41; static-only here), `z-audit`, `taint-trace` (manual static review; analyzer not executed — installs prohibited on-device).
- Local Paperclip subagents (invoked via OpenCode Task tool, read-only): `paperclip-security-reviewer` (found undefined `isTeacherOrAdmin`, required get/list split), `paperclip-qa` (verified all fixes + traced tests 12/13/15 end-to-end).
- Files changed: `firestore.rules`, `firestore.test.js`, `mcp-orchestrator/pnpm-workspace.yaml`, `.github/workflows/full-app-e2e-test.yml`, `app/src/main/cpp/tests/native_security_adversarial_test.cpp`, `docs/security-audit-todo.md`.
