# Enterprise Procurement System

Enterprise procurement platform built for the Infosys / Vidzai Digital internship project
**"Development of Enterprise Procurement System"**. It manages suppliers, purchase requisitions with
multi-level approval, purchase orders with delivery tracking, spend analytics, PDF/Excel reports, audit
trails and a built-in procurement chatbot.

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1.1, Spring Web MVC, Spring Data JPA (Hibernate 7), Spring Security (JWT) |
| Database | PostgreSQL 17 |
| API docs | springdoc OpenAPI / Swagger UI |
| Reports | Apache POI (Excel), OpenPDF (PDF) |
| Frontend | React 19, Vite 8, React Router, Recharts |
| Tests | JUnit 5, Mockito, AssertJ (50 unit tests) |

## What the system does

- **Master data:** departments, categories, users and roles, suppliers (registration, compliance, rating, status), configurable approval workflows.
- **Requisitions:** employees raise requests with items, submit them, and the system picks the approval chain by total amount and checks the department budget.
- **Approvals:** step-by-step approval by role (Manager, Department Head, Finance Head); approve, reject or return with comments; full approval history.
- **Purchase orders:** created from approved requisitions for an active, compliant supplier; issue, supplier confirmation, partial or full goods receipt, close or cancel.
- **Analytics and reports:** dashboard (status counts, spend by department/category/supplier, monthly trend) and 7 downloadable reports in PDF or Excel.
- **Security and audit:** JWT login, role-based access, and an audit trail of every important action.
- **Chatbot:** rule-based assistant that explains procedures and looks up records the user may see; it never changes data.

## Quick start

### 1. Prerequisites
JDK 21, PostgreSQL 17, Node.js 20.19+ (or 22.12+). IntelliJ IDEA is optional.

### 2. Database
This project expects PostgreSQL on **port 5433** (change `spring.datasource.url` in
`src/main/resources/application.properties` if yours differs).

```sql
-- as the postgres superuser
CREATE USER procurement_user WITH PASSWORD 'ChangeMe123!';
CREATE DATABASE procurement_db OWNER procurement_user;
```

Then run the three scripts in `docs/db` **in this order**, connected to `procurement_db` as `procurement_user`:

```
psql -h localhost -p 5433 -U procurement_user -d procurement_db -f docs/db/schema.sql
psql -h localhost -p 5433 -U procurement_user -d procurement_db -f docs/db/seed.sql
psql -h localhost -p 5433 -U procurement_user -d procurement_db -f docs/db/V2__forward_compatible_additions.sql
```

### 3. Backend
```
.\mvnw.cmd spring-boot:run          (Windows)
./mvnw spring-boot:run              (macOS / Linux)
```
It starts on http://localhost:8080. API documentation: http://localhost:8080/swagger-ui.html

On the first start with an empty users table, sample users are created (see below).

### 4. Frontend
```
cd frontend
npm install
npm run dev
```
Open http://localhost:5173 (the port must stay 5173, it is the origin the backend allows).

### 5. Sample users
All sample users have the password `Password@123`.

| Email | Role | Department |
|---|---|---|
| admin@procurement.test | ADMIN | Information Technology |
| asha.employee@procurement.test | EMPLOYEE | Information Technology |
| ravi.manager@procurement.test | MANAGER | Information Technology |
| meena.head@procurement.test | DEPARTMENT_HEAD | Information Technology |
| kiran.finance@procurement.test | FINANCE_HEAD | Finance |
| suresh.procurement@procurement.test | PROCUREMENT_OFFICER | Finance |

### 6. Tests
```
.\mvnw.cmd test
```
Expected: `Tests run: 50, Failures: 0, Errors: 0`. The unit tests use mocks and do not touch the database.
(The one context-loading test needs the database to be running.)

## Configuration

| Setting | Where | Default |
|---|---|---|
| Database user / password | env `DB_USERNAME`, `DB_PASSWORD` | `procurement_user` / `ChangeMe123!` |
| JWT signing secret (32+ characters) | env `APP_JWT_SECRET` or `app.jwt.secret` | built-in **development** secret |
| Token lifetime | `app.jwt.expiry-minutes` | 120 |
| Allowed frontend origins | `app.cors.allowed-origins` | `http://localhost:5173,http://localhost:3000` |
| Create sample users on first start | `app.seed-sample-users` | `true` (turn **off** in production) |
| Backend address used by the frontend | `frontend/.env` → `VITE_API_URL` | `http://localhost:8080` |

## Project layout

```
src/main/java/com/infosys/procurement_system/
  common/          shared pieces: BaseEntity, PageResponse, error handling, CurrentUserProvider
  config/          security, OpenAPI, password encoder, sample data
  security/        login (JWT), error responses for 401/403
  audit/           audit trail (service, entity, admin view)
  role/ user/ department/ category/ supplier/ approvalworkflow/    master data
  requisition/ approval/ purchaseorder/                              business workflows
  analytics/ report/                                                 dashboards and downloads
  chatbot/                                                           procurement assistant
src/test/java/...  unit tests per area
docs/db/           schema.sql, seed.sql, V2 additions
docs/              architecture, API reference, milestone report, limitations, review guide
frontend/          React single-page app
```

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [API reference](docs/API_REFERENCE.md)
- [Milestone completion report](docs/MILESTONE_REPORT.md)
- [Mentor review guide and demo script](docs/MENTOR_REVIEW_GUIDE.md)
- [Known limitations and future work](docs/KNOWN_LIMITATIONS.md)
