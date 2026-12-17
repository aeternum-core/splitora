import React, { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { settlementApi } from '../services/splitoraApi';
import type { GroupMember, PaymentMethod, SuggestedTransfer } from '../types';
import { formatINR, generateIdempotencyKey } from '../utils/format';
import { Modal } from './Modal';

interface SettlementModalProps {
  open: boolean;
  onClose: () => void;
  onSettled: () => void;
  groupId: number;
  groupName: string;
  members: GroupMember[];
  prefill?: SuggestedTransfer | null;
}

export const SettlementModal: React.FC<SettlementModalProps> = ({
  open,
  onClose,
  onSettled,
  groupId,
  groupName,
  members,
  prefill,
}) => {
  const { user, refreshProfile } = useAuth();
  const { showToast } = useToast();

  const [payerUserId, setPayerUserId] = useState<number | ''>('');
  const [receiverUserId, setReceiverUserId] = useState<number | ''>('');
  const [amountStr, setAmountStr] = useState('');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('WALLET');
  const [markAsPending, setMarkAsPending] = useState(false);
  const [note, setNote] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    setError('');
    if (prefill) {
      setPayerUserId(prefill.fromUserId);
      setReceiverUserId(prefill.toUserId);
      setAmountStr(prefill.amount.toFixed(2));
      setMarkAsPending(user?.id !== prefill.fromUserId);
      setPaymentMethod('WALLET');
      setNote(`Settlement for ${groupName}`);
    } else {
      setPayerUserId(user?.id ?? '');
      const firstOther = members.find((m) => m.userId !== user?.id);
      setReceiverUserId(firstOther?.userId ?? '');
      setAmountStr('');
      setPaymentMethod('WALLET');
      setMarkAsPending(false);
      setNote('');
    }
  }, [open, prefill, user, members, groupName]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const amt = parseFloat(amountStr);
    if (!payerUserId || !receiverUserId) {
      setError('Select both payer and receiver.');
      return;
    }
    if (payerUserId === receiverUserId) {
      setError('Payer and receiver cannot be the same person.');
      return;
    }
    if (!Number.isFinite(amt) || amt <= 0) {
      setError('Enter a valid positive settlement amount.');
      return;
    }

    setSubmitting(true);
    try {
      await settlementApi.create({
        groupId,
        payerUserId: Number(payerUserId),
        receiverUserId: Number(receiverUserId),
        amount: Number(amt.toFixed(2)),
        paymentMethod,
        markAsPending,
        note: note.trim() || undefined,
        idempotencyKey: generateIdempotencyKey('stl'),
      });
      await refreshProfile();
      showToast(
        markAsPending
          ? 'Pending settlement request created.'
          : `Settlement of ${formatINR(amt)} recorded!`,
        'success'
      );
      onSettled();
      onClose();
    } catch (err) {
      setError(extractApiError(err, 'Could not record settlement.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Record Settlement"
      subtitle={`Group: ${groupName}`}
      maxWidth="max-w-lg"
    >
      <div className="mb-4 flex items-center justify-between gap-2 rounded-xl border border-amber-200 bg-amber-50/70 px-3.5 py-2 text-xs text-amber-900 dark:border-amber-900/60 dark:bg-amber-950/30 dark:text-amber-200">
        <span className="font-semibold">Test Mode — Simulated Funds</span>
        <span className="text-[11px] opacity-85">Simulated internal ledger transfer persisted in PostgreSQL</span>
      </div>
      {error && (
        <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/50 dark:text-rose-300">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Payer (Debtor)
            </label>
            <select
              value={payerUserId}
              onChange={(e) => setPayerUserId(e.target.value ? Number(e.target.value) : '')}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            >
              {members.map((m) => (
                <option key={m.userId} value={m.userId}>
                  {m.fullName} ({formatINR(m.netBalance)})
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Receiver (Creditor)
            </label>
            <select
              value={receiverUserId}
              onChange={(e) => setReceiverUserId(e.target.value ? Number(e.target.value) : '')}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            >
              {members.map((m) => (
                <option key={m.userId} value={m.userId}>
                  {m.fullName} ({formatINR(m.netBalance)})
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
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
              Payment Method
            </label>
            <select
              value={paymentMethod}
              onChange={(e) => setPaymentMethod(e.target.value as PaymentMethod)}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            >
              <option value="WALLET">Splitora Wallet (Atomic Transfer)</option>
              <option value="EXTERNAL">External / Cash Recorded</option>
            </select>
          </div>
        </div>

        <label className="flex items-center gap-2.5 rounded-xl border border-slate-200 px-3.5 py-2.5 text-sm dark:border-slate-700">
          <input
            type="checkbox"
            checked={markAsPending}
            onChange={(e) => setMarkAsPending(e.target.checked)}
            className="h-4 w-4 rounded border-slate-300 text-brand-700 focus:ring-brand-600"
          />
          <span className="text-slate-700 dark:text-slate-300">
            Save as Pending request (no wallet funds move until completed)
          </span>
        </label>

        <div>
          <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
            Note (Optional)
          </label>
          <input
            type="text"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="e.g. Settling Goa trip expenses"
            className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
          />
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
            {submitting
              ? 'Processing...'
              : markAsPending
                ? 'Create Pending Request'
                : 'Confirm Settlement'}
          </button>
        </div>
      </form>
    </Modal>
  );
};
