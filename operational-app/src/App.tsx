import { OrgRegisterCard } from './components/OrgRegisterCard';
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';

type Role = 'PHARMACY_BUYER' | 'WAREHOUSE_OPS';

interface SessionUser {
  username: string;
  displayName: string;
  role: Role;
  scopeId: string;
  scopeLabel: string;
}

interface PharmacyItem {
  id: string;
  legalName: string;
  branchCode: string;
  kycStatus: string;
  creditLimit: number;
  availableCredit: number;
  activeCreditHold: number;
}

interface MedicineItem {
  id?: string;
  medicineId?: string;
  sku?: string;
  name?: string;
  dosageForm?: string;
  coldChainRequired?: boolean;
  baseUnitPrice?: number;
  bulkDiscountThreshold?: number;
  bulkUnitPrice?: number;
}

interface OrderItem {
  id?: string;
  orderId?: string;
  orderNumber?: string;
  pharmacyId?: string;
  quantity?: number;
  totalAmount?: number;
  status?: string;
  failureReason?: string;
}

interface BatchItem {
  id?: string;
  batchNumber?: string;
  medicineId?: string;
  availableQuantity?: number;
  reservedQuantity?: number;
  coldChainRequired?: boolean;
  expiryDate?: string;
  recalled?: boolean;
  recallReason?: string;
}

const TOKEN_KEY = 'medvault_op_token';
const USER_KEY = 'medvault_op_user';
const DEFAULT_MED_ID = 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb';

export default function App() {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(TOKEN_KEY));
  const [user, setUser] = useState<SessionUser | null>(() => {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as SessionUser;
    } catch {
      return null;
    }
  });

  // Login form state
  const [username, setUsername] = useState('pharmacy.blr@medvault.local');
  const [password, setPassword] = useState('Pharmacy@123');
  const [loginError, setLoginError] = useState<string | null>(null);
  const [loggingIn, setLoggingIn] = useState(false);

  // Role-specific page state
  const [pharmacyPage, setPharmacyPage] = useState<'order' | 'orders'>('order');
  const [warehousePage, setWarehousePage] = useState<'batches' | 'intake'>('batches');

  // Pharmacy data
  const [pharmacyProfile, setPharmacyProfile] = useState<PharmacyItem | null>(null);
  const [medicines, setMedicines] = useState<MedicineItem[]>([]);
  const [selectedMedId, setSelectedMedId] = useState(DEFAULT_MED_ID);
  const [qty, setQty] = useState(3);
  const [unitPrice, setUnitPrice] = useState(125.5);
  const [orders, setOrders] = useState<OrderItem[]>([]);
  const [orderBanner, setOrderBanner] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);

  // Warehouse data
  const [batches, setBatches] = useState<BatchItem[]>([]);
  const [batchMedId, setBatchMedId] = useState(DEFAULT_MED_ID);
  const [lotNumber, setLotNumber] = useState('BATCH-2027-05');
  const [batchQty, setBatchQty] = useState(150);
  const [expiryDate, setExpiryDate] = useState('2027-12-31');
  const [coldChain, setColdChain] = useState(true);
  const [recallReason, setRecallReason] = useState('Cold-chain excursion / QC hold');
  const [batchBanner, setBatchBanner] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);

  const authFetch = useCallback(
    async <T,>(url: string, init?: RequestInit): Promise<T> => {
      const headers: Record<string, string> = {
        ...(init?.headers as Record<string, string> | undefined),
      };
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }
      if (init?.body && !headers['Content-Type']) {
        headers['Content-Type'] = 'application/json';
      }
      const res = await fetch(url, { ...init, headers });
      if (res.status === 401) {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_KEY);
        setToken(null);
        setUser(null);
        throw new Error('Session expired or unauthorized. Please sign in again.');
      }
      const text = await res.text();
      const parsed = text ? JSON.parse(text) : null;
      if (!res.ok) {
        throw new Error(parsed?.error || parsed?.message || `HTTP ${res.status}`);
      }
      return parsed as T;
    },
    [token]
  );

  const loadPharmacyWorkspace = useCallback(async () => {
    if (!user || user.role !== 'PHARMACY_BUYER') return;
    const [medData, orderData, pharmData] = await Promise.all([
      authFetch<MedicineItem[]>('/api/medicines'),
      authFetch<OrderItem[]>('/api/orders'),
      authFetch<PharmacyItem[]>('/api/pharmacies').catch(() => []),
    ]);
    const medList = Array.isArray(medData) ? medData : [];
    setMedicines(medList);
    if (medList.length > 0) {
      const firstId = String(medList[0].id ?? medList[0].medicineId ?? DEFAULT_MED_ID);
      setSelectedMedId((prev) => {
        const match = medList.find((m) => String(m.id ?? m.medicineId ?? '') === prev) ?? medList[0];
        if (typeof match.baseUnitPrice === 'number') {
          setUnitPrice(match.baseUnitPrice);
        }
        return String(match.id ?? match.medicineId ?? firstId);
      });
    }
    const orderList = Array.isArray(orderData) ? orderData : [];
    setOrders(orderList.filter((o) => !o.pharmacyId || o.pharmacyId.toLowerCase() === user.scopeId.toLowerCase()));
    if (Array.isArray(pharmData)) {
      const mine = pharmData.find((p) => p.id.toLowerCase() === user.scopeId.toLowerCase()) ?? null;
      setPharmacyProfile(mine);
    }
  }, [authFetch, user]);

  const loadWarehouseWorkspace = useCallback(async () => {
    if (!user || user.role !== 'WAREHOUSE_OPS') return;
    const batchData = await authFetch<BatchItem[]>('/api/batches');
    setBatches(Array.isArray(batchData) ? batchData : []);
  }, [authFetch, user]);

  useEffect(() => {
    if (!token || !user) return;
    if (user.role === 'PHARMACY_BUYER') {
      void loadPharmacyWorkspace();
    } else if (user.role === 'WAREHOUSE_OPS') {
      void loadWarehouseWorkspace();
    }
  }, [token, user, loadPharmacyWorkspace, loadWarehouseWorkspace]);

  async function handleLogin(e: FormEvent) {
    e.preventDefault();
    setLoggingIn(true);
    setLoginError(null);
    try {
      const res = await fetch('/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password }),
      });
      const data = await res.json();
      if (!res.ok) {
        throw new Error(data?.error || 'Login failed');
      }
      localStorage.setItem(TOKEN_KEY, data.token);
      localStorage.setItem(USER_KEY, JSON.stringify(data.user));
      setToken(data.token);
      setUser(data.user as SessionUser);
    } catch (err) {
      setLoginError(err instanceof Error ? err.message : String(err));
    } finally {
      setLoggingIn(false);
    }
  }

  function handleLogout() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    setToken(null);
    setUser(null);
  }

  function fillDemo(role: Role) {
    if (role === 'PHARMACY_BUYER') {
      setUsername('pharmacy.blr@medvault.local');
      setPassword('Pharmacy@123');
    } else {
      setUsername('warehouse.ops@medvault.local');
      setPassword('Warehouse@123');
    }
  }

  async function handleCreateOrder(e: FormEvent) {
    e.preventDefault();
    if (!user) return;
    setOrderBanner(null);
    try {
      const created = await authFetch<OrderItem>('/api/orders', {
        method: 'POST',
        body: JSON.stringify({
          pharmacyId: user.scopeId,
          medicineId: selectedMedId,
          quantity: qty,
          unitPrice,
        }),
      });
      setOrderBanner({
        kind: 'ok',
        text: `Order ${created?.orderNumber ?? created?.id ?? 'submitted'} placed. Checking credit & FEFO batch reservation...`,
      });
      window.setTimeout(() => {
        void loadPharmacyWorkspace();
      }, 1000);
    } catch (err) {
      setOrderBanner({ kind: 'err', text: err instanceof Error ? err.message : String(err) });
    }
  }

  async function handleIntakeBatch(e: FormEvent) {
    e.preventDefault();
    setBatchBanner(null);
    try {
      await authFetch('/api/batches', {
        method: 'POST',
        body: JSON.stringify({
          medicineId: batchMedId.trim(),
          batchNumber: lotNumber.trim(),
          availableQuantity: batchQty,
          reservedQuantity: 0,
          coldChainRequired: coldChain,
          expiryDate,
        }),
      });
      setBatchBanner({ kind: 'ok', text: `Batch ${lotNumber.trim()} received into cold-chain inventory.` });
      setWarehousePage('batches');
      void loadWarehouseWorkspace();
    } catch (err) {
      setBatchBanner({ kind: 'err', text: err instanceof Error ? err.message : String(err) });
    }
  }

  async function handleRecall(batch: BatchItem) {
    if (!batch.id) return;
    setBatchBanner(null);
    try {
      await authFetch(`/api/batches/${batch.id}/recall`, {
        method: 'POST',
        body: JSON.stringify({ reason: recallReason.trim() || 'Quarantined by warehouse ops' }),
      });
      setBatchBanner({ kind: 'ok', text: `Lot ${batch.batchNumber ?? batch.id} quarantined and skipped for FEFO.` });
      void loadWarehouseWorkspace();
    } catch (err) {
      setBatchBanner({ kind: 'err', text: err instanceof Error ? err.message : String(err) });
    }
  }

  const availableCreditText = useMemo(() => {
    if (!pharmacyProfile) return '—';
    return `${Number(pharmacyProfile.availableCredit).toFixed(2)} / ${Number(pharmacyProfile.creditLimit).toFixed(2)}`;
  }, [pharmacyProfile]);

  if (!token || !user) {
    return (
      <div className="login-shell">
        <div className="login-card">
          <h1>MedVault Operational Sign In</h1>
          <p className="muted" style={{ marginTop: 0, fontSize: '0.88rem' }}>
            Port <strong>:8086</strong> · Gateway <strong>:8087</strong> · Role-scoped Pharmacy &amp; Warehouse access
          </p>

          <form onSubmit={(e) => void handleLogin(e)}>
            <label htmlFor="loginUser">Work Email</label>
            <input
              id="loginUser"
              type="email"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              required
            />

            <label htmlFor="loginPass">Password</label>
            <input
              id="loginPass"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />

            <button type="submit" className="btn btn-primary" style={{ width: '100%', marginTop: 16 }} disabled={loggingIn}>
              {loggingIn ? 'Signing in…' : 'Sign In'}
            </button>
          </form>

          {loginError && <div className="notice err">{loginError}</div>}

          <div className="demo-box">
            <strong>Demo Operational Accounts</strong>
            <div className="inline-actions" style={{ marginTop: 8 }}>
              <button type="button" className="btn btn-secondary btn-sm" onClick={() => fillDemo('PHARMACY_BUYER')}>
                Pharmacy Login
              </button>
              <button type="button" className="btn btn-secondary btn-sm" onClick={() => fillDemo('WAREHOUSE_OPS')}>
                Warehouse Login
              </button>
            </div>
            <div className="muted" style={{ marginTop: 8 }}>
              Pharmacy: <span className="mono">pharmacy.blr@medvault.local</span> / <span className="mono">Pharmacy@123</span>
              <br />
              Warehouse: <span className="mono">warehouse.ops@medvault.local</span> / <span className="mono">Warehouse@123</span>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <>
      <header className="topbar">
        <div className="brand">
          <div className="brand-badge">Rx</div>
          <div>
            <h1>MedVault Operational Portal</h1>
            <small>
              {user.displayName} · <strong>{user.scopeLabel}</strong>
            </small>
          </div>
        </div>

        <div className="inline-actions">
          <span className="badge b-cold">{user.role === 'PHARMACY_BUYER' ? 'Pharmacy Staff' : 'Warehouse Ops'}</span>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() =>
              user.role === 'PHARMACY_BUYER' ? void loadPharmacyWorkspace() : void loadWarehouseWorkspace()
            }
          >
            Refresh
          </button>
          <button type="button" className="btn btn-warn btn-sm" onClick={handleLogout}>
            Sign Out
          </button>
        </div>
      </header>

      <main className="container">
        {user.role === 'PHARMACY_BUYER' ? (
          <>
            <div className="nav-bar">
              <button
                type="button"
                className={`nav-btn ${pharmacyPage === 'order' ? 'active' : ''}`}
                onClick={() => setPharmacyPage('order')}
              >
                Catalog &amp; Place Order
              </button>
              <button
                type="button"
                className={`nav-btn ${pharmacyPage === 'orders' ? 'active' : ''}`}
                onClick={() => setPharmacyPage('orders')}
              >
                My Orders &amp; Status ({orders.length})
              </button>
            </div>

            {pharmacyPage === 'order' ? (
              <section className="grid-2">
                <div className="card">
                  <div className="card-head">
                    <h2>Place Pharmacy Order</h2>
                    <span className="badge b-ok">{pharmacyProfile?.kycStatus ?? 'ACTIVE'}</span>
                  </div>
                  <div className="notice" style={{ marginTop: 0, marginBottom: 12 }}>
                    Branch: <strong>{user.scopeLabel}</strong> · Available Credit: <strong>{availableCreditText}</strong>
                  </div>

                  <form onSubmit={(e) => void handleCreateOrder(e)}>
                    <label htmlFor="opMed">Medicine</label>
                    <select
                      id="opMed"
                      value={selectedMedId}
                      onChange={(e) => {
                        const id = e.target.value;
                        setSelectedMedId(id);
                        const found = medicines.find((m) => String(m.id ?? m.medicineId ?? '') === id);
                        if (found && typeof found.baseUnitPrice === 'number') {
                          setUnitPrice(found.baseUnitPrice);
                        }
                      }}
                    >
                      {medicines.length === 0 ? (
                        <option value={DEFAULT_MED_ID}>Default Formulary SKU</option>
                      ) : (
                        medicines.map((m) => {
                          const id = String(m.id ?? m.medicineId ?? '');
                          return (
                            <option key={id} value={id}>
                              {m.name ?? m.sku ?? id} — {m.baseUnitPrice ?? '—'}
                            </option>
                          );
                        })
                      )}
                    </select>

                    <div className="row-2">
                      <div>
                        <label htmlFor="opQty">Quantity</label>
                        <input
                          id="opQty"
                          type="number"
                          min={1}
                          value={qty}
                          onChange={(e) => setQty(Math.max(1, Number(e.target.value) || 1))}
                          required
                        />
                      </div>
                      <div>
                        <label htmlFor="opPrice">Unit Price</label>
                        <input
                          id="opPrice"
                          type="number"
                          step="0.01"
                          min="0.01"
                          value={unitPrice}
                          onChange={(e) => setUnitPrice(Number(e.target.value) || 0)}
                          required
                        />
                      </div>
                    </div>

                    <button type="submit" className="btn btn-primary" style={{ marginTop: 14 }}>
                      Submit Purchase Order
                    </button>
                  </form>

                  {orderBanner && (
                    <div className={`notice ${orderBanner.kind === 'ok' ? 'ok' : 'err'}`}>{orderBanner.text}</div>
                  )}
                </div>

                <div className="card">
                  <div className="card-head">
                    <h2>Approved Formulary</h2>
                  </div>
                  <div className="table-wrap">
                    <table>
                      <thead>
                        <tr>
                          <th>Medicine</th>
                          <th>Cold-Chain</th>
                          <th>Unit Price</th>
                        </tr>
                      </thead>
                      <tbody>
                        {medicines.map((m, i) => {
                          const id = String(m.id ?? m.medicineId ?? i);
                          return (
                            <tr key={id}>
                              <td>
                                <strong>{m.name ?? 'SKU'}</strong>
                                <div className="mono muted">{m.sku ?? id.slice(0, 8)}</div>
                              </td>
                              <td>
                                <span className={`badge ${m.coldChainRequired ? 'b-cold' : 'b-ok'}`}>
                                  {m.coldChainRequired ? '2°C–8°C' : 'Ambient'}
                                </span>
                              </td>
                              <td>{m.baseUnitPrice ?? '—'}</td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                </div>
              </section>
            ) : (
              <section className="card">
                <div className="card-head">
                  <h2>Branch Purchase Orders</h2>
                </div>
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Order</th>
                        <th>Qty</th>
                        <th>Total</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {orders.length === 0 ? (
                        <tr>
                          <td colSpan={4} className="muted">
                            No orders found for your pharmacy branch yet.
                          </td>
                        </tr>
                      ) : (
                        orders.map((o, i) => {
                          const st = String(o.status ?? 'PENDING');
                          const badgeClass = st.includes('RESERVED')
                            ? 'b-ok'
                            : st.includes('CANCEL')
                              ? 'b-err'
                              : 'b-warn';
                          return (
                            <tr key={String(o.id ?? o.orderId ?? i)}>
                              <td>
                                <strong>{o.orderNumber ?? String(o.id ?? '').slice(0, 8)}</strong>
                                {o.failureReason && <div className="muted">{o.failureReason}</div>}
                              </td>
                              <td>{o.quantity ?? '—'}</td>
                              <td>{o.totalAmount ?? '—'}</td>
                              <td>
                                <span className={`badge ${badgeClass}`}>{st}</span>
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
          </>
        ) : (
          <>
            <div className="nav-bar">
              <button
                type="button"
                className={`nav-btn ${warehousePage === 'batches' ? 'active' : ''}`}
                onClick={() => setWarehousePage('batches')}
              >
                FEFO Batches &amp; Recall ({batches.length})
              </button>
              <button
                type="button"
                className={`nav-btn ${warehousePage === 'intake' ? 'active' : ''}`}
                onClick={() => setWarehousePage('intake')}
              >
                Receive Batch GRN
              </button>
            </div>

            {batchBanner && (
              <div className={`notice ${batchBanner.kind === 'ok' ? 'ok' : 'err'}`} style={{ marginBottom: 14 }}>
                {batchBanner.text}
              </div>
            )}

            {warehousePage === 'batches' ? (
              <section className="card">
                <div className="card-head">
                  <h2>FEFO Cold-Chain Inventory Lots</h2>
                  <div className="inline-actions">
                    <label htmlFor="whRecallReason" style={{ margin: 0 }}>
                      Recall Reason:
                    </label>
                    <input
                      id="whRecallReason"
                      type="text"
                      style={{ width: 240 }}
                      value={recallReason}
                      onChange={(e) => setRecallReason(e.target.value)}
                    />
                  </div>
                </div>
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Lot Number</th>
                        <th>Expiry (FEFO)</th>
                        <th>Available</th>
                        <th>Reserved</th>
                        <th>Status / Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {batches.length === 0 ? (
                        <tr>
                          <td colSpan={5} className="muted">
                            No batches available.
                          </td>
                        </tr>
                      ) : (
                        batches.map((b, i) => (
                          <tr key={String(b.id ?? i)}>
                            <td>
                              <strong>{b.batchNumber ?? 'LOT'}</strong>
                              <div className="mono muted">{String(b.medicineId ?? '').slice(0, 8)}</div>
                            </td>
                            <td className="mono">{b.expiryDate ?? '—'}</td>
                            <td>{b.availableQuantity ?? 0}</td>
                            <td>{b.reservedQuantity ?? 0}</td>
                            <td>
                              {b.recalled ? (
                                <span className="badge b-err">RECALLED</span>
                              ) : (
                                <div className="inline-actions">
                                  <span className="badge b-cold">2°C–8°C ACTIVE</span>
                                  <button
                                    type="button"
                                    className="btn btn-warn btn-sm"
                                    onClick={() => void handleRecall(b)}
                                  >
                                    Quarantine Lot
                                  </button>
                                </div>
                              )}
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </div>
              </section>
            ) : (
              <section className="card" style={{ maxWidth: 560 }}>
                <div className="card-head">
                  <h2>Receive Inbound Batch (GRN)</h2>
                </div>
                <form onSubmit={(e) => void handleIntakeBatch(e)}>
                  <label htmlFor="whMedId">Medicine ID</label>
                  <input
                    id="whMedId"
                    type="text"
                    value={batchMedId}
                    onChange={(e) => setBatchMedId(e.target.value)}
                    required
                  />
                  <div className="row-2">
                    <div>
                      <label htmlFor="whLot">Batch / Lot Number</label>
                      <input
                        id="whLot"
                        type="text"
                        value={lotNumber}
                        onChange={(e) => setLotNumber(e.target.value)}
                        required
                      />
                    </div>
                    <div>
                      <label htmlFor="whQty">Quantity</label>
                      <input
                        id="whQty"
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
                      <label htmlFor="whExpiry">Expiry Date</label>
                      <input
                        id="whExpiry"
                        type="date"
                        value={expiryDate}
                        onChange={(e) => setExpiryDate(e.target.value)}
                        required
                      />
                    </div>
                    <div>
                      <label htmlFor="whCold">Cold-Chain (2°C–8°C)</label>
                      <select
                        id="whCold"
                        value={coldChain ? 'true' : 'false'}
                        onChange={(e) => setColdChain(e.target.value === 'true')}
                      >
                        <option value="true">Required (2°C–8°C)</option>
                        <option value="false">Ambient</option>
                      </select>
                    </div>
                  </div>
                  <button type="submit" className="btn btn-primary" style={{ marginTop: 14 }}>
                    Record Batch GRN
                  </button>
                </form>
              </section>
            )}
          </>
        )}
            <OrgRegisterCard />
      </main>
    </>
  );
}
