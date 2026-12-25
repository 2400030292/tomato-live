export default function RestaurantPanel({ actors, order, currentStatus, onMarkReady }) {
  return (
    <section className="card">
      <h3>🍽️ Restaurant — Spice Garden</h3>
      <div className="metric">
        <span>Restaurant ID</span>
        <strong>{actors ? `${actors.restaurants[0].id.slice(0, 8)}...` : '—'}</strong>
      </div>
      <div className="metric">
        <span>Order Status</span>
        <strong>{currentStatus || '—'}</strong>
      </div>
      <button className="btn-sec" onClick={onMarkReady} disabled={!order}>
        Mark Order READY (Dispatch)
      </button>
    </section>
  );
}
