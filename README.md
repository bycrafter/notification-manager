# notification-manager

## ⚡ Quick Start / Full System Run

> **To build and run the entire system** (all microservices and infrastructure together), do **NOT** start this service in isolation. Instead:
>
> 1. Navigate to the **`crafter-infra`** repository.
> 2. Run the following scripts **in this exact order**:
>
> ```bash
> ./docker-image-build.sh
> ./start-infra.sh
> ```
>
> This builds the Docker images for every microservice and starts the full infrastructure stack (Kafka, MongoDB, and all dependent services), including `notification-manager`.
>
> The instructions below are for running/developing **this service in isolation** only.

---

## Project Description

`notification-manager` is a reactive, event-driven microservice responsible for **asynchronous email notification delivery**.

It listens to domain events published by upstream services (e.g. `conference-manager`) on a Kafka topic, resolves the appropriate email template based on the event type, renders an HTML email, and dispatches it via SMTP. Every processed event is persisted to MongoDB as a `NotificationLog`, recording its delivery status (`PENDING`, `SUCCESS`, `FAILED`) and enforcing **idempotency** through a unique index on the publisher-generated `eventId`, guaranteeing that the same event is never delivered twice.

Supported event types include:
- `USER_CREATED`
- `CONFERENCE_CREATED` / `CONFERENCE_UPDATED` / `CONFERENCE_CANCELLED`
- `SLOT_REQUEST_CREATED` / `SLOT_REQUEST_RESOLVED`

## Architecture & Tech Stack

| Concern              | Technology                                                 |
|-----------------------|-------------------------------------------------------------|
| Language / Runtime    | Java 25                                                     |
| Framework             | Spring Boot 4.1.0, Spring WebFlux / Project Reactor         |
| Messaging             | Spring Kafka (`@KafkaListener`)                              |
| Persistence           | Spring Data MongoDB (Reactive)                              |
| Email                 | Jakarta Mail / `JavaMailSender` (SMTP), HTML templates       |
| Secrets Management    | Spring Cloud AWS Secrets Manager                            |
| Build                 | Maven (multi-module, via `./mvnw` wrapper)                  |
| Containerization      | Docker (`eclipse-temurin:25-jre-alpine`)                     |

### Module structure

```
notification-manager/
├── notification-manager-bom/        # Bill of Materials (dependency management)
├── notification-manager-data/       # MongoDB entities & reactive repositories
├── notification-manager-service/    # Business logic, mappers, email templating, idempotency
├── notification-manager-consumer/   # Kafka event listener
└── notification-manager-app/        # Executable Spring Boot bootstrapper
```

## Prerequisites

To run this service **standalone** for local development, make sure you have:

- **Java 25** (JDK)
- **Maven** — no local install required, use the bundled `./mvnw` wrapper
- **Docker** (for building/running the standalone image; Compose orchestration is handled by `crafter-infra`, not this repo)
- A running **Kafka** broker (`localhost:9092` by default)
- A running **MongoDB** instance (`localhost:27017` by default)
- An **SMTP account** (e.g. a Gmail address with an [App Password](https://support.google.com/accounts/answer/185833))

> For the full system with all dependencies wired up automatically, use the **Quick Start** section above instead.

## Environment Variables

Copy `.env.example` to `.env` and fill in the required values before running locally:

```bash
cp .env.example .env
```

| Variable                     | Description                                                       |
|------------------------------|---------------------------------------------------------------------|
| `MONGO_USERNAME`             | Non-root MongoDB application user (created by the mongo-init script) |
| `MONGO_PASSWORD`             | Password for the MongoDB application user                          |
| `SENDER_EMAIL`               | SMTP account/email address used as the sender                       |
| `SENDER_EMAIL_APP_PASSWORD`  | SMTP app password for the sender account                            |

These map to the following `application.yml` properties (interpolated from the environment):

- `mail.username` / `mail.password` / `mail.host` / `mail.port` — SMTP credentials, resolved programmatically by `MailSecretsConfig`.
- `spring.mongodb.uri` — built from `mongo_username` / `mongo_password`.
- `spring.kafka.bootstrap-servers` — Kafka broker address (defaults to `localhost:9092`).

> **Note:** in non-local environments, SMTP credentials are instead resolved from **AWS Secrets Manager** (`spring.config.import: aws-secretsmanager:...`). Do **not** add `spring.mail.*` properties directly to `application.yml` — see `MailSecretsConfig` for details.

## Local Development Setup

1. **Build the project** (from the repository root):

   ```bash
   ./mvnw clean install
   ```

2. **Run the application** using the Spring Boot Maven plugin:

   ```bash
   ./mvnw -pl notification-manager-app spring-boot:run
   ```

   Or, package and run the executable jar directly:

   ```bash
   ./mvnw -pl notification-manager-app -am package -DskipTests
   java -jar notification-manager-app/target/notification-manager-app-0.0.1-SNAPSHOT.jar
   ```

The service starts on **port `8095`**.

### Running with Docker

This repository only provides the `Dockerfile` used to build the standalone image for this service. The application image is built from an already-compiled jar (not built inside the container), since the private parent BOM is resolved from the local Maven cache / GitHub Packages on the host:

```bash
./mvnw -pl notification-manager-app -am package -DskipTests
docker build -t notification-manager .
```

> **Docker Compose orchestration lives in `crafter-infra`, not in this repository.** There is no `docker-compose.yml` here. Building the image standalone via `docker build` above is useful for quick local checks, but it is **not** wired into any compose stack — the actual multi-container orchestration (Kafka, MongoDB, and all microservices, including this one) is fully managed by the `crafter-infra` repository's `./docker-image-build.sh` and `./start-infra.sh` scripts, as described in the **Quick Start** section at the top of this document.

## Running Tests

```bash
./mvnw test
```

## API / Integration Notes

- **Kafka topic:** `notification-events` (configurable via `notification-manager.kafka.consumer.topic`)
- **Consumer group:** `notification-manager`
- **MongoDB collection:** `notification_logs`, unique index on `eventId` for idempotency
