# Milestone completion report

Project: **Development of Enterprise Procurement System** (Infosys / Vidzai Digital).
This report compares each requirement of the project description with what is implemented and how it was checked.

**Evidence legend**
- **UT**: covered by automated unit tests (50 tests, all passing).
- **MT**: tested manually through Swagger, PowerShell or the web application.
- **TBV**: built, but to be verified (see the checklist at the end) before it is presented as complete.
- **Not done**: not implemented.

## Milestone 1: Environment setup and procurement design

| Requirement | Status | Where |
|---|---|---|
| Java environment, Spring Boot, Hibernate, database connectivity | Complete (MT: application starts, connects to PostgreSQL 17) | `pom.xml`, `application.properties` |
| Procurement data models and database schema | Complete | `docs/db/schema.sql` (14 tables), `seed.sql`, `V2__forward_compatible_additions.sql` |
| Workflow architecture documentation | Complete | `docs/ARCHITECTURE.md` (state machines, approval design) |
| API specifications and integration plan | Complete | `docs/API_REFERENCE.md`, Swagger UI |
| Deliverable: functional project environment | Complete | `README.md` setup steps |

## Milestone 2: Procurement workflow development

| Requirement | Status | Evidence | Where |
|---|---|---|---|
| Supplier registration, validation, profile | Complete (unique tax ID, categories, status) | MT | `supplier/` |
| Supplier performance and compliance tracking | Complete (rating, compliance status, spend/orders per supplier) | MT | `supplier/`, `analytics/` |
| Categories, departments, approval hierarchies | Complete | MT | `category/`, `department/`, `approvalworkflow/` |
| Requisition creation, edit, submit, cancel | Complete | UT, MT | `requisition/` |
| Configurable multi-level authorization | Complete (workflow and steps are data, chosen by amount, editable through the API) | UT, MT | `approvalworkflow/`, `RequisitionService` |
| Automated routing and approval processing | Complete (one approval per step and round; approve, reject, return) | UT, MT | `approval/` |
| Workflow monitoring and exception handling | Complete (history, inbox, budget exceeded, no matching workflow, returned and resubmitted rounds) | UT, MT | `ApprovalService`, `RequisitionService` |
| Spending control | Complete (department annual budget checked at submit) | UT | `RequisitionService.checkDepartmentBudget` |

## Milestone 3: Purchase order and reporting development

| Requirement | Status | Evidence | Where |
|---|---|---|---|
| Purchase orders from approved requisitions | Complete (supplier must be active, compliant and registered for the item categories) | UT, MT | `purchaseorder/` |
| Lifecycle tracking | Complete (created, issued, confirmed, partially received, received, closed, cancelled) | UT, MT | `PurchaseOrderService` |
| Fulfilment monitoring and real-time status | Complete (received quantities, `fulfillmentPercent`, dashboard counts) | UT, MT | `PurchaseOrderResponse`, `analytics/` |
| Dashboards and operational reports | Complete | MT (dashboard shown with real data) | `analytics/`, `frontend/.../Dashboard.jsx` |
| Spend analysis and performance insights | Complete (by department, category, supplier, month; approver response time is approximate) | MT | `AnalyticsService` |
| Downloadable PDF and Excel reports | Complete (7 report types) | MT (download confirmed) | `report/` |
| Cost optimisation and trend analysis | Partial: trend and breakdown views exist; no automatic savings recommendations | MT | `AnalyticsService` |

## Milestone 4: Security, integration and deployment

| Requirement | Status | Evidence | Where |
|---|---|---|---|
| Role-based access control | Complete (JWT login, URL rules for master data, role and ownership rules in services) | UT (login), MT | `SecurityConfig`, services |
| REST APIs for enterprise integration | Complete: documented, versioned, token-secured, CORS-configurable. No ready-made connectors to specific ERP/SSO systems. | MT | all controllers, `docs/API_REFERENCE.md` |
| Audit logging and activity monitoring | Complete (insert-only trail, admin view, filters) | MT | `audit/` |
| Deployment and optimisation | **Not done yet** | | |
| Comprehensive documentation | Complete | | this `docs/` folder and `README.md` |

## Mentor's addition: chatbot

| Requirement | Status | Evidence |
|---|---|---|
| Explain procurement procedures | Complete (12 topics) | UT |
| Check records the user is authorised to see | Complete (goes through the normal services) | UT |
| Explain request statuses and the process | Complete | UT |
| Never bypass approval workflows | Complete (refuses action requests) | UT |
| No confidential data | Complete (no supplier or employee details; hidden records look identical to missing ones) | UT |
| Backend API, integrated in the UI, no secrets in the front end | Complete | MT |
| Graceful when an AI service is unavailable | Complete by design: no external AI service is used | |

## Frontend

| Screen | Status |
|---|---|
| Login, layout, dashboard, chatbot | Complete (MT) |
| Requisitions (list, create, edit, detail, submit, cancel) and approvals inbox | Complete (MT) |
| Purchase orders, suppliers, reports, audit log | **TBV** |

## Tests

50 automated unit tests, all passing: approval chain (9), requisitions (11), purchase orders (15), chatbot (10), login (4), plus the context-loading test.
Not automated: database integration tests, frontend tests, performance tests (see `KNOWN_LIMITATIONS.md`).

## Checklist to complete before presenting

Tick each item once you have seen it work yourself.

- [ ] Suppliers screen: register a supplier, evaluate it, activate it
- [ ] Purchase orders screen: create from an approved requisition, issue, confirm, receive in two parts, close
- [ ] Purchase order screen: cancel a new order and check the requisition returns to APPROVED
- [ ] Reports screen: one Excel and one PDF download open correctly
- [ ] Audit log screen (as admin): entries for the actions above
- [ ] An employee cannot see Suppliers, Approvals or Audit log in the menu
- [ ] `.\mvnw.cmd test` shows 50 tests passed
