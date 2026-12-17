import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Edit3, Plus, Receipt, RotateCcw } from 'lucide-react';
import { ExpenseFormModal } from '../components/ExpenseFormModal';
import { ConfirmDialog } from '../components/Modal';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { expenseApi, groupApi } from '../services/splitoraApi';
import type { ExpenseItem, GroupSummary } from '../types';
import { CATEGORY_LABELS, formatDateTime, formatINR } from '../utils/format';

export const SharedExpensesPage: React.FC = () => {
  const { showToast } = useToast();

  const [expenses, setExpenses] = useState<ExpenseItem[]>([]);
  const [groups, setGroups] = useState<GroupSummary[]>([]);
  const [filterGroupId, setFilterGroupId] = useState<string>('ALL');
  const [filterSplit, setFilterSplit] = useState<string>('ALL');
  const [loading, setLoading] = useState(true);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingExpense, setEditingExpense] = useState<ExpenseItem | null>(null);
  const [reversingExpense, setReversingExpense] = useState<ExpenseItem | null>(null);

  const loadData = useCallback(async () => {
    try {
      const [expData, groupData] = await Promise.all([
        expenseApi.list(filterGroupId === 'ALL' ? undefined : Number(filterGroupId)),
        groupApi.list(),
      ]);
      setExpenses(expData);
      setGroups(groupData);
    } catch (err) {
      showToast(extractApiError(err, 'Failed to load shared expenses.'), 'error');
    } finally {
      setLoading(false);
    }
  }, [filterGroupId, showToast]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleReverse = async () => {
    if (!reversingExpense) return;
    try {
      await expenseApi.reverse(reversingExpense.id);
      setReversingExpense(null);
      showToast('Expense reversed while keeping audit history.', 'success');
      await loadData();
    } catch (err) {
      showToast(extractApiError(err, 'Could not reverse expense.'), 'error');
    }
  };

  const filteredExpenses = expenses.filter((e) =>
    filterSplit === 'ALL' ? true : e.splitMethod === filterSplit
  );

  if (loading) return <LoadingState label="Loading shared expenses..." />;

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-900">
        <div>
          <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
            Shared Expenses
          </h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Create and audit expenses split by Equal, Exact, or Percentage methods.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            value={filterGroupId}
            onChange={(e) => setFilterGroupId(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium outline-none dark:border-slate-700 dark:bg-slate-800"
          >
            <option value="ALL">All Groups</option>
            {groups.map((g) => (
              <option key={g.id} value={String(g.id)}>
                {g.name}
              </option>
            ))}
          </select>

          <select
            value={filterSplit}
            onChange={(e) => setFilterSplit(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium outline-none dark:border-slate-700 dark:bg-slate-800"
          >
            <option value="ALL">All Split Methods</option>
            <option value="EQUAL">Equal</option>
            <option value="EXACT">Exact Amount</option>
            <option value="PERCENTAGE">Percentage</option>
          </select>

          <button
            type="button"
            disabled={groups.length === 0}
            onClick={() => {
              setEditingExpense(null);
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-xl bg-brand-700 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-800 disabled:opacity-50"
          >
            <Plus className="h-4 w-4" /> Add Expense
          </button>
        </div>
      </div>

      {groups.length === 0 ? (
        <EmptyState
          icon={<Receipt className="h-6 w-6" />}
          title="Create a group first"
          description="Shared expenses belong to a group. Create a group with friends to begin splitting expenses."
          action={
            <Link
              to="/groups"
              className="rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-800"
            >
              Go to Groups
            </Link>
          }
        />
      ) : filteredExpenses.length === 0 ? (
        <EmptyState
          icon={<Receipt className="h-6 w-6" />}
          title="No matching expenses"
          description="Record a shared expense to calculate participant shares and update group balances."
          action={
            <button
              type="button"
              onClick={() => setModalOpen(true)}
              className="inline-flex items-center gap-2 rounded-xl bg-brand-700 px-4 py-2 text-sm font-semibold text-white"
            >
              <Plus className="h-4 w-4" /> Record Shared Expense
            </button>
          }
        />
      ) : (
        <div className="space-y-3">
          {filteredExpenses.map((exp) => (
            <div
              key={exp.id}
              className={`rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 ${
                exp.status === 'REVERSED' ? 'opacity-65' : ''
              }`}
            >
              <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
                      {exp.description}
                    </h3>
                    <Link
                      to={`/groups/${exp.groupId}`}
                      className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300"
                    >
                      {exp.groupName}
                    </Link>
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
                          setModalOpen(true);
                        }}
                        className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300"
                        title="Edit expense"
                      >
                        <Edit3 className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => setReversingExpense(exp)}
                        className="rounded-lg border border-slate-200 p-1.5 text-rose-600 hover:bg-rose-50 dark:border-slate-700"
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
                    <span>{p.fullName}:</span>
                    <span className="font-semibold tabular-nums">{formatINR(p.shareAmount)}</span>
                  </span>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}

      <ExpenseFormModal
        open={modalOpen}
        onClose={() => {
          setModalOpen(false);
          setEditingExpense(null);
        }}
        onSaved={() => void loadData()}
        groups={groups}
        editingExpense={editingExpense}
      />

      <ConfirmDialog
        open={Boolean(reversingExpense)}
        onClose={() => setReversingExpense(null)}
        onConfirm={handleReverse}
        title="Reverse Shared Expense"
        description={`Reverse "${reversingExpense?.description}" (${formatINR(reversingExpense?.totalAmount)})? The expense remains in audit history as REVERSED.`}
        confirmLabel="Reverse Expense"
        confirmTone="danger"
      />
    </div>
  );
};
