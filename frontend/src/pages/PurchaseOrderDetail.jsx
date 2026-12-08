import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, errorText } from '../api.js';
import { useAuth } from '../auth.jsx';
import Dialog from '../components/Dialog.jsx';
import Modal from '../components/Modal.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import { money } from '../format.js';
import { BUYER_ROLES } from './PurchaseOrders.jsx';

function ConfirmDelivery({ onClose, onSubmit }) {
  const [date, setDate] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      await onSubmit(date);
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <Modal title="Supplier confirmation" onClose={onClose}>
      <form className="form" onSubmit={submit}>
        <label>Delivery date confirmed by the supplier *
          <input type="date" value={date} onChange={(e) => setDate(e.target.value)} required />
        </label>
        {error && <div className="alert alert-error">{error}</div>}
        <div className="dialog-actions">
          <button type="button" className="btn" onClick={onClose} disabled={busy}>Cancel</button>
          <button className="btn btn-primary" disabled={busy}>Confirm</button>
        </div>
      </form>
    </Modal>
  );
}

function ReceiveGoods({ po, onClose, onSubmit }) {
  const [quantities, setQuantities] = useState({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    const lines = Object.entries(quantities)
      .filter(([, qty]) => Number(qty) > 0)
      .map(([itemId, qty]) => ({ itemId: Number(itemId), quantity: Number(qty) }));
    if (lines.length === 0) {
      setError('Enter the quantity received for at least one item.');
      return;
    }
    setBusy(true);
    setError('');
    try {
      await onSubmit(lines);
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  };

  return (
    <Modal title="Record goods received" onClose={onClose} wide>
      <form className="form" onSubmit={submit}>
        <table>
          <thead><tr><th>Item</th><th className="num">Ordered</th><th className="num">Already received</th><th className="num">Received now</th></tr></thead>
          <tbody>
            {po.items.map((i) => {
              const remaining = i.orderedQuantity - i.receivedQuantity;
              return (
                <tr key={i.id}>
                  <td>{i.itemName}</td>
                  <td className="num">{i.orderedQuantity} {i.unit}</td>
                  <td className="num">{i.receivedQuantity}</td>
                  <td className="num">
                    <input type="number" min="0" max={remaining} step="1" disabled={remaining === 0} className="qty"
                      value={quantities[i.id] ?? ''} onChange={(e) => setQuantities((q) => ({ ...q, [i.id]: e.target.value }))} />
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
        {error && <div className="alert alert-error">{error}</div>}
        <div className="dialog-actions">
          <button type="button" className="btn" onClick={onClose} disabled={busy}>Cancel</button>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving...' : 'Record receipt'}</button>
        </div>
      </form>
    </Modal>
  );
}

export default function PurchaseOrderDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const [po, setPo] = useState(null);
  const [error, setError] = useState('');
  const [dialog, setDialog] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setPo(await api.get(`/purchase-orders/${id}`));
      setError('');
    } catch (e) {
      setError(errorText(e));
    }
  }, [id]);

  useEffect(() => { load(); }, [load]);

  if (error && !po) return <div className="alert alert-error">{error}</div>;
  if (!po) return <p className="muted">Loading...</p>;

  const canManage = BUYER_ROLES.includes(user.role);
  const call = async (path, body) => {
    await api.post(`/purchase-orders/${id}/${path}`, body);
    setDialog(null);
    await load();
  };
  const issue = async () => {
    setBusy(true);
    try {
      await call('issue');
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  };

  const s = po.status;
  return (
    <>
      <div className="page-head">
        <div>
          <Link to="/purchase-orders" className="back">← Purchase orders</Link>
          <h1>{po.poNumber}</h1>
        </div>
        <StatusBadge status={s} />
      </div>

      {canManage && (
        <div className="actions-bar">
          {s === 'CREATED' && <button className="btn btn-primary" onClick={issue} disabled={busy}>Issue to supplier</button>}
          {s === 'ISSUED' && <button className="btn btn-primary" onClick={() => setDialog('confirm')}>Record supplier confirmation</button>}
          {(s === 'CONFIRMED' || s === 'PARTIALLY_RECEIVED') && <button className="btn btn-primary" onClick={() => setDialog('receive')}>Record goods received</button>}
          {s === 'RECEIVED' && <button className="btn btn-success" onClick={() => setDialog('close')}>Close order</button>}
          {['CREATED', 'ISSUED', 'CONFIRMED'].includes(s) && <button className="btn btn-danger-outline" onClick={() => setDialog('cancel')}>Cancel order</button>}
        </div>
      )}
      {error && <div className="alert alert-error">{error}</div>}

      <div className="grid two">
        <div className="card">
          <h3>Details</h3>
          <dl className="details">
            <dt>Requisition</dt><dd><Link to={`/requisitions/${po.requisitionId}`}>{po.requisitionNumber}</Link></dd>
            <dt>Supplier</dt><dd>{po.supplierName}</dd>
            <dt>Order date</dt><dd>{po.orderDate}</dd>
            <dt>Expected</dt><dd>{po.expectedDeliveryDate ?? '—'}</dd>
            <dt>Confirmed</dt><dd>{po.confirmedDeliveryDate ?? '—'}</dd>
            <dt>Payment terms</dt><dd>{po.paymentTerms ?? '—'}</dd>
            <dt>Deliver to</dt><dd>{po.deliveryAddress ?? '—'}</dd>
            <dt>Created by</dt><dd>{po.createdByName}</dd>
            <dt>Total</dt><dd><strong>{money(po.totalAmount)}</strong></dd>
            {po.cancelReason && (<><dt>Cancel reason</dt><dd>{po.cancelReason}</dd></>)}
            {po.closureComments && (<><dt>Closing note</dt><dd>{po.closureComments}</dd></>)}
          </dl>
        </div>
        <div className="card">
          <h3>Delivery progress</h3>
          <div className="progress"><div className="progress-bar" style={{ width: `${po.fulfillmentPercent}%` }} /></div>
          <p className="muted small">{po.fulfillmentPercent}% of the ordered quantity has been received.</p>
          <table>
            <thead><tr><th>Item</th><th className="num">Ordered</th><th className="num">Received</th><th className="num">Unit price</th><th className="num">Line total</th></tr></thead>
            <tbody>
              {po.items.map((i) => (
                <tr key={i.id}>
                  <td>{i.itemName}</td>
                  <td className="num">{i.orderedQuantity} {i.unit}</td>
                  <td className="num">{i.receivedQuantity}</td>
                  <td className="num">{money(i.unitPrice)}</td>
                  <td className="num">{money(i.lineTotal)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {dialog === 'confirm' && <ConfirmDelivery onClose={() => setDialog(null)} onSubmit={(date) => call('confirm', { confirmedDeliveryDate: date })} />}
      {dialog === 'receive' && <ReceiveGoods po={po} onClose={() => setDialog(null)} onSubmit={(lines) => call('receive', { lines })} />}
      {dialog === 'close' && (
        <Dialog title="Close purchase order" label="Closing note (optional)" confirmText="Close order"
          onCancel={() => setDialog(null)} onConfirm={(text) => call('close', { comments: text || null })} />
      )}
      {dialog === 'cancel' && (
        <Dialog title="Cancel purchase order" label="Reason" required danger confirmText="Cancel order"
          onCancel={() => setDialog(null)} onConfirm={(text) => call('cancel', { reason: text })} />
      )}
    </>
  );
}
