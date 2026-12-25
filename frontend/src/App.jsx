import { useEffect, useRef, useState } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE || 'https://tomato-live-production-f85c2cdb.up.railway.app';
const STEPS = ['PLACED', 'ACCEPTED', 'READY', 'PICKED_UP', 'DELIVERED'];

export default function App() {
  const [actors, setActors] = useState(null);
  const [order, setOrder] = useState(null);
  const [tracking, setTracking] = useState(null);
  const [itemName, setItemName] = useState('Hyderabadi Biryani');
  const [quantity, setQuantity] = useState(1);
  const [unitPrice, setUnitPrice] = useState(250);
  const [question, setQuestion] = useState('Where is my order?');
  const [aiAnswer, setAiAnswer] = useState('Place an order to ask AI support about your live status.');
  const [loadingActors, setLoadingActors] = useState(false);
  const evtRef = useRef(null);

  useEffect(() => {
    return () => {
      if (evtRef.current) evtRef.current.close();
    };
  }, []);

  async function spawnActors() {
    setLoadingActors(true);
    try {
      const res = await fetch(`${API_BASE}/api/eval/actors`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ riders: 1, restaurants: 1, customers: 1, near: { lat: 12.9716, lng: 77.5946 }, rider_capacity: 2 })
      });
      const data = await res.json();
      await fetch(`${API_BASE}/api/riders/${data.riders[0].id}/location`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${data.riders[0].token}` },
        body: JSON.stringify({ lat: 12.9720, lng: 77.5950 })
      });
      setActors(data);
    } finally {
      setLoadingActors(false);
    }
  }

  async function placeOrder(e) {
    e.preventDefault();
    if (!actors) return;
    const res = await fetch(`${API_BASE}/api/orders`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${actors.customers[0].token}`,
        'Idempotency-Key': `react-${Date.now()}`
      },
      body: JSON.stringify({
        restaurantId: actors.restaurants[0].id,
        deliveryLat: 12.9800,
        deliveryLng: 77.6000,
        items: [{ name: itemName, quantity: Number(quantity), unitPrice: Number(unitPrice) }]
      })
    });
    const created = await res.json();
    setOrder(created);
    startTracking(created.id);
  }

  function startTracking(orderId) {
    if (evtRef.current) evtRef.current.close();
    const es = new EventSource(`${API_BASE}/api/orders/${orderId}/track`);
    es.addEventListener('tracking', (ev) => {
      setTracking(JSON.parse(ev.data));
    });
    evtRef.current = es;
  }

  async function askSupport(e) {
    e.preventDefault();
    if (!order || !actors) return;
    const res = await fetch(`${API_BASE}/api/support/ask`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${actors.customers[0].token}`
      },
      body: JSON.stringify({ orderId: order.id, question })
    });
    const data = await res.json();
    setAiAnswer(data.answer);
  }

  const currentStatus = tracking?.status || order?.status;
  const activeIndex = STEPS.indexOf(currentStatus);

  return (
    <div className="container">
      <header className="header">
        <div>
          <h1>🍅 Tomato Live</h1>
          <p className="subtitle">Real-Time Order Dispatch &amp; Live Tracking</p>
        </div>
        <a href={`${API_BASE}/docs`} target="_blank" rel="noreferrer">OpenAPI Docs →</a>
      </header>

      <div className="grid">
        <section className="card">
          <h3>1. Place Order</h3>
          <button className="btn-sec" onClick={spawnActors} disabled={loadingActors}>
            {actors ? '✓ Restaurant & Rider Ready' : loadingActors ? 'Initializing...' : 'Initialize Demo Restaurant & Rider'}
          </button>

          <form onSubmit={placeOrder}>
            <label>Food Item</label>
            <input value={itemName} onChange={(e) => setItemName(e.target.value)} required />

            <label>Quantity</label>
            <input type="number" min="1" value={quantity} onChange={(e) => setQuantity(e.target.value)} required />

            <label>Unit Price (₹)</label>
            <input type="number" min="1" value={unitPrice} onChange={(e) => setUnitPrice(e.target.value)} required />

            <button type="submit" disabled={!actors}>Place Order</button>
          </form>
        </section>

        <section className="card">
          <h3>2. Live Order Tracking</h3>
          <div className="stepper">
            {STEPS.map((step, i) => (
              <div key={step} className={`step ${i <= activeIndex ? 'active' : ''}`}>
                {step.replace('_', ' ')}
              </div>
            ))}
          </div>
          <div className="metric"><span>Order ID</span><strong>{order ? `${order.id.slice(0, 8)}...` : '—'}</strong></div>
          <div className="metric"><span>Total</span><strong>{order ? `₹${order.total}` : '—'}</strong></div>
          <div className="metric">
            <span>Rider Location</span>
            <strong>{tracking?.riderLat ? `${tracking.riderLat.toFixed(4)}, ${tracking.riderLng.toFixed(4)}` : 'Waiting for rider...'}</strong>
          </div>
          <div className="metric">
            <span>Live ETA</span>
            <strong>{tracking?.etaMinutes >= 0 ? `${tracking.etaMinutes} mins` : '—'}</strong>
          </div>
          <button
            className="btn-sec"
            style={{ marginTop: '14px' }}
            disabled={!order || currentStatus === 'DELIVERED'}
            onClick={async () => {
              const restToken = actors.restaurants[0].token;
              const riderId = actors.riders[0].id;
              const riderToken = actors.riders[0].token;
              const nextMap = { PLACED: 'ACCEPTED', ACCEPTED: 'READY', READY: 'PICKED_UP', PICKED_UP: 'DELIVERED' };
              const next = nextMap[currentStatus];
              if (!next) return;
              if (next === 'PICKED_UP') {
                const offersRes = await fetch(`${API_BASE}/api/riders/${riderId}/offers`, {
                  headers: { Authorization: `Bearer ${riderToken}` }
                });
                const offersData = await offersRes.json();
                if (offersData.offers?.length) {
                  await fetch(`${API_BASE}/api/riders/${riderId}/offers/${offersData.offers[0].offer_id}/accept`, {
                    method: 'POST', headers: { Authorization: `Bearer ${riderToken}` }
                  });
                }
              }
              await fetch(`${API_BASE}/api/orders/${order.id}/status`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${restToken}` },
                body: JSON.stringify({ status: next })
              });
            }}
          >
            Advance Order Status →
          </button>
        </section>
      </div>

      <section className="card">
        <h3>3. AI Customer Support</h3>
        <form className="chat-form" onSubmit={askSupport}>
          <input value={question} onChange={(e) => setQuestion(e.target.value)} placeholder="Ask about your order..." />
          <button type="submit" disabled={!order}>Ask AI</button>
        </form>
        <div className="chat-box">{aiAnswer}</div>
      </section>
    </div>
  );
}
