# EventSphere upgrade progress

## Blue / white / yellow theme and backend-paged events — 2026-11-29

- **IMPLEMENTED** — Unified active frontend surfaces around white, blue `#0D99FF`, and yellow `#FFD438`, including the splash, auth, navigation, home page, and role dashboards. Neutral charcoal and gray remain for readable text and borders.
- **IMPLEMENTED** — Added public backend `GET /api/events/page?page=&size=` and `GET /api/events/search?keyword=&page=&size=`. Pages are ordered by event date, restricted to approved/upcoming events, and capped at 30 rows per request. The original `GET /api/events` remains compatible.
- **IMPLEMENTED** — Student/discovery views load 9 events at a time, fetch subsequent pages as the list approaches the viewport, support paged server-side event-name search, cancel stale search requests, and defer event image downloads with native `loading="lazy"` / async decoding. A manual load-more control is rendered when IntersectionObserver is unavailable.
- **IMPLEMENTED** — Frontend API base URL now reads `VITE_API_BASE_URL` with the existing local default. Backend CORS origins now read `APP_CORS_ALLOWED_ORIGINS`; the existing localhost origins remain the default. Added `frontend/.env.example`.
- **TESTED** — `frontend`: `npm run lint` passes without warnings; `npm run build` passes TypeScript and Vite production bundling. Backend: offline Maven 3.9.16 test suite passes **37 tests, 0 failures, 0 errors, 0 skipped** on JDK 21/H2, including the real H2 page/search repository calls plus page bounds and sorting.
- **LIMITATION** — Live MySQL, real authenticated dashboards, and production-origin CORS still require the configured backend/database and deployed frontend origin. This change does not certify provider integrations or full product completion.

## Splash-to-dashboard React flow — 2026-11-29

- **IMPLEMENTED** — Added an animated “RADHE-RADHE” entry screen with a Radha-inspired inline SVG illustration, interactive table lamp, pointer drag/click activation, warm glow, and opening transition.
- **IMPLEMENTED** — Splash now leads into the existing API-connected authentication page, retaining account registration, college lookup, phone OTP, password recovery, and reset flows.
- **IMPLEMENTED** — Added Student/Admin sign-in selection. The selected choice is checked against the backend login response before any session is stored or dashboard is shown; pending admin applications are not promoted by the frontend.
- **IMPLEMENTED** — Added student and admin dashboard components with skeleton loading, responsive cards, API-driven event and registration summaries, event search, and useful empty/error states. Data is loaded from existing Spring endpoints; no fake event listings are used.
- **IMPLEMENTED** — Added rightward student and leftward admin auth exit transitions, followed by a dashboard entrance transition. Dashboard choice is derived from the server-returned role and admin scope.
- **TESTED** — `frontend`: `npm run build` passed (TypeScript and Vite production build); `npm run lint` passed; `git diff --check` passed.
- **PENDING** — Live authenticated browser journeys and visual checks at desktop/tablet/mobile sizes need the Spring API and database running with a valid participant and approved admin account. These were not available for this UI-only implementation step.
- **LIMITATION** — Existing registration and event action screens outside this staged splash/dashboard flow remain as they were; this work does not claim all EventSphere product requirements are complete.

## Fresh authentication page from user sketch — 2026-11-29

- **IMPLEMENTED** — Replaced the empty `frontend/src/pages/AuthPage.tsx` with a responsive EventSphere sign-in/create-account/recovery page inspired by the supplied sketch. The UI now has a campus welcome panel, student vs college-admin-application choice, accessible labels/states, responsive layouts, and reduced-motion support.
- **BACKEND-CONNECTED** — College choices load from `GET /api/colleges`; registration sends the selected `collegeId`, department, optional year, and `accountType` expected by the current registration DTO. A college admin choice clearly stays pending review and does not grant admin role.
- **BACKEND-CONNECTED** — Sign-in uses `POST /api/users/login`; forgot/reset password use the current endpoints. Mobile verification is shown only when `GET /api/otp/mobile/status` says OTP is required, and then uses the current send/verify routes and signed proof.
- **TESTED** — Frontend ESLint (`oxlint`) and production TypeScript/Vite build pass.
- **NOT LIVE-VERIFIED** — The MySQL endpoint was unavailable in the preceding session; runtime college suggestions and the auth journey require the Spring backend connected to MySQL. This change does not declare the rest of the application redesigned or verified.

## Continuation — 2026-11-26 (Startup backfill, notification null-safety & Social Hub)

- **STARTUP NULL BACKFILL** — `LegacyRoleMigration` now idempotently backfills `NULL` values to `0` for `users.whatsapp_opt_in`, `users.reset_attempt_count`, `email_delivery.attempts`, and `media_asset.bytes` at application startup (safely ignoring missing columns in minimal test schemas). Verified by `UserWhatsappOptInCompatibilityTests.startupMigrationBackfillsNullWhatsappOptIn` and `LegacyRoleMigrationTests`.
- **NOTIFICATION RELIABILITY** — Made `Notification.event` nullable (`nullable = true`) and `NotificationService.convertToResponse` null-safe so non-event alerts (social/announcements) serialize without NPE. Added bulk `PUT /api/notifications/read-all` endpoint and wired `Notifications.jsx` to use it.
- **SOCIAL HUB IMPLEMENTED** — Built persisted Social Hub backend (`UserFollow`, `SocialPost`, `SocialPostLike`, `SocialPostComment`, `SocialSavedPost`, `SocialConversation`, `SocialConversationMember`, `SocialMessage`, `SocialService`, `SocialController` under `/api/social/**`) with object-level membership/ownership authorization, pagination, event tagging, and notifications. Added `SocialHub.jsx` UI (`Feed`, `Saved`, `People`, `Messages`) wired into `App.jsx` and `services/api.js`.
- **LIVE MYSQL STATUS** — TCP connection to `127.0.0.1:3306` remains closed/unreachable from the sandboxed environment; backend tests run against isolated H2.

## Urgent database compatibility repair — 2026-11-26

- **ROOT CAUSE CONFIRMED** — `User` maps `@Table(name = "users")`; primitive field `whatsappOptIn` maps `@Column(name = "whatsapp_opt_in")`. Legacy NULL in that column cannot hydrate into Java `boolean`.
- **IMPLEMENTED** — `User.whatsappOptIn` now explicitly defaults to `false` in Java and maps non-null with a MySQL `TINYINT(1) NOT NULL DEFAULT 0` definition. This protects new inserts; it does not substitute for migrating old data.
- **MIGRATION PROVIDED, NOT RUN** — `event-management-system/db/manual/20261126_user_boolean_null_backfill.sql` updates only NULL consent values to 0, then enforces NOT NULL/default 0. Existing true/false values and user/password records are untouched. No Flyway/Liquibase system is present; run the documented SQL manually after backing up and selecting the configured schema.
- **RELATED PRIMITIVE AUDIT** — `User.resetAttemptCount` (`users.reset_attempt_count`), `EmailDelivery.attempts` (`email_delivery.attempts`), and `MediaAsset.bytes` (`media_asset.bytes`) are primitive numeric fields with non-null JPA mappings. The migration backfills NULL to zero and enforces defaults only when those optional columns exist. Boxed `Boolean` fields in `College`, `EventCategory`, `Event`, and `Registration` can represent NULL and have null-aware/default behavior; they do not produce this primitive hydration exception.
- **TESTED** — Added four H2 regression cases: existing false consent, existing true consent, a simulated legacy NULL backfilled to false followed by successful login, and new user creation without a consent value. Full backend compile and suite: **32 tests, 0 failures, 0 errors, 0 skipped** (`mvn -o test`, using installed Maven 3.9.16 and JDK 21 directly because the Windows `java` PATH shim stalls).
- **LOGIN PRESERVATION** — Regression cases authenticate with the pre-migration password hash after load/backfill; they do not alter accounts or passwords.
- **LIVE MYSQL BLOCKED** — The configured MySQL endpoint did not accept TCP on its configured port. Live schema/record counts could not be inspected, migration was not executed, backend could not be restarted against MySQL, and live login/dashboard/registration endpoints were not verified. Do not claim live database verification until MySQL is running and this migration has been applied.
- **FRONTEND** — Existing profile and API model use the `whatsappOptIn` boolean property; no API contract change was required for this repair. ESLint and Vite production build both pass after the change.

Updated 2026-11-25. A successful build is not evidence of a working external provider.

## Current continuation: two-role migration and payment verification — IMPLEMENTED LOCALLY / LIVE DATABASE BLOCKED

- **IMPLEMENTED** — The active account role is now `ADMIN` or `STUDENT`. A separate admin scope records `PLATFORM`, `COLLEGE`, or `NONE`; application review status is stored separately.
- **IMPLEMENTED** — An idempotent startup migration maps legacy `PARTICIPANT` and `ORGANIZER` accounts to `STUDENT`, legacy college admins to scoped `ADMIN`, existing platform admins to `PLATFORM`, and pending college-admin requests to student accounts with a pending application. It retains rejected application state and blocked-account status and does not delete user, organizer, event, registration, or payment rows.
- **IMPLEMENTED** — Public admin applications register as usable `STUDENT` accounts; platform admins may approve them into college-scoped `ADMIN` without a database edit. College admins are limited to their scoped event approval endpoints; global user, payment, and platform-admin routes require platform scope. Legacy organizer write endpoints are disabled; proposals use the review workflow.
- **TESTED** — H2 migration test verifies legacy role mappings, rejected/blocked account states, and row preservation. JWT scope test, YouTube parsing/key/limit tests, ElevenLabs bounds/config tests, Razorpay signature tests, and existing context/provider tests pass. Full backend suite: 25 tests, 0 failures/errors, using H2. Frontend lint and production build pass.
- **PENDING** — Full backend suite and frontend lint after the role refactor; browser verification of student and each admin scope; application-context test against configured MySQL.
- **EXTERNALLY BLOCKED** — `localhost:3306` did not accept a TCP connection, so the migration has not been applied to the user's database and no live database data/schema was changed. Service inspection was denied by Windows Service Control Manager permissions. Existing users must sign in again after migration so JWTs get their new scope claims.
- **PENDING** — Razorpay sandbox API/order verification, webhook delivery and payment reconciliation. Offline HMAC verification is covered; no paid or live transaction has been triggered.
- **IMPLEMENTED** — ElevenLabs text-to-speech is available as an explicit “Read aloud” action in the assistant. The API key remains server-side, voice IDs are allowlisted by format, text is capped at 800 characters, and requests are rate-limited to 12 per user/IP per hour. Browser speech synthesis is the no-provider fallback; browser speech recognition supplies voice input where supported.
- **TESTED LOCALLY** — ElevenLabs configuration, URL input validation, and text bounds have tests which make no provider requests. Real voice output remains unverified and requires `ELEVENLABS_API_KEY` plus `ELEVENLABS_VOICE_ID`; clicking Read aloud may use provider quota.
- **IMPLEMENTED** — YouTube Data API video search is available in the authenticated assistant. The API key stays server-side, search text is bounded, results are sanitized, requests are user-triggered, results are cached for 20 minutes, each user/IP is limited to 30 requests per hour, and provider misses have a 70-request/day global quota cap.
- **TESTED LOCALLY** — YouTube result parsing, invalid queries and missing-key handling are tested without consuming API quota. A real search requires `YOUTUBE_API_KEY` and was not sent during verification.

## Current phase: event-specific UPI configuration and payment QR — TESTED locally

- **IMPLEMENTED** — Paid event creation/proposals now require a syntactically valid event-specific UPI ID; free events save no UPI ID. Both frontend forms show the field only for paid events, and the backend independently validates it.
- **IMPLEMENTED** — `event.upi_id` is a nullable column managed by the existing Hibernate `ddl-auto=update` setting. Existing event records are retained; historical paid events remain null until an authorized owner/admin edits them. Live MySQL schema update has not been run in this session.
- **IMPLEMENTED** — Authenticated `GET /api/participant/payments/registrations/{registrationId}/upi-qr` requires the logged-in participant to own a still-pending paid registration. The server reads the event VPA and fee from persisted records and returns an encoded UPI URI plus a genuine ZXing PNG QR.
- **IMPLEMENTED** — Discovery shows the QR after paid registration and the participant registration list can reopen/download it for a pending reservation.
- **TESTED** — Backend tests cover free events without a VPA, valid paid-event VPAs, rejection of missing/malformed VPAs, URI query encoding/amount/currency, and that the generated output decodes as a 360×360 PNG. Full backend suite: 15 tests, 0 failures, 0 errors, using isolated H2. Frontend Vite build and ESLint both pass.
- **SECURITY DECISION** — QR generation and direct UPI transfers do not change payment or registration status. The UI discloses that direct transfer cannot be verified. Only the existing Razorpay signature/capture verification path can automatically confirm registration; Razorpay remains unchanged.
- **EXTERNALLY BLOCKED** — Real VPA ownership validation, live MySQL migration, bank/UPI settlement verification, and live Razorpay payment flow are not verified. No direct UPI bank/acquirer confirmation source exists in the current integrations.
- **STATUS UPDATED** — Two-role conversion and legacy migration are implemented locally; see the continuation section above for the live database blocker and remaining authorization/UI checks.

## Current phase: project audit and quality fixes — TESTED

- **TESTED** — At the end of the previous audit phase, backend suite: 11 tests, 0 failures, 0 errors, using isolated H2. The latest expanded suite is recorded above under the UPI phase. Existing MySQL data was not touched.
- **TESTED** — Frontend production build succeeds with Vite.
- **TESTED** — ESLint now reports 0 warnings and 0 errors (48 prior warnings reviewed and fixed without suppressions).
- **IMPLEMENTED** — Admin and participant dashboards report partial API failures and offer retries; event discovery reports and retries fetch errors.
- **IMPLEMENTED** — Notification failures are visible, and local read state changes only after the backend accepts the request.
- **IMPLEMENTED** — Event sharing includes an event-specific URL; opening that URL loads discovery and the selected event.
- **IMPLEMENTED** — Profile load hook dependencies are correct; profile photo fallback survives profile refresh and edit cancellation.
- **IMPLEMENTED** — Cloudinary signed upload API supports image/video uploads with MIME and file-signature validation, 10 MB image / 100 MB video size limits, bounded HTTP timeouts, authenticated callers, and persisted asset metadata (`media_asset`).
- **IMPLEMENTED** — Profile photo and organizer/student event image controls now upload through the backend and save the Cloudinary HTTPS URL rather than storing a base64 data URL.
- **TESTED** — Cloudinary signature format, unsupported file rejection, and explicit missing-credentials handling have focused tests; Spring context maps the new asset entity in isolated H2.
- **IMPLEMENTED** — Cloudinary files: `CloudinaryMediaService`, `MediaController`, `MediaAsset`, `MediaAssetRepository`, `MediaAssetResponse`, `CloudinaryMediaServiceTests`, `mediaAPI`, profile-photo upload, organizer event-image upload, and student/college-admin proposal image upload.
- **IMPLEMENTED** — Cloudinary endpoint: authenticated `POST /api/media/upload` accepts multipart `file`; `media_asset` stores provider IDs, secure URL, resource type, format, size, owner, and timestamp. Hibernate’s existing update strategy creates the new table without deleting current records; live MySQL schema compatibility remains unverified.
- **IMPLEMENTED** — Existing email outbox uses an independent transaction, encrypts queued bodies, claims due work, retries failed deliveries, and records terminal failures.
- **IMPLEMENTED** — Reset codes are hashed and expire; reset requests require configured SMTP credentials and queue the email before returning success.
- **IMPLEMENTED** — Password reset requests are throttled by email and IP; repeated invalid codes are counted and capped. Request buckets are process-local, so production multi-instance deployments still need a shared rate-limit store.
- **TESTED** — Focused H2 tests confirm reset-attempt persistence, process-local throttling, and application context startup with Firebase unconfigured.
- **IMPLEMENTED** — Firebase push registration stores account-owned device tokens, sends notification records after transaction commit, removes unregistered device tokens, and exposes authenticated register/unregister/status APIs. The frontend includes a browser opt-in and Firebase messaging worker.
- **IMPLEMENTED** — Firebase secrets are backend-only; browser Firebase web config/VAPID values are public client settings. A `.env.example` documents those values without credentials.
- **EXTERNALLY BLOCKED** — Firebase end-to-end delivery needs the project's web app/VAPID settings plus a protected service-account JSON path or ADC credentials. No real device token or provider delivery was available to verify.
- **IMPLEMENTED** — Google sign-in uses Google Identity Services and a backend Nimbus/JWK verifier that validates signature, issuer, expiration, and configured client audience; verified Gmail/Workspace identities may sign in only to an existing approved EventSphere account. The frontend sends the credential to the backend, which returns the existing EventSphere JWT and role.
- **TESTED** — With no Google client configured, the login service returns 503 without starting external calls; signed phone-verification JWTs are checked for signature, expiry, and matching phone. No Google ID token or client configuration was available for provider-backed verification.
- **EXTERNALLY BLOCKED** — Google sign-in's real login journey needs the same Web Client ID in backend `GOOGLE_CLIENT_ID` and frontend `VITE_GOOGLE_CLIENT_ID`, plus configured allowed origins in Google Cloud. New accounts must complete EventSphere registration first so required mobile/college fields are captured.
- **IMPLEMENTED** — MSG91's official SendOTP/Verify OTP endpoints now back signup mobile verification. The proof returned to the browser is an EventSphere-signed, expiring JWT bound to the verified phone; backend registration rejects missing/mismatched proofs whenever OTP is configured. OTP requests are rate-limited by phone/IP.
- **IMPLEMENTED** — Important persisted notification events also attempt MSG91 Flow SMS using a configured approved template; delivery failures do not roll back in-app/email notifications.
- **TESTED** — Focused tests cover Indian mobile normalization, disabled-provider behavior, signed phone proof binding, and the existing H2 suite. Live sends remain unverified.
- **EXTERNALLY BLOCKED** — MSG91 delivery requires `MSG91_AUTH_KEY`, `MSG91_OTP_TEMPLATE_ID`, and `MSG91_SMS_TEMPLATE_ID` with approved provider templates and sufficient account balance/permissions.
- **EXTERNALLY BLOCKED** — Real SMTP delivery and real MySQL authentication cannot be verified in this session. The app process needs the actual `MAIL_USERNAME`, `MAIL_PASSWORD`, `DB_USERNAME`, and `DB_PASSWORD` values. Values have not been read or printed.
- **EXTERNALLY BLOCKED** — Browser viewport review was previously attempted but localhost was unreachable from the browser/shell test environment.

## Architecture audit

- **IMPLEMENTED** — Existing application remains a React 19/Vite frontend and Spring Boot 4.1.1/Java 21 backend, using MySQL/JPA, JWT bearer authentication, Razorpay SDK, Spring Mail, and an isolated H2 test database.
- **IMPLEMENTED** — Reviewed frontend screens, API service mapping, CSS/theme, backend controllers/services/repositories/entities/DTOs, security configuration, integration configuration, and existing tests. The nine files named by the audit request were checked before edits.
- **IMPLEMENTED** — `PROJECT_AUDIT.md` records the architecture, confirmed behavior, incomplete work, risks, and test boundaries.
- **IN PROGRESS** — Audit the remaining endpoint authorization, transaction boundaries, schema constraints, API pagination, and provider failure handling as each feature phase is implemented.

## Current product capabilities (not all end-to-end re-certified)

- **IMPLEMENTED** — Account registration/login, JWT roles, profile editing, participant event discovery, favorites, event registration/group fields, notifications, admin event/refund/registration screens, Razorpay integration paths, and Gemini assistant code exist in the project.
- **IMPLEMENTED** — Password recovery backend and three-step frontend exist; real email delivery has not been verified.
- **IMPLEMENTED** — Email outbox administration and manual retry endpoint/UI exist; Gmail delivery has not been verified.
- **IN PROGRESS** — Event-link sharing, registration/payment flows, refunds, admin workflows, and assistant UI need real authenticated browser journeys to certify.
- **IN PROGRESS** — Profile and event image fields now store Cloudinary HTTPS asset URLs. Ownership-aware asset deletion, orphan cleanup, and live upload certification remain pending.

## Provider and product phases

| Phase | Status | Evidence / blocker |
|---|---|---|
| Cloudinary image/video upload | IMPLEMENTED | Signed API, validation, persisted `media_asset` metadata, profile photo and event image upload UI exist. Live upload, MySQL schema compatibility, and Cloudinary asset cleanup are pending. |
| Firebase push notifications | IMPLEMENTED | Admin SDK sender, device-token persistence/ownership, post-commit notification dispatch, authenticated APIs and browser opt-in exist. H2 context passes; live provider delivery awaits Firebase project credentials and a browser token. |
| Google OAuth 2.0 login | IMPLEMENTED | Google Identity Services button plus backend Google JWK/audience/issuer/expiry verification and existing-account JWT login are wired. Focused no-credentials test passes; live sign-in awaits client configuration and authorized origins. |
| MSG91 SMS and OTP | IMPLEMENTED | Send/verify OTP, phone-bound signed signup proof, rate limiting, registration enforcement when configured, and notification Flow SMS are wired. Focused local tests; provider delivery awaits auth key and approved OTP/SMS template IDs. |
| YouTube Data API | IMPLEMENTED LOCALLY / PROVIDER UNVERIFIED | Authenticated, cached, rate-limited search and assistant UI are wired; API-key live search was not sent. |
| ElevenLabs voice assistant | IMPLEMENTED LOCALLY / PROVIDER UNVERIFIED | Authenticated, rate-limited TTS endpoint and explicit assistant playback are wired; browser fallback is free. Provider test intentionally not run to avoid consuming credits. |
| WhatsApp outbound/incoming | IMPLEMENTED LOCALLY / PROVIDER UNVERIFIED | Signed incoming webhook parsing and delivery-status persistence, consent-based approved-template sends, platform-admin endpoints, and admin communications UI are wired. Meta delivery still needs credentials, an approved template, and a configured callback URL. |
| Social Hub | NOT STARTED | No complete persisted feed/follows/posts/comments/messaging feature set found. |
| Watermelon UI redesign | IN PROGRESS | Theme and several screens are styled; complete route-by-route browser QA at desktop/tablet/mobile remains pending. |
| Event/payment lifecycle | IN PROGRESS | Code paths exist; real payment/refund checks and critical user/admin journeys remain pending. |

## External verification

- **EXTERNALLY BLOCKED** — SMTP provider: backend must be launched with working `MAIL_USERNAME` and `MAIL_PASSWORD` (Gmail requires an App Password); then request a reset email and confirm a `SENT` record in the outbox/admin view.
- **EXTERNALLY BLOCKED** — MySQL: `localhost:3306` timed out during this continuation. App authentication and database schema compatibility remain unverified, and no migration ran against the actual database. H2 context tests do not prove MySQL connectivity.
- **EXTERNALLY BLOCKED** — Cloudinary live upload requires `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and `CLOUDINARY_API_SECRET` in the backend process. No secret values are included in this file.
- **EXTERNALLY BLOCKED** — Firebase, Google OAuth, MSG91, YouTube, ElevenLabs, WhatsApp, Gemini, and Razorpay live calls require provider credentials and, for webhook/OAuth flows, provider-side app setup. No secret values are included in this file.
- **EXTERNALLY BLOCKED** — Responsive browser review requires the frontend/backend running and the local browser able to reach their ports.

## Next steps

1. **IN PROGRESS** — Continue audit findings and add focused regression tests for reset-code limits, email delivery lifecycle, registration transactions, and authorization.
2. **IN PROGRESS** — Run the Cloudinary upload with real credentials, validate its returned asset/DB record in MySQL, and implement ownership-aware deletion/cleanup before marking uploads fully production-ready.
3. **EXTERNALLY BLOCKED** — Complete live Firebase token registration and message delivery after Firebase web config/VAPID and backend service-account credentials are configured; then proceed to Google OAuth.
4. **IN PROGRESS** — ElevenLabs, YouTube, and WhatsApp are implemented locally but await deliberate provider-credential verification. WhatsApp sends are limited to opted-in accounts and approved templates.
5. **NOT STARTED** — Implement persisted Social Hub and direct/group messaging with object-level authorization.
6. **IN PROGRESS** — Continue Watermelon theme, accessibility and responsive verification without replacing API-backed screens with mock data.
7. **IN PROGRESS** — Re-run backend tests, frontend build/lint, and complete browser/provider workflows as their dependencies become available.

## WhatsApp communications continuation — locally implemented

- **IMPLEMENTED** — Incoming WhatsApp webhook message/status payloads are signature-verified, parsed, and persisted idempotently so provider retries do not duplicate records.
- **IMPLEMENTED** — Platform admins can view recent inbound/outbound records and request an approved event-template send to a participant who has explicitly opted in and has a valid mobile number. The send endpoint is rate-limited and provider credentials/template configuration remain server-side.
- **IMPLEMENTED** — Participant profile includes a WhatsApp consent control; the default remains opted out. The admin recipient selector filters out users without both consent and a mobile number.
- **TESTED** — WhatsApp webhook Spring integration tests: 3 passed, 0 failures, 0 errors, using isolated H2. No Meta send was triggered.
- **TESTED** — Frontend ESLint and Vite production build pass after wiring the communications UI. `git diff --check` passes.
- **UNVERIFIED** — A fresh full-suite Maven run could not be confirmed: the wrapper process remained silent/hung in this environment and was stopped. The earlier full backend suite passed before WhatsApp additions; the WhatsApp-specific 3-test suite passed separately.
- **EXTERNALLY BLOCKED** — Real Meta delivery requires a WhatsApp Cloud API access token, phone number ID, approved template name, Graph API version, and reachable webhook URL/verification secret. No provider request was made to avoid accidental external messaging or spend.
# Firebase push configuration
# Backend: set FIREBASE_PROJECT_ID and either FIREBASE_CREDENTIALS_PATH to a protected service-account JSON file,
# or GOOGLE_APPLICATION_CREDENTIALS for Application Default Credentials. Never commit the service-account file.
# Frontend: copy event-management-frontend/.env.example to .env.local and set the Firebase Web App values
# and Cloud Messaging Web Push certificate key (VAPID) from the Firebase console.
# Google Identity Services login
# Set GOOGLE_CLIENT_ID on the backend and the same OAuth Web Client ID as VITE_GOOGLE_CLIENT_ID on the frontend.
# Add your local/deployed web origin to the Google OAuth client. Existing EventSphere accounts sign in by verified email;
# new accounts continue through registration first so the required mobile/college information is captured.
