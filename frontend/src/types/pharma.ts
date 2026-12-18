export type UserRole = 'PHARMACY_BUYER' | 'WAREHOUSE_OPS' | 'ADMIN';

export type ActiveTab = 'ordering' | 'orders' | 'inventory' | 'compliance' | 'pharmacies';

export type PharmacyKycStatus = 'PENDING_KYC' | 'ACTIVE' | 'SUSPENDED';

export interface PharmacyAccount {
  id: string;
  legalName: string;
  branchCode: string;
  drugLicenseNumber: string;
  gstin: string;
  kycStatus: PharmacyKycStatus;
  creditLimit: number;
  activeCreditHold: number;
  availableCredit: number;
}

export interface Medicine {
  id?: string;
  medicineId?: string;
  name?: string;
  title?: string;
  sku?: string;
  code?: string;
  ndcCode?: string;
  dosageForm?: string;
  unitPrice?: number;
  price?: number;
  baseUnitPrice?: number;
  bulkDiscountThreshold?: number;
  bulkUnitPrice?: number;
  coldChainRequired?: boolean;
  minTempCelsius?: number | null;
  maxTempCelsius?: number | null;
}

export interface PurchaseOrder {
  id?: string;
  orderId?: string;
  orderNumber?: string;
  pharmacyId?: string;
  medicineId?: string;
  quantity?: number;
  unitPrice?: number;
  totalAmount?: number;
  totalPrice?: number;
  amount?: number;
  status?: string;
  state?: string;
  failureReason?: string;
  createdAt?: string;
}

export interface InventoryBatch {
  id?: string;
  medicineId?: string;
  batchNumber?: string;
  lotNumber?: string;
  availableQuantity?: number;
  quantity?: number;
  reservedQuantity?: number;
  coldChainRequired?: boolean;
  coldChain?: boolean;
  expiryDate?: string;
  recalled?: boolean;
  recallReason?: string | null;
  recalledAt?: string | null;
}

export interface AuditRecord {
  id?: string;
  eventType?: string;
  action?: string;
  type?: string;
  correlationId?: string;
  createdAt?: string;
  [key: string]: unknown;
}

export interface ShipmentRecord {
  id?: string;
  shipmentId?: string;
  orderId?: string;
  status?: string;
  state?: string;
  trackingNumber?: string;
  [key: string]: unknown;
}

export interface GatewayHealth {
  status?: string;
  port?: number | string;
}

export interface DevLogEntry {
  endpoint: string;
  payload: unknown;
}