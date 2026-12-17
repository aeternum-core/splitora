import React, { useEffect, useState } from 'react';
import { Search, Send } from 'lucide-react';
import { Avatar } from '../components/Avatar';
import { ConfirmDialog } from '../components/Modal';
import { EmptyState, StatusBadge } from '../components/UiPrimitives';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { authApi, transactionApi, walletApi } from '../services/splitoraApi';
import type { TransactionItem, UserSummary } from '../types';
import { formatDateTime, formatINR, generateIdempotencyKey } from '../utils/format';

export const SendMoneyPage: React.FC = () => {
  const { user, refreshProfile } = useAuth();
  const { showToast } = useToast();

  const [recipientIdentifier, setRecipientIdentifier] = useState('');
  const [searchResults, setSearchResults] = useState<UserSummary[]>([]);
  const [amountStr, setAmountStr] = useState('');
  const [note, setNote] = useState('');
  const [error, setError] = useState('');
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [recentTransfers, setRecentTransfers] = useState<TransactionItem[]>([]);

  const loadRecentTransfers = async () => {
    try {
      const res = await transactionApi.list({ category: 'MONEY_SENT', size: 8, page: 0 });
      setRecentTransfers(res.items);
    } catch {
      // ignore
    }
  };

  useEffect(() => {
    void loadRecentTransfers();
  }, []);

  useEffect(() => {
    const q = recipientIdentifier.trim();
    if (q.length < 2) {
      setSearchResults([]);
      return;
    }
    const timer = setTimeout(() => {
      authApi
        .searchUsers(q)
        .then(setSearchResults)
        .catch(() => setSearchResults([]));
    }, 250);
    return () => clearTimeout(timer);
  }, [recipientIdentifier]);

  const parsedAmount = parseFloat(amountStr);

  const handleOpenConfirm = (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (!recipientIdentifier.trim()) {
      setError('Please enter or select a recipient username or email.');
      return;
    }
    if (!Number.isFinite(parsedAmount) || parsedAmount <= 0) {
      setError('Please enter a valid positive amount.');
      return;
    }
    if (user && parsedAmount > user.walletBalance) {
      setError(`Insufficient balance. Available: ${formatINR(user.walletBalance)}.`);
      return;
    }
    setConfirmOpen(true);
  };

  const handleConfirmTransfer = async () => {
    setSubmitting(true);
    setError('');
    try {
      const tx = await walletApi.transfer({
        recipientIdentifier: recipientIdentifier.trim(),
        amount: Number(parsedAmount.toFixed(2)),
        note: note.trim() || undefined,
        idempotencyKey: generateIdempotencyKey('p2p'),
      });
      await refreshProfile();
      await loadRecentTransfers();
      setConfirmOpen(false);
      setRecipientIdentifier('');
      setAmountStr('');
      setNote('');
      setSearchResults([]);
      showToast(`Sent ${formatINR(tx.amount)} (${tx.referenceCode})`, 'success');
    } catch (err) {
      setConfirmOpen(false);
      setError(extractApiError(err, 'Transfer failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="grid gap-6 lg:grid-cols-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 lg:col-span-2 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
          Peer-to-Peer Transfer
        </h2>
        <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
          Available Balance:{' '}
          <span className="font-semibold tabular-nums text-brand-700 dark:text-brand-400">
            {formatINR(user?.walletBalance)}
          </span>
        </p>

        {error && (
          <div className="mt-4 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs text-rose-700 dark:border-rose-900 dark:bg-rose-950/50 dark:text-rose-300">
            {error}
          </div>
        )}

        <form onSubmit={handleOpenConfirm} className="mt-5 space-y-4">
          <div className="relative">
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Recipient Username or Email
            </label>
            <div className="relative mt-1.5">
              <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={recipientIdentifier}
                onChange={(e) => setRecipientIdentifier(e.target.value)}
                placeholder="Search by name, @username, or email"
                className="w-full rounded-xl border border-slate-200 bg-white py-2.5 pl-9 pr-3.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
            </div>

            {searchResults.length > 0 && (
              <div className="mt-1.5 max-h-44 overflow-y-auto rounded-xl border border-slate-200 bg-white p-1.5 shadow-lg dark:border-slate-700 dark:bg-slate-800">
                {searchResults.map((u) => (
                  <button
                    key={u.id}
                    type="button"
                    onClick={() => {
                      setRecipientIdentifier(u.username);
                      setSearchResults([]);
                    }}
                    className="flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-left hover:bg-slate-50 dark:hover:bg-slate-700"
                  >
                    <Avatar name={u.fullName} color={u.avatarColor} size="sm" />
                    <div className="min-w-0">
                      <p className="truncate text-xs font-semibold text-slate-900 dark:text-white">
                        {u.fullName}
                      </p>
                      <p className="truncate text-[11px] text-slate-500">
                        @{u.username} · {u.email}
                      </p>
                    </div>
                  </button>
                ))}
              </div>
            )}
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
              placeholder="0.00"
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
              placeholder="e.g. Coffee & snacks"
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <button
            type="submit"
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-800"
          >
            <Send className="h-4 w-4" />
            Review &amp; Send Money
          </button>
        </form>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 lg:col-span-3 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Recent Outgoing Transfers
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">Instant wallet-to-wallet transfers you initiated</p>

        <div className="mt-4">
          {recentTransfers.length === 0 ? (
            <EmptyState
              icon={<Send className="h-5 w-5" />}
              title="No peer transfers yet"
              description="Send simulated wallet funds to any registered Splitora user."
            />
          ) : (
            <div className="space-y-2.5">
              {recentTransfers.map((tx) => (
                <div
                  key={tx.id}
                  className="flex items-center justify-between rounded-xl border border-slate-100 p-3.5 dark:border-slate-800"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <p className="text-sm font-semibold text-slate-900 dark:text-white">
                        To {tx.receiverFullName || tx.receiverUsername}
                      </p>
                      <StatusBadge label={tx.status} tone="emerald" />
                    </div>
                    <p className="mt-0.5 text-xs text-slate-500">
                      {tx.description} · {tx.referenceCode}
                    </p>
                    <p className="mt-0.5 text-[11px] text-slate-400">{formatDateTime(tx.createdAt)}</p>
                  </div>
                  <span className="font-display text-base font-bold tabular-nums text-rose-600">
                    -{formatINR(tx.amount)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <ConfirmDialog
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={handleConfirmTransfer}
        loading={submitting}
        badge="Test Mode — Simulated Funds"
        title="Confirm Money Transfer"
        description={`Send ${formatINR(Number.isFinite(parsedAmount) ? parsedAmount : 0)} from your wallet to "${recipientIdentifier}"? This simulated internal ledger transfer updates both wallet balances atomically in PostgreSQL (no real bank/UPI is charged).`}
        confirmLabel="Send Now"
      />
    </div>
  );
};
