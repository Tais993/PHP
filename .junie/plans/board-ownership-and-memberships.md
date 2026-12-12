---
sessionId: session-261209-075132-xif8
---

# Requirements

### Overview & Goals
Provide authenticated board ownership and sharing with three explicit roles: `Viewer`, `Editor`, and `Owner`. Boards may have multiple owners, and each account's role determines which board resources and actions it can access.

### Functional Requirements
- Creating a board assigns the authenticated account the `Owner` role; clients cannot choose or override the creator's role.
- `Viewer` accounts can read board content; `Editor` accounts retain current member write access to board settings, tasks, statuses, and views; `Owner` accounts have Editor access plus board deletion and role management.
- Boards may have multiple Owners. Owners can list collaborators and add registered accounts by email, assign or change roles, and remove collaborators.
- Role changes and removals must not leave a board without an Owner. The server remains authoritative for all role checks.
- Board lists and every board-scoped or child-resource endpoint return only resources the authenticated user may access. Unauthenticated data requests are rejected; inaccessible board resources should not disclose whether they exist.
- Existing owners are migrated to `Owner` and existing members to `Editor`, preserving `Owner` when an account appears in both sets.

### Scope
- **In scope:** the existing ownership/access implementation, migration to role-bearing access records, role-based authorization, owner-managed membership API and settings UI, and tests.
- **Out of scope:** pending invites, ownership transfer, unrelated authentication redesign.

# Technical Design

### Current Implementation
- Bearer authentication, board ownership, and member access are already implemented. Owners can delete boards; current members retain write access to board settings, tasks, statuses, and views.
- Membership is not yet a role-bearing model: `BoardMembership` currently contains board/account identity only, and the role-management API and UI are not implemented.
- `frontend/src/BoardSettingsPage.tsx` currently edits board metadata and renders status settings. `frontend/src/providers/BoardsProvider.tsx` uses the authenticated request flow for board list/create/update, and `frontend/src/components/types/BoardData.ts` does not expose the current user's role.

### Key Decisions
- Use one canonical role-bearing board/account access relation, replacing the separate owner and unroled member records; persist role values as stable strings and allow multiple Owner rows.
- Preserve existing member permissions as `Editor`. Enforce read, edit, and owner-only operations in application services; frontend visibility is a usability aid, not an authorization boundary.
- Resolve added accounts through the existing normalized-email account lookup. Backfill existing owners as `Owner` and members as `Editor`, with Owner taking precedence for duplicate identities.

### Proposed Changes
- Migrate ownership and membership to role-bearing access records; update access policies, resource services, and owner-only deletion/role-management checks.
- Expose authenticated member list/add/update/remove operations under `/boards/{boardId}/members`, with safe DTOs, role values, and final-Owner protection.
- Expose the current user's board role to the frontend, then add a collaborators section to board settings using the existing authenticated `request` flow. Show the roster to board users and mutation controls only to Owners; rely on server authorization for enforcement.

### Architecture Diagram
```mermaid
graph LR
UI -->|Bearer token| Security --> Controllers
Controllers -->|accountId| ApplicationServices
ApplicationServices --> AccessPolicy
AccessPolicy --> MembershipRepository
ApplicationServices --> BoardAndChildRepositories
```

# Testing

### Validation Approach
- Add backend unit and integration coverage for role persistence, migration/backfill, access policy boundaries, and owner-managed member endpoints.
- Add frontend tests for role-aware roster rendering, owner controls, add/change/remove flows, and API error states; run the documented frontend tests, lint, and build.
- Verify with integration tests that authorization and final-Owner protections remain server-enforced regardless of frontend visibility.

### Key Scenarios
- Viewer can read board resources but cannot mutate them; Editor retains current member write access but cannot delete the board or manage roles.
- Multiple Owners can manage the same roster. A board's final Owner cannot be removed or demoted.
- Owners can add registered accounts by email, assign each role, change roles, and remove collaborators; unknown accounts and duplicate memberships return safe errors.
- Non-Owners can view the roster but do not see role mutation controls; forged requests are still rejected by the server.
- Existing owners and members are backfilled to Owner and Editor respectively, including duplicate owner/member identities.

# Delivery Steps

###   Step 1: Persist board ownership and memberships
Boards and member associations are persisted, with existing boards safely backfilled to the operator-selected owner.
- Extend `backend/domain/.../Board.java` with owner identity and add a domain membership representation.
- Extend the application repository contracts and infrastructure mappings/repositories (`BoardJPA`, `BoardMapper`, `BoardJpaRepository`, and corresponding membership persistence) to save and query ownership and memberships.
- Add a versioned migration after `V10__create_accounts.sql` that creates membership storage, adds the board-owner foreign key, backfills boards to the selected existing account, and fails safely if that account cannot be resolved.
- Add repository and migration integration coverage for ownership, membership uniqueness, and backfill behavior.

###   Step 2: Authenticate requests and enforce board access
All board-scoped API operations require a valid session and enforce owner/member access in application use cases.
- Add web security dependencies and a `SecurityFilterChain` that validates existing HS256 JWTs against `app.auth.signing-key`, permits the existing auth endpoints, and protects application data routes.
- Update board, task, status, and view application service contracts and implementations to accept the authenticated account ID and use a shared access policy before reads or writes.
- Set ownership from the authenticated account on board creation and restrict board listing to owned/member boards; scope global task lists and nested task/status/view routes as well.
- Keep inaccessible resource IDs indistinguishable from missing resources, and test unauthenticated, owner, non-member, and member access using existing backend JUnit/MockMvc patterns.

###   Step 3: Add owner-managed membership API
Owners can inspect a board roster and add or remove existing registered accounts through a protected API.
- Add membership request/response DTOs and board-member routes under `BoardController` or a dedicated membership controller, following existing web DTO/controller conventions.
- Resolve and normalize submitted emails through `AccountRepository`; reject unknown accounts and prevent duplicate or owner-self memberships.
- Require board ownership for roster management mutations and verify that members cannot add/remove accounts.
- Add integration tests for successful add/remove, invalid account, duplicate membership, and non-owner denial.

###   Step 4: Connect frontend requests to authenticated sessions
Frontend data calls send the current bearer token and unauthenticated users are routed to the existing authentication flow.
- Update `frontend/src/api/request.ts` or a shared authenticated request wrapper to attach the token from `AuthContext` without bypassing existing problem-detail/error handling.
- Wire authentication through request call sites in `BoardsProvider`, `BoardViewsProvider`, `TasksProvider`, `BoardStatusSettings`, and `useTaskDetails` so every board-scoped call uses the session identity.
- Gate protected board routes and handle expired/unauthenticated responses consistently; ensure the board list refreshes to the account-scoped API result.
- Add frontend tests for bearer headers, login/session behavior, and inaccessible board responses; run the existing frontend test, lint, and build checks.

### Step 5: Add role and membership management to board settings
Board users can inspect collaborators, while Owners can add registered accounts, assign or change Viewer/Editor/Owner roles, and remove collaborators. Backend role-aware endpoints and the current user's role metadata are prerequisites; the UI must not duplicate or weaken server authorization.
- Confirm the API contract from the preceding backend work: list members, add by email with a role, update a role, and remove a member under `/boards/{boardId}/members`. Confirm that responses include only safe account details and that board data exposes the current user's role (or an equivalent reliable permission field).
- Add frontend types for `BoardRole` (`VIEWER`, `EDITOR`, `OWNER`) and a board-member response; keep API DTOs separate from display-only state where that matches existing conventions.
- Add a focused collaborators/settings component and connect it to the authenticated `request` flow. Keep its roster and mutation state local to the board settings experience unless existing provider conventions require shared state.
- Update `frontend/src/BoardSettingsPage.tsx` to render the roster for board users and show add, role-change, and remove controls only for Owners. Provide an email field and role selector when adding a member, plus a clear display of each collaborator's role.
- Handle loading, retry, empty roster, duplicate/unknown email, pending mutations, successful refresh, and authorization/network errors using existing Mantine and request error patterns. Keep server errors visible and preserve the roster if a mutation fails.
- Allow multiple Owners in the UI. Do not rely on disabling a final-Owner action in the frontend as a safety guarantee; explain server rejections and refresh the roster after role changes or removals.
- Add component tests for roster states and Viewer/Editor/Owner visibility, and browser coverage for Owner add/change/remove flows and non-Owner read-only roster behavior. Verify that role controls are absent for non-Owners while backend integration tests cover forged requests and final-Owner protection.
- Run the relevant frontend tests, `npm run lint`, and `npm run build` after implementation.