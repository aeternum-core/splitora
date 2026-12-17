import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Plus, Search, Users, X } from 'lucide-react';
import { Avatar } from '../components/Avatar';
import { Modal } from '../components/Modal';
import { EmptyState, LoadingState, StatusBadge } from '../components/UiPrimitives';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { authApi, groupApi } from '../services/splitoraApi';
import type { GroupSummary, UserSummary } from '../types';
import { formatINR, formatShortDate } from '../utils/format';

export const GroupsPage: React.FC = () => {
  const { showToast } = useToast();

  const [groups, setGroups] = useState<GroupSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [createOpen, setCreateOpen] = useState(false);

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [memberQuery, setMemberQuery] = useState('');
  const [searchResults, setSearchResults] = useState<UserSummary[]>([]);
  const [selectedMembers, setSelectedMembers] = useState<UserSummary[]>([]);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadGroups = useCallback(async () => {
    try {
      const data = await groupApi.list();
      setGroups(data);
    } catch (err) {
      showToast(extractApiError(err, 'Failed to load groups.'), 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    void loadGroups();
  }, [loadGroups]);

  useEffect(() => {
    const q = memberQuery.trim();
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
  }, [memberQuery]);

  const addSelectedMember = (user: UserSummary) => {
    if (!selectedMembers.some((m) => m.id === user.id)) {
      setSelectedMembers((prev) => [...prev, user]);
    }
    setMemberQuery('');
    setSearchResults([]);
  };

  const handleCreateGroup = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (name.trim().length < 2) {
      setError('Group name must be at least 2 characters.');
      return;
    }
    setSubmitting(true);
    try {
      await groupApi.create({
        name: name.trim(),
        description: description.trim() || undefined,
        memberIdentifiers: selectedMembers.map((m) => m.username),
      });
      setCreateOpen(false);
      setName('');
      setDescription('');
      setSelectedMembers([]);
      showToast('Expense group created!', 'success');
      await loadGroups();
    } catch (err) {
      setError(extractApiError(err, 'Could not create group.'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <LoadingState label="Loading your groups..." />;

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center dark:border-slate-800 dark:bg-slate-900">
        <div>
          <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
            Expense Sharing Groups
          </h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Organize shared trips, apartments, or outings with automated debt simplification.
          </p>
        </div>
        <button
          type="button"
          onClick={() => {
            setError('');
            setCreateOpen(true);
          }}
          className="inline-flex items-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-brand-800"
        >
          <Plus className="h-4 w-4" /> Create Group
        </button>
      </div>

      {groups.length === 0 ? (
        <EmptyState
          icon={<Users className="h-6 w-6" />}
          title="No groups yet"
          description="Create your first group and invite friends by username or email to split expenses."
          action={
            <button
              type="button"
              onClick={() => setCreateOpen(true)}
              className="inline-flex items-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-800"
            >
              <Plus className="h-4 w-4" /> Create Group
            </button>
          }
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {groups.map((g) => (
            <Link
              key={g.id}
              to={`/groups/${g.id}`}
              className="group flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 transition hover:border-brand-300 hover:shadow-md dark:border-slate-800 dark:bg-slate-900 dark:hover:border-brand-700"
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <h3 className="font-display text-base font-bold text-slate-900 group-hover:text-brand-700 dark:text-white dark:group-hover:text-brand-400">
                    {g.name}
                  </h3>
                  <StatusBadge
                    label={`${g.activeMemberCount} members`}
                    tone="slate"
                  />
                </div>
                <p className="mt-1.5 line-clamp-2 text-xs text-slate-500 dark:text-slate-400">
                  {g.description || 'No description added.'}
                </p>
              </div>

              <div className="mt-5 space-y-2 border-t border-slate-100 pt-4 dark:border-slate-800">
                <div className="flex items-center justify-between text-xs">
                  <span className="text-slate-500">Total Group Spend</span>
                  <span className="font-semibold tabular-nums text-slate-900 dark:text-white">
                    {formatINR(g.totalExpenses)}
                  </span>
                </div>
                <div className="flex items-center justify-between text-xs">
                  <span className="text-slate-500">Your Net Position</span>
                  <span
                    className={`font-semibold tabular-nums ${
                      g.currentUserNetBalance > 0
                        ? 'text-emerald-600'
                        : g.currentUserNetBalance < 0
                          ? 'text-rose-600'
                          : 'text-slate-500'
                    }`}
                  >
                    {g.currentUserNetBalance > 0
                      ? `Receivable ${formatINR(g.currentUserNetBalance)}`
                      : g.currentUserNetBalance < 0
                        ? `You owe ${formatINR(Math.abs(g.currentUserNetBalance))}`
                        : 'Settled (₹0.00)'}
                  </span>
                </div>
                <div className="flex items-center justify-between pt-1 text-[11px] text-slate-400">
                  <span>Updated {formatShortDate(g.updatedAt)}</span>
                  <span className="inline-flex items-center gap-1 font-semibold text-brand-700 dark:text-brand-400">
                    Open <ArrowRight className="h-3 w-3" />
                  </span>
                </div>
              </div>
            </Link>
          ))}
        </div>
      )}

      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Create Expense Group"
        subtitle="Add friends now or invite them anytime from the group workspace."
      >
        {error && (
          <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900 dark:bg-rose-950/50 dark:text-rose-300">
            {error}
          </div>
        )}

        <form onSubmit={handleCreateGroup} className="space-y-4">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Group Name
            </label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Goa Weekend Trip"
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Description (Optional)
            </label>
            <textarea
              rows={2}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Shared hotel, travel, and dining costs"
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Add Members (Search registered users)
            </label>
            <div className="relative mt-1.5">
              <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={memberQuery}
                onChange={(e) => setMemberQuery(e.target.value)}
                placeholder="Type username, name, or email..."
                className="w-full rounded-xl border border-slate-200 bg-white py-2.5 pl-9 pr-3.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
              />
            </div>

            {searchResults.length > 0 && (
              <div className="mt-1.5 max-h-40 overflow-y-auto rounded-xl border border-slate-200 bg-white p-1.5 shadow-lg dark:border-slate-700 dark:bg-slate-800">
                {searchResults.map((u) => (
                  <button
                    key={u.id}
                    type="button"
                    onClick={() => addSelectedMember(u)}
                    className="flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-left hover:bg-slate-50 dark:hover:bg-slate-700"
                  >
                    <Avatar name={u.fullName} color={u.avatarColor} size="sm" />
                    <div>
                      <p className="text-xs font-semibold text-slate-900 dark:text-white">{u.fullName}</p>
                      <p className="text-[11px] text-slate-500">@{u.username}</p>
                    </div>
                  </button>
                ))}
              </div>
            )}

            {selectedMembers.length > 0 && (
              <div className="mt-2.5 flex flex-wrap gap-2">
                {selectedMembers.map((m) => (
                  <span
                    key={m.id}
                    className="inline-flex items-center gap-1.5 rounded-full border border-brand-200 bg-brand-50 px-3 py-1 text-xs font-medium text-brand-800 dark:border-brand-800 dark:bg-brand-950/50 dark:text-brand-300"
                  >
                    @{m.username}
                    <button
                      type="button"
                      onClick={() => setSelectedMembers((prev) => prev.filter((x) => x.id !== m.id))}
                      aria-label={`Remove ${m.username}`}
                    >
                      <X className="h-3.5 w-3.5" />
                    </button>
                  </span>
                ))}
              </div>
            )}
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setCreateOpen(false)}
              className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-xl bg-brand-700 px-5 py-2 text-sm font-semibold text-white hover:bg-brand-800 disabled:opacity-60"
            >
              {submitting ? 'Creating...' : 'Create Group'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
