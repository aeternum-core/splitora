import React, { useEffect, useState } from 'react';
import { BarChart3 } from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { EmptyState, LoadingState } from '../components/UiPrimitives';
import { extractApiError } from '../services/apiClient';
import { analyticsApi } from '../services/splitoraApi';
import type { AnalyticsData } from '../types';
import { CATEGORY_LABELS, formatINR } from '../utils/format';

const PIE_COLORS = ['#0F766E', '#0284C7', '#4F46E5', '#D97706', '#059669', '#E11D48', '#7C3AED', '#475569'];

export const AnalyticsPage: React.FC = () => {
  const [data, setData] = useState<AnalyticsData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    analyticsApi
      .getAnalytics()
      .then(setData)
      .catch((err) => setError(extractApiError(err, 'Failed to load analytics.')))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <LoadingState label="Generating spending & cashflow analytics..." />;

  if (error || !data) {
    return (
      <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">
        {error || 'Analytics unavailable.'}
      </div>
    );
  }

  const hasAnyData =
    data.monthlySpending.length > 0 ||
    data.categoryBreakdown.length > 0 ||
    data.groupSpendingComparison.length > 0 ||
    data.paymentActivityTimeline.length > 0;

  if (!hasAnyData) {
    return (
      <EmptyState
        icon={<BarChart3 className="h-6 w-6" />}
        title="No analytics data yet"
        description="Once you fund your wallet, transfer funds, or split expenses in a group, live charts will appear here."
      />
    );
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      {/* 1. Monthly Spending */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Monthly Spending &amp; Cashflow
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">Monthly incoming funds, shared expense shares, and outgoing transfers</p>
        <div className="mt-4 h-72 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={data.monthlySpending}>
              <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
              <XAxis dataKey="month" tick={{ fontSize: 12 }} />
              <YAxis tick={{ fontSize: 12 }} />
              <Tooltip formatter={(v: number) => formatINR(v)} />
              <Legend />
              <Bar dataKey="incomingFunds" name="Incoming" fill="#10B981" radius={[6, 6, 0, 0]} />
              <Bar dataKey="sharedExpenses" name="Expense Share" fill="#0F766E" radius={[6, 6, 0, 0]} />
              <Bar dataKey="walletTransfersOut" name="Outgoing" fill="#F43F5E" radius={[6, 6, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* 2. Expense Category Breakdown */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Expense Category Breakdown
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">Distribution of active shared expenses across categories</p>
        {data.categoryBreakdown.length === 0 ? (
          <div className="mt-6">
            <EmptyState
              icon={<BarChart3 className="h-5 w-5" />}
              title="No categorized expenses yet"
              description="Record shared expenses to view category distribution."
            />
          </div>
        ) : (
          <div className="mt-4 h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={data.categoryBreakdown.map((c) => ({
                    ...c,
                    label: CATEGORY_LABELS[c.category] || c.category,
                  }))}
                  dataKey="amount"
                  nameKey="label"
                  cx="50%"
                  cy="50%"
                  innerRadius={55}
                  outerRadius={95}
                  paddingAngle={3}
                >
                  {data.categoryBreakdown.map((_, idx) => (
                    <Cell key={idx} fill={PIE_COLORS[idx % PIE_COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip formatter={(v: number) => formatINR(v)} />
                <Legend />
              </PieChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>

      {/* 3. Group Spending Comparison */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Group Spending Comparison
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">Total group spend compared to your personal share</p>
        {data.groupSpendingComparison.length === 0 ? (
          <div className="mt-6">
            <EmptyState
              icon={<BarChart3 className="h-5 w-5" />}
              title="No group spending yet"
              description="Join or create a group and record expenses to compare group spending."
            />
          </div>
        ) : (
          <div className="mt-4 h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={data.groupSpendingComparison}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                <XAxis dataKey="groupName" tick={{ fontSize: 12 }} />
                <YAxis tick={{ fontSize: 12 }} />
                <Tooltip formatter={(v: number) => formatINR(v)} />
                <Legend />
                <Bar dataKey="totalSpent" name="Total Group Spend" fill="#0284C7" radius={[6, 6, 0, 0]} />
                <Bar dataKey="userShare" name="Your Share" fill="#0F766E" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>

      {/* 4. Payment Activity Timeline */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Payment Activity Timeline
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">Daily wallet inflows vs outflows over time</p>
        {data.paymentActivityTimeline.length === 0 ? (
          <div className="mt-6">
            <EmptyState
              icon={<BarChart3 className="h-5 w-5" />}
              title="No wallet payment activity yet"
              description="Top up your wallet or complete transfers to see your daily timeline."
            />
          </div>
        ) : (
          <div className="mt-4 h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={data.paymentActivityTimeline}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                <YAxis tick={{ fontSize: 12 }} />
                <Tooltip formatter={(v: number) => formatINR(v)} />
                <Legend />
                <Area
                  type="monotone"
                  dataKey="inflow"
                  name="Wallet Inflow"
                  stroke="#059669"
                  fill="#10B981"
                  fillOpacity={0.2}
                />
                <Area
                  type="monotone"
                  dataKey="outflow"
                  name="Wallet Outflow"
                  stroke="#E11D48"
                  fill="#F43F5E"
                  fillOpacity={0.2}
                />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>
    </div>
  );
};
