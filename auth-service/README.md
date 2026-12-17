# Auth Service

This service issues short-lived RS256 JWT access tokens and publishes the matching public key as a JWKS document.

## Endpoints
- `POST /api/auth/token` — accepts JSON `{"username":"...","password":"..."}`; returns a bearer access token.
- `GET /oauth2/jwks` — public RSA signing key set used by API Gateway.
- `GET /actuator/health` — health check.

## User provisioning
The Flyway migration creates `auth_user`. Provision users through a controlled administrative process; passwords must be BCrypt hashes. Do not store plaintext passwords or commit credentials. Example hash generation can be performed with Spring's BCryptPasswordEncoder in a trusted one-off admin utility.

## Signing keys
On first startup the service generates a 2048-bit RSA key pair under `JWT_KEY_DIRECTORY`. Persist this directory across container restarts and restrict access to the private key file. The public key is exposed through JWKS; the private key must never be published or committed. Back up the key directory securely.

Access tokens expire after 15 minutes by default. Refresh tokens, registration, account recovery, and key rotation administration are intentionally outside this initial implementation.
