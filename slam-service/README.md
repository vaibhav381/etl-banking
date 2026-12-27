# SLAM Service

## Transactional outbox

File upload metadata and its `FILE_UPLOADED` event are written in one MySQL transaction:

- `file_audit` records the uploaded file.
- `outbox_event` stores the serialized event with status `PENDING`.

A scheduled publisher claims pending rows using `SELECT ... FOR UPDATE SKIP LOCKED`, publishes them to Kafka, and marks them `PUBLISHED` after Kafka acknowledges the send. Failed sends are returned to `PENDING` with exponential backoff. A lease allows events claimed by a process that crashes to be retried after the lease expires.

Delivery is at-least-once, not exactly-once. If Kafka acknowledges an event and the publisher crashes before updating the outbox row, the event can be published again. Consumers must therefore be idempotent using the event ID (or another stable business idempotency key).

Configuration:

| Property | Default | Environment variable |
|---|---:|---|
| `app.outbox.poll-interval-ms` | 1000 | `OUTBOX_POLL_INTERVAL_MS` |
| `app.outbox.batch-size` | 20 | `OUTBOX_BATCH_SIZE` |
| `app.outbox.lock-duration-seconds` | 300 | `OUTBOX_LOCK_DURATION_SECONDS` |

The S3 upload occurs before the MySQL transaction. If the database transaction fails after S3 succeeds, an orphaned S3 object may remain; object cleanup/compensation is a separate concern.
