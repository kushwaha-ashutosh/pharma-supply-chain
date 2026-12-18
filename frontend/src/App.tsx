import { OrgRegistryPanel } from './components/OrgRegistryPanel';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { apiRequest, extractList } from './api/client';
import { SagaStepper, StatusBadge } from './components/SagaStepper';
import { FeatureRolloutPanel } from './components/FeatureRolloutPanel';
import type {
  ActiveTab,
  AuditRecord,
  DevLogEntry,
  GatewayHealth,
  InventoryBatch,
  Medicine,
  PharmacyAccount,
  PharmacyKycStatus,
  PurchaseOrder,
  ShipmentRecord,
  UserRole,
} from './types/pharma';

const DEFAULT_PHARMACY_ID = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa';
const DEFAULT_MEDICINE_ID = 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb';

interface PricingDraft {
  baseUnitPrice: string;
  bulkDiscountThreshold: string;
  bulkUnitPrice: string;
}

function getMedicinePrice(m: Medicine): number | undefined {
  const raw = m.baseUnitPrice ?? m.unitPrice ?? m.price;
  return typeof raw === 'number' ? raw : undefined;
}

export function App() {
  const [role, setRole] = useState<UserRole>('PHARMACY_BUYER');
  const [activeTab, setActiveTab] = useState<ActiveTab>('ordering');

  const [gatewayStatus, setGatewayStatus] = useState<'checking' | 'up' | 'down'>('checking');
  const [gatewayPort, setGatewayPort] = useState<string>('8085');
  const [lastCorrelationId, setLastCorrelationId] = useState<string>('—');

  const [autoPoll, setAutoPoll] = useState(false);
  const [devOpen, setDevOpen] = useState(false);
  const [devLog, setDevLog] = useState<DevLogEntry>({
    endpoint: '—',
    payload: 'Interact with any tab or form to inspect raw API responses and correlation IDs.',
  });

  // Pharmacy KYC & Credit state
  const [pharmacies, setPharmacies] = useState<PharmacyAccount[]>([]);
  const [pharmaciesError, setPharmaciesError] = useState<string | null>(null);
  const [onboardName, setOnboardName] = useState('');
  const [onboardBranch, setOnboardBranch] = useState('');
  const [onboardLicense, setOnboardLicense] = useState('');
  const [onboardGstin, setOnboardGstin] = useState('');
  const [onboardCredit, setOnboardCredit] = useState(25000);
  const [kycFeedback, setKycFeedback] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);
  const [submittingOnboard, setSubmittingOnboard] = useState(false);
  const [creditDrafts, setCreditDrafts] = useState<Record<string, string>>({});

  // Catalog & Order state
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [catalogError, setCatalogError] = useState<string | null>(null);
  const [pricingDrafts, setPricingDrafts] = useState<Record<string, PricingDraft>>({});
  const [savingPricingId, setSavingPricingId] = useState<string | null>(null);
  const [pharmacyId, setPharmacyId] = useState(DEFAULT_PHARMACY_ID);
  const [selectedMedicineId, setSelectedMedicineId] = useState(DEFAULT_MEDICINE_ID);
  const [quantity, setQuantity] = useState(3);
  const [unitPrice, setUnitPrice] = useState(125.5);
  const [orderFeedback, setOrderFeedback] = useState<{ kind: 'info' | 'ok' | 'err'; text: string } | null>(null);
  const [submittingOrder, setSubmittingOrder] = useState(false);

  // Catalog governance form state (ADMIN)
  const [newSku, setNewSku] = useState('');
  const [newMedName, setNewMedName] = useState('');
  const [newDosageForm, setNewDosageForm] = useState('INJECTION_VIAL');
  const [newColdChain, setNewColdChain] = useState(true);
  const [newBasePrice, setNewBasePrice] = useState(240);
  const [newBulkThreshold, setNewBulkThreshold] = useState(50);
  const [newBulkPrice, setNewBulkPrice] = useState(195);
  const [catalogFeedback, setCatalogFeedback] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);
  const [submittingCatalog, setSubmittingCatalog] = useState(false);

  // Orders state
  const [orders, setOrders] = useState<PurchaseOrder[]>([]);
  const [ordersError, setOrdersError] = useState<string | null>(null);

  // Inventory & Batches state
  const [batches, setBatches] = useState<InventoryBatch[]>([]);
  const [batchesError, setBatchesError] = useState<string | null>(null);
  const [batchMedicineId, setBatchMedicineId] = useState(DEFAULT_MEDICINE_ID);
  const [batchNumber, setBatchNumber] = useState('BATCH-2027-02');
  const [batchQty, setBatchQty] = useState(200);
  const [batchExpiry, setBatchExpiry] = useState('2027-12-31');
  const [batchColdChain, setBatchColdChain] = useState(true);
  const [recallReason, setRecallReason] = useState('Cold-chain excursion / QC hold');
  const [batchFeedback, setBatchFeedback] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);
  const [submittingBatch, setSubmittingBatch] = useState(false);

  // Audits & Shipments state
  const [audits, setAudits] = useState<AuditRecord[]>([]);
  const [auditsError, setAuditsError] = useState<string | null>(null);
  const [shipments, setShipments] = useState<ShipmentRecord[]>([]);
  const [shipmentsError, setShipmentsError] = useState<string | null>(null);
  const [auditFilter, setAuditFilter] = useState('');
  const [shipmentFilter, setShipmentFilter] = useState('');

  const apiCtx = useMemo(
    () => ({
      role,
      onCorrelationId: (id: string) => setLastCorrelationId(`${id.slice(0, 13)}…`),
      onInspect: (endpoint: string, payload: unknown) => setDevLog({ endpoint, payload }),
    }),
    [role]
  );

  const checkHealth = useCallback(async () => {
    try {
      const health = await apiRequest<GatewayHealth>('/gateway/health', apiCtx);
      setGatewayStatus('up');
      setGatewayPort(String(health?.port ?? '8085'));
    } catch {
      setGatewayStatus('down');
    }
  }, [apiCtx]);

  const loadPharmacies = useCallback(async () => {
    try {
      setPharmaciesError(null);
      const data = await apiRequest<unknown>('/api/pharmacies', apiCtx);
      const list = extractList<PharmacyAccount>(data);
      setPharmacies(list);
      setCreditDrafts((prev) => {
        const next = { ...prev };
        for (const p of list) {
          if (next[p.id] === undefined) {
            next[p.id] = String(p.creditLimit ?? 0);
          }
        }
        return next;
      });
    } catch (err) {
      setPharmaciesError(err instanceof Error ? err.message : String(err));
    }
  }, [apiCtx]);

  const loadMedicines = useCallback(async () => {
    try {
      setCatalogError(null);
      const data = await apiRequest<unknown>('/api/medicines', apiCtx);
      const list = extractList<Medicine>(data);
      setMedicines(list);
      setPricingDrafts((prev) => {
        const next = { ...prev };
        for (const m of list) {
          const id = String(m.id ?? m.medicineId ?? '');
          if (!id) continue;
          const baseVal = getMedicinePrice(m) ?? 100;
          const threshVal = typeof m.bulkDiscountThreshold === 'number' ? m.bulkDiscountThreshold : 50;
          const bulkVal = typeof m.bulkUnitPrice === 'number' ? m.bulkUnitPrice : baseVal;
          if (!next[id]) {
            next[id] = {
              baseUnitPrice: String(baseVal),
              bulkDiscountThreshold: String(threshVal),
              bulkUnitPrice: String(bulkVal),
            };
          }
        }
        return next;
      });
      if (list.length > 0) {
        const firstId = String(list[0].id ?? list[0].medicineId ?? DEFAULT_MEDICINE_ID);
        setSelectedMedicineId((prev) => {
          const exists = list.some((m) => String(m.id ?? m.medicineId ?? '') === prev);
          const chosen = exists ? prev : firstId;
          const match = list.find((m) => String(m.id ?? m.medicineId ?? '') === chosen);
          if (match) {
            const p = getMedicinePrice(match);
            if (typeof p === 'number') setUnitPrice(p);
            setBatchMedicineId(chosen);
          }
          return chosen;
        });
      }
    } catch (err) {
      setCatalogError(err instanceof Error ? err.message : String(err));
    }
  }, [apiCtx]);

  const loadOrders = useCallback(async () => {
    try {
      setOrdersError(null);
      const data = await apiRequest<unknown>('/api/orders', apiCtx);
      setOrders(extractList<PurchaseOrder>(data));
    } catch (err) {
      setOrdersError(err instanceof Error ? err.message : String(err));
    }
  }, [apiCtx]);

  const loadBatches = useCallback(async () => {
    try {
      setBatchesError(null);
      const data = await apiRequest<unknown>('/api/batches', apiCtx);
      setBatches(extractList<InventoryBatch>(data));
    } catch (err) {
      setBatchesError(err instanceof Error ? err.message : String(err));
    }
  }, [apiCtx]);

  const loadAuditsAndShipments = useCallback(async () => {
    try {
      setAuditsError(null);
      const aData = await apiRequest<unknown>('/api/audits', apiCtx);
      setAudits(extractList<AuditRecord>(aData));
    } catch (err) {
      setAuditsError(err instanceof Error ? err.message : String(err));
    }

    try {
      setShipmentsError(null);
      const sData = await apiRequest<unknown>('/api/shipments', apiCtx);
      setShipments(extractList<ShipmentRecord>(sData));
    } catch (err) {
      setShipmentsError(err instanceof Error ? err.message : String(err));
    }
  }, [apiCtx]);

  const refreshAll = useCallback(() => {
    void checkHealth();
    void loadPharmacies();
    void loadMedicines();
    void loadOrders();
    void loadBatches();
    void loadAuditsAndShipments();
  }, [checkHealth, loadPharmacies, loadMedicines, loadOrders, loadBatches, loadAuditsAndShipments]);

  useEffect(() => {
    refreshAll();
  }, [refreshAll]);

  useEffect(() => {
    if (!autoPoll) return;
    const timer = window.setInterval(() => {
      void loadOrders();
      void loadPharmacies();
      void loadAuditsAndShipments();
    }, 3000);
    return () => window.clearInterval(timer);
  }, [autoPoll, loadOrders, loadPharmacies, loadAuditsAndShipments]);

  function handleRoleSwitch(nextRole: UserRole) {
    setRole(nextRole);
    if (nextRole === 'WAREHOUSE_OPS') {
      setActiveTab('inventory');
    } else if (nextRole === 'ADMIN') {
      setActiveTab('pharmacies');
    } else {
      setActiveTab('ordering');
    }
  }

  function handleMedicineSelect(id: string) {
    setSelectedMedicineId(id);
    setBatchMedicineId(id);
    const found = medicines.find((m) => String(m.id ?? m.medicineId ?? '') === id);
    if (found) {
      const price = getMedicinePrice(found);
      if (typeof price === 'number') {
        setUnitPrice(price);
      }
    }
  }

  function updatePricingDraftField(id: string, field: keyof PricingDraft, value: string) {
    setPricingDrafts((prev) => {
      const existing = prev[id] ?? {
        baseUnitPrice: '100',
        bulkDiscountThreshold: '50',
        bulkUnitPrice: '85',
      };
      return {
        ...prev,
        [id]: {
          ...existing,
          [field]: value,
        },
      };
    });
  }

  async function handleSaveInlinePricing(med: Medicine) {
    const id = String(med.id ?? med.medicineId ?? '');
    if (!id) return;
    const draft = pricingDrafts[id];
    const nextBase = Number(draft?.baseUnitPrice ?? getMedicinePrice(med) ?? 0);
    const nextThreshold = Number(draft?.bulkDiscountThreshold ?? med.bulkDiscountThreshold ?? 50);
    const nextBulk = Number(draft?.bulkUnitPrice ?? med.bulkUnitPrice ?? nextBase);

    if (Number.isNaN(nextBase) || nextBase <= 0 || Number.isNaN(nextBulk) || nextBulk <= 0) {
      setCatalogFeedback({ kind: 'err', text: 'Base and bulk unit prices must be greater than zero.' });
      return;
    }
    if (Number.isNaN(nextThreshold) || nextThreshold < 1) {
      setCatalogFeedback({ kind: 'err', text: 'Bulk discount threshold must be at least 1.' });
      return;
    }

    setSavingPricingId(id);
    setCatalogFeedback(null);
    try {
      const updated = await apiRequest<Medicine>(`/api/medicines/${id}/pricing`, apiCtx, {
        method: 'PATCH',
        body: JSON.stringify({
          baseUnitPrice: nextBase,
          bulkDiscountThreshold: Math.floor(nextThreshold),
          bulkUnitPrice: nextBulk,
        }),
      });
      setMedicines((prev) =>
        prev.map((item) => (String(item.id ?? item.medicineId ?? '') === id ? { ...item, ...updated } : item))
      );
      setPricingDrafts((prev) => ({
        ...prev,
        [id]: {
          baseUnitPrice: String(updated.baseUnitPrice ?? nextBase),
          bulkDiscountThreshold: String(updated.bulkDiscountThreshold ?? Math.floor(nextThreshold)),
          bulkUnitPrice: String(updated.bulkUnitPrice ?? nextBulk),
        },
      }));
      if (selectedMedicineId === id && typeof updated.baseUnitPrice === 'number') {
        setUnitPrice(updated.baseUnitPrice);
      }
      setCatalogFeedback({
        kind: 'ok',
        text: `Updated contract pricing for ${med.name ?? med.sku ?? id.slice(0, 8)} (${nextBase} base / ${nextBulk} @ ${Math.floor(nextThreshold)}+).`,
      });
    } catch (err) {
      setCatalogFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : String(err),
      });
    } finally {
      setSavingPricingId(null);
    }
  }

  async function handleCreateMedicine(e: FormEvent) {
    e.preventDefault();
    setSubmittingCatalog(true);
    setCatalogFeedback(null);
    try {
      const created = await apiRequest<Medicine>('/api/medicines', apiCtx, {
        method: 'POST',
        body: JSON.stringify({
          sku: newSku.trim(),
          name: newMedName.trim(),
          dosageForm: newDosageForm.trim() || 'INJECTION_VIAL',
          coldChainRequired: newColdChain,
          minTempCelsius: newColdChain ? 2.0 : null,
          maxTempCelsius: newColdChain ? 8.0 : null,
          baseUnitPrice: newBasePrice,
          bulkDiscountThreshold: newBulkThreshold,
          bulkUnitPrice: newBulkPrice,
        }),
      });
      setCatalogFeedback({
        kind: 'ok',
        text: `Added ${created.name ?? newMedName.trim()} (${created.sku ?? newSku.trim()}) to formulary.`,
      });
      setNewSku('');
      setNewMedName('');
      void loadMedicines();
    } catch (err) {
      setCatalogFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : String(err),
      });
    } finally {
      setSubmittingCatalog(false);
    }
  }

  async function handleOnboardPharmacy(e: FormEvent) {
    e.preventDefault();
    setSubmittingOnboard(true);
    setKycFeedback(null);
    try {
      const created = await apiRequest<PharmacyAccount>('/api/pharmacies', apiCtx, {
        method: 'POST',
        body: JSON.stringify({
          legalName: onboardName.trim(),
          branchCode: onboardBranch.trim(),
          drugLicenseNumber: onboardLicense.trim(),
          gstin: onboardGstin.trim(),
          creditLimit: onboardCredit,
        }),
      });
      setKycFeedback({
        kind: 'ok',
        text: `Onboarded ${created.legalName} (${created.branchCode}) in PENDING_KYC status.`,
      });
      setOnboardName('');
      setOnboardBranch('');
      setOnboardLicense('');
      setOnboardGstin('');
      void loadPharmacies();
    } catch (err) {
      setKycFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : String(err),
      });
    } finally {
      setSubmittingOnboard(false);
    }
  }

  async function handleUpdateKyc(id: string, kycStatus: PharmacyKycStatus) {
    setKycFeedback(null);
    try {
      await apiRequest<PharmacyAccount>(`/api/pharmacies/${id}/kyc`, apiCtx, {
        method: 'PATCH',
        body: JSON.stringify({ kycStatus }),
      });
      setKycFeedback({ kind: 'ok', text: `Updated pharmacy KYC status to ${kycStatus}.` });
      void loadPharmacies();
    } catch (err) {
      setKycFeedback({ kind: 'err', text: err instanceof Error ? err.message : String(err) });
    }
  }

  async function handleUpdateCredit(id: string) {
    setKycFeedback(null);
    const parsed = Number(creditDrafts[id] ?? 0);
    if (Number.isNaN(parsed) || parsed < 0) {
      setKycFeedback({ kind: 'err', text: 'Credit limit must be a non-negative number.' });
      return;
    }
    try {
      await apiRequest<PharmacyAccount>(`/api/pharmacies/${id}/credit`, apiCtx, {
        method: 'PATCH',
        body: JSON.stringify({ creditLimit: parsed }),
      });
      setKycFeedback({ kind: 'ok', text: `Updated credit limit to ${parsed.toFixed(2)}.` });
      void loadPharmacies();
    } catch (err) {
      setKycFeedback({ kind: 'err', text: err instanceof Error ? err.message : String(err) });
    }
  }

  async function handlePlaceOrder(e: FormEvent, simulateShortage: boolean) {
    e.preventDefault();
    setSubmittingOrder(true);
    setOrderFeedback({
      kind: 'info',
      text: simulateShortage
        ? 'Submitting oversized quantity (999,999) to test saga compensation & credit release...'
        : 'Submitting order, placing credit hold, and initiating reservation saga...',
    });

    try {
      const created = await apiRequest<PurchaseOrder>('/api/orders', apiCtx, {
        method: 'POST',
        body: JSON.stringify({
          pharmacyId: pharmacyId.trim(),
          medicineId: selectedMedicineId.trim() || DEFAULT_MEDICINE_ID,
          quantity: simulateShortage ? 999999 : quantity,
          unitPrice,
        }),
      });
      const ref = created?.orderNumber ?? created?.id ?? created?.orderId ?? 'created';
      setOrderFeedback({
        kind: 'ok',
        text: `Order ${ref} accepted. Saga events are propagating asynchronously — check Orders & Saga Tracker.`,
      });
      window.setTimeout(() => {
        void loadOrders();
        void loadPharmacies();
        void loadAuditsAndShipments();
      }, 1200);
    } catch (err) {
      setOrderFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : String(err),
      });
    } finally {
      setSubmittingOrder(false);
    }
  }

  async function handleReceiveBatch(e: FormEvent) {
    e.preventDefault();
    setSubmittingBatch(true);
    setBatchFeedback(null);

    try {
      await apiRequest('/api/batches', apiCtx, {
        method: 'POST',
        body: JSON.stringify({
          medicineId: batchMedicineId.trim(),
          batchNumber: batchNumber.trim(),
          availableQuantity: batchQty,
          reservedQuantity: 0,
          coldChainRequired: batchColdChain,
          expiryDate: batchExpiry,
        }),
      });
      setBatchFeedback({
        kind: 'ok',
        text: `Batch ${batchNumber.trim()} added via /api/batches (201 Created).`,
      });
      void loadBatches();
    } catch (err) {
      setBatchFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : String(err),
      });
    } finally {
      setSubmittingBatch(false);
    }
  }

  async function handleRecallBatch(batch: InventoryBatch, idx: number) {
    const id = batch.id;
    if (!id) return;
    const lot = batch.batchNumber ?? batch.lotNumber ?? String(idx);
    setBatchFeedback(null);
    try {
      await apiRequest(`/api/batches/${id}/recall`, apiCtx, {
        method: 'POST',
        body: JSON.stringify({ reason: recallReason.trim() || 'Batch recalled & quarantined' }),
      });
      setBatchFeedback({
        kind: 'ok',
        text: `Batch ${lot} recalled and quarantined — allocatable quantity set to 0.`,
      });
      void loadBatches();
    } catch (err) {
      setBatchFeedback({
        kind: 'err',
        text: err instanceof Error ? err.message : String(err),
      });
    }
  }

  const activePharmacy = useMemo(
    () => pharmacies.find((p) => p.id.toLowerCase() === pharmacyId.trim().toLowerCase()),
    [pharmacies, pharmacyId]
  );

  const cancelledCount = orders.filter((o) =>
    String(o.status ?? o.state ?? '')
      .toUpperCase()
      .includes('CANCEL')
  ).length;

  const filteredAudits = useMemo(() => {
    const q = auditFilter.trim().toLowerCase();
    if (!q) return audits;
    return audits.filter((item) => JSON.stringify(item).toLowerCase().includes(q));
  }, [audits, auditFilter]);

  const filteredShipments = useMemo(() => {
    const q = shipmentFilter.trim().toLowerCase();
    if (!q) return shipments;
    return shipments.filter((sh) => JSON.stringify(sh).toLowerCase().includes(q));
  }, [shipments, shipmentFilter]);

  const canMutateBatch = role === 'WAREHOUSE_OPS' || role === 'ADMIN';

  const roleDescription =
    role === 'WAREHOUSE_OPS'
      ? 'WAREHOUSE_OPS (Batch Intake, Recall & Cold-Chain Ops)'
      : role === 'ADMIN'
        ? 'ADMIN (KYC, Credit, Catalog & Governance)'
        : 'PHARMACY_BUYER (Ordering & Saga Tracking)';

  return (
    <>
      <header className="topbar">
        <div className="brand">
          <div className="brand-mark">Rx</div>
          <div>
            <h1>MedVault B2B Supply Chain</h1>
            <small>Multi-Tenant Pharmacy Ordering, FEFO Cold-Chain &amp; Saga Control Tower</small>
          </div>
        </div>

        <div className="topbar-controls">
          <div className="seg-group" role="group" aria-label="Role view">
            <button
              type="button"
              className={`seg-btn ${role === 'PHARMACY_BUYER' ? 'active' : ''}`}
              onClick={() => handleRoleSwitch('PHARMACY_BUYER')}
            >
              Pharmacy Buyer
            </button>
            <button
              type="button"
              className={`seg-btn ${role === 'WAREHOUSE_OPS' ? 'active' : ''}`}
              onClick={() => handleRoleSwitch('WAREHOUSE_OPS')}
            >
              Warehouse &amp; Ops
            </button>
            <button
              type="button"
              className={`seg-btn ${role === 'ADMIN' ? 'active' : ''}`}
              onClick={() => handleRoleSwitch('ADMIN')}
            >
              Admin
            </button>
          </div>

          <span className="pill">
            <span className={`dot ${gatewayStatus === 'up' ? 'ok' : gatewayStatus === 'down' ? 'err' : ''}`} />
            {gatewayStatus === 'up'
              ? `Gateway UP (:${gatewayPort})`
              : gatewayStatus === 'down'
                ? 'Gateway Offline'
                : 'Gateway :8085'}
          </span>

          <label className="pill pill-check">
            <input type="checkbox" checked={autoPoll} onChange={(e) => setAutoPoll(e.target.checked)} />
            Live Sync (3s)
          </label>

          <label className="pill pill-check">
            <input type="checkbox" checked={devOpen} onChange={(e) => setDevOpen(e.target.checked)} />
            Dev Inspector
          </label>

          <button type="button" className="btn btn-secondary" onClick={refreshAll}>
            Sync Now
          </button>
          <a className="pill" href="http://localhost:15672" target="_blank" rel="noreferrer">
            RabbitMQ
          </a>
        </div>
      </header>

      <main className="container">
        <div className="arch-strip">
          <div className="arch-tags">
            <span className="arch-tag">React + TypeScript SPA</span>
            <span className="arch-tag">Gateway + Service RBAC (400 / 403)</span>
            <span className="arch-tag">KYC &amp; Credit Hold / Release</span>
            <span className="arch-tag">FEFO, Recall Guard &amp; Cold-Chain</span>
            <span className="arch-tag">Outbox / RabbitMQ Saga</span>
          </div>
          <span className="muted">
            Active Role: <strong>{roleDescription}</strong>
          </span>
        </div>

        <section className="kpi-row">
          <div className="kpi">
            <div className="label">Active Pharmacy Account</div>
            <div className="value value-sm">
              {activePharmacy ? `${activePharmacy.legalName} — ${activePharmacy.branchCode}` : 'Apex Care Pharmacy — BLR-01'}
            </div>
            <div className="sub mono">
              {activePharmacy
                ? `${activePharmacy.kycStatus} · Avail Credit: ${Number(activePharmacy.availableCredit).toFixed(2)}`
                : pharmacyId.trim() || '—'}
            </div>
          </div>
          <div className="kpi">
            <div className="label">Onboarded Pharmacies</div>
            <div className="value">{pharmacies.length}</div>
            <div className="sub">KYC &amp; Credit Managed in :8083</div>
          </div>
          <div className="kpi">
            <div className="label">Purchase Orders</div>
            <div className="value">{orders.length}</div>
            <div className="sub">
              {orders.length - cancelledCount} active/reserved · {cancelledCount} cancelled
            </div>
          </div>
          <div className="kpi">
            <div className="label">Audit &amp; Shipment Trail</div>
            <div className="value">{audits.length}</div>
            <div className="sub mono">Last Correlation: {lastCorrelationId}</div>
          </div>
        </section>

        <nav className="tabs">
          <button
            type="button"
            className={`tab-btn ${activeTab === 'ordering' ? 'active' : ''}`}
            onClick={() => setActiveTab('ordering')}
          >
            Catalog &amp; Place Order
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'orders' ? 'active' : ''}`}
            onClick={() => setActiveTab('orders')}
          >
            Orders &amp; Saga Tracker
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'inventory' ? 'active' : ''}`}
            onClick={() => setActiveTab('inventory')}
          >
            FEFO Batches &amp; Restock
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'pharmacies' ? 'active' : ''}`}
            onClick={() => setActiveTab('pharmacies')}
          >
            Pharmacy KYC &amp; Credit
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'compliance' ? 'active' : ''}`}
            onClick={() => setActiveTab('compliance')}
          >
            Shipments &amp; Audit Log
          </button>
        </nav>

        {activeTab === 'ordering' && (
          <section className="grid-2">
            <div className="card">
              <div className="card-head">
                <h2>Create Purchase Order</h2>
                <span className="badge b-cold">FEFO Cold-Chain Ready</span>
              </div>

              <form onSubmit={(e) => void handlePlaceOrder(e, false)}>
                <label htmlFor="pharmacySelect">Select Onboarded Pharmacy</label>
                <select
                  id="pharmacySelect"
                  value={pharmacyId}
                  onChange={(e) => setPharmacyId(e.target.value)}
                >
                  {pharmacies.length === 0 ? (
                    <option value={DEFAULT_PHARMACY_ID}>Apex Care Pharmacy (BLR-01)</option>
                  ) : (
                    pharmacies.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.legalName} ({p.branchCode}) — {p.kycStatus} — Avail: {Number(p.availableCredit).toFixed(2)}
                      </option>
                    ))
                  )}
                </select>

                <label htmlFor="pharmacyInput">Pharmacy Branch UUID</label>
                <input
                  id="pharmacyInput"
                  type="text"
                  value={pharmacyId}
                  onChange={(e) => setPharmacyId(e.target.value)}
                  required
                />

                <label htmlFor="medicineSelect">Select Medicine from Catalog</label>
                <select
                  id="medicineSelect"
                  value={selectedMedicineId}
                  onChange={(e) => handleMedicineSelect(e.target.value)}
                >
                  {medicines.length === 0 ? (
                    <option value={DEFAULT_MEDICINE_ID}>
                      Standard Cold-Chain Medicine ({DEFAULT_MEDICINE_ID})
                    </option>
                  ) : (
                    medicines.map((m) => {
                      const id = String(m.id ?? m.medicineId ?? '');
                      const name = m.name ?? m.title ?? id;
                      const price = getMedicinePrice(m);
                      return (
                        <option key={id} value={id}>
                          {name}
                          {price !== undefined ? ` — ${price}` : ''}
                        </option>
                      );
                    })
                  )}
                </select>

                <div className="row-2">
                  <div>
                    <label htmlFor="qtyInput">Order Quantity (Units)</label>
                    <input
                      id="qtyInput"
                      type="number"
                      min={1}
                      value={quantity}
                      onChange={(e) => setQuantity(Math.max(1, Number(e.target.value) || 1))}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="priceInput">Unit Contract Price (INR/USD)</label>
                    <input
                      id="priceInput"
                      type="number"
                      step="0.01"
                      min="0.01"
                      value={unitPrice}
                      onChange={(e) => setUnitPrice(Number(e.target.value) || 0)}
                      required
                    />
                  </div>
                </div>

                <div className="notice quote-box">
                  <span>Estimated Credit Hold Amount:</span>
                  <strong style={{ fontSize: '1.05rem' }}>{(quantity * unitPrice).toFixed(2)}</strong>
                </div>

                {activePharmacy && (
                  <div className="notice">
                    KYC: <strong>{activePharmacy.kycStatus}</strong> · License:{' '}
                    <span className="mono">{activePharmacy.drugLicenseNumber}</span> · Available Credit:{' '}
                    <strong>{Number(activePharmacy.availableCredit).toFixed(2)}</strong> /{' '}
                    {Number(activePharmacy.creditLimit).toFixed(2)}
                  </div>
                )}

                <div className="btn-row">
                  <button type="submit" className="btn btn-primary" disabled={submittingOrder}>
                    Place Order
                  </button>
                  <button
                    type="button"
                    className="btn btn-warn"
                    disabled={submittingOrder}
                    onClick={(e) => void handlePlaceOrder(e, true)}
                  >
                    Simulate Stock Shortage (999,999)
                  </button>
                </div>
              </form>

              {orderFeedback && (
                <div className={`notice ${orderFeedback.kind === 'ok' ? 'ok' : orderFeedback.kind === 'err' ? 'err' : ''}`}>
                  {orderFeedback.text}
                </div>
              )}

              <hr style={{ border: 0, borderTop: '1px solid #e2e8f0', margin: '18px 0' }} />

              <div className="card-head" style={{ marginBottom: 10 }}>
                <h2 style={{ fontSize: '1rem' }}>Register Formulary SKU</h2>
                <span className="badge b-neutral">ADMIN · :8081</span>
              </div>
              <form onSubmit={(e) => void handleCreateMedicine(e)}>
                <div className="row-2">
                  <div>
                    <label htmlFor="newSku">SKU Code</label>
                    <input
                      id="newSku"
                      type="text"
                      placeholder="e.g. RX-INS-100"
                      value={newSku}
                      onChange={(e) => setNewSku(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="newMedName">Medicine Name</label>
                    <input
                      id="newMedName"
                      type="text"
                      placeholder="e.g. Insulin Glargine 100IU"
                      value={newMedName}
                      onChange={(e) => setNewMedName(e.target.value)}
                      required
                    />
                  </div>
                </div>

                <div className="row-2">
                  <div>
                    <label htmlFor="newDosageForm">Dosage Form</label>
                    <input
                      id="newDosageForm"
                      type="text"
                      value={newDosageForm}
                      onChange={(e) => setNewDosageForm(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="newColdChain">Cold-Chain</label>
                    <select
                      id="newColdChain"
                      value={newColdChain ? 'true' : 'false'}
                      onChange={(e) => setNewColdChain(e.target.value === 'true')}
                    >
                      <option value="true">Yes (2°C – 8°C)</option>
                      <option value="false">No (Ambient)</option>
                    </select>
                  </div>
                </div>

                <div className="row-2">
                  <div>
                    <label htmlFor="newBasePrice">Base Unit Price</label>
                    <input
                      id="newBasePrice"
                      type="number"
                      step="0.01"
                      min="0.01"
                      value={newBasePrice}
                      onChange={(e) => setNewBasePrice(Number(e.target.value) || 0.01)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="newBulkPrice">Bulk Unit Price (@ {newBulkThreshold}+)</label>
                    <div className="inline-actions">
                      <input
                        type="number"
                        className="compact-input"
                        aria-label="Bulk discount threshold"
                        min={1}
                        value={newBulkThreshold}
                        onChange={(e) => setNewBulkThreshold(Math.max(1, Number(e.target.value) || 1))}
                      />
                      <input
                        id="newBulkPrice"
                        type="number"
                        className="compact-input"
                        step="0.01"
                        min="0.01"
                        value={newBulkPrice}
                        onChange={(e) => setNewBulkPrice(Number(e.target.value) || 0.01)}
                        required
                      />
                    </div>
                  </div>
                </div>

                <button type="submit" className="btn btn-secondary" disabled={submittingCatalog || role !== 'ADMIN'}>
                  Add Medicine to Catalog
                </button>
              </form>

              {catalogFeedback && (
                <div className={`notice ${catalogFeedback.kind === 'ok' ? 'ok' : 'err'}`}>{catalogFeedback.text}</div>
              )}
            </div>

            <div className="card">
              <div className="card-head">
                <h2>Available Formulary Catalog</h2>
                <button type="button" className="btn btn-secondary" onClick={() => void loadMedicines()}>
                  Reload Catalog
                </button>
              </div>
              {role === 'ADMIN' && (
                <p className="muted" style={{ marginTop: 0, fontSize: '0.82rem' }}>
                  Edit <strong>Base</strong>, <strong>Bulk Qty</strong>, or <strong>Bulk Price</strong> inline and click{' '}
                  <strong>Save</strong> to call <code>PATCH /api/medicines/&#123;id&#125;/pricing</code>.
                </p>
              )}
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Medicine</th>
                      <th>Code</th>
                      <th>Contract Pricing</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {catalogError ? (
                      <tr>
                        <td colSpan={4} className="muted">
                          {catalogError}
                        </td>
                      </tr>
                    ) : medicines.length === 0 ? (
                      <tr>
                        <td colSpan={4} className="muted">
                          No medicines found in catalog.
                        </td>
                      </tr>
                    ) : (
                      medicines.map((m) => {
                        const id = String(m.id ?? m.medicineId ?? '');
                        const name = m.name ?? m.title ?? 'Unnamed Medicine';
                        const code = m.sku ?? m.code ?? m.ndcCode ?? id.slice(0, 8);
                        const price = getMedicinePrice(m) ?? '—';
                        const draft = pricingDrafts[id] ?? {
                          baseUnitPrice: String(price === '—' ? 100 : price),
                          bulkDiscountThreshold: String(m.bulkDiscountThreshold ?? 50),
                          bulkUnitPrice: String(m.bulkUnitPrice ?? (price === '—' ? 85 : price)),
                        };
                        return (
                          <tr key={id}>
                            <td>
                              <strong>{name}</strong>
                              <div className="mono muted">{id}</div>
                            </td>
                            <td className="mono">{code}</td>
                            <td>
                              <strong>{price}</strong>
                              {typeof m.bulkUnitPrice === 'number' && typeof m.bulkDiscountThreshold === 'number' && (
                                <div className="muted" style={{ fontSize: '0.75rem' }}>
                                  Bulk {m.bulkUnitPrice} ({m.bulkDiscountThreshold}+)
                                </div>
                              )}
                              {role === 'ADMIN' && (
                                <div className="inline-actions" style={{ marginTop: 6 }}>
                                  <input
                                    type="number"
                                    step="0.01"
                                    min="0.01"
                                    className="compact-input"
                                    aria-label={`Base unit price for ${name}`}
                                    value={draft.baseUnitPrice}
                                    onChange={(e) => updatePricingDraftField(id, 'baseUnitPrice', e.target.value)}
                                  />
                                  <input
                                    type="number"
                                    min="1"
                                    className="compact-input"
                                    aria-label={`Bulk threshold for ${name}`}
                                    value={draft.bulkDiscountThreshold}
                                    onChange={(e) =>
                                      updatePricingDraftField(id, 'bulkDiscountThreshold', e.target.value)
                                    }
                                  />
                                  <input
                                    type="number"
                                    step="0.01"
                                    min="0.01"
                                    className="compact-input"
                                    aria-label={`Bulk unit price for ${name}`}
                                    value={draft.bulkUnitPrice}
                                    onChange={(e) => updatePricingDraftField(id, 'bulkUnitPrice', e.target.value)}
                                  />
                                </div>
                              )}
                            </td>
                            <td>
                              <div className="inline-actions">
                                <button
                                  type="button"
                                  className="btn btn-secondary btn-sm"
                                  onClick={() => handleMedicineSelect(id)}
                                >
                                  Select
                                </button>
                                {role === 'ADMIN' && (
                                  <button
                                    type="button"
                                    className="btn btn-primary btn-sm"
                                    disabled={savingPricingId === id}
                                    onClick={() => void handleSaveInlinePricing(m)}
                                  >
                                    {savingPricingId === id ? 'Saving…' : 'Save'}
                                  </button>
                                )}
                              </div>
                            </td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </section>
        )}

        {activeTab === 'orders' && (
          <section className="card">
            <div className="card-head">
              <h2>Purchase Orders &amp; Distributed Saga Progression</h2>
              <button type="button" className="btn btn-secondary" onClick={() => void loadOrders()}>
                Refresh Orders
              </button>
            </div>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Order Reference</th>
                    <th>Quantity</th>
                    <th>Order Value</th>
                    <th>Status</th>
                    <th>Saga Choreography Stepper</th>
                  </tr>
                </thead>
                <tbody>
                  {ordersError ? (
                    <tr>
                      <td colSpan={5} className="muted">
                        {ordersError}
                      </td>
                    </tr>
                  ) : orders.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="muted">
                        No orders placed yet. Use &quot;Catalog &amp; Place Order&quot; to start a saga.
                      </td>
                    </tr>
                  ) : (
                    orders.slice(0, 25).map((o, idx) => {
                      const id = String(o.id ?? o.orderId ?? idx);
                      const poNumber = o.orderNumber ?? `${id.slice(0, 8)}…`;
                      const qty = o.quantity ?? '—';
                      const total = o.totalAmount ?? o.totalPrice ?? o.amount ?? '—';
                      const status = o.status ?? o.state ?? 'PENDING';
                      return (
                        <tr key={id}>
                          <td>
                            <strong>{poNumber}</strong>
                            <div className="mono muted" title={id}>
                              {id.slice(0, 8)}…
                            </div>
                          </td>
                          <td>
                            <strong>{qty}</strong>
                          </td>
                          <td>{total}</td>
                          <td>
                            <StatusBadge statusRaw={status} />
                          </td>
                          <td>
                            <SagaStepper statusRaw={status} />
                            {o.failureReason && <div className="reason-line">{o.failureReason}</div>}
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          </section>
        )}

        {activeTab === 'inventory' && (
          <section className="grid-2">
            <div className="card">
              <div className="card-head">
                <h2>FEFO Inventory Batches</h2>
                <button type="button" className="btn btn-secondary" onClick={() => void loadBatches()}>
                  Refresh Batches
                </button>
              </div>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Batch / Lot</th>
                      <th>Available</th>
                      <th>Reserved</th>
                      <th>Cold-Chain &amp; Status</th>
                      <th>Expiry &amp; Recall</th>
                    </tr>
                  </thead>
                  <tbody>
                    {batchesError ? (
                      <tr>
                        <td colSpan={5} className="muted">
                          {batchesError}
                        </td>
                      </tr>
                    ) : batches.length === 0 ? (
                      <tr>
                        <td colSpan={5} className="muted">
                          No batches returned from /api/batches.
                        </td>
                      </tr>
                    ) : (
                      batches.map((b, idx) => {
                        const lot = b.batchNumber ?? b.lotNumber ?? String(b.id ?? idx).slice(0, 8);
                        const avail = b.availableQuantity ?? b.quantity ?? '—';
                        const resv = b.reservedQuantity ?? 0;
                        const cold = b.coldChainRequired ?? b.coldChain ?? true;
                        const exp = b.expiryDate ?? '—';
                        const isRecalled = Boolean(b.recalled);
                        return (
                          <tr key={String(b.id ?? lot)}>
                            <td>
                              <strong>{lot}</strong>
                              <div className="mono muted" style={{ fontSize: '0.72rem' }}>
                                Med: {String(b.medicineId ?? '').slice(0, 8)}…
                              </div>
                            </td>
                            <td>{avail}</td>
                            <td>{resv}</td>
                            <td>
                              {cold ? (
                                <span className="badge b-cold">2°C–8°C</span>
                              ) : (
                                <span className="badge b-neutral">Ambient</span>
                              )}
                              {isRecalled && (
                                <div style={{ marginTop: 4 }}>
                                  <StatusBadge statusRaw="RECALLED" />
                                  {b.recallReason && <div className="reason-line">{b.recallReason}</div>}
                                </div>
                              )}
                            </td>
                            <td>
                              <div className="mono">{exp}</div>
                              {!isRecalled && b.id && (
                                <button
                                  type="button"
                                  className="btn btn-warn btn-sm"
                                  style={{ marginTop: 4 }}
                                  disabled={!canMutateBatch}
                                  onClick={() => void handleRecallBatch(b, idx)}
                                >
                                  Recall Lot
                                </button>
                              )}
                            </td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="card">
              <div className="card-head">
                <h2>Receive Supplier Batch (Warehouse)</h2>
                <span className="badge b-neutral">WAREHOUSE_OPS · 409 Dup Guard</span>
              </div>
              <p className="muted" style={{ marginTop: 0, fontSize: '0.84rem' }}>
                Adds a new batch lot into <code>inventory-batch-service</code> (:8082) via the gateway. Duplicate batch
                numbers are rejected with <code>409 Conflict</code>, and buyer roles with <code>403 Forbidden</code>.
              </p>
              <form onSubmit={(e) => void handleReceiveBatch(e)}>
                <label htmlFor="batchMedicineId">Medicine ID</label>
                <input
                  id="batchMedicineId"
                  type="text"
                  value={batchMedicineId}
                  onChange={(e) => setBatchMedicineId(e.target.value)}
                  required
                />

                <div className="row-2">
                  <div>
                    <label htmlFor="batchNumber">Batch Lot Number</label>
                    <input
                      id="batchNumber"
                      type="text"
                      value={batchNumber}
                      onChange={(e) => setBatchNumber(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="batchQty">Available Quantity</label>
                    <input
                      id="batchQty"
                      type="number"
                      min={1}
                      value={batchQty}
                      onChange={(e) => setBatchQty(Math.max(1, Number(e.target.value) || 1))}
                      required
                    />
                  </div>
                </div>

                <div className="row-2">
                  <div>
                    <label htmlFor="batchExpiry">Expiry Date</label>
                    <input
                      id="batchExpiry"
                      type="date"
                      value={batchExpiry}
                      onChange={(e) => setBatchExpiry(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="batchColdChain">Cold-Chain Required</label>
                    <select
                      id="batchColdChain"
                      value={batchColdChain ? 'true' : 'false'}
                      onChange={(e) => setBatchColdChain(e.target.value === 'true')}
                    >
                      <option value="true">Yes (2°C – 8°C)</option>
                      <option value="false">No (Ambient)</option>
                    </select>
                  </div>
                </div>

                <label htmlFor="recallReasonInput">Default Recall / Quarantine Reason</label>
                <input
                  id="recallReasonInput"
                  type="text"
                  value={recallReason}
                  onChange={(e) => setRecallReason(e.target.value)}
                />

                <button type="submit" className="btn btn-primary" disabled={submittingBatch}>
                  Add Batch to Inventory
                </button>
              </form>

              {batchFeedback && (
                <div className={`notice ${batchFeedback.kind === 'ok' ? 'ok' : 'err'}`}>{batchFeedback.text}</div>
              )}
            </div>
          </section>
        )}

        {activeTab === 'pharmacies' && (
          <section className="grid-2">
            <div className="card">
              <div className="card-head">
                <h2>Pharmacy Accounts, KYC &amp; Credit</h2>
                <span className="badge b-neutral">ADMIN KYC &amp; Credit</span>
              </div>
              <p className="muted" style={{ marginTop: 0, fontSize: '0.84rem' }}>
                Only <code>ACTIVE</code> pharmacies with sufficient available credit can place orders. Approving KYC or
                updating credit limits requires the <code>ADMIN</code> role.
              </p>

              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Pharmacy &amp; License</th>
                      <th>KYC</th>
                      <th>Credit (Avail / Limit)</th>
                      <th>Admin Controls</th>
                    </tr>
                  </thead>
                  <tbody>
                    {pharmaciesError ? (
                      <tr>
                        <td colSpan={4} className="muted">
                          {pharmaciesError}
                        </td>
                      </tr>
                    ) : pharmacies.length === 0 ? (
                      <tr>
                        <td colSpan={4} className="muted">
                          No pharmacy accounts loaded.
                        </td>
                      </tr>
                    ) : (
                      pharmacies.map((p) => (
                        <tr key={p.id}>
                          <td>
                            <strong>{p.legalName}</strong> ({p.branchCode})
                            <div className="mono muted">
                              DL: {p.drugLicenseNumber} · GST: {p.gstin}
                            </div>
                            <div className="mono muted">{p.id}</div>
                          </td>
                          <td>
                            <StatusBadge statusRaw={p.kycStatus} />
                          </td>
                          <td className="mono">
                            <div>
                              <strong>{Number(p.availableCredit).toFixed(2)}</strong> / {Number(p.creditLimit).toFixed(2)}
                            </div>
                            <div className="muted">Hold: {Number(p.activeCreditHold).toFixed(2)}</div>
                          </td>
                          <td>
                            <div className="inline-actions">
                              <button
                                type="button"
                                className="btn btn-secondary btn-sm"
                                disabled={role !== 'ADMIN'}
                                onClick={() => void handleUpdateKyc(p.id, 'ACTIVE')}
                              >
                                Approve
                              </button>
                              <button
                                type="button"
                                className="btn btn-warn btn-sm"
                                disabled={role !== 'ADMIN'}
                                onClick={() => void handleUpdateKyc(p.id, 'SUSPENDED')}
                              >
                                Suspend
                              </button>
                            </div>
                            <div className="inline-actions" style={{ marginTop: 6 }}>
                              <input
                                type="number"
                                className="compact-input"
                                aria-label={`Credit limit for ${p.legalName}`}
                                value={creditDrafts[p.id] ?? String(p.creditLimit)}
                                onChange={(e) =>
                                  setCreditDrafts((prev) => ({ ...prev, [p.id]: e.target.value }))
                                }
                              />
                              <button
                                type="button"
                                className="btn btn-primary btn-sm"
                                disabled={role !== 'ADMIN'}
                                onClick={() => void handleUpdateCredit(p.id)}
                              >
                                Set Limit
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>

              {kycFeedback && (
                <div className={`notice ${kycFeedback.kind === 'ok' ? 'ok' : 'err'}`}>{kycFeedback.text}</div>
              )}
            </div>

            <div className="card">
              <div className="card-head">
                <h2>Onboard Pharmacy Application</h2>
                <span className="badge b-warn">Starts PENDING_KYC</span>
              </div>
              <form onSubmit={(e) => void handleOnboardPharmacy(e)}>
                <label htmlFor="onboardName">Legal Pharmacy / Hospital Name</label>
                <input
                  id="onboardName"
                  type="text"
                  placeholder="e.g. Apollo Care Dispensary"
                  value={onboardName}
                  onChange={(e) => setOnboardName(e.target.value)}
                  required
                />

                <div className="row-2">
                  <div>
                    <label htmlFor="onboardBranch">Branch Code</label>
                    <input
                      id="onboardBranch"
                      type="text"
                      placeholder="e.g. BLR-03"
                      value={onboardBranch}
                      onChange={(e) => setOnboardBranch(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="onboardCredit">Requested Credit Limit</label>
                    <input
                      id="onboardCredit"
                      type="number"
                      min="0"
                      step="100"
                      value={onboardCredit}
                      onChange={(e) => setOnboardCredit(Math.max(0, Number(e.target.value) || 0))}
                      required
                    />
                  </div>
                </div>

                <div className="row-2">
                  <div>
                    <label htmlFor="onboardLicense">Drug License No. (Form 20B/21B)</label>
                    <input
                      id="onboardLicense"
                      type="text"
                      placeholder="e.g. KA-BLR-20B-77310"
                      value={onboardLicense}
                      onChange={(e) => setOnboardLicense(e.target.value)}
                      required
                    />
                  </div>
                  <div>
                    <label htmlFor="onboardGstin">GSTIN</label>
                    <input
                      id="onboardGstin"
                      type="text"
                      placeholder="e.g. 29AABCA9876M1Z1"
                      value={onboardGstin}
                      onChange={(e) => setOnboardGstin(e.target.value)}
                      required
                    />
                  </div>
                </div>

                <button type="submit" className="btn btn-primary" disabled={submittingOnboard}>
                  Submit KYC Application
                </button>
              </form>
            </div>
          </section>
        )}

        {activeTab === 'compliance' && (
          <section className="grid-2">
            <div className="card">
              <div className="card-head">
                <h2>Immutable Audit Trail</h2>
                <button type="button" className="btn btn-secondary" onClick={() => void loadAuditsAndShipments()}>
                  Reload
                </button>
              </div>
              <div className="inline-actions" style={{ marginBottom: 10 }}>
                <input
                  type="text"
                  placeholder="Filter by event type, order/batch ID, correlation ID..."
                  value={auditFilter}
                  onChange={(e) => setAuditFilter(e.target.value)}
                />
                {auditFilter && (
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => setAuditFilter('')}>
                    Clear
                  </button>
                )}
              </div>
              <div className="muted" style={{ fontSize: '0.78rem', marginBottom: 8 }}>
                Showing {Math.min(filteredAudits.length, 25)} of {filteredAudits.length} matching events ({audits.length} total)
              </div>
              <div className="table-scroll">
                <table>
                  <thead>
                    <tr>
                      <th>Event / Action</th>
                      <th>Details</th>
                    </tr>
                  </thead>
                  <tbody>
                    {auditsError ? (
                      <tr>
                        <td colSpan={2} className="muted">
                          {auditsError}
                        </td>
                      </tr>
                    ) : filteredAudits.length === 0 ? (
                      <tr>
                        <td colSpan={2} className="muted">
                          {auditFilter ? 'No audit events match your filter.' : 'No audit events recorded yet.'}
                        </td>
                      </tr>
                    ) : (
                      filteredAudits.slice(0, 25).map((item, idx) => {
                        const ev = item.eventType ?? item.action ?? item.type ?? 'AUDIT_EVENT';
                        return (
                          <tr key={String(item.id ?? idx)}>
                            <td>
                              <span className="badge b-neutral">{String(ev)}</span>
                            </td>
                            <td className="mono">{JSON.stringify(item)}</td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="card">
              <div className="card-head">
                <h2>Cold-Chain Shipments</h2>
                <button type="button" className="btn btn-secondary" onClick={() => void loadAuditsAndShipments()}>
                  Reload
                </button>
              </div>
              <div className="inline-actions" style={{ marginBottom: 10 }}>
                <input
                  type="text"
                  placeholder="Filter by shipment ID, order ID, status..."
                  value={shipmentFilter}
                  onChange={(e) => setShipmentFilter(e.target.value)}
                />
                {shipmentFilter && (
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => setShipmentFilter('')}>
                    Clear
                  </button>
                )}
              </div>
              <div className="muted" style={{ fontSize: '0.78rem', marginBottom: 8 }}>
                Showing {Math.min(filteredShipments.length, 25)} of {filteredShipments.length} matching shipments ({shipments.length} total)
              </div>
              <div className="table-scroll">
                <table>
                  <thead>
                    <tr>
                      <th>Shipment</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {shipmentsError ? (
                      <tr>
                        <td colSpan={2} className="muted">
                          {shipmentsError}
                        </td>
                      </tr>
                    ) : filteredShipments.length === 0 ? (
                      <tr>
                        <td colSpan={2} className="muted">
                          {shipmentFilter ? 'No shipments match your filter.' : 'No shipments scheduled yet.'}
                        </td>
                      </tr>
                    ) : (
                      filteredShipments.slice(0, 25).map((sh, idx) => {
                        const id = String(sh.id ?? sh.shipmentId ?? idx);
                        const st = sh.status ?? sh.state ?? 'PENDING';
                        return (
                          <tr key={id}>
                            <td className="mono">{id.slice(0, 8)}…</td>
                            <td>
                              <StatusBadge statusRaw={st} />
                            </td>
                          </tr>
                        );
                      })
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </section>
        )}
        <div style={{ marginTop: 18 }}>
          <FeatureRolloutPanel
            role={role}
            onInspect={(endpoint, payload) => setDevLog({ endpoint, payload })}
          />
        </div>

        {devOpen && (
          <section className="dev-drawer">
            <div className="dev-head">
              <strong>Developer Event &amp; API Payload Inspector</strong>
              <span className="mono">Endpoint: {devLog.endpoint}</span>
            </div>
            <pre>
              {typeof devLog.payload === 'string' ? devLog.payload : JSON.stringify(devLog.payload, null, 2)}
            </pre>
          </section>
        )}
            <OrgRegistryPanel role={role} />
      </main>
    </>
  );
}

export default App;