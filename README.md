# Webhook Engine

Webhook Engine is a learning project for reliable, tenant-aware event delivery. The planned system uses a Spring Boot control plane, PostgreSQL outbox, Kafka transport, Go dispatcher, and a React operations console.

The repository is scaffolded for Phase 1. It contains the initial API contract and local dependency stack; application behavior and migrations have not been implemented yet.

## Prerequisites

- Java 21, Go 1.27, Node.js 26, and pnpm 12 through mise
- Docker Engine with the Docker Compose plugin
- mise

Run `mise trust` and `mise install` from the repository root to install the pinned toolchains. Start the Phase 1 dependencies with `make up` and stop them with `make down`.

## Project layout

- `contracts/`: API contract
- `services/control-plane/`: Spring Boot API and persistence
- `services/dispatcher/`: Go delivery worker
- `web/`: React operations console
- `loadtest/`: load-test fixtures and runner
- `deploy/`: local dependency stack
- `docs/`: architecture and failure notes

The project plan defines the implementation phases and their exit gates in the workspace `Plans/webhook_engine_implementation_plan.md`.
