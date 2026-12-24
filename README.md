## MOUHSSINE Chaimae II-GLSID3
## ID OUAKSIM Halima II-BDCC3
## MOUTAWAKIL Latifa II-BDCC3

<div align="center">

# E-Banking Microservices Application

**A modular digital banking backend with an AI-powered assistant and multi-platform chatbot integrations.**

Built with Java, Spring Boot, Spring Cloud, Angular, and Spring AI.

[![Java](https://img.shields.io/badge/Java-Backend-orange?logo=openjdk)](https://www.java.com/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-Microservices-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-Distributed%20Systems-6DB33F?logo=spring&logoColor=white)](https://spring.io/projects/spring-cloud)
[![Angular](https://img.shields.io/badge/Angular-Frontend-DD0031?logo=angular&logoColor=white)](https://angular.dev/)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-AI%20Assistant-6DB33F?logo=spring&logoColor=white)](https://spring.io/projects/spring-ai)

</div>

---

## Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Frontend Preview](#frontend-preview)
- [Technology Stack](#technology-stack)
- [Core Services](#core-services)
  - [Customer Service](#1-customer-service)
  - [E-Bank Service](#2-e-bank-service)
  - [API Gateway](#3-api-gateway)
  - [Discovery Service](#4-discovery-service)
- [AI Banking Assistant](#ai-banking-assistant)
- [Telegram and Discord Integrations](#telegram-and-discord-integrations)
- [API Reference](#api-reference)
- [Getting Started](#getting-started)
- [Key Concepts](#key-concepts)
- [Possible Enhancements](#possible-enhancements)
- [Author](#author)

## Overview

This project explores a modular e-banking system built with **Spring Boot microservices**. It separates customer and account responsibilities into independent services, routes requests through a central API Gateway, and includes service discovery with **Netflix Eureka**.

The application also includes an **AI-powered banking assistant** exposed through a REST API, with conversation memory and chatbot integrations for **Telegram and Discord**. An Angular frontend provides a user-facing interface.

### Highlights

- Modular backend organized around independent Spring Boot services.
- REST APIs for customer and bank-account operations.
- Centralized routing through Spring Cloud Gateway.
- Service registration and discovery with Eureka.
- Interactive API documentation and testing with Swagger UI / OpenAPI.
- AI-powered natural-language banking assistant with conversation context.
- Telegram and Discord chatbot integrations.
- Angular frontend.

## Architecture

The application is composed of separate services with distinct responsibilities.

<img src="https://github.com/user-attachments/assets/cb13de80-47a3-4adf-aa23-7e47193521f4" alt="E-banking microservices architecture diagram" width="900" />

### Service overview

| Component | Port | Responsibility |
|---|---:|---|
| Customer Service | `8056` | Customer management and customer REST endpoints |
| E-Bank Service | `8057` | Bank-account operations and account REST endpoints |
| API Gateway | `9999` | Single entry point and request routing |
| Discovery Service (Eureka) | `8761` | Service registry and discovery dashboard |
| EbankChatbot | `8058` | AI assistant REST endpoint and conversation handling |
| Angular frontend | `4200`* | User interface, depending on local configuration |

<sub>*The frontend port may differ depending on the Angular development-server configuration.</sub>

### Typical request flow

1. A client interacts with the Angular frontend or calls an API.
2. Requests to the backend can pass through the API Gateway.
3. The gateway forwards a request to the relevant service based on its route configuration.
4. The Customer Service or E-Bank Service processes the request and returns a response.
5. Eureka provides service registration and discovery for components configured as Eureka clients.
6. The AI assistant handles natural-language requests through its chatbot endpoint and maintains conversation context using a conversation ID.

> **Configuration note:** Eureka-based discovery only applies to services configured as Eureka clients. The gateway's routing behavior depends on its current route configuration.

## Frontend Preview

The Angular frontend provides a visual interface for interacting with the application.

<div align="center">
  <img src="https://github.com/user-attachments/assets/09222510-c58d-4b44-a85f-31414effd6fc" alt="Angular e-banking frontend" width="850" />
</div>

<details>
<summary><strong>View additional frontend and bot interface screenshots</strong></summary>

### Angular application

<img src="https://github.com/user-attachments/assets/f4bc312f-fc38-4ce0-946f-983a890c6784" alt="Additional application interface screenshot" width="800" />

</details>

## Technology Stack

| Area | Technologies |
|---|---|
| Backend | Java, Spring Boot, Spring Web |
| Microservices and routing | Spring Cloud Gateway |
| Service discovery | Spring Cloud Netflix Eureka |
| AI assistant | Spring AI, language-model integration |
| Frontend | Angular |
| API documentation | Swagger UI / OpenAPI |
| Build and dependencies | Maven / Maven Wrapper |
| Database | H2, where configured |
| Chat platforms | Telegram Bot API, Discord bot integration |

## Core Services

### 1. Customer Service

Responsible for customer data and customer-related REST operations.

**Main components**
- `CustomerServiceApplication` ÔÇö application entry point.
- `Customer` ÔÇö customer domain entity.
- `CustomerService` ÔÇö customer business logic.
- `CustomerRestController` ÔÇö customer REST endpoints.

<details>
<summary><strong>View Customer Service implementation screenshots</strong></summary>

#### Project structure

<img src="https://github.com/user-attachments/assets/5ebe98ad-adf3-4b75-806c-2a984695a7c4" alt="Customer Service project structure" width="800" />

#### Application entry point

<img src="https://github.com/user-attachments/assets/e0592da1-95d2-494a-b600-bbeeca78dde4" alt="CustomerServiceApplication" width="800" />

#### Service layer

<img src="https://github.com/user-attachments/assets/ee367296-403d-4921-8609-b38346d7eac1" alt="CustomerService implementation" width="800" />

#### Customer entity

<img src="https://github.com/user-attachments/assets/212efd22-5af3-4ba8-adaf-015db8393bdc" alt="Customer entity" width="800" />

#### REST controller

<img src="https://github.com/user-attachments/assets/9efece32-33c2-44cc-9790-94f9707ca1c3" alt="Customer REST controller" width="800" />

</details>

#### Test the Customer API

```http
GET http://localhost:8056/customers
```

<img src="https://github.com/user-attachments/assets/1d4b00e9-27ea-4437-81dd-0ede03eab25c" alt="Customer API response" width="750" />

#### Swagger UI

When the service is running, open:

`http://localhost:8056/swagger-ui/index.html`

<details>
<summary><strong>View Swagger API test screenshots</strong></summary>

**GET ÔÇö Retrieve customers**

<img src="https://github.com/user-attachments/assets/2ab3d288-a382-48f9-a7cc-a2ff7127cded" alt="Swagger GET customers" width="800" />

**POST ÔÇö Create a customer**

<img src="https://github.com/user-attachments/assets/3c0d8a6f-76a2-4d6e-b984-ad2370fc7f36" alt="Swagger POST customers" width="800" />

**Additional endpoint test**

<img src="https://github.com/user-attachments/assets/9b89f424-5f90-48e3-bea0-4210a0370d68" alt="Customer endpoint test" width="800" />

</details>

### 2. E-Bank Service

Responsible for bank-account data and account-related REST endpoints. Keeping this functionality separate from customer management helps maintain clear service boundaries.

#### Project structure

<img src="https://github.com/user-attachments/assets/e9e9e7ae-46eb-4b44-b73b-4598b8146d2b" alt="E-Bank Service project structure" width="800" />

#### Application entry point

<img src="https://github.com/user-attachments/assets/52102ab3-8a65-4094-a5bb-86e0ab76b4e1" alt="EBankServiceApplication" width="800" />

#### Test the Account API

```http
GET http://localhost:8057/accounts
```

<img src="https://github.com/user-attachments/assets/28270e2e-5004-4dd5-b044-9533764a2fd3" alt="Bank accounts API response" width="750" />

### 3. API Gateway

The API Gateway acts as a central entry point and forwards incoming requests according to the configured routes.

**Benefits of this approach**
- One entry point for clients.
- Centralized request routing.
- A suitable place to integrate cross-cutting concerns such as authentication, logging, and monitoring.
- Potential support for load balancing when configured with service discovery and appropriate routing.

#### Gateway implementation

<img src="https://github.com/user-attachments/assets/993e2a05-e88e-43d6-930c-169891a721de" alt="API Gateway implementation" width="800" />

#### Gateway configuration

<img src="https://github.com/user-attachments/assets/91efdfce-0e87-4007-b3cf-523b955abdcc" alt="API Gateway application properties" width="750" />

#### Test through the gateway

```http
GET http://localhost:9999/accounts
```

<img src="https://github.com/user-attachments/assets/1d7be0bb-e170-4742-81b3-89c942f61480" alt="Accounts endpoint accessed through API Gateway" width="750" />

This endpoint demonstrates account access through the gateway rather than calling the E-Bank Service directly.

### 4. Discovery Service

The Discovery Service uses **Spring Cloud Netflix Eureka** to maintain a registry of services that are configured to register with it.

**Responsibilities**
- Maintain a registry of available service instances.
- Allow configured services to register.
- Provide a dashboard for inspecting registered services.
- Support service discovery for components configured to use Eureka.

#### Project structure

<img src="https://github.com/user-attachments/assets/2cef7924-fc09-47ad-924e-91223e8c049d" alt="Discovery Service project structure" width="800" />

#### Implementation

<img src="https://github.com/user-attachments/assets/216003e3-fc32-4779-a442-50725abbbb97" alt="Discovery Service implementation" width="800" />

#### Configuration

<img src="https://github.com/user-attachments/assets/59a3e21b-2586-48fd-a32b-3dc143385e02" alt="Discovery Service application properties" width="800" />

When Eureka is running, open the dashboard at:

`http://localhost:8761/`

> **Note:** The Customer Service, E-Bank Service, and API Gateway appear in the registry only when they are configured as Eureka clients and point to the correct Eureka server URL.

## AI Banking Assistant

The `EbankChatbot` module adds a conversational assistant to the banking application. It exposes an HTTP endpoint for user queries and supports conversation context through a `conversationId`.

### Main components

- **`EbanAiAgent`** ÔÇö manages the assistant's conversational logic and interaction with the language model.
- **`EbankChatbotController`** ÔÇö exposes the assistant through a REST endpoint.
- **Conversation memory** ÔÇö associates messages with a conversation ID to support contextual follow-up questions.

<details>
<summary><strong>View AI assistant implementation and API screenshots</strong></summary>

#### AI agent

<img src="https://github.com/user-attachments/assets/afa3568d-e9b7-4da6-ba66-47a6a979badd" alt="EbanAiAgent implementation" width="800" />

#### Chatbot controller

<img src="https://github.com/user-attachments/assets/13aebc79-847d-442e-99ed-7f62267da2b3" alt="EbankChatbotController implementation" width="800" />

#### Application properties

<img src="https://github.com/user-attachments/assets/ad48a193-65e0-4926-acd4-7bff713215fe" alt="EbankChatbot application properties" width="800" />

</details>

### Test the chatbot API

```http
GET http://localhost:8058/chat?query=Bonjour&conversationId=test-123
```

- `query` ÔÇö the user's message.
- `conversationId` ÔÇö an identifier used to associate messages with the same conversation.

<img src="https://github.com/user-attachments/assets/12236e20-fea3-4e00-8ac8-d39792b1533e" alt="Chatbot REST API response" width="750" />

Swagger UI is available locally at:

`http://localhost:8058/swagger-ui/index.html`

<details>
<summary><strong>View Swagger and conversation-memory tests</strong></summary>

#### Swagger UI

<img src="https://github.com/user-attachments/assets/2449e131-7c32-41d2-bb92-5e2e617cf85a" alt="EbankChatbot Swagger UI testing" width="800" />

#### Conversation memory

<img src="https://github.com/user-attachments/assets/dc4b49a4-8c7f-40fa-a40e-94ba598b53d8" alt="Testing chatbot conversation memory" width="800" />

#### Example conversation

<img src="https://github.com/user-attachments/assets/cae84571-822c-46b7-87e5-13969530d240" alt="EbankChatbot conversation example" width="800" />

</details>

## Telegram and Discord Integrations

The assistant is also connected to messaging platforms, allowing users to interact with the banking chatbot outside the web interface.

### Telegram

The Telegram bot is named **`Ebank004bot`**.

<div align="center">
  <img src="https://github.com/user-attachments/assets/6773e23a-f89b-4339-97ba-6e3ba3a3dcc5" alt="Ebank004bot Telegram conversation" width="650" />
</div>

<details>
<summary><strong>View additional Telegram and Discord integration screenshots</strong></summary>

<img src="https://github.com/user-attachments/assets/6c0b13ab-2412-4b63-af48-e1f931543e3f" alt="Chatbot messaging integration screenshot 1" width="750" />

<img src="https://github.com/user-attachments/assets/bc5487ff-5e66-4418-9bc5-70907e17545f" alt="Chatbot messaging integration screenshot 2" width="750" />

<img src="https://github.com/user-attachments/assets/28413b9e-a277-4464-b8c8-6d2532fe8364" alt="Chatbot messaging integration screenshot 3" width="750" />

</details>

These integrations demonstrate how the same assistant experience can be made accessible through different messaging channels. Bot credentials and API keys should be supplied through environment variables or local configuration and **must never be committed to the repository**.

## API Reference

The following local endpoints are documented in the current project setup.

| Service | Method | Endpoint | Purpose |
|---|---|---|---|
| Customer Service | `GET` | `http://localhost:8056/customers` | Retrieve customers |
| Customer Service | `POST` | `http://localhost:8056/customers` | Create a customer |
| E-Bank Service | `GET` | `http://localhost:8057/accounts` | Retrieve bank accounts |
| API Gateway | `GET` | `http://localhost:9999/accounts` | Retrieve accounts through the gateway |
| EbankChatbot | `GET` | `http://localhost:8058/chat?query=Bonjour&conversationId=test-123` | Send a message to the assistant |
| Eureka | `GET` | `http://localhost:8761/` | Open the discovery dashboard |

Swagger UI URLs:

- Customer Service: `http://localhost:8056/swagger-ui/index.html`
- EbankChatbot: `http://localhost:8058/swagger-ui/index.html`

These URLs use `localhost` and are intended for local development while the corresponding services are running.

## Getting Started

### Prerequisites

- A compatible JDK for the project.
- Maven or the included Maven Wrapper.
- An IDE such as IntelliJ IDEA or Visual Studio Code.
- Node.js and npm if running the Angular frontend.
- Required environment variables or local configuration for the AI provider and messaging bots.

### Start the backend services

Start each service from its own project directory. A typical startup order is:

1. **Discovery Service** ÔÇö port `8761`.
2. **Customer Service** ÔÇö port `8056`.
3. **E-Bank Service** ÔÇö port `8057`.
4. **API Gateway** ÔÇö port `9999`.
5. **EbankChatbot** ÔÇö port `8058`.

The discovery service should be started first if the other services are configured to register with Eureka.

Run a Spring Boot service with the Maven Wrapper:

**Linux / macOS**
```bash
./mvnw spring-boot:run
```

**Windows PowerShell**
```powershell
.\mvnw.cmd spring-boot:run
```

You can also run each service's main application class from your IDE.

### Start the Angular frontend

From the frontend project directory, install dependencies and start the development server:

```bash
npm install
npm start
```

If the project does not define an `npm start` script, use the script listed in its `package.json` (commonly `ng serve`).

### Configuration checklist

Before running the complete application:

- Confirm that each service uses the expected port.
- Check database configuration in `application.properties` or `application.yml`.
- Configure Eureka client URLs where service discovery is required.
- Supply AI-provider credentials through environment variables or a local, untracked configuration file.
- Configure Telegram and Discord bot credentials securely.
- Never commit API keys, bot tokens, passwords, or other secrets.

## Key Concepts

This project provides practical experience with:

- Microservices architecture and separation of responsibilities.
- REST API development with Spring Boot.
- API routing with Spring Cloud Gateway.
- Service registration and discovery with Eureka.
- API documentation and endpoint testing with Swagger UI.
- AI assistant integration and conversational memory.
- Integrating a backend assistant with Telegram and Discord.
- Connecting a frontend to backend APIs.

## Possible Enhancements

Potential next steps include:

- Add Spring Security and JWT-based authentication and authorization.
- Expand service-to-service communication with OpenFeign or REST clients where needed.
- Add centralized configuration with Spring Cloud Config.
- Containerize services using Docker and Docker Compose.
- Add automated unit and integration tests.
- Introduce centralized logging, monitoring, and health checks.
- Configure and test load balancing across service instances.
- Improve secret management and deployment automation.

## Author

**Chaimae Mouhssine**

- GitHub: [CHAIMAEMOUHSSINE](https://github.com/CHAIMAEMOUHSSINE)
- Repository: [ebanking-Microservice-application](https://github.com/CHAIMAEMOUHSSINE/ebanking-Microservice-application)

---

## 6. Credit Management, Security & Notifications (Parts 1, B, C, D, E)

This part implements the complete credit journey:

- **Credit microservice (`credit-service`)** with its own database, validation, references (`CR-2026-001`), Kafka events and MCP tools.
- **Angular client space** authenticated with **Keycloak** (login page, credit form with amount + duration only, own requests, notifications, secure Telegram association).
- **Telegram bot + MCP** where the client identity is never chosen by Angular or the bot: it comes from the Keycloak token (Angular) or from a one-time association code generated from the authenticated Angular session and sent to the bot (`/link CODE`).
- **Apache Kafka + `notification-service`**: the credit service publishes `CreditRequestCreated` and `CreditRequestDecided` events after DB commit (key = credit reference), and the notification service stores idempotent client notifications (unique `eventId`).
- **Advisor dashboard** with KPIs (pending, accepted, refused, average decision time), deposit-period filter, channel (Angular / Telegram), accept and refuse actions with a decision motif.

### 6.1 Credit Microservice (`credit-service`)

| Item | Value |
|---|---|
| Port | `8059` |
| Database | `jdbc:h2:mem:credit-db` (separate from `customer-db` and `accounts-db`) |
| Swagger UI | [http://localhost:8059/swagger-ui/index.html](http://localhost:8059/swagger-ui/index.html) |
| H2 Console | [http://localhost:8059/h2-console](http://localhost:8059/h2-console) — JDBC URL `jdbc:h2:mem:credit-db`, user `sa` |
| Gateway base URL | `http://localhost:9999/api/credits` (alias `/credits` kept) |
| MCP endpoint | `http://localhost:8059/mcp` (streamable HTTP) |

**Entity `CreditRequest`:** `id`, `reference` (`CR-YYYY-NNN`, unique), `customerId`, `customerName`, `creditType` (`PERSONAL`, `AUTO`, `MORTGAGE`, `BUSINESS` — defaults to `PERSONAL`), `amount`, `durationMonths`, `purpose` (defaults to `Demande de crédit`), `status` (`PENDING`, `APPROVED`, `REJECTED`), `source` (`WEB` = Angular, `TELEGRAM`), `createdAt`, `updatedAt`, `advisorName`, `advisorComment`, `decidedAt`.

**Endpoints**

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/credits` | `ROLE_CLIENT` | Create a request — **no `customerId` in the payload**: the client is resolved from the Keycloak JWT; status is forced to `PENDING` and source to `WEB` |
| `GET` | `/api/credits/me` | `ROLE_CLIENT` | The authenticated client's own requests |
| `GET` | `/api/credits/{id}` | Client (own only) or advisor | Get one request (403 if another client's request) |
| `GET` | `/api/credits/reference/{reference}` | Client (own only) or advisor | Get one request by reference (403 if another client's request) |
| `GET` | `/api/credits/customer/{customerId}` | Client (own id only) or advisor | Client's requests (403 for another client) |
| `PUT` | `/api/credits/{id}` | Owner (while `PENDING`) or advisor | Update a pending request |
| `GET` | `/api/credits?status=&customerId=` | `ROLE_CONSEILLER` | All requests (advisor dashboard) |
| `GET` | `/api/credits/statistics?from=&to=` | `ROLE_CONSEILLER` | `total`, `pending`, `approved`, `rejected`, `decidedCount`, `averageDecisionDays` |
| `PATCH` | `/api/credits/{id}/approve` | `ROLE_CONSEILLER` | Accept a `PENDING` request (`advisorName`, `comment` optional) |
| `PATCH` | `/api/credits/{id}/reject` | `ROLE_CONSEILLER` | Refuse a `PENDING` request (`comment` motif required) |
| `DELETE` | `/api/credits/{id}` | `ROLE_CONSEILLER` | Delete a request |
| `POST` | `/api/telegram/association-code` | `ROLE_CLIENT` | Generate a temporary single-use Telegram association code |
| `GET` | `/api/telegram/status` | `ROLE_CLIENT` | Current client's Telegram link status |
| `DELETE` | `/api/telegram/association` | `ROLE_CLIENT` | Remove the current client's Telegram association |
| Internal | `/api/internal/**` | `X-Bot-Api-Key` header | Bot-only endpoints (association + Telegram credit submission); 401 without the shared key |

**Validation and business rules**

- `customerId` is derived server-side: from the `customer_id` JWT claim when present, otherwise by looking up the customer with the verified `email` claim in **Customer-Service** (`GET /customers/by-email?email=...`). A `customerId` sent by Angular is ignored.
- `amount` required, between `100` and `10 000 000` MAD, at most 2 decimals.
- `durationMonths` required, between `6` and `360` months.
- `creditType` optional (`PERSONAL` by default); `purpose` optional, max 255 chars (`Demande de crédit` by default).
- Only `PENDING` requests can be updated/decided; otherwise `409 Conflict`. Refusing without a motif returns `400 Bad Request`.
- Errors use a consistent JSON body: `{ "timestamp", "status", "error", "message", "fieldErrors" }`.

Example client deposit (only amount and duration are sent by Angular):

```http
POST http://localhost:9999/api/credits
Authorization: Bearer <keycloak_access_token>
Content-Type: application/json

{
  "amount": 50000,
  "durationMonths": 36
}
```

The response contains `reference` (e.g. `CR-2026-008`), `status: "PENDING"`, `customerId` resolved from the token, and `source: "WEB"`. The reference is also used as the Kafka message key.

The service seeds demo requests on startup (`credit.seed.enabled=true` by default; set `false` to start empty).

### 6.2 Security — Keycloak, OIDC / OAuth 2.0 & Spring Security (Part D)

| Item | Value |
|---|---|
| Keycloak | `http://localhost:8080` (realm `ebank`, file `keycloak/ebank-realm.json`) |
| Realm roles | `ROLE_CLIENT`, `ROLE_CONSEILLER` |
| Angular client | `ebank-frontend` (public, Authorization Code + PKCE S256, redirect `http://localhost:4200/*`) |
| JWT validation | Spring Security OAuth2 Resource Server (`jwk-set-uri` + issuer validation) in `credit-service` and `notification-service` |

**Demo users** (created by `keycloak/ebank-realm.json`):

| Username | Password | Realm role | E-Bank client |
|---|---|---|---|
| `client1` | `client123` | `ROLE_CLIENT` | `customer_id=1` (Chaimae — Chaimae@gmail.com) |
| `client2` | `client123` | `ROLE_CLIENT` | `customer_id=2` (Halima — Halima@gmail.com) |
| `conseiller1` | `conseiller123` | `ROLE_CONSEILLER` | — (Conseiller Ebank) |

`client1`/`client2` carry a `customer_id` user attribute mapped into the access token by a Keycloak protocol mapper.

**Angular:** `angular-oauth2-oidc` handles OIDC discovery, Authorization Code + PKCE login, token storage and logout. A `/login` page redirects to Keycloak; every route is protected by guards (`clientGuard` for `/credits`, `/notifications`, `/bot`; `advisorGuard` for `/advisor`); an HTTP interceptor attaches `Authorization: Bearer <token>` to API calls; the navbar shows the links allowed for the current role.

**Backend:** route-level rules (`hasRole('CLIENT')` / `hasRole('CONSEILLER')`) are combined with business-level ownership checks in `CreditService` (`getCreditById`, `getCreditByReference`, `getCreditsByCustomer`, `updateCredit`) and in `notification-service` (`/api/notifications/me` only returns the authenticated client's notifications).

| Action | `ROLE_CLIENT` | `ROLE_CONSEILLER` |
|---|---|---|
| Deposit a credit request (`POST /api/credits`) | ✅ (own identity only) | ❌ 403 |
| See own requests (`/api/credits/me`, own id/reference) | ✅ | ✅ (any request) |
| See another client's request by id / reference / customer id | ❌ 403 | ✅ |
| List all requests & statistics | ❌ 403 | ✅ |
| Accept / refuse a request | ❌ 403 | ✅ |
| Consult own notifications | ✅ | ❌ 403 |
| Associate Telegram (generate code, status, unlink) | ✅ | ❌ 403 |

Example of enforced isolation: client A cannot read client B's request even by knowing its reference:

```http
GET http://localhost:9999/api/credits/reference/CR-2026-002
Authorization: Bearer <client1_token>   → 403 Forbidden
```

Configuration (`credit-service` and `notification-service`):

```properties
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEYCLOAK_JWK_SET_URI:http://localhost:8080/realms/ebank/protocol/openid-connect/certs}
ebank.security.issuer-uri=${KEYCLOAK_ISSUER_URI:http://localhost:8080/realms/ebank}
```

### 6.3 Angular Client Space (Part B.1)

| Route | Access | Description |
|---|---|---|
| `/login` | Public | Keycloak login page ("Se connecter avec Keycloak"), demo accounts and Keycloak availability message |
| `/credits` | `ROLE_CLIENT` | Credit form, own requests with reference/status/date, Telegram association card |
| `/notifications` | `ROLE_CLIENT` | Notifications for decided requests (`CreditRequestDecided` events) |
| `/advisor` | `ROLE_CONSEILLER` | Advisor dashboard with KPIs, period filter, list and decisions |
| `/accounts` | Authenticated | Existing accounts page |
| `/bot` | `ROLE_CLIENT` | Existing AI chat page |

**Credit form (`/credits`):** only three elements are required by the flow:

- **Montant du crédit (MAD)**
- **Durée en mois**
- Button **« Confirmer la demande »**

On submit, Angular calls `POST /api/credits` with `{ amount, durationMonths }`. The client identity is **not** sent by Angular: the backend reads it from the Keycloak token. The success message, the "Mes demandes" table and the advisor dashboard all display the generated **reference** (e.g. `CR-2026-011`) and the status (`En attente` / `Acceptée` / `Refusée`), the submission date and the advisor decision.

**Telegram association card:** clicking **« Associer Telegram »** calls `POST /api/telegram/association-code` and displays:

- an 8-character single-use code valid for 10 minutes (e.g. `WNYHGALW`),
- the direct bot link `https://t.me/Ebank004bot?start=CODE`,
- the instruction `/link CODE` for `@Ebank004bot`,
- buttons **« Actualiser le statut »** and **« Dissocier »**.

Once the client sends the code to the bot, refreshing the status shows the linked Telegram user id (`telegramUserId`) and the linked client.

### 6.4 Telegram Bot + MCP + Secure Association (Part B.2)

**Association from the authenticated Angular session**

1. The client logs into E-Bank through **Keycloak** in Angular.
2. In `/credits`, the client clicks **« Associer Telegram »**.
3. The backend (`credit-service`) generates a **temporary, single-use, 8-character code** valid for 10 minutes (`telegram_association_codes` table) and stores the E-Bank identity (`customerId`, `customerName`, `keycloakSubject`, `email`).
4. The client sends `/link CODE` (or clicks the deep link `https://t.me/Ebank004bot?start=CODE`) to the bot. The bot calls `POST /api/internal/telegram/associate` with the shared header `X-Bot-Api-Key`; the backend validates the code (exists, unused, not expired), consumes it and stores the mapping in `telegram_links` (`customerId` ↔ `telegramUserId` + Keycloak subject/email).
5. The chatbot therefore knows which E-Bank client the Telegram conversation belongs to. The bot's local file `ebank-bot/data/telegram-links.properties` is only a cache; the backend is the source of truth.

**Credit conversation (explicit confirmation required)**

```text
/credit
Bonjour Chaimae ! 👋
💳 Quel montant souhaitez-vous emprunter ? (entre 100 et 10 000 000 MAD)
> 50 000
💰 Montant : 50 000,00 MAD
📅 Sur combien de mois souhaitez-vous rembourser ? (entre 6 et 360 mois)
> 36 mois
Voici le récapitulatif de votre demande :
👤 Client : Chaimae (#1)
💰 Montant : 50 000,00 MAD
📅 Durée : 36 mois
Voulez-vous confirmer cette demande ?   [✅ Confirmer] [❌ Annuler]
> Oui, je confirme.
✅ Demande enregistrée
Votre référence : CR-2026-005
📌 Statut : PENDING (En attente)
...
Votre demande est en attente de traitement.
```

- If the client never confirms (or cancels, or closes the conversation), **nothing is sent to the credit microservice** and no request is stored. During the conversation the data only lives in bot memory; only the confirmed submission calls the credit service.
- The conversation resumes automatically after `/link CODE` if the client typed `/credit` while unlinked.

**Bot commands**

| Command | Description |
|---|---|
| `/start` | Welcome message + inline menu (or deep link `/start CODE` to associate) |
| `/link CODE` | Associate this Telegram account with the E-Bank client using the code generated in Angular |
| `/link` | Explain how to obtain the code in Angular and wait for the code |
| `/unlink` | Dissociate the Telegram account (backend + local cache) |
| `/credit` | Start a credit request (asks for amount, duration, recap, explicit confirmation) |
| `/mycredits` | List the linked client's requests with reference, amount, duration, status, date and advisor comment |
| `/cancel` | Cancel the current conversation |
| `/help` | List commands |

**MCP (Model Context Protocol)**

`credit-service` is an MCP server (`spring-ai-starter-mcp-server-webmvc`, streamable HTTP on `/mcp`) exposing these tools:

| MCP tool | Description |
|---|---|
| `submit_credit_request` | Submit a **confirmed** request to the credit microservice. Parameters: `telegramUserId`, `amount`, `durationMonths`, optional `creditType`/`purpose`, `confirmed`. Refuses if `confirmed != true`. The client is resolved from `telegramUserId` via `telegram_links` (never from a client-supplied id). |
| `get_all_credit_requests` | List all credit requests |
| `get_credit_requests_by_customer` | List a client's requests |
| `get_credit_requests_by_status` | Filter by `PENDING` / `APPROVED` / `REJECTED` |
| `get_credit_request_by_id` / `get_credit_request_by_reference` | Get one request |
| `approve_credit_request` / `reject_credit_request` | Accept/refuse a pending request (motif required for rejection) |

The bot's AI assistant (`EbankAIAgent`) also uses the MCP tools of **Customer-Service** and **E-Bank Service** (customers, accounts) and the credit tools above. Its system prompt requires reading real backend data through tools, showing a recap, and calling `submit_credit_request` only after explicit confirmation; the Telegram context provides `telegramUserId` and the linked client.

**Bot configuration** (`ebank-bot/src/main/resources/application.properties`):

```properties
# MCP servers (streamable HTTP; /mcp is appended automatically)
spring.ai.mcp.client.streamable-http.connections.customers.url=http://localhost:8056
spring.ai.mcp.client.streamable-http.connections.ebank.url=http://localhost:8057
spring.ai.mcp.client.streamable-http.connections.credit.url=http://localhost:8059

# Internal credit microservice calls
ebank.customer-service.url=http://localhost:8056
ebank.credit-service.url=http://localhost:8059
ebank.bot.api-key=${EBANK_BOT_API_KEY:ebank-bot-secret}
ebank.telegram.link-file=data/telegram-links.properties
```

### 6.5 Kafka Events & Notification Microservice (Part C)

```text
Angular / Telegram
       │  POST /api/credits (or internal Telegram endpoint)
       ▼
 credit-service ── DB commit ──► Kafka
                                 ├── credit-request-created  (key = reference)
                                 └── credit-request-decided  (key = reference)
                                              │
                                              ▼
                                   notification-service (group: notification-service)
                                              │  unique event_id
                                              ▼
                                   notifications-db (H2 file)
                                              │
                                              ▼
                                   Angular /notifications (ROLE_CLIENT)
```

**Events**

| Event | When | Topic | Kafka key |
|---|---|---|---|
| `CreditRequestCreated` | A credit request is created (Angular or Telegram) | `credit-request-created` | `reference` (e.g. `CR-2026-001`) |
| `CreditRequestDecided` | An advisor accepts or refuses a pending request | `credit-request-decided` | `reference` |

- Events are published **only after the database transaction commits** (`@TransactionalEventListener(phase = AFTER_COMMIT)` in `CreditEventPublisher`), so no event is emitted for a request that failed to persist.
- The Kafka message key is always the request **reference**.

Example event (`CreditRequestCreated`):

```json
{
  "eventId": "b18a41c5-3727-4de0-87dc-cbf7b5c5de6d",
  "eventType": "CreditRequestCreated",
  "reference": "CR-2026-001",
  "creditRequestId": 1,
  "clientId": "1",
  "customerId": 1,
  "customerName": "Chaimae",
  "amount": 50000.00,
  "durationMonths": 36,
  "creditType": "PERSONAL",
  "purpose": "Demande de crédit",
  "channel": "ANGULAR",
  "status": "PENDING",
  "createdAt": "2026-12-17T17:26:28.660724",
  "occurredAt": "2026-12-17T17:26:28.660724"
}
```

`CreditRequestDecided` contains the same identifying fields plus `status` (`APPROVED` / `REJECTED`), `advisorName`, `advisorComment` and `decidedAt`. `channel` is `ANGULAR` or `TELEGRAM`.

**`notification-service`** (port `8060`)

| Item | Value |
|---|---|
| Database | `jdbc:h2:file:./data/notifications-db` (file-based so notifications and dedupe survive restarts) |
| Consumer group | `notification-service` |
| Topics | `credit-request-decided` (only decision events create notifications) |
| API | `GET http://localhost:9999/api/notifications/me` (and `http://localhost:8060/api/notifications/me`) — `ROLE_CLIENT`, own notifications only |

How the constraints are satisfied:

1. **Listen to decision events:** `CreditEventConsumer` listens to `credit-request-decided` and parses the event JSON; `NotificationService` ignores `CreditRequestCreated` events and only creates notifications for `CreditRequestDecided`.
2. **Identify the client:** from `customerId`/`clientId` in the event; the notification is stored with that `customerId` and `/api/notifications/me` returns only the authenticated client's rows.
3. **Idempotency / no duplicates:** `notifications.event_id` has a **UNIQUE constraint** (`uk_notification_event_id`) and the service also checks `existsByEventId`. If Kafka delivers the same event twice (or concurrently), the second delivery is ignored (`Duplicate event ... ignored`). This was tested by publishing the same event payload twice.
4. **Consumer down then restarted:** consumer offsets are committed after record processing (`ack-mode=record`, auto-commit disabled) and `auto-offset-reset=earliest`; events published while `notification-service` is stopped are consumed when it restarts (`partitions assigned` → processed). Notifications stored before the restart remain available because the database is file-based.
5. **Client view in Angular:** `/notifications` displays the decision notifications (title, message, reference, motif/comment, date, amount).

Config (`notification-service/src/main/resources/application.properties`):

```properties
server.port=8060
spring.datasource.url=jdbc:h2:file:./data/notifications-db;DB_CLOSE_DELAY=-1
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
spring.kafka.consumer.group-id=notification-service
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.enable-auto-commit=false
spring.kafka.listener.ack-mode=record
ebank.kafka.topics.credit-decided=credit-request-decided
```

### 6.6 Advisor Dashboard (Part E)

Accessible at `/advisor` with `ROLE_CONSEILLER` (e.g. `conseiller1 / conseiller123`).

**KPIs (4 cards)**

- **En attente** — number of `PENDING` requests
- **Acceptées** — number of `APPROVED` requests
- **Refusées** — number of `REJECTED` requests
- **Délai moyen de décision** — average decision time in days:

  \[
  \text{Délai moyen} = \frac{\sum (\text{DateDécision} - \text{DateDépôt})}{\text{Nombre de demandes traitées}}
  \]

  Only decided requests (`APPROVED` / `REJECTED` with `decidedAt`) are included; pending requests are excluded. Displayed in French format (e.g. `1,2 j`), `—` when no request has been decided yet. The same calculation is exposed by `GET /api/credits/statistics?from=&to=`.

**Filters and list**

- **Période de dépôt:** `Du` / `Au` date inputs filter the KPIs and the list on the submission date (`createdAt`); a **Réinitialiser** button clears all filters.
- **Statut:** clickable KPI cards and pills (Toutes / En attente / Acceptées / Refusées) with counts.
- **List:** Référence, Client, Type / objet, Montant / durée, **Canal** (`Angular` or `Telegram`), Statut, Date de dépôt, Actions.
- **Actions:** **Accepter** and **Refuser** open a confirmation modal with a **Motif de décision** field (mandatory for refusal — validated client-side and server-side) and the advisor name (defaults to the Keycloak name). The decision is then visible in the client space, via `/mycredits` in Telegram and in the client's notifications.

### 6.7 Screenshots — Angular UI & Telegram

All screenshots below were captured from the running application (Keycloak + Angular + credit-service + notification-service + Telegram bot `@Ebank004bot`) during the end-to-end scenario. The files are stored in [`docs/screenshots/`](docs/screenshots/).

**Angular UI (purple theme)**

| Login — Keycloak (OIDC / OAuth 2.0) | Espace client — `/credits` |
|---|---|
| ![Login page with Keycloak](docs/screenshots/01-login.png) | ![Client dashboard](docs/screenshots/02-client-dashboard.png) |

| Association Telegram — code temporaire | Tableau de bord conseiller — `/advisor` |
|---|---|
| ![Telegram association code in Angular](docs/screenshots/03-telegram-association-code.png) | ![Advisor dashboard](docs/screenshots/04-advisor-dashboard.png) |

| Conseil — demandes traitées (accepter / refuser) | Espace client — notifications `/notifications` |
|---|---|
| ![Advisor dashboard after decisions](docs/screenshots/05-advisor-after-decisions.png) | ![Client notifications](docs/screenshots/06-client-notifications.png) |

**Telegram bot (`@Ebank004bot`) — association sécurisée et demande de crédit confirmée**

| Association du compte avec le code généré dans Angular (`/link CODE`) | Récapitulatif + confirmation explicite (Confirmer / Annuler) |
|---|---|
| ![Telegram account linked](docs/screenshots/07-telegram-link.png) | ![Telegram credit recap and confirmation buttons](docs/screenshots/10-telegram-credit-recap.png) |

| Le bot demande le montant | Le bot demande la durée | Demande enregistrée — référence + statut |
|---|---|---|
| ![Telegram asks for amount](docs/screenshots/08-telegram-credit-amount.png) | ![Telegram asks for duration](docs/screenshots/09-telegram-credit-duration.png) | ![Telegram request registered with reference and PENDING status](docs/screenshots/11-telegram-credit-confirmed.png) |

> The Telegram conversation starts with `/link CODE` (code generated from the authenticated Angular session), then `/credit` collects the amount and duration, displays the recap, waits for **explicit confirmation** (`✅ Confirmer` or « oui »), and only then calls the credit microservice — returning the generated reference (e.g. `CR-2026-007`) and the `PENDING (En attente)` status.

### 6.8 Running the Full Stack & End-to-End Scenario

**Infrastructure (Kafka + Keycloak)** — either with Docker Compose:

```bash
docker compose up -d
```

- Kafka: `localhost:9092` (KRaft, topics auto-created by the services)
- Keycloak: `http://localhost:8080` with the `ebank` realm, roles, users and the `ebank-frontend` client imported from `keycloak/ebank-realm.json` (admin console: `admin` / `admin`)

or manually: start Keycloak 26+ in dev mode on port `8080` and import `keycloak/ebank-realm.json` (Admin console → Import realm, or `kcadm`/Admin REST API), and start a Kafka broker on `localhost:9092`.

**Services / startup order**

1. **Keycloak** (`8080`) and **Kafka** (`9092`)
2. **Customer Service** — `8056`
3. **E-Bank Service** — `8057`
4. **Credit Service** — `8059` (needs Customer-Service for client validation and Keycloak for JWT validation)
5. **Notification Service** — `8060` (Kafka consumer + notifications DB)
6. **API Gateway** — `9999` (routes `/api/credits/**`, `/api/telegram/**` → `8059`; `/api/notifications/**` → `8060`; plus customers/accounts/bot routes)
7. **Angular frontend** — `npm install && npm start` in `angular-front/angular-front` → `http://localhost:4200`
8. **Telegram bot** — `ebank-bot` on port `8058` with profile `local` or environment variables (`TELEGRAM_TOKEN`, `DISCORD_TOKEN`, `GEMINI_API_KEY`)

```powershell
# from each Spring Boot service directory
.\mvnw.cmd spring-boot:run
```

Useful environment variables (defaults in brackets):

| Variable | Used by | Default |
|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | credit-service, notification-service | `localhost:9092` |
| `KEYCLOAK_JWK_SET_URI` | credit-service, notification-service | `http://localhost:8080/realms/ebank/protocol/openid-connect/certs` |
| `KEYCLOAK_ISSUER_URI` | credit-service, notification-service | `http://localhost:8080/realms/ebank` |
| `EBANK_BOT_API_KEY` | credit-service, ebank-bot | `ebank-bot-secret` |
| `TELEGRAM_BOT_USERNAME` | credit-service (deep link) | `Ebank004bot` |

**Expected end-to-end scenario**

1. Open `http://localhost:4200` → redirected to `/login`. Log in with **`client1 / client123`** (Keycloak).
2. In **`/credits`**, enter **Montant du crédit** `27500` and **Durée en mois** `24`, click **« Confirmer la demande »**. Angular calls `POST /api/credits`; the request is stored with the client id from the Keycloak token (e.g. `CR-2026-011`, status `En attente`). No client selector or `customerId` is sent.
3. In the **Associer Telegram** card, click **« Associer Telegram »** → an 8-character code and a `https://t.me/Ebank004bot?start=CODE` link are shown.
4. In Telegram (`@Ebank004bot`), send `/link CODE` (or click the link, which sends `/start CODE`). The bot confirms the association (`Compte lié avec succès — Chaimae (#1)`). Back in Angular, click **« Actualiser le statut »** → the linked Telegram user id is displayed.
5. In Telegram, send `/credit`, enter `50000`, then `36` (or `36 mois`): the bot displays the recap and asks for confirmation. **Before confirmation nothing is stored.** Send `Oui, je confirme` (or press ✅ Confirmer) → the bot replies **« Demande enregistrée — Votre référence : CR-2026-xxx — PENDING (En attente) — Votre demande est en attente de traitement. »**.
6. Log out, then log in as **`conseiller1 / conseiller123`** → `/advisor`. The dashboard shows the KPIs (**En attente / Acceptées / Refusées / Délai moyen de décision**), the period filter, and **both** requests (the Angular one labelled `Angular` and the Telegram one labelled `Telegram`). Accept one and refuse the other with a motif.
7. Log back in as `client1` → `/notifications`: the two decisions appear (`acceptée` / `refusée` with the motif). `/credits` shows the same statuses and comments; `/mycredits` in Telegram shows them too.
8. Isolation check: `client2` (or any other client) receives `403 Forbidden` when requesting another client's request by id, reference or customer id.

### 6.9 Tests

```powershell
# Credit microservice: unit + WebMVC/security + REST integration tests (JWT roles, ownership, association code, Kafka publisher, statistics)
cd credit-service
.\mvnw.cmd test

# Notification microservice: consumer, idempotency (unique eventId), REST security tests
cd ..\notification-service
.\mvnw.cmd test

# Telegram bot: conversation flow + secure internal HTTP client tests (no Telegram network needed)
cd ..\ebank-bot
.\mvnw.cmd "-Dtest=CreditBotFlowTest,HttpBankApiClientTest" test

# Optional live end-to-end Telegram flow (needs Keycloak 8080 + credit-service 8059 + Kafka 9092 running)
$env:EBANK_E2E = "true"
.\mvnw.cmd "-Dtest=TelegramCreditE2EIT" test
Remove-Item Env:EBANK_E2E

# Angular production build
cd ..\angular-front\angular-front
npm run build
```
