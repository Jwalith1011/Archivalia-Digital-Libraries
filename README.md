# Enterprise Academic E-Library & Digital Resource Circulation System

An enterprise-grade microservices-based academic library management system built with **Spring Boot 3.3.4**, **Spring Cloud 2023.0.3**, **MySQL 8.0**, **Netflix Eureka**, **Spring Cloud Gateway**, and **OpenFeign**.

---

## 🏛️ System Architecture

```
                    ┌─────────────────────────┐
                    │  Web Frontend (SPA)     │
                    │  (frontend/index.html)  │
                    └────────────┬────────────┘
                                 │ HTTP Calls (Port 8080 ONLY)
                                 ▼
                    ┌─────────────────────────┐
                    │   Spring Cloud Gateway  │ (Port 8080)
                    │   - JWT AuthFilter      │
                    │   - Route Forwarding    │
                    └────────────┬────────────┘
                                 │
                 ┌───────────────┼───────────────┐
                 ▼               ▼               ▼
          ┌─────────────┐ ┌─────────────┐ ┌─────────────┐
          │ Auth Service│ │ Book Service│ │Borrow Service│
          │ (Port 8081) │ │ (Port 8082) │ │ (Port 8083) │
          └──────┬──────┘ └──────┬──────┘ └──────┬──────┘
                 │               │               │
                 │               │       OpenFeign Inter-Service
                 │               │       ┌───────┴───────┐
                 │               ▲       ▼               ▼
                 │               │  ┌─────────────┐ ┌─────────────┐
                 │               └──┤ Book Service│ │ Fine Service│
                 │                  │ (Port 8082) │ │ (Port 8084) │
                 │                  └─────────────┘ └──────┬──────┘
                 ▼                                         ▼
            [auth_db]       [book_db]       [borrow_db]  [fine_db]
                               (MySQL 8.0 Databases)
```

---

## 🔐 Environment Setup (`JWT_SECRET` on Windows)

`auth-service` and `api-gateway` require a shared `JWT_SECRET` environment variable (at least **32 characters / 256 bits** for HS256). Both services fail fast at startup if `JWT_SECRET` is missing or shorter than 32 bytes.

**PowerShell (current session):**
```powershell
$env:JWT_SECRET="replace-with-your-own-32-plus-character-random-secret"
```

**Command Prompt (`cmd.exe`, current session):**
```cmd
set JWT_SECRET=replace-with-your-own-32-plus-character-random-secret
```

**Persistent User Environment Variable (Windows):**
```powershell
setx JWT_SECRET "replace-with-your-own-32-plus-character-random-secret"
```
*(Open a new terminal window after running `setx` so the updated variable is loaded.)*

---

## 🚀 Fast Start Guide (One-Click)

1. Double-click **`start-all.bat`** in the project root directory.
   - It will launch Eureka, Auth, Book, Borrow, Fine, and Gateway in separate console windows.
   - It will automatically launch the **Web Frontend** in your browser.
2. When finished with your demo, run **`stop-all.bat`** to shut down all processes cleanly.

---

## 💻 Manual Startup Commands (Terminal)

Open a separate terminal window for each service in the project root folder:

### 1. Start Eureka Server (Port 8761)
```powershell
java -jar eureka-server/target/eureka-server-0.0.1-SNAPSHOT.jar
```
*Verify*: Open [http://localhost:8761](http://localhost:8761) to see the Eureka Dashboard.

### 2. Start Auth Service (Port 8081)
```powershell
java -jar auth-service/target/auth-service-0.0.1-SNAPSHOT.jar
```

### 3. Start Book Service (Port 8082)
```powershell
java -jar book-service/target/book-service-0.0.1-SNAPSHOT.jar
```

### 4. Start Borrow Service (Port 8083)
```powershell
java -jar borrow-service/target/borrow-service-0.0.1-SNAPSHOT.jar
```

### 5. Start Fine Service (Port 8084)
```powershell
java -jar fine-service/target/fine-service-0.0.1-SNAPSHOT.jar
```

### 6. Start API Gateway (Port 8080)
```powershell
java -jar api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar
```

---

## 🌐 Opening the Web Frontend

Open `http://localhost:8080` when API Gateway is running, or open `frontend/index.html` inside the project root folder:
```
frontend/index.html
```

---

## 🔑 Accounts & Credentials

| Role | Example Username | Password | Purpose |
| :--- | :--- | :--- | :--- |
| **Student** | `student1` | *Configured locally / obtain from project administrator* | Search books, checkout loans, view history, pay fines. |
| **Admin** | `admin` | *Configured locally / obtain from project administrator* | Add new catalog books, audit active system loans & fines. |

---

## 🛡️ Microservices & Port Matrix

| Service | Port | Database | Responsibilities |
| :--- | :--- | :--- | :--- |
| **Eureka Server** | `8761` | N/A | Service Discovery Registry & Health Heartbeats |
| **API Gateway** | `8080` | N/A | Unified Entry Point, JWT AuthenticationFilter, CORS, Routing |
| **Auth Service** | `8081` | `auth_db` | Registration, Login, BCrypt, HS256 JWT generation & validation |
| **Book Service** | `8082` | `book_db` | Book Catalog, Search & Filter, Stock / Availability Tracking |
| **Borrow Service** | `8083` | `borrow_db` | Circulation lifecycle, 14-day due dates, OpenFeign calls to Book & Fine |
| **Fine Service** | `8084` | `fine_db` | Overdue calculations ($2/day), payment status, fine history |