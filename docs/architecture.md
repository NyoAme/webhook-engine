# Architecture

The target system accepts events through a Spring Boot API, stores event and outbox records atomically in PostgreSQL, and publishes accepted events to Kafka. Go workers deliver events to tenant endpoints. Redis is reserved for rate limiting and fast deduplication. A React console will expose delivery history and replay controls in a later phase.

Phase 1 establishes the API contract and local PostgreSQL, Redis, and Kafka dependencies. It does not yet include a running API, database migrations, or delivery workers.

The idempotency key is planned to be scoped per tenant. Repeating a request with the same key and body should return the original acceptance result without creating another event. Reusing the key with a different body should return a conflict. The persistence design and behavior remain to be implemented and tested.
