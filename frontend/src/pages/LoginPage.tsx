import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Lock, ShieldCheck, Wallet } from 'lucide-react';
import { BrandLogo } from '../components/BrandLogo';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { authApi } from '../services/splitoraApi';

export const LoginPage: React.FC = () => {
  const { login } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (!identifier.trim() || !password) {
      setError('Please enter your username or email and password.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await authApi.login({ identifier: identifier.trim(), password });
      login(res.token, res.user);
      showToast(`Welcome back, ${res.user.fullName}!`, 'success');
      navigate('/dashboard');
    } catch (err) {
      setError(extractApiError(err, 'Unable to sign in. Please check your credentials.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="grid min-h-screen lg:grid-cols-2 bg-slate-50 dark:bg-slate-950">
      <div className="hidden flex-col justify-between bg-brand-900 p-12 text-white lg:flex">
        <div className="inline-flex items-center gap-3">
          <div className="rounded-xl bg-white/10 p-2">
            <Wallet className="h-6 w-6 text-brand-300" />
          </div>
          <div>
            <p className="font-display text-xl font-bold">Splitora</p>
            <p className="text-xs text-brand-200">Spend Together. Settle Smarter.</p>
          </div>
        </div>

        <div className="max-w-md space-y-6">
          <h2 className="font-display text-4xl font-bold leading-tight">
            Transparent group expenses &amp; exact wallet settlements.
          </h2>
          <p className="text-sm leading-relaxed text-brand-100/80">
            Track shared costs across trips, roommates, and events with exact paise-level splitting,
            automated debt simplification, and a persistent digital wallet ledger.
          </p>
          <div className="grid grid-cols-2 gap-4 pt-2">
            <div className="rounded-2xl border border-white/10 bg-white/5 p-4">
              <ShieldCheck className="h-5 w-5 text-brand-300" />
              <p className="mt-2 text-sm font-semibold">Exact Arithmetic</p>
              <p className="mt-1 text-xs text-brand-100/70">BigDecimal &amp; paise-safe rounding</p>
            </div>
            <div className="rounded-2xl border border-white/10 bg-white/5 p-4">
              <Lock className="h-5 w-5 text-brand-300" />
              <p className="mt-2 text-sm font-semibold">Smart Simplifier</p>
              <p className="mt-1 text-xs text-brand-100/70">Minimal transfers calculated cleanly</p>
            </div>
          </div>
        </div>

        <p className="text-xs text-brand-200/70">
          Digital Wallet &amp; Group Expense Sharing Platform
        </p>
      </div>

      <div className="flex items-center justify-center p-6 sm:p-10">
        <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-8 shadow-sm dark:border-slate-800 dark:bg-slate-900">
          <div className="mb-8">
            <BrandLogo showTagline />
            <h1 className="mt-6 font-display text-2xl font-bold text-slate-900 dark:text-white">
              Sign in to your account
            </h1>
            <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
              Access your wallet, groups, and settlement ledger.
            </p>
          </div>

          {error && (
            <div className="mb-5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/50 dark:text-rose-300">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label htmlFor="identifier" className="block text-xs font-semibold uppercase tracking-wide text-slate-600 dark:text-slate-400">
                Username or Email
              </label>
              <input
                id="identifier"
                type="text"
                value={identifier}
                onChange={(e) => setIdentifier(e.target.value)}
                placeholder="Enter your username or email"
                autoComplete="username"
                className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none transition focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
            </div>

            <div>
              <label htmlFor="password" className="block text-xs font-semibold uppercase tracking-wide text-slate-600 dark:text-slate-400">
                Password
              </label>
              <input
                id="password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter your password"
                autoComplete="current-password"
                className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none transition focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-800 disabled:opacity-60"
            >
              {submitting ? 'Signing in...' : 'Sign In'}
              <ArrowRight className="h-4 w-4" />
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-slate-500 dark:text-slate-400">
            New to Splitora?{' '}
            <Link to="/register" className="font-semibold text-brand-700 hover:underline dark:text-brand-400">
              Create an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
};
