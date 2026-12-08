import { useEffect, useState } from 'react';
import { api, errorText } from '../api.js';
import { dateTime, statusLabel } from '../format.js';

const ENTITY_TYPES = ['REQUISITION', 'PURCHASE_ORDER', 'SUPPLIER', 'USER', 'DEPARTMENT', 'CATEGORY', 'APPROVAL_WORKFLOW', 'CHATBOT'];
const ACTIONS = ['CREATED', 'UPDATED', 'STATUS_CHANGED', 'SUBMITTED', 'APPROVED', 'REJECTED', 'RETURNED', 'CANCELLED',
  'ISSUED', 'CONFIRMED', 'RECEIVED', 'CLOSED', 'LOGIN', 'CHATBOT_UNANSWERED'];

/** Admin-only trail of who did what. The backend refuses everyone else. */
export default function AuditLog() {
  const [entityType, setEntityType] = useState('');
  const [action, setAction] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/audit-logs', { entityType, action, page, size: 20 })
      .then((d) => { setData(d); setError(''); })
      .catch((e) => setError(errorText(e)));
  }, [entityType, action, page]);

  return (
    <>
      <h1>Audit log</h1>
      <div className="toolbar">
        <label>Record type
          <select value={entityType} onChange={(e) => { setEntityType(e.target.value); setPage(0); }}>
            <option value="">All</option>
            {ENTITY_TYPES.map((t) => <option key={t} value={t}>{statusLabel(t)}</option>)}
          </select>
        </label>
        <label>Action
          <select value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }}>
            <option value="">All</option>
            {ACTIONS.map((a) => <option key={a} value={a}>{statusLabel(a)}</option>)}
          </select>
        </label>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {!data && !error && <p className="muted">Loading...</p>}
      {data && (
        <div className="card">
          {data.content.length === 0 ? <p className="muted">No entries.</p> : (
            <table>
              <thead><tr><th>When</th><th>Type</th><th className="num">Record id</th><th>Action</th><th className="num">By user id</th><th>Details</th></tr></thead>
              <tbody>
                {data.content.map((a) => (
                  <tr key={a.id}>
                    <td className="nowrap">{dateTime(a.createdAt)}</td>
                    <td>{statusLabel(a.entityType)}</td>
                    <td className="num">{a.entityId}</td>
                    <td>{statusLabel(a.action)}</td>
                    <td className="num">{a.performedBy ?? '—'}</td>
                    <td>{a.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <div className="pager">
            <button className="btn" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
            <span>Page {data.page + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} entries</span>
            <button className="btn" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
          </div>
        </div>
      )}
    </>
  );
}
