import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Edit3,
  Handshake,
  Plus,
  Receipt,
  RotateCcw,
  ShieldCheck,
  Trash2,
  UserPlus,
  Users,
} from 'lucide-react';
import { Avatar } from '../components/Avatar';
import { ExpenseFormModal } from '../components/ExpenseFormModal';
import { ConfirmDialog } from '../components/Modal';
import { SettlementModal } from '../components/SettlementModal';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { authApi, expenseApi, groupApi, settlementApi } from '../services/splitoraApi';
import type {
  ExpenseItem,
  GroupDetail,
  GroupSummary,
  SuggestedTransfer,
  UserSummary,
} from '../types';
import { CATEGORY_LABELS, formatDateTime, formatINR } from '../utils/format';

export const GroupDetailPage: React.FC = () => {
  const { groupId } = useParams<{ groupId: string }>();
  const { user, refreshProfile } = useAuth();
  const { showToast } = useToast();

  const [detail, setDetail] = useState<GroupDetail | null>(null);
  const [allGroups, setAllGroups] = useState<GroupSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [activeTab, setActiveTab] = useState<'debts' | 'expenses' | 'settlements' | 'members'>('debts');

  const [expenseModalOpen, setExpenseModalOpen] = useState(false);
  const [editingExpense, setEditingExpense] = useState<ExpenseItem | null>(null);
  const [settlementModalOpen, setSettlementModalOpen] = useState(false);
  const [prefillTransfer, setPrefillTransfer] = useState<SuggestedTransfer | null>(null);

  const [reversingExpense, setReversingExpense] = useState<ExpenseItem | null>(null);
  const [memberIdentifier, setMemberIdentifier] = useState('');
  const [memberResults, setMemberResults] = useState<UserSummary[]>([]);
  const [addingMember, setAddingMember] = useState(false);

  const numericGroupId = Number(groupId);

  const loadDetail = useCallback(async () => {
    if (!numericGroupId) return;
    try {
      const [gDetail, gList] = await Promise.all([
        groupApi.getDetail(numericGroupId),
        groupApi.list(),
      ]);
      setDetail(gDetail);
      setAllGroups(gList);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load group details.'));
    } finally {
      setLoading(false);
    }
  }, [numericGroupId]);

  useEffect(() => {
    void loadDetail();
  }, [loadDetail]);

  useEffect(() => {
    const q = memberIdentifier.trim();
    if (q.length < 2) {
      setMemberResults([]);
      return;
    }
    const timer = setTimeout(() => {
      authApi.searchUsers(q).then(setMemberResults).catch(() => setMemberResults([]));
    }, 250);
    return () => clearTimeout(timer);
  }, [memberIdentifier]);

  const handleAddMember = async (identifierToAdd?: string) => {
    const idStr = (identifierToAdd ?? memberIdentifier).trim();
    if (!idStr) return;
    setAddingMember(true);
    try {
      const updated = await groupApi.addMember(numericGroupId, idStr);
      setDetail(updated);
      setMemberIdentifier('');
      setMemberResults([]);
      showToast('Member added to group!', 'success');
    } catch (err) {
      showToast(extractApiError(err, 'Could not add member.'), 'error');
    } finally {
      setAddingMember(false);
    }
  };

  const handleRemoveMember = async (targetUserId: number, username: string) => {
    try {
      const updated = await groupApi.removeMember(numericGroupId, targetUserId);
      setDetail(updated);
      showToast(`Removed @${username} from active members.`, 'info');
    } catch (err) {
      showToast(extractApiError(err, 'Cannot remove member.'), 'error');
    }
  };

  const handleReverseExpense = async () => {
    if (!reversingExpense) return;
    try {
      await expenseApi.reverse(reversingExpense.id);
      setReversingExpense(null);
      showToast('Expense reversed cleanly while preserving accounting history.', 'success');
      await loadDetail();
    } catch (err) {
      showToast(extractApiError(err, 'Failed to reverse expense.'), 'error');
    }
  };

  const handleCompletePending = async (settlementId: number) => {
    try {
      await settlementApi.complete(settlementId);
      await refreshProfile();
      await loadDetail();
      showToast('Settlement completed!', 'success');
    } catch (err) {
      showToast(extractApiError(err, 'Could not complete settlement.'), 'error');
    }
  };

  const handleCancelPending = async (settlementId: number) => {
    try {
      await settlementApi.cancel(settlementId);
      await loadDetail();
      showToast('Pending settlement cancelled.', 'info');
    } catch (err) {
      showToast(extractApiError(err, 'Could not cancel settlement.'), 'error');
    }
  };

  if (loading) return <LoadingState label="Loading group workspace..." />;

  if (error || !detail) {
    return (
      <div className="space-y-4">
        <Link to="/groups" className="inline-flex items-center gap-1.5 text-sm font-medium text-brand-700">
          <ArrowLeft className="h-4 w-4" /> Back to Groups
        </Link>
        <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">
          {error || 'Group not found.'}
        </div>
      </div>
    );
  }

  const { debtSummary } = detail;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-900">
        <div>
          <Link
            to="/groups"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand-700 hover:underline dark:text-brand-400"
          >
            <ArrowLeft className="h-3.5 w-3.5" /> All Groups
          </Link>
          <div className="mt-2 flex items-center gap-3">
            <h2 className="font-display text-2xl font-bold text-slate-900 dark:text-white">
              {detail.name}
            </h2>
            <StatusBadge label={detail.currentUserRole} tone="brand" />
          </div>
          {detail.description && (
            <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">{detail.description}</p>
          )}
        </div>

        <div className="flex flex-wrap gap-2.5">
          <button
            type="button"
            onClick={() => {
              setEditingExpense(null);
              setExpenseModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-brand-800"
          >
            <Plus className="h-4 w-4" /> Add Expense
          </button>
          <button
            type="button"
            onClick={() => {
              setPrefillTransfer(null);
              setSettlementModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <Handshake className="h-4 w-4" /> Record Settlement
          </button>
        </div>
      </div>

      {/* Group KPI Bar */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Total Active Spend</p>
          <p className="mt-1.5 font-display text-xl font-bold tabular-nums text-slate-900 dark:text-white">
            {formatINR(detail.totalExpenses)}
          </p>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Total Outstanding</p>
          <p className="mt-1.5 font-display text-xl font-bold tabular-nums text-amber-600">
            {formatINR(debtSummary.totalOwed)}
          </p>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Suggested Transfers</p>
          <p className="mt-1.5 font-display text-xl font-bold tabular-nums text-brand-700 dark:text-brand-400">
            {debtSummary.suggestedTransferCount}
          </p>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Balance Checksum</p>
          <p className="mt-1.5 flex items-center gap-1.5 font-display text-xl font-bold tabular-nums text-emerald-600">
            <ShieldCheck className="h-5 w-5" />
            {formatINR(debtSummary.balanceChecksum)}
          </p>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3 dark:border-slate-800">
        {(
          [
            { id: 'debts', label: 'Balances & Simplification' },
            { id: 'expenses', label: `Expenses (${detail.expenses.length})` },
            { id: 'settlements', label: `Settlements (${detail.settlements.length})` },
            { id: 'members', label: `Members (${detail.members.filter((m) => m.active).length})` },
          ] as const
        ).map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setActiveTab(tab.id)}
            className={`rounded-xl px-4 py-2 text-sm font-semibold transition ${
              activeTab === tab.id
                ? 'bg-brand-700 text-white'
                : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Tab 1: Balances & Debt Simplification Engine */}
      {activeTab === 'debts' && (
        <div className="grid gap-6 lg:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
              Member Net Balances
            </h3>
            <p className="mt-0.5 text-xs text-slate-500">
              Positive = Receivable (Creditor) · Negative = Owed (Debtor)
            </p>
            <div className="mt-4 space-y-2.5">
              {debtSummary.memberBalances.map((mb) => (
                <div
                  key={mb.userId}
                  className="flex items-center justify-between rounded-xl border border-slate-100 p-3 dark:border-slate-800"
                >
                  <div className="flex items-center gap-3">
                    <Avatar name={mb.fullName} color={mb.avatarColor} size="sm" />
                    <div>
                      <p className="text-sm font-semibold text-slate-900 dark:text-white">
                        {mb.fullName}
                        {!mb.activeMember && (
                          <span className="ml-1.5 text-[11px] font-normal text-slate-400">(former)</span>
                        )}
                      </p>
                      <p className="text-xs text-slate-500">@{mb.username}</p>
                    </div>
                  </div>
                  <div className="text-right">
                    <p
                      className={`font-display text-sm font-bold tabular-nums ${
                        mb.netBalance > 0
                          ? 'text-emerald-600'
                          : mb.netBalance < 0
                            ? 'text-rose-600'
                            : 'text-slate-500'
                      }`}
                    >
                      {mb.netBalance > 0 ? '+' : ''}
                      {formatINR(mb.netBalance)}
                    </p>
                    <p className="text-[11px] font-medium text-slate-400">{mb.position}</p>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <div className="flex items-start justify-between gap-2">
              <div>
                <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
                  Simplified Settlement Plan
                </h3>
                <p className="mt-0.5 text-xs text-slate-500">{debtSummary.algorithmDescription}</p>
              </div>
              <StatusBadge
                label={debtSummary.guaranteedMinimumTransfers ? 'Exact Minimum' : 'Greedy Heuristic'}
                tone={debtSummary.guaranteedMinimumTransfers ? 'emerald' : 'brand'}
              />
            </div>

            <div className="mt-4">
              {debtSummary.allSettled ? (
                <EmptyState
                  icon={<CheckCircle2 className="h-6 w-6 text-emerald-600" />}
                  title="Group is completely settled"
                  description="Every member's net balance is ₹0.00. No transfers are needed."
                />
              ) : (
                <div className="space-y-3">
                  {debtSummary.suggestedTransfers.map((t, idx) => (
                    <div
                      key={`${t.fromUserId}-${t.toUserId}-${idx}`}
                      className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-800/40"
                    >
                      <div>
                        <p className="text-sm font-semibold text-slate-900 dark:text-white">
                          {t.fromFullName} <ArrowRight className="inline h-3.5 w-3.5 text-slate-400" />{' '}
                          {t.toFullName}
                        </p>
                        <p className="text-xs text-slate-500">
                          @{t.fromUsername} pays @{t.toUsername}
                        </p>
                      </div>
                      <div className="flex items-center gap-3">
                        <span className="font-display text-base font-bold tabular-nums text-brand-700 dark:text-brand-400">
                          {formatINR(t.amount)}
                        </span>
                        <button
                          type="button"
                          onClick={() => {
                            setPrefillTransfer(t);
                            setSettlementModalOpen(true);
                          }}
                          className="rounded-lg bg-brand-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-800"
                        >
                          {user?.id === t.fromUserId ? 'Pay Now' : 'Settle'}
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Tab 2: Expenses */}
      {activeTab === 'expenses' && (
        <div className="space-y-3">
          {detail.expenses.length === 0 ? (
            <EmptyState
              icon={<Receipt className="h-6 w-6" />}
              title="No expenses in this group yet"
              description="Record a shared expense with equal, exact, or percentage splitting."
              action={
                <button
                  type="button"
                  onClick={() => {
                    setEditingExpense(null);
                    setExpenseModalOpen(true);
                  }}
                  className="inline-flex items-center gap-2 rounded-xl bg-brand-700 px-4 py-2 text-sm font-semibold text-white"
                >
                  <Plus className="h-4 w-4" /> Add Expense
                </button>
              }
            />
          ) : (
            detail.expenses.map((exp) => (
              <div
                key={exp.id}
                className={`rounded-2xl border bg-white p-5 dark:bg-slate-900 ${
                  exp.status === 'REVERSED'
                    ? 'border-slate-200 opacity-65 dark:border-slate-800'
                    : 'border-slate-200 dark:border-slate-800'
                }`}
              >
                <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h4 className="font-display text-base font-bold text-slate-900 dark:text-white">
                        {exp.description}
                      </h4>
                      <StatusBadge label={CATEGORY_LABELS[exp.category] || exp.category} tone="slate" />
                      <StatusBadge label={exp.splitMethod} tone="brand" />
                      {exp.status === 'REVERSED' && <StatusBadge label="REVERSED" tone="rose" />}
                    </div>
                    <p className="mt-1 text-xs text-slate-500">
                      Paid by <span className="font-semibold text-slate-700 dark:text-slate-300">{exp.paidByFullName}</span> ·{' '}
                      {formatDateTime(exp.expenseDate)}
                    </p>
                  </div>

                  <div className="flex items-center gap-3">
                    <span className="font-display text-lg font-bold tabular-nums text-slate-900 dark:text-white">
                      {formatINR(exp.totalAmount)}
                    </span>
                    {exp.status === 'ACTIVE' && (
                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => {
                            setEditingExpense(exp);
                            setExpenseModalOpen(true);
                          }}
                          className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300"
                          title="Edit via audited reversal"
                        >
                          <Edit3 className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setReversingExpense(exp)}
                          className="rounded-lg border border-slate-200 p-1.5 text-rose-600 hover:bg-rose-50 dark:border-slate-700 dark:hover:bg-rose-950/40"
                          title="Reverse expense"
                        >
                          <RotateCcw className="h-4 w-4" />
                        </button>
                      </div>
                    )}
                  </div>
                </div>

                <div className="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-3 dark:border-slate-800">
                  {exp.participants.map((p) => (
                    <span
                      key={p.userId}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-slate-50 px-2.5 py-1 text-xs text-slate-700 dark:bg-slate-800 dark:text-slate-300"
                    >
                      <span className="font-medium">{p.fullName}:</span>
                      <span className="font-semibold tabular-nums">{formatINR(p.shareAmount)}</span>
                    </span>
                  ))}
                </div>
              </div>
            ))
          )}
        </div>
      )}

      {/* Tab 3: Settlements */}
      {activeTab === 'settlements' && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          {detail.settlements.length === 0 ? (
            <EmptyState
              icon={<Handshake className="h-6 w-6" />}
              title="No settlements recorded yet"
              description="Record a wallet or external settlement to reduce outstanding group balances."
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                    <th className="py-2.5 pr-4">Reference</th>
                    <th className="py-2.5 pr-4">Payer → Receiver</th>
                    <th className="py-2.5 pr-4">Method</th>
                    <th className="py-2.5 pr-4">Status</th>
                    <th className="py-2.5 pr-4">Date</th>
                    <th className="py-2.5 pr-4 text-right">Amount</th>
                    <th className="py-2.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {detail.settlements.map((s) => (
                    <tr key={s.id}>
                      <td className="py-3 pr-4 font-mono text-xs text-slate-500">{s.referenceCode}</td>
                      <td className="py-3 pr-4 font-medium text-slate-900 dark:text-white">
                        {s.payerFullName} → {s.receiverFullName}
                      </td>
                      <td className="py-3 pr-4 text-xs text-slate-500">{s.paymentMethod}</td>
                      <td className="py-3 pr-4">
                        <StatusBadge
                          label={s.status}
                          tone={s.status === 'COMPLETED' ? 'emerald' : s.status === 'PENDING' ? 'amber' : 'slate'}
                        />
                      </td>
                      <td className="py-3 pr-4 text-xs text-slate-500">
                        {formatDateTime(s.settledAt || s.createdAt)}
                      </td>
                      <td className="py-3 pr-4 text-right font-semibold tabular-nums">
                        {formatINR(s.amount)}
                      </td>
                      <td className="py-3 text-right">
                        {s.status === 'PENDING' && (
                          <div className="inline-flex gap-1.5">
                            <button
                              type="button"
                              onClick={() => handleCompletePending(s.id)}
                              className="rounded-lg bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
                            >
                              Complete
                            </button>
                            <button
                              type="button"
                              onClick={() => handleCancelPending(s.id)}
                              className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300"
                            >
                              Cancel
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Tab 4: Members */}
      {activeTab === 'members' && (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 lg:col-span-2 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
              Group Members
            </h3>
            <div className="mt-4 space-y-2.5">
              {detail.members
                .filter((m) => m.active)
                .map((m) => (
                  <div
                    key={m.userId}
                    className="flex items-center justify-between rounded-xl border border-slate-100 p-3 dark:border-slate-800"
                  >
                    <div className="flex items-center gap-3">
                      <Avatar name={m.fullName} color={m.avatarColor} />
                      <div>
                        <div className="flex items-center gap-2">
                          <p className="text-sm font-semibold text-slate-900 dark:text-white">
                            {m.fullName}
                          </p>
                          <StatusBadge label={m.role} tone={m.role === 'OWNER' ? 'brand' : 'slate'} />
                        </div>
                        <p className="text-xs text-slate-500">
                          @{m.username} · {m.email}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-3">
                      <span
                        className={`text-sm font-semibold tabular-nums ${
                          m.netBalance > 0
                            ? 'text-emerald-600'
                            : m.netBalance < 0
                              ? 'text-rose-600'
                              : 'text-slate-500'
                        }`}
                      >
                        {formatINR(m.netBalance)}
                      </span>
                      {m.role !== 'OWNER' &&
                        (detail.currentUserRole === 'OWNER' || m.userId === user?.id) && (
                          <button
                            type="button"
                            onClick={() => handleRemoveMember(m.userId, m.username)}
                            className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                            title="Remove settled member"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        )}
                    </div>
                  </div>
                ))}
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
            <h3 className="flex items-center gap-2 font-display text-base font-bold text-slate-900 dark:text-white">
              <UserPlus className="h-4 w-4 text-brand-700" /> Add Member
            </h3>
            <p className="mt-1 text-xs text-slate-500">
              Invite a registered Splitora user by username or email.
            </p>
            <div className="mt-4 space-y-3">
              <input
                type="text"
                value={memberIdentifier}
                onChange={(e) => setMemberIdentifier(e.target.value)}
                placeholder="Search username or email"
                className="w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
              {memberResults.length > 0 && (
                <div className="max-h-44 overflow-y-auto rounded-xl border border-slate-200 p-1.5 dark:border-slate-700">
                  {memberResults.map((u) => (
                    <button
                      key={u.id}
                      type="button"
                      onClick={() => handleAddMember(u.username)}
                      className="flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-left hover:bg-slate-50 dark:hover:bg-slate-800"
                    >
                      <Avatar name={u.fullName} color={u.avatarColor} size="sm" />
                      <div>
                        <p className="text-xs font-semibold">{u.fullName}</p>
                        <p className="text-[11px] text-slate-500">@{u.username}</p>
                      </div>
                    </button>
                  ))}
                </div>
              )}
              <button
                type="button"
                disabled={addingMember || !memberIdentifier.trim()}
                onClick={() => handleAddMember()}
                className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-800 disabled:opacity-50"
              >
                <Users className="h-4 w-4" />
                {addingMember ? 'Adding...' : 'Add to Group'}
              </button>
            </div>
          </div>
        </div>
      )}

      <ExpenseFormModal
        open={expenseModalOpen}
        onClose={() => {
          setExpenseModalOpen(false);
          setEditingExpense(null);
        }}
        onSaved={() => void loadDetail()}
        groups={allGroups}
        initialGroupId={numericGroupId}
        editingExpense={editingExpense}
      />

      <SettlementModal
        open={settlementModalOpen}
        onClose={() => setSettlementModalOpen(false)}
        onSettled={() => void loadDetail()}
        groupId={numericGroupId}
        groupName={detail.name}
        members={detail.members}
        prefill={prefillTransfer}
      />

      <ConfirmDialog
        open={Boolean(reversingExpense)}
        onClose={() => setReversingExpense(null)}
        onConfirm={handleReverseExpense}
        title="Reverse Shared Expense"
        description={`Reverse "${reversingExpense?.description}" (${formatINR(reversingExpense?.totalAmount)})? The record remains in audit history as REVERSED, and group balances will be recalculated immediately.`}
        confirmLabel="Reverse Expense"
        confirmTone="danger"
      />
    </div>
  );
};
