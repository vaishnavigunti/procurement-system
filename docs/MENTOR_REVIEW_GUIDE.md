# Mentor review guide

A 15-minute demo script, the key points to explain, and likely questions with answers.

## Before the demo (5 minutes)

1. Start PostgreSQL, then the backend (`.\mvnw.cmd spring-boot:run`) and the frontend (`npm run dev` in `frontend`).
2. Open http://localhost:5173 and sign in once as admin to confirm everything is up.
3. Have Swagger open in a second tab: http://localhost:8080/swagger-ui.html
4. Keep a PR number ready from an earlier test, in case you want to show the chatbot's status lookup.
5. Optional: show `.\mvnw.cmd test` passing (50 tests) in IntelliJ.

All sample users use the password `Password@123`.

## Demo script

| # | Who | What to do | What to say |
|---|---|---|---|
| 1 | Admin | Show the **Dashboard**: status counts, spend against budget, monthly spend | "This is live data from the database. Managers see only their own department." |
| 2 | Suresh (procurement officer) | **Suppliers**: register a supplier, evaluate it as compliant, activate it | "A supplier must be active, compliant and registered for the right categories before it can get an order." |
| 3 | Asha (employee) | **Requisitions**: new requisition (for example 60,000), save as draft, submit with a justification | "At submit the system picks the approval chain by amount and checks the department budget." |
| 4 | Asha | Ask the **assistant**: "What approvals does 60,000 need?" and "Status of PR-..." | "The chatbot reads the real workflow rules and only shows records Asha may see." |
| 5 | Ravi (manager) | **Approvals**: approve step 1. Show **Return** with a comment on another requisition | "Approvers act in order. A return sends it back and starts a new round when resubmitted." |
| 6 | Meena (department head) | Approve the final step; status becomes APPROVED | "Each step needs a specific role. Nobody can approve their own request." |
| 7 | Suresh | **Purchase orders**: create from the approved requisition, issue, confirm, receive part, receive the rest, close | "The order tracks delivered quantity and cannot receive more than ordered." |
| 8 | Suresh or Admin | **Reports**: download one Excel and one PDF | "Reports use the same code as the dashboard, so the numbers always match." |
| 9 | Admin | **Audit log**: filter by Requisition, then Purchase order | "Every action is recorded with who, what and when, in the same transaction as the change." |
| 10 | Asha | Try the chatbot: "approve PR-..." | "The assistant is read-only. It cannot bypass the approval workflow." |

If you have time, show one failure on purpose: submit a requisition larger than the department budget (or try approving as the wrong role) to show the clear error message.

## Points worth explaining in your own words

- **Layers:** controller (HTTP), service (business rules and transactions), repository (database). Rules are only in services.
- **Approval chains are data:** a workflow is rows in `approval_workflows` and `approval_workflow_steps`, so the chain can change without code changes.
- **Same transaction:** a business change and its audit entry are saved together or not at all.
- **Security in two levels:** URL rules for master data, business rules in services (ownership, role of the current step, department).
- **JWT:** login returns a signed token; the server stays stateless.
- **Replaceable pieces:** `CurrentUserProvider` let the project move from a header-based test login to JWT without touching any service.
- **Chatbot safety:** read-only, goes through the normal services, hides records without revealing that they exist, logs what it cannot answer.
- **Tests:** 50 automated tests cover the rules most likely to break: approval order, budget, purchase order receiving, chatbot permissions, login.

## Likely questions

**Why a rule-based chatbot and not an LLM?** It needs no API key, no cost and no network, it is predictable and safe for financial data, and it cannot invent answers. It is built so a language model can be added at one place (the fallback) later.

**How do you stop an employee approving their own request?** `ApprovalService` refuses when the approver is the requester, and also checks the role of the current step and, for managers and heads, the department. This is covered by unit tests.

**What happens if two people edit the same requisition?** The table has a version column (optimistic locking), so the second save is rejected instead of silently overwriting. (The error message for this case is not yet friendly; see limitations.)

**How is the budget check done?** At submit, the system adds this year's pending, approved and converted requisitions of the department to the new total and compares it with the department's annual budget.

**Can approval rules be changed?** Yes. Admin or the finance head can edit workflows through the API (amount ranges and the role at each step).

**What is not finished?** Deployment, email notifications, document attachments, database integration tests and frontend tests. These are listed in `KNOWN_LIMITATIONS.md`.

**How does it integrate with other enterprise systems?** Through the documented, token-secured REST API with configurable CORS. There are no ready-made connectors for a specific ERP or single sign-on yet.

## If something goes wrong during the demo

| Problem | Quick fix |
|---|---|
| Login page says "Cannot reach the server" | The backend is not running, or is not on port 8080. |
| A page shows a red message | Read it, it is the backend's explanation (for example "Department budget exceeded"). That is often the point of the demo. |
| Browser shows an old screen | Press `Ctrl + F5`. |
| Token expired | You are sent back to login; sign in again. |
