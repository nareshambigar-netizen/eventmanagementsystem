# EventSphere project architecture and audit

Audit date: 2026-11-25. This report distinguishes code that exists from flows verified against live services.

## Architecture

- **Frontend:** React 19 + Vite, Axios, lucide-react. `src/App.jsx` owns navigation as a page-state switch rather than using a URL router; the app has student, college-scoped admin, and platform-admin layouts. API calls are grouped in `src/services/api.js`.
- **Backend:** Java 21 + Spring Boot 4.1.1, Spring MVC, Spring Security JWT resource-server, Spring Data JPA/Hibernate, MySQL connector, Razorpay Java SDK, Spring Mail. Main code follows controller/service/repository/entity/DTO packages.
- **Persistence/testing:** MySQL is the configured application database. Tests override datasource settings with an in-memory H2 database and do not require or modify application records.
- **Security:** Stateless JWT authentication, BCrypt password encoding, path-based `ADMIN`/`STUDENT` roles with separate `PLATFORM`/`COLLEGE` admin scope claims, restricted local development CORS origins, and signature checks for configured Razorpay/Meta webhooks. The new startup role migration is implemented but has not run against MySQL because the local server is unreachable.
- **Email:** Emails are written to an encrypted outbox through `EmailDeliveryQueue` in `REQUIRES_NEW`, then a scheduled worker claims queued records and retries delivery. Reset codes are hashed and expire. SMTP values are supplied externally.

## Confirmed capabilities and limits

| Area | What exists | Current evidence / remaining work |
|---|---|---|
| Accounts | Registration, login, JWT roles, profile edit, password reset, Google identity login for existing accounts, and conditional MSG91 phone verification | Spring/H2 tests pass. Password-reset throttling and repeated-code attempt caps are implemented. SMTP, MSG91 and real Google sign-in still need provider credentials. |
| Events | Public discovery, admin/organizer event paths, college approvals, categories, participant proposals | API/UI code exists. Route-level authorizations and event ownership need a dedicated review and browser certification. |
| Registration | Participant registration, group/team fields, ticket/QR-related display, cancellation/check-in endpoints | End-to-end workflow not re-certified against MySQL. Group capacity/payment accounting and cancellation rules need focused tests. |
| Payments | Razorpay order and verification paths, payment history, refund workflows, webhook controller, event-specific UPI ID and backend-generated UPI QR for pending registrations | QR URI and PNG tests pass. Direct UPI transfers cannot be provider-verified in the current app and never mark an EventSphere payment successful. Live Razorpay/MySQL checks remain pending. |
| Notifications | Persistent in-app records, encrypted email outbox, Firebase push and MSG91 Flow SMS dispatch | Provider-unconfigured behavior is tested. Firebase/MSG91 live delivery and reminder scheduling remain pending. |
| AI | Google AI/Gemini service and authenticated assistant screen; explicit ElevenLabs read-aloud endpoint and browser speech fallback | Provider calls have not been verified in this session; ElevenLabs output is user-triggered, rate-limited and text-capped. |
| Video discovery | Authenticated YouTube Data API search in the assistant | Search is user-triggered, cached for 20 minutes and quota-capped; a real API-key request remains unverified. |
| WhatsApp | Verified webhook persistence, consent-aware approved-template send endpoint, and platform-admin communications UI | Meta credentials, approved template, callback URL, and live delivery remain unverified. |
| Media | Cloudinary signed upload API, persisted `media_asset` metadata, profile photo and event image UI | Signature, validation and absent-config tests pass. Real uploads, MySQL verification, deletion/cleanup, video UI and social media use remain pending. |
| Social Hub | Persisted backend (`/api/social/**`) and frontend (`SocialHub.jsx`) implemented: profiles, follow/unfollow, feed, photo/video posts with event tagging, likes, comments, saves, DMs, group chats, and notifications. | H2 integration tests (`SocialHubTests`) and frontend build/lint pass. Live MySQL and browser E2E verification pending. |
| UI | Watermelon theme, landing/discovery/auth/dashboard/admin/profile/notifications/assistant styles; floating assistant entry | The latest build passes. Responsive viewport review and full workflow review remain pending. |

## Issues found in the audited code

- `App.jsx` keeps most navigation in local React state, which limits deep links and browser history. Event share links now open a specific event through `?event=<id>`; broader route/deep-link coverage remains to be designed.
- Seven checked-in zero-byte legacy React files were found: `EventCard.jsx`, `Footer.jsx`, `ProtectedRoute.jsx`, `Dashadmin.jsx`, `EventDetails.jsx`, `MyPayments.jsx`, and `Payments.jsx`. They are not imported by the active UI; current equivalents are inline or elsewhere. They remain untouched pending a deliberate cleanup.
- The frontend `eventAPI.getById()` mapping previously targeted the admin event path; it now uses the public event detail API and supports event-specific discovery links.
- Admin and participant dashboards used `Promise.allSettled` without surfacing partial failures. This was corrected to show errors and retry actions. Notification UI previously marked all rows read locally even when one or more update calls failed; it now updates only accepted rows and surfaces failures.
- Several UI warning states and share handlers were unused. The actual warning list was reviewed and corrected; ESLint now reports zero warnings without suppression.
- Profile and organizer event images now upload through the authenticated Cloudinary API and store HTTPS URLs; asset deletion/cleanup and live provider tests remain outstanding.
- Main configuration accepts `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`; defaults are local development values. MySQL service/listener health was previously confirmed, but app credentials are not available to this session, so authentication/schema compatibility is unverified.
- The app currently uses Hibernate `ddl-auto=update`; retain data, but introduce explicit versioned migrations before production schema upgrades. `spring.jpa.show-sql` and open-in-view settings also need production review.
- `app.jwt.secret` has a development fallback in `application.properties`; production launch must inject a strong secret. Do not rotate secrets casually because existing sessions become invalid.
- SMTP outbox encryption uses the configured `EMAIL_ENCRYPTION_KEY`; its value was not read or printed. Preserve it across restarts and migrations.
- Google Identity Services login, Firebase Admin push delivery/device registration, Cloudinary upload, MSG91 OTP/SMS, YouTube search, ElevenLabs TTS, and WhatsApp integration paths are implemented locally; live provider flows have not all been verified. The complete Social Hub remains unimplemented.
- The backend CORS allowlist is currently for localhost development. Configure the deployed web origin explicitly when deployment is planned; do not replace it with a wildcard.

## Verification performed in this phase

- Spring Boot tests: **15 run, 0 failures, 0 errors** on 2026-11-25. This covered isolated H2 context startup, the outbox rollback regression, reset-attempt persistence, hashed email/IP throttling, Google unconfigured behavior and signed mobile-proof binding, MSG91 normalization/unconfigured behavior, Cloudinary signing and validation, free/paid UPI ID validation, UPI URI encoding/amount, and actual PNG generation. The expected overlong-subject insert produces an H2 warning within the regression test.
- Frontend Vite production build and ESLint pass after adding paid-event UPI fields, payment QR display/download, and pending-registration QR reopening.
- Frontend: **Vite production build succeeded**, 2,142 modules transformed after Firebase, Google Identity Services, and MSG91 signup UI additions.
- Frontend: **ESLint 0 warnings, 0 errors** after fixing the prior 48 warnings.
- No real MySQL login, SMTP delivery, Cloudinary upload, Firebase push delivery, Google sign-in, external provider call, or browser viewport workflow is claimed as verified.

## Production readiness

**Not production-ready yet.** Real MySQL/SMTP/provider credentials and workflows remain unverified; major provider integrations and the Social Hub are unfinished; responsive browser QA and end-to-end payment/event journeys remain pending. See [UPGRADE_PROGRESS.md](UPGRADE_PROGRESS.md) for phase statuses and next work.
