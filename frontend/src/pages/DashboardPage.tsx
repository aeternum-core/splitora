import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowDownLeft,
  ArrowRight,
  ArrowUpRight,
  Handshake,
  Plus,
  Receipt,
  Send,
  Users,
  Wallet,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { extractApiError } from '../services/apiClient';
import { analyticsApi } from '../services/splitoraApi';
import type { AnalyticsData, DashboardSummary } from '../types';
import { formatDateTime, formatINR, TX_CATEGORY_LABELS } from '../utils/format';

export const DashboardPage: React.FC = () => {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [analytics, setAnalytics] = useState<AnalyticsData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    Promise.all([analyticsApi.getDashboardSummary(), analyticsApi.getAnalytics()])
      .then(([sumData, anaData]) => {
        if (!active) return;
        setSummary(sumData);
        setAnalytics(anaData);
      })
      .catch((err) => {
        if (active) setError(extractApiError(err, 'Failed to load dashboard.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  if (loading) return <LoadingState label="Loading your financial overview..." />;

  if (error || !summary) {
    return (
      <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/40 dark:text-rose-300">
        {error || 'Dashboard unavailable.'}
      </div>
    );
  }

  const statCards = [
    {
      label: 'Wallet Balance',
      value: formatINR(summary.walletBalance),
      sub: 'Available simulated balance',
      icon: <Wallet className="h-5 w-5 text-brand-700 dark:text-brand-400" />,
      tone: 'bg-brand-50 dark:bg-brand-950/40',
    },
    {
      label: 'Amount Receivable',
      value: formatINR(summary.amountReceivable),
      sub: 'Owed to you across groups',
      icon: <ArrowDownLeft className="h-5 w-5 text-emerald-600" />,
      tone: 'bg-emerald-50 dark:bg-emerald-950/40',
    },
    {
      label: 'Amount Owed',
      value: formatINR(summary.amountOwed),
      sub: `${summary.pendingSettlementsCount} pending settlements`,
      icon: <ArrowUpRight className="h-5 w-5 text-rose-600" />,
      tone: 'bg-rose-50 dark:bg-rose-950/40',
    },
    {
      label: 'Shared Expenses',
      value: formatINR(summary.totalSharedExpenses),
      sub: `${summary.activeGroupsCount} active groups`,
      icon: <Receipt className="h-5 w-5 text-indigo-600" />,
      tone: 'bg-indigo-50 dark:bg-indigo-950/40',
    },
  ];

  return (
    <div className="space-y-6">
      {/* Quick Actions Banner */}
      <div className="flex flex-col justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-900">
        <div>
          <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
            Financial Summary
          </h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Total Paid: <span className="font-semibold tabular-nums text-slate-700 dark:text-slate-200">{formatINR(summary.totalMoneyPaid)}</span> · Total Received:{' '}
            <span className="font-semibold tabular-nums text-slate-700 dark:text-slate-200">{formatINR(summary.totalMoneyReceived)}</span>
          </p>
        </div>
        <div className="flex flex-wrap gap-2.5">
          <Link
            to="/wallet"
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3.5 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <Plus className="h-3.5 w-3.5" /> Add Funds
          </Link>
          <Link
            to="/send-money"
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3.5 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <Send className="h-3.5 w-3.5" /> Send Money
          </Link>
          <Link
            to="/groups"
            className="inline-flex items-center gap-1.5 rounded-xl bg-brand-700 px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-brand-800"
          >
            <Users className="h-3.5 w-3.5" /> Manage Groups
          </Link>
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {statCards.map((card) => (
          <div
            key={card.label}
            className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs dark:border-slate-800 dark:bg-slate-900"
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                {card.label}
              </span>
              <div className={`rounded-xl p-2 ${card.tone}`}>{card.icon}</div>
            </div>
            <p className="mt-3 font-display text-2xl font-bold tabular-nums text-slate-900 dark:text-white">
              {card.value}
            </p>
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">{card.sub}</p>
          </div>
        ))}
      </div>

      {/* Chart + Suggested Settlements */}
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="rounded-2xl border border-slate-200 bg-white p-5 lg:col-span-2 dark:border-slate-800 dark:bg-slate-900">
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
                Monthly Cashflow &amp; Shared Spending
              </h3>
              <p className="text-xs text-slate-500">Live PostgreSQL transaction &amp; expense ledger</p>
            </div>
            <Link to="/analytics" className="text-xs font-semibold text-brand-700 hover:underline dark:text-brand-400">
              Full Analytics →
            </Link>
          </div>

          {!analytics || analytics.monthlySpending.length === 0 ? (
            <EmptyState
              icon={<Receipt className="h-5 w-5" />}
              title="No monthly spending yet"
              description="Add simulated funds, send money, or record a group expense to populate real-time charts."
            />
          ) : (
            <div className="h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={analytics.monthlySpending}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                  <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                  <YAxis tick={{ fontSize: 12 }} />
                  <Tooltip formatter={(v: number) => formatINR(v)} />
                  <Bar dataKey="incomingFunds" name="Inflow" fill="#10B981" radius={[6, 6, 0, 0]} />
                  <Bar dataKey="sharedExpenses" name="Your Expense Share" fill="#0F766E" radius={[6, 6, 0, 0]} />
                  <Bar dataKey="walletTransfersOut" name="Outflow" fill="#F43F5E" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="mb-4 flex items-center justify-between">
            <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
              Suggested Settlements
            </h3>
            <Link to="/settlements" className="text-xs font-semibold text-brand-700 hover:underline dark:text-brand-400">
              View All
            </Link>
          </div>

          {summary.topSuggestedSettlements.length === 0 ? (
            <EmptyState
              icon={<Handshake className="h-5 w-5" />}
              title="All settled up"
              description="You have no outstanding simplified settlements across your groups."
            />
          ) : (
            <div className="space-y-2.5">
              {summary.topSuggestedSettlements.map((t, idx) => (
                <div
                  key={`${t.fromUserId}-${t.toUserId}-${idx}`}
                  className="flex items-center justify-between rounded-xl border border-slate-100 bg-slate-50/70 p-3 dark:border-slate-800 dark:bg-slate-800/40"
                >
                  <div className="min-w-0">
                    <p className="truncate text-xs font-semibold text-slate-900 dark:text-white">
                      {t.fromFullName} <ArrowRight className="inline h-3 w-3 text-slate-400" /> {t.toFullName}
                    </p>
                    <p className="text-[11px] text-slate-500">
                      @{t.fromUsername} → @{t.toUsername}
                    </p>
                  </div>
                  <span className="ml-3 shrink-0 font-display text-sm font-bold tabular-nums text-brand-700 dark:text-brand-400">
                    {formatINR(t.amount)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Recent Transactions */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
            Recent Transactions
          </h3>
          <Link to="/transactions" className="text-xs font-semibold text-brand-700 hover:underline dark:text-brand-400">
            Full Ledger →
          </Link>
        </div>

        {summary.recentTransactions.length === 0 ? (
          <EmptyState
            icon={<Wallet className="h-5 w-5" />}
            title="No transactions recorded"
            description="Your wallet funding, peer transfers, shared expenses, and settlements will appear here."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                  <th className="py-2.5 pr-4">Reference</th>
                  <th className="py-2.5 pr-4">Category</th>
                  <th className="py-2.5 pr-4">Description</th>
                  <th className="py-2.5 pr-4">Date</th>
                  <th className="py-2.5 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {summary.recentTransactions.map((tx) => (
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
                    <td className="py-3 pr-4 text-slate-700 dark:text-slate-200">{tx.description}</td>
                    <td className="py-3 pr-4 text-xs text-slate-500">{formatDateTime(tx.createdAt)}</td>
                    <td
                      className={`py-3 text-right font-semibold tabular-nums ${
                        tx.direction === 'CREDIT'
                          ? 'text-emerald-600'
                          : tx.direction === 'DEBIT'
                            ? 'text-rose-600'
                            : 'text-slate-700 dark:text-slate-200'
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
        )}
      </div>
    </div>
  );
};
