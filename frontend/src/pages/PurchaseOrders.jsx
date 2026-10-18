import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, errorText } from '../api.js';
import { useAuth } from '../auth.jsx';
import Modal from '../components/Modal.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import { money, statusLabel } from '../format.js';

export const BUYER_ROLES = ['ADMIN', 'PROCUREMENT_OFFICER'];
const PO_STATUSES = ['CREATED', 'ISSUED', 'CONFIRMED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CLOSED', 'CANCELLED'];

/** Creates a purchase order from an APPROVED requisition and an ACTIVE supplier. */
function NewPurchaseOrder({ onClose }) {
  const navigate = useNavigate();
  const [requisitions, setRequisitions] = useState([]);
  const [suppliers, setSuppliers] = useState([]);
  const [form, setForm] = useState({ requisitionId: '', supplierId: '', expectedDeliveryDate: '', paymentTerms: '', deliveryAddress: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([
      api.get('/requisitions', { status: 'APPROVED', size: 100 }),
      api.get('/suppliers', { status: 'ACTIVE', size: 100 }),
    ])
      .then(([r, s]) => { setRequisitions(r.content); setSuppliers(s.content); })
      .catch((e) => setError(errorText(e)));
  }, []);

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      const po = await api.post('/purchase-orders', {
        requisitionId: Number(form.requisitionId),
        supplierId: Number(form.supplierId),
        expectedDeliveryDate: form.expectedDeliveryDate || null,
        paymentTerms: form.paymentTerms || null,
        deliveryAddress: form.deliveryAddress || null,
      });
      navigate(`/purchase-orders/${po.id}`);
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <Modal title="New purchase order" onClose={onClose} wide>
      <form className="form" onSubmit={save}>
        <div className="form-grid">
          <label className="wide">Approved requisition *
            <select value={form.requisitionId} onChange={set('requisitionId')} required>
              <option value="">{requisitions.length ? 'Select...' : 'No approved requisitions'}</option>
              {requisitions.map((r) => (
                <option key={r.id} value={r.id}>{r.requisitionNumber} · {r.title} · {money(r.totalAmount)}</option>
              ))}
            </select>
          </label>
          <label className="wide">Supplier *
            <select value={form.supplierId} onChange={set('supplierId')} required>
              <option value="">{suppliers.length ? 'Select...' : 'No active suppliers'}</option>
              {suppliers.map((s) => (
                <option key={s.id} value={s.id}>{s.name} ({s.categories.map((c) => c.name).join(', ')})</option>
              ))}
            </select>
          </label>
          <label>Expected delivery
            <input type="date" value={form.expectedDeliveryDate} onChange={set('expectedDeliveryDate')} />
          </label>
          <label>Payment terms
            <input value={form.paymentTerms} onChange={set('paymentTerms')} maxLength={100} placeholder="e.g. Net 30" />
          </label>
          <label className="wide">Delivery address
            <textarea rows={2} value={form.deliveryAddress} onChange={set('deliveryAddress')} maxLength={1000} />
          </label>
        </div>
        <p className="muted small">The supplier must be active, not non-compliant, and registered for every item category.</p>
        {error && <div className="alert alert-error">{error}</div>}
        <div className="dialog-actions">
          <button type="button" className="btn" onClick={onClose} disabled={busy}>Cancel</button>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Creating...' : 'Create purchase order'}</button>
        </div>
      </form>
    </Modal>
  );
}

export default function PurchaseOrders() {
  const { user } = useAuth();
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [creating, setCreating] = useState(false);

  useEffect(() => {
    api.get('/purchase-orders', { status, page, size: 10 })
      .then((d) => { setData(d); setError(''); })
      .catch((e) => setError(errorText(e)));
  }, [status, page]);

  return (
    <>
      <div className="page-head">
        <h1>Purchase orders</h1>
        {BUYER_ROLES.includes(user.role) && <button className="btn btn-primary" onClick={() => setCreating(true)}>New purchase order</button>}
      </div>

      <div className="toolbar">
        <label>Status
          <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
            <option value="">All</option>
            {PO_STATUSES.map((s) => <option key={s} value={s}>{statusLabel(s)}</option>)}
          </select>
        </label>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {!data && !error && <p className="muted">Loading...</p>}
      {data && (
        <div className="card">
          {data.content.length === 0 ? <p className="muted">No purchase orders found.</p> : (
            <table>
              <thead>
                <tr><th>PO number</th><th>Requisition</th><th>Supplier</th><th>Status</th><th>Order date</th><th className="num">Total</th><th className="num">Received</th></tr>
              </thead>
              <tbody>
                {data.content.map((p) => (
                  <tr key={p.id}>
                    <td><Link to={`/purchase-orders/${p.id}`}>{p.poNumber}</Link></td>
                    <td>{p.requisitionNumber}</td>
                    <td>{p.supplierName}</td>
                    <td><StatusBadge status={p.status} /></td>
                    <td>{p.orderDate}</td>
                    <td className="num">{money(p.totalAmount)}</td>
                    <td className="num">{p.fulfillmentPercent}%</td>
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
      {creating && <NewPurchaseOrder onClose={() => setCreating(false)} />}
    </>
  );
}
