interface SagaStepperProps {
  statusRaw?: string;
}

export function SagaStepper({ statusRaw }: SagaStepperProps) {
  const s = String(statusRaw || '').toUpperCase();
  const cancelled = s.includes('CANCEL') || s.includes('FAIL') || s.includes('REJECT');
  const completed = s.includes('RESERV') || s.includes('SHIP') || s.includes('DELIVER') || s.includes('CONFIRM');

  if (cancelled) {
    return (
      <div className="stepper">
        <span className="step done">1. Order Placed</span>
        <span className="step fail">2. Stock / Credit Check Failed</span>
        <span className="step fail">3. Order Cancelled &amp; Credit Released</span>
      </div>
    );
  }

  if (completed) {
    return (
      <div className="stepper">
        <span className="step done">1. Order Placed</span>
        <span className="step done">2. FEFO Batch &amp; Credit Hold</span>
        <span className="step done">3. Reserved / Fulfilling</span>
      </div>
    );
  }

  return (
    <div className="stepper">
      <span className="step done">1. Order Placed</span>
      <span className="step active">2. FEFO Batch &amp; Credit Hold</span>
      <span className="step">3. Reserved / Fulfilling</span>
    </div>
  );
}

export function StatusBadge({ statusRaw }: SagaStepperProps) {
  const s = String(statusRaw || 'PENDING').toUpperCase();
  if (s.includes('CANCEL') || s.includes('FAIL') || s.includes('REJECT')) {
    return <span className="badge b-err">{s}</span>;
  }
  if (s.includes('RESERV') || s.includes('SHIP') || s.includes('DELIVER') || s.includes('OK') || s.includes('SCHEDULED')) {
    return <span className="badge b-ok">{s}</span>;
  }
  return <span className="badge b-warn">{s}</span>;
}