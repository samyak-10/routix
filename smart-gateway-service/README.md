# 1. Introduction

## 1.1 About Routix

Routix is a microservices-based API management and gateway platform designed to centralize API configuration, secure incoming requests, and control communication between clients and backend services.

It separates API management responsibilities from request processing through independent services. This allows API configurations to be managed centrally while the gateway handles incoming traffic based on those configurations.

## 1.2 Smart Gateway Service

The **Smart Gateway Service (SGS)** is the traffic-handling component of Routix. It acts as an entry point between client applications and downstream backend services.

Instead of requiring clients to communicate directly with individual backend services, requests are sent through SGS. The gateway authenticates incoming requests, identifies the configured route, applies request restrictions such as rate limiting, and forwards valid requests to their corresponding target services.

SGS obtains API route configurations from the API Management Service (AMS), allowing routing behavior to be managed centrally rather than hardcoded into the gateway.

## 1.3 Objectives

The primary objectives of the Smart Gateway Service are:

- **Centralized Request Handling:** Provide a common entry point for requests targeting different backend services.
- **Request Authentication:** Validate incoming JWTs using the RSA public key provided by AMS.
- **Dynamic Routing:** Load route configurations from AMS and use them to determine request destinations.
- **Traffic Control:** Apply route-specific request limits using Redis.
- **Service Integration:** Forward requests to configured downstream services without requiring clients to know their internal addresses.
- **Configuration Management:** Separate API configuration from gateway traffic processing.

## 1.4 Scope of the Current Implementation

The current implementation of SGS includes:

- JWT authentication using RS256 signature validation and issuer verification.
- Authentication with AMS to retrieve and cache access tokens.
- Dynamic retrieval and registration of API route configurations.
- Request forwarding to configured downstream services.
- Route-specific HTTP method restrictions.
- Redis-based rate limiting using configured request limits.
- Configurable target URLs and response timeouts.

Advanced capabilities such as idempotency, circuit breaking, automatic retries, load balancing, and Kafka-based analytics integration are not part of the current implementation and are considered potential future enhancements.

# 2. System Architecture

## 2.1 Architecture Overview
![Routix End-to-End Architecture](docs/images/0_routix-sgs-end-to-end-architecture.png)

![Routix Smart Gateway Service Architecture](docs/images/1_routix-sgs-architecture.png)
Routix follows a microservices-based architecture in which API management and API traffic processing are handled by separate services.

The Smart Gateway Service acts as the central entry point for client API requests. It communicates with the API Management Service to obtain route configurations and uses Redis to enforce configured rate limits.

The main components involved in the gateway architecture are:

| Component | Responsibility |
|---|---|
| Client Application | Sends API requests to the gateway with an authentication token. |
| API Management Service (AMS) | Manages API routes, provides JWT authentication, and supplies route configurations. |
| Smart Gateway Service (SGS) | Validates incoming requests, matches routes, applies traffic restrictions, and forwards requests. |
| Redis | Supports request rate limiting. |
| Target Services | Process requests forwarded by the gateway and return responses. |

## 2.2 Component Responsibilities

### API Management Service (AMS)

AMS is responsible for centrally managing API configurations and management authentication.

SGS communicates with AMS to authenticate its management account and retrieve the API route configurations required for gateway operation.

### Smart Gateway Service (SGS)

SGS handles incoming API traffic. Its responsibilities include:

- Validating client JWTs.
- Matching incoming requests against registered routes.
- Enforcing allowed HTTP methods.
- Applying rate limits.
- Forwarding requests to configured target services.
- Returning downstream responses to clients.

### Redis

Redis is used by SGS as the storage component for rate-limiting operations. It supports tracking request activity against configured route limits.

### Target Services

Target services are the actual backend applications that handle business operations. SGS forwards requests to these services based on the route configurations obtained from AMS.

## 2.3 Gateway Communication Flow

The architecture involves two important communication flows.

### A. Configuration and Authentication Flow
![Routix SGS Management Token Lifecycle](docs/images/5_routix-sgs-management-token-lifecycle.png)
1. SGS starts and loads its security and application configuration.
2. SGS authenticates with AMS using its configured management account credentials.
3. AMS returns an access token.
4. SGS caches the access token and reuses it while valid.
5. SGS requests API route configurations from AMS using the access token.
6. SGS registers the retrieved routes for request processing.

### B. Client Request Processing Flow

1. A client sends an API request to SGS with a JWT.
2. Spring Security validates the JWT signature and issuer.
3. SGS identifies the matching configured route.
4. The gateway checks whether the HTTP method is allowed.
5. Redis-based rate limiting is applied.
6. If the request passes the checks, SGS forwards it to the configured target service.
7. The target service processes the request and returns a response.
8. SGS returns the downstream response to the client.

Requests that fail authentication or gateway restrictions are rejected rather than forwarded.

## 2.4 Architectural Design

The separation of AMS and SGS provides several advantages:

- **Separation of Responsibilities:** API configuration management is independent of request processing.
- **Centralized Configuration:** Route definitions are maintained in AMS rather than hardcoded into SGS.
- **Controlled Access:** JWT validation protects gateway endpoints.
- **Traffic Management:** Redis supports rate limiting across gateway requests.
- **Service Independence:** Backend services

# 3. Technology Stack

The Smart Gateway Service is built using Java and the Spring ecosystem, with Redis providing distributed rate-limiting support. Each technology has a specific responsibility within the gateway architecture.

## 3.1 Core Technologies

| Technology | Purpose in SGS |
|---|---|
| Java 25 | Primary programming language used to implement gateway functionality. |
| Spring Boot | Provides application configuration, dependency management, and application startup. |
| Spring Web | Handles HTTP communication and web-related functionality. |
| Spring Security | Configures request authentication and application security. |
| Spring OAuth2 Resource Server | Validates incoming JWT access tokens. |
| Spring Data Redis | Provides integration with Redis for rate-limiting operations. |
| Redis | Stores request-related rate-limiting data. |
| Maven | Manages project dependencies and builds the application. |

## 3.2 Security Technologies

### JSON Web Token (JWT)

JWT is used to authenticate client requests entering the gateway.

SGS validates incoming tokens instead of issuing them. Token issuance and management are handled by AMS.

### RSA with RS256

RS256 is the RSA-based digital signature algorithm used for JWT verification.

AMS signs tokens using its private key, while SGS uses the corresponding public key to verify their signatures.

This allows SGS to validate tokens without possessing the private signing key.

### Spring Security OAuth2 Resource Server

Spring Security's OAuth2 Resource Server support provides JWT authentication within SGS.

It integrates JWT decoding and validation into the security filter chain, including signature and configured issuer validation.

## 3.3 Infrastructure and Integration

### Redis

Redis provides the storage required for rate-limiting operations.

SGS uses Redis to track request activity and enforce configured request limits.

### API Management Service Integration

SGS integrates with AMS for two main purposes:

- Management authentication and access-token retrieval.
- Fetching API route configurations for gateway registration.

### Maven

Maven manages the project's dependencies and provides commands for compiling, testing, and packaging SGS.

## 3.4 Technology Selection Summary

The selected technologies support the main requirements of the gateway:

- Java and Spring Boot provide the application foundation.
- Spring Security and JWT provide request authentication.
- RSA public-key verification allows secure token validation without sharing the private signing key.
- Redis supports rate limiting.
- AMS integration enables centralized route configuration.
- Maven simplifies dependency and build management.


# 4. Project Structure

The Smart Gateway Service follows a package-based structure that separates configuration, external communication, request processing, routing, security, and exception handling.

## 4.1 Source Code Organization

The main application source code is organized under:

`com.routix.smartgatewayservice`

```text
com.routix.smartgatewayservice/
│
├── SmartGatewayServiceApplication.java
│
├── client/
│   └── ManagementApiClient.java
│
├── config/
│   ├── GatewayConfigurationLoader.java
│   └── SecurityConfig.java
│
├── controller/
│   └── GatewayController.java
│
├── dto/
│   ├── model/
│   │   ├── CompiledRoute.java
│   │   ├── GatewayRoute.java
│   │   ├── HeaderRoute.java
│   │   └── OrganizationResponse.java
│   ├── request/
│   └── response/
│
├── event/
│
├── exception/
│   ├── DownstreamTimeoutException.java
│   └── GlobalExceptionHandler.java
│
└── service/
    ├── GatewayRequestForwarder.java
    ├── GatewayRequestHandler.java
    ├── HeaderProcessor.java
    ├── RateLimitService.java
    └── RouteRegistry.java
```

## 4.2 Package Responsibilities

| Package | Responsibility |
|---|---|
| `client` | Communicates with AMS to authenticate and retrieve management information. |
| `config` | Contains gateway configuration loading and application security configuration. |
| `controller` | Handles incoming HTTP requests at the gateway entry point. |
| `dto` | Contains data transfer objects used for route configuration and gateway processing. |
| `event` | Reserved for event-related functionality. |
| `exception` | Contains custom exceptions and centralized exception handling. |
| `service` | Implements the main gateway operations, including routing, forwarding, header processing, and rate limiting. |

## 4.3 Important Classes

### Application Entry Point

**SmartGatewayServiceApplication.java**

The main Spring Boot application class responsible for starting the Smart Gateway Service.

### Client Layer

**ManagementApiClient.java**

Handles communication with AMS. It authenticates using the configured management account, retrieves access tokens, and obtains the information required by SGS.

### Configuration Layer

**SecurityConfig.java**

Configures Spring Security for the gateway, including JWT authentication and token validation using the configured RSA public key.

**GatewayConfigurationLoader.java**

Loads gateway configuration information from AMS and coordinates the registration of retrieved routes.

### Controller Layer

**GatewayController.java**

Acts as an HTTP entry point for requests received by SGS and connects incoming requests to gateway request processing.

### DTO Model Layer

| Class | Responsibility |
|---|---|
| `GatewayRoute.java` | Represents the route configuration retrieved for gateway use. |
| `CompiledRoute.java` | Represents a route prepared for gateway matching and processing. |
| `HeaderRoute.java` | Represents header-related route configuration. |
| `OrganizationResponse.java` | Represents organization information received from AMS. |

### Service Layer

**GatewayRequestHandler.java**

Coordinates gateway request processing, including route handling and request restrictions.

**GatewayRequestForwarder.java**

Forwards accepted requests to their configured downstream target services.

**RouteRegistry.java**

Maintains the registered gateway routes used for matching incoming requests.

**RateLimitService.java**

Handles Redis-based rate-limiting operations.

**HeaderProcessor.java**

Processes configured header rules during gateway request handling.

### Exception Handling

**DownstreamTimeoutException.java**

Represents timeout-related failures when communicating with downstream services.

**GlobalExceptionHandler.java**

Provides centralized handling for application exceptions and error responses.

## 4.4 Local Testing Utility

**gateway-test-server.py**

A lightweight Python HTTP server used during local


# 5. Authentication and Security

![Routix SGS JWT Authentication Flow](docs/images/2_routix-sgs-jwt-authentication.png)

Security is an important responsibility of the Smart Gateway Service. SGS uses Spring Security and JSON Web Token (JWT) authentication to ensure that incoming API requests are authenticated before being processed.

AMS is responsible for issuing JWT access tokens, while SGS acts as a resource server that validates those tokens.

## 5.1 JWT-Based Authentication

Routix uses JSON Web Tokens (JWT) for authentication between client applications and the gateway.

The authentication process works as follows:

1. A client obtains an access token from AMS through the authentication process.
2. The client includes the token in the `Authorization` header when sending a request to SGS.
3. SGS extracts the JWT from the incoming request.
4. Spring Security validates the token.
5. If validation succeeds, the request proceeds to gateway request processing.
6. If validation fails, the request is rejected.

The expected request header format is:

```http
Authorization: Bearer <access-token>
```

## 5.2 RSA and RS256 Signature Verification

Routix uses asymmetric cryptography for JWT signature verification.

The RS256 algorithm combines RSA digital signatures with SHA-256 hashing.

- AMS signs JWTs using its RSA private key.
- SGS verifies JWT signatures using the corresponding RSA public key.
- The private key remains with the token issuer and is not shared with SGS.

This approach allows SGS to verify token authenticity without having access to the private signing key.

## 5.3 Public Key Configuration

SGS uses the RSA public certificate provided by AMS.

The certificate is stored in the application resources:

`src/main/resources/routix-jwt-public.pem`

The public key is loaded by the security configuration and used to construct the JWT decoder.

The relevant configuration property is:

```properties
routix.jwt.public-key-location=classpath:routix-jwt-public.pem
```

Keeping the public key in a separate resource makes the verification configuration easier to maintain.

## 5.4 JWT Validation

SGS performs the following important JWT validation checks:

| Validation | Purpose |
|---|---|
| Signature Validation | Verifies that the token was signed using the corresponding RSA private key. |
| Algorithm Validation | Restricts token signature verification to RS256. |
| Issuer Validation | Ensures that the token was issued by the configured trusted issuer. |
| Expiration Validation | Rejects expired tokens. |

The expected issuer is configured as:

```properties
routix.jwt.issuer=routix-ams
```

These checks help prevent requests containing invalid, modified, expired, or untrusted tokens from entering the gateway processing flow.

## 5.5 Stateless Security Configuration

SGS uses stateless authentication.

This means the gateway does not maintain a traditional server-side login session for each client.

Instead, each protected request carries its JWT in the Authorization header. Spring Security validates the token as part of request processing.

Stateless security is suitable for an API gateway because it allows independent HTTP requests to be authenticated without relying on a server-side session.

## 5.6 Authentication Failure Handling

If an incoming request contains a missing, invalid, expired, or incorrectly signed JWT, authentication fails and the protected request is rejected.

Such requests do not proceed through normal gateway request processing.

The gateway uses HTTP authentication error responses, such as `401 Unauthorized`, for unauthenticated requests.

## 5.7 Security Benefits

The implemented security approach provides the following benefits:

- **Centralized Token Issuance:** AMS manages token issuance.
- **Secure Signature Verification:** SGS verifies tokens using an RSA public key.
- **Issuer Verification:** Tokens must originate from the configured trusted issuer.
- **No Shared Private Key:** SGS does not require access to AMS's private signing key.
- **Stateless Authentication:** Client requests are independently authenticated using JWTs.
- **Protected Gateway Access:** Unauthenticated requests cannot access protected gateway endpoints.


# 6. AMS Integration and Token Management

The Smart Gateway Service depends on the API Management Service (AMS) for centralized API route configurations and management authentication.

SGS does not maintain its own independent source of API route definitions. Instead, it authenticates with AMS and retrieves the configurations required to register and process gateway routes.

## 6.1 Communication with AMS

SGS communicates with AMS through the `ManagementApiClient` component.

The integration is responsible for:

- Authenticating SGS using its configured management account.
- Obtaining an access token from AMS.
- Reusing the access token for authenticated AMS requests.
- Retrieving organization and API route configuration information.

The AMS base URL is configured through an application property:

```properties
routix.ams.base-url=http://localhost:8080
```

This allows the AMS endpoint to be changed without modifying the Java source code.

## 6.2 Management Account Authentication

SGS uses a dedicated management account to communicate with AMS.

The account credentials are supplied through application configuration and environment variables rather than being hardcoded into the Java implementation.

For example:

```properties
routix.ams.username=sgs_admin
routix.ams.password=${ROUTIX_AMS_PASSWORD}
```

The authentication process is:

1. SGS sends its management credentials to the AMS authentication endpoint.
2. AMS validates the supplied credentials.
3. AMS returns an access token.
4. SGS extracts and stores the token for subsequent management API requests.

The management account is used for service-to-service communication and is separate from the JWTs supplied by client applications.

## 6.3 Access Token Caching

Authenticating with AMS before every management API request would introduce unnecessary authentication requests.

To avoid this, SGS implements access-token caching in `ManagementApiClient`.

The client stores the access token along with its expiration information and reuses it while it remains valid.

The token is refreshed before its actual expiration, with a one-minute safety margin.

This reduces repeated authentication calls and helps prevent requests from using an expired token.

## 6.4 Thread-Safe Token Retrieval

The token retrieval method uses synchronization to coordinate access when multiple threads request an access token simultaneously.

This helps prevent multiple concurrent authentication attempts when a new token is required.

The client checks the cached token's validity before deciding whether to reuse it or authenticate again.

## 6.5 Retrieving Route Configurations

After obtaining a valid AMS access token, SGS uses it to make authenticated requests to AMS.

The configuration-loading process retrieves the organization and API route information needed by the gateway.

The `GatewayConfigurationLoader` coordinates this process and passes the retrieved route configurations into the gateway's route registration mechanism.

The resulting route information is used by SGS to process incoming client requests.

## 6.6 Configuration Properties

The following properties are used for AMS integration:

| Property | Purpose |
|---|---|
| `routix.ams.base-url` | Base URL of the AMS application. |
| `routix.ams.username` | Management account username used by SGS. |
| `routix.ams.password` | Management account password supplied through an environment variable. |

Sensitive credentials must be supplied securely and must not be committed to the source repository.

## 6.7 Benefits of AMS Integration

- **Centralized Management:** Route configurations are maintained in AMS.
- **Reduced Authentication Overhead:** Cached access tokens avoid unnecessary login requests.
- **Automatic Token Renewal:** Tokens are refreshed before expiration.
- **Service-to-Service Authentication:** SGS uses a dedicated management account to access protected AMS endpoints.
- **Configuration Separation:** Gateway routing logic is separated from API configuration management.

# 7. Dynamic Route Management

The Smart Gateway Service uses dynamic route management to determine where incoming API requests should be forwarded.

Instead of defining backend routes directly in the gateway source code, SGS retrieves active route configurations from the API Management Service (AMS) and registers them during application startup.

This allows API routes to be centrally managed through AMS.

## 7.1 Route Configuration Retrieval
![Routix SGS Dynamic Route Management](docs/images/3_routix-sgs-dynamic-routing.png)
Route configuration loading is handled by `GatewayConfigurationLoader`.

The class implements Spring Boot's `ApplicationRunner` interface, which allows the configuration-loading process to execute after the application context has been initialized.

During startup, the loader:

1. Retrieves active organizations from AMS.
2. Iterates through the retrieved organizations.
3. Fetches active API routes belonging to each organization.
4. Converts each route into a compiled route.
5. Registers all compiled routes in the `RouteRegistry`.

This process prepares the gateway to handle incoming requests using centrally managed route configurations.

## 7.2 Gateway Route Model

The `GatewayRoute` class represents the route configuration received from AMS.

It contains important information such as:

| Field | Purpose |
|---|---|
| `routeId` | Unique identifier of the API route. |
| `organizationId` | Organization associated with the route. |
| `name` | Human-readable route name. |
| `pathPattern` | Incoming request path pattern used for route matching. |
| `targetBaseUrl` | Base URL of the downstream target service. |
| `targetPathPrefix` | Optional path prefix used when forwarding requests. |
| `allowedMethods` | HTTP methods permitted for the route. |
| `requestsPerMinute` | Configured request limit for the route. |
| `responseTimeoutMs` | Downstream response timeout configuration. |
| `active` | Indicates whether the route is active. |
| `configurationVersion` | Version of the route configuration. |
| `headerRules` | Header-related rules associated with the route. |

The model also carries the `idempotencyEnabled` configuration field received from AMS. However, actual idempotency processing is not currently implemented in SGS.

## 7.3 Route Compilation

Before registration, each `GatewayRoute` is converted into a `CompiledRoute`.

This process is performed inside `GatewayConfigurationLoader` using Spring's `PathPatternParser`.

The compiled route contains:

- The original `GatewayRoute` configuration.
- A parsed `PathPattern` used for request matching.
- A prefix pattern used to extract the remaining request path.

For example, consider the configured route:

```text
/api/orders/**
```

The gateway parses this pattern into a reusable path-pattern representation.

When a request arrives at:

```text
/api/orders/123/items
```

The compiled route can determine whether the incoming path matches the configured pattern and extract the remaining path for forwarding.

## 7.4 Route Registry

`RouteRegistry` maintains the collection of compiled routes used by SGS.

It provides three important operations:

**1. updateRoutes()**

Receives the newly compiled routes, sorts them using Spring's path-pattern specificity comparator, and replaces the currently registered route list.

Sorting helps ensure that more specific route patterns are considered before less specific patterns.

**2. findMatchingRoute()**

Receives an incoming request path and searches the registered routes for a matching compiled route.

If a matching route is found, it returns the corresponding `CompiledRoute`. Otherwise, it returns `null`.

**3. getAllRoutes()**

Returns the currently registered compiled routes.

### Thread-Safe Route Storage

The registry uses `AtomicReference<List<CompiledRoute>>` to maintain the route collection.

When new routes are registered, the reference is updated with the new sorted list.

This allows request-processing threads to access the current route list while configuration replacement is performed without exposing a partially updated collection.

## 7.5 Route Matching

When SGS receives a request, the request path is compared against the registered route patterns.

For example:

| Configured Pattern | Incoming Request | Expected Match |
|---|---|---|
| `/api/orders/**` | `/api/orders/123` | Match |
| `/api/users/**` | `/api/users/25` | Match |
| `/api/orders/**` | `/api/products/10` | No match |

The matching operation is performed using the compiled `PathPattern` associated with each route.

If no route matches the incoming path, the gateway cannot forward the request using a registered route.

## 7.6 Route Path Extraction

`CompiledRoute` also provides the `extractRemainingPath()` method.

This method uses the compiled prefix pattern to identify the portion of the incoming request path that remains after the configured route prefix.

For example:

| Item | Value |
|---|---|
| Configured pattern | `/api/orders/**` |
| Incoming path | `/api/orders/123/items` |
| Remaining path | `/123/items` |

This extracted path can be used by the forwarding component when constructing the downstream request path.

## 7.7 Route Configuration Lifecycle

The current implementation loads and registers route configurations during SGS application startup.

The overall process is:

1. AMS maintains API route configurations.
2. SGS authenticates with AMS.
3. SGS retrieves active organizations and their active routes.
4. Each route is compiled into a `CompiledRoute`.
5. The compiled routes are sorted and registered in `RouteRegistry`.
6. Incoming requests are matched against the registered routes.

The `RouteRegistry` supports replacing its registered route collection, although automatic periodic or event-driven configuration refresh is not currently established by this startup-loading implementation.

## 7.8 Benefits of Dynamic Route Management

- **Centralized Configuration:** Routes are maintained in AMS.
- **Reduced Hardcoding:** Backend route definitions do not need to be individually hardcoded in SGS.
- **Efficient Matching:** Parsed path patterns are reused during request processing.
- **Specificity-Based Ordering:** More specific route patterns are considered first.
- **Thread-Safe Replacement:** Route collections can be replaced without exposing partially updated lists.

# 8. Request Forwarding

![Routix SGS Request Forwarding Flow](docs/images/4_routix-sgs-request-forwarding.png)

Request forwarding is the core responsibility of the Smart Gateway Service. SGS receives incoming HTTP requests, identifies their configured routes, applies gateway-level restrictions, and forwards accepted requests to the corresponding downstream services.

The request-processing functionality is divided between `GatewayController`, `GatewayRequestHandler`, and `GatewayRequestForwarder`.

## 8.1 Gateway Entry Point

`GatewayController` acts as the main HTTP entry point for incoming gateway requests.

It uses the following mapping:

```java
@RequestMapping("/**")
```

This allows the controller to receive requests across different paths and HTTP methods.

For every incoming request, the controller extracts:

- Request URI.
- HTTP method.
- Request headers.
- Optional request body.
- Client IP address.

The extracted information is passed through the gateway request-processing flow.

## 8.2 Route Identification and Method Validation

`GatewayRequestHandler` is responsible for identifying the matching route and validating the HTTP method.

It uses `RouteRegistry` to locate a compiled route matching the incoming request path.

Two important checks are performed:

**Route Matching**

If no registered route matches the incoming request path, SGS returns:

`404 Not Found`

**HTTP Method Validation**

After finding a matching route, SGS checks whether the incoming HTTP method is included in that route's `allowedMethods` configuration.

If the method is not permitted, SGS returns:

`405 Method Not Allowed`

This ensures that clients can only use HTTP methods configured for the matched route.

## 8.3 Redis-Based Rate Limiting

After successful route identification and method validation, SGS applies Redis-based rate limiting.

The controller obtains the configured route and the client's IP address, then calls:

```java
rateLimitService.isAllowed(route, clientIp)
```

If the request exceeds the configured limit, SGS returns:

`429 Too Many Requests`

Requests that pass the rate-limit check continue to downstream forwarding.

The Redis implementation is explained in detail in Section 9.

## 8.4 Downstream URL Construction

After the request passes gateway checks, SGS constructs the destination URL using the matched route configuration.

The destination is built using:

- `targetBaseUrl`
- `targetPathPrefix`
- Remaining request path
- Original query string, if present

For example, consider the following configuration:

| Property | Value |
|---|---|
| Target Base URL | `http://localhost:9000` |
| Target Path Prefix | `/v1` |
| Incoming Route Pattern | `/api/orders/**` |
| Incoming Request | `/api/orders/123` |

The resulting downstream URL is:

```text
http://localhost:9000/v1/123
```

If the incoming request contains query parameters, SGS appends the original query string to the destination URL.

For example:

```text
/api/orders/123?status=active
```

Becomes:

```text
http://localhost:9000/v1/123?status=active
```

This allows the gateway to translate the public API path into the corresponding downstream service path.

## 8.5 Request Header Processing

Before forwarding the request, SGS processes its headers using `HeaderProcessor`.

The processing involves two stages:

1. Applying configured request header rules.
2. Filtering request headers before forwarding.

This allows the gateway to modify or control headers according to the route's configured header rules.

The detailed header-processing behavior is covered in Section 9.

## 8.6 Forwarding the Request

`GatewayRequestForwarder` is responsible for communicating with the downstream target service.

It uses Spring's `RestClient` together with the JDK HTTP client.

The forwarding operation includes:

- Original HTTP method.
- Constructed downstream URL.
- Processed request headers.
- Optional request body.
- Configured response timeout.

The request body is forwarded when one is present.

The HTTP client uses a connection timeout of five seconds, while the read timeout is determined by the route's `responseTimeoutMs` configuration.

If no valid response timeout is configured, the implementation uses a default of 30 seconds.

## 8.7 Downstream Response Handling

After the downstream service processes the request, it returns an HTTP response to SGS.

The gateway:

1. Receives the downstream response.
2. Processes response headers using configured header rules.
3. Filters response headers.
4. Preserves the downstream HTTP status code.
5. Returns the response body to the original client.

The gateway also preserves downstream HTTP error responses rather than automatically converting every downstream error status into a gateway error.

This allows clients to receive the actual response status returned by the target service.

## 8.8 Timeout and Connection Error Handling

SGS handles failures that occur during downstream communication.

`GatewayRequestForwarder` detects downstream read-timeout exceptions and converts them into the custom `DownstreamTimeoutException`.

Other connection-related `ResourceAccessException` failures are propagated to the controller, which converts them into:

`502 Bad Gateway`

with the message:

`Unable to connect to the target server`

Timeout exceptions are handled through the application's centralized exception-handling mechanism.

## 8.9 Complete Request Processing Sequence

The complete request-forwarding process is:

1. Client sends an HTTP request to SGS with a JWT.
2. Spring Security validates the incoming JWT.
3. `GatewayController` receives the request.
4. `GatewayRequestHandler` identifies the matching route.
5. The gateway validates the HTTP method.
6. `RateLimitService` checks the configured request limit using Redis.
7. SGS constructs the downstream target URL.
8. `HeaderProcessor` processes and filters request headers.
9. `GatewayRequestForwarder` sends the request to the target service.
10. SGS processes and filters the downstream response headers.
11. SGS returns the downstream status code and response body to the client.

This process allows client applications to access multiple backend services through a common gateway endpoint.


# 9. Header Processing and Redis-Based Rate Limiting

SGS provides configurable HTTP header processing and Redis-based rate limiting to control how requests and responses pass through the gateway.

![Routix SGS Redis-Based Rate Limiting Flow](docs/images/6_routix-sgs-redis-rate-limiting.png)




## 9.1 Header Processing

`HeaderProcessor` manages HTTP headers before forwarding requests to downstream services and before returning responses to clients.

Header rules are provided through the route configuration received from AMS.

Each header rule contains:
- `direction`: Specifies whether the rule applies to a request or response.
- `action`: Defines the operation to perform.
- `headerName`: Name of the HTTP header.
- `headerValue`: Value to assign to the header.

Currently, the implementation supports the `SET` action.

**Request Header Processing**

For rules with direction `REQUEST`, SGS sets the configured header name to the specified value.

**Response Header Processing**

For rules with direction `RESPONSE`, SGS applies the configured header changes to the downstream response.

If no header rules are configured, the original headers are retained before filtering.

## 9.2 HTTP Header Filtering

SGS removes certain HTTP headers that should not be forwarded directly between separate HTTP connections.

These are known as hop-by-hop headers.

The implementation removes standard hop-by-hop headers, including:

- `Connection`
- `Keep-Alive`
- `Proxy-Authenticate`
- `Proxy-Authorization`
- `TE`
- `Trailer`
- `Transfer-Encoding`
- `Upgrade`

It also checks the `Connection` header for additional dynamically nominated headers and removes those headers.

For outgoing requests, SGS additionally removes:

- `Host`
- `Content-Length`

This prevents the original host and content-length values from being forwarded unchanged when the downstream request is constructed separately.

## 9.3 Redis-Based Rate Limiting

SGS uses Redis to enforce request limits configured for individual API routes.

The limit is defined through the route's `requestsPerMinute` configuration.

`RateLimitService` checks whether a client is allowed to access a route by maintaining a request counter in Redis.

**Redis Key Structure**

Each counter uses the following key format:

```text
rate_limit:{organizationId}:{routeId}:{clientIp}
```

This separates request counters by organization, route, and client IP address.

**Rate-Limiting Algorithm**

The implementation uses a Redis Lua script containing two commands:

- `INCR`: Atomically increments the request counter.
- `EXPIRE`: Sets the counter's expiration to 60 seconds when the counter is first created.

Because both operations execute within one Lua script, the increment and initial expiration setup are performed atomically.

The gateway compares the resulting request count with the route's configured `requestsPerMinute` value.

| Condition | Gateway behavior |
|---|---|
| Request count is within the configured limit | Request is allowed |
| Request count exceeds the configured limit | Request is rejected |
| Redis returns a null result | Request is rejected |

When the limit is exceeded, SGS returns:

`429 Too Many Requests`

## 9.4 Rate-Limiting Window

The current implementation uses a fixed 60-second expiration window.

For example, if a route allows 100 requests per minute:

1. The first request creates the Redis counter.
2. Redis increments the counter for each subsequent request.
3. The counter expires 60 seconds after its initial creation.
4. Once the counter expires, a new request starts a new counting window.

This is a fixed-window rate-limiting approach, not a sliding-window algorithm.

The counter is maintained separately for each organization, route, and client IP address.

## 9.5 Benefits

These features provide:

- Centralized request and response header customization.
- Removal of connection-specific HTTP headers.
- Configurable request limits for individual routes.
- Redis-backed counters shared across gateway instances using the same Redis deployment.
- Atomic request counting through Redis Lua scripting.
- Automatic counter expiration after 60 seconds.

# 10. Configuration and Environment Setup

SGS uses Spring Boot application properties to configure its server, Redis connection, JWT validation, and internal communication with the API Management Service (AMS).

## 10.1 Application Configuration

The main configuration file is:

```text
src/main/resources/application.properties
```

The current configuration is:

```properties
spring.application.name=smart-gateway-service

server.port=8081

spring.data.redis.host=localhost
spring.data.redis.port=6379
```

| Property | Description |
|---|---|
| `spring.application.name` | Application name used by Spring Boot |
| `server.port` | Port on which SGS runs |
| `spring.data.redis.host` | Redis server hostname |
| `spring.data.redis.port` | Redis server port |

## 10.2 JWT Configuration

SGS validates incoming JWTs using the public key configured in:

```properties
routix.jwt.public-key-location=classpath:routix-jwt-public.pem
routix.jwt.issuer=routix-ams
```

The public key file is located in:

```text
src/main/resources/routix-jwt-public.pem
```

The issuer value identifies the expected JWT issuer.

The corresponding private key must remain securely managed by the token-issuing service and must not be included in SGS.

## 10.3 AMS Internal Authentication

SGS communicates with AMS to retrieve management access tokens and load route configurations.

The connection and management account are configured through:

```properties
routix.ams.base-url=http://localhost:8080
routix.ams.username=sgs_admin
routix.ams.password=${ROUTIX_AMS_PASSWORD}
```

The password is supplied through the `ROUTIX_AMS_PASSWORD` environment variable instead of being hardcoded in the configuration file.

## 10.4 Environment Variables

Before starting SGS, configure the following environment variable:

| Variable | Purpose |
|---|---|
| `ROUTIX_AMS_PASSWORD` | Password for the SGS management account in AMS |

On Windows PowerShell, set it for the current terminal session:

```powershell
$env:ROUTIX_AMS_PASSWORD="your_actual_password"
```

Replace the example value with the actual management account password.

The variable remains available to processes started from that PowerShell session. It must be set again in a new terminal session unless configured persistently.

## 10.5 Required Local Services

The local development environment requires:

| Component | Configuration |
|---|---|
| API Management Service | `http://localhost:8080` |
| Smart Gateway Service | `http://localhost:8081` |
| Redis | `localhost:6379` |
| Java | Java 25 |
| Maven | Maven 3.9.16 |

AMS and Redis must be available for the corresponding SGS integration features to work.


# 11. Running the Service Locally

Follow these steps to run the Smart Gateway Service in a local development environment.

## 11.1 Prerequisites

Ensure the following are available:

- Java 25
- Git
- Docker Desktop
- API Management Service (AMS)
- Redis

The project includes the Maven Wrapper, so a separate Maven installation is not required.

## 11.2 Start Redis

Start the Redis Docker container:

```powershell
docker start routix-redis
```

If the container has not been created yet, create and start it:

```powershell
docker run -d --name routix-redis -p 6379:6379 redis
```

Redis must be accessible at `localhost:6379`.

## 11.3 Start the API Management Service

Start AMS and ensure it is accessible at:

```text
http://localhost:8080
```

SGS uses AMS for internal authentication and route configuration retrieval.

Ensure the configured management account exists and is enabled.

## 11.4 Configure the Management Password

Open a PowerShell terminal in the SGS project directory and set the environment variable:

```powershell
$env:ROUTIX_AMS_PASSWORD="your_actual_password"
```

This supplies the management account password required by SGS.

## 11.5 Build the Project

Run the following command from the SGS project directory:

```powershell
.\mvnw.cmd clean package
```

This cleans previous build output, compiles the project, runs the configured tests, and packages the application.

## 11.6 Run the Smart Gateway Service

Start SGS using:

```powershell
.\mvnw.cmd spring-boot:run
```

The application starts on:

```text
http://localhost:8081
```

Check the startup logs to confirm that the application has loaded its gateway configuration successfully.

## 11.7 Start the Mock Downstream Server

For local forwarding tests, SGS includes a Python-based mock target server:

```text
gateway-test-server.py
```

Start it from the SGS project directory using another PowerShell terminal:

```powershell
python .\gateway-test-server.py
```

The mock server listens on:

```text
http://localhost:9000
```

It provides a test endpoint with a delayed response for timeout testing.

## 11.8 Local Service Overview

| Component | Local address |
|---|---|
| API Management Service | `http://localhost:8080` |
| Smart Gateway Service | `http://localhost:8081` |
| Redis | `localhost:6379` |
| Mock Target Server | `http://localhost:9000` |

Start the dependencies before SGS so that internal authentication, route loading, and request forwarding can work correctly.

# 12. API Testing and Verification

The Smart Gateway Service was tested using Postman with a local mock downstream server.

The test verifies JWT-protected gateway access, route matching, downstream URL construction, HTTP request forwarding, and response handling.

## 12.1 Successful Request Forwarding

**Request**

```http
GET http://localhost:8081/api/test/hello
Authorization: Bearer <valid AMS JWT>
```

**Expected Response**

HTTP Status: `200 OK`

```json
{
  "message": "Fast response OK",
  "path": "/v1/hello"
}
```

**Verification**

The successful response confirms that:

- The incoming request passed JWT authentication.
- SGS matched the configured `/api/test/**` route.
- The remaining request path was forwarded using the configured `/v1` target prefix.
- The mock downstream server processed the request.
- SGS returned the downstream response to the client.

## 12.2 Mock Downstream Server

The project includes `gateway-test-server.py`, a lightweight Python server used for local integration testing.

It listens on port `9000` and provides test endpoints for checking successful forwarding and delayed responses.

This allows gateway request processing to be tested without requiring a separate production backend service.

## 12.3 Test Result

The successful Postman test demonstrates that the core authenticated request-forwarding flow works between the client, SGS, and the mock downstream server.


# 13. Current Limitations and Future Enhancements

The current Smart Gateway Service implements core API gateway functionality, including JWT validation, centralized route management, request forwarding, header processing, and Redis-based rate limiting.

Some advanced gateway capabilities are not yet implemented and are considered future enhancements.

## 13.1 Current Limitations

- **Idempotency:** Although route configuration contains an `idempotencyEnabled` field, duplicate request detection and idempotent response handling are not implemented.
- **Circuit Breaker:** The gateway does not currently provide circuit-breaking functionality to prevent repeated calls to an unhealthy downstream service.
- **Automatic Retries:** Failed downstream requests are not automatically retried.
- **Load Balancing:** The current implementation forwards requests to the configured target URL without distributing traffic across multiple target instances.
- **Route Refresh:** Route configurations are loaded during application startup. Periodic or event-driven route refresh is not currently implemented.
- **Analytics Integration:** Kafka-based traffic event publishing and integration with the Analytics Service are not yet implemented.
- **Distributed Tracing:** Distributed request tracing across gateway and downstream services is not currently implemented.

## 13.2 Future Enhancements

The following capabilities can be introduced in future versions:

1. Implement idempotency using request keys and stored responses.
2. Add circuit breakers and configurable retry policies.
3. Support load balancing across multiple downstream instances.
4. Implement periodic or event-driven route configuration refresh.
5. Publish gateway traffic events through Kafka for analytics processing.
6. Introduce distributed tracing and improved observability.

These enhancements can improve reliability, scalability, and operational visibility as Routix evolves.

# 14. Conclusion

The Routix Smart Gateway Service provides a centralized entry point for handling API traffic across backend services.

It integrates with the API Management Service to retrieve route configurations and uses Spring Security for JWT validation. It also provides request forwarding, configurable HTTP header processing, and Redis-based rate limiting.

The service establishes the traffic-management foundation of Routix, with advanced capabilities such as idempotency, circuit breaking, load balancing, and analytics integration planned for future development.