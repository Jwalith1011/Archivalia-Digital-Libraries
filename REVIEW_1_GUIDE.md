# Enterprise Academic E-Library System - Review 1 Preparation Guide

---

## ðŸŽ™ï¸ 1-Minute Project Introduction (Memorize for Review Opening)

> *"Good morning/afternoon, respected professors and evaluation panel members.*
>
> *Today, I am presenting our project: **Enterprise Academic E-Library and Digital Resource Circulation System**.*
>
> *In traditional academic libraries, circulation systems are built as monolithic applications where book catalogs, student borrowings, and fine calculations are tightly coupled. When student traffic spikes during exam return deadlines, the entire application slows down, and a failure in fine calculations can crash the entire library system.*
>
> *To solve this, we designed and built a cloud-native **Microservices Architecture** using **Spring Boot 3.3.4**, **Spring Cloud 2023.0.3**, and **MySQL 8.0**.*
>
> *Our system is decomposed into four independent business services: **Auth Service**, **Book Service**, **Borrow Service**, and **Fine Service**, orchestrated through **Netflix Eureka Service Discovery** and **Spring Cloud API Gateway** with **JWT-based security** and **OpenFeign inter-service communication**.*
>
> *For Review 1, we have successfully developed, compiled, and deployed all five backend microservices with dedicated MySQL databases, full inter-service communication, and a working web frontend. Allow me to demonstrate the live application."*

---

## â±ï¸ 30-Second Conclusion (Memorize for Review Closing)

> *"In conclusion, for this first review milestone, we have delivered a fully operational microservices application. We demonstrated dynamic service discovery with Eureka, unified entry and JWT security filtering with Spring Cloud Gateway, declarative inter-service communication via OpenFeign, and independent database ownership across four separate MySQL schemas.*
>
> *In the upcoming phases, we will expand the system with distributed tracing using Zipkin, circuit breakers using Resilience4j, automated overdue email reminders, and an online payment gateway for fines.*
>
> *Thank you for your time, and I am now ready for your questions."*

---

## ðŸŽ¬ Step-by-Step Live Demonstration Script (5-10 Minutes)

Follow these exact steps during your screen share / live demo:

### Step 1: Show the Eureka Discovery Dashboard
* **What to do**: Open your browser and navigate to `http://localhost:8761`.
* **What to show**: Point to the "Instances currently registered with Eureka" table showing:
  - `API-GATEWAY` (Port 8080)
  - `AUTH-SERVICE` (Port 8081)
  - `BOOK-SERVICE` (Port 8082)
  - `BORROW-SERVICE` (Port 8083)
  - `FINE-SERVICE` (Port 8084)
* **What to say**:
  > *"First, here is our Netflix Eureka Service Registry running on port 8761. As you can see, all our microservices have dynamically registered their network locations with Eureka upon startup and are actively transmitting 30-second health heartbeats. Neither our gateway nor our services hardcode any ports or IP addresses."*

### Step 2: Open the Web Frontend
* **What to do**: Open `http://localhost:8080` (or `frontend/index.html` inside the project root folder).
* **What to point out**: The green badge *"Gateway :8080 Active"* at the top right.
* **What to say**:
  > *"Here is our web frontend. Notice that the frontend communicates strictly through port 8080, which is our Spring Cloud API Gateway. The frontend has zero knowledge of the internal service ports 8081 through 8084."*

### Step 3: Demonstrate Gateway Security (401 Unauthorized)
* **What to do**: Open browser Developer Tools (Press F12 $\rightarrow$ Network Tab). Attempt to click or explain that without login, no protected API can be reached.
* **What to say**:
  > *"Our API Gateway implements a custom AuthenticationFilter. If an unauthenticated user or an invalid token attempts to access catalog or loan endpoints, the Gateway rejects the request immediately with 401 Unauthorized before it can even reach our internal services."*

### Step 4: Demonstrate Student Login & JWT Issuance
* **What to do**: In the login form, enter the student username (`student1`) and its locally configured password (obtain from the project administrator) and click **"Sign In"**.
* **What to show**: The UI updates immediately:
  - Top-right shows: `student1` with a blue **`USER`** badge.
  - The Book Catalog grid appears with books.
* **What to say**:
  > *"When the student signs in, the API Gateway routes `/auth/login` to the Auth Service. Auth Service checks the user in auth_db, verifies the password using BCrypt hashing, and issues a signed HS256 JWT token. The frontend stores this token in localStorage and automatically attaches it as an Authorization Bearer header for subsequent requests."*

### Step 5: Demonstrate Book Catalog & Live Search
* **What to do**:
  1. Point to the book cards: *Operating System Concepts* (copies: 5/5), *Database System Concepts* (4/4), *Effective Java* (3/3).
  2. Type **`Java`** into the search box.
* **What to show**: The catalog filters instantly to show *Effective Java*. Clear the search box to show all books again.
* **What to say**:
  > *"The Book Service manages our academic catalog in book_db. Each book tracks total copies, available copies, ISBN, and shelf location. The search box queries the Book Service through the Gateway in real time."*

### Step 6: Demonstrate Inter-Service Borrowing via OpenFeign
* **What to do**: On *Operating System Concepts*, click **"Borrow Resource"** and confirm.
* **What to show**:
  - Toast message: *"Borrowed 'Operating System Concepts'! Due on [Date + 14 days]"*.
  - Point to the copies badge: It immediately decrements from **5/5** to **4/5**.
* **What to say**:
  > *"When I clicked 'Borrow', the request went to Borrow Service on port 8083. Notice we did not send any fake user IDâ€”the Gateway extracts the verified student ID from the JWT and injects it into an X-User-Id header. The Borrow Service then calls the Book Service using Spring Cloud OpenFeign to check availability and decrement available stock from 5 to 4. Finally, it creates a 14-day loan record in borrow_db."*

### Step 7: Demonstrate Loan Tracking & Overdue Return Flow
* **What to do**: Click the **"My Loans"** tab.
* **What to show**:
  - Table displaying Loan ID, Book Title, Borrow Date, Due Date (+14 days), and status **`BORROWED`**.
  - Point out the **"Return Book"** button.
* **What to say**:
  > *"Under My Loans, the student sees their active circulation record. When the book is returned, the Borrow Service calls Book Service via Feign to increment available copies back to 5. Furthermore, if the return date is past the 14-day due date, Borrow Service automatically calls Fine Service via Feign to calculate a fine of $2 per overdue day and records it in fine_db."*

### Step 8: Demonstrate Fines & Payment
* **What to do**: Click the **"My Fines"** tab.
* **What to show**: Point to any existing fine record. Show status badge (`UNPAID` in red or `PAID` in green).
* **What to say**:
  > *"Under My Fines, late return charges are listed. When the student clicks 'Pay', the Fine Service marks the fine as PAID with a payment timestamp in fine_db."*

### Step 9: Demonstrate Admin Role & Backend Security (RBAC)
* **What to do**:
  1. Click **"Logout"**.
  2. Enter the administrator username (`admin`) and its locally configured password (obtain from the project administrator) and click **"Sign In"**.
  3. Point out the purple **`ADMIN`** badge and the new **"âš™ï¸ Admin Portal"** tab.
  4. Click the **"Admin Portal"** tab.
  5. Show the **"Add Book to Catalog"** form, the **"Active System Loans"** table, and the **"System Fines Audit"** table.
* **What to say**:
  > *"When logged in as administrator, the Admin Portal is unlocked. Admins can add new books to the catalog and view system-wide active loans and fines. Crucially, backend security is strictly enforcedâ€”if a regular student sends a POST to `/books` or tries to view other users' loans, our controllers verify the `X-User-Role` header and reject the request with 403 Forbidden."*

### Step 10: Quick MySQL Database Proof (Optional, If Professors Ask)
* **What to say**:
  > *"To ensure loose coupling, each service strictly owns its database schema in MySQL: auth_db for users, book_db for catalog inventory, borrow_db for loans, and fine_db for financial records. No service can directly query another service's tables."*

---## ðŸ›¡ï¸ Architecture Defense Q&A (All 18 Evaluator Questions)

### Q1: Why did you choose a microservices architecture instead of a monolith?
> **Answer**:
> *"In a monolithic library app, all components share a single codebase and database. If the book return module experiences heavy load or crashes during end-of-semester deadlines, the entire library system goes down. Microservices provide three major advantages:
> 1. **Fault Isolation**: If Fine Service goes down, students can still search books and log in.
> 2. **Independent Scaling**: Book Service (read-heavy) can be scaled independently of Borrow Service.
> 3. **Autonomous Deployment**: Teams can update catalog rules without redeploying user authentication."*

### Q2: What is Netflix Eureka?
> **Answer**:
> *"Netflix Eureka is a **Service Discovery Registry**. It functions like a dynamic phonebook for microservices where every running service instance registers its IP address and port number."*

### Q3: Why do we need Eureka in this project?
> **Answer**:
> *"In distributed systems, services may run on multiple ports or dynamic IP addresses. Without Eureka, we would have to hardcode URLs like `http://localhost:8082` in our code. Eureka allows services to find each other dynamically by logical service names (e.g. `lb://BOOK-SERVICE`)."*

### Q4: What is Spring Cloud API Gateway?
> **Answer**:
> *"API Gateway is the **reverse proxy and single front door** for all external client requests. Built on reactive Spring WebFlux, it receives all incoming traffic on port 8080 and routes it to the appropriate downstream microservices."*

### Q5: Why do we need an API Gateway instead of letting frontend call services directly?
> **Answer**:
> *"1. **Single Entry Point**: The frontend only needs one URL (`http://localhost:8080`) instead of tracking 5 different ports.
> 2. **Centralized Security**: Authentication and token validation happen once at the edge instead of duplicating security code in every microservice.
> 3. **Protocol Abstraction & CORS**: Prevents cross-origin browser issues and hides internal network architecture."*

### Q6: What is a JWT (JSON Web Token)?
> **Answer**:
> *"A JWT is a compact, URL-safe, self-contained token used for stateless authentication. It consists of three parts separated by dots: **Header** (algorithm), **Payload** (claims like username, userId, role, and expiration), and **Signature** (cryptographic hash signed with a server secret key)."*

### Q7: How does JWT authentication work across our microservices?
> **Answer**:
> *"1. Client sends credentials to `POST /auth/login`.
> 2. Auth Service validates the password using BCrypt and generates a signed HS256 JWT containing `userId`, `username`, and `role`.
> 3. Client stores the token and sends it in the `Authorization: Bearer <token>` header for subsequent requests.
> 4. The API Gateway intercepts the request, verifies the token's cryptographic signature and expiration.
> 5. The Gateway extracts the claims and injects them as trusted headers (`X-User-Id`, `X-Username`, `X-User-Role`) down to the target microservice."*

### Q8: What is Spring Cloud OpenFeign?
> **Answer**:
> *"OpenFeign is a **declarative REST client**. Instead of writing boilerplate HTTP code with `RestTemplate` or `HttpClient`, we write a simple Java interface annotated with `@FeignClient(name = "BOOK-SERVICE")`. Spring automatically generates the implementation at runtime."*

### Q9: How does Borrow Service communicate with Book Service?
> **Answer**:
> *"During checkout, Borrow Service calls the `BookClient` Feign interface:
> 1. `getBookById(bookId)` to check current available copies.
> 2. `reduceStock(bookId)` to decrement stock when borrowing.
> 3. `restoreStock(bookId)` to increment stock when returning.
> Eureka dynamically resolves `BOOK-SERVICE` to `localhost:8082`."*

### Q10: How does Borrow Service communicate with Fine Service?
> **Answer**:
> *"When a book is returned, Borrow Service checks if the return date is past the 14-day `dueDate`. If overdue, it calculates overdue days and invokes the `FineClient` Feign interface calling `POST /fines/calculate`. Fine Service computes `$2.00 Ã— daysOverdue` and persists an `UNPAID` record in `fine_db`."*

### Q11: Why do we use separate databases (Database-per-Service)?
> **Answer**:
> *"Database-per-Service ensures **loose coupling**. If all services shared one database, any schema change in the Books table could break the Borrowing or Auth service. With separate databases, each service completely owns its schema and data, and data access is strictly governed through REST APIs."*

### Q12: What is load balancing?
> **Answer**:
> *"Load balancing is the process of distributing incoming network traffic across multiple running instances of a service to prevent any single instance from becoming a performance bottleneck."*

### Q13: Where is load balancing configured in this architecture?
> **Answer**:
> *"We use **Spring Cloud LoadBalancer**. It is integrated in two places:
> 1. In the **API Gateway**: configured using `lb://SERVICE-NAME` routes.
> 2. In **OpenFeign**: Feign automatically queries Eureka for all healthy instances and distributes inter-service calls using Round-Robin."*

### Q14: What happens if a microservice is temporarily unavailable?
> **Answer**:
> *"1. If Auth Service is down, existing authenticated requests can still be processed if tokens are cached, but new logins will fail with 500/503.
> 2. In our future scope (Phase 8/Review 2), we will configure **Resilience4j Circuit Breakers** to provide graceful fallbacks (e.g. returning cached book catalogs if Book Service is restarting)."*

### Q15: Why are ports 8080 through 8084 used?
> **Answer**:
> *"In a local development environment, multiple web servers cannot bind to the same port. We assign dedicated ports for separation:
> - Port 8761: Eureka Server (standard default)
> - Port 8080: API Gateway (standard public HTTP entry)
> - Port 8081: Auth Service
> - Port 8082: Book Service
> - Port 8083: Borrow Service
> - Port 8084: Fine Service"*

### Q16: What is the difference between Authentication and Authorization?
> **Answer**:
> *"**Authentication** is verifying **WHO you are** (e.g., verifying username and password at `/auth/login` and issuing a JWT).
> **Authorization** is verifying **WHAT you are permitted to do** (e.g., verifying that only users with `ROLE_ADMIN` can add books, while students can only borrow books)."*

### Q17: What are the differences between USER and ADMIN roles in this system?
> **Answer**:
> *"1. **ROLE_USER (Student/Faculty)**: Can search the catalog, view book details, checkout loans, return their own loans, and view/pay their own fines. Cannot add books or view other students' records.
> 2. **ROLE_ADMIN (Librarian)**: Can add new books, update stock, view system-wide active borrowings, and audit all university fines."*

### Q18: How do you prevent one student from seeing another student's loans or fines?
> **Answer**:
> *"We enforce this at the controller layer using the Gateway-validated `X-User-Id` header. When a user requests `GET /borrow/user/{userId}` or `GET /fines/user/{userId}`, the controller checks if the requested `userId` matches the authenticated `X-User-Id`. If a non-admin student attempts to pass another student's ID, the controller rejects it with **403 Forbidden**."*

---## ðŸ“Š Review 1 Presentation Slides Outline (8-10 Slides)

### Slide 1: Title & Team
* **Title**: Enterprise Academic E-Library & Digital Resource Circulation System
* **Subtitle**: A Distributed Microservices Architecture for Higher Education Institutions
* **Presenter(s)**: [Your Name / Roll Number]
* **Technology**: Java 21/25, Spring Boot 3, Spring Cloud, Netflix Eureka, MySQL 8.0

### Slide 2: Problem Statement & Motivation
* **Existing Challenges**:
  - Legacy academic libraries rely on monolithic systems with tightly coupled databases.
  - Performance bottlenecks occur during semester ends due to peak loan returns and fine inquiries.
  - Single point of failure: A bug in fine calculation can take down the book catalog.
* **Proposed Solution**:
  - Cloud-native microservices architecture isolating identity, catalog, circulation, and financials.
  - High availability via Eureka dynamic discovery and Spring Cloud Gateway edge routing.

### Slide 3: Project Objectives
* Decompose academic library operations into autonomous microservices.
* Implement stateless token authentication using JSON Web Tokens (JWT).
* Establish dynamic service discovery with Netflix Eureka Server.
* Provide unified edge routing, rate limiting, and request filtering via Spring Cloud Gateway.
* Implement synchronous inter-service communication with declarative OpenFeign clients.
* Ensure data isolation through the Database-per-Service architectural pattern.

### Slide 4: System Requirements
* **Functional Requirements**:
  - User and Administrator registration/login with BCrypt and JWT.
  - Academic book catalog search, filtering, and real-time inventory tracking.
  - Loan checkout with 14-day circulation limits and automatic stock decrement.
  - Book returns with inventory restoration and automatic late return fine calculation ($2/day).
  - Fine status management (UNPAID/PAID) and audit history.
* **Non-Functional Requirements**:
  - Scalability, Loose Coupling, Fault Isolation, Role-Based Access Control (RBAC), and Low Latency.

### Slide 5: System Architecture (ASCII / Block Diagram)
*(Insert the ASCII Architecture Diagram provided in Section 4 below)*

### Slide 6: Microservices & Domain Responsibilities
* **Eureka Server (8761)**: Dynamic registry and heartbeat monitor.
* **API Gateway (8080)**: Reverse proxy, route mapping (`lb://`), and JWT AuthenticationFilter.
* **Auth Service (8081)**: User registration, BCrypt password hashing, and JWT token issuance.
* **Book Service (8082)**: Resource catalog, category/author search, and available copies tracking.
* **Borrow Service (8083)**: Loan lifecycle, checkout/return orchestration, and OpenFeign client to Book and Fine.
* **Fine Service (8084)**: Overdue calculation rules ($2.00/day) and payment status audit.

### Slide 7: Security & Request Flow Architecture
* **Gateway Edge Filtering**: Public access for `/auth/**`, JWT token requirement for all protected endpoints.
* **Claim Propagation**: Gateway extracts JWT claims and passes trusted headers (`X-User-Id`, `X-Username`, `X-User-Role`) to microservices.
* **Role-Based Access Control**:
  - Students can only borrow resources, return loans, and view their own fines.
  - Only `ROLE_ADMIN` can add catalog books or view system-wide active loans.

### Slide 8: Current Implementation & Review 1 Demo Highlights
* **All 6 Services Built & Running**: Eureka (8761), Gateway (8080), Auth (8081), Book (8082), Borrow (8083), Fine (8084).
* **Databases**: 4 separate MySQL schemas (`auth_db`, `book_db`, `borrow_db`, `fine_db`).
* **Inter-Service Communication Verified**: Borrow Service decrements book stock and computes overdue fines using OpenFeign.
* **Working Web Frontend**: Single-page application consuming Gateway REST APIs.

### Slide 9: Future Scope & Roadmap (Phase 2 / Review 2)
* Distributed tracing and latency monitoring using **Zipkin & Micrometer**.
* Resilience engineering using **Resilience4j Circuit Breakers and Fallbacks**.
* Automated email and SMS notifications for impending loan due dates.
* External payment gateway integration (Stripe / Razorpay) for digital fine clearance.
* Docker containerization and Kubernetes orchestration.

---

## ðŸ“ Text / ASCII Architecture Diagram (Copy-Paste to PPT)

```
=============================================================================================
             ENTERPRISE ACADEMIC E-LIBRARY & CIRCULATION SYSTEM ARCHITECTURE
=============================================================================================

                                  +-----------------------------+
                                  |   Web Frontend (SPA)        |
                                  |   HTML5 / CSS3 / Vanilla JS |
                                  +--------------+--------------+
                                                 |
                                                 | HTTP REST Calls (Port 8080 Only)
                                                 v
                                  +-----------------------------+
                                  |    Spring Cloud Gateway     | (Port: 8080)
                                  |  - AuthenticationFilter    |
                                  |  - Reverse Proxy & CORS     |
                                  +--------------+--------------+
                                                 |
                 +-------------------------------+-------------------------------+
                 |                               |                               |
                 | Query Registered Instances    | Heartbeats & Dynamic Registry |
                 v                               v                               v
+-------------------------------------------------------------------------------------------+
|                          NETFLIX EUREKA SERVICE REGISTRY (Port: 8761)                      |
|       Registered: [API-GATEWAY]  [AUTH-SERVICE]  [BOOK-SERVICE]  [BORROW-SERVICE]  [FINE-SERVICE] |
+-------------------------------------------------------------------------------------------+
                 |                               |                               |
                 v                               v                               v
   +---------------------------+   +---------------------------+   +---------------------------+
   |       AUTH SERVICE        |   |       BOOK SERVICE        |   |      BORROW SERVICE       |
   |       (Port: 8081)        |   |       (Port: 8082)        |   |       (Port: 8083)        |
   | - Register & Login        |   | - Catalog Management      |   | - 14-Day Loan Checkout    |
   | - BCrypt Hashing          |   | - Search & Filtering      |   | - Return Processing       |
   | - JWT Token Generation    |   | - Real-time Stock Count   |   | - OpenFeign Orchestration |
   +-------------+-------------+   +-------------+-------------+   +-------------+-------------+
                 |                               ^                               |
                 |                               | OpenFeign: Stock Update       | OpenFeign: Overdue
                 |                               +-------------------------------+ Fine Calculation
                 |                                                               v
                 |                                                 +---------------------------+
                 |                                                 |       FINE SERVICE        |
                 |                                                 |       (Port: 8084)        |
                 |                                                 | - $2.00/Day Overdue Rules |
                 |                                                 | - Payment Status Tracking |
                 |                                                 +-------------+-------------+
                 v                               v                               v             v
          +-------------+                 +-------------+                 +-------------+ +-----------+
          |   auth_db   |                 |   book_db   |                 |  borrow_db  | |  fine_db  |
          |  (MySQL 8)  |                 |  (MySQL 8)  |                 |  (MySQL 8)  | | (MySQL 8) |
          +-------------+                 +-------------+                 +-------------+ +-----------+
=============================================================================================
```

---

## ðŸ§° Technology Stack Table

| Component Layer | Technology Used | Version | Architectural Role |
| :--- | :--- | :--- | :--- |
| **Runtime & SDK** | Oracle Java SE | `25.0.1 LTS` | Underlying high-performance execution environment (targeted for Java 21 release bytecode). |
| **Core Framework** | Spring Boot | `3.3.4` | Microservice bootstrapping, dependency injection, and embedded Tomcat/Netty servers. |
| **Cloud Framework** | Spring Cloud | `2023.0.3` | Cloud-native patterns: Gateway, Eureka Discovery, LoadBalancer, and OpenFeign. |
| **Service Discovery** | Netflix Eureka Server | Spring Cloud Netflix | Dynamic service registry, service heartbeats, and client-side discovery. |
| **Edge Gateway** | Spring Cloud Gateway | Reactive (Netty) | Single public entry point, route forwarding via `lb://`, custom `AuthenticationFilter`, CORS. |
| **Security & Auth** | Spring Security & JJWT | JJWT `0.11.5` | Stateless authentication, BCrypt password hashing, signed HS256 JWT tokens. |
| **Inter-Service** | Spring Cloud OpenFeign | OpenFeign `13.3` | Declarative HTTP REST client for synchronous microservice-to-microservice calls. |
| **Load Balancing** | Spring Cloud LoadBalancer | `4.1.3` | Client-side round-robin load distribution across active instances. |
| **ORM & Data** | Spring Data JPA / Hibernate | Hibernate `6.5.3` | Object-Relational Mapping and repository data persistence. |
| **Database Engine** | MySQL Server | `8.0` | Relational storage implementing the Database-per-Service pattern. |
| **Build Tool** | Apache Maven | `3.9.16` | Multi-module project lifecycle, dependency management, and compilation. |
| **Frontend Client** | HTML5, CSS3, Vanilla JS | ES6 Standard | Lightweight responsive single-page portal communicating exclusively with Gateway. |

---

## ðŸ“¡ Important APIs Matrix

| Service | Method | Endpoint | Purpose | Security & Roles |
| :--- | :--- | :--- | :--- | :--- |
| **Auth Service** | `POST` | `/auth/register` | Register student or admin; hashes password and returns JWT. | Public |
| **Auth Service** | `POST` | `/auth/login` | Authenticates credentials and returns signed 24h JWT. | Public |
| **Auth Service** | `GET` | `/auth/validate` | Cryptographically validates token and extracts claims. | Public / Bearer Token |
| **Book Service** | `GET` | `/books` | Lists all catalog books with availability count. | Authenticated (JWT) |
| **Book Service** | `GET` | `/books/{id}` | Retrieves book details by ID. | Authenticated (JWT) |
| **Book Service** | `GET` | `/books/search?query=...` | Filters books by title, author, or category. | Authenticated (JWT) |
| **Book Service** | `POST` | `/books` | Adds new academic resource to catalog. | **`ROLE_ADMIN` Only** |
| **Book Service** | `PUT` | `/books/{id}/reduce-stock` | Decrements available copies (called via Feign). | Internal / Protected |
| **Book Service** | `PUT` | `/books/{id}/restore-stock`| Increments available copies on return (called via Feign). | Internal / Protected |
| **Borrow Service**| `POST` | `/borrow/checkout` | Validates stock via Feign, reduces stock, creates 14-day loan. | Authenticated (JWT) |
| **Borrow Service**| `POST` | `/borrow/return/{id}` | Restores stock via Feign, checks due date, calls Fine if overdue. | Authenticated (JWT) |
| **Borrow Service**| `GET` | `/borrow/user/{userId}` | Lists loan history for specific student. | Owner Student or Admin |
| **Borrow Service**| `GET` | `/borrow/active` | Lists all active borrowings system-wide. | **`ROLE_ADMIN` Only** |
| **Fine Service** | `POST` | `/fines/calculate` | Computes $2/day fine and creates UNPAID record. | Internal / Feign Call |
| **Fine Service** | `GET` | `/fines/user/{userId}` | Lists all unpaid and paid fines for a student. | Owner Student or Admin |
| **Fine Service** | `PUT` | `/fines/{id}/pay` | Marks fine as PAID with payment timestamp. | Owner Student or Admin |
| **Fine Service** | `GET` | `/fines/all` | System-wide audit of all university library fines. | **`ROLE_ADMIN` Only** |
