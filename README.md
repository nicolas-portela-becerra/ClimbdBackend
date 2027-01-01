# Climbd Backend

Backend API for a climbing-focused application designed to help climbing gyms create and manage boulders on their spray walls.

The project is being developed as a personal project and portfolio piece, with a focus on backend architecture, API design, authentication, authorization, image handling and maintainable Java/Spring development.

## Features

### Authentication & Authorization

* User registration and login
* JWT-based authentication
* Access and refresh tokens
* Refresh token revocation
* Logout from a single session or all sessions
* Account deletion (created boulders and stored competition rankings are kept)
* Google OAuth authentication **(TODO)**
* Apple OAuth authentication **(TODO)**
* Role-based access control: global roles (`ADMIN`, `USER`) plus per-gym roles (`OWNER`, `SETTER`)
* Protected gym and boulder operations

### Gym Management

* Create and manage climbing gyms (name, description, location, time zone, logo)
* Manage gym staff: admins assign owners, owners add or remove setters by email
* Retrieve gyms with pagination
* Role and ownership-based authorization

### Spray Wall Images

* Upload spray wall images
* Image metadata management
* Full image retrieval
* Thumbnail retrieval
* File size validation
* Support for common image formats

### Boulder Management

* Create boulders associated with a gym
* Define holds directly when creating a boulder
* Retrieve boulders by gym
* Retrieve boulders by wall image
* Retrieve detailed boulder information
* Update boulders
* Delete boulders
* Creator, gym staff and administrator authorization (staff can moderate user boulders)
* Grades are on the Fontainebleau scale (`3` … `9A`); other labels are rejected
* Once someone else has logged a boulder, its creator can't move its holds any more (staff and admins can)

### Logbook

* Log a top of any boulder, any number of times, with the moment it happened and the attempts
* Edit and delete your own tops
* Your whole logbook across every gym, plus your flashes (first ascent in one attempt)
* Private: every user only ever sees their own ascents
* Tops of boulders deleted later stay in the logbook, flagged and read-only

### API Protection

* Rate limiting with Bucket4j
* Request validation
* Protected endpoints using Bearer authentication
* Centralized API contract using OpenAPI

---

## Tech Stack

| Technology                  | Purpose                                   |
| --------------------------- | ----------------------------------------- |
| Java 21                     | Programming language                      |
| Spring Boot                 | Application framework                     |
| Spring Security             | Authentication and authorization          |
| Spring Data JPA / Hibernate | Persistence                               |
| PostgreSQL                  | Relational database                       |
| Redis                       | Application data / infrastructure support |
| Flyway                      | Database migrations                       |
| JJWT                        | JWT handling                              |
| Bucket4j                    | Rate limiting                             |
| Resend                      | Transactional email                       |
| MapStruct                   | DTO/entity mapping                        |
| Lombok                      | Boilerplate reduction                     |
| OpenAPI                     | API contract and documentation            |
| OpenAPI Generator           | API interface/model generation            |
| Docker                      | Containerized deployment                  |

The project is built as a multi-module Maven project.

---

## Architecture

The backend is organized into separate modules to keep the domain, application logic, infrastructure and delivery mechanisms isolated from each other.

```text
code/
├── api-client/
├── api/
├── application/
├── auth/
├── domain/
├── infrastructure/
│   ├── database/
│   └── email/
└── boot/
```

---

## API

The API is defined using an OpenAPI 3.1.

The specification acts as the contract between the API definition and the generated Spring interfaces/models.

The current API is organized around the following resources:

```text
/api/auth
/api/gyms
/api/wall-images
/api/boulders
```

### Authentication

```text
POST /api/auth/register
POST /api/auth/activate
POST /api/auth/resend-activation
POST /api/auth/login
POST /api/auth/logout
POST /api/auth/logout-all
POST /api/auth/refresh
POST /api/auth/oauth/google
POST /api/auth/oauth/apple
```

### Gyms

```text
GET  /api/gyms
POST /api/gyms

GET    /api/gyms/{gymId}
PUT    /api/gyms/{gymId}
DELETE /api/gyms/{gymId}

GET    /api/gyms/{gymId}/staff
POST   /api/gyms/{gymId}/staff
DELETE /api/gyms/{gymId}/staff/{userId}
```

### Users

```text
GET  /api/users/me
PUT  /api/users/me/default-gym
GET  /api/users/deactivated
POST /api/users/activate-users
POST /api/users/forgot-password
POST /api/users/reset-password
```

### Wall Images

```text
GET  /api/gyms/{gymId}/wall-images
POST /api/gyms/{gymId}/wall-images

GET /api/wall-images/{wallImageId}
GET /api/wall-images/{wallImageId}/data
GET /api/wall-images/{wallImageId}/thumbnail
```

### Boulders

```text
GET  /api/gyms/{gymId}/boulders
POST /api/gyms/{gymId}/boulders

GET    /api/wall-images/{wallImageId}/boulders

GET    /api/boulders/{boulderId}
PUT    /api/boulders/{boulderId}
DELETE /api/boulders/{boulderId}
```

### Logbook

```text
POST   /api/boulders/{boulderId}/ascents

PUT    /api/ascents/{ascentId}
DELETE /api/ascents/{ascentId}

GET    /api/users/me/ascents
GET    /api/users/me/ascents/flashes
```

The complete API contract can be found in [`code/openapi.yml`](./code/openapi.yml).

## Roles & permissions

There are two kinds of role:

* **Global role** (`user.role`): `ADMIN` or `USER`. Admins can do everything.
* **Gym role** (`gym_staff` table): `OWNER` or `SETTER`, separately for each gym. One user can own one gym and set in another. `OWNER` can do everything `SETTER` can.

| Action | Who |
|---|---|
| Create or delete a gym, assign or remove owners, activate users | `ADMIN` |
| Edit gym settings (name, description, location, time zone, logo), add or remove setters | `ADMIN`, gym `OWNER` |
| Upload, edit or delete walls; create or edit competitions, their boulders and the ranking | `ADMIN`, gym `OWNER`, gym `SETTER` |
| Edit or delete a regular boulder | its creator, or `ADMIN`/`OWNER`/`SETTER` of its gym |
| Move the holds of a boulder someone else has logged | `ADMIN`, gym `OWNER`, gym `SETTER` (not the creator) |
| Edit an ascent | its owner |
| Delete an ascent | its owner, `ADMIN` |
| Create a regular boulder, view gyms, walls and boulders, take part in competitions, log tops and see their own logbook | any user |

Gym roles are **not** stored in the JWT. They are checked against the database on every request, so a removed setter loses access straight away.

### Using roles in the frontend

`POST /api/auth/login` and `/refresh` return `gymRoles` next to `user`, and `GET /api/users/me` returns the same data on demand:

```json
{
  "user": { "id": 3, "role": "USER", "...": "..." },
  "gymRoles": [{ "gymId": 1, "gymName": "Gym1", "role": "SETTER" }]
}
```

Suggested helpers:

```ts
const isAdmin = user.role === 'ADMIN';
const gymRole = (gymId) => gymRoles.find(r => r.gymId === gymId)?.role;
const canManageGym = (gymId) => isAdmin || gymRole(gymId) === 'OWNER';   // settings, logo, staff
const canSet = (gymId) => canManageGym(gymId) || gymRole(gymId) === 'SETTER'; // walls, competitions, moderation
const canEditBoulder = (b) => canSet(b.gymId) || b.creatorId === user.id;
```

Hiding controls only improves the UI. The backend still enforces every rule and returns `403` otherwise.

---

## Running locally

Clone the repository:

```bash
git clone https://github.com/nicolas-portela-becerra/ClimbdBackend.git
cd ClimbdBackend
```

Move into the Maven project:

```bash
cd code
```

Build the project:

```bash
mvn clean install
```

Run the application:

```bash
mvn spring-boot:run boot
```

The API will be available at:

```text
http://localhost:8080
```

---

## Dates & time zones

A moment means the same thing whatever zone the client, the JVM, the database session or the host is in.

* **Moments are absolute instants.** In Java they are `java.time.Instant`; in PostgreSQL they are `TIMESTAMPTZ`. There is no zone to compare, so no zone conversion logic exists in the services.
* **Requests** carry RFC 3339 date-times with an offset or `Z` (e.g. `2026-11-20T19:00:00+01:00`). A value without an offset is rejected with a `400`.
* **Responses** are always in UTC (`...Z`). Clients render the instant in whatever zone they want.
* **Only the gym has a time zone** (`gym.time_zone`, an IANA region id such as `Europe/Madrid`, never a fixed offset). It answers "what local time / which calendar day is it at the gym", so clients build competition times from it.
* **"Now" comes from one injected `Clock`** (`TimeConfig`). Use cases are the only place that stamp `createdDate` / `updatedDate`; controllers and mappers never call `now()`. Tests replace the clock with `Clock.fixed(...)`.
* Nothing depends on `TimeZone.setDefault`. The Docker image still starts the JVM with `-Duser.timezone=UTC` so logs are deterministic, and Hibernate binds with `jdbc.time_zone: UTC`.

---

## Database Migrations

Database migrations are managed with Flyway.

Migration files are located under:

```text
code/boot/src/main/resources/db/migration
```

Hibernate is configured with:

```text
ddl-auto: validate
```

This means the application validates the database schema against the entity model rather than automatically modifying the schema.

---

## Project Goals

The main goal of this project is to build a realistic backend for a climbing application while exploring backend engineering practices that are useful beyond a simple CRUD application.

Some of the areas explored by the project include:

* Modular application architecture
* Domain-oriented separation
* REST API design
* Authentication and authorization
* JWT access and refresh tokens
* OAuth authentication
* Role and resource ownership
* API-first development with OpenAPI
* DTO mapping
* Database migrations
* Rate limiting
* Image upload and processing
* Pagination
* Containerization
* Automated API generation

---

## Project Status

This project is actively being developed.

The backend is being built incrementally, with particular attention being given to the architecture and implementation of image processing and boulder creation workflows.

Some parts of the application may therefore change as the project evolves.

---

## License

This project is licensed under the MIT License.

See the [LICENSE](./LICENSE) file for details.

---

## Author

**Nicolas Portela Becerra**

GitHub: [@nicolas-portela-becerra](https://github.com/nicolas-portela-becerra)
