# 🏍️ Rently — Peer-to-Peer Vehicle Rental Platform

**Stack:** MySQL · Redis · Java 17 · Spring Boot 3.2 · Angular 17

---

## 📁 Project Structure

```
Rently/
├── backend/               # Spring Boot application
│   ├── pom.xml
│   └── src/main/java/com/rently/
│       ├── config/        # Security, Redis, WebSocket
│       ├── security/      # JWT provider, filter, UserDetails
│       ├── model/         # JPA entities + enums
│       ├── repository/    # Spring Data JPA repos
│       ├── dto/           # Request/Response DTOs
│       ├── service/       # Business logic
│       ├── controller/    # REST + WebSocket controllers
│       └── exception/     # Global error handling
│
└── frontend/              # Angular 17 SPA
    ├── package.json
    ├── proxy.conf.json    # Dev proxy → Spring Boot
    └── src/app/
        ├── core/          # Services, guards, interceptors, models
        └── modules/
            ├── auth/      # Login, Register
            ├── home/      # Landing page
            ├── renter/    # Search, Vehicle Detail, Active Ride
            ├── owner/     # Owner Dashboard, List Vehicle
            ├── chat/      # Chat Room
            ├── inspection/ # Pre/Post photo upload
            ├── dashboard/ # User dashboard
            └── admin/     # Admin panel
```

---

## 🚀 Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+
- MySQL 8.0
- Redis 7.0
- Node.js 20+ / npm

### 1. Database Setup
```sql
CREATE DATABASE rently_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 2. Configure Backend via Environment Variables & Profiles

Never commit production secrets into `application.yml`.
- **Local development:** Activate the `dev` profile (`SPRING_PROFILES_ACTIVE=dev`), which loads fallback dev secrets from `backend/src/main/resources/application-dev.yml` and enables Swagger UI at `http://localhost:8080/api/swagger-ui.html`.
- **Non-dev / production deployments:** Supply all secrets via environment variables:
  - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE`
  - `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`
  - `JWT_SECRET` (>= 32 chars, must differ from dev fallback outside `dev`)
  - `CHAT_ENCRYPTION_KEY` (>= 16 chars, must differ from dev fallback outside `dev`)
  - `CORS_ALLOWED_ORIGINS`, `UPLOAD_BASE_URL`, `FORWARD_HEADERS_STRATEGY`
  - `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER`
  - `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`
  - `MAIL_USERNAME`, `MAIL_PASSWORD`

### 3. Run Backend & Tests
```bash
cd backend
mvn test
mvn spring-boot:run -Dspring-boot.run.profiles=dev
# API available at: http://localhost:8080/api
# Health check:     http://localhost:8080/api/actuator/health
# Swagger UI (dev): http://localhost:8080/api/swagger-ui.html
```

### 4. Run Frontend & Checks
```bash
cd frontend
npm install
npm test
npm run lint
npm start
# App available at: http://localhost:4200
```

### 5. Run Full Stack with Docker Compose
```bash
docker compose up --build
```

---

## 🔑 Key APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/auth/register` | Register user |
| POST | `/api/v1/auth/login` | Login → JWT |
| GET | `/api/v1/vehicles/search` | Search vehicles |
| GET | `/api/v1/vehicles/nearby` | Haversine nearby |
| POST | `/api/v1/bookings` | Create booking |
| PUT | `/api/v1/bookings/{id}/confirm` | Owner confirms |
| PUT | `/api/v1/bookings/{id}/start` | Start ride |
| POST | `/api/v1/inspections/{bookingId}/PRE` | Pre inspection |
| POST | `/api/v1/inspections/{bookingId}/POST` | Post inspection |
| POST | `/api/v1/tracking/ping` | GPS ping |
| POST | `/api/v1/tracking/sos` | 🆘 Trigger SOS |
| GET  | `/api/v1/chat/rooms` | Get chat rooms |
| POST | `/api/v1/chat/rooms/{id}/messages` | Send message |

---

## ⚡ WebSocket Topics (STOMP)

| Endpoint | Direction | Purpose |
|---|---|---|
| `WS /api/ws` | Connect | SockJS endpoint |
| `/app/chat.send` | Client → Server | Send message |
| `/topic/chat/{roomId}` | Server → Client | Receive messages |
| `/app/tracking.ping` | Client → Server | GPS ping |
| `/topic/tracking/{bookingId}` | Server → Client | Live location |
| `/topic/sos/{bookingId}` | Server → Client | SOS alerts |

---

## 🔒 Security

- JWT Bearer tokens (15 min access + 7 day refresh)
- BCrypt password hashing
- Role-based access: OWNER, RENTER, BOTH, ADMIN
- Phone numbers never exposed in API responses
- AES-256 chat message encryption (hook in ChatService)

---

## 📝 Environment Config Checklist

- [ ] `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` — MySQL 8 credentials
- [ ] `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` — Redis 7 connection
- [ ] `JWT_SECRET` & `CHAT_ENCRYPTION_KEY` — Strong non-default keys in production
- [ ] `MAIL_USERNAME` & `MAIL_PASSWORD` — Gmail SMTP credentials
- [ ] `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER` — Twilio SOS SMS
- [ ] `RAZORPAY_KEY_ID` & `RAZORPAY_KEY_SECRET` — Razorpay payments
- [ ] `frontend/src/environments/environment*.ts` — Google Maps API key & `https://` `wsUrl` for SockJS in prod

---

## 🗓️ Flyway Migrations

Migrations run automatically on startup from `backend/src/main/resources/db/migration/` (`V1__init.sql` through `V8__indexes_constraints_and_cleanup.sql`), covering schema creation, dispute reconciliation, enum normalization, vehicle soft-deletes, unique review constraints, and query performance indexes.

---

> Built with ❤️ — Rently connects vehicle owners with adventure seekers.
