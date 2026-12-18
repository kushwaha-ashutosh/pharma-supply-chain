import type { UserRole } from '../types/pharma';

export interface ApiCallContext {
  role: UserRole;
  onCorrelationId?: (correlationId: string) => void;
  onInspect?: (label: string, payload: unknown) => void;
}

export function extractList<T>(data: unknown): T[] {
  if (Array.isArray(data)) return data as T[];
  if (data && typeof data === 'object') {
    const obj = data as { content?: unknown; batches?: unknown };
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.batches)) return obj.batches as T[];
  }
  return [];
}

export async function apiRequest<T>(
  path: string,
  ctx: ApiCallContext,
  options: RequestInit = {}
): Promise<T> {
  const headers = new Headers(options.headers || {});
  headers.set('Accept', 'application/json');
  headers.set('X-User-Role', ctx.role);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const res = await fetch(path, { ...options, headers });

  const corr = res.headers.get('X-Correlation-Id');
  if (corr && ctx.onCorrelationId) {
    ctx.onCorrelationId(corr);
  }

  const raw = await res.text();
  let parsed: unknown = null;
  try {
    parsed = raw ? JSON.parse(raw) : null;
  } catch {
    parsed = raw;
  }

  if (ctx.onInspect) {
    ctx.onInspect(`${options.method || 'GET'} ${path} (${res.status})`, parsed);
  }

  if (!res.ok) {
    const errMsg =
      parsed && typeof parsed === 'object' && 'error' in parsed && typeof (parsed as { error: unknown }).error === 'string'
        ? (parsed as { error: string }).error
        : typeof parsed === 'string' && parsed
          ? parsed
          : JSON.stringify(parsed);
    throw new Error(`HTTP ${res.status}: ${errMsg}`);
  }

  return parsed as T;
}