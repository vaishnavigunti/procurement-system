import { useState } from 'react';
import { api, errorText } from '../api.js';
import { ANALYTICS_ROLES, useAuth } from '../auth.jsx';

// "analytics" reports are for managers, heads, procurement, finance and admin; the two lists are open to everyone
// (the backend still limits each person to what they may see).
const REPORTS = [
  { type: 'SPEND_BY_DEPARTMENT', title: 'Spend by department', text: 'Purchase order spend against each department budget.', analytics: true },
  { type: 'SPEND_BY_CATEGORY', title: 'Spend by category', text: 'What was bought, grouped by category.', analytics: true },
  { type: 'SPEND_BY_SUPPLIER', title: 'Spend by supplier', text: 'Orders, spend, rating and compliance per supplier.', analytics: true },
  { type: 'MONTHLY_SPEND', title: 'Monthly spend', text: 'Twelve months of spend. Uses the year of the "From" date.', analytics: true },
  { type: 'APPROVER_PERFORMANCE', title: 'Approver performance', text: 'Decisions and approximate response time per approver role.', analytics: true },
  { type: 'REQUISITIONS', title: 'Requisitions', text: 'List of requisitions you are allowed to see.', analytics: false },
  { type: 'PURCHASE_ORDERS', title: 'Purchase orders', text: 'List of purchase orders you are allowed to see.', analytics: false },
];

export default function Reports() {
  const { user } = useAuth();
  const [format, setFormat] = useState('PDF');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [busyType, setBusyType] = useState('');
  const [error, setError] = useState('');

  const visible = REPORTS.filter((r) => !r.analytics || ANALYTICS_ROLES.includes(user.role));

  const download = async (type) => {
    setBusyType(type);
    setError('');
    try {
      await api.download(`/reports/${type}`, { format, from, to });
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusyType('');
    }
  };

  return (
    <>
      <h1>Reports</h1>
      <div className="toolbar">
        <label>Format
          <select value={format} onChange={(e) => setFormat(e.target.value)}>
            <option value="PDF">PDF</option>
            <option value="EXCEL">Excel (.xlsx)</option>
          </select>
        </label>
        <label>From<input type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
        <label>To<input type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label>
      </div>
      <p className="muted small">The dates apply to the spend reports. Cancelled purchase orders are never counted as spend.</p>
      {error && <div className="alert alert-error">{error}</div>}

      <div className="grid two">
        {visible.map((r) => (
          <div className="card report-card" key={r.type}>
            <div>
              <h3>{r.title}</h3>
              <p className="muted">{r.text}</p>
            </div>
            <button className="btn btn-primary" onClick={() => download(r.type)} disabled={busyType !== ''}>
              {busyType === r.type ? 'Preparing...' : `Download ${format === 'PDF' ? 'PDF' : 'Excel'}`}
            </button>
          </div>
        ))}
      </div>
    </>
  );
}
