# Atomix — High-Concurrency Transaction Ledger System

---

## Problem

Consider a financial transaction system where multiple users perform money transfers simultaneously.

Platforms such as Amazon, Flipkart, Paytm, PhonePe and Razorpay handle large volumes of financial operations, particularly during peak traffic periods such as major sales and payment rushes.

Now consider a situation where multiple transactions attempt to modify the same account balance at the same time.

For example:

- Account A has a balance of ₹1,000.
- Transaction 1 attempts to transfer ₹700.
- Transaction 2 simultaneously attempts to transfer ₹500.

If both transactions independently read the original balance before either update is committed, the system could process conflicting operations and produce an incorrect balance.

This introduces several critical backend engineering challenges:

- Race conditions during concurrent account updates.
- Lost updates caused by conflicting database operations.
- Inconsistent account balances.
- Partial transactions where a debit succeeds but the corresponding credit fails.
- Maintaining accurate transaction records across multiple operations.

The core problem is therefore:

> **How can a transaction processing system reliably handle multiple simultaneous money transfers while maintaining account consistency, preventing race conditions and ensuring that every successful transaction is recorded correctly?**

## Scope

The project focuses specifically on:

> **Reliable financial transaction processing under concurrent workloads.**

It is not intended to be a complete commercial banking system or payment gateway.

Features such as payment-provider integrations, payment settlement, fraud detection, authentication infrastructure, distributed transaction processing and production-scale deployment are outside the current scope.

The objective is to build and test the **transaction processing and concurrency-control engine underneath such a system**.

---

## Solution

Atomix implements a double-entry transactional ledger using Java 21, Spring Boot, Spring Data JPA and PostgreSQL.

Every successful money transfer updates both participating accounts and creates corresponding debit and credit records.

The transfer workflow is designed around database-level concurrency control and ACID transactions.

When a transfer request arrives, the system:

1. Retrieves the sender's account using pessimistic write locking.
2. Retrieves the receiver's account using pessimistic write locking.
3. Validates whether the sender has sufficient funds.
4. Debits the sender's account.
5. Credits the receiver's account.
6. Creates corresponding debit and credit transaction-history records.
7. Commits all changes within a single transaction.

If an operation fails, the transaction is rolled back, preventing partial updates.

To evaluate concurrent transaction processing, I also implemented a multithreaded stress test using an ExecutorService.

The test submits **15,000 transfer tasks through a 100-thread worker pool** and verifies the successful transfers, insufficient-funds failures, unexpected errors and final database balance.

---

## Implementation Highlights

- **Double-Entry Accounting:** Creates corresponding debit and credit records for every successful transfer.
- **Pessimistic Write Locking:** Uses PostgreSQL row-level locking to prevent conflicting concurrent account updates.
- **ACID Transactions:** Uses Spring's `@Transactional` to ensure atomic balance updates and transaction-history creation.
- **Concurrency Testing:** Tests 15,000 submitted transfer tasks using a 100-thread worker pool.
- **Transaction Audit History:** Maintains persistent debit and credit records for tracking account activity.
- **DTO-Based REST APIs:** Separates API request/response objects from internal JPA entities.
- **Centralized Exception Handling:** Maps business exceptions to structured HTTP error responses.
- **Request Validation:** Uses Bean Validation for incoming account creation requests.
- **Pagination and Filtering:** Supports filtered and paginated transaction-history retrieval.
- **Structured Logging:** Uses SLF4J to record important transaction events.
- **Interactive API Documentation:** Uses Swagger/OpenAPI to explore and test REST endpoints.


---

## 🏗️ System Architecture

```mermaid
flowchart TD

Client["Client / Swagger UI"]
    --> Controller["LedgerController"]

Controller
    --> Service["LedgerService"]

Service
    --> Validation["ValidationService"]

Service
    --> Repo1["AccountRepository"]

Service
    --> Repo2["TransactionHistoryRepository"]

Repo1 --> DB[(PostgreSQL)]
Repo2 --> DB
```

---

## 🔄 Money Transfer Flow

```mermaid
sequenceDiagram

participant Client
participant Controller
participant Service
participant PostgreSQL

Client->>Controller: POST /transfer

Controller->>Service: transferMoney()

Service->>PostgreSQL: Lock Sender Account

Service->>PostgreSQL: Lock Receiver Account

Service->>Service: Validate Balance

Service->>PostgreSQL: Debit Sender

Service->>PostgreSQL: Credit Receiver

Service->>PostgreSQL: Save Audit Records

PostgreSQL-->>Service: Commit Transaction

Service-->>Controller: Success

Controller-->>Client: HTTP 200
```

---

## 🧠 Backend Principles Applied

* Layered Architecture (Controller → Service → Repository)
* SOLID Principles
* Repository Pattern
* DTO Pattern
* Constructor Injection
* Global Exception Handling
* Bean Validation
* ACID Transactions
* Pessimistic Locking
* RESTful API Design
* Structured Logging

---

## 🛠️ Tech Stack

| Category | Technology |
|-----------|------------|
| Language | Java 21 |
| Framework | Spring Boot |
| ORM | Spring Data JPA / Hibernate |
| Database | PostgreSQL |
| Build Tool | Maven |
| API Documentation | Swagger / OpenAPI |
| Testing | JUnit 5 |
| Logging | SLF4J |
| Version Control | Git & GitHub |

---



---

## 🌐 REST API

| Method | Endpoint | Description |
|---------|----------|-------------|
| POST | `/api/ledger/account` | Create Account |
| GET | `/api/ledger/account/{name}` | Get Account Details |
| POST | `/api/ledger/transfer` | Perform Money Transfer |
| POST | `/api/ledger/validate` | Validate Double Entry |
| GET | `/api/ledger/history/{accountId}` | Transaction History |
| GET | `/api/ledger/history/filter` | Filter Transactions |
| GET | `/api/ledger/history/page` | Paginated History |

---

## ✅ Testing

Implemented automated tests for:

* Successful money transfer
* Account creation
* Duplicate account detection
* Account not found scenario
* Insufficient balance handling
* Concurrent transaction execution
* Spring Boot application context loading

---

## 🧠 Design Decisions

### Why Pessimistic Locking?

Financial systems cannot allow multiple transactions to modify the same account simultaneously.

PostgreSQL row-level pessimistic locks guarantee that only one transaction can update an account balance at a time, preventing race conditions and lost updates.

---

### Why DTOs?

Entities represent the database model and should not be exposed directly through REST APIs.

DTOs:

* Hide internal implementation details
* Prevent accidental data exposure
* Produce clean API responses
* Allow independent API evolution

---

### Why Global Exception Handling?

Instead of returning inconsistent stack traces or generic server errors, Atomix maps business exceptions to meaningful HTTP responses, improving API consistency and maintainability.

---

## ▶️ How To Run

### Prerequisites

* Java 21
* Maven
* PostgreSQL

### Steps

1. Clone the repository

2. Configure PostgreSQL credentials.

3. Start PostgreSQL.

4. Run

```bash
./mvnw spring-boot:run
```

5. Open Swagger

```
http://localhost:8080/swagger-ui/index.html
```

---

## 🚀 Future Scope

* JWT Authentication & Role-Based Authorization
* Redis-based Caching for Frequently Accessed Data
* Microservice-based Architecture using Spring Cloud
* Inter-service Communication using WebClient
* Enhanced Monitoring & Application Metrics

---

## 👨‍💻 Author

**Sahil Behera**

Backend Engineering Project built for learning enterprise backend architecture using Spring Boot.
