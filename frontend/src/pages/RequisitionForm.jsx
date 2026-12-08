import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api, errorText } from '../api.js';
import { money } from '../format.js';

const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
const emptyItem = () => ({ categoryId: '', itemName: '', description: '', quantity: 1, unit: 'NOS', estimatedUnitPrice: '' });

/** Creates a new requisition (/requisitions/new) or edits a DRAFT / RETURNED one (/requisitions/:id/edit). */
export default function RequisitionForm() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();

  const [categories, setCategories] = useState([]);
  const [title, setTitle] = useState('');
  const [priority, setPriority] = useState('MEDIUM');
  const [requiredByDate, setRequiredByDate] = useState('');
  const [justification, setJustification] = useState('');
  const [items, setItems] = useState([emptyItem()]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(editing);

  useEffect(() => {
    api.get('/categories', { size: 100 })
      .then((page) => setCategories(page.content.filter((c) => c.active)))
      .catch((e) => setError(errorText(e)));
  }, []);

  useEffect(() => {
    if (!editing) return;
    api.get(`/requisitions/${id}`)
      .then((r) => {
        setTitle(r.title);
        setPriority(r.priority);
        setRequiredByDate(r.requiredByDate ?? '');
        setJustification(r.justification ?? '');
        setItems(r.items.map((i) => ({
          categoryId: String(i.categoryId), itemName: i.itemName, description: i.description ?? '',
          quantity: i.quantity, unit: i.unit, estimatedUnitPrice: i.estimatedUnitPrice,
        })));
      })
      .catch((e) => setError(errorText(e)))
      .finally(() => setLoading(false));
  }, [editing, id]);

  const setItem = (index, field, value) =>
    setItems((list) => list.map((item, i) => (i === index ? { ...item, [field]: value } : item)));
  const removeItem = (index) => setItems((list) => list.filter((_, i) => i !== index));

  const total = items.reduce((sum, i) => sum + Number(i.quantity || 0) * Number(i.estimatedUnitPrice || 0), 0);

  const save = async (e) => {
    e.preventDefault();
    setError('');
    if (items.length === 0) {
      setError('Add at least one item.');
      return;
    }
    const payload = {
      title,
      priority,
      requiredByDate: requiredByDate || null,
      justification: justification || null,
      items: items.map((i) => ({
        categoryId: Number(i.categoryId),
        itemName: i.itemName,
        description: i.description || null,
        quantity: Number(i.quantity),
        unit: i.unit,
        estimatedUnitPrice: Number(i.estimatedUnitPrice),
      })),
    };
    setBusy(true);
    try {
      const saved = editing ? await api.put(`/requisitions/${id}`, payload) : await api.post('/requisitions', payload);
      navigate(`/requisitions/${saved.id}`);
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  if (loading) return <p className="muted">Loading...</p>;

  return (
    <>
      <h1>{editing ? 'Edit requisition' : 'New requisition'}</h1>
      <form className="card form" onSubmit={save}>
        <div className="form-grid">
          <label className="wide">Title *
            <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} required />
          </label>
          <label>Priority *
            <select value={priority} onChange={(e) => setPriority(e.target.value)}>
              {PRIORITIES.map((p) => <option key={p}>{p}</option>)}
            </select>
          </label>
          <label>Required by
            <input type="date" value={requiredByDate} onChange={(e) => setRequiredByDate(e.target.value)} />
          </label>
          <label className="wide">Justification
            <textarea rows={3} value={justification} onChange={(e) => setJustification(e.target.value)} maxLength={2000}
              placeholder="Why is this purchase needed? (required when you submit for approval)" />
          </label>
        </div>

        <h3>Items</h3>
        <div className="items">
          {items.map((item, index) => (
            <div className="item-row" key={index}>
              <label>Category *
                <select value={item.categoryId} onChange={(e) => setItem(index, 'categoryId', e.target.value)} required>
                  <option value="">Select...</option>
                  {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
              </label>
              <label>Item name *
                <input value={item.itemName} onChange={(e) => setItem(index, 'itemName', e.target.value)} maxLength={200} required />
              </label>
              <label>Quantity *
                <input type="number" min="1" step="1" value={item.quantity} onChange={(e) => setItem(index, 'quantity', e.target.value)} required />
              </label>
              <label>Unit *
                <input value={item.unit} onChange={(e) => setItem(index, 'unit', e.target.value)} maxLength={20} required />
              </label>
              <label>Unit price *
                <input type="number" min="0" step="0.01" value={item.estimatedUnitPrice} onChange={(e) => setItem(index, 'estimatedUnitPrice', e.target.value)} required />
              </label>
              <div className="line-total">{money(Number(item.quantity || 0) * Number(item.estimatedUnitPrice || 0))}</div>
              <button type="button" className="btn btn-ghost" onClick={() => removeItem(index)} disabled={items.length === 1} aria-label="Remove item">Remove</button>
            </div>
          ))}
        </div>
        <button type="button" className="btn" onClick={() => setItems((list) => [...list, emptyItem()])}>Add item</button>

        <div className="form-footer">
          <strong>Total: {money(total)}</strong>
          <div className="actions">
            <button type="button" className="btn" onClick={() => navigate(-1)} disabled={busy}>Cancel</button>
            <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving...' : 'Save as draft'}</button>
          </div>
        </div>
        {error && <div className="alert alert-error">{error}</div>}
      </form>
    </>
  );
}
