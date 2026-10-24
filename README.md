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
- `CustomerServiceApplication` — application entry point.
- `Customer` — customer domain entity.
- `CustomerService` — customer business logic.
- `CustomerRestController` — customer REST endpoints.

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

**GET — Retrieve customers**

<img src="https://github.com/user-attachments/assets/2ab3d288-a382-48f9-a7cc-a2ff7127cded" alt="Swagger GET customers" width="800" />

**POST — Create a customer**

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

- **`EbanAiAgent`** — manages the assistant's conversational logic and interaction with the language model.
- **`EbankChatbotController`** — exposes the assistant through a REST endpoint.
- **Conversation memory** — associates messages with a conversation ID to support contextual follow-up questions.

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

- `query` — the user's message.
- `conversationId` — an identifier used to associate messages with the same conversation.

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

1. **Discovery Service** — port `8761`.
2. **Customer Service** — port `8056`.
3. **E-Bank Service** — port `8057`.
4. **API Gateway** — port `9999`.
5. **EbankChatbot** — port `8058`.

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
