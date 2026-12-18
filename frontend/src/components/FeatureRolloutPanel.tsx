import { useCallback, useEffect, useState } from 'react';

export interface FeatureFlagItem {
  key: string;
  name: string;
  description: string;
  enabled: boolean;
  rolloutPercentage: number;
  allowedRoles: string[];
  updatedAt?: string;
  updatedBy?: string;
}

interface Props {
  role: string;
  onInspect?: (endpoint: string, payload: unknown) => void;
}

export function FeatureRolloutPanel({ role, onInspect }: Props) {
  const [flags, setFlags] = useState<FeatureFlagItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [busyKey, setBusyKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const isAdmin = role === 'ADMIN';

  const loadFlags = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/gateway/features', {
        headers: { 'X-User-Role': role },
      });
      const data = await res.json();
      onInspect?.('GET /gateway/features', data);
      if (!res.ok) {
        throw new Error(data?.error || `HTTP ${res.status}`);
      }
      setFlags(Array.isArray(data?.features) ? data.features : []);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setLoading(false);
    }
  }, [role, onInspect]);

  useEffect(() => {
    void loadFlags();
  }, [loadFlags]);

  async function patchFlag(key: string, body: { enabled?: boolean; rolloutPercentage?: number }) {
    setBusyKey(key);
    setStatusMsg(null);
    setError(null);
    try {
      const res = await fetch(`/gateway/features/${encodeURIComponent(key)}`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          'X-User-Role': role,
        },
        body: JSON.stringify(body),
      });
      const data = await res.json();
      onInspect?.(`PATCH /gateway/features/${key}`, data);
      if (!res.ok) {
        throw new Error(data?.error || `HTTP ${res.status}`);
      }
      setFlags((prev) => prev.map((f) => (f.key === key ? data : f)));
      setStatusMsg(`Updated "${key}" (${data.enabled ? 'ENABLED' : 'DISABLED'} · ${data.rolloutPercentage}% rollout).`);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusyKey(null);
    }
  }

  async function handleReset() {
    setBusyKey('__reset__');
    setStatusMsg(null);
    setError(null);
    try {
      const res = await fetch('/gateway/features/reset', {
        method: 'POST',
        headers: { 'X-User-Role': role },
      });
      const data = await res.json();
      onInspect?.('POST /gateway/features/reset', data);
      if (!res.ok) {
        throw new Error(data?.error || `HTTP ${res.status}`);
      }
      setFlags(Array.isArray(data?.features) ? data.features : []);
      setStatusMsg('Reset all feature flags to default 100% rollout.');
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusyKey(null);
    }
  }

  return (
    <section className="card">
      <div className="card-head">
        <div>
          <h2>Feature &amp; Rollout Control (:8085 Control Tower)</h2>
          <p className="muted" style={{ margin: '4px 0 0', fontSize: '0.84rem' }}>
            Centrally govern feature toggles and rollout percentages before or while promoting changes to the
            Operational App (:8086 / :8087).
          </p>
        </div>
        <div className="inline-actions">
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => void loadFlags()} disabled={loading}>
            {loading ? 'Loading…' : 'Refresh Flags'}
          </button>
          <button
            type="button"
            className="btn btn-warn btn-sm"
            disabled={!isAdmin || busyKey === '__reset__'}
            onClick={() => void handleReset()}
          >
            Reset Defaults
          </button>
        </div>
      </div>

      {!isAdmin && (
        <div className="notice">
          Switch role to <strong>Admin</strong> in the top bar to toggle feature flags or adjust rollout percentages.
        </div>
      )}
      {error && <div className="notice err">{error}</div>}
      {statusMsg && <div className="notice ok">{statusMsg}</div>}

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Feature Key</th>
              <th>Description</th>
              <th>Roles</th>
              <th>Rollout %</th>
              <th>State &amp; Controls</th>
            </tr>
          </thead>
          <tbody>
            {flags.length === 0 ? (
              <tr>
                <td colSpan={5} className="muted">
                  No feature flags loaded.
                </td>
              </tr>
            ) : (
              flags.map((f) => (
                <tr key={f.key}>
                  <td>
                    <strong>{f.name}</strong>
                    <div className="mono muted">{f.key}</div>
                  </td>
                  <td>{f.description}</td>
                  <td className="mono">{f.allowedRoles.join(', ')}</td>
                  <td>
                    <div className="inline-actions">
                      <input
                        type="number"
                        min={0}
                        max={100}
                        step={5}
                        className="compact-input"
                        aria-label={`Rollout percentage for ${f.name}`}
                        disabled={!isAdmin || busyKey === f.key}
                        value={f.rolloutPercentage}
                        onChange={(e) => {
                          const pct = Math.max(0, Math.min(100, Number(e.target.value) || 0));
                          setFlags((prev) =>
                            prev.map((item) => (item.key === f.key ? { ...item, rolloutPercentage: pct } : item))
                          );
                        }}
                      />
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        disabled={!isAdmin || busyKey === f.key}
                        onClick={() => void patchFlag(f.key, { rolloutPercentage: f.rolloutPercentage })}
                      >
                        Apply %
                      </button>
                    </div>
                  </td>
                  <td>
                    <div className="inline-actions">
                      <span className={`badge ${f.enabled ? 'b-cold' : 'b-warn'}`}>
                        {f.enabled ? 'ENABLED' : 'DISABLED'}
                      </span>
                      <button
                        type="button"
                        className={`btn btn-sm ${f.enabled ? 'btn-warn' : 'btn-primary'}`}
                        disabled={!isAdmin || busyKey === f.key}
                        onClick={() => void patchFlag(f.key, { enabled: !f.enabled })}
                      >
                        {busyKey === f.key ? 'Saving…' : f.enabled ? 'Disable' : 'Enable'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </section>
  );
}

export default FeatureRolloutPanel;
