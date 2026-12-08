import { useEffect, useState, useCallback } from 'react';
import { api, errorText } from '../api.js';
import { useAuth } from '../auth.jsx';
import Modal from '../components/Modal.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

const SUPPLIER_STATUSES = ['PENDING', 'ACTIVE', 'SUSPENDED', 'BLACKLISTED'];
const COMPLIANCE = ['COMPLIANT', 'UNDER_REVIEW', 'NON_COMPLIANT'];
const MANAGERS = ['ADMIN', 'PROCUREMENT_OFFICER'];

/** Shared footer: error text plus Cancel / Save buttons. */
function FormButtons({ busy, error, onCancel, saveText = 'Save' }) {
  return (
    <>
      {error && <div className="alert alert-error">{error}</div>}
      <div className="dialog-actions">
        <button type="button" className="btn" onClick={onCancel} disabled={busy}>Cancel</button>
        <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving...' : saveText}</button>
      </div>
    </>
  );
}

function SupplierForm({ supplier, categories, onClose, onSaved }) {
  const editing = Boolean(supplier);
  const [form, setForm] = useState({
    name: supplier?.name ?? '', contactPerson: supplier?.contactPerson ?? '', email: supplier?.email ?? '',
    phone: supplier?.phone ?? '', address: supplier?.address ?? '', taxId: supplier?.taxId ?? '',
  });
  const [categoryIds, setCategoryIds] = useState(supplier ? supplier.categories.map((c) => c.id) : []);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));
  const toggle = (id) => setCategoryIds((ids) => (ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id]));

  const save = async (e) => {
    e.preventDefault();
    if (categoryIds.length === 0) {
      setError('Choose at least one category.');
      return;
    }
    setBusy(true);
    setError('');
    const body = {
      name: form.name, contactPerson: form.contactPerson || null, email: form.email || null,
      phone: form.phone || null, address: form.address || null, taxId: form.taxId, categoryIds,
    };
    try {
      if (editing) await api.put(`/suppliers/${supplier.id}`, body);
      else await api.post('/suppliers', body);
      onSaved();
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <Modal title={editing ? `Edit ${supplier.name}` : 'Register supplier'} onClose={onClose} wide>
      <form className="form" onSubmit={save}>
        <div className="form-grid">
          <label className="wide">Name *<input value={form.name} onChange={set('name')} maxLength={200} required /></label>
          <label>Tax ID *<input value={form.taxId} onChange={set('taxId')} maxLength={50} required /></label>
          <label>Contact person<input value={form.contactPerson} onChange={set('contactPerson')} maxLength={150} /></label>
          <label>Email<input type="email" value={form.email} onChange={set('email')} maxLength={150} /></label>
          <label>Phone<input value={form.phone} onChange={set('phone')} maxLength={30} /></label>
          <label className="wide">Address<textarea rows={2} value={form.address} onChange={set('address')} /></label>
        </div>
        <fieldset className="check-group">
          <legend>Categories supplied *</legend>
          {categories.map((c) => (
            <label key={c.id} className="check">
              <input type="checkbox" checked={categoryIds.includes(c.id)} onChange={() => toggle(c.id)} /> {c.name}
            </label>
          ))}
        </fieldset>
        <FormButtons busy={busy} error={error} onCancel={onClose} saveText={editing ? 'Save changes' : 'Register'} />
      </form>
    </Modal>
  );
}

function EvaluateForm({ supplier, onClose, onSaved }) {
  const [rating, setRating] = useState(supplier.performanceRating ?? '');
  const [compliance, setCompliance] = useState(supplier.complianceStatus);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      await api.patch(`/suppliers/${supplier.id}/evaluation`, {
        performanceRating: rating === '' ? null : Number(rating),
        complianceStatus: compliance,
      });
      onSaved();
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <Modal title={`Evaluate ${supplier.name}`} onClose={onClose}>
      <form className="form" onSubmit={save}>
        <label>Performance rating (0 to 5)
          <input type="number" min="0" max="5" step="0.1" value={rating} onChange={(e) => setRating(e.target.value)} />
        </label>
        <label>Compliance
          <select value={compliance} onChange={(e) => setCompliance(e.target.value)}>
            {COMPLIANCE.map((c) => <option key={c}>{c}</option>)}
          </select>
        </label>
        <FormButtons busy={busy} error={error} onCancel={onClose} />
      </form>
    </Modal>
  );
}

function StatusForm({ supplier, onClose, onSaved }) {
  const [status, setStatus] = useState(supplier.status);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      await api.patch(`/suppliers/${supplier.id}/status`, { status, reason: reason || null });
      onSaved();
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <Modal title={`Change status of ${supplier.name}`} onClose={onClose}>
      <form className="form" onSubmit={save}>
        <label>Status
          <select value={status} onChange={(e) => setStatus(e.target.value)}>
            {SUPPLIER_STATUSES.map((s) => <option key={s}>{s}</option>)}
          </select>
        </label>
        <label>Reason
          <textarea rows={3} value={reason} onChange={(e) => setReason(e.target.value)} maxLength={500} />
        </label>
        <FormButtons busy={busy} error={error} onCancel={onClose} />
      </form>
    </Modal>
  );
}

export default function Suppliers() {
  const { user } = useAuth();
  const canManage = MANAGERS.includes(user.role);
  const [status, setStatus] = useState('');
  const [q, setQ] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [categories, setCategories] = useState([]);
  const [error, setError] = useState('');
  const [dialog, setDialog] = useState(null); // { kind: 'form' | 'evaluate' | 'status', supplier? }

  const load = useCallback(() => {
    api.get('/suppliers', { status, q: search, page, size: 10 })
      .then((d) => { setData(d); setError(''); })
      .catch((e) => setError(errorText(e)));
  }, [status, search, page]);

  useEffect(() => { load(); }, [load]);
  useEffect(() => {
    api.get('/categories', { size: 100 }).then((p) => setCategories(p.content.filter((c) => c.active))).catch(() => {});
  }, []);

  const saved = () => { setDialog(null); load(); };

  return (
    <>
      <div className="page-head">
        <h1>Suppliers</h1>
        {canManage && <button className="btn btn-primary" onClick={() => setDialog({ kind: 'form' })}>Register supplier</button>}
      </div>

      <form className="toolbar" onSubmit={(e) => { e.preventDefault(); setSearch(q); setPage(0); }}>
        <label>Status
          <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
            <option value="">All</option>
            {SUPPLIER_STATUSES.map((s) => <option key={s}>{s}</option>)}
          </select>
        </label>
        <label>Search
          <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Name or tax ID" />
        </label>
        <button className="btn">Search</button>
      </form>

      {error && <div className="alert alert-error">{error}</div>}
      {!data && !error && <p className="muted">Loading...</p>}
      {data && (
        <div className="card">
          {data.content.length === 0 ? <p className="muted">No suppliers found.</p> : (
            <table>
              <thead>
                <tr><th>Code</th><th>Name</th><th>Categories</th><th>Status</th><th>Compliance</th><th className="num">Rating</th>{canManage && <th />}</tr>
              </thead>
              <tbody>
                {data.content.map((s) => (
                  <tr key={s.id}>
                    <td>{s.supplierCode}</td>
                    <td>{s.name}<div className="muted small">{s.email}</div></td>
                    <td>{s.categories.map((c) => c.name).join(', ')}</td>
                    <td><StatusBadge status={s.status} /></td>
                    <td><StatusBadge status={s.complianceStatus} /></td>
                    <td className="num">{s.performanceRating ?? '—'}</td>
                    {canManage && (
                      <td className="row-actions">
                        <button className="btn" onClick={() => setDialog({ kind: 'form', supplier: s })}>Edit</button>
                        <button className="btn" onClick={() => setDialog({ kind: 'evaluate', supplier: s })}>Evaluate</button>
                        <button className="btn" onClick={() => setDialog({ kind: 'status', supplier: s })}>Status</button>
                      </td>
                    )}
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

      {dialog?.kind === 'form' && <SupplierForm supplier={dialog.supplier} categories={categories} onClose={() => setDialog(null)} onSaved={saved} />}
      {dialog?.kind === 'evaluate' && <EvaluateForm supplier={dialog.supplier} onClose={() => setDialog(null)} onSaved={saved} />}
      {dialog?.kind === 'status' && <StatusForm supplier={dialog.supplier} onClose={() => setDialog(null)} onSaved={saved} />}
    </>
  );
}
