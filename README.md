# Banking File Platform — starter

This ZIP contains three small, separate applications:

- **slam-service**: receives a CSV, performs basic checks, stores the original file in S3Mock, records an audit row in `slam_db`, and publishes a Kafka event.
- **etl-service**: consumes the event, downloads the CSV from S3Mock, counts data rows (excluding the header), and records the result in `etl_db`.
- **file-upload-ui**: React/Vite upload screen.

## Existing infrastructure required

Keep your Docker Compose infrastructure running:
- MySQL: `localhost:3306`
- Kafka: `localhost:9092`
- S3Mock: `http://localhost:9090`
- S3 bucket: `banking-file-platform`

The apps expect:
- `slam_db`, user `slam_user`, password `SlamLocal_123`
- `etl_db`, user `etl_user`, password `EtlLocal_123`

If your local passwords or bucket name differ, update each service's `src/main/resources/application.yml`.

## Requirements

- Java 21
- Node.js and npm
- IntelliJ IDEA (or another Gradle-capable IDE)

Open/import `slam-service` and `etl-service` as separate Gradle projects. No Gradle wrapper is included; use IntelliJ's Gradle integration or an installed Gradle.

## Start the applications

1. Run `EtlServiceApplication` from `etl-service` (port 8102).
2. Run `SlamServiceApplication` from `slam-service` (port 8101).
3. In `file-upload-ui`, run `npm install`, then `npm run dev`.
4. Open `http://localhost:5173`.

Upload `sample.csv` with reporting period `202612`. Start ETL before uploading so it consumes the event.

Health endpoints:
- `http://localhost:8101/actuator/health`
- `http://localhost:8102/actuator/health`

## Simplifications and limitations

This is a learning starter, not production-ready:
- CSV validation checks extension, non-empty content and reporting-period format only. Header and business validation are not implemented.
- SLAM publishes directly to Kafka after S3 upload and the audit insert. The transactional outbox is intentionally deferred.
- S3, MySQL and Kafka operations are not one atomic transaction; recovery/reconciliation is not implemented.
- ETL counts non-empty data rows after the header; it does not transform or persist individual business records.
- The ETL table has a unique `file_id` as a basic duplicate guard, but robust idempotency, retries and failure recovery are not implemented.
- Local credentials are placeholders. Do not use them outside local development.
- Applications run locally from IntelliJ/npm for now. Dockerfiles and app Compose services will be added later.
