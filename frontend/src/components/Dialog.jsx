import { useState } from 'react';
import { errorText } from '../api.js';

/**
 * A small pop-up that asks for one piece of text (a comment or a reason) and then runs an action.
 * If the action fails, the error is shown inside the dialog and nothing closes.
 */
export default function Dialog({ title, label, required = false, initial = '', confirmText = 'Confirm', danger = false, onConfirm, onCancel }) {
  const [text, setText] = useState(initial);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    if (required && !text.trim()) {
      setError('This field is required.');
      return;
    }
    setBusy(true);
    setError('');
    try {
      await onConfirm(text.trim());
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <div className="overlay" onClick={onCancel}>
      <form className="dialog" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h3>{title}</h3>
        <label>
          {label}{required && ' *'}
          <textarea rows={4} value={text} onChange={(e) => setText(e.target.value)} autoFocus />
        </label>
        {error && <div className="alert alert-error">{error}</div>}
        <div className="dialog-actions">
          <button type="button" className="btn" onClick={onCancel} disabled={busy}>Cancel</button>
          <button className={`btn ${danger ? 'btn-danger' : 'btn-primary'}`} disabled={busy}>
            {busy ? 'Please wait...' : confirmText}
          </button>
        </div>
      </form>
    </div>
  );
}
