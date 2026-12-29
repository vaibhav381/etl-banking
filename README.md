# Banking File Platform

A local learning platform with three independently runnable applications:

- **SLAM service** accepts CSV uploads, stores the original file in S3-compatible storage, writes an audit record, and publishes a Kafka event.
- **ETL service** consumes the event, downloads the file, counts non-empty data rows (excluding the header), and records the processing result.
- **File upload UI** is a React/Vite screen that calls the SLAM API.

## Architecture

```text
React UI (5173)
   |
   | multipart/form-data
   v
API Gateway (8085)
   |---- /api/slam/** -> SLAM service (8101)
   |                     |---- S3Mock: original CSV
   |                     |---- MySQL slam_db: file_audit
   |                     +---- Kafka: file-upload-events
   |
   +---- /api/etl/** ---> ETL service (8102)
                          |---- S3Mock: download CSV
                          +---- MySQL etl_db: etl_file
```

## Prerequisites

- Docker Desktop with Linux containers and Docker Compose
- Java 21 or later (the ETL Gradle toolchain is currently set to Java 22; use a JDK 22 installation for that project)
- Node.js 20+ and npm
- IntelliJ IDEA with the Gradle plugin enabled
- Git

The Java applications are run from IntelliJ or Gradle on the host. Their local configuration therefore uses `localhost` endpoints. The Compose network hostnames are only for containers communicating with each other.

## 1. Configure and start infrastructure

From the repository root:

```bash
cp infrastructure/.env.example infrastructure/.env
```

Edit `infrastructure/.env` and set local passwords. The values must match the credentials supplied to the applications (or override the applications' environment variables):

```env
MYSQL_ROOT_PASSWORD=LocalRoot_123
SLAM_DB_PASSWORD=SlamLocal_123
ETL_DB_PASSWORD=EtlLocal_123
GRAFANA_ADMIN_USER=admin
GRAFANA_ADMIN_PASSWORD=change_this_local_password
```

Start MySQL, Kafka, Kafka UI, and S3Mock:

```bash
cd infrastructure
docker compose up -d
docker compose ps
```

Wait until MySQL and Kafka are healthy. Useful local dashboards/endpoints:

- Kafka UI: http://localhost:8080
- API Gateway: http://localhost:8085
- S3Mock API: http://localhost:9090
- MySQL: localhost:3306
- Kafka (host applications): localhost:9092
- Grafana: http://localhost:3000 (local default login: `admin` / `admin`; change it after first login)
- Prometheus: http://localhost:9091
- Jaeger: http://localhost:16686

The MySQL initialization script creates `slam_db`, `etl_db`, and their application users on the first initialization of the MySQL data volume. **Do not run `docker compose down -v` unless you intend to delete the local database and Kafka/S3Mock volumes.** If the MySQL volume already exists, changing the initialization script does not rerun it.

## 2. Build the Java services

Open the repository root in IntelliJ and ensure both `slam-service` and `etl-service` are linked as Gradle projects.

Run the Gradle `build` task for each project, or from Git Bash at the repository root:

```bash
(cd slam-service && bash gradlew clean build)
(cd etl-service && bash gradlew clean build)
```

On Windows Command Prompt use `gradlew.bat` instead of `bash gradlew`. The Gradle wrapper is included in both Java projects.

## 3. Start API Gateway

The gateway runs in Docker Compose on port 8085. SLAM and ETL are still run on the host from IntelliJ/Gradle. The gateway container reaches those host processes through Docker Desktop's `host.docker.internal` address.

Start or rebuild the gateway:

```bash
cd infrastructure
docker compose up -d --build api-gateway
docker compose logs -f api-gateway
```

Check the gateway health endpoint:

- http://localhost:8085/actuator/health

The gateway exposes these routes:

- `POST /api/slam/files` -> SLAM `POST /api/files`
- `/api/etl/**` -> the same path on ETL

The Vite UI uses `VITE_API_BASE_URL` (default `http://localhost:8085`). Copy `file-upload-ui/.env.example` to `file-upload-ui/.env.local` only if you need to override that default.

## 4. Start SLAM service

Run `SlamServiceApplication` from IntelliJ, or:

```bash
cd slam-service
bash gradlew bootRun
```

At startup, Flyway creates the `file_audit` table and SLAM ensures the configured S3 bucket exists. The Kafka topic is declared with three partitions and replication factor one.

Check:

- http://localhost:8101/actuator/health

## 5. Start ETL service

In a separate terminal, run `EtlServiceApplication`:

```bash
cd etl-service
bash gradlew bootRun
```

At startup, Flyway creates the `etl_file` table and the Kafka listener joins consumer group `etl-service`.

Check:

- http://localhost:8102/actuator/health

Start ETL before uploading a file so the consumer is ready to process the event.

## 6. Start the React UI

In a third terminal:

```bash
cd file-upload-ui
npm install
npm run dev
```

Open http://localhost:5173.

Choose a CSV file, a valid reporting period (YYYYMM, month 01-12), and a submission type (BSST, CARDS, or MORTGAGE). The UI sends the multipart request through the gateway to `POST http://localhost:8085/api/slam/files`, which rewrites it to the existing SLAM endpoint `POST /api/files`.

You can also test the API without the UI:

```bash
curl -i -X POST http://localhost:8085/api/slam/files \
  -F "file=@sample.csv" \
  -F "reportingPeriod=202612" \
  -F "submissionType=BSST"
```

## 7. Verify the end-to-end flow

A successful upload response includes a `fileId`. Verify the corresponding records in DBeaver or a MySQL client.

SLAM audit:

```sql
SELECT file_id, file_name, reporting_period, submission_type,
       bucket_name, object_key, status, created_at
FROM slam_db.file_audit
ORDER BY id DESC;
```

ETL result:

```sql
SELECT file_id, file_name, reporting_period, status,
       records_processed, error_message, created_at, updated_at
FROM etl_db.etl_file
ORDER BY id DESC;
```

For the supplied `sample.csv`, the expected result is `COMPLETED` with **3** processed data rows (the header is excluded).

In Kafka UI, open the `file-upload-events` topic and inspect the record. Its JSON value contains `fileId`, `fileName`, `reportingPeriod`, `bucket`, and `objectKey`.

The uploaded object is stored in the S3Mock bucket `banking-file-platform`, under a key shaped like `<reportingPeriod>/<fileId>/<fileName>`.

## Configuration overrides

Both services support environment-variable overrides so local defaults are not required in other environments:

- `SERVER_PORT`
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `KAFKA_BOOTSTRAP_SERVERS`
- `S3_ENDPOINT`, `S3_REGION`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET`

ETL additionally supports `KAFKA_CONSUMER_GROUP`.

The defaults in `application.yml` are for local development only. Do not use the sample credentials outside a local environment.

## Troubleshooting

- **MySQL connection refused:** confirm the MySQL container is healthy and port 3306 is available.
- **Access denied / Flyway migration fails:** check the database users and passwords. The MySQL init script only runs when the data volume is first created.
- **Kafka connection refused:** confirm Kafka is healthy and host applications use `localhost:9092` (not `kafka:29092`).
- **Bucket not found:** check S3Mock is available at port 9090 and that SLAM startup completed its bucket initialization.
- **Gateway cannot reach SLAM/ETL:** confirm both Java services are running on the host ports 8101 and 8102. The Compose gateway uses `host.docker.internal` to reach them.
- **Browser CORS error:** keep the Vite UI on port 5173; the gateway allows that local origin.
- **ETL row is FAILED:** inspect `error_message` in `etl_db.etl_file` and the ETL application logs.

## Current scope and known limitations

This is a learning starter, not production-ready:

- CSV checks cover file presence, extension, and valid YYYYMM period only; there is no header/schema or business validation.
- The file is uploaded to S3 and audited in MySQL before Kafka publishing. These operations are not one distributed transaction. If Kafka publishing fails, the file and audit row remain and require manual reconciliation.
- A transactional outbox, robust retry/DLQ policy, and automated recovery are not included yet.
- ETL counts non-empty data lines after the header; it does not transform or persist individual business records.
- The ETL unique `file_id` is a basic duplicate guard, not full idempotent processing.
- Files are currently read into memory by the upload endpoint; large-file streaming is not implemented.
- S3Mock is for local integration testing, not production object storage.
- The SLAM and ETL Java services are currently run on the host; the gateway is containerized. Containerizing SLAM and ETL and adding deployment pipelines are future work.
