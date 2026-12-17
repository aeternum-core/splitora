import React, { useCallback, useEffect, useState } from 'react';
import { ArrowLeftRight, ChevronLeft, ChevronRight, Search } from 'lucide-react';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { transactionApi } from '../services/splitoraApi';
import type { PagedTransactions } from '../types';
import { formatDateTime, formatINR, TX_CATEGORY_LABELS } from '../utils/format';

export const TransactionsPage: React.FC = () => {
  const { showToast } = useToast();

  const [data, setData] = useState<PagedTransactions | null>(null);
  const [loading, setLoading] = useState(true);

  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [sortBy, setSortBy] = useState('createdAt');
  const [sortDir, setSortDir] = useState('desc');
  const [page, setPage] = useState(0);

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    try {
      const res = await transactionApi.list({
        search: search.trim() || undefined,
        category,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
        sortBy,
        sortDir,
        page,
        size: 12,
      });
      setData(res);
    } catch (err) {
      showToast(extractApiError(err, 'Failed to load transaction history.'), 'error');
    } finally {
      setLoading(false);
    }
  }, [search, category, fromDate, toDate, sortBy, sortDir, page, showToast]);

  useEffect(() => {
    const timer = setTimeout(() => {
      void loadTransactions();
    }, 200);
    return () => clearTimeout(timer);
  }, [loadTransactions]);

  return (
    <div className="space-y-6">
      {/* Filters Bar */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-6">
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setPage(0);
                setSearch(e.target.value);
              }}
              placeholder="Search reference, user, group, or note..."
              className="w-full rounded-xl border border-slate-200 bg-white py-2.5 pl-9 pr-3.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <select
            value={category}
            onChange={(e) => {
              setPage(0);
              setCategory(e.target.value);
            }}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none dark:border-slate-700 dark:bg-slate-800"
          >
            <option value="ALL">All Categories</option>
            <option value="WALLET_FUNDING">Wallet Funding</option>
            <option value="MONEY_SENT">Money Sent</option>
            <option value="MONEY_RECEIVED">Money Received</option>
            <option value="SHARED_EXPENSE">Shared Expense</option>
            <option value="SETTLEMENT_PAYMENT">Settlement Payment</option>
          </select>

          <input
            type="date"
            value={fromDate}
            onChange={(e) => {
              setPage(0);
              setFromDate(e.target.value);
            }}
            aria-label="From date"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none dark:border-slate-700 dark:bg-slate-800"
          />

          <input
            type="date"
            value={toDate}
            onChange={(e) => {
              setPage(0);
              setToDate(e.target.value);
            }}
            aria-label="To date"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none dark:border-slate-700 dark:bg-slate-800"
          />

          <div className="flex gap-2">
            <select
              value={`${sortBy}:${sortDir}`}
              onChange={(e) => {
                const [field, dir] = e.target.value.split(':');
                setSortBy(field);
                setSortDir(dir);
                setPage(0);
              }}
              className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none dark:border-slate-700 dark:bg-slate-800"
            >
              <option value="createdAt:desc">Newest First</option>
              <option value="createdAt:asc">Oldest First</option>
              <option value="amount:desc">Highest Amount</option>
              <option value="amount:asc">Lowest Amount</option>
            </select>
          </div>
        </div>
      </div>

      {/* Ledger Table */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        {loading ? (
          <LoadingState label="Querying transaction ledger..." />
        ) : !data || data.items.length === 0 ? (
          <EmptyState
            icon={<ArrowLeftRight className="h-6 w-6" />}
            title="No matching transactions"
            description="Adjust your search or date filters, or perform a wallet or group transaction."
          />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                    <th className="py-2.5 pr-4">Reference</th>
                    <th className="py-2.5 pr-4">Category</th>
                    <th className="py-2.5 pr-4">Sender</th>
                    <th className="py-2.5 pr-4">Receiver</th>
                    <th className="py-2.5 pr-4">Description</th>
                    <th className="py-2.5 pr-4">Date &amp; Time</th>
                    <th className="py-2.5 pr-4">Status</th>
                    <th className="py-2.5 text-right">Amount</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {data.items.map((tx) => (
                    <tr key={tx.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/30">
                      <td className="py-3 pr-4 font-mono text-xs text-slate-500">{tx.referenceCode}</td>
                      <td className="py-3 pr-4">
                        <StatusBadge
                          label={TX_CATEGORY_LABELS[tx.displayCategory] || tx.displayCategory}
                          tone={
                            tx.direction === 'CREDIT'
                              ? 'emerald'
                              : tx.direction === 'DEBIT'
                                ? 'rose'
                                : 'brand'
                          }
                        />
                      </td>
                      <td className="py-3 pr-4 text-xs text-slate-600 dark:text-slate-300">
                        {tx.senderFullName ? `${tx.senderFullName} (@${tx.senderUsername})` : 'System / External'}
                      </td>
                      <td className="py-3 pr-4 text-xs text-slate-600 dark:text-slate-300">
                        {tx.receiverFullName
                          ? `${tx.receiverFullName} (@${tx.receiverUsername})`
                          : tx.groupName
                            ? `Group: ${tx.groupName}`
                            : '—'}
                      </td>
                      <td className="py-3 pr-4 text-slate-800 dark:text-slate-200">{tx.description}</td>
                      <td className="py-3 pr-4 text-xs text-slate-500">{formatDateTime(tx.createdAt)}</td>
                      <td className="py-3 pr-4">
                        <StatusBadge label={tx.status} tone="emerald" />
                      </td>
                      <td
                        className={`py-3 text-right font-semibold tabular-nums ${
                          tx.direction === 'CREDIT'
                            ? 'text-emerald-600'
                            : tx.direction === 'DEBIT'
                              ? 'text-rose-600'
                              : 'text-slate-800 dark:text-slate-200'
                        }`}
                      >
                        {tx.direction === 'CREDIT' ? '+' : tx.direction === 'DEBIT' ? '-' : ''}
                        {formatINR(tx.amount)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-4 text-xs text-slate-500 dark:border-slate-800">
              <span>
                Showing page {data.page + 1} of {Math.max(data.totalPages, 1)} ({data.totalElements} total records)
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={page <= 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1.5 font-medium disabled:opacity-40 dark:border-slate-700"
                >
                  <ChevronLeft className="h-3.5 w-3.5" /> Prev
                </button>
                <button
                  type="button"
                  disabled={page + 1 >= data.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1.5 font-medium disabled:opacity-40 dark:border-slate-700"
                >
                  Next <ChevronRight className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
};
