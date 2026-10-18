import { useEffect, useRef, useState } from 'react';
import { api, errorText } from '../api.js';

/** Floating procurement assistant. Talks to POST /chatbot/ask; the backend decides what the user may see. */
export default function Chatbot() {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([
    { from: 'bot', text: 'Hi! Ask me how procurement works, or the status of a requisition (PR-...) or purchase order (PO-...).' },
  ]);
  const [suggestions, setSuggestions] = useState([]);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const endRef = useRef(null);

  useEffect(() => {
    api.get('/chatbot/suggestions').then(setSuggestions).catch(() => setSuggestions([]));
  }, []);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, open]);

  const ask = async (question) => {
    const message = question.trim();
    if (!message || busy) return;
    setMessages((m) => [...m, { from: 'me', text: message }]);
    setText('');
    setBusy(true);
    try {
      const answer = await api.post('/chatbot/ask', { message });
      setMessages((m) => [...m, { from: 'bot', text: answer.reply }]);
      if (answer.suggestions?.length) setSuggestions(answer.suggestions);
    } catch (error) {
      setMessages((m) => [...m, { from: 'bot', text: 'Sorry, I could not answer: ' + errorText(error), error: true }]);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      {!open && (
        <button className="chat-fab" onClick={() => setOpen(true)} aria-label="Open assistant">
          Ask assistant
        </button>
      )}
      {open && (
        <section className="chat-window" aria-label="Procurement assistant">
          <header>
            <strong>Procurement assistant</strong>
            <button className="chat-close" onClick={() => setOpen(false)} aria-label="Close assistant">×</button>
          </header>
          <div className="chat-messages">
            {messages.map((m, i) => (
              <div key={i} className={`bubble ${m.from}${m.error ? ' error' : ''}`}>{m.text}</div>
            ))}
            {busy && <div className="bubble bot">Thinking...</div>}
            <div ref={endRef} />
          </div>
          <div className="chat-chips">
            {suggestions.map((s) => (
              <button key={s} onClick={() => ask(s)} disabled={busy}>{s}</button>
            ))}
          </div>
          <form onSubmit={(e) => { e.preventDefault(); ask(text); }}>
            <input
              value={text}
              onChange={(e) => setText(e.target.value)}
              placeholder="Type your question..."
              maxLength={500}
            />
            <button className="btn btn-primary" disabled={busy || !text.trim()}>Send</button>
          </form>
        </section>
      )}
    </>
  );
}
