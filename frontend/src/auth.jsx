import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api, tokenStore } from './api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  // "loading" is true while we check whether a saved token is still valid (page reload).
  const [loading, setLoading] = useState(Boolean(tokenStore.get()));

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  useEffect(() => {
    if (!tokenStore.get()) return;
    api.get('/auth/me')
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    window.addEventListener('auth:expired', logout);
    return () => window.removeEventListener('auth:expired', logout);
  }, [logout]);

  const login = async (email, password) => {
    const result = await api.post('/auth/login', { email, password });
    tokenStore.set(result.token);
    setUser(result.user);
  };

  const demoLogin = async (role) => {
    const result = await api.post('/auth/demo-login', { role });
    tokenStore.set(result.token);
    setUser(result.user);
  };

  return <AuthContext.Provider value={{ user, loading, login, demoLogin, logout }}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);

// Role names used by the backend, and what each role may open in the menu.
export const ANALYTICS_ROLES = ['ADMIN', 'FINANCE_HEAD', 'PROCUREMENT_OFFICER', 'MANAGER', 'DEPARTMENT_HEAD'];

export const prettyRole = (role) =>
  role.toLowerCase().split('_').map((w) => w.charAt(0).toUpperCase() + w.slice(1)).join(' ');
