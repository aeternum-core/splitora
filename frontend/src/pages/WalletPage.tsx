import React, { useCallback, useEffect, useState } from 'react';
import { ArrowDownLeft, ArrowUpRight, Info, Plus, Wallet } from 'lucide-react';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { walletApi } from '../services/splitoraApi';
import type { WalletData } from '../types';
import { formatDateTime, formatINR, generateIdempotencyKey, TX_CATEGORY_LABELS } from '../utils/format';

const QUICK_AMOUNTS = [500, 1000, 2500, 5000];

export const WalletPage: React.FC = () => {
  const { refreshProfile } = useAuth();
  const { showToast } = useToast();

  const [wallet, setWallet] = useState<WalletData | null>(null);
  const [loading, setLoading] = useState(true);
  const [amountStr, setAmountStr] = useState('');
  const [note, setNote] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const loadWallet = useCallback(async () => {
    try {
      const data = await walletApi.getWallet();
      setWallet(data);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load wallet.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadWallet();
  }, [loadWallet]);

  const handleAddFunds = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const amt = parseFloat(amountStr);
    if (!Number.isFinite(amt) || amt <= 0) {
      setError('Enter a positive amount to add.');
      return;
    }

    setSubmitting(true);
    try {
      const updated = await walletApi.addFunds({
        amount: Number(amt.toFixed(2)),
        note: note.trim() || undefined,
        idempotencyKey: generateIdempotencyKey('fund'),
      });
      setWallet(updated);
      setAmountStr('');
      setNote('');
      await refreshProfile();
      showToast(`Added ${formatINR(amt)} to your simulated wallet.`, 'success');
    } catch (err) {
      setError(extractApiError(err, 'Failed to add funds.'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <LoadingState label="Loading your digital wallet..." />;

  return (
    <div className="space-y-6">
      <div className="grid gap-6 lg:grid-cols-3">
        {/* Wallet Balance Card */}
        <div className="flex flex-col justify-between rounded-2xl bg-brand-900 p-6 text-white shadow-sm lg:col-span-2">
          <div className="flex items-start justify-between">
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-white/10 px-3 py-1 text-xs font-medium text-brand-200">
                <Wallet className="h-3.5 w-3.5" /> INR Digital Wallet
              </span>
              <p className="mt-5 text-sm text-brand-200">Current Available Balance</p>
              <p className="mt-1 font-display text-4xl font-bold tabular-nums">
                {formatINR(wallet?.balance)}
              </p>
            </div>
            <div className="text-right text-xs text-brand-200/80">
              <p>Wallet ID #{wallet?.walletId}</p>
              <p className="mt-1">Last updated: {formatDateTime(wallet?.updatedAt)}</p>
            </div>
          </div>

          <div className="mt-8 grid gap-4 border-t border-white/15 pt-5 sm:grid-cols-3">
            <div>
              <p className="text-xs text-brand-200/80">Total Funded</p>
              <p className="mt-1 font-display text-lg font-semibold tabular-nums">
                {formatINR(wallet?.totalFunded)}
              </p>
            </div>
            <div>
              <p className="flex items-center gap-1 text-xs text-brand-200/80">
                <ArrowDownLeft className="h-3.5 w-3.5 text-emerald-300" /> Total Incoming
              </p>
              <p className="mt-1 font-display text-lg font-semibold tabular-nums text-emerald-300">
                {formatINR(wallet?.totalIncoming)}
              </p>
            </div>
            <div>
              <p className="flex items-center gap-1 text-xs text-brand-200/80">
                <ArrowUpRight className="h-3.5 w-3.5 text-rose-300" /> Total Outgoing
              </p>
              <p className="mt-1 font-display text-lg font-semibold tabular-nums text-rose-300">
                {formatINR(wallet?.totalOutgoing)}
              </p>
            </div>
          </div>
        </div>

        {/* Add Funds Form (Test Mode — Simulated Funds) */}
        <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="font-display text-base font-bold text-slate-900 dark:text-white">
              Add Funds
            </h2>
            <span className="inline-flex items-center rounded-full bg-amber-50 px-2.5 py-0.5 text-[11px] font-semibold text-amber-800 ring-1 ring-inset ring-amber-200 dark:bg-amber-950/60 dark:text-amber-300 dark:ring-amber-800">
              Test Mode — Simulated Funds
            </span>
          </div>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            In-app simulated top-up persisted in PostgreSQL; no real bank or UPI gateway is charged.
          </p>

          {error && (
            <div className="mt-4 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs text-rose-700 dark:border-rose-900 dark:bg-rose-950/50 dark:text-rose-300">
              {error}
            </div>
          )}

          <form onSubmit={handleAddFunds} className="mt-4 space-y-4">
            <div className="flex flex-wrap gap-2">
              {QUICK_AMOUNTS.map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => setAmountStr(String(preset))}
                  className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold tabular-nums text-slate-700 hover:border-brand-600 hover:text-brand-700 dark:border-slate-700 dark:text-slate-300"
                >
                  +₹{preset.toLocaleString('en-IN')}
                </button>
              ))}
            </div>

            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
                Amount (INR)
              </label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                value={amountStr}
                onChange={(e) => setAmountStr(e.target.value)}
                placeholder="1000.00"
                className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm font-semibold tabular-nums outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
                Note (Optional)
              </label>
              <input
                type="text"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="e.g. Monthly allowance top-up"
                className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-800 disabled:opacity-60"
            >
              <Plus className="h-4 w-4" />
              {submitting ? 'Adding Funds...' : 'Add Simulated Funds'}
            </button>

            <p className="flex items-start gap-1.5 text-[11px] text-slate-400">
              <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              Test Mode — Simulated Funds: balance credits are persisted in PostgreSQL without charging a real bank or UPI account.
            </p>
          </form>
        </div>
      </div>

      {/* Wallet Activity */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Wallet Activity
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">
          Incoming funding, peer-to-peer transfers, and wallet-backed settlements
        </p>

        <div className="mt-4">
          {!wallet || wallet.recentActivity.length === 0 ? (
            <EmptyState
              icon={<Wallet className="h-5 w-5" />}
              title="No wallet activity yet"
              description="Add simulated funds above to start using your Splitora wallet."
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                    <th className="py-2.5 pr-4">Reference</th>
                    <th className="py-2.5 pr-4">Type</th>
                    <th className="py-2.5 pr-4">Counterparty / Note</th>
                    <th className="py-2.5 pr-4">Timestamp</th>
                    <th className="py-2.5 pr-4 text-right">Amount</th>
                    <th className="py-2.5 text-right">Balance After</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {wallet.recentActivity.map((tx) => (
                    <tr key={tx.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/30">
                      <td className="py-3 pr-4 font-mono text-xs text-slate-500">{tx.referenceCode}</td>
                      <td className="py-3 pr-4">
                        <StatusBadge
                          label={TX_CATEGORY_LABELS[tx.displayCategory] || tx.displayCategory}
                          tone={tx.direction === 'CREDIT' ? 'emerald' : 'rose'}
                        />
                      </td>
                      <td className="py-3 pr-4 text-slate-700 dark:text-slate-200">{tx.description}</td>
                      <td className="py-3 pr-4 text-xs text-slate-500">{formatDateTime(tx.createdAt)}</td>
                      <td
                        className={`py-3 pr-4 text-right font-semibold tabular-nums ${
                          tx.direction === 'CREDIT' ? 'text-emerald-600' : 'text-rose-600'
                        }`}
                      >
                        {tx.direction === 'CREDIT' ? '+' : '-'}
                        {formatINR(tx.amount)}
                      </td>
                      <td className="py-3 text-right text-xs font-medium tabular-nums text-slate-500">
                        {tx.balanceAfterForCurrentUser != null ? formatINR(tx.balanceAfterForCurrentUser) : '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
