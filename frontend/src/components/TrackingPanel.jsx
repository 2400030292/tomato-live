const STEPS = ['PLACED', 'ACCEPTED', 'READY', 'PICKED_UP', 'DELIVERED'];

export default function TrackingPanel({ order, tracking }) {
  const currentStatus = tracking?.status || order?.status;
  const activeIndex = STEPS.indexOf(currentStatus);

  return (
    <section className="card">
      <h3>📍 Live Order Tracking (SSE)</h3>
      <div className="stepper">
        {STEPS.map((step, i) => (
          <div key={step} className={`step ${i <= activeIndex ? 'active' : ''}`}>
            {step.replace('_', ' ')}
          </div>
        ))}
      </div>
      <div className="grid">
        <div className="metric">
          <span>Order ID</span>
          <strong>{order ? `${order.id.slice(0, 8)}...` : '—'}</strong>
        </div>
        <div className="metric">
          <span>Total</span>
          <strong>{order ? `₹${order.total}` : '—'}</strong>
        </div>
        <div className="metric">
          <span>Rider Location</span>
          <strong>
            {tracking?.riderLat
              ? `${tracking.riderLat.toFixed(4)}, ${tracking.riderLng.toFixed(4)}`
              : 'Waiting...'}
          </strong>
        </div>
        <div className="metric">
          <span>Live ETA</span>
          <strong>{tracking?.etaMinutes >= 0 ? `${tracking.etaMinutes} mins` : '—'}</strong>
        </div>
      </div>
    </section>
  );
}
