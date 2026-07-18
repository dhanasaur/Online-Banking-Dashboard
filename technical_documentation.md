# TECHNICAL DOCUMENTATION REPORT
## Project Name: RESTful Spring Boot API for Online Banking with Role-Based Access Control and Transactional Safety

---

# Cover Page & Title Page

### **Project Title:**
**Enterprise RESTful API for Online Banking: Secure Transaction Engine with Role-Based Access Control, Stateless JWT Authentication, and Administrative Limit Moderation**

**Development Stack:** Spring Boot 3.2.5, Java 17, Spring Data JPA, Spring Security, JWT, Maven, MySQL 8.0  
**Date:** July 15, 2026  
**Document Version:** 2.0.0  
**Author/Developer:** Technical Documentation Expert / Backend Systems Developer  

---

# Table of Contents
1. [Abstract](#abstract)
2. [Chapter 1: Introduction](#chapter-1-introduction)
3. [Chapter 2: Literature Review](#chapter-2-literature-review)
4. [Chapter 3: System Analysis & Requirements](#chapter-3-system-analysis--requirements)
5. [Chapter 4: System Design & Architecture](#chapter-4-system-design--architecture)
6. [Chapter 5: Database Schema Design](#chapter-5-database-schema-design)
7. [Chapter 6: API Endpoints Directory](#chapter-6-api-endpoints-directory)
8. [Chapter 7: Backend Implementation & Code Snippets](#chapter-7-backend-implementation--code-snippets)
9. [Chapter 8: Testing Strategy & Integration Results](#chapter-8-testing-strategy--integration-results)
10. [Chapter 9: Conclusion & Future Scope](#chapter-9-conclusion--future-scope)
11. [Chapter 10: SDG Mapping & Alignment Analysis](#chapter-10-sdg-mapping--alignment-analysis)

---

# Abstract

The purpose of this system is to detail the functional and non-functional requirements for a simplified Online Banking Dashboard. The system will enable users to manage their bank accounts, perform core financial transactions like deposits, withdrawals, and transfers, and view their complete transaction history. 

This technical report documents the design and development of the backend system, which is implemented entirely as a secure, stateless Spring Boot RESTful API connected to a MySQL relational database. The application enforces business validations, such as account number unique constraints, a minimum balance of $500.00, and a standard active account cap of 3 accounts per customer. Overage account generation is managed via a dedicated administrative request and approval workflow. Data consistency and atomicity for transfers are guaranteed using Spring’s declarative transaction management.

---

# Chapter 1: Introduction

### 1.1 Purpose
The purpose of this system is to detail the functional and non-functional requirements for a simplified Online Banking Dashboard. The system will enable users to manage their bank accounts, perform core financial transactions like deposits, withdrawals, and transfers, and view their complete transaction history. This document serves as a comprehensive guide for the development, testing, and deployment of the system, ensuring all features and constraints specified in the problem statement are met.

### 1.2 Problem Statement
Per the project specifications and constraints:
1. **Data Consistency:** The system is explicitly required to ensure atomicity and data consistency for all financial transactions.
2. **Validations:** All specified data validations (e.g., unique 10-digit account number, minimum initial balance of 500.00, minimum final balance of 500.00) must be enforced on the backend.
3. **Account Limits:** The backend must restrict customers to a default limit of active accounts to prevent unmoderated account creation, requiring a secure administrative approval process for account overage.
4. **Access Isolation:** Data access must be isolated so that customers can only query and transact on their own accounts, while administrative users require complete system audit access.

### 1.3 Objectives
- **Stateless Authentication:** Build a JWT-based security filter to authenticate users and parse role claims (`CUSTOMER` or `SYSTEM_ADMIN`).
- **ACID Transaction Boundary Enforcement:** Guarantee that deposits, withdrawals, and transfers are executed atomically, rolling back completely on any runtime errors.
- **Limit Moderation Workflow:** Configure a 3-account limit, with excess accounts requiring administrative review and manual provisioning.
- **Chronological Database Auditing:** Log every transaction with a dual-entry ledger design and store the post-transaction balance (`balance_after`) to build an immutable audit trail.

### 1.4 Scope
* **In-Scope:**
  * JWT auth with custom user details service.
  * Account Management (Savings and Checking) starting at a minimum balance of $500.
  * Deposits, withdrawals, and transfers with real-time validation.
  * Account soft-closure (marking status as `CLOSED` and setting `closedAt`), allowed only when the balance is exactly zero.
  * Admin interface to approve/deny requests and view system-wide transaction histories.
* **Out-of-Scope:**
  * Multi-currency wallets.
  * Integration with external clearinghouses.
  * Automatic password recovery or email verifications.

---

# Chapter 2: Literature Review

### 2.1 Backend Systems & Prior Approaches
Web-based banking architectures have transitioned through several distinct models:

1. **Stateful Monoliths (HttpSession + Database Connection Pooling):**
   * *Description:* Session state is stored on the server's filesystem or RAM.
   * *Limitations:* Memory footprint scales linearly with active users. Inability to scale horizontally without sticky sessions or distributed session stores (e.g., Redis).
2. **Decoupled REST APIs without Transaction Isolation:**
   * *Description:* Stateless JSON APIs, but database transactions are handled without locking mechanisms or proper isolation.
   * *Limitations:* Vulnerable to race conditions. If concurrent requests are processed quickly, users can withdraw more than their actual balance.
3. **Unmoderated Self-Service Portals:**
   * *Description:* Allowing infinite accounts per profile.
   * *Limitations:* High risk of index fragmentation, empty account spam, and system abuse.

### 2.2 Improvements Offered by this Spring Boot Implementation
* **Stateless Token-Based Security:** Leverages Spring Security and JSON Web Tokens to eliminate session states on the server, permitting horizontal scaling.
* **Declarative Transaction management:** Employs `@Transactional` boundaries at the service layer, wrapping database updates in database transactions that rollback automatically on any runtime exception.
* **Overage Approval Request Engine:** Implements limit check logic within the account creation service. Overage requests are persisted to a database and reviewed by administrators.
* **Immutability of Balance After:** Every transaction records the resulting balance, preventing retroactive data changes from corrupting the account balance view.

---

# Chapter 3: System Analysis & Requirements

### 3.1 Legacy Backend Architecture vs. Proposed Spring Boot Backend

| Feature | Legacy Architecture | Proposed Spring Boot Architecture |
|---|---|---|
| **Session State** | Stateful (HTTPSession / Cookies) | Stateless (Signature-verified JWT Header) |
| **Transaction Boundaries** | Manual JDBC commits; prone to partial execution | Spring AOP Declarative `@Transactional` |
| **Overage Provisioning** | Uncapped self-service account generation | Hard-capped at 3; extra requests moderated via Admin approval |
| **Audit Trails** | Simple file logs | Double-ledger with post-transaction running balance |
| **Data Security** | Security checked in business logic code | Filter-level security with Spring Security & Method-level RBAC |

### 3.2 Functional Requirements (FRs)
- **FR-01: Stateless Authentication:** Registration and login generating JWT tokens containing user ID, username, and role.
- **FR-02: Account Cap:** Rejection of self-service account creation if a customer has 3 active accounts.
- **FR-03: Overage Request Submission:** Customers at the cap can submit requests with a justification.
- **FR-04: Request Review (Admin):** Admins review requests. If approved, the admin provides the account number and name, and the system automatically provisions the account.
- **FR-05: Deposit processing:** Increases account balance. Validates amount > 0.
- **FR-06: Withdrawal processing:** Decreases account balance. Validates amount > 0 and final balance >= $500.00.
- **FR-07: Transfer processing:** Deducts from sender and credits recipient atomically. Validates active status, different accounts, positive amount, and sender balance >= $500.00.
- **FR-08: Transaction Auditing:** Paginated transaction history queries for users (own accounts) and admins (system-wide).

### 3.3 Non-Functional Requirements (NFRs)
* **Performance:** Transactions must execute in under 2 seconds. API endpoints must respond in under 1 second.
* **Security:** Password encryption using BCrypt, JWT verification, and CORS configuration.
* **Reliability:** Uptime target of 99.5%, with database consistency ensured via transaction rollbacks on failures.
* **Usability:** Dynamic REST API responses with validation messages.

### 3.4 Software & Framework Requirements
- **JDK Version:** Java 17 LTS
- **Spring Boot Version:** 3.2.5
- **Data Access:** Spring Data JPA with Hibernate ORM
- **Security Engine:** Spring Security 6.x
- **Token Library:** io.jsonwebtoken (JJWT API, Impl, Jackson) version 0.12.6
- **Database Server:** MySQL 8.0+
- **Build Automation:** Apache Maven 3.8+

---

# Chapter 4: System Design & Architecture

### 4.1 Tier-Architecture Diagram
The backend system isolates operations into distinct architectural layers:

```mermaid
graph TD
    subgraph Client Request Layer
        CR[External REST Client] --> |HTTP Requests + JWT Token| SEC[Spring Security SecurityFilterChain]
    end

    subgraph Security Layer
        SEC --> |Intercept & Validate Token| FILT[JwtAuthFilter]
        FILT --> |Authenticate User Context| AUTH[SecurityContextHolder]
    end

    subgraph Spring Boot Business Container
        FILT --> |Authorized Access| CTRL[REST Controllers]
        CTRL --> |Validate Request DTOs| VAL[@Valid Validation Engine]
        VAL --> |Invoke Business Logic| SRV[Service Layer]
        SRV --> |Transactional Boundaries| TXM[@Transactional Transaction Manager]
    end

    subgraph Relational Database Layer
        TXM --> |Read/Write Entities| REPO[Spring Data JPA Repositories]
        REPO --> DB[(MySQL DB)]
    end

    style CR fill:#85c1e9,stroke:#333,stroke-width:2px
    style SEC fill:#f5b041,stroke:#333,stroke-width:2px
    style CTRL fill:#58d68d,stroke:#333,stroke-width:2px
    style DB fill:#5d6d7e,stroke:#333,stroke-width:2px
```

### 4.2 Use Case Diagram
Describes the actions available to each user role:

```mermaid
usecaseDiagram
    actor Customer as "Customer Client"
    actor Admin as "System Admin Client"

    usecase Authentication as "Auth (Register/Login)"
    usecase ViewOwnAccounts as "View Own Accounts"
    usecase ExecuteTransactions as "Execute Deposit/Withdraw/Transfer"
    usecase SubmitOverageRequest as "Submit Overage Request"
    usecase ReviewOverageRequests as "Review & Approve Requests"
    usecase AuditSystemTransactions as "Audit System Transactions"
    usecase CreateAccountBypass as "Create Account (Bypass Cap)"

    Customer --> Authentication
    Customer --> ViewOwnAccounts
    Customer --> ExecuteTransactions
    Customer --> SubmitOverageRequest

    Admin --> Authentication
    Admin --> ReviewOverageRequests
    Admin --> AuditSystemTransactions
    Admin --> CreateAccountBypass
```

### 4.3 UML Class Diagram
Shows the relationships between the model, service, and controller layers:

```mermaid
classDiagram
    class User {
        +Long id
        +String username
        +String password
        +String role
    }

    class Account {
        +Long accountId
        +String accountNumber
        +String accountHolderName
        +Double balance
        +String accountType
        +Long userId
        +String status
        +LocalDateTime createdDate
        +LocalDateTime closedAt
        +onCreate()
    }

    class Transaction {
        +Long transactionId
        +Long accountId
        +Double amount
        +String transactionType
        +String description
        +LocalDateTime transactionDate
        +Long recipientAccountId
        +Double balanceAfter
        +onCreate()
    }

    class AccountRequest {
        +Long id
        +Long userId
        +AccountRequestStatus status
        +String reason
        +String adminNote
        +Long reviewedBy
        +Long resultingAccountId
        +LocalDateTime createdAt
        +LocalDateTime reviewedAt
        +onCreate()
    }

    class AccountService {
        +createAccount(CreateAccountRequest) Account
        +createAccountForSelf(Long, CreateAccountRequest) Account
        +getAccounts(Long, String) List
        +closeAccount(Long, Long, boolean) void
        +verifyAccountOwnership(Long, Long, String) Account
    }

    class TransactionService {
        +deposit(DepositRequest, Long, String) Account
        +withdraw(WithdrawRequest, Long, String) Account
        +transfer(TransferRequest, Long, String) Account
        +getTransactionsByAccountId(Long, Long, String) List
    }

    AccountService --> Account : "manages"
    TransactionService --> Transaction : "executes"
    Account "1" *-- "many" Transaction : "records"
    User "1" *-- "many" Account : "owns"
    User "1" *-- "many" AccountRequest : "submits"
```

### 4.4 Transaction Execution Sequence Diagram
Traces the sequence of events during an atomic fund transfer:

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Client Application
    participant Auth as JwtAuthFilter
    participant Controller as TransactionController
    participant Service as TransactionService
    participant DB as MySQL DB

    Customer->>Auth: POST /api/transactions/transfer (Authorization Header)
    Auth->>Auth: Verify JWT Signature & User Claims
    Auth->>Controller: Forward Request (User Details)
    Controller->>Service: transfer(request, userId, role)
    activate Service
    Service->>DB: Fetch sender & recipient accounts
    DB-->>Service: Return account records
    Note over Service: Validate sender owns account<br/>Validate sender balance >= amount + 500.00
    Service->>DB: Update sender balance (Debit)
    Service->>DB: Update recipient balance (Credit)
    Service->>DB: Insert Transaction Log (TRANSFER_OUT)
    Service->>DB: Insert Transaction Log (TRANSFER_IN)
    Service-->>Controller: Return updated sender account
    deactivate Service
    Controller-->>Customer: HTTP 200 OK (Account JSON)
```

---

# Chapter 5: Database Schema Design

The relational database schema is structured around 4 tables with indexes on fields frequently used for filtering.

### 5.1 Tables Definition

#### 5.1.1 Table: `users`
Used to store credentials and authorization roles:
* `id` (`BIGINT` PK, Auto-Increment): Unique user identifier.
* `username` (`VARCHAR(255)` Unique, Not Null): Login credential.
* `password` (`VARCHAR(255)` Not Null): BCrypt hashed password.
* `role` (`VARCHAR(255)` Not Null): Authorization level (`CUSTOMER`, `SYSTEM_ADMIN`).

#### 5.1.2 Table: `account`
Represents customer bank accounts:
* `accountId` (`BIGINT` PK, Auto-Increment): Unique account identifier.
* `accountNumber` (`VARCHAR(10)` Unique, Not Null): Exactly 10 digits.
* `accountHolderName` (`VARCHAR(255)` Not Null): Holder's name.
* `balance` (`DOUBLE` Not Null): Current balance (Must be >= $500.00).
* `accountType` (`VARCHAR(255)` Not Null): Account type (`Savings`, `Checking`).
* `user_id` (`BIGINT`, Nullable): References `users(id)`.
* `status` (`VARCHAR(255)` Not Null, Default `'ACTIVE'`): Account status (`ACTIVE`, `CLOSED`).
* `createdDate` (`DATETIME` Not Null): Account creation timestamp.
* `closed_at` (`DATETIME` Nullable): Timestamp when the account was closed.
* *Indexes:*
  * `idx_accounts_user_id` on `user_id`
  * `idx_accounts_status` on `status`

#### 5.1.3 Table: `transaction`
Records financial transactions:
* `transactionId` (`BIGINT` PK, Auto-Increment): Unique transaction identifier.
* `accountId` (`BIGINT` Not Null): References `account(accountId)`.
* `amount` (`DOUBLE` Not Null): Transaction amount (Must be > 0).
* `transactionType` (`VARCHAR(255)` Not Null): Transaction type (`DEPOSIT`, `WITHDRAWAL`, `TRANSFER_IN`, `TRANSFER_OUT`).
* `description` (`VARCHAR(255)` Nullable): Transaction description.
* `transactionDate` (`DATETIME` Not Null): Transaction timestamp.
* `recipientAccountId` (`BIGINT` Nullable): References recipient `account(accountId)` for transfers.
* `balance_after` (`DOUBLE` Nullable): Running balance after the transaction.

#### 5.1.4 Table: `account_requests`
Stores account limit overage requests:
* `id` (`BIGINT` PK, Auto-Increment): Unique request identifier.
* `user_id` (`BIGINT` Not Null): References `users(id)`.
* `status` (`VARCHAR(20)` Not Null, Default `'PENDING'`): Request status (`PENDING`, `APPROVED`, `DENIED`).
* `reason` (`TEXT` Nullable): Customer's justification.
* `admin_note` (`TEXT` Nullable): Admin's review notes.
* `reviewed_by` (`BIGINT` Nullable): References admin `users(id)`.
* `resulting_account_id` (`BIGINT` Nullable): References the created `account(accountId)` if approved.
* `created_at` (`DATETIME` Not Null): Request submission timestamp.
* `reviewed_at` (`DATETIME` Nullable): Request review timestamp.
* *Indexes:*
  * `idx_account_requests_user_id` on `user_id`
  * `idx_account_requests_status` on `status`

---

# Chapter 6: API Endpoints Directory

All REST APIs communicate using JSON payloads and require standard header definitions.

### 6.1 Authentication API (`/api/auth`)

#### 6.1.1 POST `/api/auth/register`
Creates a new customer credentials profile and returns a JWT token.
* **Payload:**
  ```json
  {
    "username": "customer_user",
    "password": "SecurePassword123"
  }
  ```
* **Success Response (201 Created):**
  ```json
  {
    "token": "eyJhbGciOiJIUzI1NiJ9.ey...",
    "username": "customer_user",
    "role": "CUSTOMER",
    "userId": 2
  }
  ```
* **Errors:**
  * `400 Bad Request` (Username exists or validation failed).

#### 6.1.2 POST `/api/auth/login`
Validates credentials and issues a JWT token.
* **Payload:** Same as registration.
* **Success Response (200 OK):** Same as registration.
* **Errors:**
  * `400 Bad Request` (Invalid username or password).

---

### 6.2 Accounts API (`/api/accounts`)

#### 6.2.1 POST `/api/accounts`
Creates a new account.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Payload:**
  ```json
  {
    "accountNumber": "1000000001",
    "accountHolderName": "John Doe",
    "accountType": "Savings",
    "userId": 2 
  }
  ```
* **Rules:**
  * Customers self-create (userId is extracted from the JWT token). Creation is capped at 3 active accounts.
  * Admins must specify a target `userId` in the payload. The 3-account cap is bypassed for admin-created accounts.
  * The initial balance is automatically set to $500.00.
* **Success Response (201 Created):**
  ```json
  {
    "accountId": 5,
    "accountNumber": "1000000001",
    "accountHolderName": "John Doe",
    "balance": 500.00,
    "accountType": "Savings",
    "status": "ACTIVE",
    "createdDate": "2026-07-15T12:00:00"
  }
  ```
* **Errors:**
  * `400 Bad Request` (Validation errors, e.g., invalid account number format).
  * `403 Forbidden` (Invalid token).
  * `409 Conflict` (Account cap reached).

#### 6.2.2 GET `/api/accounts`
Retrieves all accounts in the system.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>` (Admin only)
* **Success Response (200 OK):** Array of account objects with user ID mappings.

#### 6.2.3 GET `/api/accounts/me`
Retrieves all accounts owned by the calling customer.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Success Response (200 OK):** Array of account objects.

#### 6.2.4 GET `/api/accounts/me/{accountNumber}`
Retrieves details for a specific account owned by the calling customer.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Success Response (200 OK):** Account details.
* **Errors:**
  * `403 Forbidden` (Account is owned by another user).
  * `404 Not Found` (Account does not exist).

#### 6.2.5 DELETE `/api/accounts/me/{accountNumber}`
Closes an account (soft delete).
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Rules:**
  * The account balance must be exactly $0.00 to close.
  * The account status is set to `CLOSED`, and `closedAt` is populated.
* **Success Response (204 No Content)**
* **Errors:**
  * `400 Bad Request` (Balance is not zero, or account is already closed).
  * `403 Forbidden` (Not the owner).

#### 6.2.6 GET `/api/accounts/me/balance`
Retrieves a summary of the customer's total balance across all accounts.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Success Response (200 OK):**
  ```json
  {
    "totalBalance": 1500.00,
    "accounts": [
      {
        "accountNumber": "1000000001",
        "accountType": "Savings",
        "balance": 500.00
      }
    ]
  }
  ```

---

### 6.3 Transaction API (`/api/transactions`)

#### 6.3.1 POST `/api/transactions/deposit`
Deposits funds into an account.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Payload:**
  ```json
  {
    "accountNumber": "1000000001",
    "amount": 250.00,
    "description": "Salary deposit"
  }
  ```
* **Success Response (200 OK):** Updated account object.

#### 6.3.2 POST `/api/transactions/withdraw`
Withdraws funds from an account.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Payload:**
  ```json
  {
    "accountNumber": "1000000001",
    "amount": 100.00,
    "description": "ATM withdrawal"
  }
  ```
* **Rules:** The remaining balance must be >= $500.00 after the withdrawal.
* **Success Response (200 OK):** Updated account object.
* **Errors:**
  * `400 Bad Request` (Insufficient funds or invalid amount).

#### 6.3.3 POST `/api/transactions/transfer`
Transfers funds between accounts.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Payload:**
  ```json
  {
    "senderAccountNumber": "1000000001",
    "recipientAccountNumber": "1000000002",
    "amount": 150.00,
    "description": "Split bill"
  }
  ```
* **Rules:**
  * Customers can only transfer from accounts they own. Admins can transfer between any accounts.
  * The sender's remaining balance must be >= $500.00 after the transfer.
* **Success Response (200 OK):** Updated sender account object.

#### 6.3.4 GET `/api/transactions/me`
Retrieves the caller's transaction history.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Parameters:** `accountNumber` (Optional filter).
* **Success Response (200 OK):** List of transactions, sorted by date descending.

---

### 6.4 Account Request (Overage) API (`/api/account-requests`)

#### 6.4.1 POST `/api/account-requests`
Submits a request to open an additional account beyond the limit of 3.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>`
* **Payload:**
  ```json
  {
    "reason": "Business operations expansion"
  }
  ```
* **Rules:**
  * The user must have at least 3 active accounts to submit a request.
  * Users can only have one `PENDING` request at a time.
* **Success Response (201 Created):** Created request object.
* **Errors:**
  * `409 Conflict` (Under the account limit or already has a pending request).

#### 6.4.2 PATCH `/api/account-requests/{id}`
Reviews (approves/denies) a pending overage request.
* **Headers:** `Authorization: Bearer <JWT_TOKEN>` (Admin only)
* **Payload (Approval):**
  ```json
  {
    "status": "APPROVED",
    "accountNumber": "1000000004",
    "accountHolderName": "John Doe",
    "accountType": "Checking",
    "adminNote": "Overage request approved."
  }
  ```
* **Payload (Denial):**
  ```json
  {
    "status": "DENIED",
    "adminNote": "Overage limit requests are capped at 3 accounts per customer."
  }
  ```
* **Success Response (200 OK):** Reviewed request object.

---

# Chapter 7: Backend Implementation & Code Snippets

### 7.1 Tech Stack Reference

- **Language:** Java 17
- **Base Framework:** Spring Boot Starter Web, JPA, Security, Validation
- **Dependencies List (pom.xml):**
  * `spring-boot-starter-web`: Exposes MVC structure and Jackson JSON mapping.
  * `spring-boot-starter-data-jpa`: Employs Hibernate to communicate with MySQL databases.
  * `spring-boot-starter-security`: Restricts endpoint accesses.
  * `spring-boot-starter-validation`: Enforces validation constraints.
  * `mysql-connector-j`: MySQL JDBC Driver.
  * `jjwt-api`, `jjwt-impl`, `jjwt-jackson`: JWT construction and verification.
  * `springdoc-openapi-starter-webmvc-ui`: Autogenerates Swagger UI documents.

### 7.2 Core Classes & Business Logic

#### 7.2.1 Transaction Engine with `@Transactional`
The backend ensures transaction safety by wrapping multi-account operations in transaction blocks. If any step fails, all database changes are rolled back.

```java
@Transactional
public Account transfer(TransferRequest request, Long currentUserId, String currentUserRole) {
    if (request.getAmount() == null || request.getAmount() <= 0) {
        throw new BadRequestException("Amount must be greater than 0.");
    }

    Account fromAccount = accountService.verifyAccountOwnershipByNumber(
            request.getSenderAccountNumber(), currentUserId, currentUserRole);

    Account toAccount = accountRepository.findByAccountNumber(request.getRecipientAccountNumber())
            .orElseThrow(() -> new ResourceNotFoundException("Destination account not found."));

    if (fromAccount.getAccountId().equals(toAccount.getAccountId())) {
        throw new BadRequestException("Source and destination accounts must be different.");
    }

    if ("CLOSED".equals(fromAccount.getStatus()) || "CLOSED".equals(toAccount.getStatus())) {
        throw new AccountAlreadyClosedException("Cannot transfer using CLOSED accounts.");
    }

    double newFromBalance = fromAccount.getBalance() - request.getAmount();
    if (newFromBalance < MINIMUM_BALANCE && newFromBalance != 0.0) {
        throw new BadRequestException("Insufficient funds. Minimum balance of 500.00 must be maintained.");
    }

    fromAccount.setBalance(newFromBalance);
    accountRepository.save(fromAccount);

    toAccount.setBalance(toAccount.getBalance() + request.getAmount());
    accountRepository.save(toAccount);

    // Save transaction logs...
    return fromAccount;
}
```

#### 7.2.2 Security Configuration (`SecurityConfig.java`)
Spring Security is configured to use stateless sessions, with a JWT filter intercepting requests to validate tokens and inject roles into the security context.

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("SYSTEM_ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
```

---

# Chapter 8: Testing Strategy & Integration Results

### 8.1 Testing Methodology
* **Integration Testing:** Automated integration tests run in a random port web environment, cleaning the database before each test run and verifying API responses using `TestRestTemplate`.
* **Role-Based Access Control (RBAC) Testing:** Asserts that endpoints are protected and that customers cannot view or modify other users' resources.
* **Boundary Testing:** Verifies that transactions resulting in balances below $500.00 are rejected, while transfers that bring balances to exactly $0.00 (which is required to close an account) are allowed.

### 8.2 Test Cases & Verification Results

| Test Case | Scenario Description | Input Parameters | Expected Response | Actual Response | Status |
|---|---|---|---|---|---|
| **TC-01** | Account limit enforcement | Create 4th account for customer | `409 Conflict` | `409 Conflict` | **Pass** |
| **TC-02** | Submit request under limit | Request overage with 1 active account | `409 Conflict` | `409 Conflict` | **Pass** |
| **TC-03** | Submit request at limit | Request overage with 3 active accounts | `201 Created` | `201 Created` | **Pass** |
| **TC-04** | Cross-user data isolation | Customer B access Customer A's account | `403 Forbidden` | `403 Forbidden` | **Pass** |
| **TC-05** | Withdrawal below min balance | Withdraw $10 from $505 balance | `400 Bad Request` | `400 Bad Request` | **Pass** |
| **TC-06** | Close account with balance | Close account with $500.00 balance | `400 Bad Request` | `400 Bad Request` | **Pass** |
| **TC-07** | Close account with zero balance | Close account with $0.00 balance | `200 OK` | `200 OK` | **Pass** |

---

# Chapter 9: Conclusion & Future Scope

### 9.1 Conclusion
The Spring Boot RESTful API successfully implements a secure, role-based banking architecture. Key achievements include:
* **Transactional Safety:** Multi-account operations are wrapped in database transactions to prevent partial writes.
* **Controlled Account Limits:** Enforces a configurable account limit, with overages requiring administrative review.
* **Stateless Security:** Uses JWT authentication to secure endpoints and separate user roles.

### 9.2 System Limitations
* **Single Currency:** Transactions are limited to USD ($).
* **Manual Account Number Entry:** Approved requests require the administrator to manually input a unique 10-digit account number.
* **Basic Auth Features:** The application lacks support for password recovery, email validation, or multi-factor authentication.

### 9.3 Future Scope
* **Automated Account Number Generation:** Implement a service to auto-generate unique, collision-free account numbers.
* **Multi-Factor Authentication (MFA):** Integrate standard authenticator apps (TOTP) or SMS verification.
* **Multi-Currency Support:** Support international transactions and currency conversion.

---

# Chapter 10: SDG Mapping & Alignment Analysis

The project aligns with the United Nations Sustainable Development Goals (SDGs):

* **SDG 9: Industry, Innovation, and Infrastructure** (Target 9.3: Increase the access of small-scale industrial and other enterprises, in particular in developing countries, to financial services, including affordable credit, and their integration into value chains and markets).
* **SDG 8: Decent Work and Economic Growth** (Target 8.10: Strengthen the capacity of domestic financial institutions to encourage and expand access to banking, insurance, and financial services for all).

### SDG Alignment Questions

#### Question 1: How does the project address the SDG?
The project provides a secure, decoupled digital banking system template. By providing an open-source, robust foundation, it helps lower the development barrier for local micro-finance platforms, supporting digital inclusion in areas that lack access to proprietary banking software.

#### Question 2: What strategies were used?
1. **Transactional Boundaries:** Using database transactions to prevent data corruption.
2. **Stateless Security:** Implementing JWT authentication to support horizontal scaling in low-bandwidth areas.
3. **Limit Moderation:** Enforcing account limits to protect database and server resources.

#### Question 3: How is the SDG impact measured?
* **System Availability:** Tracking uptime metrics to ensure consistent access.
* **Transaction Reliability:** Monitoring failure rates and verifying that zero database anomalies occur during transaction rollbacks.
* **Audit Trails:** Ensuring every transaction is recorded with a running balance for transparency.

#### Question 4: What is the relevance of the SDG mapping to the project's domain?
Digital banking and financial inclusion are closely tied to local economic growth. Providing secure tools for users to deposit, withdraw, and transfer funds helps establish trust in digital financial systems and supports small businesses.

#### Question 5: What partnerships are required for scaling?
* **Financial Regulators:** Partnering with regional banking groups to ensure compliance with KYC (Know Your Customer) and AML (Anti-Money Laundering) requirements.
* **Cloud Infrastructure Providers:** Working with regional hosts to deploy the application on resilient servers close to local users.
* **Micro-Finance Institutions (MFIs):** Collaborating with community cooperatives and credit unions to customize the dashboard for local requirements.
