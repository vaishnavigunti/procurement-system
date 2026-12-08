# API reference

Base URL: `http://localhost:8080/api/v1`. Interactive documentation: `/swagger-ui.html`.
All endpoints except `POST /auth/login` need the header `Authorization: Bearer <token>`.

**Errors** always have the same shape:

```json
{ "timestamp": "...", "status": 409, "error": "Conflict",
  "message": "Department budget exceeded: ...", "path": "/api/v1/requisitions/5/submit", "fieldErrors": [] }
```
400 invalid input or rule broken, 401 not logged in, 403 role or ownership not allowed, 404 not found, 409 conflict with current state.

**Lists** are paged: `?page=0&size=20&sort=id,desc` and return
`{ "content": [...], "page": 0, "size": 20, "totalElements": 57, "totalPages": 3 }`.

Roles: `ADMIN`, `EMPLOYEE`, `MANAGER`, `DEPARTMENT_HEAD`, `FINANCE_HEAD`, `PROCUREMENT_OFFICER`.
"Any user" means any logged-in user.

## Authentication

| Method and path | Purpose | Who |
|---|---|---|
| `POST /auth/login` | Body `{email, password}`; returns `{token, tokenType, expiresInSeconds, user}` | Public |
| `GET /auth/me` | The logged-in user | Any user |

## Master data

| Method and path | Purpose | Who |
|---|---|---|
| `GET /roles` | List roles | Any user |
| `GET /users`, `GET /users/{id}` | List / read users | Admin |
| `POST /users`, `PUT /users/{id}`, `PATCH /users/{id}/status` | Create / update / (de)activate a user | Admin |
| `GET /departments`, `GET /departments/{id}` | Read departments | Any user |
| `POST`, `PUT /departments`, `PATCH /departments/{id}/status` | Manage departments (budget, head) | Admin |
| `GET /categories`, `GET /categories/{id}` | Read categories | Any user |
| `POST`, `PUT /categories`, `PATCH /categories/{id}/status` | Manage categories | Admin, Procurement officer |
| `GET /suppliers`, `GET /suppliers/{id}` (filters `status`, `q`) | Read suppliers | Admin, Procurement officer, Finance head, Manager, Department head |
| `POST /suppliers`, `PUT /suppliers/{id}` | Register / edit a supplier | Admin, Procurement officer |
| `PATCH /suppliers/{id}/status` | Body `{status, reason}`: PENDING, ACTIVE, SUSPENDED, BLACKLISTED | Admin, Procurement officer |
| `PATCH /suppliers/{id}/evaluation` | Body `{complianceStatus, performanceRating}` | Admin, Procurement officer |
| `GET /approval-workflows`, `GET /approval-workflows/{id}` | Read approval workflows | Any user |
| `POST`, `PUT /approval-workflows`, `PATCH /approval-workflows/{id}/status` | Configure approval chains | Admin, Finance head |

## Requisitions and approvals

| Method and path | Purpose | Who |
|---|---|---|
| `POST /requisitions` | Create a DRAFT (title, priority, items) | Any user |
| `GET /requisitions` (filters `status`, `mine`) | List (own; department for managers/heads; all for admin, finance, procurement) | Any user |
| `GET /requisitions/{id}` | Read one | Requester, same-department manager/head, admin, finance, procurement |
| `PUT /requisitions/{id}` | Edit while DRAFT or RETURNED | Requester |
| `POST /requisitions/{id}/submit` | Body `{justification}`; picks the workflow, checks the budget | Requester |
| `POST /requisitions/{id}/cancel` | Body `{reason}` | Requester, admin |
| `GET /requisitions/{id}/approvals` | Approval history by round and step | Anyone who may view it |
| `POST /requisitions/{id}/approve` | Body `{comments?}` | Holder of the current step's role (not the requester) |
| `POST /requisitions/{id}/reject` | Body `{comments}` (required) | same |
| `POST /requisitions/{id}/return` | Body `{comments}` (required) | same |
| `GET /approvals/pending` | The caller's approval inbox | Any user (empty unless they hold an approver role) |

## Purchase orders

All lifecycle actions are for **Admin and Procurement officer**; reading follows the requisition's visibility.

| Method and path | Purpose |
|---|---|
| `POST /purchase-orders` | Body `{requisitionId, supplierId, expectedDeliveryDate?, paymentTerms?, deliveryAddress?}` |
| `GET /purchase-orders` (filters `status`, `supplierId`), `GET /purchase-orders/{id}` | List / read (with `fulfillmentPercent`) |
| `POST /purchase-orders/{id}/issue` | CREATED to ISSUED |
| `POST /purchase-orders/{id}/confirm` | Body `{confirmedDeliveryDate}`; ISSUED to CONFIRMED |
| `POST /purchase-orders/{id}/receive` | Body `{lines:[{itemId, quantity}]}`; partial or full receipt |
| `POST /purchase-orders/{id}/close` | Body `{comments?}`; RECEIVED to CLOSED |
| `POST /purchase-orders/{id}/cancel` | Body `{reason}`; before any goods arrive |

## Analytics, reports, audit, chatbot

| Method and path | Purpose | Who |
|---|---|---|
| `GET /analytics/summary` | Counts by status, awaiting approval, PO value, active suppliers | Admin, Finance, Procurement, Manager*, Department head* |
| `GET /analytics/spend/by-department`, `/by-category`, `/by-supplier` (filters `from`, `to`, `departmentId`) | Spend breakdowns | same |
| `GET /analytics/spend/monthly` (`year`) | Twelve months of spend | same |
| `GET /analytics/approvals/performance` | Decisions per approver role | same |
| `GET /reports/{type}?format=PDF\|EXCEL&from&to&departmentId` | Download. Types: `SPEND_BY_DEPARTMENT`, `SPEND_BY_CATEGORY`, `SPEND_BY_SUPPLIER`, `MONTHLY_SPEND`, `APPROVER_PERFORMANCE` (analytics roles), `REQUISITIONS`, `PURCHASE_ORDERS` (any user, own scope) | see left |
| `GET /audit-logs` (filters `entityType`, `entityId`, `action`) | Audit trail | Admin |
| `POST /chatbot/ask` | Body `{message}`; returns `{reply, intent, suggestions}` | Any user |
| `GET /chatbot/suggestions` | Starter questions for the caller's role | Any user |

\* Managers and department heads only see their own department.
