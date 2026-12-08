# Seller Dispatch Engine

A multi-tenant warehouse inventory and shipping-label dispatch backend built with **Java 21, Spring Boot 4.2.0, MySQL 8.0, and Apache PDFBox 3.0.8**. Built for Indian e-commerce sellers (Meesho & Flipkart) to eliminate manual stock tracking, prevent race-condition overselling, and streamline thermal label printing.

**Frontend Repository:** [seller-dispatch-ui](https://github.com/iameet301/seller-dispatch-ui)

---

## Key Engineering Highlights

- **Marketplace PDF Parsing Engine (Strategy Pattern):** Automatically detects and extracts Order ID, SKU code, quantity, and courier from multi-page **Meesho** and **Flipkart** shipping label PDFs using Apache PDFBox 3.0.8.
- **Concurrency-Safe Inventory Deductions:** Combines **Pessimistic Row Locking** (`@Lock(LockModeType.PESSIMISTIC_WRITE)` / `SELECT ... FOR UPDATE`), **Optimistic Locking** (`@Version`), and **canonical SKU-sorted locking order** to prevent lost updates and InnoDB deadlocks under concurrent warehouse load. Verified with a 10-thread `CountDownLatch` integration stress test.
- **Idempotent Upload Guard (SHA-256):** Hashes every uploaded PDF payload before processing to block accidental duplicate batch re-uploads and double stock deductions.
- **4×6 Thermal Label Cropper & SKU-Sorted Export:** Crops A4 marketplace PDFs to thermal label dimensions (`432 pt` / 6-inch height), reorders pages alphabetically by SKU code for batch packing, and streams the resulting PDF directly from `GET /api/batches/{id}/thermal-labels`.
- **Immutable Stock Ledger & Pick-Lists:** Every dispatch deduction, manual restock, and customer return writes an auditable ledger row with running `balance_after` snapshots, alongside aggregated per-batch warehouse pick-lists.
- **SQL-Aggregated Analytics:** Powers a 7-day daily dispatch trend (`GROUP BY` native aggregation with zero-fill gaps) and marketplace split breakdown.
- **Multi-Tenant JWT Security:** Stateless Spring Security + JJWT (`0.13.0`) authentication with BCrypt password hashing and strict `seller_id` query scoping so sellers can never access another store's SKUs, batches, or ledger history.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Framework** | Java 21, Spring Boot 4.2.0, Spring Web, Spring Validation |
| **Database & ORM** | MySQL 8.0, Spring Data JPA, Hibernate ORM |
| **Security** | Spring Security, JJWT 0.13.0, BCrypt |
| **PDF Processing** | Apache PDFBox 3.0.8 |
| **API Docs & Testing** | SpringDoc OpenAPI (Swagger UI), JUnit 5, Mockito |
| **Frontend Client** | React, Vite, Axios, Recharts (`seller-dispatch-ui`) |

---

## Architecture & Data Flow

```text
[React Dashboard]
       │  JWT Bearer Token
       ▼
[Spring Security Filter] ──► SellerPrincipal (Strict seller_id Isolation)
       │
       ▼
[REST Controllers] (/api/auth, /api/skus, /api/batches, /api/inventory)
       │
       ├──► PdfLabelExtractionService (Strategy: Meesho / Flipkart Parsers)
       ├──► BatchDispatchService (SHA-256 Hash → Sorted Pessimistic Row Locks → StockLedger)
       ├──► ThermalLabelExportService (PDFBox Crop to 6" Thermal Zone + SKU Page Sort)
       └──► InventoryOperationsService (Restock, Returns, Pick-Lists, 7-Day SQL Analytics)
       │
       ▼
[MySQL 8.0] (sellers, skus, upload_batches [LONGBLOB], stock_ledger)
```

---

## Live Demo

https://github.com/user-attachments/assets/8abf6c01-3869-4427-b794-512edbf3b2cb

---

## Screenshots

<table>
  <tr>
    <th width="50%">Dashboard &amp; 7-Day Analytics</th>
    <th width="50%">Batch Upload &amp; 4×6 Thermal Export</th>
  </tr>
  <tr>
    <td><img src="https://github.com/user-attachments/assets/571e931a-a848-4646-9647-1a7e997ec88f" alt="Dashboard and 7-Day Analytics" width="100%" /></td>
    <td><img src="https://github.com/user-attachments/assets/64aacf6e-a7b8-4263-bac9-eb7a85000272" alt="Batch Upload and 4x6 Thermal Export" width="100%" /></td>
  </tr>
  <tr>
    <th>Inventory / Pick-List View</th>
    <th>OpenAPI Swagger UI</th>
  </tr>
  <tr>
    <td><img src="https://github.com/user-attachments/assets/51be8b7b-a522-4ec9-a796-a6ac5a903092" alt="Inventory and Pick-List View" width="100%" /></td>
    <td><img src="https://github.com/user-attachments/assets/dd3aea02-a264-4a2c-a4c7-22cab39096d8" alt="OpenAPI Swagger UI" width="100%" /></td>
  </tr>
</table>

---

## Core API Endpoints

| Method | Endpoint | Auth | Description |
| :--- | :--- | :---: | :--- |
| `POST` | `/api/auth/register` | Public | Register a new seller store and return JWT |
| `POST` | `/api/auth/login` | Public | Authenticate seller and return JWT |
| `GET` / `POST` | `/api/skus` | JWT | List or create seller inventory SKUs |
| `POST` | `/api/inventory/restock` | JWT | Credit SKU stock and log entry in `stock_ledger` |
| `POST` | `/api/inventory/return` | JWT | Record customer return credit in `stock_ledger` |
| `GET` | `/api/inventory/analytics` | JWT | KPI totals, marketplace split, and 7-day dispatch trend |
| `POST` | `/api/batches/upload` | JWT | Parse label PDF, block SHA-256 duplicates, deduct stock atomically |
| `GET` | `/api/batches/{id}/pick-list` | JWT | Aggregated SKU quantities to pack for a batch |
| `GET` | `/api/batches/{id}/thermal-labels` | JWT | Stream cropped 4×6, SKU-sorted thermal label PDF |

Interactive Swagger UI is available at `http://localhost:8080/swagger-ui.html` when running locally, and exported API specifications are included under `/docs`.

---

## Local Setup & Running Tests

### Prerequisites
- Java 21+
- MySQL 8.0+
- Maven Wrapper (`mvnw` / `mvnw.cmd`)

### 1. Clone & Configure Database
Update `src/main/resources/application.properties` (or `application-local.properties`) with your MySQL credentials and port:

```properties
spring.datasource.url=jdbc:mysql://localhost:3307/seller_dispatch?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
spring.datasource.username=root
spring.datasource.password=YOUR_MYSQL_PASSWORD
```

### 2. Run the Full Test Suite (14 Integration Tests: Concurrency, Isolation & SHA-256 Guard)
```bash
git clone [https://github.com/iameet301/seller-dispatch-engine.git](https://github.com/iameet301/seller-dispatch-engine.git)
cd seller-dispatch-engine
./mvnw test
```

### 3. Start the Backend Server
```bash
./mvnw spring-boot:run
```

Backend runs on `http://localhost:8080`.