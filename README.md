# Routix — API Management Platform

Routix is a microservices-based API Management Platform built using Java and Spring Boot. It provides centralized API route management, secure request handling, rate limiting, and API traffic analytics.

## Architecture

The following diagram illustrates the overall Routix architecture and communication between its microservices and supporting infrastructure.

![Routix Overall Architecture](images/1_routix-overall-architecture.png)
## Microservices

Routix consists of three independent Spring Boot microservices:

| Microservice | Responsibility | Documentation |
|---|---|---|
| **API Management Service (AMS)** | Manages organizations, API routes, and gateway configurations. | [AMS README](api-management-service/README.md) |
| **Smart Gateway Service (SGS)** | Handles JWT validation, dynamic routing, rate limiting, and request forwarding. | [SGS README](smart-gateway-service/README.md) |
| **Analytics Service (ANS)** | Consumes API traffic events, stores traffic records, and provides analytics APIs. | [ANS README](analytics-service/README.md) |

For detailed implementation, configuration, API endpoints, and setup instructions, refer to the respective microservice README files.

## Technology Stack

- **Backend:** Java 25, Spring Boot
- **Frontend:** React (planned)
- **Database:** MySQL, MongoDB
- **Caching and Rate Limiting:** Redis
- **Messaging:** Apache Kafka
- **Build Tool:** Maven
- **Version Control:** Git and GitHub

## Repository Structure

```text
routix/
├── api-management-service/
├── smart-gateway-service/
├── analytics-service/

```

## Project Status

The three backend microservices have been implemented, with Kafka-based event communication connecting gateway traffic processing to analytics.

The React frontend is planned as the next development phase.

![Routix Overall Architecture](images/2_routix-overall-architecture.png)
