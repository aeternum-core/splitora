import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { ToastProvider } from '../context/ToastContext';
import { analyticsApi, authApi, expenseApi, groupApi, notificationApi, walletApi } from '../services/splitoraApi';

vi.mock('../services/splitoraApi', () => ({
  authApi: {
    login: vi.fn(),
    register: vi.fn(),
    getProfile: vi.fn(),
    updateProfile: vi.fn(),
    changePassword: vi.fn(),
    searchUsers: vi.fn(),
  },
  walletApi: {
    getWallet: vi.fn(),
    addFunds: vi.fn(),
    transfer: vi.fn(),
  },
  groupApi: {
    list: vi.fn(),
    create: vi.fn(),
    getDetail: vi.fn(),
    update: vi.fn(),
    addMember: vi.fn(),
    removeMember: vi.fn(),
    getDebts: vi.fn(),
  },
  expenseApi: {
    list: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    reverse: vi.fn(),
  },
  settlementApi: {
    list: vi.fn(),
    create: vi.fn(),
    complete: vi.fn(),
    cancel: vi.fn(),
  },
  transactionApi: {
    list: vi.fn(),
  },
  analyticsApi: {
    getDashboardSummary: vi.fn(),
    getAnalytics: vi.fn(),
  },
  notificationApi: {
    list: vi.fn(),
    markRead: vi.fn(),
    markAllRead: vi.fn(),
  },
}));

function renderAt(initialRoute: string) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={[initialRoute]}>
            <AppRoutes />
          </MemoryRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}

const sampleUser = {
  id: 1,
  fullName: 'Aarav Sharma',
  username: 'aarav',
  email: 'aarav@splitora.test',
  status: 'ACTIVE' as const,
  avatarColor: '#0F766E',
  currencyPreference: 'INR',
  walletBalance: 1500,
  createdAt: '2026-12-17T10:00:00Z',
};

describe('Splitora Frontend Integration Tests', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    vi.mocked(notificationApi.list).mockResolvedValue({ unreadCount: 0, notifications: [] });
  });

  it('redirects unauthenticated users to login and validates empty submissions', async () => {
    renderAt('/dashboard');
    expect(await screen.findByText(/Sign in to your account/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));
    expect(await screen.findByText(/Please enter your username or email and password/i)).toBeInTheDocument();
  });

  it('logs in user and loads dynamic dashboard summary', async () => {
    vi.mocked(authApi.login).mockResolvedValue({
      token: 'jwt-token-123',
      tokenType: 'Bearer',
      user: sampleUser,
    });
    vi.mocked(authApi.getProfile).mockResolvedValue(sampleUser);
    vi.mocked(analyticsApi.getDashboardSummary).mockResolvedValue({
      walletBalance: 1500,
      totalMoneyPaid: 300,
      totalMoneyReceived: 1800,
      totalSharedExpenses: 900,
      amountOwed: 0,
      amountReceivable: 400,
      activeGroupsCount: 1,
      pendingSettlementsCount: 0,
      recentTransactions: [],
      topSuggestedSettlements: [],
    });
    vi.mocked(analyticsApi.getAnalytics).mockResolvedValue({
      monthlySpending: [],
      categoryBreakdown: [],
      groupSpendingComparison: [],
      paymentActivityTimeline: [],
    });

    renderAt('/login');
    fireEvent.change(screen.getByLabelText(/Username or Email/i), { target: { value: 'aarav' } });
    fireEvent.change(screen.getByLabelText(/Password/i), { target: { value: 'Pass@1234' } });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(await screen.findByText(/Financial Summary/i)).toBeInTheDocument();
    expect(screen.getAllByText(/₹1,500\.00/).length).toBeGreaterThanOrEqual(1);
    expect(localStorage.getItem('splitora_token')).toBe('jwt-token-123');
  });

  it('validates and executes simulated wallet top-up', async () => {
    localStorage.setItem('splitora_token', 'jwt-token-123');
    localStorage.setItem('splitora_user', JSON.stringify(sampleUser));
    vi.mocked(authApi.getProfile).mockResolvedValue(sampleUser);
    vi.mocked(walletApi.getWallet).mockResolvedValue({
      walletId: 10,
      userId: 1,
      balance: 1500,
      currency: 'INR',
      totalFunded: 1500,
      totalIncoming: 1500,
      totalOutgoing: 0,
      updatedAt: '2026-12-17T10:00:00Z',
      recentActivity: [],
    });
    vi.mocked(walletApi.addFunds).mockResolvedValue({
      walletId: 10,
      userId: 1,
      balance: 2000,
      currency: 'INR',
      totalFunded: 2000,
      totalIncoming: 2000,
      totalOutgoing: 0,
      updatedAt: '2026-12-17T10:05:00Z',
      recentActivity: [],
    });

    renderAt('/wallet');
    expect(await screen.findByText(/Current Available Balance/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /\+₹500/i }));
    fireEvent.click(screen.getByRole('button', { name: /Add Simulated Funds/i }));

    await waitFor(() => {
      expect(walletApi.addFunds).toHaveBeenCalledWith(
        expect.objectContaining({ amount: 500 })
      );
    });
    expect((await screen.findAllByText(/₹2,000\.00/)).length).toBeGreaterThanOrEqual(1);
  });

  it('creates a shared expense with split validation', async () => {
    localStorage.setItem('splitora_token', 'jwt-token-123');
    localStorage.setItem('splitora_user', JSON.stringify(sampleUser));
    vi.mocked(authApi.getProfile).mockResolvedValue(sampleUser);
    vi.mocked(groupApi.list).mockResolvedValue([
      {
        id: 5,
        name: 'Goa Trip',
        description: 'Beach trip',
        createdByUserId: 1,
        createdByName: 'Aarav Sharma',
        activeMemberCount: 2,
        totalExpenses: 0,
        currentUserNetBalance: 0,
        suggestedTransferCount: 0,
        createdAt: '2026-12-17T10:00:00Z',
        updatedAt: '2026-12-17T10:00:00Z',
      },
    ]);
    vi.mocked(expenseApi.list).mockResolvedValue([]);
    vi.mocked(groupApi.getDetail).mockResolvedValue({
      id: 5,
      name: 'Goa Trip',
      description: 'Beach trip',
      createdByUserId: 1,
      createdByName: 'Aarav Sharma',
      currentUserRole: 'OWNER',
      totalExpenses: 0,
      members: [
        {
          userId: 1,
          fullName: 'Aarav Sharma',
          username: 'aarav',
          email: 'aarav@splitora.test',
          avatarColor: '#0F766E',
          role: 'OWNER',
          active: true,
          netBalance: 0,
          joinedAt: '2026-12-17T10:00:00Z',
        },
        {
          userId: 2,
          fullName: 'Bhavna Patel',
          username: 'bhavna',
          email: 'bhavna@splitora.test',
          avatarColor: '#1D4ED8',
          role: 'MEMBER',
          active: true,
          netBalance: 0,
          joinedAt: '2026-12-17T10:00:00Z',
        },
      ],
      debtSummary: {
        groupId: 5,
        groupName: 'Goa Trip',
        totalOwed: 0,
        totalReceivable: 0,
        balanceChecksum: 0,
        suggestedTransferCount: 0,
        allSettled: true,
        algorithmName: 'EXACT_MEMOIZED_SUBSET_PARTITION',
        guaranteedMinimumTransfers: true,
        algorithmDescription: 'Settled',
        memberBalances: [],
        suggestedTransfers: [],
      },
      expenses: [],
      settlements: [],
      createdAt: '2026-12-17T10:00:00Z',
      updatedAt: '2026-12-17T10:00:00Z',
    });
    vi.mocked(expenseApi.create).mockResolvedValue({
      id: 11,
      groupId: 5,
      groupName: 'Goa Trip',
      paidByUserId: 1,
      paidByFullName: 'Aarav Sharma',
      paidByUsername: 'aarav',
      createdByUserId: 1,
      description: 'Hotel Stay',
      category: 'TRAVEL',
      totalAmount: 1000,
      splitMethod: 'EQUAL',
      status: 'ACTIVE',
      reversedByExpenseId: null,
      expenseDate: '2026-12-17T10:00:00Z',
      createdAt: '2026-12-17T10:00:00Z',
      participants: [],
    });

    renderAt('/expenses');
    fireEvent.click(await screen.findByRole('button', { name: /Add Expense/i }));
    await screen.findAllByText(/Bhavna Patel/i);

    fireEvent.change(screen.getByPlaceholderText(/Dinner at Fisherman/i), {
      target: { value: 'Hotel Stay' },
    });
    fireEvent.change(screen.getByPlaceholderText('0.00'), {
      target: { value: '1000' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Expense/i }));

    await waitFor(() => {
      expect(expenseApi.create).toHaveBeenCalledWith(
        expect.objectContaining({
          groupId: 5,
          description: 'Hotel Stay',
          totalAmount: 1000,
          splitMethod: 'EQUAL',
        })
      );
    });
  });

  it('displays API error banner when login fails', async () => {
    vi.mocked(authApi.login).mockRejectedValue(new Error('Invalid username/email or password.'));

    renderAt('/login');
    fireEvent.change(screen.getByLabelText(/Username or Email/i), { target: { value: 'aarav' } });
    fireEvent.change(screen.getByLabelText(/Password/i), { target: { value: 'wrongpass' } });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(await screen.findByText(/Invalid username\/email or password\./i)).toBeInTheDocument();
  });
});
