import { useState, type FormEvent } from 'react';

type Mode = 'pharmacy' | 'warehouse';

export function OrgRegisterCard({ apiBase = '' }: { apiBase?: string }) {
  const [mode, setMode] = useState<Mode>('pharmacy');
  const [msg, setMsg] = useState<string | null>(null);
  const [err, setErr] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [legalName, setLegalName] = useState('');
  const [branchCode, setBranchCode] = useState('');
  const [hubName, setHubName] = useState('');
  const [warehouseCode, setWarehouseCode] = useState('');
  const [licenseNumber, setLicenseNumber] = useState('');
  const [city, setCity] = useState('Bengaluru');
  const [coldChain, setColdChain] = useState(true);
  const [capacityUnits, setCapacityUnits] = useState(25000);
  const [contactEmail, setContactEmail] = useState('');
  const [password, setPassword] = useState('MedVault@123');

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setMsg(null);
    setErr(null);
    setSubmitting(true);

    const endpoint =
      mode === 'pharmacy'
        ? `${apiBase}/auth/register/pharmacy`
        : `${apiBase}/auth/register/warehouse`;

    const payload =
      mode === 'pharmacy'
        ? { legalName, branchCode, licenseNumber, city, contactEmail, password }
        : {
            hubName,
            warehouseCode,
            licenseNumber,
            city,
            coldChainSupported: coldChain,
            capacityUnits,
            contactEmail,
            password,
          };

    try {
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
      const data = await res.json();
      if (!res.ok) {
        setErr(data?.error || `Registration failed (HTTP ${res.status})`);
      } else {
        setMsg(data?.message || `Registered ${mode} as PENDING_APPROVAL.`);
      }
    } catch (ex) {
      setErr(ex instanceof Error ? ex.message : String(ex));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="card" style={{ marginTop: 16 }}>
      <div className="card-head">
        <h3>Self-Register Organization</h3>
        <div style={{ display: 'flex', gap: 8 }}>
          <button
            type="button"
            className={`btn btn-sm ${mode === 'pharmacy' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setMode('pharmacy')}
          >
            Pharmacy
          </button>
          <button
            type="button"
            className={`btn btn-sm ${mode === 'warehouse' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setMode('warehouse')}
          >
            Warehouse
          </button>
        </div>
      </div>

      {err && <div className="notice err">{err}</div>}
      {msg && <div className="notice ok">{msg}</div>}

      <form onSubmit={(e) => void handleSubmit(e)}>
        {mode === 'pharmacy' ? (
          <>
            <label>Legal Name</label>
            <input value={legalName} onChange={(e) => setLegalName(e.target.value)} required />
            <label>Branch Code</label>
            <input value={branchCode} onChange={(e) => setBranchCode(e.target.value)} placeholder="BLR-03" required />
          </>
        ) : (
          <>
            <label>Hub Name</label>
            <input value={hubName} onChange={(e) => setHubName(e.target.value)} required />
            <label>Warehouse Code</label>
            <input value={warehouseCode} onChange={(e) => setWarehouseCode(e.target.value)} placeholder="WH-HYD-COLD-01" required />
            <label>Capacity (Units)</label>
            <input type="number" value={capacityUnits} onChange={(e) => setCapacityUnits(Number(e.target.value) || 1000)} required />
            <label>Cold-Chain (2C-8C)</label>
            <select value={coldChain ? 'true' : 'false'} onChange={(e) => setColdChain(e.target.value === 'true')}>
              <option value="true">Supported</option>
              <option value="false">Ambient Only</option>
            </select>
          </>
        )}
        <label>License Number</label>
        <input value={licenseNumber} onChange={(e) => setLicenseNumber(e.target.value)} placeholder="KA-2026-099" />
        <label>City</label>
        <input value={city} onChange={(e) => setCity(e.target.value)} required />
        <label>Contact Email</label>
        <input type="email" value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} required />
        <label>Password</label>
        <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        <button className="btn btn-primary btn-sm" style={{ marginTop: 10 }} disabled={submitting}>
          {submitting ? 'Submitting...' : `Submit ${mode === 'pharmacy' ? 'Pharmacy' : 'Warehouse'} Registration`}
        </button>
      </form>
    </div>
  );
}