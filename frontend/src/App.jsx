import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import Layout from './components/Layout.jsx';
import Login from './pages/Login.jsx';
import Dashboard from './pages/Dashboard.jsx';
import Requisitions from './pages/Requisitions.jsx';
import RequisitionForm from './pages/RequisitionForm.jsx';
import RequisitionDetail from './pages/RequisitionDetail.jsx';
import Approvals from './pages/Approvals.jsx';

export default function App() {
  const { user, loading } = useAuth();

  if (loading) return <div className="center-screen">Loading...</div>;
  if (!user) {
    return (
      <Routes>
        <Route path="*" element={<Login />} />
      </Routes>
    );
  }

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Dashboard />} />
        <Route path="requisitions" element={<Requisitions />} />
        <Route path="requisitions/new" element={<RequisitionForm />} />
        <Route path="requisitions/:id" element={<RequisitionDetail />} />
        <Route path="requisitions/:id/edit" element={<RequisitionForm />} />
        <Route path="approvals" element={<Approvals />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
