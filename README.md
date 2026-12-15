# 🎟️ Events Management API

A robust RESTful API developed with Spring Boot for managing events, discount coupons, locations, and users. This
project provides a secure and scalable backend solution for event organizers to handle event data, address associations,
and promotional codes, with JWT authentication and role-based access control. It also exposes a **public, read-only
event catalog** that powers the TicketHub web front-end.

> 🚧 **Under Development**  
> This project is currently under development and new features are continuously being added.

## 🛠️ Tech Stack

* **Java 21**: Leveraging the latest LTS features for performance and modern syntax.
* **Spring Boot 4.0.5**: Core framework for building the production-ready REST API.
* **Spring Security**: Stateless authentication and role-based authorization.
* **JWT (java-jwt / Auth0)**: Signed access tokens with configurable expiration.
* **Spring Data JPA**: For seamless ORM (Object-Relational Mapping) and database interaction.
* **PostgreSQL**: A powerful, open-source relational database for persistent data storage.
* **Flyway**: Version control for the database schema, ensuring consistent migrations across environments.
* **MapStruct**: High-performance, type-safe bean mapping between Entities and DTOs.
* **Bean Validation**: Declarative request validation with field-level error reporting.
* **springdoc-openapi**: OpenAPI 3 documentation and Swagger UI (development only, behind a flag).
* **JUnit 5, Mockito & MockMvc**: Automated tests for services, security rules and endpoints.
* **Maven**: Dependency management and build automation.

## ✨ Key Features

* **Authentication & Authorization**:
    * Login and signup endpoints that return a signed JWT together with the authenticated user.
    * `GET /api/auth/me` returns the current user, so a client can restore a session.
    * Stateless sessions: every protected request must send `Authorization: Bearer <token>`.
    * Role-based access control with three roles: `CUSTOMER`, `ORGANIZER` and `ADMIN`.
    * Invalid, expired, tampered or missing tokens are rejected with `401 Unauthorized`.
    * Authenticated users without the required role receive `403 Forbidden`.
    * E-mails are normalized (trimmed and lowercased) and unique regardless of letter case.
* **User Management**:
    * Public signup that always creates a `CUSTOMER` (the role is never accepted from the client).
    * Admin-only user administration, including promoting or demoting users.
    * Password change for the authenticated user and a token-based password reset flow.
* **Event Management**:
    * Create, list, update and delete events with details like title, date, description and category.
    * Every event gets a unique, URL-friendly `slug` generated from its title (never regenerated on update).
    * Support for both remote and in-person events; in-person events have an address with venue name,
      address line, city and UF.
    * Event status (`UPCOMING` or `FINISHED`) is **derived from the event date**, not stored, so it can never
      become stale.
    * Finished events cannot be edited or deleted.
    * Ownership checks: only the `ORGANIZER` who owns an event or coupon (or an `ADMIN`) can change it.
* **Public Event Catalog** (no authentication):
    * Paginated listing with text search, category and city filters and ordering.
    * List of cities with upcoming events, and event details by slug.
    * Responses expose only public data: no owner, no coupons and no remote-event URL.
    * Prices are returned in integer cents (`minPriceCents`).
* **Coupon System**:
    * Link dynamic discount coupons to specific events.
    * Unique code validation and expiration/validity control.
    * Coupon codes are only visible to `ADMIN` and to the `ORGANIZER` who owns the event.
* **Standardized Errors**:
    * Every error is an RFC 7807 `application/problem+json` response with a stable `code`, and validation errors
      include a per-field `errors` map.
* **Demo Data**:
    * Optional, idempotent seeder that persists demo events and users in the database.
* **Reliable Data Migrations**:
    * Managed database evolution through Flyway scripts (V1, V2, V3, etc.), preventing schema inconsistency.

* **Architecture & Patterns**:
    * **Layered, MVC-style architecture**: controllers handle HTTP, services hold the business rules, and
      repositories/entities handle persistence. JSON DTOs play the role of the view.
    * **DTO Pattern**: Separation between database entities and API responses using Request/Response DTOs.
    * **Service Layer**: Business logic decoupled from controllers.
    * **Repository Pattern**: Abstracted data access layer for clean maintenance.
    * **Public read model**: the catalog lives under `/api/public/**`, separate from the management endpoints.
    * **Security Filter Chain**: A custom `JwtAuthenticationFilter` integrated into the Spring Security chain.

## 🌐 Public Catalog API

### Organization onboarding

| Endpoint | Description | Access |
|---|---|---|
| `POST /api/public/organizations/requests` | Submit a company request; always returns `202` | Public |
| `POST /api/auth/invitations/preview` | Preview a valid organization invitation | Public |
| `POST /api/auth/accept-invite` | Accept an invitation and receive an organizer session | Public |
| `GET /api/admin/organizations` | Filter and paginate organizations | `ADMIN` |
| `GET /api/admin/organizations/{id}` | Organization summary, organizers, and latest invitation | `ADMIN` |
| `POST /api/admin/organizations/{id}/approve` | Approve and invite the contact | `ADMIN` |
| `POST /api/admin/organizations/{id}/reject` | Reject and notify the contact | `ADMIN` |
| `POST /api/admin/organizations/{id}/invitations/resend` | Replace the unused invitation | `ADMIN` |
| `GET /api/admin/organizations/{id}/events` | Paginated events for that organization, including finished events | `ADMIN` |

Approving creates an `ORGANIZER` invitation that expires after `app.invitation.expiration-hours` (default `72`). Only the invitation token hash is stored.

These endpoints require no token.

| Endpoint                        | Description                                                |
|---------------------------------|------------------------------------------------------------|
| `GET /api/public/events`        | Paginated list of **upcoming** events                      |
| `GET /api/public/events/cities` | Sorted list of cities that have upcoming events            |
| `GET /api/public/events/{slug}` | Event details by slug (finished events are still returned) |

**Query parameters for `GET /api/public/events`:**

| Parameter  | Description                                                                       |
|------------|-----------------------------------------------------------------------------------|
| `q`        | Case-insensitive text search on the event title or city                           |
| `category` | `MUSIC`, `TECHNOLOGY`, `PARTY` or `FOOD`                                          |
| `city`     | Exact city match, case-insensitive                                                |
| `order`    | `date` (default, ascending), `price_asc` or `price_desc`; ties are broken by `id` |
| `page`     | Zero-based page index (default `0`)                                               |
| `size`     | Page size (default `8`, maximum `50`)                                             |

Invalid `category`, `order` or `size` values return `400`.

**Example response:**

```json
{
  "items": [
    {
      "id": "a8c1d42e-1234-4567-8901-123456789abc",
      "slug": "show-ao-vivo",
      "title": "Show ao vivo",
      "category": "MUSIC",
      "remote": false,
      "city": "São Paulo",
      "venueName": "Casa de Shows",
      "startsAt": "2027-03-15T20:00:00-03:00",
      "minPriceCents": 12500,
      "soldOut": false
    }
  ],
  "page": 0,
  "size": 8,
  "totalElements": 1,
  "totalPages": 1,
  "last": true
}
```

`GET /api/public/events/{slug}` returns the same public fields plus `description`, `status`
(`UPCOMING` or `FINISHED`) and an `address` object (`venueName`, `addressLine`, `city`, `uf`; `null` for remote
events). An unknown slug returns `404`.

> `soldOut` is always `false` until ticket batches are implemented.

## 🔐 Security & Access Rules

| Endpoint                                                              | Access                                                                        |
|-----------------------------------------------------------------------|-------------------------------------------------------------------------------|
| `GET /api/public/**`                                                  | Public                                                                        |
| `POST /api/auth/login`                                                | Public                                                                        |
| `POST /api/auth/register`                                             | Public (always creates a `CUSTOMER` and logs the user in)                     |
| `POST /api/auth/forgot-password`                                      | Public (always returns `202`, even if the email is unknown)                   |
| `POST /api/auth/reset-password`                                       | Public (requires a valid reset token)                                         |
| `POST /api/auth/invitations/preview`, `POST /api/auth/accept-invite`   | Public (valid organization invitation token)                                   |
| `POST /api/public/organizations/requests`                             | Public (registration requests always return 202)                               |
| `/api/admin/organizations/**`                                         | `ADMIN` only                                                                  |
| `GET /api/auth/me`                                                    | Any authenticated user                                                        |
| `POST /api/user` (signup)                                             | Public (always creates a `CUSTOMER`; kept for compatibility)                  |
| `PUT /api/user/me/password`                                           | Any authenticated user                                                        |
| `PUT /api/user/{id}`                                                  | The user themselves or `ADMIN` (email only, no role)                          |
| `GET`, `DELETE` on `/api/user/**`                                     | `ADMIN` only                                                                  |
| `PATCH /api/user/{id}/role`                                           | `ADMIN` only (an admin cannot change their own role)                          |
| `GET /api/event`, `GET /api/event/{id}`                               | Any authenticated user (coupons in the details only for `ADMIN` or the owner) |
| `GET /api/coupon/event/{eventId}`                                     | `ADMIN` or the `ORGANIZER` who owns the event                                 |
| `POST`, `PUT`, `PATCH`, `DELETE` on `/api/event/**`, `/api/coupon/**` | `ORGANIZER` or `ADMIN` (update and delete: owner or `ADMIN`)                  |
| Any other route                                                       | Authenticated                                                                 |

Notes:

- The role is never accepted from the signup request. Every new account starts as `CUSTOMER`, and only an `ADMIN`
  can promote it.
- In non-demo environments the first `ADMIN` account must be created directly in the database; the demo admin is only
  created by the optional seeder (see [Demo data](#demo-data)).
- Roles are loaded from the database on every request, so a role change takes effect immediately, without a new login.
- Protected requests must send `Authorization: Bearer <token>`.
- Missing, invalid, expired or tampered tokens return `401 Unauthorized`.
- Authenticated users without the required role receive `403 Forbidden`.
- Wrong e-mail and wrong password return the same `401` (`INVALID_CREDENTIALS`), so the API does not reveal which
  accounts exist.
- CSRF protection is disabled on purpose: the API is stateless and the token travels in a header, not in a cookie.

## ⚠️ Error Responses

All errors use `application/problem+json` (RFC 7807). The `code` field is stable and meant for clients; `detail` is
a human-readable English message.

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "An account with this email already exists",
  "instance": "/api/auth/register",
  "code": "EMAIL_ALREADY_EXISTS"
}
```

Validation failures (`400`, `code: VALIDATION_ERROR`) add an `errors` object with one message per field:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Request validation failed",
  "instance": "/api/auth/register",
  "code": "VALIDATION_ERROR",
  "errors": {
    "name": "Name must be between 2 and 100 characters",
    "email": "Email must be valid",
    "password": "Password must be between 8 and 72 characters"
  }
}
```

Common codes: `INVALID_CREDENTIALS` (401), `UNAUTHORIZED` (401), `EMAIL_ALREADY_EXISTS` (409) and
`VALIDATION_ERROR` (400). Unexpected errors return a generic `500` without internal details.

### Password reset

The forgot/reset password flow is implemented end to end:

1. `POST /api/auth/forgot-password` with `{ "email": "..." }` always returns `202`. When the account exists, a random
   token is generated, only its SHA-256 hash is stored, and a link is sent:
   `{app.frontend-url}/reset-password?token=<token>`. Tokens expire after `app.password-reset.expiration-minutes`
   (default `30`) and can be used once.
2. `POST /api/auth/reset-password` with `{ "token": "...", "newPassword": "..." }` returns `204`, or `400` for a
   missing, expired or already used token.

Email delivery is not implemented yet: the reset link is only **printed in the console** by the `dev` profile, which
is active by default in `application.properties`. Override it with `SPRING_PROFILES_ACTIVE` in any non-development
environment.

### Configuration

| Property / variable                     | Description                                                                           |
|-----------------------------------------|---------------------------------------------------------------------------------------|
| `JWT_SECRET` (env var)                  | Signing secret, at least 32 characters                                                |
| `api.security.token.expiration-hours`   | Token lifetime in hours (default: `2`)                                                |
| `app.password-reset.expiration-minutes` | Password reset token lifetime in minutes (default: `30`)                              |
| `app.invitation.expiration-hours`       | Organization invitation lifetime in hours (default: `72`)                            |
| `app.frontend-url`                      | Front-end base URL used to build the reset link (default: `http://localhost:5173`)    |
| `app.seed.enabled`                      | Create demo data at startup (default: `true`)                                         |
| `app.openapi.ui-enabled`                | Expose Swagger UI and `/v3/api-docs` (default: `false`; enabled by the `dev` profile) |

Never commit the secret. Set `JWT_SECRET` as an environment variable before running the application.

### Demo data

On startup, `app.seed.enabled` defaults to `true`. When no upcoming events exist, the application creates 24 upcoming
events (varied categories, cities and prices; 3 of them remote) and adds two finished events when no finished events
exist. Because the data is persisted, it stays in the database across restarts, and it is refreshed automatically
if every upcoming event has passed. It also creates these demo users when missing:

| Email                   | Password    | Role      |
|-------------------------|-------------|-----------|
| `admin@example.com`     | `Senha@123` | ADMIN     |
| `organizer@example.com` | `Senha@123` | ORGANIZER |
| `marina@example.com`    | `Senha@123` | ORGANIZER (Acme Eventos) |

The seeder also creates the approved `Acme Eventos` organization and its six upcoming and one finished demo event. Organization requests are submitted at `POST /api/public/organizations/requests`; administrators manage them under `/api/admin/organizations`. Invitation links expire after `app.invitation.expiration-hours` (default `72`). Customers are created through the signup endpoints. Set `app.seed.enabled=false` to turn off seeding, including
after events are created through the application, and never keep the demo users in a real environment.

### API documentation

With `app.openapi.ui-enabled=true` (set by the `dev` profile) the API serves Swagger UI and the OpenAPI document at
`/v3/api-docs`. Both are disabled by default and return `404` when the flag is off.

### Authentication flow

1. Send your credentials to `POST /api/auth/login`:

```json
{
  "email": "user@example.com",
  "password": "your-password"
}
```

2. The API responds with the token, its expiration and the authenticated user:

```json
{
  "token": "eyJhbGciOiJIUzI1NiIs...",
  "expiresAt": "2026-12-11T12:00:00Z",
  "user": {
    "id": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
    "name": "Alex Doe",
    "email": "alex@example.com",
    "role": "CUSTOMER"
  }
}
```

3. Send the token in the `Authorization` header of every protected request:

```
Authorization: Bearer eyJhbGciOiJIUzI1NiIs...
```

`POST /api/auth/register` accepts `{ "name", "email", "password" }` (name 2 to 100 characters, valid e-mail, password
8 to 72 characters), creates a `CUSTOMER` and returns the same body as the login. `GET /api/auth/me` returns
`{ id, name, email, role }` for the token's user.

## Testing and CI

```bash
./mvnw test
```

Unit tests cover the service layer (slug generation, catalog filters and ordering, derived event status with a fixed
clock, password reset, coupons), and `@WebMvcTest` integration tests cover authentication, the error format, the
public catalog and the role rules of every route. A GitHub Actions workflow (`.github/workflows/ci.yml`) runs the
full test suite on every push and pull request.

## AI-assisted development

Parts of this project were developed with the help of the [OpenAI Codex CLI](https://github.com/openai/codex). The
agent's context and working rules live in [`AGENTS.md`](AGENTS.md). AI-generated changes are reviewed as diffs before
being applied and are validated by the automated test suite.

## Planned

- Ticket batches with stock and atomic reservations (never sell more than the available stock).
- Coupon validation by code, with validity and usage limits.
- Organizations: events and coupons owned by an organization instead of a user, with staff invitations.
- Orders, 10-minute reservations and sandbox payments with idempotent webhooks.
- JWT in an `HttpOnly` cookie with a refresh token, and CSRF protection re-enabled.
- Rate limiting on login and signup, and real email delivery.

## 🚀 Getting Started

Follow these steps to run the project locally:

1. **Clone the repository:**

```bash
git clone https://github.com/LarissaOlimpio/events-api.git
```

2. **Configure the Database and Security:**
   Update the `src/main/resources/application.properties` with your PostgreSQL credentials and a JWT secret:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/database_name
spring.datasource.username=your_username
spring.datasource.password=your_password
# JWT secret (use a long, random value with 32+ characters)
api.security.token.secret=${JWT_SECRET:change-me-with-a-long-random-secret}
# Password reset (optional, defaults shown)
app.password-reset.expiration-minutes=30
app.frontend-url=http://localhost:5173
# Demo data (optional, default shown)
app.seed.enabled=true
```

    > ⚠️ Never commit a real secret. In production, provide it through an environment variable (e.g. `JWT_SECRET`).

3. **Build and Install dependencies:**

```bash
mvn clean install
```

4. **Run the application:**

```bash
mvn spring-boot:run
```

5. **Optional: run the web front-end.** The TicketHub web app (React) proxies `/api` to `http://localhost:8080` during
   development, so no CORS configuration is needed locally.

## 🧪 Running Tests

The security layer, the error format and the public catalog are covered by `@WebMvcTest` integration tests that
exercise the real filter chain with `MockMvc`:

```bash
mvn test
```

To run a single test class:

```bash
mvn test -Dtest=JwtAuthenticationIntegrationTest
mvn test -Dtest=RoleAuthorizationTest
```

* **`JwtAuthenticationIntegrationTest`**: valid and invalid login, protected route without token, valid token, expired
  token, tampered token and manually signed token.
* **`RoleAuthorizationTest`**: public routes, `401` without token, and the permission matrix for `CUSTOMER`,
  `ORGANIZER` and `ADMIN` on the user, event and coupon routes.

## 🏗️ Project Structure

```text
src/main/java/com/manager/events_api/
 ├── domain/             # Entities and Business Logic
 │    ├── address/       # Address domain (Entity, Service, Repository)
 │    ├── coupon/        # Coupon domain (Entity, Controller, Service, DTOs)
 │    ├── event/         # Event domain (Entity, Mapper, Controller, Service, public catalog)
 │    └── user/          # User domain (Entity, Role, Controller, Service, Repository)
 ├── infra/
 │    └── security/      # AuthController, TokenService, JwtAuthenticationFilter, SecurityConfig
 ├── resources/
 │    ├── db/migration/  # Flyway SQL migration scripts
 │    └── application.properties

src/test/java/com/manager/events_api/
 └── infra/security/    # JWT and role authorization integration tests
```

Developed with ❤️ by Larissa Olimpio
