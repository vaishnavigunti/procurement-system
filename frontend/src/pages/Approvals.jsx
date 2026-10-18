import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorText } from '../api.js';
import Dialog from '../components/Dialog.jsx';
import { money } from '../format.js';

/** The approver's inbox: requisitions waiting for the logged-in user's decision. */
export default function Approvals() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');
  const [dialog, setDialog] = useState(null); // { kind: 'approve' | 'reject' | 'return', approval }

  const load = useCallback(() => {
    api.get('/approvals/pending')
      .then((list) => { setItems(list); setError(''); })
      .catch((e) => setError(errorText(e)));
  }, []);

  useEffect(() => { load(); }, [load]);

  const config = {
    approve: { title: 'Approve', label: 'Comments (optional)', required: false, danger: false, confirm: 'Approve' },
    return: { title: 'Return to requester', label: 'What should be changed?', required: true, danger: false, confirm: 'Return' },
    reject: { title: 'Reject', label: 'Why are you rejecting it?', required: true, danger: true, confirm: 'Reject' },
  };

  return (
    <>
      <h1>Approvals</h1>
      {error && <div className="alert alert-error">{error}</div>}
      {!items && !error && <p className="muted">Loading...</p>}
      {items && (
        <div className="card">
          {items.length === 0 ? <p className="muted">Nothing is waiting for your approval.</p> : (
            <table>
              <thead>
                <tr><th>Requisition</th><th>Title</th><th>Requester</th><th>Department</th><th className="num">Total</th><th>Step</th><th /></tr>
              </thead>
              <tbody>
                {items.map((a) => (
                  <tr key={a.id}>
                    <td><Link to={`/requisitions/${a.requisitionId}`}>{a.requisitionNumber}</Link></td>
                    <td>{a.title}</td>
                    <td>{a.requesterName}</td>
                    <td>{a.departmentName}</td>
                    <td className="num">{money(a.totalAmount)}</td>
                    <td>{a.stepOrder}</td>
                    <td className="row-actions">
                      <button className="btn btn-success" onClick={() => setDialog({ kind: 'approve', approval: a })}>Approve</button>
                      <button className="btn" onClick={() => setDialog({ kind: 'return', approval: a })}>Return</button>
                      <button className="btn btn-danger" onClick={() => setDialog({ kind: 'reject', approval: a })}>Reject</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {dialog && (
        <Dialog
          title={`${config[dialog.kind].title}: ${dialog.approval.requisitionNumber}`}
          label={config[dialog.kind].label}
          required={config[dialog.kind].required}
          danger={config[dialog.kind].danger}
          confirmText={config[dialog.kind].confirm}
          onCancel={() => setDialog(null)}
          onConfirm={async (text) => {
            await api.post(`/requisitions/${dialog.approval.requisitionId}/${dialog.kind}`, { comments: text || null });
            setDialog(null);
            load();
          }}
        />
      )}
    </>
  );
}
