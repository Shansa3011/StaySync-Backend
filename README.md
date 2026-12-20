# StaySync Backend

**An accommodation booking and management REST API built with Java 21 and Spring Boot.**

StaySync models the backend of a hotel reservation marketplace: hotel managers register properties and room types, guests discover accommodations and reserve rooms, and Stripe Checkout handles payments. The application focuses on the engineering challenges behind booking systems — date-based inventory, concurrent reservations, dynamic pricing, booking state transitions, and webhook-driven payment confirmation.

**Architecture:** Layered monolith · **Database:** PostgreSQL · **Authentication:** JWT · **Payments:** Stripe

## Contents

- [Core features](#core-features)
- [Technology stack](#technology-stack)
- [System architecture](#system-architecture)
- [Business workflows](#business-workflows)
- [Data model](#data-model)
- [API reference](#api-reference)
- [Getting started](#getting-started)
- [Project structure](#project-structure)
- [Testing and current scope](#testing-and-current-scope)

## Core features

| Module | Functionality |
| --- | --- |
| Authentication | User registration, BCrypt password hashing, JWT access and refresh tokens, stateless request authentication |
| Hotel management | Create, retrieve, update, delete and activate properties; manage associated room types |
| Hotel discovery | Paginated city and date-range search using aggregated daily prices; property and room information |
| Inventory | Generate date-specific room inventory for one year; maintain total, reserved and booked counts |
| Reservations | Reserve rooms for a date range, associate guests, enforce booking ownership and check reservation age |
| Dynamic pricing | Compose base, surge, occupancy, urgency and holiday pricing rules; refresh stored prices hourly |
| Payments | Create Stripe Checkout sessions, verify webhook signatures, process successful checkout events and request refunds on cancellation |
| API responses | DTO mapping, a consistent JSON response envelope, and centralized exception handling |

The backend differentiates two roles: **guest** (`GUEST`) and **hotel manager** (`HOTEL_MANAGER`). Hotel management endpoints require the manager role; booking endpoints require an authenticated user.

## Technology stack

| Layer | Technology | Purpose |
| --- | --- | --- |
| Language / runtime | Java 21 (LTS) | Application runtime |
| Backend framework | Spring Boot 4.0.0 | Application configuration and dependency management |
| HTTP layer | Spring Web MVC 7.0.1, embedded Tomcat 11.0.14 | REST endpoints and JSON request/response handling |
| Security | Spring Security 7.0.0, JJWT 0.12.6, BCrypt | Role-based authorization, JWT signing/verification and password hashing |
| Persistence | Spring Data JPA, Hibernate ORM 7.1.8.Final | Entity relationships, queries, transactions and locking |
| Database | PostgreSQL (JDBC driver 42.7.8) | Relational inventory, hotels, bookings and user data |
| Payments | Stripe Java SDK 28.2.0 | Hosted checkout, payment webhooks and refunds |
| Scheduling | Spring Scheduling | Hourly pricing updates |
| Mapping / utilities | ModelMapper 3.2.6, Lombok | DTO conversion and boilerplate reduction |
| Build / testing | Maven 3.9.11 (via wrapper 3.3.4), JUnit Jupiter 6.0.1, Spring Boot Test | Reproducible builds and application-context testing |

PostgreSQL is the configured database. Although the Maven project also includes a MySQL driver, certain entity columns use PostgreSQL-specific array types; MySQL compatibility is not established. No PostgreSQL server version is pinned by the repository.

## System architecture

StaySync is a **single deployable Spring Boot application** organized into controller, service, repository and domain layers. It is not a microservices system. PostgreSQL is the source of truth for booking and inventory data; Stripe is an external payment service.

```text
Guest / manager client
        |
        | HTTP / JSON + bearer token
        v
+---------------------------------------------------------+
| StaySync Spring Boot application                        |
|                                                         |
| Spring Security / JWT filter                            |
|        |                                                |
|        v                                                |
| REST controllers -----> DTOs / response / error advice  |
|        |                                                |
|        v                                                |
| Business services ----> Pricing engine                  |
|        |                     ^                          |
|        |                     |                          |
|        |                Scheduled price updater         |
|        |                     |                          |
|        v                     v                          |
| Spring Data JPA repositories                            |
+-------------------------|-------------------------------+
                          | JPA / Hibernate
                          v
                      PostgreSQL

External payment integration:
  Business services  --> Stripe API (checkout / refunds)
  Guest client       --> Stripe hosted checkout
  Stripe             --> Security filter (signed webhook)
```

### Architecture decisions

| Decision | Why it matters |
| --- | --- |
| Layered architecture | Separates HTTP contracts, business rules and database access; keeps the application deployable as one service. |
| Daily inventory records | Captures availability and pricing independently for each room type and date, instead of storing only a single availability value on a room. |
| Pessimistic row locking | Serializes competing updates to selected inventory rows inside booking transactions to reduce overselling risk. |
| Database-side conditional updates | Update reservation and booking counts using repository queries with capacity conditions, rather than relying only on in-memory checks. |
| Composable pricing rules | Implements a `PricingStrategy` interface with decorator-style wrappers so individual pricing rules can be combined or extended. |
| Precomputed daily minimum prices | A scheduled job aggregates pricing per hotel and date for a lightweight search read model. |
| Hosted checkout and webhooks | The application delegates card payment interaction to Stripe and uses signed webhook events to drive confirmation. |

## Business workflows

### 1. Hotel onboarding and availability

```text
Manager creates hotel (inactive)
        |
        v
Manager creates room types
        |
        v
Manager activates hotel
        |
        v
Generate daily inventory for the next year
        |
        v
Hourly pricing update
        |
        v
Daily hotel minimum-price records
        |
        v
Hotel discovery API
```

- Creating a hotel associates it with the current manager and marks it inactive.
- Activation generates inventory for each existing room from today through the same date next year, inclusive. Adding a new room to an active hotel initializes its inventory as well.
- Each inventory record contains the total number of rooms, reserved count, booked count, surge factor, nightly price and closure flag.
- Search uses `HotelMinPrice` records for active properties matching the city and date range. The current search query returns aggregated pricing; the definitive capacity check occurs when a reservation is initialized.

### 2. Booking and payment lifecycle

```mermaid
sequenceDiagram
    actor Guest
    participant API as Booking API / service
    participant DB as PostgreSQL
    participant Stripe

    Guest->>API: POST /bookings/init
    API->>DB: Lock available inventory rows for date range
    API->>DB: Increase reserved_count and save booking (RESERVED)
    API-->>Guest: Booking ID and calculated amount
    Guest->>API: POST /bookings/{id}/addGuests
    API->>DB: Save guests (GUESTS_ADDED)
    Guest->>API: POST /bookings/{id}/payment
    API->>Stripe: Create hosted Checkout session
    Stripe-->>API: Session ID and URL
    API->>DB: Store session ID (PAYMENT_PENDING)
    API-->>Guest: Checkout URL
    Guest->>Stripe: Complete hosted payment
    Stripe->>API: Signed checkout.session.completed webhook
    API->>API: Verify webhook signature
    API->>DB: Find booking by Stripe session ID
    API->>DB: Set booking CONFIRMED (within transaction)
    API->>DB: Lock inventory and convert reservation to booked count
    API-->>Stripe: HTTP 204
```

The usual booking progression is:

```text
RESERVED
    | Add guests
    v
GUESTS_ADDED
    | Create checkout session
    v
PAYMENT_PENDING
    | Successful checkout webhook
    v
CONFIRMED
    | Cancel and request Stripe refund
    v
CANCELLED
```

The diagram describes the intended happy path. The current implementation checks for a ten-minute reservation age when adding guests or initiating payment; it does not automatically expire and release abandoned reservations. Cancellation is available for confirmed bookings and requests a Stripe refund along with an inventory update.

### 3. Inventory consistency and concurrent booking

Inventory is identified by **hotel + room type + date**, with a database uniqueness constraint on that combination.

```text
available rooms = total count - reserved count - booked count
```

For example, consider a room type with five units on a specific date:

| Operation | Total | Reserved | Booked | Available |
| --- | ---: | ---: | ---: | ---: |
| Initial inventory | 5 | 0 | 0 | 5 |
| Reserve two rooms | 5 | 2 | 0 | 3 |
| Confirm those two rooms | 5 | 0 | 2 | 3 |
| Cancel those confirmed rooms (expected) | 5 | 0 | 0 | 5 |

During initialization, the repository uses `PESSIMISTIC_WRITE` locking on eligible inventory rows, checks that all requested dates have sufficient capacity, and updates reserved counts within the transaction. The current implementation treats both check-in and check-out dates as **inclusive**. On checkout completion, a conditional update moves units from reserved to booked inventory. Full concurrency and cancellation invariants still need integration-test coverage.

### 4. Dynamic pricing and scheduled aggregation

The pricing engine composes multiple rules around the same `PricingStrategy` interface rather than hardcoding all modifiers in the booking service.

```text
Base room price
    |
    v
Surge factor --> Occupancy rule --> Urgency rule --> Holiday rule
                                                         |
                                                         v
                                                Calculated daily price
```

| Rule | Current behavior |
| --- | --- |
| Base | Starts with the room type's base price |
| Surge | Multiplies by the inventory's configurable surge factor |
| Occupancy | Applies a 1.40 multiplier when booked occupancy is at least 80% |
| Urgency | Applies a 1.75 multiplier for dates from today through the next six days |
| Holiday | Applies a 1.45 multiplier; holiday detection is presently a placeholder, not a calendar integration |

The reservation amount is calculated as the sum of the dynamically calculated daily prices multiplied by the requested room count. Monetary calculations use `BigDecimal`. Checkout is configured to charge in INR.

`PriceUpdateService` runs at the start of every hour (`0 0 * * * *`). It processes hotels in pages of 100, recalculates inventory prices for the upcoming year, and persists the lowest calculated room price for each hotel/date in `HotelMinPrice`. Discovery reads these aggregated prices, while reservation initialization recalculates its own amount using the pricing rules.

## Data model

The following diagram shows the principal persisted domain relationships. User roles are stored as an element collection; hotel contact information is embedded in the hotel entity.

```text
APP_USER       1 ---- 0..* HOTEL          (owns)
APP_USER       1 ---- 0..* BOOKING        (places)
APP_USER       1 ---- 0..* GUEST          (registers)
HOTEL          1 ---- 0..* ROOM           (contains)
HOTEL          1 ---- 0..* INVENTORY      (tracks)
ROOM           1 ---- 0..* INVENTORY      (daily stock)
HOTEL          1 ---- 0..* HOTEL_MIN_PRICE (daily prices)
HOTEL          1 ---- 0..* BOOKING        (receives)
ROOM           1 ---- 0..* BOOKING        (reserved for)
BOOKING        1 ---- 0..* BOOKING_GUEST  (includes)
GUEST          1 ---- 0..* BOOKING_GUEST  (joins)
```

**Principal entity fields**

| Entity | Fields (PK = primary key, FK = foreign key, UK = unique key) |
| --- | --- |
| APP_USER | `id` (bigint, PK), `email` (string, UK), `password` (string), `name` (string) |
| HOTEL | `id` (bigint, PK), `owner_id` (bigint, FK), `name` (string), `city` (string), `active` (boolean) |
| ROOM | `id` (bigint, PK), `hotel_id` (bigint, FK), `type` (string), `base_price` (decimal), `capacity` (int), `total_count` (int) |
| INVENTORY | `id` (bigint, PK), `hotel_id` (bigint, FK), `room_id` (bigint, FK), `date` (date), `total_count` (int), `reserved_count` (int), `booked_count` (int), `price` (decimal), `surge_factor` (decimal), `closed` (boolean) |
| HOTEL_MIN_PRICE | `id` (bigint, PK), `hotel_id` (bigint, FK), `date` (date), `price` (decimal) |
| BOOKING | `id` (bigint, PK), `hotel_id` (bigint, FK), `room_id` (bigint, FK), `user_id` (bigint, FK), `check_in_time` (date), `check_out_time` (date), `rooms_count` (int), `amount` (decimal), `booking_status` (string), `payment_session_id` (string, UK) |
| GUEST | `id` (bigint, PK), `user_id` (bigint, FK), `name` (string), `gender` (string), `age` (int) |
| BOOKING_GUEST | `booking_id` (bigint, FK), `guest_id` (bigint, FK) |

Key persistence constraints include unique user email addresses, unique payment session IDs and the composite uniqueness constraint on daily inventory. Booking guests are linked through a many-to-many join table (`booking_guest`).

## API reference

**Base URL:** `http://localhost:8080/api/v1`

All paths below are relative to `/api/v1`. Send JSON request bodies with `Content-Type: application/json`. For protected endpoints, supply `Authorization: Bearer <access-token>`.

### Authentication

| Method | Endpoint | Purpose | Access |
| --- | --- | --- | --- |
| POST | `/auth/signup` | Register a user (default role: `GUEST`) | Public |
| POST | `/auth/login` | Authenticate and issue tokens | Public |
| POST | `/auth/refresh` | Issue an access token from the `refreshToken` cookie | Cookie-based |

Access tokens expire after one hour; refresh tokens expire after 24 hours and are returned via an HttpOnly cookie. Spring Security uses stateless sessions. The JWT filter loads the user's authorities for protected requests.

### Hotel and room management

All endpoints in this section require the `HOTEL_MANAGER` role.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| POST | `/admin/hotels` | Register a hotel |
| GET | `/admin/hotels` | List hotels |
| GET | `/admin/hotels/{hotelId}` | Retrieve a hotel |
| PUT | `/admin/hotels/{hotelId}` | Update a hotel |
| DELETE | `/admin/hotels/{hotelId}` | Delete a hotel |
| PATCH | `/admin/hotels/{hotelId}` | Activate a hotel and initialize inventory |
| POST | `/admin/hotels/{hotelId}/rooms` | Create a room type |
| GET | `/admin/hotels/{hotelId}/rooms` | List room types |
| GET | `/admin/hotels/{hotelId}/rooms/{roomId}` | Retrieve a room type |
| DELETE | `/admin/hotels/{hotelId}/rooms/{roomId}` | Delete a room type |

### Discovery

| Method | Endpoint | Purpose | Access |
| --- | --- | --- | --- |
| GET | `/hotels/search` | Paginated hotel price search | Public |
| GET | `/hotels/{hotelId}/info` | View hotel details and room types | Public |

The search endpoint currently expects a JSON request body, including `city`, `startDate`, `endDate`, `roomsCount`, `page` and `size` (defaults: page 0, size 10). This is the existing HTTP contract, although a query-parameter-based GET or POST search would be more interoperable.

### Booking and payment

| Method | Endpoint | Purpose | Access |
| --- | --- | --- | --- |
| POST | `/bookings/init` | Initialize a reservation | Authenticated |
| POST | `/bookings/{bookingId}/addGuests` | Associate guests with a reserved booking | Authenticated |
| POST | `/bookings/{bookingId}/payment` | Create a Stripe Checkout session | Authenticated |
| POST | `/bookings/{bookingId}/cancel` | Cancel a confirmed booking and request refund | Authenticated |
| POST | `/webhook/payment` | Receive Stripe payment events | Stripe signature |

### Example requests

**Register a user** — `POST /auth/signup`

```json
{
  "name": "Demo Guest",
  "email": "guest@example.com",
  "password": "replace-with-your-own-password"
}
```

**Log in** — `POST /auth/login`

```json
{
  "email": "guest@example.com",
  "password": "replace-with-your-own-password"
}
```

Example response (illustrative token and timestamp):

```json
{
  "timeStamp": "2026-07-01T10:30:00",
  "data": {
    "accessToken": "<jwt-access-token>"
  },
  "erros": null
}
```

<details>
<summary>Hotel manager setup and discovery request examples</summary>

**Create a hotel** — `POST /admin/hotels`

```json
{
  "name": "Example City Hotel",
  "city": "Hyderabad",
  "photos": [],
  "amenities": ["Wi-Fi", "Parking"],
  "contactInfo": {
    "address": "Example address",
    "phoneNumber": "0000000000",
    "email": "hotel@example.com",
    "location": "Hyderabad"
  }
}
```

**Create a room type** — `POST /admin/hotels/{hotelId}/rooms`

```json
{
  "type": "Deluxe",
  "basePrice": 2500.00,
  "photos": [],
  "amenities": ["Air conditioning", "Wi-Fi"],
  "totalCount": 5,
  "capacity": 2
}
```

Activate the hotel using `PATCH /admin/hotels/{hotelId}`. Use the returned identifiers in subsequent requests.

**Search hotels** — `GET /hotels/search` (with JSON body)

```json
{
  "city": "Hyderabad",
  "startDate": "2027-01-20",
  "endDate": "2027-01-22",
  "roomsCount": 1,
  "page": 0,
  "size": 10
}
```

</details>

**Initialize a booking** — `POST /bookings/init`

```json
{
  "hotelId": 1,
  "roomId": 3,
  "checkInDate": "2027-01-20",
  "checkOutDate": "2027-01-22",
  "roomsCount": 1
}
```

Use actual hotel and room IDs and an available future date range. The successful response contains a booking ID, calculated amount, date range and `RESERVED` status.

**Add guests** — `POST /bookings/{bookingId}/addGuests`

```json
[
  {
    "name": "Demo Guest",
    "gender": "OTHER",
    "age": 25
  }
]
```

Next, request `/bookings/{bookingId}/payment` with POST and open the Checkout URL returned under the `Session URL :` key inside `data`. Complete payment in Stripe test mode; the signed webhook drives confirmation rather than the browser redirect alone.

> The existing response wrapper uses `timeStamp`, `data` and `erros` (the field is currently spelled this way in code). Successful deletion, cancellation and webhook endpoints return `204 No Content`.

## Getting started

### Prerequisites and runtime environment

- JDK 21 (`java -version`)
- PostgreSQL running locally or accessible over the network
- Maven Wrapper included in the repository; no separate Maven installation required
- A Stripe test-mode account and webhook signing secret for the payment workflow
- Postman, curl or another HTTP client to explore the REST API

### 1. Clone the repository

```bash
git clone https://github.com/Shansa3011/StaySync-Backend.git
cd StaySync-Backend
```

### 2. Create the PostgreSQL database

Run the following in a PostgreSQL SQL client using an account with database creation permissions:

```sql
CREATE DATABASE airbnb;
```

Create or select a database user with permissions for this database. The local application uses `spring.jpa.hibernate.ddl-auto=update` to initialize/update the schema. Use managed migrations for a production deployment rather than relying on automatic schema changes.

### 3. Set environment variables

Configure the following variables in your shell or IDE run configuration. Real values should remain local and must not be committed.

| Variable | Description | Required |
| --- | --- | --- |
| `DB_URL` | PostgreSQL JDBC URL | No; defaults to `jdbc:postgresql://localhost:5432/airbnb` |
| `DB_USERNAME` | PostgreSQL database user | Yes |
| `DB_PASSWORD` | PostgreSQL password | Yes |
| `JWT_SECRET_KEY` | Cryptographically random signing key (at least 32 bytes) | Yes |
| `STRIPE_SECRET_KEY` | Stripe test-mode API secret | Yes |
| `STRIPE_WEBHOOK_SECRET` | Signing secret for the configured webhook | Yes |
| `FRONTEND_URL` | Client URL for Stripe success/cancellation redirects; set a valid URL for local testing | Recommended for payments |

See [CONFIGURATION.md](CONFIGURATION.md) for IntelliJ IDEA and optional local configuration file instructions. The backend alone does not provide a frontend; set `FRONTEND_URL` to a valid client URL when testing Checkout redirects.

### 4. Start the application

Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

Linux / macOS:

```bash
./mvnw spring-boot:run
```

The default HTTP server listens on port `8080` with the context path `/api/v1`. The current Maven artifact retains the internal name `airBnb` (`airBnb-0.0.1-SNAPSHOT.jar`). To package and run it:

```bash
./mvnw clean package -DskipTests
java -jar target/airBnb-0.0.1-SNAPSHOT.jar
```

Use the equivalent `mvnw.cmd` command on Windows. Skipping tests is appropriate only when deliberately producing a local build without running the context test.

### 5. Explore the reservation flow

1. Register accounts through `/auth/signup`. Signup assigns the `GUEST` role; a manager account must be provisioned separately in the local database because public manager registration is not implemented.
2. Log in as a manager and create a hotel plus its room types, then activate the hotel to generate inventory records.
3. Once the hourly pricing job has run, use `/hotels/search` or retrieve property information directly via `/hotels/{hotelId}/info`.
4. Log in as a guest, initialize a booking and add guests.
5. Configure Stripe to deliver `checkout.session.completed` events to `/api/v1/webhook/payment`. For local development, a Stripe CLI forwarding session can be used:

   ```bash
   stripe listen --events checkout.session.completed --forward-to http://localhost:8080/api/v1/webhook/payment
   ```

   Use the signing secret provided by the forwarding session as `STRIPE_WEBHOOK_SECRET`, then start/restart the application if needed. See [Stripe's CLI documentation](https://docs.stripe.com/cli) for installation and local webhook testing.
6. Initiate payment, complete the test Checkout session, and inspect the resulting booking status and inventory in PostgreSQL. Only use test credentials for local demonstrations.

## Project structure

```text
StaySync-Backend/
├── CONFIGURATION.md
├── pom.xml
├── mvnw / mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/projects/airBnb/
    │   │   ├── AirBnbApplication.java     # Bootstrap and scheduling
    │   │   ├── controllers/               # REST API entry points
    │   │   ├── services/                  # Business workflows and pricing jobs
    │   │   ├── repositories/              # JPA queries, locking and updates
    │   │   ├── entities/                  # Domain model and enums
    │   │   ├── dto/                       # API request / response models
    │   │   ├── strategy/                  # Composable pricing rules
    │   │   ├── security/                  # JWT, authentication and authorization
    │   │   ├── config/                    # ModelMapper and Stripe configuration
    │   │   ├── advice/                    # Response envelope and exceptions
    │   │   └── exceptions/                # Domain-specific exceptions
    │   └── resources/application.properties
    └── test/                              # Spring Boot application-context test
```

## Testing and current scope

The repository currently includes a Spring Boot application-context smoke test. It requires the configured environment and database; comprehensive automated test coverage is not yet included.

```bash
./mvnw test
```

For a compilation-only check, use `./mvnw -DskipTests compile` (or `mvnw.cmd` on Windows).

### Further engineering work

StaySync is a backend portfolio project under development, not a production-ready reservation or payment service. The following are the next priorities:

- Extend concurrency tests and enforce complete booking-state and inventory invariants, including automatic release of expired reservations.
- Enforce full-stay availability in hotel search and introduce explicit public response projections; review all hotel/room ownership checks and request validation.
- Make Stripe checkout creation, webhook processing and refunds idempotent; reconcile failures between the database and external payment service.
- Replace the placeholder holiday pricing rule, revisit inclusive checkout dates and add rolling inventory extension.
- Add database migrations, integration tests with PostgreSQL, a Postman collection/OpenAPI definition, structured production configuration and a deployment pipeline.

These improvements are not represented as implemented functionality. The repository currently contains a single Spring Boot backend, without a frontend, Kafka, Redis, Docker Compose or cloud deployment configuration.
