import { NavLink, Outlet } from 'react-router-dom';
import { prettyRole, useAuth } from '../auth.jsx';
import Chatbot from './Chatbot.jsx';

// Menu entries. "roles" omitted means every logged-in user can open the page.
// New pages are added to this list as they are built.
const MENU = [
  { to: '/', label: 'Dashboard', end: true },
  { to: '/requisitions', label: 'Requisitions' },
  { to: '/approvals', label: 'Approvals', roles: ['MANAGER', 'DEPARTMENT_HEAD', 'FINANCE_HEAD'] },
  { to: '/purchase-orders', label: 'Purchase orders' },
  { to: '/suppliers', label: 'Suppliers', roles: ['ADMIN', 'PROCUREMENT_OFFICER', 'FINANCE_HEAD', 'MANAGER', 'DEPARTMENT_HEAD'] },
  { to: '/reports', label: 'Reports' },
  { to: '/audit', label: 'Audit log', roles: ['ADMIN'] },
];

export default function Layout() {
  const { user, logout } = useAuth();
  const items = MENU.filter((item) => !item.roles || item.roles.includes(user.role));

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">P</span>
          <span>Procurement</span>
        </div>
        <nav>
          {items.map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end} className={({ isActive }) => (isActive ? 'active' : '')}>
              {item.label}
            </NavLink>
          ))}
        </nav>
      </aside>
      <div className="main">
        <header className="topbar">
          <div className="who">
            <strong>{user.fullName}</strong>
            <span>{prettyRole(user.role)} · {user.departmentName}</span>
          </div>
          <button className="btn btn-ghost" onClick={logout}>Sign out</button>
        </header>
        <main className="content">
          <Outlet />
        </main>
      </div>
      <Chatbot />
    </div>
  );
}
