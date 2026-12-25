import { useState } from 'react';

export default function SupportPanel({ order, aiAnswer, onAskSupport }) {
  const [question, setQuestion] = useState('Where is my order?');

  function handleSubmit(e) {
    e.preventDefault();
    onAskSupport(question);
  }

  return (
    <section className="card">
      <h3>🤖 AI Customer Support</h3>
      <form className="chat-form" onSubmit={handleSubmit}>
        <input
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder="Ask about your order..."
        />
        <button type="submit" disabled={!order}>Ask AI</button>
      </form>
      <div className="chat-box">{aiAnswer}</div>
    </section>
  );
}
