import React, { useEffect, useMemo, useState } from 'react';
import { Check, Info } from 'lucide-react';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { expenseApi, groupApi } from '../services/splitoraApi';
import type { ExpenseCategory, ExpenseItem, GroupDetail, GroupSummary, SplitMethod } from '../types';
import { CATEGORY_LABELS, formatINR, generateIdempotencyKey } from '../utils/format';
import { Modal } from './Modal';

interface ExpenseFormModalProps {
  open: boolean;
  onClose: () => void;
  onSaved: () => void;
  groups: GroupSummary[];
  initialGroupId?: number;
  editingExpense?: ExpenseItem | null;
}

const CATEGORIES: ExpenseCategory[] = [
  'FOOD',
  'TRAVEL',
  'UTILITIES',
  'RENT',
  'ENTERTAINMENT',
  'SHOPPING',
  'HEALTH',
  'GENERAL',
];

export const ExpenseFormModal: React.FC<ExpenseFormModalProps> = ({
  open,
  onClose,
  onSaved,
  groups,
  initialGroupId,
  editingExpense,
}) => {
  const { showToast } = useToast();

  const [selectedGroupId, setSelectedGroupId] = useState<number | ''>('');
  const [groupDetail, setGroupDetail] = useState<GroupDetail | null>(null);
  const [paidByUserId, setPaidByUserId] = useState<number | ''>('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<ExpenseCategory>('FOOD');
  const [totalAmountStr, setTotalAmountStr] = useState('');
  const [splitMethod, setSplitMethod] = useState<SplitMethod>('EQUAL');
  const [selectedUserIds, setSelectedUserIds] = useState<number[]>([]);
  const [exactAmounts, setExactAmounts] = useState<Record<number, string>>({});
  const [percentages, setPercentages] = useState<Record<number, string>>({});
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    setError('');
    if (editingExpense) {
      setSelectedGroupId(editingExpense.groupId);
      setPaidByUserId(editingExpense.paidByUserId);
      setDescription(editingExpense.description);
      setCategory(editingExpense.category);
      setTotalAmountStr(editingExpense.totalAmount.toFixed(2));
      setSplitMethod(editingExpense.splitMethod);
      const ids = editingExpense.participants.map((p) => p.userId);
      setSelectedUserIds(ids);
      const exactMap: Record<number, string> = {};
      const pctMap: Record<number, string> = {};
      editingExpense.participants.forEach((p) => {
        exactMap[p.userId] = p.shareAmount.toFixed(2);
        pctMap[p.userId] = p.sharePercentage != null ? String(Number(p.sharePercentage)) : '';
      });
      setExactAmounts(exactMap);
      setPercentages(pctMap);
    } else {
      const defaultGroup = initialGroupId ?? (groups.length > 0 ? groups[0].id : '');
      setSelectedGroupId(defaultGroup);
      setDescription('');
      setCategory('FOOD');
      setTotalAmountStr('');
      setSplitMethod('EQUAL');
      setExactAmounts({});
      setPercentages({});
    }
  }, [open, editingExpense, initialGroupId, groups]);

  useEffect(() => {
    if (!open || !selectedGroupId) {
      setGroupDetail(null);
      return;
    }
    let cancelled = false;
    groupApi
      .getDetail(Number(selectedGroupId))
      .then((detail) => {
        if (cancelled) return;
        setGroupDetail(detail);
        const activeMembers = detail.members.filter((m) => m.active);
        if (!editingExpense) {
          if (activeMembers.length > 0) {
            setPaidByUserId(activeMembers[0].userId);
            setSelectedUserIds(activeMembers.map((m) => m.userId));
          }
        }
      })
      .catch(() => {
        if (!cancelled) setGroupDetail(null);
      });
    return () => {
      cancelled = true;
    };
  }, [open, selectedGroupId, editingExpense]);

  const activeMembers = useMemo(
    () => (groupDetail ? groupDetail.members.filter((m) => m.active) : []),
    [groupDetail]
  );

  const totalAmountNum = useMemo(() => {
    const parsed = parseFloat(totalAmountStr);
    return Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
  }, [totalAmountStr]);

  const previewShares = useMemo(() => {
    if (selectedUserIds.length === 0 || totalAmountNum <= 0) return new Map<number, number>();
    const map = new Map<number, number>();
    const totalPaise = Math.round(totalAmountNum * 100);

    if (splitMethod === 'EQUAL') {
      const sorted = [...selectedUserIds].sort((a, b) => a - b);
      const base = Math.floor(totalPaise / sorted.length);
      const rem = totalPaise % sorted.length;
      sorted.forEach((uid, idx) => {
        map.set(uid, (base + (idx < rem ? 1 : 0)) / 100);
      });
    } else if (splitMethod === 'EXACT') {
      selectedUserIds.forEach((uid) => {
        const val = parseFloat(exactAmounts[uid] || '0');
        map.set(uid, Number.isFinite(val) ? val : 0);
      });
    } else {
      selectedUserIds.forEach((uid) => {
        const pct = parseFloat(percentages[uid] || '0');
        map.set(uid, Number.isFinite(pct) ? (totalAmountNum * pct) / 100 : 0);
      });
    }
    return map;
  }, [selectedUserIds, totalAmountNum, splitMethod, exactAmounts, percentages]);

  const exactSum = useMemo(
    () => selectedUserIds.reduce((acc, uid) => acc + (parseFloat(exactAmounts[uid] || '0') || 0), 0),
    [selectedUserIds, exactAmounts]
  );

  const pctSum = useMemo(
    () => selectedUserIds.reduce((acc, uid) => acc + (parseFloat(percentages[uid] || '0') || 0), 0),
    [selectedUserIds, percentages]
  );

  const toggleParticipant = (userId: number) => {
    setSelectedUserIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (!selectedGroupId) {
      setError('Please select a group.');
      return;
    }
    if (!paidByUserId) {
      setError('Please select who paid.');
      return;
    }
    if (description.trim().length < 2) {
      setError('Please enter a short description for this expense.');
      return;
    }
    if (totalAmountNum <= 0) {
      setError('Expense amount must be greater than ₹0.00.');
      return;
    }
    if (selectedUserIds.length === 0) {
      setError('Select at least one participant.');
      return;
    }

    if (splitMethod === 'EXACT' && Math.abs(exactSum - totalAmountNum) > 0.005) {
      setError(`Exact amounts (₹${exactSum.toFixed(2)}) must sum to ₹${totalAmountNum.toFixed(2)}.`);
      return;
    }
    if (splitMethod === 'PERCENTAGE' && Math.abs(pctSum - 100) > 0.005) {
      setError(`Percentages (${pctSum.toFixed(2)}%) must sum to exactly 100%.`);
      return;
    }

    const participants = selectedUserIds.map((uid) => ({
      userId: uid,
      exactAmount: splitMethod === 'EXACT' ? Number((parseFloat(exactAmounts[uid] || '0') || 0).toFixed(2)) : undefined,
      percentage: splitMethod === 'PERCENTAGE' ? Number((parseFloat(percentages[uid] || '0') || 0).toFixed(4)) : undefined,
    }));

    setSubmitting(true);
    try {
      if (editingExpense) {
        await expenseApi.update(editingExpense.id, {
          paidByUserId: Number(paidByUserId),
          description: description.trim(),
          category,
          totalAmount: Number(totalAmountNum.toFixed(2)),
          splitMethod,
          participants,
        });
        showToast('Expense updated via audited reversal & replacement.', 'success');
      } else {
        await expenseApi.create({
          groupId: Number(selectedGroupId),
          paidByUserId: Number(paidByUserId),
          description: description.trim(),
          category,
          totalAmount: Number(totalAmountNum.toFixed(2)),
          splitMethod,
          participants,
          idempotencyKey: generateIdempotencyKey('exp'),
        });
        showToast('Shared expense recorded successfully!', 'success');
      }
      onSaved();
      onClose();
    } catch (err) {
      setError(extractApiError(err, 'Could not save shared expense.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={editingExpense ? 'Edit Shared Expense' : 'Record Shared Expense'}
      subtitle={
        editingExpense
          ? 'Modifications create an audited reversal of the previous entry and record the corrected split.'
          : 'Split expenses equally, by exact rupee amounts, or by percentages.'
      }
      maxWidth="max-w-2xl"
    >
      {error && (
        <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/50 dark:text-rose-300">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Group
            </label>
            <select
              value={selectedGroupId}
              disabled={Boolean(editingExpense)}
              onChange={(e) => setSelectedGroupId(e.target.value ? Number(e.target.value) : '')}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-600 disabled:bg-slate-100 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            >
              <option value="">Select a group</option>
              {groups.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Paid By
            </label>
            <select
              value={paidByUserId}
              onChange={(e) => setPaidByUserId(e.target.value ? Number(e.target.value) : '')}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            >
              {activeMembers.map((m) => (
                <option key={m.userId} value={m.userId}>
                  {m.fullName} (@{m.username})
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <div className="sm:col-span-2">
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Description
            </label>
            <input
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="e.g. Dinner at Fisherman's Wharf"
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Category
            </label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value as ExpenseCategory)}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            >
              {CATEGORIES.map((c) => (
                <option key={c} value={c}>
                  {CATEGORY_LABELS[c]}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Total Amount (INR)
            </label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              value={totalAmountStr}
              onChange={(e) => setTotalAmountStr(e.target.value)}
              placeholder="0.00"
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm font-semibold tabular-nums outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Split Method
            </label>
            <div className="mt-1.5 grid grid-cols-3 gap-1.5 rounded-xl bg-slate-100 p-1 dark:bg-slate-800">
              {(['EQUAL', 'EXACT', 'PERCENTAGE'] as SplitMethod[]).map((method) => (
                <button
                  key={method}
                  type="button"
                  onClick={() => setSplitMethod(method)}
                  className={`rounded-lg py-2 text-xs font-semibold transition ${
                    splitMethod === method
                      ? 'bg-white text-brand-700 shadow-sm dark:bg-slate-700 dark:text-brand-300'
                      : 'text-slate-600 hover:text-slate-900 dark:text-slate-400'
                  }`}
                >
                  {method === 'EQUAL' ? 'Equal' : method === 'EXACT' ? 'Exact ₹' : 'Percent %'}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Participants List */}
        <div>
          <div className="mb-2 flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
              Participants ({selectedUserIds.length} selected)
            </span>
            {splitMethod === 'EXACT' && (
              <span
                className={`text-xs font-semibold tabular-nums ${
                  Math.abs(exactSum - totalAmountNum) <= 0.005 ? 'text-emerald-600' : 'text-amber-600'
                }`}
              >
                Allocated: {formatINR(exactSum)} / {formatINR(totalAmountNum)}
              </span>
            )}
            {splitMethod === 'PERCENTAGE' && (
              <span
                className={`text-xs font-semibold tabular-nums ${
                  Math.abs(pctSum - 100) <= 0.005 ? 'text-emerald-600' : 'text-amber-600'
                }`}
              >
                Total: {pctSum.toFixed(2)}% / 100%
              </span>
            )}
          </div>

          <div className="max-h-56 space-y-2 overflow-y-auto rounded-xl border border-slate-200 p-2.5 dark:border-slate-700">
            {activeMembers.map((member) => {
              const checked = selectedUserIds.includes(member.userId);
              const previewVal = previewShares.get(member.userId) ?? 0;
              return (
                <div
                  key={member.userId}
                  className={`flex items-center justify-between gap-3 rounded-xl px-3 py-2 transition ${
                    checked ? 'bg-brand-50/60 dark:bg-brand-950/30' : 'bg-slate-50/60 dark:bg-slate-800/40'
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => toggleParticipant(member.userId)}
                    className="flex flex-1 items-center gap-3 text-left"
                  >
                    <span
                      className={`flex h-5 w-5 items-center justify-center rounded-md border ${
                        checked
                          ? 'border-brand-700 bg-brand-700 text-white'
                          : 'border-slate-300 bg-white dark:border-slate-600 dark:bg-slate-800'
                      }`}
                    >
                      {checked && <Check className="h-3.5 w-3.5" />}
                    </span>
                    <div>
                      <p className="text-sm font-medium text-slate-900 dark:text-white">{member.fullName}</p>
                      <p className="text-xs text-slate-500">@{member.username}</p>
                    </div>
                  </button>

                  {checked && splitMethod === 'EQUAL' && (
                    <span className="text-sm font-semibold tabular-nums text-slate-700 dark:text-slate-200">
                      {formatINR(previewVal)}
                    </span>
                  )}

                  {checked && splitMethod === 'EXACT' && (
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={exactAmounts[member.userId] ?? ''}
                      onChange={(e) =>
                        setExactAmounts((prev) => ({ ...prev, [member.userId]: e.target.value }))
                      }
                      placeholder="0.00"
                      className="w-28 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-right text-sm tabular-nums outline-none focus:border-brand-600 dark:border-slate-600 dark:bg-slate-800"
                    />
                  )}

                  {checked && splitMethod === 'PERCENTAGE' && (
                    <div className="flex items-center gap-2">
                      <span className="text-xs tabular-nums text-slate-500">
                        ({formatINR(previewVal)})
                      </span>
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        max="100"
                        value={percentages[member.userId] ?? ''}
                        onChange={(e) =>
                          setPercentages((prev) => ({ ...prev, [member.userId]: e.target.value }))
                        }
                        placeholder="0%"
                        className="w-24 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-right text-sm tabular-nums outline-none focus:border-brand-600 dark:border-slate-600 dark:bg-slate-800"
                      />
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>

        <div className="flex items-center gap-2 rounded-xl bg-slate-50 px-3 py-2 text-xs text-slate-500 dark:bg-slate-800/60 dark:text-slate-400">
          <Info className="h-4 w-4 shrink-0 text-brand-600" />
          <span>
            Remaining paise from uneven divisions are distributed deterministically on the backend using exact integer paise math.
          </span>
        </div>

        <div className="flex justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="rounded-xl bg-brand-700 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-brand-800 disabled:opacity-60"
          >
            {submitting ? 'Saving...' : editingExpense ? 'Save Correction' : 'Save Expense'}
          </button>
        </div>
      </form>
    </Modal>
  );
};
