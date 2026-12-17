import React, { useState } from 'react';
import { Check, Lock, Save } from 'lucide-react';
import { Avatar } from '../components/Avatar';
import { StatusBadge } from '../components/UiPrimitives';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiError } from '../services/apiClient';
import { authApi } from '../services/splitoraApi';
import { formatDateTime, formatINR } from '../utils/format';

const COLOR_SWATCHES = ['#0F766E', '#1D4ED8', '#0369A1', '#4338CA', '#047857', '#B45309', '#6D28D9'];

export const ProfilePage: React.FC = () => {
  const { user, updateUserLocal } = useAuth();
  const { showToast } = useToast();

  const [fullName, setFullName] = useState(user?.fullName || '');
  const [avatarColor, setAvatarColor] = useState(user?.avatarColor || '#0F766E');
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmNewPassword, setConfirmNewPassword] = useState('');
  const [savingPassword, setSavingPassword] = useState(false);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (fullName.trim().length < 2) {
      showToast('Full name must be at least 2 characters.', 'error');
      return;
    }
    setSavingProfile(true);
    try {
      const updated = await authApi.updateProfile({
        fullName: fullName.trim(),
        avatarColor,
        currencyPreference: 'INR',
      });
      updateUserLocal(updated);
      showToast('Profile updated successfully.', 'success');
    } catch (err) {
      showToast(extractApiError(err, 'Failed to update profile.'), 'error');
    } finally {
      setSavingProfile(false);
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (newPassword.length < 8) {
      showToast('New password must be at least 8 characters.', 'error');
      return;
    }
    if (newPassword !== confirmNewPassword) {
      showToast('New passwords do not match.', 'error');
      return;
    }
    setSavingPassword(true);
    try {
      await authApi.changePassword({ currentPassword, newPassword });
      setCurrentPassword('');
      setNewPassword('');
      setConfirmNewPassword('');
      showToast('Password changed successfully.', 'success');
    } catch (err) {
      showToast(extractApiError(err, 'Could not update password.'), 'error');
    } finally {
      setSavingPassword(false);
    }
  };

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center gap-4 border-b border-slate-100 pb-5 dark:border-slate-800">
          <Avatar name={fullName || user?.fullName || 'U'} color={avatarColor} size="lg" />
          <div>
            <div className="flex items-center gap-2">
              <h2 className="font-display text-lg font-bold text-slate-900 dark:text-white">
                {user?.fullName}
              </h2>
              <StatusBadge label={user?.status || 'ACTIVE'} tone="emerald" />
            </div>
            <p className="text-xs text-slate-500">
              @{user?.username} · {user?.email}
            </p>
            <p className="mt-1 text-xs text-slate-400">
              Member since {formatDateTime(user?.createdAt)} · Balance:{' '}
              <span className="font-semibold tabular-nums">{formatINR(user?.walletBalance)}</span>
            </p>
          </div>
        </div>

        <form onSubmit={handleSaveProfile} className="mt-5 space-y-4">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Full Name
            </label>
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <span className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Avatar Accent Color
            </span>
            <div className="mt-2 flex flex-wrap gap-2.5">
              {COLOR_SWATCHES.map((swatch) => (
                <button
                  key={swatch}
                  type="button"
                  onClick={() => setAvatarColor(swatch)}
                  className="flex h-8 w-8 items-center justify-center rounded-full text-white ring-offset-2 transition hover:scale-105"
                  style={{
                    backgroundColor: swatch,
                    outline: avatarColor === swatch ? '2px solid #0F766E' : 'none',
                  }}
                  aria-label={`Select color ${swatch}`}
                >
                  {avatarColor === swatch && <Check className="h-4 w-4" />}
                </button>
              ))}
            </div>
          </div>

          <button
            type="submit"
            disabled={savingProfile}
            className="inline-flex items-center gap-2 rounded-xl bg-brand-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-brand-800 disabled:opacity-60"
          >
            <Save className="h-4 w-4" />
            {savingProfile ? 'Saving...' : 'Save Profile'}
          </button>
        </form>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h3 className="flex items-center gap-2 font-display text-base font-bold text-slate-900 dark:text-white">
          <Lock className="h-4 w-4 text-brand-700" /> Security &amp; Password
        </h3>
        <p className="mt-1 text-xs text-slate-500">
          Passwords are salted and hashed with BCrypt on the backend.
        </p>

        <form onSubmit={handleChangePassword} className="mt-5 space-y-4">
          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Current Password
            </label>
            <input
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              New Password
            </label>
            <input
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              placeholder="Minimum 8 characters"
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
              Confirm New Password
            </label>
            <input
              type="password"
              value={confirmNewPassword}
              onChange={(e) => setConfirmNewPassword(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2.5 text-sm outline-none focus:border-brand-600 dark:border-slate-700 dark:bg-slate-800 dark:text-white"
            />
          </div>

          <button
            type="submit"
            disabled={savingPassword}
            className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-60 dark:bg-brand-700 dark:hover:bg-brand-800"
          >
            {savingPassword ? 'Updating...' : 'Update Password'}
          </button>
        </form>
      </div>
    </div>
  );
};
