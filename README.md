# Smart Attendance Backend

The backend for the Smart Attendance System, built with **Java 21 and Spring Boot 4.1**. It provides REST APIs for authentication, role-based access, student and teacher management, courses, enrollments, attendance sessions, attendance reporting, and face-based attendance.

Face recognition is integrated directly into this Spring Boot application using **ONNX Runtime Java and OpenCV**. The backend performs face detection, face alignment, ArcFace embedding generation, and face matching without requiring a separate Python FastAPI recognition service.

**Repository:** https://github.com/nagendrakalivarapu/attendance-backend

---

## Contents

- [Features](#features)
- [Architecture](#architecture)
- [Technology stack](#technology-stack)
- [Project structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [Database setup](#database-setup)
- [Face recognition models](#face-recognition-models)
- [Run locally](#run-locally)
- [Authentication and authorization](#authentication-and-authorization)
- [Initial administrator](#initial-administrator)
- [API routes](#api-routes)
- [Face recognition pipeline](#face-recognition-pipeline)
- [Attendance workflow](#attendance-workflow)
- [File uploads](#file-uploads)
- [Build and tests](#build-and-tests)
- [Production deployment](#production-deployment)
- [Troubleshooting](#troubleshooting)
- [Security and biometric data](#security-and-biometric-data)
- [Contributing](#contributing)
- [License](#license)

---

## Features

### Authentication and security
- Email and password login.
- Email OTP verification for administrators and teachers.
- JWT bearer authentication.
- Logout with token revocation.
- Login and OTP rate limiting.
- Role-based authorization for `ADMIN`, `TEACHER`, and `STUDENT`.
- Initial administrator creation from environment configuration.

### Administration and academic management
- Student management and face registration/replacement.
- Teacher management.
- Administrator management with primary-administrator restrictions.
- Course management.
- Student enrollment management.
- Role-specific dashboard data.

### Attendance
- Create and close course attendance sessions.
- View open sessions and session history.
- Face-based student attendance.
- Attendance records and summaries.
- Course analytics and low-attendance reports.
- Student attendance reports.
- Attendance email preview and sending.

### Built-in face recognition
- SCRFD face detection using ONNX Runtime.
- Five-landmark face alignment using OpenCV.
- ArcFace embedding generation.
- 512-dimensional normalized face embeddings.
- Cosine-similarity face matching.
- Face registration and replacement.
- Image quality validation, including face count, confidence, face size, brightness, and blur checks.
- CPU inference through ONNX Runtime Java.

---

## Architecture

The Spring Boot backend owns application logic, persistence, and face-recognition inference.

```mermaid
flowchart TD
    BROWSER[React Frontend]
    API[Spring Boot REST API]
    AUTH[Spring Security + JWT]
    ATT[Attendance and Academic Services]
    FACE[Built-in Face Recognition]
    DET[SCRFD ONNX Face Detector]
    ALIGN[OpenCV Face Alignment]
    ARC[ArcFace ONNX Embedding Model]
    MATCH[Embedding Matching]
    DB[(MySQL)]
    STORE[(Face Embeddings and Upload Storage)]
    MAIL[SMTP Provider]

    BROWSER -->|HTTPS / JSON / multipart| API
    API --> AUTH
    AUTH --> ATT
    ATT --> DB
    ATT --> FACE
    FACE --> DET
    DET --> ALIGN
    ALIGN --> ARC
    ARC --> MATCH
    MATCH --> STORE
    API --> MAIL
```

### Responsibilities

| Component | Responsibility |
|---|---|
| Spring Boot | REST APIs, request validation, business rules and orchestration |
| Spring Security | JWT authentication and role authorization |
| MySQL / JPA | Users, courses, enrollments, attendance and related records |
| ONNX Runtime Java | Run face detection and recognition neural-network models |
| OpenCV | Decode images, process pixels and align faces |
| Face embedding storage | Store and retrieve registered face embeddings |
| Spring Mail | OTP and attendance email delivery |
| Local filesystem | Profile-picture uploads and configured model files |

**There is no separate Python face-recognition API required by this backend architecture.** The browser sends the captured image to Spring Boot; Spring Boot executes the recognition pipeline.

---

## Technology stack

| Technology | Purpose |
|---|---|
| Java 21 | Backend language |
| Spring Boot 4.1.0 | Application framework |
| Spring Web | REST endpoints |
| Spring Security | Authentication and authorization |
| Spring Data JPA / Hibernate | Database persistence |
| MySQL Connector/J | MySQL connectivity |
| JJWT 0.12.6 | JWT creation and validation |
| Jakarta Validation | Request validation |
| Spring Mail | Email delivery |
| Spring RestClient | HTTP client support where needed |
| Spring Boot Actuator | Application monitoring |
| ONNX Runtime Java 1.32.0 | Neural-network inference |
| OpenCV 4.9.0-0 | Face image processing and alignment |
| Lombok | Java boilerplate reduction |
| Maven | Build and dependency management |
| JUnit / Spring Boot Test | Automated tests |

---

## Project structure

The application package root is `com.smartattendance`.

```text
attendance-backend/
├── models/
│   └── buffalo_l/
│       ├── det_10g.onnx
│       └── w600k_r50.onnx
├── pom.xml
├── mvnw
├── mvnw.cmd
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
    │   │   ├── face/
    │   │   ├── repository/
    │   │   ├── security/
    │   │   ├── service/
    │   │   │   └── impl/
    │   │   └── util/
    │   └── resources/
    │       ├── application.properties
    │       ├── application-dev.properties
    │       └── application-prod.properties
    └── test/
```

The tree above highlights the main areas; exact classes may evolve.

### Main areas

- `attendance/`: attendance session domain.
- `config/`: Spring configuration, ONNX model sessions, security, data initialization, and file resource configuration.
- `controller/`: REST endpoints.
- `dto/`: request and response models.
- `entity/` and `repository/`: JPA entities and persistence repositories.
- `face/`: face detection, image alignment, ONNX embedding generation, and embedding storage components (package organization may be split across service packages).
- `security/`: JWT filtering, user details, login and OTP rate limiting.
- `service/` and `service/impl/`: application business logic.
- `src/main/resources/`: Spring configuration.
- `models/buffalo_l/`: InsightFace Buffalo-L ONNX model files used by the face pipeline.

---

## Prerequisites

| Requirement | Notes |
|---|---|
| JDK | Java 21 |
| MySQL | A supported MySQL server |
| Git | To clone the repository |
| Maven | Optional; Maven Wrapper is included |
| Memory and disk | Allow for ONNX models and OpenCV native libraries |

Check Java and MySQL:

```bash
java -version
mysql --version
```

The Maven Wrapper scripts (`mvnw` and `mvnw.cmd`) can download and use the configured Maven distribution.

---

## Configuration

Application settings are defined in `src/main/resources/application.properties`. Keep credentials in environment variables or your hosting platform's secret manager.

### Required environment variables

| Variable | Purpose | Notes |
|---|---|---|
| `DB_PASSWORD` | MySQL password | Password for the selected MySQL account |
| `JWT_SECRET` | JWT signing key | Required; provide a cryptographically random secret of at least 32 bytes |
| `ADMIN_NAME` | Initial administrator name | Must not be blank |
| `ADMIN_EMAIL` | Initial administrator email | Must not be blank |
| `ADMIN_PASSWORD` | Initial administrator password | At least 12 characters |

The ONNX models must also exist at the configured model paths (see [Face recognition models](#face-recognition-models)).

### Optional environment variables

| Variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP port |
| `DB_URL` | `jdbc:mysql://localhost:3306/smart_attendence?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | JDBC connection URL |
| `DB_USERNAME` | `root` | MySQL username |
| `JWT_EXPIRATION` | `86400000` | JWT lifetime in milliseconds (24 hours) |
| `FRONTEND_URL` | `http://localhost:5173` | Exact allowed frontend origin |
| `MAIL_HOST` | `smtp.gmail.com` | SMTP hostname |
| `MAIL_PORT` | `587` | SMTP port |
| `MAIL_USERNAME` | Empty | SMTP account username |
| `MAIL_PASSWORD` | Empty | SMTP password or provider app password |
| `COOKIE_SECURE` | `false` | Secure-cookie configuration property |
| `COOKIE_SAME_SITE` | `Lax` | SameSite configuration property |

SMTP values are optional for application startup, but email OTP and attendance email delivery require a working SMTP account.

### Example local environment

Linux/macOS shell:

```bash
export SERVER_PORT=8080

export DB_URL='jdbc:mysql://localhost:3306/smart_attendence?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USERNAME='root'
export DB_PASSWORD='replace_with_your_local_mysql_password'

export JWT_SECRET='replace_with_a_random_secret_of_at_least_32_bytes'
export JWT_EXPIRATION=86400000

export FRONTEND_URL='http://localhost:5173'

export ADMIN_NAME='Primary Administrator'
export ADMIN_EMAIL='admin@example.com'
export ADMIN_PASSWORD='replace_with_a_strong_password_of_at_least_12_characters'

export MAIL_HOST='smtp.gmail.com'
export MAIL_PORT=587
export MAIL_USERNAME='your-smtp-account@example.com'
export MAIL_PASSWORD='your-smtp-provider-app-password'
```

Do not use the example values in a real environment. Never commit actual credentials.

### Application profiles

The repository includes:
- `application.properties`: common configuration.
- `application-dev.properties`: development profile configuration.
- `application-prod.properties`: production-specific settings (currently enables secure-cookie configuration by default).

Activate a profile with:

```bash
export SPRING_PROFILES_ACTIVE=prod
```

---

## Database setup

The default JDBC URL uses a database named `smart_attendence`.

Create it manually if your MySQL account cannot create databases:

```sql
CREATE DATABASE smart_attendence;
```

The current JPA configuration uses:

```properties
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
spring.jpa.open-in-view=false
```

Hibernate updates the schema based on mapped entities when the application starts. For production data, plan database backups and adopt explicit schema migrations as the project matures.

---

## Face recognition models

The backend runs face recognition in Java using ONNX Runtime and OpenCV. The default model configuration is:

| Property | Default path | Purpose |
|---|---|---|
| `face.models.detection` | `models/buffalo_l/det_10g.onnx` | SCRFD face detection |
| `face.models.recognition` | `models/buffalo_l/w600k_r50.onnx` | ArcFace face recognition / embedding model |

The model paths can be overridden with Spring configuration, for example:

```bash
export FACE_MODELS_DETECTION='models/buffalo_l/det_10g.onnx'
export FACE_MODELS_RECOGNITION='models/buffalo_l/w600k_r50.onnx'
```

If you use these environment variable names, map them to the corresponding Spring properties in your deployment configuration:

```properties
face.models.detection=${FACE_MODELS_DETECTION:models/buffalo_l/det_10g.onnx}
face.models.recognition=${FACE_MODELS_RECOGNITION:models/buffalo_l/w600k_r50.onnx}
```

Place the model files at the configured paths relative to the backend working directory, or supply absolute paths. The application must be able to read both files at startup.

### Model files

The Buffalo-L model directory can contain several ONNX assets. The current Spring configuration uses the detection and recognition models shown above. Do not remove model files until verifying that no configured component or test depends on them.

**Model licensing:** verify and comply with the model provider's license and usage terms before distributing model assets or deploying them commercially.

---

## Run locally

### 1. Clone the repository

```bash
git clone https://github.com/nagendrakalivarapu/attendance-backend.git
cd attendance-backend
```

### 2. Start MySQL

Ensure MySQL is running, the configured database is available, and the credentials have the necessary permissions.

### 3. Set required environment variables

Set `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_NAME`, `ADMIN_EMAIL`, and `ADMIN_PASSWORD`. Configure SMTP values if you want OTP email and attendance email features to work.

### 4. Verify the face model files

Confirm both configured ONNX files exist:

```bash
ls -lh models/buffalo_l/det_10g.onnx
ls -lh models/buffalo_l/w600k_r50.onnx
```

### 5. Start the application

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Or, with Maven installed:

```bash
mvn spring-boot:run
```

The API listens at:

```text
http://localhost:8080
```

API routes are under `/api`. For example, login is `POST /api/auth/login`.

---

## Authentication and authorization

The application uses stateless Spring Security and JWT bearer authentication. Include the token on protected requests:

```http
Authorization: Bearer <access-token>
```

The JWT authentication filter validates the token, checks revocation, loads the user, and sets the authenticated security context.

### Login flow

- **Student:** successful email/password login returns a JWT.
- **Administrator and teacher:** valid credentials initiate an email OTP step; the JWT is returned after OTP verification.
- **Logout:** the supplied bearer token is revoked.

### Authentication endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/login` | Verify email and password |
| POST | `/api/auth/verify-otp` | Verify OTP and complete login |
| POST | `/api/auth/resend-otp` | Resend OTP |
| GET | `/api/auth/me` | Return authenticated email and role |
| POST | `/api/auth/logout` | Revoke the presented JWT |

Login and OTP operations have rate limiting.

### Roles

- `ADMIN`
- `TEACHER`
- `STUDENT`

Controller security rules and `@PreAuthorize` checks protect role-specific operations. Service-level checks enforce relevant ownership and business rules as well.

### CORS

`FRONTEND_URL` defines the allowed frontend origin. Set it to the exact deployed origin, including scheme and port. The security configuration allows the API methods and the `Authorization`, `Content-Type`, and `Accept` headers. CORS credentials are disabled for the JWT bearer-token flow.

---

## Initial administrator

At startup, `AdminDataInitializer` validates `ADMIN_NAME`, `ADMIN_EMAIL`, and `ADMIN_PASSWORD`.

- The name and email must not be blank.
- The initial password must have at least 12 characters.
- The password is stored using the configured password encoder.
- The initializer creates the administrator only when the configured email does not already exist.

**Changing the environment variable does not reset an existing administrator's password.** Use the account-management workflow for an existing account.

---

## API routes

All endpoints below are relative to the backend origin and include the `/api` prefix. Protected routes require a valid bearer token and the appropriate role.

The tables list the principal controller mappings. Request and response shapes are defined by the DTOs under `src/main/java/com/smartattendance/dto/`.

### Dashboards

| Method | Endpoint |
|---|---|
| GET | `/api/dashboard/admin` |
| GET | `/api/dashboard/teacher/me` |
| GET | `/api/dashboard/student/me` |

### Students

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/student` | Create student |
| GET | `/api/student` | List students |
| GET | `/api/student/me` | Current student's profile |
| GET | `/api/student/{id}` | Get student |
| PUT | `/api/student/{id}` | Update student |
| DELETE | `/api/student/{id}` | Delete student |
| POST | `/api/student/{id}/face` | Register student face |
| PUT | `/api/student/{id}/face` | Replace student face |
| POST | `/api/student/{id}/profile-picture` | Upload profile picture |

Student creation and face registration/replacement are administrator-protected. Image uploads use multipart form data with the field name `image`.

### Teachers

| Method | Endpoint |
|---|---|
| POST | `/api/teacher` |
| GET | `/api/teacher` |
| GET | `/api/teacher/{id}` |
| PUT | `/api/teacher/{id}` |
| DELETE | `/api/teacher/{id}` |

Teacher management is administrator-protected.

### Administrators

| Method | Endpoint |
|---|---|
| GET | `/api/admin` |
| GET | `/api/admin/{id}` |
| POST | `/api/admin` |
| PUT | `/api/admin/{id}` |
| DELETE | `/api/admin/{id}` |

Administrator management includes primary-administrator checks.

### Courses

| Method | Endpoint |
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

### Enrollments

| Method | Endpoint |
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

### Attendance sessions

| Method | Endpoint |
|---|---|
| POST | `/api/attendance-sessions` |
| GET | `/api/attendance-sessions/course/{courseId}/open` |
| GET | `/api/attendance-sessions/{id}` |
| PUT | `/api/attendance-sessions/{id}/close` |
| GET | `/api/attendance-sessions/my-open` |
| GET | `/api/attendance-sessions/my-history` |
| GET | `/api/attendance-sessions/{sessionId}/attendance` |
| GET | `/api/attendance-sessions/admin/history` |

Teacher, student, and administrator permissions vary by operation. See `AttendanceSessionController` for the authoritative role declarations.

### Attendance records and reports

| Method | Endpoint |
|---|---|
| POST | `/api/attendance` |
| GET | `/api/attendance/student/{studentId}` |
| GET | `/api/attendance/course/{courseId}` |
| GET | `/api/attendance/date/{date}` |
| PUT | `/api/attendance/{id}` |
| DELETE | `/api/attendance/{id}` |
| GET | `/api/attendance/admin/dashboard` |
| GET | `/api/attendance/me/summary` |
| GET | `/api/attendance/me/courses` |
| GET | `/api/attendance/student/{studentId}/summary` |
| GET | `/api/attendance/student/{studentId}/courses` |
| GET | `/api/attendance/course/{courseId}/low-attendance` |
| GET | `/api/attendance/course/{courseId}/analytics` |
| GET | `/api/attendance/course/{courseId}/student-report` |
| POST | `/api/attendance/face/{sessionId}` |

Analytics/report endpoints accept a `threshold` query parameter where supported; the controller default is 75.

### Attendance email

| Method | Endpoint | Role |
|---|---|---|
| POST | `/api/attendance-email/preview` | ADMIN |
| POST | `/api/attendance-email/send` | ADMIN |

Both operations accept an `AttendanceEmailRequest` and require SMTP configuration for actual delivery.

---

## Face recognition pipeline

Face recognition is implemented inside the backend Java application.

### Models

| Model | Purpose |
|---|---|
| `det_10g.onnx` | SCRFD face detection |
| `w600k_r50.onnx` | ArcFace feature embedding |

### Recognition flow

1. The frontend captures a face image and submits it to Spring Boot as multipart form data.
2. The backend validates the uploaded image and decodes it with OpenCV.
3. SCRFD detects faces and returns bounding boxes, confidence values, and five facial landmarks.
4. The backend rejects images with no face or more than one detected face.
5. Face quality checks evaluate detection confidence, face dimensions, brightness, and blur.
6. OpenCV aligns the face using the five landmarks and the ArcFace reference template.
7. The aligned image is normalized and passed to the ArcFace ONNX model.
8. The recognition model returns a 512-dimensional face embedding.
9. The embedding is L2-normalized.
10. The backend compares it with registered embeddings using cosine similarity and an ambiguity margin.
11. If the best match passes the recognition checks, the backend returns the matched student identity to the attendance workflow.

### Registration and replacement

- Registration generates and stores an embedding for the selected student.
- Replacement generates a new embedding and replaces the existing stored embedding data.
- Registration and replacement are protected by administrator authorization.
- Student identifiers are validated and resolved against student records before saving.

### Runtime notes

The current Java implementation uses ONNX Runtime CPU inference. A CUDA provider is not required for the configured CPU runtime. Native OpenCV and ONNX Runtime libraries must be available for the operating system and architecture where the backend runs.

The recognition behavior depends on the correct model files and compatible preprocessing. Keep the detection and recognition model files consistent with the implementation and its tests.

---

## Attendance workflow

1. A teacher opens an attendance session for a course.
2. An enrolled student retrieves their available open sessions.
3. The student captures an image using the frontend camera.
4. The frontend sends the image to `POST /api/attendance/face/{sessionId}`.
5. Spring Boot runs face detection and recognition locally using its ONNX models.
6. The backend resolves the recognized registration number to a student.
7. The attendance service validates the session and the authenticated student's eligibility.
8. The attendance result is persisted in MySQL.
9. The frontend displays the response and refreshes the attendance view.

The backend is responsible for validating session state, student identity, enrollment, and duplicate attendance. A successful face match by itself must not bypass the attendance business rules.

---

## File uploads

Profile pictures are stored on the backend filesystem under:

```text
uploads/profile-pictures/
```

They are exposed at:

```text
/uploads/profile-pictures/**
```

The profile-picture endpoint is:

```http
POST /api/student/{id}/profile-picture
Content-Type: multipart/form-data
```

The uploaded file field is named `image`. The application multipart limits are 5 MB per file and 6 MB per request.

Face registration/attendance images are processed for embeddings by the face pipeline. Face embedding persistence is handled by the configured embedding storage component; do not assume the original camera image is stored as the registered biometric template.

For production, use persistent storage for profile pictures and back up the database and registered face embeddings according to your retention policy.

---

## Build and tests

Run the automated tests:

```bash
./mvnw test
```

Run a clean build:

```bash
./mvnw clean package
```

Skip tests only when deliberately required:

```bash
./mvnw -DskipTests package
```

The executable JAR is generated under `target/`. To run the packaged application:

```bash
java -jar target/attendance-backend-0.0.1-SNAPSHOT.jar
```

Face-recognition tests may require the model files and native libraries to be present. Keep test fixtures and model paths aligned with the runtime configuration.

---

## Production deployment

1. Provision MySQL and create the application database.
2. Provision a Java 21 runtime compatible with the Spring Boot application.
3. Provide the required environment variables through the host's secret manager.
4. Set a strong JWT secret and unique database credentials.
5. Include or mount both ONNX model files at the configured model paths.
6. Ensure the runtime can load the ONNX Runtime and OpenCV native libraries.
7. Set `FRONTEND_URL` to the exact deployed frontend origin.
8. Configure SMTP when OTP and attendance emails are required.
9. Use persistent storage for profile pictures and durable storage/backup for face embeddings.
10. Activate the production profile and run the JAR.

Example:

```bash
export SPRING_PROFILES_ACTIVE=prod
java -jar target/attendance-backend-0.0.1-SNAPSHOT.jar
```

### Deployment considerations

- The model files increase deployment size and must be present in the deployed runtime.
- Check platform memory and disk limits; ONNX model loading and image processing require additional resources beyond the base Spring Boot application.
- Ensure native OpenCV and ONNX Runtime libraries are compatible with the deployment OS and CPU architecture.
- Use HTTPS for public API traffic.
- Keep MySQL and model/embedding storage private to trusted services.
- Persist uploaded profile pictures across restarts and redeployments.
- Add database backups, monitoring, log retention, and health checks.
- For production schema management, use explicit database migrations rather than depending indefinitely on Hibernate `ddl-auto=update`.

---

## Troubleshooting

### Application cannot start because a required property is missing

Check that these environment variables are set in the process that starts Spring Boot:

- `JWT_SECRET`
- `ADMIN_NAME`
- `ADMIN_EMAIL`
- `ADMIN_PASSWORD`

Also verify the MySQL password and database configuration. The initial admin password must have at least 12 characters.

### ONNX model file not found

- Check that `models/buffalo_l/det_10g.onnx` exists.
- Check that `models/buffalo_l/w600k_r50.onnx` exists.
- Confirm the application working directory.
- Confirm the configured Spring property paths.
- Check that the runtime user can read the files.

### ONNX Runtime or OpenCV native library error

- Use the Java version supported by this project.
- Verify the deployment OS and CPU architecture are supported by the dependency binaries.
- Do not remove or override the ONNX Runtime/OpenCV dependencies without checking model and image-processing tests.
- Review the startup logs for native-library loading errors.

### Face could not be detected

- Use an image with one clearly visible face.
- Avoid very dark, overexposed, or blurry images.
- Make sure the face is large enough in the captured frame.
- Confirm that the image is a supported JPEG or PNG file.
- Check the detection model path and ONNX session startup logs.

### Face recognition returns no match or an ambiguous match

- Confirm the student has a registered face embedding.
- Register a clear, current face image.
- Ensure the detection and recognition model files are correct.
- Check that the uploaded image contains exactly one face.
- Review the configured recognition threshold and ambiguity checks in the recognition implementation; do not weaken them without testing false-match behavior.

### Cannot connect to MySQL

- Confirm MySQL is running.
- Check `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`.
- Verify database permissions and network access.

### OTP email is not delivered

- Configure `MAIL_USERNAME` and `MAIL_PASSWORD`.
- Check SMTP host, port, and provider settings.
- Verify that the provider permits the configured authentication method.
- Review the application logs for mail delivery exceptions.

### Frontend reports a CORS error

Set `FRONTEND_URL` to the exact browser origin and restart the backend.

---

## Security and biometric data

- Never commit database credentials, JWT secrets, SMTP passwords, or production configuration values.
- Use a strong, unique JWT secret and protect it as a production secret.
- Enforce role, ownership, session, and enrollment checks in the backend.
- Use HTTPS for deployed API traffic.
- Restrict CORS to trusted frontend origins.
- Protect model files and face embeddings from unauthorized access.
- Biometric and attendance records are sensitive personal data. Define consent, lawful use, retention, deletion, access-control, and backup policies appropriate to your deployment.
- Avoid logging raw biometric images, full embeddings, access tokens, or passwords.
- Keep uploaded files and database backups in access-controlled persistent storage.
- Review model licensing and usage requirements before redistributing model files.

---

## Contributing

1. Fork the repository.
2. Create a feature branch.
3. Make a focused change.
4. Add or update tests.
5. Run the test suite and build.
6. Open a pull request describing the change.

Example:

```bash
git checkout -b feature/my-change
./mvnw test
./mvnw clean package
git add .
git commit -m "Describe the change"
git push origin feature/my-change
```

---

## License

No license is declared in the repository. Add a license file if you intend to grant others specific rights to use, modify, or distribute this project.
