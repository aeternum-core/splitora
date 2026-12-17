import React from 'react';
import { Moon, ShieldCheck, Sun } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';

export const SettingsPage: React.FC = () => {
  const { theme, setTheme } = useTheme();
  const { user, logout } = useAuth();

  return (
    <div className="max-w-3xl space-y-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
          Appearance &amp; Display
        </h2>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Choose your preferred interface theme. Sophisticated Light is the default.
        </p>

        <div className="mt-4 grid gap-3 sm:grid-cols-2">
          <button
            type="button"
            onClick={() => setTheme('light')}
            className={`flex items-center gap-3 rounded-xl border p-4 text-left transition ${
              theme === 'light'
                ? 'border-brand-700 bg-brand-50/70 ring-1 ring-brand-700 dark:bg-brand-950/30'
                : 'border-slate-200 hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800'
            }`}
          >
            <Sun className="h-5 w-5 text-amber-500" />
            <div>
              <p className="text-sm font-semibold text-slate-900 dark:text-white">Light Theme</p>
              <p className="text-xs text-slate-500">Clean, high-clarity fintech surface</p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => setTheme('dark')}
            className={`flex items-center gap-3 rounded-xl border p-4 text-left transition ${
              theme === 'dark'
                ? 'border-brand-600 bg-brand-950/40 ring-1 ring-brand-600'
                : 'border-slate-200 hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800'
            }`}
          >
            <Moon className="h-5 w-5 text-indigo-400" />
            <div>
              <p className="text-sm font-semibold text-slate-900 dark:text-white">Dark Theme</p>
              <p className="text-xs text-slate-500">Low-glare slate workspace</p>
            </div>
          </button>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-start gap-3">
          <ShieldCheck className="mt-0.5 h-5 w-5 text-brand-700 dark:text-brand-400" />
          <div>
            <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
              System &amp; Currency Details
            </h3>
            <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
              Account <span className="font-semibold">@{user?.username}</span> operates in{' '}
              <span className="font-semibold">{user?.currencyPreference || 'INR'}</span> using exact
              two-decimal <code className="rounded bg-slate-100 px-1.5 py-0.5 text-xs dark:bg-slate-800">BigDecimal</code>{' '}
              arithmetic and PostgreSQL transactional locking.
            </p>
            <p className="mt-2 text-xs text-slate-500">
              Note: Splitora wallet funding is simulated for academic demonstration and does not connect to external banks.
            </p>
          </div>
        </div>

        <div className="mt-5 border-t border-slate-100 pt-4 dark:border-slate-800">
          <button
            type="button"
            onClick={logout}
            className="rounded-xl border border-rose-200 px-4 py-2 text-sm font-semibold text-rose-600 hover:bg-rose-50 dark:border-rose-900 dark:text-rose-400 dark:hover:bg-rose-950/40"
          >
            Sign Out of Current Session
          </button>
        </div>
      </div>
    </div>
  );
};
