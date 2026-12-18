import { useCallback, useEffect, useState, type FormEvent } from 'react';

interface PharmacyItem {
  id: string;
  legalName: string;
  branchCode: string;
  licenseNumber?: string;
  city?: string;
  contactEmail?: string;
  status: string;
  kycStatus?: string;
  creditLimit?: number;
  availableCredit?: number;
}

interface WarehouseItem {
  id: string;
  hubName: string;
  warehouseCode: string;
  licenseNumber?: string;
  city?: string;
  coldChainSupported: boolean;
  capacityUnits: number;
  contactEmail?: string;
  status: string;
}

export function OrgRegistryPanel({ role }: { role: string }) {
  const isAdmin = role === 'ADMIN';
  const [pharmacies, setPharmacies] = useState<PharmacyItem[]>([]);
  const [warehouses, setWarehouses] = useState<WarehouseItem[]>([]);
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);

  const [pName, setPName] = useState('');
  const [pCode, setPCode] = useState('');
  const [pCity, setPCity] = useState('Bengaluru');
  const [pEmail, setPEmail] = useState('');
  const [pPass, setPPass] = useState('Pharmacy@123');

  const [wName, setWName] = useState('');
  const [wCode, setWCode] = useState('');
  const [wCity, setWCity] = useState('Bengaluru');
  const [wCold, setWCold] = useState(true);
  const [wCap, setWCap] = useState(25000);
  const [wEmail, setWEmail] = useState('');
  const [wPass, setWPass] = useState('Warehouse@123');

  const loadAll = useCallback(async () => {
    setErr(null);
    try {
      const [pRes, wRes] = await Promise.all([
        fetch('/api/registry/pharmacies'),
        fetch('/api/registry/warehouses'),
      ]);
      if (pRes.ok) setPharmacies(await pRes.json());
      if (wRes.ok) setWarehouses(await wRes.json());
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e));
    }
  }, []);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  async function toggleStatus(kind: 'pharmacies' | 'warehouses', id: string, current: string) {
    const next = current === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
    setErr(null);
    setMsg(null);
    const res = await fetch(`/api/registry/${kind}/${encodeURIComponent(id)}/status`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json', 'X-User-Role': role },
      body: JSON.stringify({ status: next }),
    });
    const data = await res.json();
    if (!res.ok) {
      setErr(data?.error || `HTTP ${res.status}`);
      return;
    }
    setMsg(`${kind === 'pharmacies' ? 'Pharmacy' : 'Warehouse'} ${id} set to ${next}.`);
    void loadAll();
  }

  async function createPharmacy(e: FormEvent) {
    e.preventDefault();
    setErr(null);
    setMsg(null);
    const res = await fetch('/api/registry/pharmacies', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-User-Role': role },
      body: JSON.stringify({
        legalName: pName,
        branchCode: pCode,
        city: pCity,
        contactEmail: pEmail,
        password: pPass,
        status: 'ACTIVE',
      }),
    });
    const data = await res.json();
    if (!res.ok) {
      setErr(data?.error || `HTTP ${res.status}`);
      return;
    }
    setPName(''); setPCode(''); setPEmail('');
    setMsg(`Added pharmacy ${data.legalName} (${data.branchCode}).`);
    void loadAll();
  }

  async function createWarehouse(e: FormEvent) {
    e.preventDefault();
    setErr(null);
    setMsg(null);
    const res = await fetch('/api/registry/warehouses', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-User-Role': role },
      body: JSON.stringify({
        hubName: wName,
        warehouseCode: wCode,
        city: wCity,
        coldChainSupported: wCold,
        capacityUnits: wCap,
        contactEmail: wEmail,
        password: wPass,
        status: 'ACTIVE',
      }),
    });
    const data = await res.json();
    if (!res.ok) {
      setErr(data?.error || `HTTP ${res.status}`);
      return;
    }
    setWName(''); setWCode(''); setWEmail('');
    setMsg(`Added warehouse ${data.hubName} (${data.warehouseCode}).`);
    void loadAll();
  }

  return (
    <section className="card">
      <div className="card-head">
        <div>
          <h2>Pharmacies &amp; Warehouses Directory (:8085 Control Tower)</h2>
          <p className="muted" style={{ margin: '4px 0 0', fontSize: '0.84rem' }}>
            View all registered pharmacies and warehouses, add new ones, and enable/disable access on :8086 / :8087.
          </p>
        </div>
        <button type="button" className="btn btn-secondary btn-sm" onClick={() => void loadAll()}>
          Refresh Directory
        </button>
      </div>

      {!isAdmin && <div className="notice">Switch role to Admin in the top bar to add or toggle pharmacies/warehouses.</div>}
      {err && <div className="notice err">{err}</div>}
      {msg && <div className="notice ok">{msg}</div>}

      <div className="grid-2" style={{ marginTop: 12 }}>
        <form onSubmit={(e) => void createPharmacy(e)} className="card">
          <h3>Add Pharmacy</h3>
          <label>Legal Name</label>
          <input value={pName} onChange={(e) => setPName(e.target.value)} required />
          <label>Branch Code</label>
          <input value={pCode} onChange={(e) => setPCode(e.target.value)} placeholder="BLR-02" required />
          <label>City</label>
          <input value={pCity} onChange={(e) => setPCity(e.target.value)} required />
          <label>Login Email</label>
          <input type="email" value={pEmail} onChange={(e) => setPEmail(e.target.value)} required />
          <label>Password</label>
          <input type="password" value={pPass} onChange={(e) => setPPass(e.target.value)} required />
          <button className="btn btn-primary btn-sm" style={{ marginTop: 10 }} disabled={!isAdmin}>
            Add Pharmacy
          </button>
        </form>

        <form onSubmit={(e) => void createWarehouse(e)} className="card">
          <h3>Add Warehouse</h3>
          <label>Hub Name</label>
          <input value={wName} onChange={(e) => setWName(e.target.value)} required />
          <label>Warehouse Code</label>
          <input value={wCode} onChange={(e) => setWCode(e.target.value)} placeholder="WH-MUM-COLD-01" required />
          <label>City</label>
          <input value={wCity} onChange={(e) => setWCity(e.target.value)} required />
          <label>Capacity (Units)</label>
          <input type="number" value={wCap} onChange={(e) => setWCap(Number(e.target.value) || 1000)} required />
          <label>Cold-Chain (2C-8C)</label>
          <select value={wCold ? 'true' : 'false'} onChange={(e) => setWCold(e.target.value === 'true')}>
            <option value="true">Supported</option>
            <option value="false">Ambient Only</option>
          </select>
          <label>Login Email</label>
          <input type="email" value={wEmail} onChange={(e) => setWEmail(e.target.value)} required />
          <label>Password</label>
          <input type="password" value={wPass} onChange={(e) => setWPass(e.target.value)} required />
          <button className="btn btn-primary btn-sm" style={{ marginTop: 10 }} disabled={!isAdmin}>
            Add Warehouse
          </button>
        </form>
      </div>

      <div className="table-wrap" style={{ marginTop: 16 }}>
        <h3>Pharmacies ({pharmacies.length})</h3>
        <table>
          <thead>
            <tr><th>Pharmacy</th><th>Branch</th><th>Email</th><th>Status</th><th>Action</th></tr>
          </thead>
          <tbody>
            {pharmacies.map((p) => (
              <tr key={p.id}>
                <td><strong>{p.legalName}</strong><div className="muted">{p.city}</div></td>
                <td className="mono">{p.branchCode}</td>
                <td className="mono">{p.contactEmail}</td>
                <td><span className={`badge ${p.status === 'ACTIVE' ? 'b-ok' : 'b-warn'}`}>{p.status}</span></td>
                <td>
                  <button
                    type="button"
                    className="btn btn-warn btn-sm"
                    disabled={!isAdmin}
                    onClick={() => void toggleStatus('pharmacies', p.id, p.status)}
                  >
                    {p.status === 'ACTIVE' ? 'Disable' : 'Enable'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="table-wrap" style={{ marginTop: 16 }}>
        <h3>Warehouses ({warehouses.length})</h3>
        <table>
          <thead>
            <tr><th>Warehouse</th><th>Code</th><th>Cold-Chain</th><th>Status</th><th>Action</th></tr>
          </thead>
          <tbody>
            {warehouses.map((w) => (
              <tr key={w.id}>
                <td><strong>{w.hubName}</strong><div className="muted">{w.city} · Cap {w.capacityUnits}</div></td>
                <td className="mono">{w.warehouseCode}</td>
                <td>{w.coldChainSupported ? '2C-8C' : 'Ambient'}</td>
                <td><span className={`badge ${w.status === 'ACTIVE' ? 'b-ok' : 'b-warn'}`}>{w.status}</span></td>
                <td>
                  <button
                    type="button"
                    className="btn btn-warn btn-sm"
                    disabled={!isAdmin}
                    onClick={() => void toggleStatus('warehouses', w.id, w.status)}
                  >
                    {w.status === 'ACTIVE' ? 'Disable' : 'Enable'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}