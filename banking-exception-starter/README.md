# Banking Exception Starter

A reusable Spring Boot 3.5.x starter for consistent REST error responses in servlet-based services.

## Add the dependency

Publish this project to an artifact repository (for example, JFrog Artifactory), then add it to each service:

```groovy
dependencies {
    implementation 'com.example.banking:banking-exception-starter:0.1.0'
}
```

The starter includes Spring MVC and Bean Validation. Use it in Spring MVC services, not reactive WebFlux applications.

## Default response

```json
{
  "timestamp": "2026-12-14T10:30:00Z",
  "status": 400,
  "errorCode": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "path": "/api/files",
  "details": [
    {
      "field": "reportingPeriod",
      "message": "must not be blank"
    }
  ]
}
```

## Supported exceptions

- `ResourceNotFoundException` → 404 / `RESOURCE_NOT_FOUND`
- `BusinessException` → 400 / caller-provided error code
- Bean validation errors → 400 / `VALIDATION_ERROR`
- Constraint violations → 400 / `VALIDATION_ERROR`
- Malformed or missing JSON body → 400 / `INVALID_REQUEST_BODY`
- `ResponseStatusException` → corresponding HTTP status
- Unexpected exceptions → 500 / `INTERNAL_SERVER_ERROR`

Unexpected exceptions are logged with the stack trace, while the response hides internal exception details.

## Configuration and customization

Auto-configuration is enabled by default. Disable it in a service with:

```yaml
banking:
  exception:
    enabled: false
```

A service can provide its own `GlobalExceptionHandler` bean to back off the default configuration. Services can also add local advice for service-specific exceptions.

This starter handles exceptions raised through Spring MVC controller invocation. It does not handle authentication/authorization failures raised earlier in the Spring Security filter chain; configure an `AuthenticationEntryPoint` and `AccessDeniedHandler` for those.

## Local build

```bash
./gradlew clean build
```

The module targets Java 21 and Spring Boot 3.5.7 dependency versions.
