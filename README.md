# Smart Attendance Backend

A Java 21 and Spring Boot REST API for the Smart Attendance application. This service manages users, authentication, authorization, students, teachers, courses, enrollments, attendance records and sessions, profile-picture uploads, in-process ONNX face recognition, dashboards, and attendance email reports.

**Repository:** https://github.com/nagendrakalivarapu/attendance-backend

This repository contains the Spring Boot backend, including face detection and recognition inference using InsightFace buffalo_l ONNX models through ONNX Runtime Java and OpenCV.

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

### Face recognition
- Run SCRFD face detection and ArcFace embedding generation inside Spring Boot.
- Register and replace a student's face embedding in MySQL.
- Recognize a submitted face during attendance without a separate Python service.
- Validate image dimensions, face count, detection confidence, brightness and blur before generating embeddings.

---

## Architecture

This repository is the complete application backend. Face recognition runs in-process; the main runtime dependencies include MySQL and the InsightFace ONNX model files.

```mermaid
flowchart LR
    UI[Frontend / API Client]
    API[Spring Boot REST API]
    SEC[Spring Security + JWT]
    DB[(MySQL)]
    ONNX[SCRFD + ArcFace ONNX Runtime]
    FILES[Local Profile Picture Storage]
    MAIL[SMTP Email Provider]

    UI -->|HTTPS / JSON / multipart| API
    API --> SEC
    API -->|Spring Data JPA / Hibernate| DB
    API -->|OpenCV + ONNX Runtime| ONNX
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
| ONNX Runtime Java + OpenCV | Face detection, alignment, embedding generation and recognition |
| SMTP provider | OTP and attendance email delivery |
| Local filesystem | Uploaded profile pictures |

Face detection and recognition execute inside the Spring Boot process. The ONNX model weights are external runtime assets and are not committed to this repository.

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
| Face models | InsightFace buffalo_l ONNX model weights placed at the configured model paths |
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

export FACE_DETECTION_MODEL_PATH='models/buffalo_l/det_10g.onnx'
export FACE_RECOGNITION_MODEL_PATH='models/buffalo_l/w600k_r50.onnx'

export ADMIN_NAME='Primary Administrator'
export ADMIN_EMAIL='admin@example.com'
export ADMIN_PASSWORD='replace_with_a_strong_password_of_at_least_12_characters'

export MAIL_HOST='smtp.gmail.com'
export MAIL_PORT=587
export MAIL_USERNAME='your-smtp-account@example.com'
export MAIL_PASSWORD='your-smtp-provider-app-password'
```

Place the matching InsightFace buffalo_l model files at the configured paths before starting Spring Boot. Keep model binaries out of Git; provision them from trusted storage during deployment.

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

### 3. Provision the ONNX models

Place `det_10g.onnx` and `w600k_r50.onnx` in `models/buffalo_l/`, or set `FACE_DETECTION_MODEL_PATH` and `FACE_RECOGNITION_MODEL_PATH` to their actual locations. The application fails fast if either model is missing or unreadable.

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

Face recognition runs inside Spring Boot. `FaceRecognitionServiceImpl` decodes the uploaded image with OpenCV, detects one face with SCRFD, validates image/face quality, aligns the face and generates a 512-dimensional ArcFace embedding using ONNX Runtime Java. Embeddings are stored in the `student_face_embeddings` MySQL table.

### Model files

The default model paths are:

- Detection: `models/buffalo_l/det_10g.onnx` (`FACE_DETECTION_MODEL_PATH`)
- Recognition: `models/buffalo_l/w600k_r50.onnx` (`FACE_RECOGNITION_MODEL_PATH`)

The weights are not tracked in Git. Provision the genuine model files separately and ensure the backend runtime can read them. Both paths can be overridden with environment variables. Do not use untrusted model files.

### Face workflow

1. An authorized request reaches the Spring Boot controller.
2. Spring Security checks the user's JWT and role.
3. The backend validates the student and uploaded image.
4. OpenCV decodes the image and SCRFD detects exactly one face.
5. The backend validates face confidence, size, brightness and blur.
6. ArcFace generates a normalized 512-value embedding through ONNX Runtime Java.
7. The embedding is persisted in MySQL or compared against registered embeddings during attendance.

### Face authorization

The student controller explicitly marks both face registration and replacement as administrator-only. Students and teachers cannot invoke those controller operations under the declared role rules. The attendance service also checks the recognized registration number against the authenticated student before recording attendance.

---

## Attendance sessions

Attendance sessions are a separate domain under `com.smartattendance.attendance`.

A teacher can start a session for a course and close it when attendance collection is complete. Students can retrieve their open sessions. Teachers can retrieve their session history and the attendance captured for a session. Administrators have access to session history.

The session endpoints are declared in `AttendanceSessionController`; the business logic is in `AttendanceSessionServiceImpl`.

For face-based attendance, the attendance controller invokes the in-process face-recognition implementation to identify the submitted face, then passes the recognized identifier and authenticated context to the attendance service. The backend—not the face service alone—must decide whether the authenticated student may be credited with attendance.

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

1. Provision a MySQL database and the two InsightFace buffalo_l ONNX model files.
2. Configure all required environment variables in the hosting platform's secret manager.
3. Use a strong, unique JWT signing secret.
4. Set `DB_URL` to the production database.
5. Set `FACE_DETECTION_MODEL_PATH` and `FACE_RECOGNITION_MODEL_PATH` to readable model files on the runtime filesystem.
6. Set `FRONTEND_URL` to the exact deployed frontend origin.
7. Configure SMTP credentials if OTP and attendance email functionality is required.
8. Activate the production profile:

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
- The ONNX model files must be present and readable at startup; a local filesystem path must refer to files inside the backend runtime/container.
- Local profile-picture storage must be persisted across deploys.
- Configure database backups, monitoring, TLS, and appropriate network access controls.
- Consider schema migrations rather than using automatic Hibernate schema updates for managed production data.

---

## Troubleshooting

### Application fails because a required property is missing

Verify that all required environment variables are set in the same process environment that launches Spring Boot:

- `JWT_SECRET`
- `ADMIN_NAME`
- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`

The initial administrator password must be at least 12 characters. The face API key must be at least 32 characters.

### Cannot connect to MySQL

- Confirm the MySQL service is running.
- Confirm the database exists.
- Check `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.
- Confirm the database user can connect from the backend host.

### Face recognition fails to initialize

- Confirm both ONNX files exist at the configured paths.
- Check `FACE_DETECTION_MODEL_PATH` and `FACE_RECOGNITION_MODEL_PATH`.
- Ensure the backend process can read both files and has enough memory for ONNX Runtime and OpenCV.
- Review backend startup logs for model-loading errors.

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
- Keep ONNX model files in trusted storage and verify their provenance.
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

No license is declared in the repository.
