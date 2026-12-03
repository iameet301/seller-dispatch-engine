# Seller Dispatch Engine
> **Frontend Repository:** [seller-dispatch-ui](https://github.com/iameet301/seller-dispatch-ui) (React + Vite)
A Spring Boot backend engine built for Indian e-commerce sellers (Meesho & Flipkart) that turns multi-page shipping label PDFs into automated inventory deductions, an append-only audit ledger, and ready-to-pack pick-lists.

## The Problem It Solves

Small and mid-sized marketplace sellers download merged shipping label PDFs daily and manually tally SKU quantities before packing. That manual process leads to overselling, missed restocks, and accidental double-deductions when the same PDF is processed twice.

**Seller Dispatch Engine** automates the dispatch workflow end-to-end:
- **Strategy-Pattern PDF Parsing:** Auto-detects Meesho or Flipkart labels using Apache PDFBox 3.0.8 and extracts Order ID, SKU code, quantity, and courier per page.
- **Duplicate Upload Protection:** Computes a SHA-256 hash of every uploaded PDF and blocks accidental re-uploads with `409 Conflict`.
- **Transactional Stock Ledger:** Deducts stock atomically inside `@Transactional` boundaries, prevents negative balances, flags unknown or low-stock SKUs under `PARTIAL_FAILURE`, and writes immutable `StockLedger` audit rows (`RESTOCK`, `DISPATCH`, `CUSTOMER_RETURN`).
- **Multi-Tenant Isolation:** Stateless JWT authentication ensures every query is scoped by `sellerId` so sellers can never view or modify another seller's SKUs, batches, or ledger history.

## Tech Stack

- **Backend:** Java 21+, Spring Boot 4.2.0, Spring Web, Spring Data JPA (Hibernate 7)
- **Security:** Spring Security, Stateless JWT Bearer Auth, BCrypt password hashing
- **PDF Processing:** Apache PDFBox 3.0.8
- **Database:** MySQL 8.0
- **API Docs & Testing:** Springdoc OpenAPI 3 (Swagger UI), JUnit 5, Mockito

## Architecture Overview

```text
Client / Swagger UI / Angular Frontend
        │  (Bearer JWT)
        ▼
Controllers (Auth, SKU, Batch, Inventory)
        │
        ▼
Services (AuthService, SkuService, BatchDispatchService, InventoryOperationsService)
        ├──► PdfLabelExtractionService ──► LabelParser Strategy
        │                                    ├── MeeshoLabelParser
        │                                    └── FlipkartLabelParser
        ▼
Spring Data JPA Repositories ──► MySQL 8.0 (sellers, skus, upload_batches, stock_ledger)> **Frontend Repository:** [seller-dispatch-ui](https://github.com/iameet301/seller-dispatch-ui) (React + Vite)