---
sessionId: session-261212-202709-1ktm
---

# Requirements

### Overview & Goals
Replace the current binary board owner/member distinction with three persisted roles: `Viewer`, `Editor`, and `Owner`. Support multiple owners per board and make access/management behavior consistent across the API and frontend.

### Current Implementation Already Done
- Bearer authentication is enforced in `backend/web/.../SecurityConfig.java`.
- `board.owner_account_id` and `board_member` persistence, accessible-board queries, and owner-only board deletion already exist.
- Existing members can read and modify board settings, tasks, statuses, and views; `BoardAccessIntegrationTest` verifies this baseline.
- There is no role-bearing membership management API or UI; `BoardMembership` currently contains only board/account IDs.

### Functional Requirements
- `Viewer`: may read boards and their child resources; cannot mutate them.
- `Editor`: retains existing member write access to board content/settings, tasks, statuses, and views; cannot delete the board or manage roles.
- `Owner`: has Editor permissions plus board deletion and membership/role management; multiple accounts may hold this role simultaneously.
- New boards grant the creating account `Owner`.
- Migrate known existing owners to `Owner` and existing members to `Editor`, preserving `Owner` when an account appears in both sets. Boards without an identifiable owner/member remain inaccessible as they are today.
- Do not allow role changes or removals to leave a board without any Owner.
- Provide a board-settings experience to view collaborators and let Owners add, change, and remove roles.

### Scope
Keep the existing authentication approach and layered architecture. Do not redesign account authentication or unrelated board/task functionality.

# Technical Design

### Current Implementation
Authorization currently flows through `BoardAccessPolicy` into `BoardRepository`; `BoardJpaRepository` treats `owner_account_id` or any `board_member` row as access. Domain and persistence already have `BoardMembership`, `BoardMembershipRepository`, `BoardMembershipJPA`, `BoardMembershipRepositoryImpl`, and `BoardMembershipMapper`, but none carries a role. Service mutation methods commonly use `requireAccess`, while reads use accessible repository queries. The frontend places board-level editing in `BoardSettingsPage.tsx` and uses `BoardsProvider`/`AuthContext` for authenticated API requests.

### Key Decisions
- Use one canonical role-bearing access relation for all accounts, replacing both the singular owner column and unroled member table. This avoids duplicate authorization sources and directly supports multiple Owners.
- Preserve the existing member capability set as `Editor`; require Owner only for board deletion and role-management mutations. Apply read/editor/owner policy checks in application services rather than relying on frontend-only restrictions.
- Keep role values as a constrained backend enum and persist them as stable strings. The migration will be additive/versioned; do not rewrite `V11__add_board_ownership_and_memberships.sql`.

### Data Models / Contracts
- Add a domain role enum with `VIEWER`, `EDITOR`, and `OWNER`; extend `BoardMembership` to include the role.
- Replace the old ownership/member persistence with a unified access table keyed by `(board_id, account_id)` and a non-null role. Backfill owners first, then members as Editors without downgrading an existing Owner; remove the old owner/member columns/tables after successful backfill.
- Evolve the repository contract to query role-bearing access and support role assignment/removal. Create the initial Owner entry as part of board creation.
- Add member management endpoints under `/boards/{boardId}/members`: list members, add an account by email and role, update a role, and remove a member. Owners alone may change membership; board users may view the roster. Prevent deleting/demoting the final Owner.

### Proposed Changes
Update `BoardAccessPolicy` and the board/task/status/view application services to distinguish read access from Editor and Owner operations, preserving not-found behavior for unrelated accounts. Add an application service for membership management and expose it through a web controller with request/response DTOs. Add a collaborator/role settings component to `BoardSettingsPage.tsx`, backed by `BoardsProvider` and the existing authenticated `request` flow. Use `AccountRepository.findByEmail` for the add-member flow.

### File Structure
- Backend domain: `BoardMembership.java`; add the board role enum.
- Backend application: `BoardAccessPolicy.java`, `BoardServiceImpl.java`, `BoardStatusServiceImpl.java`, `TaskServiceImpl.java`, `BoardViewServiceImpl.java`, `BoardMembershipRepository.java`; add membership-management service and tests.
- Backend infrastructure: `BoardJpaRepository.java`, `BoardMembershipJPA.java`, `BoardMembershipJpaRepository.java`, `BoardMembershipRepositoryImpl.java`, `BoardMembershipMapper.java`, `BoardJPA.java`; add a new Flyway migration after `V11`.
- Backend web: add membership controller and DTOs; update board/member integration tests, especially `BoardAccessIntegrationTest`.
- Frontend: add role/member types and a collaborator settings component; update `BoardSettingsPage.tsx`, `BoardsProvider.tsx`, and corresponding tests.

# Testing

### Validation Approach
- Add migration/infrastructure coverage verifying owner/member backfill, duplicate owner-member precedence, role persistence, and legacy unassigned-board isolation.
- Extend backend integration tests to verify Viewer read-only access, Editor's preserved existing mutation rights, Owner-only deletion and role management, and multiple Owners.
- Cover last-Owner protection and unauthorized/unknown-account membership requests.
- Add frontend tests for role display, Owner-only management controls, role changes/removal, and API error states; run the documented frontend lint/build and relevant backend tests.

# Delivery Steps

###   Step 1: Migrate board ownership and membership to role-bearing access
The database and persistence model represent every board participant with one explicit role.
- Add the `BoardRole` domain enum and extend `BoardMembership` and `BoardMembershipRepository` to carry and update roles.
- Update `BoardMembershipJPA`, its mapper/adapters, and `BoardJpaRepository` to use a unified access relation.
- Add a new Flyway migration after `V11` that backfills owners as `OWNER`, members as `EDITOR`, preserves `OWNER` on duplicate identities, then removes the old ownership/member storage.
- Ensure board creation persists the creator as an `OWNER`; verify migration and persistence behavior with focused tests.

###   Step 2: Enforce role-based read and write policies
Read, edit, and owner-only operations are enforced in the application layer across board resources.
- Evolve `BoardAccessPolicy` to distinguish readable, editable, and owner-only access while retaining current not-found behavior for outsiders.
- Update `BoardServiceImpl`, `TaskServiceImpl`, `BoardStatusServiceImpl`, and `BoardViewServiceImpl` so Viewer mutations are rejected and Editor retains current member write capabilities.
- Keep board deletion restricted to Owners and add unit/integration cases for all role boundaries, including multiple Owners.

###   Step 3: Add owner-managed membership endpoints
Owners can inspect and manage board roles through authenticated board-member APIs.
- Add an application membership-management service using the role-bearing repository and `AccountRepository.findByEmail`.
- Add web request/response DTOs and `/boards/{boardId}/members` endpoints to list, add, update, and remove participants.
- Restrict membership mutations to Owners, support assigning additional Owners, and prevent removing or demoting the final Owner.
- Extend `BoardAccessIntegrationTest` for endpoint authorization, account lookup failures, duplicate membership, and final-Owner protection.

###   Step 4: Add role management to board settings
Board settings display collaborators and expose role controls only to Owners.
- Add frontend role/member types and a collaborator settings component using existing Mantine and authenticated request patterns.
- Integrate collaborator loading and management actions through `BoardsProvider` and `BoardSettingsPage.tsx`.
- Cover roster display, role assignment/change/removal, Viewer read-only UI, loading/error states, then run relevant frontend tests, lint, and build.