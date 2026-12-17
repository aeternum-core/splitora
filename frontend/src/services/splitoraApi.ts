import { apiClient } from './apiClient';
import type {
  AnalyticsData,
  AuthResponse,
  DashboardSummary,
  ExpenseCategory,
  ExpenseItem,
  GroupDebtSummary,
  GroupDetail,
  GroupSummary,
  NotificationsOverview,
  PagedTransactions,
  PaymentMethod,
  SettlementItem,
  SplitMethod,
  TransactionItem,
  UserProfile,
  UserSummary,
  WalletData,
} from '../types';

export const authApi = {
  register: (payload: { fullName: string; username: string; email: string; password: string }) =>
    apiClient.post<AuthResponse>('/auth/register', payload).then((r) => r.data),

  login: (payload: { identifier: string; password: string }) =>
    apiClient.post<AuthResponse>('/auth/login', payload).then((r) => r.data),

  getProfile: () => apiClient.get<UserProfile>('/users/me').then((r) => r.data),

  updateProfile: (payload: { fullName: string; avatarColor?: string; currencyPreference?: string }) =>
    apiClient.put<UserProfile>('/users/me', payload).then((r) => r.data),

  changePassword: (payload: { currentPassword: string; newPassword: string }) =>
    apiClient.put<{ message: string }>('/users/me/password', payload).then((r) => r.data),

  searchUsers: (q: string) =>
    apiClient.get<UserSummary[]>('/users/search', { params: { q } }).then((r) => r.data),
};

export const walletApi = {
  getWallet: () => apiClient.get<WalletData>('/wallet').then((r) => r.data),

  addFunds: (payload: { amount: number; note?: string; idempotencyKey?: string }) =>
    apiClient.post<WalletData>('/wallet/add-funds', payload).then((r) => r.data),

  transfer: (payload: {
    recipientIdentifier: string;
    amount: number;
    note?: string;
    idempotencyKey?: string;
  }) => apiClient.post<TransactionItem>('/wallet/transfer', payload).then((r) => r.data),
};

export const groupApi = {
  list: () => apiClient.get<GroupSummary[]>('/groups').then((r) => r.data),

  create: (payload: { name: string; description?: string; memberIdentifiers?: string[] }) =>
    apiClient.post<GroupDetail>('/groups', payload).then((r) => r.data),

  getDetail: (groupId: number) => apiClient.get<GroupDetail>(`/groups/${groupId}`).then((r) => r.data),

  update: (groupId: number, payload: { name: string; description?: string }) =>
    apiClient.put<GroupDetail>(`/groups/${groupId}`, payload).then((r) => r.data),

  addMember: (groupId: number, identifier: string) =>
    apiClient.post<GroupDetail>(`/groups/${groupId}/members`, { identifier }).then((r) => r.data),

  removeMember: (groupId: number, userId: number) =>
    apiClient.delete<GroupDetail>(`/groups/${groupId}/members/${userId}`).then((r) => r.data),

  getDebts: (groupId: number) => apiClient.get<GroupDebtSummary>(`/groups/${groupId}/debts`).then((r) => r.data),
};

export const expenseApi = {
  list: (groupId?: number) =>
    apiClient.get<ExpenseItem[]>('/expenses', { params: groupId ? { groupId } : {} }).then((r) => r.data),

  create: (payload: {
    groupId: number;
    paidByUserId: number;
    description: string;
    category: ExpenseCategory;
    totalAmount: number;
    splitMethod: SplitMethod;
    expenseDate?: string;
    participants: { userId: number; exactAmount?: number; percentage?: number }[];
    idempotencyKey?: string;
  }) => apiClient.post<ExpenseItem>('/expenses', payload).then((r) => r.data),

  update: (
    expenseId: number,
    payload: {
      paidByUserId: number;
      description: string;
      category: ExpenseCategory;
      totalAmount: number;
      splitMethod: SplitMethod;
      expenseDate?: string;
      participants: { userId: number; exactAmount?: number; percentage?: number }[];
    }
  ) => apiClient.put<ExpenseItem>(`/expenses/${expenseId}`, payload).then((r) => r.data),

  reverse: (expenseId: number) => apiClient.post<ExpenseItem>(`/expenses/${expenseId}/reverse`).then((r) => r.data),
};

export const settlementApi = {
  list: (groupId?: number) =>
    apiClient.get<SettlementItem[]>('/settlements', { params: groupId ? { groupId } : {} }).then((r) => r.data),

  create: (payload: {
    groupId: number;
    payerUserId: number;
    receiverUserId: number;
    amount: number;
    paymentMethod: PaymentMethod;
    markAsPending?: boolean;
    note?: string;
    idempotencyKey?: string;
  }) => apiClient.post<SettlementItem>('/settlements', payload).then((r) => r.data),

  complete: (settlementId: number) =>
    apiClient.post<SettlementItem>(`/settlements/${settlementId}/complete`).then((r) => r.data),

  cancel: (settlementId: number) =>
    apiClient.post<SettlementItem>(`/settlements/${settlementId}/cancel`).then((r) => r.data),
};

export const transactionApi = {
  list: (params: {
    search?: string;
    category?: string;
    fromDate?: string;
    toDate?: string;
    sortBy?: string;
    sortDir?: string;
    page?: number;
    size?: number;
  }) => apiClient.get<PagedTransactions>('/transactions', { params }).then((r) => r.data),
};

export const analyticsApi = {
  getDashboardSummary: () => apiClient.get<DashboardSummary>('/dashboard/summary').then((r) => r.data),
  getAnalytics: () => apiClient.get<AnalyticsData>('/analytics').then((r) => r.data),
};

export const notificationApi = {
  list: () => apiClient.get<NotificationsOverview>('/notifications').then((r) => r.data),
  markRead: (id: number) => apiClient.post(`/notifications/${id}/read`),
  markAllRead: () => apiClient.post('/notifications/read-all'),
};
