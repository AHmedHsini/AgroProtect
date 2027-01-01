# AgroProtect: agricultural micro-insurance platform

AgroProtect is a team project from the FinTech engineering programme at ESPRIT (Tunis). It explores financial services for small farms: micro-insurance, farm credit, investment, a marketplace and agricultural scoring.

The `main` branch contains the **identity service**, the **claims and indemnities service** and the **face recognition microservice**. The other modules are on the team's branches.

## My part (Ahmed Hsini)

- **Identity and access:** registration, login with JWT and refresh tokens, one-time codes, email verification, password reset, roles, sessions and audit logs.
- **Claims and indemnities:** the workflow from a farmer's claim to its decision and payout record.
- **Biometric login:** a Python FastAPI microservice that extracts and compares face embeddings, called from the Spring Boot application.

## How a claim moves

```mermaid
flowchart LR
    A[Declared] --> B[Under evaluation]
    B -->|expert or admin| C[Validated]
    B -->|expert or admin| D[Refused]
    C -->|admin| E[Indemnity pending]
    E -->|admin| F[Paid]
    E -->|admin| G[Cancelled]
```

Farmers see only their own claims. Experts and administrators see all of them. The services check each status change. For example, an indemnity that is no longer pending cannot be cancelled. "Paid" is a recorded status: no real payment provider is connected.

## Architecture

```mermaid
flowchart LR
    Client --> API[Spring Boot API :8080]
    API --> MySQL[(MySQL)]
    API --> Redis[(Redis)]
    API --> Face[FastAPI face service :8001]
```

| Part | Technology |
|---|---|
| API | Java 17, Spring Boot 3.2, Spring Security, Spring Data JPA, MapStruct |
| Data | MySQL, Redis |
| Face service | Python, FastAPI, face_recognition (dlib) |
| API documentation | OpenAPI / Swagger UI |

## Main endpoints

All paths start with `/api`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/v1/auth/register`, `/v1/auth/login`, `/v1/auth/refresh` | Accounts and tokens |
| POST | `/v1/auth/otp/send`, `/v1/auth/otp/verify` | One-time codes |
| POST | `/v1/biometric/enroll`, `/v1/biometric/verify` | Face enrolment and check |
| POST | `/v1/microassurance/sinistres` | Declare a claim |
| PATCH | `/v1/microassurance/sinistres/{id}/start-evaluation`, `/validate`, `/refuse` | Process a claim |
| POST | `/v1/microassurance/sinistres/{id}/indemnisations` | Create an indemnity |
| PATCH | `/v1/microassurance/indemnisations/{id}/pay`, `/cancel` | Close an indemnity |

## Run it locally

You need Java 17, Maven, MySQL, Redis and Python 3.9 or later.

1. Create a MySQL database named `agroprotect_db`.
2. Set two required environment variables. The application does not start without them:

   - `JWT_SECRET_KEY`: a random text of at least 32 characters
   - `AES_SECRET_KEY`: 32 random bytes in Base64, for example from `openssl rand -base64 32`

   The database, Redis and email settings are optional. Their names and defaults are in `PI/src/main/resources/application.yml`.
3. Start the API:

   ```bash
   cd PI
   mvn spring-boot:run
   ```

4. Start the face service:

   ```bash
   cd ml-face
   pip install -r requirements.txt
   python main_mvc.py
   ```

5. Open `http://localhost:8080/api/swagger-ui.html`.

If the `face_recognition` library is not installed, the face service returns mock results for development only.

## Tests

```bash
cd PI
mvn test
```

The tests use real JWTs and an in-memory database to check who can create, read and process claims.

## Status

This is a student project and is not ready for production. The tests cover claim access only; the identity service and the face service still need their own.
