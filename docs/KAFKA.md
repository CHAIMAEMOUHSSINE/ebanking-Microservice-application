# Kafka & notifications

- credit-service publishes `CreditRequestCreated` and `CreditRequestDecided` events after the database commit, with the credit reference (`CR-YYYY-NNN`) as Kafka key.
- `notification-service` (port `8060`) consumes `credit-request-decided`, stores idempotent client notifications (unique `event_id`) in `notification-service/data/notifications-db` and exposes `GET /api/notifications/me`.
- Docker Compose: `docker compose up -d kafka` (plus `keycloak` for the complete stack).