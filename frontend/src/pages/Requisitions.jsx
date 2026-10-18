import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorText } from '../api.js';
import StatusBadge from '../components/StatusBadge.jsx';
import { money, statusLabel } from '../format.js';

const STATUSES = ['DRAFT', 'PENDING_APPROVAL', 'RETURNED', 'APPROVED', 'REJECTED', 'CANCELLED', 'CONVERTED'];

export default function Requisitions() {
  const [status, setStatus] = useState('');
  const [mine, setMine] = useState(false);
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setError('');
    api.get('/requisitions', { status, mine: mine ? 'true' : '', page, size: 10 })
      .then(setData)
      .catch((e) => setError(errorText(e)));
  }, [status, mine, page]);

  const changeFilter = (setter) => (e) => {
    setter(e.target.type === 'checkbox' ? e.target.checked : e.target.value);
    setPage(0);
  };

  return (
    <>
      <div className="page-head">
        <h1>Requisitions</h1>
        <Link className="btn btn-primary" to="/requisitions/new">New requisition</Link>
      </div>

      <div className="toolbar">
        <label>Status
          <select value={status} onChange={changeFilter(setStatus)}>
            <option value="">All</option>
            {STATUSES.map((s) => <option key={s} value={s}>{statusLabel(s)}</option>)}
          </select>
        </label>
        <label className="check">
          <input type="checkbox" checked={mine} onChange={changeFilter(setMine)} /> Only my requisitions
        </label>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {!data && !error && <p className="muted">Loading...</p>}
      {data && (
        <div className="card">
          {data.content.length === 0 ? <p className="muted">No requisitions found.</p> : (
            <table>
              <thead>
                <tr><th>Number</th><th>Title</th><th>Requester</th><th>Department</th><th>Priority</th><th>Status</th><th className="num">Total</th></tr>
              </thead>
              <tbody>
                {data.content.map((r) => (
                  <tr key={r.id}>
                    <td><Link to={`/requisitions/${r.id}`}>{r.requisitionNumber}</Link></td>
                    <td>{r.title}</td>
                    <td>{r.requesterName}</td>
                    <td>{r.departmentName}</td>
                    <td>{r.priority}</td>
                    <td><StatusBadge status={r.status} /></td>
                    <td className="num">{money(r.totalAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <div className="pager">
            <button className="btn" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
            <span>Page {data.page + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} total</span>
            <button className="btn" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
          </div>
        </div>
      )}
    </>
  );
}
