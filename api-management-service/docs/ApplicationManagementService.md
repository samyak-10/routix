# 1. Introduction

## 1.1 Overview & Architecture Boundaries

![Routix Project Overview](docs/diagrams/01-routix-project-overview.png)

**Routix** is a multi-tenant API management platform split into three microservices so configuration writes, live request proxying, and observability never block each other.

| Service | Plane | Primary Responsibility |
| :--- | :--- | :--- |
| **API Management Service (AMS)** | Control Plane | Organizations, management users (auth & RBAC), API routes, allowed HTTP methods, header rules, configuration versioning, audit logging, and Kafka event publishing. |
| **Smart Gateway Service (SGS)** | Data Plane | Consumes `routix.route-configuration.changed`, caches active routes, enforces header rules and rate limits, and proxies live client traffic. |
| **Analytics Service** | Observability Plane | Consumes platform events to compute traffic metrics, latency stats, and dashboards. |

**Core boundary:** AMS never receives, proxies, or forwards live client API traffic.

## 1.2 Problem Statement & Motivation

In a multi-tenant setup where organizations expose multiple APIs, managing routes without a dedicated control plane creates four problems:

1. **No single source of truth:** Route definitions and rules scatter across config files.
2. **Error-prone updates:** Changing destinations, methods, or header rules requires manual edits instead of validated APIs.
3. **No history or audit trail:** Without snapshots and audit records, you cannot see past route states or who made a change.
4. **No change distribution:** Downstream services have no reliable stream to react when a route changes.

**Motivation:** Centralizing configuration writes and governance in AMS keeps management operations off the hot path of live API requests served by SGS.

## 1.3 Project Objectives & Scope

| Area | AMS Responsibility |
| :--- | :--- |
| **Organizations** | Create, retrieve, update, and manage organization status (`ACTIVE` / `INACTIVE`). |
| **Management Users** | User lifecycle, role assignment, and (target) authentication/RBAC. |
| **API Routes** | Create, retrieve, update, and activate/deactivate routes per organization. |
| **Allowed Methods** | Maintain permitted HTTP methods (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`) per route. |
| **Header Rules** | Create, retrieve, update, and delete route-scoped `REQUEST` / `RESPONSE` header rules (`SET` / `REMOVE`). |
| **Versioning** | Persist immutable sequential JSON configuration snapshots per route. |
| **Audit Logs** | Record and expose organization-scoped control-plane audit trails. |
| **Events** | Publish `RouteConfigurationChangedEvent` to `routix.route-configuration.changed` after DB commit. |
| **Persistence** | Store all control-plane state in MySQL 8 (`routix_ams`). |

**Out of scope for AMS:** Runtime request routing, reverse proxying, header enforcement, rate limiting (owned by **SGS**), and traffic analytics/dashboards (owned by **Analytics Service**).

## 1.4 High-Level Architecture of AMS

![Routix AMS High-Level Architecture](docs/diagrams/04-ams-high-level-architecture.png)

AMS uses a layered [Spring Boot](https://docs.spring.io/spring-boot/reference/) architecture. Requests enter through REST controllers, execute business logic in services, and persist via [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/) into `routix_ams`.

### Request & Event Flow
1. A management client sends an HTTP request with a DTO payload to a REST controller.
2. The controller validates the input (`@Valid`) and calls the service layer.
3. The service runs business rules and writes entities to MySQL through JPA repositories.
4. On route-configuration changes, the service saves a `RouteConfigurationVersion` snapshot and a `ControlPlaneAuditRecord` inside the same transaction.
5. **After commit**, `RouteConfigurationEventPublisher` serializes `RouteConfigurationChangedEvent` (`organizationId`, `routeId`, `configurationVersion`, `changeType`, `occurredAt`) and publishes it to `routix.route-configuration.changed` on [Apache Kafka](https://kafka.apache.org/documentation/) with key `organizationId:routeId`.
6. The controller returns the response DTO.

## 1.5 Technology Stack

![Routix AMS Technology Stack](docs/diagrams/05-ams-technology-stack.png)

| Category | Technology | Role |
| :--- | :--- | :--- |
| **Language** | Java 25 | Core backend language (`<java.version>25</java.version>`). |
| **Framework** | Spring Boot 4.2.1 | Bootstrap, auto-configuration, and embedded server (`spring-boot-starter-parent:4.2.1`). |
| **Web / REST** | `spring-boot-starter-webmvc` | REST endpoints and HTTP mapping. |
| **Validation** | `spring-boot-starter-validation` | Jakarta Bean Validation for request DTOs. |
| **Observability** | `spring-boot-starter-actuator` | Health and operational endpoints. |
| **Persistence** | `spring-boot-starter-data-jpa` & Hibernate | Repository abstractions and ORM mapping (`open-in-view=false`). |
| **Database** | MySQL 8 + `mysql-connector-j` | Relational store for `routix_ams` (`${DB_PASSWORD}`). |
| **Migrations** | `spring-boot-starter-flyway` & `flyway-mysql` | Versioned SQL schema migrations. |
| **JSON** | Jackson (`tools.jackson.databind.ObjectMapper`) | Snapshot and Kafka event serialization. |
| **Messaging** | `spring-boot-starter-kafka` | Asynchronous change-event broker (`localhost:9092`). |
| **Boilerplate** | Lombok | Annotation-processed getters, setters, and no-arg constructors. |
| **Build Tool** | Maven Wrapper (`mvnw`) | Dependency management and reproducible builds. |
| **Containerization** | Docker Desktop | Runs the local Kafka broker in development. |
| **Tooling** | IntelliJ IDEA, Git, GitHub | Development and source control. |

## 1.6 Project Structure & Code Organization

Base package: `com.routix.apimanagement`

```text
api-management-service/
├── src/
│   ├── main/
│   │   ├── java/com/routix/apimanagement/
│   │   │   ├── controller/     # REST endpoints
│   │   │   ├── service/        # Business logic & transactions
│   │   │   ├── repository/     # Spring Data JPA interfaces
│   │   │   ├── entity/         # JPA domain models & enums
│   │   │   ├── dto/
│   │   │   │   ├── request/    # Incoming API payloads
│   │   │   │   └── response/   # Outgoing API payloads
│   │   │   ├── event/          # RouteConfigurationChangedEvent record
│   │   │   ├── publisher/      # RouteConfigurationEventPublisher (Kafka)
│   │   │   ├── exception/      # Custom exceptions & GlobalExceptionHandler
│   │   │   └── ApiManagementApplication.java
│   │   └── resources/
│   │       ├── db/migration/   # Immutable Flyway SQL scripts (V1__*.sql, V2__*.sql)
│   │       └── application.properties
│   └── test/                   # Unit & integration tests
├── pom.xml
└── mvnw / mvnw.cmd

```

# 2. Database and Persistence Layer

Part 2 documents how **API Management Service (AMS)** stores and manages control-plane data in **MySQL 8** (`routix_ams`) using [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/), [Hibernate ORM](https://hibernate.org/orm/documentation/), and [Flyway](https://documentation.red-gate.com/flyway). Only one diagram is included—the ERD at [2.2 Entity Relationship Model](#22-entity-relationship-model)—because the remaining subsections are clearer as exact schema tables and flow steps.

## Contents
- [2.1 Database Design Overview](#21-database-design-overview)
- [2.2 Entity Relationship Model](#22-entity-relationship-model)
- [2.3 Database Tables and Exact Schema](#23-database-tables-and-exact-schema)
- [2.4 JPA Entities and ORM Mapping](#24-jpa-entities-and-orm-mapping)
- [2.5 Repository Layer](#25-repository-layer)
- [2.6 Flyway Database Migrations](#26-flyway-database-migrations)
- [2.7 Transaction Management and Persistence Flow](#27-transaction-management-and-persistence-flow)

## 2.1 Database Design Overview

AMS uses `routix_ams` (`jdbc:mysql://localhost:3306/routix_ams`) as a relational control-plane database with foreign-key integrity, tenant ownership on `organization_id`, immutable JSON configuration snapshots, and audit logging. It does not store live API traffic handled by **SGS** or analytics aggregates owned by **Analytics Service**.

## 2.2 Entity Relationship Model

![Routix AMS Database Entity Relationship Diagram](docs/diagrams/08-ams-database-erd.png)

| Relationship | Cardinality / Rule |
| :--- | :--- |
| `organizations(id)` → `management_users(organization_id)` | One-to-many; nullable FK allows `PLATFORM_ADMIN` users. |
| `roles(id)` → `management_users(role_id)` | One-to-many required role assignment. |
| `organizations(id)` → `api_routes(organization_id)` | One-to-many tenant ownership. |
| `api_routes(id)` → `route_allowed_methods(route_pk)` | One-to-many permitted HTTP methods (composite PK). |
| `api_routes(id)` → `route_header_rules(route_pk)` | One-to-many route-scoped header rules. |
| `api_routes(id)` → `route_configuration_versions(route_id)` | One-to-many immutable JSON snapshots (`UNIQUE(route_id, version_number)`). |
| `organizations(id)` → `route_configuration_versions(organization_id)` | One-to-many tenant link on snapshots. |
| `organizations(id)` → `control_plane_audit_records(organization_id)` | One-to-many; nullable FK for global actions. |

## 2.3 Database Tables and Exact Schema

### `organizations`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `name` | `VARCHAR(150)` | `NOT NULL` |
| `slug` | `VARCHAR(100)` | `NOT NULL`, `UNIQUE (uk_organizations_slug)` |
| `status` | `VARCHAR(20)` | `NOT NULL`, `DEFAULT 'ACTIVE'` |
| `created_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` |

### `roles`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `name` | `VARCHAR(50)` | `NOT NULL`, `UNIQUE (uk_roles_name)` |

### `management_users`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `organization_id` | `BIGINT` | `NULL`, `FK → organizations(id)` (`fk_management_users_organization`) |
| `role_id` | `BIGINT` | `NOT NULL`, `FK → roles(id)` (`fk_management_users_role`) |
| `username` | `VARCHAR(100)` | `NOT NULL`, `UNIQUE (uk_management_users_username)` |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` |
| `enabled` | `BOOLEAN` | `NOT NULL`, `DEFAULT TRUE` |
| `created_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` |

### `api_routes`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `organization_id` | `BIGINT` | `NOT NULL`, `FK → organizations(id)` (`fk_api_routes_organization`) |
| `route_id` | `VARCHAR(100)` | `NOT NULL`, `UNIQUE (organization_id, route_id)` (`uk_api_routes_org_route`) |
| `name` | `VARCHAR(150)` | `NOT NULL` |
| `path_pattern` | `VARCHAR(500)` | `NOT NULL` |
| `target_base_url` | `VARCHAR(500)` | `NOT NULL` |
| `target_path_prefix` | `VARCHAR(500)` | `NULL` |
| `requests_per_minute` | `INT` | `NOT NULL` |
| `response_timeout_ms` | `INT` | `NOT NULL` |
| `idempotency_enabled` | `BOOLEAN` | `NOT NULL`, `DEFAULT FALSE` |
| `active` | `BOOLEAN` | `NOT NULL`, `DEFAULT TRUE` |
| `configuration_version` | `BIGINT` | `NOT NULL`, `DEFAULT 1` |
| `created_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` |

### `route_allowed_methods`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `route_pk` | `BIGINT` | `PK`, `NOT NULL`, `FK → api_routes(id)` (`fk_route_allowed_methods_route`) |
| `http_method` | `VARCHAR(10)` | `PK`, `NOT NULL` |

### `route_header_rules`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `route_pk` | `BIGINT` | `NOT NULL`, `FK → api_routes(id)` (`fk_route_header_rules_route`) |
| `direction` | `VARCHAR(20)` | `NOT NULL` (`REQUEST` / `RESPONSE`) |
| `action` | `VARCHAR(30)` | `NOT NULL` (`SET` / `REMOVE`) |
| `header_name` | `VARCHAR(150)` | `NOT NULL` |
| `header_value` | `VARCHAR(1000)` | `NULL` (required for `SET`, `null` for `REMOVE`) |
| `created_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` |

### `route_configuration_versions`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `organization_id` | `BIGINT` | `NOT NULL`, `FK → organizations(id)` (`fk_route_config_versions_organization`) |
| `route_id` | `BIGINT` | `NOT NULL`, `FK → api_routes(id)` (`fk_route_config_versions_route`) |
| `version_number` | `BIGINT` | `NOT NULL`, `UNIQUE (route_id, version_number)` (`uk_route_config_versions`) |
| `change_type` | `VARCHAR(30)` | `NOT NULL` |
| `configuration_snapshot` | `JSON` | `NOT NULL` |
| `created_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` |

### `control_plane_audit_records`
| Column | Type | Constraints |
| :--- | :--- | :--- |
| `id` | `BIGINT` | `PK`, `AUTO_INCREMENT`, `NOT NULL` |
| `organization_id` | `BIGINT` | `NULL`, `FK → organizations(id)` (`fk_audit_records_organization`) |
| `actor` | `VARCHAR(100)` | `NOT NULL` |
| `action` | `VARCHAR(50)` | `NOT NULL` |
| `resource_type` | `VARCHAR(50)` | `NOT NULL` |
| `resource_id` | `VARCHAR(100)` | `NULL` |
| `correlation_id` | `VARCHAR(100)` | `NULL` |
| `duration_ms` | `BIGINT` | `NULL` |
| `result` | `VARCHAR(30)` | `NOT NULL` |
| `details` | `TEXT` | `NULL` |
| `created_at` | `TIMESTAMP` | `NOT NULL`, `DEFAULT CURRENT_TIMESTAMP` |

## 2.4 JPA Entities and ORM Mapping

Each table maps to a Jakarta Persistence entity in `com.routix.apimanagement.entity`:
- `Organization` (with `OrganizationStatus` enum: `ACTIVE`, `INACTIVE`, `@Enumerated(EnumType.STRING)`)
- `Role`
- `ManagementUser`
- `ApiRoute` (maps `route_allowed_methods` via `@ElementCollection` + `@CollectionTable(name = "route_allowed_methods", joinColumns = @JoinColumn(name = "route_pk"))` and `@Column(name = "http_method")`)
- `RouteHeaderRule`
- `RouteConfigurationVersion` (maps `configuration_snapshot` via `@JdbcTypeCode(SqlTypes.JSON)`)
- `ControlPlaneAuditRecord`

All database-managed timestamps use `@Column(insertable = false, updatable = false)`. Schema verification runs with `spring.jpa.hibernate.ddl-auto=validate` and `spring.jpa.open-in-view=false`.

## 2.5 Repository Layer

| Repository | Derived Query Methods |
| :--- | :--- |
| `OrganizationRepository` | `existsBySlug(String slug)`, `findBySlug(String slug)` |
| `RoleRepository` | `findByName(String name)` |
| `ManagementUserRepository` | `findByUsername(String username)`, `existsByUsername(String username)` |
| `ApiRouteRepository` | `findByOrganization_Id(Long organizationId)`, `findByOrganization_IdAndRouteId(Long organizationId, String routeId)`, `existsByOrganization_IdAndRouteId(Long organizationId, String routeId)` |
| `RouteHeaderRuleRepository` | `findByApiRoute_Id(Long routeId)`, `findByIdAndApiRoute_Id(Long id, Long routeId)` |
| `RouteConfigurationVersionRepository` | `findByApiRoute_IdOrderByVersionNumberDesc(Long routeId)` |
| `ControlPlaneAuditRecordRepository` | `findByOrganization_IdOrderByCreatedAtDesc(Long organizationId)` |

## 2.6 Flyway Database Migrations

Versioned SQL scripts under `src/main/resources/db/migration/` are tracked in `flyway_schema_history`:
- **`V1` migration:** Creates all 8 tables (`organizations`, `roles`, `management_users`, `api_routes`, `route_allowed_methods`, `route_header_rules`, `route_configuration_versions`, `control_plane_audit_records`).
- **`V2` migration:** Seeds the `roles` table with `'PLATFORM_ADMIN'`, `'TENANT_ADMIN'`, and `'GATEWAY_SERVICE'`.

Applied migrations are immutable; future schema updates require new versioned scripts.

## 2.7 Transaction Management and Persistence Flow

Service write methods use `@Transactional` and call `saveAndFlush(...)` followed by `entityManager.refresh(...)` so database-generated timestamps are populated before building snapshots or DTOs.

1. Validate request and load target entities.
2. Save the route (or header rule) change, increment `configurationVersion` on updates, and persist a `RouteConfigurationVersion` snapshot (`CREATED`, `UPDATED`, `ACTIVATED`, `DEACTIVATED`, `HEADER_RULE_ADDED`, `HEADER_RULE_UPDATED`, or `HEADER_RULE_REMOVED`).
3. Persist a `ControlPlaneAuditRecord` via `AuditService.record(...)` *(currently records actor `"LOCAL_TEST"` until authentication is wired)*.
4. Publish `RouteConfigurationChangedEvent` via `ApplicationEventPublisher`.
5. `RouteConfigurationEventPublisher` listens with `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`, serializes the record to JSON using `tools.jackson.databind.ObjectMapper`, and sends it to `routix.route-configuration.changed` keyed by `organizationId + ":" + routeId`.

# 3. Application Architecture and Request Processing

Part 3 documents how **API Management Service (AMS)** organizes responsibilities and processes incoming REST requests, from controller entry to database persistence and HTTP response generation. No extra diagram is needed here; the architecture overview in Section 1.4 and the ERD in Section 2.2 already cover the structural relationships.

## Contents
- [3.1 Layered Architecture](#31-layered-architecture)
- [3.2 Request Lifecycle](#32-request-lifecycle)
- [3.3 Controller Layer](#33-controller-layer)
- [3.4 DTO Architecture](#34-dto-architecture)
- [3.5 Service Layer](#35-service-layer)
- [3.6 Repository Execution](#36-repository-execution)
- [3.7 Response Lifecycle](#37-response-lifecycle)
- [3.8 Exception Handling](#38-exception-handling)
- [3.9 Validation](#39-validation)

## 3.1 Layered Architecture

AMS follows a layered [Spring Boot](https://docs.spring.io/spring-boot/reference/) architecture under `com.routix.apimanagement`:

| Layer | Responsibility |
| :--- | :--- |
| **Controller** | Handles HTTP requests, extracts parameters/bodies, triggers validation (`@Valid`), and returns responses. |
| **DTO** | Defines external request (`dto.request`) and response (`dto.response`) contracts decoupled from entities. |
| **Service** | Executes business rules, coordinates `@Transactional` writes, snapshots, audit logs, and event publishing. |
| **Repository** | Provides database access through [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/repositories/query-methods.html?utm_source=chatgpt.com). |
| **Entity** | Maps `routix_ams` tables and relationships via Jakarta Persistence. |

## 3.2 Request Lifecycle

For a typical request (for example, `POST /api/organizations`):

1. The client sends JSON to the REST endpoint.
2. [Spring MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller.html?utm_source=chatgpt.com) routes the request and deserializes the body into `CreateOrganizationRequest`.
3. Jakarta Bean Validation checks constraints (`@NotBlank`, `@Size`).
4. `OrganizationController` delegates to `OrganizationService.createOrganization(...)`.
5. The service checks `existsBySlug`, initializes `OrganizationStatus.ACTIVE`, runs `saveAndFlush` + `entityManager.refresh`, and writes a `ControlPlaneAuditRecord` (`ORGANIZATION_CREATED`).
6. The service maps the entity to `OrganizationResponse`.
7. The controller returns `201 Created` with the JSON body.

If validation or business rules fail, `GlobalExceptionHandler` intercepts the exception and returns the mapped status and body instead of a success payload.
## 3.3 Controller Layer

Controllers use [Spring MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller.html?utm_source=chatgpt.com) annotations (`@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping`, `@PathVariable`, `@RequestBody`, `@Valid`) and delegate all business logic to services:

| Controller | Base Path | Verified Endpoints |
| :--- | :--- | :--- |
| `OrganizationController` | `/api/organizations` | `POST /`, `GET /`, `GET /{slug}`, `PUT /{slug}`, `PATCH /{slug}/status` |
| `ManagementUserController` | `/api/management-users` | `GET /`, `GET /{id}` *(service also implements `createManagementUser`, not yet exposed in controller)* |
| `AuditController` | `/api/organizations/{organizationId}/audit-logs` | `GET /` |
| `ApiRouteController` | `/api/organizations/{organizationId}/routes` | `POST /`, `GET /`, `GET /{routeId}`, `PUT /{routeId}`, `PATCH /{routeId}/status`, `GET /{routeId}/history`, `POST /{routeId}/header-rules`, `GET /{routeId}/header-rules`, `PUT /{routeId}/header-rules/{ruleId}`, `DELETE /{routeId}/header-rules/{ruleId}` |

## 3.4 DTO Architecture

**Request DTOs** (`com.routix.apimanagement.dto.request`):
- `CreateOrganizationRequest` (`name`, `slug`)
- `UpdateOrganizationRequest` (`name`)
- `UpdateOrganizationStatusRequest` (`status` — `OrganizationStatus`)
- `CreateManagementUserRequest` (`username`, `password`, `organizationId`, `role`)
- `CreateApiRouteRequest` (`routeId`, `name`, `pathPattern`, `targetBaseUrl`, `targetPathPrefix`, `allowedMethods`, `requestsPerMinute`, `responseTimeoutMs`, `idempotencyEnabled`)
- `UpdateApiRouteRequest` (same fields as create without `routeId`)
- `UpdateRouteStatusRequest` (`active`)
- `CreateRouteHeaderRuleRequest` / `UpdateRouteHeaderRuleRequest` (`direction`, `action`, `headerName`, `headerValue`)

**Response DTOs** (`com.routix.apimanagement.dto.response`):
- `OrganizationResponse`, `ManagementUserResponse`, `AuditRecordResponse`, `RouteHeaderRuleResponse`, `RouteVersionResponse`, and `ApiRouteResponse` (includes `allowedMethods`, `configurationVersion`, and nested `List<RouteHeaderRuleResponse>`).

Separating DTOs from JPA entities avoids exposing internal tables, prevents lazy/relationship serialization issues, and allows API contracts to evolve independently of `routix_ams`.

## 3.5 Service Layer

All services use constructor-based dependency injection and `@Transactional` boundaries ([Spring Framework – Transaction Management](https://docs.spring.io/spring-framework/reference/data-access/transaction.html?utm_source=chatgpt.com)):

| Service | Key Responsibilities & Business Rules |
| :--- | :--- |
| `OrganizationService` | Creates orgs (`ACTIVE`), enforces unique `slug`, updates `name` and `status`, records `ORGANIZATION_CREATED`, `ORGANIZATION_UPDATED`, `ORGANIZATION_STATUS_UPDATED`. |
| `ManagementUserService` | Lists/fetches users; `createManagementUser` checks unique `username`, rejects `organizationId` for `PLATFORM_ADMIN`, requires active `organizationId` for `TENANT_ADMIN`, logs `MANAGEMENT_USER_CREATED`. |
| `ApiRouteService` | Manages routes, allowed methods (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`), active status toggles, version history, and header rules (`REQUEST`/`RESPONSE`, `SET`/`REMOVE`). Increments `configurationVersion`, writes `RouteConfigurationVersion` snapshots, records audits, and publishes `RouteConfigurationChangedEvent`. |
| `AuditService` | Persists `ControlPlaneAuditRecord` entries and fetches org-scoped history ordered newest-first. |

*(Current implementation notes: `auditService.record(...)` passes `"LOCAL_TEST"` as the actor until authentication is wired, and `spring-boot-starter-security` is not yet in `pom.xml`.)*

## 3.6 Repository Execution

Repositories extend `JpaRepository<Entity, Long>` for CRUD (`save`, `saveAndFlush`, `findById`, `findAll`, `delete`) and derived queries:

- `ControlPlaneAuditRecordRepository.findByOrganization_IdOrderByCreatedAtDesc(Long organizationId)`
- `ApiRouteRepository.findByOrganization_IdAndRouteId(Long organizationId, String routeId)`
- `RouteConfigurationVersionRepository.findByApiRoute_IdOrderByVersionNumberDesc(Long routeId)`
- `RouteHeaderRuleRepository.findByIdAndApiRoute_Id(Long id, Long routeId)`

## 3.7 Response Lifecycle

Entities are mapped to response DTOs in the service layer, serialized to JSON, and returned with standard HTTP statuses:

| Status | Meaning |
| :--- | :--- |
| `200 OK` | Request succeeded (reads, updates, status changes). |
| `201 Created` | Resource created (`POST /api/organizations`, route creation, header-rule creation). |
| `204 No Content` | Resource deleted (`DELETE /api/organizations/{organizationId}/routes/{routeId}/header-rules/{ruleId}`). |
| `400 Bad Request` | Validation error, unreadable JSON, or `IllegalArgumentException`. |
| `404 Not Found` | Organization, management user, route, or header rule not found. |
| `409 Conflict` | Duplicate organization `slug` or duplicate `username`. |

## 3.8 Exception Handling

`GlobalExceptionHandler` (`@RestControllerAdvice`) centralizes error responses across controllers:

| Exception | HTTP Status | Response Body |
| :--- | :--- | :--- |
| `OrganizationAlreadyExistsException` | `409 Conflict` | `String` — exception message |
| `UsernameAlreadyExistsException` | `409 Conflict` | `String` — exception message |
| `OrganizationNotFoundException` | `404 Not Found` | `String` — exception message |
| `ManagementUserNotFoundException` | `404 Not Found` | `String` — exception message |
| `RouteNotFoundException` | `404 Not Found` | `String` — exception message |
| `HeaderRuleNotFoundException` | `404 Not Found` | `String` — exception message |
| `MethodArgumentNotValidException` | `400 Bad Request` | `Map<String, String>` — `{ fieldName: defaultMessage }` |
| `HttpMessageNotReadableException` | `400 Bad Request` | `String` — `"Invalid request body. Check JSON syntax and field values."` |
| `IllegalArgumentException` | `400 Bad Request` | `String` — exception message |

## 3.9 Validation

Validation runs across three layers ([Spring MVC – Validation](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html?utm_source=chatgpt.com)):

1. **Request validation:** Jakarta Bean Validation (`@NotBlank`, `@NotNull`, `@NotEmpty`, `@Positive`, `@Size`) on request DTOs before service execution.
2. **Business validation:** Services check active organization status, unique slug/route/username, role-to-organization constraints, supported HTTP methods, and `SET`/`REMOVE` header-value rules.
3. **Database constraints:** Primary keys, unique constraints (`uk_*`), foreign keys (`fk_*`), and `NOT NULL` columns in `routix_ams` enforce final integrity.



# 4. Complete API Documentation

Part 4 documents the REST APIs implemented in **Routix API Management Service (AMS)**, covering all four controllers (`OrganizationController`, `ManagementUserController`, `ApiRouteController`, and `AuditController`), their request/response DTO contracts, validation rules, and error codes mapped by `GlobalExceptionHandler`.

## Contents
- [4.1 API Conventions and Error Responses](#41-api-conventions-and-error-responses)
- [4.2 Organization APIs](#42-organization-apis)
- [4.3 Management User APIs](#43-management-user-apis)
- [4.4 API Route APIs](#44-api-route-apis)
- [4.5 Route History APIs](#45-route-history-apis)
- [4.6 Route Header Rule APIs](#46-route-header-rule-apis)
- [4.7 Audit Log APIs](#47-audit-log-apis)

## 4.1 API Conventions and Error Responses

- **Content-Type:** `application/json` for request bodies and responses.
- **Validation:** Request DTOs annotated with `@Valid` are validated by Jakarta Bean Validation prior to service execution.
- **Centralized error mapping (`GlobalExceptionHandler`):**
    - `400 Bad Request`: `MethodArgumentNotValidException` returns `Map<String, String>` (`{ "field": "message" }`); `HttpMessageNotReadableException` returns `"Invalid request body. Check JSON syntax and field values."`; `IllegalArgumentException` returns the exception message.
    - `404 Not Found`: `OrganizationNotFoundException`, `ManagementUserNotFoundException`, `RouteNotFoundException`, `HeaderRuleNotFoundException`.
    - `409 Conflict`: `OrganizationAlreadyExistsException`, `UsernameAlreadyExistsException`.

## 4.2 Organization APIs
![Routix AMS – OrganizationController Flow](docs/diagrams/11-ams-organization-controller-flow.png)

Base path: `/api/organizations` (`OrganizationController`)

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/organizations` | Create an organization (`ACTIVE` by default) and log `ORGANIZATION_CREATED`. | `201 Created` |
| `GET` | `/api/organizations` | List all organizations. | `200 OK` |
| `GET` | `/api/organizations/{slug}` | Fetch an organization by `slug`. | `200 OK` |
| `PUT` | `/api/organizations/{slug}` | Update organization `name` and log `ORGANIZATION_UPDATED`. | `200 OK` |
| `PATCH` | `/api/organizations/{slug}/status` | Update organization `status` (`ACTIVE` / `INACTIVE`) and log `ORGANIZATION_STATUS_UPDATED`. | `200 OK` |

### DTO Contracts
- **`CreateOrganizationRequest`:** `name` (`@NotBlank`, max 150), `slug` (`@NotBlank`, max 100).
- **`UpdateOrganizationRequest`:** `name` (`@NotBlank`, max 150).
- **`UpdateOrganizationStatusRequest`:** `status` (`@NotNull`, `OrganizationStatus`: `ACTIVE` | `INACTIVE`).
- **`OrganizationResponse`:** `id`, `name`, `slug`, `status`, `createdAt`, `updatedAt`.

## 4.3 Management User APIs
![Routix AMS – ManagementUserController Flow](docs/diagrams/12-ams-management-user-controller-flow.png)

Base path: `/api/management-users` (`ManagementUserController`)

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/management-users` | List all management users. | `200 OK` |
| `GET` | `/api/management-users/{id}` | Fetch a management user by `id`. | `200 OK` |

*(Implementation note: `ManagementUserService` also defines `createManagementUser(CreateManagementUserRequest)`—enforcing unique `username`, disallowing `organizationId` for `PLATFORM_ADMIN`, requiring an `ACTIVE` organization for `TENANT_ADMIN`, and logging `MANAGEMENT_USER_CREATED`—but no `POST` endpoint is currently exposed in `ManagementUserController`.)*

### DTO Contracts
- **`CreateManagementUserRequest`:** `username` (`@NotBlank`, max 100), `password` (`@NotBlank`, 8–100 chars), `organizationId` (optional `Long`), `role` (`@NotBlank`, max 50).
- **`ManagementUserResponse`:** `id`, `username`, `organizationId`, `role`, `enabled`, `createdAt`, `updatedAt`.

## 4.4 API Route APIs
![Routix AMS – ApiRouteController Flow](docs/diagrams/13-ams-api-route-controller-flow.png)

Base path: `/api/organizations/{organizationId}/routes` (`ApiRouteController`)

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/organizations/{organizationId}/routes` | Create a route (`active = true`, `configurationVersion = 1`), save `CREATED` snapshot, publish Kafka event, log `CREATE`. | `201 Created` |
| `GET` | `/api/organizations/{organizationId}/routes` | List all routes (with nested `headerRules`) for the organization. | `200 OK` |
| `GET` | `/api/organizations/{organizationId}/routes/{routeId}` | Fetch a single route by `organizationId` and `routeId`. | `200 OK` |
| `PUT` | `/api/organizations/{organizationId}/routes/{routeId}` | Update route config, increment `configurationVersion`, save `UPDATED` snapshot, publish Kafka event, log `UPDATE`. | `200 OK` |
| `PATCH` | `/api/organizations/{organizationId}/routes/{routeId}/status` | Toggle `active` status (no-op if unchanged); increments version, saves `ACTIVATED`/`DEACTIVATED` snapshot, publishes Kafka event, logs audit. | `200 OK` |

### Business Rules & DTO Contracts
- **`CreateApiRouteRequest`:** `routeId` (max 100), `name` (max 150), `pathPattern` (max 500), `targetBaseUrl` (max 500), `targetPathPrefix` (optional, max 500), `allowedMethods` (`@NotEmpty` `Set<String>`), `requestsPerMinute` (`@Positive`), `responseTimeoutMs` (`@Positive`), `idempotencyEnabled` (`boolean`).
- **`UpdateApiRouteRequest`:** Same fields as create except `routeId`.
- **`UpdateRouteStatusRequest`:** `active` (`@NotNull` `Boolean`).
- **`ApiRouteResponse`:** `id`, `organizationId`, `routeId`, `name`, `pathPattern`, `targetBaseUrl`, `targetPathPrefix`, `allowedMethods`, `requestsPerMinute`, `responseTimeoutMs`, `idempotencyEnabled`, `active`, `configurationVersion`, `createdAt`, `updatedAt`, `headerRules` (`List<RouteHeaderRuleResponse>`).
- **Checks:** Organization must exist and be `ACTIVE` on create; `routeId` must be unique per organization; `allowedMethods` are trimmed, uppercased, and validated against `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`.

>>>this diagram For AuditController
![Routix AMS – AuditController Flow](docs/diagrams/14-ams-audit-controller-flow.png)


## 4.5 Route History APIs

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/organizations/{organizationId}/routes/{routeId}/history` | Retrieve immutable configuration snapshots ordered by `versionNumber` descending. | `200 OK` |

- **`RouteVersionResponse`:** `versionNumber`, `changeType`, `configurationSnapshot` (JSON string), `createdAt`.

## 4.6 Route Header Rule APIs

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/organizations/{organizationId}/routes/{routeId}/header-rules` | Add a header rule, increment route `configurationVersion`, save `HEADER_RULE_ADDED` snapshot, publish Kafka event, log `CREATE`. | `201 Created` |
| `GET` | `/api/organizations/{organizationId}/routes/{routeId}/header-rules` | List header rules for the route. | `200 OK` |
| `PUT` | `/api/organizations/{organizationId}/routes/{routeId}/header-rules/{ruleId}` | Update a header rule, increment version, save `HEADER_RULE_UPDATED` snapshot, publish Kafka event, log `UPDATE`. | `200 OK` |
| `DELETE` | `/api/organizations/{organizationId}/routes/{routeId}/header-rules/{ruleId}` | Delete a header rule, increment version, save `HEADER_RULE_REMOVED` snapshot, publish Kafka event, log `DELETE`. | `204 No Content` |

### Business Rules & DTO Contracts
- **`CreateRouteHeaderRuleRequest` / `UpdateRouteHeaderRuleRequest`:** `direction` (max 20), `action` (max 30), `headerName` (max 150), `headerValue` (optional, max 1000).
- **`RouteHeaderRuleResponse`:** `id`, `direction`, `action`, `headerName`, `headerValue`, `createdAt`, `updatedAt`.
- **Checks:** `direction` must be `REQUEST` or `RESPONSE`; `action` must be `SET` or `REMOVE`; `SET` requires a non-blank `headerValue`; `REMOVE` stores `headerValue` as `null`.

## 4.7 Audit Log APIs

Base path: `/api/organizations/{organizationId}/audit-logs` (`AuditController`)

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/organizations/{organizationId}/audit-logs` | List audit records for the organization ordered by `createdAt` descending. | `200 OK` |

- **`AuditRecordResponse`:** `id`, `organizationId`, `actor`, `action`, `resourceType`, `resourceId`, `correlationId`, `durationMs`, `result`, `details`, `createdAt`.


# 5. Configuration Versioning and Event Publishing

Part 5 documents how **Routix AMS** tracks API route configuration changes, persists immutable JSON snapshots, and publishes asynchronous change events through [Apache Kafka](https://kafka.apache.org/documentation/). It keeps configuration writes and governance in the control plane while allowing downstream consumers—such as the planned **Smart Gateway Service (SGS)**—to react after database commit.

## Contents
- [5.1 Configuration Versioning](#51-configuration-versioning)
- [5.2 Configuration Snapshots](#52-configuration-snapshots)
- [5.3 Route Configuration Change Events](#53-route-configuration-change-events)
- [5.4 Kafka Integration](#54-kafka-integration)
- [5.5 Transactional Event Publishing](#55-transactional-event-publishing)
- [5.6 Current Limitations](#56-current-limitations)

## 5.1 Configuration Versioning

`ApiRoute` tracks its current revision in `configuration_version` (initialized to `1` on creation and incremented by `1` on supported mutations). Every snapshot is stored in `route_configuration_versions` with a `UNIQUE (route_id, version_number)` constraint (`uk_route_config_versions`).

| Operation in `ApiRouteService` | `change_type` Recorded | Version Behavior |
| :--- | :--- | :--- |
| Route creation (`createRoute`) | `CREATED` | Initial snapshot at version `1`. |
| Route update (`updateRoute`) | `UPDATED` | Increments `configurationVersion` and saves snapshot. |
| Route activation (`updateRouteStatus` → `true`) | `ACTIVATED` | Increments `configurationVersion` and saves snapshot. |
| Route deactivation (`updateRouteStatus` → `false`) | `DEACTIVATED` | Increments `configurationVersion` and saves snapshot. |
| Header-rule creation (`createHeaderRule`) | `HEADER_RULE_ADDED` | Increments route `configurationVersion` and saves snapshot. |
| Header-rule update (`updateHeaderRule`) | `HEADER_RULE_UPDATED` | Increments route `configurationVersion` and saves snapshot. |
| Header-rule deletion (`deleteHeaderRule`) | `HEADER_RULE_REMOVED` | Increments route `configurationVersion` and saves snapshot. |

*(Note: Calling `updateRouteStatus` with the same `active` value already stored on the route returns early without incrementing the version, writing a snapshot, or publishing an event.)*

## 5.2 Configuration Snapshots

In `ApiRouteService.saveConfigurationVersion(ApiRoute, String)`, AMS serializes `mapToResponse(route)` to JSON using Jackson (`tools.jackson.databind.ObjectMapper`) and persists it in `route_configuration_versions.configuration_snapshot` (`JSON NOT NULL`, mapped via `@JdbcTypeCode(SqlTypes.JSON)`).

Each snapshot captures the route's state at that version—including `id`, `organizationId`, `routeId`, `name`, `pathPattern`, `targetBaseUrl`, `targetPathPrefix`, `allowedMethods`, `requestsPerMinute`, `responseTimeoutMs`, `idempotencyEnabled`, `active`, `configurationVersion`, timestamps, and nested `headerRules`. Snapshots are immutable audit/history records and do not automatically roll back live state.

## 5.3 Route Configuration Change Events

AMS models domain notifications with the Java record `com.routix.apimanagement.event.RouteConfigurationChangedEvent`:

| Field | Type | Purpose |
| :--- | :--- | :--- |
| `organizationId` | `Long` | Owning tenant identifier. |
| `routeId` | `String` | Business route identifier within the organization. |
| `configurationVersion` | `Long` | New route configuration version. |
| `changeType` | `String` | Mutation label (`CREATED`, `UPDATED`, `ACTIVATED`, `DEACTIVATED`, `HEADER_RULE_ADDED`, `HEADER_RULE_UPDATED`, `HEADER_RULE_REMOVED`). |
| `occurredAt` | `Instant` | Timestamp when the event was constructed (`Instant.now()`). |

## 5.4 Kafka Integration

`RouteConfigurationEventPublisher` (`com.routix.apimanagement.publisher`) publishes serialized events using `KafkaTemplate<String, String>` and `tools.jackson.databind.ObjectMapper`:

| Property | Verified Configuration |
| :--- | :--- |
| **Topic property** | `routix.kafka.topics.route-configuration-changed` |
| **Topic name** | `routix.route-configuration.changed` |
| **Bootstrap servers** | `localhost:9092` |
| **Message key** | `organizationId + ":" + routeId` |
| **Key / value serializers** | `org.apache.kafka.common.serialization.StringSerializer` |
| **Starter dependency** | `spring-boot-starter-kafka` |

*(Broker partition count, replication factor, and Docker container/network names are environment-level details not present in the shared `application.properties` or `pom.xml`.)*

## 5.5 Transactional Event Publishing
![Routix AMS – Configuration Versioning and Event Publishing](docs/diagrams/09-ams-configuration-event-flow.png)

`ApiRouteService` publishes `RouteConfigurationChangedEvent` via Spring's `ApplicationEventPublisher` inside the `@Transactional` method. `RouteConfigurationEventPublisher.publish(...)` is annotated with:

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)


```

# 6. Audit Logging and Operational Traceability

Part 6 documents how **Routix AMS** records control-plane operations, stores audit entries in MySQL (`routix_ams`), and exposes organization-scoped audit history. No extra diagram is required because the ERD in Section 2.2 and the route-change event flow in Section 5.5 already cover the data model and transaction boundary.

## Contents
- [6.1 Audit Logging Overview](#61-audit-logging-overview)
- [6.2 Audit Record Structure](#62-audit-record-structure)
- [6.3 Audited Operations](#63-audited-operations)
- [6.4 Audit Service](#64-audit-service)
- [6.5 Audit Log Retrieval](#65-audit-log-retrieval)
- [6.6 Operational Health Monitoring](#66-operational-health-monitoring)
- [6.7 Current Limitations](#67-current-limitations)

## 6.1 Audit Logging Overview

AMS persists control-plane audit entries in `control_plane_audit_records` via [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/repositories/query-methods.html) on [MySQL 8](https://dev.mysql.com/doc/refman/8.0/en/). It tracks management mutations—who/what triggered the action, resource category and ID, outcome, and details—separate from live API traffic (owned by **SGS**) and traffic analytics (planned for **Analytics Service**).

## 6.2 Audit Record Structure

Mapped by `com.routix.apimanagement.entity.ControlPlaneAuditRecord` and returned as `AuditRecordResponse`:

| Field | Type / Mapping | Purpose |
| :--- | :--- | :--- |
| `id` | `Long` (`PK`) | Unique audit record identifier. |
| `organization` / `organizationId` | `Organization` / `Long` | Owning tenant (`NULL` allowed for global actions). |
| `actor` | `String` | Recorded caller/actor identifier. |
| `action` | `String` | Operation name (e.g., `CREATE`, `UPDATE`, `DELETE`, `ACTIVATED`, `DEACTIVATED`, `ORGANIZATION_CREATED`). |
| `resourceType` | `String` | Affected resource type (`ORGANIZATION`, `MANAGEMENT_USER`, `API_ROUTE`, `ROUTE_HEADER_RULE`). |
| `resourceId` | `String` | Affected resource identifier (slug/routeId or stringified ID). |
| `correlationId` | `String` | Optional correlation identifier. |
| `durationMs` | `Long` | Optional operation duration in milliseconds. |
| `result` | `String` | Outcome status (e.g., `"SUCCESS"`). |
| `details` | `String` (`TEXT`) | Human-readable context for the operation. |
| `createdAt` | `LocalDateTime` | DB-generated creation timestamp (`insertable = false, updatable = false`). |

## 6.3 Audited Operations

| Service | Audited Actions & `resourceType` |
| :--- | :--- |
| `OrganizationService` | `ORGANIZATION_CREATED`, `ORGANIZATION_UPDATED`, `ORGANIZATION_STATUS_UPDATED` (`ORGANIZATION`) |
| `ManagementUserService` | `MANAGEMENT_USER_CREATED` (`MANAGEMENT_USER`) |
| `ApiRouteService` | `CREATE`, `UPDATE`, `ACTIVATED`, `DEACTIVATED` (`API_ROUTE`); `CREATE`, `UPDATE`, `DELETE` (`ROUTE_HEADER_RULE`) |

### Audit Records vs. Configuration Versions
- **Audit records (`control_plane_audit_records`):** Capture *what operation happened*, *on which resource*, and *its result/details* across organizations, users, routes, and header rules.
- **Configuration versions (`route_configuration_versions`):** Capture *immutable JSON route snapshots* (`configuration_snapshot`) at each `configuration_version` for route history and inspection.

## 6.4 Audit Service

`AuditService` (`com.routix.apimanagement.service.AuditService`) centralizes audit writes across services:

```java
public void record(
        Organization organization,
        String actor,
        String action,
        String resourceType,
        String resourceId,
        String result,
        String details)


```

# 7. Testing, Execution and Implementation Status

Part 7 summarizes local prerequisites, build/startup commands, verified behavior, honest implementation status, and integration boundaries for **Routix AMS**.

## Contents
- [7.1 Local Prerequisites and Startup](#71-local-prerequisites-and-startup)
- [7.2 Build and Test Verification](#72-build-and-test-verification)
- [7.3 Functional Verification Scope](#73-functional-verification-scope)
- [7.4 Implementation Status](#74-implementation-status)
- [7.5 Known Gaps and Technical Debt](#75-known-gaps-and-technical-debt)
- [7.6 Cross-Service Boundaries](#76-cross-service-boundaries)
- [7.7 Summary](#77-summary)

## 7.1 Local Prerequisites and Startup

| Component | Verified Requirement |
| :--- | :--- |
| **Runtime** | Java 25 (`<java.version>25</java.version>`) |
| **Build Tool** | Maven Wrapper (`./mvnw` / `.\mvnw.cmd`) |
| **Database** | MySQL 8 (`jdbc:mysql://localhost:3306/routix_ams`, `DB_PASSWORD` env var) |
| **Broker** | Apache Kafka (`localhost:9092`), topic `routix.route-configuration.changed` |
| **Schema / ORM Mode** | Flyway migrations + `spring.jpa.hibernate.ddl-auto=validate`, `open-in-view=false` |

Start commands from `api-management-service`:

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd spring-boot:run