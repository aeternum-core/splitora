import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi } from '../services/splitoraApi';
import type { UserProfile } from '../types';

interface AuthContextValue {
  user: UserProfile | null;
  token: string | null;
  loading: boolean;
  login: (token: string, user: UserProfile) => void;
  logout: () => void;
  refreshProfile: () => Promise<void>;
  updateUserLocal: (user: UserProfile) => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem('splitora_token'));
  const [user, setUser] = useState<UserProfile | null>(() => {
    const raw = localStorage.getItem('splitora_user');
    if (!raw) return null;
    try {
      return JSON.parse(raw) as UserProfile;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState<boolean>(Boolean(token));

  const logout = useCallback(() => {
    localStorage.removeItem('splitora_token');
    localStorage.removeItem('splitora_user');
    setToken(null);
    setUser(null);
  }, []);

  const refreshProfile = useCallback(async () => {
    const currentToken = localStorage.getItem('splitora_token');
    if (!currentToken) {
      setLoading(false);
      return;
    }
    try {
      const profile = await authApi.getProfile();
      setUser(profile);
      localStorage.setItem('splitora_user', JSON.stringify(profile));
    } catch {
      logout();
    } finally {
      setLoading(false);
    }
  }, [logout]);

  useEffect(() => {
    if (token) {
      void refreshProfile();
    } else {
      setLoading(false);
    }
  }, [token, refreshProfile]);

  useEffect(() => {
    const onUnauthorized = () => logout();
    window.addEventListener('splitora:unauthorized', onUnauthorized);
    return () => window.removeEventListener('splitora:unauthorized', onUnauthorized);
  }, [logout]);

  const login = useCallback((newToken: string, newUser: UserProfile) => {
    localStorage.setItem('splitora_token', newToken);
    localStorage.setItem('splitora_user', JSON.stringify(newUser));
    setToken(newToken);
    setUser(newUser);
    setLoading(false);
  }, []);

  const updateUserLocal = useCallback((updated: UserProfile) => {
    localStorage.setItem('splitora_user', JSON.stringify(updated));
    setUser(updated);
  }, []);

  return (
    <AuthContext.Provider value={{ user, token, loading, login, logout, refreshProfile, updateUserLocal }}>
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
