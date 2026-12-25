import { useEffect, useRef, useState } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE || 'https://tomato-live-production-f85c2cdb.up.railway.app';
const STEPS = ['PLACED', 'ACCEPTED', 'READY', 'PICKED_UP', 'DELIVERED'];

const MENU = [
  {
    id: 1,
    name: 'Margherita DOP',
    price: 18.5,
    desc: 'San Marzano tomatoes, fior di latte mozzarella, fresh sweet basil.',
    img: 'https://images.unsplash.com/photo-1574071318508-1cdbab80d002?auto=format&fit=crop&w=600&q=80'
  },
  {
    id: 2,
    name: 'Burrata & Heirloom',
    price: 14.0,
    desc: 'Creamy Pugliese burrata, vine-ripened heirloom tomatoes, cold-pressed olive oil.',
    img: 'https://images.unsplash.com/photo-1608897013039-887f21d8c804?auto=format&fit=crop&w=600&q=80'
  },
  {
    id: 3,
    name: 'Rigatoni alla Vodka',
    price: 21.0,
    desc: 'Bronze-die rigatoni, Calabrian chili tomato cream, aged Parmigiano-Reggiano.',
    img: 'https://images.unsplash.com/photo-1621996346565-e3dbc646d9a9?auto=format&fit=crop&w=600&q=80'
  },
  {
    id: 4,
    name: 'Tiramisu Classico',
    price: 10.0,
    desc: 'Espresso-soaked savoiardi, whipped mascarpone cream, bitter Valrhona cocoa.',
    img: 'https://images.unsplash.com/photo-1571877227200-a0d98ea607e9?auto=format&fit=crop&w=600&q=80'
  }
];

export default function App() {
  const [session, setSession] = useState(null); // { token, actorId, role, email }
  const [email, setEmail] = useState('customer');
  const [password, setPassword] = useState('1234');
  const [authError, setAuthError] = useState('');
  const [actors, setActors] = useState(null);
  const [cart, setCart] = useState([{ ...MENU[0], qty: 1 }]);
  const [order, setOrder] = useState(null);
  const [tracking, setTracking] = useState(null);
  const [offerId, setOfferId] = useState(null);
  const [accepted, setAccepted] = useState(false);
  const [question, setQuestion] = useState('Where is my order?');
  const [aiAnswer, setAiAnswer] = useState('Place an order to ask AI Support about your live status or ETA.');
  const evtRef = useRef(null);

  useEffect(() => () => evtRef.current?.close(), []);

  async function handleLogin(e) {
    e.preventDefault();
    setAuthError('');
    try {
      const res = await fetch(`${API_BASE}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password })
      });
      if (!res.ok) {
        setAuthError('Invalid credentials. Use customer / restaurant / rider with password 1234.');
        return;
      }
      const data = await res.json();
      setSession({ token: data.token, actorId: data.actorId, role: data.role.toLowerCase(), email });
    } catch {
      setAuthError('Unable to reach backend.');
    }
  }

  function handleSignOut() {
    evtRef.current?.close();
    setSession(null);
    setOrder(null);
    setTracking(null);
    setOfferId(null);
    setAccepted(false);
  }

  async function ensureActors() {
    if (actors) return actors;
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
    return data;
  }

  function addToCart(item) {
    setCart((prev) => {
      const existing = prev.find((i) => i.id === item.id);
      if (existing) return prev.map((i) => (i.id === item.id ? { ...i, qty: i.qty + 1 } : i));
      return [...prev, { ...item, qty: 1 }];
    });
  }

  async function placeOrder() {
    const a = await ensureActors();
    const res = await fetch(`${API_BASE}/api/orders`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${a.customers[0].token}`,
        'Idempotency-Key': `ui-${Date.now()}`
      },
      body: JSON.stringify({
        restaurantId: a.restaurants[0].id,
        deliveryLat: 12.9800,
        deliveryLng: 77.6000,
        items: cart.map((c) => ({ name: c.name, quantity: c.qty, unitPrice: c.price }))
      })
    });
    const created = await res.json();
    setOrder(created);
    setOfferId(null);
    setAccepted(false);
    if (evtRef.current) evtRef.current.close();
    const es = new EventSource(`${API_BASE}/api/orders/${created.id}/track`);
    es.addEventListener('tracking', (ev) => setTracking(JSON.parse(ev.data)));
    evtRef.current = es;
  }

  async function markReady() {
    await fetch(`${API_BASE}/api/orders/${order.id}/status`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${actors.restaurants[0].token}` },
      body: JSON.stringify({ status: 'READY' })
    });
  }

  async function pollOffers() {
    const res = await fetch(`${API_BASE}/api/riders/${actors.riders[0].id}/offers`, {
      headers: { Authorization: `Bearer ${actors.riders[0].token}` }
    });
    const data = await res.json();
    if (data.offers?.length) setOfferId(data.offers[0].offer_id);
  }

  async function acceptOffer() {
    await fetch(`${API_BASE}/api/riders/${actors.riders[0].id}/offers/${offerId}/accept`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${actors.riders[0].token}` }
    });
    setAccepted(true);
  }

  async function updateRiderStatus(status) {
    await fetch(`${API_BASE}/api/orders/${order.id}/status`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${actors.riders[0].token}` },
      body: JSON.stringify({ status })
    });
  }

  async function askSupport(q = question) {
    if (!order || !actors) return;
    const res = await fetch(`${API_BASE}/api/support/ask`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${actors.customers[0].token}` },
      body: JSON.stringify({ orderId: order.id, question: q })
    });
    const data = await res.json();
    setAiAnswer(data.answer);
  }

  const total = cart.reduce((s, i) => s + i.price * i.qty, 0).toFixed(2);
  const currentStatus = tracking?.status || order?.status;
  const activeIdx = STEPS.indexOf(currentStatus);

  if (!session) {
    return (
      <div className="min-h-screen flex flex-col">
        <header className="bg-card border-b border-border px-6 h-16 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <span className="w-8 h-8 rounded-full bg-primary text-white flex items-center justify-center font-bold">🍅</span>
            <span className="font-headline text-xl">Tomato Live</span>
          </div>
          <a href={`${API_BASE}/docs`} target="_blank" rel="noreferrer" className="font-mono text-xs bg-[#9AF3B3] text-[#066D3A] px-3 py-1 rounded-full">
            ● API CONNECTED
          </a>
        </header>

        <main className="flex-1 flex items-center justify-center p-6">
          <div className="bg-card border border-border rounded-xl p-8 w-full max-w-md shadow-sm">
            <h1 className="font-headline text-2xl mb-1">Sign In to Tomato Live</h1>
            <p className="text-sm text-muted mb-5">Default credentials: role name (<code>customer</code>, <code>restaurant</code>, <code>rider</code>) &amp; password <code>1234</code></p>

            <div className="grid grid-cols-3 gap-2 mb-5">
              {['customer', 'restaurant', 'rider'].map((r) => (
                <button key={r} type="button" onClick={() => { setEmail(r); setPassword('1234'); }} className="py-1.5 rounded border border-border text-xs font-semibold capitalize hover:bg-[#F5F3EF]">
                  {r}
                </button>
              ))}
            </div>

            <form onSubmit={handleLogin} className="flex flex-col gap-3">
              <div>
                <label className="block text-xs font-semibold mb-1">Username / Role</label>
                <input value={email} onChange={(e) => setEmail(e.target.value)} className="w-full px-3 py-2 rounded-lg border border-border text-sm" required />
              </div>
              <div>
                <label className="block text-xs font-semibold mb-1">Password</label>
                <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} className="w-full px-3 py-2 rounded-lg border border-border text-sm" required />
              </div>
              {authError && <div className="text-xs text-primary">{authError}</div>}
              <button type="submit" className="w-full py-2.5 rounded-lg bg-primary text-white font-semibold hover:bg-primary-hover mt-2">
                Sign In with JWT
              </button>
            </form>
          </div>
        </main>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex flex-col">
      <header className="sticky top-0 z-30 bg-card border-b border-border px-6 h-16 flex items-center justify-between">
        <div className="flex items-center gap-2.5">
          <span className="w-8 h-8 rounded-full bg-primary text-white flex items-center justify-center font-bold">🍅</span>
          <span className="font-headline text-xl">Tomato Live</span>
        </div>

        <div className="flex items-center gap-3">
          <span className="font-mono text-xs bg-[#EFEEEA] px-3 py-1 rounded-full capitalize">
            {session.role}
          </span>
          <button onClick={handleSignOut} className="px-3 py-1.5 rounded-lg border border-border text-xs font-semibold hover:bg-[#F5F3EF]">
            Sign Out
          </button>
        </div>
      </header>

      <main className="max-w-7xl w-full mx-auto p-6 grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 flex flex-col gap-6">
          {session.role === 'customer' && (
            <>
              <div className="bg-card border border-border rounded-xl p-6">
                <div className="mb-4">
                  <h2 className="font-headline text-2xl">Osteria Pomodoro <span className="text-xs font-mono bg-[#9AF3B3] text-[#066D3A] px-2 py-0.5 rounded-full ml-2">OPEN</span></h2>
                  <p className="text-sm text-muted">Wood-Fired Neapolitan Pizza &amp; Handmade Pasta · 4.9 ★ · 15–25 min</p>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  {MENU.map((item) => (
                    <div key={item.id} className="border border-border rounded-lg overflow-hidden flex flex-col justify-between bg-surface">
                      <img src={item.img} alt={item.name} className="w-full h-36 object-cover" />
                      <div className="p-4 flex-1 flex flex-col justify-between">
                        <div>
                          <div className="flex justify-between font-semibold mb-1">
                            <span>{item.name}</span>
                            <span>${item.price.toFixed(2)}</span>
                          </div>
                          <p className="text-xs text-muted mb-3">{item.desc}</p>
                        </div>
                        <button onClick={() => addToCart(item)} className="w-full py-2 rounded border border-border bg-card text-sm font-semibold hover:bg-[#F5F3EF]">
                          + Add to Order
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              <div className="bg-card border border-border rounded-xl p-5 flex flex-col sm:flex-row items-center justify-between gap-4">
                <div>
                  <div className="font-semibold">{cart.reduce((s, i) => s + i.qty, 0)} items in basket</div>
                  <div className="text-xs text-muted">{cart.map((c) => `${c.qty}× ${c.name}`).join(', ')}</div>
                </div>
                <button onClick={placeOrder} className="px-6 py-2.5 rounded-lg bg-primary text-white font-semibold hover:bg-primary-hover">
                  Place Order · ${total}
                </button>
              </div>
            </>
          )}

          {session.role === 'restaurant' && (
            <div className="bg-card border border-border rounded-xl p-6">
              <h2 className="font-headline text-2xl mb-2">Kitchen Dispatch — Osteria Pomodoro</h2>
              <p className="text-sm text-muted mb-4">Mark incoming orders READY to enqueue them into Redis Streams for nearest-rider assignment.</p>
              <div className="p-4 rounded-lg bg-surface border border-border flex justify-between items-center">
                <div>
                  <div className="font-mono text-xs text-muted">ORDER {order ? order.id.slice(0, 8) : 'NONE'}</div>
                  <div className="font-semibold">Status: {currentStatus || 'Waiting for customer order'}</div>
                </div>
                <button onClick={markReady} disabled={!order} className="px-5 py-2.5 rounded-lg bg-primary text-white font-semibold disabled:opacity-40">
                  Mark READY (Dispatch)
                </button>
              </div>
            </div>
          )}

          {session.role === 'rider' && (
            <div className="bg-card border border-border rounded-xl p-6 flex flex-col gap-4">
              <div>
                <h2 className="font-headline text-2xl">Rider Console — Marco Rossi</h2>
                <p className="text-sm text-muted">Poll 30-second offers, accept atomically, and update delivery status.</p>
              </div>
              <div className="flex flex-wrap gap-3">
                <button onClick={pollOffers} disabled={!order} className="px-4 py-2 rounded-lg border border-border font-semibold disabled:opacity-40">Check Offers</button>
                <button onClick={acceptOffer} disabled={!offerId || accepted} className="px-4 py-2 rounded-lg bg-[#066D3A] text-white font-semibold disabled:opacity-40">Accept Offer</button>
                <button onClick={() => updateRiderStatus('PICKED_UP')} disabled={!accepted} className="px-4 py-2 rounded-lg bg-primary text-white font-semibold disabled:opacity-40">Mark PICKED UP</button>
                <button onClick={() => updateRiderStatus('DELIVERED')} disabled={!accepted} className="px-4 py-2 rounded-lg bg-[#066D3A] text-white font-semibold disabled:opacity-40">Mark DELIVERED</button>
              </div>
            </div>
          )}
        </div>

        <div className="lg:col-span-5 flex flex-col gap-6">
          <div className="bg-card border border-border rounded-xl p-6">
            <div className="flex justify-between items-start mb-4">
              <div>
                <div className="font-mono text-xs text-muted">ORDER {order ? `#${order.id.slice(0, 8)}` : '—'} · SSE STREAM</div>
                <h3 className="font-headline text-xl">{currentStatus || 'Ready to order'}</h3>
              </div>
              <div className="text-right">
                <div className="font-headline text-2xl text-primary">{tracking?.etaMinutes >= 0 ? `${tracking.etaMinutes} min` : '—'}</div>
                <div className="text-xs text-muted">LIVE ETA</div>
              </div>
            </div>
            <div className="grid grid-cols-5 gap-1.5 mb-4">
              {STEPS.map((s, i) => (
                <div key={s} className={`text-center py-1.5 rounded text-[10px] font-mono font-semibold ${i <= activeIdx ? 'bg-primary text-white' : 'bg-[#EFEEEA] text-muted'}`}>
                  {s.replace('_', ' ')}
                </div>
              ))}
            </div>
            <div className="text-xs font-mono text-muted bg-surface p-3 rounded border border-border">
              Rider GPS: {tracking?.riderLat ? `${tracking.riderLat.toFixed(4)}, ${tracking.riderLng.toFixed(4)}` : 'Waiting for assignment...'}
            </div>
          </div>

          <div className="bg-card border border-border rounded-xl p-6">
            <h3 className="font-headline text-lg mb-1">Ask AI Support</h3>
            <p className="text-xs text-muted mb-3">Grounded in live order &amp; rider telemetry</p>
            <div className="flex gap-2 mb-3">
              <button onClick={() => askSupport('Where is my order?')} disabled={!order} className="text-xs px-3 py-1 rounded-full border border-border bg-surface">"Where is my order?"</button>
              <button onClick={() => askSupport('Why is it late?')} disabled={!order} className="text-xs px-3 py-1 rounded-full border border-border bg-surface">"Why is it late?"</button>
            </div>
            <div className="bg-surface border border-border rounded-lg p-3 text-sm mb-3 min-h-[64px]">{aiAnswer}</div>
            <div className="flex gap-2">
              <input value={question} onChange={(e) => setQuestion(e.target.value)} className="flex-1 px-3 py-2 rounded-lg border border-border text-sm" />
              <button onClick={() => askSupport()} disabled={!order} className="px-4 py-2 rounded-lg bg-primary text-white text-sm font-semibold disabled:opacity-40">Ask</button>
            </div>
          </div>
        </div>
      </main>
    </div>
  );
}
