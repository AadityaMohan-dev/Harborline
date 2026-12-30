# Trucking Platform MVP Backend

Java 21 / Spring Boot API backed by PostgreSQL, Spring Data JPA, and Flyway.
The existing deterministic synthetic fixtures are inserted into the database
idempotently on startup. Container status-event history and confirmed
assignments are persisted as well.

Transporters own their vehicles and drivers through normalized database
relationships. The seeded operator/driver assignments are synthetic demo data:
DRV-71 and DRV-74 belong to Coastal Haulage, DRV-72 to Western Freight, and
DRV-73 to Metro Logistics.

## Run

Install Java 21 and PostgreSQL. Create a database named `trucking` and provide
its connection settings through environment variables. On the first startup,
configure a bootstrap administrator; its password is hashed and stored, and
the environment values are not applied again after an enabled administrator
exists.

```bash
cd /Users/computer/trucking-platform-mvp/backend
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
export DATABASE_URL=jdbc:postgresql://localhost:5432/trucking
export DATABASE_USERNAME=your_database_user
export DATABASE_PASSWORD=your_database_password
export BOOTSTRAP_ADMIN_EMAIL=admin@example.com
printf 'Bootstrap admin password: '
read -r -s BOOTSTRAP_ADMIN_PASSWORD
printf '\n'
export BOOTSTRAP_ADMIN_PASSWORD
gradle bootRun --args='--server.address=127.0.0.1'
```

When prompted, type a unique password of 12 to 128 characters and press Enter.
The password input is hidden: no characters or asterisks will appear as you
type. If no bootstrap administrator is configured, the app logs a warning and
protected APIs remain inaccessible until one is provisioned. Bootstrap values
do not reset or change existing accounts.

The API is available at `http://localhost:8080/api/v1`. Local accounts use
server-side sessions, BCrypt password hashes, and CSRF tokens for state-changing
requests. Set `SESSION_COOKIE_SECURE=true` when serving behind HTTPS. Do not
expose this synthetic-data demo publicly; production deployment still needs
HTTPS, a managed identity provider, rate limiting, and operational hardening.

Roles: Admin manages accounts and has full access; Dispatcher reads operations
and manages assignments; Fleet Manager manages transporter/fleet records;
Transporter Operator manages only its own fleet and sees only its assigned
jobs; Customer Read-only sees status and ETA for shipments whose `customerName`
matches its account scope. Customer scoping currently uses demo names rather
than a normalized customer-company relationship. Administrators can create and
disable accounts, but password reset and self-service password change are not
implemented in this pilot.
Flyway applies schema migrations at startup; Hibernate validates the migrated
schema. `DATABASE_URL` defaults to the local `trucking` database URL, while
`DATABASE_USERNAME` and `DATABASE_PASSWORD` must be supplied.

## Milestones and email notifications

Admin and Dispatcher can record milestones for any container. A Transporter
Operator can record transit, delay, and delivery milestones only for its
transporter's assigned containers. Delay reports require a note and revised
future ETA; transit updates require a future ETA. Customer shipment responses
include ETA source and update time.

Customer email notifications are off until the customer explicitly opts in.
Only release, delay, and in-transit milestones generate email outbox records.
Email delivery is disabled by default; without SMTP configuration, deliveries
remain visibly pending. To enable SMTP delivery, configure these variables
locally before starting the backend:

```bash
export EMAIL_NOTIFICATIONS_ENABLED=true
export SMTP_HOST=your.smtp.host
export SMTP_PORT=587
export SMTP_USERNAME=your_smtp_username
export SMTP_PASSWORD=your_smtp_password
export EMAIL_FROM=notifications@example.com
```

Do not commit SMTP credentials or paste them into chat. Email is the only
external channel in this slice; SMS, WhatsApp, and public tracking links remain
out of scope.

## Test

```bash
cd /Users/computer/trucking-platform-mvp/backend
gradle test
```

Tests use an in-memory H2 database only through the `test` profile to validate
JPA, Flyway migrations, persistence, assignment behavior, session authentication,
CSRF handling, role enforcement, and account scoping. H2 is not used at runtime.
