import { useState } from 'react';
import { useAuth } from '../auth.jsx';
import { errorText } from '../api.js';

const DEMO_ROLES = [
  { role: 'EMPLOYEE', label: 'Employee', description: 'Raise and track requisitions' },
  { role: 'MANAGER', label: 'Manager', description: 'Review team requests' },
  { role: 'DEPARTMENT_HEAD', label: 'Department Head', description: 'Approve department requests' },
  { role: 'FINANCE_HEAD', label: 'Finance', description: 'Review high-value requests and spend' },
  { role: 'PROCUREMENT_OFFICER', label: 'Procurement', description: 'Manage suppliers and purchase orders' },
  { role: 'ADMIN', label: 'Administrator', description: 'Manage system settings and users' },
];

export default function Login() {
  const { login, demoLogin } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [demoBusy, setDemoBusy] = useState('');
  const demoEnabled = import.meta.env.VITE_DEMO_ROLE_SELECTION_ENABLED === 'true';

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await login(email, password);
    } catch (err) {
      setError(errorText(err));
    } finally {
      setBusy(false);
    }
  };

  const enterDemo = async (role) => {
    setError('');
    setDemoBusy(role);
    try {
      await demoLogin(role);
    } catch (err) {
      setError(errorText(err));
    } finally {
      setDemoBusy('');
    }
  };

  return (
    <div className="login-page">
      <div className={`login-card${demoEnabled ? ' login-card-wide' : ''}`}>
        <div className="brand login-brand">
          <span className="brand-mark">P</span>
          <span>Enterprise Procurement System</span>
        </div>
        {demoEnabled ? (
          <>
            <div>
              <h1 className="login-title">Choose a demo role</h1>
              <p className="muted login-help">Select a role to explore the procurement workflow.</p>
            </div>
            <div className="demo-role-grid">
              {DEMO_ROLES.map(({ role, label, description }) => (
                <button
                  className="demo-role-option"
                  type="button"
                  key={role}
                  onClick={() => enterDemo(role)}
                  disabled={Boolean(demoBusy)}
                  aria-label={`Continue as ${label}`}
                >
                  <strong>{demoBusy === role ? 'Opening…' : label}</strong>
                  <span>{description}</span>
                </button>
              ))}
            </div>
            <details className="account-signin">
              <summary>Sign in with an account</summary>
              <form className="account-signin-form" onSubmit={submit}>
                <label>Email<input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required /></label>
                <label>Password<input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required /></label>
                <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Signing in...' : 'Sign in'}</button>
              </form>
            </details>
          </>
        ) : (
          <form className="account-signin-form" onSubmit={submit}>
            <h1>Sign in</h1>
            <label>Email<input type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoFocus required /></label>
            <label>Password<input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required /></label>
            <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Signing in...' : 'Sign in'}</button>
          </form>
        )}
        {error && <div className="alert alert-error">{error}</div>}
        {demoEnabled && <p className="demo-notice">Demo access uses shared sample accounts. Do not use real or sensitive data.</p>}
      </div>
    </div>
  );
}
