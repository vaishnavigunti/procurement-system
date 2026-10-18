import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, errorText } from '../api.js';
import { useAuth } from '../auth.jsx';
import Dialog from '../components/Dialog.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import { dateTime, money } from '../format.js';

const DEPARTMENT_SCOPED = ['MANAGER', 'DEPARTMENT_HEAD'];

export default function RequisitionDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const [req, setReq] = useState(null);
  const [history, setHistory] = useState([]);
  const [error, setError] = useState('');
  const [dialog, setDialog] = useState(null);

  const load = useCallback(async () => {
    try {
      const [r, h] = await Promise.all([api.get(`/requisitions/${id}`), api.get(`/requisitions/${id}/approvals`)]);
      setReq(r);
      setHistory(h);
      setError('');
    } catch (e) {
      setError(errorText(e));
    }
  }, [id]);

  useEffect(() => { load(); }, [load]);

  if (error && !req) return <div className="alert alert-error">{error}</div>;
  if (!req) return <p className="muted">Loading...</p>;

  const isOwner = req.requesterId === user.id;
  const editable = req.status === 'DRAFT' || req.status === 'RETURNED';
  const canCancel = (isOwner || user.role === 'ADMIN') && (editable || req.status === 'PENDING_APPROVAL');
  const liveStep = history.filter((a) => a.status === 'PENDING').sort((a, b) => a.stepOrder - b.stepOrder)[0];
  const canDecide = req.status === 'PENDING_APPROVAL' && liveStep && liveStep.approverRole === user.role && !isOwner
    && (!DEPARTMENT_SCOPED.includes(user.role) || req.departmentId === user.departmentId);

  const run = (path, body) => async () => {
    await api.post(`/requisitions/${id}/${path}`, body);
  };
  const finish = async () => {
    setDialog(null);
    await load();
  };

  const dialogs = {
    submit: (
      <Dialog title="Submit for approval" label="Justification" required initial={req.justification ?? ''} confirmText="Submit"
        onCancel={() => setDialog(null)}
        onConfirm={async (text) => { await api.post(`/requisitions/${id}/submit`, { justification: text }); await finish(); }} />
    ),
    cancel: (
      <Dialog title="Cancel requisition" label="Reason" required confirmText="Cancel requisition" danger
        onCancel={() => setDialog(null)}
        onConfirm={async (text) => { await api.post(`/requisitions/${id}/cancel`, { reason: text }); await finish(); }} />
    ),
    approve: (
      <Dialog title="Approve" label="Comments (optional)" confirmText="Approve"
        onCancel={() => setDialog(null)}
        onConfirm={async (text) => { await run('approve', { comments: text || null })(); await finish(); }} />
    ),
    reject: (
      <Dialog title="Reject" label="Why are you rejecting it?" required confirmText="Reject" danger
        onCancel={() => setDialog(null)}
        onConfirm={async (text) => { await run('reject', { comments: text })(); await finish(); }} />
    ),
    return: (
      <Dialog title="Return to requester" label="What should be changed?" required confirmText="Return"
        onCancel={() => setDialog(null)}
        onConfirm={async (text) => { await run('return', { comments: text })(); await finish(); }} />
    ),
  };

  return (
    <>
      <div className="page-head">
        <div>
          <Link to="/requisitions" className="back">← Requisitions</Link>
          <h1>{req.requisitionNumber} · {req.title}</h1>
        </div>
        <StatusBadge status={req.status} />
      </div>

      <div className="actions-bar">
        {isOwner && editable && <Link className="btn" to={`/requisitions/${id}/edit`}>Edit</Link>}
        {isOwner && editable && <button className="btn btn-primary" onClick={() => setDialog('submit')}>Submit for approval</button>}
        {canDecide && <button className="btn btn-success" onClick={() => setDialog('approve')}>Approve</button>}
        {canDecide && <button className="btn" onClick={() => setDialog('return')}>Return</button>}
        {canDecide && <button className="btn btn-danger" onClick={() => setDialog('reject')}>Reject</button>}
        {canCancel && <button className="btn btn-danger-outline" onClick={() => setDialog('cancel')}>Cancel requisition</button>}
      </div>
      {error && <div className="alert alert-error">{error}</div>}

      <div className="grid two">
        <div className="card">
          <h3>Details</h3>
          <dl className="details">
            <dt>Requester</dt><dd>{req.requesterName} · {req.departmentName}</dd>
            <dt>Priority</dt><dd>{req.priority}</dd>
            <dt>Required by</dt><dd>{req.requiredByDate ?? '—'}</dd>
            <dt>Total</dt><dd><strong>{money(req.totalAmount)}</strong></dd>
            <dt>Workflow</dt><dd>{req.workflowName ?? '—'}</dd>
            <dt>Submitted</dt><dd>{dateTime(req.submittedAt) || '—'}</dd>
            <dt>Justification</dt><dd>{req.justification || '—'}</dd>
            {req.cancelReason && (<><dt>Cancel reason</dt><dd>{req.cancelReason}</dd></>)}
          </dl>
        </div>
        <div className="card">
          <h3>Items</h3>
          <table>
            <thead><tr><th>Item</th><th>Category</th><th className="num">Qty</th><th className="num">Unit price</th><th className="num">Total</th></tr></thead>
            <tbody>
              {req.items.map((i) => (
                <tr key={i.id}>
                  <td>{i.itemName}</td><td>{i.categoryName}</td>
                  <td className="num">{i.quantity} {i.unit}</td>
                  <td className="num">{money(i.estimatedUnitPrice)}</td>
                  <td className="num">{money(i.totalPrice)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3>Approval history</h3>
        {history.length === 0 ? <p className="muted">Not submitted yet.</p> : (
          <table>
            <thead><tr><th>Round</th><th>Step</th><th>Approver role</th><th>Status</th><th>Decided by</th><th>Comments</th><th>When</th></tr></thead>
            <tbody>
              {history.map((a) => (
                <tr key={a.id}>
                  <td>{a.roundNumber}</td><td>{a.stepOrder}</td><td>{a.approverRole}</td>
                  <td><StatusBadge status={a.status} /></td>
                  <td>{a.decidedByName ?? '—'}</td><td>{a.comments ?? ''}</td><td>{dateTime(a.decidedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {dialog && dialogs[dialog]}
    </>
  );
}
