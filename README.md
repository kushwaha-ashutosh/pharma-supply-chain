
# MedVault B2B Pharmaceutical Supply Chain

A multi-tenant B2B pharmaceutical supply chain and saga control tower built with a **React + TypeScript + Vite** SPA and **Java 21 / Spring Boot 4** microservices backed by **PostgreSQL**, **Flyway**, and **RabbitMQ**.

---

## Architecture & Port Map

| Service / Component | Port | Database / Broker | Responsibility |
|---|---|---|---|
| **API Gateway + SPA** (`api-gateway`) | `8085` | RestClient proxy to `8081`–`8084` | Serves the React + TypeScript SPA, routes `/api/**` (`medicines`, `batches`, `reservations`, `inventory`, `orders`, `pharmacies`, `shipments`, `audits`), and enforces gateway RBAC & correlation IDs |
| **Catalog & Pricing** (`catalog-pricing-service`) | `8081` | `pharma_catalog_db` | Formulary SKU listing, quotes, new SKU registration (`POST /api/medicines`), and contract pricing updates (`PATCH /api/medicines/{id}/pricing`) |
| **Inventory & Batch** (`inventory-batch-service`) | `8082` | `pharma_inventory_db`, `pharma.events.exchange` | Inbound batch GRN intake (`409` duplicate lot guard), FEFO cold-chain (`2°C–8°C`) stock reservation, batch recall/quarantine (`POST /api/batches/{batchId}/recall`), and outbox relay |
| **Order & Billing** (`order-billing-service`) | `8083` | `pharma_order_db`, `pharma.events.exchange` | Pharmacy KYC onboarding & credit underwriting (`/api/pharmacies`), credit hold/release saga transitions, purchase orders, and outbox relay |
| **Shipment & Audit** (`shipment-audit-service`) | `8084` | `pharma_shipment_db`, `pharma.events.exchange` | Cold-chain shipment scheduling and immutable audit log |
| **PostgreSQL** (`pharma-postgres`) | `5432` | Per-service databases + Flyway migrations | Domain state, `outbox_events`, and `processed_events` idempotency tables |
| **RabbitMQ** (`pharma-rabbitmq`) | `5672` / `15672` | Topic & Dead-Letter exchanges | Asynchronous event choreography and dead-letter queues |

---

## Key Domain Workflows & Guardrails

- **Role-Based Access Control (`X-User-Role`):** Supports `PHARMACY_BUYER`, `WAREHOUSE_OPS`, and `ADMIN` roles across gateway and service guards (`400` on invalid roles, `403` on unauthorized mutations).
- **Pharmacy KYC & Credit Hold/Release:** New pharmacy applications start in `PENDING_KYC`; `ADMIN` approves (`ACTIVE`) or suspends (`SUSPENDED`) accounts and adjusts credit limits. Orders place credit holds and release them on saga failure/cancellation.
- **Formulary Catalog Governance:** `ADMIN` users can register new medicines/SKUs and update base or bulk discount tier pricing in `catalog-pricing-service` (`:8081`), with immediate visibility in the buyer catalog.
- **FEFO Cold-Chain & Batch Recall Quarantine:** `WAREHOUSE_OPS` / `ADMIN` can receive supplier batches (`2°C–8°C` cold-chain or ambient) and recall/quarantine lots (`POST /api/batches/{batchId}/recall`). Recalled batches are zeroed for new allocation and skipped by `BatchReservationService` during FEFO reservation.

---

## Event Choreography & Reliability

- **Saga Flow:** `OrderPlaced` → `inventory-batch-service` reserves earliest-expiry non-recalled stock and emits `BatchReserved` or `BatchReservationFailed` → `order-billing-service` marks the order `RESERVED` (`OrderReserved`) or `CANCELLED` with credit released (`OrderCancelled`) → downstream consumers handle shipment and audit updates.
- **Transactional Outbox:** Services persist domain state and `outbox_events` (`status = "NEW"`) in the same transaction; `OutboxRelayService` publishes to `pharma.events.exchange` with message IDs and correlation headers.
- **Bounded Retries & DLQs:** Failed publish attempts increment `retry_count` up to `app.outbox.max-retries` (default `5`) before marking rows `"FAILED"`, paired with dead-letter routing via `pharma.events.dlx` (`order.batch-events.dlq` and `inventory.order-events.dlq`).
- **Idempotency:** Consumers record processed event IDs in `processed_events` to ignore duplicate deliveries safely.

---

## Running the System

### Option 1: Host Services + Docker Infrastructure (Recommended for Development)

**1. Start PostgreSQL and RabbitMQ containers:**

```powershell
docker compose up -d
```

**2. Ensure JDK 21 is active and run unit tests:**

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

mvn test
```

**3. Build the React + TypeScript SPA into `api-gateway` (when frontend code changes):**

```powershell
Push-Location frontend
npm run build
Pop-Location
```

**4. Start each microservice in its own terminal (`8081`–`8085`):**

```powershell
mvn spring-boot:run -pl catalog-pricing-service
mvn spring-boot:run -pl inventory-batch-service
mvn spring-boot:run -pl order-billing-service
mvn spring-boot:run -pl shipment-audit-service
mvn process-resources spring-boot:run -pl api-gateway
```

Open **http://localhost:8085** to use the MedVault B2B Supply Chain control tower, or **http://localhost:15672** for the RabbitMQ management UI.

### Option 2: Full Containerized Stack (`docker-compose.stack.yml`)

```powershell
# Stop host Java processes on ports 8081-8085 first if running
docker compose -f docker-compose.stack.yml up -d --build
docker compose -f docker-compose.stack.yml ps
```

To tear down the stack and clean local stack images/cache:

```powershell
docker compose -f docker-compose.stack.yml down --rmi local --remove-orphans
docker builder prune -f
```

---

## Quick Smoke Checks (PowerShell)

```powershell
# 1. Gateway health
Invoke-RestMethod -Uri "http://localhost:8085/gateway/health" | ConvertTo-Json -Depth 3

# 2. List pharmacies & catalog medicines
Invoke-RestMethod -Uri "http://localhost:8085/api/pharmacies" | ConvertTo-Json -Depth 3
Invoke-RestMethod -Uri "http://localhost:8085/api/medicines" | ConvertTo-Json -Depth 3

# 3. Place an order
$orderBody = @{
    pharmacyId = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
    medicineId = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
    quantity   = 3
    unitPrice  = 125.50
} | ConvertTo-Json

Invoke-RestMethod `
    -Uri "http://localhost:8085/api/orders" `
    -Method Post `
    -ContentType "application/json" `
    -Body $orderBody

Start-Sleep -Seconds 3

# 4. Inspect audit records
Invoke-RestMethod -Uri "http://localhost:8085/api/audits" | ConvertTo-Json -Depth 3
```
