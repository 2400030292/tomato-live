export default function RiderPanel({
  actors,
  order,
  offerId,
  accepted,
  onPollOffers,
  onAcceptOffer,
  onUpdateStatus
}) {
  return (
    <section className="card">
      <h3>🛵 Rider — Arjun</h3>
      <div className="metric">
        <span>Rider ID</span>
        <strong>{actors ? `${actors.riders[0].id.slice(0, 8)}...` : '—'}</strong>
      </div>
      <div className="metric">
        <span>Pending Offer</span>
        <strong>{offerId ? `${offerId.slice(0, 8)}...` : 'None'}</strong>
      </div>
      <button className="btn-sec" onClick={onPollOffers} disabled={!order}>
        Check Offers
      </button>
      <button className="btn-green" onClick={onAcceptOffer} disabled={!offerId || accepted}>
        Accept Offer
      </button>
      <button onClick={() => onUpdateStatus('PICKED_UP')} disabled={!accepted}>
        Mark PICKED UP
      </button>
      <button className="btn-green" onClick={() => onUpdateStatus('DELIVERED')} disabled={!accepted}>
        Mark DELIVERED
      </button>
    </section>
  );
}
