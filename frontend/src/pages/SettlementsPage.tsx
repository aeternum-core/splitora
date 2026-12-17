import React, { useCallback, useEffect, useState } from 'react';
import { ArrowRight, CheckCircle2, Handshake, Plus } from 'lucide-react';
import { SettlementModal } from '../components/SettlementModal';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { groupApi, settlementApi } from '../services/splitoraApi';
import type {
  GroupDetail,
  GroupSummary,
  SettlementItem,
  SuggestedTransfer,
} from '../types';
import { formatDateTime, formatINR } from '../utils/format';

interface GroupSuggestionItem {
  groupId: number;
  groupName: string;
  transfer: SuggestedTransfer;
}

export const SettlementsPage: React.FC = () => {
  const { user, refreshProfile } = useAuth();
  const { showToast } = useToast();

  const [settlements, setSettlements] = useState<SettlementItem[]>([]);
  const [groups, setGroups] = useState<GroupSummary[]>([]);
  const [suggestions, setSuggestions] = useState<GroupSuggestionItem[]>([]);
  const [loading, setLoading] = useState(true);

  const [modalGroupDetail, setModalGroupDetail] = useState<GroupDetail | null>(null);
  const [prefill, setPrefill] = useState<SuggestedTransfer | null>(null);
  const [selectedGroupForNew, setSelectedGroupForNew] = useState<number | ''>('');

  const loadData = useCallback(async () => {
    try {
      const [stlList, grpList] = await Promise.all([settlementApi.list(), groupApi.list()]);
      setSettlements(stlList);
      setGroups(grpList);
      if (grpList.length > 0 && !selectedGroupForNew) {
        setSelectedGroupForNew(grpList[0].id);
      }

      const debtDetails = await Promise.all(grpList.map((g) => groupApi.getDebts(g.id)));
      const allSuggested: GroupSuggestionItem[] = [];
      debtDetails.forEach((d) => {
        d.suggestedTransfers.forEach((t) => {
          allSuggested.push({ groupId: d.groupId, groupName: d.groupName, transfer: t });
        });
      });
      setSuggestions(allSuggested);
    } catch (err) {
      showToast(extractApiError(err, 'Failed to load settlements.'), 'error');
    } finally {
      setLoading(false);
    }
  }, [selectedGroupForNew, showToast]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const openSettlementModal = async (groupId: number, transfer: SuggestedTransfer | null) => {
    try {
      const detail = await groupApi.getDetail(groupId);
      setPrefill(transfer);
      setModalGroupDetail(detail);
    } catch (err) {
      showToast(extractApiError(err, 'Could not load group members.'), 'error');
    }
  };

  const handleComplete = async (id: number) => {
    try {
      await settlementApi.complete(id);
      await refreshProfile();
      await loadData();
      showToast('Settlement completed!', 'success');
    } catch (err) {
      showToast(extractApiError(err, 'Could not complete settlement.'), 'error');
    }
  };

  const handleCancel = async (id: number) => {
    try {
      await settlementApi.cancel(id);
      await loadData();
      showToast('Pending settlement cancelled.', 'info');
    } catch (err) {
      showToast(extractApiError(err, 'Could not cancel settlement.'), 'error');
    }
  };

  if (loading) return <LoadingState label="Calculating suggested & historical settlements..." />;

  const pendingSettlements = settlements.filter((s) => s.status === 'PENDING');

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-900">
        <div>
          <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
            Settlements &amp; Debt Clearing
          </h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Review simplified payment plans, fulfill pending requests, and track settlement history.
          </p>
        </div>

        {groups.length > 0 && (
          <div className="flex items-center gap-2">
            <select
              value={selectedGroupForNew}
              onChange={(e) => setSelectedGroupForNew(Number(e.target.value))}
              className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-medium dark:border-slate-700 dark:bg-slate-800"
            >
              {groups.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                </option>
              ))}
            </select>
            <button
              type="button"
              onClick={() => selectedGroupForNew && void openSettlementModal(Number(selectedGroupForNew), null)}
              className="inline-flex items-center gap-1.5 rounded-xl bg-brand-700 px-4 py-2 text-xs font-semibold text-white hover:bg-brand-800"
            >
              <Plus className="h-4 w-4" /> Record Settlement
            </button>
          </div>
        )}
      </div>

      {/* Suggested Settlements */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Suggested Transfers Across Groups ({suggestions.length})
        </h3>
        <p className="mt-0.5 text-xs text-slate-500">
          Generated by Splitora&apos;s debt simplification engine
        </p>

        <div className="mt-4">
          {suggestions.length === 0 ? (
            <EmptyState
              icon={<CheckCircle2 className="h-6 w-6 text-emerald-600" />}
              title="All groups are settled"
              description="No outstanding balances remain across your active groups."
            />
          ) : (
            <div className="grid gap-3 md:grid-cols-2">
              {suggestions.map((item, idx) => (
                <div
                  key={`${item.groupId}-${item.transfer.fromUserId}-${item.transfer.toUserId}-${idx}`}
                  className="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50/70 p-4 dark:border-slate-800 dark:bg-slate-800/40"
                >
                  <div>
                    <span className="text-[11px] font-semibold uppercase tracking-wide text-brand-700 dark:text-brand-400">
                      {item.groupName}
                    </span>
                    <p className="mt-0.5 text-sm font-semibold text-slate-900 dark:text-white">
                      {item.transfer.fromFullName}{' '}
                      <ArrowRight className="inline h-3.5 w-3.5 text-slate-400" />{' '}
                      {item.transfer.toFullName}
                    </p>
                    <p className="text-xs text-slate-500">
                      @{item.transfer.fromUsername} → @{item.transfer.toUsername}
                    </p>
                  </div>
                  <div className="flex items-center gap-3">
                    <span className="font-display text-base font-bold tabular-nums text-slate-900 dark:text-white">
                      {formatINR(item.transfer.amount)}
                    </span>
                    <button
                      type="button"
                      onClick={() => void openSettlementModal(item.groupId, item.transfer)}
                      className="rounded-lg bg-brand-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-brand-800"
                    >
                      {user?.id === item.transfer.fromUserId ? 'Pay Now' : 'Settle'}
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Pending Settlements */}
      {pendingSettlements.length > 0 && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50/40 p-6 dark:border-amber-900/50 dark:bg-amber-950/20">
          <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
            Pending Settlement Requests ({pendingSettlements.length})
          </h3>
          <div className="mt-4 space-y-2.5">
            {pendingSettlements.map((s) => (
              <div
                key={s.id}
                className="flex flex-col justify-between gap-3 rounded-xl border border-amber-200 bg-white p-4 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-900"
              >
                <div>
                  <p className="text-sm font-semibold text-slate-900 dark:text-white">
                    {s.payerFullName} → {s.receiverFullName} ({s.groupName})
                  </p>
                  <p className="text-xs text-slate-500">
                    {s.paymentMethod} · Ref {s.referenceCode} · {formatDateTime(s.createdAt)}
                  </p>
                </div>
                <div className="flex items-center gap-2.5">
                  <span className="font-display text-base font-bold tabular-nums">{formatINR(s.amount)}</span>
                  <button
                    type="button"
                    onClick={() => handleComplete(s.id)}
                    className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                  >
                    Complete
                  </button>
                  <button
                    type="button"
                    onClick={() => handleCancel(s.id)}
                    className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300"
                  >
                    Cancel
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Settlement History */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="font-display text-base font-bold text-slate-900 dark:text-white">
          Settlement History
        </h3>
        <div className="mt-4">
          {settlements.length === 0 ? (
            <EmptyState
              icon={<Handshake className="h-6 w-6" />}
              title="No settlement history"
              description="Completed and pending settlements across your groups will appear here."
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500 dark:border-slate-800">
                    <th className="py-2.5 pr-4">Reference</th>
                    <th className="py-2.5 pr-4">Group</th>
                    <th className="py-2.5 pr-4">Payer → Receiver</th>
                    <th className="py-2.5 pr-4">Method</th>
                    <th className="py-2.5 pr-4">Status</th>
                    <th className="py-2.5 pr-4">Settled At</th>
                    <th className="py-2.5 text-right">Amount</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {settlements.map((s) => (
                    <tr key={s.id}>
                      <td className="py-3 pr-4 font-mono text-xs text-slate-500">{s.referenceCode}</td>
                      <td className="py-3 pr-4 font-medium text-slate-700 dark:text-slate-300">{s.groupName}</td>
                      <td className="py-3 pr-4 text-slate-900 dark:text-white">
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
                      <td className="py-3 text-right font-semibold tabular-nums">{formatINR(s.amount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>

      {modalGroupDetail && (
        <SettlementModal
          open={Boolean(modalGroupDetail)}
          onClose={() => setModalGroupDetail(null)}
          onSettled={() => void loadData()}
          groupId={modalGroupDetail.id}
          groupName={modalGroupDetail.name}
          members={modalGroupDetail.members}
          prefill={prefill}
        />
      )}
    </div>
  );
};
