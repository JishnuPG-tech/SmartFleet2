---
name: enterprise-android-hardening
description: >-
  Comprehensive enterprise engineering standard for transforming prototype or
  vibe-coded fullstack Android applications into production-ready, business-grade
  APKs. Consolidates OWASP MASVS v2 security, Android Enterprise MDM governance,
  Clean Architecture, offline-first synchronization, WCAG AAA industrial UX,
  observability, privacy ethics, and zero-trust release practices.
---

# Enterprise Android Hardening & Transformation Skill

This skill codifies the complete institutional engineering standard used by mature software firms to audit, harden, refactor, and ship business-critical fullstack Android applications (including direct Enterprise MDM / EMM and Managed Google Play distribution).

---

## 1. Enterprise Security Posture (OWASP MASVS v2 Aligned)

### 1.1 Storage & Data at Rest (MASVS-STORAGE)
- **Zero Plaintext Secrets or Passwords**: Never persist raw passwords, PINs, or session JWTs in Room, `SharedPreferences`, or unencrypted Jetpack DataStore.
- **Hardware-Backed Keystore Vault**: Encrypt authentication tokens and session payloads using keys generated inside `AndroidKeyStore` (`AES/GCM/NoPadding`, 256-bit key, unique random 12-byte IV per encryption).
- **Disable Uncontrolled Backups**: Explicitly set `android:allowBackup="false"` in `AndroidManifest.xml` and restrict `data_extraction_rules.xml` / `backup_rules.xml` to exclude databases and session files.
- **Atomic Logout & Memory Hygiene**: On sign-out or session revocation, wipe encrypted token vaults, cancel active hardware telemetry jobs, and clear sensitive temporary cache files (such as unuploaded POD images).

### 1.2 Cryptography & Authentication (MASVS-CRYPTO & MASVS-AUTH)
- **Strong KDF Only**: Hash offline continuity credentials with salted `PBKDF2WithHmacSHA256` (high iteration count, per-user random salt) and verify with constant-time comparison (`MessageDigest.isEqual`). Never fall back to plaintext string equality (`input == stored`).
- **Authenticated Bearer Transport**: Never discard server JWTs or fall back to static public API keys (`anon` keys) as `Authorization` headers for privileged endpoints. Attach active user JWTs via a dedicated OkHttp `Interceptor` and handle `401 Unauthorized` cleanly by invalidating the local session.
- **Role-Based Access Control (RBAC)**: Enforce server-side authorization on every admin/dispatcher mutation; mirror strict role guards on the client so privileged screens and actions are unreachable to unverified or unauthorized roles.
- **Server-Verified Sensitive Flows**: Validate delivery OTPs, approvals, and state overrides server-side whenever online, enforce attempt lockouts (e.g., max 5 attempts), and log tamper-evident audit events with timestamps and operator attribution.

### 1.3 Network & Transport Hardening (MASVS-NETWORK)
- **Strict TLS Network Security Config**: Include `res/xml/network_security_config.xml` with `cleartextTrafficPermitted="false"` and `<trust-anchors><certificates src="system" /></trust-anchors>` so unencrypted HTTP and untrusted user MitM certificates are rejected in production.
- **Header Redaction & Logging Hygiene**: Never log `Authorization`, `apikey`, passwords, or PII. Restrict OkHttp logging to non-sensitive metadata (`BASIC` in debug, `NONE` in release) with explicit header redaction.
- **Deterministic Timeouts & Typed Errors**: Configure bounded connect/read/write timeouts and map every HTTP status (`400`, `401`, `403`, `404`, `409`, `5xx`) into a sealed `ApiResult<T>` domain error — never swallow failures inside silent `runCatching` blocks.

### 1.4 Platform, Component & WebView Security (MASVS-PLATFORM)
- **Eliminate Unnecessary WebViews**: Replace JavaScript-enabled WebViews that render interpolated domain strings (e.g., map widgets) with native Jetpack Compose `Canvas` / vector views to eliminate XSS/JS injection and offline fragility.
- **Strict Component Exports**: Set `android:exported="false"` on all internal services, receivers, and providers; scope `FileProvider` strictly to dedicated app-private subdirectories (`cache-path` / `files-path`).
- **Validated External Intents**: Validate URI schemes (`geo:`, `https:`) and coordinates before launching external apps (such as Google Maps), catching `ActivityNotFoundException` gracefully.

### 1.5 Build Integrity, Supply Chain & MDM Governance (MASVS-CODE & MASVS-RESILIENCE)
- **No Unverified Self-Updating APKs**: Never download APKs over arbitrary HTTP redirects or prompt for `ACTION_MANAGE_UNKNOWN_APP_SOURCES` sideloading. In enterprise environments, distribute signed updates via corporate MDM/EMM channels or Managed Google Play.
- **Managed Configurations (`RestrictionsManager`)**: Declare `res/xml/app_restrictions.xml` and read IT-pushed policies (API endpoint override, organization branding, telemetry cadence, strict offline rules) via `RestrictionsManager` without recompiling APKs per customer.
- **Clean Release Hygiene**: Keep signing keystores and live secrets out of version control forever; declare only non-secret public defaults or placeholder keys in `.env.example`; maintain explicit R8/ProGuard keep rules for serialization DTOs, Room entities, and workers; never disable release lint verification.

---

## 2. Enterprise Architecture & Offline-First Engineering

### 2.1 Layered Clean MVVM + Unidirectional Data Flow (UDF)
- **Presentation (`ui/`)**: Stateless/hoisted Jetpack Compose screens observing immutable `StateFlow<UiState>` via `collectAsStateWithLifecycle()`. Zero direct DAO, Retrofit, or hardware calls in Composables.
- **Domain (`domain/`)**: Pure Kotlin business rules — input validators (regex + normalization), explicit finite state machines (e.g., shipment lifecycle transitions), RBAC checks, and sealed `ApiResult<T>` contracts — 100% JVM unit-testable with zero Android framework dependency.
- **Data (`data/`)**:
  - **Single Source of Truth (Room)**: Reactive `Flow<T>` queries backed by SQLite with explicit schema versioning (avoid silent destructive data wipes in production).
  - **Durable Sync Outbox (`SyncOutboxEntity`)**: Every offline mutation writes atomically to Room and appends an outbox record with retry count, payload, and last error so zero field actions are lost in highway dead zones.
  - **Swappable Remote Boundary (`FleetRemoteDataSource`)**: Abstract all backend RPCs behind a domain interface so switching from FastAPI/Supabase REST to Firebase Firestore + Auth later requires replacing only one concrete adapter with zero UI or domain edits.

### 2.2 Hardware, Lifecycle & Crash Resilience
- **Just-In-Time Contextual Permissions**: Never bombard users with `ACCESS_FINE_LOCATION`, `CAMERA`, or `POST_NOTIFICATIONS` on cold launch before onboarding/consent. Request each permission only when the user initiates the feature, with a clear bilingual rationale and denied-state recovery path.
- **Defensive Runtime Checks**: Always verify `ContextCompat.checkSelfPermission()` before invoking Fused Location or CameraX rather than relying solely on `@SuppressLint("MissingPermission")`.
- **Safe Crash Handling**: Never install a `Thread.setDefaultUncaughtExceptionHandler` that swallows exceptions without delegating to the prior default handler. Log structured diagnostics and delegate cleanly so the OS terminates corrupted processes safely.

---

## 3. Enterprise UX, Accessibility, Ethics & Operational Etiquette

### 3.1 Industrial Ergonomics & Accessibility (WCAG AAA Field Standards)
- **High-Contrast Daylight & Night Modes**: Maintain >= 7:1 contrast on critical field text and status chips; use semantic color coding paired with icons and text labels (never color alone) for color-blind accessibility.
- **Tactile Field Targets**: Enforce >= 48dp minimum touch targets globally and >= 56dp for primary driver cab actions; support dynamic font scaling (`sp`) plus an explicit Large Text field mode.
- **Adaptive Form Factors**: Call `enableEdgeToEdge()`, respect `WindowInsets.safeDrawing` and `WindowInsets.navigationBars`, use `NavigationBar` on compact screens and `NavigationRail` on expanded tablets/foldables, and constrain max content width (`widthIn(max = 640.dp)`).
- **Authentic Bilingual Localization**: Bundle static `.ttf` fonts locally (`res/font/`) for every supported script (e.g., Plus Jakarta Sans + Noto Sans Malayalam + JetBrains Mono for tabular telemetry) so rendering never fails offline.

### 3.2 Data Privacy, Business Ethics & Professional Discipline
- **Data Minimization**: Collect GPS telemetry exclusively during active assigned trips and halt tracking immediately upon delivery confirmation or logout.
- **Honest Mode Signaling**: Never disguise local offline preview data as live production server sync. Clearly badge connection posture (`LIVE API`, `OFFLINE QUEUED`, `LOCAL SANDBOX`) in the UI.
- **No Dead-End Affordances**: Every button, filter, dialog, and setting must execute real logic with deterministic feedback; remove unimplemented stubs completely.
- **Automated Verification Gate**: Every security primitive, domain state machine, validator, and offline sync queue must be covered by fast JVM/Robolectric tests executed before every release build.
