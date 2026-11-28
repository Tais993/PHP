# Project guidance for coding agents

## Working in this repository

- PHP means Personal Home Page. This is a task and Kanban board application, not a PHP-language project. See `README.adoc` for setup and architecture and `frontend/README.md` for frontend details.
- Before changing code, read nearby files and follow the conventions of the relevant module and feature. Existing styles vary, so match the surrounding code rather than applying one global formatting style or copying isolated inconsistencies.
- Keep changes focused. Reuse existing abstractions and naming patterns, and avoid unrelated reformatting or refactoring. Preserve existing user changes.
- When behavior changes, add or update meaningful tests at the appropriate level and run the relevant checks. Report checks that could not be run.

## Backend

- The Gradle project is in `backend/` and uses Java 27. Keep the existing layer boundaries: `domain` contains framework-independent entities and invariants; `application` contains services and repository contracts; `infrastructure` implements persistence, mapping and Flyway migrations; `web` handles HTTP, DTOs and error responses. Shared test utilities live in `test-fixtures`.
- Follow nearby Java code: four-space indentation, `nl.tijsbeek` packages, constructor injection, and the existing interfaces, implementations, DTO conversions and exception handling. Put business rules in the appropriate domain or application layer rather than in controllers or JPA entities.
- For schema changes, add a new versioned migration in `backend/infrastructure/src/main/resources/db/migration/` and update related mappings and tests. Do not rewrite an already applied migration.
- Use the Gradle wrapper from `backend/`: `./gradlew test` for unit tests and `./gradlew integrationTest` for integration tests (`gradlew.bat` on Windows). Integration tests use PostgreSQL Testcontainers and require Docker. `./gradlew check` includes both. Follow existing JUnit tests and shared fixtures.

## Frontend

- The frontend in `frontend/` uses React, TypeScript, Vite and Mantine. Follow nearby components and hooks for naming, exports, props, imports, formatting and accessibility; generally the TypeScript source uses four-space indentation, single quotes and semicolons.
- Keep shared state and asynchronous operations consistent with the existing contexts, providers and hooks. Use `src/api/request.ts` and `src/config.ts` for API requests and configuration, following existing error handling. Reuse Mantine components and established UI patterns.
- From `frontend/`, use `npm test` for unit tests, `npm run lint` for linting and `npm run build` for type checking and the production build. Existing browser tests are in `cypress/e2e/`; consult their configuration and fixtures when changing end-to-end flows. Node.js 24 is documented for development.

## Cross-layer changes

- When changing an API, check its request and response DTOs, validation, error handling, frontend types and consumers, and relevant tests together. Keep documentation and configuration examples current when their behavior changes.
