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

### 2. Configure Backend
Edit `backend/src/main/resources/application.yml`:
```yaml
spring:
  datasource:
    username: root
    password: yourpassword   # ← change this
twilio:
  account-sid: your_sid      # ← for SOS SMS
  auth-token: your_token
```

### 3. Run Backend
```bash
cd backend
mvn clean install
mvn spring-boot:run
# API available at: http://localhost:8080/api
# Swagger UI: http://localhost:8080/api/swagger-ui.html
```

### 4. Run Frontend
```bash
cd frontend
npm install
npm start
# App available at: http://localhost:4200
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

- [ ] `application.yml` — MySQL credentials
- [ ] `application.yml` — Redis host/port
- [ ] `application.yml` — Gmail SMTP credentials
- [ ] `application.yml` — Twilio SID + token (for SOS SMS)
- [ ] `application.yml` — Razorpay key (for payments)
- [ ] `environment.ts` — Google Maps API key

---

## 🗓️ Flyway Migrations

Migrations run automatically on startup from:
`backend/src/main/resources/db/migration/V1__init.sql`

---

> Built with ❤️ — Rently connects vehicle owners with adventure seekers.
