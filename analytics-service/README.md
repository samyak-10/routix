# Analytics Service

The **Analytics Service (ANS)** is a microservice in the Routix API Management Platform responsible for collecting, storing, and providing insights into API traffic.

It consumes API traffic events published by the Smart Gateway Service (SGS) through Apache Kafka and stores the collected data in MongoDB.

It exposes REST APIs to retrieve traffic records and generate statistics, helping organizations monitor API usage, request outcomes, and response times.

## Key Features

- **Kafka Event Consumption:** Consumes API traffic events asynchronously from the Kafka topic published by the Smart Gateway Service.
- **Traffic Data Storage:** Stores API traffic records in MongoDB for persistent storage and retrieval.
- **Traffic Filtering:** Retrieves traffic records using filters such as organization ID, route ID, HTTP status code, and time range.
- **Traffic Statistics:** Provides aggregated statistics, including total requests, successful requests, failed requests, and average response time.
- **REST APIs:** Exposes endpoints to retrieve traffic records and traffic statistics.
- **Input Validation:** Validates query parameters and returns appropriate error responses for invalid requests.

Section 3 — Architecture
The Analytics Service follows an event-driven architecture. The Smart Gateway Service publishes API traffic events to Kafka, and the Analytics Service consumes those events and stores them in MongoDB.

![Routix Analytics Service Architecture](docs/images/1_analytics-service-architecture.png)


## Technology Stack

| Technology | Purpose |
|---|---|
| Java 25 | Programming language |
| Spring Boot 4.2.1 | Application framework |
| Spring WebMVC | REST API development |
| Spring Data MongoDB | MongoDB integration and data access |
| Apache Kafka | Asynchronous event consumption |
| MongoDB | Storage of API traffic records |
| Maven | Dependency management and build automation |
| Spring Boot Actuator | Application health monitoring |
| Jakarta Bean Validation | Input validation support |
| Lombok | Reduces boilerplate Java code |



## Project Structure

```text
analytics-service/
├── src/
│   ├── main/
│   │   ├── java/com/routix/analyticsservice/
│   │   │   ├── consumer/
│   │   │   │   └── ApiTrafficEventConsumer.java
│   │   │   ├── controller/
│   │   │   │   └── AnalyticsController.java
│   │   │   ├── document/
│   │   │   │   └── ApiTrafficRecord.java
│   │   │   ├── dto/
│   │   │   │   └── TrafficStatistics.java
│   │   │   ├── event/
│   │   │   │   └── ApiTrafficEvent.java
│   │   │   ├── exception/
│   │   │   │   └── GlobalExceptionHandler.java
│   │   │   ├── repository/
│   │   │   │   └── ApiTrafficRecordRepository.java
│   │   │   ├── service/
│   │   │   │   └── AnalyticsService.java
│   │   │   └── AnalyticsServiceApplication.java
│   │   └── resources/
│   │       └── application.properties
│   └── test/
│       └── java/com/routix/analyticsservice/
│           └── AnalyticsServiceApplicationTests.java
├── .mvn/
├── mvnw
├── mvnw.cmd
└── pom.xml
```

### Package Responsibilities

| Package | Responsibility |
|---|---|
| `consumer` | Consumes API traffic events from Kafka. |
| `controller` | Exposes REST endpoints for traffic records and statistics. |
| `document` | Defines MongoDB document models. |
| `dto` | Contains data transfer objects for API responses. |
| `event` | Defines the API traffic event structure. |
| `exception` | Handles application exceptions and error responses. |
| `repository` | Provides MongoDB data access. |
| `service` | Contains traffic filtering and statistics logic. |



## Configuration

The Analytics Service configuration is maintained in `src/main/resources/application.properties`.

### Application Configuration

| Property | Value | Description |
|---|---|---|
| `spring.application.name` | `analytics-service` | Application name |
| `server.port` | `8082` | Service port |

### MongoDB Configuration

| Property | Value |
|---|---|
| `spring.data.mongodb.uri` | `mongodb://localhost:27017/routix_analytics` |
| `spring.data.mongodb.auto-index-creation` | `true` |

MongoDB stores API traffic records in the `routix_analytics` database.

### Kafka Configuration

| Property | Value |
|---|---|
| `spring.kafka.bootstrap-servers` | `localhost:9092` |
| `spring.kafka.consumer.group-id` | `routix-analytics-group` |
| `spring.kafka.consumer.auto-offset-reset` | `earliest` |
| `routix.kafka.topic.api-traffic` | `routix.api-traffic-events` |

The consumer uses JSON deserialization to convert incoming Kafka messages into `ApiTrafficEvent` objects. The trusted package is restricted to `com.routix.analyticsservice`.

### Actuator Configuration

The following Actuator endpoints are exposed:

- `/actuator/health`
- `/actuator/info`


## API Documentation

Base URL: `http://localhost:8082`

### 1. Get Traffic Records

Retrieves stored API traffic records with optional filtering.

**Endpoint:**

`GET /api/analytics/traffic`

**Query Parameters:**

| Parameter | Type | Required | Description |
|---|---|---|---|
| `organizationId` | String | No | Filter by organization ID. |
| `routeId` | String | No | Filter by route ID. |
| `statusCode` | Integer | No | Filter by HTTP status code (100–599). |
| `startTime` | LocalDateTime | No | Include records from this timestamp onward. |
| `endTime` | LocalDateTime | No | Include records up to this timestamp. |

**Example Request:**

`GET http://localhost:8082/api/analytics/traffic?organizationId=1&statusCode=200`

**Sample Response:**

```json
[
  {
    "id": "sample-record-id",
    "organizationId": "1",
    "routeId": "test-route-001",
    "path": "/api/test/hello",
    "httpMethod": "GET",
    "statusCode": 200,
    "responseTimeMs": 18,
    "timestamp": "2026-12-31T23:08:00"
  }
]
```

### 2. Get Traffic Statistics

Retrieves aggregated traffic statistics with optional filtering.

**Endpoint:**

`GET /api/analytics/statistics`

**Query Parameters:**

| Parameter | Type | Required | Description |
|---|---|---|---|
| `organizationId` | String | No | Filter statistics by organization. |
| `routeId` | String | No | Filter statistics by route. |
| `startTime` | LocalDateTime | No | Start of the time range. |
| `endTime` | LocalDateTime | No | End of the time range. |

**Example Request:**

`GET http://localhost:8082/api/analytics/statistics?organizationId=1`

**Sample Response:**

```json
{
  "totalRequests": 2,
  "successfulRequests": 2,
  "failedRequests": 0,
  "averageResponseTimeMs": 25.0
}
```

### Date-Time Format

Time parameters must use ISO 8601 local date-time format:

`yyyy-MM-dd'T'HH:mm:ss`

Example: `2026-12-31T23:15:00`

### Error Response

Invalid query parameters return HTTP `400 Bad Request`.

Example:

```json
{
  "error": "Start time must not be after end time"
}
```

## Data Flow

The Analytics Service processes API traffic events asynchronously using Apache Kafka.

1. **Client Request:** A client sends an API request through the Smart Gateway Service (SGS).

2. **Traffic Event Creation:** After receiving a downstream response, SGS captures traffic details such as organization ID, route ID, request path, HTTP method, status code, response time, and timestamp.

3. **Kafka Publishing:** SGS publishes the traffic event to the `routix.api-traffic-events` Kafka topic.

4. **Event Consumption:** The Analytics Service Kafka consumer listens to the topic and receives the published event.

5. **Data Persistence:** The consumer converts the event into an `ApiTrafficRecord` document and saves it in MongoDB.

6. **Analytics Retrieval:** Clients can use the Analytics REST APIs to retrieve stored traffic records or aggregated statistics.

### Event Processing Flow

```text
Client Request
      |
      v
Smart Gateway Service
      |
      v
Downstream Response
      |
      v
Create Traffic Event
      |
      v
Apache Kafka
      |
      v
Analytics Service Consumer
      |
      v
Convert Event to Document
      |
      v
MongoDB
      |
      v
Analytics REST APIs
      |
      v
Traffic Records / Statistics
```


## Running the Service

### Prerequisites

Make sure the following are installed and running:

- Java 25 or compatible JDK.
- Docker Desktop.
- MongoDB running on port `27017`.
- Apache Kafka running on port `9092`.
- Kafka topic `routix.api-traffic-events` created.

### 1. Clone the Repository

```bash
git clone https://github.com/samyak-10/routix.git
```

### 2. Navigate to Analytics Service

```bash
cd routix/analytics-service
```

### 3. Build the Application

**Windows:**

```powershell
.\mvnw.cmd clean package
```

**Linux / macOS:**

```bash
./mvnw clean package
```

### 4. Run the Application

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

The service starts on:

`http://localhost:8082`

### 5. Verify Application Health

Send a GET request:

`http://localhost:8082/actuator/health`

Expected response:

```json
{
  "status": "UP"
}
```

### 6. Test Analytics APIs

Retrieve traffic records:

`GET http://localhost:8082/api/analytics/traffic`

Retrieve traffic statistics:

`GET http://localhost:8082/api/analytics/statistics`

## Future Improvements

- **Advanced Analytics:** Introduce additional metrics and traffic trend analysis.
- **Time-Based Reports:** Support more detailed traffic reports over configurable time intervals.
- **Visualization Dashboard:** Integrate analytics data with the Routix frontend dashboard.
- **Reliable Event Processing:** Introduce an outbox pattern or retry mechanism to improve event delivery reliability.
- **Expanded Traffic Monitoring:** Capture additional gateway outcomes, including rate-limit rejections and downstream failures.

