# Known limitations and future work

An honest list of what the system does not do yet. None of these block the demo, but they matter before real use.

## Security

- **Development defaults must be changed for any real deployment:** the built-in JWT secret, the default database password (`ChangeMe123!`) and the sample users with the shared password `Password@123`. Set `APP_JWT_SECRET`, `DB_PASSWORD`, and `app.seed-sample-users=false`.
- **Role changes take effect at the next login.** URL-level role rules read the role stored in the token (valid for 120 minutes). A deactivated user is blocked by the services immediately, but their role-based URL access remains until the token expires.
- No refresh tokens, no server-side logout (the token is simply discarded by the browser), no password change or reset, no account lock-out or login rate limiting.
- The token is kept in the browser's `localStorage`. A production system should prefer an HttpOnly cookie or short-lived tokens with refresh.
- The audit trail has an `ip_address` column that is not filled in yet.

## Data and database

- The schema is created by hand-run SQL scripts and Hibernate is set to `ddl-auto=update`. A migration tool (Flyway or Liquibase) and `ddl-auto=validate` would be safer.
- Money has no currency or tax (GST) handling; amounts are plain numbers.
- Records are deactivated, not deleted (by design), so old data accumulates.

## Functional gaps

- No email or in-app notifications (approvers must open the Approvals page).
- No file attachments (quotations, invoices, delivery notes).
- Purchase orders do not support editing after creation, partial cancellation, price changes against the requisition estimate, invoices or payment matching.
- One requisition becomes exactly one purchase order, with one supplier.
- Approval delegation (a substitute when the approver is absent) and escalation timers do not exist.
- Reports and the dashboard: departments with no spend are not listed in "spend by department"; "average hours" per approver role is approximate (measured from the latest submission); there are no automatic cost-saving recommendations.
- A concurrent-edit conflict on a requisition (optimistic locking) is not yet turned into a friendly message.

## Chatbot

- Rule-based and English only; it understands a fixed set of procedure topics, PR/PO numbers, amounts and a few phrases.
- It cannot look up suppliers, employees or purchase orders by name, and it does not remember earlier messages in a conversation.

## Quality and operations

- Automated tests are unit tests with mocks. There are no database integration tests, no end-to-end browser tests, and no frontend unit tests.
- The frontend bundle is a single file of about 675 kB (no code splitting yet).
- Deployment is not done: there is no Dockerfile, CI pipeline, production profile or hosting configuration yet.
- Logging is the Spring default; `spring.jpa.show-sql=true` should be turned off in production.

## Suggested next steps (in priority order)

1. Deployment: production profile, environment variables, backend and frontend hosting.
2. Flyway migrations and a clean production seed (no sample users).
3. Database integration tests (Testcontainers) and a few end-to-end browser tests of the main workflow.
4. Notifications for pending approvals.
5. Password change, token refresh and login rate limiting.
6. Attachments on requisitions and purchase orders.
