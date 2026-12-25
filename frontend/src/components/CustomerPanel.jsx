import { useState } from 'react';

export default function CustomerPanel({ actors, onPlaceOrder }) {
  const [itemName, setItemName] = useState('Hyderabadi Biryani');
  const [quantity, setQuantity] = useState(1);
  const [unitPrice, setUnitPrice] = useState(250);

  function handleSubmit(e) {
    e.preventDefault();
    onPlaceOrder({ itemName, quantity: Number(quantity), unitPrice: Number(unitPrice) });
  }

  return (
    <section className="card">
      <h3>🛒 Customer — Place Order</h3>
      <form onSubmit={handleSubmit}>
        <label>Food Item</label>
        <input value={itemName} onChange={(e) => setItemName(e.target.value)} required />

        <label>Quantity</label>
        <input type="number" min="1" value={quantity} onChange={(e) => setQuantity(e.target.value)} required />

        <label>Unit Price (₹)</label>
        <input type="number" min="1" value={unitPrice} onChange={(e) => setUnitPrice(e.target.value)} required />

        <button type="submit" disabled={!actors}>Place Order</button>
      </form>
    </section>
  );
}
