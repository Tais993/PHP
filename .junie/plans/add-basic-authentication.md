---
sessionId: session-261208-094408-1cir
---

# Requirements

### Overview & Goals
Add a minimal email-and-password account creation and login flow to the existing PHP task-board app. Use expiring bearer tokens because the frontend and backend are deployed separately, while keeping existing board behavior unchanged.

### In Scope
- Register accounts and authenticate them with email and password.
- Return the same signed access-token response after registration and login.
- Add login and account-creation screens and links into the existing frontend.
- Keep existing board pages and API endpoints public; do not associate boards with accounts or make board requests use tokens yet.
- Keep account and token issuance provider-neutral so a future GitHub sign-in can resolve to the same account.

### Out of Scope
- GitHub OAuth/button, board ownership or endpoint protection, refresh tokens, password reset, email verification, and multi-user workflows.
- Persisting the token in browser storage: hold it in memory only for this initial learning-focused implementation, so a page reload requires signing in again.

### Acceptance Criteria
- A visitor can create an account and log in using email and password.
- Duplicate email and invalid credentials produce clear, non-sensitive errors; passwords are never stored in plaintext.
- Successful registration/login returns an expiring `Bearer` access token.
- Existing board routes and endpoints continue to work without a token, and the frontend does not attach the token to existing board API requests.

# Technical Design

### Current Implementation
- The backend follows the documented `domain` → `application` → `infrastructure` → `web` boundaries. `BoardController` delegates to application service interfaces; `BoardServiceImpl` uses repository contracts; `BoardRepositoryImpl` maps domain objects to JPA entities.
- No account model or security dependency exists. Flyway migrations currently end at `V9`; `application.properties` sets `/api` as the servlet context path.
- `WebConfig` allows configured frontend origins and currently permits only `Content-Type` headers. `GlobalExceptionHandler` maps application/domain errors to Problem Details.
- Frontend routes are centralized in `frontend/src/main.tsx`; `TopBar` supplies global links. `frontend/src/api/request.ts` centralizes API errors and uses the configurable base URL in `frontend/src/config.ts`.

### Key Decisions
- Use a signed, expiring JWT carried as a bearer token in the auth response. Keep the token in frontend memory only; do not add refresh/persistence or attach it to board requests in this phase.
- Store a normalized, unique email and an adaptive password hash; never persist or return the raw password/hash. Keep account identity separate from provider-specific login so a future GitHub provider can link by provider subject and reuse token issuance.
- Add no authorization filter or route guards: all current endpoints, including board endpoints, remain public. Permit the `Authorization` CORS header as bearer support groundwork, without validating tokens on existing endpoints.

### Data Models / Contracts
- `Account`: stable account ID, normalized email, and encoded password hash; unique email enforced in the database.
- `POST /api/auth/register` and `POST /api/auth/login` accept `{ "email": string, "password": string }`.
- Both successful responses return `{ "account": { "id": number, "email": string }, "accessToken": string, "tokenType": "Bearer", "expiresInSeconds": number }`.
- Return `201` for account creation, `200` for login, `409` for duplicate email, `401` for invalid credentials, and `400` for invalid request data. Use the existing Problem Details convention for errors.

### Proposed Changes
- Add an application authentication service over an `AccountRepository` contract. Keep password hashing and JWT signing behind interfaces/adapters so business decisions remain in application services and signing/configuration remains in the web/security layer.
- Add JPA mapping/repository/mapper and a new versioned migration (`V10`) for accounts; do not alter existing migrations or board schemas.
- Add thin auth controller/request/response DTOs, configured signing key and token expiry, and CORS support for `Authorization`. Keep every endpoint public in this phase; there is no JWT request validation yet.
- Add frontend auth API helpers and an in-memory auth provider; add login/register routes outside the board layout, form links in `TopBar`, validation/error states, and navigation to the existing board after success. Do not modify board request headers.
- Update `README.adoc` with the signing-key configuration and the deliberately limited token behavior. A later GitHub flow should resolve a provider identity to an account and use the same token issuer; it is not implemented now.

### Components & File Structure
- Backend domain: `backend/domain/src/main/java/nl/tijsbeek/entities/Account.java`.
- Backend application: account repository/service contracts and authentication service under `backend/application/src/main/java/nl/tijsbeek/interfaces/` and `services/`.
- Backend infrastructure: account JPA entity, mapper and repositories under `backend/infrastructure/src/main/java/nl/tijsbeek/`; add `backend/infrastructure/src/main/resources/db/migration/V10__create_accounts.sql`.
- Backend web: add auth controller/DTOs and token/password adapters under `backend/web/src/main/java/nl/tijsbeek/`; update `backend/web/build.gradle.kts`, `WebConfig.java`, `application.properties`, and error mappings as required.
- Frontend: add `LoginPage.tsx`, `RegisterPage.tsx`, auth API/provider files under `frontend/src/`; update `frontend/src/main.tsx` and `frontend/src/components/layout/TopBar.tsx`.
- Documentation: update `README.adoc` configuration reference for the signing key and token expiry.

### Architecture Diagram
```mermaid
graph LR
U[Login and register pages] --> C[Auth API client]
C --> W[Auth controller]
W --> A[Authentication service]
A --> R[Account repository]
R --> D[(PostgreSQL)]
A --> T[Token issuer]
T --> C
C --> U
G[Future GitHub provider] -.-> A
B[Existing board routes and APIs] -->|remain public| W
```

# Testing

### Validation Approach
- Follow existing JUnit and MockMvc patterns in `backend/web/src/test` and database integration tests in `backend/infrastructure/src/test`.
- Cover registration/login UI behavior with the existing Cypress setup and pure frontend helpers with the Node test runner.

### Key Scenarios
- Registration persists a normalized email and password hash; duplicate email is rejected.
- Correct credentials issue a token with the expected subject and expiry; incorrect credentials return an authentication error without revealing whether an email exists.
- Existing board endpoints continue to return their current results without an `Authorization` header.
- Login and registration forms show success/error states, and success navigation does not change board access behavior.
- CORS preflight accepts `Authorization` only for configured frontend origins.

### Checks
- Backend: `./gradlew test` and `./gradlew integrationTest` from `backend/` (integration tests require Docker).
- Frontend: `npm test`, `npm run lint`, and `npm run build` from `frontend/`; run the relevant Cypress auth flow alongside the existing browser tests.

# Delivery Steps

###   Step 1: Add account domain and persistence
Accounts can be stored with unique normalized email addresses and encoded passwords.
- Add the framework-independent `Account` model and application repository/service contracts following the existing `Board` patterns.
- Add account JPA mapping, mapper, and repository implementation in `backend/infrastructure`.
- Add `V10__create_accounts.sql` with a case-normalized unique email constraint and password-hash column; keep existing migrations unchanged.
- Add domain/application and database integration coverage for account creation, uniqueness, and stored hashes.

###   Step 2: Implement registration, login, and bearer-token issuance
The backend exposes public registration and login endpoints that return signed, expiring bearer tokens.
- Add `POST /api/auth/register` and `POST /api/auth/login` controller DTOs and application use cases, following `BoardController` delegation and existing Problem Details errors.
- Add adaptive password hashing and a token-issuer adapter; keep signing secrets externalized in `application.properties` and document required configuration in `README.adoc`.
- Permit the `Authorization` header for configured CORS origins, but do not validate tokens, add authorization filters, or change existing board endpoint access.
- Add MockMvc/integration tests for successful registration/login, duplicate accounts, invalid credentials, token claims/expiry, and anonymous board access.

###   Step 3: Add frontend account screens and auth state
Visitors can register or log in in the SPA, while existing board routes remain publicly usable and unchanged.
- Add auth API helpers using `frontend/src/api/request.ts`, plus login/register pages and an in-memory provider for the returned token.
- Register the auth routes in `frontend/src/main.tsx` and add sign-in/account-creation links in `TopBar.tsx`.
- Show validation and API error states, and navigate to the existing board after success; do not persist tokens or attach them to board API requests.
- Add Cypress coverage for success/error flows and run the relevant frontend tests, lint, and build.