# Architecture

## 1. The big picture

```mermaid
flowchart LR
    U[User in browser] --> F[React app<br/>localhost:5173]
    F -- "REST + JSON<br/>Authorization: Bearer token" --> S[Spring Boot API<br/>localhost:8080]
    S --> DB[(PostgreSQL<br/>procurement_db)]
    S --> R[PDF / Excel<br/>report writers]
```

A three-part design: a React single-page app, a stateless Spring Boot REST API, and a PostgreSQL database.
The browser never talks to the database. Every rule is enforced in the backend; the frontend only hides
buttons that would not work anyway.

## 2. Backend structure (layers)

Every feature follows the same pattern, so a new reader can find things quickly:

```
Controller  ->  Service  ->  Repository  ->  Database
(HTTP, JSON)    (business rules,   (Spring Data JPA)
                 transactions)
```

- **Controller:** receives the request, validates the body (`@Valid`), calls one service method. No business logic.
- **Service:** all rules live here (who may do what, status transitions, budget check). Each public method is a
  database transaction, so a business change and its audit entry are saved together or not at all.
- **Repository:** Spring Data interfaces; custom queries only where needed.
- **DTOs:** Java records (`...Request` / `...Response`) so entities are never sent over the wire.
- **Shared code (`common`):** `BaseEntity` (created/updated timestamps), `PageResponse` (one list format for
  every endpoint), `GlobalExceptionHandler` (one JSON error format), `CurrentUserProvider`.

### One request, end to end: "an employee submits a requisition"

1. The React page calls `api.post('/requisitions/12/submit', {justification})`. `api.js` adds the saved JWT.
2. Spring Security validates the token signature and expiry and fills in the user's role.
3. `RequisitionController.submit` validates the JSON body.
4. `RequisitionService.submit` (one transaction):
   - checks the caller owns the requisition and its status is DRAFT or RETURNED;
   - finds the approval workflow whose amount range covers the total;
   - checks that this year's committed spend plus the total fits the department budget;
   - creates one `approvals` row per workflow step, sets the status to PENDING_APPROVAL;
   - writes an audit entry (`AuditService.record`).
5. The updated requisition is returned as a `RequisitionResponse`. Any rule violation is thrown as an exception
   and `GlobalExceptionHandler` turns it into a uniform JSON error (400, 403, 404 or 409).

## 3. Security design

| Concern | How it is handled |
|---|---|
| Login | `POST /api/v1/auth/login` checks the BCrypt password hash and returns a signed JWT (HS256, 120 minutes) with claims `uid` and `role`. |
| Every other call | A Spring Security resource-server filter validates the token. No token or a bad one: **401** in the standard JSON error shape. |
| Coarse access (master data) | One list of URL rules in `SecurityConfig` (for example only ADMIN manages users and reads the audit log). |
| Fine access (business rules) | In the services: a requester cannot approve their own requisition, an approver must hold the role of the current step, managers only act inside their department, only procurement/admin touch purchase orders. Wrong role: **403**. |
| Who is the caller? | Services ask `CurrentUserProvider`, which reads the user id from the token. The first version of the project used a header-based provider; swapping in JWT changed one class and no service. |
| Deactivated users | `JwtCurrentUserProvider` treats an inactive user as logged out on the next call. |
| Secrets | Database password and JWT secret come from environment variables, never from the front end. |

## 4. Data model (14 tables)

```mermaid
erDiagram
    roles ||--o{ users : has
    departments ||--o{ users : employs
    users ||--o{ purchase_requisitions : requests
    departments ||--o{ purchase_requisitions : owns
    purchase_requisitions ||--|{ requisition_items : contains
    categories ||--o{ requisition_items : classifies
    approval_workflows ||--|{ approval_workflow_steps : defines
    roles ||--o{ approval_workflow_steps : approves
    purchase_requisitions ||--o{ approvals : needs
    approval_workflow_steps ||--o{ approvals : instance_of
    purchase_requisitions ||--o| purchase_orders : becomes
    suppliers ||--o{ purchase_orders : receives
    suppliers }o--o{ categories : supplies
    purchase_orders ||--|{ po_items : lists
    requisition_items ||--o{ po_items : ordered_as
```
`audit_logs` stands alone and records who did what to which record.

Key ideas:
- **Approval workflows are data, not code.** The seeded rule is `min_amount <= total < max_amount`:
  Low value (0 to 50,000): Manager. Medium (50,000 to 500,000): Manager then Department Head.
  High (500,000 and above): Manager, Department Head, then Finance Head. Admin and Finance Head can edit them through the API.
- **Approvals are rows created at submit time**, one per step and per round. Returning a requisition and resubmitting
  creates a new round, so the history of every decision is kept.
- **Business numbers** (`PR-2026-00001`, `PO-2026-00001`) come from database sequences.
- `purchase_requisitions` has a `version` column (optimistic locking) to stop two people changing it at once.

## 5. State machines

Requisition:

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PENDING_APPROVAL: submit
    RETURNED --> PENDING_APPROVAL: submit (new round)
    PENDING_APPROVAL --> APPROVED: last step approved
    PENDING_APPROVAL --> REJECTED: rejected
    PENDING_APPROVAL --> RETURNED: returned
    DRAFT --> CANCELLED: cancel
    PENDING_APPROVAL --> CANCELLED: cancel
    RETURNED --> CANCELLED: cancel
    APPROVED --> CONVERTED: purchase order created
    CONVERTED --> APPROVED: purchase order cancelled
```

Purchase order:

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> ISSUED: issue
    ISSUED --> CONFIRMED: supplier confirms
    CONFIRMED --> PARTIALLY_RECEIVED: some goods arrive
    CONFIRMED --> RECEIVED: all goods arrive
    PARTIALLY_RECEIVED --> RECEIVED: rest arrives
    RECEIVED --> CLOSED: close
    CREATED --> CANCELLED: cancel
    ISSUED --> CANCELLED: cancel
    CONFIRMED --> CANCELLED: cancel
```

## 6. Audit trail

Every important action calls `AuditService.record(entityType, entityId, action, details)` inside the same
transaction as the change. The `audit_logs` table is insert-only. Admins read it through `GET /api/v1/audit-logs`
(filter by record type and action) or the **Audit log** page. Recorded actions: create, update, status change,
submit, approve, reject, return, cancel, issue, confirm, receive, close, login, and unanswered chatbot questions.

## 7. Analytics and reports

`AnalyticsService` runs read-only JPQL queries (spend excludes cancelled purchase orders; managers and department
heads see only their own department). `ReportService` builds report tables **by calling the same services**, so a
downloaded report always matches the dashboard and obeys the same access rules. Two small writers turn a table
into an Excel (`ExcelReportWriter`) or PDF (`PdfReportWriter`) file.

## 8. Chatbot design

A deliberately simple, safe, rule-based design (no external AI service or API key):

1. **Action guard:** a message that starts with an action verb plus a PR/PO number ("approve PR-2026-00001") is refused. The bot cannot bypass the approval workflow.
2. **Record lookups:** a PR-/PO- number is looked up through `RequisitionService` / `PurchaseOrderService`, which already enforce who may view what. "Not found" and "not allowed" produce the same answer, so existence is not leaked. Supplier and employee details are never shown.
3. **Live data answers:** "What approvals does 80,000 need?" reads the real workflows from the database; "What is waiting for my approval?" and "Show my requisitions" read the user's own data.
4. **Knowledge base:** 12 fixed procedure topics matched by keywords.
5. **Fallback:** an honest "I'm not sure" and an audit entry (`CHATBOT_UNANSWERED`) so the team can see what to teach it next. A language model can be added at exactly this point without changing anything else.

## 9. Frontend structure

`api.js` (all backend calls, token handling, file downloads) and `auth.jsx` (login state) are the only places that
know about the backend. `components/Layout.jsx` holds the sidebar menu with role-based entries. Each screen is one
file in `pages/`. Expired tokens return the user to the login page automatically.
