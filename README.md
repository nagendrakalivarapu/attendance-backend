# Smart Attendance Backend

A Java 21 and Spring Boot REST API for the Smart Attendance application. This service manages users, authentication, authorization, students, teachers, courses, enrollments, attendance records and sessions, profile-picture uploads, face-recognition service integration, dashboards, and attendance email reports.

**Repository:** https://github.com/nagendrakalivarapu/attendance-backend

> This repository contains the Spring Boot backend only. Facial recognition inference is delegated to a separately configured face-recognition HTTP service; the backend communicates with it through `FaceRecognitionServiceImpl`.

---

## Contents

- [Features](#features)
- [Architecture](#architecture)
- [Technology stack](#technology-stack)
- [Project structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [Database setup](#database-setup)
- [Run locally](#run-locally)
- [Authentication and authorization](#authentication-and-authorization)
- [Initial administrator](#initial-administrator)
- [Main API routes](#main-api-routes)
- [Face-recognition integration](#face-recognition-integration)
- [Attendance sessions](#attendance-sessions)
- [File storage](#file-storage)
- [Build and tests](#build-and-tests)
- [Production deployment](#production-deployment)
- [Troubleshooting](#troubleshooting)
- [Security notes](#security-notes)

---

## Features

### Identity and access
- Login using email and password.
- Email OTP verification for administrator and teacher login.
- JWT-based authentication.
- Logout with token revocation.
- Login and OTP rate limiting.
- Role-based authorization for administrators, teachers, and students.
- Initial administrator bootstrapping from environment configuration.

### Administration and academic management
- Create, list, update, and delete student records.
- Create, list, update, and delete teacher records.
- Primary-administrator-only administration of other administrator accounts.
- Course creation and management.
- Student enrollment management and enrollment status changes.
- User and role-aware dashboard data.

### Attendance
- Create and manage attendance records.
- Start and close attendance sessions.
- View open sessions and session history.
- Student attendance using face-recognition verification.
- Course, student, and session attendance queries.
- Attendance dashboard and reporting functionality.
- Preview and send attendance email reports.

### Face service integration
- Register a student's face.
- Replace an already registered face.
- Submit an image for recognition during attendance.
- Authenticate backend-to-face-service requests with a shared API key.
- Handle upstream validation errors and service availability errors.

---

## Architecture

This repository is the application backend. Its main dependencies are MySQL and a separate face-recognition service.

```mermaid
flowchart LR
    UI[Frontend / API Client]
    API[Spring Boot REST API]
    SEC[Spring Security + JWT]
    DB[(MySQL)]
    FACE[Face Recognition HTTP Service]
    FILES[Local Profile Picture Storage]
    MAIL[SMTP Email Provider]

    UI -->|HTTPS / JSON / multipart| API
    API --> SEC
    API -->|Spring Data JPA / Hibernate| DB
    API -->|HTTP multipart + X-Face-API-Key| FACE
    API --> FILES
    API -->|SMTP| MAIL
```

### Responsibilities

| Component | Responsibility |
|---|---|
| Spring Boot | REST endpoints, business rules, validation, orchestration |
| Spring Security | Authentication, authorization, stateless request security |
| JWT service and filter | Token creation, validation, request authentication |
| MySQL | Users, academic records, enrollments, attendance, token revocation and related data |
| Face-recognition service | Face registration, replacement and recognition operations |
| SMTP provider | OTP and attendance email delivery |
| Local filesystem | Uploaded profile pictures |

The face-recognition service is configured through `FACE_API_URL` and `FACE_API_KEY`. Its implementation and model runtime are not part of this repository.

---

## Technology stack

| Technology | Use |
|---|---|
| Java 21 | Backend language |
| Spring Boot 4.1.0 | Application framework |
| Spring Web | REST controllers and HTTP handling |
| Spring Security | Authentication and authorization |
| Spring Data JPA / Hibernate | Relational persistence |
| MySQL Connector/J | MySQL JDBC driver |
| JJWT 0.12.6 | JWT implementation |
| Spring Validation / Jakarta Validation | Request validation |
| Spring Mail | SMTP email support |
| Spring RestClient starter | HTTP client support for service integration |
| Spring Boot Actuator | Application monitoring dependency |
| Lombok | Reduce Java boilerplate |
| Maven | Build and dependency management |
| JUnit / Spring Boot Test | Test dependencies |

---

## Project structure

The repository uses the Java package root `com.smartattendance`.

```text
attendance-backend/
├── .mvn/
│   └── wrapper/
├── mvnw
├── mvnw.cmd
├── pom.xml
├── qodana.yaml
└── src/
    ├── main/
    │   ├── java/com/smartattendance/
    │   │   ├── attendance/
    │   │   │   ├── controller/
    │   │   │   ├── dto/
    │   │   │   ├── entity/
    │   │   │   ├── repository/
    │   │   │   └── service/
    │   │   ├── config/
    │   │   ├── controller/
    │   │   ├── dto/
    │   │   ├── entity/
    │   │   ├── enums/
    │   │   ├── exception/
    │   │   ├── repository/
    │   │   ├── security/
    │   │   │   ├── jwt/
    │   │   │   └── service/
    │   │   ├── service/
    │   │   │   └── impl/
    │   │   └── util/
    │   └── resources/
    │       ├── application.properties
    │       ├── application-dev.properties
    │       └── application-prod.properties
    └── test/
```

### Important packages

- `attendance/`: attendance-session domain, including its controller, entity, repository, DTOs and service.
- `config/`: Spring configuration, initial administrator creation, file resource configuration and application beans.
- `controller/`: REST controllers for authentication, users, students, teachers, administrators, courses, enrollments, dashboards, attendance and email reports.
- `dto/`: API request and response models.
- `entity/`: JPA entities.
- `enums/`: enumerated domain values, including user roles.
- `exception/`: application exceptions and centralized exception handling.
- `repository/`: Spring Data repositories.
- `security/`: login and OTP rate limiting, JWT authentication filter and user-details loading.
- `service/` and `service/impl/`: service contracts and business logic implementations.
- `resources/`: environment-driven application properties.

---

## Prerequisites

Install the following:

| Requirement | Version / notes |
|---|---|
| JDK | Java 21 |
| MySQL | A supported MySQL server |
| Git | To clone the repository |
| Maven | Optional when using the included Maven Wrapper |
| Face service | A separately running service compatible with the backend's face API contract |
| SMTP account | Required for OTP and email delivery |

Check Java:

```bash
java -version
```

Check MySQL:

```bash
mysql --version
```

The repository includes `mvnw` and `mvnw.cmd`, so a separate Maven installation is not required if the wrapper can download its configured Maven distribution.

---

## Configuration

The application reads configuration from `src/main/resources/application.properties`. Supply secrets through environment variables; do not put live credentials in source files or commit local environment files.

### Required environment variables

| Variable | Purpose | Requirement |
|---|---|---|
| `DB_PASSWORD` | MySQL password | Set to the password for the selected MySQL account |
| `JWT_SECRET` | JWT signing secret | Required; at least 32 bytes |
| `FACE_API_KEY` | Shared backend/face-service key | Required; at least 32 characters |
| `ADMIN_EMAIL` | Initial administrator email | Required |
| `ADMIN_PASSWORD` | Initial administrator password | Required; at least 12 characters |

### Optional environment variables

| Variable | Default | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP server port |
| `DB_URL` | `jdbc:mysql://localhost:3306/smart_attendence?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | JDBC URL |
| `DB_USERNAME` | `root` | MySQL username |
| `JWT_EXPIRATION` | `86400000` | JWT lifetime in milliseconds (24 hours by default) |
| `FRONTEND_URL` | `http://localhost:5173` | Allowed browser origin |
| `FACE_API_URL` | `http://127.0.0.1:8000` | Face-recognition service base URL |
| `ADMIN_NAME` | No default in the property file | Initial administrator display name; required by initializer |
| `MAIL_HOST` | `smtp.gmail.com` | SMTP hostname |
| `MAIL_PORT` | `587` | SMTP port |
| `MAIL_USERNAME` | Empty | SMTP account username |
| `MAIL_PASSWORD` | Empty | SMTP account password / provider app password |
| `COOKIE_SECURE` | `false` | Secure-cookie setting |
| `COOKIE_SAME_SITE` | `Lax` | SameSite cookie setting |

Email credentials are optional for application startup, but OTP and email delivery require a working SMTP configuration.

### Example local environment

In a Linux/macOS terminal, export values before starting the application:

```bash
export SERVER_PORT=8080

export DB_URL='jdbc:mysql://localhost:3306/smart_attendence?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USERNAME='root'
export DB_PASSWORD='replace_with_your_local_mysql_password'

export JWT_SECRET='replace_with_a_random_secret_of_at_least_32_bytes'
export JWT_EXPIRATION=86400000

export FRONTEND_URL='http://localhost:5173'

export FACE_API_URL='http://127.0.0.1:8000'
export FACE_API_KEY='replace_with_a_random_shared_key_of_at_least_32_characters'

export ADMIN_NAME='Primary Administrator'
export ADMIN_EMAIL='admin@example.com'
export ADMIN_PASSWORD='replace_with_a_strong_password_of_at_least_12_characters'

export MAIL_HOST='smtp.gmail.com'
export MAIL_PORT=587
export MAIL_USERNAME='your-smtp-account@example.com'
export MAIL_PASSWORD='your-smtp-provider-app-password'
```

Use the same `FACE_API_KEY` value in the separate face service. Do not use the example values in a real deployment.

For persistent configuration, use your operating system's environment management or the hosting platform's secret/environment-variable settings. Do not commit a file containing real values.

---

## Database setup

The default JDBC URL points to a MySQL database named `smart_attendence`.

Create it manually if your MySQL user does not have permission to create databases:

```sql
CREATE DATABASE smart_attendence;
```

The application uses:

```properties
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.open-in-view=false
```

Hibernate updates the schema based on the mapped entities when the application starts. For production systems, plan and use explicit database migrations and backups rather than relying indefinitely on automatic schema updates.

---

## Run locally

### 1. Clone the repository

```bash
git clone https://github.com/nagendrakalivarapu/attendance-backend.git
cd attendance-backend
```

### 2. Start MySQL

Make sure MySQL is running and that the configured database and credentials are usable.

### 3. Start the face-recognition service

The backend validates the face API URL and requires a non-empty face API key of at least 32 characters during startup. Start the compatible face service and configure the same key on both services before launching this backend.

The separate face service must provide the operations expected by this backend, including registration, recognition and replacement routes.

### 4. Set environment variables

Use the example in [Configuration](#configuration). At minimum, set the required variables.

### 5. Start Spring Boot

Using the Maven Wrapper on Linux/macOS:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Alternatively, with Maven installed:

```bash
mvn spring-boot:run
```

The API listens on port `8080` by default:

```text
http://localhost:8080
```

The API routes use the `/api` prefix. For example, the login endpoint is `POST /api/auth/login`.

### 6. Build an executable JAR

Linux/macOS:

```bash
./mvnw clean package
```

Windows:

```powershell
.\mvnw.cmd clean package
```

Run the generated artifact (the Maven artifact name is `attendance-backend`, version `0.0.1-SNAPSHOT`):

```bash
java -jar target/attendance-backend-0.0.1-SNAPSHOT.jar
```

---

## Authentication and authorization

The API uses stateless Spring Security with JWT bearer authentication. Send the access token on protected requests:

```http
Authorization: Bearer <access-token>
```

The JWT filter extracts the bearer token, validates it, checks token revocation, loads the user, and establishes the security context.

### Login flow

- **Student:** after valid credentials, login returns a JWT.
- **Administrator and teacher:** after valid credentials, login initiates email OTP verification. The login response indicates that OTP is required; a JWT is returned after successful OTP verification.
- **Logout:** the current bearer token is submitted to the logout endpoint and revoked.

The authentication controller exposes:

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/login` | Verify credentials and begin login |
| POST | `/api/auth/verify-otp` | Verify OTP and complete administrator/teacher login |
| POST | `/api/auth/resend-otp` | Resend OTP |
| GET | `/api/auth/me` | Return the authenticated email and role |
| POST | `/api/auth/logout` | Revoke the presented bearer token |

Login and OTP operations have rate-limiter checks. Request and response fields are defined by the DTOs under `dto/auth/`.

### Roles

The application defines the main roles:

- `ADMIN`
- `TEACHER`
- `STUDENT`

Examples of controller-level authorization:

- Student and teacher creation: administrator only.
- Course and enrollment creation/updates: administrator only.
- Teachers: access to their teaching and attendance workflows.
- Students: access to their own student information and open attendance sessions.
- Administrator management: restricted further to the configured primary administrator.

Authorization is enforced in Spring Security and with `@PreAuthorize` annotations. The service layer also applies ownership and role-aware checks for relevant operations.

### CORS

The allowed frontend origin is configured with `FRONTEND_URL`. The security configuration allows the API's configured HTTP methods and the `Authorization`, `Content-Type`, and `Accept` request headers. CORS is configured for the origin supplied to the backend; set it to the exact deployed frontend origin.

---

## Initial administrator

At startup, `AdminDataInitializer` validates the configured administrator name, email and password.

- `ADMIN_NAME` must not be blank.
- `ADMIN_EMAIL` must not be blank.
- `ADMIN_PASSWORD` must contain at least 12 characters.
- The password is encoded with the configured Spring Security password encoder.
- An administrator is created only if the configured email does not already exist.

**Changing the environment variable does not reset an existing administrator's password.** Use the application's account-management process for an existing account.

Administrator management endpoints are additionally protected by primary-administrator checks in `AdminController`.

---

## Main API routes

All application routes below are relative to the backend origin. Unless noted as a public authentication operation, protected endpoints require a valid bearer token and the appropriate role.

### Authentication

| Method | Route |
|---|---|
| POST | `/api/auth/login` |
| POST | `/api/auth/verify-otp` |
| POST | `/api/auth/resend-otp` |
| GET | `/api/auth/me` |
| POST | `/api/auth/logout` |

### Dashboards

| Method | Route | Role |
|---|---|---|
| GET | `/api/dashboard/admin` | ADMIN |
| GET | `/api/dashboard/teacher/me` | TEACHER |
| GET | `/api/dashboard/student/me` | STUDENT |

### Students

| Method | Route | Purpose |
|---|---|---|
| POST | `/api/student` | Create student |
| GET | `/api/student` | List students |
| GET | `/api/student/me` | Current student's profile |
| GET | `/api/student/{id}` | Get student |
| PUT | `/api/student/{id}` | Update student |
| DELETE | `/api/student/{id}` | Delete student |
| POST | `/api/student/{id}/face` | Register face image |
| PUT | `/api/student/{id}/face` | Replace registered face |
| POST | `/api/student/{id}/profile-picture` | Upload profile picture |

Student creation, administration and face registration/replacement are administrator-only in the controller.

Face and profile-picture uploads use multipart form data with the field name `image`.

### Teachers

| Method | Route |
|---|---|
| POST | `/api/teacher` |
| GET | `/api/teacher` |
| GET | `/api/teacher/{id}` |
| PUT | `/api/teacher/{id}` |
| DELETE | `/api/teacher/{id}` |

These teacher management operations are administrator-only.

### Administrators

The base route is `/api/admin`:

| Method | Route |
|---|---|
| GET | `/api/admin` |
| GET | `/api/admin/{id}` |
| POST | `/api/admin` |
| PUT | `/api/admin/{id}` |
| DELETE | `/api/admin/{id}` |

The controller applies a primary-administrator check to these operations.

### Courses

| Method | Route |
|---|---|
| POST | `/api/course` |
| GET | `/api/course` |
| GET | `/api/course/my-courses` |
| GET | `/api/course/{id}` |
| PUT | `/api/course/{id}` |
| DELETE | `/api/course/{id}` |
| GET | `/api/course/department/{department}` |
| GET | `/api/course/semester/{semester}` |
| GET | `/api/course/teacher/{teacherId}` |

Course creation, listing all courses, updates, deletes and teacher-specific administrative lookup are protected by role checks. Teachers can access their assigned courses and permitted course details.

### Enrollments

| Method | Route |
|---|---|
| POST | `/api/enrollment` |
| GET | `/api/enrollment` |
| GET | `/api/enrollment/my-courses` |
| GET | `/api/enrollment/teacher/my-enrollments` |
| GET | `/api/enrollment/{id}` |
| GET | `/api/enrollment/student/{studentId}` |
| GET | `/api/enrollment/course/{courseId}` |
| PUT | `/api/enrollment/{id}/status` |
| DELETE | `/api/enrollment/{id}` |

Enrollment creation, listing all enrollments, status updates and deletion are administrator-only. Students can view their own enrollments; teachers can view their course enrollments and permitted enrollment information.

### Attendance sessions

| Method | Route | Role |
|---|---|---|
| POST | `/api/attendance-sessions` | TEACHER |
| GET | `/api/attendance-sessions/course/{courseId}/open` | TEACHER |
| GET | `/api/attendance-sessions/{id}` | ADMIN, TEACHER, STUDENT |
| PUT | `/api/attendance-sessions/{id}/close` | TEACHER |
| GET | `/api/attendance-sessions/my-open` | STUDENT |
| GET | `/api/attendance-sessions/my-history` | TEACHER |
| GET | `/api/attendance-sessions/{sessionId}/attendance` | TEACHER |
| GET | `/api/attendance-sessions/admin/history` | ADMIN |

Starting a session uses a JSON `StartAttendanceRequest`. The session service manages creation, open-session lookup, closing, history and attendance retrieval.

### Attendance records and reporting

The attendance controller is rooted at `/api/attendance` and includes:

| Method | Route |
|---|---|
| POST | `/api/attendance` |
| GET | `/api/attendance/student/{studentId}` |
| GET | `/api/attendance/course/{courseId}` |
| GET | `/api/attendance/date/{date}` |
| PUT | `/api/attendance/{id}` |
| GET | `/api/attendance/admin/dashboard` |
| DELETE | `/api/attendance/{id}` |
| GET | `/api/attendance/me/summary` |
| GET | `/api/attendance/me/courses` |
| GET | `/api/attendance/student/{studentId}/summary` |
| GET | `/api/attendance/student/{studentId}/courses` |
| GET | `/api/attendance/course/{courseId}/low-attendance` |
| GET | `/api/attendance/course/{courseId}/analytics` |
| GET | `/api/attendance/course/{courseId}/student-report` |
| POST | `/api/attendance/face/{sessionId}` |

Role rules are declared in `AttendanceController`. For analytics/report routes, the controller accepts a `threshold` query parameter with a default of `75`.

### Attendance email

| Method | Route | Role |
|---|---|---|
| POST | `/api/attendance-email/preview` | ADMIN |
| POST | `/api/attendance-email/send` | ADMIN |

Both endpoints accept an `AttendanceEmailRequest`. SMTP must be configured to send messages.

> This section documents routes declared in the controllers inspected in this repository. For request schemas, response fields, and any additional routes, use the corresponding controller and DTO source as the authoritative contract.

---

## Face-recognition integration

The backend does not itself run the face model. It delegates face operations to the configured face service.

Configuration:

- `FACE_API_URL`: base URL of the face service (default `http://127.0.0.1:8000`).
- `FACE_API_KEY`: shared secret, required and at least 32 characters.
- Header: `X-Face-API-Key`.

The backend's `FaceRecognitionServiceImpl` sends multipart image requests to these upstream routes:

| Operation | Upstream method and path |
|---|---|
| Register face | POST `/face/register` |
| Recognize face | POST `/face/recognize` |
| Replace face | PUT `/face/replace` |

It validates service configuration at startup, validates student identifiers and uploaded images, checks upstream success responses, and maps relevant upstream failures to application HTTP errors.

### Face workflow

1. An authorized request reaches the Spring Boot controller.
2. Spring Security checks the user's JWT and role.
3. The backend validates the student and image request.
4. The backend sends the image and student identifier (for registration/replacement) to the configured face service.
5. The backend includes the shared internal API key.
6. The face service performs the face operation and returns a structured response.
7. The backend checks the response and returns an application-level result.

### Face authorization

The student controller explicitly marks both face registration and replacement as administrator-only. Students and teachers cannot invoke those controller operations under the declared role rules.

The shared face API key authenticates the backend service to the upstream face API. It does not replace end-user authentication or administrator authorization.

---

## Attendance sessions

Attendance sessions are a separate domain under `com.smartattendance.attendance`.

A teacher can start a session for a course and close it when attendance collection is complete. Students can retrieve their open sessions. Teachers can retrieve their session history and the attendance captured for a session. Administrators have access to session history.

The session endpoints are declared in `AttendanceSessionController`; the business logic is in `AttendanceSessionServiceImpl`.

For face-based attendance, the attendance controller calls the face-recognition service to identify the submitted face, then passes the recognized identifier and authenticated context to the attendance service. The backend—not the face service alone—must decide whether the authenticated student may be credited with attendance.

---

## File storage

The backend exposes profile pictures from the local directory:

```text
uploads/profile-pictures/
```

The resource handler maps files in that directory to:

```text
/uploads/profile-pictures/**
```

The security configuration permits GET requests to that public URL pattern.

The upload endpoint is:

```http
POST /api/student/{id}/profile-picture
Content-Type: multipart/form-data
```

The multipart field is named `image`.

The repository configuration sets multipart limits to 5 MB per file and 6 MB per request.

For production, place this directory on persistent storage or migrate it to durable object storage. Protect backups and avoid storing unnecessary personal data.

---

## Build and tests

Run the test suite:

```bash
./mvnw test
```

Build the application:

```bash
./mvnw clean package
```

Skip tests during packaging only when intentionally required:

```bash
./mvnw -DskipTests package
```

The project includes Spring Boot Test and Spring Security Test dependencies. The current repository contains a Spring Boot application context test under `src/test`; the presence of test dependencies does not imply that all business workflows have comprehensive automated coverage.

---

## Production deployment

1. Provision a MySQL database and a separate face-recognition service.
2. Configure all required environment variables in the hosting platform's secret manager.
3. Use a strong, unique JWT signing secret and a separate strong face-service API key.
4. Set `DB_URL` to the production database.
5. Set `FACE_API_URL` to a network-reachable face-service URL.
6. Configure the same `FACE_API_KEY` on the backend and face service.
7. Set `FRONTEND_URL` to the exact deployed frontend origin.
8. Configure SMTP credentials if OTP and attendance email functionality is required.
9. Activate the production profile:

   ```bash
   export SPRING_PROFILES_ACTIVE=prod
   ```

10. Build and run the JAR:

   ```bash
   ./mvnw clean package
   java -jar target/attendance-backend-0.0.1-SNAPSHOT.jar
   ```

### Production-specific notes

- The `prod` profile currently sets `app.cookie.secure` to `true`. The application also exposes cookie-related configuration properties; verify the active authentication transport and cookie behavior when changing authentication architecture.
- The backend uses stateless JWT security and the current authentication controller returns the JWT in the login/OTP response body. Do not assume that secure-cookie settings alone change the authentication transport.
- The backend's face service URL must be reachable from the backend runtime. A localhost URL will refer to the backend container/host itself, not another deployed service.
- Local profile-picture storage must be persisted across deploys.
- The external face service must also retain its own biometric data and model files persistently.
- Configure database backups, monitoring, TLS, and appropriate network access controls.
- Consider schema migrations rather than using automatic Hibernate schema updates for managed production data.

---

## Troubleshooting

### Application fails because a required property is missing

Verify that all required environment variables are set in the same process environment that launches Spring Boot:

- `JWT_SECRET`
- `FACE_API_KEY`
- `ADMIN_NAME`
- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`

The initial administrator password must be at least 12 characters. The face API key must be at least 32 characters.

### Cannot connect to MySQL

- Confirm the MySQL service is running.
- Confirm the database exists.
- Check `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.
- Confirm the database user can connect from the backend host.

### Face service is unavailable

- Confirm the face service is running.
- Check `FACE_API_URL` and its network reachability from the backend.
- Ensure the backend and face service have the same `FACE_API_KEY`.
- Check upstream service logs and the backend logs for connectivity or HTTP errors.

### Browser reports a CORS error

- Set `FRONTEND_URL` to the exact browser origin, including scheme and port.
- Restart the backend after changing its environment.
- Ensure the frontend calls the expected backend URL.

### OTP or attendance email is not sent

- Configure `MAIL_USERNAME` and `MAIL_PASSWORD`.
- Confirm the SMTP host and port.
- Verify that the mail provider permits the chosen authentication method.
- Check outbound SMTP connectivity and backend logs.

### Profile pictures disappear after deployment

The current resource handler uses local filesystem storage. If the host uses ephemeral storage, uploaded files may be lost after replacement or restart. Configure a persistent volume or object storage.

---

## Security notes

- Never commit real passwords, API keys, JWT secrets, SMTP credentials, or production connection strings.
- Use a JWT secret with at least 32 bytes and protect it as a production secret.
- Keep `FACE_API_KEY` private and share it only between trusted services.
- Expose the face API only through the intended trusted network path; do not treat the internal key as a substitute for role checks in Spring Boot.
- Use HTTPS in production.
- Keep CORS restricted to trusted frontend origins.
- Keep the administrator bootstrap password private. The initializer does not overwrite an existing administrator account.
- Review authorization when adding new endpoints, including both controller and service-layer ownership checks.
- Biometric and attendance information is sensitive. Establish appropriate access controls, retention periods, consent processes, and secure backup/deletion policies.
- The source configuration has been converted to environment-variable placeholders. Rotate any credentials that may have been exposed in earlier copies or commits.

---

## Contributing

1. Fork the repository.
2. Create a feature branch.
3. Make a focused change.
4. Run the relevant tests and build.
5. Open a pull request with a clear description.

Example:

```bash
git checkout -b feature/my-change
./mvnw test
git add .
git commit -m "Describe the change"
git push origin feature/my-change
```

---

## License

No license is declared in the repository metadata inspected for this README. Add a license file if you intend to grant permissions for reuse, modification, or distribution.
