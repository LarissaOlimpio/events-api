# AGENTS.md

## Overview

REST API (`events_api`) for managing events, coupons, addresses, users, and authentication. The application follows a
domain-driven package structure with controller, service, specification, and persistence layers; Flyway manages
PostgreSQL schema migrations.

## Tech Stack & Versions

- **Java:** 21 declared in the project (Maven compiler configured with `source/target` 17).
- **Spring Boot:** 4.0.5 (Spring MVC, Spring Data JPA, Spring Security, Bean Validation).
- **Database & Migrations:** PostgreSQL + Flyway (`V<n>__description.sql`).
- **Mapping & Build:** MapStruct 1.6.3 (`componentModel = SPRING`), Maven Wrapper (`mvnw.cmd`).

## Package Structure (`src/main/java/com/manager/events_api/`)

- `domain/event/`: entities (`Event`, `EventStatus`), `EventSpecifications`, DTOs (`EventResponseDTO`,
  `EventDetailsDTO`), mappers, and `EventService`.
- `domain/coupon/`: `Coupon` entity, DTOs, mappers, and `CouponService`.
- `domain/user/`: entities (`User`, `Role`, `PasswordResetToken`), DTOs, `UserService`, and `PasswordResetService`.
- `domain/address/`: `Address` entity, `AddressRequestDTO`, and mapping.
- `domain/organization/`: organizations, public registration, admin review, and time-limited invitations.
- `infra/security/`: stateless JWT configuration, authentication filter, and `SecurityConfig`.
- `infra/exceptions/`: `BusinessException` and `RestExceptionHandler`.
- `src/main/resources/db/migration/`: versioned Flyway SQL migration scripts.
- `src/test/java/`: unit tests (`*ServiceTest`) and integration tests (`JwtAuthenticationIntegrationTest`,
  `RoleAuthorizationTest`).

## Commands (Windows)

- Build: `mvnw.cmd clean package`
- Run: `mvnw.cmd spring-boot:run`
- Test: `mvnw.cmd test`

*Note:* `application.properties` and `.env` are local and untracked. Never read, copy, or expose values from these files
in code, logs, or documentation.

## Technical Conventions & Contracts

- **Routes:** All controllers expose endpoints under `/api/...`.
- **Data Boundary:** Controllers accept and return only DTOs (preferring Java `record` types) and apply `@Valid` to
  request bodies. JPA entities are never exposed directly.
- **Pagination:** Paginated endpoints accept `page` (default `0`) and `size` (default `10`) and return
  `org.springframework.data.domain.Page<T>`.
- **Error Handling:** `RestExceptionHandler` handles `BusinessException` and `AccessDeniedException` by returning the
  corresponding HTTP status with a **plain text** (`String`) body, not a JSON object. `@Valid` validation errors
  currently use Spring's default behavior (no custom handler).
- **Pending Frontend Infrastructure:** The API does **not** yet include CORS configuration, Swagger/OpenAPI
  documentation, or unauthenticated public endpoints for reading events.

## Business & Security Rules

### Authentication & Users

- **Stateless JWT:** Login at `POST /api/auth/login` returns `{ "token": "..." }` (claims: `sub` with email, `role`,
  `iat`, `exp`; default lifetime of 2 hours). No refresh token.
- **Password Recovery:** `POST /api/auth/forgot-password` invalidates pending tokens, generates a secure random token (
  32 URL-safe bytes), persists only its SHA-256 hash (`PasswordResetToken`, 30-minute default expiration), and sends the
  reset link via `EmailSender` (logs the link in dev). `POST /api/auth/reset-password` validates and consumes the token.
- **Roles (`Role`):** `ADMIN`, `ORGANIZER`, `CUSTOMER`.
- **`UserService` Rules:**
    - `POST /api/user` is public, enforces unique email and password ≥ 8 characters (BCrypt hash), and always assigns
      `Role.VIEWER`.
    - `PUT /api/user/me/password` requires an authenticated user, verifies `currentPassword`, and requires `newPassword`
      to differ from the current one (≥ 8 characters).
    - All other `/api/user/**` routes require `ADMIN`. `ADMIN` cannot change their own role via
      `PATCH /api/user/{userId}/role`.

### Events & Coupons

- **Authorization:** Reading (`GET`) events and coupons requires authentication. Creating (`POST`) requires `ADMIN` or
  `ORGANIZER`. Updating (`PUT`) and deleting (`DELETE`) require `ADMIN` or the event's **`owner` (`User`)**.
- **`EventService` Rules:**
    - Rejects events with duplicate title and date.
    - In-person events (`remote = false`) require `address` (`city` and `uf`); remote events (`remote = true`)
      discard/clear the address.
    - Listing (`GET /api/event`) returns only current or upcoming events (`UPCOMING`), supporting optional filters via
      `EventSpecifications` (`title`, `city`, `uf`, `startDate`, `endDate`).
    - Finished events (`EventStatus.FINISHED`) cannot be updated or deleted.
- **`CouponService` Rules:**
    - Requires `discount` between `1` and `100`, `validFrom <= validUntil`, and `validUntil` not in the past.
    - Event and coupon writes require an `APPROVED` organization.

### Organization onboarding

- Public organization requests create `PENDING` organizations; the entity default remains `APPROVED` for legacy and seed data.
- Organization approval, rejection, invitations, and organization administration are available only to `ADMIN`.
- Invitation tokens are single-use, stored as SHA-256 hashes, and use `OffsetDateTime` with the injected `Clock`.
- `/api/admin/organizations/**` responses use DTOs and paginated lists use the project's `PageResponse`.

## AI Agent Rules (Codex)

- Preserve the domain-driven architecture and keep all business logic inside service classes (`*Service`).
- For database schema changes, always create a new Flyway migration (`V<n>__description.sql`); never modify existing
  migrations.
- When adding or modifying endpoints, always review `SecurityConfig` and ownership (`owner`) checks in the service
  layer.
- Update or add corresponding unit/integration tests whenever business or security rules change.
- Do not modify files outside the requested scope.
- If unable to run `mvnw.cmd test`, state it explicitly; never claim tests passed without running them.
- **Response Format:** Be concise — list modified/created files + 1 line summarizing the changes per file.
