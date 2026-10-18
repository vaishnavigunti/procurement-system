import { useEffect, useState } from 'react';
import {
  Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts';
import { api, errorText } from '../api.js';
import { ANALYTICS_ROLES, useAuth } from '../auth.jsx';
import { money, statusLabel } from '../format.js';

function StatCard({ label, value, hint }) {
  return (
    <div className="card stat">
      <span className="stat-label">{label}</span>
      <span className="stat-value">{value}</span>
      {hint && <span className="stat-hint">{hint}</span>}
    </div>
  );
}

function StatusList({ title, counts }) {
  return (
    <div className="card">
      <h3>{title}</h3>
      <ul className="status-list">
        {Object.entries(counts).map(([status, count]) => (
          <li key={status}><span>{statusLabel(status)}</span><strong>{count}</strong></li>
        ))}
      </ul>
    </div>
  );
}

export default function Dashboard() {
  const { user } = useAuth();
  const allowed = ANALYTICS_ROLES.includes(user.role);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!allowed) return;
    Promise.all([
      api.get('/analytics/summary'),
      api.get('/analytics/spend/by-department'),
      api.get('/analytics/spend/by-category'),
      api.get('/analytics/spend/monthly'),
    ])
      .then(([summary, departments, categories, monthly]) => setData({ summary, departments, categories, monthly }))
      .catch((e) => setError(errorText(e)));
  }, [allowed]);

  if (!allowed) {
    return (
      <>
        <h1>Welcome, {user.fullName.split(' ')[0]}</h1>
        <div className="card">
          <p>Use the assistant (bottom right) to ask how to raise a requisition, or to check the status of one of your requests.</p>
          <p className="muted">The spending dashboard is available to managers, department heads, procurement, finance and admin.</p>
        </div>
      </>
    );
  }
  if (error) return <div className="alert alert-error">{error}</div>;
  if (!data) return <p className="muted">Loading dashboard...</p>;

  const { summary, departments, categories, monthly } = data;
  const monthlyData = monthly.map((m) => ({ month: m.month.slice(5), spent: Number(m.spent) }));

  return (
    <>
      <h1>Dashboard</h1>
      <div className="grid stats">
        <StatCard label="Awaiting approval" value={summary.awaitingApproval} hint="requisitions" />
        <StatCard label="Purchase order value" value={money(summary.totalPurchaseOrderValue)} hint="excluding cancelled" />
        <StatCard label="Approved, not yet ordered" value={money(summary.approvedNotYetOrderedValue)} />
        <StatCard label="Active suppliers" value={summary.activeSuppliers} />
      </div>

      <div className="grid two">
        <div className="card">
          <h3>Spend against budget by department</h3>
          {departments.length === 0 ? <p className="muted">No purchase orders yet.</p> : (
            <ResponsiveContainer width="100%" height={260}>
              <BarChart data={departments.map((d) => ({ name: d.department, Budget: Number(d.annualBudget), Spent: Number(d.spent) }))}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="name" />
                <YAxis />
                <Tooltip formatter={(v) => money(v)} />
                <Legend />
                <Bar dataKey="Budget" fill="#b8c4e0" />
                <Bar dataKey="Spent" fill="#2f5bea" />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>
        <div className="card">
          <h3>Monthly spend</h3>
          <ResponsiveContainer width="100%" height={260}>
            <LineChart data={monthlyData}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="month" />
              <YAxis />
              <Tooltip formatter={(v) => money(v)} />
              <Line type="monotone" dataKey="spent" stroke="#2f5bea" strokeWidth={2} />
            </LineChart>
          </ResponsiveContainer>
        </div>
      </div>

      <div className="grid two">
        <div className="card">
          <h3>Spend by category</h3>
          {categories.length === 0 ? <p className="muted">No purchase orders yet.</p> : (
            <table>
              <thead><tr><th>Category</th><th className="num">Spent</th></tr></thead>
              <tbody>
                {categories.map((c) => (
                  <tr key={c.categoryId}><td>{c.category}</td><td className="num">{money(c.spent)}</td></tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
        <div className="grid two inner">
          <StatusList title="Requisitions" counts={summary.requisitionsByStatus} />
          <StatusList title="Purchase orders" counts={summary.purchaseOrdersByStatus} />
        </div>
      </div>
    </>
  );
}
